package com.example.ui

import android.Manifest
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DeviceLocationHelper
import com.example.firebase.CloudUiState
import com.example.firebase.SavedPreset
import com.example.ui.components.AiTabPanel
import com.example.ui.components.DataTabPanel
import com.example.ui.components.FontsTabPanel
import com.example.ui.components.LayoutTabPanel
import com.example.ui.components.ThemeTabPanel
import com.example.ui.components.WidgetPreviewStage
import kotlinx.coroutines.launch

@Composable
fun SolsticeStudioScreen(
  viewModel: StudioViewModel,
  userDisplayName: String?,
  userEmail: String?,
  onRequestPinWidget: () -> Boolean,
  onFinishConfigure: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val presetsState by viewModel.presetsState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var showPinFallbackDialog by remember { mutableStateOf(false) }

  LaunchedEffect(state.snackbarMessage) {
    val msg = state.snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.consumeSnackbar()
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
      viewModel.selectCustomWallpaper(uri.toString())
    }
  }

  val fetchGps: () -> Unit = {
    scope.launch {
      val coords = DeviceLocationHelper.fetchCoarseLocation(context)
      viewModel.useDeviceCoordinates(coords)
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      fetchGps()
    } else {
      viewModel.postMessage(context.getString(R.string.status_location_denied))
      viewModel.useAutoIpLocation()
    }
  }

  BackHandler(enabled = state.cityQuery.isNotEmpty()) {
    viewModel.clearCitySearch()
  }

  val handlePrimaryAction: () -> Unit = {
    if (state.isConfigureMode) {
      viewModel.applyAndComplete(onFinishConfigure)
    } else {
      val pinned = onRequestPinWidget()
      if (pinned) {
        viewModel.postMessage(context.getString(R.string.status_pin_requested))
      } else {
        showPinFallbackDialog = true
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isExpanded = maxWidth >= 720.dp

      if (isExpanded) {
        Row(modifier = Modifier.fillMaxSize()) {
          WidgetPreviewStage(
            config = state.config,
            weather = state.weather,
            isRefreshing = state.isRefreshing,
            isConfigureMode = state.isConfigureMode,
            targetWidgetId = state.targetWidgetId,
            selectedSizePreset = state.selectedSizePreset,
            previewWidthDp = state.previewWidthDp,
            previewHeightDp = state.previewHeightDp,
            wallpaperPresetId = state.wallpaperPresetId,
            customWallpaperUri = state.customWallpaperUri,
            isExpandedLayout = true,
            onSelectSizePreset = viewModel::selectSizePreset,
            onCustomSizeChange = viewModel::updateCustomPreviewSize,
            onSelectWallpaper = viewModel::selectWallpaperPreset,
            onPickWallpaper = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onRefresh = { viewModel.refreshWeather(force = true) },
            onPrimaryAction = handlePrimaryAction,
            modifier = Modifier
              .weight(0.47f)
              .fillMaxHeight(),
          )

          Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
              .weight(0.53f)
              .fillMaxHeight()
              .statusBarsPadding(),
          ) {
            StudioControlsPane(
              state = state,
              presetsState = presetsState,
              userDisplayName = userDisplayName,
              userEmail = userEmail,
              viewModel = viewModel,
              onRequestGps = {
                if (DeviceLocationHelper.hasCoarseLocationPermission(context)) fetchGps()
                else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
              },
              onSignOut = onSignOut,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      } else {
        val stageHeight = (maxHeight * 0.44f).coerceIn(280.dp, 390.dp)
        val sheetOverlap = 22.dp

        WidgetPreviewStage(
          config = state.config,
          weather = state.weather,
          isRefreshing = state.isRefreshing,
          isConfigureMode = state.isConfigureMode,
          targetWidgetId = state.targetWidgetId,
          selectedSizePreset = state.selectedSizePreset,
          previewWidthDp = state.previewWidthDp,
          previewHeightDp = state.previewHeightDp,
          wallpaperPresetId = state.wallpaperPresetId,
          customWallpaperUri = state.customWallpaperUri,
          isExpandedLayout = false,
          onSelectSizePreset = viewModel::selectSizePreset,
          onCustomSizeChange = viewModel::updateCustomPreviewSize,
          onSelectWallpaper = viewModel::selectWallpaperPreset,
          onPickWallpaper = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          onRefresh = { viewModel.refreshWeather(force = true) },
          onPrimaryAction = handlePrimaryAction,
          modifier = Modifier
            .fillMaxWidth()
            .height(stageHeight),
        )

        Surface(
          shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 1.dp,
          shadowElevation = 10.dp,
          modifier = Modifier
            .fillMaxSize()
            .padding(top = stageHeight - sheetOverlap),
        ) {
          StudioControlsPane(
            state = state,
            presetsState = presetsState,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            viewModel = viewModel,
            onRequestGps = {
              if (DeviceLocationHelper.hasCoarseLocationPermission(context)) fetchGps()
              else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            onSignOut = onSignOut,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) { data ->
      Snackbar(
        snackbarData = data,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
      )
    }
  }

  if (showPinFallbackDialog) {
    AlertDialog(
      onDismissRequest = { showPinFallbackDialog = false },
      icon = { Icon(Icons.Rounded.Widgets, contentDescription = null) },
      title = { Text(stringResource(R.string.pin_dialog_title)) },
      text = { Text(stringResource(R.string.pin_dialog_body)) },
      confirmButton = {
        TextButton(onClick = { showPinFallbackDialog = false }) {
          Text(stringResource(R.string.action_ok))
        }
      },
    )
  }
}

@Composable
private fun StudioControlsPane(
  state: StudioUiState,
  presetsState: CloudUiState<List<SavedPreset>>,
  userDisplayName: String?,
  userEmail: String?,
  viewModel: StudioViewModel,
  onRequestGps: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    // Sleek 5-tab compact selector
    StudioTabBar(
      selectedTab = state.selectedTab,
      onSelectTab = viewModel::selectTab,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    )

    Crossfade(
      targetState = state.selectedTab,
      animationSpec = tween(180),
      label = "studio_tab_crossfade",
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) { tab ->
      when (tab) {
        StudioTab.THEME -> ThemeTabPanel(
          config = state.config,
          presetsState = presetsState,
          isSavingPreset = state.isSavingPreset,
          onUpdate = viewModel::updateConfig,
          onSavePreset = viewModel::saveCurrentAsPreset,
          onApplyPreset = viewModel::applyPreset,
          onDeletePreset = viewModel::deletePreset,
        )
        StudioTab.FONTS -> FontsTabPanel(
          config = state.config,
          onUpdate = viewModel::updateConfig,
        )
        StudioTab.LAYOUT -> LayoutTabPanel(
          config = state.config,
          onUpdate = viewModel::updateConfig,
        )
        StudioTab.AI -> AiTabPanel(
          weather = state.weather,
          briefingState = state.briefingState,
          stylePrompt = state.stylePrompt,
          styleState = state.styleState,
          isSavingPreset = state.isSavingPreset,
          onGenerateBriefing = viewModel::generateWeatherBriefing,
          onStylePromptChange = viewModel::updateStylePrompt,
          onGenerateStyle = viewModel::generateWidgetStyle,
          onApplyStyle = viewModel::applyAiStyle,
          onSaveStyleAsPreset = viewModel::saveAiStyleAsPreset,
        )
        StudioTab.DATA -> DataTabPanel(
          config = state.config,
          weather = state.weather,
          isRefreshing = state.isRefreshing,
          cityQuery = state.cityQuery,
          cityResults = state.cityResults,
          isSearchingCity = state.isSearchingCity,
          hasSearchedCity = state.hasSearchedCity,
          userDisplayName = userDisplayName,
          userEmail = userEmail,
          syncStatus = state.cloudSyncStatus,
          onCityQueryChange = viewModel::onCityQueryChange,
          onClearCitySearch = viewModel::clearCitySearch,
          onSelectCity = viewModel::selectCity,
          onUseAutoIp = viewModel::useAutoIpLocation,
          onRequestGps = onRequestGps,
          onUpdate = viewModel::updateConfig,
          onRefreshNow = { viewModel.refreshWeather(force = true) },
          onResetDefaults = viewModel::resetDefaults,
          onSignOut = onSignOut,
        )
      }
    }
  }
}

private data class TabMeta(
  val tab: StudioTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

@Composable
private fun StudioTabBar(
  selectedTab: StudioTab,
  onSelectTab: (StudioTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tabs = remember {
    listOf(
      TabMeta(StudioTab.THEME, R.string.tab_theme, Icons.Rounded.Palette, Icons.Outlined.Palette),
      TabMeta(StudioTab.FONTS, R.string.tab_fonts, Icons.Rounded.FontDownload, Icons.Outlined.FontDownload),
      TabMeta(StudioTab.LAYOUT, R.string.tab_layout, Icons.Rounded.DashboardCustomize, Icons.Outlined.DashboardCustomize),
      TabMeta(StudioTab.AI, R.string.tab_ai, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
      TabMeta(StudioTab.DATA, R.string.tab_data, Icons.Rounded.Tune, Icons.Outlined.Tune),
    )
  }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      tabs.forEach { meta ->
        val selected = meta.tab == selectedTab
        val bgColor by animateColorAsState(
          targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
          animationSpec = tween(180),
          label = "tab_bg",
        )
        val contentColor by animateColorAsState(
          targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
          animationSpec = tween(180),
          label = "tab_fg",
        )
        Column(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .clickable { onSelectTab(meta.tab) }
            .padding(horizontal = 2.dp, vertical = 5.dp)
            .testTag("studio_tab_${meta.tab.name.lowercase()}"),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = if (selected) meta.selectedIcon else meta.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(meta.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              fontSize = 10.5.sp,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
