# Pocket PDF ProGuard / R8 Keep Rules

# Prevent multi-pass interprocedural R8 optimization timeouts during release AAB bundling
# while preserving dead-code shrinking, resource shrinking, and obfuscation.
-dontoptimize

# Preserve source/line numbers cleanly for crash retracing via mapping.txt without leaking filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization (Navigation Compose type-safe routes, BookMaker drafts, CustomAppThemeSpec)
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.example.HomeRoute
-keep class com.example.FilesRoute
-keep class com.example.ToolsRoute
-keep class com.example.RewardCenterRoute
-keep class com.example.ImageToPdfRoute
-keep class com.example.ToolWorkspaceRoute
-keep class com.example.PhotoToTextRoute
-keep class com.example.AiSmartSignatureRoute { *; }
-keep class com.example.PdfViewerRoute { *; }
-keep class com.example.EditPdfRoute { *; }
-keep class com.example.BookMakerRoute
-keep class com.example.ThemeStudioRoute
-keep class com.example.NotificationCenterRoute
-keep class com.example.UniversalDocRoute { *; }
-keep class com.example.WhatsNewRoute { *; }
-keep class com.example.AboutCreditsRoute { *; }
-keep class com.example.AccountCloudBackupRoute

# Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# WorkManager Workers, Services & BroadcastReceivers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.work.DocumentTaskWorker { *; }
-keep class com.example.notifications.NotificationActionReceiver { *; }
-keep class com.example.notifications.PocketPdfFirebaseMessagingService { *; }

# PdfBox-Android, FontBox & Core Symmetric/Digest Crypto (excluding stripped PQC tables)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }
-keep class org.bouncycastle.jcajce.provider.symmetric.** { *; }
-keep class org.bouncycastle.jcajce.provider.digest.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**
-dontnote org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Google ML Kit, Mobile Ads, UMP, Play Core & Firebase AI ship their own consumer rules inside their AARs;
# avoiding blanket { *; } wildcards prevents R8 from compiling tens of thousands of unused SDK classes.
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Preserve @Serializable models (BookMaker drafts, EditPdf layers, custom themes, release changelog)
-keep @kotlinx.serialization.Serializable class com.example.** { *; }

# Strip debug/verbose logs from release APKs while keeping warnings/errors
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
