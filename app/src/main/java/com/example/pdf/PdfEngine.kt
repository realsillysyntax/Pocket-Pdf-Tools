package com.example.pdf

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.perf.DevicePerformanceTier
import com.example.perf.PdfBoxInitializer
import com.example.security.PdfPasswordPolicy
import com.example.security.UriBoundaryValidator
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

data class PageEditOperation(
  val originalPageIndex: Int,
  val rotationDeltaDegrees: Int = 0,
)

@Serializable
data class DoodleStrokeData(
  val normalizedPoints: List<Pair<Float, Float>>,
  val argbColor: Int,
  val strokeWidthPt: Float = 3.5f,
)

data class PdfMetadataInfo(
  val fileName: String,
  val pageCount: Int,
  val fileSizeBytes: Long,
  val title: String,
  val author: String,
  val producer: String,
  val pageSizeSummary: String,
)

@Serializable
enum class TextMarkupType(val label: String) {
  HIGHLIGHT("Highlight"),
  UNDERLINE("Underline"),
  STRIKETHROUGH("Strikethrough"),
}

@Serializable
enum class PdfShapeType(val label: String) {
  RECTANGLE("Rectangle"),
  CIRCLE("Circle"),
  LINE("Line"),
  ARROW("Arrow"),
}

data class PdfSearchHighlightBox(
  val normLeft: Float,
  val normTop: Float,
  val normRight: Float,
  val normBottom: Float,
)

data class PdfSearchMatch(
  val pageIndex: Int,
  val snippet: String,
  val highlightBoxes: List<PdfSearchHighlightBox> = emptyList(),
)

enum class CompressionQuality(
  val label: String,
  val subtitle: String,
  val maxWidthPx: Int,
  val jpegQuality: Float,
) {
  LOW(
    label = "Low",
    subtitle = "Smallest file size • Great for sharing",
    maxWidthPx = 760,
    jpegQuality = 0.42f,
  ),
  MEDIUM(
    label = "Medium",
    subtitle = "Balanced size & clarity • Recommended",
    maxWidthPx = 1040,
    jpegQuality = 0.62f,
  ),
  HIGH(
    label = "High",
    subtitle = "Best readability • Light compression",
    maxWidthPx = 1440,
    jpegQuality = 0.80f,
  ),
}

data class CompressionReport(
  val outputFile: File,
  val originalBytes: Long,
  val compressedBytes: Long,
  val quality: CompressionQuality = CompressionQuality.MEDIUM,
  val retainedOriginal: Boolean = false,
) {
  val savedBytes: Long
    get() = (originalBytes - compressedBytes).coerceAtLeast(0L)

  val savedPercent: Int
    get() =
      if (originalBytes > 0L) ((savedBytes * 100L) / originalBytes).toInt().coerceIn(0, 100) else 0
}

/**
 * 100% Offline-first PDF & On-Device OCR Engine.
 * Works identically online and offline with zero document uploads.
 */
class PdfEngine(private val context: Context) {
  val pdfDirectory: File
    get() = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

  val documentsDirectory: File
    get() = File(context.filesDir, "documents").apply { if (!exists()) mkdirs() }

