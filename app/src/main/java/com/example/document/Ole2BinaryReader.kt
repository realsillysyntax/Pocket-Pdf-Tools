package com.example.document

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

/**
 * Pure-Kotlin Compound File Binary Format (CFBF / OLE2) reader for legacy
 * .doc, .xls, and .ppt files. Opens streams cleanly in read-only mode without
 * heavy external dependencies and allows clean conversion to modern editable
 * .docx/.xlsx/.pptx or .pdf formats.
 */
object Ole2BinaryReader {

  private val MAGIC =
    byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())

  private data class DirEntry(
    val name: String,
    val type: Int, // 1=storage, 2=stream, 5=root
    val startSector: Int,
    val streamSize: Long,
  )

  private class CfbfContainer(private val data: ByteArray) {
    val sectorSize: Int
    val miniSectorSize: Int
    val miniStreamCutoff: Int
    val fat: IntArray
    val miniFat: IntArray
    val entries: List<DirEntry>
    val miniStreamData: ByteArray

    init {
      require(data.size >= 512) { "Truncated OLE2 header." }
      for (i in MAGIC.indices) {
        require(data[i] == MAGIC[i]) { "Not a valid OLE2 binary document." }
      }
      val sectorShift = u16(data, 30).coerceIn(9, 12)
      val miniShift = u16(data, 32).coerceIn(4, 8)
      sectorSize = 1 shl sectorShift
      miniSectorSize = 1 shl miniShift
      miniStreamCutoff = i32(data, 56).let { if (it <= 0) 4096 else it }

      val firstDirSector = i32(data, 48)
      val firstMiniFatSector = i32(data, 60)
      val miniFatSectorCount = i32(data, 64).coerceAtLeast(0)
      val firstDifatSector = i32(data, 68)
      val difatSectorCount = i32(data, 72).coerceAtLeast(0)

      val fatSectors = mutableListOf<Int>()
      for (i in 0 until 109) {
        val sec = i32(data, 76 + i * 4)
        if (sec >= 0) fatSectors.add(sec)
      }
      var difatSec = firstDifatSector
      var difatVisited = 0
      val entriesPerDifat = (sectorSize / 4) - 1
      while (difatSec >= 0 && difatVisited < difatSectorCount + 16) {
        val off = sectorOffset(difatSec)
        if (off < 0 || off + sectorSize > data.size) break
        for (i in 0 until entriesPerDifat) {
          val sec = i32(data, off + i * 4)
          if (sec >= 0) fatSectors.add(sec)
        }
        difatSec = i32(data, off + entriesPerDifat * 4)
        difatVisited++
      }

      val fatList = mutableListOf<Int>()
      for (sec in fatSectors) {
        val off = sectorOffset(sec)
        if (off < 0 || off + sectorSize > data.size) continue
        for (i in 0 until sectorSize / 4) {
          fatList.add(i32(data, off + i * 4))
        }
      }
      fat = fatList.toIntArray()

      val dirBytes = readRegularStream(firstDirSector, -1L)
      val parsedEntries = mutableListOf<DirEntry>()
      var dirOff = 0
      while (dirOff + 128 <= dirBytes.size) {
        val nameLen = u16(dirBytes, dirOff + 64).coerceIn(0, 64)
        val rawNameBytes = if (nameLen >= 2) nameLen - 2 else 0
        val name =
          if (rawNameBytes > 0) String(dirBytes, dirOff, rawNameBytes, Charsets.UTF_16LE) else ""
        val type = dirBytes[dirOff + 66].toInt() and 0xFF
        val startSec = i32(dirBytes, dirOff + 116)
        val sizeLow = i32(dirBytes, dirOff + 120).toLong() and 0xFFFFFFFFL
        if (type in setOf(1, 2, 5)) {
          parsedEntries.add(DirEntry(name, type, startSec, sizeLow))
        }
        dirOff += 128
      }
      entries = parsedEntries

      val miniFatList = mutableListOf<Int>()
      if (firstMiniFatSector >= 0 && miniFatSectorCount > 0) {
        val miniFatBytes = readRegularStream(firstMiniFatSector, (miniFatSectorCount * sectorSize).toLong())
        for (i in 0 until miniFatBytes.size / 4) {
          miniFatList.add(i32(miniFatBytes, i * 4))
        }
      }
      miniFat = miniFatList.toIntArray()

      val rootEntry = entries.firstOrNull { it.type == 5 }
      miniStreamData =
        if (rootEntry != null && rootEntry.startSector >= 0 && rootEntry.streamSize > 0) {
          readRegularStream(rootEntry.startSector, rootEntry.streamSize)
        } else {
          ByteArray(0)
        }
    }

    private fun sectorOffset(sector: Int): Int {
      if (sector < 0) return -1
      val off = (sector.toLong() + 1L) * sectorSize
      return if (off >= 512L && off < data.size) off.toInt() else -1
    }

    private fun readRegularStream(startSector: Int, expectedSize: Long): ByteArray {
      if (startSector < 0) return ByteArray(0)
      val out = ByteArrayOutputStream()
      var sec = startSector
      var hops = 0
      val maxHops = maxOf(64, (data.size / sectorSize) + 8)
      val limit = if (expectedSize > 0) expectedSize else Long.MAX_VALUE
      while (sec >= 0 && sec < fat.size && hops < maxHops && out.size() < limit) {
        val off = sectorOffset(sec)
        if (off < 0) break
        val available = minOf(sectorSize, data.size - off)
        val toWrite = minOf(available.toLong(), limit - out.size()).toInt()
        if (toWrite <= 0) break
        out.write(data, off, toWrite)
        val next = fat[sec]
        if (next == sec || next < 0) break
        sec = next
        hops++
      }
      return out.toByteArray()
    }

    private fun readMiniStream(startSector: Int, expectedSize: Long): ByteArray {
      if (startSector < 0 || miniStreamData.isEmpty() || expectedSize <= 0) return ByteArray(0)
      val out = ByteArrayOutputStream()
      var sec = startSector
      var hops = 0
      val maxHops = maxOf(64, (miniStreamData.size / miniSectorSize) + 8)
      while (sec >= 0 && sec < miniFat.size && hops < maxHops && out.size() < expectedSize) {
        val off = sec * miniSectorSize
        if (off < 0 || off >= miniStreamData.size) break
        val available = minOf(miniSectorSize, miniStreamData.size - off)
        val toWrite = minOf(available.toLong(), expectedSize - out.size()).toInt()
        if (toWrite <= 0) break
        out.write(miniStreamData, off, toWrite)
        val next = miniFat[sec]
        if (next == sec || next < 0) break
        sec = next
        hops++
      }
      return out.toByteArray()
    }

    fun getStream(vararg names: String): ByteArray? {
      val entry =
        entries.firstOrNull { e ->
          e.type == 2 && names.any { target -> e.name.equals(target, ignoreCase = true) }
        } ?: return null
      return if (entry.streamSize < miniStreamCutoff && miniStreamData.isNotEmpty()) {
        readMiniStream(entry.startSector, entry.streamSize)
      } else {
        readRegularStream(entry.startSector, entry.streamSize)
      }
    }
  }

  fun detectFormat(bytes: ByteArray): DocumentFormat? =
    runCatching {
      val cfbf = CfbfContainer(bytes)
      val names = cfbf.entries.map { it.name.lowercase() }.toSet()
      when {
        "worddocument" in names -> DocumentFormat.DOC
        "workbook" in names || "book" in names -> DocumentFormat.XLS
        "powerpoint document" in names -> DocumentFormat.PPT
        else -> null
      }
    }.getOrNull()

  fun parseLegacyDoc(file: File): ParsedWordDocument {
    val bytes =
      com.example.security.OfficeArchiveSecurity.readFileWithLimit(
        file,
        com.example.security.OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong(),
        "legacy DOC file",
      )
    val cfbf = CfbfContainer(bytes)
    val wordStream =
      cfbf.getStream("WordDocument")
        ?: error("Legacy .doc file is missing WordDocument stream.")

    // Extract clean paragraphs from FIB text bounds when uncompressed ANSI/UTF-16, or fallback stream scan
    val extractedParagraphs = extractDocTextParagraphs(wordStream, cfbf)
    val safeParagraphs =
      if (extractedParagraphs.isEmpty()) {
        listOf(
          WordParagraph(
            id = "p_0",
            text = "(No extractable text found in legacy .doc stream. Complex/encrypted .doc binary files can be converted or opened as .docx.)",
          )
        )
      } else {
        extractedParagraphs.mapIndexed { idx, line ->
          WordParagraph(
            id = "p_$idx",
            text = line,
            isHeading = idx == 0 && line.length in 2..80 && !line.endsWith("."),
            isBold = idx == 0 && line.length in 2..80 && !line.endsWith("."),
            fontSizeSp = if (idx == 0 && line.length in 2..80) 17f else 14f,
          )
        }
      }

    return ParsedWordDocument(
      format = DocumentFormat.DOC,
      title = file.name,
      paragraphs = safeParagraphs,
      isReadOnly = true,
      limitationNote =
        "Legacy binary .doc files open in read-only mode. Use 'Save as .docx' or 'Convert to PDF' to edit or export.",
    )
  }

  private fun extractDocTextParagraphs(wordStream: ByteArray, cfbf: CfbfContainer): List<String> {
    if (wordStream.size < 0x100) return emptyList()
    // Read FIB: fcMin / fcMac give primary text bounds in WordDocument in many simple .doc files;
    // Word 97+ stores piece table CLX in 1Table / 0Table, or raw runs starting around offset 0x800.
    val candidates = mutableListOf<String>()

    // Try 1Table/0Table piece-table extraction first for Unicode/CP1252 fidelity
    val flags = u16(wordStream, 0x000A)
    val tableName = if ((flags and 0x0200) != 0) "1Table" else "0Table"
    val tableStream = cfbf.getStream(tableName)
    val fcClx = if (wordStream.size > 0x1A6) i32(wordStream, 0x01A2) else -1
    val lcbClx = if (wordStream.size > 0x1AA) i32(wordStream, 0x01A6) else 0
    if (tableStream != null && fcClx >= 0 && lcbClx > 4 && fcClx + lcbClx <= tableStream.size) {
      val clxText = extractTextFromClx(wordStream, tableStream, fcClx, lcbClx)
      if (clxText.isNotBlank()) {
        candidates.addAll(splitDocLines(clxText))
      }
    }

    if (candidates.isEmpty()) {
      // Fallback: scan readable CP1252 / UTF-16LE runs inside WordDocument body
      val fcMin = i32(wordStream, 0x0018).coerceIn(0x200, wordStream.size)
      val fcMac = i32(wordStream, 0x001C).coerceIn(fcMin, wordStream.size)
      val slice =
        if (fcMac - fcMin >= 4) wordStream.copyOfRange(fcMin, fcMac)
        else wordStream.copyOfRange(minOf(0x400, wordStream.size), wordStream.size)
      val asciiText = extractReadableRuns(slice)
      candidates.addAll(splitDocLines(asciiText))
    }

    return candidates.distinct().take(2000)
  }

  private fun extractTextFromClx(
    wordStream: ByteArray,
    tableStream: ByteArray,
    fcClx: Int,
    lcbClx: Int,
  ): String {
    var pos = fcClx
    val end = fcClx + lcbClx
    while (pos < end) {
      val clxt = tableStream[pos].toInt() and 0xFF
      if (clxt == 1) {
        if (pos + 3 > end) break
        val cb = u16(tableStream, pos + 1)
        pos += 3 + cb
      } else if (clxt == 2) {
        if (pos + 5 > end) break
        val lcb = i32(tableStream, pos + 1)
        val pcdStart = pos + 5
        val pcdEnd = minOf(end, pcdStart + lcb)
        val n = (pcdEnd - pcdStart - 4) / 12
        if (n <= 0) break
        val cpBase = pcdStart
        val pcdBase = pcdStart + (n + 1) * 4
        val sb = StringBuilder()
        for (i in 0 until n) {
          val cp0 = i32(tableStream, cpBase + i * 4)
          val cp1 = i32(tableStream, cpBase + (i + 1) * 4)
          val charCount = (cp1 - cp0).coerceIn(0, 500_000)
          val pcdOff = pcdBase + i * 8
          if (pcdOff + 8 > pcdEnd) break
          val fcRaw = i32(tableStream, pcdOff + 2)
          val compressed = (fcRaw and 0x40000000) != 0
          val fc = fcRaw and 0x3FFFFFFF
          if (compressed) {
            val byteStart = fc / 2
            val byteEnd = minOf(wordStream.size, byteStart + charCount)
            if (byteStart in 0 until byteEnd) {
              sb.append(String(wordStream, byteStart, byteEnd - byteStart, Charsets.ISO_8859_1))
            }
          } else {
            val byteStart = fc
            val byteEnd = minOf(wordStream.size, byteStart + charCount * 2)
            if (byteStart in 0 until byteEnd) {
              sb.append(String(wordStream, byteStart, byteEnd - byteStart, Charsets.UTF_16LE))
            }
          }
        }
        return sb.toString()
      } else {
        break
      }
    }
    return ""
  }

  private fun extractReadableRuns(bytes: ByteArray): String {
    val sb = StringBuilder()
    var i = 0
    val current = StringBuilder()
    while (i < bytes.size) {
      val b = bytes[i].toInt() and 0xFF
      if (b in 0x20..0x7E || b == 0x09) {
        current.append(b.toChar())
      } else if (b == 0x0D || b == 0x0A || b == 0x07) {
        if (current.length >= 3) {
          sb.append(current).append('\n')
        }
        current.clear()
      } else {
        if (current.length >= 6) {
          sb.append(current).append('\n')
        }
        current.clear()
      }
      i++
    }
    if (current.length >= 3) sb.append(current)
    return sb.toString()
  }

  private fun splitDocLines(raw: String): List<String> =
    raw
      .replace('\u0007', '\t')
      .replace('\r', '\n')
      .lines()
      .map { line ->
        line.filter { ch -> ch == '\t' || ch.code >= 0x20 }.trim()
      }
      .filter { it.isNotEmpty() && !it.startsWith("HYPERLINK ") }

  fun parseLegacyXls(file: File): ParsedSpreadsheet {
    val bytes =
      com.example.security.OfficeArchiveSecurity.readFileWithLimit(
        file,
        com.example.security.OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong(),
        "legacy XLS file",
      )
    val cfbf = CfbfContainer(bytes)
    val workbookStream =
      cfbf.getStream("Workbook", "Book")
        ?: error("Legacy .xls file is missing Workbook stream.")

    val sheetEntries = mutableListOf<Pair<String, Int>>() // name to BOF offset
    val sstStrings = mutableListOf<String>()
    var pos = 0
    while (pos + 4 <= workbookStream.size) {
      val recId = u16(workbookStream, pos)
      val recLen = u16(workbookStream, pos + 2)
      val dataStart = pos + 4
      if (dataStart + recLen > workbookStream.size) break
      when (recId) {
        0x0085 -> { // BOUNDSHEET
          if (recLen >= 8) {
            val bofOffset = i32(workbookStream, dataStart)
            val strLen = workbookStream[dataStart + 6].toInt() and 0xFF
            val flags = workbookStream[dataStart + 7].toInt() and 0xFF
            val isUtf16 = (flags and 0x01) != 0
            val name =
              if (isUtf16 && dataStart + 8 + strLen * 2 <= dataStart + recLen) {
                String(workbookStream, dataStart + 8, strLen * 2, Charsets.UTF_16LE)
              } else if (!isUtf16 && dataStart + 8 + strLen <= dataStart + recLen) {
                String(workbookStream, dataStart + 8, strLen, Charsets.ISO_8859_1)
              } else {
                "Sheet ${sheetEntries.size + 1}"
              }
            sheetEntries.add(name to bofOffset)
          }
        }
        0x00FC -> { // SST
          parseBiff8Sst(workbookStream, pos, sstStrings)
        }
      }
      pos = dataStart + recLen
    }

    val tabs = mutableListOf<SheetTab>()
    if (sheetEntries.isEmpty()) {
      tabs.add(parseSheetRecords(workbookStream, 0, workbookStream.size, "Sheet1", sstStrings))
    } else {
      sheetEntries.forEachIndexed { idx, (name, bofOffset) ->
        val endOffset =
          sheetEntries.drop(idx + 1).firstOrNull()?.second?.coerceAtMost(workbookStream.size)
            ?: workbookStream.size
        tabs.add(parseSheetRecords(workbookStream, bofOffset, endOffset, name, sstStrings))
      }
    }

    return ParsedSpreadsheet(
      format = DocumentFormat.XLS,
      title = file.name,
      sheets = tabs,
      isReadOnly = true,
      limitationNote =
        "Legacy binary .xls spreadsheets open in read-only mode. Save as .xlsx or convert to PDF for editing and sharing.",
    )
  }

  private fun parseBiff8Sst(stream: ByteArray, sstRecordPos: Int, out: MutableList<String>) {
    var recPos = sstRecordPos
    val recLen = u16(stream, recPos + 2)
    if (recPos + 4 + recLen > stream.size || recLen < 8) return
    val uniqueCount = i32(stream, recPos + 8).coerceIn(0, 50_000)

    // Collect SST payload + any immediate CONTINUE (0x003C) records
    val chunks = mutableListOf<Pair<ByteArray, IntRange>>()
    chunks.add(stream to (recPos + 12 until recPos + 4 + recLen))
    var nextPos = recPos + 4 + recLen
    while (nextPos + 4 <= stream.size && u16(stream, nextPos) == 0x003C) {
      val cLen = u16(stream, nextPos + 2)
      if (nextPos + 4 + cLen > stream.size) break
      chunks.add(stream to (nextPos + 4 until nextPos + 4 + cLen))
      nextPos += 4 + cLen
    }
    // Simple SST reader within combined chunks for typical BIFF8 workbooks
    val combined = ByteArrayOutputStream()
    chunks.firstOrNull()?.let { (buf, range) -> combined.write(buf, range.first, range.last - range.first + 1) }
    chunks.drop(1).forEach { (buf, range) ->
      if (range.first <= range.last) combined.write(buf, range.first, range.last - range.first + 1)
    }
    val buf = combined.toByteArray()
    var off = 0
    while (out.size < uniqueCount && off + 3 <= buf.size) {
      val cch = u16(buf, off)
      val flags = buf[off + 2].toInt() and 0xFF
      off += 3
      val isHighByte = (flags and 0x01) != 0
      val hasExt = (flags and 0x04) != 0
      val hasRich = (flags and 0x08) != 0
      val rtCount = if (hasRich && off + 2 <= buf.size) u16(buf, off).also { off += 2 } else 0
      val extSize = if (hasExt && off + 4 <= buf.size) i32(buf, off).also { off += 4 } else 0
      val byteLen = if (isHighByte) cch * 2 else cch
      if (off + byteLen > buf.size) break
      val str =
        if (isHighByte) String(buf, off, byteLen, Charsets.UTF_16LE)
        else String(buf, off, byteLen, Charsets.ISO_8859_1)
      out.add(str)
      off += byteLen + rtCount * 4 + extSize.coerceAtLeast(0)
    }
  }

  private fun parseSheetRecords(
    stream: ByteArray,
    startOffset: Int,
    endOffset: Int,
    sheetName: String,
    sst: List<String>,
  ): SheetTab {
    val cells = mutableMapOf<Pair<Int, Int>, SheetCell>()
    var maxRow = 0
    var maxCol = 0
    var pos = startOffset.coerceAtLeast(0)
    while (pos + 4 <= endOffset) {
      val recId = u16(stream, pos)
      val recLen = u16(stream, pos + 2)
      val dataStart = pos + 4
      if (dataStart + recLen > endOffset) break
      when (recId) {
        0x000A -> if (pos > startOffset) break // EOF of sheet
        0x00FD -> { // LABELSST
          if (recLen >= 10) {
            val r = u16(stream, dataStart)
            val c = u16(stream, dataStart + 2)
            val sstIdx = i32(stream, dataStart + 6)
            val text = sst.getOrElse(sstIdx) { "" }
            cells[r to c] = SheetCell(r, c, text, text)
            maxRow = maxOf(maxRow, r + 1)
            maxCol = maxOf(maxCol, c + 1)
          }
        }
        0x0204 -> { // LABEL
          if (recLen >= 8) {
            val r = u16(stream, dataStart)
            val c = u16(stream, dataStart + 2)
            val len = u16(stream, dataStart + 6)
            val text =
              if (dataStart + 8 + len <= dataStart + recLen) {
                String(stream, dataStart + 8, len, Charsets.ISO_8859_1)
              } else ""
            cells[r to c] = SheetCell(r, c, text, text)
            maxRow = maxOf(maxRow, r + 1)
            maxCol = maxOf(maxCol, c + 1)
          }
        }
        0x0203 -> { // NUMBER
          if (recLen >= 14) {
            val r = u16(stream, dataStart)
            val c = u16(stream, dataStart + 2)
            val num = ByteBuffer.wrap(stream, dataStart + 6, 8).order(ByteOrder.LITTLE_ENDIAN).double
            val formatted = formatNumber(num)
            cells[r to c] = SheetCell(r, c, formatted, formatted)
            maxRow = maxOf(maxRow, r + 1)
            maxCol = maxOf(maxCol, c + 1)
          }
        }
        0x027E -> { // RK
          if (recLen >= 10) {
            val r = u16(stream, dataStart)
            val c = u16(stream, dataStart + 2)
            val rk = i32(stream, dataStart + 6)
            val num = decodeRk(rk)
            val formatted = formatNumber(num)
            cells[r to c] = SheetCell(r, c, formatted, formatted)
            maxRow = maxOf(maxRow, r + 1)
            maxCol = maxOf(maxCol, c + 1)
          }
        }
        0x0006 -> { // FORMULA cached numeric value
          if (recLen >= 14) {
            val r = u16(stream, dataStart)
            val c = u16(stream, dataStart + 2)
            val num = ByteBuffer.wrap(stream, dataStart + 6, 8).order(ByteOrder.LITTLE_ENDIAN).double
            val formatted = formatNumber(num)
            cells[r to c] = SheetCell(r, c, formatted, formatted)
            maxRow = maxOf(maxRow, r + 1)
            maxCol = maxOf(maxCol, c + 1)
          }
        }
      }
      pos = dataStart + recLen
    }
    return SheetTab(
      name = sheetName,
      rowCount = maxOf(maxRow, 5),
      colCount = maxOf(maxCol, 4),
      cells = cells,
    )
  }

  fun parseLegacyPpt(file: File): ParsedPresentation {
    val bytes =
      com.example.security.OfficeArchiveSecurity.readFileWithLimit(
        file,
        com.example.security.OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong(),
        "legacy PPT file",
      )
    val cfbf = CfbfContainer(bytes)
    val pptStream =
      cfbf.getStream("PowerPoint Document")
        ?: error("Legacy .ppt file is missing PowerPoint Document stream.")

    val slides = mutableListOf<SlideData>()
    val textAccumulator = mutableListOf<MutableList<String>>()
    extractPptRecords(pptStream, 0, pptStream.size, textAccumulator)

    val nonEmptySlides = textAccumulator.filter { it.isNotEmpty() }
    if (nonEmptySlides.isEmpty()) {
      slides.add(
        SlideData(
          slideNumber = 1,
          title = "Slide 1",
          textElements =
            listOf(
              SlideTextElement(
                id = "s1_0",
                shapeIndex = 0,
                paragraphIndex = 0,
                text = "(No extractable text found in legacy .ppt binary stream.)",
              )
            ),
        )
      )
    } else {
      nonEmptySlides.forEachIndexed { idx, lines ->
        val num = idx + 1
        slides.add(
          SlideData(
            slideNumber = num,
            title = lines.firstOrNull()?.take(60) ?: "Slide $num",
            textElements =
              lines.mapIndexed { lineIdx, line ->
                SlideTextElement(
                  id = "s${num}_$lineIdx",
                  shapeIndex = lineIdx,
                  paragraphIndex = lineIdx,
                  text = line,
                  isTitle = lineIdx == 0,
                  isBold = lineIdx == 0,
                  fontSizeSp = if (lineIdx == 0) 20f else 15f,
                )
              },
          )
        )
      }
    }

    return ParsedPresentation(
      format = DocumentFormat.PPT,
      title = file.name,
      slides = slides,
      isReadOnly = true,
      limitationNote =
        "Legacy binary .ppt decks open in read-only mode. Use 'Save as .pptx' or 'Convert to PDF' to edit slides.",
    )
  }

  private fun extractPptRecords(
    stream: ByteArray,
    start: Int,
    end: Int,
    slideGroups: MutableList<MutableList<String>>,
  ) {
    var pos = start
    while (pos + 8 <= end) {
      val verInst = u16(stream, pos)
      val recVer = verInst and 0x000F
      val recType = u16(stream, pos + 2)
      val recLen = i32(stream, pos + 4)
      val dataStart = pos + 8
      if (recLen < 0 || dataStart + recLen > end) break

      if (recType == 1006) { // RT_Slide
        slideGroups.add(mutableListOf())
      }
      if (recVer == 0x000F) {
        extractPptRecords(stream, dataStart, dataStart + recLen, slideGroups)
      } else if (recType == 4000) { // TextCharsAtom (UTF-16LE)
        val txt = String(stream, dataStart, recLen, Charsets.UTF_16LE).trim()
        if (txt.isNotEmpty()) {
          val group = slideGroups.lastOrNull() ?: mutableListOf<String>().also { slideGroups.add(it) }
          txt.replace('\r', '\n').lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach {
            group.add(it)
          }
        }
      } else if (recType == 4008) { // TextBytesAtom (ASCII/Latin1)
        val txt = String(stream, dataStart, recLen, Charsets.ISO_8859_1).trim()
        if (txt.isNotEmpty()) {
          val group = slideGroups.lastOrNull() ?: mutableListOf<String>().also { slideGroups.add(it) }
          txt.replace('\r', '\n').lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach {
            group.add(it)
          }
        }
      }
      pos = dataStart + recLen
    }
  }

  private fun decodeRk(rk: Int): Double {
    val isInt = (rk and 0x02) != 0
    val div100 = (rk and 0x01) != 0
    val base =
      if (isInt) {
        (rk shr 2).toDouble()
      } else {
        val bits = ((rk and -4).toLong() shl 32)
        java.lang.Double.longBitsToDouble(bits)
      }
    return if (div100) base / 100.0 else base
  }

  private fun formatNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "0"
    val longVal = value.toLong()
    return if (value == longVal.toDouble()) longVal.toString()
    else {
      val rounded = kotlin.math.round(value * 10000.0) / 10000.0
      rounded.toString()
    }
  }

  private fun u16(b: ByteArray, off: Int): Int =
    (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

  private fun i32(b: ByteArray, off: Int): Int =
    (b[off].toInt() and 0xFF) or
      ((b[off + 1].toInt() and 0xFF) shl 8) or
      ((b[off + 2].toInt() and 0xFF) shl 16) or
      ((b[off + 3].toInt() and 0xFF) shl 24)
}
