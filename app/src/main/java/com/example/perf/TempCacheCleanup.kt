package com.example.perf

import android.content.Context
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Cleans ONLY stale transient cache files inside app.cacheDir so device storage stays lean.
 * Never touches user documents or drafts in filesDir (pdfs, book_maker, saved_signatures, exports).
 */
object TempCacheCleanup {
  private const val STALE_SESSION_AGE_MS = 24L * 60L * 60L * 1000L
  private const val STALE_THUMB_AGE_MS = 7L * 24L * 60L * 60L * 1000L
  private const val MAX_THUMB_DIR_BYTES = 20L * 1024L * 1024L

  private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val started = AtomicBoolean(false)

  fun cleanStaleTempFilesAsync(context: Context) {
    if (started.getAndSet(true)) return
    val cacheRoot = context.applicationContext.cacheDir
    cleanupScope.launch {
      runCatching { cleanStaleTempFiles(cacheRoot) }
    }
  }

  fun cleanStaleTempFiles(
    cacheDir: File,
    nowMs: Long = System.currentTimeMillis(),
  ): Int {
    if (!cacheDir.exists() || !cacheDir.isDirectory) return 0
    var removedCount = 0

    // 1. Stale staged PDFs & editing/scan session directories (> 24h)
    val staleCutoff = nowMs - STALE_SESSION_AGE_MS
    removedCount += deleteStaleChildren(File(cacheDir, "workspace_stage"), staleCutoff)
    removedCount += deleteStaleChildren(File(cacheDir, "edit_pdf_sessions"), staleCutoff)
    removedCount += deleteStaleChildren(File(cacheDir, "scans"), staleCutoff)
    removedCount += deleteStaleChildren(File(cacheDir, "studio_scans"), staleCutoff)
    removedCount += deleteStaleChildren(File(cacheDir, "signed_exports"), staleCutoff)

    // 2. Orphaned temporary reorganization, OCR export, camera capture & signed preview files directly in cacheDir
    cacheDir.listFiles()?.forEach { file ->
      if (
        file.isFile &&
          (file.name.startsWith("reorg_") ||
            file.name.startsWith("edit_build_") ||
            file.name.startsWith("ocr_cam_") ||
            file.name.startsWith("ocr_export.") ||
            file.name.contains("_Signed_")) &&
          file.lastModified() < staleCutoff
      ) {
        if (file.delete()) removedCount++
      }
    }

    // 3. Thumbnail cache: prune entries older than 7 days, then enforce 20MB cap LRU-style
    val thumbDir = File(cacheDir, "thumbs")
    if (thumbDir.exists() && thumbDir.isDirectory) {
      removedCount += deleteStaleChildren(thumbDir, nowMs - STALE_THUMB_AGE_MS)
      val remaining = thumbDir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() }.orEmpty()
      var totalBytes = remaining.sumOf { it.length() }
      for (file in remaining) {
        if (totalBytes <= MAX_THUMB_DIR_BYTES) break
        val len = file.length()
        if (file.delete()) {
          totalBytes -= len
          removedCount++
        }
      }
    }

    return removedCount
  }

  private fun deleteStaleChildren(dir: File, cutoffMs: Long): Int {
    if (!dir.exists() || !dir.isDirectory) return 0
    var removed = 0
    dir.listFiles()?.forEach { child ->
      if (child.lastModified() < cutoffMs) {
        val ok = if (child.isDirectory) child.deleteRecursively() else child.delete()
        if (ok) removed++
      }
    }
    return removed
  }
}
