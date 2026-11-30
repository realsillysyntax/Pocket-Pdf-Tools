package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ThemeFontPrefs {
  const val PREFS_NAME = "pocket_pdf_prefs"
  private const val KEY_UNLOCKED_THEMES = "unlocked_themes"
  private const val KEY_UNLOCKED_FONTS = "unlocked_fonts"
  private const val KEY_ACTIVE_THEME = "active_theme_id"
  private const val KEY_ACTIVE_FONT = "active_font_id"
  private const val KEY_ACTIVE_CUSTOM_THEME_ID = "active_custom_theme_id"
  private const val KEY_SAVED_CUSTOM_THEMES = "saved_custom_themes_json"
  private const val KEY_BG_MODE = "theme_bg_mode"
  private const val KEY_BG_CUSTOM_COLOR = "theme_bg_custom_color"
  private const val KEY_BG_CUSTOM_IMAGE_PATH = "theme_bg_custom_image_path"
  private const val BG_IMAGE_DIR = "theme_backgrounds"

  private val _unlockedThemes = MutableStateFlow(setOf(SketchColorTheme.SUMI_INK.id))
  val unlockedThemes: StateFlow<Set<String>> = _unlockedThemes.asStateFlow()

  private val _unlockedFonts = MutableStateFlow(setOf(AppFontStyle.SKETCH_HAND.id))
  val unlockedFonts: StateFlow<Set<String>> = _unlockedFonts.asStateFlow()

  private val _activeTheme = MutableStateFlow(SketchColorTheme.SUMI_INK)
  val activeTheme: StateFlow<SketchColorTheme> = _activeTheme.asStateFlow()

  private val _activeFont = MutableStateFlow(AppFontStyle.SKETCH_HAND)
  val activeFont: StateFlow<AppFontStyle> = _activeFont.asStateFlow()

  private val _savedCustomThemes = MutableStateFlow<List<CustomAppThemeSpec>>(emptyList())
  val savedCustomThemes: StateFlow<List<CustomAppThemeSpec>> = _savedCustomThemes.asStateFlow()

  private val _activeCustomThemeId = MutableStateFlow<String?>(null)
  val activeCustomThemeId: StateFlow<String?> = _activeCustomThemeId.asStateFlow()

  private val _activeCustomTheme = MutableStateFlow<CustomAppThemeSpec?>(null)
  val activeCustomTheme: StateFlow<CustomAppThemeSpec?> = _activeCustomTheme.asStateFlow()

  private val _backgroundConfig = MutableStateFlow(ThemeBackgroundConfig())
  val backgroundConfig: StateFlow<ThemeBackgroundConfig> = _backgroundConfig.asStateFlow()

  fun syncFromContext(context: Context) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val themes =
      prefs.getStringSet(KEY_UNLOCKED_THEMES, emptySet()).orEmpty().map {
        SketchColorTheme.fromId(it).id
      }.toMutableSet().apply {
        add(SketchColorTheme.SUMI_INK.id)
      }
    val fonts =
      prefs.getStringSet(KEY_UNLOCKED_FONTS, emptySet()).orEmpty().toMutableSet().apply {
        add(AppFontStyle.SKETCH_HAND.id)
      }
    val activeT = SketchColorTheme.fromId(prefs.getString(KEY_ACTIVE_THEME, null))
    val activeF = AppFontStyle.fromId(prefs.getString(KEY_ACTIVE_FONT, null))

    val customList =
      CustomAppThemeValidator.deserializeList(prefs.getString(KEY_SAVED_CUSTOM_THEMES, null))
    val activeCustomId =
      prefs.getString(KEY_ACTIVE_CUSTOM_THEME_ID, null)?.takeIf { id ->
        customList.any { it.id == id }
      }

    val bgMode = ThemeBackgroundMode.fromId(prefs.getString(KEY_BG_MODE, null))
    val customBgHex = prefs.getString(KEY_BG_CUSTOM_COLOR, "#0B1120") ?: "#0B1120"
    val storedImagePath = prefs.getString(KEY_BG_CUSTOM_IMAGE_PATH, null)
    val validImagePath = storedImagePath?.takeIf { File(it).exists() }
    val resolvedBgMode =
      if (bgMode == ThemeBackgroundMode.CUSTOM_IMAGE && validImagePath == null) {
        ThemeBackgroundMode.THEME_DEFAULT
      } else {
        bgMode
      }

    val allowLaunchFree = com.example.ads.DailyAllowanceManager.IS_UNLIMITED_LAUNCH_MODE
    _unlockedThemes.value = themes
    _unlockedFonts.value = fonts
    _activeTheme.value =
      if (allowLaunchFree || activeT.isFreeDefault || activeT.id in themes) {
        activeT
      } else {
        SketchColorTheme.SUMI_INK
      }
    _activeFont.value =
      if (allowLaunchFree || activeF.isFreeDefault || activeF.id in fonts) {
        activeF
      } else {
        AppFontStyle.SKETCH_HAND
      }
    _savedCustomThemes.value = customList
    _activeCustomThemeId.value = activeCustomId
    _activeCustomTheme.value = customList.firstOrNull { it.id == activeCustomId }
    _backgroundConfig.value =
      ThemeBackgroundConfig(
        mode = resolvedBgMode,
        customColorHex = customBgHex,
        customImagePath = validImagePath,
      )
  }

  fun unlockTheme(context: Context, theme: SketchColorTheme, setAsActive: Boolean = true) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val updated =
      prefs.getStringSet(KEY_UNLOCKED_THEMES, emptySet()).orEmpty().map {
        SketchColorTheme.fromId(it).id
      }.toMutableSet().apply {
        add(SketchColorTheme.SUMI_INK.id)
        add(theme.id)
      }
    prefs.edit().putStringSet(KEY_UNLOCKED_THEMES, updated).apply()
    _unlockedThemes.value = updated
    if (setAsActive) {
      setActiveTheme(context, theme)
    }
  }

  fun unlockFont(context: Context, font: AppFontStyle, setAsActive: Boolean = true) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val updated =
      prefs.getStringSet(KEY_UNLOCKED_FONTS, emptySet()).orEmpty().toMutableSet().apply {
        add(AppFontStyle.SKETCH_HAND.id)
        add(font.id)
      }
    prefs.edit().putStringSet(KEY_UNLOCKED_FONTS, updated).apply()
    _unlockedFonts.value = updated
    if (setAsActive) {
      setActiveFont(context, font)
    }
  }

  fun setActiveTheme(context: Context, theme: SketchColorTheme): Boolean {
    val allowLaunchFree = com.example.ads.DailyAllowanceManager.IS_UNLIMITED_LAUNCH_MODE
    val currentUnlocked = _unlockedThemes.value
    if (!allowLaunchFree && !theme.isFreeDefault && theme.id !in currentUnlocked) return false
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val editor =
      prefs.edit()
        .putString(KEY_ACTIVE_THEME, theme.id)
        .remove(KEY_ACTIVE_CUSTOM_THEME_ID)
    if (allowLaunchFree && theme.id !in currentUnlocked) {
      val updatedUnlocked =
        currentUnlocked.toMutableSet().apply {
          add(SketchColorTheme.SUMI_INK.id)
          add(theme.id)
        }
      editor.putStringSet(KEY_UNLOCKED_THEMES, updatedUnlocked)
      _unlockedThemes.value = updatedUnlocked
    }
    editor.apply()
    _activeTheme.value = theme
    _activeCustomThemeId.value = null
    _activeCustomTheme.value = null
    return true
  }

  fun setActiveFont(context: Context, font: AppFontStyle): Boolean {
    val allowLaunchFree = com.example.ads.DailyAllowanceManager.IS_UNLIMITED_LAUNCH_MODE
    val currentUnlocked = _unlockedFonts.value
    if (!allowLaunchFree && !font.isFreeDefault && font.id !in currentUnlocked) return false
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val editor = prefs.edit().putString(KEY_ACTIVE_FONT, font.id)
    if (allowLaunchFree && font.id !in currentUnlocked) {
      val updatedUnlocked =
        currentUnlocked.toMutableSet().apply {
          add(AppFontStyle.SKETCH_HAND.id)
          add(font.id)
        }
      editor.putStringSet(KEY_UNLOCKED_FONTS, updatedUnlocked)
      _unlockedFonts.value = updatedUnlocked
    }
    editor.apply()
    _activeFont.value = font
    return true
  }

  fun saveCustomTheme(
    context: Context,
    spec: CustomAppThemeSpec,
    setAsActive: Boolean = true,
  ): CustomAppThemeSpec {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = _savedCustomThemes.value.filterNot { it.id == spec.id }
    val updated = listOf(spec) + existing
    val editor = prefs.edit().putString(KEY_SAVED_CUSTOM_THEMES, CustomAppThemeValidator.serializeList(updated))
    if (setAsActive) {
      editor.putString(KEY_ACTIVE_CUSTOM_THEME_ID, spec.id)
    }
    editor.apply()

    _savedCustomThemes.value = updated
    if (setAsActive) {
      _activeCustomThemeId.value = spec.id
      _activeCustomTheme.value = spec
    }
    return spec
  }

  fun selectCustomTheme(context: Context, customId: String): Boolean {
    val found = _savedCustomThemes.value.firstOrNull { it.id == customId } ?: return false
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_ACTIVE_CUSTOM_THEME_ID, found.id).apply()
    _activeCustomThemeId.value = found.id
    _activeCustomTheme.value = found
    return true
  }

  fun deleteCustomTheme(context: Context, customId: String) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val updated = _savedCustomThemes.value.filterNot { it.id == customId }
    val editor =
      prefs.edit().putString(KEY_SAVED_CUSTOM_THEMES, CustomAppThemeValidator.serializeList(updated))
    if (_activeCustomThemeId.value == customId) {
      editor.remove(KEY_ACTIVE_CUSTOM_THEME_ID)
      _activeCustomThemeId.value = null
      _activeCustomTheme.value = null
    }
    editor.apply()
    _savedCustomThemes.value = updated
  }

  fun setBackgroundMode(context: Context, mode: ThemeBackgroundMode) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val current = _backgroundConfig.value
    val targetMode =
      if (mode == ThemeBackgroundMode.CUSTOM_IMAGE && current.customImagePath.isNullOrBlank()) {
        ThemeBackgroundMode.THEME_DEFAULT
      } else {
        mode
      }
    prefs.edit().putString(KEY_BG_MODE, targetMode.id).apply()
    _backgroundConfig.value = current.copy(mode = targetMode)
  }

  fun setCustomBackgroundColor(context: Context, hex: String): Boolean {
    if (parseHexColorOrNull(hex) == null) return false
    val normalized = hex.trim().uppercase()
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit()
      .putString(KEY_BG_MODE, ThemeBackgroundMode.CUSTOM_COLOR.id)
      .putString(KEY_BG_CUSTOM_COLOR, normalized)
      .apply()
    _backgroundConfig.value =
      _backgroundConfig.value.copy(
        mode = ThemeBackgroundMode.CUSTOM_COLOR,
        customColorHex = normalized,
      )
    return true
  }

  fun setCustomBackgroundImageFromUri(context: Context, uri: Uri): Result<String> =
    runCatching {
      val appCtx = context.applicationContext
      val dir = File(appCtx.filesDir, BG_IMAGE_DIR).apply { mkdirs() }
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      appCtx.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
      } ?: error("Could not read selected image.")

      val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
      if (maxSide <= 0) error("Selected file is not a valid image.")

      var sample = 1
      while (maxSide / sample > 1440) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      val decoded =
        appCtx.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Could not decode selected wallpaper image.")

      val targetWidth: Int
      val targetHeight: Int
      val maxOut = 1280f
      if (maxOf(decoded.width, decoded.height) > maxOut) {
        val ratio = maxOut / maxOf(decoded.width, decoded.height).toFloat()
        targetWidth = (decoded.width * ratio).toInt().coerceAtLeast(1)
        targetHeight = (decoded.height * ratio).toInt().coerceAtLeast(1)
      } else {
        targetWidth = decoded.width
        targetHeight = decoded.height
      }

      val finalBitmap =
        if (targetWidth != decoded.width || targetHeight != decoded.height) {
          Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true).also {
            if (it !== decoded) decoded.recycle()
          }
        } else {
          decoded
        }

      val outFile = File(dir, "bg_${System.currentTimeMillis()}.jpg")
      FileOutputStream(outFile).use { fos ->
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
      }
      finalBitmap.recycle()

      // Delete old wallpaper files so app storage remains tidy
      dir.listFiles()?.forEach { old ->
        if (old.absolutePath != outFile.absolutePath) {
          old.delete()
        }
      }

      val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      prefs.edit()
        .putString(KEY_BG_MODE, ThemeBackgroundMode.CUSTOM_IMAGE.id)
        .putString(KEY_BG_CUSTOM_IMAGE_PATH, outFile.absolutePath)
        .apply()
      _backgroundConfig.value =
        _backgroundConfig.value.copy(
          mode = ThemeBackgroundMode.CUSTOM_IMAGE,
          customImagePath = outFile.absolutePath,
        )
      outFile.absolutePath
    }

  fun clearCustomBackgroundImage(context: Context) {
    val appCtx = context.applicationContext
    val currentPath = _backgroundConfig.value.customImagePath
    if (!currentPath.isNullOrBlank()) {
      runCatching { File(currentPath).delete() }
    }
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit()
      .remove(KEY_BG_CUSTOM_IMAGE_PATH)
      .putString(KEY_BG_MODE, ThemeBackgroundMode.THEME_DEFAULT.id)
      .apply()
    _backgroundConfig.value =
      _backgroundConfig.value.copy(
        mode = ThemeBackgroundMode.THEME_DEFAULT,
        customImagePath = null,
      )
  }

  fun unlockTargetById(context: Context, targetId: String): Boolean {
    if (targetId.startsWith("THEME_")) {
      val themeId = targetId.removePrefix("THEME_")
      val theme = SketchColorTheme.entries.firstOrNull { it.id == themeId } ?: return false
      unlockTheme(context, theme, setAsActive = true)
      return true
    }
    if (targetId.startsWith("FONT_")) {
      val fontId = targetId.removePrefix("FONT_")
      val font = AppFontStyle.entries.firstOrNull { it.id == fontId } ?: return false
      unlockFont(context, font, setAsActive = true)
      return true
    }
    return false
  }
}
