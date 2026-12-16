package com.dim.android.news.ui

import android.content.Intent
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import com.dim.android.security.SecurityGuard
import com.dim.android.ui.components.RemoteImage
import com.dim.android.news.model.CurrencySnapshot
import com.dim.android.news.model.NewsArticle
import com.dim.android.news.model.NewsSection
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.dimColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun NewsBriefTab(
  newsVm: NewsBriefViewModel,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  onCopyText: (String) -> Unit = {},
  onSaveToNotes: (title: String, body: String) -> Unit = { _, _ -> },
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val uiState by newsVm.uiState.collectAsState()
  var selectedArticle by remember { mutableStateOf<NewsArticle?>(null) }
  var showConverter by remember { mutableStateOf(false) }
  var showFacts by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    newsVm.ensureFresh()
  }

  val dhakaDate = remember {
    val fmt = SimpleDateFormat("EEEE, d MMMM", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("Asia/Dhaka")
    fmt.format(Date())
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header card
    item(key = "brief_header") {
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Daily Brief",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (uiState.lastUpdatedMs > 0L) "$dhakaDate · Updated ${formatRelativeTime(uiState.lastUpdatedMs)}"
                  else "$dhakaDate · Bangladesh, World, Tech & Sport",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = newsVm::refreshNow,
              enabled = !uiState.isRefreshing,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
              if (uiState.isRefreshing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(if (uiState.isRefreshing) "Syncing" else "Refresh")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = uiState.isSpeakingBrief,
              onClick = { newsVm.toggleCommuteAudioBrief() },
              label = {
                Text(if (uiState.isSpeakingBrief) "Stop Brief" else "Commute Audio")
              },
              leadingIcon = {
                Icon(
                  if (uiState.isSpeakingBrief) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
            )
            FilterChip(
              selected = showConverter,
              onClick = { showConverter = !showConverter },
              label = { Text("FX Converter") },
              leadingIcon = {
                Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, modifier = Modifier.size(16.dp))
              },
            )
            FilterChip(
              selected = showFacts,
              onClick = { showFacts = !showFacts },
              label = { Text("Did You Know") },
              leadingIcon = {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
              },
            )
          }
        }
      }
    }

    // Dhaka Daily Street · Market & FX Pulse
    if (uiState.marketPulse.isNotEmpty()) {
      item(key = "dhaka_daily_street") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Rounded.Storefront,
                  contentDescription = null,
                  tint = MaterialTheme.dimColors.accentGoldBright,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (uiState.hasUserMarketList) "Dhaka Daily Street · My List" else "Dhaka Daily Street",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              if (uiState.currencySnapshot.convert(1.0, "USD", "BDT") > 0.0) {
                Text(
                  text = "1 USD ≈ ৳${String.format(Locale.US, "%.1f", uiState.currencySnapshot.convert(1.0, "USD", "BDT"))}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.dimColors.accentGoldBright,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              uiState.marketPulse.forEach { mover ->
                Column(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(12.dp))
                      .background(
                        if (mover.isFromUserList) MaterialTheme.dimColors.accentGold.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                      )
                      .border(
                        1.dp,
                        if (mover.isFromUserList) MaterialTheme.dimColors.accentGold.copy(alpha = 0.55f)
                        else MaterialTheme.dimColors.cardBorderSubtle,
                        RoundedCornerShape(12.dp),
                      )
                      .padding(horizontal = 10.dp, vertical = 7.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = mover.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                  )
                  if (!mover.qtyHint.isNullOrBlank()) {
                    Text(
                      text = mover.qtyHint,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                    )
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "${mover.priceLabel}/${mover.unitLabel}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.dimColors.accentGoldBright,
                      fontWeight = FontWeight.Bold,
                    )
                    if (mover.deltaPct != 0) {
                      val up = mover.deltaPct > 0
                      Text(
                        text = if (up) "+${mover.deltaPct}%" else "${mover.deltaPct}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (up) Color(0xFFFF6B6B) else Color(0xFF34D399),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Optional Currency Converter panel
    if (showConverter) {
      item(key = "brief_fx") {
        CurrencyConverterCard(snapshot = uiState.currencySnapshot)
      }
    }

    // Optional Daily Facts panel
    if (showFacts) {
      item(key = "brief_facts") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = if (uiState.isLiveFacts) "Live Did You Know" else "Today's Quick Facts",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = if (uiState.isLiveFacts) "Wikipedia On This Day & Live Trivia" else "Rotates daily · tap Shuffle for more",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = newsVm::refreshFactsNow,
                enabled = !uiState.isRefreshingFacts,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              ) {
                if (uiState.isRefreshingFacts) {
                  CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text("Fresh", style = MaterialTheme.typography.labelSmall)
              }
            }
            uiState.dailyFacts.forEach { fact ->
              val accent = NewsSection.accentForKey(fact.section)
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = fact.section.uppercase(Locale.US),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = accent,
                )
                Text(
                  text = fact.headline,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = fact.detail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    // Search + Section Chips
    item(key = "brief_controls") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = newsVm::setSearchQuery,
          modifier = Modifier.fillMaxWidth(),
          placeholder = { Text("Filter headlines or sources...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { newsVm.setSearchQuery("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          NewsSection.entries.forEach { section ->
            val label =
              if (section == NewsSection.SAVED && uiState.savedIds.isNotEmpty()) {
                "${section.label} (${uiState.savedIds.size})"
              } else {
                section.label
              }
            FilterChip(
              selected = uiState.selectedSection == section,
              onClick = { newsVm.selectSection(section) },
              label = { Text(label) },
            )
          }
        }
      }
    }

    if (uiState.errorMessage != null && uiState.filteredArticles.isEmpty()) {
      item(key = "brief_error") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              Icons.Rounded.Newspaper,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = uiState.errorMessage ?: "No stories available",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = newsVm::refreshNow, shape = RoundedCornerShape(12.dp)) {
              Text("Try Again")
            }
          }
        }
      }
    } else if (uiState.filteredArticles.isEmpty()) {
      item(key = "brief_empty") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (uiState.isRefreshing) {
              CircularProgressIndicator(modifier = Modifier.size(28.dp))
              Text(
                text = "Fetching live headlines from Bangladesh & global feeds...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Icon(
                Icons.Rounded.Newspaper,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
              )
              Text(
                text =
                  if (uiState.selectedSection == NewsSection.SAVED) "No bookmarked stories yet"
                  else "No matching headlines",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    } else {
      items(uiState.filteredArticles, key = { it.id }) { article ->
        val isSaved = article.id in uiState.savedIds
        NewsStoryCard(
          article = article,
          isSaved = isSaved,
          onClick = { selectedArticle = article },
          onToggleSave = {
            newsVm.toggleSaved(article.id)
            onShowMessage(if (isSaved) "Removed from Saved" else "Saved for later")
          },
        )
      }
    }
  }

  selectedArticle?.let { article ->
    val isSaved = article.id in uiState.savedIds
    NewsReaderDialog(
      article = article,
      isSaved = isSaved,
      onDismiss = { selectedArticle = null },
      onToggleSave = {
        newsVm.toggleSaved(article.id)
        onShowMessage(if (isSaved) "Removed from Saved" else "Saved for later")
      },
      onSaveToNotes = {
        val noteBody =
          buildString {
            append(article.summary.ifBlank { article.title })
            append("\n\nSource: ${article.source} (${article.section})")
            append("\nLink: ${article.link}")
          }
        onSaveToNotes(article.title, noteBody)
        selectedArticle = null
      },
      onCopyLink = {
        onCopyText(article.link)
      },
      onOpenUrl = { url ->
        if (!SecurityGuard.safeOpenExternalUrl(context, url)) {
          onShowMessage("Blocked unsafe or invalid link")
        }
      },
    )
  }
}

@Composable
private fun NewsStoryCard(
  article: NewsArticle,
  isSaved: Boolean,
  onClick: () -> Unit,
  onToggleSave: () -> Unit,
) {
  val accent = NewsSection.accentForKey(article.section)
  val dim = MaterialTheme.dimColors

  GlassCard(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    contentPadding = PaddingValues(0.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      NewsVisualBanner(
        imageUrl = article.imageUrl,
        section = article.section,
        source = article.source,
        accent = accent,
        heightDp = if (!article.imageUrl.isNullOrBlank()) 156 else 72,
      )
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(modifier = Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(accent))
          Text(
            text = article.section,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
          )
          Text(
            text = "· ${article.source}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "· ${formatRelativeTime(article.publishedAtMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onToggleSave, modifier = Modifier.size(28.dp)) {
          Icon(
            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            contentDescription = if (isSaved) "Remove bookmark" else "Bookmark story",
            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Text(
        text = article.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )

      if (article.summary.isNotBlank()) {
        Text(
          text = article.summary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (article.alsoReportedBy.isNotEmpty() || !article.tag.isNullOrBlank()) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (!article.tag.isNullOrBlank()) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(accent.copy(alpha = 0.14f))
                  .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = article.tag,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Medium,
              )
            }
          }
          if (article.alsoReportedBy.isNotEmpty()) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                  .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(8.dp))
                  .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = "+${article.alsoReportedBy.size} more source${if (article.alsoReportedBy.size > 1) "s" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun NewsVisualBanner(
  imageUrl: String?,
  section: String,
  source: String,
  accent: Color,
  heightDp: Int,
) {
  val sectionIcon =
    when (section.lowercase(Locale.US)) {
      "bangladesh" -> Icons.Rounded.Flag
      "tech" -> Icons.Rounded.Memory
      "sport" -> Icons.Rounded.SportsSoccer
      else -> Icons.Rounded.Public
    }
  val initials =
    source
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercase() }
      .ifBlank { "NB" }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(heightDp.dp)
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                accent.copy(alpha = 0.24f),
                MaterialTheme.colorScheme.surfaceContainerHigh,
                accent.copy(alpha = 0.10f),
              ),
          ),
        ),
  ) {
    if (!imageUrl.isNullOrBlank()) {
      RemoteImage(
        url = imageUrl,
        contentDescription = source,
        modifier = Modifier.fillMaxSize(),
        fallback = {
          NewsEditorialBannerFallback(
            sectionIcon = sectionIcon,
            initials = initials,
            source = source,
            accent = accent,
          )
        },
      )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
              ),
            ),
      )
    } else {
      NewsEditorialBannerFallback(
        sectionIcon = sectionIcon,
        initials = initials,
        source = source,
        accent = accent,
      )
    }

    Box(
      modifier =
        Modifier
          .align(Alignment.BottomStart)
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color.Black.copy(alpha = 0.56f))
          .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
      Text(
        text = section.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
    }
  }
}

