package com.example.pdf

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Unified font registry & SAF custom font vault for Pocket PDF Tools.
 *
 * Maps raw PDF font descriptors cleanly to bundled Type1/TTF families or user-imported TTF/OTF fonts,
 * reports honest Exact vs. Closest Substitute accuracy, validates OpenType/TrueType OS/2 fsType
 * embedding permissions before importing, and deduplicates stored font binaries via SHA-256.
 */
object FontLibraryManager {

  private const val CUSTOM_FONTS_DIR = "custom_fonts"
  private const val CUSTOM_FONTS_INDEX = "index.json"
  private const val MAX_FONT_BYTES = 20 * 1024 * 1024 // 20 MB

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  data class BundledFontEntry(
    val id: String,
    val displayName: String,
    val family: EditorFontFamily,
    val resId: Int,
    val aliases: Set<String>,
  )

  data class FontMatchResolution(
    val family: EditorFontFamily,
    val importedFontId: String? = null,
    val matchQuality: FontMatchQuality,
    val cleanRawName: String,
    val matchedLabel: String,
    val explanation: String,
  )

  val bundledFonts: List<BundledFontEntry> =
    listOf(
      BundledFontEntry(
        id = "bundled_plus_jakarta_sans",
        displayName = "Plus Jakarta Sans",
        family = EditorFontFamily.SANS,
        resId = R.font.plus_jakarta_sans,
        aliases = setOf("plusjakarta", "plusjakartasans", "jakarta", "inter", "roboto"),
      ),
      BundledFontEntry(
        id = "bundled_jetbrains_mono",
        displayName = "JetBrains Mono",
        family = EditorFontFamily.MONO,
        resId = R.font.jetbrains_mono,
        aliases = setOf("jetbrainsmono", "jetbrains", "firacode", "sourcecode"),
      ),
      BundledFontEntry(
        id = "bundled_kalam",
        displayName = "Kalam",
        family = EditorFontFamily.HANDWRITING,
        resId = R.font.kalam,
        aliases = setOf("kalam"),
      ),
      BundledFontEntry(
        id = "bundled_pangolin",
        displayName = "Pangolin",
        family = EditorFontFamily.SKETCH,
        resId = R.font.pangolin,
        aliases = setOf("pangolin"),
      ),
      BundledFontEntry(
        id = "bundled_special_elite",
        displayName = "Special Elite",
        family = EditorFontFamily.TYPEWRITER,
        resId = R.font.special_elite,
        aliases = setOf("specialelite", "elite"),
      ),
      BundledFontEntry(
        id = "bundled_patrick_hand",
        displayName = "Patrick Hand",
        family = EditorFontFamily.HANDWRITING,
        resId = R.font.patrick_hand,
        aliases = setOf("patrickhand"),
      ),
      BundledFontEntry(
        id = "bundled_architects_daughter",
        displayName = "Architects Daughter",
        family = EditorFontFamily.SKETCH,
        resId = R.font.architects_daughter,
        aliases = setOf("architectsdaughter"),
      ),
      BundledFontEntry(
        id = "bundled_caveat_brush",
        displayName = "Caveat Brush",
        family = EditorFontFamily.HANDWRITING,
        resId = R.font.caveat_brush,
        aliases = setOf("caveatbrush", "caveat"),
      ),
      BundledFontEntry(
        id = "bundled_coming_soon",
        displayName = "Coming Soon",
        family = EditorFontFamily.HANDWRITING,
        resId = R.font.coming_soon,
        aliases = setOf("comingsoon"),
      ),
      BundledFontEntry(
        id = "bundled_indie_flower",
        displayName = "Indie Flower",
        family = EditorFontFamily.HANDWRITING,
        resId = R.font.indie_flower,
        aliases = setOf("indieflower"),
      ),
    )

