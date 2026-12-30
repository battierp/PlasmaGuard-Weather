package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
  @Json(name = "current") val current: CurrentWeatherDto?,
  @Json(name = "hourly") val hourly: HourlyWeatherDto?,
  @Json(name = "daily") val daily: DailyWeatherDto?,
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
  @Json(name = "time") val time: String?,
  @Json(name = "temperature_2m") val temperature2m: Double?,
  @Json(name = "apparent_temperature") val apparentTemperature: Double?,
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int?,
  @Json(name = "is_day") val isDay: Int?,
  @Json(name = "weather_code") val weatherCode: Int?,
  @Json(name = "wind_speed_10m") val windSpeed10m: Double?,
  @Json(name = "wind_gusts_10m") val windGusts10m: Double? = null,
  @Json(name = "precipitation") val precipitation: Double? = null,
  @Json(name = "rain") val rain: Double? = null,
  @Json(name = "snowfall") val snowfall: Double? = null,
)

@JsonClass(generateAdapter = true)
data class HourlyWeatherDto(
  @Json(name = "time") val time: List<String>?,
  @Json(name = "temperature_2m") val temperature2m: List<Double>?,
  @Json(name = "weather_code") val weatherCode: List<Int>?,
  @Json(name = "precipitation_probability") val precipitationProbability: List<Int?>?,
  @Json(name = "precipitation") val precipitation: List<Double?>? = null,
  @Json(name = "is_day") val isDay: List<Int>?,
  @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?>? = null,
  @Json(name = "wind_direction_10m") val windDirection10m: List<Int?>? = null,
  @Json(name = "wind_gusts_10m") val windGusts10m: List<Double?>? = null,
  @Json(name = "apparent_temperature") val apparentTemperature: List<Double?>? = null,
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: List<Int?>? = null,
  @Json(name = "dew_point_2m") val dewPoint2m: List<Double?>? = null,
  @Json(name = "uv_index") val uvIndex: List<Double?>? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoAirQualityResponse(
  @Json(name = "hourly") val hourly: AirQualityHourlyDto?,
)

@JsonClass(generateAdapter = true)
data class AirQualityHourlyDto(
  @Json(name = "time") val time: List<String>?,
  @Json(name = "us_aqi") val usAqi: List<Int?>? = null,
  @Json(name = "pm2_5") val pm25: List<Double?>? = null,
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
  @Json(name = "time") val time: List<String>?,
  @Json(name = "weather_code") val weatherCode: List<Int>?,
  @Json(name = "temperature_2m_max") val temperature2mMax: List<Double>?,
  @Json(name = "temperature_2m_min") val temperature2mMin: List<Double>?,
  @Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int?>?,
  @Json(name = "sunrise") val sunrise: List<String?>? = null,
  @Json(name = "sunset") val sunset: List<String?>? = null,
)

@JsonClass(generateAdapter = true)
data class GeocodingResponseDto(
  @Json(name = "results") val results: List<GeocodingResultDto>?,
)

@JsonClass(generateAdapter = true)
data class GeocodingResultDto(
  @Json(name = "name") val name: String?,
  @Json(name = "admin1") val admin1: String?,
  @Json(name = "country") val country: String?,
  @Json(name = "latitude") val latitude: Double?,
  @Json(name = "longitude") val longitude: Double?,
)

@JsonClass(generateAdapter = true)
data class GeoJsResponseDto(
  @Json(name = "city") val city: String?,
  @Json(name = "region") val region: String?,
  @Json(name = "country") val country: String?,
  @Json(name = "latitude") val latitude: String?,
  @Json(name = "longitude") val longitude: String?,
)

@JsonClass(generateAdapter = true)
data class NwsAlertsResponseDto(
  @Json(name = "features") val features: List<NwsAlertFeatureDto>?,
)

@JsonClass(generateAdapter = true)
data class NwsAlertFeatureDto(
  @Json(name = "properties") val properties: NwsAlertPropertiesDto?,
)

@JsonClass(generateAdapter = true)
data class NwsAlertPropertiesDto(
  @Json(name = "event") val event: String?,
  @Json(name = "severity") val severity: String?,
  @Json(name = "headline") val headline: String?,
  @Json(name = "status") val status: String?,
)

@JsonClass(generateAdapter = true)
data class NwsPointsResponseDto(
  @Json(name = "properties") val properties: NwsPointsPropertiesDto? = null,
)

@JsonClass(generateAdapter = true)
data class NwsPointsPropertiesDto(
  @Json(name = "observationStations") val observationStations: String? = null,
)

@JsonClass(generateAdapter = true)
data class NwsStationsResponseDto(
  @Json(name = "features") val features: List<NwsStationFeatureDto>? = null,
)

@JsonClass(generateAdapter = true)
data class NwsStationFeatureDto(
  @Json(name = "geometry") val geometry: NwsGeometryDto? = null,
  @Json(name = "properties") val properties: NwsStationPropertiesDto? = null,
)

@JsonClass(generateAdapter = true)
data class NwsGeometryDto(
  @Json(name = "coordinates") val coordinates: List<Double>? = null,
)

@JsonClass(generateAdapter = true)
data class NwsStationPropertiesDto(
  @Json(name = "stationIdentifier") val stationIdentifier: String? = null,
  @Json(name = "name") val name: String? = null,
)

@JsonClass(generateAdapter = true)
data class NwsObservationResponseDto(
  @Json(name = "properties") val properties: NwsObservationPropertiesDto? = null,
)

@JsonClass(generateAdapter = true)
data class NwsObservationPropertiesDto(
  @Json(name = "timestamp") val timestamp: String? = null,
  @Json(name = "textDescription") val textDescription: String? = null,
  @Json(name = "presentWeather") val presentWeather: List<NwsPresentWeatherDto>? = null,
)

@JsonClass(generateAdapter = true)
data class NwsPresentWeatherDto(
  @Json(name = "intensity") val intensity: String? = null,
  @Json(name = "modifier") val modifier: String? = null,
  @Json(name = "weather") val weather: String? = null,
  @Json(name = "rawString") val rawString: String? = null,
)

@JsonClass(generateAdapter = true)
data class NominatimResultDto(
  @Json(name = "lat") val lat: String? = null,
  @Json(name = "lon") val lon: String? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "display_name") val displayName: String? = null,
  @Json(name = "address") val address: NominatimAddressDto? = null,
)

