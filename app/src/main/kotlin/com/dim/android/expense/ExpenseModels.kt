package com.dim.android.expense

import kotlinx.serialization.Serializable

@Serializable
enum class ExpenseCategory(val label: String, val emoji: String) {
  BAZAAR("Bazaar", "🥬"),
  TRANSPORT("Transport", "🛺"),
  FOOD("Food & Tea", "☕"),
  BILLS("Bills & Mobile", "⚡"),
  SHOPPING("Shopping", "🛍️"),
  OTHER("Other", "🧾"),
}

@Serializable
enum class ExpensePriceVerdict(val label: String) {
  BELOW_MARKET("Good Deal"),
  FAIR("Fair Rate"),
  ABOVE_MARKET("Overpaid"),
  NONE(""),
}

@Serializable
data class ExpenseEntry(
  val id: String,
  val title: String,
  val amountBdt: Double,
  val quantityLabel: String = "",
  val category: ExpenseCategory = ExpenseCategory.OTHER,
  val matchedMarketItemId: String? = null,
  val marketRangeLabel: String = "",
  val priceVerdict: ExpensePriceVerdict = ExpensePriceVerdict.NONE,
  val timestampMs: Long = System.currentTimeMillis(),
)

@Serializable
data class ExpenseLedgerSnapshot(
  val entries: List<ExpenseEntry> = emptyList(),
  val monthlyBudgetBdt: Double = 15000.0,
)
