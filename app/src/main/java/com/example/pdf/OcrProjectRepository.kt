package com.example.pdf

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class OcrProject(
  val id: String,
  val title: String,
  val text: String,
  val languageCode: String = "en",
  val detectedLanguage: String = "English",
  val usedOnline: Boolean = false,
  val ocrModeName: String = OcrMode.AUTO.name,
  val imageFilePaths: List<String> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Local private storage for Photo-to-Text OCR projects.
 * Copies selected source photos into app-private project storage so edits and reopened projects
 * remain durable without modifying or overwriting the user's original gallery images.
 */
class OcrProjectRepository(private val context: Context) {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
  }

  private val projectsRootDir: File
    get() = File(context.filesDir, "ocr_projects").apply { if (!exists()) mkdirs() }

  suspend fun listProjects(): List<OcrProject> =
    withContext(Dispatchers.IO) {
      val root = projectsRootDir
      val dirs = root.listFiles { f -> f.isDirectory } ?: return@withContext emptyList()
      dirs
        .mapNotNull { dir ->
          val manifest = File(dir, "project.json")
          if (!manifest.exists()) return@mapNotNull null
          runCatching { json.decodeFromString<OcrProject>(manifest.readText(Charsets.UTF_8)) }
            .getOrNull()
        }
        .sortedByDescending { it.updatedAtMs }
    }

  suspend fun getProject(projectId: String): OcrProject? =
    withContext(Dispatchers.IO) {
      val manifest = File(File(projectsRootDir, sanitizeId(projectId)), "project.json")
      if (!manifest.exists()) return@withContext null
      runCatching { json.decodeFromString<OcrProject>(manifest.readText(Charsets.UTF_8)) }.getOrNull()
    }

  suspend fun saveProject(
    existingId: String?,
    title: String,
    text: String,
    languageCode: String,
    detectedLanguage: String,
    usedOnline: Boolean,
    ocrModeName: String,
    sourceUris: List<Uri>,
  ): OcrProject =
    withContext(Dispatchers.IO) {
      val id = existingId?.takeIf { it.isNotBlank() }?.let(::sanitizeId) ?: "ocr_${UUID.randomUUID().toString().take(10)}"
      val projectDir = File(projectsRootDir, id).apply { if (!exists()) mkdirs() }
      val imagesDir = File(projectDir, "images").apply { if (!exists()) mkdirs() }

      val previous = getProject(id)
      val now = System.currentTimeMillis()

      val persistedPaths =
        sourceUris.mapIndexedNotNull { index, uri ->
          copyUriToPrivateImagesDir(uri = uri, imagesDir = imagesDir, index = index)
        }

      // Clean up stale images that were removed from this project
      val keepSet = persistedPaths.toSet()
      imagesDir.listFiles()?.forEach { file ->
        if (file.absolutePath !in keepSet) {
          file.delete()
        }
      }

      val cleanTitle = title.trim().ifBlank { "OCR Note ${id.takeLast(4)}" }
      val project =
        OcrProject(
          id = id,
          title = cleanTitle,
          text = text,
          languageCode = languageCode,
          detectedLanguage = detectedLanguage,
          usedOnline = usedOnline,
          ocrModeName = ocrModeName,
          imageFilePaths = persistedPaths,
          createdAtMs = previous?.createdAtMs ?: now,
          updatedAtMs = now,
        )

      val manifest = File(projectDir, "project.json")
      val tmpManifest = File(projectDir, "project.json.tmp")
      tmpManifest.writeText(json.encodeToString(project), Charsets.UTF_8)
      if (!tmpManifest.renameTo(manifest)) {
        manifest.writeText(tmpManifest.readText(Charsets.UTF_8), Charsets.UTF_8)
        tmpManifest.delete()
      }
      project
    }

  suspend fun deleteProject(projectId: String): Boolean =
    withContext(Dispatchers.IO) {
      val dir = File(projectsRootDir, sanitizeId(projectId))
      if (!dir.exists()) return@withContext false
      dir.deleteRecursively()
    }

  private fun copyUriToPrivateImagesDir(
    uri: Uri,
    imagesDir: File,
    index: Int,
  ): String? {
    // Already stored in this project's private images directory
    if (uri.scheme == "file") {
      val existing = uri.path?.let(::File)
      if (existing != null && existing.exists() && existing.parentFile?.absolutePath == imagesDir.absolutePath) {
        return existing.absolutePath
      }
    }

    val destFile = File(imagesDir, "photo_${index + 1}_${UUID.randomUUID().toString().take(6)}.img")
    val copied =
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output -> input.copyTo(output) }
          true
        } ?: false
      }.getOrDefault(false)

    if (copied && destFile.exists() && destFile.length() > 0L) {
      return destFile.absolutePath
    }

    if (uri.scheme == "file") {
      val srcFile = uri.path?.let(::File)
      if (srcFile != null && srcFile.exists()) {
        runCatching {
          srcFile.copyTo(destFile, overwrite = true)
          return destFile.absolutePath
        }
      }
    }
    destFile.delete()
    return null
  }

  private fun sanitizeId(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9_-]"), "_")
}
