package com.example.document

import android.content.Context
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.round
import org.xmlpull.v1.XmlPullParser

object SpreadsheetDocumentEngine {

  fun parseSpreadsheet(file: File, format: DocumentFormat): ParsedSpreadsheet {
    return when (format) {
      DocumentFormat.XLS -> Ole2BinaryReader.parseLegacyXls(file)
      DocumentFormat.CSV -> parseCsv(file)
      DocumentFormat.XLSX -> parseXlsx(file)
      DocumentFormat.ODS -> parseOds(file)
      else -> error("Unsupported spreadsheet format: ${format.displayLabel}")
    }
  }

  private fun parseCsv(file: File): ParsedSpreadsheet {
    val rawText = file.readText(Charsets.UTF_8).removePrefix("\uFEFF")
    val rows = parseCsvRecords(rawText)
    val cells = mutableMapOf<Pair<Int, Int>, SheetCell>()
    var maxCol = 1
    rows.forEachIndexed { r, rowValues ->
      maxCol = maxOf(maxCol, rowValues.size)
      rowValues.forEachIndexed { c, rawVal ->
        val trimmed = rawVal
        if (trimmed.isNotEmpty()) {
          val formula = if (trimmed.startsWith("=")) trimmed else null
          cells[r to c] = SheetCell(r, c, trimmed, trimmed, formula)
        }
      }
    }
    val initialTab =
      SheetTab(
        name = file.nameWithoutExtension.ifBlank { "Sheet1" },
        rowCount = maxOf(rows.size, 10),
        colCount = maxOf(maxCol, 5),
        cells = cells,
      )
    return ParsedSpreadsheet(
      format = DocumentFormat.CSV,
      title = file.name,
      sheets = listOf(recalculateSheet(initialTab)),
      isReadOnly = false,
    )
  }

  private fun parseXlsx(file: File): ParsedSpreadsheet {
    val entries = linkedMapOf<String, ByteArray>()
    ZipInputStream(file.inputStream().buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
        entry = zis.nextEntry
      }
    }
    val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
    val relTargets = entries["xl/_rels/workbook.xml.rels"]?.let { parseRelTargets(it) } ?: emptyMap()
    val workbookSheets =
      entries["xl/workbook.xml"]?.let { parseWorkbookSheetList(it, relTargets) }.orEmpty()

    val resolvedSheets =
      if (workbookSheets.isNotEmpty()) {
        workbookSheets
      } else {
        entries.keys
          .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
          .sorted()
          .mapIndexed { idx, path -> "Sheet${idx + 1}" to path }
      }
    require(resolvedSheets.isNotEmpty()) { "Corrupted .xlsx workbook: no worksheet XML found." }

    val tabs =
      resolvedSheets.mapNotNull { (name, targetPath) ->
        val normalizedPath =
          when {
            targetPath.startsWith("/xl/") -> targetPath.removePrefix("/")
            targetPath.startsWith("xl/") -> targetPath
            else -> "xl/${targetPath.removePrefix("/")}"
          }
        val xmlBytes = entries[normalizedPath] ?: return@mapNotNull null
        recalculateSheet(parseXlsxWorksheet(name, xmlBytes, sharedStrings))
      }

