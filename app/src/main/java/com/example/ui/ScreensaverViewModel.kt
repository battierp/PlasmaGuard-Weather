package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.model.AlertTickerSpeed
import com.example.data.model.CitySearchResult
import com.example.data.model.DriftIntensity
import com.example.data.model.DriftMotionMode
import com.example.data.model.PrecipitationUnit
import com.example.data.model.SavedLocation
import com.example.data.model.TemperatureUnit
import com.example.data.model.TextColorOption
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WindSpeedUnit
import com.example.data.model.isRemoteVersionNewer
import com.example.data.model.normalizeCityAutocompleteQuery
import com.example.data.model.normalizeVersionTag
import com.example.data.remote.NetworkModule
import com.example.data.repository.CORE_WEATHER_REFRESH_INTERVAL_MS
import com.example.data.repository.NOW_WEATHER_REFRESH_INTERVAL_MS
import com.example.data.repository.WeatherRefreshTrigger
import com.example.data.repository.WeatherRepository
import com.example.data.update.ApkCompatibilityResult
import com.example.data.update.AppUpdateManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface WeatherUiState {
  data object Loading : WeatherUiState
  data class Ready(val snapshot: WeatherSnapshot) : WeatherUiState
  data class Error(val message: String) : WeatherUiState
}

data class ClockDisplay(
  val timeText: String,
  val dateText: String,
)

data class CitySearchUiState(
  val query: String = "",
  val isSearching: Boolean = false,
  val results: List<CitySearchResult> = emptyList(),
  val statusMessage: String? = null,
)

sealed interface AppUpdateUiState {
  data object Idle : AppUpdateUiState
  data object Checking : AppUpdateUiState
  data class UpToDate(val currentVersion: String) : AppUpdateUiState
  data class UpdateAvailable(
    val currentVersion: String,
    val latestVersion: String,
    val downloadUrl: String,
  ) : AppUpdateUiState
  data class Downloading(
    val latestVersion: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : AppUpdateUiState
  data class ReadyToInstall(
    val latestVersion: String,
    val apkFile: File,
    val autoLaunchInstall: Boolean = true,
    val incompatibilityReason: String? = null,
  ) : AppUpdateUiState
  data class Error(val message: String) : AppUpdateUiState
  data object RepoNotConfigured : AppUpdateUiState
}

private const val AUTO_ROTATE_INTERVAL_MS = 120_000L

class ScreensaverViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = UserPreferencesRepository(application, NetworkModule.moshi)
  private val weatherRepo = WeatherRepository.getInstance(application)