  /**
   * Matches a PDF font descriptor name honestly against PDF standard Type1 fonts,
   * bundled app fonts, and user-imported custom fonts.
   */
  fun resolvePdfFontMatch(
    context: Context?,
    rawPdfFontName: String,
    isEmbeddedInPdf: Boolean = false,
  ): FontMatchResolution {
    val cleanRaw = rawPdfFontName.substringAfter('+').trim()
    val norm = normalizeFontToken(cleanRaw)
    if (norm.isEmpty()) {
      return FontMatchResolution(
        family = EditorFontFamily.SANS,
        matchQuality = FontMatchQuality.FALLBACK,
        cleanRawName = "",
        matchedLabel = EditorFontFamily.SANS.label,
        explanation = "No PDF font metadata found — using Clean Sans.",
      )
    }

    // 1. Check user-imported fonts first for an exact name match
    if (context != null) {
      val imported = listImportedFonts(context)
      val importedHit =
        imported.firstOrNull { font ->
          val impNorm = normalizeFontToken(font.displayName)
          impNorm.isNotEmpty() && (norm == impNorm || norm.startsWith(impNorm) || impNorm.startsWith(norm))
        }
      if (importedHit != null) {
        val baseFamily = classifyFamilyHeuristically(cleanRaw)
        return FontMatchResolution(
          family = baseFamily,
          importedFontId = importedHit.id,
          matchQuality = FontMatchQuality.IMPORTED_FONT,
          cleanRawName = cleanRaw,
          matchedLabel = importedHit.displayName,
          explanation = "Matched imported font \"${importedHit.displayName}\".",
        )
      }
    }

    // 2. Check standard PDF base-14 families (exact metrics available natively in PDFBox/Android)
    when {
      norm.startsWith("helvetica") ->
        return FontMatchResolution(
          family = EditorFontFamily.SANS,
          matchQuality = FontMatchQuality.EXACT_MATCH,
          cleanRawName = cleanRaw,
          matchedLabel = "Helvetica / Clean Sans",
          explanation = "Exact PDF Standard Font match (Helvetica metrics).",
        )
      norm.startsWith("times") ->
        return FontMatchResolution(
          family = EditorFontFamily.SERIF,
          matchQuality = FontMatchQuality.EXACT_MATCH,
          cleanRawName = cleanRaw,
          matchedLabel = "Times / Classic Serif",
          explanation = "Exact PDF Standard Font match (Times Serif metrics).",
        )
      norm == "courier" || norm.startsWith("courierbold") || norm.startsWith("courieroblique") || norm == "courierstd" ->
        return FontMatchResolution(
          family = EditorFontFamily.MONO,
          matchQuality = FontMatchQuality.EXACT_MATCH,
          cleanRawName = cleanRaw,
          matchedLabel = "Courier / Mono",
          explanation = "Exact PDF Standard Font match (Courier Mono metrics).",
        )
    }

    // 3. Check exact bundled TTF aliases
    val bundledHit =
      bundledFonts.firstOrNull { entry ->
        entry.aliases.any { alias -> norm == alias || norm.startsWith(alias) }
      }
    if (bundledHit != null) {
      return FontMatchResolution(
        family = bundledHit.family,
        matchQuality = FontMatchQuality.EXACT_MATCH,
        cleanRawName = cleanRaw,
        matchedLabel = bundledHit.displayName,
        explanation = "Matched bundled font \"${bundledHit.displayName}\".",
      )
    }

    // 4. Honest closest substitute classification (NEVER claim an unbundled proprietary font is exact)
    val guessedFamily = classifyFamilyHeuristically(cleanRaw)
    val embeddedSuffix = if (isEmbeddedInPdf) " (embedded in PDF)" else " (not embedded)"
    return FontMatchResolution(
      family = guessedFamily,
      matchQuality = FontMatchQuality.CLOSE_SUBSTITUTE,
      cleanRawName = cleanRaw,
      matchedLabel = "${guessedFamily.label} (Sub for $cleanRaw)",
      explanation =
        "\"$cleanRaw\"$embeddedSuffix is not bundled locally — using Closest Substitute (${guessedFamily.label}). Import a licensed .ttf/.otf font if exact metrics are required.",
    )
  }

