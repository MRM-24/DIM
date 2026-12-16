package com.dim.android.market.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ProduceCategory(
  val id: String,
  val label: String,
) {
  VEGETABLES("veg", "Vegetables"),
  LEAFY_GREENS("leaf", "Leafy Greens"),
  FRUITS("fruit", "Fruits"),
  SPICES("spice", "Spices & Herbs"),
  MEAT_FISH("meat_fish", "Fish & Meat"),
}

@Serializable
enum class ProduceUnit(
  val code: String,
  val perLabel: String,
  val shortLabel: String,
  val defaultAddQty: Double,
  val stepQty: Double,
) {
  KG("kg", "per kg", "kg", 0.5, 0.25),
  PIECE("piece", "per piece", "pc", 1.0, 1.0),
  BUNDLE("bundle", "per bundle", "bundle", 1.0, 1.0),
  HALI("hali", "per hali (4 pcs)", "hali", 1.0, 1.0),
  GRAM_100("g100", "per 100 g", "×100 g", 1.0, 1.0),
}

enum class MarketFilter(
  val id: String,
  val label: String,
) {
  ALL("all", "All"),
  IN_SEASON("season", "In Season"),
  VEGETABLES("veg", "Vegetables"),
  LEAFY_GREENS("leaf", "Leafy Greens"),
  FRUITS("fruit", "Fruits"),
  SPICES("spice", "Spices & Herbs"),
  MEAT_FISH("meat_fish", "Fish & Meat"),
}

enum class SeasonId(
  val id: String,
  val displayName: String,
  val banglaMonths: String,
  val calendarSpan: String,
  val startMonth: Int,
  val startDay: Int,
) {
  SUMMER("summer", "Summer", "Boishakh–Joishtho", "Mid-Apr – Mid-Jun", 4, 14),
  MONSOON("monsoon", "Monsoon", "Asharh–Srabon", "Mid-Jun – Mid-Aug", 6, 15),
  AUTUMN("autumn", "Autumn", "Bhadro–Ashwin", "Mid-Aug – Mid-Oct", 8, 16),
  LATE_AUTUMN("late_autumn", "Late Autumn", "Kartik–Agrahayan", "Mid-Oct – Mid-Dec", 10, 16),
  WINTER("winter", "Winter", "Poush–Magh", "Mid-Dec – Mid-Feb", 12, 16),
  SPRING("spring", "Spring", "Falgun–Choitro", "Mid-Feb – Mid-Apr", 2, 13),
}

@Immutable
@Serializable
data class PriceRange(
  val min: Int,
  val max: Int,
) {
  val midpoint: Double get() = (min + max) / 2.0

  fun formatBdt(): String = if (min == max) "৳$min" else "৳$min–$max"
}

@Immutable
@Serializable
data class MarketPriceOverride(
  val min: Int,
  val max: Int,
  val reportDate: String? = null,
  val source: String = "Estimate",
  val week: PriceRange? = null,
  val month: PriceRange? = null,
  val year: PriceRange? = null,
)

@Immutable
@Serializable
data class MarketSnapshot(
  val updatedDate: String = "",
  val lastSyncedEpochMs: Long = 0L,
  val sourceLabel: String = "Baseline Estimate",
  val sourceUrl: String = "",
  val items: Map<String, MarketPriceOverride> = emptyMap(),
)

@Immutable
data class MarketItem(
  val id: String,
  val englishName: String,
  val searchAliases: List<String>,
  val category: ProduceCategory,
  val unit: ProduceUnit,
  val minPrice: Int,
  val maxPrice: Int,
  val inSeason: Boolean,
  val returnsInSeason: String? = null,
  val reportDate: String? = null,
  val source: String = "Estimate",
  val weekRange: PriceRange? = null,
  val monthRange: PriceRange? = null,
  val yearRange: PriceRange? = null,
) {
  val isAvailable: Boolean get() = returnsInSeason.isNullOrBlank() && minPrice > 0
  val isVerifiedSource: Boolean get() = !source.equals("Estimate", ignoreCase = true)

  /** Friendly local Bangladeshi name in Latin script for instant recognition alongside English. */
  val localDisplayHint: String?
    get() =
      searchAliases.firstOrNull()?.takeIf { alias ->
        !alias.equals(englishName, ignoreCase = true) && alias.length <= 18
      }?.split(" ")?.joinToString(" ") { part ->
        part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.US) else it.toString() }
      }

  fun formatPrice(): String =
    if (!isAvailable) "Off-season"
    else if (minPrice == maxPrice) "৳$minPrice"
    else "৳$minPrice–$maxPrice"

  fun formatSubUnit(): String =
    if (!isAvailable) "Returns in ${returnsInSeason.orEmpty()}"
    else unit.perLabel
}

enum class TrendDirection { UP, DOWN, SAME }

@Immutable
data class PriceTrend(
  val diffBdt: Int,
  val percent: Int,
  val direction: TrendDirection,
  val periodLabel: String,
) {
  fun shortLabel(): String =
    when (direction) {
      TrendDirection.UP -> "↑ ৳${kotlin.math.abs(diffBdt)} vs $periodLabel"
      TrendDirection.DOWN -> "↓ ৳${kotlin.math.abs(diffBdt)} vs $periodLabel"
      TrendDirection.SAME -> "Same as $periodLabel"
    }
}

@Immutable
data class FreshnessBadge(
  val label: String,
  val isStale: Boolean,
  val isEstimate: Boolean,
)

@Immutable
data class MarketRowUiModel(
  val item: MarketItem,
  val freshness: FreshnessBadge,
  val weekTrend: PriceTrend?,
  val qtyInCart: Double,
  val formattedCartQty: String,
)

