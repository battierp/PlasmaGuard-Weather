package com.example.data.repository

import android.content.Context
import com.example.data.local.MAX_SAVED_LOCATIONS
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.model.CachedNwsStation
import com.example.data.model.CitySearchResponse
import com.example.data.model.CitySearchResult
import com.example.data.model.DailyForecast
import com.example.data.model.HourlyMetricSlot
import com.example.data.model.HourlySlot
import com.example.data.model.NwsObservationPropertiesDto
import com.example.data.model.OpenMeteoAirQualityResponse
import com.example.data.model.OpenMeteoForecastResponse
import com.example.data.model.PersistedCityWeatherEntry
import com.example.data.model.SavedLocation
import com.example.data.model.TemperatureUnit
import com.example.data.model.WeatherAlert
import com.example.data.model.WeatherCondition
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WindSpeedUnit
import com.example.data.remote.NetworkModule
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

const val NOW_WEATHER_REFRESH_INTERVAL_MS = 5L * 60L * 1000L
const val CORE_WEATHER_REFRESH_INTERVAL_MS = 20L * 60L * 1000L
const val SEVEN_DAY_REFRESH_INTERVAL_MS = 60L * 60L * 1000L
const val OPEN_METEO_CURRENT_PARAM =
  "temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m,wind_gusts_10m,precipitation,rain,snowfall"

enum class WeatherRefreshTrigger {
  AUTO_OR_CACHE,
  SCHEDULED_20M,
  MANUAL_FULL,
}

data class CityCacheKey(
  val latKey: Long,
  val lonKey: Long,
  val tempUnit: TemperatureUnit,
  val windUnit: WindSpeedUnit,
) {
  companion object {
    fun from(latitude: Double, longitude: Double, tempUnit: TemperatureUnit, windUnit: WindSpeedUnit): CityCacheKey =
      CityCacheKey(
        latKey = (latitude * 10_000.0).roundToLong(),
        lonKey = (longitude * 10_000.0).roundToLong(),
        tempUnit = tempUnit,
        windUnit = windUnit,
      )
  }
}

data class CityWeatherCacheEntry(
  val snapshot: WeatherSnapshot,
  val lastCoreFetchEpochMs: Long,
  val last7DayFetchEpochMs: Long?,
  val lastNowFetchEpochMs: Long = lastCoreFetchEpochMs,
  val includedTemp24h: Boolean,
  val includedPrecip12h: Boolean,
  val includedWind12h: Boolean,
  val includedAirQuality: Boolean,
  val includedSevereAlerts: Boolean,
  val has7DayData: Boolean,
  val includedPrecipAmount: Boolean = false,
  val includedFeelsLike12h: Boolean = false,
  val includedHumidityDew12h: Boolean = false,
  val includedUvIndex12h: Boolean = false,
)

data class CityFetchPlan(
  val fetchCoreForecast: Boolean,
  val fetch7DayForecast: Boolean,
  val fetchAirQuality: Boolean,
  val fetchAlerts: Boolean,
) {
  val needsNetworkCall: Boolean
    get() = fetchCoreForecast || fetchAirQuality || fetchAlerts
}

fun buildOpenMeteoHourlyParam(settings: UserSettings): String? {
  val fields = LinkedHashSet<String>()
  if (settings.showBottomBarTemp24h) {
    fields += "temperature_2m"
    fields += "weather_code"
    fields += "is_day"
  }
  if (settings.showBottomBarRainfall) {
    fields += "precipitation"
    fields += "weather_code"
  }
  if (settings.showBottomBarRainChance) {
    fields += "precipitation_probability"
  }
  if (settings.showBottomBarWind) {
    fields += "wind_speed_10m"
    fields += "wind_direction_10m"
    fields += "wind_gusts_10m"
  }
  if (settings.showBottomBarFeelsLike) {
    fields += "apparent_temperature"
  }
  if (settings.showBottomBarHumidityDew) {
    fields += "relative_humidity_2m"
    fields += "dew_point_2m"
  }
  if (settings.showBottomBarUvIndex) {
    fields += "uv_index"
  }
  if (settings.showSevereWeatherAlerts) {
    fields += "weather_code"
  }
  return if (fields.isEmpty()) null else fields.joinToString(",")
}

fun buildOpenMeteoDailyParam(include7DayForecast: Boolean): String =
  if (include7DayForecast) {
    "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset"
  } else {
    "temperature_2m_max,temperature_2m_min,sunrise,sunset"
  }

fun resolveOpenMeteoForecastDays(settings: UserSettings, include7DayForecast: Boolean): Int =
  when {
    include7DayForecast -> 8
    settings.showBottomBar || settings.showSevereWeatherAlerts -> 2
    else -> 1
  }

fun planCityFetch(
  cachedEntry: CityWeatherCacheEntry?,
  settings: UserSettings,
  trigger: WeatherRefreshTrigger,
  nowMs: Long,
): CityFetchPlan {
  val coreExpired =
    cachedEntry == null ||
      trigger != WeatherRefreshTrigger.AUTO_OR_CACHE ||
      (nowMs - cachedEntry.lastCoreFetchEpochMs) >= CORE_WEATHER_REFRESH_INTERVAL_MS

  val sevenDayExpired =
    settings.show7DayForecast &&
      (trigger == WeatherRefreshTrigger.MANUAL_FULL ||
        cachedEntry == null ||
        !cachedEntry.has7DayData ||
        cachedEntry.last7DayFetchEpochMs == null ||
        (nowMs - cachedEntry.last7DayFetchEpochMs) >= SEVEN_DAY_REFRESH_INTERVAL_MS)

  val missingHourlyFields =
    cachedEntry == null ||
      (settings.showBottomBarTemp24h && !cachedEntry.includedTemp24h) ||
      (settings.showBottomBarRainfall && !cachedEntry.includedPrecipAmount) ||
      (settings.showBottomBarRainChance && !cachedEntry.includedPrecip12h) ||
      (settings.showBottomBarWind && !cachedEntry.includedWind12h) ||
      (settings.showBottomBarFeelsLike && !cachedEntry.includedFeelsLike12h) ||
      (settings.showBottomBarHumidityDew && !cachedEntry.includedHumidityDew12h) ||
      (settings.showBottomBarUvIndex && !cachedEntry.includedUvIndex12h) ||
      (settings.showSevereWeatherAlerts && !cachedEntry.includedSevereAlerts)

  val fetchCoreForecast = coreExpired || sevenDayExpired || missingHourlyFields
  val fetch7DayForecast = sevenDayExpired
  val fetchAirQuality =
    settings.showBottomBarAirQuality &&
      (coreExpired || !cachedEntry.includedAirQuality)
  val fetchAlerts =
    settings.showSevereWeatherAlerts &&
      (coreExpired || !cachedEntry.includedSevereAlerts)

  return CityFetchPlan(
    fetchCoreForecast = fetchCoreForecast,
    fetch7DayForecast = fetch7DayForecast,
    fetchAirQuality = fetchAirQuality,
    fetchAlerts = fetchAlerts,
  )
}