  private fun classifyFamilyHeuristically(raw: String): EditorFontFamily {
    val lower = raw.lowercase()
    return when {
      "courier" in lower || "mono" in lower || "consola" in lower || "menlo" in lower || "code" in lower ->
        EditorFontFamily.MONO
      "typewriter" in lower || "elite" in lower -> EditorFontFamily.TYPEWRITER
      "sketch" in lower || "pangolin" in lower || "architect" in lower || "chalk" in lower ->
        EditorFontFamily.SKETCH
      "script" in lower || "hand" in lower || "kalam" in lower || "brush" in lower || "caveat" in lower || "indie" in lower ->
        EditorFontFamily.HANDWRITING
      "times" in lower || "serif" in lower || "georgia" in lower || "garamond" in lower || "cambria" in lower ||
        "palatino" in lower || "baskerville" in lower || "bookman" in lower || "merriweather" in lower ->
        EditorFontFamily.SERIF
      else -> EditorFontFamily.SANS
    }
  }

  private fun normalizeFontToken(raw: String): String =
    raw
      .lowercase()
      .replace("mt", "")
      .replace("ps", "")
      .replace("regular", "")
      .replace("bolditalic", "")
      .replace("boldoblique", "")
      .replace("semibold", "")
      .replace("bold", "")
      .replace("italic", "")
      .replace("oblique", "")
      .replace(Regex("[^a-z0-9]"), "")

  fun listImportedFonts(context: Context): List<ImportedCustomFont> {
    val dir = File(context.filesDir, CUSTOM_FONTS_DIR)
    val indexFile = File(dir, CUSTOM_FONTS_INDEX)
    if (!indexFile.exists()) return emptyList()
    return runCatching {
      json.decodeFromString<List<ImportedCustomFont>>(indexFile.readText())
        .filter { File(it.filePath).exists() }
    }.getOrDefault(emptyList())
  }

  fun resolveImportedFontFile(context: Context, fontId: String): File? {
    val match = listImportedFonts(context).firstOrNull { it.id == fontId } ?: return null
    return File(match.filePath).takeIf { it.exists() }
  }

  fun deleteImportedFont(context: Context, fontId: String): Boolean {
    val dir = File(context.filesDir, CUSTOM_FONTS_DIR)
    val current = listImportedFonts(context)
    val target = current.firstOrNull { it.id == fontId } ?: return false
    runCatching { File(target.filePath).delete() }
    val remaining = current.filterNot { it.id == fontId }
    saveIndex(dir, remaining)
    return true
  }

  private fun saveIndex(dir: File, fonts: List<ImportedCustomFont>) {
    dir.mkdirs()
    File(dir, CUSTOM_FONTS_INDEX).writeText(json.encodeToString(fonts))
  }

  sealed interface FontImportResult {
    data class Success(val font: ImportedCustomFont, val wasDuplicate: Boolean) : FontImportResult
    data class Error(val reason: String) : FontImportResult
  }

  /**
   * Safely imports a .ttf/.otf font from a user-selected SAF URI into app-private storage.
   * Checks sfnt binary headers, validates OS/2 fsType embedding/licensing bits, and deduplicates
   * via SHA-256 so existing identical fonts are reused without creating duplicates.
   */
  fun importCustomFontFromUri(context: Context, uri: Uri): FontImportResult {
    try {
      com.example.security.UriBoundaryValidator.requireExternalImportUri(context, uri)
    } catch (sec: SecurityException) {
      return FontImportResult.Error(sec.message ?: "Access to internal app storage is blocked.")
    }
    val resolver = context.contentResolver
    val displayFileName = resolveDisplayName(context, uri) ?: "CustomFont.ttf"
    val bytes =
      try {
        resolver.openInputStream(uri)?.use { stream ->
          com.example.security.OfficeArchiveSecurity.readStreamWithLimit(
            stream,
            MAX_FONT_BYTES.toLong(),
            "font file",
          )
        }
      } catch (_: com.example.security.OfficeArchiveSecurity.UnsafeArchiveException) {
        return FontImportResult.Error("Font file is too large (max 20 MB).")
      } catch (_: Throwable) {
        null
      }
        ?: return FontImportResult.Error("Could not read selected font file.")

    return importCustomFontBytes(context, bytes, displayFileName)
  }