@Immutable
data class CartLineItem(
  val item: MarketItem,
  val quantity: Double,
  val minSubtotal: Int,
  val maxSubtotal: Int,
) {
  fun formattedSubtotal(): String =
    if (minSubtotal == maxSubtotal) "৳$minSubtotal" else "৳$minSubtotal–$maxSubtotal"
}

enum class VerdictSeverity { GREAT_DEAL, FAIR, SLIGHTLY_HIGH, OVERPAID }

@Immutable
data class PriceVerdict(
  val title: String,
  val summary: String,
  val severity: VerdictSeverity,
  val expectedMin: Int,
  val expectedMax: Int,
  val paidAmount: Int,
)

@Immutable
data class DealHighlight(
  val item: MarketItem,
  val tag: String,
  val note: String,
  val isPriceDrop: Boolean,
)

@Immutable
data class QuizRound(
  val itemId: String,
  val quantity: Double,
  val prompt: String,
)

@Immutable
data class WeightGuideEntry(
  val itemId: String,
  val title: String,
  val detail: String,
  val pieceCount: Int,
)

object MarketFormatting {
  fun formatBdtRange(min: Int, max: Int): String =
    if (min == max) "৳$min" else "৳$min–$max"

  fun formatQuantity(unit: ProduceUnit, quantity: Double): String {
    val cleanQty =
      if (kotlin.math.abs(quantity - kotlin.math.round(quantity)) < 0.001) {
        kotlin.math.round(quantity).toInt().toString()
      } else {
        String.format(java.util.Locale.US, "%.2f", quantity).trimEnd('0').trimEnd('.')
      }
    return when (unit) {
      ProduceUnit.KG -> {
        if (quantity < 1.0) "${kotlin.math.round(quantity * 1000.0).toInt()} g"
        else "$cleanQty kg"
      }
      ProduceUnit.PIECE -> {
        val count = kotlin.math.round(quantity).toInt()
        "$count ${if (count == 1) "piece" else "pieces"}"
      }
      ProduceUnit.BUNDLE -> {
        val count = kotlin.math.round(quantity).toInt()
        "$count ${if (count == 1) "bundle" else "bundles"}"
      }
      ProduceUnit.HALI -> {
        val count = kotlin.math.round(quantity).toInt()
        "$count ${if (count == 1) "hali" else "halis"}"
      }
      ProduceUnit.GRAM_100 -> "${kotlin.math.round(quantity * 100.0).toInt()} g"
    }
  }

  fun computeTrend(item: MarketItem, range: PriceRange?, periodLabel: String): PriceTrend? {
    if (!item.isAvailable || range == null || range.midpoint <= 0.0) return null
    val nowMid = (item.minPrice + item.maxPrice) / 2.0
    val diff = kotlin.math.round(nowMid - range.midpoint).toInt()
    val pct = kotlin.math.round((diff / range.midpoint) * 100.0).toInt()
    val dir =
      when {
        diff > 0 -> TrendDirection.UP
        diff < 0 -> TrendDirection.DOWN
        else -> TrendDirection.SAME
      }
    return PriceTrend(diffBdt = diff, percent = pct, direction = dir, periodLabel = periodLabel)
  }

  fun evaluateFairPrice(paid: Int, expectedMin: Int, expectedMax: Int): PriceVerdict {
    return when {
      paid < expectedMin * 0.90 ->
        PriceVerdict(
          title = "GREAT DEAL!",
          summary = "You paid below the typical Dhaka retail range.",
          severity = VerdictSeverity.GREAT_DEAL,
          expectedMin = expectedMin,
          expectedMax = expectedMax,
          paidAmount = paid,
        )
      paid <= expectedMax * 1.05 ->
        PriceVerdict(
          title = "FAIR PRICE",
          summary = "Right on target for current retail market rates.",
          severity = VerdictSeverity.FAIR,
          expectedMin = expectedMin,
          expectedMax = expectedMax,
          paidAmount = paid,
        )
      paid <= expectedMax * 1.20 ->
        PriceVerdict(
          title = "SLIGHTLY HIGH",
          summary = "About ৳${paid - expectedMax} above the usual upper range.",
          severity = VerdictSeverity.SLIGHTLY_HIGH,
          expectedMin = expectedMin,
          expectedMax = expectedMax,
          paidAmount = paid,
        )
      else ->
        PriceVerdict(
          title = "OVERPAID",
          summary = "About ৳${paid - expectedMax} above typical retail prices.",
          severity = VerdictSeverity.OVERPAID,
          expectedMin = expectedMin,
          expectedMax = expectedMax,
          paidAmount = paid,
        )
    }
  }

  fun computeCarryCash(maxTotal: Int): Int {
    if (maxTotal <= 0) return 0
    return (kotlin.math.ceil((maxTotal * 1.10) / 50.0) * 50.0).toInt()
  }

  fun quickQuantitiesFor(unit: ProduceUnit): List<Pair<Double, String>> =
    when (unit) {
      ProduceUnit.KG -> listOf(0.25 to "250 g", 0.5 to "500 g", 1.0 to "1 kg", 2.0 to "2 kg")
      ProduceUnit.PIECE -> listOf(1.0 to "1 pc", 2.0 to "2 pcs", 3.0 to "3 pcs")
      ProduceUnit.BUNDLE -> listOf(1.0 to "1 bundle", 2.0 to "2 bundles", 3.0 to "3 bundles")
      ProduceUnit.HALI -> listOf(1.0 to "1 hali", 2.0 to "2 halis", 3.0 to "3 halis")
      ProduceUnit.GRAM_100 -> listOf(1.0 to "100 g", 2.0 to "200 g", 5.0 to "500 g")
    }
}
