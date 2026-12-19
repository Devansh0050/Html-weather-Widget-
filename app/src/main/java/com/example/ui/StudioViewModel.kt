package com.example.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CoarseCoordinates
import com.example.data.WeatherFetchResult
import com.example.data.WeatherRepository
import com.example.data.WidgetPreferencesRepository
import com.example.firebase.AiBriefingState
import com.example.firebase.AiStyleSuggestion
import com.example.firebase.AiStyleUiState
import com.example.firebase.CloudUiState
import com.example.firebase.GeminiWeatherService
import com.example.firebase.MAX_PRESET_NAME_LENGTH
import com.example.firebase.SavedPreset
import com.example.firebase.SolsticeCloudRepository
import com.example.firebase.isPureCancellation
import com.example.firebase.unwrapFirestoreError
import com.example.model.CitySearchResult
import com.example.model.LocationMode
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.widget.SolsticeWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "StudioViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L
private const val CLOUD_SAVE_DEBOUNCE_MS = 650L
private const val MAX_STYLE_PROMPT_LENGTH = 240

enum class StudioTab {
  THEME,
  FONTS,
  LAYOUT,
  AI,
  DATA,
}

enum class PreviewSizePreset(val label: String, val widthDp: Float, val heightDp: Float) {
  S_2X1("2×1", 156f, 68f),
  S_2X2("2×2", 158f, 158f),
  S_4X1("4×1", 328f, 62f),
  S_4X2("4×2", 332f, 156f),
  S_4X3("4×3", 332f, 224f),
  S_4X4("4×4", 310f, 300f),
}

sealed interface CloudSyncStatus {
  data object Syncing : CloudSyncStatus
  data object Synced : CloudSyncStatus
  data class Error(val message: String) : CloudSyncStatus
}

data class StudioUiState(
  val targetWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
  val isConfigureMode: Boolean = false,
  val activeWidgetCount: Int = 0,
  val config: WidgetConfig = WidgetConfig(),
  val weather: WeatherData? = null,
  val isRefreshing: Boolean = false,
  val snackbarMessage: String? = null,
  val selectedTab: StudioTab = StudioTab.THEME,
  val selectedSizePreset: PreviewSizePreset? = PreviewSizePreset.S_4X2,
  val previewWidthDp: Float = PreviewSizePreset.S_4X2.widthDp,
  val previewHeightDp: Float = PreviewSizePreset.S_4X2.heightDp,
  val wallpaperPresetId: String = "forest",
  val customWallpaperUri: String? = null,
  val cityQuery: String = "",
  val cityResults: List<CitySearchResult> = emptyList(),
  val isSearchingCity: Boolean = false,
  val hasSearchedCity: Boolean = false,
  val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.Syncing,
  val isSavingPreset: Boolean = false,
  val briefingState: AiBriefingState = AiBriefingState.Idle,
  val stylePrompt: String = "",
  val styleState: AiStyleUiState = AiStyleUiState.Idle,
)

