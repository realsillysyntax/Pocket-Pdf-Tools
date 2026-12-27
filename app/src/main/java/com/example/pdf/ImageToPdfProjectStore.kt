package com.example.pdf

import android.content.Context
import android.net.Uri
import com.example.security.UriBoundaryValidator
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ImageProjectItemRecord(
  val id: String,
  val localImagePath: String,
  val displayName: String,
  val filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
  val rotationDegrees: Int = 0,
  val adjustments: ImageAdjustments = ImageAdjustments(),
  val cropRect: ImageCropRect = ImageCropRect(),
)

@Serializable
data class ImageProjectSettingsRecord(
  val fileName: String,
  val passwordEnabled: Boolean = false,
  val password: String = "",
  val whiteMargins: Boolean = true,
  val compression: CompressionQuality = CompressionQuality.MEDIUM,
  val pageSize: PdfPageSizeOption = PdfPageSizeOption.A4,
  val orientation: PdfOrientationOption = PdfOrientationOption.AUTO,
  val scaleMode: ImageScaleMode = ImageScaleMode.FIT,
)

@Serializable
data class ImageProjectRecord(
  val projectId: String,
  val managedPdfId: Long,
  val pdfFilePath: String,
  val createdAtMs: Long,
  val updatedAtMs: Long,
  val items: List<ImageProjectItemRecord>,
  val settings: ImageProjectSettingsRecord,
)

@Serializable
private data class ImageProjectIndex(
  val projects: List<ImageProjectRecord> = emptyList(),
)

/**
 * Persistent project store for Image-to-PDF documents.
 * Copies source images into app-private storage (`filesDir/image_projects/<projectId>/`)
 * so temporary Photo Picker URIs never expire and any Image-to-PDF document can be reopened
 * later in ImageToPdfStudioScreen with non-destructive crops, rotations, filters, and order.
 */
