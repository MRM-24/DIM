package com.dim.android.radar.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.security.SecurityGuard
import com.dim.android.radar.data.RadarCatalog
import com.dim.android.radar.model.RadarArea
import com.dim.android.radar.model.RadarFormatting
import com.dim.android.radar.model.RadarRepo
import com.dim.android.radar.model.RadarSortMode
import com.dim.android.ui.components.RemoteImage
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.dimColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepoRadarTab(
  radarVm: RepoRadarViewModel,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  onCopyText: (String) -> Unit = {},
  onSaveToNotes: (title: String, body: String) -> Unit = { _, _ -> },
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val uiState by radarVm.uiState.collectAsState()
  var selectedRepo by remember { mutableStateOf<RadarRepo?>(null) }
  var showStacks by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    radarVm.ensureFresh()
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header
    item(key = "radar_header") {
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
                text = "Repo Radar",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${uiState.allRepos.size} open-source projects · Trending & Alternatives",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = radarVm::refreshTrending,
              enabled = !uiState.isSyncing,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
              if (uiState.isSyncing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(if (uiState.isSyncing) "Syncing" else "Sync")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = showStacks,
              onClick = { showStacks = !showStacks },
              label = { Text("Curated Stacks") },
              leadingIcon = {
                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
              },
            )
            FilterChip(
              selected = uiState.savedOnly,
              onClick = radarVm::toggleSavedOnly,
              label = {
                Text(
                  if (uiState.savedFullNames.isNotEmpty()) "Saved (${uiState.savedFullNames.size})"
                  else "Saved",
                )
              },
              leadingIcon = {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
              },
            )
            RadarSortMode.entries.forEach { mode ->
              FilterChip(
                selected = uiState.sortMode == mode,
                onClick = { radarVm.selectSortMode(mode) },
                label = { Text(mode.label) },
              )
            }
          }
        }
      }
    }

    // Optional Curated Stacks drawer
    if (showStacks) {
      item(key = "radar_stacks") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Open-Source Replacement Stacks",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            RadarCatalog.CURATED_STACKS.forEach { stack ->
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = stack.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stack.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  stack.replacements.forEach { (_, target) ->
                    FilterChip(
                      selected = uiState.searchQuery.equals(target, ignoreCase = true),
                      onClick = {
                        radarVm.selectArea(RadarArea.ALL)
                        radarVm.setSearchQuery(target)
                        showStacks = false
                      },
                      label = { Text("Replace $target") },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Search + "Replace Paid App" quick chips + Area chips
    item(key = "radar_controls") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = radarVm::setSearchQuery,
          modifier = Modifier.fillMaxWidth(),
          placeholder = { Text("Search repos, language, or 'Notion'...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { radarVm.setSearchQuery("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
        )

        if (uiState.searchQuery.isNotBlank()) {
          OutlinedButton(
            onClick = {
              radarVm.searchGitHubLive { count ->
                onShowMessage(
                  if (count > 0) "Found $count live repositories on GitHub"
                  else "No extra live matches found right now",
                )
              }
            },
            enabled = !uiState.isLiveSearching,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
          ) {
            if (uiState.isLiveSearching) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              Spacer(Modifier.width(8.dp))
              Text("Searching GitHub...")
            } else {
              Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Search GitHub Live for \"${uiState.searchQuery.trim()}\"")
            }
          }
        }

        // Areas
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          RadarArea.entries.forEach { area ->
            FilterChip(
              selected = uiState.selectedArea == area,
              onClick = { radarVm.selectArea(area) },
              label = { Text(area.label) },
            )
          }
        }

        // Popular Alternatives strip
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Alternatives:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          RadarCatalog.POPULAR_ALTERNATIVES.forEach { product ->
            val selected = uiState.searchQuery.equals(product, ignoreCase = true)
            FilterChip(
              selected = selected,
              onClick = {
                radarVm.selectArea(RadarArea.ALL)
                radarVm.setSearchQuery(if (selected) "" else product)
              },
              label = { Text(product) },
            )
          }
        }
      }
    }

    if (uiState.filteredRepos.isEmpty()) {
      item(key = "radar_empty") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Rounded.Explore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text =
                if (uiState.savedOnly) "No saved repositories yet"
                else "No matching repositories",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Try clearing filters or tap Search GitHub Live to query GitHub directly.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(uiState.filteredRepos, key = { it.fullName }) { repo ->
        val isSaved = repo.fullName in uiState.savedFullNames
        RadarRepoCard(
          repo = repo,
          isSaved = isSaved,
          onClick = { selectedRepo = repo },
          onToggleSave = {
            radarVm.toggleSavedRepo(repo.fullName)
            onShowMessage(if (isSaved) "Removed from Saved" else "Saved repository")
          },
        )
      }
    }
  }

  selectedRepo?.let { repo ->
    val isSaved = repo.fullName in uiState.savedFullNames
    RepoDetailDialog(
      repo = repo,
      isSaved = isSaved,
      onDismiss = { selectedRepo = null },
      onToggleSave = {
        radarVm.toggleSavedRepo(repo.fullName)
        onShowMessage(if (isSaved) "Removed from Saved" else "Saved repository")
      },
      onSaveToNotes = {
        val body =
          buildString {
            append(repo.summary)
            append("\n\nGitHub: ${repo.htmlUrl}")
            append("\nStars: ${RadarFormatting.compactCount(repo.stars)} · Forks: ${RadarFormatting.compactCount(repo.forks)}")
            if (!repo.language.isNullOrBlank()) append("\nLanguage: ${repo.language}")
            if (!repo.license.isNullOrBlank()) append(" · License: ${repo.license}")
            if (repo.replaces.isNotEmpty()) append("\nReplaces: ${repo.replaces.joinToString(", ")}")
          }
        onSaveToNotes(repo.fullName, body)
        selectedRepo = null
      },
      onCopyUrl = { onCopyText(repo.htmlUrl) },
      onOpenGitHub = {
        runCatching {
          SecurityGuard.safeOpenExternalUrl(context, repo.htmlUrl)
        }
      },
    )
  }
}