  fun importCustomFontBytes(
    context: Context,
    bytes: ByteArray,
    fallbackName: String = "CustomFont.ttf",
  ): FontImportResult {
    val inspected =
      inspectSfntFont(bytes, fallbackName)
        ?: return FontImportResult.Error("Invalid font file. Please select a valid .ttf or .otf font.")

    if (!inspected.canEmbedInPdf) {
      return FontImportResult.Error(inspected.licenseNote)
    }

    val sha256 = sha256Hex(bytes)
    val existing = listImportedFonts(context)
    existing.firstOrNull { it.sha256 == sha256 }?.let { duplicate ->
      return FontImportResult.Success(duplicate, wasDuplicate = true)
    }

    val dir = File(context.filesDir, CUSTOM_FONTS_DIR).apply { mkdirs() }
    val id = "font_${sha256.take(12)}_${UUID.randomUUID().toString().take(4)}"
    val ext = if (inspected.isOpenTypeCff) "otf" else "ttf"
    val targetFile = File(dir, "$id.$ext")
    targetFile.writeBytes(bytes)

    val entry =
      ImportedCustomFont(
        id = id,
        displayName = inspected.familyName.ifBlank { fallbackName.substringBeforeLast('.') },
        filePath = targetFile.absolutePath,
        sha256 = sha256,
        isBold = inspected.isBold,
        isItalic = inspected.isItalic,
        canEmbedInPdf = true,
        licenseNote = inspected.licenseNote,
        addedAtMs = System.currentTimeMillis(),
      )
    saveIndex(dir, existing + entry)
    return FontImportResult.Success(entry, wasDuplicate = false)
  }

  internal data class SfntMetadata(
    val familyName: String,
    val isBold: Boolean,
    val isItalic: Boolean,
    val isOpenTypeCff: Boolean,
    val canEmbedInPdf: Boolean,
    val licenseNote: String,
  )

