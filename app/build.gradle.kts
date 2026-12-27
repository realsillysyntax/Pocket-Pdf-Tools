import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.kotlin.serialization)
}

// =============================================================================
// AdMob Stage Configuration (Stage 1: Test Mode vs Stage 2: Production Mode)
// =============================================================================
// Official Google AdMob Test IDs (never mistake for production revenue IDs)
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testRewardedAdUnitId = "ca-app-pub-3940256099942544/5224354917"
val testPublisherPrefix = "ca-app-pub-3940256099942544"

val useProductionAds =
  (project.findProperty("POCKET_PDF_USE_PRODUCTION_ADS")?.toString()?.toBooleanStrictOrNull())
    ?: false

val prodAdmobAppId =
  (project.findProperty("ADMOB_PROD_APP_ID")?.toString()?.trim())
    ?.takeIf { it.isNotEmpty() }
    ?: System.getenv("ADMOB_PROD_APP_ID")?.trim()?.takeIf { it.isNotEmpty() }
    ?: ""

val prodRewardedAdUnitId =
  (project.findProperty("ADMOB_PROD_REWARDED_AD_UNIT_ID")?.toString()?.trim())
    ?.takeIf { it.isNotEmpty() }
    ?: System.getenv("ADMOB_PROD_REWARDED_AD_UNIT_ID")?.trim()?.takeIf { it.isNotEmpty() }
    ?: ""

val admobTestDeviceIds =
  (project.findProperty("ADMOB_TEST_DEVICE_IDS")?.toString()?.trim())
    ?.takeIf { it.isNotEmpty() }
    ?: System.getenv("ADMOB_TEST_DEVICE_IDS")?.trim()?.takeIf { it.isNotEmpty() }
    ?: ""

val admobSsvBaseUrl =
  ((project.findProperty("ADMOB_SSV_BASE_URL")?.toString()?.trim())
    ?.takeIf { it.isNotEmpty() }
    ?: System.getenv("ADMOB_SSV_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
    ?: "").trimEnd('/')

if (admobSsvBaseUrl.isNotEmpty()) {
  if (!admobSsvBaseUrl.startsWith("https://") || admobSsvBaseUrl.any { it.isWhitespace() }) {
    throw GradleException("Safety check failed: ADMOB_SSV_BASE_URL must be a valid HTTPS URL.")
  }
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.egdarworks.pocketpdftools"
    minSdk = 24
    targetSdk = 36
    versionCode = 18
    versionName = "18.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  androidResources {
    localeFilters += "en"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      ndk {
        debugSymbolLevel = "FULL"
      }
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")

      buildConfigField("String", "ADMOB_TEST_DEVICE_IDS", "\"\"")
      if (useProductionAds) {
        if (prodAdmobAppId.isBlank() || prodRewardedAdUnitId.isBlank()) {
          throw GradleException(
            "POCKET_PDF_USE_PRODUCTION_ADS=true requires non-blank ADMOB_PROD_APP_ID and ADMOB_PROD_REWARDED_AD_UNIT_ID."
          )
        }
        if (
          prodAdmobAppId.startsWith(testPublisherPrefix) ||
            prodRewardedAdUnitId.startsWith(testPublisherPrefix)
        ) {
          throw GradleException(
            "Safety check failed: Google AdMob Test IDs cannot be used when POCKET_PDF_USE_PRODUCTION_ADS=true."
          )
        }
        manifestPlaceholders["admobAppId"] = prodAdmobAppId
        buildConfigField("boolean", "IS_AD_TEST_MODE", "false")
        buildConfigField("String", "ADMOB_APP_ID", "\"$prodAdmobAppId\"")
        buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$prodRewardedAdUnitId\"")
        buildConfigField("String", "ADMOB_SSV_BASE_URL", "\"$admobSsvBaseUrl\"")
      } else {
        manifestPlaceholders["admobAppId"] = testAdmobAppId
        buildConfigField("boolean", "IS_AD_TEST_MODE", "true")
        buildConfigField("String", "ADMOB_APP_ID", "\"$testAdmobAppId\"")
        buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$testRewardedAdUnitId\"")
        buildConfigField("String", "ADMOB_SSV_BASE_URL", "\"\"")
      }
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")

      // Safety isolation: development/debug builds ALWAYS use Google's official test ad units
      // and never serve or generate impressions on live production AdMob units.
      manifestPlaceholders["admobAppId"] = testAdmobAppId
      buildConfigField("boolean", "IS_AD_TEST_MODE", "true")
      buildConfigField("String", "ADMOB_APP_ID", "\"$testAdmobAppId\"")
      buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$testRewardedAdUnitId\"")
      buildConfigField("String", "ADMOB_TEST_DEVICE_IDS", "\"$admobTestDeviceIds\"")
      buildConfigField("String", "ADMOB_SSV_BASE_URL", "\"\"")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  bundle {
    abi {
      enableSplit = true
    }
    density {
      enableSplit = true
    }
    language {
      enableSplit = true
    }
  }
  packaging {
    resources {
      excludes +=
        listOf(
          "org/bouncycastle/pqc/**",
          "DebugProbesKt.bin",
          "META-INF/INDEX.LIST",
          "META-INF/*.kotlin_module",
          "META-INF/versions/*/OSGI-INF/**",
          "META-INF/LICENSE*",
          "META-INF/NOTICE*",
          "META-INF/*.version",
        )
    }
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Unused starter dependencies are commented out to keep APK size lean.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  // Replaced 84 MB material-icons-extended dependency with only the 172 used icons under
  // app/src/main/java/androidx/compose/material/icons/ to prevent release bundle 504 timeouts.
  // implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  debugImplementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.play.services.auth)
  implementation(libs.firebase.appcheck.recaptcha)
  debugImplementation(libs.firebase.appcheck.debug)
  implementation(libs.firebase.messaging)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)

  // Official Google Mobile Ads SDK & User Messaging Platform (UMP) for Rewarded Ads + Consent
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)

  // Official Google Play In-App Updates & In-App Review APIs
  implementation(libs.play.app.update)
  implementation(libs.play.app.update.ktx)
  implementation(libs.play.review)
  implementation(libs.play.review.ktx)

  // Offline PDF manipulation & On-device ML Kit OCR
  implementation(libs.pdfbox.android)
  implementation(libs.mlkit.text.recognition)

  // Background document tasks with ForegroundInfo system progress notifications
  implementation(libs.androidx.work.runtime.ktx)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}
