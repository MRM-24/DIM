package com.dim.android.news.data

import com.dim.android.news.model.CurrencySnapshot
import com.dim.android.news.model.DailyFact
import com.dim.android.security.SecurityGuard
import java.util.Calendar
import com.dim.android.news.model.NewsArticle
import com.dim.android.news.model.NewsCatalog
import com.dim.android.news.model.NewsFeedSource
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

class NewsFeedFetcher(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build(),
) {
  suspend fun fetchAllFeeds(feeds: List<NewsFeedSource> = NewsCatalog.FEEDS): List<NewsArticle> =
    withContext(Dispatchers.IO) {
      val rawArticles =
        coroutineScope {
          feeds
            .map { feed ->
              async {
                runCatching { fetchSingleFeed(feed) }.getOrDefault(emptyList())
              }
            }
            .awaitAll()
            .flatten()
        }

      val sorted = rawArticles.sortedByDescending { it.publishedAtMs }
      NewsDeduplicator.deduplicate(sorted).take(120)
    }

  private fun fetchSingleFeed(feed: NewsFeedSource): List<NewsArticle> {
    val request =
      Request.Builder()
        .url(feed.url)
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) DIMBrief/3.0")
        .header("Accept", "application/rss+xml, application/xml, text/xml, */*")
        .build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return emptyList()
      val body = response.body?.string().orEmpty()
      if (body.isBlank()) return emptyList()
      return parseFeedXml(body, feed)
    }
  }

  suspend fun fetchCurrencyRates(): CurrencySnapshot? =
    withContext(Dispatchers.IO) {
      runCatching {
        val request =
          Request.Builder()
            .url("https://open.er-api.com/v6/latest/USD")
            .header("User-Agent", "DIMBrief/3.0")
            .build()
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@withContext null
          val body = response.body?.string().orEmpty()
          val root = JSONObject(body)
          val ratesObj = root.optJSONObject("rates") ?: return@withContext null
          val extracted = mutableMapOf<String, Double>()
          for ((code, _) in CurrencySnapshot.SUPPORTED_CURRENCIES) {
            val rate = ratesObj.optDouble(code, Double.NaN)
            if (!rate.isNaN() && rate > 0.0) {
              extracted[code] = rate
            }
          }
          if (extracted.isEmpty()) null
          else CurrencySnapshot(updatedAtMs = System.currentTimeMillis(), ratesPerUsd = extracted)
        }
      }.getOrNull()
    }

  suspend fun fetchLiveDailyFacts(): List<DailyFact> =
    withContext(Dispatchers.IO) {
      val (wikiFacts, triviaFacts) =
        coroutineScope {
          val wikiJob = async { runCatching { fetchWikipediaOnThisDay() }.getOrDefault(emptyList()) }
          val triviaJob = async { runCatching { fetchRandomTriviaFacts(2) }.getOrDefault(emptyList()) }
          wikiJob.await() to triviaJob.await()
        }
      (wikiFacts.take(3) + triviaFacts.take(2)).take(4)
    }

  private fun fetchWikipediaOnThisDay(): List<DailyFact> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka"))
    val mm = String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1)
    val dd = String.format(Locale.US, "%02d", cal.get(Calendar.DAY_OF_MONTH))
    val req =
      Request.Builder()
        .url("https://en.wikipedia.org/api/rest_v1/feed/onthisday/selected/$mm/$dd")
        .header("User-Agent", "DIMBrief/3.0 (Android; Personal News Reader)")
        .header("Accept", "application/json")
        .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return emptyList()
      val body = resp.body?.string().orEmpty()
      val selected = JSONObject(body).optJSONArray("selected") ?: return emptyList()
      val pool = mutableListOf<DailyFact>()
      for (i in 0 until selected.length()) {
        val obj = selected.optJSONObject(i) ?: continue
        val year = obj.optInt("year", 0)
        val text = obj.optString("text").trim()
        if (text.isBlank()) continue
        val pages = obj.optJSONArray("pages")
        val extract = pages?.optJSONObject(0)?.optString("extract").orEmpty().trim().take(220)
        pool.add(
          DailyFact(
            section = "On This Day",
            headline = if (year > 0) "$year — ${text.take(120)}" else text.take(120),
            detail = extract.ifBlank { text },
          ),
        )
      }
      pool.shuffle()
      return pool.take(3)
    }
  }

  private fun fetchRandomTriviaFacts(count: Int): List<DailyFact> {
    val out = mutableListOf<DailyFact>()
    repeat(count) {
      runCatching {
        val req =
          Request.Builder()
            .url("https://uselessfacts.jsph.pl/api/v2/facts/random?language=en")
            .header("User-Agent", "DIMBrief/3.0")
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use
          val text = JSONObject(resp.body?.string().orEmpty()).optString("text").trim()
          if (text.isNotBlank() && out.none { it.detail == text }) {
            out.add(
              DailyFact(
                section = "Trivia",
                headline = text.take(110).let { if (text.length > 110) "$it…" else it },
                detail = text,
              ),
            )
          }
        }
      }
    }
    return out
  }

  companion object {
    fun parseFeedXml(xml: String, feed: NewsFeedSource): List<NewsArticle> {
      val results = mutableListOf<NewsArticle>()
      runCatching {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml.trimStart()))

        var inItem = false
        var title = ""
        var link = ""
        var summary = ""
        var pubDateRaw = ""
        var imageUrl: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && results.size < 18) {
          when (eventType) {
            XmlPullParser.START_TAG -> {
              val tagName = parser.name.lowercase(Locale.US)
              when {
                tagName == "item" || tagName == "entry" -> {
                  inItem = true
                  title = ""
                  link = ""
                  summary = ""
                  pubDateRaw = ""
                  imageUrl = null
                }
                inItem && tagName == "title" -> {
                  title = cleanHtml(safeNextText(parser))
                }
                inItem && tagName == "link" -> {
                  val href = parser.getAttributeValue(null, "href")
                  val text = safeNextText(parser).trim()
                  link = if (!href.isNullOrBlank()) href.trim() else text
                }
                inItem && (tagName == "media:thumbnail" || tagName == "media:content" || tagName == "enclosure" || tagName == "itunes:image") -> {
                  if (imageUrl.isNullOrBlank()) {
                    val candidate =
                      parser.getAttributeValue(null, "url")
                        ?: parser.getAttributeValue(null, "href")
                    val typeAttr = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.US)
                    val mediumAttr = parser.getAttributeValue(null, "medium").orEmpty().lowercase(Locale.US)
                    val looksLikeImage =
                      tagName == "media:thumbnail" ||
                        tagName == "itunes:image" ||
                        typeAttr.startsWith("image/") ||
                        mediumAttr == "image" ||
                        candidate.orEmpty().lowercase(Locale.US).let { u ->
                          u.contains(".jpg") || u.contains(".jpeg") || u.contains(".png") || u.contains(".webp")
                        }
                    if (looksLikeImage && SecurityGuard.isSafeHttpsUrl(candidate)) {
                      imageUrl = candidate?.trim()
                    }
                  }
                }
                inItem && (tagName == "description" || tagName == "summary" || tagName == "content:encoded") -> {
                  val rawHtml = safeNextText(parser)
                  if (imageUrl.isNullOrBlank()) {
                    val imgCandidate = extractImgSrc(rawHtml)
                    if (SecurityGuard.isSafeHttpsUrl(imgCandidate)) {
                      imageUrl = imgCandidate
                    }
                  }
                  if (summary.isBlank()) {
                    summary = cleanHtml(rawHtml).take(340)
                  }
                }
                inItem && (tagName == "pubdate" || tagName == "published" || tagName == "updated" || tagName == "dc:date") -> {
                  if (pubDateRaw.isBlank()) {
                    pubDateRaw = safeNextText(parser).trim()
                  }
                }
              }
            }
            XmlPullParser.END_TAG -> {
              val tagName = parser.name.lowercase(Locale.US)
              if (inItem && (tagName == "item" || tagName == "entry")) {
                inItem = false
                if (title.isNotBlank() && link.isNotBlank()) {
                  val ts = parsePubDate(pubDateRaw)
                  val id = "${feed.source}_${link.hashCode()}_${title.hashCode()}"
                  results.add(
                    NewsArticle(
                      id = id,
                      title = title,
                      summary = summary,
                      link = link,
                      source = feed.source,
                      section = feed.section,
                      publishedAtMs = ts,
                      tag = feed.tag,
                      imageUrl = imageUrl,
                    ),
                  )
                }
              }
            }
          }
          eventType = parser.next()
        }
      }
      return results
    }

    private fun safeNextText(parser: XmlPullParser): String {
      return runCatching { parser.nextText() }.getOrDefault("")
    }

    private val IMG_SRC_REGEX = Regex("<img[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

    fun extractImgSrc(rawHtml: String): String? {
      if (rawHtml.isBlank()) return null
      return IMG_SRC_REGEX.find(rawHtml)?.groupValues?.getOrNull(1)?.trim()
    }

    fun cleanHtml(raw: String): String {
      if (raw.isBlank()) return ""
      return raw
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m ->
          m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: " "
        }
        .replace(Regex("\\s+"), " ")
        .trim()
    }

    fun parsePubDate(raw: String): Long {
      if (raw.isBlank()) return System.currentTimeMillis()
      val patterns =
        listOf(
          "EEE, dd MMM yyyy HH:mm:ss Z",
          "EEE, dd MMM yyyy HH:mm:ss zzz",
          "dd MMM yyyy HH:mm:ss Z",
          "yyyy-MM-dd'T'HH:mm:ssXXX",
          "yyyy-MM-dd'T'HH:mm:ss'Z'",
          "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
          "yyyy-MM-dd HH:mm:ss",
        )
      for (pattern in patterns) {
        val parsed =
          runCatching {
            val fmt = SimpleDateFormat(pattern, Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(raw)?.time
          }.getOrNull()
        if (parsed != null && parsed > 0L) return parsed
      }
      return System.currentTimeMillis()
    }
  }
}