@JsonClass(generateAdapter = true)
data class NominatimAddressDto(
  @Json(name = "house_number") val houseNumber: String? = null,
  @Json(name = "road") val road: String? = null,
  @Json(name = "residential") val residential: String? = null,
  @Json(name = "neighbourhood") val neighbourhood: String? = null,
  @Json(name = "quarter") val quarter: String? = null,
  @Json(name = "suburb") val suburb: String? = null,
  @Json(name = "borough") val borough: String? = null,
  @Json(name = "city_district") val cityDistrict: String? = null,
  @Json(name = "district") val district: String? = null,
  @Json(name = "locality") val locality: String? = null,
  @Json(name = "isolated_dwelling") val isolatedDwelling: String? = null,
  @Json(name = "township") val township: String? = null,
  @Json(name = "city") val city: String? = null,
  @Json(name = "town") val town: String? = null,
  @Json(name = "village") val village: String? = null,
  @Json(name = "hamlet") val hamlet: String? = null,
  @Json(name = "municipality") val municipality: String? = null,
  @Json(name = "county") val county: String? = null,
  @Json(name = "state") val state: String? = null,
  @Json(name = "postcode") val postcode: String? = null,
  @Json(name = "country") val country: String? = null,
  @Json(name = "country_code") val countryCode: String? = null,
)

@JsonClass(generateAdapter = true)
data class PhotonResponseDto(
  @Json(name = "features") val features: List<PhotonFeatureDto>? = null,
)

@JsonClass(generateAdapter = true)
data class PhotonFeatureDto(
  @Json(name = "geometry") val geometry: PhotonGeometryDto? = null,
  @Json(name = "properties") val properties: PhotonPropertiesDto? = null,
)

@JsonClass(generateAdapter = true)
data class PhotonGeometryDto(
  @Json(name = "coordinates") val coordinates: List<Double>? = null,
)

@JsonClass(generateAdapter = true)
data class PhotonPropertiesDto(
  @Json(name = "name") val name: String? = null,
  @Json(name = "housenumber") val houseNumber: String? = null,
  @Json(name = "street") val street: String? = null,
  @Json(name = "district") val district: String? = null,
  @Json(name = "locality") val locality: String? = null,
  @Json(name = "city") val city: String? = null,
  @Json(name = "county") val county: String? = null,
  @Json(name = "state") val state: String? = null,
  @Json(name = "postcode") val postcode: String? = null,
  @Json(name = "country") val country: String? = null,
  @Json(name = "countrycode") val countryCode: String? = null,
  @Json(name = "type") val type: String? = null,
)
