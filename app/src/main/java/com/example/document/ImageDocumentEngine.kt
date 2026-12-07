package com.example.document

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import java.io.File

object ImageDocumentEngine {

  fun inspectImage(file: File, format: DocumentFormat): ImageDocumentInfo {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    val rotation = if (format == DocumentFormat.JPG) readJpegExifRotation(file) else 0
    val rawW = maxOf(0, opts.outWidth)
    val rawH = maxOf(0, opts.outHeight)
    val swapped = rotation == 90 || rotation == 270
    return ImageDocumentInfo(
      format = format,
      title = file.name,
      widthPx = if (swapped) rawH else rawW,
      heightPx = if (swapped) rawW else rawH,
      rotationDegrees = rotation,
      fileSizeBytes = file.length(),
    )
  }

  fun decodeBitmapForViewer(file: File, maxDimension: Int = 2048): Bitmap? {
    return decodeSubsampled(file, maxDimension)
  }

  fun decodeBitmapForPdf(file: File): Bitmap? {
    return decodeSubsampled(file, 2400)
  }

  fun convertImageToPdf(context: Context, imageFile: File, outputPdf: File) {
    DocumentPdfWriter.renderImagesToPdf(context, listOf(imageFile), outputPdf)
  }

  fun convertImagesToPdf(context: Context, imageFiles: List<File>, outputPdf: File) {
    DocumentPdfWriter.renderImagesToPdf(context, imageFiles, outputPdf)
  }

  private fun decodeSubsampled(file: File, maxDim: Int): Bitmap? {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      return BitmapFactory.decodeFile(file.absolutePath)
    }

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
      sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
    val rotation = readJpegExifRotation(file)
    if (rotation == 0) return raw

    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    if (rotated != raw && !raw.isRecycled) raw.recycle()
    return rotated
  }

  /**
   * Minimal pure-Kotlin JPEG APP1 TIFF IFD orientation tag reader (tag 0x0112)
   * avoiding extra ExifInterface dependency weight.
   */
  private fun readJpegExifRotation(file: File): Int {
    return runCatching {
      file.inputStream().buffered().use { input ->
        val header = ByteArray(minOf(file.length(), 65_536L).toInt())
        val len = input.read(header)
        if (len < 12 || header[0] != 0xFF.toByte() || header[1] != 0xD8.toByte()) return 0
        var pos = 2
        while (pos + 4 < len) {
          if (header[pos] != 0xFF.toByte()) break
          val marker = header[pos + 1].toInt() and 0xFF
          if (marker == 0xDA || marker == 0xD9) break
          val segLen = ((header[pos + 2].toInt() and 0xFF) shl 8) or (header[pos + 3].toInt() and 0xFF)
          if (marker == 0xE1 && pos + 10 < len) {
            if (
              header[pos + 4] == 'E'.code.toByte() &&
                header[pos + 5] == 'x'.code.toByte() &&
                header[pos + 6] == 'i'.code.toByte() &&
                header[pos + 7] == 'f'.code.toByte()
            ) {
              val tiffStart = pos + 10
              if (tiffStart + 8 < len) {
                val littleEndian = header[tiffStart] == 'I'.code.toByte() && header[tiffStart + 1] == 'I'.code.toByte()
                val firstIfdOffset = readInt32(header, tiffStart + 4, littleEndian)
                val ifdPos = tiffStart + firstIfdOffset
                if (ifdPos in 0 until (len - 2)) {
                  val count = readUInt16(header, ifdPos, littleEndian)
                  for (i in 0 until minOf(count, 64)) {
                    val entry = ifdPos + 2 + i * 12
                    if (entry + 12 > len) break
                    val tag = readUInt16(header, entry, littleEndian)
                    if (tag == 0x0112) {
                      return when (readUInt16(header, entry + 8, littleEndian)) {
                        3 -> 180
                        6 -> 90
                        8 -> 270
                        else -> 0
                      }
                    }
                  }
                }
              }
            }
          }
          if (segLen < 2) break
          pos += 2 + segLen
        }
        0
      }
    }.getOrDefault(0)
  }

  private fun readUInt16(b: ByteArray, off: Int, le: Boolean): Int =
    if (le) (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)
    else ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

  private fun readInt32(b: ByteArray, off: Int, le: Boolean): Int =
    if (le) {
      (b[off].toInt() and 0xFF) or
        ((b[off + 1].toInt() and 0xFF) shl 8) or
        ((b[off + 2].toInt() and 0xFF) shl 16) or
        ((b[off + 3].toInt() and 0xFF) shl 24)
    } else {
      ((b[off].toInt() and 0xFF) shl 24) or
        ((b[off + 1].toInt() and 0xFF) shl 16) or
        ((b[off + 2].toInt() and 0xFF) shl 8) or
        (b[off + 3].toInt() and 0xFF)
    }
}
