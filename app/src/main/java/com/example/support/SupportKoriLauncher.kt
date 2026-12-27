package com.example.support

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle

/**
 * Result of attempting to open the official SupportKori creator page in an external browser or
 * Android Custom Tab.
 */
sealed interface SupportKoriLaunchResult {
  data class Launched(val targetUrl: String, val usedCustomTabs: Boolean) : SupportKoriLaunchResult

  data class BlockedUnsafeUrl(val url: String) : SupportKoriLaunchResult

  data class BrowserUnavailable(val reason: String) : SupportKoriLaunchResult
}

/**
 * Opens the official SupportKori creator page directly using Android Custom Tabs when available,
 * falling back to the user's default browser. Never embeds checkout in a WebView and never
 * appends session or tracking parameters.
 */
interface SupportKoriLauncher {
  fun openSupportPage(
    context: Context,
    uri: Uri = Uri.parse(SUPPORT_KORI_URL),
  ): SupportKoriLaunchResult

  companion object {
    const val SUPPORT_KORI_URL = "https://supportkori.com/lynxia"

    fun isSafeHttpsUrl(uri: Uri): Boolean {
      if (!uri.scheme.equals("https", ignoreCase = true)) return false
      val host = uri.host?.trim().orEmpty()
      return host.isNotBlank() && host.contains(".")
    }
  }
}

class AndroidCustomTabSupportKoriLauncher : SupportKoriLauncher {
  override fun openSupportPage(context: Context, uri: Uri): SupportKoriLaunchResult {
    if (!SupportKoriLauncher.isSafeHttpsUrl(uri)) {
      return SupportKoriLaunchResult.BlockedUnsafeUrl(uri.toString())
    }

    val customTabIntent = buildCustomTabIntent(context, uri)
    val customTabPkg = resolveCustomTabsPackage(context, customTabIntent)
    if (customTabPkg != null) {
      val targetedCustomTab = Intent(customTabIntent).setPackage(customTabPkg)
      val launchedCustomTab = runCatching { context.startActivity(targetedCustomTab) }.isSuccess
      if (launchedCustomTab) {
        return SupportKoriLaunchResult.Launched(targetUrl = uri.toString(), usedCustomTabs = true)
      }
    }

    val browsableIntent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val launchedBrowsable = runCatching { context.startActivity(browsableIntent) }.isSuccess
    if (launchedBrowsable) {
      return SupportKoriLaunchResult.Launched(targetUrl = uri.toString(), usedCustomTabs = false)
    }

    val fallbackViewIntent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return try {
      context.startActivity(fallbackViewIntent)
      SupportKoriLaunchResult.Launched(targetUrl = uri.toString(), usedCustomTabs = false)
    } catch (t: Throwable) {
      SupportKoriLaunchResult.BrowserUnavailable(
        t.message ?: "No web browser or Custom Tabs provider available on this device."
      )
    }
  }

  internal fun buildCustomTabIntent(context: Context, uri: Uri): Intent =
    Intent(Intent.ACTION_VIEW, uri).apply {
      addCategory(Intent.CATEGORY_BROWSABLE)
      // Android Custom Tabs specification requires EXTRA_SESSION as a top-level Binder extra via putExtras.
      putExtras(Bundle().apply { putBinder(EXTRA_CUSTOM_TABS_SESSION, null) })
      putExtra(EXTRA_CUSTOM_TABS_TOOLBAR_COLOR, DARK_NIGHT_TOOLBAR_COLOR)
      putExtra(EXTRA_CUSTOM_TABS_TITLE_VISIBILITY, SHOW_PAGE_TITLE)
      if (context !is Activity) {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }

  private fun resolveCustomTabsPackage(context: Context, viewIntent: Intent): String? {
    val pm = context.packageManager
    val resolvedBrowsers = pm.queryIntentActivities(viewIntent, PackageManager.MATCH_ALL)
    for (resolveInfo in resolvedBrowsers) {
      val pkg = resolveInfo.activityInfo?.packageName ?: continue
      val serviceIntent = Intent(ACTION_CUSTOM_TABS_CONNECTION).setPackage(pkg)
      if (pm.resolveService(serviceIntent, 0) != null) {
        return pkg
      }
    }
    return null
  }

  companion object {
    private const val ACTION_CUSTOM_TABS_CONNECTION =
      "android.support.customtabs.action.CustomTabsService"
    private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"
    private const val EXTRA_CUSTOM_TABS_TOOLBAR_COLOR =
      "android.support.customtabs.extra.TOOLBAR_COLOR"
    private const val EXTRA_CUSTOM_TABS_TITLE_VISIBILITY =
      "android.support.customtabs.extra.TITLE_VISIBILITY"
    private const val SHOW_PAGE_TITLE = 1
    private const val DARK_NIGHT_TOOLBAR_COLOR = 0xFF11131F.toInt()
  }
}
