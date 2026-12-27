package com.example.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import com.example.bookmaker.BookProject
import com.example.data.ManagedPdfDao
import com.example.data.ManagedPdfEntity
import com.example.pdf.ImageProjectRecord
import com.example.pdf.OcrProject
import com.example.security.UriBoundaryValidator
import com.example.ui.theme.ThemeFontPrefs
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface BackupValidationResult {
  data class Valid(val manifest: BackupManifest, val archiveSha256: String) : BackupValidationResult

  data class Invalid(val reason: String) : BackupValidationResult
}

@Serializable
private data class BackupImageProjectIndex(
  val projects: List<ImageProjectRecord> = emptyList(),
)

/**
 * Builds, validates, and safely restores versioned Pocket PDF Tools backup archives.
 *
 * Security invariants:
 * - Only collects app-owned user data dirs and explicitly authorized SAF files (never caches/tokens/keys).
 * - Allowlists non-sensitive preference keys; never backs up auth, FCM, wallet, or PDF passwords.
 * - Validates ZIP path traversal, entry counts, per-entry and cumulative decompression limits,
 *   schema version, account ownership, and SHA-256 checksums before restoring anything.
 * - Stages extractions in an isolated temp folder and rolls back created/replaced files on failure.
 */
class BackupArchiveEngine(
  private val context: Context,
  private val managedPdfDao: ManagedPdfDao,
) {
  private val appContext = context.applicationContext
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
  }

  private val stagingRoot: File
    get() = File(appContext.cacheDir, "cloud_backup_staging").apply { mkdirs() }

  private val restoreStagingRoot: File
    get() = File(appContext.cacheDir, "cloud_restore_staging").apply { mkdirs() }

  suspend fun createBackupArchive(
    ownerUid: String,
    ownerEmail: String,
    settings: CloudBackupSettings,
    onProgress: (BackupOperationProgress) -> Unit = {},
  ): LocalBackupArchive =
    withContext(Dispatchers.IO) {
      onProgress(BackupOperationProgress.Collecting("Collecting supported files…"))
      val backupId = "pbk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
      val nowMs = System.currentTimeMillis()
      val dateTag = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMs))
      val archiveFile = File(stagingRoot, "PocketPDF_Backup_${dateTag}_${backupId.takeLast(6)}.zip")
      val extraTempDir = File(stagingRoot, "extra_$backupId").apply { mkdirs() }

      data class PendingEntry(
        val archivePath: String,
        val category: String,
        val relativePath: String,
        val displayName: String,
        val file: File,
        val mimeType: String,
      )

      val pending = mutableListOf<PendingEntry>()
      val includedCategories = mutableListOf<String>()
      val managedPdfRecords = mutableListOf<BackupManagedPdfRecord>()
      val seenArchivePaths = hashSetOf<String>()

      fun addPending(
        archivePath: String,
        category: String,
        relativePath: String,
        displayName: String,
        file: File,
        mimeType: String = "application/octet-stream",
      ) {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return
        val normalized = normalizeArchivePath(archivePath) ?: return
        if (!seenArchivePaths.add(normalized)) return
        if (pending.size >= CloudBackupConstants.MAX_ZIP_ENTRIES - 1) return
        if (file.length() > CloudBackupConstants.MAX_SINGLE_ENTRY_BYTES) {
          throw IllegalStateException("File '${file.name}' exceeds the 150 MB single-file backup limit.")
        }
        pending.add(
          PendingEntry(
            archivePath = normalized,
            category = category,
            relativePath = relativePath,
            displayName = displayName,
            file = file,
            mimeType = mimeType,
          )
        )
      }

      try {
        // A. User-created and saved PDF / Document library files
        if (settings.includeLibraryPdfs) {
          val dbRows = managedPdfDao.getAllPdfsSnapshot()
          val rowByPath = dbRows.associateBy { runCatching { File(it.filePath).canonicalPath }.getOrDefault(it.filePath) }
          val pdfDir = File(appContext.filesDir, "pdfs")
          val docsDir = File(appContext.filesDir, "documents")
          var addedAnyDoc = false
          listOf(pdfDir to "pdfs", docsDir to "documents").forEach { (dir, prefix) ->
            if (dir.exists()) {
              dir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(".tmp") && !it.name.startsWith(".backup_") }
                .forEach { file ->
                  val rel = file.relativeTo(dir).invariantSeparatorsPath
                  val archPath = "$prefix/$rel"
                  val canonical = runCatching { file.canonicalPath }.getOrDefault(file.path)
                  val entity = rowByPath[canonical]
                  addPending(
                    archivePath = archPath,
                    category = "pdfs",
                    relativePath = rel,
                    displayName = entity?.displayName ?: file.name,
                    file = file,
                    mimeType = entity?.mimeType ?: guessMimeType(file.name),
                  )
                  if (entity != null) {
                    managedPdfRecords.add(
                      BackupManagedPdfRecord(
                        archivePath = archPath,
                        displayName = entity.displayName,
                        pageCount = entity.pageCount,
                        fileSizeBytes = file.length(),
                        createdAtMs = entity.createdAtMs,
                        modifiedAtMs = entity.modifiedAtMs,
                        mimeType = entity.mimeType,
                        documentFormat = entity.documentFormat,
                        isFavorite = entity.isFavorite,
                      )
                    )
                  }
                  addedAnyDoc = true
                }
            }
          }
          if (addedAnyDoc) includedCategories.add("library_documents")
        }

        // B. Book Maker drafts, chapters, formatting, images, themes & imported fonts
        if (settings.includeBookMaker) {
          val bookDir = File(appContext.filesDir, "book_maker")
          if (bookDir.exists()) {
            var added = false
            bookDir.walkTopDown()
              .filter { it.isFile && !it.name.endsWith(".tmp") }
              .forEach { file ->
                val rel = file.relativeTo(bookDir).invariantSeparatorsPath
                addPending(
                  archivePath = "book_maker/$rel",
                  category = "book_maker",
                  relativePath = rel,
                  displayName = file.name,
                  file = file,
                  mimeType = guessMimeType(file.name),
                )
                added = true
              }
            if (added) includedCategories.add("book_maker")
          }
        }

        // C. Image-to-PDF persistent project data (passwords scrubbed)
        if (settings.includeImageProjects) {
          val imgDir = File(appContext.filesDir, "image_projects")
          if (imgDir.exists()) {
            var added = false
            imgDir.walkTopDown()
              .filter { it.isFile && !it.name.endsWith(".tmp") }
              .forEach { file ->
                val rel = file.relativeTo(imgDir).invariantSeparatorsPath
                val fileToPack =
                  if (rel == "index.json") {
                    scrubImageProjectPasswords(file, File(extraTempDir, "image_projects_index.json"))
                  } else {
                    file
                  }
                addPending(
                  archivePath = "image_projects/$rel",
                  category = "image_projects",
                  relativePath = rel,
                  displayName = file.name,
                  file = fileToPack,
                  mimeType = guessMimeType(file.name),
                )
                added = true
              }
            if (added) includedCategories.add("image_projects")
          }
        }

        // D. Photo OCR persistent projects
        if (settings.includeOcrProjects) {
          val ocrDir = File(appContext.filesDir, "ocr_projects")
          if (ocrDir.exists()) {
            var added = false
            ocrDir.walkTopDown()
              .filter { it.isFile && !it.name.endsWith(".tmp") }
              .forEach { file ->
                val rel = file.relativeTo(ocrDir).invariantSeparatorsPath
                addPending(
                  archivePath = "ocr_projects/$rel",
                  category = "ocr_projects",
                  relativePath = rel,
                  displayName = file.name,
                  file = file,
                  mimeType = guessMimeType(file.name),
                )
                added = true
              }
            if (added) includedCategories.add("ocr_projects")
          }
        }

        // E. Saved Signatures
        if (settings.includeSignatures) {
          val sigDir = File(appContext.filesDir, "saved_signatures")
          if (sigDir.exists()) {
            var added = false
            sigDir.walkTopDown()
              .filter { it.isFile && !it.name.endsWith(".tmp") }
              .forEach { file ->
                val rel = file.relativeTo(sigDir).invariantSeparatorsPath
                addPending(
                  archivePath = "signatures/$rel",
                  category = "signatures",
                  relativePath = rel,
                  displayName = file.name,
                  file = file,
                  mimeType = guessMimeType(file.name),
                )
                added = true
              }
            if (added) includedCategories.add("signatures")
          }
        }

        // F. Non-sensitive App Preferences + custom fonts & theme wallpaper
        var bgArchivePath: String? = null
        val prefsSnapshot =
          if (settings.includePreferences) {
            includedCategories.add("preferences")
            val customFontsDir = File(appContext.filesDir, "custom_fonts")
            if (customFontsDir.exists()) {
              customFontsDir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(".tmp") }
                .forEach { file ->
                  val rel = file.relativeTo(customFontsDir).invariantSeparatorsPath
                  addPending(
                    archivePath = "fonts/$rel",
                    category = "fonts",
                    relativePath = rel,
                    displayName = file.name,
                    file = file,
                    mimeType = guessMimeType(file.name),
                  )
                }
            }
            val bgDir = File(appContext.filesDir, "theme_backgrounds")
            val activeBg = ThemeFontPrefs.backgroundConfig.value.customImagePath
            if (!activeBg.isNullOrBlank()) {
              val bgFile = File(activeBg)
              if (bgFile.exists() && UriBoundaryValidator.isWithinDirectory(bgFile, bgDir)) {
                val rel = bgFile.name
                bgArchivePath = "wallpapers/$rel"
                addPending(
                  archivePath = bgArchivePath!!,
                  category = "wallpapers",
                  relativePath = rel,
                  displayName = bgFile.name,
                  file = bgFile,
                  mimeType = guessMimeType(bgFile.name),
                )
              }
            }
            collectAllowlistedPreferences(bgArchivePath)
          } else {
            BackupPreferencesSnapshot()
          }

        // G. Explicitly user-selected SAF files (never silently scans device)
        if (settings.selectedExtraFiles.isNotEmpty()) {
          var addedExtra = false
          settings.selectedExtraFiles.forEachIndexed { idx, extra ->
            val uri = runCatching { Uri.parse(extra.uriString) }.getOrNull() ?: return@forEachIndexed
            if (UriBoundaryValidator.isPrivateInternalFileUri(appContext, uri)) {
              return@forEachIndexed
            }
            val safeName = sanitizeDisplayFileName(extra.displayName.ifBlank { "selected_$idx.bin" })
            val staged = File(extraTempDir, "${idx}_$safeName")
            val copied =
              runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                  copyWithLimit(input, staged, CloudBackupConstants.MAX_SINGLE_ENTRY_BYTES)
                } ?: false
              }.getOrDefault(false)
            if (copied && staged.exists() && staged.length() > 0L) {
              addPending(
                archivePath = "user_selected/${idx}_$safeName",
                category = "user_selected",
                relativePath = "${idx}_$safeName",
                displayName = safeName,
                file = staged,
                mimeType = extra.mimeType.ifBlank { guessMimeType(safeName) },
              )
              addedExtra = true
            }
          }
          if (addedExtra) includedCategories.add("user_selected_files")
        }

        val totalInputBytes = pending.sumOf { it.file.length() }
        if (totalInputBytes > CloudBackupConstants.MAX_TOTAL_UNCOMPRESSED_BYTES) {
          throw IllegalStateException(
            "Selected backup data (${formatBackupBytes(totalInputBytes)}) exceeds the 750 MB uncompressed limit."
          )
        }

        val entriesMetadata = mutableListOf<BackupFileEntry>()
        onProgress(BackupOperationProgress.Archiving(0))

        ZipOutputStream(BufferedOutputStream(FileOutputStream(archiveFile))).use { zos ->
          pending.forEachIndexed { index, item ->
            val sha = computeSha256(item.file)
            zos.putNextEntry(ZipEntry(item.archivePath))
            BufferedInputStream(FileInputStream(item.file)).use { input ->
              input.copyTo(zos, bufferSize = 16 * 1024)
            }
            zos.closeEntry()
            entriesMetadata.add(
              BackupFileEntry(
                archivePath = item.archivePath,
                category = item.category,
                relativePath = item.relativePath,
                displayName = item.displayName,
                sizeBytes = item.file.length(),
                sha256 = sha,
                mimeType = item.mimeType,
                modifiedAtMs = item.file.lastModified(),
              )
            )
            val pct = (((index + 1).toFloat() / pending.size.coerceAtLeast(1).toFloat()) * 90f).toInt()
            onProgress(BackupOperationProgress.Archiving(pct))
          }

          val manifest =
            BackupManifest(
              backupId = backupId,
              backupFormatVersion = CloudBackupConstants.BACKUP_FORMAT_VERSION,
              appVersionName = BuildConfig.VERSION_NAME,
              appVersionCode = BuildConfig.VERSION_CODE,
              createdAtEpochMs = nowMs,
              ownerUid = ownerUid,
              ownerEmailMasked = maskEmailForMetadata(ownerEmail),
              deviceModel = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".trim().take(64),
              deviceSdkInt = Build.VERSION.SDK_INT,
              encryptionScheme = CloudBackupConstants.ENCRYPTION_DISCLOSURE_LABEL,
              includedCategories = includedCategories,
              entries = entriesMetadata,
              managedPdfRecords = managedPdfRecords,
              preferences = prefsSnapshot,
            )

          val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)
          zos.putNextEntry(ZipEntry(CloudBackupConstants.MANIFEST_ENTRY_NAME))
          zos.write(manifestBytes)
          zos.closeEntry()
          onProgress(BackupOperationProgress.Archiving(100))
          manifest
        }

        // Compute size & SHA-256 strictly AFTER ZipOutputStream flushes and writes the central directory
        val finalManifest =
          ZipFile(archiveFile).use { zf ->
            val entry = zf.getEntry(CloudBackupConstants.MANIFEST_ENTRY_NAME)
              ?: throw IllegalStateException("Manifest missing after archive creation.")
            json.decodeFromString<BackupManifest>(zf.getInputStream(entry).bufferedReader().readText())
          }
        val sizeBytes = archiveFile.length()
        if (sizeBytes <= 0L) {
          throw IllegalStateException("Backup archive could not be finalized.")
        }
        if (sizeBytes > CloudBackupConstants.MAX_ARCHIVE_BYTES) {
          throw IllegalStateException(
            "Backup archive (${formatBackupBytes(sizeBytes)}) exceeds the 500 MB upload limit."
          )
        }

        val archiveSha = computeSha256(archiveFile)
        LocalBackupArchive(
          file = archiveFile,
          manifest = finalManifest,
          sha256 = archiveSha,
          sizeBytes = sizeBytes,
        )
      } catch (t: Throwable) {
        archiveFile.delete()
        throw t
      } finally {
        runCatching { extraTempDir.deleteRecursively() }
      }
    }

  suspend fun validateBackupArchive(
    archiveFile: File,
    expectedOwnerUid: String? = null,
    expectedArchiveSha256: String? = null,
  ): BackupValidationResult =
    withContext(Dispatchers.IO) {
      if (!archiveFile.exists() || archiveFile.length() <= 22L) {
        return@withContext BackupValidationResult.Invalid("Backup archive is missing or empty.")
      }
      if (archiveFile.length() > CloudBackupConstants.MAX_ARCHIVE_BYTES) {
        return@withContext BackupValidationResult.Invalid("Backup archive exceeds the maximum safe size (500 MB).")
      }
      val actualArchiveSha = runCatching { computeSha256(archiveFile) }.getOrNull()
        ?: return@withContext BackupValidationResult.Invalid("Could not calculate backup integrity checksum.")
      if (!expectedArchiveSha256.isNullOrBlank() &&
        !actualArchiveSha.equals(expectedArchiveSha256.trim(), ignoreCase = true)
      ) {
        return@withContext BackupValidationResult.Invalid("Backup checksum mismatch. The download may be corrupted.")
      }

      val seenEntries = hashSetOf<String>()
      var manifestBytes: ByteArray? = null
      var entryCount = 0
      var cumulativeBytes = 0L
      val actualEntryHashes = mutableMapOf<String, Pair<Long, String>>()

      try {
        ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
          var entry = zis.nextEntry
          while (entry != null) {
            entryCount++
            if (entryCount > CloudBackupConstants.MAX_ZIP_ENTRIES) {
              return@withContext BackupValidationResult.Invalid("Backup archive contains too many entries.")
            }
            val rawName = entry.name.orEmpty()
            val normalized = normalizeArchivePath(rawName)
              ?: return@withContext BackupValidationResult.Invalid("Backup archive contains an unsafe path entry.")
            if (!seenEntries.add(normalized)) {
              return@withContext BackupValidationResult.Invalid("Backup archive contains duplicate entry '$normalized'.")
            }
            if (!entry.isDirectory) {
              if (normalized == CloudBackupConstants.MANIFEST_ENTRY_NAME) {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                  val r = zis.read(buf)
                  if (r <= 0) break
                  total += r
                  if (total > MAX_MANIFEST_BYTES) {
                    return@withContext BackupValidationResult.Invalid("Backup manifest exceeds size limit.")
                  }
                  out.write(buf, 0, r)
                }
                manifestBytes = out.toByteArray()
                cumulativeBytes += total
              } else {
                val digest = MessageDigest.getInstance("SHA-256")
                val buf = ByteArray(16 * 1024)
                var entryBytes = 0L
                while (true) {
                  val r = zis.read(buf)
                  if (r <= 0) break
                  entryBytes += r
                  cumulativeBytes += r
                  if (entryBytes > CloudBackupConstants.MAX_SINGLE_ENTRY_BYTES ||
                    cumulativeBytes > CloudBackupConstants.MAX_TOTAL_UNCOMPRESSED_BYTES
                  ) {
                    return@withContext BackupValidationResult.Invalid("Backup archive exceeds safe decompression limits.")
                  }
                  digest.update(buf, 0, r)
                }
                actualEntryHashes[normalized] = entryBytes to digest.digest().toHexString()
              }
            }
            zis.closeEntry()
            entry = zis.nextEntry
          }
        }
      } catch (_: Exception) {
        return@withContext BackupValidationResult.Invalid("Backup file is corrupted or not a valid ZIP archive.")
      }

      val rawManifest = manifestBytes
        ?: return@withContext BackupValidationResult.Invalid("Backup manifest is missing from the archive.")
      val manifest =
        runCatching { json.decodeFromString<BackupManifest>(rawManifest.toString(Charsets.UTF_8)) }
          .getOrNull()
          ?: return@withContext BackupValidationResult.Invalid("Backup manifest could not be parsed.")

      if (manifest.backupFormatVersion != CloudBackupConstants.BACKUP_FORMAT_VERSION) {
        return@withContext BackupValidationResult.Invalid(
          "Unsupported backup version (${manifest.backupFormatVersion}). Update Pocket PDF Tools to restore this backup."
        )
      }
      if (manifest.backupId.isBlank() || manifest.createdAtEpochMs <= 0L) {
        return@withContext BackupValidationResult.Invalid("Backup manifest metadata is incomplete.")
      }
      if (!expectedOwnerUid.isNullOrBlank() &&
        manifest.ownerUid.isNotBlank() &&
        manifest.ownerUid != expectedOwnerUid
      ) {
        return@withContext BackupValidationResult.Invalid(
          "This backup belongs to a different Google account and cannot be restored here."
        )
      }

      // Verify every declared file entry exists and matches its SHA-256 checksum & size
      for (declared in manifest.entries) {
        val norm = normalizeArchivePath(declared.archivePath)
          ?: return@withContext BackupValidationResult.Invalid("Manifest references an invalid path.")
        val actual = actualEntryHashes[norm]
          ?: return@withContext BackupValidationResult.Invalid("Backup is missing file '${declared.displayName}'.")
        if (actual.first != declared.sizeBytes || !actual.second.equals(declared.sha256, ignoreCase = true)) {
          return@withContext BackupValidationResult.Invalid(
            "Integrity check failed for '${declared.displayName}'."
          )
        }
      }

      BackupValidationResult.Valid(manifest = manifest, archiveSha256 = actualArchiveSha)
    }

  suspend fun restoreFromArchive(
    archiveFile: File,
    expectedOwnerUid: String? = null,
    expectedArchiveSha256: String? = null,
    conflictPolicy: RestoreConflictPolicy = RestoreConflictPolicy.KEEP_EXISTING,
    backupDisplayName: String = archiveFile.name,
    onProgress: (BackupOperationProgress) -> Unit = {},
  ): RestoreSummary =
    withContext(Dispatchers.IO) {
      onProgress(BackupOperationProgress.Validating)
      val validation = validateBackupArchive(archiveFile, expectedOwnerUid, expectedArchiveSha256)
      if (validation is BackupValidationResult.Invalid) {
        throw IllegalStateException(validation.reason)
      }
      val manifest = (validation as BackupValidationResult.Valid).manifest

      val stageDir = File(restoreStagingRoot, "stage_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
      val createdFiles = mutableListOf<File>()
      val replacedBackups = mutableListOf<Pair<File, File>>() // target to backupFile
      val insertedPdfIds = mutableListOf<Long>()
      val failedEntries = mutableListOf<String>()

      var restoredPdfs = 0
      var restoredBookProjects = 0
      var restoredImageProjects = 0
      var restoredOcrProjects = 0
      var restoredSignatures = 0
      var restoredCustomFonts = 0
      var restoredExtra = 0
      var restoredPrefs = false
      var skippedDuplicates = 0
      var renamedDuplicates = 0

      try {
        // 1. Extract verified archive into isolated staging directory
        val totalEntries = manifest.entries.size.coerceAtLeast(1)
        val entryByPath = manifest.entries.associateBy { normalizeArchivePath(it.archivePath) ?: it.archivePath }
        val stagedFiles = mutableMapOf<String, File>()

        ZipFile(archiveFile).use { zip ->
          manifest.entries.forEachIndexed { idx, declared ->
            val norm = normalizeArchivePath(declared.archivePath)
              ?: throw IllegalStateException("Unsafe archive path encountered.")
            val zipEntry = zip.getEntry(declared.archivePath) ?: zip.getEntry(norm)
              ?: throw IllegalStateException("Missing archive entry: $norm")
            val dest = File(stageDir, norm)
            if (!UriBoundaryValidator.isWithinDirectory(dest, stageDir)) {
              throw SecurityException("Blocked path traversal while staging restore file.")
            }
            dest.parentFile?.mkdirs()
            zip.getInputStream(zipEntry).use { input ->
              val ok = copyWithLimit(input, dest, CloudBackupConstants.MAX_SINGLE_ENTRY_BYTES)
              if (!ok) throw IllegalStateException("Failed to extract ${declared.displayName}")
            }
            stagedFiles[norm] = dest
            val pct = (((idx + 1).toFloat() / totalEntries.toFloat()) * 45f).toInt()
            onProgress(BackupOperationProgress.Restoring(pct))
          }
        }

        // Helper for safe conflict-aware file placement with rollback tracking
        fun placeFile(
          src: File,
          targetDir: File,
          relativePath: String,
          policy: RestoreConflictPolicy,
        ): Pair<File?, Boolean> { // (placedFile, wasRenamed)
          targetDir.mkdirs()
          var target = File(targetDir, relativePath)
          if (!UriBoundaryValidator.isWithinDirectory(target, targetDir)) {
            throw SecurityException("Target restore path escapes intended folder.")
          }
          var wasRenamed = false
          if (target.exists()) {
            when (policy) {
              RestoreConflictPolicy.KEEP_EXISTING -> {
                skippedDuplicates++
                return null to false
              }
              RestoreConflictPolicy.DUPLICATE_COPY -> {
                target = generateUniqueCopyFile(target)
                renamedDuplicates++
                wasRenamed = true
              }
              RestoreConflictPolicy.REPLACE_EXISTING -> {
                val bak = File(stageDir, "bak_${UUID.randomUUID().toString().take(8)}_${target.name}")
                target.copyTo(bak, overwrite = true)
                replacedBackups.add(target to bak)
              }
            }
          } else {
            target.parentFile?.mkdirs()
            createdFiles.add(target)
          }
          target.parentFile?.mkdirs()
          src.copyTo(target, overwrite = true)
          return target to wasRenamed
        }

        val pdfMetaByPath = manifest.managedPdfRecords.associateBy {
          normalizeArchivePath(it.archivePath) ?: it.archivePath
        }
        val remappedPdfPaths = mutableMapOf<String, Pair<String, Long>>() // oldName/archPath -> (newPath, newDbId)
        val existingDbByPath = managedPdfDao.getAllPdfsSnapshot().associateBy { it.filePath }

        // 2. Restore Library PDFs, Documents & User-Selected Files
        val docEntries =
          manifest.entries.filter {
            it.category == "pdfs" || it.category == "user_selected"
          }
        docEntries.forEach { entry ->
          val norm = normalizeArchivePath(entry.archivePath) ?: return@forEach
          val staged = stagedFiles[norm] ?: return@forEach
          val targetDir =
            when {
              norm.startsWith("documents/") -> File(appContext.filesDir, "documents")
              else -> File(appContext.filesDir, "pdfs")
            }
          val rel =
            if (entry.category == "user_selected") {
              sanitizeDisplayFileName(entry.displayName)
            } else {
              entry.relativePath
            }
          val (placed, _) = placeFile(staged, targetDir, rel, conflictPolicy)
          if (placed != null) {
            val meta = pdfMetaByPath[norm]
            val existingRow = existingDbByPath[placed.absolutePath]
            val dbId =
              if (existingRow != null) {
                val updated =
                  existingRow.copy(
                    fileSizeBytes = placed.length(),
                    modifiedAtMs = maxOf(existingRow.modifiedAtMs, meta?.modifiedAtMs ?: placed.lastModified()),
                    isFavorite = existingRow.isFavorite || (meta?.isFavorite ?: false),
                  )
                managedPdfDao.updatePdf(updated)
                existingRow.id
              } else {
                val inserted =
                  managedPdfDao.insertPdf(
                    ManagedPdfEntity(
                      displayName = if (entry.category == "user_selected") placed.name else (meta?.displayName?.let {
                        if (placed.name != File(entry.relativePath).name) placed.name else it
                      } ?: placed.name),
                      filePath = placed.absolutePath,
                      pageCount = meta?.pageCount ?: 1,
                      fileSizeBytes = placed.length(),
                      createdAtMs = meta?.createdAtMs ?: System.currentTimeMillis(),
                      modifiedAtMs = meta?.modifiedAtMs ?: System.currentTimeMillis(),
                      mimeType = meta?.mimeType ?: entry.mimeType,
                      documentFormat = meta?.documentFormat ?: guessFormatName(placed.name),
                      sourceUriString = null,
                      isFavorite = meta?.isFavorite ?: false,
                      lastOpenedAtMs = System.currentTimeMillis(),
                    )
                  )
                insertedPdfIds.add(inserted)
                inserted
              }
            remappedPdfPaths[placed.name] = placed.absolutePath to dbId
            remappedPdfPaths[File(entry.relativePath).name] = placed.absolutePath to dbId
            if (entry.category == "user_selected") restoredExtra++ else restoredPdfs++
          }
        }
        onProgress(BackupOperationProgress.Restoring(60))

        // 3. Restore Book Maker projects (remap internal paths to current filesDir)
        val bookRoot = File(appContext.filesDir, "book_maker").apply { mkdirs() }
        val bookProjectIds = hashSetOf<String>()
        manifest.entries.filter { it.category == "book_maker" }.forEach { entry ->
          val norm = normalizeArchivePath(entry.archivePath) ?: return@forEach
          val staged = stagedFiles[norm] ?: return@forEach
          val (placed, _) = placeFile(staged, bookRoot, entry.relativePath, conflictPolicy)
          if (placed != null && entry.relativePath.endsWith("/project.json")) {
            val pid = entry.relativePath.substringAfter("projects/").substringBefore("/")
            if (pid.isNotBlank()) bookProjectIds.add(pid)
            runCatching { remapBookProjectPaths(placed, bookRoot) }
              .onFailure { failedEntries.add("book_maker/${entry.relativePath}") }
          }
        }
        restoredBookProjects = bookProjectIds.size

        // 4. Restore Image-to-PDF projects (remap paths & Room IDs; keep password blank)
        val imgRoot = File(appContext.filesDir, "image_projects").apply { mkdirs() }
        val imgEntries = manifest.entries.filter { it.category == "image_projects" }
        var restoredImgIndexFile: File? = null
        imgEntries.forEach { entry ->
          val norm = normalizeArchivePath(entry.archivePath) ?: return@forEach
          val staged = stagedFiles[norm] ?: return@forEach
          if (entry.relativePath == "index.json") {
            restoredImgIndexFile = staged
          } else {
            placeFile(staged, imgRoot, entry.relativePath, conflictPolicy)
          }
        }
        restoredImgIndexFile?.let { stagedIndex ->
          val count =
            runCatching { mergeImageProjectIndex(stagedIndex, imgRoot, remappedPdfPaths, conflictPolicy) }
              .getOrElse {
                failedEntries.add("image_projects/index.json")
                0
              }
          restoredImageProjects = count
        }
        onProgress(BackupOperationProgress.Restoring(78))

        // 5. Restore OCR projects
        val ocrRoot = File(appContext.filesDir, "ocr_projects").apply { mkdirs() }
        manifest.entries.filter { it.category == "ocr_projects" }.forEach { entry ->
          val norm = normalizeArchivePath(entry.archivePath) ?: return@forEach
          val staged = stagedFiles[norm] ?: return@forEach
          val (placed, _) = placeFile(staged, ocrRoot, entry.relativePath, conflictPolicy)
          if (placed != null && entry.relativePath.endsWith("/project.json")) {
            restoredOcrProjects++
            runCatching { remapOcrProjectPaths(placed, ocrRoot) }
              .onFailure { failedEntries.add("ocr_projects/${entry.relativePath}") }
          }
        }

        // 6. Restore Saved Signatures
        val sigRoot = File(appContext.filesDir, "saved_signatures").apply { mkdirs() }
        manifest.entries.filter { it.category == "signatures" }.forEach { entry ->
          val norm = normalizeArchivePath(entry.archivePath) ?: return@forEach
          val staged = stagedFiles[norm] ?: return@forEach
          val (placed, _) = placeFile(staged, sigRoot, entry.relativePath, conflictPolicy)
          if (placed != null) restoredSignatures++
        }

        // 7. Restore Custom App Fonts & Theme Wallpaper
        val fontRoot = File(appContext.filesDir, "custom_fonts").apply { mkdirs() }
        manifest.entries.filter { it.category == "fonts" }.forEach { entry ->
          val norm = normalizeArchivePath(entry.archivePath) ?: return@forEach
          val staged = stagedFiles[norm] ?: return@forEach
          val (placed, _) = placeFile(staged, fontRoot, entry.relativePath, conflictPolicy)
          if (placed != null) restoredCustomFonts++
        }
        var restoredBgPath: String? = null
        val bgArchiveKey = manifest.preferences.themeBgImageArchivePath?.let(::normalizeArchivePath)
        if (bgArchiveKey != null && bgArchiveKey in stagedFiles && bgArchiveKey in entryByPath) {
          val bgRoot = File(appContext.filesDir, "theme_backgrounds").apply { mkdirs() }
          val rel = bgArchiveKey.substringAfter("wallpapers/")
          val (placed, _) = placeFile(stagedFiles[bgArchiveKey]!!, bgRoot, rel, conflictPolicy)
          restoredBgPath = placed?.absolutePath
        }
        onProgress(BackupOperationProgress.Restoring(92))

        // 8. Restore allowlisted non-sensitive preferences
        if ("preferences" in manifest.includedCategories) {
          applyAllowlistedPreferences(manifest.preferences, restoredBgPath)
          restoredPrefs = true
        }
        onProgress(BackupOperationProgress.Restoring(100))

        RestoreSummary(
          backupName = backupDisplayName,
          restoredPdfFiles = restoredPdfs,
          restoredBookProjects = restoredBookProjects,
          restoredImageProjects = restoredImageProjects,
          restoredOcrProjects = restoredOcrProjects,
          restoredSignatures = restoredSignatures,
          restoredCustomFonts = restoredCustomFonts,
          restoredUserSelectedFiles = restoredExtra,
          restoredPreferences = restoredPrefs,
          skippedDuplicates = skippedDuplicates,
          renamedDuplicates = renamedDuplicates,
          failedEntries = failedEntries,
          rolledBack = false,
        )
      } catch (t: Throwable) {
        // Safe rollback: remove newly inserted DB rows/files and restore replaced originals
        insertedPdfIds.forEach { id -> runCatching { managedPdfDao.deletePdfById(id) } }
        createdFiles.forEach { f -> runCatching { if (f.exists()) f.delete() } }
        replacedBackups.forEach { (target, bak) ->
          runCatching { if (bak.exists()) bak.copyTo(target, overwrite = true) }
        }
        throw IllegalStateException("Restore failed and local changes were rolled back: ${t.message ?: "unknown error"}", t)
      } finally {
        runCatching { stageDir.deleteRecursively() }
      }
    }

  fun cleanupStagingFiles() {
    runCatching {
      stagingRoot.listFiles()?.forEach { f ->
        if (System.currentTimeMillis() - f.lastModified() > 60L * 60L * 1000L) {
          f.deleteRecursively()
        }
      }
      restoreStagingRoot.listFiles()?.forEach { f ->
        if (System.currentTimeMillis() - f.lastModified() > 60L * 60L * 1000L) {
          f.deleteRecursively()
        }
      }
    }
  }

  private fun collectAllowlistedPreferences(bgArchivePath: String?): BackupPreferencesSnapshot {
    val prefs = appContext.getSharedPreferences(ThemeFontPrefs.PREFS_NAME, Context.MODE_PRIVATE)
    return BackupPreferencesSnapshot(
      appLanguageCode = prefs.getString("app_language", null),
      darkModeOverride = if (prefs.contains("dark_mode_override")) prefs.getBoolean("dark_mode_override", false) else null,
      pdfReadingMode = prefs.getString("pdf_viewer_reading_mode", null),
      activeThemeId = prefs.getString("active_theme_id", null),
      unlockedThemeIds = prefs.getStringSet("unlocked_themes", emptySet()).orEmpty().sorted(),
      activeFontId = prefs.getString("active_font_id", null),
      activeCustomThemeId = prefs.getString("active_custom_theme_id", null),
      savedCustomThemesJson = prefs.getString("saved_custom_themes_json", null),
      themeBgMode = prefs.getString("theme_bg_mode", null),
      themeBgCustomColor = prefs.getString("theme_bg_custom_color", null),
      themeBgImageArchivePath = bgArchivePath,
    )
  }

  private fun applyAllowlistedPreferences(snapshot: BackupPreferencesSnapshot, restoredBgPath: String?) {
    val prefs = appContext.getSharedPreferences(ThemeFontPrefs.PREFS_NAME, Context.MODE_PRIVATE)
    val editor = prefs.edit()
    snapshot.appLanguageCode?.takeIf { it.isNotBlank() }?.let { editor.putString("app_language", it) }
    if (snapshot.darkModeOverride != null) {
      editor.putBoolean("dark_mode_override", snapshot.darkModeOverride)
    }
    snapshot.pdfReadingMode?.takeIf { it.isNotBlank() }?.let { editor.putString("pdf_viewer_reading_mode", it) }
    snapshot.activeThemeId?.takeIf { it.isNotBlank() }?.let { editor.putString("active_theme_id", it) }
    if (snapshot.unlockedThemeIds.isNotEmpty()) {
      val merged = prefs.getStringSet("unlocked_themes", emptySet()).orEmpty().toMutableSet()
      merged.addAll(snapshot.unlockedThemeIds)
      editor.putStringSet("unlocked_themes", merged)
    }
    snapshot.activeFontId?.takeIf { it.isNotBlank() }?.let { editor.putString("active_font_id", it) }
    snapshot.savedCustomThemesJson?.let { editor.putString("saved_custom_themes_json", it) }
    snapshot.activeCustomThemeId?.let { editor.putString("active_custom_theme_id", it) }
    snapshot.themeBgCustomColor?.let { editor.putString("theme_bg_custom_color", it) }
    if (restoredBgPath != null) {
      editor.putString("theme_bg_custom_image_path", restoredBgPath)
      snapshot.themeBgMode?.let { editor.putString("theme_bg_mode", it) }
    } else if (snapshot.themeBgMode != "custom_image") {
      snapshot.themeBgMode?.let { editor.putString("theme_bg_mode", it) }
    }
    editor.apply()
    ThemeFontPrefs.syncFromContext(appContext)
  }

  private fun scrubImageProjectPasswords(source: File, dest: File): File {
    val decoded =
      runCatching { json.decodeFromString<BackupImageProjectIndex>(source.readText(Charsets.UTF_8)) }
        .getOrNull() ?: return source
    val scrubbed =
      BackupImageProjectIndex(
        projects =
          decoded.projects.map {
            it.copy(settings = it.settings.copy(passwordEnabled = false, password = ""))
          }
      )
    dest.writeText(json.encodeToString(scrubbed), Charsets.UTF_8)
    return dest
  }

  private fun mergeImageProjectIndex(
    stagedIndex: File,
    imgRoot: File,
    remappedPdfs: Map<String, Pair<String, Long>>,
    conflictPolicy: RestoreConflictPolicy,
  ): Int {
    val incoming =
      runCatching { json.decodeFromString<BackupImageProjectIndex>(stagedIndex.readText(Charsets.UTF_8)) }
        .getOrDefault(BackupImageProjectIndex())
    val targetIndexFile = File(imgRoot, "index.json")
    val existing =
      if (targetIndexFile.exists()) {
        runCatching { json.decodeFromString<BackupImageProjectIndex>(targetIndexFile.readText(Charsets.UTF_8)) }
          .getOrDefault(BackupImageProjectIndex()).projects.toMutableList()
      } else {
        mutableListOf()
      }

    var mergedCount = 0
    incoming.projects.forEach { rec ->
      if (conflictPolicy == RestoreConflictPolicy.KEEP_EXISTING &&
        existing.any { it.projectId == rec.projectId }
      ) {
        return@forEach
      }
      val pdfFileName = File(rec.pdfFilePath).name
      val remappedPdf = remappedPdfs[pdfFileName]
      val remappedItems =
        rec.items.map { item ->
          val marker = "/image_projects/"
          val rel =
            if (item.localImagePath.contains(marker)) item.localImagePath.substringAfter(marker)
            else "${rec.projectId}/${File(item.localImagePath).name}"
          item.copy(localImagePath = File(imgRoot, rel).absolutePath)
        }
      val updatedRec =
        rec.copy(
          managedPdfId = remappedPdf?.second ?: rec.managedPdfId,
          pdfFilePath = remappedPdf?.first ?: File(File(appContext.filesDir, "pdfs"), pdfFileName).absolutePath,
          items = remappedItems,
          settings = rec.settings.copy(password = ""),
        )
      existing.removeAll { it.projectId == updatedRec.projectId }
      existing.add(updatedRec)
      mergedCount++
    }
    targetIndexFile.writeText(
      json.encodeToString(BackupImageProjectIndex(existing.sortedByDescending { it.updatedAtMs })),
      Charsets.UTF_8,
    )
    return mergedCount
  }

  private fun remapBookProjectPaths(projectJsonFile: File, bookRoot: File) {
    val project =
      runCatching { json.decodeFromString<BookProject>(projectJsonFile.readText(Charsets.UTF_8)) }
        .getOrNull() ?: return
    val remap: (String?) -> String? = { path ->
      when {
        path.isNullOrBlank() -> null
        path.contains("/book_maker/") -> File(bookRoot, path.substringAfter("/book_maker/")).absolutePath
        else -> path
      }
    }
    val updated =
      project.copy(
        chapters =
          project.chapters.map { ch ->
            ch.copy(blocks = ch.blocks.map { b -> b.copy(imagePath = remap(b.imagePath)) })
          },
        scannedPages =
          project.scannedPages.map { pg ->
            pg.copy(
              originalImagePath = remap(pg.originalImagePath) ?: pg.originalImagePath,
              processedImagePath = remap(pg.processedImagePath),
            )
          },
        coverConfig =
          project.coverConfig.copy(
            coverImagePath = remap(project.coverConfig.coverImagePath),
            coverBackgroundImagePath = remap(project.coverConfig.coverBackgroundImagePath),
          ),
        layoutConfig =
          project.layoutConfig.copy(
            interiorBackgroundImagePath = remap(project.layoutConfig.interiorBackgroundImagePath),
          ),
      )
    projectJsonFile.writeText(json.encodeToString(BookProject.serializer(), updated), Charsets.UTF_8)
  }

  private fun remapOcrProjectPaths(projectJsonFile: File, ocrRoot: File) {
    val project =
      runCatching { json.decodeFromString<OcrProject>(projectJsonFile.readText(Charsets.UTF_8)) }
        .getOrNull() ?: return
    val remapped =
      project.copy(
        imageFilePaths =
          project.imageFilePaths.map { p ->
            if (p.contains("/ocr_projects/")) File(ocrRoot, p.substringAfter("/ocr_projects/")).absolutePath
            else p
          }
      )
    projectJsonFile.writeText(json.encodeToString(OcrProject.serializer(), remapped), Charsets.UTF_8)
  }

  private fun generateUniqueCopyFile(original: File): File {
    val parent = original.parentFile ?: appContext.filesDir
    val base = original.nameWithoutExtension
    val ext = original.extension.let { if (it.isBlank()) "" else ".$it" }
    for (n in 1..999) {
      val candidate = File(parent, "$base (Restored $n)$ext")
      if (!candidate.exists()) return candidate
    }
    return File(parent, "$base (${UUID.randomUUID().toString().take(6)})$ext")
  }

  private fun copyWithLimit(input: java.io.InputStream, dest: File, maxBytes: Long): Boolean {
    var total = 0L
    val buf = ByteArray(16 * 1024)
    BufferedOutputStream(FileOutputStream(dest)).use { out ->
      while (true) {
        val r = input.read(buf)
        if (r <= 0) break
        total += r
        if (total > maxBytes) {
          dest.delete()
          throw IllegalStateException("File exceeds maximum safe backup size limit.")
        }
        out.write(buf, 0, r)
      }
    }
    return dest.exists()
  }

  private fun sanitizeDisplayFileName(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().take(96).ifBlank { "document.bin" }

  private fun guessMimeType(name: String): String =
    when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
      "pdf" -> "application/pdf"
      "json" -> "application/json"
      "jpg", "jpeg" -> "image/jpeg"
      "png" -> "image/png"
      "webp" -> "image/webp"
      "txt", "md" -> "text/plain"
      "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
      "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
      "ttf" -> "font/ttf"
      "otf" -> "font/otf"
      else -> "application/octet-stream"
    }

  private fun guessFormatName(name: String): String =
    when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
      "pdf" -> "PDF"
      "docx" -> "DOCX"
      "xlsx" -> "XLSX"
      "pptx" -> "PPTX"
      "txt" -> "TXT"
      "jpg", "jpeg" -> "JPG"
      "png" -> "PNG"
      else -> "PDF"
    }

  companion object {
    private const val MAX_MANIFEST_BYTES = 8L * 1024L * 1024L

    fun normalizeArchivePath(raw: String): String? {
      if (raw.isBlank() || raw.length > 512) return null
      if (raw.indexOf('\u0000') >= 0) return null
      if (raw.startsWith("/") || raw.startsWith("\\")) return null
      val unified = raw.replace('\\', '/')
      if (unified.contains(':')) return null
      val segments = unified.split('/')
      val nonTrailing = if (unified.endsWith('/')) segments.dropLast(1) else segments
      if (nonTrailing.isEmpty() || nonTrailing.any { it.isBlank() || it == ".." || it == "." }) {
        return null
      }
      val cleaned = nonTrailing.joinToString("/")
      if (cleaned.isBlank()) return null
      return cleaned
    }

    fun computeSha256(file: File): String {
      val digest = MessageDigest.getInstance("SHA-256")
      BufferedInputStream(FileInputStream(file)).use { input ->
        val buf = ByteArray(16 * 1024)
        while (true) {
          val r = input.read(buf)
          if (r <= 0) break
          digest.update(buf, 0, r)
        }
      }
      return digest.digest().toHexString()
    }

    private fun ByteArray.toHexString(): String {
      val chars = CharArray(size * 2)
      val hex = "0123456789abcdef"
      for (i in indices) {
        val v = this[i].toInt() and 0xFF
        chars[i * 2] = hex[v ushr 4]
        chars[i * 2 + 1] = hex[v and 0x0F]
      }
      return String(chars)
    }
  }
}