fun buildPrunedPersistedCityCache(
  cache: Map<CityCacheKey, CityWeatherCacheEntry>,
  savedLocations: List<SavedLocation>,
  activeSettings: UserSettings,
  maxCount: Int = MAX_SAVED_LOCATIONS,
): List<PersistedCityWeatherEntry> {
  val allowedCoords =
    buildList<Triple<Long, Long, Long>> {
      savedLocations.forEach { loc ->
        val latKey = (loc.latitude * 10_000.0).roundToLong()
        val lonKey = (loc.longitude * 10_000.0).roundToLong()
        val matchTol = if (loc.hasStreetAddress) 5L else 100L
        if (none { abs(it.first - latKey) < minOf(it.third, matchTol) && abs(it.second - lonKey) < minOf(it.third, matchTol) }) {
          add(Triple(latKey, lonKey, matchTol))
        }
      }
      val activeLatKey = (activeSettings.latitude * 10_000.0).roundToLong()
      val activeLonKey = (activeSettings.longitude * 10_000.0).roundToLong()
      if (none { abs(it.first - activeLatKey) < it.third && abs(it.second - activeLonKey) < it.third }) {
        add(Triple(activeLatKey, activeLonKey, 5L))
      }
    }

  val selected = ArrayList<PersistedCityWeatherEntry>(maxCount)
  for ((targetLatKey, targetLonKey, matchTol) in allowedCoords) {
    if (selected.size >= maxCount) break
    val candidates =
      cache.entries.filter { (key, _) ->
        abs(key.latKey - targetLatKey) < matchTol && abs(key.lonKey - targetLonKey) < matchTol
      }
    val best =
      candidates.firstOrNull { (key, _) ->
        key.tempUnit == activeSettings.temperatureUnit &&
          key.windUnit == activeSettings.windSpeedUnit
      } ?: candidates.maxByOrNull { (_, entry) -> entry.lastCoreFetchEpochMs }
        ?: continue

    val (key, entry) = best
    selected +=
      PersistedCityWeatherEntry(
        latKey = key.latKey,
        lonKey = key.lonKey,
        tempUnit = key.tempUnit,
        windUnit = key.windUnit,
        snapshot = entry.snapshot,
        lastCoreFetchEpochMs = entry.lastCoreFetchEpochMs,
        last7DayFetchEpochMs = entry.last7DayFetchEpochMs,
        lastNowFetchEpochMs = entry.lastNowFetchEpochMs,
        includedTemp24h = entry.includedTemp24h,
        includedPrecip12h = entry.includedPrecip12h,
        includedWind12h = entry.includedWind12h,
        includedAirQuality = entry.includedAirQuality,
        includedSevereAlerts = entry.includedSevereAlerts,
        has7DayData = entry.has7DayData,
        includedPrecipAmount = entry.includedPrecipAmount,
        includedFeelsLike12h = entry.includedFeelsLike12h,
        includedHumidityDew12h = entry.includedHumidityDew12h,
        includedUvIndex12h = entry.includedUvIndex12h,
      )
  }
  return selected
}

