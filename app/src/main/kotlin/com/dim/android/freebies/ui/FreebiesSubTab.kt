package com.dim.android.freebies.ui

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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.security.SecurityGuard
import com.dim.android.freebies.model.FreebieCategory
import com.dim.android.freebies.model.FreebieOffer
import com.dim.android.ui.components.RemoteImage
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.dimColors

@Composable
fun FreebiesSubTab(
  freebiesVm: FreebiesViewModel,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  onCopyText: (String) -> Unit = {},
  onSaveToNotes: (title: String, body: String) -> Unit = { _, _ -> },
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val uiState by freebiesVm.uiState.collectAsState()
  var selectedOffer by remember { mutableStateOf<FreebieOffer?>(null) }

  LaunchedEffect(Unit) {
    freebiesVm.ensureFresh()
  }

  val liveGameCount = remember(uiState.allOffers) { uiState.allOffers.count { it.categoryKey == "games" } }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "freebies_header") {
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
                text = "Freebies & Perks",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (liveGameCount > 0) "$liveGameCount free games live · AI, Cloud & Software Trials"
                  else "Steam, Epic, GOG, Ubisoft · AI, Cloud & Trials",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = freebiesVm::refreshNow,
              enabled = !uiState.isRefreshing,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
              if (uiState.isRefreshing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(if (uiState.isRefreshing) "Syncing" else "Sync")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = uiState.alertsEnabled,
              onClick = {
                freebiesVm.toggleAlerts()
                onShowMessage(
                  if (uiState.alertsEnabled) "Free game alerts muted"
                  else "Free game alerts enabled",
                )
              },
              label = { Text(if (uiState.alertsEnabled) "Drop Alerts On" else "Drop Alerts Off") },
              leadingIcon = {
                Icon(
                  imageVector =
                    if (uiState.alertsEnabled) Icons.Rounded.NotificationsActive
                    else Icons.Rounded.NotificationsOff,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
            )
            FilterChip(
              selected = uiState.hideClaimed,
              onClick = freebiesVm::toggleHideClaimed,
              label = {
                Text(
                  if (uiState.claimedIds.isNotEmpty()) "Hide Claimed (${uiState.claimedIds.size})"
                  else "Hide Claimed",
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.VisibilityOff,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
            )
          }
        }
      }
    }

    item(key = "freebies_controls") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = freebiesVm::setSearchQuery,
          modifier = Modifier.fillMaxWidth(),
          placeholder = { Text("Search Steam, Epic, GOG, AI, Cloud, Trials...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { freebiesVm.setSearchQuery("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear")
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
          FreebieCategory.entries.forEach { cat ->
            val label =
              if (cat == FreebieCategory.SAVED && uiState.savedIds.isNotEmpty()) {
                "${cat.label} (${uiState.savedIds.size})"
              } else {
                cat.label
              }
            FilterChip(
              selected = uiState.selectedCategory == cat,
              onClick = { freebiesVm.selectCategory(cat) },
              label = { Text(label) },
            )
          }
        }
      }
    }

    if (uiState.filteredOffers.isEmpty()) {
      item(key = "freebies_empty") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Rounded.CardGiftcard,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text =
                if (uiState.selectedCategory == FreebieCategory.SAVED) "No saved freebies yet"
                else "No matching offers right now",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    } else {
      items(uiState.filteredOffers, key = { it.id }) { offer ->
        val isSaved = offer.id in uiState.savedIds
        val isClaimed = offer.id in uiState.claimedIds
        FreebieOfferCard(
          offer = offer,
          isSaved = isSaved,
          isClaimed = isClaimed,
          onClick = { selectedOffer = offer },
          onToggleSave = {
            freebiesVm.toggleSaved(offer.id)
            onShowMessage(if (isSaved) "Removed from Saved" else "Offer bookmarked")
          },
          onToggleClaimed = {
            freebiesVm.toggleClaimed(offer.id)
            onShowMessage(if (isClaimed) "Marked unclaimed" else "Marked as claimed")
          },
        )
      }
    }
  }

  selectedOffer?.let { offer ->
    val isSaved = offer.id in uiState.savedIds
    FreebieDetailDialog(
      offer = offer,
      isSaved = isSaved,
      onDismiss = { selectedOffer = null },
      onToggleSave = {
        freebiesVm.toggleSaved(offer.id)
        onShowMessage(if (isSaved) "Removed from Saved" else "Offer bookmarked")
      },
      onSaveToNotes = {
        val body =
          buildString {
            append("${offer.platform} · Worth ${offer.originalPriceUsd} (${offer.endsLabel})")
            append("\n\n${offer.summary}")
            append("\n\nConditions: ${offer.conditions}")
            append("\n\nClaim: ${offer.claimUrl}")
          }
        onSaveToNotes(offer.title, body)
        selectedOffer = null
      },
      onCopyLink = { onCopyText(offer.claimUrl) },
      onClaim = {
        freebiesVm.markClaimed(offer.id)
        runCatching {
          SecurityGuard.safeOpenExternalUrl(context, offer.claimUrl)
        }
      },
    )
  }
}

