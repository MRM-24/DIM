package com.dim.android.expense

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.expenseLedgerDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "dim_bdt_expense_ledger",
)

/**
 * 100% local on-device DataStore repository for daily/monthly BDT expense tracking.
 */
class ExpenseRepository(private val context: Context) {
  private val json =
    Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

  val ledgerFlow: Flow<ExpenseLedgerSnapshot> =
    context.expenseLedgerDataStore.data.map { prefs ->
      val raw = prefs[KEY_LEDGER_JSON]
      if (raw.isNullOrBlank()) {
        ExpenseLedgerSnapshot()
      } else {
        runCatching { json.decodeFromString<ExpenseLedgerSnapshot>(raw) }
          .getOrElse { ExpenseLedgerSnapshot() }
      }
    }

  suspend fun addEntries(newEntries: List<ExpenseEntry>) {
    if (newEntries.isEmpty()) return
    context.expenseLedgerDataStore.edit { prefs ->
      val current = decodeSnapshot(prefs[KEY_LEDGER_JSON])
      val updated = (newEntries + current.entries).take(1500)
      prefs[KEY_LEDGER_JSON] = json.encodeToString(current.copy(entries = updated))
    }
  }

  suspend fun deleteEntry(entryId: String) {
    context.expenseLedgerDataStore.edit { prefs ->
      val current = decodeSnapshot(prefs[KEY_LEDGER_JSON])
      val updated = current.entries.filterNot { it.id == entryId }
      prefs[KEY_LEDGER_JSON] = json.encodeToString(current.copy(entries = updated))
    }
  }

  suspend fun clearAllEntries() {
    context.expenseLedgerDataStore.edit { prefs ->
      val current = decodeSnapshot(prefs[KEY_LEDGER_JSON])
      prefs[KEY_LEDGER_JSON] = json.encodeToString(current.copy(entries = emptyList()))
    }
  }

  suspend fun setMonthlyBudget(amountBdt: Double) {
    val clean = amountBdt.coerceIn(500.0, 5_000_000.0)
    context.expenseLedgerDataStore.edit { prefs ->
      val current = decodeSnapshot(prefs[KEY_LEDGER_JSON])
      prefs[KEY_LEDGER_JSON] = json.encodeToString(current.copy(monthlyBudgetBdt = clean))
    }
  }

  suspend fun currentTotals(): Pair<Double, Double> {
    val snap = ledgerFlow.first()
    return computeTodayAndMonthTotals(snap.entries)
  }

  private fun decodeSnapshot(raw: String?): ExpenseLedgerSnapshot {
    if (raw.isNullOrBlank()) return ExpenseLedgerSnapshot()
    return runCatching { json.decodeFromString<ExpenseLedgerSnapshot>(raw) }
      .getOrElse { ExpenseLedgerSnapshot() }
  }

  companion object {
    private val KEY_LEDGER_JSON = stringPreferencesKey("bdt_expense_ledger_v1")

    fun computeTodayAndMonthTotals(
      entries: List<ExpenseEntry>,
      nowMs: Long = System.currentTimeMillis(),
    ): Pair<Double, Double> {
      val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
      val year = cal.get(Calendar.YEAR)
      val month = cal.get(Calendar.MONTH)
      val day = cal.get(Calendar.DAY_OF_YEAR)

      var todayTotal = 0.0
      var monthTotal = 0.0
      val entryCal = Calendar.getInstance()
      for (e in entries) {
        entryCal.timeInMillis = e.timestampMs
        if (entryCal.get(Calendar.YEAR) == year && entryCal.get(Calendar.MONTH) == month) {
          monthTotal += e.amountBdt
          if (entryCal.get(Calendar.DAY_OF_YEAR) == day) {
            todayTotal += e.amountBdt
          }
        }
      }
      return todayTotal to monthTotal
    }

    fun buildCsvExport(entries: List<ExpenseEntry>): String {
      val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
      val sb = StringBuilder()
      sb.appendLine("Date,Item,Category,Quantity,Amount_BDT,TCB_Verdict,TCB_Range")
      entries.forEach { e ->
        val safeTitle = e.title.replace("\"", "\"\"")
        val safeQty = e.quantityLabel.replace("\"", "\"\"")
        val safeRange = e.marketRangeLabel.replace("\"", "\"\"")
        sb.appendLine(
          "\"${fmt.format(Date(e.timestampMs))}\",\"$safeTitle\",\"${e.category.label}\",\"$safeQty\",${e.amountBdt.toInt()},\"${e.priceVerdict.label}\",\"$safeRange\"",
        )
      }
      return sb.toString()
    }
  }
}
