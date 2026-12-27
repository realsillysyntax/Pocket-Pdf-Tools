package com.example.security

import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import org.w3c.dom.Document
import org.xml.sax.EntityResolver
import org.xml.sax.InputSource
import org.xmlpull.v1.XmlPullParser

/**
 * Security controls for Office ZIP containers (.docx, .pptx, .xlsx, .odt, .ods, .odp)
 * and DOM/Transformer XML processing against decompression bombs, entry-count DoS,
 * zip-slip path traversal entries, and DOCTYPE/XXE external entity resolution.
 */
object OfficeArchiveSecurity {
  const val MAX_ZIP_ENTRIES = 4096
  const val MAX_ENTRY_BYTES = 16L * 1024L * 1024L
  const val MAX_TOTAL_DECOMPRESSED_BYTES = 64L * 1024L * 1024L
  const val MAX_RAW_ARCHIVE_BYTES = 32 * 1024 * 1024

  class UnsafeArchiveException(message: String) : SecurityException(message)

  fun validateZipEntryName(name: String) {
    if (name.isBlank() || name.length > 512) {
      throw UnsafeArchiveException("Office archive contains an invalid entry name.")
    }
    if (name.indexOf('\u0000') >= 0 || name.startsWith("/") || name.startsWith("\\")) {
      throw UnsafeArchiveException("Office archive contains a disallowed absolute path entry.")
    }
    val segments = name.split('/', '\\')
    if (segments.any { it == ".." }) {
      throw UnsafeArchiveException("Office archive contains a path traversal entry.")
    }
  }

  /**
   * Reads an [InputStream] into memory up to [maxBytes], throwing [UnsafeArchiveException]
   * before overflowing heap memory.
   */
  fun readStreamWithLimit(
    inputStream: InputStream,
    maxBytes: Long,
    label: String = "document stream",
  ): ByteArray {
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    var total = 0L
    while (true) {
      val read = inputStream.read(buffer)
      if (read <= 0) break
      total += read
      if (total > maxBytes) {
        throw UnsafeArchiveException("Input $label exceeds maximum safe size limit.")
      }
      out.write(buffer, 0, read)
    }
    return out.toByteArray()
  }

  /**
   * Reads a [File] into memory up to [maxBytes], throwing [UnsafeArchiveException]
   * without allocating an unbounded buffer.
   */
  fun readFileWithLimit(
    file: File,
    maxBytes: Long = MAX_RAW_ARCHIVE_BYTES.toLong(),
    label: String = "document file",
  ): ByteArray {
    if (file.length() > maxBytes) {
      throw UnsafeArchiveException("Input $label exceeds maximum safe size limit.")
    }
    return file.inputStream().buffered().use { readStreamWithLimit(it, maxBytes, label) }
  }

  /**
   * Reads entries from a [ZipInputStream] enforcing entry count, entry path safety,
   * per-entry uncompressed size, and cumulative uncompressed archive size limits.
   */
  fun readZipEntries(
    inputStream: InputStream,
    maxEntries: Int = MAX_ZIP_ENTRIES,
    maxEntryBytes: Long = MAX_ENTRY_BYTES,
    maxTotalBytes: Long = MAX_TOTAL_DECOMPRESSED_BYTES,
    includeEntry: (ZipEntry) -> Boolean = { !it.isDirectory },
  ): LinkedHashMap<String, ByteArray> {
    val entries = linkedMapOf<String, ByteArray>()
    var entryCount = 0
    var cumulativeBytes = 0L
    ZipInputStream(inputStream.buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entryCount++
        if (entryCount > maxEntries) {
          throw UnsafeArchiveException("Office archive exceeds maximum ZIP entry count ($maxEntries).")
        }
        val name = entry.name.orEmpty()
        validateZipEntryName(name)
        if (!entry.isDirectory && includeEntry(entry)) {
          val bytes = readCurrentZipEntry(zis, maxEntryBytes, maxTotalBytes - cumulativeBytes)
          cumulativeBytes += bytes.size
          entries[name] = bytes
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }
    return entries
  }

  /**
   * Iterates entries in [ZipInputStream] with safety limits without retaining unwanted binary assets.
   */
  inline fun scanZipEntries(
    inputStream: InputStream,
    maxEntries: Int = MAX_ZIP_ENTRIES,
    maxEntryBytes: Long = MAX_ENTRY_BYTES,
    maxTotalBytes: Long = MAX_TOTAL_DECOMPRESSED_BYTES,
    onEntry: (entry: ZipEntry, readBytes: () -> ByteArray) -> Boolean,
  ) {
    var entryCount = 0
    var cumulativeBytes = 0L
    ZipInputStream(inputStream.buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entryCount++
        if (entryCount > maxEntries) {
          throw UnsafeArchiveException("Office archive exceeds maximum ZIP entry count ($maxEntries).")
        }
        validateZipEntryName(entry.name.orEmpty())
        var cachedEntryBytes: ByteArray? = null
        val shouldContinue =
          onEntry(entry) {
            cachedEntryBytes
              ?: readCurrentZipEntry(
                zis = zis,
                maxEntryBytes = maxEntryBytes,
                remainingTotalBytes = maxTotalBytes - cumulativeBytes,
              ).also { bytes ->
                cumulativeBytes += bytes.size
                cachedEntryBytes = bytes
              }
          }
        zis.closeEntry()
        if (!shouldContinue) break
        entry = zis.nextEntry
      }
    }
  }