@Composable
private fun FreebieOfferCard(
  offer: FreebieOffer,
  isSaved: Boolean,
  isClaimed: Boolean = false,
  onClick: () -> Unit,
  onToggleSave: () -> Unit,
  onToggleClaimed: () -> Unit = {},
) {
  val dim = MaterialTheme.dimColors
  val accent = FreebieCategory.accentForKey(offer.categoryKey)

  GlassCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RemoteImage(
        url = offer.imageUrl,
        contentDescription = offer.title,
        modifier =
          Modifier
            .size(width = 88.dp, height = 74.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(12.dp)),
        fallback = {
          Icon(
            imageVector =
              if (offer.categoryKey == "games") Icons.Rounded.SportsEsports
              else Icons.Rounded.CardGiftcard,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(30.dp),
          )
        },
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = offer.platform,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleClaimed, modifier = Modifier.size(26.dp)) {
              Icon(
                imageVector = if (isClaimed) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                contentDescription = "Mark claimed",
                tint = if (isClaimed) dim.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
              )
            }
            IconButton(onClick = onToggleSave, modifier = Modifier.size(26.dp)) {
              Icon(
                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "Save offer",
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
              )
            }
          }
        }

        Text(
          text = offer.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(dim.readyContainer)
                .border(0.75.dp, dim.readyBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Text(
              text = if (isClaimed) "CLAIMED" else "FREE",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = dim.readyGreen,
            )
          }
          if (!offer.originalPriceUsd.equals("Free", ignoreCase = true)) {
            Text(
              text = offer.originalPriceUsd,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textDecoration = TextDecoration.LineThrough,
              maxLines = 1,
            )
          }
          Text(
            text = "· ${offer.endsLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun FreebieDetailDialog(
  offer: FreebieOffer,
  isSaved: Boolean,
  onDismiss: () -> Unit,
  onToggleSave: () -> Unit,
  onSaveToNotes: () -> Unit,
  onCopyLink: () -> Unit,
  onClaim: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val accent = FreebieCategory.accentForKey(offer.categoryKey)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
      cornerRadius = 24.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = offer.platform,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
          )
          Row {
            IconButton(onClick = onToggleSave) {
              Icon(
                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "Save offer",
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close")
            }
          }
        }

        if (!offer.imageUrl.isNullOrBlank()) {
          RemoteImage(
            url = offer.imageUrl,
            contentDescription = offer.title,
            modifier =
              Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(16.dp)),
          )
        }

        Text(
          text = offer.title,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(dim.readyContainer)
                .border(1.dp, dim.readyBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              text = "FREE NOW",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = dim.readyGreen,
            )
          }
          if (!offer.originalPriceUsd.equals("Free", ignoreCase = true)) {
            Text(
              text = "Worth ${offer.originalPriceUsd}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Text(
            text = "· ${offer.endsLabel}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Text(
          text = offer.summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
              .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(14.dp))
              .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Eligibility & Claim Conditions",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = offer.conditions,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(Modifier.height(2.dp))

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
          onClick = onClaim,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Claim Offer", fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
