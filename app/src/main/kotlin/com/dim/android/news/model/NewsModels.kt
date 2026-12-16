package com.dim.android.news.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

enum class NewsSection(val label: String, val key: String, val accentHex: Long) {
  ALL("Top", "All", 0xFFD4A024),
  BANGLADESH("Bangladesh", "Bangladesh", 0xFF10B981),
  WORLD("World", "World", 0xFFEF4444),
  TECH("Tech", "Tech", 0xFF3B82F6),
  SPORT("Sport", "Sport", 0xFFF59E0B),
  SAVED("Saved", "Saved", 0xFFA78BFA),
  ;

  fun accentColor(): Color = Color(accentHex)

  companion object {
    fun accentForKey(section: String): Color {
      return entries.firstOrNull { it.key.equals(section, ignoreCase = true) }?.accentColor()
        ?: ALL.accentColor()
    }
  }
}

data class NewsFeedSource(
  val source: String,
  val section: String,
  val url: String,
  val tag: String? = null,
)

@Serializable
data class NewsSourceRef(
  val source: String,
  val title: String,
  val link: String,
)

@Serializable
data class NewsArticle(
  val id: String,
  val title: String,
  val summary: String,
  val link: String,
  val source: String,
  val section: String,
  val publishedAtMs: Long,
  val tag: String? = null,
  val imageUrl: String? = null,
  val alsoReportedBy: List<NewsSourceRef> = emptyList(),
)

@Serializable
data class CurrencySnapshot(
  val updatedAtMs: Long = 0L,
  val ratesPerUsd: Map<String, Double> = DEFAULT_RATES_PER_USD,
) {
  fun convert(amount: Double, fromCode: String, toCode: String): Double {
    val fromRate = ratesPerUsd[fromCode] ?: DEFAULT_RATES_PER_USD[fromCode] ?: 1.0
    val toRate = ratesPerUsd[toCode] ?: DEFAULT_RATES_PER_USD[toCode] ?: 1.0
    if (fromRate <= 0.0) return 0.0
    return (amount / fromRate) * toRate
  }

  companion object {
    val SUPPORTED_CURRENCIES =
      listOf(
        "BDT" to "Bangladeshi Taka",
        "USD" to "US Dollar",
        "EUR" to "Euro",
        "GBP" to "British Pound",
        "INR" to "Indian Rupee",
        "SAR" to "Saudi Riyal",
        "AED" to "UAE Dirham",
        "QAR" to "Qatari Riyal",
        "MYR" to "Malaysian Ringgit",
        "SGD" to "Singapore Dollar",
        "JPY" to "Japanese Yen",
        "AUD" to "Australian Dollar",
        "CAD" to "Canadian Dollar",
      )

    val DEFAULT_RATES_PER_USD =
      mapOf(
        "USD" to 1.0,
        "BDT" to 121.5,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "INR" to 85.4,
        "SAR" to 3.75,
        "AED" to 3.67,
        "QAR" to 3.64,
        "MYR" to 4.42,
        "SGD" to 1.34,
        "JPY" to 153.0,
        "AUD" to 1.54,
        "CAD" to 1.41,
      )
  }
}

data class DailyFact(
  val section: String,
  val headline: String,
  val detail: String,
)