  val exportDirectory: File
    get() = File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }

  private val thumbDirectory: File
    get() = File(context.cacheDir, "thumbs").apply { if (!exists()) mkdirs() }

  private val perfProfile by lazy { DevicePerformanceTier.profile(context) }

  private data class PdfQuickMeta(
    val lastModified: Long,
    val length: Long,
    val pageCount: Int,
    val isEncrypted: Boolean,
  )

  private val pageBitmapCache by lazy {
    object : LruCache<String, Bitmap>(perfProfile.pdfPageCacheKb) {
      override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
  }

  private val thumbnailCache by lazy {
    object : LruCache<String, Bitmap>(perfProfile.pdfThumbCacheKb) {
      override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
  }

  private val metadataCache = LruCache<String, PdfQuickMeta>(128)

  fun clearPageCache() {
    pageBitmapCache.evictAll()
    thumbnailCache.evictAll()
    metadataCache.evictAll()
  }

  fun invalidateFileCache(file: File) {
    val pathPrefix = file.absolutePath
    metadataCache.remove(pathPrefix)
    pageBitmapCache.snapshot().keys.forEach { key ->
      if (key.startsWith("${pathPrefix}_")) pageBitmapCache.remove(key)
    }
    thumbnailCache.snapshot().keys.forEach { key ->
      if (key.startsWith("${pathPrefix}_")) thumbnailCache.remove(key)
    }
    val thumbPrefix = "thumb_${file.name.hashCode()}_"
    runCatching {
      thumbDirectory.listFiles()?.forEach { thumb ->
        if (thumb.isFile && thumb.name.startsWith(thumbPrefix)) thumb.delete()
      }
    }
  }

  @Suppress("DEPRECATION")
  fun trimMemory(level: Int) {
    when {
      level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
        level == ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
        pageBitmapCache.evictAll()
        thumbnailCache.evictAll()
      }
      level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
        pageBitmapCache.trimToSize((perfProfile.pdfPageCacheKb / 2).coerceAtLeast(1024))
        thumbnailCache.trimToSize((perfProfile.pdfThumbCacheKb / 2).coerceAtLeast(512))
      }
    }
  }

  suspend fun createStarterSamplePdf(fileName: String = "Welcome_Pocket_PDF.pdf"): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(fileName))
      PDDocument().use { doc ->
        val page1 = PDPage(PDRectangle.A4)
        doc.addPage(page1)
        PDPageContentStream(doc, page1).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 26f)
          stream.newLineAtOffset(52f, 756f)
          stream.showText("Pocket PDF Tools")
          stream.endText()

          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 16f)
          stream.newLineAtOffset(52f, 726f)
          stream.showText("Your 100% Offline PDF Workspace")
          stream.endText()

          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA, 15f)
          stream.setLeading(24f)
          stream.newLineAtOffset(52f, 684f)
          stream.showText("1. View with pinch-to-zoom, doodle, sign, and add text notes.")
          stream.newLine()
          stream.showText("2. Scan documents & ID cards or convert Office & Images.")
          stream.newLine()
          stream.showText("3. Extract selectable text with offline OCR from PDFs & photos.")
          stream.newLine()
          stream.showText("4. Compress (Low, Medium, High), merge, split, and lock PDFs.")
          stream.newLine()
          stream.showText("5. Works 100% locally on your device — online or offline.")
          stream.endText()
        }

        val page2 = PDPage(PDRectangle.A4)
        doc.addPage(page2)
        PDPageContentStream(doc, page2).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 22f)
          stream.newLineAtOffset(52f, 756f)
          stream.showText("Page 2 — Practice Workspace")
          stream.endText()

          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA, 15f)
          stream.setLeading(24f)
          stream.newLineAtOffset(52f, 712f)
          stream.showText("Try pinch-to-zoom, Doodle, Signature, Add Text, or OCR here.")
          stream.newLine()
          stream.showText("Your documents stay 100% private and local on your device.")
          stream.endText()
        }
        doc.save(target)
      }
      target
    }

  suspend fun createBlankNotePdf(title: String, bodyText: String): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val safeName = sanitizeName(title.ifBlank { "Note_${System.currentTimeMillis()}" })
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(safeName))
      PDDocument().use { doc ->
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 18f)
          stream.newLineAtOffset(54f, 770f)
          stream.showText(sanitizePdfText(title.ifBlank { "Untitled Note" }))
          stream.endText()

          val lines =
            bodyText
              .ifBlank { "Created offline with Pocket PDF Tools." }
              .lines()
              .flatMap { it.chunked(78) }
              .take(36)
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA, 12f)
          stream.setLeading(17f)
          stream.newLineAtOffset(54f, 735f)
          lines.forEach { line ->
            stream.showText(sanitizePdfText(line))
            stream.newLine()
          }
          stream.endText()
        }
        doc.save(target)
      }
      target
    }

  suspend fun importPdfFromUri(uri: Uri): Pair<File, String> =
    withContext(Dispatchers.IO) {
      UriBoundaryValidator.requireExternalImportUri(context, uri)
      val displayName = resolveDisplayName(uri) ?: "Imported_${System.currentTimeMillis()}.pdf"
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(displayName)))
      try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: error("Unable to open selected PDF URI.")

        // Validate PDF magic header ("%PDF-") so invalid/unsupported files fail gracefully
        val header = ByteArray(5)
        val readCount = target.inputStream().use { it.read(header) }
        val headerStr = if (readCount > 0) String(header, 0, readCount, Charsets.US_ASCII) else ""
        if (!headerStr.startsWith("%PDF-")) {
          target.delete()
          throw IllegalArgumentException("Unsupported or corrupted file. Please select a valid PDF document.")
        }
      } catch (e: Throwable) {
        if (target.exists() && target.length() == 0L) target.delete()
        throw e
      }
      target to target.name
    }

  data class ImportedDocumentResult(
    val file: File,
    val format: com.example.document.DocumentFormat,
    val displayName: String,
    val mimeType: String,
  )

  suspend fun importAnyDocumentFromUri(uri: Uri): ImportedDocumentResult =
    withContext(Dispatchers.IO) {
      UriBoundaryValidator.requireExternalImportUri(context, uri)
      val resolvedName =
        resolveDisplayName(uri) ?: "Document_${System.currentTimeMillis()}"
      val declaredMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
      val extHint = resolvedName.substringAfterLast('.', "")
      val stageTemp =
        uniqueFile(
          File(context.cacheDir, "doc_import_stage").apply { if (!exists()) mkdirs() },
          sanitizeName(resolvedName),
        )
      try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(stageTemp).use { output -> input.copyTo(output) }
        } ?: error("Unable to read selected file. Check file permissions or try again.")

        val detected = com.example.document.DocumentTypeDetector.detectFile(stageTemp, declaredMime)
        if (detected.format == com.example.document.DocumentFormat.UNSUPPORTED || !detected.isVerifiedContent) {
          stageTemp.delete()
          throw IllegalArgumentException(
            detected.errorMessage
              ?: "Unsupported or corrupted file format for $resolvedName."
          )
        }

        val finalBase =
          if (extHint.isNotBlank()) sanitizeName(resolvedName)
          else "${sanitizeName(resolvedName)}.${detected.format.extension}"
        val destDir =
          if (detected.format == com.example.document.DocumentFormat.PDF) pdfDirectory
          else documentsDirectory
        val finalTarget = uniqueFile(destDir, finalBase)
        stageTemp.copyTo(finalTarget, overwrite = true)
        stageTemp.delete()

        ImportedDocumentResult(
          file = finalTarget,
          format = detected.format,
          displayName = finalTarget.name,
          mimeType = detected.mimeType,
        )
      } catch (t: Throwable) {
        if (stageTemp.exists()) stageTemp.delete()
        throw t
      }
    }

  suspend fun convertAnyDocumentToPdf(
    sourceFile: File,
    format: com.example.document.DocumentFormat,
    desiredPdfName: String? = null,
  ): File =
    withContext(Dispatchers.IO) {
      val baseName =
        desiredPdfName?.takeIf { it.isNotBlank() }
          ?: "${sourceFile.nameWithoutExtension}_converted.pdf"
      val outputPdf = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(baseName)))
      try {
        OfficeConverter.convertUniversalFileToPdf(context, sourceFile, format, outputPdf)
        require(outputPdf.exists() && outputPdf.length() > 0L) {
          "Conversion completed without creating an output PDF."
        }
        outputPdf
      } catch (t: Throwable) {
        if (outputPdf.exists()) outputPdf.delete()
        throw t
      }
    }

  suspend fun renderDocumentThumbnail(
    file: File,
    format: com.example.document.DocumentFormat,
    targetWidthPx: Int = 220,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      if (!file.exists()) return@withContext null
      when {
        format == com.example.document.DocumentFormat.PDF -> renderThumbnailBitmap(file, file.lastModified())
        format.isImage -> com.example.document.ImageDocumentEngine.decodeBitmapForViewer(file, maxDimension = targetWidthPx * 2)
        else -> null
      }
    }

  suspend fun stageTempPdfFromUri(uri: Uri): File =
    withContext(Dispatchers.IO) {
      UriBoundaryValidator.requireExternalImportUri(context, uri)
      val displayName = resolveDisplayName(uri) ?: "Document_${System.currentTimeMillis()}.pdf"
      val tempDir = File(context.cacheDir, "workspace_stage").apply { if (!exists()) mkdirs() }
      val target = uniqueFile(tempDir, ensurePdfExtension(sanitizeName(displayName)))
      try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: error("Unable to open selected PDF.")

        val header = ByteArray(5)
        val readCount = target.inputStream().use { it.read(header) }
        val headerStr = if (readCount > 0) String(header, 0, readCount, Charsets.US_ASCII) else ""
        if (!headerStr.startsWith("%PDF-")) {
          target.delete()
          throw IllegalArgumentException("Unsupported or corrupted file. Please select a valid PDF document.")
        }
      } catch (e: Throwable) {
        if (target.exists() && target.length() == 0L) target.delete()
        throw e
      }
      target
    }

  private fun inspectQuickMetadata(file: File): PdfQuickMeta {
    val key = file.absolutePath
    val lm = file.lastModified()
    val len = file.length()
    metadataCache.get(key)?.let { cached ->
      if (cached.lastModified == lm && cached.length == len) return cached
    }

    // Fast path via Android PdfRenderer (native C++/Pdfium, avoids parsing entire PDFBox graph)
    val rendererOutcome =
      try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
          PdfRenderer(pfd).use { renderer ->
            PdfQuickMeta(
              lastModified = lm,
              length = len,
              pageCount = renderer.pageCount.coerceAtLeast(1),
              isEncrypted = false,
            )
          }
        }
      } catch (_: SecurityException) {
        PdfQuickMeta(lastModified = lm, length = len, pageCount = 1, isEncrypted = true)
      } catch (_: Throwable) {
        null
      }

    val resolved =
      rendererOutcome
        ?: run {
          PdfBoxInitializer.ensureInitialized(context)
          try {
            PDDocument.load(file).use { doc ->
              PdfQuickMeta(
                lastModified = lm,
                length = len,
                pageCount = doc.numberOfPages.coerceAtLeast(1),
                isEncrypted = doc.isEncrypted,
              )
            }
          } catch (_: Throwable) {
            PdfQuickMeta(lastModified = lm, length = len, pageCount = 1, isEncrypted = true)
          }
        }
    metadataCache.put(key, resolved)
    return resolved
  }

  suspend fun getPageCount(file: File): Int =
    withContext(Dispatchers.IO) {
      if (!file.exists()) return@withContext 1
      inspectQuickMetadata(file).pageCount
    }

  suspend fun isPdfEncrypted(file: File): Boolean =
    withContext(Dispatchers.IO) {
      if (!file.exists()) return@withContext false
      inspectQuickMetadata(file).isEncrypted
    }

  suspend fun renderThumbnailBitmap(file: File, modifiedAtMs: Long): Bitmap? =
    withContext(Dispatchers.IO) {
      if (!file.exists()) return@withContext null
      coroutineContext.ensureActive()
      val memKey = "${file.absolutePath}_$modifiedAtMs"
      thumbnailCache.get(memKey)?.let { cached ->
        if (!cached.isRecycled) return@withContext cached
      }

      val thumbFile = File(thumbDirectory, "thumb_${file.name.hashCode()}_$modifiedAtMs.jpg")
      if (thumbFile.exists()) {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = perfProfile.thumbnailBitmapConfig }
        val decoded = BitmapFactory.decodeFile(thumbFile.absolutePath, opts)
        if (decoded != null) {
          thumbnailCache.put(memKey, decoded)
          return@withContext decoded
        }
      }

      val rendered = renderPageBitmap(file, 0, targetWidthPx = 220, cacheResult = false) ?: return@withContext null
      runCatching {
        FileOutputStream(thumbFile).use { fos ->
          rendered.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
      }
      val storedBitmap =
        if (perfProfile.thumbnailBitmapConfig == Bitmap.Config.RGB_565 && rendered.config != Bitmap.Config.RGB_565) {
          val compact = rendered.copy(Bitmap.Config.RGB_565, false)
          if (compact != null) {
            rendered.recycle()
            compact
          } else {
            rendered
          }
        } else {
          rendered
        }
      thumbnailCache.put(memKey, storedBitmap)
      storedBitmap
    }

  suspend fun renderPageBitmap(
    file: File,
    pageIndex: Int,
    targetWidthPx: Int = 1080,
    cacheResult: Boolean = true,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      if (!file.exists()) return@withContext null
      coroutineContext.ensureActive()
      val cacheKey = "${file.absolutePath}_${file.lastModified()}_${pageIndex}_$targetWidthPx"
      if (cacheResult) {
        pageBitmapCache.get(cacheKey)?.let { cached ->
          if (!cached.isRecycled) return@withContext cached
        }
      }
      val rendered =
        runCatching {
          ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
              if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@use null
              renderer.openPage(pageIndex).use { page ->
                val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                val width = (page.width * scale).toInt().coerceIn(160, 2400)
                val height = (page.height * scale).toInt().coerceIn(160, 3200)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
              }
            }
          }
        }.getOrNull()
      if (rendered != null && cacheResult) {
        pageBitmapCache.put(cacheKey, rendered)
      }
      rendered
    }

  suspend fun searchTextInPdf(file: File, query: String): List<PdfSearchMatch> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim()
      if (cleanQuery.isEmpty() || !file.exists()) return@withContext emptyList()
      PdfBoxInitializer.ensureInitialized(context)
      val matches = mutableListOf<PdfSearchMatch>()
      val queryLower = cleanQuery.lowercase()
      PDDocument.load(file).use { doc ->
        val stripper = PDFTextStripper()
        for (p in 1..doc.numberOfPages) {
          coroutineContext.ensureActive()
          stripper.startPage = p
          stripper.endPage = p
          val pageText = runCatching { stripper.getText(doc) }.getOrDefault("")
          val idx = pageText.indexOf(cleanQuery, ignoreCase = true)
          if (idx >= 0) {
            val start = (idx - 28).coerceAtLeast(0)
            val end = (idx + cleanQuery.length + 36).coerceAtMost(pageText.length)
            val snippet = pageText.substring(start, end).replace(Regex("\\s+"), " ").trim()
            val pageWords = PdfContentTextEditor.extractPageWords(doc, p - 1, 0)
            val queryTerms = queryLower.split(Regex("\\s+")).filter { it.isNotBlank() }
            val boxes =
              if (queryTerms.size <= 1) {
                pageWords.filter { it.text.lowercase().contains(queryLower) }.map {
                  PdfSearchHighlightBox(it.normLeft, it.normTop, it.normRight, it.normBottom)
                }
              } else {
                val matched = mutableListOf<PdfSearchHighlightBox>()
                for (wi in pageWords.indices) {
                  if (wi + queryTerms.size <= pageWords.size) {
                    val window = pageWords.subList(wi, wi + queryTerms.size)
                    val joined = window.joinToString(" ") { it.text.lowercase() }
                    if (joined.contains(queryLower)) {
                      window.forEach { w ->
                        matched.add(PdfSearchHighlightBox(w.normLeft, w.normTop, w.normRight, w.normBottom))
                      }
                    }
                  }
                }
                if (matched.isEmpty()) {
                  pageWords.filter { w -> queryTerms.any { term -> w.text.lowercase().contains(term) } }
                    .map { PdfSearchHighlightBox(it.normLeft, it.normTop, it.normRight, it.normBottom) }
                } else {
                  matched
                }
              }
            matches.add(
              PdfSearchMatch(
                pageIndex = p - 1,
                snippet = snippet,
                highlightBoxes = boxes.distinct(),
              )
            )
          }
        }
      }
      matches
    }

  suspend fun addTextMarkupAnnotation(
    sourceFile: File,
    pageIndex: Int,
    markupType: TextMarkupType,
    startXNorm: Float,
    startYNorm: Float,
    endXNorm: Float,
    endYNorm: Float,
    argbColor: Int,
  ): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      PDDocument.load(sourceFile).use { doc ->
        val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
        val page = doc.getPage(safeIdx)
        val box = page.mediaBox ?: PDRectangle.A4
        val x1 = (minOf(startXNorm, endXNorm).coerceIn(0.02f, 0.98f)) * box.width
        val x2 = (maxOf(startXNorm, endXNorm).coerceIn(0.02f, 0.98f)) * box.width
        val yTop = (1f - minOf(startYNorm, endYNorm).coerceIn(0.02f, 0.98f)) * box.height
        val yBottom = (1f - maxOf(startYNorm, endYNorm).coerceIn(0.02f, 0.98f)) * box.height
        val width = (x2 - x1).coerceAtLeast(16f)
        val height = (yTop - yBottom).coerceAtLeast(12f)
        val r = Color.red(argbColor)
        val g = Color.green(argbColor)
        val b = Color.blue(argbColor)

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
          stream.saveGraphicsState()
          when (markupType) {
            TextMarkupType.HIGHLIGHT -> {
              val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.35f }
              stream.setGraphicsStateParameters(gs)
              stream.setNonStrokingColor(r, g, b)
              stream.addRect(x1, yBottom, width, height)
              stream.fill()
            }
            TextMarkupType.UNDERLINE -> {
              stream.setStrokingColor(r, g, b)
              stream.setLineWidth(2.2f)
              stream.moveTo(x1, yBottom)
              stream.lineTo(x1 + width, yBottom)
              stream.stroke()
            }
            TextMarkupType.STRIKETHROUGH -> {
              stream.setStrokingColor(r, g, b)
              stream.setLineWidth(2.2f)
              val midY = yBottom + height / 2f
              stream.moveTo(x1, midY)
              stream.lineTo(x1 + width, midY)
              stream.stroke()
            }
          }
          stream.restoreGraphicsState()
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  suspend fun addShapeAnnotation(
    sourceFile: File,
    pageIndex: Int,
    shapeType: PdfShapeType,
    startXNorm: Float,
    startYNorm: Float,
    endXNorm: Float,
    endYNorm: Float,
    argbColor: Int,
    strokeWidthPt: Float = 2.5f,
  ): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      PDDocument.load(sourceFile).use { doc ->
        val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
        val page = doc.getPage(safeIdx)
        val box = page.mediaBox ?: PDRectangle.A4
        val sx = startXNorm.coerceIn(0.02f, 0.98f) * box.width
        val sy = (1f - startYNorm.coerceIn(0.02f, 0.98f)) * box.height
        val ex = endXNorm.coerceIn(0.02f, 0.98f) * box.width
        val ey = (1f - endYNorm.coerceIn(0.02f, 0.98f)) * box.height
        val r = Color.red(argbColor)
        val g = Color.green(argbColor)
        val b = Color.blue(argbColor)

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
          stream.saveGraphicsState()
          stream.setStrokingColor(r, g, b)
          stream.setLineWidth(strokeWidthPt.coerceIn(1f, 10f))
          when (shapeType) {
            PdfShapeType.RECTANGLE -> {
              val left = minOf(sx, ex)
              val bottom = minOf(sy, ey)
              val w = kotlin.math.abs(ex - sx).coerceAtLeast(12f)
              val h = kotlin.math.abs(ey - sy).coerceAtLeast(12f)
              stream.addRect(left, bottom, w, h)
              stream.stroke()
            }
            PdfShapeType.CIRCLE -> {
              val cx = (sx + ex) / 2f
              val cy = (sy + ey) / 2f
              val rx = (kotlin.math.abs(ex - sx) / 2f).coerceAtLeast(10f)
              val ry = (kotlin.math.abs(ey - sy) / 2f).coerceAtLeast(10f)
              val k = 0.5522848f
              stream.moveTo(cx + rx, cy)
              stream.curveTo(cx + rx, cy + ry * k, cx + rx * k, cy + ry, cx, cy + ry)
              stream.curveTo(cx - rx * k, cy + ry, cx - rx, cy + ry * k, cx - rx, cy)
              stream.curveTo(cx - rx, cy - ry * k, cx - rx * k, cy - ry, cx, cy - ry)
              stream.curveTo(cx + rx * k, cy - ry, cx + rx, cy - ry * k, cx + rx, cy)
              stream.closeAndStroke()
            }
            PdfShapeType.LINE -> {
              stream.moveTo(sx, sy)
              stream.lineTo(ex, ey)
              stream.stroke()
            }
            PdfShapeType.ARROW -> {
              stream.moveTo(sx, sy)
              stream.lineTo(ex, ey)
              val angle = kotlin.math.atan2((ey - sy).toDouble(), (ex - sx).toDouble())
              val headLen = 14.0
              val a1 = angle - Math.toRadians(28.0)
              val a2 = angle + Math.toRadians(28.0)
              stream.moveTo(ex, ey)
              stream.lineTo((ex - headLen * kotlin.math.cos(a1)).toFloat(), (ey - headLen * kotlin.math.sin(a1)).toFloat())
              stream.moveTo(ex, ey)
              stream.lineTo((ex - headLen * kotlin.math.cos(a2)).toFloat(), (ey - headLen * kotlin.math.sin(a2)).toFloat())
              stream.stroke()
            }
          }
          stream.restoreGraphicsState()
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  suspend fun addStickyNoteComment(
    sourceFile: File,
    pageIndex: Int,
    noteTitle: String,
    noteBody: String,
    normX: Float = 0.78f,
    normY: Float = 0.14f,
  ): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val cleanTitle = sanitizePdfText(noteTitle.trim()).ifBlank { "Note" }
      val cleanBody = sanitizePdfText(noteBody.trim())
      require(cleanBody.isNotEmpty()) { "Note comment cannot be empty." }
      PDDocument.load(sourceFile).use { doc ->
        val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
        val page = doc.getPage(safeIdx)
        val box = page.mediaBox ?: PDRectangle.A4
        val x = (normX.coerceIn(0.08f, 0.88f)) * box.width
        val y = (1f - normY.coerceIn(0.08f, 0.88f)) * box.height

        // 1. Standard PDF Sticky Note Annotation
        val annotation =
          PDAnnotationText().apply {
            contents = "$cleanTitle: $cleanBody"
            titlePopup = cleanTitle
            name = PDAnnotationText.NAME_COMMENT
            rectangle = PDRectangle(x, y, 24f, 24f)
          }
        page.annotations.add(annotation)

        // 2. Visible compact callout card on page so it's readable in any viewer
        val cardW = 160f.coerceAtMost(box.width - 32f)
        val cardH = 38f
        val cardX = x.coerceIn(16f, (box.width - cardW - 16f).coerceAtLeast(16f))
        val cardY = (y - cardH).coerceIn(16f, (box.height - cardH - 16f).coerceAtLeast(16f))
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
          stream.saveGraphicsState()
          stream.setNonStrokingColor(255, 248, 196)
          stream.setStrokingColor(180, 140, 20)
          stream.setLineWidth(1.2f)
          stream.addRect(cardX, cardY, cardW, cardH)
          stream.fillAndStroke()
          stream.setNonStrokingColor(40, 35, 20)
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 9f)
          stream.newLineAtOffset(cardX + 6f, cardY + cardH - 12f)
          stream.showText(cleanTitle.take(26))
          stream.endText()
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA, 8.5f)
          stream.newLineAtOffset(cardX + 6f, cardY + cardH - 25f)
          stream.showText(cleanBody.take(30))
          stream.endText()
          stream.restoreGraphicsState()
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  suspend fun insertBlankPage(sourceFile: File, afterPageIndex: Int): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      PDDocument.load(sourceFile).use { doc ->
        val newPage = PDPage(PDRectangle.A4)
        val pages = doc.pages
        if (pages.count == 0 || afterPageIndex >= pages.count - 1) {
          doc.addPage(newPage)
        } else {
          val refPage = pages.get(afterPageIndex.coerceAtLeast(0))
          pages.insertAfter(newPage, refPage)
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  suspend fun saveAsCopy(sourceFile: File, newDisplayName: String): File =
    withContext(Dispatchers.IO) {
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(newDisplayName)))
      sourceFile.copyTo(target, overwrite = true)
      target
    }

  suspend fun createAdvancedImagesToPdf(
    items: List<EditablePdfImage>,
    settings: ImageToPdfSettings,
  ): File {
    val safeName = sanitizeName(settings.fileName.ifBlank { "Image_to_PDF_${System.currentTimeMillis() / 1000}" })
    val target = uniqueFile(pdfDirectory, ensurePdfExtension(safeName))
    return createAdvancedImagesToPdfAtTarget(items, settings, target)
  }

  suspend fun createAdvancedImagesToPdfAtTarget(
    items: List<EditablePdfImage>,
    settings: ImageToPdfSettings,
    targetFile: File,
  ): File =
    withContext(Dispatchers.IO) {
      require(items.isNotEmpty()) { "Select at least one image to convert to PDF." }
      PdfBoxInitializer.ensureInitialized(context)
      targetFile.parentFile?.mkdirs()
      val tempOut = File(targetFile.parentFile, ".tmp_img_pdf_${System.currentTimeMillis()}.pdf")
      val maxDim =
        when (settings.compression) {
          CompressionQuality.LOW -> 1080
          CompressionQuality.MEDIUM -> minOf(1600, perfProfile.maxScanImageDimPx)
          CompressionQuality.HIGH -> 2200
        }
      val jpegQuality =
        when (settings.compression) {
          CompressionQuality.LOW -> 0.52f
          CompressionQuality.MEDIUM -> 0.74f
          CompressionQuality.HIGH -> 0.90f
        }

      try {
        PDDocument().use { doc ->
          items.forEach { item ->
            coroutineContext.ensureActive()
            val edited =
              ImageToPdfProcessor.renderEditedBitmap(
                context = context,
                item = item,
                maxDimensionPx = maxDim,
                applyColorEffects = true,
                flattenTransparentOnWhite = true,
              ) ?: return@forEach
            try {
              val placement =
                ImagePdfLayoutMath.computePagePlacement(
                  imageWidth = edited.width,
                  imageHeight = edited.height,
                  pageSize = settings.pageSize,
                  orientation = settings.orientation,
                  whiteMargins = settings.whiteMargins,
                  scaleMode = settings.scaleMode,
                )
              val pageRect = PDRectangle(placement.pageWidthPt, placement.pageHeightPt)
              val page = PDPage(pageRect)
              doc.addPage(page)
              val pdImage = JPEGFactory.createFromImage(doc, edited, jpegQuality)
              PDPageContentStream(doc, page).use { stream ->
                // Fill pure white page background so edges are never undefined/dark
                stream.saveGraphicsState()
                stream.setNonStrokingColor(255, 255, 255)
                stream.addRect(0f, 0f, placement.pageWidthPt, placement.pageHeightPt)
                stream.fill()
                stream.restoreGraphicsState()

                stream.saveGraphicsState()
                if (placement.clipToContentBounds) {
                  stream.addRect(
                    placement.marginPt,
                    placement.marginPt,
                    placement.availWidthPt,
                    placement.availHeightPt,
                  )
                  stream.clip()
                }
                stream.drawImage(
                  pdImage,
                  placement.drawLeftPt,
                  placement.drawBottomPt,
                  placement.drawWidthPt,
                  placement.drawHeightPt,
                )
                stream.restoreGraphicsState()
              }
            } finally {
              edited.recycle()
            }
          }
          require(doc.numberOfPages > 0) { "No valid images could be decoded." }

          if (settings.passwordEnabled) {
            val cleanPwd = PdfPasswordPolicy.requireValidNewLockPassword(settings.password)
            val ap = AccessPermission()
            val policy = StandardProtectionPolicy(cleanPwd, cleanPwd, ap)
            policy.isPreferAES = true
            policy.encryptionKeyLength = 256
            policy.permissions = ap
            doc.protect(policy)
          }
          doc.save(tempOut)
        }
        tempOut.copyTo(targetFile, overwrite = true)
        tempOut.delete()
        invalidateFileCache(targetFile)
        targetFile
      } catch (t: Throwable) {
        tempOut.delete()
        throw t
      }
    }

  suspend fun addTextAnnotation(
    sourceFile: File,
    pageIndex: Int,
    annotationText: String,
    yPercentFromTop: Float = 0.15f,
  ): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val cleanText = sanitizePdfText(annotationText.trim())
      require(cleanText.isNotEmpty()) { "Annotation text cannot be empty." }
      PDDocument.load(sourceFile).use { doc ->
        val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
        val page = doc.getPage(safeIdx)
        val box = page.mediaBox ?: PDRectangle.A4
        val yPos = (box.height * (1f - yPercentFromTop.coerceIn(0.08f, 0.92f)))
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
          stream ->
          stream.setNonStrokingColor(214, 31, 38)
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 13f)
          stream.newLineAtOffset(48f, yPos)
          stream.showText(cleanText.take(90))
          stream.endText()
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  suspend fun applyDoodleStrokes(
    sourceFile: File,
    pageIndex: Int,
    strokes: List<DoodleStrokeData>,
  ): File =
    withContext(Dispatchers.IO) {
      require(strokes.isNotEmpty()) { "Draw at least one stroke first." }
      PdfBoxInitializer.ensureInitialized(context)
      PDDocument.load(sourceFile).use { doc ->
        val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
        val page = doc.getPage(safeIdx)
        val box = page.mediaBox ?: PDRectangle.A4
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
          stream ->
          stream.setLineCapStyle(1)
          stream.setLineJoinStyle(1)
          strokes.forEach { stroke ->
            if (stroke.normalizedPoints.size < 2) return@forEach
            val r = Color.red(stroke.argbColor)
            val g = Color.green(stroke.argbColor)
            val b = Color.blue(stroke.argbColor)
            stream.setStrokingColor(r, g, b)
            stream.setLineWidth(stroke.strokeWidthPt.coerceIn(1f, 16f))
            val first = stroke.normalizedPoints.first()
            stream.moveTo(first.first * box.width, (1f - first.second) * box.height)
            for (i in 1 until stroke.normalizedPoints.size) {
              val pt = stroke.normalizedPoints[i]
              stream.lineTo(pt.first * box.width, (1f - pt.second) * box.height)
            }
            stream.stroke()
          }
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  suspend fun applySignatureBitmap(
    sourceFile: File,
    pageIndex: Int,
    signatureBitmap: Bitmap,
    normCenterX: Float = 0.72f,
    normCenterY: Float = 0.84f,
    widthFraction: Float = 0.28f,
    rotationDegrees: Float = 0f,
  ): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      PDDocument.load(sourceFile).use { doc ->
        val safeIdx = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
        val page = doc.getPage(safeIdx)
        val box = page.mediaBox ?: PDRectangle.A4
        val pdImage = LosslessFactory.createFromImage(doc, signatureBitmap)
        val drawW = box.width * widthFraction.coerceIn(0.08f, 0.85f)
        val ratio = signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1)
        val drawH = drawW * ratio
        val cx = (normCenterX.coerceIn(0.04f, 0.96f) * box.width)
        val cy = ((1f - normCenterY.coerceIn(0.04f, 0.96f)) * box.height)
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
          stream ->
          stream.saveGraphicsState()
          stream.transform(com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(cx, cy))
          if (kotlin.math.abs(rotationDegrees) >= 0.2f) {
            stream.transform(
              com.tom_roush.pdfbox.util.Matrix.getRotateInstance(
                Math.toRadians(-rotationDegrees.toDouble()),
                0f,
                0f,
              )
            )
          }
          stream.drawImage(pdImage, -drawW * 0.5f, -drawH * 0.5f, drawW, drawH)
          stream.restoreGraphicsState()
        }
        doc.save(sourceFile)
      }
      clearPageCache()
      sourceFile
    }

  private fun decodeDownsampledUriBitmap(uri: Uri, maxDim: Int): Bitmap? {
    UriBoundaryValidator.requireExternalImportUri(context, uri)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val origW = bounds.outWidth
    val origH = bounds.outHeight
    if (origW <= 0 || origH <= 0) {
      return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }
    var sample = 1
    while (origW / sample > maxDim * 2 || origH / sample > maxDim * 2) {
      sample *= 2
    }
    return context.contentResolver.openInputStream(uri)?.use {
      BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }
  }

  suspend fun imagesToPdf(
    imageUris: List<Uri>,
    outputName: String,
    enhanceScan: Boolean = false,
  ): File =
    withContext(Dispatchers.IO) {
      require(imageUris.isNotEmpty()) { "Select at least one image." }
      PdfBoxInitializer.ensureInitialized(context)
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(outputName)))
      val maxDim = perfProfile.maxScanImageDimPx
      PDDocument().use { doc ->
        imageUris.forEach { uri ->
          coroutineContext.ensureActive()
          val decoded = ImageToPdfProcessor.decodeSampledBitmap(context, uri, maxDim) ?: return@forEach
          val enhanced = if (enhanceScan) applyScanEnhancement(decoded) else decoded
          val bitmap =
            ImageToPdfProcessor.applyEditsToBitmap(
              source = enhanced,
              filter = ImageFilterPreset.ORIGINAL,
              adjustments = ImageAdjustments(),
              rotationDegrees = 0,
              flattenTransparentOnWhite = true,
            )
          try {
            val pageRect = PDRectangle.A4
            val page = PDPage(pageRect)
            doc.addPage(page)
            val pdImage = JPEGFactory.createFromImage(doc, bitmap, 0.86f)
            val margin = 24f
            val availW = pageRect.width - margin * 2
            val availH = pageRect.height - margin * 2
            val ratio = minOf(availW / pdImage.width, availH / pdImage.height)
            val drawW = pdImage.width * ratio
            val drawH = pdImage.height * ratio
            val x = (pageRect.width - drawW) / 2f
            val y = (pageRect.height - drawH) / 2f
            PDPageContentStream(doc, page).use { content ->
              content.drawImage(pdImage, x, y, drawW, drawH)
            }
          } finally {
            if (bitmap !== enhanced && bitmap !== decoded && !bitmap.isRecycled) bitmap.recycle()
            if (enhanced !== decoded && !enhanced.isRecycled) enhanced.recycle()
            if (!decoded.isRecycled) decoded.recycle()
          }
        }
        require(doc.numberOfPages > 0) { "No valid images could be decoded." }
        doc.save(target)
      }
      target
    }

  suspend fun createIdCardPdf(frontUri: Uri?, backUri: Uri?, outputName: String): File =
    withContext(Dispatchers.IO) {
      require(frontUri != null || backUri != null) { "Pick or capture at least one side of the ID card." }
      PdfBoxInitializer.ensureInitialized(context)
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(outputName)))
      val maxDim = perfProfile.maxScanImageDimPx
      PDDocument().use { doc ->
        val pageRect = PDRectangle.A4
        val page = PDPage(pageRect)
        doc.addPage(page)
        PDPageContentStream(doc, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA_BOLD, 16f)
          stream.newLineAtOffset(52f, pageRect.height - 52f)
          stream.showText("ID Card Scan (Front & Back)")
          stream.endText()

          suspend fun drawCardSlot(uri: Uri?, slotTopY: Float, label: String) {
            if (uri == null) return
            val raw = ImageToPdfProcessor.decodeSampledBitmap(context, uri, maxDim) ?: return
            val enhanced = applyScanEnhancement(raw)
            val flat =
              ImageToPdfProcessor.applyEditsToBitmap(
                source = enhanced,
                filter = ImageFilterPreset.ORIGINAL,
                adjustments = ImageAdjustments(),
                rotationDegrees = 0,
                flattenTransparentOnWhite = true,
              )
            try {
              val pdImg = JPEGFactory.createFromImage(doc, flat, 0.88f)
              val maxW = pageRect.width - 120f
              val maxH = 260f
              val ratio = minOf(maxW / pdImg.width, maxH / pdImg.height)
              val drawW = pdImg.width * ratio
              val drawH = pdImg.height * ratio
              val x = (pageRect.width - drawW) / 2f
              val y = slotTopY - drawH
              stream.drawImage(pdImg, x, y, drawW, drawH)
              stream.setStrokingColor(40, 40, 40)
              stream.setLineWidth(1f)
              stream.addRect(x - 4f, y - 4f, drawW + 8f, drawH + 8f)
              stream.stroke()
              stream.beginText()
              stream.setFont(PDType1Font.HELVETICA, 10f)
              stream.newLineAtOffset(x, y - 16f)
              stream.showText(label)
              stream.endText()
            } finally {
              if (flat !== enhanced && flat !== raw && !flat.isRecycled) flat.recycle()
              if (enhanced !== raw && !enhanced.isRecycled) enhanced.recycle()
              if (!raw.isRecycled) raw.recycle()
            }
          }

          drawCardSlot(frontUri, pageRect.height - 96f, "Front Side")
          drawCardSlot(backUri, pageRect.height - 410f, "Back Side")
        }
        doc.save(target)
      }
      target
    }

  suspend fun compressPdf(
    sourceFile: File,
    quality: CompressionQuality = CompressionQuality.MEDIUM,
  ): CompressionReport =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val origBytes = sourceFile.length()
      val target =
        uniqueFile(
          pdfDirectory,
          "${sourceFile.nameWithoutExtension}_compressed_${quality.name.lowercase()}.pdf",
        )
      ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
          PDDocument().use { outDoc ->
            for (i in 0 until renderer.pageCount) {
              coroutineContext.ensureActive()
              renderer.openPage(i).use { page ->
                val scale = quality.maxWidthPx.toFloat() / page.width.coerceAtLeast(1)
                val w = (page.width * scale).toInt().coerceIn(300, quality.maxWidthPx)
                val h = (page.height * scale).toInt().coerceIn(300, (quality.maxWidthPx * 1.5f).toInt())
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                val pageRect = PDRectangle(page.width.toFloat(), page.height.toFloat())
                val outPage = PDPage(pageRect)
                outDoc.addPage(outPage)
                val pdImg = JPEGFactory.createFromImage(outDoc, bmp, quality.jpegQuality)
                PDPageContentStream(outDoc, outPage).use { stream ->
                  stream.drawImage(pdImg, 0f, 0f, pageRect.width, pageRect.height)
                }
                bmp.recycle()
              }
            }
            outDoc.save(target)
          }
        }
      }
      val newBytes = target.length()
      if (origBytes > 0L && newBytes >= origBytes) {
        target.delete()
        CompressionReport(
          outputFile = sourceFile,
          originalBytes = origBytes,
          compressedBytes = origBytes,
          quality = quality,
          retainedOriginal = true,
        )
      } else {
        CompressionReport(
          outputFile = target,
          originalBytes = origBytes,
          compressedBytes = newBytes,
          quality = quality,
          retainedOriginal = false,
        )
      }
    }

  suspend fun lockPdfWithPassword(sourceFile: File, password: String): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val cleanPwd = PdfPasswordPolicy.requireValidNewLockPassword(password)
      val target = uniqueFile(pdfDirectory, "${sourceFile.nameWithoutExtension}_locked.pdf")
      PDDocument.load(sourceFile).use { doc ->
        val ap = AccessPermission()
        val policy = StandardProtectionPolicy(cleanPwd, cleanPwd, ap)
        policy.isPreferAES = true
        policy.encryptionKeyLength = 256
        policy.permissions = ap
        doc.protect(policy)
        doc.save(target)
      }
      target
    }

  suspend fun unlockPdfWithPassword(sourceFile: File, password: String): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val target = uniqueFile(pdfDirectory, "${sourceFile.nameWithoutExtension}_unlocked.pdf")
      PDDocument.load(sourceFile, password).use { doc ->
        doc.isAllSecurityToBeRemoved = true
        doc.save(target)
      }
      target
    }

  suspend fun convertDocxToPdf(uri: Uri): File =
    withContext(Dispatchers.IO) {
      UriBoundaryValidator.requireExternalImportUri(context, uri)
      PdfBoxInitializer.ensureInitialized(context)
      val name = (resolveDisplayName(uri) ?: "Document").substringBeforeLast('.')
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(name)))
      OfficeConverter.convertDocxToPdf(context, uri, target)
      target
    }

  suspend fun convertPptxToPdf(uri: Uri): File =
    withContext(Dispatchers.IO) {
      UriBoundaryValidator.requireExternalImportUri(context, uri)
      PdfBoxInitializer.ensureInitialized(context)
      val name = (resolveDisplayName(uri) ?: "Presentation").substringBeforeLast('.')
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(name)))
      OfficeConverter.convertPptxToPdf(context, uri, target)
      target
    }

  suspend fun convertPdfToDocx(sourceFile: File): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val outFile = uniqueFile(exportDirectory, "${sanitizeName(sourceFile.nameWithoutExtension)}.docx")
      OfficeConverter.convertPdfToDocx(sourceFile, outFile) { pageIdx ->
        coroutineContext.ensureActive()
        val bmp =
          renderPageBitmap(sourceFile, pageIdx, targetWidthPx = 1200, cacheResult = false)
            ?: return@convertPdfToDocx ""
        try {
          runMlKitOcr(bmp)
        } finally {
          bmp.recycle()
        }
      }
      outFile
    }

  suspend fun convertPdfToPptx(sourceFile: File): File =
    withContext(Dispatchers.IO) {
      val pages = getPageCount(sourceFile)
      val outFile = uniqueFile(exportDirectory, "${sanitizeName(sourceFile.nameWithoutExtension)}.pptx")
      OfficeConverter.convertPdfToPptx(
        pageCount = pages,
        renderSlideJpeg = { idx ->
          coroutineContext.ensureActive()
          val bmp =
            renderPageBitmap(sourceFile, idx, targetWidthPx = 1200, cacheResult = false)
              ?: return@convertPdfToPptx null
          try {
            ByteArrayOutputStream().use { bos ->
              bmp.compress(Bitmap.CompressFormat.JPEG, 86, bos)
              bos.toByteArray()
            }
          } finally {
            bmp.recycle()
          }
        },
        outputPptx = outFile,
      )
      outFile
    }

  suspend fun mergePdfs(sourceFiles: List<File>, outputName: String): File =
    withContext(Dispatchers.IO) {
      require(sourceFiles.size >= 2) { "Select at least 2 PDF files to merge." }
      PdfBoxInitializer.ensureInitialized(context)
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(outputName)))
      val merger = PDFMergerUtility()
      merger.destinationFileName = target.absolutePath
      sourceFiles.forEach { file -> if (file.exists()) merger.addSource(file) }
      merger.mergeDocuments(MemoryUsageSetting.setupMixed(4L * 1024L * 1024L))
      target
    }

  suspend fun splitPdf(
    sourceFile: File,
    startPage1Based: Int,
    endPage1Based: Int,
    outputName: String,
  ): File =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val target = uniqueFile(pdfDirectory, ensurePdfExtension(sanitizeName(outputName)))
      PDDocument.load(sourceFile).use { src ->
        val maxPage = src.numberOfPages
        val start = startPage1Based.coerceIn(1, maxPage)
        val end = endPage1Based.coerceIn(start, maxPage)
        PDDocument().use { out ->
          for (p in start..end) {
            coroutineContext.ensureActive()
            out.importPage(src.getPage(p - 1))
          }
          out.save(target)
        }
      }
      target
    }

  suspend fun organizePdfPages(
    sourceFile: File,
    operations: List<PageEditOperation>,
    outputFile: File = sourceFile,
  ): File =
    withContext(Dispatchers.IO) {
      require(operations.isNotEmpty()) { "A PDF must keep at least one page." }
      PdfBoxInitializer.ensureInitialized(context)
      val temp = File.createTempFile("reorg_", ".pdf", context.cacheDir)
      try {
        PDDocument.load(sourceFile).use { src ->
          PDDocument().use { out ->
            operations.forEach { op ->
              coroutineContext.ensureActive()
              if (op.originalPageIndex in 0 until src.numberOfPages) {
                val imported = out.importPage(src.getPage(op.originalPageIndex))
                val normalizedRot = ((imported.rotation + op.rotationDeltaDegrees) % 360 + 360) % 360
                imported.rotation = normalizedRot
              }
            }
            out.save(temp)
          }
        }
        temp.copyTo(outputFile, overwrite = true)
      } finally {
        temp.delete()
      }
      clearPageCache()
      outputFile
    }

  suspend fun extractTextOffline(file: File, pageIndex: Int): String =
    withContext(Dispatchers.IO) {
      require(file.exists()) { "PDF file could not be found." }
      coroutineContext.ensureActive()
      PdfBoxInitializer.ensureInitialized(context)
      val embeddedText =
        try {
          PDDocument.load(file).use { doc ->
            val safePage = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
            val stripper = PDFTextStripper().apply {
              startPage = safePage + 1
              endPage = safePage + 1
            }
            stripper.getText(doc).trim()
          }
        } catch (e: Throwable) {
          if (e.message?.contains("password", ignoreCase = true) == true ||
              e.message?.contains("decrypt", ignoreCase = true) == true
          ) {
            throw IllegalStateException("This PDF is password-protected. Unlock it first to run OCR.")
          }
          ""
        }

      // Skip heavy rasterization + ML Kit OCR when digital PDF text is already clearly present
      if (embeddedText.count { !it.isWhitespace() } >= 24) {
        return@withContext embeddedText
      }

      coroutineContext.ensureActive()
      val ocrDim = minOf(1440, perfProfile.maxOcrImageDimPx)
      val bitmap = renderPageBitmap(file, pageIndex, targetWidthPx = ocrDim, cacheResult = false)
      val ocrText =
        if (bitmap != null) {
          try {
            runCatching { runMlKitOcr(bitmap).trim() }.getOrDefault("")
          } finally {
            bitmap.recycle()
          }
        } else {
          ""
        }

      when {
        ocrText.isNotBlank() && embeddedText.isBlank() -> ocrText
        embeddedText.isNotBlank() && ocrText.isBlank() -> embeddedText
        ocrText.length > embeddedText.length -> ocrText
        embeddedText.isNotBlank() -> embeddedText
        else -> "(No readable text detected on page ${pageIndex + 1}.)"
      }
    }

  suspend fun extractTextFromImageUri(uri: Uri): String =
    withContext(Dispatchers.IO) {
      UriBoundaryValidator.requireExternalImportUri(context, uri)
      val bitmap =
        context.contentResolver.openInputStream(uri)?.use { input ->
          BitmapFactory.decodeStream(input)
        } ?: throw IllegalArgumentException("Unsupported or unreadable image file.")
      try {
        val text = runMlKitOcr(bitmap).trim()
        text.ifBlank { "(No readable text detected in this image.)" }
      } finally {
        bitmap.recycle()
      }
    }

  suspend fun exportPagesAsJpgs(file: File): List<File> =
    withContext(Dispatchers.IO) {
      val outDir =
        File(exportDirectory, sanitizeName(file.nameWithoutExtension) + "_jpgs").apply {
          mkdirs()
        }
      val results = mutableListOf<File>()
      ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
          for (i in 0 until renderer.pageCount) {
            renderer.openPage(i).use { page ->
              val scale = 1200f / page.width.coerceAtLeast(1)
              val w = (page.width * scale).toInt().coerceIn(300, 1800)
              val h = (page.height * scale).toInt().coerceIn(300, 2400)
              val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
              Canvas(bmp).drawColor(Color.WHITE)
              page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              val imgFile = File(outDir, "${sanitizeName(file.nameWithoutExtension)}_page_${i + 1}.jpg")
              FileOutputStream(imgFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
              }
              bmp.recycle()
              results.add(imgFile)
            }
          }
        }
      }
      results
    }

  suspend fun exportPagesAsPngs(file: File): List<File> =
    withContext(Dispatchers.IO) {
      val outDir =
        File(exportDirectory, sanitizeName(file.nameWithoutExtension) + "_pngs").apply {
          mkdirs()
        }
      val results = mutableListOf<File>()
      ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
          for (i in 0 until renderer.pageCount) {
            renderer.openPage(i).use { page ->
              val scale = 1200f / page.width.coerceAtLeast(1)
              val w = (page.width * scale).toInt().coerceIn(300, 1800)
              val h = (page.height * scale).toInt().coerceIn(300, 2400)
              val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
              Canvas(bmp).drawColor(Color.WHITE)
              page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              val imgFile = File(outDir, "page_${i + 1}.png")
              FileOutputStream(imgFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
              }
              bmp.recycle()
              results.add(imgFile)
            }
          }
        }
      }
      results
    }

  suspend fun applyBatchWatermarkStamp(
    files: List<File>,
    stampText: String,
  ): List<File> =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      val cleanStamp = sanitizePdfText(stampText.trim()).ifBlank { "CONFIDENTIAL" }
      val modified = mutableListOf<File>()
      files.forEach { source ->
        coroutineContext.ensureActive()
        if (!source.exists()) return@forEach
        val target = uniqueFile(pdfDirectory, "${source.nameWithoutExtension}_stamped.pdf")
        PDDocument.load(source).use { doc ->
          for (i in 0 until doc.numberOfPages) {
            val page = doc.getPage(i)
            val box = page.mediaBox ?: PDRectangle.A4
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
              stream ->
              stream.setNonStrokingColor(214, 31, 38)
              stream.beginText()
              stream.setFont(PDType1Font.HELVETICA_BOLD, 28f)
              stream.setTextMatrix(
                Matrix.getRotateInstance(Math.toRadians(28.0), box.width * 0.22f, box.height * 0.42f)
              )
              stream.showText(cleanStamp.take(28))
              stream.endText()
            }
          }
          doc.save(target)
        }
        modified.add(target)
      }
      modified
    }

  suspend fun inspectPdfMetadata(files: List<File>): List<PdfMetadataInfo> =
    withContext(Dispatchers.IO) {
      PdfBoxInitializer.ensureInitialized(context)
      files.mapNotNull { file ->
        coroutineContext.ensureActive()
        if (!file.exists()) return@mapNotNull null
        PDDocument.load(file).use { doc ->
          val info = doc.documentInformation
          val firstBox = if (doc.numberOfPages > 0) doc.getPage(0).mediaBox else PDRectangle.A4
          PdfMetadataInfo(
            fileName = file.name,
            pageCount = doc.numberOfPages,
            fileSizeBytes = file.length(),
            title = info.title?.ifBlank { "—" } ?: "—",
            author = info.author?.ifBlank { "—" } ?: "—",
            producer = info.producer?.ifBlank { "Pocket PDF Tools" } ?: "Pocket PDF Tools",
            pageSizeSummary = "${firstBox.width.toInt()} × ${firstBox.height.toInt()} pt",
          )
        }
      }
    }

  suspend fun inspectPageTextSpans(
    file: File,
    pageIndex: Int,
  ): PdfContentTextEditor.PageInspectionResult =
    PdfEditorEngine(context).inspectPageText(file, pageIndex, 0)

  suspend fun recognizeScannedPageWords(
    file: File,
    pageIndex: Int,
  ): List<PdfWordBox> =
    PdfEditorEngine(context).recognizeScannedPageTextWords(file, pageIndex, 0)

  suspend fun copyFileToUri(sourceFile: File, destinationUri: Uri) =
    withContext(Dispatchers.IO) {
      context.contentResolver.openOutputStream(destinationUri)?.use { out ->
        sourceFile.inputStream().use { input -> input.copyTo(out) }
      } ?: error("Cannot write to export destination.")
    }

  suspend fun copyPdfToUri(sourceFile: File, destinationUri: Uri) =
    copyFileToUri(sourceFile, destinationUri)

  suspend fun rehydrateFileFromUriIfAccessible(uri: Uri, targetFile: File): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
        UriBoundaryValidator.requireExternalImportUri(context, uri)
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tempFile = File(context.cacheDir, "rehydrate_${System.currentTimeMillis()}_${targetFile.name}")
        try {
          val copied =
            context.contentResolver.openInputStream(uri)?.use { input ->
              FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return@runCatching false
          if (copied <= 0L || !tempFile.exists() || tempFile.length() == 0L) {
            return@runCatching false
          }
          tempFile.copyTo(targetFile, overwrite = true)
          true
        } finally {
          if (tempFile.exists()) tempFile.delete()
        }
      }.getOrDefault(false)
    }

  private fun applyScanEnhancement(src: Bitmap): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val cm =
      ColorMatrix(
        floatArrayOf(
          1.22f, 0f, 0f, 0f, 12f,
          0f, 1.22f, 0f, 0f, 12f,
          0f, 0f, 1.22f, 0f, 12f,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
    canvas.drawBitmap(src, 0f, 0f, paint)
    return out
  }

  private suspend fun runMlKitOcr(bitmap: Bitmap): String =
    suspendCancellableCoroutine { continuation ->
      val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
      val image = InputImage.fromBitmap(bitmap, 0)
      recognizer
        .process(image)
        .addOnSuccessListener { result ->
          recognizer.close()
          if (continuation.isActive) continuation.resume(result.text)
        }
        .addOnFailureListener { exc ->
          recognizer.close()
          if (continuation.isActive) continuation.resumeWithException(exc)
        }
    }

  private fun resolveDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx != -1 && cursor.moveToFirst()) return cursor.getString(idx)
    }
    return uri.lastPathSegment
  }

  private fun sanitizeName(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "Document" }

  private fun ensurePdfExtension(name: String): String =
    if (name.lowercase().endsWith(".pdf")) name else "$name.pdf"

  private fun sanitizePdfText(input: String): String =
    input.replace(Regex("[^\\x20-\\x7E]"), " ")

  private fun uniqueFile(dir: File, fileName: String): File {
    var candidate = File(dir, fileName)
    if (!candidate.exists()) return candidate
    val ext = if (fileName.contains('.')) ".${fileName.substringAfterLast('.')}" else ""
    val base = fileName.removeSuffix(ext)
    var idx = 1
    while (candidate.exists()) {
      candidate = File(dir, "${base}_$idx$ext")
      idx++
    }
    return candidate
  }
}
