package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.firebase.AiBriefingState
import com.example.firebase.AiStyleSuggestion
import com.example.firebase.AiStyleUiState
import com.example.model.WeatherData
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiTabPanel(
  weather: WeatherData?,
  briefingState: AiBriefingState,
  stylePrompt: String,
  styleState: AiStyleUiState,
  isSavingPreset: Boolean,
  onGenerateBriefing: () -> Unit,
  onStylePromptChange: (String) -> Unit,
  onGenerateStyle: (String?) -> Unit,
  onApplyStyle: (AiStyleSuggestion) -> Unit,
  onSaveStyleAsPreset: (AiStyleSuggestion) -> Unit,
  modifier: Modifier = Modifier,
) {
  val moodChips = listOf(
    stringResource(R.string.ai_mood_match_weather),
    stringResource(R.string.ai_mood_cozy_rain),
    stringResource(R.string.ai_mood_minimal_frost),
    stringResource(R.string.ai_mood_bold_sunset),
  )

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .navigationBarsPadding(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // 1. Live Weather Briefing powered by Gemini
    item {
      SectionLabel(stringResource(R.string.section_ai_briefing))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.WbSunny,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.ai_briefing_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          when (briefingState) {
            AiBriefingState.Idle -> {
              Text(
                text = stringResource(
                  if (weather != null) R.string.ai_briefing_idle else R.string.ai_briefing_needs_weather,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            AiBriefingState.Loading -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = stringResource(R.string.ai_briefing_loading),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            is AiBriefingState.Streaming -> {
              Text(
                text = briefingState.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("ai_briefing_text"),
              )
            }
            is AiBriefingState.Success -> {
              Text(
                text = briefingState.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("ai_briefing_text"),
              )
            }
            is AiBriefingState.Error -> {
              AiErrorBox(message = briefingState.message, testTag = "ai_briefing_error")
            }
          }

          val isBusy = briefingState is AiBriefingState.Loading || briefingState is AiBriefingState.Streaming
          FilledTonalButton(
            onClick = onGenerateBriefing,
            enabled = !isBusy,
            shape = CircleShape,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("generate_briefing_button"),
          ) {
            Icon(
              imageVector = if (briefingState is AiBriefingState.Success) Icons.Rounded.Refresh
              else Icons.Rounded.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(
                if (briefingState is AiBriefingState.Success) R.string.action_regenerate_briefing
                else R.string.action_generate_briefing,
              ),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
          }
        }
      }
    }

    // 2. AI Widget Stylist (structured JSON via Gemini)
    item {
      SectionLabel(stringResource(R.string.section_ai_stylist))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.ai_stylist_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedTextField(
            value = stylePrompt,
            onValueChange = onStylePromptChange,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text(stringResource(R.string.hint_ai_stylist)) },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_style_prompt_input"),
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
          ) {
            moodChips.forEachIndexed { index, chipText ->
              SuggestionChip(
                onClick = {
                  onStylePromptChange(chipText)
                  onGenerateStyle(chipText)
                },
                label = { Text(chipText, maxLines = 1) },
                enabled = styleState !is AiStyleUiState.Loading,
                modifier = Modifier.testTag("ai_mood_chip_$index"),
              )
            }
          }

          val isGeneratingStyle = styleState is AiStyleUiState.Loading
          Button(
            onClick = { onGenerateStyle(null) },
            enabled = !isGeneratingStyle,
            shape = CircleShape,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("generate_style_button"),
          ) {
            if (isGeneratingStyle) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.ai_stylist_loading))
            } else {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.action_generate_style),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              )
            }
          }

          when (styleState) {
            AiStyleUiState.Idle, AiStyleUiState.Loading -> Unit
            is AiStyleUiState.Error -> {
              AiErrorBox(message = styleState.message, testTag = "ai_style_error")
            }
            is AiStyleUiState.Success -> {
              val s = styleState.suggestion
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("ai_style_result_card"),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = s.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = s.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${s.themePreset.displayName} · ${s.clockFont.displayName} · ${(s.backgroundOpacity * 100f).roundToInt()}% · ${s.cornerRadiusDp.roundToInt()}dp",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    FilledTonalButton(
                      onClick = { onApplyStyle(s) },
                      shape = CircleShape,
                      modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("apply_ai_style_button"),
                    ) {
                      Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(R.string.action_apply_style))
                    }
                    OutlinedButton(
                      onClick = { onSaveStyleAsPreset(s) },
                      enabled = !isSavingPreset,
                      shape = CircleShape,
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("save_ai_style_button"),
                    ) {
                      Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(R.string.action_save))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AiErrorBox(message: String, testTag: String) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.errorContainer,
    modifier = Modifier
      .fillMaxWidth()
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.ErrorOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
      )
    }
  }
}
