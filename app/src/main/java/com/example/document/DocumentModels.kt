package com.example.document

import java.io.File

enum class TextAlignOption(val label: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right"),
  JUSTIFY("Justify"),
}

data class WordParagraph(
  val id: String,
  val text: String,
  val isHeading: Boolean = false,
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val isUnderline: Boolean = false,
  val fontSizeSp: Float = 14f,
  val colorHex: String = "#1E1B18",
  val alignment: TextAlignOption = TextAlignOption.LEFT,
  val isListItem: Boolean = false,
  val isPageBreakBefore: Boolean = false,
)

data class ParsedWordDocument(
  val format: DocumentFormat,
  val title: String,
  val paragraphs: List<WordParagraph>,
  val isReadOnly: Boolean = false,
  val limitationNote: String? = null,
  val preservedTableCount: Int = 0,
  val preservedImageCount: Int = 0,
)

data class SheetCell(
  val row: Int,
  val col: Int,
  val rawInput: String,
  val displayValue: String,
  val formula: String? = null,
)

data class SheetTab(
  val name: String,
  val rowCount: Int,
  val colCount: Int,
  val cells: Map<Pair<Int, Int>, SheetCell>,
) {
  fun cellAt(row: Int, col: Int): SheetCell? = cells[row to col]
}

data class ParsedSpreadsheet(
  val format: DocumentFormat,
  val title: String,
  val sheets: List<SheetTab>,
  val isReadOnly: Boolean = false,
  val limitationNote: String? = null,
)

data class SlideTextElement(
  val id: String,
  val shapeIndex: Int,
  val paragraphIndex: Int,
  val text: String,
  val isTitle: Boolean = false,
  val isBold: Boolean = false,
  val isItalic: Boolean = false,
  val fontSizeSp: Float = 16f,
  val colorHex: String = "#1E1B18",
)

data class SlideEmbeddedImage(
  val name: String,
  val mimeType: String,
  val bytes: ByteArray,
)

data class SlideData(
  val slideNumber: Int,
  val title: String,
  val textElements: List<SlideTextElement>,
  val images: List<SlideEmbeddedImage> = emptyList(),
)

data class ParsedPresentation(
  val format: DocumentFormat,
  val title: String,
  val slides: List<SlideData>,
  val isReadOnly: Boolean = false,
  val limitationNote: String? = null,
)

data class ParsedTextDocument(
  val format: DocumentFormat,
  val title: String,
  val editableText: String,
  val rawSource: String,
  val encodingName: String = "UTF-8",
  val isReadOnly: Boolean = false,
  val limitationNote: String? = null,
)

data class ImageDocumentInfo(
  val format: DocumentFormat,
  val title: String,
  val widthPx: Int,
  val heightPx: Int,
  val rotationDegrees: Int,
  val fileSizeBytes: Long,
)

sealed interface UniversalDocumentContent {
  val format: DocumentFormat
  val title: String
  val isReadOnly: Boolean
  val limitationNote: String?

  data class Word(val doc: ParsedWordDocument) : UniversalDocumentContent {
    override val format: DocumentFormat get() = doc.format
    override val title: String get() = doc.title
    override val isReadOnly: Boolean get() = doc.isReadOnly
    override val limitationNote: String? get() = doc.limitationNote
  }

  data class Spreadsheet(val workbook: ParsedSpreadsheet) : UniversalDocumentContent {
    override val format: DocumentFormat get() = workbook.format
    override val title: String get() = workbook.title
    override val isReadOnly: Boolean get() = workbook.isReadOnly
    override val limitationNote: String? get() = workbook.limitationNote
  }

  data class Presentation(val deck: ParsedPresentation) : UniversalDocumentContent {
    override val format: DocumentFormat get() = deck.format
    override val title: String get() = deck.title
    override val isReadOnly: Boolean get() = deck.isReadOnly
    override val limitationNote: String? get() = deck.limitationNote
  }

  data class TextMarkup(val doc: ParsedTextDocument) : UniversalDocumentContent {
    override val format: DocumentFormat get() = doc.format
    override val title: String get() = doc.title
    override val isReadOnly: Boolean get() = doc.isReadOnly
    override val limitationNote: String? get() = doc.limitationNote
  }

  data class Image(val info: ImageDocumentInfo) : UniversalDocumentContent {
    override val format: DocumentFormat get() = info.format
    override val title: String get() = info.title
    override val isReadOnly: Boolean get() = true
    override val limitationNote: String? get() = null
  }
}

sealed interface DocumentSaveResult {
  data class Success(val savedFile: File, val message: String) : DocumentSaveResult

  data class Error(val message: String) : DocumentSaveResult
}
