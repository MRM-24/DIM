package com.dim.android.market

import com.dim.android.market.data.BanglaMarketTranslator
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.data.MarketPriceFetcher
import com.dim.android.market.data.XlsxSheetParser
import com.dim.android.market.model.MarketFormatting
import com.dim.android.market.model.PriceRange
import com.dim.android.market.model.ProduceUnit
import com.dim.android.market.model.SeasonId
import com.dim.android.market.model.TrendDirection
import com.dim.android.market.model.VerdictSeverity
import com.dim.android.market.ui.MarketWatchViewModel
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketCoreTest {

  @Test
  fun banglaDigitsAndCommodityMatchingTranslateCleanly() {
    assertEquals("50-65", BanglaMarketTranslator.toLatinDigits("৫০-৬৫"))
    assertEquals("potato", BanglaMarketTranslator.matchCatalogItemId("আলু (সাদা)"))
    assertEquals("onion", BanglaMarketTranslator.matchCatalogItemId("পেঁয়াজ (দেশি)"))
    assertNull(BanglaMarketTranslator.matchCatalogItemId("পেঁয়াজ (আমদানি)"))
    assertEquals("green_chilli", BanglaMarketTranslator.matchCatalogItemId("কাঁচা মরিচ"))
    assertNull(BanglaMarketTranslator.matchCatalogItemId("শুকনা মরিচ"))
    assertEquals("brinjal", BanglaMarketTranslator.matchCatalogItemId("লম্বা বেগুন"))
  }

  @Test
  fun sweetPotatoMatchesSweetPotatoNotRegularPotato() {
    assertEquals("sweet_potato", BanglaMarketTranslator.matchCatalogItemId("মিষ্টি আলু"))
    assertEquals("new_potato", BanglaMarketTranslator.matchCatalogItemId("নতুন আলু"))
  }

  @Test
  fun formattingAndCarryCashCalculationsAreAccurate() {
    assertEquals("250 g", MarketFormatting.formatQuantity(ProduceUnit.KG, 0.25))
    assertEquals("1.5 kg", MarketFormatting.formatQuantity(ProduceUnit.KG, 1.5))
    assertEquals("1 piece", MarketFormatting.formatQuantity(ProduceUnit.PIECE, 1.0))
    assertEquals("2 bundles", MarketFormatting.formatQuantity(ProduceUnit.BUNDLE, 2.0))
    assertEquals("300 g", MarketFormatting.formatQuantity(ProduceUnit.GRAM_100, 3.0))
    assertEquals("৳50–65", MarketFormatting.formatBdtRange(50, 65))
    assertEquals("৳40", MarketFormatting.formatBdtRange(40, 40))
    assertEquals(150, MarketFormatting.computeCarryCash(120))
    assertEquals(0, MarketFormatting.computeCarryCash(0))
  }

  @Test
  fun fairPriceVerdictClassifiesAllRanges() {
    assertEquals(VerdictSeverity.GREAT_DEAL, MarketFormatting.evaluateFairPrice(40, 50, 65).severity)
    assertEquals(VerdictSeverity.FAIR, MarketFormatting.evaluateFairPrice(65, 50, 65).severity)
    assertEquals(VerdictSeverity.SLIGHTLY_HIGH, MarketFormatting.evaluateFairPrice(75, 50, 65).severity)
    assertEquals(VerdictSeverity.OVERPAID, MarketFormatting.evaluateFairPrice(95, 50, 65).severity)
  }

  @Test
  fun trendAndQuizAccuracyCalculationsWork() {
    val onion = MarketCatalog.baselineItems.first { it.id == "onion" }
    val trend = MarketFormatting.computeTrend(onion, PriceRange(45, 55), "last week")
    assertEquals(TrendDirection.UP, trend?.direction)
    assertEquals(8, trend?.diffBdt)
    assertEquals(100, MarketWatchViewModel.computeQuizAccuracy(55, 50, 65))
    assertTrue(MarketWatchViewModel.computeQuizAccuracy(120, 50, 65) < 50)
  }

  @Test
  fun dhakaSeasonResolutionCoversCalendarBoundaries() {
    assertEquals(SeasonId.WINTER, MarketCatalog.currentDhakaSeason(LocalDate.of(2026, 12, 20)))
    assertEquals(SeasonId.LATE_AUTUMN, MarketCatalog.currentDhakaSeason(LocalDate.of(2026, 12, 11)))
    assertEquals(SeasonId.SUMMER, MarketCatalog.currentDhakaSeason(LocalDate.of(2026, 5, 1)))
    assertEquals(SeasonId.SPRING, MarketCatalog.currentDhakaSeason(LocalDate.of(2026, 3, 1)))
  }

  @Test
  fun sanityCheckRejectsExtremeOvernightSpikes() {
    val fetcher = MarketPriceFetcher()
    assertTrue(fetcher.isSanePriceRange(PriceRange(50, 65), PriceRange(55, 70)))
    assertFalse(fetcher.isSanePriceRange(PriceRange(50, 65), PriceRange(250, 300)))
    assertFalse(fetcher.isSanePriceRange(null, PriceRange(20, 90)))
  }

  @Test
  fun nativeXlsxParserExtractsSharedStringsAndNumbers() {
    val sharedStrings =
      """<?xml version="1.0" encoding="UTF-8"?>
      <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
        <si><t>আলু</t></si>
        <si><t>২৫-৩০</t></si>
      </sst>"""
    val sheet =
      """<?xml version="1.0" encoding="UTF-8"?>
      <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
        <sheetData>
          <row r="1">
            <c r="A1" t="s"><v>0</v></c>
            <c r="B1" t="s"><v>1</v></c>
          </row>
        </sheetData>
      </worksheet>"""

    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
      zos.write(sharedStrings.toByteArray(Charsets.UTF_8))
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
      zos.write(sheet.toByteArray(Charsets.UTF_8))
      zos.closeEntry()
    }

    val rows = XlsxSheetParser.parseAllRows(baos.toByteArray())
    assertEquals(1, rows.size)
    assertEquals("আলু", rows[0][0])
    assertEquals(listOf(25.0, 30.0), BanglaMarketTranslator.extractNumbers(listOf(rows[0][1])))
  }
}
