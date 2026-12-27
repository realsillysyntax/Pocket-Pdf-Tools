package com.example.security

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Enforces canonical-path boundary checks on incoming URIs so external intents,
 * imports, and converters cannot read Pocket PDF's private internal directories.
 */
object UriBoundaryValidator {

  fun resolveCanonicalFile(file: File): File =
    runCatching { file.canonicalFile }.getOrElse { file.absoluteFile }

  fun isWithinDirectory(candidate: File, directory: File): Boolean {
    val candidatePath = resolveCanonicalFile(candidate).path
    val dirPath = resolveCanonicalFile(directory).path
    if (candidatePath == dirPath) return true
    val prefix = if (dirPath.endsWith(File.separator)) dirPath else "$dirPath${File.separator}"
    return candidatePath.startsWith(prefix)
  }

  private fun privateBaseDirectories(context: Context): List<File> {
    val appCtx = context.applicationContext
    val dirs = linkedSetOf<File>()
    fun addDir(dir: File?) {
      if (dir != null) dirs.add(resolveCanonicalFile(dir))
    }
    addDir(appCtx.dataDir)
    addDir(appCtx.filesDir)
    addDir(appCtx.filesDir.parentFile)
    addDir(appCtx.cacheDir)
    addDir(appCtx.noBackupFilesDir)
    addDir(appCtx.codeCacheDir)
    addDir(appCtx.getDatabasePath("boundary_probe").parentFile)
    return dirs.toList()
  }

  /**
   * Returns true if [uri] is a `file://` URI (or raw file path) whose canonical location
   * falls inside Pocket PDF's private `dataDir`, `filesDir`, `cacheDir`, `noBackupFilesDir`,
   * `codeCacheDir`, or `databases` directories.
   */
  fun isPrivateInternalFileUri(context: Context, uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase()
    if (scheme != "file" && scheme != null) return false
    val rawPath = uri.path ?: return true
    if (rawPath.isBlank()) return true
    val candidate = resolveCanonicalFile(File(rawPath))
    return privateBaseDirectories(context).any { base -> isWithinDirectory(candidate, base) }
  }

  /**
   * Returns true when an incoming external `content://` URI targets Pocket PDF's own
   * non-exported FileProvider (outside of an explicit allowed internal test flow).
   */
  fun isOwnFileProviderUri(context: Context, uri: Uri?): Boolean {
    if (uri == null) return false
    if (!uri.scheme.equals("content", ignoreCase = true)) return false
    val ownAuthority = "${context.applicationContext.packageName}.fileprovider"
    return uri.authority.equals(ownAuthority, ignoreCase = true)
  }

  /**
   * Validates that [uri] from an external import or converter caller does not point inside
   * Pocket PDF's private internal storage directories.
   */
  fun requireExternalImportUri(context: Context, uri: Uri) {
    if (isPrivateInternalFileUri(context, uri)) {
      throw SecurityException("Access to internal app storage via file URI is blocked.")
    }
  }

  /**
   * Validates that [uri] is safe for external consumption AND optionally permits specific
   * app-owned internal subdirectories (e.g., reopening already-persisted OCR project images
   * or internal camera scan captures).
   */
  fun requireSafeUriOrAllowedInternalSubDir(
    context: Context,
    uri: Uri,
    allowedInternalDirs: List<File>,
  ) {
    val scheme = uri.scheme?.lowercase()
    if (scheme == "file" || scheme == null) {
      val rawPath = uri.path
      if (rawPath.isNullOrBlank()) {
        throw SecurityException("Invalid empty file path URI.")
      }
      val candidate = resolveCanonicalFile(File(rawPath))
      val inPrivate = privateBaseDirectories(context).any { base -> isWithinDirectory(candidate, base) }
      if (inPrivate) {
        val allowed =
          allowedInternalDirs.any { allowedDir -> isWithinDirectory(candidate, allowedDir) }
        if (!allowed) {
          throw SecurityException("Access to internal app storage via file URI is blocked.")
        }
      }
    }
  }
}
