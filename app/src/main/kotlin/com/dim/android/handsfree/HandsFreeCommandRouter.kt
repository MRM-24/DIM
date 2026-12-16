package com.dim.android.handsfree

import android.content.Context
import com.dim.android.expense.ExpensePriceVerdict
import com.dim.android.expense.ExpenseRepository
import com.dim.android.expense.VoiceExpenseParser
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.data.MarketRepository
import com.dim.android.news.data.NewsRepository
import com.dim.android.notes.data.NotesRepository
import com.dim.android.notes.model.NoteColorTag
import com.dim.android.notes.model.NoteItem
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

data class CommandExecutionResult(
  val recognizedText: String,
  val spokenResponse: String,
  val uiSummary: String,
  val actionType: String,
)

/**
 * 100% local on-device intent router for Push-to-Talk Neckband Command Mode.
 * Executes expense logging, bazaar price lookups, FX conversions, quick notes,
 * and commute brief playback without sending personal data to any external server.
 */
object HandsFreeCommandRouter {
  private val FX_TO_BDT_REGEX =
    Regex("(\\d+(?:\\.\\d+)?)\\s*(?:usd|us\\s*dollars?|dollars?|bucks?)(?:\\s+(?:in|to)\\s+(?:bdt|taka|tk))?", RegexOption.IGNORE_CASE)
  private val FX_FROM_BDT_REGEX =
    Regex("(\\d+(?:\\.\\d+)?)\\s*(?:bdt|taka|tk)\\s+(?:in|to)\\s+(?:usd|us\\s*dollars?|dollars?)", RegexOption.IGNORE_CASE)
  private val NOTE_PREFIX_REGEX =
    Regex("^(?:take\\s+a\\s+note|new\\s+note|save\\s+note|note|remind\\s+me(?:\\s+to)?)[:\\s]+(.+)$", RegexOption.IGNORE_CASE)
  private val PRICE_QUERY_REGEX =
    Regex("(?:price\\s+of|how\\s+much\\s+is|rate\\s+of|dam\\s+koto|koto\\s+taka)\\s+(.+)|(.+?)\\s+(?:price|rate|dam\\s+koto)$", RegexOption.IGNORE_CASE)