class ImageToPdfProjectStore(private val context: Context) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
  }
  private val mutex = Mutex()
  private val rootDir: File
    get() = File(context.filesDir, "image_projects").apply { mkdirs() }
  private val indexFile: File
    get() = File(rootDir, "index.json")

  suspend fun saveOrUpdateProject(
    projectId: String? = null,
    managedPdfId: Long,
    pdfFilePath: String,
    items: List<EditablePdfImage>,
    settings: ImageToPdfSettings,
  ): ImageProjectRecord =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val index = readIndexUnlocked().projects.toMutableList()
        val resolvedId = projectId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val projectDir = File(rootDir, resolvedId).apply { mkdirs() }
        val now = System.currentTimeMillis()
        val existingCreatedAt = index.firstOrNull { it.projectId == resolvedId }?.createdAtMs ?: now

        val persistedItems =
          items.mapIndexedNotNull { idx, item ->
            val persistedFile = copyImageIntoProjectDir(item.uri, projectDir, item.id, idx)
              ?: return@mapIndexedNotNull null
            ImageProjectItemRecord(
              id = item.id,
              localImagePath = persistedFile.absolutePath,
              displayName = item.displayName,
              filter = item.filter,
              rotationDegrees = ((item.rotationDegrees % 360) + 360) % 360,
              adjustments = item.adjustments,
              cropRect = item.cropRect.normalized(),
            )
          }

        val referencedPaths = persistedItems.map { it.localImagePath }.toSet()
        projectDir.listFiles()?.forEach { child ->
          if (child.isFile && child.absolutePath !in referencedPaths) {
            child.delete()
          }
        }

        val record =
          ImageProjectRecord(
            projectId = resolvedId,
            managedPdfId = managedPdfId,
            pdfFilePath = pdfFilePath,
            createdAtMs = existingCreatedAt,
            updatedAtMs = now,
            items = persistedItems,
            settings =
              ImageProjectSettingsRecord(
                fileName = settings.fileName,
                passwordEnabled = settings.passwordEnabled,
                password = "", // Never persist plaintext PDF passwords on disk
                whiteMargins = settings.whiteMargins,
                compression = settings.compression,
                pageSize = settings.pageSize,
                orientation = settings.orientation,
                scaleMode = settings.scaleMode,
              ),
          )

        index.removeAll { it.projectId == resolvedId || it.pdfFilePath == pdfFilePath }
        index.add(0, record)
        writeIndexUnlocked(ImageProjectIndex(index))
        record
      }
    }

  suspend fun findProjectForPdf(managedPdfId: Long?, pdfFilePath: String?): ImageProjectRecord? =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val projects = readIndexUnlocked().projects
        val byPath = pdfFilePath?.let { path -> projects.firstOrNull { it.pdfFilePath == path } }
        val found = byPath ?: managedPdfId?.let { id -> projects.firstOrNull { it.managedPdfId == id } }
        found?.takeIf { rec -> rec.items.any { File(it.localImagePath).exists() } }
      }
    }

  suspend fun findProjectById(projectId: String): ImageProjectRecord? =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        readIndexUnlocked().projects.firstOrNull { it.projectId == projectId }
          ?.takeIf { rec -> rec.items.any { File(it.localImagePath).exists() } }
      }
    }

  suspend fun updateLinkedPdfReference(
    oldFilePath: String,
    newFilePath: String,
    newDisplayFileName: String? = null,
    newPdfId: Long? = null,
  ) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val list = readIndexUnlocked().projects.toMutableList()
        val idx = list.indexOfFirst { it.pdfFilePath == oldFilePath }
        if (idx >= 0) {
          val cur = list[idx]
          list[idx] =
            cur.copy(
              pdfFilePath = newFilePath,
              managedPdfId = newPdfId ?: cur.managedPdfId,
              updatedAtMs = System.currentTimeMillis(),
              settings =
                if (!newDisplayFileName.isNullOrBlank()) {
                  cur.settings.copy(fileName = newDisplayFileName.removeSuffix(".pdf"))
                } else {
                  cur.settings
                },
            )
          writeIndexUnlocked(ImageProjectIndex(list))
        }
      }
    }

  suspend fun deleteProjectForPdf(pdfFilePath: String) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val list = readIndexUnlocked().projects.toMutableList()
        val removed = list.filter { it.pdfFilePath == pdfFilePath }
        if (removed.isNotEmpty()) {
          list.removeAll { it.pdfFilePath == pdfFilePath }
          writeIndexUnlocked(ImageProjectIndex(list))
          removed.forEach { File(rootDir, it.projectId).deleteRecursively() }
        }
      }
    }

  fun toEditableImages(record: ImageProjectRecord): List<EditablePdfImage> =
    record.items.mapNotNull { rec ->
      val f = File(rec.localImagePath)
      if (!f.exists()) return@mapNotNull null
      EditablePdfImage(
        id = rec.id,
        uri = Uri.fromFile(f),
        displayName = rec.displayName,
        filter = rec.filter,
        rotationDegrees = rec.rotationDegrees,
        adjustments = rec.adjustments,
        cropRect = rec.cropRect.normalized(),
      )
    }

  fun toSettings(record: ImageProjectRecord): ImageToPdfSettings =
    ImageToPdfSettings(
      fileName = record.settings.fileName,
      passwordEnabled = record.settings.passwordEnabled,
      password = record.settings.password,
      whiteMargins = record.settings.whiteMargins,
      compression = record.settings.compression,
      pageSize = record.settings.pageSize,
      orientation = record.settings.orientation,
      scaleMode = record.settings.scaleMode,
    )

  private fun copyImageIntoProjectDir(
    uri: Uri,
    projectDir: File,
    itemId: String,
    index: Int,
  ): File? {
    val appCtx = context.applicationContext
    UriBoundaryValidator.requireSafeUriOrAllowedInternalSubDir(
      context = appCtx,
      uri = uri,
      allowedInternalDirs =
        listOf(
          projectDir,
          File(appCtx.filesDir, "image_projects"),
          File(appCtx.filesDir, "ocr_projects"),
          File(appCtx.cacheDir, "studio_scans"),
          File(appCtx.cacheDir, "scans"),
        ),
    )
    if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
      val src = File(uri.path!!)
      if (src.exists() && UriBoundaryValidator.isWithinDirectory(src, projectDir)) {
        return src
      }
    }
    val safeTag = itemId.replace(Regex("[^A-Za-z0-9_-]"), "").take(10).ifBlank { "item" }
    val dest = File(projectDir, "img_${index}_${safeTag}_${UUID.randomUUID().toString().take(6)}.img")
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        dest.outputStream().use { out -> input.copyTo(out) }
      }
      if (dest.exists() && dest.length() > 0L) dest else {
        dest.delete()
        null
      }
    }.getOrNull()
  }

  private fun readIndexUnlocked(): ImageProjectIndex {
    if (!indexFile.exists()) return ImageProjectIndex()
    val decoded =
      runCatching {
        json.decodeFromString(ImageProjectIndex.serializer(), indexFile.readText())
      }.getOrDefault(ImageProjectIndex())
    if (decoded.projects.any { it.settings.password.isNotEmpty() }) {
      val scrubbed =
        ImageProjectIndex(
          projects =
            decoded.projects.map { rec ->
              if (rec.settings.password.isEmpty()) rec
              else rec.copy(settings = rec.settings.copy(password = ""))
            }
        )
      runCatching { writeIndexUnlocked(scrubbed) }
      return scrubbed
    }
    return decoded
  }

  private fun writeIndexUnlocked(index: ImageProjectIndex) {
    rootDir.mkdirs()
    val tmp = File(rootDir, "index.json.tmp")
    tmp.writeText(json.encodeToString(index))
    if (!tmp.renameTo(indexFile)) {
      tmp.copyTo(indexFile, overwrite = true)
      tmp.delete()
    }
  }
}
