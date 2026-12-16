package com.dim.android.radar.data

import com.dim.android.radar.model.RadarRepo
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Clean-room live repository discovery client querying GitHub's public Search API directly.
 */
class RadarFetcher(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build(),
) {
  suspend fun fetchTrendingRepos(): List<RadarRepo> =
    withContext(Dispatchers.IO) {
      val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
      cal.add(Calendar.DAY_OF_YEAR, -30)
      val sinceDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
      queryGitHub("created:>=$sinceDate stars:>250", perPage = 30)
    }

  suspend fun searchLiveRepos(query: String): List<RadarRepo> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isBlank()) return@withContext emptyList()
      queryGitHub("$trimmed stars:>50", perPage = 25)
    }

  private fun queryGitHub(rawQuery: String, perPage: Int): List<RadarRepo> {
    val encoded = URLEncoder.encode(rawQuery, "UTF-8")
    val url = "https://api.github.com/search/repositories?q=$encoded&sort=stars&order=desc&per_page=$perPage"
    val request =
      Request.Builder()
        .url(url)
        .header("Accept", "application/vnd.github+json")
        .header("User-Agent", "DIM-RepoRadar/3.0")
        .build()

    return runCatching {
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return emptyList()
        val body = response.body?.string().orEmpty()
        parseGitHubSearchJson(body)
      }
    }.getOrDefault(emptyList())
  }

  companion object {
    fun parseGitHubSearchJson(jsonText: String): List<RadarRepo> {
      val out = mutableListOf<RadarRepo>()
      runCatching {
        val root = JSONObject(jsonText)
        val items = root.optJSONArray("items") ?: return emptyList()
        for (i in 0 until items.length()) {
          val obj = items.optJSONObject(i) ?: continue
          val fullName = obj.optString("full_name").trim()
          if (fullName.isBlank()) continue
          val ownerObj = obj.optJSONObject("owner")
          val owner = ownerObj?.optString("login")?.ifBlank { fullName.substringBefore("/") }
            ?: fullName.substringBefore("/")
          val name = obj.optString("name").ifBlank { fullName.substringAfter("/") }
          val desc = obj.optString("description").trim().ifBlank { "Open-source repository on GitHub." }
          val lang = obj.optString("language").takeIf { it.isNotBlank() && it != "null" }
          val licenseObj = obj.optJSONObject("license")
          val license =
            licenseObj?.optString("spdx_id")?.takeIf { it.isNotBlank() && it != "NOASSERTION" && it != "null" }
          val stars = obj.optInt("stargazers_count", 0)
          val forks = obj.optInt("forks_count", 0)
          val pushedAt = obj.optString("pushed_at").take(10)
          val htmlUrl = obj.optString("html_url").ifBlank { "https://github.com/$fullName" }

          val topics = mutableListOf<String>()
          val topicsArr = obj.optJSONArray("topics")
          if (topicsArr != null) {
            for (t in 0 until minOf(topicsArr.length(), 5)) {
              val topic = topicsArr.optString(t).trim()
              if (topic.isNotBlank()) topics.add(topic)
            }
          }

          val area = inferArea(desc, topics, lang)
          out.add(
            RadarRepo(
              fullName = fullName,
              owner = owner,
              name = name,
              summary = desc,
              areaId = area,
              subArea = "Trending Live",
              language = lang,
              license = license,
              stars = stars,
              forks = forks,
              weeklyStars = (stars / 4).coerceAtLeast(50),
              updatedAtIso = pushedAt,
              topics = topics,
              htmlUrl = htmlUrl,
              isLiveFetched = true,
            ),
          )
        }
      }
      return out
    }

    fun inferArea(desc: String, topics: List<String>, language: String?): String {
      val hay = "${desc.lowercase()} ${topics.joinToString(" ").lowercase()}"
      return when {
        listOf("llm", "agent", "ai", "mcp", "model", "whisper", "inference", "rag").any { it in hay } -> "ai"
        listOf("android", "ios", "flutter", "mobile", "apk").any { it in hay } || language == "Kotlin" || language == "Swift" -> "mobile"
        listOf("security", "vpn", "password", "encrypt", "auth", "pentest", "firewall").any { it in hay } -> "security"
        listOf("self-hosted", "docker", "server", "homelab", "automation").any { it in hay } -> "selfhosted"
        listOf("video", "audio", "3d", "design", "image", "editor", "canvas", "cad").any { it in hay } -> "media"
        listOf("notes", "wiki", "calendar", "chat", "mail", "productivity", "markdown").any { it in hay } -> "productivity"
        listOf("terminal", "desktop", "os", "linux", "windows", "macos", "sync").any { it in hay } -> "system"
        else -> "dev"
      }
    }
  }
}