  suspend fun execute(context: Context, utterance: String): CommandExecutionResult {
    val clean = utterance.trim()
    if (clean.isEmpty()) {
      return CommandExecutionResult(
        recognizedText = "",
        spokenResponse = "I didn't catch that. Press again to try.",
        uiSummary = "No speech detected",
        actionType = "empty",
      )
    }

    val low = clean.lowercase(Locale.US)

    // 1. Commute Audio Brief
    if (
      low.contains("play brief") ||
      low.contains("commute brief") ||
      low.contains("daily brief") ||
      low.contains("read news") ||
      low.contains("read the news")
    ) {
      val newsRepo = NewsRepository(context)
      val bundle = newsRepo.cacheFlow.first()
      val usd = bundle.currencySnapshot.convert(1.0, "USD", "BDT")
      val sb = StringBuilder("Dim Dhaka Daily Brief. ")
      if (usd > 0.0) {
        sb.append("One US dollar is ${String.format(Locale.US, "%.1f", usd)} taka. ")
      }
      val headlines = bundle.articles.take(4)
      if (headlines.isNotEmpty()) {
        sb.append("Top headlines: ")
        headlines.forEach { a -> sb.append("${a.title}. ") }
      } else {
        sb.append("Open Daily Brief once to refresh today's headlines.")
      }
      val spoken = sb.toString().replace(Regex("\\bDIM\\b"), "Dim")
      return CommandExecutionResult(
        recognizedText = clean,
        spokenResponse = spoken,
        uiSummary = "Played Commute Audio Brief (${headlines.size} headlines)",
        actionType = "commute_brief",
      )
    }

    // 2. Quick Voice Note
    val noteMatch = NOTE_PREFIX_REGEX.find(clean)
    if (noteMatch != null) {
      val body = noteMatch.groupValues[1].trim()
      if (body.isNotEmpty()) {
        val notesRepo = NotesRepository(context)
        val existing = notesRepo.notesFlow.first()
        val now = System.currentTimeMillis()
        val title = body.split(" ").take(5).joinToString(" ").replaceFirstChar { it.uppercase() }
        val newNote =
          NoteItem(
            id = UUID.randomUUID().toString(),
            title = title,
            content = body,
            colorTag = NoteColorTag.GOLD,
            category = "Voice Note",
            createdAtMs = now,
            updatedAtMs = now,
            sourceLabel = "Neckband Command",
          )
        notesRepo.saveNotes(listOf(newNote) + existing)
        return CommandExecutionResult(
          recognizedText = clean,
          spokenResponse = "Saved note: $title.",
          uiSummary = "Saved note: $title",
          actionType = "note",
        )
      }
    }

    // 3. Today's / Monthly Spending Check
    if (
      low.contains("how much did i spend") ||
      low.contains("today's spending") ||
      low.contains("todays spending") ||
      low.contains("today's expense") ||
      low.contains("monthly spending") ||
      low.contains("total expense") ||
      low.contains("khoroch koto")
    ) {
      val expenseRepo = ExpenseRepository(context)
      val (today, month) = expenseRepo.currentTotals()
      val spoken = "Today you spent ${today.roundToInt()} taka. This month's total is ${month.roundToInt()} taka."
      return CommandExecutionResult(
        recognizedText = clean,
        spokenResponse = spoken,
        uiSummary = "Today: ৳${today.roundToInt()} · Month: ৳${month.roundToInt()}",
        actionType = "spend_summary",
      )
    }

    // 4. FX Currency Conversion (USD <-> BDT)
    val toBdtMatch = FX_TO_BDT_REGEX.find(clean)
    val fromBdtMatch = FX_FROM_BDT_REGEX.find(clean)
    if (toBdtMatch != null || fromBdtMatch != null || low.contains("dollar rate")) {
      val newsRepo = NewsRepository(context)
      val fx = newsRepo.cacheFlow.first().currencySnapshot
      val rate = fx.convert(1.0, "USD", "BDT").takeIf { it > 0.0 } ?: 121.5
      return when {
        toBdtMatch != null -> {
          val usd = toBdtMatch.groupValues[1].toDoubleOrNull() ?: 1.0
          val bdt = (usd * rate).roundToInt()
          val usdStr = if (usd == usd.toLong().toDouble()) usd.toLong().toString() else String.format(Locale.US, "%.2f", usd)
          CommandExecutionResult(
            recognizedText = clean,
            spokenResponse = "$usdStr US dollars is about $bdt taka.",
            uiSummary = "$$usdStr ≈ ৳$bdt",
            actionType = "fx",
          )
        }
        fromBdtMatch != null -> {
          val bdt = fromBdtMatch.groupValues[1].toDoubleOrNull() ?: 100.0
          val usd = bdt / rate
          val bdtStr = bdt.roundToInt().toString()
          val usdStr = String.format(Locale.US, "%.2f", usd)
          CommandExecutionResult(
            recognizedText = clean,
            spokenResponse = "$bdtStr taka is about $usdStr US dollars.",
            uiSummary = "৳$bdtStr ≈ $$usdStr",
            actionType = "fx",
          )
        }
        else -> {
          val rStr = String.format(Locale.US, "%.1f", rate)
          CommandExecutionResult(
            recognizedText = clean,
            spokenResponse = "Today's exchange rate is $rStr taka per US dollar.",
            uiSummary = "1 USD ≈ ৳$rStr",
            actionType = "fx",
          )
        }
      }
    }

    // 5. Bazaar Price Lookup ("egg price", "alu dam koto", "how much is beef")
    val priceMatch = PRICE_QUERY_REGEX.find(clean)
    if (priceMatch != null) {
      val queryItem = (priceMatch.groupValues[1].ifBlank { priceMatch.groupValues[2] }).trim()
      val marketRepo = MarketRepository(context)
      val snap = marketRepo.snapshotFlow.first()
      val merged = MarketCatalog.mergeWithOverrides(snap.items)
      val item = VoiceExpenseParser.findMarketMatch(queryItem, merged)
      if (item != null) {
        val spoken =
          "${item.englishName} is ${item.minPrice} to ${item.maxPrice} taka per ${item.unit.shortLabel} in Dhaka."
        return CommandExecutionResult(
          recognizedText = clean,
          spokenResponse = spoken,
          uiSummary = "${item.englishName}: ৳${item.minPrice}–৳${item.maxPrice}/${item.unit.shortLabel}",
          actionType = "market_price",
        )
      }
    }

    // 6. Voice-to-Bazaar & Daily BDT Expense Logging ("2 kg alu 110, rickshaw 60")
    val marketRepo = MarketRepository(context)
    val snap = marketRepo.snapshotFlow.first()
    val merged = MarketCatalog.mergeWithOverrides(snap.items)
    val parsed = VoiceExpenseParser.parse(clean, merged)
    if (parsed.entries.isNotEmpty()) {
      val expenseRepo = ExpenseRepository(context)
      expenseRepo.addEntries(parsed.entries)

      // Auto-decrement matched items from Market Watch shopping list
      if (parsed.matchedCartIdsToDecrement.isNotEmpty()) {
        val currentCart = marketRepo.cartFlow.first().toMutableMap()
        var cartChanged = false
        for ((itemId, boughtQty) in parsed.matchedCartIdsToDecrement) {
          val existingQty = currentCart[itemId] ?: continue
          val remaining = existingQty - boughtQty
          if (remaining <= 0.05) {
            currentCart.remove(itemId)
          } else {
            currentCart[itemId] = remaining
          }
          cartChanged = true
        }
        if (cartChanged) {
          marketRepo.saveCart(currentCart)
        }
      }

      val totalBdt = parsed.entries.sumOf { it.amountBdt }.roundToInt()
      val verdictNote =
        parsed.entries.firstOrNull { it.priceVerdict != ExpensePriceVerdict.NONE }?.let { e ->
          when (e.priceVerdict) {
            ExpensePriceVerdict.BELOW_MARKET -> " ${e.title} is a good deal below TCB rate."
            ExpensePriceVerdict.ABOVE_MARKET -> " Note: ${e.title} is above TCB rate."
            ExpensePriceVerdict.FAIR -> " ${e.title} is within TCB rate."
            ExpensePriceVerdict.NONE -> ""
          }
        }.orEmpty()

      val countLabel = if (parsed.entries.size == 1) "1 item" else "${parsed.entries.size} items"
      return CommandExecutionResult(
        recognizedText = clean,
        spokenResponse = "Logged $totalBdt taka across $countLabel.$verdictNote",
        uiSummary = "Logged ৳$totalBdt ($countLabel)",
        actionType = "expense",
      )
    }

    // 7. Fallback: Save as a quick voice note so nothing spoken is lost
    val notesRepo = NotesRepository(context)
    val existing = notesRepo.notesFlow.first()
    val now = System.currentTimeMillis()
    val title = clean.split(" ").take(5).joinToString(" ").replaceFirstChar { it.uppercase() }
    notesRepo.saveNotes(
      listOf(
        NoteItem(
          id = UUID.randomUUID().toString(),
          title = title,
          content = clean,
          colorTag = NoteColorTag.DEFAULT,
          category = "Voice Note",
          createdAtMs = now,
          updatedAtMs = now,
          sourceLabel = "Neckband Command",
        ),
      ) + existing,
    )
    return CommandExecutionResult(
      recognizedText = clean,
      spokenResponse = "Saved as a quick note.",
      uiSummary = "Saved note: $title",
      actionType = "note_fallback",
    )
  }
}