@Composable
private fun NewsEditorialBannerFallback(
  sectionIcon: androidx.compose.ui.graphics.vector.ImageVector,
  initials: String,
  source: String,
  accent: Color,
) {
  Row(
    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.22f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = initials,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.ExtraBold,
          color = accent,
        )
      }
      Text(
        text = source,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = sectionIcon,
      contentDescription = null,
      tint = accent.copy(alpha = 0.35f),
      modifier = Modifier.size(34.dp),
    )
  }
}

@Composable
private fun CurrencyConverterCard(snapshot: CurrencySnapshot) {
  var amountText by remember { mutableStateOf("100") }
  var fromCode by remember { mutableStateOf("USD") }
  var toCode by remember { mutableStateOf("BDT") }

  val amount = amountText.toDoubleOrNull() ?: 0.0
  val converted = snapshot.convert(amount, fromCode, toCode)
  val quickCodes = remember { listOf("BDT", "USD", "EUR", "GBP", "INR", "SAR", "AED", "MYR", "SGD") }

  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Currency Converter",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
          onClick = {
            val tmp = fromCode
            fromCode = toCode
            toCode = tmp
          },
        ) {
          Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Swap")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = amountText,
          onValueChange = { if (it.length <= 12) amountText = it },
          modifier = Modifier.weight(1f),
          label = { Text(fromCode) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(12.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = toCode,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = String.format(Locale.US, "%,.2f", converted),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        quickCodes.forEach { code ->
          FilterChip(
            selected = fromCode == code,
            onClick = {
              if (code == toCode) toCode = fromCode
              fromCode = code
            },
            label = { Text(code) },
          )
        }
      }
    }
  }
}