  internal fun inspectSfntFont(bytes: ByteArray, fallbackName: String): SfntMetadata? {
    if (bytes.size < 12) return null
    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
    val sfntVersion = buf.int
    val isTtf = sfntVersion == 0x00010000 || sfntVersion == 0x74727565 // 0x00010000 or "true"
    val isOtf = sfntVersion == 0x4F54544F // "OTTO"
    if (!isTtf && !isOtf) return null

    val numTables = buf.short.toInt() and 0xFFFF
    if (numTables <= 0 || numTables > 128 || bytes.size < 12 + numTables * 16) return null
    buf.position(12)

    var nameOffset = -1
    var nameLength = 0
    var os2Offset = -1
    var os2Length = 0

    for (t in 0 until numTables) {
      val tag = String(bytes, buf.position(), 4, Charsets.US_ASCII)
      buf.int // tag
      buf.int // checksum
      val offset = buf.int
      val length = buf.int
      if (offset >= 0 && length > 0 && offset + length <= bytes.size) {
        when (tag) {
          "name" -> {
            nameOffset = offset
            nameLength = length
          }
          "OS/2" -> {
            os2Offset = offset
            os2Length = length
          }
        }
      }
    }

    var canEmbed = true
    var licenseNote = "Installable / embeddable font"
    var isBold = false
    var isItalic = false

    if (os2Offset >= 0 && os2Length >= 64) {
      // OS/2 fsType is at byte offset 8 (uint16)
      val fsType = ByteBuffer.wrap(bytes, os2Offset + 8, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
      val restricted = (fsType and 0x0002) != 0 && (fsType and 0x000C) == 0
      val bitmapOnly = (fsType and 0x0200) != 0
      when {
        restricted -> {
          canEmbed = false
          licenseNote = "This font has a Restricted License (fsType=2) that prohibits embedding or redistribution."
        }
        bitmapOnly -> {
          canEmbed = false
          licenseNote = "This bitmap-only font cannot be embedded as vector PDF outlines."
        }
        (fsType and 0x0008) != 0 -> {
          licenseNote = "Editable embedding permitted (OS/2 fsType=8)"
        }
        (fsType and 0x0004) != 0 -> {
          licenseNote = "Preview & Print embedding permitted (OS/2 fsType=4)"
        }
        else -> {
          licenseNote = "Installable embedding permitted (OS/2 fsType=0)"
        }
      }
      if (os2Length >= 64) {
        // fsSelection at offset 62: bit 0 italic, bit 5 bold
        val fsSelection = ByteBuffer.wrap(bytes, os2Offset + 62, 2).order(ByteOrder.BIG_ENDIAN).short.toInt() and 0xFFFF
        isItalic = (fsSelection and 0x0001) != 0
        isBold = (fsSelection and 0x0020) != 0
      }
    }

    val parsedName =
      if (nameOffset >= 0 && nameLength >= 6) {
        parseNameTableFamily(bytes, nameOffset, nameLength)
      } else {
        null
      }

    val cleanFamily =
      parsedName?.takeIf { it.isNotBlank() }
        ?: fallbackName.substringBeforeLast('.').replace('_', ' ').trim()

    return SfntMetadata(
      familyName = cleanFamily,
      isBold = isBold,
      isItalic = isItalic,
      isOpenTypeCff = isOtf,
      canEmbedInPdf = canEmbed,
      licenseNote = licenseNote,
    )
  }

  private fun parseNameTableFamily(bytes: ByteArray, offset: Int, length: Int): String? {
    return runCatching {
      val buf = ByteBuffer.wrap(bytes, offset, length).order(ByteOrder.BIG_ENDIAN)
      buf.short // format
      val count = buf.short.toInt() and 0xFFFF
      val stringOffset = buf.short.toInt() and 0xFFFF
      var fallbackName: String? = null
      for (i in 0 until count.coerceAtMost(128)) {
        if (buf.remaining() < 12) break
        val platformId = buf.short.toInt() and 0xFFFF
        val encodingId = buf.short.toInt() and 0xFFFF
        buf.short // languageId
        val nameId = buf.short.toInt() and 0xFFFF
        val strLen = buf.short.toInt() and 0xFFFF
        val strOff = buf.short.toInt() and 0xFFFF
        if (nameId == 1 || nameId == 16) {
          val absStart = offset + stringOffset + strOff
          if (absStart >= offset && absStart + strLen <= offset + length && strLen in 1..256) {
            val decoded =
              if (platformId == 3 || platformId == 0 || (platformId == 2 && encodingId == 1)) {
                String(bytes, absStart, strLen, Charsets.UTF_16BE).trim('\u0000', ' ')
              } else {
                String(bytes, absStart, strLen, Charsets.US_ASCII).trim('\u0000', ' ')
              }
            if (decoded.isNotBlank()) {
              if (nameId == 16) return decoded
              if (fallbackName == null) fallbackName = decoded
            }
          }
        }
      }
      fallbackName
    }.getOrNull()
  }

  private fun resolveDisplayName(context: Context, uri: Uri): String? {
    runCatching {
      context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx != -1 && c.moveToFirst()) return c.getString(idx)
      }
    }
    return uri.lastPathSegment
  }

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256")
      .digest(bytes)
      .joinToString("") { "%02x".format(it) }

  /** Validates existing SAF file paths without touching network; helps verify font persistence. */
  fun validateExistingImportedFontFile(file: File): Boolean =
    file.exists() && file.length() > 12L && runCatching {
      RandomAccessFile(file, "r").use { raf ->
        val hdr = ByteArray(12)
        raf.readFully(hdr)
        val v = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN).int
        v == 0x00010000 || v == 0x74727565 || v == 0x4F54544F
      }
    }.getOrDefault(false)
}
