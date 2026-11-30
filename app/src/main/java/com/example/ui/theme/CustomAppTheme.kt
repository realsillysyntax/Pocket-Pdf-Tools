package com.example.ui.theme

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CustomAppThemeSpec(
  val schema: String = SCHEMA_V1,
  val id: String,
  val name: String,
  val description: String = "",
  val isDark: Boolean = true,
  val primaryHex: String,
  val secondaryHex: String,
  val tertiaryHex: String = "#38BDF8",
  val backgroundHex: String,
  val surfaceHex: String,
  val surfaceVariantHex: String,
  val outlineHex: String = "#3D4B77",
  val cardStyle: String = ThemeCardBorderMode.SUMI_WASH.name,
  val backgroundMode: String = ThemeBackgroundMode.SUBTLE_GRADIENT.id,
) {
  companion object {
    const val SCHEMA_V1 = "pocket_app_theme_v1"
  }
}

sealed interface CustomThemeValidationResult {
  data class Valid(val spec: CustomAppThemeSpec) : CustomThemeValidationResult

  data class Invalid(val reason: String) : CustomThemeValidationResult
}

object CustomAppThemeValidator {
  private const val MAX_JSON_BYTES = 64 * 1024
  private val hexRegex = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
  private val idRegex = Regex("^[A-Za-z0-9_-]{3,40}$")
  private val unsafePatterns =
    listOf(
      "<script",
      "</script",
      "javascript:",
      "http://",
      "https://",
      "file://",
      "data:",
      "eval(",
      "function(",
      "\${",
    )

  private val jsonParser = Json {
    ignoreUnknownKeys = false
    isLenient = false
    encodeDefaults = true
    prettyPrint = true
  }

  fun parseAndValidate(rawJson: String): CustomThemeValidationResult {
    if (rawJson.isBlank()) {
      return CustomThemeValidationResult.Invalid("Theme file is empty.")
    }
    if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
      return CustomThemeValidationResult.Invalid("Theme file exceeds the 64 KB safety limit.")
    }

    val lower = rawJson.lowercase()
    for (pattern in unsafePatterns) {
      if (lower.contains(pattern)) {
        return CustomThemeValidationResult.Invalid(
          "Rejected unsafe token \"$pattern\". Only color hex codes and style tokens are allowed."
        )
      }
    }

    val parsed =
      runCatching { jsonParser.decodeFromString(CustomAppThemeSpec.serializer(), rawJson) }
        .getOrElse { err ->
          return CustomThemeValidationResult.Invalid(
            "Invalid theme JSON format (${err.message?.take(80) ?: "unknown field or syntax error"})."
          )
        }

    if (parsed.schema != CustomAppThemeSpec.SCHEMA_V1) {
      return CustomThemeValidationResult.Invalid(
        "Unsupported schema \"${parsed.schema}\". Expected \"${CustomAppThemeSpec.SCHEMA_V1}\"."
      )
    }

    val cleanId = parsed.id.trim()
    if (!idRegex.matches(cleanId)) {
      return CustomThemeValidationResult.Invalid(
        "Theme id must be 3–40 letters, digits, '_' or '-'."
      )
    }

    val cleanName = parsed.name.trim().replace(Regex("[\\r\\n\\t]+"), " ")
    if (cleanName.length !in 1..40) {
      return CustomThemeValidationResult.Invalid("Theme name must be 1–40 characters.")
    }

    val cleanDescription = parsed.description.trim().replace(Regex("[\\r\\n\\t]+"), " ").take(140)

    val hexFields =
      listOf(
        "primaryHex" to parsed.primaryHex,
        "secondaryHex" to parsed.secondaryHex,
        "tertiaryHex" to parsed.tertiaryHex,
        "backgroundHex" to parsed.backgroundHex,
        "surfaceHex" to parsed.surfaceHex,
        "surfaceVariantHex" to parsed.surfaceVariantHex,
        "outlineHex" to parsed.outlineHex,
      )
    for ((fieldName, value) in hexFields) {
      if (!hexRegex.matches(value.trim())) {
        return CustomThemeValidationResult.Invalid(
          "Invalid hex color for $fieldName: \"$value\". Expected #RRGGBB."
        )
      }
    }

    val validCardStyle =
      ThemeCardBorderMode.fromNameOrLegacy(parsed.cardStyle)?.name
        ?: return CustomThemeValidationResult.Invalid(
          "Unsupported cardStyle \"${parsed.cardStyle}\"."
        )

    val validBgMode =
      ThemeBackgroundMode.entries.firstOrNull { it.id == parsed.backgroundMode.trim() }?.id
        ?: return CustomThemeValidationResult.Invalid(
          "Unsupported backgroundMode \"${parsed.backgroundMode}\"."
        )

    // Normalize into safe validated spec
    return CustomThemeValidationResult.Valid(
      parsed.copy(
        id = "CUSTOM_${cleanId.uppercase()}",
        name = cleanName,
        description = cleanDescription,
        primaryHex = parsed.primaryHex.trim().uppercase(),
        secondaryHex = parsed.secondaryHex.trim().uppercase(),
        tertiaryHex = parsed.tertiaryHex.trim().uppercase(),
        backgroundHex = parsed.backgroundHex.trim().uppercase(),
        surfaceHex = parsed.surfaceHex.trim().uppercase(),
        surfaceVariantHex = parsed.surfaceVariantHex.trim().uppercase(),
        outlineHex = parsed.outlineHex.trim().uppercase(),
        cardStyle = validCardStyle,
        backgroundMode = validBgMode,
      )
    )
  }

  fun serializeList(specs: List<CustomAppThemeSpec>): String =
    jsonParser.encodeToString(specs)

  fun deserializeList(raw: String?): List<CustomAppThemeSpec> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { jsonParser.decodeFromString<List<CustomAppThemeSpec>>(raw) }
      .getOrDefault(emptyList())
  }

  fun encodeSingle(spec: CustomAppThemeSpec): String =
    jsonParser.encodeToString(CustomAppThemeSpec.serializer(), spec)

  fun sampleThemeJson(): String =
    encodeSingle(
      CustomAppThemeSpec(
        schema = CustomAppThemeSpec.SCHEMA_V1,
        id = "AURORA_VELVET",
        name = "Aurora Velvet",
        description = "Deep plum twilight with aurora mint & violet highlights",
        isDark = true,
        primaryHex = "#A78BFA",
        secondaryHex = "#34D399",
        tertiaryHex = "#F472B6",
        backgroundHex = "#0D091A",
        surfaceHex = "#16112B",
        surfaceVariantHex = "#211A3F",
        outlineHex = "#4C3E7A",
        cardStyle = ThemeCardBorderMode.GOUACHE_FRAME.name,
        backgroundMode = ThemeBackgroundMode.SUBTLE_GRADIENT.id,
      )
    )
}
