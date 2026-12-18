package com.example.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CoarseCoordinates
import com.example.data.WeatherFetchResult
import com.example.data.WeatherRepository
import com.example.data.WidgetPreferencesRepository
import com.example.model.CitySearchResult
import com.example.model.LocationMode
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.widget.SolsticeWidgetUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StudioTab {
  THEME,
  FONTS,
  LAYOUT,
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
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val prefs = WidgetPreferencesRepository(appContext)
  private val weatherRepo = WeatherRepository(prefs)

  private val _uiState = MutableStateFlow(StudioUiState())
  val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

  private var configObserverJob: Job? = null
  private var saveDebounceJob: Job? = null
  private var citySearchJob: Job? = null
  private var refreshJob: Job? = null

  init {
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
    bindTargetWidget(AppWidgetManager.INVALID_APPWIDGET_ID, isConfigure = false)
  }

  fun bindTargetWidget(appWidgetId: Int, isConfigure: Boolean) {
    _uiState.update {
      it.copy(
        targetWidgetId = appWidgetId,
        isConfigureMode = isConfigure && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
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
    viewModelScope.launch {
      prefs.saveWallpaperPreset(presetId)
    }
  }

  fun selectCustomWallpaper(uri: String?) {
    viewModelScope.launch {
      prefs.saveWallpaperUri(uri)
    }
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
      }
      onDone()
    }
  }

  fun postMessage(message: String) {
    _uiState.update { it.copy(snackbarMessage = message) }
  }

  fun consumeSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }
}