class WeatherRepository(
  private val prefsRepo: UserPreferencesRepository,
) {
  val settingsFlow: Flow<UserSettings> = prefsRepo.settingsFlow
  private val cityCache = ConcurrentHashMap<CityCacheKey, CityWeatherCacheEntry>()
  private val nwsStationCache = ConcurrentHashMap<Pair<Long, Long>, CachedNwsStation>()
  private val searchCache = ConcurrentHashMap<String, CitySearchResponse>()
  private val hydrateMutex = Mutex()
  private val nominatimMutex = Mutex()
  @Volatile private var lastNominatimCallMs = 0L
  @Volatile private var diskCacheHydrated = false

  suspend fun hydrateDiskCacheIfNeeded() {
    if (diskCacheHydrated) return
    hydrateMutex.withLock {
      if (diskCacheHydrated) return
      val persisted = prefsRepo.loadCachedCityMap()
      for (item in persisted) {
        val key =
          CityCacheKey(
            latKey = item.latKey,
            lonKey = item.lonKey,
            tempUnit = item.tempUnit,
            windUnit = item.windUnit,
          )
        cityCache.putIfAbsent(
          key,
          CityWeatherCacheEntry(
            snapshot = item.snapshot,
            lastCoreFetchEpochMs = item.lastCoreFetchEpochMs,
            last7DayFetchEpochMs = item.last7DayFetchEpochMs,
            lastNowFetchEpochMs = item.lastNowFetchEpochMs ?: item.lastCoreFetchEpochMs,
            includedTemp24h = item.includedTemp24h,
            includedPrecip12h = item.includedPrecip12h,
            includedWind12h = item.includedWind12h,
            includedAirQuality = item.includedAirQuality,
            includedSevereAlerts = item.includedSevereAlerts,
            has7DayData = item.has7DayData,
            includedPrecipAmount = item.includedPrecipAmount,
            includedFeelsLike12h = item.includedFeelsLike12h,
            includedHumidityDew12h = item.includedHumidityDew12h,
            includedUvIndex12h = item.includedUvIndex12h,
          ),
        )
      }
      val stations = prefsRepo.loadCachedNwsStations()
      for (station in stations) {
        nwsStationCache.putIfAbsent(station.latKey to station.lonKey, station)
      }
      diskCacheHydrated = true
    }
  }

  suspend fun loadBestCached(settings: UserSettings): WeatherSnapshot? =
    withContext(Dispatchers.IO) {
      hydrateDiskCacheIfNeeded()
      getMemoryCachedSnapshot(settings) ?: prefsRepo.loadCachedWeather()?.let { legacy ->
        applyVisibilityFilters(legacy, settings)
      }
    }

  fun getMemoryCachedSnapshot(settings: UserSettings): WeatherSnapshot? {
    val key =
      CityCacheKey.from(
        latitude = settings.latitude,
        longitude = settings.longitude,
        tempUnit = settings.temperatureUnit,
        windUnit = settings.windSpeedUnit,
      )
    val entry = cityCache[key] ?: return null
    return applyVisibilityFilters(entry.snapshot, settings)
  }

  suspend fun getWeather(
    settings: UserSettings,
    trigger: WeatherRefreshTrigger = WeatherRefreshTrigger.AUTO_OR_CACHE,
    persistSnapshot: Boolean = true,
  ): Result<WeatherSnapshot> =
    withContext(Dispatchers.IO) {
      try {
        val activeSettings =
          if (!settings.hasExplicitLocation) {
            detectApproximateLocation()?.let { detected ->
              prefsRepo.saveLocation(
                cityName = detected.name,
                latitude = detected.latitude,
                longitude = detected.longitude,
                admin1 = detected.admin1,
                country = detected.country,
                explicit = true,
              )
              settings.copy(
                cityName = detected.name,
                latitude = detected.latitude,
                longitude = detected.longitude,
                hasExplicitLocation = true,
              )
            } ?: settings
          } else {
            settings
          }

        hydrateDiskCacheIfNeeded()
        val windUnit = activeSettings.windSpeedUnit
        val cacheKey =
          CityCacheKey.from(
            latitude = activeSettings.latitude,
            longitude = activeSettings.longitude,
            tempUnit = activeSettings.temperatureUnit,
            windUnit = windUnit,
          )
        val cachedEntry = cityCache[cacheKey]
        val nowMs = System.currentTimeMillis()
        val plan =
          planCityFetch(
            cachedEntry = cachedEntry,
            settings = activeSettings,
            trigger = trigger,
            nowMs = nowMs,
          )

        if (!plan.needsNetworkCall && cachedEntry != null) {
          val filtered = applyVisibilityFilters(cachedEntry.snapshot, activeSettings)
          if (persistSnapshot) {
            prefsRepo.saveCachedWeather(filtered)
          }
          return@withContext Result.success(filtered)
        }

        val (forecastResponse, nwsAlerts, airQualityResponse, nwsLiveObs) =
          coroutineScope {
            val forecastDeferred =
              if (plan.fetchCoreForecast) {
                async {
                  NetworkModule.forecastApi.getForecast(
                    latitude = activeSettings.latitude,
                    longitude = activeSettings.longitude,
                    current = OPEN_METEO_CURRENT_PARAM,
                    hourly = buildOpenMeteoHourlyParam(activeSettings),
                    daily = buildOpenMeteoDailyParam(plan.fetch7DayForecast),
                    temperatureUnit = activeSettings.temperatureUnit.apiParam,
                    windSpeedUnit = windUnit.apiParam,
                    forecastDays = resolveOpenMeteoForecastDays(activeSettings, plan.fetch7DayForecast),
                  )
                }
              } else {
                null
              }
            val alertsDeferred =
              if (plan.fetchAlerts) {
                async { fetchNwsAlerts(activeSettings.latitude, activeSettings.longitude) }
              } else {
                null
              }
            val airQualityDeferred =
              if (plan.fetchAirQuality) {
                async {
                  runCatching {
                    NetworkModule.airQualityApi.getAirQuality(
                      latitude = activeSettings.latitude,
                      longitude = activeSettings.longitude,
                    )
                  }.getOrNull()
                }
              } else {
                null
              }
            val nwsObsDeferred =
              if (plan.fetchCoreForecast) {
                async { fetchNwsLiveObservation(activeSettings.latitude, activeSettings.longitude) }
              } else {
                null
              }
            NwsFetchBundle(
              forecast = forecastDeferred?.await(),
              alerts = alertsDeferred?.await(),
              airQuality = airQualityDeferred?.await(),
              nwsObs = nwsObsDeferred?.await(),
            )
          }

        val updatedTimeMs = System.currentTimeMillis()
        val fullSnapshot =
          if (forecastResponse != null) {
            val mapped =
              mapToSnapshot(
                response = forecastResponse,
                airQuality = airQualityResponse,
                settings = activeSettings,
                windUnit = windUnit,
                nwsAlerts = nwsAlerts ?: cachedEntry?.snapshot?.alerts.orEmpty(),
                nwsObs = nwsLiveObs,
                nowMs = updatedTimeMs,
              )
            val preservedDaily =
              if (plan.fetch7DayForecast) mapped.dailyForecasts
              else cachedEntry?.snapshot?.dailyForecasts.orEmpty()
            val preservedNext12Hours =
              if (!plan.fetchAirQuality && cachedEntry != null && activeSettings.showBottomBarAirQuality) {
                mergeAirQualityFromExisting(mapped.next12Hours, cachedEntry.snapshot.next12Hours)
              } else {
                mapped.next12Hours
              }
            mapped.copy(
              dailyForecasts = preservedDaily,
              next12Hours = preservedNext12Hours,
            )
          } else {
            val base = cachedEntry?.snapshot ?: error("Missing cached forecast for partial merge")
            val mergedNext12 =
              if (plan.fetchAirQuality && airQualityResponse != null) {
                mergeAirQualityResponse(base.next12Hours, airQualityResponse)
              } else {
                base.next12Hours
              }
            val mergedAlerts =
              when {
                !activeSettings.showSevereWeatherAlerts -> emptyList()
                plan.fetchAlerts -> nwsAlerts.orEmpty()
                else -> base.alerts
              }
            base.copy(
              next12Hours = mergedNext12,
              alerts = mergedAlerts,
              fetchedAtEpochMs = updatedTimeMs,
              isCached = false,
            )
          }

        val updatedEntry =
          CityWeatherCacheEntry(
            snapshot = fullSnapshot,
            lastCoreFetchEpochMs =
              if (plan.fetchCoreForecast) updatedTimeMs
              else cachedEntry?.lastCoreFetchEpochMs ?: updatedTimeMs,
            last7DayFetchEpochMs =
              when {
                plan.fetch7DayForecast -> updatedTimeMs
                else -> cachedEntry?.last7DayFetchEpochMs
              },
            lastNowFetchEpochMs =
              if (plan.fetchCoreForecast) updatedTimeMs
              else cachedEntry?.lastNowFetchEpochMs ?: updatedTimeMs,
            includedTemp24h =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarTemp24h
              else cachedEntry?.includedTemp24h ?: activeSettings.showBottomBarTemp24h,
            includedPrecip12h =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarRainChance
              else cachedEntry?.includedPrecip12h ?: activeSettings.showBottomBarRainChance,
            includedWind12h =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarWind
              else cachedEntry?.includedWind12h ?: activeSettings.showBottomBarWind,
            includedAirQuality =
              if (plan.fetchAirQuality) (airQualityResponse != null)
              else (cachedEntry?.includedAirQuality ?: false) && activeSettings.showBottomBarAirQuality,
            includedSevereAlerts =
              if (plan.fetchAlerts) true
              else (cachedEntry?.includedSevereAlerts ?: false) && activeSettings.showSevereWeatherAlerts,
            has7DayData =
              when {
                plan.fetch7DayForecast -> fullSnapshot.dailyForecasts.isNotEmpty()
                else -> cachedEntry?.has7DayData ?: false
              },
            includedPrecipAmount =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarRainfall
              else cachedEntry?.includedPrecipAmount ?: false,
            includedFeelsLike12h =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarFeelsLike
              else cachedEntry?.includedFeelsLike12h ?: false,
            includedHumidityDew12h =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarHumidityDew
              else cachedEntry?.includedHumidityDew12h ?: false,
            includedUvIndex12h =
              if (plan.fetchCoreForecast) activeSettings.showBottomBarUvIndex
              else cachedEntry?.includedUvIndex12h ?: false,
          )
        cityCache[cacheKey] = updatedEntry
        runCatching {
          val pruned =
            buildPrunedPersistedCityCache(
              cache = cityCache,
              savedLocations = activeSettings.savedLocations,
              activeSettings = activeSettings,
            )
          prefsRepo.saveCachedCityMap(pruned)
        }

        val visibleSnapshot = applyVisibilityFilters(fullSnapshot, activeSettings)
        if (persistSnapshot) {
          prefsRepo.saveCachedWeather(visibleSnapshot)
        }
        Result.success(visibleSnapshot)
      } catch (e: Exception) {
        val memoryFallback = getMemoryCachedSnapshot(settings)
        if (memoryFallback != null) {
          Result.success(memoryFallback.copy(isCached = true))
        } else {
          val cached = prefsRepo.loadCachedWeather()
          if (cached != null) {
            Result.success(applyVisibilityFilters(cached, settings))
          } else {
            Result.failure(e)
          }
        }
      }
    }

  suspend fun refreshActiveNowWeather(settings: UserSettings): WeatherSnapshot? =
    withContext(Dispatchers.IO) {
      hydrateDiskCacheIfNeeded()
      val cacheKey =
        CityCacheKey.from(
          latitude = settings.latitude,
          longitude = settings.longitude,
          tempUnit = settings.temperatureUnit,
          windUnit = settings.windSpeedUnit,
        )
      val cachedEntry = cityCache[cacheKey] ?: return@withContext null
      val nowMs = System.currentTimeMillis()
      if ((nowMs - cachedEntry.lastNowFetchEpochMs) < NOW_WEATHER_REFRESH_INTERVAL_MS) {
        return@withContext null
      }

      val (forecastResponse, nwsObs) =
        coroutineScope {
          val currentDeferred = async {
            runCatching {
              NetworkModule.forecastApi.getForecast(
                latitude = settings.latitude,
                longitude = settings.longitude,
                current = OPEN_METEO_CURRENT_PARAM,
                hourly = null,
                daily = null,
                temperatureUnit = settings.temperatureUnit.apiParam,
                windSpeedUnit = settings.windSpeedUnit.apiParam,
                forecastDays = 1,
              )
            }.getOrNull()
          }
          val nwsDeferred = async {
            fetchNwsLiveObservation(settings.latitude, settings.longitude)
          }
          currentDeferred.await() to nwsDeferred.await()
        }

      val current = forecastResponse?.current ?: return@withContext null
      val updatedTimeMs = System.currentTimeMillis()
      val isDayNow = (current.isDay ?: 1) == 1
      val nwsCond =
        nwsObs?.props?.let { props ->
          parseNwsConditionOverride(props.presentWeather, props.textDescription, isDayNow)
        }
      val nwsTimeMs = parseIsoTimestampEpochMs(nwsObs?.props?.timestamp)
      val resolved =
        resolveLiveCondition(
          openMeteoCode = current.weatherCode ?: 0,
          isDay = isDayNow,
          currentPrecipitationMm = current.precipitation,
          currentRainMm = current.rain,
          currentSnowfallCm = current.snowfall,
          nwsStationId = nwsObs?.stationId,
          nwsCondition = nwsCond,
          nwsTimestampMs = nwsTimeMs,
          nwsDistanceKm = nwsObs?.distanceKm,
          nowMs = updatedTimeMs,
        )

      val updatedSnapshot =
        cachedEntry.snapshot.copy(
          currentTemp = current.temperature2m?.roundToInt() ?: cachedEntry.snapshot.currentTemp,
          feelsLikeTemp = current.apparentTemperature?.roundToInt()
            ?: current.temperature2m?.roundToInt()
            ?: cachedEntry.snapshot.feelsLikeTemp,
          humidityPercent = current.relativeHumidity2m ?: cachedEntry.snapshot.humidityPercent,
          windSpeed = current.windSpeed10m?.roundToInt() ?: cachedEntry.snapshot.windSpeed,
          windGusts = current.windGusts10m?.roundToInt() ?: cachedEntry.snapshot.windGusts,
          currentCondition = resolved.condition,
          fetchedAtEpochMs = updatedTimeMs,
          isCached = false,
          liveObsSourceLabel = resolved.sourceLabel,
          liveObsEpochMs = resolved.observationEpochMs,
        )
      cityCache[cacheKey] =
        cachedEntry.copy(
          snapshot = updatedSnapshot,
          lastNowFetchEpochMs = updatedTimeMs,
        )
      runCatching {
        val pruned =
          buildPrunedPersistedCityCache(
            cache = cityCache,
            savedLocations = settings.savedLocations,
            activeSettings = settings,
          )
        prefsRepo.saveCachedCityMap(pruned)
      }
      val visible = applyVisibilityFilters(updatedSnapshot, settings)
      prefsRepo.saveCachedWeather(visible)
      visible
    }

  suspend fun refreshOtherSavedLocations(
    settings: UserSettings,
    trigger: WeatherRefreshTrigger,
  ) {
    val others =
      settings.savedLocations.filterNot { loc ->
        loc.matches(settings.latitude, settings.longitude)
      }
    for (loc in others) {
      getWeather(
        settings =
          settings.copy(
            cityName = loc.shortLabel,
            latitude = loc.latitude,
            longitude = loc.longitude,
            hasExplicitLocation = true,
          ),
        trigger = trigger,
        persistSnapshot = false,
      )
    }
  }

  private fun applyVisibilityFilters(snapshot: WeatherSnapshot, settings: UserSettings): WeatherSnapshot =
    snapshot.copy(
      locationName = settings.cityName,
      dailyForecasts = if (settings.show7DayForecast) snapshot.dailyForecasts else emptyList(),
      alerts = if (settings.showSevereWeatherAlerts) snapshot.alerts else emptyList(),
    )

  private fun mergeAirQualityFromExisting(
    target: List<HourlyMetricSlot>,
    previous: List<HourlyMetricSlot>,
  ): List<HourlyMetricSlot> {
    if (previous.isEmpty()) return target
    val byHourMin = previous.associateBy { it.hour24 to it.minute }
    return target.map { slot ->
      slot.copy(usAqi = byHourMin[slot.hour24 to slot.minute]?.usAqi ?: slot.usAqi)
    }
  }

  private fun mergeAirQualityResponse(
    target: List<HourlyMetricSlot>,
    airQuality: OpenMeteoAirQualityResponse,
  ): List<HourlyMetricSlot> {
    val aqTimes = airQuality.hourly?.time.orEmpty()
    val aqValues = airQuality.hourly?.usAqi.orEmpty()
    if (aqTimes.isEmpty() || aqValues.isEmpty()) return target
    if (target.isEmpty()) {
      return aqTimes.take(12).mapIndexed { idx, timeKey ->
        val (hour24, minute) = parseHourMinute(timeKey)
        HourlyMetricSlot(
          hour24 = hour24,
          minute = minute,
          precipProbability = 0,
          windSpeed = 0,
          usAqi = aqValues.getOrNull(idx),
        )
      }
    }
    val byHourMin =
      buildMap {
        aqTimes.forEachIndexed { idx, timeKey ->
          put(parseHourMinute(timeKey), aqValues.getOrNull(idx))
        }
      }
    return target.map { slot ->
      slot.copy(usAqi = byHourMin[slot.hour24 to slot.minute] ?: slot.usAqi)
    }
  }

  private suspend fun fetchNwsAlerts(latitude: Double, longitude: Double): List<WeatherAlert> =
    runCatching {
      val point = String.format(Locale.US, "%.4f,%.4f", latitude, longitude)
      val response = NetworkModule.nwsAlertApi.getActiveAlerts(point)
      response.features
        .orEmpty()
        .mapNotNull { feature ->
          val props = feature.properties ?: return@mapNotNull null
          if (props.status.equals("Test", ignoreCase = true)) return@mapNotNull null
          val event = props.event?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val severity = props.severity?.trim()?.takeIf { it.isNotEmpty() } ?: "Moderate"
          val headline =
            props.headline?.trim()?.takeIf { it.isNotEmpty() }
              ?: "$event in effect"
          WeatherAlert(event = event, severity = severity, headline = headline)
        }
        .distinctBy { "${it.event}:${it.headline}" }
        .take(3)
    }.getOrDefault(emptyList())

  private suspend fun resolveNearestNwsStation(
    latitude: Double,
    longitude: Double,
  ): CachedNwsStation? {
    val coordKey = (latitude * 100.0).roundToLong() to (longitude * 100.0).roundToLong()
    nwsStationCache[coordKey]?.let { cached ->
      return if (cached.stationId.isNotEmpty()) cached else null
    }

    val resolved =
      runCatching {
        val point = String.format(Locale.US, "%.4f,%.4f", latitude, longitude)
        val points = NetworkModule.nwsObservationApi.getPoints(point)
        val stationsUrl = points.properties?.observationStations?.takeIf { it.isNotBlank() }
          ?: return@runCatching CachedNwsStation(coordKey.first, coordKey.second, "", 9999.0)
        val stationsResp = NetworkModule.nwsObservationApi.getStations(stationsUrl)
        val nearest =
          stationsResp.features.orEmpty().mapNotNull { feature ->
            val id = feature.properties?.stationIdentifier?.trim()?.takeIf { it.isNotEmpty() }
              ?: return@mapNotNull null
            val coords = feature.geometry?.coordinates
            val stationLon = coords?.getOrNull(0) ?: return@mapNotNull null
            val stationLat = coords.getOrNull(1) ?: return@mapNotNull null
            val dist = haversineDistanceKm(latitude, longitude, stationLat, stationLon)
            CachedNwsStation(coordKey.first, coordKey.second, id, dist)
          }.minByOrNull { it.distanceKm }
            ?: CachedNwsStation(coordKey.first, coordKey.second, "", 9999.0)
        nearest
      }.getOrNull()

    if (resolved != null) {
      nwsStationCache[coordKey] = resolved
      runCatching {
        prefsRepo.saveCachedNwsStations(nwsStationCache.values.toList())
      }
      return if (resolved.stationId.isNotEmpty()) resolved else null
    }
    return null
  }

  private suspend fun fetchNwsLiveObservation(
    latitude: Double,
    longitude: Double,
  ): NwsObsResult? =
    runCatching {
      val station = resolveNearestNwsStation(latitude, longitude) ?: return@runCatching null
      if (station.distanceKm > NWS_MAX_STATION_DISTANCE_KM) return@runCatching null
      val latest = NetworkModule.nwsObservationApi.getLatestObservation(station.stationId)
      val props = latest.properties ?: return@runCatching null
      NwsObsResult(
        stationId = station.stationId,
        distanceKm = station.distanceKm,
        props = props,
      )
    }.getOrNull()

  suspend fun detectApproximateLocation(): CitySearchResult? =
    withContext(Dispatchers.IO) {
      runCatching {
        val geo = NetworkModule.ipGeoApi.detectLocation()
        val lat = geo.latitude?.toDoubleOrNull() ?: return@runCatching null
        val lon = geo.longitude?.toDoubleOrNull() ?: return@runCatching null
        val city = geo.city?.takeIf { it.isNotBlank() } ?: return@runCatching null
        CitySearchResult(
          name = city,
          admin1 = geo.region,
          country = geo.country,
          latitude = lat,
          longitude = lon,
        )
      }.getOrNull()
    }

  suspend fun searchCitiesHybrid(
    query: String,
    biasLatitude: Double? = null,
    biasLongitude: Double? = null,
    allowNominatimFallback: Boolean = false,
  ): Result<CitySearchResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trimmed = com.example.data.model.normalizeCityAutocompleteQuery(query)
          ?: return@runCatching CitySearchResponse(emptyList())
        val biasKey =
          if (biasLatitude != null && biasLongitude != null) {
            "${(biasLatitude * 10.0).roundToLong()},${(biasLongitude * 10.0).roundToLong()}"
          } else {
            "global"
          }
        val cacheKey = "${trimmed.lowercase(Locale.US)}|$biasKey|nom=$allowNominatimFallback"
        searchCache[cacheKey]?.let { return@runCatching it }

        // 1. Primary: Photon (Komoot/OSM) type-ahead autocomplete biased toward active/IP coordinates.
        val photonResults =
          runCatching {
            val useBias = biasLatitude != null && biasLongitude != null
            NetworkModule.photonApi
              .searchAutocomplete(
                query = trimmed,
                latitude = if (useBias) biasLatitude else null,
                longitude = if (useBias) biasLongitude else null,
                locationBiasScale = if (useBias) 0.35 else null,
              )
              .features
              .orEmpty()
              .mapNotNull { formatPhotonResult(it) }
              .distinctBy { "${it.displayName}|${it.addressLine.orEmpty()}" }
              .take(6)
          }.getOrDefault(emptyList())

        val finalResponse =
          when {
            photonResults.isNotEmpty() ->
              CitySearchResponse(results = photonResults, usedCityFallback = false)

            allowNominatimFallback -> {
              // 2. Submit-only fallback: Nominatim (strictly paced >= 1.1s between calls).
              val nomResults =
                runCatching {
                  nominatimMutex.withLock {
                    val waitMs = NOMINATIM_MIN_INTERVAL_MS - (System.currentTimeMillis() - lastNominatimCallMs)
                    if (waitMs > 0L) delay(waitMs)
                    lastNominatimCallMs = System.currentTimeMillis()
                  }
                  NetworkModule.nominatimApi
                    .searchAddress(trimmed)
                    .mapNotNull { formatNominatimResult(it) }
                    .distinctBy { "${it.displayName}|${it.addressLine.orEmpty()}" }
                    .take(6)
                }.getOrDefault(emptyList())

              if (nomResults.isNotEmpty()) {
                CitySearchResponse(results = nomResults, usedCityFallback = false)
              } else {
                searchOpenMeteoCityFallback(trimmed)
              }
            }

            else -> {
              // 3. Fallback: Open-Meteo city/zip geocoding when Photon is empty or unavailable.
              searchOpenMeteoCityFallback(trimmed)
            }
          }

        if (finalResponse.results.isNotEmpty()) {
          searchCache[cacheKey] = finalResponse
        }
        finalResponse
      }
    }

  private suspend fun searchOpenMeteoCityFallback(trimmed: String): CitySearchResponse {
    val cityResponse = NetworkModule.geocodingApi.searchCity(trimmed)
    val cityResults =
      cityResponse.results.orEmpty().mapNotNull { item ->
        val name = item.name ?: return@mapNotNull null
        val lat = item.latitude ?: return@mapNotNull null
        val lon = item.longitude ?: return@mapNotNull null
        CitySearchResult(
          name = name,
          admin1 = item.admin1,
          country = item.country,
          latitude = lat,
          longitude = lon,
          addressLine = null,
          isAddressMatch = false,
        )
      }.distinctBy { it.displayName }
    return CitySearchResponse(results = cityResults, usedCityFallback = cityResults.isNotEmpty())
  }

  suspend fun loadCached(): WeatherSnapshot? = prefsRepo.loadCachedWeather()

  private fun mapToSnapshot(
    response: OpenMeteoForecastResponse,
    airQuality: OpenMeteoAirQualityResponse?,
    settings: UserSettings,
    windUnit: WindSpeedUnit,
    nwsAlerts: List<WeatherAlert>,
    nwsObs: NwsObsResult?,
    nowMs: Long,
  ): WeatherSnapshot {
    val current = response.current ?: error("Missing current weather payload")
    val isDayNow = (current.isDay ?: 1) == 1
    val currentCode = current.weatherCode ?: 0
    val nwsCond =
      nwsObs?.props?.let { props ->
        parseNwsConditionOverride(props.presentWeather, props.textDescription, isDayNow)
      }
    val nwsTimeMs = parseIsoTimestampEpochMs(nwsObs?.props?.timestamp)
    val resolvedLive =
      resolveLiveCondition(
        openMeteoCode = currentCode,
        isDay = isDayNow,
        currentPrecipitationMm = current.precipitation,
        currentRainMm = current.rain,
        currentSnowfallCm = current.snowfall,
        nwsStationId = nwsObs?.stationId,
        nwsCondition = nwsCond,
        nwsTimestampMs = nwsTimeMs,
        nwsDistanceKm = nwsObs?.distanceKm,
        nowMs = nowMs,
      )
    val currentCondition = resolvedLive.condition

    val hourlyDto = response.hourly
    val hourlyTimes = hourlyDto?.time.orEmpty()
    val hourlyTemps = hourlyDto?.temperature2m.orEmpty()
    val hourlyCodes = hourlyDto?.weatherCode.orEmpty()
    val hourlyPrecip = hourlyDto?.precipitationProbability.orEmpty()
    val hourlyPrecipAmount = hourlyDto?.precipitation.orEmpty()
    val hourlyIsDay = hourlyDto?.isDay.orEmpty()
    val hourlyWindSpeed = hourlyDto?.windSpeed10m.orEmpty()
    val hourlyWindDir = hourlyDto?.windDirection10m.orEmpty()
    val hourlyWindGusts = hourlyDto?.windGusts10m.orEmpty()
    val hourlyApparentTemp = hourlyDto?.apparentTemperature.orEmpty()
    val hourlyHumidity = hourlyDto?.relativeHumidity2m.orEmpty()
    val hourlyDewPoint = hourlyDto?.dewPoint2m.orEmpty()
    val hourlyUvIndex = hourlyDto?.uvIndex.orEmpty()

    val aqiByTime: Map<String, Int?> =
      buildMap {
        val aqTimes = airQuality?.hourly?.time.orEmpty()
        val aqValues = airQuality?.hourly?.usAqi.orEmpty()
        aqTimes.forEachIndexed { idx, timeKey ->
          put(timeKey, aqValues.getOrNull(idx))
        }
      }

    val currentTimeStr = current.time.orEmpty()
    val (_, currentMinute) = parseHourMinute(currentTimeStr)
    val currentHourIdx =
      hourlyTimes.indexOfLast { it <= currentTimeStr }.let { idx -> if (idx >= 0) idx else 0 }
    val hourStepFromCurrent = if (currentMinute >= 30) 2 else 1
    val startIdx = (currentHourIdx + hourStepFromCurrent).coerceAtMost((hourlyTimes.size - 1).coerceAtLeast(0))

    // Pick 12 slots every 2 hours starting ~1 hour from now (+1h .. +23h)
    val hourlySlots = buildList {
      var offset = 0
      while (size < 12 && (startIdx + offset) < hourlyTimes.size) {
        val i = startIdx + offset
        val timeStr = hourlyTimes[i]
        val (hour24, minute) = parseHourMinute(timeStr)
        val temp = hourlyTemps.getOrNull(i)?.roundToInt() ?: current.temperature2m?.roundToInt() ?: 0
        val dayFlag = (hourlyIsDay.getOrNull(i) ?: 1) == 1
        val code = hourlyCodes.getOrNull(i) ?: 0
        val precip = hourlyPrecip.getOrNull(i) ?: 0
        add(
          HourlySlot(
            hour24 = hour24,
            minute = minute,
            temperature = temp,
            condition = WeatherCondition.fromWmoCode(code, dayFlag),
            precipProbability = precip.coerceIn(0, 100),
            isDay = dayFlag,
            isNow = false,
          )
        )
        offset += 2
      }
    }

    val windSpeedNow = current.windSpeed10m?.roundToInt() ?: 0
    val windGustsNow = current.windGusts10m?.roundToInt() ?: 0
    val startIdx12h = (currentHourIdx + 1).coerceAtMost((hourlyTimes.size - 1).coerceAtLeast(0))
    val next12Hours =
      if (hourlyTimes.isNotEmpty()) {
        buildList {
          var offset = 0
          while (size < 12 && (startIdx12h + offset) < hourlyTimes.size) {
            val i = startIdx12h + offset
            val timeStr = hourlyTimes[i]
            val (hour24, minute) = parseHourMinute(timeStr)
            val precip = hourlyPrecip.getOrNull(i) ?: 0
            val precipMm = (hourlyPrecipAmount.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
            val isSnow = isWmoSnowCode(hourlyCodes.getOrNull(i) ?: 0)
            val wSpeed = hourlyWindSpeed.getOrNull(i)?.roundToInt() ?: windSpeedNow
            val wGusts = hourlyWindGusts.getOrNull(i)?.roundToInt() ?: windGustsNow
            val wDir = hourlyWindDir.getOrNull(i) ?: 0
            add(
              HourlyMetricSlot(
                hour24 = hour24,
                minute = minute,
                precipProbability = precip.coerceIn(0, 100),
                windSpeed = wSpeed.coerceAtLeast(0),
                windGusts = wGusts.coerceAtLeast(0),
                windDirectionDeg = wDir,
                usAqi = aqiByTime[timeStr],
                precipAmountMm = precipMm,
                isSnow = isSnow,
                feelsLikeTemp = hourlyApparentTemp.getOrNull(i)?.roundToInt(),
                humidityPercent = hourlyHumidity.getOrNull(i)?.coerceIn(0, 100),
                dewPointTemp = hourlyDewPoint.getOrNull(i)?.roundToInt(),
                uvIndex = hourlyUvIndex.getOrNull(i)?.coerceAtLeast(0.0),
              )
            )
            offset += 1
          }
        }
      } else {
        val aqTimes = airQuality?.hourly?.time.orEmpty()
        val aqValues = airQuality?.hourly?.usAqi.orEmpty()
        val aqStartIdx =
          (aqTimes.indexOfLast { it <= currentTimeStr }.coerceAtLeast(0) + 1)
            .coerceAtMost((aqTimes.size - 1).coerceAtLeast(0))
        buildList {
          var offset = 0
          while (size < 12 && (aqStartIdx + offset) < aqTimes.size) {
            val i = aqStartIdx + offset
            val (hour24, minute) = parseHourMinute(aqTimes[i])
            add(
              HourlyMetricSlot(
                hour24 = hour24,
                minute = minute,
                precipProbability = 0,
                windSpeed = windSpeedNow.coerceAtLeast(0),
                windGusts = windGustsNow.coerceAtLeast(0),
                windDirectionDeg = 0,
                usAqi = aqValues.getOrNull(i),
              )
            )
            offset += 1
          }
        }
      }

    val dailyDto = response.daily
    val dailyTimes = dailyDto?.time.orEmpty()
    val dailyCodes = dailyDto?.weatherCode.orEmpty()
    val dailyMax = dailyDto?.temperature2mMax.orEmpty()
    val dailyMin = dailyDto?.temperature2mMin.orEmpty()
    val dailyPrecip = dailyDto?.precipitationProbabilityMax.orEmpty()

    val dateParser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayFormatter = SimpleDateFormat("EEE", Locale.getDefault())

    val todayHigh = dailyMax.firstOrNull()?.roundToInt() ?: current.temperature2m?.roundToInt() ?: 0
    val todayLow = dailyMin.firstOrNull()?.roundToInt() ?: current.temperature2m?.roundToInt() ?: 0

    // 7-day forecast starting from tomorrow (index 1..7)
    val dailyForecasts =
      (1 until dailyTimes.size).take(7).map { index ->
        val dateStr = dailyTimes[index]
        val dayLabel =
          runCatching {
            val parsed = dateParser.parse(dateStr)
            if (parsed != null) dayFormatter.format(parsed) else dateStr
          }.getOrDefault(dateStr)
        val code = dailyCodes.getOrNull(index) ?: 0
        DailyForecast(
          dayLabel = dayLabel,
          condition = WeatherCondition.fromWmoCode(code, isDay = true),
          highTemp = dailyMax.getOrNull(index)?.roundToInt() ?: 0,
          lowTemp = dailyMin.getOrNull(index)?.roundToInt() ?: 0,
          precipProbabilityMax = (dailyPrecip.getOrNull(index) ?: 0).coerceIn(0, 100),
        )
      }

    val windSpeed = current.windSpeed10m?.roundToInt() ?: 0
    val windGusts = current.windGusts10m?.roundToInt() ?: 0
    val nearTermCodes =
      listOf(currentCode) +
        (0 until 12).mapNotNull { delta -> hourlyCodes.getOrNull(currentHourIdx + delta) }

    val resolvedAlerts =
      if (!settings.showSevereWeatherAlerts) {
        emptyList()
      } else if (nwsAlerts.isNotEmpty()) {
        nwsAlerts
      } else {
        deriveMeteorologicalAdvisories(
          cityName = settings.cityName,
          wmoCodes = nearTermCodes,
          windGusts = windGusts,
          windUnit = windUnit,
        )
      }

    val todaySunrise = parseOptionalHourMinute(dailyDto?.sunrise?.firstOrNull())
    val todaySunset = parseOptionalHourMinute(dailyDto?.sunset?.firstOrNull())

    return WeatherSnapshot(
      locationName = settings.cityName,
      latitude = settings.latitude,
      longitude = settings.longitude,
      currentTemp = current.temperature2m?.roundToInt() ?: 0,
      feelsLikeTemp = current.apparentTemperature?.roundToInt() ?: current.temperature2m?.roundToInt() ?: 0,
      todayHighTemp = todayHigh,
      todayLowTemp = todayLow,
      humidityPercent = current.relativeHumidity2m ?: 0,
      windSpeed = windSpeed,
      windGusts = windGusts,
      windUnitLabel = windUnit.displayLabel,
      tempUnit = settings.temperatureUnit,
      currentCondition = currentCondition,
      hourlySlots = hourlySlots,
      next12Hours = next12Hours,
      dailyForecasts = dailyForecasts,
      alerts = resolvedAlerts,
      sunriseHour24 = todaySunrise?.first,
      sunriseMinute = todaySunrise?.second,
      sunsetHour24 = todaySunset?.first,
      sunsetMinute = todaySunset?.second,
      fetchedAtEpochMs = nowMs,
      isCached = false,
      liveObsSourceLabel = resolvedLive.sourceLabel,
      liveObsEpochMs = resolvedLive.observationEpochMs,
    )
  }

  private fun parseOptionalHourMinute(isoTime: String?): Pair<Int, Int>? {
    if (isoTime.isNullOrBlank()) return null
    val tIndex = isoTime.indexOf('T')
    if (tIndex < 0 || tIndex + 5 >= isoTime.length) return null
    val hh = isoTime.substring(tIndex + 1, tIndex + 3).toIntOrNull() ?: return null
    val mm = isoTime.substring(tIndex + 4, tIndex + 6).toIntOrNull() ?: return null
    if (hh !in 0..23 || mm !in 0..59) return null
    return hh to mm
  }

  private fun parseHourMinute(isoTime: String): Pair<Int, Int> {
    val tIndex = isoTime.indexOf('T')
    if (tIndex < 0 || tIndex + 5 >= isoTime.length) return 12 to 0
    val hh = isoTime.substring(tIndex + 1, tIndex + 3).toIntOrNull() ?: 12
    val mm = isoTime.substring(tIndex + 4, tIndex + 6).toIntOrNull() ?: 0
    return hh to mm
  }

  companion object {
    @Volatile private var instance: WeatherRepository? = null

    fun getInstance(context: Context): WeatherRepository {
      NetworkModule.init(context)
      return instance ?: synchronized(this) {
        instance ?: WeatherRepository(
          UserPreferencesRepository(context.applicationContext, NetworkModule.moshi)
        ).also { instance = it }
      }
    }
  }
}

