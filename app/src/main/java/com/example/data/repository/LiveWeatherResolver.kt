package com.example.data.repository

import com.example.data.model.CitySearchResult
import com.example.data.model.NominatimResultDto
import com.example.data.model.NwsPresentWeatherDto
import com.example.data.model.PhotonFeatureDto
import com.example.data.model.WeatherCondition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val NWS_MAX_OBSERVATION_AGE_MS = 90L * 60L * 1000L
const val NWS_MAX_STATION_DISTANCE_KM = 30.0
const val NOMINATIM_MIN_INTERVAL_MS = 1_100L

data class ResolvedLiveCondition(
  val condition: WeatherCondition,
  val sourceLabel: String,
  val observationEpochMs: Long? = null,
)

fun isWmoSnowCode(code: Int): Boolean =
  code in setOf(71, 73, 75, 77, 85, 86)

fun haversineDistanceKm(
  lat1: Double,
  lon1: Double,
  lat2: Double,
  lon2: Double,
): Double {
  val earthRadiusKm = 6371.0
  val dLat = Math.toRadians(lat2 - lat1)
  val dLon = Math.toRadians(lon2 - lon1)
  val rLat1 = Math.toRadians(lat1)
  val rLat2 = Math.toRadians(lat2)
  val h = sin(dLat / 2.0).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2)
  return 2.0 * earthRadiusKm * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

