package com.dim.android.market.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dim.android.expense.ExpenseCategory
import com.dim.android.expense.ExpenseEntry
import com.dim.android.expense.ExpenseIconResolver
import com.dim.android.expense.ExpenseLedgerSnapshot
import com.dim.android.expense.ExpensePriceVerdict
import com.dim.android.expense.ExpenseRepository
import com.dim.android.expense.VoiceExpenseParser
import com.dim.android.handsfree.HandsFreeCommandEngine
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.data.MarketRepository
import com.dim.android.market.model.MarketItem
import com.dim.android.ui.theme.CoralErrorDark
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.dimColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun ExpenseLedgerPanel(
  marketItems: List<MarketItem>,
  contentPadding: PaddingValues,
  onCopyText: (String) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val dim = MaterialTheme.dimColors

  val expenseRepo = remember(context) { ExpenseRepository(context.applicationContext) }
  val marketRepo = remember(context) { MarketRepository(context.applicationContext) }
  val voiceEngine = remember(context) { HandsFreeCommandEngine(context.applicationContext) }
  DisposableEffect(voiceEngine) {
    onDispose { voiceEngine.shutdown() }
  }

  val ledger by expenseRepo.ledgerFlow.collectAsState(initial = ExpenseLedgerSnapshot())
  var quickInput by remember { mutableStateOf("") }
  var selectedCategoryFilter by remember { mutableStateOf<ExpenseCategory?>(null) }
  var isListening by remember { mutableStateOf(false) }
  var isFinalizing by remember { mutableStateOf(false) }
  var liveCaption by remember { mutableStateOf("") }
  var voiceStatus by remember { mutableStateOf<String?>(null) }
  var showBudgetDialog by remember { mutableStateOf(false) }
  var budgetDraft by remember { mutableStateOf("") }

  val (todayTotal, monthTotal) =
    remember(ledger.entries) { ExpenseRepository.computeTodayAndMonthTotals(ledger.entries) }

  val filteredEntries =
    remember(ledger.entries, selectedCategoryFilter) {
      if (selectedCategoryFilter == null) ledger.entries
      else ledger.entries.filter { it.category == selectedCategoryFilter }
    }

  val budgetRatio = (monthTotal / ledger.monthlyBudgetBdt.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
  val budgetBarColor =
    when {
      budgetRatio >= 0.95f -> CoralErrorDark
      budgetRatio >= 0.75f -> GoldenEggAmber
      else -> EmeraldReadyDark
    }

  fun logFromText(rawText: String) {
    val clean = rawText.trim()
    if (clean.isEmpty()) return
    scope.launch {
      val items = marketItems.ifEmpty { MarketCatalog.baselineItems }
      val parsed = VoiceExpenseParser.parse(clean, items)
      if (parsed.entries.isEmpty()) {
        onShowMessage("Couldn't find an amount — try e.g. \"2 kg alu 110, rickshaw 60\"")
        return@launch
      }
      expenseRepo.addEntries(parsed.entries)
      if (parsed.matchedCartIdsToDecrement.isNotEmpty()) {
        val currentCart = marketRepo.cartFlow.first().toMutableMap()
        var changed = false
        for ((itemId, qty) in parsed.matchedCartIdsToDecrement) {
          val existing = currentCart[itemId] ?: continue
          val rem = existing - qty
          if (rem <= 0.05) currentCart.remove(itemId) else currentCart[itemId] = rem
          changed = true
        }
        if (changed) marketRepo.saveCart(currentCart)
      }
      val total = parsed.entries.sumOf { it.amountBdt }.roundToInt()
      quickInput = ""
      onShowMessage("Logged ৳$total (${parsed.entries.size} ${if (parsed.entries.size == 1) "item" else "items"})")
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 1. Daily & Monthly BDT Summary Card
    item(key = "ledger_summary") {
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "DAILY BDT LEDGER",
                style = MaterialTheme.typography.labelSmall,
                color = dim.accentGold,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Today: ৳${todayTotal.roundToInt()}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                      budgetDraft = ledger.monthlyBudgetBdt.roundToInt().toString()
                      showBudgetDialog = true
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
              ) {
                Text(
                  text = "Month: ৳${monthTotal.roundToInt()} / ৳${ledger.monthlyBudgetBdt.roundToInt()}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                  Icons.Rounded.Edit,
                  contentDescription = "Edit Budget",
                  tint = dim.accentGold,
                  modifier = Modifier.size(14.dp),
                )
              }
              Text(
                text = "100% local · TCB price-checked",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          LinearProgressIndicator(
            progress = { budgetRatio },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
            color = budgetBarColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          )
        }
      }
    }

    // 2. Voice-to-Bazaar Quick Capture Card
    item(key = "voice_to_bazaar") {
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Voice-to-Bazaar & Quick Log",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Speak or type items in English, Banglish, or Bangla (e.g. \"2 kg alu 110, rickshaw 60\"). Bazaar items check TCB prices and your shopping list.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Button(
            onClick = {
              if (isFinalizing) return@Button
              if (!isListening) {
                isListening = true
                liveCaption = ""
                voiceStatus = "Listening (Gemini Live) — tap button when done"
                voiceEngine.startManualLiveCapture(
                  onInterim = { interim ->
                    liveCaption = interim
                  },
                  onError = { err ->
                    isListening = false
                    voiceStatus = err
                    onShowMessage(err)
                  },
                )
              } else {
                isListening = false
                isFinalizing = true
                voiceStatus = "Finalizing with Gemini Live..."
                scope.launch {
                  try {
                    val transcript = voiceEngine.stopManualLiveCapture()
                    liveCaption = ""
                    if (transcript.isBlank()) {
                      voiceStatus = "No speech detected. Try again."
                      onShowMessage("No speech detected.")
                    } else {
                      val items = marketItems.ifEmpty { MarketCatalog.baselineItems }
                      val parsed = VoiceExpenseParser.parse(transcript, items)
                      if (parsed.entries.isNotEmpty()) {
                        expenseRepo.addEntries(parsed.entries)
                        if (parsed.matchedCartIdsToDecrement.isNotEmpty()) {
                          val currentCart = marketRepo.cartFlow.first().toMutableMap()
                          var changed = false
                          for ((itemId, qty) in parsed.matchedCartIdsToDecrement) {
                            val existing = currentCart[itemId] ?: continue
                            val rem = existing - qty
                            if (rem <= 0.05) currentCart.remove(itemId) else currentCart[itemId] = rem
                            changed = true
                          }
                          if (changed) marketRepo.saveCart(currentCart)
                        }
                        val total = parsed.entries.sumOf { it.amountBdt }.roundToInt()
                        val countLabel = if (parsed.entries.size == 1) "1 item" else "${parsed.entries.size} items"
                        val msg = "Logged ৳$total ($countLabel)"
                        voiceStatus = "$msg · '$transcript'"
                        voiceEngine.speakConfirmation("Logged $total taka across $countLabel.")
                        onShowMessage(msg)
                      } else {
                        quickInput = transcript
                        val msg = "Heard '$transcript' — add a Taka amount & tap Log"
                        voiceStatus = msg
                        onShowMessage(msg)
                      }
                    }
                  } catch (e: Throwable) {
                    val err = e.message?.take(80) ?: "Voice capture failed"
                    voiceStatus = err
                    onShowMessage(err)
                  } finally {
                    isFinalizing = false
                  }
                }
              }
            },
            enabled = !isFinalizing,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (isListening) CoralErrorDark else dim.accentGold,
                contentColor = if (isListening) Color.White else Color.Black,
              ),
          ) {
            when {
              isFinalizing -> {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = Color.Black,
                )
                Spacer(Modifier.width(8.dp))
                Text("Finalizing...", fontWeight = FontWeight.Bold)
              }
              isListening -> {
                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tap to Stop & Log", fontWeight = FontWeight.Bold)
              }
              else -> {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Speak Expenses (Phone / Neckband)", fontWeight = FontWeight.Bold)
              }
            }
          }

          if (isListening && liveCaption.isNotBlank()) {
            Text(
              text = liveCaption,
              style = MaterialTheme.typography.bodySmall,
              color = dim.accentGoldBright,
              fontWeight = FontWeight.Medium,
            )
          } else if (!voiceStatus.isNullOrBlank()) {
            Text(
              text = voiceStatus!!,
              style = MaterialTheme.typography.labelSmall,
              color = dim.accentGoldBright,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = quickInput,
              onValueChange = { quickInput = it },
              placeholder = { Text("2 kg alu 110, cha 40...", maxLines = 1) },
              singleLine = true,
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(12.dp),
            )
            OutlinedButton(
              onClick = { logFromText(quickInput) },
              enabled = quickInput.isNotBlank(),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Log")
            }
          }
        }
      }
    }

    // 3. Category Filter Strip + Export CSV
    item(key = "ledger_filters") {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CategoryFilterChip(
          label = "All (${ledger.entries.size})",
          selected = selectedCategoryFilter == null,
          onClick = { selectedCategoryFilter = null },
        )
        ExpenseCategory.entries.forEach { cat ->
          val count = ledger.entries.count { it.category == cat }
          if (count > 0 || selectedCategoryFilter == cat) {
            CategoryFilterChip(
              label = "${cat.emoji} ${cat.label} ($count)",
              selected = selectedCategoryFilter == cat,
              onClick = {
                selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat
              },
            )
          }
        }
        if (ledger.entries.isNotEmpty()) {
          OutlinedButton(
            onClick = {
              val csv = ExpenseRepository.buildCsvExport(ledger.entries)
              val share =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/csv"
                  putExtra(Intent.EXTRA_SUBJECT, "DIM BDT Expense Ledger")
                  putExtra(Intent.EXTRA_TEXT, csv)
                }
              runCatching {
                context.startActivity(Intent.createChooser(share, "Export Expense CSV"))
              }.onFailure {
                onCopyText(csv)
              }
            },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("CSV", style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }

    // 4. Expense Entries
    if (filteredEntries.isEmpty()) {
      item(key = "ledger_empty") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "No expenses logged yet",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Tap Speak Expenses above or press your neckband button to log bazaar & daily spending hands-free.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredEntries, key = { it.id }) { entry ->
        ExpenseEntryRow(
          entry = entry,
          onDelete = {
            scope.launch {
              expenseRepo.deleteEntry(entry.id)
              onShowMessage("Deleted ${entry.title}")
            }
          },
        )
      }
    }
  }

  if (showBudgetDialog) {
    AlertDialog(
      onDismissRequest = { showBudgetDialog = false },
      title = { Text("Monthly BDT Budget") },
      text = {
        OutlinedTextField(
          value = budgetDraft,
          onValueChange = { budgetDraft = it.filter { ch -> ch.isDigit() } },
          label = { Text("Budget in Taka (৳)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            val amount = budgetDraft.toDoubleOrNull()
            if (amount != null && amount >= 500.0) {
              scope.launch { expenseRepo.setMonthlyBudget(amount) }
              onShowMessage("Monthly budget set to ৳${amount.roundToInt()}")
            }
            showBudgetDialog = false
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun CategoryFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(12.dp))
        .background(
          if (selected) dim.accentGold.copy(alpha = 0.22f)
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        )
        .border(
          1.dp,
          if (selected) dim.accentGold else dim.cardBorderSubtle,
          RoundedCornerShape(12.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) dim.accentGoldBright else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun ExpenseEntryRow(
  entry: ExpenseEntry,
  onDelete: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val timeStr =
    remember(entry.timestampMs) {
      SimpleDateFormat("MMM d · h:mm a", Locale.US).format(Date(entry.timestampMs))
    }

  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
      ) {
        val resolvedIcon = remember(entry.title, entry.matchedMarketItemId, entry.category) { ExpenseIconResolver.resolve(entry) }
        if (resolvedIcon == ExpenseIconResolver.DESI_RICKSHAW_TOKEN) {
          DesiRickshawIcon(
            tint = dim.accentGoldBright,
            canopyFill = dim.accentGold.copy(alpha = 0.28f),
            modifier = Modifier.size(26.dp),
          )
        } else {
          Text(text = resolvedIcon, style = MaterialTheme.typography.titleMedium)
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (entry.quantityLabel.isNotBlank()) {
            Text(
              text = "(${entry.quantityLabel})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = "${entry.category.label} · $timeStr",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (entry.priceVerdict != ExpensePriceVerdict.NONE) {
          val badgeColor =
            when (entry.priceVerdict) {
              ExpensePriceVerdict.BELOW_MARKET -> EmeraldReadyDark
              ExpensePriceVerdict.FAIR -> GoldenEggBright
              ExpensePriceVerdict.ABOVE_MARKET -> CoralErrorDark
              ExpensePriceVerdict.NONE -> Color.Transparent
            }
          Text(
            text = "${entry.priceVerdict.label} · TCB ${entry.marketRangeLabel}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = badgeColor,
          )
        }
      }

      Text(
        text = "৳${entry.amountBdt.roundToInt()}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = dim.accentGoldBright,
      )
      IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
        Icon(
          Icons.Rounded.DeleteOutline,
          contentDescription = "Delete",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun DesiRickshawIcon(
  tint: Color,
  canopyFill: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val thinStroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Iconic Bangladeshi cycle-rickshaw curved hood/canopy (left-back)
    val canopy = Path().apply {
      moveTo(w * 0.14f, h * 0.56f)
      cubicTo(w * 0.12f, h * 0.28f, w * 0.30f, h * 0.18f, w * 0.54f, h * 0.26f)
      lineTo(w * 0.45f, h * 0.56f)
      close()
    }
    drawPath(path = canopy, color = canopyFill)
    drawPath(path = canopy, color = tint, style = stroke)

    // Canopy decorative rib line
    drawLine(
      color = tint.copy(alpha = 0.7f),
      start = Offset(w * 0.28f, h * 0.25f),
      end = Offset(w * 0.26f, h * 0.56f),
      strokeWidth = w * 0.045f,
      cap = StrokeCap.Round,
    )

    // Passenger seat box & footrest
    val cabin = Path().apply {
      moveTo(w * 0.16f, h * 0.56f)
      lineTo(w * 0.47f, h * 0.56f)
      lineTo(w * 0.52f, h * 0.72f)
      lineTo(w * 0.24f, h * 0.72f)
      close()
    }
    drawPath(path = cabin, color = tint, style = thinStroke)

    // Frame connecting passenger cabin to puller saddle & front fork
    drawLine(
      color = tint,
      start = Offset(w * 0.49f, h * 0.64f),
      end = Offset(w * 0.72f, h * 0.48f),
      strokeWidth = w * 0.07f,
      cap = StrokeCap.Round,
    )
    // Puller seat post + saddle
    drawLine(
      color = tint,
      start = Offset(w * 0.60f, h * 0.58f),
      end = Offset(w * 0.58f, h * 0.44f),
      strokeWidth = w * 0.065f,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(w * 0.53f, h * 0.44f),
      end = Offset(w * 0.63f, h * 0.44f),
      strokeWidth = w * 0.075f,
      cap = StrokeCap.Round,
    )

    // Front fork + handlebar
    drawLine(
      color = tint,
      start = Offset(w * 0.80f, h * 0.76f),
      end = Offset(w * 0.70f, h * 0.36f),
      strokeWidth = w * 0.07f,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(w * 0.70f, h * 0.36f),
      end = Offset(w * 0.62f, h * 0.34f),
      strokeWidth = w * 0.075f,
      cap = StrokeCap.Round,
    )

    // Rear wheel (larger) & Front wheel
    drawCircle(
      color = tint,
      radius = w * 0.16f,
      center = Offset(w * 0.27f, h * 0.76f),
      style = stroke,
    )
    drawCircle(
      color = tint,
      radius = w * 0.035f,
      center = Offset(w * 0.27f, h * 0.76f),
    )
    drawCircle(
      color = tint,
      radius = w * 0.135f,
      center = Offset(w * 0.80f, h * 0.77f),
      style = stroke,
    )
    drawCircle(
      color = tint,
      radius = w * 0.03f,
      center = Offset(w * 0.80f, h * 0.77f),
    )
  }
}
