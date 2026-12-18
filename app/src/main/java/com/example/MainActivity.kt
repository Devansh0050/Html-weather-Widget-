package com.example

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SolsticeStudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.WallpaperPresets
import com.example.ui.theme.SolsticeTheme
import com.example.widget.SolsticeWidgetProvider

class MainActivity : ComponentActivity() {
  private val viewModel: StudioViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    handleLaunchIntent(intent)

    setContent {
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      val isSystemDark = isSystemInDarkTheme()
      val isBrightStage = state.customWallpaperUri == null &&
        WallpaperPresets.firstOrNull { it.id == state.wallpaperPresetId }?.isBrightTop == true

      LaunchedEffect(isBrightStage, isSystemDark) {
        val statusStyle = if (isBrightStage) {
          SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        } else {
          SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        val navStyle = if (isSystemDark) {
          SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = statusStyle, navigationBarStyle = navStyle)
      }

      SolsticeTheme(
        darkTheme = isSystemDark,
        preset = state.config.themePreset,
      ) {
        SolsticeStudioScreen(
          viewModel = viewModel,
          onRequestPinWidget = ::requestPinSolsticeWidget,
          onFinishConfigure = ::completeWidgetConfiguration,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleLaunchIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshActiveWidgetCount()
  }

  private fun handleLaunchIntent(launchIntent: Intent?) {
    val widgetId = launchIntent?.getIntExtra(
      AppWidgetManager.EXTRA_APPWIDGET_ID,
      AppWidgetManager.INVALID_APPWIDGET_ID,
    ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
    val isConfigure = launchIntent?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE &&
      widgetId != AppWidgetManager.INVALID_APPWIDGET_ID

    if (isConfigure) {
      val cancelIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
      setResult(RESULT_CANCELED, cancelIntent)
    }
    viewModel.bindTargetWidget(widgetId, isConfigure = isConfigure)
  }

  private fun completeWidgetConfiguration() {
    val widgetId = viewModel.uiState.value.targetWidgetId
    if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
      val okIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
      setResult(RESULT_OK, okIntent)
    }
    finish()
  }

  private fun requestPinSolsticeWidget(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = AppWidgetManager.getInstance(this) ?: return false
    if (!manager.isRequestPinAppWidgetSupported) return false
    val provider = ComponentName(this, SolsticeWidgetProvider::class.java)
    return runCatching {
      manager.requestPinAppWidget(provider, null, null)
    }.getOrDefault(false)
  }
}
