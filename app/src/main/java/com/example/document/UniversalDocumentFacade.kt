package com.example.document

import android.content.Context
import java.io.File

object UniversalDocumentFacade {

  fun loadDocument(file: File, declaredMime: String? = null): UniversalDocumentContent {
    val detected = DocumentTypeDetector.detectFile(file, declaredMime)
    require(detected.format != DocumentFormat.UNSUPPORTED && detected.isVerifiedContent) {
      detected.errorMessage ?: "Unsupported or unreadable file format."
    }
    return when (detected.format) {
      DocumentFormat.DOC,
      DocumentFormat.DOCX,
      DocumentFormat.ODT ->
        UniversalDocumentContent.Word(WordOdfDocumentEngine.parseWordOrOdt(file, detected.format))
      DocumentFormat.XLS,
      DocumentFormat.XLSX,
      DocumentFormat.CSV,
      DocumentFormat.ODS ->
        UniversalDocumentContent.Spreadsheet(
          SpreadsheetDocumentEngine.parseSpreadsheet(file, detected.format)
        )
      DocumentFormat.PPT,
      DocumentFormat.PPTX,
      DocumentFormat.ODP ->
        UniversalDocumentContent.Presentation(
          PresentationDocumentEngine.parsePresentation(file, detected.format)
        )
      DocumentFormat.TXT,
      DocumentFormat.MD,
      DocumentFormat.RTF,
      DocumentFormat.HTML ->
        UniversalDocumentContent.TextMarkup(
          TextMarkupDocumentEngine.parseTextOrMarkup(file, detected.format)
        )
      DocumentFormat.JPG,
      DocumentFormat.PNG,
      DocumentFormat.WEBP,
      DocumentFormat.BMP ->
        UniversalDocumentContent.Image(ImageDocumentEngine.inspectImage(file, detected.format))
      DocumentFormat.PDF ->
        error("PDF files should be opened using the native PDF viewer/editor workspace.")
      DocumentFormat.UNSUPPORTED ->
        error(detected.errorMessage ?: "Unsupported document format.")
    }
  }

  fun convertFileToPdf(context: Context, inputFile: File, format: DocumentFormat, outputPdf: File) {
    when (format) {
      DocumentFormat.DOC,
      DocumentFormat.DOCX,
      DocumentFormat.ODT -> {
        val parsed = WordOdfDocumentEngine.parseWordOrOdt(inputFile, format)
        WordOdfDocumentEngine.convertToPdf(context, parsed, outputPdf)
      }
      DocumentFormat.XLS,
      DocumentFormat.XLSX,
      DocumentFormat.CSV,
      DocumentFormat.ODS -> {
        val parsed = SpreadsheetDocumentEngine.parseSpreadsheet(inputFile, format)
        SpreadsheetDocumentEngine.convertToPdf(context, parsed, outputPdf)
      }
      DocumentFormat.PPT,
      DocumentFormat.PPTX,
      DocumentFormat.ODP -> {
        val parsed = PresentationDocumentEngine.parsePresentation(inputFile, format)
        PresentationDocumentEngine.convertToPdf(context, parsed, outputPdf)
      }
      DocumentFormat.TXT,
      DocumentFormat.MD,
      DocumentFormat.RTF,
      DocumentFormat.HTML -> {
        val parsed = TextMarkupDocumentEngine.parseTextOrMarkup(inputFile, format)
        TextMarkupDocumentEngine.convertToPdf(context, format, parsed.editableText, outputPdf)
      }
      DocumentFormat.JPG,
      DocumentFormat.PNG,
      DocumentFormat.WEBP,
      DocumentFormat.BMP -> {
        ImageDocumentEngine.convertImageToPdf(context, inputFile, outputPdf)
      }
      DocumentFormat.PDF -> {
        inputFile.copyTo(outputPdf, overwrite = true)
      }
      DocumentFormat.UNSUPPORTED -> {
        error("Cannot convert unsupported file ${inputFile.name} to PDF.")
      }
    }
  }

  fun estimateLogicalUnitCount(file: File, format: DocumentFormat): Int {
    return runCatching {
      when (format) {
        DocumentFormat.DOC,
        DocumentFormat.DOCX,
        DocumentFormat.ODT -> {
          val parsed = WordOdfDocumentEngine.parseWordOrOdt(file, format)
          maxOf(1, (parsed.paragraphs.size + 14) / 15)
        }
        DocumentFormat.XLS,
        DocumentFormat.XLSX,
        DocumentFormat.CSV,
        DocumentFormat.ODS -> {
          SpreadsheetDocumentEngine.parseSpreadsheet(file, format).sheets.size.coerceAtLeast(1)
        }
        DocumentFormat.PPT,
        DocumentFormat.PPTX,
        DocumentFormat.ODP -> {
          PresentationDocumentEngine.parsePresentation(file, format).slides.size.coerceAtLeast(1)
        }
        DocumentFormat.TXT,
        DocumentFormat.MD,
        DocumentFormat.RTF,
        DocumentFormat.HTML -> {
          val text = TextMarkupDocumentEngine.parseTextOrMarkup(file, format).editableText
          maxOf(1, (text.lines().size + 39) / 40)
        }
        DocumentFormat.JPG,
        DocumentFormat.PNG,
        DocumentFormat.WEBP,
        DocumentFormat.BMP -> 1
        else -> 1
      }
    }.getOrDefault(1)
  }
}
