package com.example.data.remote

import android.content.Context
import com.example.data.model.GeoJsResponseDto
import com.example.data.model.GeocodingResponseDto
import com.example.data.model.GitHubReleaseDto
import com.example.data.model.NominatimResultDto
import com.example.data.model.NwsAlertsResponseDto
import com.example.data.model.NwsObservationResponseDto
import com.example.data.model.NwsPointsResponseDto
import com.example.data.model.NwsStationsResponseDto
import com.example.data.model.OpenMeteoAirQualityResponse
import com.example.data.model.OpenMeteoForecastResponse
import com.example.data.model.PhotonResponseDto
import com.squareup.moshi.Moshi
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface OpenMeteoForecastApi {
  @GET("v1/forecast")
  suspend fun getForecast(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("current")
    current: String =
      "temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m,wind_gusts_10m,precipitation,rain,snowfall",
    @Query("hourly")
    hourly: String? =
      "temperature_2m,weather_code,precipitation_probability,precipitation,is_day,wind_speed_10m,wind_direction_10m,wind_gusts_10m",
    @Query("daily")
    daily: String? =
      "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset",
    @Query("temperature_unit") temperatureUnit: String,
    @Query("wind_speed_unit") windSpeedUnit: String,
    @Query("timezone") timezone: String = "auto",
    @Query("forecast_days") forecastDays: Int = 8,
  ): OpenMeteoForecastResponse
}

interface OpenMeteoAirQualityApi {
  @GET("v1/air-quality")
  suspend fun getAirQuality(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("hourly") hourly: String = "us_aqi,pm2_5",
    @Query("timezone") timezone: String = "auto",
    @Query("forecast_days") forecastDays: Int = 2,
  ): OpenMeteoAirQualityResponse
}

interface OpenMeteoGeocodingApi {
  @GET("v1/search")
  suspend fun searchCity(
    @Query("name") query: String,
    @Query("count") count: Int = 8,
    @Query("language") language: String = "en",
    @Query("format") format: String = "json",
  ): GeocodingResponseDto
}

interface IpGeoApi {
  @GET("v1/ip/geo.json")
  suspend fun detectLocation(): GeoJsResponseDto
}

interface NwsAlertApi {
  @Headers(
    "Accept: application/geo+json",
    "User-Agent: PlasmaGuardWeather/1.0 (Weather Screensaver)",
  )
  @GET("alerts/active")
  suspend fun getActiveAlerts(@Query("point") point: String): NwsAlertsResponseDto
}

interface NwsObservationApi {
  @Headers(
    "Accept: application/geo+json",
    "User-Agent: PlasmaGuardWeather/1.0 (Weather Screensaver)",
  )
  @GET("points/{point}")
  suspend fun getPoints(@Path("point", encoded = true) point: String): NwsPointsResponseDto

  @Headers(
    "Accept: application/geo+json",
    "User-Agent: PlasmaGuardWeather/1.0 (Weather Screensaver)",
  )
  @GET
  suspend fun getStations(@Url url: String): NwsStationsResponseDto

  @Headers(
    "Accept: application/geo+json",
    "User-Agent: PlasmaGuardWeather/1.0 (Weather Screensaver)",
  )
  @GET("stations/{stationId}/observations/latest")
  suspend fun getLatestObservation(@Path("stationId") stationId: String): NwsObservationResponseDto
}

interface NominatimApi {
  @Headers(
    "Accept: application/json",
    "Accept-Language: en",
    "User-Agent: PlasmaGuardWeather/1.0 (Android TV Weather Screensaver; contact: plasmaguard-weather)",
  )
  @GET("search")
  suspend fun searchAddress(
    @Query("q") query: String,
    @Query("format") format: String = "jsonv2",
    @Query("addressdetails") addressDetails: Int = 1,
    @Query("limit") limit: Int = 6,
  ): List<NominatimResultDto>
}

interface PhotonApi {
  @Headers(
    "Accept: application/json",
    "User-Agent: PlasmaGuardWeather/1.0 (Android TV Weather Screensaver)",
  )
  @GET("api/")
  suspend fun searchAutocomplete(
    @Query("q") query: String,
    @Query("lat") latitude: Double? = null,
    @Query("lon") longitude: Double? = null,
    @Query("location_bias_scale") locationBiasScale: Double? = null,
    @Query("lang") lang: String = "en",
    @Query("limit") limit: Int = 6,
  ): PhotonResponseDto
}

interface GitHubReleasesApi {
  @Headers(
    "Accept: application/vnd.github+json",
    "User-Agent: PlasmaGuardWeather-AndroidTV",
  )
  @GET("repos/{owner}/{repo}/releases/latest")
  suspend fun getLatestRelease(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): GitHubReleaseDto
}

object NetworkModule {
  private const val HTTP_CACHE_SIZE_BYTES = 5L * 1024L * 1024L

  @Volatile private var httpCacheDir: File? = null

  fun init(context: Context) {
    if (httpCacheDir == null) {
      httpCacheDir = File(context.applicationContext.cacheDir, "weather_http_cache")
    }
  }

  val moshi: Moshi by lazy { Moshi.Builder().build() }

  private val okHttpClient: OkHttpClient by lazy {
    val builder =
      OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
    httpCacheDir?.let { dir ->
      runCatching { builder.cache(Cache(dir, HTTP_CACHE_SIZE_BYTES)) }
    }
    builder.build()
  }

  val downloadHttpClient: OkHttpClient by lazy {
    okHttpClient.newBuilder()
      .cache(null)
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  val forecastApi: OpenMeteoForecastApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoForecastApi::class.java)
  }

  val airQualityApi: OpenMeteoAirQualityApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://air-quality-api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoAirQualityApi::class.java)
  }

  val geocodingApi: OpenMeteoGeocodingApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://geocoding-api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoGeocodingApi::class.java)
  }

  val ipGeoApi: IpGeoApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://get.geojs.io/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(IpGeoApi::class.java)
  }

  val nwsAlertApi: NwsAlertApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.weather.gov/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(NwsAlertApi::class.java)
  }

  val nwsObservationApi: NwsObservationApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.weather.gov/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(NwsObservationApi::class.java)
  }

  val nominatimApi: NominatimApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://nominatim.openstreetmap.org/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(NominatimApi::class.java)
  }

  val photonApi: PhotonApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://photon.komoot.io/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(PhotonApi::class.java)
  }

  val gitHubReleasesApi: GitHubReleasesApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.github.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(GitHubReleasesApi::class.java)
  }
}
