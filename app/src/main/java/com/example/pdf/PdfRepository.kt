package com.example.pdf

import android.graphics.Bitmap
import android.net.Uri
import com.example.data.ManagedPdfDao
import com.example.data.ManagedPdfEntity
import java.io.File
import kotlinx.coroutines.flow.Flow

class PdfRepository(
  private val pdfDao: ManagedPdfDao,
  private val pdfEngine: PdfEngine,
  private val imageProjectStore: ImageToPdfProjectStore? = null,
) {
  val allPdfs: Flow<List<ManagedPdfEntity>> = pdfDao.observeAllPdfs()

  suspend fun ensureStarterSampleIfEmpty() {
    if (pdfDao.countPdfs() == 0) {
      val sample = pdfEngine.createStarterSamplePdf()
      registerFile(sample)
    }
  }

  suspend fun getPdfById(id: Long): ManagedPdfEntity? = pdfDao.getPdfById(id)

  suspend fun countPdfs(): Int = pdfDao.countPdfs()

  suspend fun importPdf(uri: Uri): ManagedPdfEntity {
    val (file, _) = pdfEngine.importPdfFromUri(uri)
    return registerDocumentFile(
      file = file,
      format = com.example.document.DocumentFormat.PDF,
      sourceUriString = uri.toString(),
    )
  }

  suspend fun ensureDocumentFileAvailable(doc: ManagedPdfEntity): ManagedPdfEntity? {
    val localFile = File(doc.filePath)
    if (localFile.exists() && localFile.canRead()) {
      return doc
    }
    val rawUri = doc.sourceUriString?.takeIf { it.isNotBlank() } ?: return null
    val parsedUri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return null
    val restored = pdfEngine.rehydrateFileFromUriIfAccessible(parsedUri, localFile)
    if (!restored || !localFile.exists()) {
      return null
    }
    return refreshDocumentFileStats(doc)
  }

  suspend fun createBlankNotePdf(title: String, body: String): ManagedPdfEntity {
    val file = pdfEngine.createBlankNotePdf(title, body)
    return registerFile(file)
  }

  suspend fun createPdfFromImages(
    uris: List<Uri>,
    outputName: String,
    enhanceScan: Boolean = false,
  ): ManagedPdfEntity {
    val file = pdfEngine.imagesToPdf(uris, outputName, enhanceScan = enhanceScan)
    return registerFile(file)
  }

  suspend fun createAdvancedPdfFromImages(
    items: List<EditablePdfImage>,
    settings: ImageToPdfSettings,
    existingProjectId: String? = null,
    overwriteTargetPdf: ManagedPdfEntity? = null,
  ): ManagedPdfEntity {
    val savedEntity: ManagedPdfEntity =
      if (overwriteTargetPdf != null) {
        val targetFile = File(overwriteTargetPdf.filePath)
        pdfEngine.createAdvancedImagesToPdfAtTarget(items, settings, targetFile)
        val count = pdfEngine.getPageCount(targetFile)
        val updated =
          overwriteTargetPdf.copy(
            pageCount = count,
            fileSizeBytes = targetFile.length(),
            modifiedAtMs = System.currentTimeMillis(),
          )
        pdfDao.updatePdf(updated)
        updated
      } else {
        val file = pdfEngine.createAdvancedImagesToPdf(items, settings)
        registerFile(file)
      }
    imageProjectStore?.saveOrUpdateProject(
      projectId = if (overwriteTargetPdf != null) existingProjectId else null,
      managedPdfId = savedEntity.id,
      pdfFilePath = savedEntity.filePath,
      items = items,
      settings = settings,
    )
    return savedEntity
  }

  suspend fun getImageProjectForPdf(pdf: ManagedPdfEntity): ImageProjectRecord? =
    imageProjectStore?.findProjectForPdf(pdf.id, pdf.filePath)

  suspend fun getImageProjectById(projectId: String): ImageProjectRecord? =
    imageProjectStore?.findProjectById(projectId)

  suspend fun createIdCardPdf(frontUri: Uri?, backUri: Uri?, outputName: String): ManagedPdfEntity {
    val file = pdfEngine.createIdCardPdf(frontUri, backUri, outputName)
    return registerFile(file)
  }

  suspend fun convertDocxToPdf(uri: Uri): ManagedPdfEntity {
    val file = pdfEngine.convertDocxToPdf(uri)
    return registerFile(file)
  }

  suspend fun convertPptxToPdf(uri: Uri): ManagedPdfEntity {
    val file = pdfEngine.convertPptxToPdf(uri)
    return registerFile(file)
  }

  suspend fun compressPdf(
    pdf: ManagedPdfEntity,
    quality: CompressionQuality = CompressionQuality.MEDIUM,
  ): Pair<ManagedPdfEntity, CompressionReport> {
    val report = pdfEngine.compressPdf(File(pdf.filePath), quality)
    val saved = if (report.retainedOriginal) pdf else registerFile(report.outputFile)
    return saved to report
  }

  suspend fun lockPdf(pdf: ManagedPdfEntity, password: String): ManagedPdfEntity {
    val locked = pdfEngine.lockPdfWithPassword(File(pdf.filePath), password)
    return registerFile(locked)
  }

  suspend fun unlockPdf(pdf: ManagedPdfEntity, password: String): ManagedPdfEntity {
    val unlocked = pdfEngine.unlockPdfWithPassword(File(pdf.filePath), password)
    return registerFile(unlocked)
  }

  suspend fun mergePdfs(pdfs: List<ManagedPdfEntity>, outputName: String): ManagedPdfEntity {
    val merged = pdfEngine.mergePdfs(pdfs.map { File(it.filePath) }, outputName)
    return registerFile(merged)
  }

  suspend fun splitPdf(
    pdf: ManagedPdfEntity,
    startPage: Int,
    endPage: Int,
    outputName: String,
  ): ManagedPdfEntity {
    val split = pdfEngine.splitPdf(File(pdf.filePath), startPage, endPage, outputName)
    return registerFile(split)
  }

  suspend fun addTextAnnotation(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    text: String,
    yPercent: Float = 0.15f,
  ) {
    val file = File(pdf.filePath)
    pdfEngine.addTextAnnotation(file, pageIndex, text, yPercent)
    pdfEngine.invalidateFileCache(file)
    pdfDao.updatePdf(
      pdf.copy(fileSizeBytes = file.length(), modifiedAtMs = System.currentTimeMillis())
    )
  }

  suspend fun applyDoodle(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    strokes: List<DoodleStrokeData>,
  ) {
    val file = File(pdf.filePath)
    pdfEngine.applyDoodleStrokes(file, pageIndex, strokes)
    pdfEngine.invalidateFileCache(file)
    pdfDao.updatePdf(
      pdf.copy(fileSizeBytes = file.length(), modifiedAtMs = System.currentTimeMillis())
    )
  }

  suspend fun applySignature(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    signatureBitmap: Bitmap,
    normX: Float = 0.72f,
    normY: Float = 0.84f,
    widthFraction: Float = 0.28f,
    rotationDegrees: Float = 0f,
  ) {
    val file = File(pdf.filePath)
    pdfEngine.applySignatureBitmap(
      sourceFile = file,
      pageIndex = pageIndex,
      signatureBitmap = signatureBitmap,
      normCenterX = normX,
      normCenterY = normY,
      widthFraction = widthFraction,
      rotationDegrees = rotationDegrees,
    )
    pdfEngine.invalidateFileCache(file)
    pdfDao.updatePdf(
      pdf.copy(fileSizeBytes = file.length(), modifiedAtMs = System.currentTimeMillis())
    )
  }

  suspend fun organizePages(pdf: ManagedPdfEntity, operations: List<PageEditOperation>) {
    val file = File(pdf.filePath)
    pdfEngine.organizePdfPages(file, operations, file)
    pdfEngine.invalidateFileCache(file)
    val count = pdfEngine.getPageCount(file)
    pdfDao.updatePdf(
      pdf.copy(
        pageCount = count,
        fileSizeBytes = file.length(),
        modifiedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun addTextMarkup(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    markupType: TextMarkupType,
    startXNorm: Float,
    startYNorm: Float,
    endXNorm: Float,
    endYNorm: Float,
    argbColor: Int,
  ) {
    val file = File(pdf.filePath)
    pdfEngine.addTextMarkupAnnotation(
      file, pageIndex, markupType, startXNorm, startYNorm, endXNorm, endYNorm, argbColor
    )
    pdfEngine.invalidateFileCache(file)
    pdfDao.updatePdf(
      pdf.copy(fileSizeBytes = file.length(), modifiedAtMs = System.currentTimeMillis())
    )
  }

  suspend fun addShape(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    shapeType: PdfShapeType,
    startXNorm: Float,
    startYNorm: Float,
    endXNorm: Float,
    endYNorm: Float,
    argbColor: Int,
    strokeWidthPt: Float = 2.5f,
  ) {
    val file = File(pdf.filePath)
    pdfEngine.addShapeAnnotation(
      file, pageIndex, shapeType, startXNorm, startYNorm, endXNorm, endYNorm, argbColor, strokeWidthPt
    )
    pdfEngine.invalidateFileCache(file)
    pdfDao.updatePdf(
      pdf.copy(fileSizeBytes = file.length(), modifiedAtMs = System.currentTimeMillis())
    )
  }

  suspend fun addStickyNote(
    pdf: ManagedPdfEntity,
    pageIndex: Int,
    noteTitle: String,
    noteBody: String,
  ) {
    val file = File(pdf.filePath)
    pdfEngine.addStickyNoteComment(file, pageIndex, noteTitle, noteBody)
    pdfEngine.invalidateFileCache(file)
    pdfDao.updatePdf(
      pdf.copy(fileSizeBytes = file.length(), modifiedAtMs = System.currentTimeMillis())
    )
  }

  suspend fun insertBlankPage(pdf: ManagedPdfEntity, afterPageIndex: Int) {
    val file = File(pdf.filePath)
    pdfEngine.insertBlankPage(file, afterPageIndex)
    pdfEngine.invalidateFileCache(file)
    val count = pdfEngine.getPageCount(file)
    pdfDao.updatePdf(
      pdf.copy(
        pageCount = count,
        fileSizeBytes = file.length(),
        modifiedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun savePdfAsCopy(pdf: ManagedPdfEntity, newDisplayName: String): ManagedPdfEntity {
    val copied = pdfEngine.saveAsCopy(File(pdf.filePath), newDisplayName)
    return registerFile(copied)
  }

  suspend fun renamePdf(pdf: ManagedPdfEntity, newNameRaw: String) {
    val cleanBase = newNameRaw.replace(Regex("[^A-Za-z0-9._ -]"), "_").trim()
    if (cleanBase.isBlank()) return
    val format = com.example.document.DocumentFormat.fromManagedEntity(pdf)
    val ext = format.extension.ifBlank { "pdf" }
    val finalName =
      if (cleanBase.lowercase().endsWith(".${ext.lowercase()}")) cleanBase
      else "$cleanBase.$ext"
    val oldFile = File(pdf.filePath)
    val fallbackDir =
      if (format == com.example.document.DocumentFormat.PDF) pdfEngine.pdfDirectory
      else pdfEngine.documentsDirectory
    val targetFile = File(oldFile.parentFile ?: fallbackDir, finalName)
    if (oldFile.exists() && !targetFile.exists()) {
      pdfEngine.invalidateFileCache(oldFile)
      oldFile.renameTo(targetFile)
      pdfDao.updatePdf(
        pdf.copy(
          displayName = targetFile.name,
          filePath = targetFile.absolutePath,
          modifiedAtMs = System.currentTimeMillis(),
        )
      )
      imageProjectStore?.updateLinkedPdfReference(
        oldFilePath = oldFile.absolutePath,
        newFilePath = targetFile.absolutePath,
        newDisplayFileName = targetFile.name,
        newPdfId = pdf.id,
      )
    } else if (oldFile.exists()) {
      pdfDao.updatePdf(pdf.copy(displayName = finalName, modifiedAtMs = System.currentTimeMillis()))
    }
  }

  suspend fun deletePdf(pdf: ManagedPdfEntity) {
    val file = File(pdf.filePath)
    pdfEngine.invalidateFileCache(file)
    file.delete()
    imageProjectStore?.deleteProjectForPdf(pdf.filePath)
    pdfDao.deletePdfById(pdf.id)
  }

  suspend fun stampBatch(pdfs: List<ManagedPdfEntity>, stampText: String): List<ManagedPdfEntity> {
    val created = pdfEngine.applyBatchWatermarkStamp(pdfs.map { File(it.filePath) }, stampText)
    return created.map { registerFile(it) }
  }

  suspend fun saveBuiltFileToLibrary(builtFile: File, desiredName: String): ManagedPdfEntity {
    val saved = pdfEngine.saveAsCopy(builtFile, desiredName)
    return registerFile(saved)
  }

  suspend fun overwriteManagedPdfFile(pdfId: Long, rebuiltFile: File): ManagedPdfEntity {
    val existing = pdfDao.getPdfById(pdfId) ?: throw IllegalStateException("Original library PDF not found.")
    val targetFile = File(existing.filePath)
    val backupFile = File(targetFile.parentFile ?: pdfEngine.pdfDirectory, ".backup_${targetFile.name}")
    if (targetFile.exists()) targetFile.copyTo(backupFile, overwrite = true)
    try {
      rebuiltFile.copyTo(targetFile, overwrite = true)
      pdfEngine.clearPageCache()
      val count = pdfEngine.getPageCount(targetFile)
      val updated =
        existing.copy(
          pageCount = count,
          fileSizeBytes = targetFile.length(),
          modifiedAtMs = System.currentTimeMillis(),
        )
      pdfDao.updatePdf(updated)
      backupFile.delete()
      return updated
    } catch (t: Throwable) {
      if (backupFile.exists()) backupFile.copyTo(targetFile, overwrite = true)
      backupFile.delete()
      throw t
    }
  }

  suspend fun importDocument(uri: Uri): ManagedPdfEntity {
    val imported = pdfEngine.importAnyDocumentFromUri(uri)
    return registerDocumentFile(
      file = imported.file,
      format = imported.format,
      sourceUriString = uri.toString(),
    )
  }

  suspend fun convertDocumentToPdf(doc: ManagedPdfEntity): ManagedPdfEntity {
    val format = com.example.document.DocumentFormat.fromManagedEntity(doc)
    val converted = pdfEngine.convertAnyDocumentToPdf(File(doc.filePath), format)
    return registerFile(converted)
  }

  suspend fun toggleFavorite(doc: ManagedPdfEntity): ManagedPdfEntity {
    val next = !doc.isFavorite
    pdfDao.setFavorite(doc.id, next)
    return doc.copy(isFavorite = next)
  }

  suspend fun markDocumentOpened(id: Long) {
    pdfDao.touchLastOpened(id, System.currentTimeMillis())
  }

  suspend fun refreshDocumentFileStats(doc: ManagedPdfEntity): ManagedPdfEntity {
    val file = File(doc.filePath)
    val format = com.example.document.DocumentFormat.fromManagedEntity(doc)
    val units =
      if (format == com.example.document.DocumentFormat.PDF) {
        pdfEngine.getPageCount(file)
      } else {
        com.example.document.UniversalDocumentFacade.estimateLogicalUnitCount(file, format)
      }
    val updated =
      doc.copy(
        pageCount = units,
        fileSizeBytes = file.length(),
        modifiedAtMs = System.currentTimeMillis(),
      )
    pdfDao.updatePdf(updated)
    return updated
  }

  suspend fun registerDocumentFile(
    file: File,
    format: com.example.document.DocumentFormat,
    sourceUriString: String? = null,
  ): ManagedPdfEntity {
    val units =
      if (format == com.example.document.DocumentFormat.PDF) {
        pdfEngine.getPageCount(file)
      } else {
        com.example.document.UniversalDocumentFacade.estimateLogicalUnitCount(file, format)
      }
    val now = System.currentTimeMillis()
    val entity =
      ManagedPdfEntity(
        displayName = file.name,
        filePath = file.absolutePath,
        pageCount = units,
        fileSizeBytes = file.length(),
        createdAtMs = now,
        modifiedAtMs = now,
        mimeType = format.primaryMimeType,
        documentFormat = format.name,
        sourceUriString = sourceUriString,
        isFavorite = false,
        lastOpenedAtMs = now,
      )
    val id = pdfDao.insertPdf(entity)
    return entity.copy(id = id)
  }

  suspend fun registerFile(file: File): ManagedPdfEntity {
    val detected =
      com.example.document.DocumentTypeDetector.detectFile(file).format.let {
        if (it == com.example.document.DocumentFormat.UNSUPPORTED) {
          com.example.document.DocumentFormat.PDF
        } else {
          it
        }
      }
    return registerDocumentFile(file, detected)
  }
}