fun parseIsoTimestampEpochMs(iso: String?): Long? {
  if (iso.isNullOrBlank()) return null
  val trimmed = iso.trim()
  // Normalize fractional seconds and trailing 'Z' or ±HH:MM offset for SimpleDateFormat compatibility (API 24+).
  val withoutFraction = trimmed.replace(Regex("\\.\\d+"), "")
  val normalizedUtc =
    when {
      withoutFraction.endsWith("Z", ignoreCase = true) ->
        withoutFraction.dropLast(1) + "+0000"
      Regex("[+-]\\d{2}:\\d{2}$").containsMatchIn(withoutFraction) -> {
        val lastColon = withoutFraction.lastIndexOf(':')
        withoutFraction.removeRange(lastColon, lastColon + 1)
      }
      else -> withoutFraction
    }
  val patterns = listOf("yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mmZ", "yyyy-MM-dd'T'HH:mm:ss")
  for (pattern in patterns) {
    val parsed =
      runCatching {
        val sdf = SimpleDateFormat(pattern, Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        sdf.isLenient = false
        sdf.parse(normalizedUtc)?.time
      }.getOrNull()
    if (parsed != null) return parsed
  }
  return null
}

fun isNwsObservationUsable(
  timestampEpochMs: Long?,
  distanceKm: Double?,
  nowMs: Long,
  maxAgeMs: Long = NWS_MAX_OBSERVATION_AGE_MS,
  maxDistanceKm: Double = NWS_MAX_STATION_DISTANCE_KM,
): Boolean {
  if (timestampEpochMs == null || distanceKm == null) return false
  val ageMs = nowMs - timestampEpochMs
  return ageMs in -5 * 60 * 1000L..maxAgeMs && distanceKm <= maxDistanceKm
}

/**
 * Parses NWS presentWeather codes/raw METAR strings (e.g. "-DZ", "RA", "TSRA") and textDescription
 * into a concrete [WeatherCondition], returning null when no actionable override is present.
 */
fun parseNwsConditionOverride(
  presentWeather: List<NwsPresentWeatherDto>?,
  textDescription: String?,
  isDay: Boolean,
): WeatherCondition? {
  val rawTokens =
    presentWeather.orEmpty().mapNotNull { entry ->
      listOfNotNull(entry.rawString, entry.weather).joinToString(" ").trim().takeIf { it.isNotEmpty() }
    }
  val combinedRaw = rawTokens.joinToString(" ").uppercase(Locale.US)
  val desc = textDescription.orEmpty().trim().lowercase(Locale.US)

  // Present-weather codes take highest priority (directly measured precipitation).
  if (combinedRaw.isNotEmpty()) {
    when {
      Regex("(?:^|\\s)([+-]?TS\\w*|THUNDERSTORM)(?=\\s|$)").containsMatchIn(combinedRaw) ->
        return WeatherCondition.STORMY
      Regex("(?:^|\\s)([+-]?(SH)?SN\\w*|SNOW|SLEET|PL|GR|GS)(?=\\s|$)").containsMatchIn(combinedRaw) ->
        return WeatherCondition.SNOWY
      Regex("(?:^|\\s)([+-]?(?:FZ)?DZ\\w*|DRIZZLE)(?=\\s|$)").containsMatchIn(combinedRaw) ->
        return WeatherCondition.DRIZZLE
      Regex("(?:^|\\s)([+-]?(SH|FZ)?RA\\w*|RAIN)(?=\\s|$)").containsMatchIn(combinedRaw) -> {
        val isLightRain = Regex("(?:^|\\s)-RA(?=\\s|$)").containsMatchIn(combinedRaw) || desc.contains("light rain")
        return if (isLightRain && desc.contains("drizzle")) WeatherCondition.DRIZZLE else WeatherCondition.RAINY
      }
      Regex("(?:^|\\s)(FG|BR|MIST|FOG)(?=\\s|$)").containsMatchIn(combinedRaw) ->
        return WeatherCondition.FOGGY
    }
  }

  if (desc.isNotEmpty()) {
    return when {
      desc.contains("thunder") || desc.contains("t-storm") || desc.contains("storm") ->
        WeatherCondition.STORMY
      desc.contains("snow") || desc.contains("sleet") || desc.contains("flurr") || desc.contains("ice pellet") ->
        WeatherCondition.SNOWY
      desc.contains("drizzle") || desc.contains("sprinkle") ->
        WeatherCondition.DRIZZLE
      desc.contains("rain") || desc.contains("shower") ->
        WeatherCondition.RAINY
      desc.contains("fog") || desc.contains("mist") ->
        WeatherCondition.FOGGY
      desc.contains("overcast") || desc.contains("mostly cloudy") || desc.contains("cloudy") ->
        WeatherCondition.CLOUDY
      desc.contains("partly cloudy") || desc.contains("partly sunny") || desc.contains("few clouds") ->
        WeatherCondition.PARTLY_CLOUDY
      desc.contains("clear") || desc.contains("fair") || desc.contains("sunny") ->
        if (isDay) WeatherCondition.SUNNY else WeatherCondition.CLEAR_NIGHT
      else -> null
    }
  }
  return null
}

fun resolveLiveCondition(
  openMeteoCode: Int,
  isDay: Boolean,
  currentPrecipitationMm: Double?,
  currentRainMm: Double?,
  currentSnowfallCm: Double?,
  nwsStationId: String?,
  nwsCondition: WeatherCondition?,
  nwsTimestampMs: Long?,
  nwsDistanceKm: Double?,
  nowMs: Long,
): ResolvedLiveCondition {
  // 1. Fresh, nearby NWS station ground truth wins in the US.
  if (
    nwsCondition != null &&
    !nwsStationId.isNullOrBlank() &&
    isNwsObservationUsable(nwsTimestampMs, nwsDistanceKm, nowMs)
  ) {
    return ResolvedLiveCondition(
      condition = nwsCondition,
      sourceLabel = "NWS $nwsStationId",
      observationEpochMs = nwsTimestampMs,
    )
  }

  // 2. Open-Meteo model code cross-checked with active current precipitation volumes.
  val modelCondition = WeatherCondition.fromWmoCode(openMeteoCode, isDay)
  val snowCm = currentSnowfallCm ?: 0.0
  val rainMm = currentRainMm ?: 0.0
  val precipMm = currentPrecipitationMm ?: 0.0

  val modelIsDryOrCloudy =
    modelCondition in setOf(
      WeatherCondition.SUNNY,
      WeatherCondition.CLEAR_NIGHT,
      WeatherCondition.PARTLY_CLOUDY,
      WeatherCondition.CLOUDY,
      WeatherCondition.FOGGY,
    )

  val upgradedCondition =
    when {
      modelIsDryOrCloudy && snowCm > 0.0 -> WeatherCondition.SNOWY
      modelIsDryOrCloudy && (rainMm >= 0.5 || precipMm >= 0.5) -> WeatherCondition.RAINY
      modelIsDryOrCloudy && (rainMm > 0.0 || precipMm >= 0.05) -> WeatherCondition.DRIZZLE
      else -> modelCondition
    }

  val source =
    if (upgradedCondition != modelCondition) "Open-Meteo precip"
    else "Open-Meteo model"

  return ResolvedLiveCondition(
    condition = upgradedCondition,
    sourceLabel = source,
    observationEpochMs = nowMs,
  )
}

fun formatNominatimResult(item: NominatimResultDto): CitySearchResult? {
  val lat = item.lat?.toDoubleOrNull() ?: return null
  val lon = item.lon?.toDoubleOrNull() ?: return null
  val addr = item.address

  val street =
    listOfNotNull(addr?.houseNumber?.takeIf { it.isNotBlank() }, addr?.road?.takeIf { it.isNotBlank() })
      .joinToString(" ")
      .trim()
      .takeIf { it.isNotEmpty() }

  val admin1 = addr?.state?.takeIf { it.isNotBlank() }
  val country = addr?.country?.takeIf { it.isNotBlank() }
  val postcode = addr?.postcode?.takeIf { it.isNotBlank() }
  val countyRaw = addr?.county?.trim()?.takeIf { it.isNotEmpty() }

  // Prefer actual community/sub-city names (e.g. unincorporated "Castaic") over county name ("Los Angeles").
  val displayNameCommunity =
    item.displayName
      ?.split(",")
      ?.map { it.trim() }
      ?.filter { it.isNotEmpty() }
      ?.firstOrNull { part ->
        val matchesStreetOrMeta =
          part.equals(addr?.houseNumber?.trim(), ignoreCase = true) ||
            part.equals(addr?.road?.trim(), ignoreCase = true) ||
            part.equals(street, ignoreCase = true) ||
            part.equals(item.name?.trim(), ignoreCase = true) ||
            part.equals(countyRaw, ignoreCase = true) ||
            part.equals(admin1, ignoreCase = true) ||
            part.equals(postcode, ignoreCase = true) ||
            part.equals(country, ignoreCase = true) ||
            part.endsWith(" County", ignoreCase = true)
        !matchesStreetOrMeta && part.any { it.isLetter() }
      }

  val city =
    listOfNotNull(
      addr?.city,
      addr?.town,
      addr?.village,
      addr?.hamlet,
      addr?.suburb,
      addr?.borough,
      addr?.cityDistrict,
      addr?.district,
      addr?.locality,
      addr?.quarter,
      addr?.neighbourhood,
      addr?.isolatedDwelling,
      addr?.township,
      addr?.municipality,
      addr?.residential,
      displayNameCommunity,
      countyRaw?.substringBefore(" County")?.trim(),
      item.name,
      item.displayName?.substringBefore(",")?.trim(),
    ).firstOrNull { it.isNotBlank() }?.trim() ?: return null

  val compactAddress =
    if (street != null) {
      val stateZip = listOfNotNull(admin1, postcode).joinToString(" ").takeIf { it.isNotBlank() }
      listOfNotNull(street, city.takeIf { !it.equals(street, ignoreCase = true) }, stateZip)
        .joinToString(", ")
    } else {
      null
    }

  return CitySearchResult(
    name = city,
    admin1 = admin1,
    country = country,
    latitude = lat,
    longitude = lon,
    addressLine = compactAddress,
    isAddressMatch = compactAddress != null,
  )
}

fun formatPhotonResult(feature: PhotonFeatureDto): CitySearchResult? {
  val coords = feature.geometry?.coordinates ?: return null
  if (coords.size < 2) return null
  // GeoJSON coordinate order is [longitude, latitude]
  val lon = coords[0]
  val lat = coords[1]
  val props = feature.properties ?: return null

  val placeType = props.type?.trim()?.lowercase(Locale.US)
  val isPlaceEntry =
    placeType in setOf("city", "town", "village", "district", "locality", "borough", "suburb", "hamlet", "county")
  val isStreetOrHouse = placeType in setOf("street", "house")

  val rawName = props.name?.trim()?.takeIf { it.isNotEmpty() }
  val houseNumber = props.houseNumber?.trim()?.takeIf { it.isNotEmpty() }
  val rawStreet = props.street?.trim()?.takeIf { it.isNotEmpty() }
  val countyClean = props.county?.trim()?.substringBefore(" County")?.trim()?.takeIf { it.isNotEmpty() }

  val streetLine =
    when {
      rawStreet != null -> listOfNotNull(houseNumber, rawStreet).joinToString(" ").trim()
      isStreetOrHouse && rawName != null -> listOfNotNull(houseNumber, rawName).joinToString(" ").trim()
      else -> null
    }?.takeIf { it.isNotEmpty() }

  // Prefer unincorporated community/district/locality (e.g. "Castaic") over county ("Los Angeles").
  val city =
    if (isPlaceEntry) {
      listOfNotNull(rawName, props.city, props.district, props.locality, countyClean)
    } else {
      listOfNotNull(props.city, props.district, props.locality, countyClean, rawName)
    }.firstOrNull { it.isNotBlank() }?.trim() ?: return null

  val admin1 = props.state?.trim()?.takeIf { it.isNotEmpty() }
  val country = props.country?.trim()?.takeIf { it.isNotEmpty() }
  val postcode = props.postcode?.trim()?.takeIf { it.isNotEmpty() }

  val compactAddress =
    when {
      streetLine != null -> {
        val stateZip = listOfNotNull(admin1, postcode).joinToString(" ").takeIf { it.isNotBlank() }
        listOfNotNull(streetLine, city.takeIf { !it.equals(streetLine, ignoreCase = true) }, stateZip)
          .joinToString(", ")
      }
      !isPlaceEntry && rawName != null && !rawName.equals(city, ignoreCase = true) -> {
        val stateZip = listOfNotNull(admin1, postcode).joinToString(" ").takeIf { it.isNotBlank() }
        listOfNotNull(rawName, city, stateZip).joinToString(", ")
      }
      else -> null
    }

  return CitySearchResult(
    name = city,
    admin1 = admin1,
    country = country,
    latitude = lat,
    longitude = lon,
    addressLine = compactAddress,
    isAddressMatch = compactAddress != null,
  )
}

/**
 * Formats a search suggestion into `(primaryLine, secondaryLine)`.
 * Street/address matches show the street name on top and the city/state/ZIP context beneath;
 * plain city matches stay single-line (`displayName`, `null`).
 */
fun formatSearchSuggestionLines(city: CitySearchResult): Pair<String, String?> {
  val address = city.addressLine?.trim()?.takeIf { it.isNotEmpty() } ?: return city.displayName to null
  val commaIndex = address.indexOf(',')
  return if (commaIndex > 0) {
    val streetPrimary = address.substring(0, commaIndex).trim()
    val locationContext = address.substring(commaIndex + 1).trim().takeIf { it.isNotEmpty() }
    streetPrimary to (locationContext ?: city.displayName)
  } else {
    address to city.displayName
  }
}

fun formatLiveObservationSummary(
  sourceLabel: String?,
  obsEpochMs: Long?,
  nowMs: Long = System.currentTimeMillis(),
): String? {
  if (sourceLabel.isNullOrBlank()) return null
  if (obsEpochMs == null) return "Source: $sourceLabel"
  val ageMin = ((nowMs - obsEpochMs) / 60_000L).coerceAtLeast(0L)
  val ageText = if (ageMin < 1L) "just now" else "${ageMin}m ago"
  return "Live: $sourceLabel · $ageText"
}