    return ParsedSpreadsheet(
      format = DocumentFormat.XLSX,
      title = file.name,
      sheets = tabs.ifEmpty { listOf(SheetTab("Sheet1", 10, 6, emptyMap())) },
      isReadOnly = false,
      limitationNote =
        if (entries.keys.any { it.startsWith("xl/charts/") || it.startsWith("xl/drawings/") }) {
          "Charts and embedded drawings are preserved inside the .xlsx archive; grid values and formulas remain editable."
        } else null,
    )
  }

  private fun parseOds(file: File): ParsedSpreadsheet {
    var contentXml: ByteArray? = null
    ZipInputStream(file.inputStream().buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (entry.name == "content.xml") {
          contentXml = zis.readBytes()
          break
        }
        entry = zis.nextEntry
      }
    }
    val xml = contentXml ?: error("Corrupted .ods archive: missing content.xml")

    val tabs = mutableListOf<SheetTab>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xml), "UTF-8")

    var curSheetName = "Sheet1"
    var inTable = false
    var rowIdx = 0
    var rowRepeat = 1
    var colIdx = 0
    var colRepeat = 1
    var inCell = false
    var inCellText = false
    var cellFormula: String? = null
    var cellOfficeVal: String? = null
    val cellTextBuf = StringBuilder()
    var cells = mutableMapOf<Pair<Int, Int>, SheetCell>()
    var maxRow = 0
    var maxCol = 0

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "table:table" -> {
              inTable = true
              curSheetName = parser.getAttributeValue(null, "table:name") ?: "Sheet${tabs.size + 1}"
              rowIdx = 0
              maxRow = 0
              maxCol = 0
              cells = mutableMapOf()
            }
            "table:table-row" -> {
              if (inTable) {
                rowRepeat =
                  parser.getAttributeValue(null, "table:number-rows-repeated")?.toIntOrNull()?.coerceIn(1, 50)
                    ?: 1
                colIdx = 0
              }
            }
            "table:table-cell" -> {
              if (inTable) {
                inCell = true
                colRepeat =
                  parser.getAttributeValue(null, "table:number-columns-repeated")?.toIntOrNull()?.coerceIn(1, 32)
                    ?: 1
                cellFormula =
                  parser.getAttributeValue(null, "table:formula")?.let { rawF ->
                    val stripped = rawF.removePrefix("of:").trim()
                    if (stripped.startsWith("=")) normalizeOdsFormula(stripped) else null
                  }
                cellOfficeVal = parser.getAttributeValue(null, "office:value")
                cellTextBuf.clear()
              }
            }
            "text:p" -> {
              if (inCell) {
                if (cellTextBuf.isNotEmpty()) cellTextBuf.append(" ")
                inCellText = true
              }
            }
          }
        }
        XmlPullParser.TEXT -> {
          if (inCellText) cellTextBuf.append(parser.text.orEmpty())
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "text:p" -> inCellText = false
            "table:table-cell" -> {
              if (inCell) {
                val display = cellTextBuf.toString().trim().ifEmpty { cellOfficeVal.orEmpty() }
                val raw = cellFormula ?: display
                if (raw.isNotEmpty()) {
                  for (rOff in 0 until rowRepeat.coerceAtMost(8)) {
                    for (cOff in 0 until colRepeat.coerceAtMost(12)) {
                      val r = rowIdx + rOff
                      val c = colIdx + cOff
                      cells[r to c] = SheetCell(r, c, raw, display.ifEmpty { raw }, cellFormula)
                      maxRow = maxOf(maxRow, r + 1)
                      maxCol = maxOf(maxCol, c + 1)
                    }
                  }
                }
                colIdx += colRepeat
                inCell = false
              }
            }
            "table:table-row" -> {
              if (inTable) rowIdx += rowRepeat
            }
            "table:table" -> {
              if (inTable) {
                tabs.add(
                  recalculateSheet(
                    SheetTab(
                      name = curSheetName,
                      rowCount = maxOf(maxRow, 8),
                      colCount = maxOf(maxCol, 5),
                      cells = cells,
                    )
                  )
                )
                inTable = false
              }
            }
          }
        }
      }
      event = parser.next()
    }

    return ParsedSpreadsheet(
      format = DocumentFormat.ODS,
      title = file.name,
      sheets = tabs.ifEmpty { listOf(SheetTab("Sheet1", 8, 5, emptyMap())) },
      isReadOnly = false,
    )
  }

  fun updateCell(
    workbook: ParsedSpreadsheet,
    sheetIndex: Int,
    row: Int,
    col: Int,
    newInput: String,
  ): ParsedSpreadsheet {
    val sheets = workbook.sheets.toMutableList()
    val target = sheets.getOrNull(sheetIndex) ?: return workbook
    val updatedCells = target.cells.toMutableMap()
    if (newInput.isEmpty()) {
      updatedCells.remove(row to col)
    } else {
      val formula = if (newInput.trim().startsWith("=")) newInput.trim() else null
      updatedCells[row to col] = SheetCell(row, col, newInput, newInput, formula)
    }
    val updatedTab =
      recalculateSheet(
        target.copy(
          rowCount = maxOf(target.rowCount, row + 1),
          colCount = maxOf(target.colCount, col + 1),
          cells = updatedCells,
        )
      )
    sheets[sheetIndex] = updatedTab
    return workbook.copy(sheets = sheets)
  }

  fun addRow(workbook: ParsedSpreadsheet, sheetIndex: Int): ParsedSpreadsheet {
    val sheets = workbook.sheets.toMutableList()
    val target = sheets.getOrNull(sheetIndex) ?: return workbook
    sheets[sheetIndex] = target.copy(rowCount = target.rowCount + 1)
    return workbook.copy(sheets = sheets)
  }

  fun deleteLastRow(workbook: ParsedSpreadsheet, sheetIndex: Int): ParsedSpreadsheet {
    val sheets = workbook.sheets.toMutableList()
    val target = sheets.getOrNull(sheetIndex) ?: return workbook
    if (target.rowCount <= 1) return workbook
    val newRows = target.rowCount - 1
    val pruned = target.cells.filterKeys { it.first < newRows }
    sheets[sheetIndex] = recalculateSheet(target.copy(rowCount = newRows, cells = pruned))
    return workbook.copy(sheets = sheets)
  }

  fun addColumn(workbook: ParsedSpreadsheet, sheetIndex: Int): ParsedSpreadsheet {
    val sheets = workbook.sheets.toMutableList()
    val target = sheets.getOrNull(sheetIndex) ?: return workbook
    sheets[sheetIndex] = target.copy(colCount = target.colCount + 1)
    return workbook.copy(sheets = sheets)
  }

  fun deleteLastColumn(workbook: ParsedSpreadsheet, sheetIndex: Int): ParsedSpreadsheet {
    val sheets = workbook.sheets.toMutableList()
    val target = sheets.getOrNull(sheetIndex) ?: return workbook
    if (target.colCount <= 1) return workbook
    val newCols = target.colCount - 1
    val pruned = target.cells.filterKeys { it.second < newCols }
    sheets[sheetIndex] = recalculateSheet(target.copy(colCount = newCols, cells = pruned))
    return workbook.copy(sheets = sheets)
  }

  fun recalculateSheet(tab: SheetTab): SheetTab {
    val cache = mutableMapOf<Pair<Int, Int>, String>()
    val visiting = mutableSetOf<Pair<Int, Int>>()

    fun resolveCell(r: Int, c: Int): String {
      cache[r to c]?.let { return it }
      val cell = tab.cells[r to c] ?: return ""
      val formula = cell.formula
      if (formula == null) {
        cache[r to c] = cell.rawInput
        return cell.rawInput
      }
      if ((r to c) in visiting) return "#CYCLE!"
      visiting.add(r to c)
      val evaluated = evaluateFormula(formula, ::resolveCell)
      visiting.remove(r to c)
      cache[r to c] = evaluated
      return evaluated
    }

    val evaluatedCells =
      tab.cells.mapValues { (pos, cell) ->
        if (cell.formula != null) {
          cell.copy(displayValue = resolveCell(pos.first, pos.second))
        } else {
          cell
        }
      }
    return tab.copy(cells = evaluatedCells)
  }

  fun evaluateFormula(formulaRaw: String, cellResolver: (Int, Int) -> String): String {
    val expr = formulaRaw.trim().removePrefix("=").trim()
    if (expr.isEmpty()) return ""
    return try {
      val upper = expr.uppercase()
      if (upper.startsWith("IF(") && findMatchingParen(expr, 2) == expr.length - 1) {
        val args = splitTopLevelArgs(expr.substring(3, expr.length - 1))
        if (args.size < 2) return "#ERR"
        val cond = evaluateCondition(args[0], cellResolver)
        val chosen = if (cond) args[1] else args.getOrElse(2) { "FALSE" }
        val trimmed = chosen.trim()
        return if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
          trimmed.substring(1, trimmed.length - 1)
        } else {
          evaluateFormula("=$trimmed", cellResolver)
        }
      }
      val resolvedFunctions = resolveFunctionCalls(expr, cellResolver)
      evaluateMathOrRef(resolvedFunctions, cellResolver)
    } catch (_: Exception) {
      "#ERR"
    }
  }

  private fun findMatchingParen(expr: String, openParenIdx: Int): Int {
    if (openParenIdx < 0 || openParenIdx >= expr.length || expr[openParenIdx] != '(') return -1
    var depth = 0
    var inQuote = false
    for (i in openParenIdx until expr.length) {
      val ch = expr[i]
      if (ch == '"') inQuote = !inQuote
      if (!inQuote) {
        if (ch == '(') depth++
        else if (ch == ')') {
          depth--
          if (depth == 0) return i
        }
      }
    }
    return -1
  }

  private fun resolveFunctionCalls(expr: String, cellResolver: (Int, Int) -> String): String {
    var current = expr
    val fnRegex = Regex("""\b(SUM|AVERAGE|AVG|MIN|MAX|COUNT)\s*\(""", RegexOption.IGNORE_CASE)
    var iterations = 0
    while (iterations < 32) {
      val match = fnRegex.find(current) ?: break
      val openIdx = match.range.last
      val closeIdx = findMatchingParen(current, openIdx)
      if (closeIdx < 0) break
      val fnName = match.groupValues[1].uppercase()
      val innerRaw = current.substring(openIdx + 1, closeIdx)
      val innerResolved = resolveFunctionCalls(innerRaw, cellResolver)
      val nums = extractNumericArgs(innerResolved, cellResolver)
      val valueStr =
        when (fnName) {
          "SUM" -> formatNumber(nums.sum())
          "AVERAGE", "AVG" -> if (nums.isEmpty()) "0" else formatNumber(nums.average())
          "MIN" -> if (nums.isEmpty()) "0" else formatNumber(nums.min())
          "MAX" -> if (nums.isEmpty()) "0" else formatNumber(nums.max())
          "COUNT" -> nums.size.toString()
          else -> "0"
        }
      current = current.substring(0, match.range.first) + valueStr + current.substring(closeIdx + 1)
      iterations++
    }
    return current
  }

  private fun evaluateCondition(condExpr: String, cellResolver: (Int, Int) -> String): Boolean {
    val resolvedCond = resolveFunctionCalls(condExpr, cellResolver)
    val ops = listOf(">=", "<=", "<>", "!=", "=", ">", "<")
    for (op in ops) {
      val idx = resolvedCond.indexOf(op)
      if (idx > 0) {
        val leftRaw = resolvedCond.substring(0, idx).trim()
        val rightRaw = resolvedCond.substring(idx + op.length).trim()
        val lStr = evaluateMathOrRef(leftRaw, cellResolver).removeSurrounding("\"")
        val rStr = evaluateMathOrRef(rightRaw, cellResolver).removeSurrounding("\"")
        val lNum = lStr.toDoubleOrNull()
        val rNum = rStr.toDoubleOrNull()
        return if (lNum != null && rNum != null) {
          when (op) {
            ">=" -> lNum >= rNum
            "<=" -> lNum <= rNum
            "<>", "!=" -> lNum != rNum
            "=" -> lNum == rNum
            ">" -> lNum > rNum
            "<" -> lNum < rNum
            else -> false
          }
        } else {
          when (op) {
            "=" -> lStr.equals(rStr, ignoreCase = true)
            "<>", "!=" -> !lStr.equals(rStr, ignoreCase = true)
            else -> false
          }
        }
      }
    }
    val v = evaluateMathOrRef(resolvedCond, cellResolver)
    return v.equals("TRUE", true) || ((v.toDoubleOrNull() ?: 0.0) != 0.0)
  }

  private fun evaluateMathOrRef(expr: String, cellResolver: (Int, Int) -> String): String {
    val trimmed = expr.trim()
    parseCellRef(trimmed)?.let { (r, c) ->
      return cellResolver(r, c).ifEmpty { "0" }
    }
    if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
      return trimmed.substring(1, trimmed.length - 1)
    }
    val substituted =
      Regex("""\b([A-Za-z]{1,3})([1-9][0-9]*)\b""").replace(trimmed) { match ->
        val pos = parseCellRef(match.value)
        val valNum = pos?.let { cellResolver(it.first, it.second).toDoubleOrNull() } ?: 0.0
        valNum.toString()
      }
    val result = ArithmeticParser(substituted).parseExpression()
    return formatNumber(result)
  }

  private fun extractNumericArgs(inner: String, cellResolver: (Int, Int) -> String): List<Double> {
    val nums = mutableListOf<Double>()
    for (part in splitTopLevelArgs(inner)) {
      val clean = part.trim()
      if (':' in clean) {
        val (a, b) = clean.split(':', limit = 2)
        val start = parseCellRef(a.trim())
        val end = parseCellRef(b.trim())
        if (start != null && end != null) {
          for (r in minOf(start.first, end.first)..maxOf(start.first, end.first)) {
            for (c in minOf(start.second, end.second)..maxOf(start.second, end.second)) {
              cellResolver(r, c).toDoubleOrNull()?.let { nums.add(it) }
            }
          }
        }
      } else {
        val pos = parseCellRef(clean)
        if (pos != null) {
          cellResolver(pos.first, pos.second).toDoubleOrNull()?.let { nums.add(it) }
        } else {
          clean.toDoubleOrNull()?.let { nums.add(it) }
        }
      }
    }
    return nums
  }

  fun saveSpreadsheet(
    workbook: ParsedSpreadsheet,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    return try {
      when (workbook.format) {
        DocumentFormat.CSV -> saveCsv(workbook, destinationFile)
        DocumentFormat.XLSX -> saveXlsxPreservingArchive(workbook, sourceFile, destinationFile)
        DocumentFormat.ODS -> saveOdsPreservingArchive(workbook, sourceFile, destinationFile)
        DocumentFormat.XLS ->
          DocumentSaveResult.Error("Legacy .xls binary workbooks are read-only. Use 'Save as .xlsx' or 'Convert to PDF'.")
        else -> DocumentSaveResult.Error("Unsupported spreadsheet format: ${workbook.format.displayLabel}")
      }
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to save spreadsheet.")
    }
  }

  fun exportAsNewXlsx(workbook: ParsedSpreadsheet, destinationFile: File): DocumentSaveResult {
    return try {
      destinationFile.parentFile?.mkdirs()
      val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
      val sheets = workbook.sheets.ifEmpty { listOf(SheetTab("Sheet1", 5, 5, emptyMap())) }

      val contentTypes = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        sheets.forEachIndexed { idx, _ ->
          append("""<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
      }
      val rootRels =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
      val wbXml = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { idx, s ->
          append("""<sheet name="${escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
      }
      val wbRels = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        sheets.forEachIndexed { idx, _ ->
          append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
        }
        append("</Relationships>")
      }

      ZipOutputStream(FileOutputStream(tmp)).use { zos ->
        writeZipEntry(zos, "[Content_Types].xml", contentTypes.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "_rels/.rels", rootRels.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "xl/workbook.xml", wbXml.toByteArray(Charsets.UTF_8))
        writeZipEntry(zos, "xl/_rels/workbook.xml.rels", wbRels.toByteArray(Charsets.UTF_8))
        sheets.forEachIndexed { idx, tab ->
          writeZipEntry(zos, "xl/worksheets/sheet${idx + 1}.xml", buildXlsxWorksheetXml(tab).toByteArray(Charsets.UTF_8))
        }
      }
      DocumentPdfWriter.atomicReplace(tmp, destinationFile)
      DocumentSaveResult.Success(destinationFile, "Saved as ${destinationFile.name}")
    } catch (e: Exception) {
      DocumentSaveResult.Error(e.localizedMessage ?: "Failed to export .xlsx workbook.")
    }
  }

  private fun saveCsv(workbook: ParsedSpreadsheet, destinationFile: File): DocumentSaveResult {
    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    val sheet = workbook.sheets.firstOrNull() ?: return DocumentSaveResult.Error("No worksheet to save.")
    val sb = StringBuilder()
    for (r in 0 until sheet.rowCount) {
      val vals =
        (0 until sheet.colCount).map { c ->
          val cell = sheet.cellAt(r, c)
          val text = cell?.rawInput ?: ""
          if (text.contains(',') || text.contains('"') || text.contains('\n')) {
            "\"${text.replace("\"", "\"\"")}\""
          } else {
            text
          }
        }
      sb.append(vals.joinToString(",")).append('\n')
    }
    tmp.writeText(sb.toString(), Charsets.UTF_8)
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved CSV changes to ${destinationFile.name}")
  }

  private fun saveXlsxPreservingArchive(
    workbook: ParsedSpreadsheet,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    val entries = linkedMapOf<String, ByteArray>()
    if (sourceFile.exists()) {
      ZipInputStream(sourceFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
          entry = zis.nextEntry
        }
      }
    }
    val relTargets = entries["xl/_rels/workbook.xml.rels"]?.let { parseRelTargets(it) } ?: emptyMap()
    val sheetMappings =
      entries["xl/workbook.xml"]?.let { parseWorkbookSheetList(it, relTargets) }
        ?: entries.keys
          .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
          .sorted()
          .mapIndexed { idx, path -> "Sheet${idx + 1}" to path }

    if (sheetMappings.isEmpty()) {
      return exportAsNewXlsx(workbook, destinationFile)
    }

    workbook.sheets.forEachIndexed { idx, tab ->
      val path =
        sheetMappings.getOrNull(idx)?.second?.let { raw ->
          if (raw.startsWith("xl/")) raw else "xl/${raw.removePrefix("/")}"
        } ?: "xl/worksheets/sheet${idx + 1}.xml"
      entries[path] = buildXlsxWorksheetXml(tab).toByteArray(Charsets.UTF_8)
    }

    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    ZipOutputStream(FileOutputStream(tmp)).use { zos ->
      entries.forEach { (name, bytes) -> writeZipEntry(zos, name, bytes) }
    }
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved workbook to ${destinationFile.name}")
  }

  private fun saveOdsPreservingArchive(
    workbook: ParsedSpreadsheet,
    sourceFile: File,
    destinationFile: File,
  ): DocumentSaveResult {
    val entries = linkedMapOf<String, ByteArray>()
    if (sourceFile.exists()) {
      ZipInputStream(sourceFile.inputStream().buffered()).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
          entry = zis.nextEntry
        }
      }
    }
    entries["content.xml"] = buildOdsSpreadsheetContentXml(workbook).toByteArray(Charsets.UTF_8)

    destinationFile.parentFile?.mkdirs()
    val tmp = File(destinationFile.parentFile, "${destinationFile.name}.tmp")
    ZipOutputStream(FileOutputStream(tmp)).use { zos ->
      val mimeBytes =
        entries.remove("mimetype")
          ?: DocumentFormat.ODS.primaryMimeType.toByteArray(Charsets.UTF_8)
      writeStoredZipEntry(zos, "mimetype", mimeBytes)
      entries.forEach { (name, bytes) -> writeZipEntry(zos, name, bytes) }
    }
    DocumentPdfWriter.atomicReplace(tmp, destinationFile)
    return DocumentSaveResult.Success(destinationFile, "Saved OpenDocument sheet to ${destinationFile.name}")
  }

  fun convertToPdf(context: Context, workbook: ParsedSpreadsheet, outputPdf: File) {
    DocumentPdfWriter.renderSpreadsheetToPdf(context, workbook, outputPdf)
  }

  fun colIndexToName(col: Int): String {
    var n = col
    val sb = StringBuilder()
    while (n >= 0) {
      sb.append(('A'.code + (n % 26)).toChar())
      n = (n / 26) - 1
    }
    return sb.reverse().toString()
  }

  fun parseCellRef(ref: String): Pair<Int, Int>? {
    val match = Regex("""^\$?([A-Za-z]{1,3})\$?([1-9][0-9]*)$""").matchEntire(ref.trim()) ?: return null
    val colStr = match.groupValues[1].uppercase()
    val rowNum = match.groupValues[2].toIntOrNull() ?: return null
    var col = 0
    for (ch in colStr) {
      col = col * 26 + (ch - 'A' + 1)
    }
    return (rowNum - 1) to (col - 1)
  }

  private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
    val result = mutableListOf<String>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var inSi = false
    val sb = StringBuilder()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "si" -> {
              inSi = true
              sb.clear()
            }
            "t" -> if (inSi) sb.append(parser.nextText())
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "si" && inSi) {
            result.add(sb.toString())
            inSi = false
          }
        }
      }
      event = parser.next()
    }
    return result
  }

  private fun parseRelTargets(xmlBytes: ByteArray): Map<String, String> {
    val map = mutableMapOf<String, String>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "Relationship") {
        val id = parser.getAttributeValue(null, "Id")
        val target = parser.getAttributeValue(null, "Target")
        if (!id.isNullOrBlank() && !target.isNullOrBlank()) map[id] = target
      }
      event = parser.next()
    }
    return map
  }

  private fun parseWorkbookSheetList(
    xmlBytes: ByteArray,
    relTargets: Map<String, String>,
  ): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
        val name = parser.getAttributeValue(null, "name") ?: "Sheet${out.size + 1}"
        val rId = parser.getAttributeValue(null, "r:id")
        val target = relTargets[rId] ?: "worksheets/sheet${out.size + 1}.xml"
        out.add(name to target)
      }
      event = parser.next()
    }
    return out
  }

  private fun parseXlsxWorksheet(
    name: String,
    xmlBytes: ByteArray,
    sharedStrings: List<String>,
  ): SheetTab {
    val cells = mutableMapOf<Pair<Int, Int>, SheetCell>()
    var maxRow = 0
    var maxCol = 0
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

    var curRef: String? = null
    var curType: String? = null
    var curValue = ""
    var curFormula: String? = null
    var inCell = false

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "c" -> {
              inCell = true
              curRef = parser.getAttributeValue(null, "r")
              curType = parser.getAttributeValue(null, "t")
              curValue = ""
              curFormula = null
            }
            "f" -> if (inCell) curFormula = "=" + parser.nextText().removePrefix("=").trim()
            "v" -> if (inCell) curValue = parser.nextText()
            "t" -> if (inCell && curType == "inlineStr") curValue = parser.nextText()
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "c" && inCell) {
            val pos = curRef?.let { parseCellRef(it) }
            if (pos != null) {
              val resolvedDisplay =
                when (curType) {
                  "s" -> {
                    val idx = curValue.toIntOrNull()
                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else curValue
                  }
                  "b" -> if (curValue == "1") "TRUE" else "FALSE"
                  else -> curValue
                }
              val raw = curFormula ?: resolvedDisplay
              if (raw.isNotEmpty()) {
                cells[pos] = SheetCell(pos.first, pos.second, raw, resolvedDisplay.ifEmpty { raw }, curFormula)
                maxRow = maxOf(maxRow, pos.first + 1)
                maxCol = maxOf(maxCol, pos.second + 1)
              }
            }
            inCell = false
          }
        }
      }
      event = parser.next()
    }
    return SheetTab(
      name = name,
      rowCount = maxOf(maxRow, 10),
      colCount = maxOf(maxCol, 6),
      cells = cells,
    )
  }

  private fun buildXlsxWorksheetXml(tab: SheetTab): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
    val rowsGrouped = tab.cells.entries.groupBy { it.key.first }.toSortedMap()
    rowsGrouped.forEach { (r, rowEntries) ->
      append("""<row r="${r + 1}">""")
      rowEntries.sortedBy { it.key.second }.forEach { (pos, cell) ->
        val ref = "${colIndexToName(pos.second)}${pos.first + 1}"
        val formula = cell.formula
        if (formula != null) {
          val numCached = cell.displayValue.toDoubleOrNull()
          if (numCached != null) {
            append("""<c r="$ref"><f>${escapeXml(formula.removePrefix("="))}</f><v>${cell.displayValue}</v></c>""")
          } else {
            append("""<c r="$ref" t="str"><f>${escapeXml(formula.removePrefix("="))}</f><v>${escapeXml(cell.displayValue)}</v></c>""")
          }
        } else {
          val num = cell.rawInput.toDoubleOrNull()
          if (num != null) {
            append("""<c r="$ref"><v>${cell.rawInput}</v></c>""")
          } else {
            append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${escapeXml(cell.rawInput)}</t></is></c>""")
          }
        }
      }
      append("</row>")
    }
    append("</sheetData></worksheet>")
  }

  private fun buildOdsSpreadsheetContentXml(workbook: ParsedSpreadsheet): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8"?>""")
    append(
      """<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" office:version="1.2"><office:body><office:spreadsheet>"""
    )
    for (sheet in workbook.sheets) {
      append("""<table:table table:name="${escapeXml(sheet.name)}">""")
      for (r in 0 until sheet.rowCount) {
        append("<table:table-row>")
        for (c in 0 until sheet.colCount) {
          val cell = sheet.cellAt(r, c)
          if (cell == null) {
            append("<table:table-cell/>")
          } else if (cell.formula != null) {
            val fAttr = escapeXml("of:=" + cell.formula.removePrefix("="))
            val num = cell.displayValue.toDoubleOrNull()
            if (num != null) {
              append("""<table:table-cell office:value-type="float" office:value="$num" table:formula="$fAttr"><text:p>${escapeXml(cell.displayValue)}</text:p></table:table-cell>""")
            } else {
              append("""<table:table-cell office:value-type="string" table:formula="$fAttr"><text:p>${escapeXml(cell.displayValue)}</text:p></table:table-cell>""")
            }
          } else {
            val num = cell.rawInput.toDoubleOrNull()
            if (num != null) {
              append("""<table:table-cell office:value-type="float" office:value="$num"><text:p>${escapeXml(cell.rawInput)}</text:p></table:table-cell>""")
            } else {
              append("""<table:table-cell office:value-type="string"><text:p>${escapeXml(cell.rawInput)}</text:p></table:table-cell>""")
            }
          }
        }
        append("</table:table-row>")
      }
      append("</table:table>")
    }
    append("</office:spreadsheet></office:body></office:document-content>")
  }

  private fun parseCsvRecords(input: String): List<List<String>> {
    val records = mutableListOf<List<String>>()
    var currentRow = mutableListOf<String>()
    val currentField = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < input.length) {
      val ch = input[i]
      if (inQuotes) {
        if (ch == '"') {
          if (i + 1 < input.length && input[i + 1] == '"') {
            currentField.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          currentField.append(ch)
        }
      } else {
        when (ch) {
          '"' -> inQuotes = true
          ',' -> {
            currentRow.add(currentField.toString())
            currentField.clear()
          }
          '\r' -> {
            if (i + 1 < input.length && input[i + 1] == '\n') i++
            currentRow.add(currentField.toString())
            currentField.clear()
            records.add(currentRow)
            currentRow = mutableListOf()
          }
          '\n' -> {
            currentRow.add(currentField.toString())
            currentField.clear()
            records.add(currentRow)
            currentRow = mutableListOf()
          }
          else -> currentField.append(ch)
        }
      }
      i++
    }
    if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(currentField.toString())
      records.add(currentRow)
    }
    return records
  }

  private fun normalizeOdsFormula(formula: String): String =
    formula.replace("[.", "").replace("]", "").replace(";", ",")

  private fun splitTopLevelArgs(s: String): List<String> {
    val args = mutableListOf<String>()
    val cur = StringBuilder()
    var depth = 0
    var inQuote = false
    for (ch in s) {
      if (ch == '"') inQuote = !inQuote
      if (!inQuote) {
        if (ch == '(') depth++
        else if (ch == ')') depth = maxOf(0, depth - 1)
        else if (ch == ',' && depth == 0) {
          args.add(cur.toString())
          cur.clear()
          continue
        }
      }
      cur.append(ch)
    }
    if (cur.isNotEmpty()) args.add(cur.toString())
    return args
  }

  private fun formatNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "0"
    val longVal = value.toLong()
    return if (value == longVal.toDouble()) longVal.toString()
    else (round(value * 10000.0) / 10000.0).toString()
  }

  private class ArithmeticParser(private val s: String) {
    private var pos = 0

    fun parseExpression(): Double {
      var x = parseTerm()
      while (pos < s.length) {
        skipSpaces()
        if (pos < s.length && s[pos] == '+') {
          pos++
          x += parseTerm()
        } else if (pos < s.length && s[pos] == '-') {
          pos++
          x -= parseTerm()
        } else {
          break
        }
      }
      return x
    }

    private fun parseTerm(): Double {
      var x = parseFactor()
      while (pos < s.length) {
        skipSpaces()
        if (pos < s.length && s[pos] == '*') {
          pos++
          x *= parseFactor()
        } else if (pos < s.length && s[pos] == '/') {
          pos++
          val denom = parseFactor()
          x = if (denom == 0.0) 0.0 else x / denom
        } else {
          break
        }
      }
      return x
    }

    private fun parseFactor(): Double {
      skipSpaces()
      if (pos < s.length && s[pos] == '+') {
        pos++
        return parseFactor()
      }
      if (pos < s.length && s[pos] == '-') {
        pos++
        return -parseFactor()
      }
      if (pos < s.length && s[pos] == '(') {
        pos++
        val x = parseExpression()
        skipSpaces()
        if (pos < s.length && s[pos] == ')') pos++
        return x
      }
      val start = pos
      while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
      return s.substring(start, pos).toDoubleOrNull() ?: 0.0
    }

    private fun skipSpaces() {
      while (pos < s.length && s[pos].isWhitespace()) pos++
    }
  }

  private fun writeZipEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
    zos.putNextEntry(ZipEntry(name))
    zos.write(bytes)
    zos.closeEntry()
  }

  private fun writeStoredZipEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
    val crc = CRC32().apply { update(bytes) }.value
    val entry =
      ZipEntry(name).apply {
        method = ZipEntry.STORED
        size = bytes.size.toLong()
        compressedSize = bytes.size.toLong()
        this.crc = crc
      }
    zos.putNextEntry(entry)
    zos.write(bytes)
    zos.closeEntry()
  }

  private fun escapeXml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
}
