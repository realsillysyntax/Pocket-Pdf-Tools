package com.example.pdf

import android.content.Context
import android.graphics.Color
import com.example.R
import com.example.perf.PdfBoxInitializer
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Genuine PDF content-stream inspector and editor built on PDFBox-Android.
 *
 * Inspects page content-stream text operators (Tj, TJ, ', "), tracks active graphics/text state,
 * distinguishes scanned/image-only pages from text-based pages, and performs real PDF stream
 * text replacement, deletion, styling (font, size, bold/italic, color), and vector text additions
 * without flattening unaffected text, vectors, images, or page dimensions.
 */
object PdfContentTextEditor {

  data class PageInspectionResult(
    val spans: List<PdfTextSpanElement>,
    val analysis: PdfPageTextAnalysis,
    val words: List<PdfWordBox> = emptyList(),
    val isOcrRecognized: Boolean = false,
  )

  private data class Affine2D(
    val a: Float = 1f,
    val b: Float = 0f,
    val c: Float = 0f,
    val d: Float = 1f,
    val e: Float = 0f,
    val f: Float = 0f,
  ) {
    fun concatenate(op: Affine2D): Affine2D =
      Affine2D(
        a = op.a * a + op.b * c,
        b = op.a * b + op.b * d,
        c = op.c * a + op.d * c,
        d = op.c * b + op.d * d,
        e = op.e * a + op.f * c + e,
        f = op.e * b + op.f * d + f,
      )

    fun transformX(x: Float, y: Float): Float = a * x + c * y + e

    fun transformY(x: Float, y: Float): Float = b * x + d * y + f

    fun scaleY(): Float = hypot(c.toDouble(), d.toDouble()).toFloat().coerceAtLeast(0.01f)

    fun isHorizontalUpright(): Boolean = abs(b) < 0.08f && abs(c) < 0.08f && a > 0f

    companion object {
      fun translate(tx: Float, ty: Float): Affine2D = Affine2D(1f, 0f, 0f, 1f, tx, ty)
    }
  }

  private data class StreamGState(
    val ctm: Affine2D = Affine2D(),
    val fontResName: COSName? = null,
    val fontSize: Float = 12f,
    val leading: Float = 0f,
    val charSpacing: Float = 0f,
    val wordSpacing: Float = 0f,
    val horizontalScaling: Float = 100f,
    val textRise: Float = 0f,
    val nonStrokingArgb: Int = Color.BLACK,
    val colorOp: String = "g",
    val colorArgs: List<COSBase> = listOf(COSFloat(0f)),
  )

  private data class ParsedTextOp(
    val opIndex: Int,
    val firstOperandTokenIndex: Int,
    val operatorName: String,
    val textBlockId: Int,
    val text: String,
    val fontResName: COSName?,
    val fontName: String,
    val rawFontSize: Float,
    val effectiveFontSizePt: Float,
    val effectiveMatrixScaleY: Float,
    val colorArgb: Int,
    val priorColorOp: String,
    val priorColorArgs: List<COSBase>,
    val baselinePdfY: Float,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val leading: Float,
    val isDirectlyEditable: Boolean,
    val warningReason: String?,
    val isEmbeddedFont: Boolean = false,
    val fontWeightNumeric: Int = 400,
  )

  private data class ActiveOpState(
    val fontResName: COSName?,
    val rawFontSize: Float,
    val effectiveScaleY: Float,
    val colorOp: String,
    val colorArgs: List<COSBase>,
    val leading: Float,
    val originalFont: PDFont?,
  )

  fun inspectPage(
    context: Context,
    doc: PDDocument,
    page: PDPage,
    pageIndex: Int,
    rotationDeltaDegrees: Int = 0,
  ): PageInspectionResult {
    PdfBoxInitializer.ensureInitialized(context)
    val crop = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
    val pageRot = ((page.rotation % 360) + 360) % 360
    val totalRot = ((pageRot + rotationDeltaDegrees) % 360 + 360) % 360
    val visualPageW = if (totalRot == 90 || totalRot == 270) crop.height else crop.width
    val visualPageH = if (totalRot == 90 || totalRot == 270) crop.width else crop.height
    if (crop.width <= 1f || crop.height <= 1f) {
      return PageInspectionResult(
        spans = emptyList(),
        analysis =
          PdfPageTextAnalysis(
            classification = PageTextClassification.BLANK_OR_EMPTY,
            totalSpanCount = 0,
            directlyEditableCount = 0,
            imageCount = 0,
            formXObjectCount = 0,
            hasEncodingWarnings = false,
            statusMessage = "Page has no readable bounds.",
          ),
      )
    }

    val tokens =
      runCatching {
        PDFStreamParser(page).apply { parse() }.tokens
      }.getOrElse {
        return PageInspectionResult(
          spans = emptyList(),
          analysis =
            PdfPageTextAnalysis(
              classification = PageTextClassification.COMPLEX_LAYOUT,
              totalSpanCount = 0,
              directlyEditableCount = 0,
              imageCount = 0,
              formXObjectCount = 0,
              hasEncodingWarnings = true,
              statusMessage = "Could not inspect this page's content stream.",
            ),
        )
      }

    val resources = page.resources
    val gStack = ArrayDeque<StreamGState>()
    var gs = StreamGState()
    var inTextObj = false
    var textBlockId = 0
    var tm = Affine2D()
    var tlm = Affine2D()

    var imageCount = 0
    var formXObjectCount = 0
    var hasEncodingWarnings = false
    val parsedOps = mutableListOf<ParsedTextOp>()
    val operands = mutableListOf<COSBase>()
    var firstOperandIndex = 0

    for (idx in tokens.indices) {
      val token = tokens[idx]
      if (token is COSBase) {
        if (operands.isEmpty()) firstOperandIndex = idx
        operands.add(token)
        continue
      }
      val op = token as? Operator ?: continue
      when (op.name) {
        "q" -> gStack.addLast(gs.copy())
        "Q" -> if (gStack.isNotEmpty()) gs = gStack.removeLast()
        "cm" -> {
          if (operands.size >= 6) {
            val nums = operands.takeLast(6).map { (it as? COSNumber)?.floatValue() ?: 0f }
            val m = Affine2D(nums[0], nums[1], nums[2], nums[3], nums[4], nums[5])
            gs = gs.copy(ctm = gs.ctm.concatenate(m))
          }
        }
        "rg" -> {
          if (operands.size >= 3) {
            val args = operands.takeLast(3)
            val r = ((args[0] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            val g = ((args[1] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            val b = ((args[2] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            gs =
              gs.copy(
                nonStrokingArgb = Color.rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt()),
                colorOp = "rg",
                colorArgs = args.toList(),
              )
          }
        }
        "g" -> {
          val arg = operands.lastOrNull()
          val gray = ((arg as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
          val v = (gray * 255).toInt()
          gs =
            gs.copy(
              nonStrokingArgb = Color.rgb(v, v, v),
              colorOp = "g",
              colorArgs = listOf(arg ?: COSFloat(gray)),
            )
        }
        "k" -> {
          if (operands.size >= 4) {
            val args = operands.takeLast(4)
            val c = ((args[0] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            val m = ((args[1] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            val y = ((args[2] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            val k = ((args[3] as? COSNumber)?.floatValue() ?: 0f).coerceIn(0f, 1f)
            val r = (1f - c) * (1f - k)
            val g = (1f - m) * (1f - k)
            val b = (1f - y) * (1f - k)
            gs =
              gs.copy(
                nonStrokingArgb = Color.rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt()),
                colorOp = "k",
                colorArgs = args.toList(),
              )
          }
        }
        "sc",
        "scn" -> {
          val numericArgs = operands.filterIsInstance<COSNumber>()
          when {
            numericArgs.size >= 4 -> {
              val args = numericArgs.takeLast(4)
              val c = args[0].floatValue().coerceIn(0f, 1f)
              val m = args[1].floatValue().coerceIn(0f, 1f)
              val y = args[2].floatValue().coerceIn(0f, 1f)
              val k = args[3].floatValue().coerceIn(0f, 1f)
              val r = (1f - c) * (1f - k)
              val g = (1f - m) * (1f - k)
              val b = (1f - y) * (1f - k)
              gs =
                gs.copy(
                  nonStrokingArgb = Color.rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt()),
                  colorOp = op.name,
                  colorArgs = args,
                )
            }
            numericArgs.size == 3 -> {
              val r = numericArgs[0].floatValue().coerceIn(0f, 1f)
              val g = numericArgs[1].floatValue().coerceIn(0f, 1f)
              val b = numericArgs[2].floatValue().coerceIn(0f, 1f)
              gs =
                gs.copy(
                  nonStrokingArgb = Color.rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt()),
                  colorOp = op.name,
                  colorArgs = numericArgs,
                )
            }
            numericArgs.size == 1 -> {
              val v = (numericArgs[0].floatValue().coerceIn(0f, 1f) * 255).toInt()
              gs =
                gs.copy(
                  nonStrokingArgb = Color.rgb(v, v, v),
                  colorOp = op.name,
                  colorArgs = numericArgs,
                )
            }
          }
        }
        "BT" -> {
          inTextObj = true
          textBlockId++
          tm = Affine2D()
          tlm = Affine2D()
        }
        "ET" -> {
          inTextObj = false
        }
        "Tf" -> {
          if (operands.size >= 2) {
            val name = operands[operands.size - 2] as? COSName
            val size = (operands[operands.size - 1] as? COSNumber)?.floatValue() ?: gs.fontSize
            gs = gs.copy(fontResName = name, fontSize = size)
          }
        }
        "TL" -> {
          val l = (operands.lastOrNull() as? COSNumber)?.floatValue() ?: gs.leading
          gs = gs.copy(leading = l)
        }
        "Tc" -> {
          val c = (operands.lastOrNull() as? COSNumber)?.floatValue() ?: gs.charSpacing
          gs = gs.copy(charSpacing = c)
        }
        "Tw" -> {
          val w = (operands.lastOrNull() as? COSNumber)?.floatValue() ?: gs.wordSpacing
          gs = gs.copy(wordSpacing = w)
        }
        "Tz" -> {
          val h = (operands.lastOrNull() as? COSNumber)?.floatValue() ?: gs.horizontalScaling
          gs = gs.copy(horizontalScaling = h)
        }
        "Ts" -> {
          val r = (operands.lastOrNull() as? COSNumber)?.floatValue() ?: gs.textRise
          gs = gs.copy(textRise = r)
        }
        "Tm" -> {
          if (operands.size >= 6) {
            val nums = operands.takeLast(6).map { (it as? COSNumber)?.floatValue() ?: 0f }
            tm = Affine2D(nums[0], nums[1], nums[2], nums[3], nums[4], nums[5])
            tlm = tm
          }
        }
        "Td" -> {
          if (operands.size >= 2) {
            val tx = (operands[operands.size - 2] as? COSNumber)?.floatValue() ?: 0f
            val ty = (operands[operands.size - 1] as? COSNumber)?.floatValue() ?: 0f
            tlm = tlm.concatenate(Affine2D.translate(tx, ty))
            tm = tlm
          }
        }
        "TD" -> {
          if (operands.size >= 2) {
            val tx = (operands[operands.size - 2] as? COSNumber)?.floatValue() ?: 0f
            val ty = (operands[operands.size - 1] as? COSNumber)?.floatValue() ?: 0f
            gs = gs.copy(leading = -ty)
            tlm = tlm.concatenate(Affine2D.translate(tx, ty))
            tm = tlm
          }
        }
        "T*" -> {
          tlm = tlm.concatenate(Affine2D.translate(0f, -gs.leading))
          tm = tlm
        }
        "Do" -> {
          val xObjName = operands.lastOrNull() as? COSName
          if (xObjName != null && resources != null) {
            runCatching {
              val xObj = resources.getXObject(xObjName)
              when (xObj) {
                is PDImageXObject -> imageCount++
                is PDFormXObject -> formXObjectCount++
              }
            }
          }
        }
        "Tj",
        "TJ",
        "'",
        "\"" -> {
          if (op.name == "'") {
            tlm = tlm.concatenate(Affine2D.translate(0f, -gs.leading))
            tm = tlm
          } else if (op.name == "\"") {
            if (operands.size >= 3) {
              val w = (operands[operands.size - 3] as? COSNumber)?.floatValue() ?: gs.wordSpacing
              val c = (operands[operands.size - 2] as? COSNumber)?.floatValue() ?: gs.charSpacing
              gs = gs.copy(wordSpacing = w, charSpacing = c)
            }
            tlm = tlm.concatenate(Affine2D.translate(0f, -gs.leading))
            tm = tlm
          }

          val font = gs.fontResName?.let { runCatching { resources?.getFont(it) }.getOrNull() }
          val startTrm = tm.concatenate(gs.ctm)
          val startX = startTrm.transformX(0f, 0f)
          val startY = startTrm.transformY(0f, 0f)
          val scaleY = startTrm.scaleY()
          val effSizePt = abs(gs.fontSize * scaleY).coerceIn(5f, 96f)

          val decodedBuilder = StringBuilder()
          var unmappedCount = 0
          val startAdvanceTm = tm

          fun consumeCosString(cosStr: COSString) {
            val bytes = cosStr.bytes
            val bais = ByteArrayInputStream(bytes)
            while (bais.available() > 0) {
              val code =
                if (font != null) {
                  runCatching { font.readCode(bais) }.getOrElse {
                    bais.read()
                  }
                } else {
                  bais.read()
                }
              val uni = font?.let { runCatching { it.toUnicode(code) }.getOrNull() }
              val chStr =
                when {
                  !uni.isNullOrEmpty() -> uni
                  code in 32..126 -> code.toChar().toString()
                  else -> {
                    unmappedCount++
                    ""
                  }
                }
              decodedBuilder.append(chStr)
              val w1000 =
                font?.let { runCatching { it.getWidth(code) }.getOrDefault(500f) } ?: 500f
              val isSpace = chStr == " "
              val tx =
                ((w1000 / 1000f) * gs.fontSize +
                  gs.charSpacing +
                  (if (isSpace) gs.wordSpacing else 0f)) *
                  (gs.horizontalScaling / 100f)
              tm = tm.concatenate(Affine2D.translate(tx, 0f))
            }
          }

          if (op.name == "TJ") {
            val arr = operands.lastOrNull() as? COSArray
            if (arr != null) {
              for (elem in arr) {
                when (elem) {
                  is COSString -> consumeCosString(elem)
                  is COSNumber -> {
                    val adj = -elem.floatValue() / 1000f * gs.fontSize * (gs.horizontalScaling / 100f)
                    if (elem.floatValue() < -180f && decodedBuilder.isNotEmpty() && !decodedBuilder.last().isWhitespace()) {
                      decodedBuilder.append(' ')
                    }
                    tm = tm.concatenate(Affine2D.translate(adj, 0f))
                  }
                }
              }
            }
          } else {
            val cosStr = operands.lastOrNull() as? COSString
            if (cosStr != null) {
              consumeCosString(cosStr)
            }
          }

          val decoded = decodedBuilder.toString()
          if (unmappedCount > 0) hasEncodingWarnings = true

          val endTrm = tm.concatenate(gs.ctm)
          val endX = endTrm.transformX(0f, 0f)
          val minPx = min(startX, endX)
          val maxPx = max(startX, endX).coerceAtLeast(minPx + effSizePt * 0.5f)
          val minPy = startY - effSizePt * 0.24f
          val maxPy = startY + effSizePt * 0.88f

          if (decoded.isNotBlank()) {
            val (nl, nt, nr, nb) = pdfRectToNormalized(minPx, minPy, maxPx, maxPy, crop, totalRot)
            val canEditDirectly =
              inTextObj &&
                font != null &&
                unmappedCount == 0 &&
                startTrm.isHorizontalUpright()
            val warning =
              when {
                unmappedCount > 0 -> "Custom/unmapped glyph encoding detected"
                !startTrm.isHorizontalUpright() -> "Rotated or skewed text matrix"
                font == null -> "Missing PDF font resource"
                else -> null
              }
            val descriptor = runCatching { font?.fontDescriptor }.getOrNull()
            val isEmbeddedFont =
              descriptor != null &&
                (descriptor.fontFile != null || descriptor.fontFile2 != null || descriptor.fontFile3 != null)
            val fontWeightNumeric =
              descriptor?.fontWeight?.toInt()?.takeIf { it in 100..950 }
                ?: run {
                  val lower = font?.name?.lowercase().orEmpty()
                  when {
                    "black" in lower || "heavy" in lower -> 900
                    "bold" in lower -> 700
                    "semibold" in lower || "demi" in lower -> 600
                    "medium" in lower -> 500
                    "light" in lower -> 300
                    else -> 400
                  }
                }
            parsedOps.add(
              ParsedTextOp(
                opIndex = idx,
                firstOperandTokenIndex = firstOperandIndex,
                operatorName = op.name,
                textBlockId = textBlockId,
                text = decoded,
                fontResName = gs.fontResName,
                fontName = font?.name.orEmpty(),
                rawFontSize = gs.fontSize,
                effectiveFontSizePt = effSizePt,
                effectiveMatrixScaleY = scaleY,
                colorArgb = gs.nonStrokingArgb,
                priorColorOp = gs.colorOp,
                priorColorArgs = gs.colorArgs,
                baselinePdfY = startY,
                minX = minPx,
                minY = minPy,
                maxX = maxPx,
                maxY = maxPy,
                normLeft = nl,
                normTop = nt,
                normRight = nr,
                normBottom = nb,
                leading = gs.leading,
                isDirectlyEditable = canEditDirectly,
                warningReason = warning,
                isEmbeddedFont = isEmbeddedFont,
                fontWeightNumeric = fontWeightNumeric,
              )
            )
          }
          // Avoid unused var warning
          @Suppress("UNUSED_VARIABLE")
          val unused = startAdvanceTm
        }
      }
      operands.clear()
    }

    // Group adjacent same-line text operators into coherent interactive spans
    val groupedSpans = mutableListOf<PdfTextSpanElement>()
    var i = 0
    while (i < parsedOps.size) {
      val first = parsedOps[i]
      val builder = StringBuilder(first.text)
      var lastOp = first
      var minX = first.minX
      var minY = first.minY
      var maxX = first.maxX
      var maxY = first.maxY
      var direct = first.isDirectlyEditable
      var warn = first.warningReason

      var j = i + 1
      while (j < parsedOps.size) {
        val next = parsedOps[j]
        val sameBlock = next.textBlockId == lastOp.textBlockId
        val sameLine = abs(next.baselinePdfY - first.baselinePdfY) <= first.effectiveFontSizePt * 0.35f
        val gap = next.minX - lastOp.maxX
        val closeX = gap >= -first.effectiveFontSizePt * 0.5f && gap <= first.effectiveFontSizePt * 1.5f
        val similarStyle =
          abs(next.effectiveFontSizePt - first.effectiveFontSizePt) <= 2.5f &&
            next.colorArgb == first.colorArgb
        if (!sameBlock || !sameLine || !closeX || !similarStyle) break

        if (gap > first.effectiveFontSizePt * 0.22f &&
          builder.isNotEmpty() &&
          !builder.last().isWhitespace() &&
          !next.text.first().isWhitespace()
        ) {
          builder.append(' ')
        }
        builder.append(next.text)
        minX = min(minX, next.minX)
        minY = min(minY, next.minY)
        maxX = max(maxX, next.maxX)
        maxY = max(maxY, next.maxY)
        direct = direct && next.isDirectlyEditable
        if (warn == null) warn = next.warningReason
        lastOp = next
        j++
      }

      val cleanText = builder.toString().trim()
      if (cleanText.isNotEmpty()) {
        val (nl, nt, nr, nb) = pdfRectToNormalized(minX, minY, maxX, maxY, crop, totalRot)
        val lowerFont = first.fontName.lowercase()
        val isBold =
          first.fontWeightNumeric >= 600 ||
            "bold" in lowerFont ||
            "black" in lowerFont ||
            "heavy" in lowerFont ||
            "semibold" in lowerFont ||
            "demi" in lowerFont
        val isItalic = "italic" in lowerFont || "oblique" in lowerFont
        val fontMatch =
          FontLibraryManager.resolvePdfFontMatch(
            context = context,
            rawPdfFontName = first.fontName,
            isEmbeddedInPdf = first.isEmbeddedFont,
          )
        val rawLineSpacing =
          if (first.leading > 1f && first.rawFontSize > 1f) {
            (first.leading / first.rawFontSize).coerceIn(0.95f, 2.2f)
          } else {
            1.2f
          }
        // Infer alignment from horizontal placement on page when unambiguous
        val centerMid = (nl + nr) * 0.5f
        val inferredAlign =
          when {
            abs(centerMid - 0.5f) < 0.06f && nl > 0.14f && nr < 0.86f -> EditorTextAlignment.CENTER
            nl > 0.55f && nr > 0.80f -> EditorTextAlignment.RIGHT
            else -> EditorTextAlignment.LEFT
          }
        groupedSpans.add(
          PdfTextSpanElement(
            id = "stream_${pageIndex}_${first.opIndex}_${lastOp.opIndex}",
            pageIndex = pageIndex,
            text = cleanText,
            normLeft = nl,
            normTop = nt,
            normRight = nr,
            normBottom = nb,
            fontName = first.fontName,
            fontSizePt = first.effectiveFontSizePt,
            colorArgb = first.colorArgb,
            isBold = isBold,
            isItalic = isItalic,
            streamStartOpIndex = first.opIndex,
            streamEndOpIndex = lastOp.opIndex,
            isDirectlyEditable = direct,
            warningReason = warn,
            isEmbeddedFont = first.isEmbeddedFont,
            fontWeightNumeric = first.fontWeightNumeric,
            inferredLineSpacing = rawLineSpacing,
            inferredAlignment = inferredAlign,
            matchedFamily = fontMatch.family,
            matchQuality = fontMatch.matchQuality,
            matchSummary = fontMatch.explanation,
            importedFontId = fontMatch.importedFontId,
          )
        )
      }
      i = j
    }

    val directCount = groupedSpans.count { it.isDirectlyEditable }
    val detectedFonts = groupedSpans.mapNotNull { it.fontName.substringAfter('+').trim().takeIf { f -> f.isNotBlank() } }.distinct()
    val hasEmbeddedFonts = groupedSpans.any { it.isEmbeddedFont }
    val hasUnavailableFonts = groupedSpans.any { it.matchQuality == FontMatchQuality.CLOSE_SUBSTITUTE || it.matchQuality == FontMatchQuality.FALLBACK }
    val classification =
      when {
        groupedSpans.isEmpty() && imageCount > 0 -> PageTextClassification.SCANNED_NEEDS_OCR
        groupedSpans.isNotEmpty() && directCount == 0 -> PageTextClassification.COMPLEX_LAYOUT
        groupedSpans.isNotEmpty() -> PageTextClassification.TEXT_EDITABLE
        formXObjectCount > 0 -> PageTextClassification.COMPLEX_LAYOUT
        else -> PageTextClassification.BLANK_OR_EMPTY
      }

    val statusMsg =
      when (classification) {
        PageTextClassification.SCANNED_NEEDS_OCR ->
          "Scanned image page detected ($imageCount image(s), 0 selectable text streams). Use OCR (Photo to Text) before editing existing text."
        PageTextClassification.COMPLEX_LAYOUT ->
          "Complex or non-standard font encoding detected. Edits will use safe fallback while preserving unaffected layout."
        PageTextClassification.TEXT_EDITABLE ->
          when {
            formXObjectCount > 0 && hasEncodingWarnings ->
              "$directCount editable text spans (nested Form XObjects or custom font encoding also present)."
            hasEncodingWarnings ->
              "$directCount editable text spans (some glyphs use non-standard font encoding)."
            hasUnavailableFonts ->
              "$directCount editable text spans ready (closest font match selected where original wasn't bundled)."
            else ->
              "$directCount editable PDF text span(s) ready — tap any text to edit inline, restyle, or delete."
          }
        PageTextClassification.BLANK_OR_EMPTY ->
          "No existing text on this page. Use Add Text or Text Box to insert real PDF text."
      }

    val extractedWords = extractPageWords(doc, pageIndex, rotationDeltaDegrees)
    val effectiveClassification =
      if (classification == PageTextClassification.BLANK_OR_EMPTY && extractedWords.isNotEmpty()) {
        PageTextClassification.COMPLEX_LAYOUT
      } else {
        classification
      }

    return PageInspectionResult(
      spans = groupedSpans.take(300),
      analysis =
        PdfPageTextAnalysis(
          classification = effectiveClassification,
          totalSpanCount = groupedSpans.size,
          directlyEditableCount = directCount,
          imageCount = imageCount,
          formXObjectCount = formXObjectCount,
          hasEncodingWarnings = hasEncodingWarnings,
          statusMessage = statusMsg,
          pageWidthPt = visualPageW.coerceAtLeast(100f),
          pageHeightPt = visualPageH.coerceAtLeast(100f),
          detectedFontFamilies = detectedFonts,
          hasEmbeddedFonts = hasEmbeddedFonts,
          hasUnavailableFonts = hasUnavailableFonts,
        ),
      words = extractedWords,
      isOcrRecognized = false,
    )
  }

  /**
   * Extracts ordered word-level normalized bounding boxes ([0f..1f]) from a PDF page
   * using PDFBox's [PDFTextStripper] so selection handles, double-tap word selection, search
   * highlights, and Mobile View reflow work accurately even with custom CMaps or Form XObjects.
   */
  fun extractPageWords(
    doc: PDDocument,
    pageIndex: Int,
    rotationDeltaDegrees: Int = 0,
  ): List<PdfWordBox> {
    if (pageIndex !in 0 until doc.numberOfPages) return emptyList()
    val collected = mutableListOf<PdfWordBox>()
    val deltaRot = ((rotationDeltaDegrees % 360) + 360) % 360

    val stripper =
      object : PDFTextStripper() {
        private var currentLineIndex = -1
        private var currentLineBaseY = Float.NaN
        private var currentLineHeight = 12f
        private var wordCounter = 0

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
          if (textPositions.isNullOrEmpty()) return
          val wordChars = mutableListOf<TextPosition>()

          fun flushWord() {
            if (wordChars.isEmpty()) return
            val wordText = wordChars.joinToString("") { it.unicode.orEmpty() }.trim()
            if (wordText.isNotEmpty()) {
              val first = wordChars.first()
              val pageW = first.pageWidth.coerceAtLeast(1f)
              val pageH = first.pageHeight.coerceAtLeast(1f)
              val minX = wordChars.minOf { it.xDirAdj }
              val maxX = wordChars.maxOf { it.xDirAdj + it.widthDirAdj.coerceAtLeast(2f) }
              val maxGlyphH = wordChars.maxOf { max(it.heightDir, it.fontSizeInPt * 0.78f) }.coerceAtLeast(6f)
              val avgBaseY = wordChars.map { it.yDirAdj }.average().toFloat()
              val minY = avgBaseY - maxGlyphH * 1.02f
              val maxY = avgBaseY + max(maxGlyphH * 0.28f, first.fontSizeInPt * 0.24f)

              if (currentLineBaseY.isNaN() || abs(avgBaseY - currentLineBaseY) > max(currentLineHeight, maxGlyphH) * 0.62f) {
                currentLineIndex++
                currentLineBaseY = avgBaseY
                currentLineHeight = maxGlyphH
              }

              var l = (minX / pageW).coerceIn(0f, 0.992f)
              var t = (minY / pageH).coerceIn(0f, 0.992f)
              var r = (maxX / pageW).coerceIn((l + 0.004f).coerceAtMost(1f), 1f)
              var b = (maxY / pageH).coerceIn((t + 0.004f).coerceAtMost(1f), 1f)

              if (deltaRot != 0) {
                val corners = listOf(l to t, r to t, l to b, r to b)
                val mapped =
                  corners.map { (x, y) ->
                    when (deltaRot) {
                      90 -> (1f - y) to x
                      180 -> (1f - x) to (1f - y)
                      270 -> y to (1f - x)
                      else -> x to y
                    }
                  }
                l = mapped.minOf { it.first }.coerceIn(0f, 0.992f)
                t = mapped.minOf { it.second }.coerceIn(0f, 0.992f)
                r = mapped.maxOf { it.first }.coerceIn((l + 0.004f).coerceAtMost(1f), 1f)
                b = mapped.maxOf { it.second }.coerceIn((t + 0.004f).coerceAtMost(1f), 1f)
              }

              collected.add(
                PdfWordBox(
                  id = "w_${pageIndex}_$wordCounter",
                  pageIndex = pageIndex,
                  lineIndex = currentLineIndex.coerceAtLeast(0),
                  wordIndexInPage = wordCounter,
                  text = wordText,
                  normLeft = l,
                  normTop = t,
                  normRight = r,
                  normBottom = b,
                  isFromOcr = false,
                )
              )
              wordCounter++
            }
            wordChars.clear()
          }

          var prevTp: TextPosition? = null
          for (tp in textPositions) {
            val ch = tp.unicode.orEmpty()
            if (ch.isBlank()) {
              flushWord()
              prevTp = null
              continue
            }
            val p = prevTp
            if (p != null) {
              val prevEnd = p.xDirAdj + p.widthDirAdj
              val hGap = tp.xDirAdj - prevEnd
              val spaceThresh = max(p.widthOfSpace * 0.45f, p.fontSizeInPt * 0.24f).coerceAtLeast(1.4f)
              val vGap = abs(tp.yDirAdj - p.yDirAdj)
              val lineThresh = max(max(p.heightDir, tp.heightDir), 8f) * 0.55f
              if (hGap > spaceThresh || vGap > lineThresh) {
                flushWord()
              }
            }
            wordChars.add(tp)
            prevTp = tp
          }
          flushWord()
        }
      }

    stripper.sortByPosition = true
    stripper.startPage = pageIndex + 1
    stripper.endPage = pageIndex + 1
    runCatching { stripper.getText(doc) }
    return collected
  }

  /**
   * Rewrites actual PDF content-stream text operators for all non-fallback [PdfTextEditOp] items on [page].
   * Returns any [PdfTextEditOp]s that could NOT be cleanly rewritten inside the stream (e.g. unencodable glyphs
   * or Form XObject text) so callers never silently corrupt or lose data.
   */
  fun applyTextEditsToPage(
    context: Context,
    doc: PDDocument,
    page: PDPage,
    edits: List<PdfTextEditOp>,
  ): List<PdfTextEditOp> {
    if (edits.isEmpty()) return emptyList()
    val streamEdits = edits.filter { !it.useOverlayFallback && it.streamStartOpIndex >= 0 }
    val explicitFallbacks = edits.filter { it.useOverlayFallback || it.streamStartOpIndex < 0 }
    if (streamEdits.isEmpty()) return explicitFallbacks

    val tokens =
      runCatching {
        PDFStreamParser(page).apply { parse() }.tokens
      }.getOrElse {
        return edits
      }

    val resources = page.resources ?: com.tom_roush.pdfbox.pdmodel.PDResources().also { page.resources = it }
    val fontCache = mutableMapOf<String, Pair<COSName, PDFont>>()

    // Pass 1: snapshot exact graphics/text state BEFORE every token index
    val stateAtOp = mutableMapOf<Int, ActiveOpState>()
    val firstOperandAtOp = mutableMapOf<Int, Int>()
    val gStack = ArrayDeque<StreamGState>()
    var gs = StreamGState()
    var tm = Affine2D()
    var tlm = Affine2D()
    val operands = mutableListOf<COSBase>()
    var firstOpTok = 0

    for (idx in tokens.indices) {
      val token = tokens[idx]
      if (token is COSBase) {
        if (operands.isEmpty()) firstOpTok = idx
        operands.add(token)
        continue
      }
      val op = token as? Operator ?: continue
      firstOperandAtOp[idx] = firstOpTok
      val trm = tm.concatenate(gs.ctm)
      val origFont = gs.fontResName?.let { runCatching { resources.getFont(it) }.getOrNull() }
      stateAtOp[idx] =
        ActiveOpState(
          fontResName = gs.fontResName,
          rawFontSize = gs.fontSize,
          effectiveScaleY = trm.scaleY(),
          colorOp = gs.colorOp,
          colorArgs = gs.colorArgs,
          leading = gs.leading,
          originalFont = origFont,
        )

      when (op.name) {
        "q" -> gStack.addLast(gs.copy())
        "Q" -> if (gStack.isNotEmpty()) gs = gStack.removeLast()
        "cm" -> {
          if (operands.size >= 6) {
            val nums = operands.takeLast(6).map { (it as? COSNumber)?.floatValue() ?: 0f }
            gs = gs.copy(ctm = gs.ctm.concatenate(Affine2D(nums[0], nums[1], nums[2], nums[3], nums[4], nums[5])))
          }
        }
        "rg" -> {
          if (operands.size >= 3) {
            gs = gs.copy(colorOp = "rg", colorArgs = operands.takeLast(3))
          }
        }
        "g" -> {
          operands.lastOrNull()?.let { arg ->
            gs = gs.copy(colorOp = "g", colorArgs = listOf(arg))
          }
        }
        "k" -> {
          if (operands.size >= 4) {
            gs = gs.copy(colorOp = "k", colorArgs = operands.takeLast(4))
          }
        }
        "sc",
        "scn" -> {
          val numericArgs = operands.filterIsInstance<COSNumber>()
          if (numericArgs.size == 1 || numericArgs.size == 3 || numericArgs.size >= 4) {
            gs = gs.copy(colorOp = op.name, colorArgs = operands.toList())
          }
        }
        "BT" -> {
          tm = Affine2D()
          tlm = Affine2D()
        }
        "Tf" -> {
          if (operands.size >= 2) {
            val name = operands[operands.size - 2] as? COSName
            val size = (operands[operands.size - 1] as? COSNumber)?.floatValue() ?: gs.fontSize
            gs = gs.copy(fontResName = name, fontSize = size)
          }
        }
        "TL" -> {
          val l = (operands.lastOrNull() as? COSNumber)?.floatValue() ?: gs.leading
          gs = gs.copy(leading = l)
        }
        "Tm" -> {
          if (operands.size >= 6) {
            val nums = operands.takeLast(6).map { (it as? COSNumber)?.floatValue() ?: 0f }
            tm = Affine2D(nums[0], nums[1], nums[2], nums[3], nums[4], nums[5])
            tlm = tm
          }
        }
        "Td" -> {
          if (operands.size >= 2) {
            val tx = (operands[operands.size - 2] as? COSNumber)?.floatValue() ?: 0f
            val ty = (operands[operands.size - 1] as? COSNumber)?.floatValue() ?: 0f
            tlm = tlm.concatenate(Affine2D.translate(tx, ty))
            tm = tlm
          }
        }
        "TD" -> {
          if (operands.size >= 2) {
            val tx = (operands[operands.size - 2] as? COSNumber)?.floatValue() ?: 0f
            val ty = (operands[operands.size - 1] as? COSNumber)?.floatValue() ?: 0f
            gs = gs.copy(leading = -ty)
            tlm = tlm.concatenate(Affine2D.translate(tx, ty))
            tm = tlm
          }
        }
        "T*" -> {
          tlm = tlm.concatenate(Affine2D.translate(0f, -gs.leading))
          tm = tlm
        }
        "'" -> {
          tlm = tlm.concatenate(Affine2D.translate(0f, -gs.leading))
          tm = tlm
        }
        "\"" -> {
          tlm = tlm.concatenate(Affine2D.translate(0f, -gs.leading))
          tm = tlm
        }
      }
      operands.clear()
    }

    // Validate encodability before committing any edit to tokens
    val unrewritableFallbacks = explicitFallbacks.toMutableList()
    val validEdits = mutableListOf<PdfTextEditOp>()
    val preparedFonts = mutableMapOf<String, Pair<COSName, PDFont>>()

    for (edit in streamEdits) {
      if (edit.streamStartOpIndex !in tokens.indices || edit.streamEndOpIndex !in tokens.indices) {
        unrewritableFallbacks.add(edit)
        continue
      }
      if (edit.action == PdfTextEditAction.DELETE) {
        validEdits.add(edit)
        continue
      }
      val startSnap = stateAtOp[edit.streamStartOpIndex]
      val origRes = startSnap?.fontResName
      val origFont = startSnap?.originalFont
      val canReuseOriginalFont =
        !edit.overrideFontFamily &&
          edit.importedFontId.isNullOrBlank() &&
          origRes != null &&
          origFont != null &&
          canEncodeAllWithSubsetCheck(origFont, edit.newText)

      val resolved =
        if (canReuseOriginalFont) {
          origRes!! to origFont!!
        } else {
          resolvePdfFontForText(
            context = context,
            doc = doc,
            resources = resources,
            fontCache = fontCache,
            family = edit.fontFamily,
            isBold = edit.isBold,
            isItalic = edit.isItalic,
            text = edit.newText,
            importedFontId = edit.importedFontId,
          )
        }
      if (resolved == null) {
        unrewritableFallbacks.add(edit)
      } else {
        preparedFonts[edit.id] = resolved
        validEdits.add(edit)
      }
    }

    if (validEdits.isEmpty()) return unrewritableFallbacks

    // Pass 2: rebuild token list applying each valid edit in-stream cleanly
    val newTokens = mutableListOf<Any>()
    var idx = 0
    while (idx < tokens.size) {
      val matchingEdit =
        validEdits.firstOrNull { idx in it.streamStartOpIndex..it.streamEndOpIndex }
      val token = tokens[idx]
      val op = token as? Operator

      if (matchingEdit == null || op == null) {
        newTokens.add(token)
        idx++
        continue
      }

      if (op.name !in setOf("Tj", "TJ", "'", "\"")) {
        // Keep positioning/state operators inside multi-op spans intact!
        newTokens.add(token)
        idx++
        continue
      }

      val opFirstOperand = firstOperandAtOp[idx] ?: idx
      val operandCount = (idx - opFirstOperand).coerceAtLeast(0)
      val snap = stateAtOp[idx] ?: ActiveOpState(null, 12f, 1f, "g", listOf(COSFloat(0f)), 14f, null)

      // Helper to remove the operands just pushed onto newTokens for this operator
      fun popLastOperands(count: Int) {
        repeat(count.coerceAtMost(newTokens.size)) {
          newTokens.removeAt(newTokens.lastIndex)
        }
      }

      if (idx == matchingEdit.streamStartOpIndex) {
        if (matchingEdit.action == PdfTextEditAction.DELETE) {
          // Silence this text show op; keep line advance if ' or "
          if (op.name == "'" || op.name == "\"") {
            if (op.name == "'" && operandCount >= 1) {
              popLastOperands(operandCount)
              newTokens.add(COSString(ByteArray(0)))
              newTokens.add(op)
            } else if (op.name == "\"" && operandCount >= 3) {
              newTokens.removeAt(newTokens.lastIndex)
              newTokens.add(COSString(ByteArray(0)))
              newTokens.add(op)
            }
          } else {
            popLastOperands(operandCount)
          }
        } else {
          // REPLACE with real font, size, color & encoded PDF string(s)
          val (fontCosName, pdfFont) = preparedFonts.getValue(matchingEdit.id)
          val rawTargetSize = (matchingEdit.fontSizeSp / snap.effectiveScaleY.coerceAtLeast(0.01f)).coerceIn(3f, 240f)
          val colorR = Color.red(matchingEdit.colorArgb) / 255f
          val colorG = Color.green(matchingEdit.colorArgb) / 255f
          val colorB = Color.blue(matchingEdit.colorArgb) / 255f
          val lines = matchingEdit.newText.replace("\r\n", "\n").replace("\r", "\n").split('\n')
          val lineStep = (rawTargetSize * matchingEdit.lineSpacingMultiplier.coerceIn(0.95f, 2.2f))

          if (op.name == "'" || op.name == "\"") {
            // Preserve the vertical line advance first, drawing empty string
            if (op.name == "'" && operandCount >= 1) {
              popLastOperands(operandCount)
              newTokens.add(COSString(ByteArray(0)))
              newTokens.add(op)
            } else if (op.name == "\"" && operandCount >= 3) {
              newTokens.removeAt(newTokens.lastIndex)
              newTokens.add(COSString(ByteArray(0)))
              newTokens.add(op)
            }
          } else {
            popLastOperands(operandCount)
          }

          // Emit updated color (preserving exact original color operator when color wasn't changed) & font
          if (matchingEdit.colorArgb == matchingEdit.origColorArgb && snap.colorArgs.isNotEmpty()) {
            snap.colorArgs.forEach { newTokens.add(it) }
            newTokens.add(Operator.getOperator(snap.colorOp))
          } else {
            newTokens.add(COSFloat(colorR))
            newTokens.add(COSFloat(colorG))
            newTokens.add(COSFloat(colorB))
            newTokens.add(Operator.getOperator("rg"))
          }

          newTokens.add(fontCosName)
          newTokens.add(COSFloat(rawTargetSize))
          newTokens.add(Operator.getOperator("Tf"))

          lines.forEachIndexed { lineIdx, lineText ->
            if (lineIdx > 0) {
              newTokens.add(COSFloat(0f))
              newTokens.add(COSFloat(-lineStep))
              newTokens.add(Operator.getOperator("Td"))
            }
            val bytes = pdfFont.encode(lineText)
            newTokens.add(COSString(bytes))
            newTokens.add(Operator.getOperator("Tj"))
          }

          // If multi-line, restore baseline Y back up so following T* stays aligned with original line
          if (lines.size > 1) {
            newTokens.add(COSFloat(0f))
            newTokens.add(COSFloat(lineStep * (lines.size - 1)))
            newTokens.add(Operator.getOperator("Td"))
          }

          // Restore prior non-stroking color & font for subsequent operators in this BT block
          snap.colorArgs.forEach { newTokens.add(it) }
          newTokens.add(Operator.getOperator(snap.colorOp))
          if (snap.fontResName != null) {
            newTokens.add(snap.fontResName)
            newTokens.add(COSFloat(snap.rawFontSize))
            newTokens.add(Operator.getOperator("Tf"))
          }
        }
      } else {
        // Trailing op inside the same merged span (streamStartOpIndex < idx <= streamEndOpIndex)
        if (op.name == "'" && operandCount >= 1) {
          popLastOperands(operandCount)
          newTokens.add(COSString(ByteArray(0)))
          newTokens.add(op)
        } else if (op.name == "\"" && operandCount >= 3) {
          newTokens.removeAt(newTokens.lastIndex)
          newTokens.add(COSString(ByteArray(0)))
          newTokens.add(op)
        } else {
          popLastOperands(operandCount)
        }
      }

      idx++
    }

    val updatedStream = PDStream(doc)
    updatedStream.createOutputStream(COSName.FLATE_DECODE).use { os ->
      ContentStreamWriter(os).writeTokens(newTokens)
    }
    page.setContents(updatedStream)
    return unrewritableFallbacks
  }

  /**
   * Emits a genuinely searchable, selectable vector [PdfEditLayer.TextLayer] using standard Type1 or
   * embedded Unicode Type0 PDF fonts. Returns true if drawn as real PDF text; false if glyphs require
   * raster bitmap fallback (e.g. Arabic/Indic/CJK shaping).
   */
  fun drawVectorTextLayer(
    context: Context,
    doc: PDDocument,
    stream: PDPageContentStream,
    layer: PdfEditLayer.TextLayer,
    visualW: Float,
    visualH: Float,
    fontCache: MutableMap<String, PDFont>,
  ): Boolean {
    val rawText = layer.text.replace("\r\n", "\n").replace("\r", "\n")
    if (rawText.isBlank()) return true

    val pdfFont =
      resolveFontObject(
        context = context,
        doc = doc,
        fontCache = fontCache,
        family = layer.fontFamily,
        isBold = layer.isBold,
        isItalic = layer.isItalic,
        text = rawText,
        importedFontId = layer.importedFontId,
      ) ?: return false

    val fontSizePt = layer.fontSizeSp.coerceIn(6f, 96f)
    val drawW = (layer.widthFraction.coerceIn(0.12f, 0.95f) * visualW).coerceAtLeast(36f)
    val padPt = if (layer.isBoxed) (layer.paddingDp * 0.72f).coerceIn(4f, 24f) else 0f
    val maxLineW = (drawW - padPt * 2f).coerceAtLeast(24f)
    val wrappedLines = wrapLines(rawText, pdfFont, fontSizePt, maxLineW)
    val lineHeight = fontSizePt * layer.lineHeightMultiplier.coerceIn(0.8f, 2.5f)
    val hintH = layer.heightFractionHint * visualH
    val textH = (wrappedLines.size * lineHeight).coerceAtLeast(lineHeight)
    val boxH = max(textH + padPt * 2f, if (layer.isBoxed) hintH else 0f)

    val cx = (layer.normCenterX * visualW).coerceIn(drawW * 0.5f, (visualW - drawW * 0.5f).coerceAtLeast(drawW * 0.5f))
    val cy = ((1f - layer.normCenterY) * visualH).coerceIn(boxH * 0.5f, (visualH - boxH * 0.5f).coerceAtLeast(boxH * 0.5f))

    stream.saveGraphicsState()
    stream.transform(Matrix.getTranslateInstance(cx, cy))
    if (abs(layer.rotationDegrees) >= 0.3f) {
      stream.transform(Matrix.getRotateInstance(Math.toRadians(-layer.rotationDegrees.toDouble()), 0f, 0f))
    }

    val left = -drawW * 0.5f
    val top = boxH * 0.5f
    val bottom = -boxH * 0.5f

    if (layer.isBoxed) {
      layer.boxFillColorArgb?.let { fill ->
        stream.setNonStrokingColor(Color.red(fill), Color.green(fill), Color.blue(fill))
        stream.addRect(left, bottom, drawW, boxH)
        stream.fill()
      }
      layer.boxBorderColorArgb?.let { border ->
        stream.setStrokingColor(Color.red(border), Color.green(border), Color.blue(border))
        stream.setLineWidth(1.2f)
        stream.addRect(left, bottom, drawW, boxH)
        stream.stroke()
      }
    }

    stream.setNonStrokingColor(
      Color.red(layer.colorArgb),
      Color.green(layer.colorArgb),
      Color.blue(layer.colorArgb),
    )

    wrappedLines.forEachIndexed { lineIdx, line ->
      if (line.isEmpty()) return@forEachIndexed
      val lineW = (runCatching { pdfFont.getStringWidth(line) / 1000f * fontSizePt }.getOrDefault(0f))
      val lineX =
        when (layer.alignment) {
          EditorTextAlignment.LEFT -> left + padPt
          EditorTextAlignment.CENTER -> (-lineW * 0.5f)
          EditorTextAlignment.RIGHT -> (left + drawW - padPt - lineW)
        }
      val baselineY = top - padPt - fontSizePt * 0.85f - lineIdx * lineHeight
      stream.beginText()
      stream.setFont(pdfFont, fontSizePt)
      stream.newLineAtOffset(lineX, baselineY)
      stream.showText(line)
      stream.endText()
      if (layer.isUnderline && lineW > 1f) {
        val ulY = baselineY - fontSizePt * 0.14f
        stream.setStrokingColor(
          Color.red(layer.colorArgb),
          Color.green(layer.colorArgb),
          Color.blue(layer.colorArgb),
        )
        stream.setLineWidth((fontSizePt * 0.065f).coerceIn(0.6f, 4f))
        stream.moveTo(lineX, ulY)
        stream.lineTo(lineX + lineW, ulY)
        stream.stroke()
      }
    }

    stream.restoreGraphicsState()
    return true
  }

  private fun wrapLines(
    text: String,
    font: PDFont,
    fontSize: Float,
    maxWidth: Float,
  ): List<String> {
    val lines = mutableListOf<String>()
    text.split('\n').forEach { para ->
      if (para.isEmpty()) {
        lines.add("")
      } else {
        val words = para.split(' ')
        val cur = StringBuilder()
        words.forEach { word ->
          val candidate = if (cur.isEmpty()) word else "$cur $word"
          val w = runCatching { font.getStringWidth(candidate) / 1000f * fontSize }.getOrDefault(Float.MAX_VALUE)
          if (w <= maxWidth) {
            cur.clear()
            cur.append(candidate)
          } else {
            if (cur.isNotEmpty()) {
              lines.add(cur.toString())
              cur.clear()
            }
            cur.append(word)
          }
        }
        lines.add(cur.toString())
      }
    }
    return lines
  }

  private fun resolvePdfFontForText(
    context: Context,
    doc: PDDocument,
    resources: com.tom_roush.pdfbox.pdmodel.PDResources,
    fontCache: MutableMap<String, Pair<COSName, PDFont>>,
    family: EditorFontFamily,
    isBold: Boolean,
    isItalic: Boolean,
    text: String,
    importedFontId: String? = null,
  ): Pair<COSName, PDFont>? {
    val key = "${family.name}_${importedFontId.orEmpty()}_${isBold}_${isItalic}_${text.any { it.code > 127 }}"
    fontCache[key]?.let { cached ->
      if (canEncodeAll(cached.second, text)) return cached
    }

    val font =
      resolveFontObject(
        context = context,
        doc = doc,
        fontCache = mutableMapOf(),
        family = family,
        isBold = isBold,
        isItalic = isItalic,
        text = text,
        importedFontId = importedFontId,
      ) ?: return null
    val resName = resources.add(font)
    val pair = resName to font
    fontCache[key] = pair
    return pair
  }

  private fun resolveFontObject(
    context: Context,
    doc: PDDocument,
    fontCache: MutableMap<String, PDFont>,
    family: EditorFontFamily,
    isBold: Boolean,
    isItalic: Boolean,
    text: String,
    importedFontId: String? = null,
  ): PDFont? {
    // Reject complex shaping scripts (RTL / Indic / CJK) from direct PDFBox text emission so
    // they cleanly use Android StaticLayout shaping rather than producing garbled/reversed glyphs.
    val hasComplexScript =
      text.any { ch ->
        val block = Character.UnicodeBlock.of(ch)
        block == Character.UnicodeBlock.ARABIC ||
          block == Character.UnicodeBlock.ARABIC_SUPPLEMENT ||
          block == Character.UnicodeBlock.BENGALI ||
          block == Character.UnicodeBlock.DEVANAGARI ||
          block == Character.UnicodeBlock.TAMIL ||
          block == Character.UnicodeBlock.TELUGU ||
          block == Character.UnicodeBlock.GUJARATI ||
          block == Character.UnicodeBlock.GURMUKHI ||
          block == Character.UnicodeBlock.MALAYALAM ||
          block == Character.UnicodeBlock.THAI ||
          block == Character.UnicodeBlock.HEBREW ||
          block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
          block == Character.UnicodeBlock.HIRAGANA ||
          block == Character.UnicodeBlock.KATAKANA ||
          block == Character.UnicodeBlock.HANGUL_SYLLABLES
      }
    if (hasComplexScript) return null

    if (!importedFontId.isNullOrBlank()) {
      val customFile = FontLibraryManager.resolveImportedFontFile(context, importedFontId)
      if (customFile != null && customFile.exists()) {
        val impKey = "imp_$importedFontId"
        val loadedCustom =
          fontCache[impKey]
            ?: runCatching { PDType0Font.load(doc, customFile) }
              .getOrNull()
              ?.also { fontCache[impKey] = it }
        if (loadedCustom != null && canEncodeAll(loadedCustom, text)) {
          return loadedCustom
        }
      }
    }

    val type1Candidate: PDType1Font? =
      when (family) {
        EditorFontFamily.SANS ->
          when {
            isBold && isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
            isBold -> PDType1Font.HELVETICA_BOLD
            isItalic -> PDType1Font.HELVETICA_OBLIQUE
            else -> PDType1Font.HELVETICA
          }
        EditorFontFamily.SERIF ->
          when {
            isBold && isItalic -> PDType1Font.TIMES_BOLD_ITALIC
            isBold -> PDType1Font.TIMES_BOLD
            isItalic -> PDType1Font.TIMES_ITALIC
            else -> PDType1Font.TIMES_ROMAN
          }
        EditorFontFamily.MONO ->
          when {
            isBold && isItalic -> PDType1Font.COURIER_BOLD_OBLIQUE
            isBold -> PDType1Font.COURIER_BOLD
            isItalic -> PDType1Font.COURIER_OBLIQUE
            else -> PDType1Font.COURIER
          }
        else -> null
      }

    if (type1Candidate != null && canEncodeAll(type1Candidate, text)) {
      return type1Candidate
    }

    val resId =
      when (family) {
        EditorFontFamily.SANS,
        EditorFontFamily.SERIF -> R.font.plus_jakarta_sans
        EditorFontFamily.MONO -> R.font.jetbrains_mono
        EditorFontFamily.HANDWRITING -> R.font.kalam
        EditorFontFamily.SKETCH -> R.font.pangolin
        EditorFontFamily.TYPEWRITER -> R.font.special_elite
      }
    val cacheKey = "ttf_$resId"
    val loadedTtf =
      fontCache[cacheKey]
        ?: runCatching {
          context.resources.openRawResource(resId).use { stream ->
            PDType0Font.load(doc, stream, false)
          }
        }.getOrNull()?.also { fontCache[cacheKey] = it }

    if (loadedTtf != null && canEncodeAll(loadedTtf, text)) {
      return loadedTtf
    }

    // Final fallback to bundled sans TTF if style-specific TTF lacked a character
    if (resId != R.font.plus_jakarta_sans) {
      val sansKey = "ttf_${R.font.plus_jakarta_sans}"
      val sansTtf =
        fontCache[sansKey]
          ?: runCatching {
            context.resources.openRawResource(R.font.plus_jakarta_sans).use { stream ->
              PDType0Font.load(doc, stream, false)
            }
          }.getOrNull()?.also { fontCache[sansKey] = it }
      if (sansTtf != null && canEncodeAll(sansTtf, text)) {
        return sansTtf
      }
    }
    return null
  }

  private fun canEncodeAll(font: PDFont, text: String): Boolean {
    val clean = text.replace("\r", "").replace("\n", "")
    if (clean.isEmpty()) return true
    return runCatching {
      font.encode(clean)
      true
    }.getOrDefault(false)
  }

  private fun canEncodeAllWithSubsetCheck(font: PDFont, text: String): Boolean {
    val clean = text.replace("\r", "").replace("\n", "")
    if (clean.isEmpty()) return true
    return runCatching {
      clean.forEach { ch ->
        val s = ch.toString()
        val bytes = font.encode(s)
        if (bytes.isEmpty()) return false
        if (font is PDType0Font) {
          val code = font.readCode(ByteArrayInputStream(bytes))
          if (font.codeToGID(code) == 0) return false
        }
      }
      true
    }.getOrDefault(false)
  }

  private fun pdfRectToNormalized(
    minPx: Float,
    minPy: Float,
    maxPx: Float,
    maxPy: Float,
    crop: PDRectangle,
    totalRot: Int,
  ): List<Float> {
    val w = crop.width.coerceAtLeast(1f)
    val h = crop.height.coerceAtLeast(1f)
    val l0 = ((minPx - crop.lowerLeftX) / w).coerceIn(0f, 0.99f)
    val r0 = ((maxPx - crop.lowerLeftX) / w).coerceIn((l0 + 0.01f).coerceAtMost(1f), 1f)
    val t0 = (1f - (maxPy - crop.lowerLeftY) / h).coerceIn(0f, 0.99f)
    val b0 = (1f - (minPy - crop.lowerLeftY) / h).coerceIn((t0 + 0.01f).coerceAtMost(1f), 1f)

    val normRot = ((totalRot % 360) + 360) % 360
    if (normRot == 0) return listOf(l0, t0, r0, b0)
    val corners = listOf(l0 to t0, r0 to t0, l0 to b0, r0 to b0)
    val mapped =
      corners.map { (x, y) ->
        when (normRot) {
          90 -> (1f - y) to x
          180 -> (1f - x) to (1f - y)
          270 -> y to (1f - x)
          else -> x to y
        }
      }
    val nl = mapped.minOf { it.first }.coerceIn(0f, 0.99f)
    val nt = mapped.minOf { it.second }.coerceIn(0f, 0.99f)
    val nr = mapped.maxOf { it.first }.coerceIn((nl + 0.01f).coerceAtMost(1f), 1f)
    val nb = mapped.maxOf { it.second }.coerceIn((nt + 0.01f).coerceAtMost(1f), 1f)
    return listOf(nl, nt, nr, nb)
  }
}
