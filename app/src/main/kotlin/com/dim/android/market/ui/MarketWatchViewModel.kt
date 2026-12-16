package com.dim.android.market.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.data.MarketRepository
import com.dim.android.market.model.CartLineItem
import com.dim.android.market.model.DealHighlight
import com.dim.android.market.model.MarketFilter
import com.dim.android.market.model.MarketFormatting
import com.dim.android.market.model.MarketItem
import com.dim.android.market.model.MarketRowUiModel
import com.dim.android.market.model.MarketSnapshot
import com.dim.android.market.model.PriceVerdict
import com.dim.android.market.model.ProduceCategory
import com.dim.android.market.model.ProduceUnit
import com.dim.android.market.model.QuizRound
import com.dim.android.market.model.SeasonId
import com.dim.android.market.model.TrendDirection
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class QuizState(
  val rounds: List<QuizRound> = MarketCatalog.generateRandomQuizRounds(MarketCatalog.baselineItems),
  val roundIndex: Int = 0,
  val guessBdt: Int = 60,
  val revealed: Boolean = false,
  val scores: List<Int> = emptyList(),
  val finished: Boolean = false,
)

@Immutable
data class FairPriceCheckerState(
  val selectedItemId: String = "potato",
  val quantity: Double = 1.0,
  val paidInput: String = "",
  val verdict: PriceVerdict? = null,
)

@Immutable
data class MarketWatchUiState(
  val allItems: List<MarketItem> = MarketCatalog.baselineItems,
  val filteredRows: List<MarketRowUiModel> = emptyList(),
  val deals: List<DealHighlight> = emptyList(),
  val searchQuery: String = "",
  val selectedFilter: MarketFilter = MarketFilter.ALL,
  val cartQuantities: Map<String, Double> = emptyMap(),
  val cartLines: List<CartLineItem> = emptyList(),
  val cartMinTotal: Int = 0,
  val cartMaxTotal: Int = 0,
  val carryCashTotal: Int = 0,
  val isRefreshing: Boolean = false,
  val isOffline: Boolean = false,
  val lastUpdatedLabel: String = "Report ${MarketCatalog.BASELINE_UPDATED_DATE}",
  val sourceLabel: String = "TCB Baseline & Dhaka Retail Estimates",
  val syncStatusMessage: String? = null,
  val selectedSeason: SeasonId = MarketCatalog.currentDhakaSeason(),
  val currentSeason: SeasonId = MarketCatalog.currentDhakaSeason(),
  val checker: FairPriceCheckerState = FairPriceCheckerState(),
  val quiz: QuizState = QuizState(),
)

private data class MarketInteractionState(
  val searchQuery: String = "",
  val selectedFilter: MarketFilter = MarketFilter.ALL,
  val isRefreshing: Boolean = false,
  val isOffline: Boolean = false,
  val syncStatusMessage: String? = null,
  val selectedSeason: SeasonId = MarketCatalog.currentDhakaSeason(),
  val checker: FairPriceCheckerState = FairPriceCheckerState(),
  val quiz: QuizState = QuizState(),
)

class MarketWatchViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = MarketRepository(application.applicationContext)
  private val interaction =
    MutableStateFlow(MarketInteractionState(isOffline = !repository.isNetworkAvailable()))
  private val cartState = MutableStateFlow<Map<String, Double>>(emptyMap())

  val uiState: StateFlow<MarketWatchUiState> =
    combine(
      repository.snapshotFlow,
      repository.cartFlow,
      interaction,
    ) { snapshot, persistedCart, ui ->
      cartState.value = persistedCart
      buildUiState(snapshot, persistedCart, ui)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue =
        buildUiState(
          snapshot = MarketSnapshot(updatedDate = MarketCatalog.BASELINE_UPDATED_DATE),
          cart = emptyMap(),
          ui = interaction.value,
        ),
    )

  fun onSearchQueryChanged(query: String) {
    interaction.value = interaction.value.copy(searchQuery = query)
  }

  fun onFilterSelected(filter: MarketFilter) {
    interaction.value = interaction.value.copy(selectedFilter = filter)
  }

  fun onSeasonSelected(season: SeasonId) {
    interaction.value = interaction.value.copy(selectedSeason = season)
  }

  fun refreshPrices(onResultMessage: ((String) -> Unit)? = null) {
    if (interaction.value.isRefreshing) return
    val online = repository.isNetworkAvailable()
    if (!online) {
      val msg = "Offline mode: showing cached prices"
      interaction.value = interaction.value.copy(isOffline = true, syncStatusMessage = msg)
      onResultMessage?.invoke(msg)
      return
    }
    interaction.value =
      interaction.value.copy(isRefreshing = true, isOffline = false, syncStatusMessage = null)
    viewModelScope.launch {
      val result = repository.refreshPrices()
      result
        .onSuccess { snap ->
          val msg = "Updated ${snap.items.size} live TCB prices (${snap.updatedDate})"
          interaction.value =
            interaction.value.copy(
              isRefreshing = false,
              isOffline = false,
              syncStatusMessage = msg,
            )
          onResultMessage?.invoke(msg)
        }
        .onFailure { err ->
          val msg = "Using cached prices (TCB refresh unavailable: ${err.message ?: "network error"})"
          interaction.value =
            interaction.value.copy(
              isRefreshing = false,
              isOffline = !repository.isNetworkAvailable(),
              syncStatusMessage = "Using cached prices (TCB refresh unavailable)",
            )
          onResultMessage?.invoke(msg)
        }
    }
  }

  fun addToCart(itemId: String) {
    val item = uiState.value.allItems.find { it.id == itemId } ?: return
    if (!item.isAvailable) return
    val current = cartState.value.toMutableMap()
    val existing = current[itemId] ?: 0.0
    val next = if (existing <= 0.0) item.unit.defaultAddQty else existing + item.unit.stepQty
    current[itemId] = next
    persistCart(current)
  }

  fun decrementCart(itemId: String) {
    val item = uiState.value.allItems.find { it.id == itemId } ?: return
    val current = cartState.value.toMutableMap()
    val existing = current[itemId] ?: return
    val next = existing - item.unit.stepQty
    if (next <= 0.001) {
      current.remove(itemId)
    } else {
      current[itemId] = next
    }
    persistCart(current)
  }

  fun setCartQuantity(itemId: String, quantity: Double) {
    val item = uiState.value.allItems.find { it.id == itemId } ?: return
    if (!item.isAvailable) return
    val current = cartState.value.toMutableMap()
    if (quantity <= 0.0) {
      current.remove(itemId)
    } else {
      current[itemId] = quantity
    }
    persistCart(current)
  }

  fun removeFromCart(itemId: String) {
    val current = cartState.value.toMutableMap()
    current.remove(itemId)
    persistCart(current)
  }

  fun clearCart() {
    persistCart(emptyMap())
  }

  fun buildShareableListText(): String {
    val state = uiState.value
    if (state.cartLines.isEmpty()) return ""
    val lines =
      state.cartLines.joinToString("\n") { line ->
        "- ${line.item.englishName} (${MarketFormatting.formatQuantity(line.item.unit, line.quantity)}): ${line.formattedSubtotal()}"
      }
    val expected = MarketFormatting.formatBdtRange(state.cartMinTotal, state.cartMaxTotal)
    return "Market Watch Shopping List\n$lines\n\nExpected Total: $expected\nRecommended Cash to Carry: ৳${state.carryCashTotal}"
  }

  fun selectCheckerItem(itemId: String) {
    val item = uiState.value.allItems.find { it.id == itemId } ?: return
    val defaultQty = if (item.unit == ProduceUnit.KG) 1.0 else 1.0
    interaction.value =
      interaction.value.copy(
        checker =
          interaction.value.checker.copy(
            selectedItemId = itemId,
            quantity = defaultQty,
            verdict = null,
          ),
      )
  }

  fun setCheckerQuantity(quantity: Double) {
    interaction.value =
      interaction.value.copy(
        checker = interaction.value.checker.copy(quantity = max(0.05, quantity), verdict = null),
      )
  }

  fun setCheckerPaidInput(input: String) {
    val filtered = input.filter { it.isDigit() }.take(5)
    interaction.value =
      interaction.value.copy(
        checker = interaction.value.checker.copy(paidInput = filtered, verdict = null),
      )
  }

  fun evaluateCheckerVerdict() {
    val state = uiState.value
    val checker = state.checker
    val paid = checker.paidInput.toIntOrNull() ?: return
    if (paid <= 0) return
    val item = state.allItems.find { it.id == checker.selectedItemId } ?: return
    val qty =
      if (item.unit == ProduceUnit.KG) checker.quantity else max(1.0, checker.quantity.roundToInt().toDouble())
    val lo = (item.minPrice * qty).roundToInt()
    val hi = (item.maxPrice * qty).roundToInt()
    val verdict = MarketFormatting.evaluateFairPrice(paid, lo, hi)
    interaction.value = interaction.value.copy(checker = checker.copy(verdict = verdict))
  }

  fun setQuizGuess(guess: Int) {
    interaction.value =
      interaction.value.copy(quiz = interaction.value.quiz.copy(guessBdt = guess, revealed = false))
  }

  fun revealQuizRound() {
    interaction.value = interaction.value.copy(quiz = interaction.value.quiz.copy(revealed = true))
  }

  fun nextQuizRound() {
    val q = interaction.value.quiz
    val rounds = q.rounds.ifEmpty { MarketCatalog.generateRandomQuizRounds(uiState.value.allItems) }
    val round = rounds.getOrNull(q.roundIndex) ?: return
    val item = uiState.value.allItems.find { it.id == round.itemId } ?: return
    val lo = (item.minPrice * round.quantity).roundToInt()
    val hi = (item.maxPrice * round.quantity).roundToInt()
    val score = computeQuizAccuracy(q.guessBdt, lo, hi)
    val updatedScores = q.scores + score
    val isLast = q.roundIndex >= rounds.lastIndex
    val nextGuess =
      if (isLast) {
        q.guessBdt
      } else {
        val nextRound = rounds[q.roundIndex + 1]
        defaultGuessFor(nextRound, uiState.value.allItems)
      }
    interaction.value =
      interaction.value.copy(
        quiz =
          if (isLast) {
            q.copy(rounds = rounds, scores = updatedScores, revealed = false, finished = true)
          } else {
            q.copy(
              rounds = rounds,
              roundIndex = q.roundIndex + 1,
              guessBdt = nextGuess,
              revealed = false,
              scores = updatedScores,
            )
          },
      )
  }

  fun restartQuiz() {
    val prevIds = interaction.value.quiz.rounds.map { it.itemId }.toSet()
    val freshRounds =
      MarketCatalog.generateRandomQuizRounds(
        items = uiState.value.allItems,
        count = 5,
        excludeIds = prevIds,
      )
    val initialGuess = freshRounds.firstOrNull()?.let { defaultGuessFor(it, uiState.value.allItems) } ?: 60
    interaction.value =
      interaction.value.copy(
        quiz = QuizState(rounds = freshRounds, roundIndex = 0, guessBdt = initialGuess),
      )
  }

  private fun defaultGuessFor(round: QuizRound, items: List<MarketItem>): Int {
    val item = items.find { it.id == round.itemId } ?: return 60
    val hi = (item.maxPrice * round.quantity).roundToInt()
    val sliderMax = max(250, ((hi * 1.75) / 50.0).roundToInt() * 50)
    return ((sliderMax * 0.35) / 5.0).roundToInt() * 5
  }

  private fun persistCart(cart: Map<String, Double>) {
    cartState.value = cart
    viewModelScope.launch { repository.saveCart(cart) }
  }

  private fun buildUiState(
    snapshot: MarketSnapshot,
    cart: Map<String, Double>,
    ui: MarketInteractionState,
  ): MarketWatchUiState {
    val today = LocalDate.now(MarketCatalog.DHAKA_ZONE)
    val mergedItems = MarketCatalog.mergeWithOverrides(snapshot.items)
    val byId = mergedItems.associateBy { it.id }

    val query = ui.searchQuery.trim().lowercase(Locale.US)
    val filteredRows =
      mergedItems
        .filter { item ->
          val matchesCategory =
            when (ui.selectedFilter) {
              MarketFilter.ALL -> true
              MarketFilter.IN_SEASON -> item.inSeason
              MarketFilter.VEGETABLES -> item.category == ProduceCategory.VEGETABLES
              MarketFilter.LEAFY_GREENS -> item.category == ProduceCategory.LEAFY_GREENS
              MarketFilter.FRUITS -> item.category == ProduceCategory.FRUITS
              MarketFilter.SPICES -> item.category == ProduceCategory.SPICES
              MarketFilter.MEAT_FISH -> item.category == ProduceCategory.MEAT_FISH
            }
          val matchesQuery =
            query.isEmpty() ||
              item.englishName.lowercase(Locale.US).contains(query) ||
              item.category.label.lowercase(Locale.US).contains(query) ||
              item.searchAliases.any { it.lowercase(Locale.US).contains(query) }
          matchesCategory && matchesQuery
        }
        .map { item ->
          val qty = cart[item.id] ?: 0.0
          MarketRowUiModel(
            item = item,
            freshness = MarketCatalog.freshnessBadge(item.reportDate, today),
            weekTrend = MarketFormatting.computeTrend(item, item.weekRange, "last week"),
            qtyInCart = qty,
            formattedCartQty = if (qty > 0.0) MarketFormatting.formatQuantity(item.unit, qty) else "",
          )
        }

    val deals = buildDealHighlights(mergedItems)

    var minTotal = 0
    var maxTotal = 0
    val cartLines =
      cart.entries.mapNotNull { (id, qty) ->
        val item = byId[id] ?: return@mapNotNull null
        if (!item.isAvailable || qty <= 0.0) return@mapNotNull null
        val lo = (item.minPrice * qty).roundToInt()
        val hi = (item.maxPrice * qty).roundToInt()
        minTotal += lo
        maxTotal += hi
        CartLineItem(item = item, quantity = qty, minSubtotal = lo, maxSubtotal = hi)
      }

    val carry = MarketFormatting.computeCarryCash(maxTotal)
    val updatedLabel = formatUpdatedLabel(snapshot)

    return MarketWatchUiState(
      allItems = mergedItems,
      filteredRows = filteredRows,
      deals = deals,
      searchQuery = ui.searchQuery,
      selectedFilter = ui.selectedFilter,
      cartQuantities = cart,
      cartLines = cartLines,
      cartMinTotal = minTotal,
      cartMaxTotal = maxTotal,
      carryCashTotal = carry,
      isRefreshing = ui.isRefreshing,
      isOffline = ui.isOffline,
      lastUpdatedLabel = updatedLabel,
      sourceLabel = snapshot.sourceLabel,
      syncStatusMessage = ui.syncStatusMessage,
      selectedSeason = ui.selectedSeason,
      currentSeason = MarketCatalog.currentDhakaSeason(today),
      checker = ui.checker,
      quiz = ui.quiz,
    )
  }

  private fun buildDealHighlights(items: List<MarketItem>): List<DealHighlight> {
    val drops =
      items
        .mapNotNull { item ->
          val trend = MarketFormatting.computeTrend(item, item.monthRange, "last month")
          if (trend != null && trend.direction == TrendDirection.DOWN) item to trend else null
        }
        .sortedBy { it.second.percent }
        .take(5)
        .map { (item, trend) ->
          DealHighlight(
            item = item,
            tag = "↓ ${abs(trend.percent)}%",
            note = "Last month ${item.monthRange?.formatBdt().orEmpty()}",
            isPriceDrop = true,
          )
        }

    val usedIds = drops.map { it.item.id }.toSet()
    val seasonalFill =
      items
        .filter { it.inSeason && it.isAvailable && it.unit == ProduceUnit.KG && it.id !in usedIds }
        .sortedBy { it.minPrice }
        .take(max(0, 5 - drops.size))
        .map { item ->
          DealHighlight(
            item = item,
            tag = "In Season",
            note = "Seasonal peak value",
            isPriceDrop = false,
          )
        }

    return drops + seasonalFill
  }

  private fun formatUpdatedLabel(snapshot: MarketSnapshot): String {
    return if (snapshot.lastSyncedEpochMs > 0L) {
      val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
      "Synced ${fmt.format(Date(snapshot.lastSyncedEpochMs))}"
    } else {
      "Report ${snapshot.updatedDate.ifBlank { MarketCatalog.BASELINE_UPDATED_DATE }}"
    }
  }

  companion object {
    fun computeQuizAccuracy(guess: Int, expectedMin: Int, expectedMax: Int): Int {
      if (guess in expectedMin..expectedMax) return 100
      val mid = max(1.0, (expectedMin + expectedMax) / 2.0)
      val delta = if (guess > expectedMax) guess - expectedMax else expectedMin - guess
      return max(0, (100.0 - (delta / mid) * 100.0).roundToInt())
    }
  }
}
