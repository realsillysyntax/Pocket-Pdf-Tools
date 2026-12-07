package com.example.update

import android.content.Context
import com.example.BuildConfig
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ChangelogCategory(
  val id: String,
  val sectionTitle: String,
) {
  NEW_FEATURES("NEW_FEATURES", "New Features"),
  IMPROVEMENTS("IMPROVEMENTS", "Improvements"),
  PERFORMANCE_OPTIMIZATIONS("PERFORMANCE_OPTIMIZATIONS", "Performance & Optimization"),
  BUG_FIXES("BUG_FIXES", "Bug Fixes"),
  UI_UX_ENHANCEMENTS("UI_UX_ENHANCEMENTS", "UI & UX Enhancements"),
  SECURITY_STABILITY("SECURITY_STABILITY", "Security & Stability");

  companion object {
    fun fromId(raw: String?): ChangelogCategory? =
      entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
  }
}

@Serializable
data class RawChangelogItem(
  val category: String,
  val summary: String,
  val detail: String? = null,
)

@Serializable
data class RawReleaseNote(
  val versionCode: Int,
  val versionName: String,
  val releaseDate: String,
  val headline: String,
  val reviewed: Boolean = false,
  val entries: List<RawChangelogItem> = emptyList(),
)

@Serializable
data class RawChangelogManifest(
  val releases: List<RawReleaseNote> = emptyList(),
)

data class ChangelogEntry(
  val category: ChangelogCategory,
  val summary: String,
  val detail: String? = null,
)

data class ReleaseNotesEntry(
  val versionCode: Int,
  val versionName: String,
  val releaseDate: String,
  val headline: String,
  val entries: List<ChangelogEntry>,
  val isReviewedForRelease: Boolean = true,
) {
  val categorizedSections: List<Pair<ChangelogCategory, List<ChangelogEntry>>>
    get() =
      ChangelogCategory.entries.mapNotNull { cat ->
        val matching = entries.filter { it.category == cat && it.summary.isNotBlank() }
        if (matching.isEmpty()) null else cat to matching
      }

  fun topHighlights(limit: Int = 3): List<String> =
    entries.mapNotNull { it.summary.trim().takeIf(String::isNotEmpty) }.take(limit)

  fun formattedDateLabel(): String {
    val parsed =
      runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(releaseDate) }.getOrNull()
        ?: return releaseDate
    return SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(parsed)
  }
}

/**
 * Loads and validates manually reviewed, version-specific release notes from
 * `assets/release_changelog.json`.
 *
 * Safeguards:
 * - Only releases marked `reviewed = true` are exposed to users.
 * - Categories with zero valid entries are omitted automatically.
 * - Internal technical/debug prefixes or blank lines are stripped.
 * - Never invents feature claims for unlisted Play builds.
 */
object ReleaseChangelogRepository {

  private const val ASSET_NAME = "release_changelog.json"
  private val json = Json { ignoreUnknownKeys = true }

  @Volatile private var cachedReleases: List<ReleaseNotesEntry>? = null

  fun loadReviewedReleases(context: Context): List<ReleaseNotesEntry> {
    cachedReleases?.let { return it }
    val loaded =
      runCatching {
        context.applicationContext.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
      }.mapCatching { rawJson ->
        parseReviewedManifest(rawJson)
      }.getOrElse { emptyList() }
    if (loaded.isNotEmpty()) {
      cachedReleases = loaded
    }
    return loaded
  }

  fun parseReviewedManifest(rawJson: String): List<ReleaseNotesEntry> {
    val manifest = json.decodeFromString<RawChangelogManifest>(rawJson)
    return manifest.releases
      .asSequence()
      .filter { it.reviewed && it.versionCode > 0 && it.versionName.isNotBlank() }
      .mapNotNull { raw ->
        val cleanEntries =
          raw.entries.mapNotNull { item ->
            val cat = ChangelogCategory.fromId(item.category) ?: return@mapNotNull null
            val summary = sanitizeUserFacingNote(item.summary)
            if (summary.isBlank()) return@mapNotNull null
            val detail = item.detail?.let(::sanitizeUserFacingNote)?.takeIf { it.isNotBlank() }
            ChangelogEntry(category = cat, summary = summary, detail = detail)
          }
        if (cleanEntries.isEmpty()) return@mapNotNull null
        ReleaseNotesEntry(
          versionCode = raw.versionCode,
          versionName = raw.versionName.trim(),
          releaseDate = raw.releaseDate.trim(),
          headline = sanitizeUserFacingNote(raw.headline).ifBlank { "Pocket PDF v${raw.versionName.trim()}" },
          entries = cleanEntries,
          isReviewedForRelease = true,
        )
      }
      .sortedByDescending { it.versionCode }
      .toList()
  }

  fun getReleaseForVersionCode(context: Context, versionCode: Int): ReleaseNotesEntry? =
    loadReviewedReleases(context).firstOrNull { it.versionCode == versionCode }

  fun getCurrentInstalledRelease(context: Context): ReleaseNotesEntry? =
    getReleaseForVersionCode(context, BuildConfig.VERSION_CODE)
      ?: loadReviewedReleases(context).firstOrNull()

  fun highlightsForPlayUpdate(context: Context, availableVersionCode: Int): Pair<ReleaseNotesEntry?, List<String>> {
    val reviewed = getReleaseForVersionCode(context, availableVersionCode)
    if (reviewed != null) {
      val highlights = reviewed.topHighlights(limit = 3)
      if (highlights.isNotEmpty()) {
        return reviewed to highlights
      }
    }
    // Honest non-fabricated Play fallback when an unlisted build number is reported by Google Play
    return null to
      listOf(
        "Pocket PDF Build $availableVersionCode is ready on Google Play.",
        "Open Full Changelog to review verified recent features, optimizations, and fixes.",
        "Update is verified and installed safely through Google Play.",
      )
  }

  internal fun clearCacheForTest() {
    cachedReleases = null
  }

  private fun sanitizeUserFacingNote(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val lower = trimmed.lowercase(Locale.ROOT)
    val looksInternal =
      lower.startsWith("todo:") ||
        lower.startsWith("fixme:") ||
        lower.startsWith("[internal]") ||
        lower.startsWith("debug:")
    return if (looksInternal) "" else trimmed
  }
}
