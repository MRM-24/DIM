package com.dim.android.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.data.AppFilterMode
import com.dim.android.data.DictationSettings
import com.dim.android.data.InstalledAppItem
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.dimColors

@Composable
fun AppFilterDialog(
  settings: DictationSettings,
  installedApps: List<InstalledAppItem>,
  loadingApps: Boolean,
  onSetMode: (AppFilterMode) -> Unit,
  onToggleApp: (String) -> Unit,
  onExcludeAllGames: () -> Unit,
  onClearSelected: () -> Unit,
  onRefreshApps: () -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var listFilter by remember { mutableIntStateOf(0) }

  val activeSet =
    if (settings.appFilterMode == AppFilterMode.ALL_EXCEPT_EXCLUDED) settings.excludedApps
    else settings.allowedApps

  val detectedGameCount = remember(installedApps) { installedApps.count { it.isGame } }

  val filteredApps =
    remember(installedApps, searchQuery, listFilter, activeSet) {
      val q = searchQuery.trim().lowercase()
      installedApps.filter { app ->
        val matchesTab =
          when (listFilter) {
            1 -> app.isGame
            2 -> app.packageName in activeSet
            else -> true
          }
        val matchesQuery =
          q.isEmpty() ||
            app.label.lowercase().contains(q) ||
            app.packageName.lowercase().contains(q)
        matchesTab && matchesQuery
      }
    }

  val dim = MaterialTheme.dimColors

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.86f),
      cornerRadius = 24.dp,
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                .border(
                  1.dp,
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                  RoundedCornerShape(10.dp),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Apps,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = "Per-App Overlay Filter",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text =
            "Hide the floating mic over anti-cheat games (PUBG, CODM, Free Fire, etc.) or limit the overlay to specific apps.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          AppFilterMode.entries.forEach { mode ->
            val selected = settings.appFilterMode == mode
            GlassRowContainer(
              selected = selected,
              cornerRadius = 14.dp,
              onClick = { onSetMode(mode) },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                RadioButton(selected = selected, onClick = { onSetMode(mode) })
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.padding(end = 6.dp)) {
                  Text(
                    text = mode.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                  )
                  Text(
                    text =
                      if (mode == AppFilterMode.ALL_EXCEPT_EXCLUDED) {
                        "Overlay works everywhere except checked apps below"
                      } else {
                        "Overlay is OFF everywhere except checked apps below"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        Spacer(Modifier.height(8.dp))

        if (detectedGameCount > 0) {
          OutlinedButton(
            onClick = onExcludeAllGames,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = Icons.Rounded.SportsEsports,
              contentDescription = null,
              modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Exclude All $detectedGameCount Detected Game(s)")
          }
          Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text("Search installed apps") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon =
            if (searchQuery.isNotEmpty()) {
              {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
              }
            } else {
              null
            },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(6.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = listFilter == 0,
            onClick = { listFilter = 0 },
            label = { Text("All (${installedApps.size})") },
            shape = RoundedCornerShape(12.dp),
          )
          FilterChip(
            selected = listFilter == 1,
            onClick = { listFilter = 1 },
            label = { Text("Games ($detectedGameCount)") },
            shape = RoundedCornerShape(12.dp),
          )
          FilterChip(
            selected = listFilter == 2,
            onClick = { listFilter = 2 },
            label = { Text("Checked (${activeSet.size})") },
            shape = RoundedCornerShape(12.dp),
          )
        }

        Spacer(Modifier.height(4.dp))
        Text(
          text =
            if (settings.appFilterMode == AppFilterMode.ALL_EXCEPT_EXCLUDED) {
              "Checked apps will NEVER show the floating overlay (${activeSet.size} excluded)."
            } else {
              "ONLY checked apps can show the floating overlay (${activeSet.size} allowed)."
            },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Medium,
        )

        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = dim.cardBorderSubtle)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          if (loadingApps && installedApps.isEmpty()) {
            Column(
              modifier = Modifier.align(Alignment.Center),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              CircularProgressIndicator()
              Spacer(Modifier.height(8.dp))
              Text(
                "Scanning launchable apps...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else if (filteredApps.isEmpty()) {
            Text(
              text = "No matching apps found.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.align(Alignment.Center),
            )
          } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
              items(filteredApps, key = { it.packageName }) { app ->
                val isChecked = app.packageName in activeSet
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable { onToggleApp(app.packageName) }
                      .padding(vertical = 8.dp, horizontal = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                      if (app.isGame) {
                        Box(
                          modifier =
                            Modifier
                              .clip(RoundedCornerShape(6.dp))
                              .background(MaterialTheme.colorScheme.errorContainer)
                              .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                          Text(
                            text = "GAME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                          )
                        }
                      }
                    }
                    Text(
                      text = app.packageName,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Checkbox(
                    checked = isChecked,
                    onCheckedChange = { onToggleApp(app.packageName) },
                  )
                }
                HorizontalDivider(color = dim.cardBorderSubtle.copy(alpha = 0.55f))
              }
            }
          }
        }

        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row {
            TextButton(onClick = onRefreshApps, enabled = !loadingApps) {
              Text("Refresh")
            }
            if (activeSet.isNotEmpty()) {
              TextButton(onClick = onClearSelected) {
                Text("Clear")
              }
            }
          }
          Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(14.dp),
          ) {
            Text("Done")
          }
        }
      }
    }
  }
}
