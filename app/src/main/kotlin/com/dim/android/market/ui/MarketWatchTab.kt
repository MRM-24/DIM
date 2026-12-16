package com.dim.android.market.ui

import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dim.android.market.data.MarketCatalog
import com.dim.android.market.model.DealHighlight
import com.dim.android.market.model.MarketFilter
import com.dim.android.market.model.MarketFormatting
import com.dim.android.market.model.MarketItem
import com.dim.android.market.model.MarketRowUiModel
import com.dim.android.market.model.PriceTrend
import com.dim.android.market.model.ProduceCategory
import com.dim.android.market.model.ProduceUnit
import com.dim.android.market.model.TrendDirection
import com.dim.android.ui.theme.CoralErrorDark
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.GlassSurfaceHigh
import com.dim.android.ui.theme.GlassSurfaceHighest
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors

private const val SEGMENT_PRICES = 0
private const val SEGMENT_LIST = 1
private const val SEGMENT_LEDGER = 2
private const val SEGMENT_CHECK = 3
private const val SEGMENT_SEASONS = 4

// Pre-allocated shapes & brushes for smooth 60/120fps scrolling
private val StageShape16 = RoundedCornerShape(16.dp)
private val StageShape20 = RoundedCornerShape(20.dp)
private val ChipShape12 = RoundedCornerShape(12.dp)
private val ChipShape14 = RoundedCornerShape(14.dp)
private val BadgeShape8 = RoundedCornerShape(8.dp)
private val DockShape = RoundedCornerShape(22.dp)
private val DockBgBrush =
  Brush.horizontalGradient(
    colors = listOf(Color(0xF5192031), Color(0xF51D2437)),
  )
private val DockBorderBrush =
  Brush.horizontalGradient(
    colors = listOf(Color(0x80F7B731), Color(0x45FFD166), Color(0x66F7B731)),
  )

