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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.WeatherRepository
import com.example.data.WidgetPreferencesRepository
import com.example.firebase.GeminiWeatherService
import com.example.firebase.SolsticeCloudRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutGoogle
import com.example.model.WidgetThemePreset
import com.example.ui.AuthScreen
import com.example.ui.SolsticeStudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.WallpaperPresets
import com.example.ui.theme.SolsticeTheme
import com.example.widget.SolsticeWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow

private data class LaunchWidgetTarget(
  val widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
  val isConfigure: Boolean = false,
)

class MainActivity : ComponentActivity() {
  private val launchTarget = MutableStateFlow(LaunchWidgetTarget())
  private val resumeTick = MutableStateFlow(0L)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with the launch intent before any UI, ViewModels, or Firebase calls.
    configureAppCheck(this, intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    handleLaunchIntent(intent)

    setContent {
      val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
      val isSystemDark = isSystemInDarkTheme()
      val target by launchTarget.collectAsStateWithLifecycle()
      val tick by resumeTick.collectAsStateWithLifecycle()

      val user = currentUser
      if (user == null) {
        LaunchedEffect(isSystemDark) {
          enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
          )
        }
        SolsticeTheme(
          darkTheme = isSystemDark,
          preset = WidgetThemePreset.OBSIDIAN_MINT,
        ) {
          AuthScreen(
            onAuthSuccess = { /* AuthStateListener transitions to authenticated content */ },
          )
        }
      } else {
        key(user.uid) {
          val studioViewModel: StudioViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
              initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                  "APPLICATION_KEY missing from CreationExtras"
                }
                val appContext = app.applicationContext
                val databaseId = appContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val prefs = WidgetPreferencesRepository(appContext)
                StudioViewModel(
                  appContext = appContext,
                  currentUserId = user.uid,
                  userDisplayName = user.displayName,
                  userPhotoUrl = user.photoUrl?.toString(),
                  prefs = prefs,
                  weatherRepo = WeatherRepository(prefs),
                  cloudRepo = SolsticeCloudRepository(db),
                  geminiService = GeminiWeatherService(),
                )
              }
            },
          )

          LaunchedEffect(target) {
            studioViewModel.bindTargetWidget(target.widgetId, isConfigure = target.isConfigure)
          }
          LaunchedEffect(tick) {
            studioViewModel.refreshActiveWidgetCount()
          }

          val state by studioViewModel.uiState.collectAsStateWithLifecycle()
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

          val context = LocalContext.current
          val scope = rememberCoroutineScope()
          val credentialManager = remember(context) { CredentialManager.create(context) }

          SolsticeTheme(
            darkTheme = isSystemDark,
            preset = state.config.themePreset,
          ) {
            SolsticeStudioScreen(
              viewModel = studioViewModel,
              userDisplayName = user.displayName,
              userEmail = user.email,
              onRequestPinWidget = ::requestPinSolsticeWidget,
              onFinishConfigure = { completeWidgetConfiguration(state.targetWidgetId) },
              onSignOut = {
                signOutGoogle(
                  credentialManager = credentialManager,
                  scope = scope,
                  onBeforeSignOut = { studioViewModel.prepareForSignOut() },
                )
              },
            )
          }
        }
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
    resumeTick.value = System.currentTimeMillis()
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
    launchTarget.value = LaunchWidgetTarget(widgetId = widgetId, isConfigure = isConfigure)
  }

  private fun completeWidgetConfiguration(widgetId: Int) {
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