@Composable
private fun NewsReaderDialog(
  article: NewsArticle,
  isSaved: Boolean,
  onDismiss: () -> Unit,
  onToggleSave: () -> Unit,
  onSaveToNotes: () -> Unit,
  onCopyLink: () -> Unit,
  onOpenUrl: (String) -> Unit,
) {
  val accent = NewsSection.accentForKey(article.section)
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
      cornerRadius = 24.dp,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(modifier = Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(accent))
            Text(
              text = "${article.section} · ${article.source}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = accent,
            )
          }
          Row {
            IconButton(onClick = onToggleSave) {
              Icon(
                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "Bookmark",
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close")
            }
          }
        }

        Text(
          text = article.title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
          text = "Published ${formatRelativeTime(article.publishedAtMs)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (article.summary.isNotBlank()) {
          Text(
            text = article.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        if (article.alsoReportedBy.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Also Covered By",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            article.alsoReportedBy.forEach { ref ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                    .clickable { onOpenUrl(ref.link) }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = ref.source,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = ref.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  Icons.AutoMirrored.Rounded.OpenInNew,
                  contentDescription = "Open article",
                  modifier = Modifier.size(16.dp),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Spacer(Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onSaveToNotes,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save Note", maxLines = 1)
          }
          OutlinedButton(
            onClick = onCopyLink,
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy link", modifier = Modifier.size(16.dp))
          }
        }

        Button(
          onClick = { onOpenUrl(article.link) },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Read Full Article", fontWeight = FontWeight.SemiBold)
        }
                }
        }
      }
    }
  }
}

private fun formatRelativeTime(timestampMs: Long): String {
  val diffMin = ((System.currentTimeMillis() - timestampMs) / 60_000L).coerceAtLeast(0L)
  return when {
    diffMin < 2L -> "just now"
    diffMin < 60L -> "${diffMin}m ago"
    diffMin < 1440L -> "${diffMin / 60L}h ago"
    else -> "${diffMin / 1440L}d ago"
  }
}