fun deriveMeteorologicalAdvisories(
  cityName: String,
  wmoCodes: List<Int>,
  windGusts: Int,
  windUnit: WindSpeedUnit,
): List<WeatherAlert> {
  val advisories = mutableListOf<WeatherAlert>()
  val hasHailStorm = wmoCodes.any { it == 96 || it == 99 }
  val hasStorm = wmoCodes.any { it == 95 }
  val hasFreezing = wmoCodes.any { it == 56 || it == 57 || it == 66 || it == 67 }
  val hasHeavySnow = wmoCodes.any { it == 75 || it == 86 }
  val hasHeavyRain = wmoCodes.any { it == 65 || it == 82 }
  val highGustThreshold = if (windUnit == WindSpeedUnit.MPH) 45 else 72

  when {
    hasHailStorm ->
      advisories += WeatherAlert(
        event = "Severe Thunderstorm Warning",
        severity = "Severe",
        headline = "Severe thunderstorm with hail forecast for $cityName in the next 12 hours",
      )
    hasStorm ->
      advisories += WeatherAlert(
        event = "Thunderstorm Advisory",
        severity = "Moderate",
        headline = "Thunderstorm activity forecast for $cityName in the next 12 hours",
      )
  }

  if (hasFreezing) {
    advisories += WeatherAlert(
      event = "Freezing Rain Advisory",
      severity = "Severe",
      headline = "Freezing rain or icy conditions forecast for $cityName",
    )
  }

  if (hasHeavySnow) {
    advisories += WeatherAlert(
      event = "Heavy Snow Advisory",
      severity = "Moderate",
      headline = "Heavy snow expected in $cityName over the next 12 hours",
    )
  } else if (hasHeavyRain) {
    advisories += WeatherAlert(
      event = "Heavy Rain Advisory",
      severity = "Moderate",
      headline = "Heavy downpours forecast in $cityName over the next 12 hours",
    )
  }

  if (windGusts >= highGustThreshold) {
    advisories += WeatherAlert(
      event = "High Wind Advisory",
      severity = "Moderate",
      headline = "Strong wind gusts up to $windGusts ${windUnit.displayLabel} reported in $cityName",
    )
  }

  return advisories.take(3)
}

private data class NwsObsResult(
  val stationId: String,
  val distanceKm: Double,
  val props: NwsObservationPropertiesDto,
)

private data class NwsFetchBundle(
  val forecast: OpenMeteoForecastResponse?,
  val alerts: List<WeatherAlert>?,
  val airQuality: OpenMeteoAirQualityResponse?,
  val nwsObs: NwsObsResult?,
)