  fun readCurrentZipEntry(
    zis: ZipInputStream,
    maxEntryBytes: Long = MAX_ENTRY_BYTES,
    remainingTotalBytes: Long = MAX_TOTAL_DECOMPRESSED_BYTES,
  ): ByteArray {
    if (remainingTotalBytes < 0L) {
      throw UnsafeArchiveException("Office archive exceeds maximum uncompressed size limit.")
    }
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    var entryBytes = 0L
    val hardLimit = minOf(maxEntryBytes, remainingTotalBytes)
    while (true) {
      val read = zis.read(buffer)
      if (read <= 0) break
      entryBytes += read
      if (entryBytes > hardLimit) {
        throw UnsafeArchiveException("Office archive entry exceeds maximum safe decompressed size.")
      }
      out.write(buffer, 0, read)
    }
    return out.toByteArray()
  }

  fun assertNoDisallowedXmlDoctype(xmlBytes: ByteArray) {
    if (containsDisallowedXmlDeclaration(xmlBytes)) {
      throw UnsafeArchiveException("Office XML contains forbidden DOCTYPE or ENTITY declarations.")
    }
  }

  private fun containsDisallowedXmlDeclaration(xmlBytes: ByteArray): Boolean {
    var i = 0
    val len = xmlBytes.size
    while (i + 1 < len) {
      if (xmlBytes[i] == '<'.code.toByte() && xmlBytes[i + 1] == '!'.code.toByte()) {
        var j = i + 2
        while (j < len && (xmlBytes[j] == ' '.code.toByte() || xmlBytes[j] == '\t'.code.toByte() || xmlBytes[j] == '\r'.code.toByte() || xmlBytes[j] == '\n'.code.toByte())) {
          j++
        }
        if (matchesAsciiIgnoreCase(xmlBytes, j, "DOCTYPE") || matchesAsciiIgnoreCase(xmlBytes, j, "ENTITY")) {
          return true
        }
      }
      i++
    }
    // Also inspect decoded prefix/UTF-16 variants for legacy encodings
    val prefixLen = minOf(xmlBytes.size, 64 * 1024)
    val utf16Preview =
      if (prefixLen >= 2 &&
        ((xmlBytes[0] == 0xFF.toByte() && xmlBytes[1] == 0xFE.toByte()) ||
          (xmlBytes[0] == 0xFE.toByte() && xmlBytes[1] == 0xFF.toByte()))
      ) {
        String(xmlBytes, 0, prefixLen, Charsets.UTF_16)
      } else {
        null
      }
    return utf16Preview != null &&
      (utf16Preview.contains("<!DOCTYPE", ignoreCase = true) || utf16Preview.contains("<!ENTITY", ignoreCase = true))
  }

  private fun matchesAsciiIgnoreCase(bytes: ByteArray, offset: Int, token: String): Boolean {
    if (offset + token.length > bytes.size) return false
    for (k in token.indices) {
      val b = bytes[offset + k].toInt() and 0xFF
      val upper = if (b in 'a'.code..'z'.code) b - 32 else b
      if (upper != token[k].code) return false
    }
    return true
  }

  fun newSafePullParser(xmlBytes: ByteArray): XmlPullParser {
    assertNoDisallowedXmlDoctype(xmlBytes)
    val parser = Xml.newPullParser()
    runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false) }
    runCatching { parser.setFeature("http://xmlpull.org/v1/doc/features.html#process-docdecl", false) }
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    return parser
  }

  fun newSecureDocumentBuilder(): DocumentBuilder {
    val factory =
      DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        isXIncludeAware = false
        isExpandEntityReferences = false
        runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
        runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "") }
      }
    return factory.newDocumentBuilder().apply {
      setEntityResolver(EntityResolver { _, _ -> InputSource(StringReader("")) })
    }
  }

  fun parseXmlDomSafely(xmlBytes: ByteArray): Document {
    assertNoDisallowedXmlDoctype(xmlBytes)
    return newSecureDocumentBuilder().parse(xmlBytes.inputStream())
  }

  fun newSecureTransformerFactory(): TransformerFactory {
    return TransformerFactory.newInstance().apply {
      runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
      runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
      runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalStylesheet", "") }
    }
  }
}
