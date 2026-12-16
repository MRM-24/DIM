package com.dim.android.radar.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

enum class RadarArea(val id: String, val label: String) {
  ALL("all", "All"),
  AI_AGENTS("ai", "AI & Agents"),
  DEV_TOOLS("dev", "Dev Tools"),
  MEDIA_DESIGN("media", "Media & Design"),
  SECURITY("security", "Security"),
  SYSTEM_DESKTOP("system", "System"),
  PRODUCTIVITY("productivity", "Productivity"),
  SELF_HOSTED("selfhosted", "Self-Hosted"),
  MOBILE("mobile", "Android & Mobile"),
  ;

  companion object {
    fun labelForId(id: String): String =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) }?.label ?: "Open Source"
  }
}

enum class RadarSortMode(val label: String) {
  TRENDING("Trending"),
  STARS("Most Stars"),
  RECENT("Fresh"),
  NEW_RISING("New & Rising"),
}

@Serializable
data class RadarRepo(
  val fullName: String,
  val owner: String,
  val name: String,
  val summary: String,
  val areaId: String,
  val subArea: String = "",
  val language: String? = null,
  val license: String? = null,
  val stars: Int = 0,
  val forks: Int = 0,
  val weeklyStars: Int = 0,
  val updatedAtIso: String = "",
  val topics: List<String> = emptyList(),
  val replaces: List<String> = emptyList(),
  val platforms: List<String> = emptyList(),
  val htmlUrl: String = "https://github.com/$fullName",
  val isLiveFetched: Boolean = false,
)

data class CuratedStack(
  val id: String,
  val title: String,
  val subtitle: String,
  val replacements: List<Pair<String, String>>,
)

object RadarFormatting {
  fun compactCount(n: Int): String {
    return when {
      n >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0)
      n >= 10_000 -> "${n / 1_000}k"
      n >= 1_000 -> String.format(java.util.Locale.US, "%.1fk", n / 1_000.0)
      else -> n.toString()
    }
  }

  fun languageColor(language: String?): Color {
    return when (language?.lowercase()) {
      "kotlin" -> Color(0xFFA97BFF)
      "rust" -> Color(0xFFDEA584)
      "typescript" -> Color(0xFF3178C6)
      "javascript" -> Color(0xFFF1E05A)
      "python" -> Color(0xFF3572A5)
      "go" -> Color(0xFF00ADD8)
      "c++" -> Color(0xFFF34B7D)
      "c" -> Color(0xFF555555)
      "c#" -> Color(0xFF178600)
      "swift" -> Color(0xFFF05138)
      "dart" -> Color(0xFF00B4AB)
      "java" -> Color(0xFFB07219)
      "shell" -> Color(0xFF89E051)
      else -> Color(0xFFD4A024)
    }
  }
}
