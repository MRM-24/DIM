package com.dim.android

import com.dim.android.news.data.NewsDeduplicator
import com.dim.android.news.data.NewsFeedFetcher
import com.dim.android.news.model.CurrencySnapshot
import com.dim.android.news.model.NewsArticle
import com.dim.android.news.model.NewsCatalog
import com.dim.android.notes.ui.NotesViewModel
import com.dim.android.radar.data.RadarCatalog
import com.dim.android.radar.data.RadarFetcher
import com.dim.android.radar.model.RadarFormatting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewModulesUnitTest {

  @Test
  fun notesChecklistConversionStripsBulletsAndEmptyLines() {
    val items = NotesViewModel.linesToChecklist("• Buy rice\n- Call doctor\n\n* Finish report")
    assertEquals(3, items.size)
    assertEquals("Buy rice", items[0].text)
    assertEquals("Call doctor", items[1].text)
    assertEquals("Finish report", items[2].text)
  }

  @Test
  fun newsDeduplicatorClustersDuplicateStoriesAndKeepsAlternateSource() {
    val a =
      NewsArticle(
        id = "1",
        title = "Microsoft cloud outage disrupts airlines worldwide",
        summary = "Global carriers report delays after cloud platform disruption.",
        link = "https://example.com/a",
        source = "BBC News",
        section = "World",
        publishedAtMs = 2000L,
      )
    val b =
      NewsArticle(
        id = "2",
        title = "Global airlines hit by Microsoft cloud outage",
        summary = "Major airports face flight cancellations during cloud outage.",
        link = "https://example.com/b",
        source = "Al Jazeera",
        section = "World",
        publishedAtMs = 1500L,
      )
    val c =
      NewsArticle(
        id = "3",
        title = "Bangladesh cricket team announces squad for Asia tour",
        summary = "Selectors name 15-player roster ahead of series.",
        link = "https://example.com/c",
        source = "The Daily Star",
        section = "Sport",
        publishedAtMs = 1000L,
      )

    val merged = NewsDeduplicator.deduplicate(listOf(a, b, c))
    assertEquals(2, merged.size)
    assertEquals(1, merged[0].alsoReportedBy.size)
    assertEquals("Al Jazeera", merged[0].alsoReportedBy[0].source)
  }

  @Test
  fun newsHtmlCleanerAndCurrencyConversionWork() {
    assertEquals("Hello & welcome", NewsFeedFetcher.cleanHtml("<p>Hello &amp; <b>welcome</b></p>"))
    val fx = CurrencySnapshot()
    val bdt = fx.convert(10.0, "USD", "BDT")
    assertTrue("Expected positive BDT conversion", bdt > 1000.0)
    assertEquals(4, NewsCatalog.factsForToday().size)
  }

  @Test
  fun radarAreaInferenceAndFormattingWork() {
    assertEquals("ai", RadarFetcher.inferArea("Local LLM inference engine", listOf("llm"), "C++"))
    assertEquals("mobile", RadarFetcher.inferArea("Android toolkit", listOf("android"), "Kotlin"))
    assertEquals("148k", RadarFormatting.compactCount(148000))
    assertEquals("1.5k", RadarFormatting.compactCount(1500))
    assertTrue(RadarCatalog.BASELINE_REPOS.size >= 30)
  }
}
