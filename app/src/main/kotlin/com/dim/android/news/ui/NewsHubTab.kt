package com.dim.android.news.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dim.android.freebies.ui.FreebiesSubTab
import com.dim.android.freebies.ui.FreebiesViewModel
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.dimColors

@Composable
fun NewsHubTab(
  newsVm: NewsBriefViewModel,
  freebiesVm: FreebiesViewModel,
  contentPadding: PaddingValues,
  onCopyText: (String) -> Unit,
  onSaveToNotes: (title: String, body: String) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  var selectedSegment by rememberSaveable { mutableIntStateOf(0) }
  val layoutDirection = LocalLayoutDirection.current
  val startPad = contentPadding.calculateStartPadding(layoutDirection)
  val endPad = contentPadding.calculateEndPadding(layoutDirection)
  val topPad = contentPadding.calculateTopPadding()
  val bottomPad = contentPadding.calculateBottomPadding()

  val childPadding =
    remember(startPad, endPad, bottomPad) {
      PaddingValues(start = startPad, end = endPad, top = 2.dp, bottom = bottomPad)
    }

  val dim = MaterialTheme.dimColors
  val containerShape = RoundedCornerShape(16.dp)
  val containerBg =
    if (dim.isGlass) Color(0xFF141822).copy(alpha = 0.85f)
    else MaterialTheme.colorScheme.surfaceContainerHigh

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(start = startPad, end = endPad, top = topPad, bottom = 8.dp)
          .clip(containerShape)
          .background(containerBg)
          .border(1.dp, dim.cardBorderSubtle, containerShape)
          .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      val tabs =
        listOf(
          Triple(0, "Daily Brief", Icons.Rounded.Newspaper),
          Triple(1, "Freebies & Perks", Icons.Rounded.CardGiftcard),
        )
      tabs.forEach { (idx, label, icon) ->
        val selected = selectedSegment == idx
        val pillBg by
          animateColorAsState(
            targetValue =
              when {
                !selected -> Color.Transparent
                dim.isGlass -> GoldenEggAmber.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.primaryContainer
              },
            animationSpec = tween(160),
            label = "news_seg_bg_$idx",
          )
        val contentTint by
          animateColorAsState(
            targetValue =
              when {
                !selected -> MaterialTheme.colorScheme.onSurfaceVariant
                dim.isGlass -> GoldenEggBright
                dim.isLight -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.primary
              },
            animationSpec = tween(160),
            label = "news_seg_tint_$idx",
          )

        Box(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(pillBg)
              .clickable(
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { selectedSegment = idx },
              )
              .padding(vertical = 8.dp, horizontal = 6.dp),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(icon, contentDescription = label, tint = contentTint, modifier = Modifier.size(16.dp))
            Text(
              text = label,
              style = MaterialTheme.typography.labelMedium,
              fontSize = 12.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = contentTint,
              maxLines = 1,
            )
          }
        }
      }
    }

    Crossfade(
      targetState = selectedSegment,
      animationSpec = tween(160),
      label = "news_hub_crossfade",
      modifier = Modifier.weight(1f),
    ) { seg ->
      if (seg == 1) {
        FreebiesSubTab(
          freebiesVm = freebiesVm,
          contentPadding = childPadding,
          onCopyText = onCopyText,
          onSaveToNotes = onSaveToNotes,
          onShowMessage = onShowMessage,
        )
      } else {
        NewsBriefTab(
          newsVm = newsVm,
          contentPadding = childPadding,
          onCopyText = onCopyText,
          onSaveToNotes = onSaveToNotes,
          onShowMessage = onShowMessage,
        )
      }
    }
  }
}
