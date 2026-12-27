package com.example.engagement

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

interface DefaultPdfHandlerChecker {
  fun resolveDefaultPdfHandlerPackage(context: Context): String?

  fun isPocketPdfDefaultPdfHandler(context: Context): Boolean

  fun createSelectionFlowIntent(context: Context): Intent?
}

object DefaultPdfHandlerHelper : DefaultPdfHandlerChecker {
  const val SAMPLE_PDF_FILENAME = "pocket_pdf_default_check.pdf"
  const val EXTRA_DEFAULT_CHECK_FLOW = "com.example.engagement.EXTRA_DEFAULT_CHECK_FLOW"

  override fun resolveDefaultPdfHandlerPackage(context: Context): String? {
    val probeUri = Uri.parse("content://${context.packageName}.fileprovider/shared/$SAMPLE_PDF_FILENAME")
    val probeIntent = buildPdfViewIntent(probeUri)
    val pm = context.packageManager
    val resolved =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.resolveActivity(
          probeIntent,
          PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
        )
      } else {
        @Suppress("DEPRECATION")
        pm.resolveActivity(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
      }
    return resolved?.activityInfo?.packageName
  }

  override fun isPocketPdfDefaultPdfHandler(context: Context): Boolean {
    val resolvedPackage = resolveDefaultPdfHandlerPackage(context) ?: return false
    return resolvedPackage == context.packageName
  }

  override fun createSelectionFlowIntent(context: Context): Intent? {
    val contentUri = prepareDefaultCheckSamplePdfUri(context) ?: return null
    return buildPdfViewIntent(contentUri).apply {
      putExtra(EXTRA_DEFAULT_CHECK_FLOW, true)
    }
  }

  fun buildPdfViewIntent(pdfUri: Uri): Intent =
    Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(pdfUri, "application/pdf")
      addCategory(Intent.CATEGORY_DEFAULT)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

  fun isInternalDefaultCheckUri(uri: Uri?, packageName: String, intent: Intent? = null): Boolean {
    if (intent?.getBooleanExtra(EXTRA_DEFAULT_CHECK_FLOW, false) == true) return true
    if (uri == null) return false
    return uri.authority == "$packageName.fileprovider" &&
      uri.lastPathSegment == SAMPLE_PDF_FILENAME
  }

  fun isSystemResolverPackage(packageName: String?): Boolean {
    if (packageName.isNullOrBlank()) return true
    return packageName == "android" ||
      packageName.startsWith("com.android.internal.app") ||
      packageName.contains("resolver", ignoreCase = true)
  }

  fun prepareDefaultCheckSamplePdfUri(context: Context): Uri? =
    runCatching {
      val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
      val targetFile = File(sharedDir, SAMPLE_PDF_FILENAME)
      if (!targetFile.exists() || targetFile.length() == 0L) {
        targetFile.writeBytes(MINIMAL_VALID_PDF_BYTES)
      }
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
    }.getOrNull()

  private val MINIMAL_VALID_PDF_BYTES: ByteArray =
    (
      "%PDF-1.4\n" +
        "1 0 obj<< /Type /Catalog /Pages 2 0 R >>endobj\n" +
        "2 0 obj<< /Type /Pages /Kids [3 0 R] /Count 1 >>endobj\n" +
        "3 0 obj<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>endobj\n" +
        "xref\n0 4\n0000000000 65535 f \n" +
        "0000000009 00000 n \n" +
        "0000000058 00000 n \n" +
        "0000000115 00000 n \n" +
        "trailer<< /Size 4 /Root 1 0 R >>\n" +
        "startxref\n190\n%%EOF\n"
      ).toByteArray(Charsets.US_ASCII)
}