object NewsCatalog {
  val FEEDS: List<NewsFeedSource> =
    listOf(
      NewsFeedSource("The Daily Star", "Bangladesh", "https://www.thedailystar.net/news/bangladesh/rss.xml"),
      NewsFeedSource("The Business Standard", "Bangladesh", "https://www.tbsnews.net/bangladesh/rss.xml"),
      NewsFeedSource("The Business Standard", "Bangladesh", "https://www.tbsnews.net/top-news/rss.xml"),
      NewsFeedSource("Dhaka Tribune", "Bangladesh", "https://www.dhakatribune.com/feed/"),
      NewsFeedSource("BBC News", "World", "https://feeds.bbci.co.uk/news/world/rss.xml"),
      NewsFeedSource("Al Jazeera", "World", "https://www.aljazeera.com/xml/rss/all.xml"),
      NewsFeedSource("The Guardian", "World", "https://www.theguardian.com/world/rss"),
      NewsFeedSource("DW", "World", "https://rss.dw.com/rdf/rss-en-all"),
      NewsFeedSource("BBC Tech", "Tech", "https://feeds.bbci.co.uk/news/technology/rss.xml"),
      NewsFeedSource("The Guardian Tech", "Tech", "https://www.theguardian.com/technology/rss"),
      NewsFeedSource("Ars Technica", "Tech", "https://feeds.arstechnica.com/arstechnica/index"),
      NewsFeedSource("The Daily Star", "Sport", "https://www.thedailystar.net/sports/rss.xml"),
      NewsFeedSource("BBC Sport", "Sport", "https://feeds.bbci.co.uk/sport/cricket/rss.xml", "Cricket"),
      NewsFeedSource("BBC Sport", "Sport", "https://feeds.bbci.co.uk/sport/football/rss.xml", "Football"),
      NewsFeedSource("The Business Standard", "Sport", "https://www.tbsnews.net/sports/rss.xml"),
    )

  val DAILY_FACTS: List<DailyFact> =
    listOf(
      DailyFact("Bangladesh", "The Sundarbans spans over 10,000 sq km", "Roughly 60% of the world's largest contiguous mangrove forest lies in southwestern Bangladesh, shielding coastal districts from cyclone storm surges."),
      DailyFact("Bangladesh", "Dhaka's Jamdani is UNESCO Intangible Heritage", "Handwoven along the Shitalakshya riverbanks for centuries, authentic Jamdani muslin patterns are inserted weft-by-weft without mechanical jacquard cards."),
      DailyFact("Bangladesh", "Over 700 rivers shape the Bengal Delta", "The Padma, Jamuna, and Meghna converge to form the largest river delta on Earth, replenishing fertile alluvial farmland every monsoon."),
      DailyFact("Tech", "ARM chips power over 95% of smartphones", "Originally designed in 1985 for the Acorn Archimedes desktop, the RISC instruction set became the foundation of modern mobile efficiency."),
      DailyFact("Tech", "Submarine cables carry 99% of intercontinental data", "Despite satellite broadband advances, fiber-optic cables resting on the ocean floor handle nearly all global internet traffic at lower latency."),
      DailyFact("Tech", "SQLite is the most widely deployed database engine", "Every Android phone, iOS device, and major browser ships with multiple embedded SQLite databases running silently behind the scenes."),
      DailyFact("World", "Time zones aren't all whole-hour offsets", "Nepal sits at UTC+5:45, India and Sri Lanka use UTC+5:30, and Bangladesh Standard Time sits at UTC+6:00 year-round."),
      DailyFact("World", "Antarctica is technically the largest desert", "Deserts are defined by low precipitation rather than heat; interior Antarctica receives less annual moisture than the Sahara."),
      DailyFact("Science", "Bananas are naturally slightly radioactive", "They contain trace amounts of Potassium-40, though you would need to eat millions at once to approach a harmful radiation dose."),
      DailyFact("Science", "Light takes 8 minutes and 20 seconds from Sun to Earth", "Whenever you look at sunlight on the ground, you are seeing photons emitted from the solar surface over eight minutes earlier."),
      DailyFact("Sport", "Test cricket matches can last up to 30 hours of play", "Spread across five days with 90 overs scheduled per day, Test cricket remains one of the longest continuous formats in international sport."),
      DailyFact("Sport", "A regulation football has 32 classic panels", "The iconic truncated icosahedron design combines 12 regular pentagons and 20 regular hexagons, though modern match balls often use thermally bonded fewer panels."),
    )

  fun factsForToday(nowMs: Long = System.currentTimeMillis(), shuffleStep: Int = 0): List<DailyFact> {
    // Rotate deterministically by Dhaka day (UTC+6) + optional user shuffle step
    val dhakaDay = ((nowMs + 6L * 3600L * 1000L) / 86_400_000L).toInt()
    val start = Math.floorMod((dhakaDay + shuffleStep) * 4, DAILY_FACTS.size)
    return (0 until 4).map { offset -> DAILY_FACTS[(start + offset) % DAILY_FACTS.size] }
  }
}
