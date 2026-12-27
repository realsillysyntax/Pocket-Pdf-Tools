package com.example.document

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.security.OfficeArchiveSecurity
import com.example.security.UriBoundaryValidator
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class DetectedDocumentInfo(
  val format: DocumentFormat,
  val displayName: String,
  val mimeType: String,
  val isVerifiedContent: Boolean,
  val errorMessage: String? = null,
)

object DocumentTypeDetector {

  private val PDF_MAGIC = byteArrayOf('%'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '-'.code.toByte())
  private val PNG_MAGIC = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
  private val OLE2_MAGIC = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())

  fun detectFile(file: File, declaredMime: String? = null): DetectedDocumentInfo {
    if (!file.exists() || !file.canRead()) {
      return DetectedDocumentInfo(
        format = DocumentFormat.UNSUPPORTED,
        displayName = file.name,
        mimeType = declaredMime ?: "application/octet-stream",
        isVerifiedContent = false,
        errorMessage = "File cannot be read or was deleted.",
      )
    }
    if (file.length() <= 0L) {
      return DetectedDocumentInfo(
        format = DocumentFormat.UNSUPPORTED,
        displayName = file.name,
        mimeType = declaredMime ?: "application/octet-stream",
        isVerifiedContent = false,
        errorMessage = "File is empty (0 bytes).",
      )
    }

    val extFormat = DocumentFormat.fromExtension(file.extension)
    val mimeFormat = DocumentFormat.fromMimeType(declaredMime)
    val hintFormat = extFormat ?: mimeFormat

    val header = ByteArray(1024)
    val readCount =
      file.inputStream().use { input ->
        var total = 0
        while (total < header.size) {
          val n = input.read(header, total, header.size - total)
          if (n <= 0) break
          total += n
        }
        total
      }

    val detected =
      detectFromHeaderAndStream(
        header = header,
        headerLength = readCount,
        zipEntriesProvider = { file.inputStream().use { inspectZipContainer(it) } },
        oleBytesProvider = {
          val maxLen = minOf(file.length(), 16L * 1024L * 1024L).toInt()
          val buf = ByteArray(maxLen)
          file.inputStream().use { it.read(buf) }
          buf
        },
        hintFormat = hintFormat,
      )

    return if (detected == DocumentFormat.UNSUPPORTED) {
      DetectedDocumentInfo(
        format = DocumentFormat.UNSUPPORTED,
        displayName = file.name,
        mimeType = declaredMime ?: "application/octet-stream",
        isVerifiedContent = false,
        errorMessage = "Unsupported or corrupted file format for ${file.name}.",
      )
    } else {
      DetectedDocumentInfo(
        format = detected,
        displayName = file.name,
        mimeType = detected.primaryMimeType,
        isVerifiedContent = true,
      )
    }
  }

  fun detectUri(context: Context, uri: Uri): DetectedDocumentInfo {
    val resolver = context.contentResolver
    val declaredMime = runCatching { resolver.getType(uri) }.getOrNull()
    val displayName = resolveDisplayName(context, uri)
    if (UriBoundaryValidator.isPrivateInternalFileUri(context, uri)) {
      return DetectedDocumentInfo(
        format = DocumentFormat.UNSUPPORTED,
        displayName = displayName,
        mimeType = declaredMime ?: "application/octet-stream",
        isVerifiedContent = false,
        errorMessage = "Access to internal app storage via file URI is blocked.",
      )
    }
    val extFormat = DocumentFormat.fromExtension(displayName.substringAfterLast('.', ""))
    val mimeFormat = DocumentFormat.fromMimeType(declaredMime)
    val hintFormat = extFormat ?: mimeFormat

    val bytes =
      try {
        resolver.openInputStream(uri)?.use { it.readNBytesCompat(512 * 1024) }
      } catch (_: SecurityException) {
        return DetectedDocumentInfo(
          format = DocumentFormat.UNSUPPORTED,
          displayName = displayName,
          mimeType = declaredMime ?: "application/octet-stream",
          isVerifiedContent = false,
          errorMessage = "Permission to read this file is no longer available.",
        )
      } catch (e: Exception) {
        return DetectedDocumentInfo(
          format = DocumentFormat.UNSUPPORTED,
          displayName = displayName,
          mimeType = declaredMime ?: "application/octet-stream",
          isVerifiedContent = false,
          errorMessage = e.localizedMessage ?: "Failed to read selected document.",
        )
      }

    if (bytes == null || bytes.isEmpty()) {
      return DetectedDocumentInfo(
        format = DocumentFormat.UNSUPPORTED,
        displayName = displayName,
        mimeType = declaredMime ?: "application/octet-stream",
        isVerifiedContent = false,
        errorMessage = "Selected file is empty or unavailable.",
      )
    }

    val detected =
      detectFromHeaderAndStream(
        header = bytes,
        headerLength = minOf(bytes.size, 1024),
        zipEntriesProvider = {
          // Re-open full stream in case central directory / XML entries extend beyond 512KB
          resolver.openInputStream(uri)?.use { inspectZipContainer(it) }
            ?: inspectZipContainer(ByteArrayInputStream(bytes))
        },
        oleBytesProvider = { bytes },
        hintFormat = hintFormat,
      )

    return if (detected == DocumentFormat.UNSUPPORTED) {
      DetectedDocumentInfo(
        format = DocumentFormat.UNSUPPORTED,
        displayName = displayName,
        mimeType = declaredMime ?: "application/octet-stream",
        isVerifiedContent = false,
        errorMessage = "Unsupported or corrupted file format: $displayName",
      )
    } else {
      DetectedDocumentInfo(
        format = detected,
        displayName = displayName,
        mimeType = detected.primaryMimeType,
        isVerifiedContent = true,
      )
    }
  }

  private fun detectFromHeaderAndStream(
    header: ByteArray,
    headerLength: Int,
    zipEntriesProvider: () -> DocumentFormat?,
    oleBytesProvider: () -> ByteArray,
    hintFormat: DocumentFormat?,
  ): DocumentFormat {
    if (headerLength <= 0) return DocumentFormat.UNSUPPORTED

    if (startsWith(header, headerLength, PDF_MAGIC)) return DocumentFormat.PDF
    if (headerLength >= 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
      return DocumentFormat.JPG
    }
    if (startsWith(header, headerLength, PNG_MAGIC)) return DocumentFormat.PNG
    if (
      headerLength >= 12 &&
        header[0] == 'R'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte() &&
        header[3] == 'F'.code.toByte() &&
        header[8] == 'W'.code.toByte() &&
        header[9] == 'E'.code.toByte() &&
        header[10] == 'B'.code.toByte() &&
        header[11] == 'P'.code.toByte()
    ) {
      return DocumentFormat.WEBP
    }
    if (headerLength >= 2 && header[0] == 'B'.code.toByte() && header[1] == 'M'.code.toByte()) {
      return DocumentFormat.BMP
    }

    // ZIP container: OOXML (.docx, .xlsx, .pptx) and OpenDocument (.odt, .ods, .odp)
    if (headerLength >= 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
      (header[2] == 0x03.toByte() || header[2] == 0x05.toByte())
    ) {
      val zipDetected =
        try {
          zipEntriesProvider()
        } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
          return DocumentFormat.UNSUPPORTED
        } catch (_: Throwable) {
          null
        }
      if (zipDetected != null) return zipDetected
      if (hintFormat in setOf(DocumentFormat.DOCX, DocumentFormat.XLSX, DocumentFormat.PPTX, DocumentFormat.ODT, DocumentFormat.ODS, DocumentFormat.ODP)) {
        return hintFormat!!
      }
      return DocumentFormat.UNSUPPORTED
    }

    // Legacy OLE2 Compound Binary Format (.doc, .xls, .ppt)
    if (startsWith(header, headerLength, OLE2_MAGIC)) {
      val oleDetected = runCatching { Ole2BinaryReader.detectFormat(oleBytesProvider()) }.getOrNull()
      if (oleDetected != null) return oleDetected
      if (hintFormat in setOf(DocumentFormat.DOC, DocumentFormat.XLS, DocumentFormat.PPT)) {
        return hintFormat!!
      }
      return DocumentFormat.UNSUPPORTED
    }

    val textPrefix = String(header, 0, headerLength, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    if (textPrefix.startsWith("{\\rtf", ignoreCase = true)) {
      return DocumentFormat.RTF
    }

    // Verify it is actually readable text (not arbitrary binary like ELF/EXE/MP4)
    val looksTextual = looksLikeReadableText(header, headerLength)
    if (!looksTextual) {
      return DocumentFormat.UNSUPPORTED
    }

    val lower = textPrefix.lowercase()
    if (
      hintFormat == DocumentFormat.HTML ||
        lower.startsWith("<!doctype html") ||
        lower.startsWith("<html") ||
        (lower.contains("<body") && lower.contains("</body>"))
    ) {
      return DocumentFormat.HTML
    }
    if (hintFormat == DocumentFormat.CSV) return DocumentFormat.CSV
    if (hintFormat == DocumentFormat.MD) return DocumentFormat.MD
    if (hintFormat == DocumentFormat.RTF) return DocumentFormat.TXT // Text fallback if non-RTF plain text renamed .rtf
    if (hintFormat == DocumentFormat.TXT) return DocumentFormat.TXT

    return if (hintFormat == null) DocumentFormat.TXT else hintFormat
  }

  private fun inspectZipContainer(inputStream: InputStream): DocumentFormat? {
    ZipInputStream(inputStream).use { zis ->
      var entryCount = 0
      var entry = zis.nextEntry
      while (entry != null) {
        entryCount++
        if (entryCount > OfficeArchiveSecurity.MAX_ZIP_ENTRIES) {
          throw OfficeArchiveSecurity.UnsafeArchiveException(
            "Office archive exceeds maximum ZIP entry count."
          )
        }
        val name = entry.name.orEmpty()
        OfficeArchiveSecurity.validateZipEntryName(name)
        when {
          name == "mimetype" -> {
            val mimeText = zis.readBytesLimited(256).toString(Charsets.UTF_8).trim()
            DocumentFormat.fromMimeType(mimeText)?.let { return it }
          }
          name == "word/document.xml" -> return DocumentFormat.DOCX
          name == "xl/workbook.xml" -> return DocumentFormat.XLSX
          name == "ppt/presentation.xml" -> return DocumentFormat.PPTX
        }
        entry = zis.nextEntry
      }
    }
    return null
  }

  private fun looksLikeReadableText(bytes: ByteArray, length: Int): Boolean {
    // Allow UTF-16 BOM
    if (length >= 2 && ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) || (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))) {
      return true
    }
    var controlBytes = 0
    for (i in 0 until length) {
      val b = bytes[i].toInt() and 0xFF
      if (b == 0) return false
      if (b < 0x20 && b != '\t'.code && b != '\n'.code && b != '\r'.code && b != 0x0C) {
        controlBytes++
      }
    }
    return controlBytes <= maxOf(1, length / 32)
  }

  private fun startsWith(haystack: ByteArray, haystackLen: Int, prefix: ByteArray): Boolean {
    if (haystackLen < prefix.size) return false
    for (i in prefix.indices) {
      if (haystack[i] != prefix[i]) return false
    }
    return true
  }

  fun resolveDisplayName(context: Context, uri: Uri): String {
    if (uri.scheme == "file") {
      return uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: "document"
    }
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) {
            val name = cursor.getString(idx)
            if (!name.isNullOrBlank()) return name
          }
        }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "document"
  }

  private fun InputStream.readNBytesCompat(maxBytes: Int): ByteArray {
    val buffer = ByteArray(8192)
    val out = java.io.ByteArrayOutputStream()
    var total = 0
    while (total < maxBytes) {
      val toRead = minOf(buffer.size, maxBytes - total)
      val read = read(buffer, 0, toRead)
      if (read <= 0) break
      out.write(buffer, 0, read)
      total += read
    }
    return out.toByteArray()
  }

  private fun InputStream.readBytesLimited(maxBytes: Int): ByteArray = readNBytesCompat(maxBytes)
}
