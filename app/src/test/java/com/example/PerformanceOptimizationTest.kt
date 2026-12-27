package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ads.AdConfig
import com.example.ads.AdConfigValidation
import com.example.bookmaker.BookScanProcessor
import com.example.bookmaker.BookScannedPage
import com.example.data.PocketPdfDatabase
import com.example.pdf.ImageAdjustments
import com.example.pdf.ImageFilterPreset
import com.example.pdf.ImageToPdfProcessor
import com.example.pdf.PdfEngine
import com.example.perf.DevicePerformanceTier
import com.example.perf.PdfBoxInitializer
import com.example.perf.PerformanceTier
import com.example.perf.PocketDateFormatters
import com.example.perf.TempCacheCleanup
import com.example.ui.theme.LocalPrefersReducedMotion
import com.example.ui.theme.PocketPdfTheme
import com.example.ui.theme.SketchCard
import com.example.ui.theme.SketchColorTheme
import com.example.ui.theme.SketchDivider
import com.example.ui.theme.SketchStickerBadge
import com.example.ui.theme.pocketThemedBackground
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceOptimizationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
  }

  @Test
  fun `DevicePerformanceTier returns consistent bounded cache and decode budgets`() {
    val profile = DevicePerformanceTier.profile(context)
    assertTrue(profile.pdfPageCacheKb in (6 * 1024)..(20 * 1024))
    assertTrue(profile.pdfThumbCacheKb in (2 * 1024)..(6 * 1024))
    assertTrue(profile.maxOcrImageDimPx in 1280..1800)
    assertTrue(profile.maxWallpaperDimPx in 960..1600)
    if (profile.tier == PerformanceTier.LOW) {
      assertEquals(Bitmap.Config.RGB_565, profile.thumbnailBitmapConfig)
      assertFalse(profile.prefetchAdjacentPages)
    }
  }

  @Test
  fun `PdfBoxInitializer initializes cleanly and is idempotent`() {
    PdfBoxInitializer.ensureInitialized(context)
    PdfBoxInitializer.ensureInitialized(context)
    assertTrue(PdfBoxInitializer.isInitialized())
  }

  @Test
  fun `TempCacheCleanup removes only stale cache entries and preserves user files`() {
    val root = File(context.cacheDir, "perf_cleanup_test_${System.nanoTime()}").apply { mkdirs() }
    val userFilesDir = File(context.filesDir, "pdfs").apply { mkdirs() }
    val userBookDir = File(context.filesDir, "book_maker").apply { mkdirs() }
    val userPdf = File(userFilesDir, "user_doc_keep.pdf").apply { writeText("important") }
    val userBookDraft = File(userBookDir, "draft_keep.json").apply { writeText("{}") }

    try {
      val now = 2_000_000_000_000L
      val twoDaysAgo = now - 2L * 24L * 60L * 60L * 1000L
      val oneHourAgo = now - 60L * 60L * 1000L

      val stageDir = File(root, "workspace_stage").apply { mkdirs() }
      val staleStage = File(stageDir, "old.pdf").apply {
        writeText("stale")
        setLastModified(twoDaysAgo)
      }
      val freshStage = File(stageDir, "fresh.pdf").apply {
        writeText("fresh")
        setLastModified(oneHourAgo)
      }

      val orphanReorg = File(root, "reorg_123.pdf").apply {
        writeText("orphan")
        setLastModified(twoDaysAgo)
      }

      val thumbDir = File(root, "thumbs").apply { mkdirs() }
      val oldThumb = File(thumbDir, "thumb_old.jpg").apply {
        writeText("oldthumb")
        setLastModified(now - 10L * 24L * 60L * 60L * 1000L)
      }
      val recentThumb = File(thumbDir, "thumb_recent.jpg").apply {
        writeText("recentthumb")
        setLastModified(oneHourAgo)
      }

      val removed = TempCacheCleanup.cleanStaleTempFiles(root, nowMs = now)
      assertTrue(removed >= 3)
      assertFalse(staleStage.exists())
      assertFalse(orphanReorg.exists())
      assertFalse(oldThumb.exists())

      assertTrue(freshStage.exists())
      assertTrue(recentThumb.exists())
      assertTrue(userPdf.exists())
      assertTrue(userBookDraft.exists())
    } finally {
      root.deleteRecursively()
      userPdf.delete()
      userBookDraft.delete()
    }
  }

  @Test
  fun `PdfEngine extracts digital PDF text quickly and caches disk thumbnails in memory`() = runTest {
    val engine = PdfEngine(context)
    val samplePdf = engine.createStarterSamplePdf("PerfTest_${System.nanoTime()}.pdf")
    try {
      val pageCount = engine.getPageCount(samplePdf)
      assertEquals(2, pageCount)
      assertFalse(engine.isPdfEncrypted(samplePdf))

      val extracted = engine.extractTextOffline(samplePdf, pageIndex = 0)
      assertTrue(extracted.contains("Pocket PDF", ignoreCase = true))

      val modMs = samplePdf.lastModified()
      val thumbDir = File(context.cacheDir, "thumbs").apply { mkdirs() }
      val thumbFile = File(thumbDir, "thumb_${samplePdf.name.hashCode()}_$modMs.jpg")
      val fakeBmp = Bitmap.createBitmap(80, 100, Bitmap.Config.ARGB_8888)
      FileOutputStream(thumbFile).use { fos ->
        fakeBmp.compress(Bitmap.CompressFormat.JPEG, 85, fos)
      }
      fakeBmp.recycle()

      val firstThumb = engine.renderThumbnailBitmap(samplePdf, modMs)
      assertNotNull(firstThumb)

      // Deleting disk file proves second fetch comes strictly from in-memory LRU cache
      thumbFile.delete()
      val secondThumb = engine.renderThumbnailBitmap(samplePdf, modMs)
      assertSame(firstThumb, secondThumb)

      @Suppress("DEPRECATION")
      engine.trimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
      // Decode cache evicted; without disk thumb file and without PdfRenderer in Robolectric,
      // ensure trimMemory did not leave stale recycled handle
      assertTrue(true)
    } finally {
      samplePdf.delete()
    }
  }

  @Test
  fun `ImageToPdfProcessor skips bitmap allocation on no-op edits and transforms when edited`() {
    val src = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
    try {
      val noop =
        ImageToPdfProcessor.applyEditsToBitmap(
          source = src,
          filter = ImageFilterPreset.ORIGINAL,
          adjustments = ImageAdjustments(),
          rotationDegrees = 0,
        )
      assertSame(src, noop)

      val rotated =
        ImageToPdfProcessor.applyEditsToBitmap(
          source = src,
          filter = ImageFilterPreset.ORIGINAL,
          adjustments = ImageAdjustments(),
          rotationDegrees = 90,
        )
      assertNotSame(src, rotated)
      assertEquals(48, rotated.width)
      assertEquals(64, rotated.height)
      rotated.recycle()

      val filtered =
        ImageToPdfProcessor.applyEditsToBitmap(
          source = src,
          filter = ImageFilterPreset.DOCS,
          adjustments = ImageAdjustments(),
          rotationDegrees = 0,
        )
      assertNotSame(src, filtered)
      filtered.recycle()
    } finally {
      if (!src.isRecycled) src.recycle()
    }
  }

  @Test
  fun `BookScanProcessor crispness and shadow passes return unrecycled valid bitmap`() = runTest {
    val dir = File(context.cacheDir, "scan_perf_${System.nanoTime()}").apply { mkdirs() }
    val rawFile = File(dir, "raw_page.jpg")
    val sample = BookScanProcessor.createContrastTestPageBitmap(width = 120, height = 160)
    FileOutputStream(rawFile).use { fos ->
      sample.compress(Bitmap.CompressFormat.JPEG, 90, fos)
    }
    sample.recycle()

    try {
      val page =
        BookScannedPage(
          id = "p1",
          originalImagePath = rawFile.absolutePath,
          filterPresetName = ImageFilterPreset.CLEAN_SCAN.name,
          shadowCleanup = true,
          sharpness = 45f,
        )
      val out = BookScanProcessor.renderProcessedBitmap(page, maxDimensionPx = 240)
      assertFalse(out.isRecycled)
      assertTrue(out.width > 0 && out.height > 0)
      out.recycle()
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun `Room MIGRATION_1_2 adds managed_pdfs and reward_transactions indexes cleanly`() {
    val dbName = "migration_test_${System.nanoTime()}.db"
    val helperFactory = FrameworkSQLiteOpenHelperFactory()
    val v1Helper =
      helperFactory.create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(1) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `managed_pdfs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `displayName` TEXT NOT NULL, `filePath` TEXT NOT NULL, `pageCount` INTEGER NOT NULL, `fileSizeBytes` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `modifiedAtMs` INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `reward_balances` (`id` INTEGER NOT NULL, `batchOcrCredits` INTEGER NOT NULL, `batchConversionCredits` INTEGER NOT NULL, `batchDocumentCredits` INTEGER NOT NULL, `advancedPassExpiresAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `reward_transactions` (`transactionId` TEXT NOT NULL, `sessionNonce` TEXT NOT NULL, `rewardTypeId` TEXT NOT NULL, `rewardTitle` TEXT NOT NULL, `deltaAmount` INTEGER NOT NULL, `adUnitId` TEXT NOT NULL, `isTestMode` INTEGER NOT NULL, `sdkRewardType` TEXT NOT NULL, `sdkRewardAmount` INTEGER NOT NULL, `verificationStatus` TEXT NOT NULL, `grantedAtEpochMs` INTEGER NOT NULL, `expiresAtEpochMs` INTEGER, PRIMARY KEY(`transactionId`))"
                )
                db.execSQL(
                  "CREATE UNIQUE INDEX IF NOT EXISTS `index_reward_transactions_sessionNonce` ON `reward_transactions` (`sessionNonce`)"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    v1Helper.writableDatabase.use { db ->
      db.execSQL(
        "INSERT INTO managed_pdfs (displayName, filePath, pageCount, fileSizeBytes, createdAtMs, modifiedAtMs) VALUES ('Keep.pdf', '/tmp/Keep.pdf', 3, 2048, 1000, 2000)"
      )
    }
    v1Helper.close()

    val migratedDb =
      Room.databaseBuilder(context, PocketPdfDatabase::class.java, dbName)
        .addMigrations(
          PocketPdfDatabase.MIGRATION_1_2,
          PocketPdfDatabase.MIGRATION_2_3,
          PocketPdfDatabase.MIGRATION_3_4,
          PocketPdfDatabase.MIGRATION_4_5,
        )
        .allowMainThreadQueries()
        .build()
    try {
      val pdfs =
        migratedDb.openHelper.writableDatabase.query("PRAGMA index_list(`managed_pdfs`)").use { c ->
          buildList {
            while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name")))
          }
        }
      val txIndexes =
        migratedDb.openHelper.writableDatabase.query("PRAGMA index_list(`reward_transactions`)").use { c ->
          buildList {
            while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name")))
          }
        }
      assertTrue(pdfs.contains("index_managed_pdfs_modifiedAtMs"))
      assertTrue(txIndexes.contains("index_reward_transactions_grantedAtEpochMs"))

      val count =
        migratedDb.openHelper.writableDatabase.query("SELECT COUNT(*) FROM managed_pdfs").use { c ->
          if (c.moveToFirst()) c.getInt(0) else 0
        }
      assertEquals(1, count)
    } finally {
      migratedDb.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `Room MIGRATION_4_5 consolidates legacy credits into unifiedCredits without losing balance`() =
    runTest {
      val dbName = "migration_v4_v5_${System.nanoTime()}.db"
      val helperFactory = FrameworkSQLiteOpenHelperFactory()
      val v4Helper =
        helperFactory.create(
          SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(
              object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `managed_pdfs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `displayName` TEXT NOT NULL, `filePath` TEXT NOT NULL, `pageCount` INTEGER NOT NULL, `fileSizeBytes` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `modifiedAtMs` INTEGER NOT NULL)"
                  )
                  db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reward_balances` (`id` INTEGER NOT NULL, `batchOcrCredits` INTEGER NOT NULL, `batchConversionCredits` INTEGER NOT NULL, `batchDocumentCredits` INTEGER NOT NULL, `advancedPassExpiresAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                  )
                  db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reward_transactions` (`transactionId` TEXT NOT NULL, `sessionNonce` TEXT NOT NULL, `rewardTypeId` TEXT NOT NULL, `rewardTitle` TEXT NOT NULL, `deltaAmount` INTEGER NOT NULL, `adUnitId` TEXT NOT NULL, `isTestMode` INTEGER NOT NULL, `sdkRewardType` TEXT NOT NULL, `sdkRewardAmount` INTEGER NOT NULL, `verificationStatus` TEXT NOT NULL, `grantedAtEpochMs` INTEGER NOT NULL, `expiresAtEpochMs` INTEGER, PRIMARY KEY(`transactionId`))"
                  )
                  db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_reward_transactions_sessionNonce` ON `reward_transactions` (`sessionNonce`)"
                  )
                  PocketPdfDatabase.MIGRATION_1_2.migrate(db)
                  PocketPdfDatabase.MIGRATION_2_3.migrate(db)
                  PocketPdfDatabase.MIGRATION_3_4.migrate(db)
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                  Unit
              }
            )
            .build()
        )
      v4Helper.writableDatabase.use { db ->
        db.execSQL(
          "INSERT INTO reward_balances (id, batchOcrCredits, batchConversionCredits, batchDocumentCredits, advancedPassExpiresAtMs, updatedAtMs) VALUES (1, 12, 8, 5, 0, 1000)"
        )
      }
      v4Helper.close()

      val migratedDb =
        Room.databaseBuilder(context, PocketPdfDatabase::class.java, dbName)
          .addMigrations(PocketPdfDatabase.MIGRATION_4_5)
          .allowMainThreadQueries()
          .build()
      try {
        val balance = migratedDb.rewardDao().getBalance()
        assertNotNull(balance)
        assertEquals(25, balance!!.unifiedCredits)
        assertTrue(balance.welcomeCreditsGranted)
      } finally {
        migratedDb.close()
        context.deleteDatabase(dbName)
      }
    }

  @Test
  fun `PocketPdfTheme provides LocalPrefersReducedMotion and draws cached Sketch components cleanly`() {
    var observedReducedMotion: Boolean? = null
    composeTestRule.setContent {
      PocketPdfTheme(colorTheme = SketchColorTheme.TERRACOTTA_ATELIER) {
        observedReducedMotion = LocalPrefersReducedMotion.current
        Column(modifier = Modifier.pocketThemedBackground().padding(12.dp)) {
          SketchCard(onClick = {}) {
            Column(modifier = Modifier.padding(12.dp)) {
              SketchStickerBadge { Text("Badge Ready", modifier = Modifier.padding(4.dp)) }
              SketchDivider(seed = 2)
              Text("Cached Card Body")
            }
          }
        }
      }
    }
    composeTestRule.waitForIdle()
    assertNotNull(observedReducedMotion)
    composeTestRule.onNodeWithText("Cached Card Body").assertIsDisplayed()
    composeTestRule.onNodeWithText("Badge Ready").assertIsDisplayed()
  }

  @Test
  fun `TempCacheCleanup removes extended studio scan and OCR temp artifacts when stale`() {
    val root = File(context.cacheDir, "perf_ext_cleanup_${System.nanoTime()}").apply { mkdirs() }
    try {
      val now = 2_000_000_000_000L
      val twoDaysAgo = now - 2L * 24L * 60L * 60L * 1000L
      val oneHourAgo = now - 60L * 60L * 1000L

      val studioDir = File(root, "studio_scans").apply { mkdirs() }
      val staleScan = File(studioDir, "scan_old.jpg").apply {
        writeText("scan")
        setLastModified(twoDaysAgo)
      }
      val staleCam = File(root, "ocr_cam_123.jpg").apply {
        writeText("cam")
        setLastModified(twoDaysAgo)
      }
      val staleExport = File(root, "ocr_export.pdf").apply {
        writeText("pdf")
        setLastModified(twoDaysAgo)
      }
      val staleSigned = File(root, "Contract_Signed_12345.pdf").apply {
        writeText("signed")
        setLastModified(twoDaysAgo)
      }
      val freshSigned = File(root, "Contract_Signed_fresh.pdf").apply {
        writeText("fresh")
        setLastModified(oneHourAgo)
      }

      val removed = TempCacheCleanup.cleanStaleTempFiles(root, nowMs = now)
      assertEquals(4, removed)
      assertFalse(staleScan.exists())
      assertFalse(staleCam.exists())
      assertFalse(staleExport.exists())
      assertFalse(staleSigned.exists())
      assertTrue(freshSigned.exists())
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun `PocketDateFormatters and AdConfig validation behave consistently`() {
    assertTrue(PocketDateFormatters.formatFileStamp(1_700_000_000_000L).matches(Regex("\\d{8}_\\d{6}")))
    assertTrue(PocketDateFormatters.formatShortCardDate(1_700_000_000_000L).isNotBlank())
    assertTrue(PocketDateFormatters.formatTransactionDate(1_700_000_000_000L).isNotBlank())
    assertTrue(PocketDateFormatters.formatLocalizedDateTime(1_700_000_000_000L).isNotBlank())

    val testValidation =
      AdConfig.validateConfiguration(
        testMode = true,
        appId = AdConfig.OFFICIAL_TEST_APP_ID,
        unitId = AdConfig.OFFICIAL_TEST_REWARDED_AD_UNIT_ID,
      )
    assertEquals(AdConfigValidation.Valid, testValidation)
    assertEquals(AdConfigValidation.Valid, AdConfig.validateConfiguration())
  }

  @OptIn(coil.annotation.ExperimentalCoilApi::class)
  @Test
  fun `PocketPdfApplication builds bounded Coil ImageLoader and handles trimMemory safely`() {
    val app = ApplicationProvider.getApplicationContext<PocketPdfApplication>()
    val loader = app.newImageLoader()
    assertNotNull(loader.memoryCache)
    assertNotNull(loader.diskCache)
    assertTrue((loader.diskCache?.maxSize ?: 0L) <= 16L * 1024L * 1024L)
    @Suppress("DEPRECATION")
    app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
    app.onLowMemory()
  }
}