@Composable
fun MarketWatchTab(
  marketVm: MarketWatchViewModel,
  contentPadding: PaddingValues,
  onCopyText: (String) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val uiState by marketVm.uiState.collectAsState()
  val context = LocalContext.current
  var selectedSegment by rememberSaveable { mutableIntStateOf(SEGMENT_PRICES) }
  var inspectedItem by remember { mutableStateOf<MarketItem?>(null) }

  val layoutDirection = LocalLayoutDirection.current
  val startPad = contentPadding.calculateStartPadding(layoutDirection)
  val endPad = contentPadding.calculateEndPadding(layoutDirection)
  val topPad = contentPadding.calculateTopPadding()
  val bottomPad = contentPadding.calculateBottomPadding()

  val pricesListPadding =
    remember(startPad, endPad, bottomPad, uiState.cartLines.isNotEmpty()) {
      PaddingValues(
        start = startPad,
        end = endPad,
        top = 4.dp,
        bottom = bottomPad + if (uiState.cartLines.isNotEmpty()) 78.dp else 4.dp,
      )
    }
  val standardChildPadding =
    remember(startPad, endPad, bottomPad) {
      PaddingValues(start = startPad, end = endPad, top = 4.dp, bottom = bottomPad)
    }

  Column(modifier = Modifier.fillMaxSize()) {
    MarketSegmentedBar(
      selectedSegment = selectedSegment,
      cartCount = uiState.cartLines.size,
      onSelectSegment = { selectedSegment = it },
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(start = startPad, end = endPad, top = topPad, bottom = 8.dp),
    )

    Box(
      modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
      Crossfade(
        targetState = selectedSegment,
        animationSpec = tween(durationMillis = 150),
        label = "market_watch_segment",
      ) { segment ->
        when (segment) {
          SEGMENT_PRICES ->
            MarketPricesBoard(
              uiState = uiState,
              contentPadding = pricesListPadding,
              onRefresh = { marketVm.refreshPrices(onShowMessage) },
              onSearchChanged = marketVm::onSearchQueryChanged,
              onFilterSelected = marketVm::onFilterSelected,
              onItemClick = { inspectedItem = it },
              onAdd = marketVm::addToCart,
              onDecrement = marketVm::decrementCart,
            )
          SEGMENT_LIST ->
            ShoppingListPanel(
              uiState = uiState,
              contentPadding = standardChildPadding,
              onAdd = marketVm::addToCart,
              onDecrement = marketVm::decrementCart,
              onRemove = marketVm::removeFromCart,
              onClear = {
                marketVm.clearCart()
                onShowMessage("Shopping list cleared")
              },
              onCopyList = {
                val text = marketVm.buildShareableListText()
                if (text.isNotBlank()) onCopyText(text)
              },
              onShareList = {
                val text = marketVm.buildShareableListText()
                if (text.isNotBlank()) {
                  val sendIntent =
                    Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_SUBJECT, "Market Watch Shopping List")
                      putExtra(Intent.EXTRA_TEXT, text)
                    }
                  runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Share Shopping List"))
                  }.onFailure {
                    onCopyText(text)
                  }
                }
              },
              onBrowsePrices = { selectedSegment = SEGMENT_PRICES },
            )
          SEGMENT_LEDGER ->
            ExpenseLedgerPanel(
              marketItems = uiState.allItems,
              contentPadding = standardChildPadding,
              onCopyText = onCopyText,
              onShowMessage = onShowMessage,
            )
          SEGMENT_CHECK ->
            PriceCheckAndQuizPanel(
              uiState = uiState,
              contentPadding = standardChildPadding,
              onSelectCheckerItem = marketVm::selectCheckerItem,
              onSetCheckerQuantity = marketVm::setCheckerQuantity,
              onSetCheckerPaid = marketVm::setCheckerPaidInput,
              onEvaluateVerdict = marketVm::evaluateCheckerVerdict,
              onShareVerdict = { summary ->
                val sendIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, summary)
                  }
                runCatching {
                  context.startActivity(Intent.createChooser(sendIntent, "Share Price Check"))
                }.onFailure {
                  onCopyText(summary)
                }
              },
              onQuizGuessChanged = marketVm::setQuizGuess,
              onQuizReveal = marketVm::revealQuizRound,
              onQuizNext = marketVm::nextQuizRound,
              onQuizRestart = marketVm::restartQuiz,
              onCopyQuizScore = { scoreText -> onCopyText(scoreText) },
            )
          else ->
            SeasonalCalendarPanel(
              uiState = uiState,
              contentPadding = standardChildPadding,
              onSelectSeason = marketVm::onSeasonSelected,
              onItemClick = { item -> inspectedItem = item },
            )
        }
      }

      // Sleek Floating Shopping List Dock on Prices tab when cart has items
      androidx.compose.animation.AnimatedVisibility(
        visible = selectedSegment == SEGMENT_PRICES && uiState.cartLines.isNotEmpty(),
        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 },
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .padding(start = startPad, end = endPad, bottom = bottomPad + 6.dp),
      ) {
        FloatingCartDock(
          itemCount = uiState.cartLines.size,
          expectedTotal = MarketFormatting.formatBdtRange(uiState.cartMinTotal, uiState.cartMaxTotal),
          carryCash = uiState.carryCashTotal,
          onOpenList = { selectedSegment = SEGMENT_LIST },
        )
      }
    }
  }

  inspectedItem?.let { item ->
    val liveItem = uiState.allItems.find { it.id == item.id } ?: item
    val qtyInCart = uiState.cartQuantities[liveItem.id] ?: 0.0
    MarketItemDetailDialog(
      item = liveItem,
      currentCartQty = qtyInCart,
      onSetQuantity = { qty ->
        marketVm.setCartQuantity(liveItem.id, qty)
        onShowMessage(
          if (qty > 0.0) {
            "Updated ${liveItem.englishName} (${MarketFormatting.formatQuantity(liveItem.unit, qty)})"
          } else {
            "Removed ${liveItem.englishName} from list"
          },
        )
      },
      onDismiss = { inspectedItem = null },
    )
  }
}

