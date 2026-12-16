package com.dim.android.news.data

import com.dim.android.news.model.NewsArticle
import com.dim.android.news.model.NewsSourceRef

/**
 * Clean-room story deduplicator: groups articles covering the same news event
 * across multiple publishers and preserves alternate publisher links under `alsoReportedBy`.
 */
object NewsDeduplicator {
  private val STOP_WORDS =
    setOf(
      "a", "an", "the", "and", "or", "but", "of", "to", "in", "on", "at", "for", "from", "by",
      "with", "as", "is", "are", "was", "were", "be", "been", "it", "its", "this", "that",
      "these", "those", "after", "before", "over", "under", "into", "out", "up", "down", "off",
      "about", "amid", "against", "between", "during", "while", "than", "then", "so", "not",
      "no", "new", "says", "say", "said", "will", "would", "could", "should", "may", "might",
      "can", "has", "have", "had", "do", "does", "did", "how", "why", "what", "who", "when",
      "where", "which", "more", "most", "less", "latest", "live", "news", "report", "reports",
      "update", "updates", "now", "today", "year", "years", "day", "days", "week", "weeks",
    )

  private val GENERIC_WORDS =
    setOf(
      "bangladesh", "bangladeshi", "dhaka", "government", "govt", "police", "court",
      "minister", "country", "world", "global", "national", "international", "city",
    )

  fun tokenize(text: String): Set<String> {
    val cleaned =
      text
        .lowercase()
        .replace(Regex("['’]s\\b"), "")
        .replace(Regex("[^a-z0-9\\s]"), " ")
    val out = HashSet<String>()
    for (raw in cleaned.split(Regex("\\s+"))) {
      if (raw.length < 3 || raw in STOP_WORDS || raw in GENERIC_WORDS || raw.all { it.isDigit() }) {
        continue
      }
      val stemmed =
        when {
          raw.endsWith("ing") && raw.length >= 7 -> raw.dropLast(3)
          raw.endsWith("ed") && raw.length >= 6 -> raw.dropLast(2)
          raw.endsWith("es") && raw.length >= 6 -> raw.dropLast(2)
          raw.endsWith("s") && raw.length >= 5 -> raw.dropLast(1)
          else -> raw
        }
      out.add(stemmed)
    }
    return out
  }

  fun isSameEvent(a: NewsArticle, b: NewsArticle): Boolean {
    if (a.link.isNotBlank() && a.link.equals(b.link, ignoreCase = true)) return true
    val ta = tokenize(a.title)
    val tb = tokenize(b.title)
    if (ta.isEmpty() || tb.isEmpty()) return false

    var shared = 0
    var distinctive = 0
    for (w in ta) {
      if (w in tb) {
        shared++
        if (w.length >= 5) distinctive++
      }
    }
    val minSize = minOf(ta.size, tb.size)
    if (distinctive >= 2) return true
    if (shared >= 3 && shared.toDouble() / minSize >= 0.34) return true
    if (shared >= 2 && shared.toDouble() / minSize >= 0.50) return true

    if (shared >= 1 && a.summary.isNotBlank() && b.summary.isNotBlank()) {
      val da = tokenize("${a.title} ${a.summary}")
      val db = tokenize("${b.title} ${b.summary}")
      val overlap = da.count { it in db }
      val minDesc = minOf(da.size, db.size).coerceAtLeast(1)
      if (overlap >= 4 && overlap.toDouble() / minDesc >= 0.30) return true
    }
    return false
  }

  fun deduplicate(articles: List<NewsArticle>): List<NewsArticle> {
    val kept = mutableListOf<NewsArticle>()
    for (candidate in articles) {
      val matchIdx = kept.indexOfFirst { isSameEvent(it, candidate) }
      if (matchIdx < 0) {
        kept.add(candidate)
      } else {
        val existing = kept[matchIdx]
        val alreadyListed =
          existing.source.equals(candidate.source, ignoreCase = true) ||
            existing.alsoReportedBy.any { it.source.equals(candidate.source, ignoreCase = true) }
        if (!alreadyListed && existing.alsoReportedBy.size < 3) {
          kept[matchIdx] =
            existing.copy(
              alsoReportedBy =
                existing.alsoReportedBy +
                  NewsSourceRef(
                    source = candidate.source,
                    title = candidate.title,
                    link = candidate.link,
                  ),
            )
        }
      }
    }
    return kept
  }
}
