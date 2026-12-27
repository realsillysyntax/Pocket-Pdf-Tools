package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ads.ConsentStatusSummary
import com.example.ads.ConsentUiState
import com.example.bookmaker.BookCreationMode
import com.example.bookmaker.BookDraftRepository
import com.example.bookmaker.FontImportOutcome
import com.example.bookmaker.ThemeImportOutcome
import com.example.document.DocumentFormat
import com.example.document.DocumentSaveResult
import com.example.document.DocumentTypeDetector
import com.example.document.ParsedPresentation
import com.example.document.PresentationDocumentEngine
import com.example.document.SlideData
import com.example.document.SlideTextElement
import com.example.document.SpreadsheetDocumentEngine
import com.example.document.WordOdfDocumentEngine
import com.example.notifications.NotificationDestinationType
import com.example.notifications.NotificationIntentContract
import com.example.pdf.CompressionQuality
import com.example.pdf.EditablePdfImage
import com.example.pdf.FontLibraryManager
import com.example.pdf.ImageScaleMode
import com.example.pdf.ImageToPdfProcessor
import com.example.pdf.ImageToPdfProjectStore
import com.example.pdf.ImageToPdfSettings
import com.example.pdf.OcrMode
import com.example.pdf.OcrProject
import com.example.pdf.OcrProjectRepository
import com.example.pdf.OfficeConverter
import com.example.pdf.PdfEditorEngine
import com.example.pdf.PdfEngine
import com.example.pdf.PdfOrientationOption
import com.example.pdf.PdfPageSizeOption
import com.example.pdf.PdfRepository
import com.example.pdf.PhotoOcrEngine
import com.example.security.OfficeArchiveSecurity
import com.example.security.PdfPasswordPolicy
import com.example.security.UriBoundaryValidator
import com.example.ui.PocketPdfViewModel
import com.example.ui.components.PrivacyDisclosureDialog
import com.example.ui.theme.PocketPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityRemediationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    runCatching {
      val sCacheField = FileProvider::class.java.getDeclaredField("sCache")
      sCacheField.isAccessible = true
      (sCacheField.get(null) as? MutableMap<*, *>)?.clear()
    }
    context = ApplicationProvider.getApplicationContext()
    PDFBoxResourceLoader.init(context)
  }

  // =========================================================================
  // H-1: Internal file URI disclosure
  // =========================================================================

  @Test
  fun `h1 manifest external ACTION_VIEW excludes file scheme and retains content scheme`() {
    val pm = context.packageManager
    val contentPdfIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(Uri.parse("content://external.provider/doc.pdf"), "application/pdf")
      addCategory(Intent.CATEGORY_DEFAULT)
    }
    val filePdfIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(Uri.parse("file:///sdcard/doc.pdf"), "application/pdf")
      addCategory(Intent.CATEGORY_DEFAULT)
    }
    val flags = PackageManager.MATCH_DEFAULT_ONLY
    val contentMatches =
      if (Build.VERSION.SDK_INT >= 33) {
        pm.queryIntentActivities(contentPdfIntent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(contentPdfIntent, flags)
      }
    val fileMatches =
      if (Build.VERSION.SDK_INT >= 33) {
        pm.queryIntentActivities(filePdfIntent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(filePdfIntent, flags)
      }

    assertTrue(
      "Pocket PDF must match external content:// application/pdf intents",
      contentMatches.any { it.activityInfo.packageName == context.packageName },
    )
    assertFalse(
      "Pocket PDF must NOT advertise file:// scheme in external ACTION_VIEW intent filters",
      fileMatches.any { it.activityInfo.packageName == context.packageName },
    )
  }

  @Test
  fun `h1 canonical boundary rejects internal private paths across PDF Office and OCR importers`() {
    runBlocking {
      val filesTarget = File(context.filesDir, "image_projects/index.json").apply {
        parentFile?.mkdirs()
        writeText("""{"projects":[]}""")
      }
      val cacheTarget = File(context.cacheDir, "secret_stage.pdf").apply {
        writeText("%PDF-1.4\n%%EOF\n")
      }
      val noBackupTarget = File(context.noBackupFilesDir, "nobackup.dat").apply {
        parentFile?.mkdirs()
        writeText("secret")
      }
      val codeCacheTarget = File(context.codeCacheDir, "code_cache.dat").apply {
        parentFile?.mkdirs()
        writeText("secret")
      }
      val prefsTraversal = File(context.filesDir, "../shared_prefs/pocket_pdf_prefs.xml").apply {
        parentFile?.mkdirs()
        writeText("<map/>")
      }

      val privateUris =
        listOf(
          Uri.fromFile(filesTarget),
          Uri.fromFile(cacheTarget),
          Uri.fromFile(noBackupTarget),
          Uri.fromFile(codeCacheTarget),
          Uri.fromFile(prefsTraversal),
        )

      val pdfEngine = PdfEngine(context)
      val editorEngine = PdfEditorEngine(context)

      privateUris.forEach { badUri ->
        assertTrue(
          "UriBoundaryValidator must detect private internal URI: $badUri",
          UriBoundaryValidator.isPrivateInternalFileUri(context, badUri),
        )

        var rejectedPdfImport = false
        try {
          pdfEngine.importPdfFromUri(badUri)
        } catch (_: SecurityException) {
          rejectedPdfImport = true
        }
        assertTrue("importPdfFromUri must reject $badUri", rejectedPdfImport)

        var rejectedDocImport = false
        try {
          pdfEngine.importAnyDocumentFromUri(badUri)
        } catch (_: SecurityException) {
          rejectedDocImport = true
        }
        assertTrue("importAnyDocumentFromUri must reject $badUri", rejectedDocImport)

        var rejectedStage = false
        try {
          pdfEngine.stageTempPdfFromUri(badUri)
        } catch (_: SecurityException) {
          rejectedStage = true
        }
        assertTrue("stageTempPdfFromUri must reject $badUri", rejectedStage)

        var rejectedRehydrate = true
        rejectedRehydrate = !pdfEngine.rehydrateFileFromUriIfAccessible(
          badUri,
          File(context.cacheDir, "rehydrated_probe.pdf"),
        )
        assertTrue("rehydrateFileFromUriIfAccessible must reject $badUri", rejectedRehydrate)

        var rejectedEditor = false
        try {
          editorEngine.openEditableSessionFromUri(badUri)
        } catch (_: SecurityException) {
          rejectedEditor = true
        }
        assertTrue("openEditableSessionFromUri must reject $badUri", rejectedEditor)

        var rejectedOffice = false
        try {
          OfficeConverter.convertDocxToPdf(context, badUri, File(context.cacheDir, "blocked_doc.pdf"))
        } catch (_: SecurityException) {
          rejectedOffice = true
        }
        assertTrue("OfficeConverter must reject $badUri", rejectedOffice)

        var rejectedOcr = false
        try {
          PhotoOcrEngine.loadBitmapForOcr(context, badUri)
        } catch (_: SecurityException) {
          rejectedOcr = true
        }
        assertTrue("PhotoOcrEngine must reject $badUri", rejectedOcr)

        val detected = DocumentTypeDetector.detectUri(context, badUri)
        assertFalse("DocumentTypeDetector must reject $badUri", detected.isVerifiedContent)

        val fontResult = FontLibraryManager.importCustomFontFromUri(context, badUri)
        assertTrue("FontLibraryManager must reject $badUri", fontResult is FontLibraryManager.FontImportResult.Error)
      }
    }
  }

  @Test
  fun `h1 preserves legitimate external content URI import and OCR own-project reload`() {
    runBlocking {
      val pdfBytes = ByteArrayOutputStream().use { bos ->
        PDDocument().use { doc ->
          doc.addPage(PDPage())
          doc.save(bos)
        }
        bos.toByteArray()
      }
      val externalContentUri = Uri.parse("content://com.external.docs.provider/document/report.pdf")
      Shadows.shadowOf(context.contentResolver).registerInputStream(
        externalContentUri,
        ByteArrayInputStream(pdfBytes),
      )

      val pdfEngine = PdfEngine(context)
      val (importedFile, displayName) = pdfEngine.importPdfFromUri(externalContentUri)
      assertTrue(importedFile.exists())
      assertTrue(displayName.endsWith(".pdf"))
      assertEquals(1, pdfEngine.getPageCount(importedFile))

      // Saved OCR project image inside ocr_projects/<id>/images/ remains reloadable while arbitrary files are blocked
      val ocrRepo = OcrProjectRepository(context)
      val tinyPng = ByteArrayOutputStream().use { bos ->
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
        bmp.recycle()
        bos.toByteArray()
      }
      val externalImgUri = Uri.parse("content://com.external.gallery/media/scan1.png")
      Shadows.shadowOf(context.contentResolver).registerInputStream(
        externalImgUri,
        ByteArrayInputStream(tinyPng),
      )
      val arbitraryInternalUri = Uri.fromFile(
        File(context.filesDir, "image_projects/secret.png").apply {
          parentFile?.mkdirs()
          writeBytes(tinyPng)
        }
      )
      val savedProject = ocrRepo.saveProject(
        existingId = "sec_ocr_proj",
        title = "Security OCR",
        text = "Sample text",
        languageCode = "en",
        detectedLanguage = "English",
        usedOnline = false,
        ocrModeName = OcrMode.OFFLINE_ENGLISH.name,
        sourceUris = listOf(externalImgUri, arbitraryInternalUri),
      )
      assertEquals(1, savedProject.imageFilePaths.size)
      val ownProjectBmp = PhotoOcrEngine.loadBitmapForOcr(context, Uri.fromFile(File(savedProject.imageFilePaths.first())))
      assertEquals(16, ownProjectBmp.width)
      ownProjectBmp.recycle()

      // Internal signed PDF registration path succeeds without passing file:// through openExternalPdfUri
      val signedDir = File(context.cacheDir, "signed_exports").apply { mkdirs() }
      val signedFile = File(signedDir, "internal_signed_test.pdf").apply { writeBytes(pdfBytes) }
      val db = Room.inMemoryDatabaseBuilder(context, com.example.data.PocketPdfDatabase::class.java)
        .allowMainThreadQueries()
        .build()
      try {
        val repo = PdfRepository(db.managedPdfDao(), pdfEngine)
        val consentManager = com.example.ads.ConsentManager(context)
        val vm = PocketPdfViewModel(
          appContext = context,
          pdfRepository = repo,
          pdfEngine = pdfEngine,
          rewardRepository = com.example.data.RewardRepository(db.rewardDao()),
          consentManager = consentManager,
          rewardedAdManager = com.example.ads.RewardedAdManager.getInstance(context) { false },
        )
        vm.importInternalSignedPdf(signedFile)
        val deadlines = System.currentTimeMillis() + 3_000L
        while (vm.pendingViewerNav.value == null && System.currentTimeMillis() < deadlines) {
          Thread.sleep(25)
          org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
        assertNotNull("importInternalSignedPdf must register and open viewer", vm.pendingViewerNav.value)
      } finally {
        db.close()
      }
    }
  }

  // =========================================================================
  // M-6: Backup rules, device-transfer consistency, and truthful Privacy dialog
  // =========================================================================

  @Test
  fun `m6 backup and data extraction rules fix update prefs name and consistently exclude sensitive data`() {
    data class XmlRules(val prefs: Set<String>, val dbs: Set<String>, val files: Set<String>)

    fun parseSectionRules(resId: Int, sectionTag: String): XmlRules {
      val prefs = mutableSetOf<String>()
      val dbs = mutableSetOf<String>()
      val files = mutableSetOf<String>()
      val parser = context.resources.getXml(resId)
      var inSection = false
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            if (parser.name == sectionTag) {
              inSection = true
            } else if (inSection && parser.name == "exclude") {
              val domain = parser.getAttributeValue(null, "domain")
              val path = parser.getAttributeValue(null, "path")
              when (domain) {
                "sharedpref" -> if (path != null) prefs.add(path)
                "database" -> if (path != null) dbs.add(path)
                "file" -> if (path != null) files.add(path)
              }
            }
          }
          XmlPullParser.END_TAG -> {
            if (parser.name == sectionTag) inSection = false
          }
        }
        event = parser.next()
      }
      return XmlRules(prefs, dbs, files)
    }

    val fullBackup = parseSectionRules(R.xml.backup_rules, "full-backup-content")
    val cloudBackup = parseSectionRules(R.xml.data_extraction_rules, "cloud-backup")
    val deviceTransfer = parseSectionRules(R.xml.data_extraction_rules, "device-transfer")

    val expectedPrefs = setOf(
      "com.google.android.gms.appid.xml",
      "admob.xml",
      "__androidx_security_crypto_encrypted_prefs__.xml",
      "pocket_pdf_in_app_updates.xml",
      "pocket_pdf_notif_auth.xml",
      "pocket_pdf_fcm_prefs.xml",
      "pocket_pdf_storage_access_prefs.xml",
      "pocket_pdf_hybrid_quotas.xml",
    )
    val expectedDbs = setOf(
      "google_app_measurement_local.db",
      "pocket_pdf_tools.db",
      "pocket_pdf_tools.db-wal",
      "pocket_pdf_tools.db-shm",
    )
    val expectedFiles = setOf(
      "image_projects",
      "pdfs",
      "documents",
      "exports",
      "ocr_projects",
      "saved_signatures",
      "book_maker",
      "theme_backgrounds",
    )

    listOf(fullBackup, cloudBackup, deviceTransfer).forEach { rules ->
      assertFalse(
        "Typo pocket_pdf_in_app_update_prefs.xml must not be present",
        "pocket_pdf_in_app_update_prefs.xml" in rules.prefs,
      )
      assertTrue("Expected sensitive sharedpref exclusions missing in $rules", rules.prefs.containsAll(expectedPrefs))
      assertTrue("Expected sensitive DB exclusions missing in $rules", rules.dbs.containsAll(expectedDbs))
      assertTrue("Expected document/project dir exclusions missing in $rules", rules.files.containsAll(expectedFiles))
    }
    assertEquals(cloudBackup, deviceTransfer)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `m6 PrivacyDisclosureDialog accurately discloses Firebase AI Logic App Check FCM and AdMob`() {
    composeTestRule.setContent {
      PocketPdfTheme(darkTheme = false) {
        PrivacyDisclosureDialog(
          consentState = ConsentUiState(
            status = ConsentStatusSummary.OBTAINED,
            canRequestAds = true,
            isPrivacyOptionsRequired = false,
          ),
          onOpenPrivacyOptions = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Privacy Policy & User Data").assertIsDisplayed()
    composeTestRule.onNodeWithText("Document Processing & Optional Cloud AI", substring = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Firebase AI Logic", substring = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Firebase Cloud Messaging", substring = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("in_app_privacy_notice_toggle").performScrollTo().performClick()
    composeTestRule.onNodeWithText("Firebase App Check (reCAPTCHA Enterprise)", substring = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("POST_NOTIFICATIONS", substring = true).performScrollTo().assertIsDisplayed()
  }

  // =========================================================================
  // M-1: No plaintext PDF passwords in image_projects/index.json
  // =========================================================================

  @Test
  fun `m1 ImageToPdfProjectStore never persists plaintext PDF passwords and strips legacy ones`() = runBlocking {
    val store = ImageToPdfProjectStore(context)
    val extDir = java.nio.file.Files.createTempDirectory("m1_ext_img_").toFile()
    try {
      val imgFile = File(extDir, "page1.png").apply {
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        FileOutputStream(this).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
      }
      val secret = "SuperSecretPdfPassword#2026"
      val record = store.saveOrUpdateProject(
        projectId = "m1_secure_proj",
        managedPdfId = 404L,
        pdfFilePath = File(context.filesDir, "pdfs/locked_out.pdf").absolutePath,
        items = listOf(EditablePdfImage("i1", Uri.fromFile(imgFile), "page1.png")),
        settings = ImageToPdfSettings(
          fileName = "LockedProject",
          passwordEnabled = true,
          password = secret,
          whiteMargins = true,
          compression = CompressionQuality.MEDIUM,
          pageSize = PdfPageSizeOption.A4,
          orientation = PdfOrientationOption.AUTO,
          scaleMode = ImageScaleMode.FIT,
        ),
      )

      val indexJsonFile = File(context.filesDir, "image_projects/index.json")
      val rawDiskJson = indexJsonFile.readText()
      assertFalse("index.json must NEVER contain plaintext PDF password", rawDiskJson.contains(secret))
      assertEquals("", record.settings.password)
      assertTrue(record.settings.passwordEnabled)

      val reloaded = store.findProjectById("m1_secure_proj")
      assertNotNull(reloaded)
      val reloadedSettings = store.toSettings(reloaded!!)
      assertTrue(reloadedSettings.passwordEnabled)
      assertEquals("", reloadedSettings.password)

      // Legacy migration check: inject a legacy plaintext password and verify read scrubs it from disk
      val legacySecret = "OldLegacyPlaintextPwd"
      val dirtyJson = rawDiskJson.replace(""""password":""""", """"password":"$legacySecret"""")
      indexJsonFile.writeText(dirtyJson)
      assertTrue(indexJsonFile.readText().contains(legacySecret))

      val migrated = store.findProjectById("m1_secure_proj")
      assertNotNull(migrated)
      assertEquals("", migrated!!.settings.password)
      assertFalse(
        "Reading index.json must scrub legacy plaintext passwords on disk",
        indexJsonFile.readText().contains(legacySecret),
      )
    } finally {
      extDir.deleteRecursively()
    }
  }

  // =========================================================================
  // M-3: Office ZIP limits & XML XXE hardening
  // =========================================================================

  @Test
  fun `m3 Office engines reject path traversal entry bombs oversize entries and XXE doctype`() {
    val extDir = java.nio.file.Files.createTempDirectory("m3_office_sec_").toFile()
    try {
      // 1. Path traversal zip entry name
      val slipDocx = File(extDir, "slip.docx")
      ZipOutputStream(FileOutputStream(slipDocx)).use { zos ->
        zos.putNextEntry(ZipEntry("../../etc/passwd"))
        zos.write("x".toByteArray())
        zos.closeEntry()
      }
      var slipRejected = false
      try {
        WordOdfDocumentEngine.parseWordOrOdt(slipDocx, DocumentFormat.DOCX)
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        slipRejected = true
      }
      assertTrue("WordOdfDocumentEngine must reject zip-slip traversal entries", slipRejected)

      var detectorSlipRejected = false
      try {
        DocumentTypeDetector.detectUri(context, Uri.fromFile(slipDocx))
      } catch (_: Throwable) {
        detectorSlipRejected = true
      }
      assertFalse(
        "DocumentTypeDetector must not mark zip-slip archive verified",
        DocumentTypeDetector.detectUri(context, Uri.fromFile(slipDocx)).isVerifiedContent && !detectorSlipRejected,
      )

      // 2. Entry count > MAX_ZIP_ENTRIES
      val manyEntriesPptx = File(extDir, "many_entries.pptx")
      ZipOutputStream(FileOutputStream(manyEntriesPptx)).use { zos ->
        for (i in 0..(OfficeArchiveSecurity.MAX_ZIP_ENTRIES + 5)) {
          zos.putNextEntry(ZipEntry("junk/$i.txt"))
          zos.closeEntry()
        }
      }
      var entryFloodRejected = false
      try {
        PresentationDocumentEngine.parsePresentation(manyEntriesPptx, DocumentFormat.PPTX)
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        entryFloodRejected = true
      }
      assertTrue("PresentationDocumentEngine must reject excessive ZIP entry count", entryFloodRejected)

      // 3. Oversized entry decompression (> MAX_ENTRY_BYTES)
      val bombStream = ByteArrayOutputStream().use { bos ->
        ZipOutputStream(bos).use { zos ->
          zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
          val chunk = ByteArray(1024 * 1024) { 'A'.code.toByte() }
          repeat(18) { zos.write(chunk) } // 18 MiB > 16 MiB cap
          zos.closeEntry()
        }
        bos.toByteArray()
      }
      val bombXlsx = File(extDir, "bomb.xlsx").apply { writeBytes(bombStream) }
      var bombRejected = false
      try {
        com.example.document.SpreadsheetDocumentEngine.parseSpreadsheet(bombXlsx, DocumentFormat.XLSX)
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        bombRejected = true
      }
      assertTrue("SpreadsheetDocumentEngine must reject oversized ZIP entries", bombRejected)

      // 4. XXE / DOCTYPE inside PPTX slide XML during savePresentation DOM patching
      val xxePptx = File(extDir, "xxe.pptx")
      val maliciousSlideXml =
        """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>&xxe;</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld>
</p:sld>"""
      ZipOutputStream(FileOutputStream(xxePptx)).use { zos ->
        zos.putNextEntry(ZipEntry("ppt/slides/slide1.xml"))
        zos.write(maliciousSlideXml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      val deck = ParsedPresentation(
        format = DocumentFormat.PPTX,
        title = "XXE Deck",
        slides = listOf(
          SlideData(
            slideNumber = 1,
            title = "Edited",
            textElements = listOf(SlideTextElement("s1_0", 0, 0, "Updated")),
          )
        ),
        isReadOnly = false,
      )
      val saveRes = PresentationDocumentEngine.savePresentation(
        deck = deck,
        sourceFile = xxePptx,
        destinationFile = File(extDir, "xxe_out.pptx"),
      )
      assertTrue("PresentationDocumentEngine must reject DOCTYPE/XXE payloads cleanly", saveRes is DocumentSaveResult.Error)
    } finally {
      extDir.deleteRecursively()
    }
  }

  // =========================================================================
  // M-4: Reject forged external notification extras while preserving auth/FCM
  // =========================================================================

  @Test
  fun `m4 NotificationIntentContract rejects forged external extras and accepts authenticated and FCM intents`() {
    val forgedIntent = Intent().apply {
      action = NotificationIntentContract.ACTION_OPEN_NOTIFICATION_TARGET
      putExtra(NotificationIntentContract.EXTRA_NOTIFICATION_DB_ID, 999L)
      putExtra(NotificationIntentContract.EXTRA_NOTIFICATION_TARGET, NotificationDestinationType.REWARD_CENTER.id)
      putExtra(NotificationIntentContract.EXTRA_NOTIFICATION_PDF_ID, 42L)
    }
    assertNull(
      "Forged intent without internal secret token must be rejected",
      NotificationIntentContract.parseIntent(forgedIntent, context),
    )

    val wrongTokenIntent = Intent(forgedIntent).apply {
      putExtra(
        NotificationIntentContract.EXTRA_NOTIFICATION_AUTH_TOKEN,
        Base64.encodeToString(ByteArray(32) { 7 }, Base64.NO_WRAP),
      )
    }
    assertNull(
      "Forged intent with wrong auth token must be rejected",
      NotificationIntentContract.parseIntent(wrongTokenIntent, context),
    )

    val legitIntent = NotificationIntentContract.populateIntent(
      intent = Intent(),
      notificationId = 88L,
      destinationType = NotificationDestinationType.PDF_VIEWER,
      pdfId = 17L,
      actionKind = "tap",
      context = context,
    )
    val parsedLegit = NotificationIntentContract.parseIntent(legitIntent, context)
    assertNotNull(parsedLegit)
    assertEquals(88L, parsedLegit!!.notificationId)
    assertEquals(NotificationDestinationType.PDF_VIEWER, parsedLegit.destinationType)
    assertEquals(17L, parsedLegit.pdfId)

    // Background FCM tap continues to work without internal extras, mapping destination safely
    val fcmIntent = Intent().apply {
      putExtra("google.message_id", "0:123456%abc")
      putExtra("from", "/topics/pocket_pdf_updates")
      putExtra("destination", "photo_ocr")
    }
    val parsedFcm = NotificationIntentContract.parseIntent(fcmIntent, context)
    assertNotNull(parsedFcm)
    assertEquals(NotificationDestinationType.PHOTO_OCR, parsedFcm!!.destinationType)
    assertEquals(-1L, parsedFcm.notificationId)
    assertNull(parsedFcm.pdfId)

    // Mixed forged internal extra + FCM marker without valid auth token must also fail
    val smuggledFcm = Intent(fcmIntent).apply {
      putExtra(NotificationIntentContract.EXTRA_NOTIFICATION_PDF_ID, 777L)
    }
    assertNull(
      "Mixed FCM + forged internal extra without token must be rejected",
      NotificationIntentContract.parseIntent(smuggledFcm, context),
    )
  }

  // =========================================================================
  // M-5: FileProvider least-privilege path scoping
  // =========================================================================

  @Test
  fun `m5 file_paths xml removes root exposures and FileProvider blocks private files`() {
    val paths = mutableListOf<Triple<String, String, String>>()
    val parser = context.resources.getXml(R.xml.file_paths)
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name != "paths") {
        paths.add(
          Triple(
            parser.name,
            parser.getAttributeValue(null, "name").orEmpty(),
            parser.getAttributeValue(null, "path").orEmpty(),
          )
        )
      }
      event = parser.next()
    }

    assertFalse(
      "file_paths.xml must NOT expose '.' root path",
      paths.any { (_, _, p) -> p == "." || p == "./" || p == "/" || p.isBlank() },
    )
    assertFalse(
      "file_paths.xml must NOT contain broad files_root or cache_root entries",
      paths.any { (_, name, _) -> name == "files_root" || name == "cache_root" },
    )

    val authority = "${context.packageName}.fileprovider"
    val allowedFiles = listOf(
      File(context.filesDir, "pdfs/sample.pdf"),
      File(context.filesDir, "documents/notes.docx"),
      File(context.filesDir, "exports/out.pptx"),
      File(context.filesDir, "ocr_projects/p1/img.png"),
      File(context.cacheDir, "scans/scan1.jpg"),
      File(context.cacheDir, "studio_scans/studio1.jpg"),
      File(context.cacheDir, "shared/default_check.pdf"),
      File(context.cacheDir, "signed_exports/signed.pdf"),
    )
    allowedFiles.forEach { file ->
      file.parentFile?.mkdirs()
      file.writeText("ok")
      val uri = FileProvider.getUriForFile(context, authority, file)
      assertEquals("content", uri.scheme)
    }

    val disallowedFiles = listOf(
      File(context.filesDir, "image_projects/index.json"),
      File(context.filesDir, "root_secret.txt"),
      File(context.cacheDir, "root_cache_secret.pdf"),
      File(context.filesDir.parentFile, "shared_prefs/pocket_pdf_prefs.xml"),
    )
    disallowedFiles.forEach { blocked ->
      blocked.parentFile?.mkdirs()
      blocked.writeText("secret")
      try {
        FileProvider.getUriForFile(context, authority, blocked)
        fail("FileProvider MUST NOT expose un-scoped private file: ${blocked.absolutePath}")
      } catch (_: IllegalArgumentException) {
        // Expected least-privilege rejection
      }
    }
  }

  // =========================================================================
  // Low-Severity Defense-in-Depth Regressions
  // =========================================================================

  @Test
  fun `low1 ImageToPdfProcessor and ImageToPdfProjectStore enforce canonical URI boundaries and separator-aware prefix check`() =
    runBlocking {
      val extDir = java.nio.file.Files.createTempDirectory("low1_ext_").toFile()
      val studioDir = File(context.cacheDir, "studio_scans").apply { mkdirs() }
      val privateImg = File(context.filesDir, "private_root_img.png")
      val cacheRootImg = File(context.cacheDir, "cache_root_img.png")
      val siblingDir = File(context.filesDir, "image_projects/prefix_proj_evil").apply { mkdirs() }
      val siblingImg = File(siblingDir, "sibling.png")
      val studioImg = File(studioDir, "studio_ok.png")
      val extImg = File(extDir, "ext_ok.png")

      fun writeTinyPng(f: File) {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
      }

      try {
        listOf(privateImg, cacheRootImg, siblingImg, studioImg, extImg).forEach(::writeTinyPng)

        // 1. ImageToPdfProcessor blocks arbitrary private filesDir / cacheDir root URIs
        for (blockedFile in listOf(privateImg, cacheRootImg)) {
          val blockedUri = Uri.fromFile(blockedFile)
          try {
            ImageToPdfProcessor.decodeSampledBitmap(context, blockedUri, 128)
            fail("decodeSampledBitmap MUST reject private internal URI: $blockedUri")
          } catch (_: SecurityException) {
            // Expected
          }
          try {
            ImageToPdfProcessor.renderEditedBitmap(
              context,
              EditablePdfImage("b1", blockedUri, blockedFile.name),
              128,
            )
            fail("renderEditedBitmap MUST reject private internal URI: $blockedUri")
          } catch (_: SecurityException) {
            // Expected
          }
        }

        // 2. Legitimate studio_scans and external images still decode and render cleanly
        val studioBmp = ImageToPdfProcessor.decodeSampledBitmap(context, Uri.fromFile(studioImg), 128)
        assertNotNull("studio_scans image must remain allowed", studioBmp)
        studioBmp?.recycle()

        val extBmp =
          ImageToPdfProcessor.renderEditedBitmap(
            context,
            EditablePdfImage("e1", Uri.fromFile(extImg), "ext_ok.png"),
            128,
          )
        assertNotNull("External image must remain allowed", extBmp)
        extBmp?.recycle()

        // 3. ImageToPdfProjectStore blocks private root URIs before opening/copying
        val store = ImageToPdfProjectStore(context)
        val settings = ImageToPdfSettings(fileName = "Low1Check")
        try {
          store.saveOrUpdateProject(
            projectId = "prefix_proj",
            managedPdfId = 701L,
            pdfFilePath = File(context.filesDir, "pdfs/low1.pdf").absolutePath,
            items = listOf(EditablePdfImage("p_bad", Uri.fromFile(privateImg), "private_root_img.png")),
            settings = settings,
          )
          fail("ImageToPdfProjectStore MUST reject private filesDir root URI")
        } catch (_: SecurityException) {
          // Expected
        }

        // 4. File.separator-aware prefix check: sibling dir 'prefix_proj_evil' must NOT be treated as within 'prefix_proj'
        val targetProjectDir = File(context.filesDir, "image_projects/prefix_proj")
        val siblingRecord =
          store.saveOrUpdateProject(
            projectId = "prefix_proj",
            managedPdfId = 702L,
            pdfFilePath = File(context.filesDir, "pdfs/low1_prefix.pdf").absolutePath,
            items = listOf(EditablePdfImage("p_sib", Uri.fromFile(siblingImg), "sibling.png")),
            settings = settings,
          )
        assertEquals(1, siblingRecord.items.size)
        val storedFile = File(siblingRecord.items.first().localImagePath)
        assertTrue(
          "Copied file must live strictly inside targetProjectDir ($targetProjectDir), not sibling dir: $storedFile",
          UriBoundaryValidator.isWithinDirectory(storedFile, targetProjectDir),
        )
        assertFalse(
          "Sibling prefix path must NOT be reused in-place",
          storedFile.canonicalPath == siblingImg.canonicalPath,
        )
      } finally {
        extDir.deleteRecursively()
        privateImg.delete()
        cacheRootImg.delete()
        siblingDir.deleteRecursively()
        studioImg.delete()
        File(context.filesDir, "image_projects/prefix_proj").deleteRecursively()
      }
    }

  @Test
  fun `low2 OfficeConverter convertPptxToPdf enforces MAX_RAW_ARCHIVE_BYTES limit`() {
    val extDir = java.nio.file.Files.createTempDirectory("low2_pptx_").toFile()
    try {
      val oversizedPptx = File(extDir, "oversized.pptx")
      val outPdf = File(extDir, "oversized_out.pdf")
      FileOutputStream(oversizedPptx).use { out ->
        val chunk = ByteArray(1024 * 1024)
        val mibCount = (OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES / (1024 * 1024)) + 1
        repeat(mibCount) { out.write(chunk) }
      }
      assertTrue(oversizedPptx.length() > OfficeArchiveSecurity.MAX_RAW_ARCHIVE_BYTES.toLong())

      try {
        OfficeConverter.convertPptxToPdf(context, Uri.fromFile(oversizedPptx), outPdf)
        fail("convertPptxToPdf MUST reject files larger than MAX_RAW_ARCHIVE_BYTES")
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        // Expected archive limit enforcement
      }
      assertFalse(outPdf.exists())
    } finally {
      extDir.deleteRecursively()
    }
  }

  @Test
  fun `office pull parsers reject DOCTYPE and ENTITY declarations including padded payloads`() {
    val extDir = java.nio.file.Files.createTempDirectory("xxe_pull_").toFile()
    try {
      val padding = "<!-- " + "A".repeat(70_000) + " -->"
      val evilDocxXml =
        """<?xml version="1.0" encoding="UTF-8"?>
$padding
<!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body><w:p><w:r><w:t>&xxe;</w:t></w:r></w:p></w:body>
</w:document>"""
      val evilDocx = File(extDir, "evil_padded.docx")
      ZipOutputStream(FileOutputStream(evilDocx)).use { zos ->
        zos.putNextEntry(ZipEntry("word/document.xml"))
        zos.write(evilDocxXml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      var docxWordRejected = false
      try {
        WordOdfDocumentEngine.parseWordOrOdt(evilDocx, DocumentFormat.DOCX)
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        docxWordRejected = true
      }
      assertTrue("WordOdfDocumentEngine must reject padded DOCTYPE/XXE payloads", docxWordRejected)

      var docxConvertRejected = false
      try {
        OfficeConverter.convertDocxToPdf(context, Uri.fromFile(evilDocx), File(extDir, "evil_out.pdf"))
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        docxConvertRejected = true
      }
      assertTrue("OfficeConverter must reject DOCTYPE/XXE payloads", docxConvertRejected)

      val evilXlsx = File(extDir, "evil.xlsx")
      val evilSharedStrings =
        """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE sst [ <!ENTITY e "secret"> ]>
<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>&e;</t></si></sst>"""
      ZipOutputStream(FileOutputStream(evilXlsx)).use { zos ->
        zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
        zos.write(evilSharedStrings.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
        zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
        zos.write("""<worksheet><sheetData/></worksheet>""".toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      var xlsxRejected = false
      try {
        SpreadsheetDocumentEngine.parseSpreadsheet(evilXlsx, DocumentFormat.XLSX)
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        xlsxRejected = true
      }
      assertTrue("SpreadsheetDocumentEngine must reject DOCTYPE/ENTITY payloads", xlsxRejected)

      val evilPptx = File(extDir, "evil_pull.pptx")
      val evilSlide =
        """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE sld [ <!ENTITY p "payload"> ]>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>&p;</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld>
</p:sld>"""
      ZipOutputStream(FileOutputStream(evilPptx)).use { zos ->
        zos.putNextEntry(ZipEntry("ppt/slides/slide1.xml"))
        zos.write(evilSlide.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      var pptxRejected = false
      try {
        PresentationDocumentEngine.parsePresentation(evilPptx, DocumentFormat.PPTX)
      } catch (_: OfficeArchiveSecurity.UnsafeArchiveException) {
        pptxRejected = true
      }
      assertTrue("PresentationDocumentEngine must reject DOCTYPE/ENTITY payloads", pptxRejected)
    } finally {
      extDir.deleteRecursively()
    }
  }

  @Test
  fun `external stream imports stop reading at safety limit without unbounded allocation`() = runBlocking {
    fun boundedProbeStream(maxAllowedBytesToRead: Long): java.io.InputStream =
      object : java.io.InputStream() {
        var bytesRead = 0L

        override fun read(): Int {
          val buf = ByteArray(1)
          val n = read(buf, 0, 1)
          return if (n < 0) -1 else buf[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
          bytesRead += len
          if (bytesRead > maxAllowedBytesToRead + 32_768L) {
            throw AssertionError("Importer read $bytesRead bytes without enforcing stream cap ($maxAllowedBytesToRead)")
          }
          java.util.Arrays.fill(b, off, off + len, 'x'.code.toByte())
          return len
        }
      }

    // 1. FontLibraryManager (20 MB cap)
    val hugeFontUri = Uri.parse("content://com.external.fonts/huge_font.ttf")
    Shadows.shadowOf(context.contentResolver).registerInputStream(
      hugeFontUri,
      boundedProbeStream(20L * 1024L * 1024L),
    )
    val fontRes = FontLibraryManager.importCustomFontFromUri(context, hugeFontUri)
    assertTrue("Oversized font URI must fail safely", fontRes is FontLibraryManager.FontImportResult.Error)

    // 2. BookDraftRepository theme JSON (32 KB cap) and font (18 MB cap)
    val bookRepo = BookDraftRepository(context)
    val hugeBookThemeUri = Uri.parse("content://com.external.themes/huge_book_theme.json")
    Shadows.shadowOf(context.contentResolver).registerInputStream(
      hugeBookThemeUri,
      boundedProbeStream(32_768L),
    )
    val bookThemeRes = bookRepo.importThemeFromUri(hugeBookThemeUri)
    assertTrue("Oversized book theme URI must return Invalid", bookThemeRes is ThemeImportOutcome.Invalid)

    val hugeBookFontUri = Uri.parse("content://com.external.fonts/huge_book_font.ttf")
    Shadows.shadowOf(context.contentResolver).registerInputStream(
      hugeBookFontUri,
      boundedProbeStream(18L * 1024L * 1024L),
    )
    val bookFontRes = bookRepo.importFontFromUri(hugeBookFontUri)
    assertTrue("Oversized book font URI must return Invalid", bookFontRes is FontImportOutcome.Invalid)

    // 3. PocketPdfViewModel app theme JSON (64 KB cap)
    val hugeAppThemeUri = Uri.parse("content://com.external.themes/huge_app_theme.json")
    Shadows.shadowOf(context.contentResolver).registerInputStream(
      hugeAppThemeUri,
      boundedProbeStream(64L * 1024L),
    )
    val db = Room.inMemoryDatabaseBuilder(context, com.example.data.PocketPdfDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val pdfEngine = PdfEngine(context)
      val vm = PocketPdfViewModel(
        appContext = context,
        pdfRepository = PdfRepository(db.managedPdfDao(), pdfEngine),
        pdfEngine = pdfEngine,
        rewardRepository = com.example.data.RewardRepository(db.rewardDao()),
        consentManager = com.example.ads.ConsentManager(context),
        rewardedAdManager = com.example.ads.RewardedAdManager.getInstance(context) { false },
      )
      vm.importCustomThemeFromUri(hugeAppThemeUri)
      val deadline = System.currentTimeMillis() + 3_000L
      while (vm.themeImportError.value == null && System.currentTimeMillis() < deadline) {
        Thread.sleep(25)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
      }
      assertEquals("Theme file exceeds the 64 KB safety limit.", vm.themeImportError.value)
    } finally {
      db.close()
    }
  }

  @Test
  fun `BookDraftRepository duplicateProject uses separator-aware path remapping`() = runBlocking {
    val repo = BookDraftRepository(context)
    val projA = repo.createNewProject(mode = BookCreationMode.WRITE, title = "Alpha")
    val siblingDir = File(context.filesDir, "book_maker/projects/${projA.id}_sibling/assets").apply { mkdirs() }
    val ownAsset = File(context.filesDir, "book_maker/projects/${projA.id}/assets/own.jpg").apply {
      parentFile?.mkdirs()
      writeText("own")
    }
    val siblingAsset = File(siblingDir, "sib.jpg").apply { writeText("sib") }
    try {
      val updatedA = projA.copy(
        coverConfig = projA.coverConfig.copy(
          coverImagePath = ownAsset.absolutePath,
          coverBackgroundImagePath = siblingAsset.absolutePath,
        ),
      )
      repo.saveProject(updatedA)
      val duplicated = repo.duplicateProject(projA.id)
      assertNotNull(duplicated)
      assertTrue(
        "Own asset must remap into duplicated project directory",
        duplicated!!.coverConfig.coverImagePath!!.contains("/projects/${duplicated.id}/assets/own.jpg"),
      )
      assertEquals(
        "Sibling prefix directory must NOT be falsely rewritten",
        siblingAsset.absolutePath,
        duplicated.coverConfig.coverBackgroundImagePath,
      )
      repo.deleteProject(duplicated.id)
    } finally {
      repo.deleteProject(projA.id)
      File(context.filesDir, "book_maker/projects/${projA.id}_sibling").deleteRecursively()
    }
  }

  // =========================================================================
  // Release Hardening: AES-256 PDF Encryption, Password Policy & HTTPS Config
  // =========================================================================

  @Test
  fun `pdf encryption uses AES-256 enforces lock password policy and preserves legacy unlock compatibility`() =
    runBlocking {
      val pdfEngine = PdfEngine(context)
      val extDir = java.nio.file.Files.createTempDirectory("aes256_ext_img_").toFile()
      val sourcePdf = File(context.cacheDir, "aes256_source.pdf")
      val imgFile = File(extDir, "aes256_page.png")
      val legacyPdf = File(context.cacheDir, "legacy_short_locked.pdf")
      var lockedPdf: File? = null
      var unlockedPdf: File? = null
      var imgLockedPdf: File? = null

      try {
        PDDocument().use { doc ->
          doc.addPage(PDPage())
          doc.save(sourcePdf)
        }
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        FileOutputStream(imgFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        // 1. Weak passwords rejected for new locks
        for (weak in listOf("", "123", "1234567", "aaaaaaaa", "abcdefgh", " Secure123", "Secure123 ")) {
          assertFalse("Expected weak password to be rejected", PdfPasswordPolicy.isValidNewLockPassword(weak))
          var rejected = false
          try {
            pdfEngine.lockPdfWithPassword(sourcePdf, weak)
          } catch (_: IllegalArgumentException) {
            rejected = true
          }
          assertTrue("lockPdfWithPassword must reject weak password", rejected)
        }

        // 2. Strong password locks with AES-256 (V=5, 256-bit key)
        val strongPwd = "PocketPdf#2026"
        assertTrue(PdfPasswordPolicy.isValidNewLockPassword(strongPwd))
        lockedPdf = pdfEngine.lockPdfWithPassword(sourcePdf, strongPwd)
        assertTrue(lockedPdf!!.exists())

        PDDocument.load(lockedPdf, strongPwd).use { doc ->
          assertTrue(doc.isEncrypted)
          assertEquals(256, doc.encryption.length)
          assertEquals(5, doc.encryption.version)
        }

        var wrongPwdRejected = false
        try {
          PDDocument.load(lockedPdf, "WrongPassword#99").close()
        } catch (_: InvalidPasswordException) {
          wrongPwdRejected = true
        }
        assertTrue("Wrong password must fail to decrypt AES-256 PDF", wrongPwdRejected)

        unlockedPdf = pdfEngine.unlockPdfWithPassword(lockedPdf, strongPwd)
        PDDocument.load(unlockedPdf).use { doc ->
          assertFalse(doc.isEncrypted)
          assertEquals(1, doc.numberOfPages)
        }

        // 3. Image-to-PDF password protection also uses AES-256
        imgLockedPdf =
          pdfEngine.createAdvancedImagesToPdf(
            items = listOf(EditablePdfImage("img1", Uri.fromFile(imgFile), "aes256_page.png")),
            settings =
              ImageToPdfSettings(
                fileName = "Aes256ImagesOut",
                passwordEnabled = true,
                password = strongPwd,
              ),
          )
        PDDocument.load(imgLockedPdf, strongPwd).use { doc ->
          assertTrue(doc.isEncrypted)
          assertEquals(256, doc.encryption.length)
          assertEquals(5, doc.encryption.version)
        }

        // 4. Legacy 4-character 128-bit PDF created previously remains unlockable cleanly
        PDDocument().use { doc ->
          doc.addPage(PDPage())
          val ap = AccessPermission()
          val legacyPolicy = StandardProtectionPolicy("1234", "1234", ap)
          legacyPolicy.encryptionKeyLength = 128
          doc.protect(legacyPolicy)
          doc.save(legacyPdf)
        }
        val legacyUnlocked = pdfEngine.unlockPdfWithPassword(legacyPdf, "1234")
        try {
          PDDocument.load(legacyUnlocked).use { doc ->
            assertFalse(doc.isEncrypted)
            assertEquals(1, doc.numberOfPages)
          }
        } finally {
          legacyUnlocked.delete()
        }
      } finally {
        extDir.deleteRecursively()
        sourcePdf.delete()
        legacyPdf.delete()
        lockedPdf?.delete()
        unlockedPdf?.delete()
        imgLockedPdf?.delete()
      }
    }

  @Test
  fun `application disables cleartext network traffic in manifest and network security config`() {
    val appInfo = context.packageManager.getApplicationInfo(context.packageName, 0)
    assertFalse(
      "Manifest usesCleartextTraffic must be disabled",
      (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC) != 0,
    )

    val parser = context.resources.getXml(R.xml.network_security_config)
    var foundBaseConfig = false
    var cleartextPermittedAttr: String? = null
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "base-config") {
        foundBaseConfig = true
        cleartextPermittedAttr = parser.getAttributeValue(null, "cleartextTrafficPermitted")
      }
      event = parser.next()
    }
    assertTrue("network_security_config.xml must declare <base-config>", foundBaseConfig)
    assertEquals("false", cleartextPermittedAttr)
  }
}