@Composable
private fun FloatingCartDock(
  itemCount: Int,
  expectedTotal: String,
  carryCash: Int,
  onOpenList: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(DockShape)
        .background(DockBgBrush)
        .border(1.dp, DockBorderBrush, DockShape)
        .clickable(onClick = onOpenList)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Image(
      painter = painterResource(id = ProduceIconRegistry.marketToteRes),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      modifier = Modifier.size(34.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "$itemCount ${if (itemCount == 1) "item" else "items"} · $expectedTotal",
        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Text(
        text = "Carry ৳$carryCash with 10% buffer",
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
    Row(
      modifier =
        Modifier
          .clip(RoundedCornerShape(14.dp))
          .background(MaterialTheme.colorScheme.primary)
          .padding(horizontal = 12.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "List",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimary,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

@Composable
private fun MarketSegmentedBar(
  selectedSegment: Int,
  cartCount: Int,
  onSelectSegment: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dim = MaterialTheme.dimColors
  val barShape = RoundedCornerShape(20.dp)

  Row(
    modifier =
      modifier
        .clip(barShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f))
        .border(width = 1.dp, color = dim.cardBorderSubtle, shape = barShape)
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    MarketSegmentPill(
      label = "Prices",
      icon = Icons.Rounded.Storefront,
      selected = selectedSegment == SEGMENT_PRICES,
      badge = 0,
      onClick = { onSelectSegment(SEGMENT_PRICES) },
      modifier = Modifier.weight(1f),
    )
    MarketSegmentPill(
      label = "List",
      icon = Icons.Rounded.ShoppingCart,
      selected = selectedSegment == SEGMENT_LIST,
      badge = cartCount,
      onClick = { onSelectSegment(SEGMENT_LIST) },
      modifier = Modifier.weight(1f),
    )
    MarketSegmentPill(
      label = "Ledger",
      icon = Icons.Rounded.AccountBalanceWallet,
      selected = selectedSegment == SEGMENT_LEDGER,
      badge = 0,
      onClick = { onSelectSegment(SEGMENT_LEDGER) },
      modifier = Modifier.weight(1f),
    )
    MarketSegmentPill(
      label = "Check",
      icon = Icons.Rounded.Verified,
      selected = selectedSegment == SEGMENT_CHECK,
      badge = 0,
      onClick = { onSelectSegment(SEGMENT_CHECK) },
      modifier = Modifier.weight(1f),
    )
    MarketSegmentPill(
      label = "Seasons",
      icon = Icons.Rounded.CalendarMonth,
      selected = selectedSegment == SEGMENT_SEASONS,
      badge = 0,
      onClick = { onSelectSegment(SEGMENT_SEASONS) },
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun MarketSegmentPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  badge: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pillShape = RoundedCornerShape(15.dp)
  val bgColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
      animationSpec = tween(durationMillis = 160),
      label = "market_seg_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.55f) else Color.Transparent,
      animationSpec = tween(durationMillis = 160),
      label = "market_seg_border",
    )
  val fgColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(durationMillis = 160),
      label = "market_seg_fg",
    )

  Row(
    modifier =
      modifier
        .clip(pillShape)
        .background(bgColor)
        .border(width = 1.dp, color = borderColor, shape = pillShape)
        .clickable(
          role = Role.Tab,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onClick,
        )
        .padding(horizontal = 6.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = fgColor,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontSize = 11.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = fgColor,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
    if (badge > 0) {
      Box(
        modifier =
          Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "$badge",
          style = MaterialTheme.typography.labelSmall,
          fontSize = 9.5.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimary,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun MarketPricesBoard(
  uiState: MarketWatchUiState,
  contentPadding: PaddingValues,
  onRefresh: () -> Unit,
  onSearchChanged: (String) -> Unit,
  onFilterSelected: (MarketFilter) -> Unit,
  onItemClick: (MarketItem) -> Unit,
  onAdd: (String) -> Unit,
  onDecrement: (String) -> Unit,
) {
  val dim = MaterialTheme.dimColors

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Editorial Market Hero Header
    item(key = "market_hero", contentType = "hero") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ProduceArtwork(
          drawableRes = ProduceIconRegistry.marketBasketRes,
          size = 48.dp,
          accentColor = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Dhaka Market Watch",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StatusPill(
              text = uiState.lastUpdatedLabel,
              accentColor = if (uiState.isOffline) dim.warningAmber else dim.readyGreen,
              containerColor = if (uiState.isOffline) dim.warningContainer else dim.readyContainer,
              borderColor = if (uiState.isOffline) dim.warningBorder else dim.readyBorder,
              icon = if (uiState.isOffline) Icons.Rounded.CloudOff else null,
              showDot = !uiState.isOffline,
            )
            Text(
              text = "${uiState.allItems.size} items",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Box(
          modifier =
            Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
              .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
              .clickable(enabled = !uiState.isRefreshing, onClick = onRefresh),
          contentAlignment = Alignment.Center,
        ) {
          if (uiState.isRefreshing) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.dimColors.accentGoldBright,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Refresh live TCB prices",
              tint = MaterialTheme.dimColors.accentGoldBright,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }

    // Best Value Today Visual Strip
    if (uiState.deals.isNotEmpty() && uiState.searchQuery.isBlank() && uiState.selectedFilter == MarketFilter.ALL) {
      item(key = "deals_section", contentType = "deals") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Best Value Today",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "TCB & Seasonal",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(uiState.deals, key = { it.item.id }) { deal ->
              DealHighlightCard(
                deal = deal,
                onClick = { onItemClick(deal.item) },
              )
            }
          }
        }
      }
    }

    // Search & Category Filters
    item(key = "search_and_filters", contentType = "filters") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = onSearchChanged,
          placeholder = { Text("Search potato, alu, begun, mango...") },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchChanged("") }) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Clear search",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MarketFilter.entries.forEach { filter ->
            val selected = uiState.selectedFilter == filter
            Box(
              modifier =
                Modifier
                  .clip(ChipShape14)
                  .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                  )
                  .border(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.65f) else dim.cardBorderSubtle,
                    shape = ChipShape14,
                  )
                  .clickable { onFilterSelected(filter) }
                  .padding(horizontal = 13.dp, vertical = 8.dp),
            ) {
              Text(
                text = filter.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }

    if (uiState.filteredRows.isEmpty()) {
      item(key = "empty_search", contentType = "empty") {
        GlassCard {
          Text(
            text = "No items matched \"${uiState.searchQuery}\". Try Potato, Onion, Brinjal, or Spinach.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(
        items = uiState.filteredRows,
        key = { it.item.id },
        contentType = { "produce_row" },
      ) { row ->
        MarketPriceRow(
          row = row,
          onClick = { onItemClick(row.item) },
          onAdd = { onAdd(row.item.id) },
          onDecrement = { onDecrement(row.item.id) },
        )
      }
    }

    // Compact Source Note
    item(key = "market_disclaimer", contentType = "footer") {
      GlassCard(contentPadding = PaddingValues(14.dp)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.dimColors.accentGoldBright,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text =
              "Key staple prices refresh from Trading Corporation of Bangladesh (TCB) Dhaka daily retail reports. Other items display Dhaka retail estimates; local shop prices vary slightly by area and quality.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
internal fun ProduceArtwork(
  @DrawableRes drawableRes: Int,
  size: Dp,
  accentColor: Color,
  available: Boolean = true,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .size(size)
        .clip(StageShape16)
        .background(
          if (available) accentColor.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
        )
        .border(
          width = 1.dp,
          color = if (available) accentColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
          shape = StageShape16,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = drawableRes),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      modifier =
        Modifier
          .size(size * 0.80f)
          .alpha(if (available) 1f else 0.45f),
    )
  }
}

@Composable
private fun DealHighlightCard(
  deal: DealHighlight,
  onClick: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val badgeBg = if (deal.isPriceDrop) dim.readyContainer else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
  val badgeFg = if (deal.isPriceDrop) dim.readyGreen else MaterialTheme.dimColors.accentGoldBright

  GlassCard(
    modifier = Modifier.width(156.dp),
    cornerRadius = 20.dp,
    highlighted = deal.isPriceDrop,
    highlightColor = if (deal.isPriceDrop) MaterialTheme.dimColors.readyGreen else MaterialTheme.colorScheme.primary,
    contentPadding = PaddingValues(12.dp),
    onClick = onClick,
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      ProduceArtwork(
        drawableRes = ProduceIconRegistry.drawableFor(deal.item.id),
        size = 62.dp,
        accentColor = badgeFg,
        modifier = Modifier.align(Alignment.CenterStart),
      )
      Box(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .clip(BadgeShape8)
            .background(badgeBg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
      ) {
        Text(
          text = deal.tag,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = badgeFg,
        )
      }
    }
    Spacer(Modifier.height(10.dp))
    Text(
      text = deal.item.englishName,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    deal.item.localDisplayHint?.let { hint ->
      Text(
        text = hint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.height(4.dp))
    Text(
      text = "${deal.item.formatPrice()} ${deal.item.unit.perLabel}",
      style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.dimColors.accentGoldBright,
      maxLines = 1,
    )
    Text(
      text = deal.note,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun MarketPriceRow(
  row: MarketRowUiModel,
  onClick: () -> Unit,
  onAdd: () -> Unit,
  onDecrement: () -> Unit,
) {
  val item = row.item
  val subtitle =
    buildString {
      item.localDisplayHint?.let {
        append(it)
        append(" · ")
      }
      append(item.formatSubUnit())
    }

  GlassRowContainer(
    selected = row.qtyInCart > 0.0,
    cornerRadius = 18.dp,
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ProduceArtwork(
        drawableRes = ProduceIconRegistry.drawableFor(item.id),
        size = 52.dp,
        accentColor = categoryTint(item.category),
        available = item.isAvailable,
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = item.englishName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = if (item.isAvailable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          row.weekTrend?.let { trend ->
            TrendChip(trend = trend)
          }
          if (item.isAvailable && row.weekTrend == null) {
            Text(
              text = row.freshness.label,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              color = if (row.freshness.isStale) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
          }
        }
      }

      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = item.formatPrice(),
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.Bold,
          color = if (item.isAvailable) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
          textDecoration = if (row.freshness.isStale) TextDecoration.LineThrough else TextDecoration.None,
        )

        if (item.isAvailable) {
          if (row.qtyInCart <= 0.0) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                  .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                  .clickable(onClick = onAdd)
                  .padding(horizontal = 11.dp, vertical = 4.dp),
            ) {
              Text(
                text = "+ Add",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.dimColors.accentGoldBright,
              )
            }
          } else {
            CompactQuantityStepper(
              label = row.formattedCartQty,
              onDecrement = onDecrement,
              onIncrement = onAdd,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun CompactQuantityStepper(
  label: String,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .clip(RoundedCornerShape(50))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.50f), RoundedCornerShape(50))
        .padding(horizontal = 4.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(24.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .clickable(onClick = onDecrement),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Remove,
        contentDescription = "Decrease quantity",
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(14.dp),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.dimColors.accentGoldBright,
      maxLines = 1,
    )
    Box(
      modifier =
        Modifier
          .size(24.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary)
          .clickable(onClick = onIncrement),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = "Increase quantity",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

@Composable
private fun TrendChip(trend: PriceTrend) {
  val bg =
    when (trend.direction) {
      TrendDirection.UP -> MaterialTheme.colorScheme.error.copy(alpha = 0.20f)
      TrendDirection.DOWN -> MaterialTheme.dimColors.readyGreen.copy(alpha = 0.20f)
      TrendDirection.SAME -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f)
    }
  val fg =
    when (trend.direction) {
      TrendDirection.UP -> MaterialTheme.colorScheme.error
      TrendDirection.DOWN -> MaterialTheme.dimColors.readyGreen
      TrendDirection.SAME -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(6.dp))
        .background(bg)
        .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Text(
      text = trend.shortLabel(),
      style = MaterialTheme.typography.labelSmall,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      color = fg,
    )
  }
}

@Composable
private fun MarketItemDetailDialog(
  item: MarketItem,
  currentCartQty: Double,
  onSetQuantity: (Double) -> Unit,
  onDismiss: () -> Unit,
) {
  val freshness = remember(item.reportDate) { MarketCatalog.freshnessBadge(item.reportDate) }
  val weekTrend = remember(item) { MarketFormatting.computeTrend(item, item.weekRange, "last week") }
  val monthTrend = remember(item) { MarketFormatting.computeTrend(item, item.monthRange, "last month") }
  val yearTrend = remember(item) { MarketFormatting.computeTrend(item, item.yearRange, "last year") }
  val quickOptions = remember(item.unit) { MarketFormatting.quickQuantitiesFor(item.unit) }
  var selectedQty by remember(item.id, currentCartQty) {
    mutableStateOf(if (currentCartQty > 0.0) currentCartQty else item.unit.defaultAddQty)
  }
  var customInput by remember(item.id, currentCartQty) {
    mutableStateOf(
      if (currentCartQty > 0.0) currentCartQty.toString().removeSuffix(".0")
      else item.unit.defaultAddQty.toString().removeSuffix(".0"),
    )
  }

  Dialog(onDismissRequest = onDismiss) {
    GlassDialogSurface(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ProduceArtwork(
            drawableRes = ProduceIconRegistry.drawableFor(item.id),
            size = 64.dp,
            accentColor = categoryTint(item.category),
            available = item.isAvailable,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.englishName,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            val detailSub =
              buildString {
                item.localDisplayHint?.let {
                  append(it)
                  append(" · ")
                }
                append(item.category.label)
                append(" · ")
                append(item.formatSubUnit())
              }
            Text(
              text = detailSub,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Price & Freshness Banner
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(StageShape16)
              .background(MaterialTheme.colorScheme.surfaceContainerHigh)
              .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Current Retail Range",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = item.formatPrice(),
              style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.dimColors.accentGoldBright,
            )
          }
          StatusPill(
            text = freshness.label,
            accentColor = if (freshness.isStale) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.dimColors.readyGreen,
            containerColor =
              if (freshness.isStale) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
              else MaterialTheme.dimColors.readyGreen.copy(alpha = 0.18f),
            borderColor =
              if (freshness.isStale) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
              else MaterialTheme.dimColors.readyGreen.copy(alpha = 0.45f),
          )
        }

        if (weekTrend != null || monthTrend != null || yearTrend != null) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Price History",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              weekTrend?.let { TrendChip(it) }
              monthTrend?.let { TrendChip(it) }
              yearTrend?.let { TrendChip(it) }
            }
          }
        }

        Text(
          text =
            if (item.isVerifiedSource && !item.reportDate.isNullOrBlank()) {
              "Source: ${item.source} Dhaka daily retail market report (${item.reportDate}). Range reflects lowest to highest recorded retail price."
            } else {
              "Source: Dhaka retail market estimate. Not listed in the latest daily TCB sheet — verify locally before buying."
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (item.isAvailable) {
          Text(
            text = "Quantity for Shopping List",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            quickOptions.forEach { (qty, label) ->
              val isSelected = kotlin.math.abs(selectedQty - qty) < 0.001
              Box(
                modifier =
                  Modifier
                    .clip(ChipShape12)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                      selectedQty = qty
                      customInput = qty.toString().removeSuffix(".0")
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          OutlinedTextField(
            value = customInput,
            onValueChange = { raw ->
              customInput = raw
              raw.toDoubleOrNull()?.let { parsed ->
                if (parsed > 0.0) selectedQty = parsed
              }
            },
            label = { Text("Custom quantity (${item.unit.shortLabel})") },
            singleLine = true,
            keyboardOptions =
              KeyboardOptions(
                keyboardType =
                  if (item.unit == ProduceUnit.KG) KeyboardType.Decimal else KeyboardType.Number,
              ),
            shape = ChipShape14,
            modifier = Modifier.fillMaxWidth(),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (currentCartQty > 0.0) {
              TextButton(
                onClick = {
                  onSetQuantity(0.0)
                  onDismiss()
                },
              ) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
              }
              Spacer(Modifier.width(8.dp))
            }
            Button(
              onClick = {
                val finalQty =
                  if (item.unit == ProduceUnit.KG) selectedQty
                  else kotlin.math.max(1.0, kotlin.math.round(selectedQty))
                onSetQuantity(finalQty)
                onDismiss()
              },
              shape = ChipShape14,
            ) {
              val estLo = kotlin.math.round(item.minPrice * selectedQty).toInt()
              val estHi = kotlin.math.round(item.maxPrice * selectedQty).toInt()
              Text(
                text =
                  if (currentCartQty > 0.0) "Update · ${MarketFormatting.formatBdtRange(estLo, estHi)}"
                  else "Add · ${MarketFormatting.formatBdtRange(estLo, estHi)}",
              )
            }
          }
        }
      }
    }
  }
}

internal fun categoryTint(category: ProduceCategory): Color =
  when (category) {
    ProduceCategory.VEGETABLES -> Color(0xFF10B981)
    ProduceCategory.LEAFY_GREENS -> Color(0xFF5EEAD4)
    ProduceCategory.FRUITS -> Color(0xFFD98E04)
    ProduceCategory.SPICES -> Color(0xFFFF9F43)
    ProduceCategory.MEAT_FISH -> Color(0xFFE11D48)
  }
