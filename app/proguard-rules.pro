# Pocket PDF ProGuard / R8 Keep Rules

# Preserve source/line numbers cleanly for crash diagnostics without leaking filenames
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

# Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# PdfBox-Android & FontBox (uses reflection for encodings, glyphs, and resource loading)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Google ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Google Mobile Ads, UMP Consent & Play In-App Updates
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.gms.ads.identifier.** { *; }
-keep class com.google.android.ump.** { *; }
-keep class com.google.android.play.core.** { *; }

# Preserve @Serializable models (BookMaker drafts, EditPdf layers, custom themes)
-keep @kotlinx.serialization.Serializable class com.example.** { *; }

# Firebase AI Logic & App Check
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }

# Strip debug/verbose logs from release APKs while keeping warnings/errors
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
