package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.firebase.CloudUiState
import com.example.firebase.MAX_PRESET_NAME_LENGTH
import com.example.firebase.SavedPreset
import com.example.ui.CloudSyncStatus
import com.example.widget.WidgetPalettes

@Composable
fun SavedPresetsSection(
  presetsState: CloudUiState<List<SavedPreset>>,
  isSavingPreset: Boolean,
  onSavePreset: (String) -> Unit,
  onApplyPreset: (SavedPreset) -> Unit,
  onDeletePreset: (SavedPreset) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showSaveDialog by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SectionLabel(stringResource(R.string.section_saved_presets))
      FilledTonalButton(
        onClick = { showSaveDialog = true },
        enabled = !isSavingPreset,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("open_save_preset_button"),
      ) {
        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = stringResource(R.string.action_save_style),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    when (presetsState) {
      is CloudUiState.Loading -> {
        StudioCard {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.presets_loading),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      is CloudUiState.Error -> {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = presetsState.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp),
          )
        }
      }
      is CloudUiState.Success -> {
        val list = presetsState.data
        if (list.isEmpty()) {
          StudioCard {
            Text(
              text = stringResource(R.string.presets_empty),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        } else {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { preset ->
              val cfg = remember(preset.id, preset.settings) { preset.toWidgetConfig() }
              val isDark = WidgetPalettes.resolveIsDark(context, cfg.appearanceMode)
              val palette = remember(cfg.themePreset, isDark) {
                WidgetPalettes.resolve(context, cfg.themePreset, isDark)
              }
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                  .width(164.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .clickable { onApplyPreset(preset) }
                  .testTag("saved_preset_${preset.id}"),
              ) {
                Row(
                  modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier = Modifier
                      .size(34.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(
                        Brush.linearGradient(
                          listOf(
                            Color(palette.surfaceContainerLow),
                            Color(palette.primaryContainer),
                          ),
                        ),
                      ),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(palette.primary)),
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = preset.name,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = cfg.clockFont.displayName,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  IconButton(
                    onClick = { onDeletePreset(preset) },
                    modifier = Modifier.testTag("delete_preset_${preset.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = stringResource(R.string.action_delete_preset, preset.name),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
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

  if (showSaveDialog) {
    SavePresetDialog(
      onDismiss = { showSaveDialog = false },
      onConfirm = { name ->
        showSaveDialog = false
        onSavePreset(name)
      },
    )
  }
}

@Composable
private fun SavePresetDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  val trimmed = name.trim()
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
    title = { Text(stringResource(R.string.dialog_save_preset_title)) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= MAX_PRESET_NAME_LENGTH) name = it },
        singleLine = true,
        label = { Text(stringResource(R.string.label_preset_name)) },
        placeholder = { Text(stringResource(R.string.hint_preset_name)) },
        supportingText = { Text("${trimmed.length}/$MAX_PRESET_NAME_LENGTH") },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("preset_name_input"),
      )
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(trimmed) },
        enabled = trimmed.isNotEmpty(),
        modifier = Modifier.testTag("confirm_save_preset_button"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
  )
}

@Composable
fun AccountSyncCard(
  userDisplayName: String?,
  userEmail: String?,
  syncStatus: CloudSyncStatus,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    SectionLabel(stringResource(R.string.section_cloud_account))
    Spacer(modifier = Modifier.height(8.dp))
    StudioCard {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = userDisplayName?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.account_default_name),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (!userEmail.isNullOrBlank()) {
              Text(
                text = userEmail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        val (syncIcon, syncText, syncTint) = when (syncStatus) {
          CloudSyncStatus.Synced -> Triple(
            Icons.Rounded.CloudDone,
            stringResource(R.string.sync_status_synced),
            MaterialTheme.colorScheme.primary,
          )
          CloudSyncStatus.Syncing -> Triple(
            Icons.Rounded.CloudSync,
            stringResource(R.string.sync_status_syncing),
            MaterialTheme.colorScheme.onSurfaceVariant,
          )
          is CloudSyncStatus.Error -> Triple(
            Icons.Rounded.CloudOff,
            syncStatus.message,
            MaterialTheme.colorScheme.error,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = syncIcon,
            contentDescription = null,
            tint = syncTint,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = syncText,
            style = MaterialTheme.typography.bodySmall,
            color = syncTint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onSignOut,
          shape = CircleShape,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Logout,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(stringResource(R.string.action_sign_out))
        }
      }
    }
  }
}
