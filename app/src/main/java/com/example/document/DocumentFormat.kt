package com.example.document

import com.example.data.ManagedPdfEntity

enum class DocumentFamily(val label: String) {
  PDF("PDF"),
  WORD("Word"),
  SPREADSHEET("Spreadsheet"),
  PRESENTATION("Presentation"),
  TEXT("Text & Markup"),
  OPENDOCUMENT("OpenDocument"),
  IMAGE("Image"),
  UNSUPPORTED("Unsupported"),
}

enum class EditingSupportLevel {
  FULL_PDF_WORKSPACE,
  DIRECT_STRUCTURED_EDIT,
  DIRECT_TEXT_EDIT,
  READ_ONLY_WITH_CONVERT,
  IMAGE_VIEW_AND_CONVERT,
  UNSUPPORTED,
}

enum class DocumentFormat(
  val extension: String,
  val shortBadge: String,
  val displayLabel: String,
  val primaryMimeType: String,
  val alternateMimeTypes: Set<String>,
  val family: DocumentFamily,
  val editingLevel: EditingSupportLevel,
  val supportsPdfConversion: Boolean,
) {
  PDF(
    extension = "pdf",
    shortBadge = "PDF",
    displayLabel = "PDF Document",
    primaryMimeType = "application/pdf",
    alternateMimeTypes = setOf("application/x-pdf"),
    family = DocumentFamily.PDF,
    editingLevel = EditingSupportLevel.FULL_PDF_WORKSPACE,
    supportsPdfConversion = false,
  ),
  DOC(
    extension = "doc",
    shortBadge = "DOC",
    displayLabel = "Word 97-2003 (.doc)",
    primaryMimeType = "application/msword",
    alternateMimeTypes = setOf("application/vnd.ms-word"),
    family = DocumentFamily.WORD,
    editingLevel = EditingSupportLevel.READ_ONLY_WITH_CONVERT,
    supportsPdfConversion = true,
  ),
  DOCX(
    extension = "docx",
    shortBadge = "DOCX",
    displayLabel = "Word Document (.docx)",
    primaryMimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.WORD,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  XLS(
    extension = "xls",
    shortBadge = "XLS",
    displayLabel = "Excel 97-2003 (.xls)",
    primaryMimeType = "application/vnd.ms-excel",
    alternateMimeTypes = setOf("application/msexcel"),
    family = DocumentFamily.SPREADSHEET,
    editingLevel = EditingSupportLevel.READ_ONLY_WITH_CONVERT,
    supportsPdfConversion = true,
  ),
  XLSX(
    extension = "xlsx",
    shortBadge = "XLSX",
    displayLabel = "Excel Workbook (.xlsx)",
    primaryMimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.SPREADSHEET,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  CSV(
    extension = "csv",
    shortBadge = "CSV",
    displayLabel = "Comma-Separated (.csv)",
    primaryMimeType = "text/csv",
    alternateMimeTypes = setOf("text/comma-separated-values", "application/csv"),
    family = DocumentFamily.SPREADSHEET,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  PPT(
    extension = "ppt",
    shortBadge = "PPT",
    displayLabel = "PowerPoint 97-2003 (.ppt)",
    primaryMimeType = "application/vnd.ms-powerpoint",
    alternateMimeTypes = setOf("application/mspowerpoint"),
    family = DocumentFamily.PRESENTATION,
    editingLevel = EditingSupportLevel.READ_ONLY_WITH_CONVERT,
    supportsPdfConversion = true,
  ),
  PPTX(
    extension = "pptx",
    shortBadge = "PPTX",
    displayLabel = "PowerPoint (.pptx)",
    primaryMimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.PRESENTATION,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  TXT(
    extension = "txt",
    shortBadge = "TXT",
    displayLabel = "Plain Text (.txt)",
    primaryMimeType = "text/plain",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.TEXT,
    editingLevel = EditingSupportLevel.DIRECT_TEXT_EDIT,
    supportsPdfConversion = true,
  ),
  RTF(
    extension = "rtf",
    shortBadge = "RTF",
    displayLabel = "Rich Text (.rtf)",
    primaryMimeType = "application/rtf",
    alternateMimeTypes = setOf("text/rtf"),
    family = DocumentFamily.TEXT,
    editingLevel = EditingSupportLevel.DIRECT_TEXT_EDIT,
    supportsPdfConversion = true,
  ),
  MD(
    extension = "md",
    shortBadge = "MD",
    displayLabel = "Markdown (.md)",
    primaryMimeType = "text/markdown",
    alternateMimeTypes = setOf("text/x-markdown"),
    family = DocumentFamily.TEXT,
    editingLevel = EditingSupportLevel.DIRECT_TEXT_EDIT,
    supportsPdfConversion = true,
  ),
  ODT(
    extension = "odt",
    shortBadge = "ODT",
    displayLabel = "OpenDocument Text (.odt)",
    primaryMimeType = "application/vnd.oasis.opendocument.text",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.OPENDOCUMENT,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  ODS(
    extension = "ods",
    shortBadge = "ODS",
    displayLabel = "OpenDocument Sheet (.ods)",
    primaryMimeType = "application/vnd.oasis.opendocument.spreadsheet",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.OPENDOCUMENT,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  ODP(
    extension = "odp",
    shortBadge = "ODP",
    displayLabel = "OpenDocument Slides (.odp)",
    primaryMimeType = "application/vnd.oasis.opendocument.presentation",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.OPENDOCUMENT,
    editingLevel = EditingSupportLevel.DIRECT_STRUCTURED_EDIT,
    supportsPdfConversion = true,
  ),
  HTML(
    extension = "html",
    shortBadge = "HTML",
    displayLabel = "HTML Document",
    primaryMimeType = "text/html",
    alternateMimeTypes = setOf("application/xhtml+xml"),
    family = DocumentFamily.TEXT,
    editingLevel = EditingSupportLevel.DIRECT_TEXT_EDIT,
    supportsPdfConversion = true,
  ),
  JPG(
    extension = "jpg",
    shortBadge = "JPG",
    displayLabel = "JPEG Image",
    primaryMimeType = "image/jpeg",
    alternateMimeTypes = setOf("image/jpg"),
    family = DocumentFamily.IMAGE,
    editingLevel = EditingSupportLevel.IMAGE_VIEW_AND_CONVERT,
    supportsPdfConversion = true,
  ),
  PNG(
    extension = "png",
    shortBadge = "PNG",
    displayLabel = "PNG Image",
    primaryMimeType = "image/png",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.IMAGE,
    editingLevel = EditingSupportLevel.IMAGE_VIEW_AND_CONVERT,
    supportsPdfConversion = true,
  ),
  WEBP(
    extension = "webp",
    shortBadge = "WEBP",
    displayLabel = "WebP Image",
    primaryMimeType = "image/webp",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.IMAGE,
    editingLevel = EditingSupportLevel.IMAGE_VIEW_AND_CONVERT,
    supportsPdfConversion = true,
  ),
  BMP(
    extension = "bmp",
    shortBadge = "BMP",
    displayLabel = "BMP Image",
    primaryMimeType = "image/bmp",
    alternateMimeTypes = setOf("image/x-ms-bmp"),
    family = DocumentFamily.IMAGE,
    editingLevel = EditingSupportLevel.IMAGE_VIEW_AND_CONVERT,
    supportsPdfConversion = true,
  ),
  UNSUPPORTED(
    extension = "",
    shortBadge = "FILE",
    displayLabel = "Unsupported Format",
    primaryMimeType = "application/octet-stream",
    alternateMimeTypes = emptySet(),
    family = DocumentFamily.UNSUPPORTED,
    editingLevel = EditingSupportLevel.UNSUPPORTED,
    supportsPdfConversion = false,
  );

  val isEditableDirectly: Boolean
    get() =
      editingLevel == EditingSupportLevel.FULL_PDF_WORKSPACE ||
        editingLevel == EditingSupportLevel.DIRECT_STRUCTURED_EDIT ||
        editingLevel == EditingSupportLevel.DIRECT_TEXT_EDIT

  val isImage: Boolean
    get() = family == DocumentFamily.IMAGE

  val isPdf: Boolean
    get() = this == PDF

  companion object {
    val SUPPORTED_FORMATS: List<DocumentFormat> = entries.filter { it != UNSUPPORTED }

    val SUPPORTED_EXTENSIONS: Set<String> =
      SUPPORTED_FORMATS.flatMap { fmt ->
        if (fmt == HTML) listOf("html", "htm")
        else if (fmt == JPG) listOf("jpg", "jpeg")
        else listOf(fmt.extension)
      }.toSet()

    val ALL_OPEN_MIME_TYPES: Array<String> =
      SUPPORTED_FORMATS.flatMap { listOf(it.primaryMimeType) + it.alternateMimeTypes }
        .distinct()
        .toTypedArray()

    fun fromExtension(ext: String?): DocumentFormat? {
      val normalized = ext?.trim()?.lowercase()?.removePrefix(".") ?: return null
      return when (normalized) {
        "htm", "html" -> HTML
        "jpeg", "jpg" -> JPG
        else -> SUPPORTED_FORMATS.firstOrNull { it.extension == normalized }
      }
    }

    fun fromMimeType(mime: String?): DocumentFormat? {
      val normalized = mime?.substringBefore(';')?.trim()?.lowercase() ?: return null
      return SUPPORTED_FORMATS.firstOrNull {
        it.primaryMimeType == normalized || normalized in it.alternateMimeTypes
      }
    }

    fun fromManagedEntity(entity: ManagedPdfEntity): DocumentFormat {
      entries.firstOrNull { it.name == entity.documentFormat && it != UNSUPPORTED }?.let {
        return it
      }
      fromExtension(entity.filePath.substringAfterLast('.', ""))?.let { return it }
      fromExtension(entity.displayName.substringAfterLast('.', ""))?.let { return it }
      fromMimeType(entity.mimeType)?.let { return it }
      return PDF
    }
  }
}
