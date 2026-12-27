package com.example.bookmaker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
private data class RecoveryCheckpoint(
  val activeProjectId: String? = null,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

sealed interface ThemeImportOutcome {
  data class Valid(val spec: BookThemeSpec, val warnings: List<String> = emptyList()) : ThemeImportOutcome
  data class Invalid(val error: String) : ThemeImportOutcome
}

sealed interface FontImportOutcome {
  data class Valid(val entry: ImportedFontEntry) : FontImportOutcome
  data class Invalid(val error: String) : FontImportOutcome
}

class BookDraftRepository(context: Context) {
  private val appContext = context.applicationContext

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
  }

  val rootDir: File
    get() = File(appContext.filesDir, "book_maker").apply { mkdirs() }

  val projectsDir: File
    get() = File(rootDir, "projects").apply { mkdirs() }

  val themesDir: File
    get() = File(rootDir, "themes").apply { mkdirs() }

  val fontsDir: File
    get() = File(rootDir, "fonts").apply { mkdirs() }

  private val recoveryFile: File
    get() = File(rootDir, "recovery_checkpoint.json")

  private val importedThemesFile: File
    get() = File(themesDir, "imported_themes.json")

  private val importedFontsFile: File
    get() = File(fontsDir, "imported_fonts.json")

  fun projectFolder(projectId: String): File =
    File(projectsDir, sanitizeId(projectId)).apply { mkdirs() }

  fun projectOriginalsDir(projectId: String): File =
    File(projectFolder(projectId), "originals").apply { mkdirs() }

  fun projectProcessedDir(projectId: String): File =
    File(projectFolder(projectId), "processed").apply { mkdirs() }

  fun projectAssetsDir(projectId: String): File =
    File(projectFolder(projectId), "assets").apply { mkdirs() }

  private fun projectJsonFile(projectId: String): File =
    File(projectFolder(projectId), "project.json")

  suspend fun listProjects(): List<BookProject> =
    withContext(Dispatchers.IO) {
      val folders = projectsDir.listFiles()?.filter { it.isDirectory } ?: return@withContext emptyList()
      folders.mapNotNull { folder ->
        val file = File(folder, "project.json")
        if (!file.exists()) return@mapNotNull null
        runCatching { json.decodeFromString(BookProject.serializer(), file.readText()) }.getOrNull()
      }.sortedByDescending { it.modifiedAtMs }
    }

  suspend fun loadProject(projectId: String): BookProject? =
    withContext(Dispatchers.IO) {
      val file = projectJsonFile(projectId)
      if (!file.exists()) return@withContext null
      runCatching { json.decodeFromString(BookProject.serializer(), file.readText()) }.getOrNull()
    }

  suspend fun saveProject(project: BookProject): BookProject =
    withContext(Dispatchers.IO) {
      val updated = project.copy(modifiedAtMs = System.currentTimeMillis())
      val serialized = json.encodeToString(BookProject.serializer(), updated)
      writeAtomically(projectJsonFile(updated.id), serialized)
      updated
    }

  fun saveProjectSync(project: BookProject): BookProject {
    val updated = project.copy(modifiedAtMs = System.currentTimeMillis())
    val serialized = json.encodeToString(BookProject.serializer(), updated)
    writeAtomically(projectJsonFile(updated.id), serialized)
    return updated
  }

  suspend fun createNewProject(mode: BookCreationMode, title: String = "Untitled Book"): BookProject =
    withContext(Dispatchers.IO) {
      val project =
        BookProject(
          title = title.ifBlank { "Untitled Book" },
          mode = mode,
          chapters =
            if (mode == BookCreationMode.WRITE) {
              listOf(BookChapter(title = "Chapter 1", blocks = listOf(BookBlock(type = BookBlockType.PARAGRAPH))))
            } else {
              emptyList()
            },
          lastStepRoute = if (mode == BookCreationMode.WRITE) "writer" else "scanner",
        )
      saveProject(project)
    }

  suspend fun duplicateProject(projectId: String): BookProject? =
    withContext(Dispatchers.IO) {
      val source = loadProject(projectId) ?: return@withContext null
      val newId = UUID.randomUUID().toString()
      val srcDir = projectFolder(source.id)
      val dstDir = projectFolder(newId)
      if (srcDir.exists()) {
        srcDir.copyRecursively(dstDir, overwrite = true)
      }
      val srcPrefix = srcDir.absolutePath.trimEnd(File.separatorChar) + File.separator
      val remapPath: (String?) -> String? = { path ->
        when {
          path.isNullOrBlank() -> null
          path == srcDir.absolutePath -> dstDir.absolutePath
          path.startsWith(srcPrefix) ->
            dstDir.absolutePath + File.separator + path.removePrefix(srcPrefix)
          else -> path
        }
      }
      val duplicated =
        source.copy(
          id = newId,
          title = "${source.title} (Copy)",
          chapters =
            source.chapters.map { ch ->
              ch.copy(
                id = UUID.randomUUID().toString(),
                blocks = ch.blocks.map { b -> b.copy(id = UUID.randomUUID().toString(), imagePath = remapPath(b.imagePath)) },
              )
            },
          scannedPages =
            source.scannedPages.map { pg ->
              pg.copy(
                id = UUID.randomUUID().toString(),
                originalImagePath = remapPath(pg.originalImagePath) ?: pg.originalImagePath,
                processedImagePath = remapPath(pg.processedImagePath),
              )
            },
          coverConfig =
            source.coverConfig.copy(
              coverImagePath = remapPath(source.coverConfig.coverImagePath),
              coverBackgroundImagePath = remapPath(source.coverConfig.coverBackgroundImagePath),
            ),
          layoutConfig =
            source.layoutConfig.copy(
              interiorBackgroundImagePath = remapPath(source.layoutConfig.interiorBackgroundImagePath),
            ),
          createdAtMs = System.currentTimeMillis(),
        )
      saveProject(duplicated)
    }

  suspend fun renameProject(projectId: String, newTitle: String): BookProject? =
    withContext(Dispatchers.IO) {
      val clean = newTitle.trim().take(120)
      if (clean.isBlank()) return@withContext null
      val current = loadProject(projectId) ?: return@withContext null
      saveProject(current.copy(title = clean))
    }

  suspend fun deleteProject(projectId: String): Unit =
    withContext(Dispatchers.IO) {
      if (getRecoveryProjectId() == projectId) {
        setRecoveryProjectId(null)
      }
      val dir = File(projectsDir, sanitizeId(projectId))
      if (dir.exists()) dir.deleteRecursively()
      Unit
    }

  suspend fun setRecoveryProjectId(projectId: String?) =
    withContext(Dispatchers.IO) {
      if (projectId == null) {
        recoveryFile.delete()
      } else {
        writeAtomically(
          recoveryFile,
          json.encodeToString(RecoveryCheckpoint.serializer(), RecoveryCheckpoint(projectId)),
        )
      }
    }

  suspend fun getRecoveryProjectId(): String? =
    withContext(Dispatchers.IO) {
      if (!recoveryFile.exists()) return@withContext null
      runCatching {
        json.decodeFromString(RecoveryCheckpoint.serializer(), recoveryFile.readText()).activeProjectId
      }.getOrNull()
    }

  /**
   * Copies an external image URI safely into the project's private folder so Photo Picker
   * URI expiration never corrupts a book draft or cover image.
   */
  suspend fun copyUriImageToProject(
    projectId: String,
    uri: Uri,
    targetFolder: File = projectAssetsDir(projectId),
    maxDimensionPx: Int = 2200,
    filePrefix: String = "img",
  ): File =
    withContext(Dispatchers.IO) {
      com.example.security.UriBoundaryValidator.requireSafeUriOrAllowedInternalSubDir(
        context = appContext,
        uri = uri,
        allowedInternalDirs = listOf(File(appContext.cacheDir, "scans")),
      )
      targetFolder.mkdirs()
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalArgumentException("Selected file is not a readable image.")
      }
      var sample = 1
      val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxSide / sample > maxDimensionPx * 2) sample *= 2
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      val decoded =
        appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
          ?: throw IllegalStateException("Could not open selected image.")

      val finalBitmap =
        if (maxOf(decoded.width, decoded.height) > maxDimensionPx) {
          val scale = maxDimensionPx.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
          val w = (decoded.width * scale).toInt().coerceAtLeast(1)
          val h = (decoded.height * scale).toInt().coerceAtLeast(1)
          Bitmap.createScaledBitmap(decoded, w, h, true).also {
            if (it !== decoded) decoded.recycle()
          }
        } else {
          decoded
        }

      val dest = File(targetFolder, "${filePrefix}_${UUID.randomUUID().toString().take(8)}.jpg")
      try {
        FileOutputStream(dest).use { out ->
          finalBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
      } finally {
        if (!finalBitmap.isRecycled) finalBitmap.recycle()
      }
      dest
    }

  // -------------------- SAFE CUSTOM THEME JSON IMPORT --------------------

  fun parseAndValidateThemeJson(rawJson: String): ThemeImportOutcome {
    if (rawJson.length > 32_768) {
      return ThemeImportOutcome.Invalid("Theme file is too large (max 32 KB).")
    }
    val forbiddenTokens = listOf("<script", "javascript:", "eval(", "http://", "https://", "file://")
    val lower = rawJson.lowercase()
    if (forbiddenTokens.any { lower.contains(it) }) {
      return ThemeImportOutcome.Invalid("Theme file rejected: remote URLs or script content are not permitted.")
    }

    val obj: JsonObject =
      try {
        json.parseToJsonElement(rawJson).jsonObject
      } catch (_: Throwable) {
        return ThemeImportOutcome.Invalid("Malformed JSON file. Expected a valid bookmaker_theme_v1 JSON object.")
      }

    val schema = obj["schema"]?.jsonPrimitive?.content?.trim().orEmpty()
    val version = obj["format_version"]?.jsonPrimitive?.intOrNull ?: 1
    if (schema.isNotEmpty() && schema != "bookmaker_theme_v1") {
      return ThemeImportOutcome.Invalid("Unsupported theme schema '$schema'. Expected 'bookmaker_theme_v1'.")
    }
    if (version != 1) {
      return ThemeImportOutcome.Invalid("Unsupported format_version $version. Only version 1 is supported.")
    }

    val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().take(48)
    if (name.isBlank()) {
      return ThemeImportOutcome.Invalid("Theme JSON must include a non-empty 'name'.")
    }

    val bgHex = normalizeHexColor(obj["background_hex"]?.jsonPrimitive?.content)
      ?: return ThemeImportOutcome.Invalid("Invalid or missing 'background_hex' (use #RRGGBB).")
    val surfaceHex = normalizeHexColor(obj["surface_hex"]?.jsonPrimitive?.content) ?: bgHex
    val textHex = normalizeHexColor(obj["text_hex"]?.jsonPrimitive?.content)
      ?: return ThemeImportOutcome.Invalid("Invalid or missing 'text_hex' (use #RRGGBB).")
    val headingHex = normalizeHexColor(obj["heading_hex"]?.jsonPrimitive?.content) ?: textHex
    val accentHex = normalizeHexColor(obj["accent_hex"]?.jsonPrimitive?.content)
      ?: return ThemeImportOutcome.Invalid("Invalid or missing 'accent_hex' (use #RRGGBB).")

    val patternRaw = obj["pattern"]?.jsonPrimitive?.content?.trim()?.uppercase()
    val pattern =
      BookBackgroundPattern.entries.firstOrNull { it.name == patternRaw }
        ?: BookBackgroundPattern.SOLID

    val warnings = mutableListOf<String>()
    if (pattern == BookBackgroundPattern.CUSTOM_IMAGE) {
      warnings += "Custom background pattern defaulted to Solid Paper for safety; attach background images inside Book Design."
    }

    val safePattern =
      if (pattern == BookBackgroundPattern.CUSTOM_IMAGE) BookBackgroundPattern.SOLID else pattern

    val description =
      obj["description"]?.jsonPrimitive?.content?.trim()?.take(140).orEmpty()
        .ifBlank { "Imported custom book theme" }
    val category =
      obj["category"]?.jsonPrimitive?.content?.trim()?.take(24).orEmpty()
        .ifBlank { "Imported" }
    val headingStyle =
      obj["heading_font_style"]?.jsonPrimitive?.content?.trim()?.uppercase()
        ?.takeIf { it in setOf("SERIF", "SANS", "TYPEWRITER") } ?: "SERIF"
    val bodyStyle =
      obj["body_font_style"]?.jsonPrimitive?.content?.trim()?.uppercase()
        ?.takeIf { it in setOf("SERIF", "SANS", "TYPEWRITER") } ?: "SERIF"

    val spec =
      BookThemeSpec(
        id = "custom_${UUID.randomUUID().toString().take(8)}",
        name = name,
        description = description,
        category = category,
        backgroundHex = bgHex,
        surfaceHex = surfaceHex,
        textHex = textHex,
        headingHex = headingHex,
        accentHex = accentHex,
        pattern = safePattern,
        headingFontStyle = headingStyle,
        bodyFontStyle = bodyStyle,
        isCustomImported = true,
        licenseNote = "User-imported JSON theme",
      )
    return ThemeImportOutcome.Valid(spec, warnings)
  }

  suspend fun importThemeFromUri(uri: Uri): ThemeImportOutcome =
    withContext(Dispatchers.IO) {
      if (com.example.security.UriBoundaryValidator.isPrivateInternalFileUri(appContext, uri)) {
        return@withContext ThemeImportOutcome.Invalid("Access to internal app files is blocked.")
      }
      val text =
        try {
          appContext.contentResolver.openInputStream(uri)?.use { input ->
            com.example.security.OfficeArchiveSecurity.readStreamWithLimit(
              input,
              32_768L,
              "theme file",
            ).toString(Charsets.UTF_8)
          }
        } catch (_: com.example.security.OfficeArchiveSecurity.UnsafeArchiveException) {
          return@withContext ThemeImportOutcome.Invalid("Theme file exceeds 32 KB limit.")
        } catch (_: Throwable) {
          null
        }
          ?: return@withContext ThemeImportOutcome.Invalid("Could not read the selected JSON file.")
      parseAndValidateThemeJson(text)
    }

  suspend fun listImportedThemes(): List<BookThemeSpec> =
    withContext(Dispatchers.IO) {
      if (!importedThemesFile.exists()) return@withContext emptyList()
      runCatching {
        json.decodeFromString<List<BookThemeSpec>>(importedThemesFile.readText())
      }.getOrDefault(emptyList())
    }

  suspend fun saveImportedTheme(spec: BookThemeSpec): List<BookThemeSpec> =
    withContext(Dispatchers.IO) {
      val existing = listImportedThemes().filterNot { it.id == spec.id }
      val next = listOf(spec.copy(isCustomImported = true)) + existing
      writeAtomically(importedThemesFile, json.encodeToString(next))
      next
    }

  suspend fun deleteImportedTheme(themeId: String): List<BookThemeSpec> =
    withContext(Dispatchers.IO) {
      val next = listImportedThemes().filterNot { it.id == themeId }
      writeAtomically(importedThemesFile, json.encodeToString(next))
      next
    }

  // -------------------- CUSTOM FONT (.TTF / .OTF) IMPORT --------------------

  fun validateFontBytes(bytes: ByteArray, fileName: String): String? {
    if (bytes.size < 64) return "Font file is empty or corrupted."
    if (bytes.size > 18 * 1024 * 1024) return "Font file is too large (max 18 MB)."
    val b0 = bytes[0].toInt() and 0xFF
    val b1 = bytes[1].toInt() and 0xFF
    val b2 = bytes[2].toInt() and 0xFF
    val b3 = bytes[3].toInt() and 0xFF
    val isTtfSfnt = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00)
    val isTrue = (b0 == 't'.code && b1 == 'r'.code && b2 == 'u'.code && b3 == 'e'.code)
    val isOtfCff = (b0 == 'O'.code && b1 == 'T'.code && b2 == 'T'.code && b3 == 'O'.code)
    val isTtc = (b0 == 't'.code && b1 == 't'.code && b2 == 'c'.code && b3 == 'f'.code)
    if (!isTtfSfnt && !isTrue && !isOtfCff && !isTtc) {
      return "'$fileName' is not a valid TrueType (.ttf) or OpenType (.otf) font file."
    }
    return null
  }

  suspend fun importFontFromUri(uri: Uri): FontImportOutcome =
    withContext(Dispatchers.IO) {
      if (com.example.security.UriBoundaryValidator.isPrivateInternalFileUri(appContext, uri)) {
        return@withContext FontImportOutcome.Invalid("Access to internal app files is blocked.")
      }
      val displayName = resolveFileName(uri) ?: "CustomFont_${System.currentTimeMillis()}.ttf"
      val ext = displayName.substringAfterLast('.', "").lowercase()
      if (ext !in setOf("ttf", "otf")) {
        return@withContext FontImportOutcome.Invalid("Only .ttf and .otf font files are supported.")
      }
      val bytes =
        try {
          appContext.contentResolver.openInputStream(uri)?.use { stream ->
            com.example.security.OfficeArchiveSecurity.readStreamWithLimit(
              stream,
              18L * 1024L * 1024L,
              "font file",
            )
          }
        } catch (_: com.example.security.OfficeArchiveSecurity.UnsafeArchiveException) {
          return@withContext FontImportOutcome.Invalid("Font file is too large (max 18 MB).")
        } catch (_: Throwable) {
          null
        }
          ?: return@withContext FontImportOutcome.Invalid("Unable to read the selected font file.")

      val headerError = validateFontBytes(bytes, displayName)
      if (headerError != null) return@withContext FontImportOutcome.Invalid(headerError)

      val id = "font_${UUID.randomUUID().toString().take(8)}"
      val safeFile = File(fontsDir, "${id}.$ext")
      safeFile.writeBytes(bytes)

      val typefaceCheck = runCatching { Typeface.createFromFile(safeFile) }.getOrNull()
      if (typefaceCheck == null) {
        safeFile.delete()
        return@withContext FontImportOutcome.Invalid("Android could not parse '$displayName' as a valid typeface.")
      }

      val cleanTitle = displayName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim().take(40)
      val entry =
        ImportedFontEntry(
          id = id,
          displayName = cleanTitle.ifBlank { "Imported Font" },
          filePath = safeFile.absolutePath,
          format = ext.uppercase(),
          isBuiltIn = false,
        )
      val next = listOf(entry) + listImportedFonts()
      writeAtomically(importedFontsFile, json.encodeToString(next))
      FontImportOutcome.Valid(entry)
    }

  suspend fun listImportedFonts(): List<ImportedFontEntry> =
    withContext(Dispatchers.IO) {
      if (!importedFontsFile.exists()) return@withContext emptyList()
      val entries =
        runCatching { json.decodeFromString<List<ImportedFontEntry>>(importedFontsFile.readText()) }
          .getOrDefault(emptyList())
      entries.filter { File(it.filePath).exists() }
    }

  suspend fun deleteImportedFont(fontId: String): List<ImportedFontEntry> =
    withContext(Dispatchers.IO) {
      val current = listImportedFonts()
      current.firstOrNull { it.id == fontId }?.let { File(it.filePath).delete() }
      val next = current.filterNot { it.id == fontId }
      writeAtomically(importedFontsFile, json.encodeToString(next))
      next
    }

  fun resolveTypeface(fontId: String, importedFonts: List<ImportedFontEntry>): Typeface {
    return when (fontId) {
      "builtin_serif" -> Typeface.SERIF
      "builtin_sans" -> Typeface.SANS_SERIF
      "builtin_mono" -> Typeface.MONOSPACE
      "builtin_hand" ->
        runCatching {
          Typeface.createFromAsset(appContext.assets, "fonts/caveat.ttf")
        }.getOrElse { Typeface.SERIF }
      else -> {
        val custom = importedFonts.firstOrNull { it.id == fontId }
        val file = custom?.filePath?.let(::File)
        if (file != null && file.exists()) {
          runCatching { Typeface.createFromFile(file) }.getOrElse { Typeface.SERIF }
        } else {
          Typeface.SERIF
        }
      }
    }
  }

  private fun resolveFileName(uri: Uri): String? {
    runCatching {
      appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx != -1 && cursor.moveToFirst()) {
          val v = cursor.getString(idx)
          if (!v.isNullOrBlank()) return v
        }
      }
    }
    return uri.lastPathSegment
  }

  private fun normalizeHexColor(raw: String?): String? {
    val clean = raw?.trim().orEmpty()
    if (!clean.matches(Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$"))) return null
    return clean.uppercase()
  }

  private fun sanitizeId(id: String): String =
    id.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }

  private fun writeAtomically(target: File, content: String) {
    target.parentFile?.mkdirs()
    val tmp = File(target.parentFile, "${target.name}.tmp")
    tmp.writeText(content, Charsets.UTF_8)
    if (!tmp.renameTo(target)) {
      tmp.copyTo(target, overwrite = true)
      tmp.delete()
    }
  }
}
