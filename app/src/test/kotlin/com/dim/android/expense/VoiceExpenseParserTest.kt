package com.dim.android.expense

import com.dim.android.market.data.MarketCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceExpenseParserTest {
  private val items = MarketCatalog.baselineItems

  @Test
  fun parsesMixedBanglishBazaarAndDailyExpenses() {
    val result =
      VoiceExpenseParser.parse(
        "2 kg alu 110, 1 dozen dim 145, rickshaw 60, cha 40",
        items,
      )
    assertEquals(4, result.entries.size)

    val potato = result.entries[0]
    assertEquals(ExpenseCategory.BAZAAR, potato.category)
    assertEquals(110.0, potato.amountBdt, 0.1)
    assertEquals("2 kg", potato.quantityLabel)
    assertNotNull(potato.matchedMarketItemId)

    val egg = result.entries[1]
    assertEquals(ExpenseCategory.BAZAAR, egg.category)
    assertEquals(145.0, egg.amountBdt, 0.1)

    val rickshaw = result.entries[2]
    assertEquals(ExpenseCategory.TRANSPORT, rickshaw.category)
    assertEquals(60.0, rickshaw.amountBdt, 0.1)

    val tea = result.entries[3]
    assertEquals(ExpenseCategory.FOOD, tea.category)
    assertEquals(40.0, tea.amountBdt, 0.1)

    assertTrue(result.matchedCartIdsToDecrement.isNotEmpty())
  }

  @Test
  fun parsesMultilineBulletedBanglaScriptTranscript() {
    val banglaTranscript =
      """
      - ২ কেজি আলু: ১১০ টাকা
      - চা: ৫০ টাকা
      - রিকশা ভাড়া: ৬০ টাকা
      - অটো ভাড়া: ১০০ টাকা
      - বাস ভাড়া: ১০ টাকা
      - ৪ কেজি পটল: ৩০ টাকা
      - ১০ কেজি মুলা: ২০ টাকা
      """.trimIndent()

    val result = VoiceExpenseParser.parse(banglaTranscript, items)
    assertEquals(7, result.entries.size)
    assertEquals(380.0, result.entries.sumOf { it.amountBdt }, 0.1)

    val potato = result.entries[0]
    assertEquals("Potato", potato.title)
    assertEquals("2 kg", potato.quantityLabel)
    assertEquals(110.0, potato.amountBdt, 0.1)
    assertEquals(ExpenseCategory.BAZAAR, potato.category)
    assertEquals("potato", potato.matchedMarketItemId)

    val tea = result.entries[1]
    assertEquals(50.0, tea.amountBdt, 0.1)
    assertEquals(ExpenseCategory.FOOD, tea.category)

    val rickshaw = result.entries[2]
    assertEquals(60.0, rickshaw.amountBdt, 0.1)
    assertEquals(ExpenseCategory.TRANSPORT, rickshaw.category)

    val auto = result.entries[3]
    assertEquals(100.0, auto.amountBdt, 0.1)
    assertEquals(ExpenseCategory.TRANSPORT, auto.category)

    val bus = result.entries[4]
    assertEquals(10.0, bus.amountBdt, 0.1)
    assertEquals(ExpenseCategory.TRANSPORT, bus.category)

    val potol = result.entries[5]
    assertEquals("Pointed Gourd", potol.title)
    assertEquals("4 kg", potol.quantityLabel)
    assertEquals(30.0, potol.amountBdt, 0.1)
    assertEquals(ExpenseCategory.BAZAAR, potol.category)
    assertEquals("pointed_gourd", potol.matchedMarketItemId)

    val mula = result.entries[6]
    assertEquals("Radish", mula.title)
    assertEquals("10 kg", mula.quantityLabel)
    assertEquals(20.0, mula.amountBdt, 0.1)
    assertEquals(ExpenseCategory.BAZAAR, mula.category)
    assertEquals("radish", mula.matchedMarketItemId)
  }

  @Test
  fun handlesSmartModePunctuationAndCommasBetweenItemAndPrice() {
    val result =
      VoiceExpenseParser.parse(
        "2 kg potato, 110 taka. Rickshaw: 60. Lunch - 150!",
        items,
      )
    assertEquals(3, result.entries.size)
    assertEquals(110.0, result.entries[0].amountBdt, 0.1)
    assertEquals(ExpenseCategory.BAZAAR, result.entries[0].category)
    assertEquals(60.0, result.entries[1].amountBdt, 0.1)
    assertEquals(ExpenseCategory.TRANSPORT, result.entries[1].category)
    assertEquals(150.0, result.entries[2].amountBdt, 0.1)
    assertEquals(ExpenseCategory.FOOD, result.entries[2].category)
  }

  @Test
  fun handlesSpokenNumberWordsAndBengaliDigits() {
    val spoken =
      VoiceExpenseParser.parse(
        "I bought two kg potato for one hundred twenty taka and paid sixty taka for rickshaw.",
        items,
      )
    assertEquals(2, spoken.entries.size)
    assertEquals(120.0, spoken.entries[0].amountBdt, 0.1)
    assertEquals(ExpenseCategory.BAZAAR, spoken.entries[0].category)
    assertEquals(60.0, spoken.entries[1].amountBdt, 0.1)
    assertEquals(ExpenseCategory.TRANSPORT, spoken.entries[1].category)

    val bnDigits = VoiceExpenseParser.parse("2 kg alu ১১০ taka", items)
    assertEquals(1, bnDigits.entries.size)
    assertEquals(110.0, bnDigits.entries[0].amountBdt, 0.1)
  }

  @Test
  fun computesBelowAndAboveMarketVerdicts() {
    val cheap = VoiceExpenseParser.parse("1 kg alu 10 taka.", items).entries.first()
    assertEquals(ExpensePriceVerdict.BELOW_MARKET, cheap.priceVerdict)

    val expensive = VoiceExpenseParser.parse("1 kg alu 500 taka.", items).entries.first()
    assertEquals(ExpensePriceVerdict.ABOVE_MARKET, expensive.priceVerdict)
  }

  @Test
  fun classifiesBillsAndShopping() {
    val result = VoiceExpenseParser.parse("mobile recharge 200 and medicine 350.", items)
    assertEquals(2, result.entries.size)
    assertEquals(ExpenseCategory.BILLS, result.entries[0].category)
    assertEquals(ExpenseCategory.SHOPPING, result.entries[1].category)
  }

  @Test
  fun resolvesDistinctIconsForTransportAndDailyExpenses() {
    val transcript =
      """
      - রিকশা ভাড়া: ৬০ টাকা
      - অটো ভাড়া: ১০০ টাকা
      - বাস ভাড়া: ১০ টাকা
      - ট্রেন ভাড়া: ১৫০ টাকা
      - নৌকা ভাড়া: ৪০ টাকা
      - লঞ্চ ভাড়া: ২০০ টাকা
      - চা: ৫০ টাকা
      - ২ কেজি আলু: ১১০ টাকা
      - সেলুন: ১৫০ টাকা
      - ওষুধ: ৩৫০ টাকা
      - মোবাইল রিচার্জ: ১০০ টাকা
      """.trimIndent()

    val entries = VoiceExpenseParser.parse(transcript, items).entries
    assertEquals(11, entries.size)
    assertEquals(ExpenseIconResolver.DESI_RICKSHAW_TOKEN, ExpenseIconResolver.resolve(entries[0]))
    assertEquals("🛺", ExpenseIconResolver.resolve(entries[1]))
    assertEquals("🚌", ExpenseIconResolver.resolve(entries[2]))
    assertEquals("🚆", ExpenseIconResolver.resolve(entries[3]))
    assertEquals("🚣", ExpenseIconResolver.resolve(entries[4]))
    assertEquals("⛴️", ExpenseIconResolver.resolve(entries[5]))
    assertEquals("🍵", ExpenseIconResolver.resolve(entries[6]))
    assertEquals("🥔", ExpenseIconResolver.resolve(entries[7]))
    assertEquals("💈", ExpenseIconResolver.resolve(entries[8]))
    assertEquals("💊", ExpenseIconResolver.resolve(entries[9]))
    assertEquals("📱", ExpenseIconResolver.resolve(entries[10]))
  }
}
