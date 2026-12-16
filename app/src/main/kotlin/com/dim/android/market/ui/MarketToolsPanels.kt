package com.dim.android.market.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.model.MarketFormatting
import com.dim.android.market.model.MarketItem
import com.dim.android.market.model.ProduceUnit
import com.dim.android.market.model.SeasonId
import com.dim.android.market.model.VerdictSeverity
import com.dim.android.ui.theme.CoralErrorDark
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.GlassSurfaceHigh
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.dimColors
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun ShoppingListPanel(
  uiState: MarketWatchUiState,
  contentPadding: PaddingValues,
  onAdd: (String) -> Unit,
  onDecrement: (String) -> Unit,
  onRemove: (String) -> Unit,
  onClear: () -> Unit,
  onCopyList: () -> Unit,
  onShareList: () -> Unit,
  onBrowsePrices: () -> Unit,
) {
  var confirmClear by remember { mutableStateOf(false) }

  LaunchedEffect(confirmClear) {
    if (confirmClear) {
      delay(3000)
      confirmClear = false
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "budget_summary", contentType = "summary") {
      GlassCard(highlighted = uiState.cartLines.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ProduceArtwork(
            drawableRes = ProduceIconRegistry.marketToteRes,
            size = 46.dp,
            accentColor = MaterialTheme.colorScheme.primary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Shopping List",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (uiState.cartLines.isEmpty()) "Add items from Prices to estimate your budget"
                else "${uiState.cartLines.size} items · Saved offline automatically",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (uiState.cartLines.isNotEmpty()) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (confirmClear) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceContainerHigh)
                  .clickable {
                    if (confirmClear) {
                      onClear()
                      confirmClear = false
                    } else {
                      confirmClear = true
                    }
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = if (confirmClear) "Tap again" else "Clear",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (confirmClear) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (uiState.cartLines.isNotEmpty()) {
          Spacer(Modifier.height(14.dp))
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(
                text = "Expected Total",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = MarketFormatting.formatBdtRange(uiState.cartMinTotal, uiState.cartMaxTotal),
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "Cash to Carry (+10%)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "৳${uiState.carryCashTotal}",
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.dimColors.accentGoldBright,
              )
            }
          }

          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onShareList,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Share List")
            }
            OutlinedButton(
              onClick = onCopyList,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Copy")
            }
          }
        } else {
          Spacer(Modifier.height(12.dp))
          Button(
            onClick = onBrowsePrices,
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Browse Market Prices")
          }
        }
      }
    }

    items(uiState.cartLines, key = { it.item.id }, contentType = { "cart_line" }) { line ->
      GlassRowContainer(selected = true, cornerRadius = 18.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ProduceArtwork(
            drawableRes = ProduceIconRegistry.drawableFor(line.item.id),
            size = 44.dp,
            accentColor = categoryTint(line.item.category),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = line.item.englishName,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${line.item.formatPrice()} ${line.item.unit.perLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = line.formattedSubtotal(),
              style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.dimColors.accentGoldBright,
            )
            CompactQuantityStepper(
              label = MarketFormatting.formatQuantity(line.item.unit, line.quantity),
              onDecrement = { onDecrement(line.item.id) },
              onIncrement = { onAdd(line.item.id) },
            )
          }

          IconButton(
            onClick = { onRemove(line.item.id) },
            modifier = Modifier.size(30.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Remove ${line.item.englishName}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    item(key = "weight_guide", contentType = "guide") {
      val guideById = remember { MarketCatalog.weightGuide.associateBy { it.itemId } }
      val hasList = uiState.cartLines.isNotEmpty()
      GlassCard {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Scale,
            contentDescription = null,
            tint = MaterialTheme.dimColors.accentGoldBright,
            modifier = Modifier.size(20.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (hasList) "Quick Portion Guide (Your List)" else "Quick Portion Guide (500 g)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (hasList) {
              Text(
                text = "Auto-scaled to your current shopping list quantities",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (hasList) {
            uiState.cartLines.forEach { line ->
              val item = line.item
              val guide = guideById[item.id]
              val qtyLabel = MarketFormatting.formatQuantity(item.unit, line.quantity)
              val midPrice = (item.minPrice + item.maxPrice) / 2.0
              val estBdt = (midPrice * line.quantity).roundToInt()
              val portionDetail =
                when {
                  guide != null && item.unit == ProduceUnit.KG -> {
                    val scaledPcs = max(1, (guide.pieceCount * (line.quantity / 0.5)).roundToInt())
                    val grams = (line.quantity * 1000.0).roundToInt()
                    "$qtyLabel ($grams g) · ~$scaledPcs pcs (${guide.detail})"
                  }
                  item.unit == ProduceUnit.KG -> {
                    val grams = (line.quantity * 1000.0).roundToInt()
                    val halfCost = (midPrice * 0.5).roundToInt()
                    "$qtyLabel ($grams g) · 500 g ≈ ৳$halfCost · 1 kg ≈ ৳${midPrice.roundToInt()}"
                  }
                  item.unit == ProduceUnit.HALI -> {
                    val pcs = (line.quantity * 4.0).roundToInt()
                    "$qtyLabel ($pcs pcs) · 1 hali (4 pcs) ≈ ৳${midPrice.roundToInt()}"
                  }
                  item.unit == ProduceUnit.GRAM_100 -> {
                    val grams = (line.quantity * 100.0).roundToInt()
                    "$grams g · 100 g ≈ ৳${midPrice.roundToInt()}"
                  }
                  else -> {
                    "$qtyLabel · ${item.formatPrice()} ${item.unit.perLabel}"
                  }
                }
              val rightBadge =
                if (guide != null && item.unit == ProduceUnit.KG) {
                  val scaledPcs = max(1, (guide.pieceCount * (line.quantity / 0.5)).roundToInt())
                  "~$scaledPcs pcs"
                } else {
                  "~৳$estBdt"
                }
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Image(
                  painter = painterResource(id = ProduceIconRegistry.drawableFor(item.id)),
                  contentDescription = null,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.size(34.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.englishName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = portionDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = rightBadge,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.dimColors.accentGoldBright,
                )
              }
            }
          } else {
            MarketCatalog.weightGuide.forEach { guide ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Image(
                  painter = painterResource(id = ProduceIconRegistry.drawableFor(guide.itemId)),
                  contentDescription = null,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.size(34.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = guide.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = guide.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = "~${guide.pieceCount} pcs",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.dimColors.accentGoldBright,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun PriceCheckAndQuizPanel(
  uiState: MarketWatchUiState,
  contentPadding: PaddingValues,
  onSelectCheckerItem: (String) -> Unit,
  onSetCheckerQuantity: (Double) -> Unit,
  onSetCheckerPaid: (String) -> Unit,
  onEvaluateVerdict: () -> Unit,
  onShareVerdict: (String) -> Unit,
  onQuizGuessChanged: (Int) -> Unit,
  onQuizReveal: () -> Unit,
  onQuizNext: () -> Unit,
  onQuizRestart: () -> Unit,
  onCopyQuizScore: (String) -> Unit,
) {
  val availableItems = remember(uiState.allItems) { uiState.allItems.filter { it.isAvailable } }
  val selectedItem =
    availableItems.find { it.id == uiState.checker.selectedItemId } ?: availableItems.first()
  var itemMenuExpanded by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "fair_price_checker", contentType = "checker") {
      GlassCard(highlighted = uiState.checker.verdict != null) {
        Text(
          text = "Fair Price Checker",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Check whether what you paid at the market matches Dhaka retail rates.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.dimColors.cardBorderSubtle, RoundedCornerShape(16.dp))
                .clickable { itemMenuExpanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ProduceArtwork(
              drawableRes = ProduceIconRegistry.drawableFor(selectedItem.id),
              size = 42.dp,
              accentColor = categoryTint(selectedItem.category),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Item Purchased",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "${selectedItem.englishName} (${selectedItem.formatPrice()} ${selectedItem.unit.perLabel})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(
              imageVector = Icons.Rounded.ArrowDropDown,
              contentDescription = "Choose item",
              tint = MaterialTheme.dimColors.accentGoldBright,
            )
          }

          DropdownMenu(
            expanded = itemMenuExpanded,
            onDismissRequest = { itemMenuExpanded = false },
            modifier = Modifier.height(340.dp),
          ) {
            availableItems.forEach { item ->
              DropdownMenuItem(
                leadingIcon = {
                  Image(
                    painter = painterResource(id = ProduceIconRegistry.drawableFor(item.id)),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp),
                  )
                },
                text = {
                  val label =
                    item.localDisplayHint?.let { "${item.englishName} ($it) · ${item.formatPrice()}" }
                      ?: "${item.englishName} · ${item.formatPrice()}"
                  Text(label)
                },
                onClick = {
                  onSelectCheckerItem(item.id)
                  itemMenuExpanded = false
                },
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        val quickOpts = remember(selectedItem.unit) { MarketFormatting.quickQuantitiesFor(selectedItem.unit) }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          quickOpts.forEach { (qty, label) ->
            val selected = kotlin.math.abs(uiState.checker.quantity - qty) < 0.001
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                  .clickable { onSetCheckerQuantity(qty) }
                  .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = uiState.checker.paidInput,
            onValueChange = onSetCheckerPaid,
            label = { Text("Amount Paid (৳)") },
            placeholder = { Text("e.g. 60") },
            prefix = { Text("৳ ", fontWeight = FontWeight.Bold, color = MaterialTheme.dimColors.accentGoldBright) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = onEvaluateVerdict,
            enabled = (uiState.checker.paidInput.toIntOrNull() ?: 0) > 0,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.height(54.dp),
          ) {
            Text("Check")
          }
        }

        uiState.checker.verdict?.let { verdict ->
          Spacer(Modifier.height(12.dp))
          val verdictColor =
            when (verdict.severity) {
              VerdictSeverity.GREAT_DEAL, VerdictSeverity.FAIR -> MaterialTheme.dimColors.readyGreen
              VerdictSeverity.SLIGHTLY_HIGH -> MaterialTheme.dimColors.accentGoldBright
              VerdictSeverity.OVERPAID -> MaterialTheme.colorScheme.error
            }
          val qtyText =
            MarketFormatting.formatQuantity(
              selectedItem.unit,
              if (selectedItem.unit == ProduceUnit.KG) uiState.checker.quantity
              else max(1.0, uiState.checker.quantity.roundToInt().toDouble()),
            )
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(verdictColor.copy(alpha = 0.14f))
                .border(1.dp, verdictColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = verdict.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = verdictColor,
            )
            Text(
              text = verdict.summary,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "${selectedItem.englishName} ($qtyText): usual range ${MarketFormatting.formatBdtRange(verdict.expectedMin, verdict.expectedMax)} · You paid ৳${verdict.paidAmount}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = {
                val shareMsg =
                  "${verdict.title} — ${selectedItem.englishName} ($qtyText): Paid ৳${verdict.paidAmount} vs usual ${MarketFormatting.formatBdtRange(verdict.expectedMin, verdict.expectedMax)} in Dhaka."
                onShareVerdict(shareMsg)
              },
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(6.dp))
              Text("Share Verdict")
            }
          }
        }
      }
    }

    item(key = "price_sense_quiz", contentType = "quiz") {
      PriceSenseQuizCard(
        uiState = uiState,
        onGuessChanged = onQuizGuessChanged,
        onReveal = onQuizReveal,
        onNext = onQuizNext,
        onRestart = onQuizRestart,
        onCopyScore = onCopyQuizScore,
      )
    }
  }
}

@Composable
private fun PriceSenseQuizCard(
  uiState: MarketWatchUiState,
  onGuessChanged: (Int) -> Unit,
  onReveal: () -> Unit,
  onNext: () -> Unit,
  onRestart: () -> Unit,
  onCopyScore: (String) -> Unit,
) {
  val quiz = uiState.quiz
  val rounds = quiz.rounds.ifEmpty { MarketCatalog.quizRounds }

  GlassCard {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Market Price Quiz",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      OutlinedButton(
        onClick = onRestart,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text("New Quiz", style = MaterialTheme.typography.labelMedium)
      }
    }
    Text(
      text = "Guess the fair Dhaka retail price across ${rounds.size} everyday items.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))

    if (quiz.finished) {
      val avg =
        if (quiz.scores.isEmpty()) 0
        else (quiz.scores.sum().toDouble() / quiz.scores.size).roundToInt()
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "$avg%",
          style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.dimColors.accentGoldBright,
        )
        Text(
          text =
            when {
              avg >= 80 -> "Seasoned shopper! You know Dhaka market rates."
              avg >= 50 -> "Not bad — a little more practice and you'll never overpay."
              else -> "Keep Market Watch handy on your next grocery run!"
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { onCopyScore("My Dhaka Market Watch Price Quiz accuracy: $avg%!") },
            shape = RoundedCornerShape(14.dp),
          ) {
            Text("Copy Score")
          }
          OutlinedButton(onClick = onRestart, shape = RoundedCornerShape(14.dp)) {
            Text("Play Again")
          }
        }
      }
    } else {
      val round = rounds[quiz.roundIndex]
      val item = uiState.allItems.find { it.id == round.itemId } ?: uiState.allItems.first()
      val lo = (item.minPrice * round.quantity).roundToInt()
      val hi = (item.maxPrice * round.quantity).roundToInt()
      val acc = MarketWatchViewModel.computeQuizAccuracy(quiz.guessBdt, lo, hi)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ProduceArtwork(
          drawableRes = ProduceIconRegistry.drawableFor(round.itemId),
          size = 56.dp,
          accentColor = categoryTint(item.category),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Round ${quiz.roundIndex + 1} of ${rounds.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.dimColors.accentGoldBright,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "How much for ${round.prompt}?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text = "Your Offer",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "৳${quiz.guessBdt}",
          style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.dimColors.accentGoldBright,
        )
      }
      val sliderMax = kotlin.math.max(250f, ((hi * 1.75f) / 50f).roundToInt() * 50f)
      val stepSize = if (sliderMax > 600f) 10f else 5f
      val clampedGuess = quiz.guessBdt.toFloat().coerceIn(5f, sliderMax)
      Slider(
        value = clampedGuess,
        onValueChange = { onGuessChanged(((it / stepSize).roundToInt() * stepSize).toInt().coerceAtLeast(5)) },
        valueRange = 5f..sliderMax,
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.dimColors.accentGoldBright,
            activeTrackColor = MaterialTheme.colorScheme.primary,
          ),
      )

      if (!quiz.revealed) {
        Button(
          onClick = onReveal,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Lock In Offer")
        }
      } else {
        val badgeColor =
          when {
            acc >= 100 -> MaterialTheme.dimColors.readyGreen
            acc >= 70 -> MaterialTheme.dimColors.accentGoldBright
            else -> MaterialTheme.colorScheme.error
          }
        val badgeText =
          when {
            acc >= 100 -> "SPOT ON! (100%)"
            acc >= 70 -> "CLOSE! ($acc%)"
            else -> "OFF TARGET ($acc%)"
          }
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(badgeColor.copy(alpha = 0.14f))
              .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
              .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = badgeColor,
          )
          Text(
            text =
              when {
                quiz.guessBdt in lo..hi ->
                  "Right inside today's usual range of ${MarketFormatting.formatBdtRange(lo, hi)}."
                quiz.guessBdt > hi ->
                  "৳${quiz.guessBdt - hi} above today's usual range of ${MarketFormatting.formatBdtRange(lo, hi)}."
                else ->
                  "৳${lo - quiz.guessBdt} below today's usual range of ${MarketFormatting.formatBdtRange(lo, hi)}."
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Spacer(Modifier.height(10.dp))
        Button(
          onClick = onNext,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(if (quiz.roundIndex == rounds.lastIndex) "See Final Score" else "Next Item")
        }
      }
    }
  }
}

@Composable
internal fun SeasonalCalendarPanel(
  uiState: MarketWatchUiState,
  contentPadding: PaddingValues,
  onSelectSeason: (SeasonId) -> Unit,
  onItemClick: (MarketItem) -> Unit,
) {
  val byId = remember(uiState.allItems) { uiState.allItems.associateBy { it.id } }
  val seasonItemIds = MarketCatalog.seasonItems[uiState.selectedSeason].orEmpty()
  val seasonProduce = remember(seasonItemIds, byId) { seasonItemIds.mapNotNull { byId[it] } }
  val yearRoundNames =
    remember(byId) {
      MarketCatalog.yearRoundStaples.mapNotNull { byId[it]?.englishName }.joinToString(", ")
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "season_header", contentType = "season_header") {
      GlassCard {
        Text(
          text = "Seasonal Produce Calendar",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Six seasons of Bangladesh. In-season produce is fresher and usually costs less.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SeasonId.entries.forEach { season ->
            val selected = season == uiState.selectedSeason
            val isNow = season == uiState.currentSeason
            val shape = RoundedCornerShape(14.dp)
            Column(
              modifier =
                Modifier
                  .clip(shape)
                  .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                  )
                  .border(
                    width = 1.dp,
                    color =
                      if (selected) MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.65f)
                      else MaterialTheme.dimColors.cardBorderSubtle,
                    shape = shape,
                  )
                  .clickable { onSelectSeason(season) }
                  .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = season.displayName,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurface,
                )
                if (isNow) {
                  Box(
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.dimColors.readyGreen.copy(alpha = 0.22f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                  ) {
                    Text(
                      text = "NOW",
                      style = MaterialTheme.typography.labelSmall,
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.dimColors.readyGreen,
                    )
                  }
                }
              }
              Text(
                text = season.calendarSpan,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    val pairs = seasonProduce.chunked(2)
    items(
      items = pairs,
      key = { pair -> pair.joinToString("_") { it.id } },
      contentType = { "season_pair" },
    ) { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { item ->
          GlassRowContainer(
            modifier = Modifier.weight(1f),
            cornerRadius = 18.dp,
            onClick = { onItemClick(item) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ProduceArtwork(
                drawableRes = ProduceIconRegistry.drawableFor(item.id),
                size = 44.dp,
                accentColor = categoryTint(item.category),
                available = item.isAvailable,
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = item.englishName,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (item.isAvailable) "${item.formatPrice()} ${item.unit.shortLabel}"
                    else "In ${item.returnsInSeason.orEmpty()}",
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  fontWeight = FontWeight.Medium,
                  color = if (item.isAvailable) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
        }
        if (rowItems.size == 1) {
          Spacer(Modifier.weight(1f))
        }
      }
    }

    item(key = "year_round_staples", contentType = "staples") {
      GlassCard {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.dimColors.readyGreen,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Available Year-Round",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text = yearRoundNames,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
