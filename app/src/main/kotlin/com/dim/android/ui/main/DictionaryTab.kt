package com.dim.android.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictionaryTab(
  vocabulary: List<String>,
  onAddTerm: (String) -> Unit,
  onRemoveTerm: (String) -> Unit,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
  var draft by remember { mutableStateOf("") }
  val suggestions = remember { listOf("Wispr Flow", "Antigravity", "Gemini", "FastAPI", "GitHub") }
  val dim = MaterialTheme.dimColors

  val submitDraft = {
    if (draft.isNotBlank()) {
      onAddTerm(draft)
      draft = ""
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "vocab_input_card") {
      GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .border(
                      1.dp,
                      MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                      RoundedCornerShape(11.dp),
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Book,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
              Text(
                text = "Custom Vocabulary",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            StatusPill(
              text = "${vocabulary.size}/1000",
              accentColor = MaterialTheme.colorScheme.primary,
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            )
          }

          Text(
            text =
              "Add names, technical jargon, or Banglish words so Gemini Live recognizes them accurately.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = draft,
              onValueChange = { draft = it },
              placeholder = { Text("e.g. Wispr Flow") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
              keyboardActions = KeyboardActions(onDone = { submitDraft() }),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = submitDraft,
              enabled = draft.isNotBlank(),
              shape = RoundedCornerShape(16.dp),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Add")
            }
          }

          val unusedSuggestions =
            remember(vocabulary) { suggestions.filterNot { it in vocabulary } }
          if (unusedSuggestions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Quick Suggestions",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                unusedSuggestions.forEach { term ->
                  Row(
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                          if (dim.isGlass) Color(0x701B2233)
                          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        )
                        .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(12.dp))
                        .clickable { onAddTerm(term) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "+ $term",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    item(key = "vocab_list_card") {
      GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Saved Terms",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          if (vocabulary.isEmpty()) {
            Text(
              text = "No custom terms yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              vocabulary.forEach { term ->
                InputChip(
                  selected = false,
                  onClick = { onRemoveTerm(term) },
                  label = { Text(term) },
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    InputChipDefaults.inputChipColors(
                      containerColor =
                        if (dim.isGlass) Color(0x881A2030)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                  border =
                    InputChipDefaults.inputChipBorder(
                      enabled = true,
                      selected = false,
                      borderColor = dim.cardBorderSubtle,
                    ),
                  trailingIcon = {
                    Icon(
                      Icons.Rounded.Close,
                      contentDescription = "Remove $term",
                      modifier = Modifier.size(16.dp),
                    )
                  },
                )
              }
            }
          }
        }
      }
    }

    item(key = "dict_bottom_pad") { Spacer(Modifier.height(4.dp)) }
  }
}
