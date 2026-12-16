package com.dim.android.ui.main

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
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.dimColors

internal const val VOICE_SEGMENT_DICTATE = 0
internal const val VOICE_SEGMENT_NOTES = 1
internal const val VOICE_SEGMENT_RECORD = 2
internal const val VOICE_SEGMENT_LIBRARY = 3

private data class VoiceSegmentItem(
  val index: Int,
  val label: String,
  val icon: ImageVector,
)

private val VoiceSegments =
  listOf(
    VoiceSegmentItem(VOICE_SEGMENT_DICTATE, "Dictate", Icons.Rounded.Mic),
    VoiceSegmentItem(VOICE_SEGMENT_NOTES, "Notes", Icons.Rounded.EditNote),
    VoiceSegmentItem(VOICE_SEGMENT_RECORD, "Record", Icons.Rounded.GraphicEq),
    VoiceSegmentItem(VOICE_SEGMENT_LIBRARY, "Library", Icons.Rounded.Book),
  )

@Composable
fun VoiceHubTab(
  selectedSegment: Int,
  onSelectSegment: (Int) -> Unit,
  contentPadding: PaddingValues,
  dictateContent: @Composable (PaddingValues) -> Unit,
  notesContent: @Composable (PaddingValues) -> Unit,
  recordContent: @Composable (PaddingValues) -> Unit,
  libraryContent: @Composable (PaddingValues) -> Unit,
) {
  val layoutDirection = LocalLayoutDirection.current
  val startPad = contentPadding.calculateStartPadding(layoutDirection)
  val endPad = contentPadding.calculateEndPadding(layoutDirection)
  val topPad = contentPadding.calculateTopPadding()
  val bottomPad = contentPadding.calculateBottomPadding()

  val childContentPadding =
    remember(startPad, endPad, bottomPad) {
      PaddingValues(
        start = startPad,
        end = endPad,
        top = 2.dp,
        bottom = bottomPad,
      )
    }

  Column(modifier = Modifier.fillMaxSize()) {
    VoiceHubSegmentedBar(
      selectedSegment = selectedSegment,
      onSelectSegment = onSelectSegment,
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(start = startPad, end = endPad, top = topPad, bottom = 8.dp),
    )

    Crossfade(
      targetState = selectedSegment,
      animationSpec = tween(durationMillis = 160),
      label = "voice_hub_crossfade",
      modifier = Modifier.weight(1f),
    ) { segment ->
      when (segment) {
        VOICE_SEGMENT_NOTES -> notesContent(childContentPadding)
        VOICE_SEGMENT_RECORD -> recordContent(childContentPadding)
        VOICE_SEGMENT_LIBRARY -> libraryContent(childContentPadding)
        else -> dictateContent(childContentPadding)
      }
    }
  }
}

@Composable
private fun VoiceHubSegmentedBar(
  selectedSegment: Int,
  onSelectSegment: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dim = MaterialTheme.dimColors
  val containerShape = RoundedCornerShape(16.dp)
  val containerBg =
    if (dim.isGlass) Color(0xFF141822).copy(alpha = 0.85f)
    else MaterialTheme.colorScheme.surfaceContainerHigh

  Row(
    modifier =
      modifier
        .clip(containerShape)
        .background(containerBg)
        .border(1.dp, dim.cardBorderSubtle, containerShape)
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    VoiceSegments.forEach { seg ->
      val selected = selectedSegment == seg.index
      val pillBg by
        animateColorAsState(
          targetValue =
            when {
              !selected -> Color.Transparent
              dim.isGlass -> GoldenEggAmber.copy(alpha = 0.22f)
              else -> MaterialTheme.colorScheme.primaryContainer
            },
          animationSpec = tween(160),
          label = "voice_seg_bg_${seg.index}",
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
          label = "voice_seg_tint_${seg.index}",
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
              onClick = { onSelectSegment(seg.index) },
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = seg.icon,
            contentDescription = seg.label,
            tint = contentTint,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = seg.label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