class StudioViewModel(
  private val appContext: Context,
  private val currentUserId: String,
  userDisplayName: String?,
  userPhotoUrl: String?,
  private val prefs: WidgetPreferencesRepository,
  private val weatherRepo: WeatherRepository,
  private val cloudRepo: SolsticeCloudRepository,
  private val geminiService: GeminiWeatherService,
) : ViewModel() {

  private val _uiState = MutableStateFlow(StudioUiState())
  val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

  val presetsState: StateFlow<CloudUiState<List<SavedPreset>>> =
    cloudRepo.observePresets(currentUserId)
      .map<List<SavedPreset>, CloudUiState<List<SavedPreset>>> { CloudUiState.Success(it) }
      .catch { error ->
        if (isPureCancellation(error)) throw error
        val root = unwrapFirestoreError(error)
        Log.w(TAG, "Error observing saved presets", root)
        emit(CloudUiState.Error(root.localizedMessage ?: appContext.getString(R.string.sync_error_generic)))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  private var configObserverJob: Job? = null
  private var remoteConfigJob: Job? = null
  private var saveDebounceJob: Job? = null
  private var cloudSaveJob: Job? = null
  private var citySearchJob: Job? = null
  private var refreshJob: Job? = null
  private var briefingJob: Job? = null
  private var styleJob: Job? = null

  @Volatile private var remoteConfigExists = false
  @Volatile private var hasSeededInitialRemote = false
  @Volatile private var hasPendingLocalCloudEdit = false
  @Volatile private var signingOut = false

  init {
    viewModelScope.launch {
      cloudRepo.ensureUserProfile(currentUserId, userDisplayName, userPhotoUrl)
    }
    viewModelScope.launch {
      prefs.observeWeather().collectLatest { weather ->
        _uiState.update { it.copy(weather = weather) }
      }
    }
    viewModelScope.launch {
      prefs.observeWallpaperPreset().collectLatest { preset ->
        _uiState.update { it.copy(wallpaperPresetId = preset) }
      }
    }
    viewModelScope.launch {
      prefs.observeWallpaperUri().collectLatest { uri ->
        _uiState.update { it.copy(customWallpaperUri = uri) }
      }
    }
    refreshActiveWidgetCount()
    startObservingRemoteDefaultConfig()
  }

  private fun startObservingRemoteDefaultConfig() {
    remoteConfigJob?.cancel()
    remoteConfigJob = viewModelScope.launch {
      cloudRepo.observeDefaultConfig(currentUserId)
        .catch { error ->
          if (isPureCancellation(error)) throw error
          val root = unwrapFirestoreError(error)
          Log.w(TAG, "Error observing remote widget config", root)
          if (!signingOut) {
            _uiState.update {
              it.copy(
                cloudSyncStatus = CloudSyncStatus.Error(
                  root.localizedMessage ?: appContext.getString(R.string.sync_error_generic),
                ),
              )
            }
          }
        }
        .collectLatest { snap ->
          if (signingOut) return@collectLatest
          remoteConfigExists = snap.exists
          if (!snap.exists) {
            if (!hasSeededInitialRemote && !hasPendingLocalCloudEdit) {
              hasSeededInitialRemote = true
              val localDefault = prefs.getConfig(AppWidgetManager.INVALID_APPWIDGET_ID)
              scheduleCloudDefaultSync(localDefault)
            }
          } else {
            hasSeededInitialRemote = true
            val remote = snap.config
            val isEditingDefault = _uiState.value.targetWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID
            if (remote != null && !snap.hasPendingWrites && isEditingDefault && !hasPendingLocalCloudEdit) {
              if (remote != _uiState.value.config) {
                prefs.saveConfig(remote, AppWidgetManager.INVALID_APPWIDGET_ID)
                _uiState.update { it.copy(config = remote) }
                SolsticeWidgetUpdater.updateAllWidgets(context = appContext, fetchWeather = false)
              }
            }
            if (!snap.hasPendingWrites && !hasPendingLocalCloudEdit) {
              _uiState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Synced) }
            }
          }
        }
    }
  }

  fun bindTargetWidget(appWidgetId: Int, isConfigure: Boolean) {
    val normalizedConfigure = isConfigure && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    _uiState.update {
      it.copy(
        targetWidgetId = appWidgetId,
        isConfigureMode = normalizedConfigure,
      )
    }
    configObserverJob?.cancel()
    configObserverJob = viewModelScope.launch {
      val initial = prefs.getConfig(appWidgetId)
      _uiState.update { it.copy(config = initial) }
      refreshWeather(force = false)
    }
  }

  fun refreshActiveWidgetCount() {
    val count = SolsticeWidgetUpdater.getActiveWidgetIds(appContext).size
    _uiState.update { it.copy(activeWidgetCount = count) }
  }

  fun selectTab(tab: StudioTab) {
    _uiState.update { it.copy(selectedTab = tab) }
  }

  fun selectSizePreset(preset: PreviewSizePreset) {
    _uiState.update {
      it.copy(
        selectedSizePreset = preset,
        previewWidthDp = preset.widthDp,
        previewHeightDp = preset.heightDp,
      )
    }
  }

  fun updateCustomPreviewSize(widthDp: Float, heightDp: Float) {
    _uiState.update {
      it.copy(
        selectedSizePreset = null,
        previewWidthDp = widthDp.coerceIn(76f, 440f),
        previewHeightDp = heightDp.coerceIn(42f, 360f),
      )
    }
  }

  fun selectWallpaperPreset(presetId: String) {
    viewModelScope.launch { prefs.saveWallpaperPreset(presetId) }
  }

  fun selectCustomWallpaper(uri: String?) {
    viewModelScope.launch { prefs.saveWallpaperUri(uri) }
  }

  fun updateConfig(transform: (WidgetConfig) -> WidgetConfig) {
    val next = transform(_uiState.value.config)
    _uiState.update { it.copy(config = next) }
    schedulePersistAndPush(next)
  }

  private fun schedulePersistAndPush(config: WidgetConfig) {
    val targetId = _uiState.value.targetWidgetId
    saveDebounceJob?.cancel()
    saveDebounceJob = viewModelScope.launch {
      delay(140L)
      prefs.saveConfig(config, targetId)
      if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        SolsticeWidgetUpdater.updateWidget(
          context = appContext,
          appWidgetId = targetId,
          configOverride = config,
          weatherOverride = _uiState.value.weather,
          fetchWeather = false,
        )
      } else {
        SolsticeWidgetUpdater.updateAllWidgets(context = appContext, fetchWeather = false)
      }
      refreshActiveWidgetCount()
    }
    if (targetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      scheduleCloudDefaultSync(config)
    }
  }

  private fun scheduleCloudDefaultSync(config: WidgetConfig) {
    if (signingOut) return
    hasPendingLocalCloudEdit = true
    _uiState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Syncing) }
    cloudSaveJob?.cancel()
    cloudSaveJob = viewModelScope.launch {
      delay(CLOUD_SAVE_DEBOUNCE_MS)
      val result = cloudRepo.saveDefaultConfig(currentUserId, config, remoteConfigExists)
      hasPendingLocalCloudEdit = false
      result.fold(
        onSuccess = {
          remoteConfigExists = true
          _uiState.update { it.copy(cloudSyncStatus = CloudSyncStatus.Synced) }
        },
        onFailure = { e ->
          if (!signingOut) {
            _uiState.update {
              it.copy(
                cloudSyncStatus = CloudSyncStatus.Error(
                  e.localizedMessage ?: appContext.getString(R.string.sync_error_generic),
                ),
              )
            }
          }
        },
      )
    }
  }

  fun saveCurrentAsPreset(name: String) {
    saveConfigAsPreset(name, _uiState.value.config)
  }

  fun saveAiStyleAsPreset(suggestion: AiStyleSuggestion) {
    val styled = suggestion.applyTo(_uiState.value.config)
    saveConfigAsPreset(suggestion.title, styled)
  }

  private fun saveConfigAsPreset(name: String, config: WidgetConfig) {
    val trimmed = name.trim().take(MAX_PRESET_NAME_LENGTH)
    if (trimmed.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingPreset = true) }
      val result = cloudRepo.savePreset(currentUserId, trimmed, config)
      _uiState.update { it.copy(isSavingPreset = false) }
      result.fold(
        onSuccess = { postMessage(appContext.getString(R.string.status_preset_saved, trimmed)) },
        onFailure = { e ->
          postMessage(e.localizedMessage ?: appContext.getString(R.string.sync_error_generic))
        },
      )
    }
  }

  fun applyPreset(preset: SavedPreset) {
    val incoming = preset.toWidgetConfig()
    updateConfig { current ->
      incoming.copy(
        locationMode = current.locationMode,
        customLat = current.customLat,
        customLon = current.customLon,
        customCityName = current.customCityName,
        customTimeZone = current.customTimeZone,
      )
    }
    postMessage(appContext.getString(R.string.status_preset_applied, preset.name))
  }

  fun deletePreset(preset: SavedPreset) {
    if (preset.id.isBlank()) return
    viewModelScope.launch {
      val result = cloudRepo.deletePreset(currentUserId, preset.id)
      result.fold(
        onSuccess = { postMessage(appContext.getString(R.string.status_preset_deleted, preset.name)) },
        onFailure = { e ->
          postMessage(e.localizedMessage ?: appContext.getString(R.string.sync_error_generic))
        },
      )
    }
  }

  fun generateWeatherBriefing() {
    val weather = _uiState.value.weather
    if (weather == null) {
      _uiState.update {
        it.copy(briefingState = AiBriefingState.Error(appContext.getString(R.string.ai_briefing_needs_weather)))
      }
      return
    }
    val config = _uiState.value.config
    briefingJob?.cancel()
    briefingJob = viewModelScope.launch {
      _uiState.update { it.copy(briefingState = AiBriefingState.Loading) }
      try {
        val text = geminiService.streamWeatherBriefing(
          weather = weather,
          unit = config.temperatureUnit,
          use24Hour = config.use24Hour,
          onAttemptStart = {
            _uiState.update { it.copy(briefingState = AiBriefingState.Loading) }
          },
          onPartialText = { partial ->
            _uiState.update { it.copy(briefingState = AiBriefingState.Streaming(partial)) }
          },
        )
        _uiState.update { it.copy(briefingState = AiBriefingState.Success(text)) }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Weather briefing timed out", e)
        _uiState.update {
          it.copy(briefingState = AiBriefingState.Error(appContext.getString(R.string.ai_error_timeout)))
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Weather briefing failed", e)
        _uiState.update {
          it.copy(
            briefingState = AiBriefingState.Error(
              e.localizedMessage ?: appContext.getString(R.string.ai_error_generic),
            ),
          )
        }
      }
    }
  }

  fun updateStylePrompt(prompt: String) {
    _uiState.update { it.copy(stylePrompt = prompt.take(MAX_STYLE_PROMPT_LENGTH)) }
  }

  fun generateWidgetStyle(promptOverride: String? = null) {
    val state = _uiState.value
    val effectivePrompt = (promptOverride ?: state.stylePrompt).trim()
    styleJob?.cancel()
    styleJob = viewModelScope.launch {
      _uiState.update { it.copy(styleState = AiStyleUiState.Loading) }
      try {
        val suggestion = geminiService.generateWidgetStyle(
          vibePrompt = effectivePrompt,
          weather = state.weather,
          unit = state.config.temperatureUnit,
        )
        _uiState.update { it.copy(styleState = AiStyleUiState.Success(suggestion)) }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Widget style generation timed out", e)
        _uiState.update {
          it.copy(styleState = AiStyleUiState.Error(appContext.getString(R.string.ai_error_timeout)))
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Widget style generation failed", e)
        _uiState.update {
          it.copy(
            styleState = AiStyleUiState.Error(
              e.localizedMessage ?: appContext.getString(R.string.ai_error_generic),
            ),
          )
        }
      }
    }
  }

  fun applyAiStyle(suggestion: AiStyleSuggestion) {
    updateConfig { suggestion.applyTo(it) }
    postMessage(appContext.getString(R.string.status_preset_applied, suggestion.title))
  }

  fun refreshWeather(force: Boolean = true) {
    refreshJob?.cancel()
    refreshJob = viewModelScope.launch {
      _uiState.update { it.copy(isRefreshing = true) }
      val cfg = _uiState.value.config
      when (val result = weatherRepo.fetchWeather(cfg, forceRefresh = force)) {
        is WeatherFetchResult.Success -> {
          _uiState.update { it.copy(weather = result.data, isRefreshing = false) }
          SolsticeWidgetUpdater.updateAllWidgets(context = appContext, fetchWeather = false)
        }
        is WeatherFetchResult.Failure -> {
          _uiState.update {
            it.copy(
              weather = result.cached ?: it.weather,
              isRefreshing = false,
              snackbarMessage = if (force) appContext.getString(R.string.status_offline) else it.snackbarMessage,
            )
          }
        }
      }
    }
  }

  fun onCityQueryChange(query: String) {
    _uiState.update { it.copy(cityQuery = query) }
    citySearchJob?.cancel()
    if (query.trim().length < 2) {
      _uiState.update { it.copy(cityResults = emptyList(), isSearchingCity = false, hasSearchedCity = false) }
      return
    }
    citySearchJob = viewModelScope.launch {
      delay(320L)
      _uiState.update { it.copy(isSearchingCity = true) }
      val results = weatherRepo.searchCities(query)
      _uiState.update {
        it.copy(
          cityResults = results,
          isSearchingCity = false,
          hasSearchedCity = true,
        )
      }
    }
  }

  fun clearCitySearch() {
    citySearchJob?.cancel()
    _uiState.update {
      it.copy(cityQuery = "", cityResults = emptyList(), isSearchingCity = false, hasSearchedCity = false)
    }
  }

  fun selectCity(city: CitySearchResult) {
    clearCitySearch()
    updateConfigAndRefresh {
      it.copy(
        locationMode = LocationMode.CUSTOM,
        customLat = city.latitude,
        customLon = city.longitude,
        customCityName = city.name,
        customTimeZone = city.timezone ?: "auto",
      )
    }
  }

  fun useAutoIpLocation() {
    clearCitySearch()
    updateConfigAndRefresh {
      it.copy(
        locationMode = LocationMode.AUTO_IP,
        customLat = null,
        customLon = null,
        customCityName = null,
        customTimeZone = null,
      )
    }
  }

  fun useDeviceCoordinates(coords: CoarseCoordinates?) {
    if (coords == null) {
      postMessage(appContext.getString(R.string.status_location_denied))
      useAutoIpLocation()
      return
    }
    clearCitySearch()
    updateConfigAndRefresh {
      it.copy(
        locationMode = LocationMode.GPS,
        customLat = coords.lat,
        customLon = coords.lon,
        customCityName = coords.cityName,
        customTimeZone = coords.timezone,
      )
    }
  }

  private fun updateConfigAndRefresh(transform: (WidgetConfig) -> WidgetConfig) {
    val next = transform(_uiState.value.config)
    val targetId = _uiState.value.targetWidgetId
    _uiState.update { it.copy(config = next) }
    saveDebounceJob?.cancel()
    viewModelScope.launch {
      prefs.saveConfig(next, targetId)
      if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        prefs.saveConfig(next, AppWidgetManager.INVALID_APPWIDGET_ID)
      } else {
        scheduleCloudDefaultSync(next)
      }
      refreshWeather(force = true)
    }
  }

  fun resetDefaults() {
    val current = _uiState.value.config
    val reset = WidgetConfig(
      locationMode = current.locationMode,
      customLat = current.customLat,
      customLon = current.customLon,
      customCityName = current.customCityName,
      customTimeZone = current.customTimeZone,
    )
    _uiState.update {
      it.copy(
        config = reset,
        selectedSizePreset = PreviewSizePreset.S_4X2,
        previewWidthDp = PreviewSizePreset.S_4X2.widthDp,
        previewHeightDp = PreviewSizePreset.S_4X2.heightDp,
      )
    }
    schedulePersistAndPush(reset)
    postMessage(appContext.getString(R.string.status_widget_applied))
  }

  fun applyAndComplete(onDone: () -> Unit) {
    val state = _uiState.value
    saveDebounceJob?.cancel()
    cloudSaveJob?.cancel()
    viewModelScope.launch {
      prefs.saveConfig(state.config, state.targetWidgetId)
      if (state.targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        SolsticeWidgetUpdater.updateWidget(
          context = appContext,
          appWidgetId = state.targetWidgetId,
          configOverride = state.config,
          weatherOverride = state.weather,
          fetchWeather = state.weather == null,
        )
      } else {
        SolsticeWidgetUpdater.updateAllWidgets(context = appContext, fetchWeather = false)
        withTimeoutOrNull(2500L) {
          cloudRepo.saveDefaultConfig(currentUserId, state.config, remoteConfigExists)
        }
      }
      onDone()
    }
  }

  fun prepareForSignOut() {
    signingOut = true
    remoteConfigJob?.cancel()
    cloudSaveJob?.cancel()
    saveDebounceJob?.cancel()
    briefingJob?.cancel()
    styleJob?.cancel()
    refreshJob?.cancel()
    configObserverJob?.cancel()
    citySearchJob?.cancel()
  }

  fun postMessage(message: String) {
    _uiState.update { it.copy(snackbarMessage = message) }
  }

  fun consumeSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }
}