@Composable
private fun RadarRepoCard(
  repo: RadarRepo,
  isSaved: Boolean,
  onClick: () -> Unit,
  onToggleSave: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val langColor = RadarFormatting.languageColor(repo.language)

  GlassCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RemoteImage(
          url = "https://github.com/${repo.owner}.png?size=96",
          contentDescription = "${repo.owner} avatar",
          modifier =
            Modifier
              .size(36.dp)
              .clip(CircleShape)
              .border(1.dp, dim.cardBorderSubtle, CircleShape),
          fallback = {
            Text(
              text = repo.owner.take(1).uppercase(),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          },
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = repo.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${repo.owner} · ${RadarArea.labelForId(repo.areaId)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              Icons.Rounded.Star,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = RadarFormatting.compactCount(repo.stars),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(onClick = onToggleSave, modifier = Modifier.size(28.dp)) {
            Icon(
              imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
              contentDescription = "Bookmark repo",
              tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Text(
        text = repo.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (!repo.language.isNullOrBlank()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(modifier = Modifier.width(3.dp).height(12.dp).clip(RoundedCornerShape(2.dp)).background(langColor))
            Text(
              text = repo.language,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Medium,
            )
          }
        }
        if (repo.weeklyStars > 0) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.TrendingUp,
              contentDescription = null,
              tint = dim.readyGreen,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "+${RadarFormatting.compactCount(repo.weeklyStars)}/wk",
              style = MaterialTheme.typography.labelSmall,
              color = dim.readyGreen,
              fontWeight = FontWeight.Medium,
            )
          }
        }
        if (!repo.license.isNullOrBlank()) {
          Text(
            text = repo.license,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (repo.replaces.isNotEmpty()) {
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp),
          ) {
            Text(
              text = "Replaces ${repo.replaces.first()}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoDetailDialog(
  repo: RadarRepo,
  isSaved: Boolean,
  onDismiss: () -> Unit,
  onToggleSave: () -> Unit,
  onSaveToNotes: () -> Unit,
  onCopyUrl: () -> Unit,
  onOpenGitHub: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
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
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RemoteImage(
            url = "https://github.com/${repo.owner}.png?size=128",
            contentDescription = "${repo.owner} avatar",
            modifier =
              Modifier
                .size(44.dp)
                .clip(CircleShape)
                .border(1.dp, dim.cardBorderSubtle, CircleShape),
            fallback = {
              Text(
                text = repo.owner.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            },
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = repo.name,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = repo.fullName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row {
            IconButton(onClick = onToggleSave) {
              Icon(
                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "Save repo",
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close")
            }
          }
        }

        Text(
          text = repo.summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )

        // Vitals grid
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VitalMetricChip("Stars", RadarFormatting.compactCount(repo.stars), Modifier.weight(1f))
          VitalMetricChip("Forks", RadarFormatting.compactCount(repo.forks), Modifier.weight(1f))
          VitalMetricChip("License", repo.license ?: "OSS", Modifier.weight(1f))
        }

        if (repo.replaces.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Open-Source Alternative To",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              repo.replaces.forEach { target ->
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                      .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                  Text(
                    text = target,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                  )
                }
              }
            }
          }
        }

        if (repo.topics.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            repo.topics.forEach { topic ->
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Text(
                  text = "#$topic",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (repo.platforms.isNotEmpty()) {
          Text(
            text = "Platforms: ${repo.platforms.joinToString(" · ")}",
            style = MaterialTheme.typography.labelSmall,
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
            onClick = onCopyUrl,
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy URL", modifier = Modifier.size(16.dp))
          }
        }

        Button(
          onClick = onOpenGitHub,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Open on GitHub", fontWeight = FontWeight.SemiBold)
        }
                }
        }
      }
    }
  }
}

@Composable
private fun VitalMetricChip(label: String, value: String, modifier: Modifier = Modifier) {
  val dim = MaterialTheme.dimColors
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
        .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(12.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