  private val sharedSettings =
    weatherRepo.settingsFlow.shareIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      replay = 1,
    )

  val settings: StateFlow<UserSettings> =
    sharedSettings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = UserSettings(),
    )

  private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
  val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

  private val _clockDisplay = MutableStateFlow(buildClockDisplay(use24Hour = false))
  val clockDisplay: StateFlow<ClockDisplay> = _clockDisplay.asStateFlow()

  private val _citySearchState = MutableStateFlow(CitySearchUiState())
  val citySearchState: StateFlow<CitySearchUiState> = _citySearchState.asStateFlow()

  private val _locationSwapBanner = MutableStateFlow<String?>(null)
  val locationSwapBanner: StateFlow<String?> = _locationSwapBanner.asStateFlow()

  private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
  val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

  private var swapBannerJob: Job? = null
  private var searchJob: Job? = null
  private var updateCheckJob: Job? = null
  private var lastCompletedSearchQuery: String = ""

  private var initialOtherCitiesDeferredDone = false

  init {
    viewModelScope.launch {
      val initialSettings = sharedSettings.first()
      val cached = weatherRepo.loadBestCached(initialSettings)
      if (cached != null && _weatherState.value !is WeatherUiState.Ready) {
        _weatherState.value = WeatherUiState.Ready(cached)
      }
    }

    viewModelScope.launch {
      sharedSettings
        .map { it.use24HourClock }
        .distinctUntilChanged()
        .collect { use24Hour ->
          _clockDisplay.value = buildClockDisplay(use24Hour)
        }
    }

    viewModelScope.launch {
      sharedSettings
        .distinctUntilChangedBy {
          "${it.latitude}:${it.longitude}:${it.temperatureUnit.name}:${it.windSpeedUnit.name}:" +
            "${it.show7DayForecast}:${it.showBottomBarTemp24h}:${it.showBottomBarRainfall}:" +
            "${it.showBottomBarRainChance}:${it.showBottomBarWind}:${it.showBottomBarFeelsLike}:" +
            "${it.showBottomBarHumidityDew}:${it.showBottomBarUvIndex}:${it.showBottomBarAirQuality}:" +
            "${it.showSevereWeatherAlerts}:${it.hasExplicitLocation}"
        }
        .collectLatest { currentSettings ->
          weatherRepo.hydrateDiskCacheIfNeeded()
          weatherRepo.getMemoryCachedSnapshot(currentSettings)?.let { cached ->
            _weatherState.value = WeatherUiState.Ready(cached)
          }
          refreshWeatherInternal(currentSettings, trigger = WeatherRefreshTrigger.AUTO_OR_CACHE)
        }
    }

    // Keep all saved cities warmed without delaying initial startup / first frame
    viewModelScope.launch {
      sharedSettings
        .distinctUntilChangedBy {
          "${it.savedLocations.map { loc -> "${loc.latitude},${loc.longitude}" }}:" +
            "${it.temperatureUnit.name}:${it.windSpeedUnit.name}:${it.show7DayForecast}:" +
            "${it.showBottomBarTemp24h}:${it.showBottomBarRainfall}:${it.showBottomBarRainChance}:" +
            "${it.showBottomBarWind}:${it.showBottomBarFeelsLike}:${it.showBottomBarHumidityDew}:" +
            "${it.showBottomBarUvIndex}:${it.showBottomBarAirQuality}:${it.showSevereWeatherAlerts}"
        }
        .collectLatest { currentSettings ->
          if (currentSettings.savedLocations.size > 1) {
            if (!initialOtherCitiesDeferredDone) {
              withTimeoutOrNull(8_000L) {
                weatherState.first { it is WeatherUiState.Ready || it is WeatherUiState.Error }
              }
              delay(2_500L)
              initialOtherCitiesDeferredDone = true
            }
            weatherRepo.refreshOtherSavedLocations(
              settings = currentSettings,
              trigger = WeatherRefreshTrigger.AUTO_OR_CACHE,
            )
          }
        }
    }

    // Auto-rotate through saved locations when enabled and >1 location is saved
    viewModelScope.launch {
      sharedSettings
        .map { it.autoRotateLocations to it.savedLocations }
        .distinctUntilChanged()
        .collectLatest { (autoRotate, locations) ->
          if (autoRotate && locations.size > 1) {
            while (isActive) {
              delay(AUTO_ROTATE_INTERVAL_MS)
              cycleSavedLocation(step = 1, showSwapToast = false)
            }
          }
        }
    }

    // Tick clock every 10 seconds
    viewModelScope.launch {
      while (isActive) {
        _clockDisplay.value = buildClockDisplay(settings.value.use24HourClock)
        delay(10_000L)
      }
    }

    // Lightweight 5-minute refresh for active location "now" weather (NWS live obs + Open-Meteo current)
    viewModelScope.launch {
      while (isActive) {
        delay(NOW_WEATHER_REFRESH_INTERVAL_MS)
        val current = settings.value
        val updated = weatherRepo.refreshActiveNowWeather(current)
        if (updated != null) {
          _weatherState.value = WeatherUiState.Ready(updated)
        }
      }
    }

    // Refresh weather for active and saved cities together every 20 minutes (7-day refreshes hourly)
    viewModelScope.launch {
      while (isActive) {
        delay(CORE_WEATHER_REFRESH_INTERVAL_MS)
        val current = settings.value
        refreshWeatherInternal(current, trigger = WeatherRefreshTrigger.SCHEDULED_20M)
        weatherRepo.refreshOtherSavedLocations(current, trigger = WeatherRefreshTrigger.SCHEDULED_20M)
      }
    }
  }

  fun refreshWeather() {
    viewModelScope.launch {
      val current = settings.value
      refreshWeatherInternal(current, trigger = WeatherRefreshTrigger.MANUAL_FULL)
      weatherRepo.refreshOtherSavedLocations(current, trigger = WeatherRefreshTrigger.MANUAL_FULL)
    }
  }

  private suspend fun refreshWeatherInternal(
    currentSettings: UserSettings,
    trigger: WeatherRefreshTrigger = WeatherRefreshTrigger.AUTO_OR_CACHE,
  ) {
    if (_weatherState.value !is WeatherUiState.Ready) {
      _weatherState.value = WeatherUiState.Loading
    }
    weatherRepo
      .getWeather(currentSettings, trigger = trigger, persistSnapshot = true)
      .onSuccess { snapshot -> _weatherState.value = WeatherUiState.Ready(snapshot) }
      .onFailure { error ->
        if (_weatherState.value !is WeatherUiState.Ready) {
          _weatherState.value =
            WeatherUiState.Error(
              error.localizedMessage ?: "Unable to fetch forecast. Check network connection."
            )
        }
      }
  }

  fun updateSearchQuery(query: String) {
    searchJob?.cancel()
    val normalized = normalizeCityAutocompleteQuery(query)
    if (normalized == null) {
      lastCompletedSearchQuery = ""
      _citySearchState.update {
        it.copy(
          query = query,
          isSearching = false,
          results = emptyList(),
          statusMessage = null,
        )
      }
      return
    }
    _citySearchState.update { it.copy(query = query, isSearching = true, statusMessage = null) }
    searchJob =
      viewModelScope.launch {
        delay(350L)
        executeCitySearch(query = normalized, allowNominatimFallback = false)
      }
  }

  fun submitCitySearch() {
    searchJob?.cancel()
    val normalized = normalizeCityAutocompleteQuery(_citySearchState.value.query)
    if (normalized == null) {
      _citySearchState.update {
        it.copy(
          isSearching = false,
          results = emptyList(),
          statusMessage = "Enter at least 2 characters to search",
        )
      }
      return
    }
    if (lastCompletedSearchQuery == normalized && _citySearchState.value.results.isNotEmpty()) {
      _citySearchState.update { it.copy(isSearching = false, statusMessage = null) }
      return
    }
    searchJob =
      viewModelScope.launch {
        executeCitySearch(query = normalized, allowNominatimFallback = true)
      }
  }

  private suspend fun executeCitySearch(
    query: String,
    allowNominatimFallback: Boolean,
  ) {
    val active = settings.value
    _citySearchState.update { it.copy(isSearching = true, statusMessage = null) }
    weatherRepo
      .searchCitiesHybrid(
        query = query,
        biasLatitude = active.latitude,
        biasLongitude = active.longitude,
        allowNominatimFallback = allowNominatimFallback,
      )
      .onSuccess { response ->
        if (_citySearchState.value.query.trim() != query) return@onSuccess
        lastCompletedSearchQuery = query
        val list = response.results
        _citySearchState.update {
          it.copy(
            isSearching = false,
            results = list,
            statusMessage =
              when {
                list.isEmpty() -> "No matching addresses or cities found"
                response.usedCityFallback -> "Showing city/zip matches"
                else -> null
              },
          )
        }
      }
      .onFailure {
        if (_citySearchState.value.query.trim() != query) return@onFailure
        _citySearchState.update {
          it.copy(
            isSearching = false,
            statusMessage = "Location search failed — check internet",
          )
        }
      }
  }

  fun selectCity(city: CitySearchResult) {
    searchJob?.cancel()
    lastCompletedSearchQuery = ""
    viewModelScope.launch {
      prefsRepo.saveLocation(
        cityName = city.name,
        latitude = city.latitude,
        longitude = city.longitude,
        admin1 = city.admin1,
        country = city.country,
        addressLine = city.addressLine,
        explicit = true,
      )
      val savedNote =
        if (!city.addressLine.isNullOrBlank()) "Saved ${city.name} (${city.addressLine})"
        else "Location set & saved: ${city.name}"
      _citySearchState.update {
        it.copy(
          query = "",
          isSearching = false,
          results = emptyList(),
          statusMessage = savedNote,
        )
      }
    }
  }

  fun selectSavedLocation(location: SavedLocation) {
    viewModelScope.launch {
      prefsRepo.selectSavedLocation(location)
      _citySearchState.update {
        it.copy(statusMessage = "Active location: ${location.shortLabel}")
      }
    }
  }

  fun removeSavedLocation(location: SavedLocation) {
    viewModelScope.launch {
      prefsRepo.removeSavedLocation(location)
    }
  }

  fun cycleSavedLocation(step: Int, showSwapToast: Boolean = true) {
    val currentSettings = settings.value
    val locations = currentSettings.savedLocations
    if (locations.size <= 1) return

    val currentIdx =
      locations.indexOfFirst { it.matches(currentSettings.latitude, currentSettings.longitude) }
        .let { if (it >= 0) it else 0 }
    val nextIdx = ((currentIdx + step) % locations.size + locations.size) % locations.size
    val target = locations[nextIdx]

    viewModelScope.launch {
      prefsRepo.selectSavedLocation(target)
    }

    if (showSwapToast) {
      swapBannerJob?.cancel()
      _locationSwapBanner.value = "${target.shortLabel} (${nextIdx + 1}/${locations.size})"
      swapBannerJob =
        viewModelScope.launch {
          delay(2_800L)
          _locationSwapBanner.value = null
        }
    }
  }

  fun setTemperatureUnit(unit: TemperatureUnit) {
    viewModelScope.launch { prefsRepo.setTemperatureUnit(unit) }
  }

  fun setWindSpeedUnit(unit: WindSpeedUnit) {
    viewModelScope.launch { prefsRepo.setWindSpeedUnit(unit) }
  }

  fun setPrecipitationUnit(unit: PrecipitationUnit) {
    viewModelScope.launch { prefsRepo.setPrecipitationUnit(unit) }
  }

  fun setUse24HourClock(use24Hour: Boolean) {
    viewModelScope.launch {
      prefsRepo.setUse24HourClock(use24Hour)
      _clockDisplay.value = buildClockDisplay(use24Hour)
    }
  }

  fun setDriftIntensity(intensity: DriftIntensity) {
    viewModelScope.launch { prefsRepo.setDriftIntensity(intensity) }
  }

  fun setDriftMotionMode(mode: DriftMotionMode) {
    viewModelScope.launch { prefsRepo.setDriftMotionMode(mode) }
  }

  fun setTextColorOption(option: TextColorOption) {
    viewModelScope.launch { prefsRepo.setTextColorOption(option) }
  }

  fun setShow7DayForecast(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShow7DayForecast(show) }
  }

  fun setShowBottomBarTemp24h(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarTemp24h(show) }
  }

  fun setShowBottomBarWind(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarWind(show) }
  }

  fun setShowBottomBarAirQuality(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarAirQuality(show) }
  }

  fun setShowBottomBarRainfall(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarRainfall(show) }
  }

  fun setShowBottomBarRainChance(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarRainChance(show) }
  }

  fun setShowBottomBarFeelsLike(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarFeelsLike(show) }
  }

  fun setShowBottomBarHumidityDew(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarHumidityDew(show) }
  }

  fun setShowBottomBarUvIndex(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowBottomBarUvIndex(show) }
  }

  fun setShowSevereWeatherAlerts(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowSevereWeatherAlerts(show) }
  }

  fun setAlertTickerSpeed(speed: AlertTickerSpeed) {
    viewModelScope.launch { prefsRepo.setAlertTickerSpeed(speed) }
  }

  fun setAutoRotateLocations(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setAutoRotateLocations(enabled) }
  }

  fun checkForAppUpdate() {
    val repo = BuildConfig.GITHUB_REPO.trim()
    val parts = repo.split("/").filter { it.isNotBlank() }
    if (parts.size != 2) {
      _appUpdateState.value = AppUpdateUiState.RepoNotConfigured
      return
    }
    if (_appUpdateState.value is AppUpdateUiState.Checking || _appUpdateState.value is AppUpdateUiState.Downloading) {
      return
    }

    updateCheckJob?.cancel()
    updateCheckJob =
      viewModelScope.launch {
        _appUpdateState.value = AppUpdateUiState.Checking
        runCatching {
          NetworkModule.gitHubReleasesApi.getLatestRelease(owner = parts[0], repo = parts[1])
        }.onSuccess { release ->
          val currentVersion = normalizeVersionTag(BuildConfig.VERSION_NAME).ifBlank { "1.01" }
          val latestVersion = normalizeVersionTag(release.tagName).ifBlank { release.tagName }
          val apkUrl =
            release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }?.browserDownloadUrl
              ?.trim()
              .orEmpty()

          if (isRemoteVersionNewer(currentVersion = currentVersion, remoteTag = release.tagName)) {
            _appUpdateState.value =
              AppUpdateUiState.UpdateAvailable(
                currentVersion = currentVersion,
                latestVersion = latestVersion,
                downloadUrl = apkUrl,
              )
          } else {
            _appUpdateState.value = AppUpdateUiState.UpToDate(currentVersion = currentVersion)
          }
        }.onFailure { error ->
          _appUpdateState.value =
            AppUpdateUiState.Error(
              error.localizedMessage ?: "Unable to check GitHub Releases right now."
            )
        }
      }
  }

  fun downloadUpdateApk(latestVersion: String, downloadUrl: String) {
    if (downloadUrl.isBlank()) {
      _appUpdateState.value =
        AppUpdateUiState.Error("Release v$latestVersion does not have an APK file attached yet.")
      return
    }
    if (_appUpdateState.value is AppUpdateUiState.Downloading) return

    updateCheckJob?.cancel()
    updateCheckJob =
      viewModelScope.launch {
        _appUpdateState.value =
          AppUpdateUiState.Downloading(
            latestVersion = latestVersion,
            downloadedBytes = 0L,
            totalBytes = -1L,
          )
        runCatching {
          val apkFile =
            AppUpdateManager.downloadApk(
              context = getApplication(),
              downloadUrl = downloadUrl,
              versionLabel = latestVersion,
            ) { downloadedBytes, totalBytes ->
              _appUpdateState.value =
                AppUpdateUiState.Downloading(
                  latestVersion = latestVersion,
                  downloadedBytes = downloadedBytes,
                  totalBytes = totalBytes,
                )
            }
          val compatibility = AppUpdateManager.verifyApkCompatibility(getApplication(), apkFile)
          val incompatibilityReason =
            (compatibility as? ApkCompatibilityResult.Incompatible)?.reason
          apkFile to incompatibilityReason
        }.onSuccess { (apkFile, incompatibilityReason) ->
          _appUpdateState.value =
            AppUpdateUiState.ReadyToInstall(
              latestVersion = latestVersion,
              apkFile = apkFile,
              autoLaunchInstall = incompatibilityReason == null,
              incompatibilityReason = incompatibilityReason,
            )
        }.onFailure { error ->
          _appUpdateState.value =
            AppUpdateUiState.Error(
              error.localizedMessage ?: "Unable to download update v$latestVersion."
            )
        }
      }
  }

  fun consumeAutoInstallLaunch() {
    val current = _appUpdateState.value
    if (current is AppUpdateUiState.ReadyToInstall && current.autoLaunchInstall) {
      _appUpdateState.value = current.copy(autoLaunchInstall = false)
    }
  }

  private fun buildClockDisplay(use24Hour: Boolean): ClockDisplay {
    val now = Date()
    val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
    val datePattern = "EEE, MMM d"
    return ClockDisplay(
      timeText = SimpleDateFormat(timePattern, Locale.getDefault()).format(now),
      dateText = SimpleDateFormat(datePattern, Locale.getDefault()).format(now),
    )
  }
}
