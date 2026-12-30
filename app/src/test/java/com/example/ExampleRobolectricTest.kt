package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MAX_SAVED_LOCATIONS
import com.example.data.local.UserSettings
import com.example.data.local.upsertSavedLocationList
import com.example.data.model.DriftIntensity
import com.example.data.model.DriftMotionMode
import com.example.data.model.SavedLocation
import com.example.data.model.TextColorOption
import com.example.data.model.WeatherCondition
import com.example.data.model.WindSpeedUnit
import com.example.data.model.aqiCategoryLabel
import com.example.data.model.degreesToCompass
import com.example.data.model.precipCategoryLabel
import com.example.data.repository.deriveMeteorologicalAdvisories
import com.example.ui.components.HourlyCubeFace
import com.example.ui.components.computeClockwiseEdgeIndex
import com.example.ui.components.computeClockwisePerimeterOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyForecast
import com.example.data.model.HourlyMetricSlot
import com.example.data.model.HourlySlot
import com.example.data.model.TemperatureUnit
import com.example.data.model.WeatherAlert
import com.example.data.model.WeatherSnapshot
import com.example.ui.ClockDisplay
import com.example.ui.components.PlasmaColors
import com.example.ui.components.PlasmaShieldState
import com.example.ui.screens.ScreensaverWeatherCanvas
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PlasmaSkyTheme
import com.example.ui.theme.SeafoamTeal
import com.example.ui.theme.SoftFrostText
import org.junit.Rule

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("PlasmaGuard Weather", appName)
  }

  @Test
  fun `wmo codes map to expected weather conditions`() {
    assertEquals(WeatherCondition.SUNNY, WeatherCondition.fromWmoCode(0, isDay = true))
    assertEquals(WeatherCondition.CLEAR_NIGHT, WeatherCondition.fromWmoCode(0, isDay = false))
    assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromWmoCode(2, isDay = true))
    assertEquals(WeatherCondition.CLOUDY, WeatherCondition.fromWmoCode(3, isDay = true))
    assertEquals(WeatherCondition.RAINY, WeatherCondition.fromWmoCode(63, isDay = true))
    assertEquals(WeatherCondition.SNOWY, WeatherCondition.fromWmoCode(73, isDay = false))
    assertEquals(WeatherCondition.STORMY, WeatherCondition.fromWmoCode(95, isDay = true))
  }

  @Test
  fun `text color options cover white default, rainbow modes, and six bright colors`() {
    assertEquals(
      listOf(
        "White",
        "Rainbow Timer",
        "Rainbow Bounce",
        "Electric Cyan",
        "Mint",
        "Solar Gold",
        "Coral",
        "Violet",
        "Cobalt",
      ),
      TextColorOption.entries.map { it.label },
    )
    assertEquals(TextColorOption.WHITE, UserSettings().textColorOption)
    assertEquals(DriftMotionMode.CLOCKWISE, UserSettings().driftMotionMode)
    assertEquals(
      listOf("Clockwise", "DVD Bounce", "Brush Stroke"),
      DriftMotionMode.entries.map { it.label },
    )
  }

  @Test
  fun `drift intensity exposes slowest through fastest at 2 to 16 dp per sec with slowest default`() {
    assertEquals(
      listOf("Slowest", "Slow", "Medium", "Fast", "Fastest"),
      DriftIntensity.entries.map { it.label },
    )
    assertEquals(
      listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f),
      DriftIntensity.entries.map { it.speedMultiplier },
    )
    assertEquals(DriftIntensity.SLOWEST, UserSettings().driftIntensity)
  }

  @Test
  fun `user settings defaults include fahrenheit, wind mph, 12h clock, forecast panels, alerts, and auto rotate off`() {
    val defaults = UserSettings()
    assertEquals(com.example.data.model.TemperatureUnit.FAHRENHEIT, defaults.temperatureUnit)
    assertEquals(WindSpeedUnit.MPH, defaults.windSpeedUnit)
    assertFalse(defaults.use24HourClock)
    assertEquals(listOf("mph", "kph"), WindSpeedUnit.entries.map { it.label })
    assertTrue(defaults.show7DayForecast)
    assertTrue(defaults.showBottomBar)
    assertTrue(defaults.showBottomBarTemp24h)
    assertTrue(defaults.showBottomBarRainfall)
    assertTrue(defaults.showBottomBarRainChance)
    assertTrue(defaults.showBottomBarWind)
    assertFalse(defaults.showBottomBarFeelsLike)
    assertFalse(defaults.showBottomBarHumidityDew)
    assertFalse(defaults.showBottomBarUvIndex)
    assertFalse(defaults.showBottomBarAirQuality)
    assertTrue(defaults.showSevereWeatherAlerts)
    assertFalse(defaults.autoRotateLocations)
  }

  @Test
  fun `saved locations cap at 5 and preserve active entry when replacing`() {
    val c1 = SavedLocation("Seattle", "WA", "US", 47.6062, -122.3321)
    val c2 = SavedLocation("Portland", "OR", "US", 45.5152, -122.6784)
    val c3 = SavedLocation("Denver", "CO", "US", 39.7392, -104.9903)
    val c4 = SavedLocation("Chicago", "IL", "US", 41.8781, -87.6298)
    val c5 = SavedLocation("Austin", "TX", "US", 30.2672, -97.7431)
    val c6 = SavedLocation("Boston", "MA", "US", 42.3601, -71.0589)

    val five = listOf(c1, c2, c3, c4, c5)
    val updated =
      upsertSavedLocationList(
        current = five,
        incoming = c6,
        activeLat = c1.latitude,
        activeLon = c1.longitude,
      )

    assertEquals(MAX_SAVED_LOCATIONS, updated.size)
    assertTrue(updated.any { it.name == "Seattle" })
    assertTrue(updated.any { it.name == "Boston" })
    assertFalse(updated.any { it.name == "Portland" })
  }

  @Test
  fun `meteorological advisories trigger only for genuine severe codes or high wind gusts`() {
    val calm =
      deriveMeteorologicalAdvisories(
        cityName = "Seattle",
        wmoCodes = listOf(0, 1, 2, 3),
        windGusts = 14,
        windUnit = WindSpeedUnit.MPH,
      )
    assertTrue(calm.isEmpty())

    val severe =
      deriveMeteorologicalAdvisories(
        cityName = "Denver",
        wmoCodes = listOf(96, 65),
        windGusts = 55,
        windUnit = WindSpeedUnit.MPH,
      )
    assertEquals(3, severe.size)
    assertEquals("Severe Thunderstorm Warning", severe[0].event)
    assertEquals("Heavy Rain Advisory", severe[1].event)
    assertEquals("High Wind Advisory", severe[2].event)
  }

  @Test
  fun `clockwise perimeter drift hugs edges from top-right to bottom-right to bottom-left to top-left`() {
    val maxX = 20.0
    val maxY = 10.0
    // Perimeter = 2*(40 + 20) = 120:
    // 0.0..20.0 (0..1/6): right edge (+20, -10) -> (+20, +10)
    // 20..60 (1/6..3/6): bottom edge (+20, +10) -> (-20, +10)
    // 60..80 (3/6..4/6): left edge (-20, +10) -> (-20, -10)
    // 80..120 (4/6..1.0): top edge (-20, -10) -> (+20, -10)
    val topRight = computeClockwisePerimeterOffset(0.0, maxX, maxY)
    val bottomRight = computeClockwisePerimeterOffset(20.0 / 120.0, maxX, maxY)
    val bottomLeft = computeClockwisePerimeterOffset(60.0 / 120.0, maxX, maxY)
    val topLeft = computeClockwisePerimeterOffset(80.0 / 120.0, maxX, maxY)
    val wrappedTopRight = computeClockwisePerimeterOffset(1.0, maxX, maxY)

    assertEquals(20.0, topRight.first, 0.0001)
    assertEquals(-10.0, topRight.second, 0.0001)

    assertEquals(20.0, bottomRight.first, 0.0001)
    assertEquals(10.0, bottomRight.second, 0.0001)

    assertEquals(-20.0, bottomLeft.first, 0.0001)
    assertEquals(10.0, bottomLeft.second, 0.0001)

    assertEquals(-20.0, topLeft.first, 0.0001)
    assertEquals(-10.0, topLeft.second, 0.0001)

    assertEquals(20.0, wrappedTopRight.first, 0.0001)
    assertEquals(-10.0, wrappedTopRight.second, 0.0001)

    assertEquals(0, computeClockwiseEdgeIndex(0.0, maxX, maxY))
    assertEquals(1, computeClockwiseEdgeIndex(25.0 / 120.0, maxX, maxY))
    assertEquals(2, computeClockwiseEdgeIndex(65.0 / 120.0, maxX, maxY))
    assertEquals(3, computeClockwiseEdgeIndex(85.0 / 120.0, maxX, maxY))
  }

  @Test
  fun `rotating cube cycles eight forecast modes and maps wind compass, precip, and aqi labels`() {
    assertEquals(
      listOf(
        "24-HOUR FORECAST",
        "12-HOUR RAINFALL",
        "12-HOUR RAIN CHANCE",
        "12-HOUR WIND SPEED",
        "12-HOUR FEELS LIKE",
        "12-HOUR HUMIDITY & DEW",
        "12-HOUR UV INDEX",
        "12-HOUR AIR QUALITY",
      ),
      HourlyCubeFace.entries.map { it.title },
    )

    assertEquals("N", degreesToCompass(0))
    assertEquals("NE", degreesToCompass(45))
    assertEquals("SW", degreesToCompass(225))
    assertEquals("N", degreesToCompass(360))

    assertEquals("Dry", precipCategoryLabel(5))
    assertEquals("Chance", precipCategoryLabel(30))
    assertEquals("High", precipCategoryLabel(85))

    assertEquals("Good", aqiCategoryLabel(28))
    assertEquals("Mod", aqiCategoryLabel(75))
    assertEquals("Poor", aqiCategoryLabel(165))
    assertEquals("N/A", aqiCategoryLabel(null))
  }

  @Test
  fun `weather alert banner stays pinned at top in full dashboard mode while plasma drift moves panels`() {
    val offsetX = mutableFloatStateOf(0f)
    val offsetY = mutableFloatStateOf(0f)
    val pulse = mutableFloatStateOf(1f)
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = MutedSlateText,
            primaryAccent = AuroraCyan,
            secondaryAccent = SeafoamTeal,
          ),
        offsetXDpFloatState = offsetX,
        offsetYDpFloatState = offsetY,
        pulseState = pulse,
      )
    val snapshot =
      WeatherSnapshot(
        locationName = "Denver",
        latitude = 39.7392,
        longitude = -104.9903,
        currentTemp = 48,
        feelsLikeTemp = 44,
        todayHighTemp = 54,
        todayLowTemp = 32,
        humidityPercent = 40,
        windSpeed = 12,
        windGusts = 48,
        windUnitLabel = "mph",
        tempUnit = TemperatureUnit.FAHRENHEIT,
        currentCondition = WeatherCondition.PARTLY_CLOUDY,
        hourlySlots =
          (0 until 12).map { i ->
            HourlySlot(
              hour24 = (i * 2) % 24,
              minute = 0,
              temperature = 45 + i,
              condition = WeatherCondition.PARTLY_CLOUDY,
              precipProbability = 10,
              isDay = true,
              isNow = i == 0,
            )
          },
        next12Hours =
          (0 until 12).map { i ->
            HourlyMetricSlot(
              hour24 = i,
              minute = 0,
              precipProbability = 10,
              windSpeed = 12,
              windGusts = 22,
              windDirectionDeg = 180,
              usAqi = 35,
            )
          },
        dailyForecasts =
          listOf("Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Mon").map { day ->
            DailyForecast(day, WeatherCondition.SUNNY, 58, 34, 10)
          },
        alerts =
          listOf(
            WeatherAlert(
              event = "High Wind Advisory",
              severity = "Moderate",
              headline = "Strong wind gusts up to 48 mph expected",
            )
          ),
        sunriseHour24 = 6,
        sunriseMinute = 42,
        sunsetHour24 = 16,
        sunsetMinute = 50,
        fetchedAtEpochMs = 1_000_000L,
      )

    composeTestRule.mainClock.autoAdvance = false
    var bannerTopBefore = -1f
    var bannerTopAfter = -1f
    var tempXBefore = -1f
    var tempXAfter = -1f

    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          ScreensaverWeatherCanvas(
            snapshot = snapshot,
            settings =
              UserSettings(
                show7DayForecast = true,
                showBottomBarTemp24h = true,
                showSevereWeatherAlerts = true,
                driftMotionMode = DriftMotionMode.DVD_BOUNCE,
              ),
            clockDisplay = ClockDisplay("5:12 PM", "Thu, Nov 26"),
            plasma = plasma,
            forceTvWide = true,
            onUpdateDriftBounds = { _, _ -> },
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    val bannerNode =
      composeTestRule.onNode(
        androidx.compose.ui.test.hasTestTag("severe_weather_alert_banner")
      )
    val tempNode =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("current_temp_text"))
    bannerTopBefore = bannerNode.fetchSemanticsNode().boundsInRoot.top
    tempXBefore = tempNode.fetchSemanticsNode().boundsInRoot.left

    offsetX.floatValue = 22f
    offsetY.floatValue = 12f
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    bannerTopAfter = bannerNode.fetchSemanticsNode().boundsInRoot.top
    tempXAfter = tempNode.fetchSemanticsNode().boundsInRoot.left

    assertEquals(bannerTopBefore, bannerTopAfter, 0.5f)
    assertTrue("Expected weather panel to drift horizontally", kotlin.math.abs(tempXAfter - tempXBefore) > 5f)

    // Even when drifted upward to maximum negative Y, panels must stay strictly below the pinned alert banner
    val bannerBottom = bannerNode.fetchSemanticsNode().boundsInRoot.bottom
    offsetY.floatValue = -40f
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    val multiDayTop =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("multiday_forecast_section"))
        .fetchSemanticsNode()
        .boundsInRoot
        .top
    assertTrue(
      "Expected drifting panels (top=$multiDayTop) to remain below banner (bottom=$bannerBottom)",
      multiDayTop >= bannerBottom - 1f,
    )
  }

  @Test
  fun `weather alert banner stays pinned at top in 7-day-only and bottom-bar-only modes while badge scrolls`() {
    val offsetX = mutableFloatStateOf(0f)
    val offsetY = mutableFloatStateOf(0f)
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = SoftFrostText.copy(alpha = 0.8f),
            primaryAccent = AuroraCyan,
            secondaryAccent = AuroraCyan.copy(alpha = 0.8f),
          ),
        offsetXDpFloatState = offsetX,
        offsetYDpFloatState = offsetY,
        pulseState = mutableFloatStateOf(0.5f),
      )

    val snapshot =
      WeatherSnapshot(
        locationName = "Seattle, WA",
        latitude = 47.6062,
        longitude = -122.3321,
        currentTemp = 54,
        feelsLikeTemp = 51,
        todayHighTemp = 58,
        todayLowTemp = 44,
        currentCondition = WeatherCondition.RAINY,
        tempUnit = TemperatureUnit.FAHRENHEIT,
        windSpeed = 12,
        windGusts = 28,
        windUnitLabel = "mph",
        humidityPercent = 78,
        hourlySlots =
          (0 until 12).map { idx ->
            HourlySlot(idx, 0, 50 + idx, WeatherCondition.RAINY, 60, isDay = true, isNow = idx == 0)
          },
        next12Hours =
          (0 until 12).map { idx ->
            HourlyMetricSlot(idx, 0, 60, 12, 28, 180, 28)
          },
        dailyForecasts =
          listOf("Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Mon").map { day ->
            DailyForecast(day, WeatherCondition.RAINY, 58, 44, 60)
          },
        alerts =
          listOf(
            WeatherAlert(
              event = "Wind Advisory",
              severity = "Moderate",
              headline = "Gusts up to 45 mph expected",
            )
          ),
        sunriseHour24 = 7,
        sunriseMinute = 10,
        sunsetHour24 = 16,
        sunsetMinute = 35,
        fetchedAtEpochMs = 1_000_000L,
      )

    val settingsState =
      androidx.compose.runtime.mutableStateOf(
        UserSettings(
          show7DayForecast = true,
          showBottomBarTemp24h = false,
          showBottomBarRainfall = false,
          showBottomBarRainChance = false,
          showBottomBarWind = false,
          showBottomBarAirQuality = false,
          showSevereWeatherAlerts = true,
        )
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          ScreensaverWeatherCanvas(
            snapshot = snapshot,
            settings = settingsState.value,
            clockDisplay = ClockDisplay("5:12 PM", "Thu, Nov 26"),
            plasma = plasma,
            forceTvWide = true,
            onUpdateDriftBounds = { _, _ -> },
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    val bannerNode =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("severe_weather_alert_banner"))
    val bannerTop7DayOnly = bannerNode.fetchSemanticsNode().boundsInRoot.top

    // Switch to Bottom-bar-only mode and drift panels
    settingsState.value =
      settingsState.value.copy(
        show7DayForecast = false,
        showBottomBarTemp24h = true,
      )
    offsetX.floatValue = 18f
    offsetY.floatValue = 14f
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()

    val bannerTopBottomBarOnly = bannerNode.fetchSemanticsNode().boundsInRoot.top
    assertEquals(bannerTop7DayOnly, bannerTopBottomBarOnly, 0.5f)
  }

  @Test
  fun `display text color dropdown and open menu share compact single-line width`() {
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = emptyList(),
            accentColor = com.example.ui.theme.AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    val dropdownNode =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("text_color_dropdown"))
    dropdownNode.performScrollTo()
    val triggerBounds = dropdownNode.fetchSemanticsNode().boundsInRoot
    val triggerWidthPx = triggerBounds.width
    val density = composeTestRule.density.density
    val triggerWidthDp = triggerWidthPx / density

    // Must fit the longest option without stretching edge-to-edge across the 760dp sheet
    assertTrue("Expected compact dropdown width < 550dp, got $triggerWidthDp", triggerWidthDp < 550f)
    assertTrue("Expected non-zero dropdown width, got $triggerWidthDp", triggerWidthDp > 100f)

    dropdownNode.performClick()
    composeTestRule.waitForIdle()

    val menuNode =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("text_color_dropdown_menu"))
    val menuWidthDp = menuNode.fetchSemanticsNode().boundsInRoot.width / density
    assertEquals(triggerWidthDp, menuWidthDp, 1f)

    val rainbowTimerOption =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("text_color_option_rainbow"))
    val rainbowBounceOption =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("text_color_option_rainbow_bounce"))
    listOf(rainbowTimerOption, rainbowBounceOption).forEach { node ->
      val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
      node.fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
        .action
        ?.invoke(layouts)
      assertEquals(1, layouts.size)
      assertEquals(1, layouts.first().lineCount)
      assertFalse(layouts.first().hasVisualOverflow)
    }

    // Touch check ensures option row renders cleanly
    assertTrue(rainbowBounceOption.fetchSemanticsNode().boundsInRoot.height > 0f)
  }

  @Test
  fun `manual up down bottom bar stepping rewinds skips and doubles hold duration only once`() {
    val stepFlow = kotlinx.coroutines.flow.MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val offsetX = mutableFloatStateOf(0f)
    val offsetY = mutableFloatStateOf(0f)
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = SoftFrostText.copy(alpha = 0.8f),
            primaryAccent = AuroraCyan,
            secondaryAccent = AuroraCyan.copy(alpha = 0.8f),
          ),
        offsetXDpFloatState = offsetX,
        offsetYDpFloatState = offsetY,
        pulseState = mutableFloatStateOf(0.5f),
      )
    val snapshot =
      WeatherSnapshot(
        locationName = "Seattle, WA",
        latitude = 47.6062,
        longitude = -122.3321,
        currentTemp = 54,
        feelsLikeTemp = 52,
        todayHighTemp = 58,
        todayLowTemp = 44,
        currentCondition = WeatherCondition.CLOUDY,
        tempUnit = TemperatureUnit.FAHRENHEIT,
        windSpeed = 8,
        windGusts = 14,
        windUnitLabel = "mph",
        humidityPercent = 72,
        hourlySlots =
          listOf(
            HourlySlot(10, 0, 52, WeatherCondition.CLOUDY, 15, isDay = true, isNow = true),
            HourlySlot(11, 0, 54, WeatherCondition.CLOUDY, 20, isDay = true, isNow = false),
          ),
        next12Hours =
          listOf(
            HourlyMetricSlot(10, 0, 15, 8, 14, 180, 28),
            HourlyMetricSlot(11, 0, 25, 10, 16, 190, 32),
          ),
        dailyForecasts = listOf(DailyForecast("Tue", WeatherCondition.RAINY, 58, 44, 60)),
        alerts = emptyList(),
        sunriseHour24 = 7,
        sunriseMinute = 10,
        sunsetHour24 = 16,
        sunsetMinute = 35,
        fetchedAtEpochMs = 1_000_000L,
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(900.dp, 220.dp)) {
          com.example.ui.components.RotatingHourlyCubePanel(
            snapshot = snapshot,
            use24Hour = false,
            plasma = plasma,
            isCompact = false,
            isShortHeight = false,
            expandHeight = true,
            enabledFaces = HourlyCubeFace.entries,
            manualStepEvents = stepFlow,
          )
        }
      }
    }

    fun activeFaceTitle(): String? =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("hourly_forecast_section"))
        .fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]

    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.FORECAST_24H.title, activeFaceTitle())

    // Press Down (+1): skips forward to 12-HOUR RAINFALL
    assertTrue(stepFlow.tryEmit(1))
    composeTestRule.mainClock.advanceTimeBy(600L)
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAINFALL_12H.title, activeFaceTitle())

    // After normal 1x hold duration (14,050ms), must STILL be on RAINFALL because timer doubled
    composeTestRule.mainClock.advanceTimeBy(com.example.ui.components.FACE_HOLD_DURATION_MS + 500L)
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAINFALL_12H.title, activeFaceTitle())

    // After second half of doubled hold + roll completes, auto-advances to RAIN CHANCE
    composeTestRule.mainClock.advanceTimeBy(
      com.example.ui.components.FACE_HOLD_DURATION_MS +
        com.example.ui.components.CUBE_ROLL_DURATION_MS +
        300L
    )
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAIN_CHANCE_12H.title, activeFaceTitle())

    // RAIN CHANCE uses the regular 1x hold timer and advances to WIND
    composeTestRule.mainClock.advanceTimeBy(
      com.example.ui.components.FACE_HOLD_DURATION_MS +
        com.example.ui.components.CUBE_ROLL_DURATION_MS +
        300L
    )
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.WIND_12H.title, activeFaceTitle())

    // Press Up (-1) twice to rewind WIND -> RAIN CHANCE -> RAINFALL
    assertTrue(stepFlow.tryEmit(-1))
    composeTestRule.mainClock.advanceTimeBy(500L)
    assertTrue(stepFlow.tryEmit(-1))
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAINFALL_12H.title, activeFaceTitle())

    // Stopped face (RAINFALL) again holds for doubled duration before returning to regular 1x on RAIN CHANCE
    composeTestRule.mainClock.advanceTimeBy(com.example.ui.components.FACE_HOLD_DURATION_MS + 500L)
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAINFALL_12H.title, activeFaceTitle())

    composeTestRule.mainClock.advanceTimeBy(
      com.example.ui.components.FACE_HOLD_DURATION_MS +
        com.example.ui.components.CUBE_ROLL_DURATION_MS +
        300L
    )
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAIN_CHANCE_12H.title, activeFaceTitle())
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `settings uses side-by-side two-column tv layout with uniform button widths`() {
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = emptyList(),
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()

    fun boundsOf(tag: String) =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag(tag))
        .also { it.performScrollTo() }
        .fetchSemanticsNode()
        .boundsInRoot

    // Left column (Display Panels) sits strictly to the left of Right column (Units & Motion)
    val leftPanelBounds = boundsOf("toggle_7day_chip")
    val unitBounds = boundsOf("unit_toggle_chip")
    val rightPanelBounds = boundsOf("motion_mode_clockwise_chip")
    assertTrue(
      "Expected two-column layout with left panel right=${leftPanelBounds.right} < right panel left=${rightPanelBounds.left}",
      leftPanelBounds.right < rightPanelBounds.left,
    )
    assertTrue(
      "Expected Units & Clock in right column (${unitBounds.left} > ${leftPanelBounds.right}) above Motion Mode (${unitBounds.bottom} < ${rightPanelBounds.top})",
      unitBounds.left > leftPanelBounds.right && unitBounds.bottom < rightPanelBounds.top,
    )

    // Bottom Bar 4x2 toggles have uniform equal widths and 4 aligned rows (defaults ON above defaults OFF)
    composeTestRule
      .onNode(androidx.compose.ui.test.hasTestTag("toggle_bottom_bar_air_quality_chip"))
      .performScrollTo()
    composeTestRule.waitForIdle()
    fun rawBoundsOf(tag: String) =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag(tag))
        .fetchSemanticsNode()
        .boundsInRoot
    val tempBounds = rawBoundsOf("toggle_bottom_bar_temp_24h_chip")
    val rainfallBounds = rawBoundsOf("toggle_bottom_bar_rainfall_chip")
    val rainChanceBounds = rawBoundsOf("toggle_bottom_bar_rain_chance_chip")
    val windBounds = rawBoundsOf("toggle_bottom_bar_wind_chip")
    val feelsBounds = rawBoundsOf("toggle_bottom_bar_feels_like_chip")
    val humidityBounds = rawBoundsOf("toggle_bottom_bar_humidity_dew_chip")
    val uvBounds = rawBoundsOf("toggle_bottom_bar_uv_index_chip")
    val aqiBounds = rawBoundsOf("toggle_bottom_bar_air_quality_chip")
    assertEquals(tempBounds.top, rainfallBounds.top, 1f)
    assertEquals(rainChanceBounds.top, windBounds.top, 1f)
    assertEquals(feelsBounds.top, humidityBounds.top, 1f)
    assertEquals(uvBounds.top, aqiBounds.top, 1f)
    assertTrue(tempBounds.bottom <= rainChanceBounds.top + 1f)
    assertTrue(rainChanceBounds.bottom <= feelsBounds.top + 1f)
    assertTrue(feelsBounds.bottom <= uvBounds.top + 1f)
    assertEquals(tempBounds.width, rainfallBounds.width, 1f)
    assertEquals(tempBounds.width, rainChanceBounds.width, 1f)
    assertEquals(tempBounds.width, windBounds.width, 1f)
    assertEquals(tempBounds.width, feelsBounds.width, 1f)
    assertEquals(tempBounds.width, humidityBounds.width, 1f)
    assertEquals(tempBounds.width, uvBounds.width, 1f)
    assertEquals(tempBounds.width, aqiBounds.width, 1f)
    // Verify Precipitation View sub-row is gone
    composeTestRule
      .onNode(androidx.compose.ui.test.hasTestTag("precipitation_style_group"))
      .assertDoesNotExist()

    // All 5 Drift Speed tiles sit on a single aligned row with equal widths
    val driftBounds =
      DriftIntensity.entries.map { mode -> boundsOf("drift_${mode.name.lowercase()}_chip") }
    driftBounds.drop(1).forEach { b ->
      assertEquals(driftBounds.first().top, b.top, 1f)
      assertEquals(driftBounds.first().width, b.width, 1.5f)
    }

    // Resume Screensaver is removed; Refresh Weather sits above helper text, attribution, and App Updates
    composeTestRule
      .onNode(androidx.compose.ui.test.hasTestTag("resume_screensaver_button"))
      .assertDoesNotExist()
    composeTestRule
      .onNode(androidx.compose.ui.test.hasTestTag("check_app_update_button"))
      .performScrollTo()
    composeTestRule.waitForIdle()
    val refreshBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("refresh_weather_button"))
        .fetchSemanticsNode()
        .boundsInRoot
    val helperBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("refresh_weather_helper_text"))
        .fetchSemanticsNode()
        .boundsInRoot
    val attributionBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("forecast_data_attribution_text"))
        .fetchSemanticsNode()
        .boundsInRoot
    val checkUpdatesBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("check_app_update_button"))
        .fetchSemanticsNode()
        .boundsInRoot
    assertTrue(
      "Expected auto-refresh helper (${helperBounds.top}) below Refresh Weather (${refreshBounds.bottom})",
      helperBounds.top >= refreshBounds.bottom,
    )
    assertTrue(
      "Expected attribution (${attributionBounds.top}) below auto-refresh helper (${helperBounds.bottom})",
      attributionBounds.top >= helperBounds.bottom,
    )
    assertTrue(
      "Expected Check for Updates (${checkUpdatesBounds.top}) below attribution (${attributionBounds.bottom})",
      checkUpdatesBounds.top > attributionBounds.bottom,
    )
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `bottom bar sublabels with descenders render unclipped inside panel bounds on standard and short tv heights`() {
    val offsetX = mutableFloatStateOf(0f)
    val offsetY = mutableFloatStateOf(0f)
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = MutedSlateText,
            primaryAccent = AuroraCyan,
            secondaryAccent = SeafoamTeal,
          ),
        offsetXDpFloatState = offsetX,
        offsetYDpFloatState = offsetY,
        pulseState = mutableFloatStateOf(1f),
      )
    val snapshot =
      WeatherSnapshot(
        locationName = "Seattle, WA",
        latitude = 47.6062,
        longitude = -122.3321,
        currentTemp = 54,
        feelsLikeTemp = 51,
        todayHighTemp = 58,
        todayLowTemp = 44,
        currentCondition = WeatherCondition.RAINY,
        tempUnit = TemperatureUnit.FAHRENHEIT,
        windSpeed = 12,
        windGusts = 24,
        windUnitLabel = "mph",
        humidityPercent = 76,
        hourlySlots =
          (0 until 12).map { idx ->
            HourlySlot(idx, 0, 50 + idx, WeatherCondition.RAINY, 20, isDay = true, isNow = idx == 0)
          },
        next12Hours =
          (0 until 12).map { idx ->
            HourlyMetricSlot(
              hour24 = idx,
              minute = 0,
              precipProbability = 20, // maps to "Slight"
              windSpeed = 12,
              windGusts = 24,
              windDirectionDeg = 225, // maps to "mph SW"
              usAqi = 32,
            )
          },
        dailyForecasts =
          listOf("Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Mon").map { day ->
            DailyForecast(day, WeatherCondition.RAINY, 58, 44, 20)
          },
        alerts = emptyList(),
        sunriseHour24 = 7,
        sunriseMinute = 10,
        sunsetHour24 = 16,
        sunsetMinute = 35,
        fetchedAtEpochMs = 1_000_000L,
      )

    val viewportHeightState = androidx.compose.runtime.mutableStateOf(540.dp)
    val settingsState =
      androidx.compose.runtime.mutableStateOf(
        UserSettings(
          show7DayForecast = true,
          showBottomBarTemp24h = false,
          showBottomBarRainfall = false,
          showBottomBarRainChance = true,
          showBottomBarWind = false,
          showBottomBarAirQuality = false,
          showSevereWeatherAlerts = false,
        )
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, viewportHeightState.value)) {
          ScreensaverWeatherCanvas(
            snapshot = snapshot,
            settings = settingsState.value,
            clockDisplay = ClockDisplay("5:12 PM", "Thu, Nov 26"),
            plasma = plasma,
            forceTvWide = true,
            onUpdateDriftBounds = { _, _ -> },
          )
        }
      }
    }

    fun verifySubLabelUnclipped(expectedText: String) {
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.waitForIdle()
      val panelBounds =
        composeTestRule
          .onNode(androidx.compose.ui.test.hasTestTag("hourly_forecast_section"))
          .fetchSemanticsNode()
          .boundsInRoot
      val subLabelNode =
        composeTestRule
          .onAllNodes(androidx.compose.ui.test.hasText(expectedText))
          .get(0)
          .fetchSemanticsNode()
      val subBounds = subLabelNode.boundsInRoot

      val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
      subLabelNode.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
        .action
        ?.invoke(layouts)
      assertEquals(1, layouts.size)
      val layout = layouts.first()
      val fontSizePx =
        with(composeTestRule.density) { layout.layoutInput.style.fontSize.toPx() }
      assertFalse(
        "Expected $expectedText to have no vertical overflow (size=${layout.size}, lineBottom=${layout.getLineBottom(0)}, constraints=${layout.layoutInput.constraints})",
        layout.didOverflowHeight,
      )
      assertFalse("Expected $expectedText not to be ellipsized", layout.isLineEllipsized(0))
      assertEquals(1, layout.lineCount)
      assertTrue(
        "Expected layout height (${layout.size.height}px) to contain full lineBottom (${layout.getLineBottom(0)}px) for $expectedText",
        layout.size.height >= layout.getLineBottom(0) - 0.5f,
      )
      assertTrue(
        "Expected parent maxHeight (${layout.layoutInput.constraints.maxHeight}px) >= layout height (${layout.size.height}px) for $expectedText",
        layout.layoutInput.constraints.maxHeight >= layout.size.height,
      )
      assertTrue(
        "Expected generous line box height (${layout.size.height}px) above fontSize (${fontSizePx}px) for $expectedText descenders",
        layout.size.height >= fontSizePx + 4f,
      )
      assertTrue(
        "Expected $expectedText bottom (${subBounds.bottom}) cleanly inside panel bottom (${panelBounds.bottom})",
        subBounds.bottom <= panelBounds.bottom - 8f,
      )
    }

    // Standard 540dp TV height: Rain Chance ("Slight") and Wind ("mph SW")
    verifySubLabelUnclipped("Slight")
    settingsState.value =
      settingsState.value.copy(showBottomBarRainChance = false, showBottomBarWind = true)
    verifySubLabelUnclipped("mph SW")

    // Short 440dp TV height: Wind ("mph SW") and Rain Chance ("Slight")
    viewportHeightState.value = 440.dp
    verifySubLabelUnclipped("mph SW")
    settingsState.value =
      settingsState.value.copy(showBottomBarRainChance = true, showBottomBarWind = false)
    verifySubLabelUnclipped("Slight")
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `hero details cube rotates every 10 seconds and ignores dpad bottom bar step events`() {
    val stepFlow = kotlinx.coroutines.flow.MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = MutedSlateText,
            primaryAccent = AuroraCyan,
            secondaryAccent = SeafoamTeal,
          ),
        offsetXDpFloatState = mutableFloatStateOf(0f),
        offsetYDpFloatState = mutableFloatStateOf(0f),
        pulseState = mutableFloatStateOf(1f),
      )
    val snapshot =
      WeatherSnapshot(
        locationName = "Seattle, WA",
        latitude = 47.6062,
        longitude = -122.3321,
        currentTemp = 54,
        feelsLikeTemp = 51,
        todayHighTemp = 58,
        todayLowTemp = 44,
        currentCondition = WeatherCondition.PARTLY_CLOUDY,
        tempUnit = TemperatureUnit.FAHRENHEIT,
        windSpeed = 12,
        windGusts = 22,
        windUnitLabel = "mph",
        humidityPercent = 76,
        hourlySlots =
          (0 until 12).map { idx ->
            HourlySlot(idx, 0, 50 + idx, WeatherCondition.PARTLY_CLOUDY, 15, isDay = true, isNow = idx == 0)
          },
        next12Hours =
          (0 until 12).map { idx ->
            HourlyMetricSlot(idx, 0, 15, 12, 22, 180, 30)
          },
        dailyForecasts =
          listOf("Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Mon").map { day ->
            DailyForecast(day, WeatherCondition.PARTLY_CLOUDY, 58, 44, 15)
          },
        alerts = emptyList(),
        sunriseHour24 = 7,
        sunriseMinute = 10,
        sunsetHour24 = 16,
        sunsetMinute = 35,
        fetchedAtEpochMs = 1_000_000L,
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          ScreensaverWeatherCanvas(
            snapshot = snapshot,
            settings =
              UserSettings(
                show7DayForecast = true,
                showBottomBarTemp24h = true,
                showBottomBarRainfall = true,
                showBottomBarRainChance = true,
                showBottomBarWind = true,
                showBottomBarAirQuality = false,
              ),
            clockDisplay = ClockDisplay("5:12 PM", "Thu, Nov 26"),
            plasma = plasma,
            forceTvWide = true,
            bottomBarStepEvents = stepFlow,
            onUpdateDriftBounds = { _, _ -> },
          )
        }
      }
    }

    fun activeHeroDetailFace(): String? =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("hero_details_cube"))
        .fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]

    fun activeBottomBarFace(): String? =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("hourly_forecast_section"))
        .fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    assertEquals("Humidity & Wind", activeHeroDetailFace())
    assertEquals(HourlyCubeFace.FORECAST_24H.title, activeBottomBarFace())

    // Hero details cube must not overlap the 7-day panel horizontally or bottom bar vertically
    val heroCubeBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("hero_details_cube"))
        .fetchSemanticsNode()
        .boundsInRoot
    val multiDayBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("multiday_forecast_section"))
        .fetchSemanticsNode()
        .boundsInRoot
    val bottomBarBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("hourly_forecast_section"))
        .fetchSemanticsNode()
        .boundsInRoot
    assertTrue(
      "Expected hero cube right (${heroCubeBounds.right}) left of 7-day panel (${multiDayBounds.left})",
      heroCubeBounds.right <= multiDayBounds.left + 1f,
    )
    assertTrue(
      "Expected hero cube bottom (${heroCubeBounds.bottom}) above bottom bar (${bottomBarBounds.top})",
      heroCubeBounds.bottom <= bottomBarBounds.top + 1f,
    )

    // D-Pad Down (+1) and Up (-1) step the bottom bar, NOT the hero details cube
    assertTrue(stepFlow.tryEmit(1))
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.RAINFALL_12H.title, activeBottomBarFace())
    assertEquals("Humidity & Wind", activeHeroDetailFace())

    // At ~10 seconds total elapsed, hero details cube rolls to Low & High
    composeTestRule.mainClock.advanceTimeBy(9_600L)
    composeTestRule.waitForIdle()
    assertEquals("Low & High", activeHeroDetailFace())

    // D-Pad Up (-1) rewinds bottom bar, still leaves hero details cube untouched
    assertTrue(stepFlow.tryEmit(-1))
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    assertEquals(HourlyCubeFace.FORECAST_24H.title, activeBottomBarFace())
    assertEquals("Low & High", activeHeroDetailFace())

    // Another ~10 seconds -> Sunrise & Sunset
    composeTestRule.mainClock.advanceTimeBy(9_600L)
    composeTestRule.waitForIdle()
    assertEquals("Sunrise & Sunset", activeHeroDetailFace())

    // Another ~10 seconds -> wraps back to Humidity & Wind
    composeTestRule.mainClock.advanceTimeBy(10_100L)
    composeTestRule.waitForIdle()
    assertEquals("Humidity & Wind", activeHeroDetailFace())
  }

  @Test
  fun `alert ticker speed defaults to pixel-aligned normal and frame delta smoother dampens single spikes`() {
    assertEquals(com.example.data.model.AlertTickerSpeed.NORMAL, UserSettings().alertTickerSpeed)
    assertEquals(
      listOf("Slow", "Normal", "Fast"),
      com.example.data.model.AlertTickerSpeed.entries.map { it.label },
    )
    assertEquals(
      listOf(30f, 60f, 90f),
      com.example.data.model.AlertTickerSpeed.entries.map { it.velocityDpPerSec },
    )

    // Tile slicer splits wide multi-alert strips into <= MAX_MARQUEE_TILE_WIDTH_PX chunks
    val ranges = com.example.ui.components.sliceMarqueeTileRanges(totalWidthPx = 4000)
    assertEquals(listOf(0 until 1536, 1536 until 3072, 3072 until 4000), ranges)
    assertTrue(ranges.all { (it.last - it.first + 1) <= com.example.ui.components.MAX_MARQUEE_TILE_WIDTH_PX })

    // FrameDeltaSmoother smooths minor jitter while preserving real-time frame pacing on dropped frames
    val smoother = com.example.ui.components.FrameDeltaSmoother()
    val first = smoother.recordDeltaSeconds(16_666_667L)
    assertEquals(0.016666667, first, 0.0005)
    val jitter = smoother.recordDeltaSeconds(18_500_000L)
    assertTrue("Expected jitter to be smoothed below raw 18.5ms, got $jitter", jitter < 0.0175)
    val dropped = smoother.recordDeltaSeconds(33_333_333L)
    assertEquals(0.033333333, dropped, 0.0005)
    val resumed = smoother.recordDeltaSeconds(16_666_667L)
    assertTrue("Expected nominal cadence to stay uncorrupted after single drop, got $resumed", resumed < 0.0175)
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `gpu tiled alert banner updates rainbow color without recomposing`() {
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = MutedSlateText,
            primaryAccent = AuroraCyan,
            secondaryAccent = SeafoamTeal,
          ),
        offsetXDpFloatState = mutableFloatStateOf(0f),
        offsetYDpFloatState = mutableFloatStateOf(0f),
        pulseState = mutableFloatStateOf(1f),
      )

    var bannerRecomposeCount = 0
    val longAlerts =
      listOf(
        WeatherAlert(
          event = "Winter Storm Warning",
          severity = "Severe",
          headline =
            "Heavy snow accumulations of 8 to 14 inches and gusty winds up to 50 mph expected across metro corridors through tomorrow evening.",
        ),
        WeatherAlert(
          event = "High Wind Advisory",
          severity = "Moderate",
          headline =
            "Sustained winds 25 to 35 mph with strong gusts making travel difficult for high profile vehicles.",
        ),
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 120.dp)) {
          androidx.compose.runtime.SideEffect { bannerRecomposeCount++ }
          com.example.ui.components.SevereWeatherAlertBanner(
            alerts = longAlerts,
            plasma = plasma,
            tickerSpeed = com.example.data.model.AlertTickerSpeed.NORMAL,
            isCompact = false,
          )
        }
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    val baseline = bannerRecomposeCount

    // Mutating plasma.colors updates draw-phase ColorFilter.tint without recomposing the banner
    plasma.colors = plasma.colors.copy(primaryTextColor = AuroraCyan)
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    plasma.colors = plasma.colors.copy(primaryTextColor = SeafoamTeal)
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    assertEquals(baseline, bannerRecomposeCount)
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `settings overlay exposes slow normal fast alert ticker speed chips`() {
    var pickedSpeed: com.example.data.model.AlertTickerSpeed? = null
    val sampleAlerts =
      listOf(
        WeatherAlert(
          event = "Wind Advisory",
          severity = "Moderate",
          headline = "Gusts up to 45 mph expected",
        )
      )

    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(showSevereWeatherAlerts = true),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = sampleAlerts,
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectAlertTickerSpeed = { pickedSpeed = it },
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule
      .onNode(androidx.compose.ui.test.hasText("Severe Alerts Ticker Speed"))
      .assertExists()

    composeTestRule
      .onNode(androidx.compose.ui.test.hasTestTag("bottom_bar_settings_group"))
      .performScrollTo()
    composeTestRule.waitForIdle()

    val toggleBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("toggle_severe_alerts_chip"))
        .fetchSemanticsNode()
        .boundsInRoot
    val advisoryBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("active_advisory_status_text"))
        .fetchSemanticsNode()
        .boundsInRoot
    val speedBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("alert_ticker_speed_group"))
        .fetchSemanticsNode()
        .boundsInRoot
    val bottomBarBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("bottom_bar_settings_group"))
        .fetchSemanticsNode()
        .boundsInRoot

    assertTrue(
      "Expected active advisory text (${advisoryBounds.top}) below Severe Alerts toggle (${toggleBounds.bottom})",
      advisoryBounds.top >= toggleBounds.bottom,
    )
    assertTrue(
      "Expected Severe Alerts Ticker Speed (${speedBounds.top}) below active advisory text (${advisoryBounds.bottom})",
      speedBounds.top >= advisoryBounds.bottom,
    )
    assertTrue(
      "Expected Bottom Bar (${bottomBarBounds.top}) below Severe Alerts Ticker Speed (${speedBounds.bottom})",
      bottomBarBounds.top >= speedBounds.bottom,
    )

    val slowChip =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("alert_speed_slow_chip"))
    slowChip.performScrollTo()
    slowChip.performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.data.model.AlertTickerSpeed.SLOW, pickedSpeed)
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `dpad up and down in two-column settings never cross middle divider`() {
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(showSevereWeatherAlerts = true),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = emptyList(),
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectAlertTickerSpeed = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()

    fun isFocusedTag(tag: String): Boolean =
      composeTestRule
        .onAllNodes(
          androidx.compose.ui.test.hasTestTag(tag) and androidx.compose.ui.test.isFocused()
        )
        .fetchSemanticsNodes()
        .isNotEmpty()

    // Focus Severe Alerts (left column, right half) via click/requestFocus semantics, then press D-Pad Up:
    // Must land on Auto-Rotate Cities in the left column, NEVER jump to Text Color picker in the right column.
    val severeChip =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("toggle_severe_alerts_chip"))
    severeChip.performScrollTo()
    composeTestRule.runOnIdle {
      severeChip.fetchSemanticsNode()
    }
    severeChip.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
    composeTestRule.waitForIdle()
    assertTrue("Expected toggle_severe_alerts_chip to be focused", isFocusedTag("toggle_severe_alerts_chip"))

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    severeChip.performKeyInput {
      keyDown(androidx.compose.ui.input.key.Key.DirectionUp)
      keyUp(androidx.compose.ui.input.key.Key.DirectionUp)
    }
    composeTestRule.waitForIdle()
    assertTrue(
      "Expected D-Pad Up from Severe Alerts to stay in Left Column (Auto-Rotate Cities), not jump to Text Color",
      isFocusedTag("auto_rotate_locations_chip"),
    )

    // Focus Refresh Weather (right column, left half), then press D-Pad Down:
    // Must land on Check for Updates in the right column, NEVER jump to Precipitation in the left column.
    val refreshBtn =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("refresh_weather_button"))
    refreshBtn.performScrollTo()
    refreshBtn.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
    composeTestRule.waitForIdle()
    assertTrue("Expected refresh_weather_button to be focused", isFocusedTag("refresh_weather_button"))

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    refreshBtn.performKeyInput {
      keyDown(androidx.compose.ui.input.key.Key.DirectionDown)
      keyUp(androidx.compose.ui.input.key.Key.DirectionDown)
    }
    composeTestRule.waitForIdle()
    val actualFocusedAfterDown =
      composeTestRule
        .onAllNodes(androidx.compose.ui.test.isFocused())
        .fetchSemanticsNodes()
        .map { node ->
          node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) {
            node.boundsInRoot.toString()
          }
        }
    assertTrue(
      "Expected D-Pad Down from Refresh Weather to stay in Right Column (Check for Updates), not jump to Precipitation; actualFocused=$actualFocusedAfterDown",
      isFocusedTag("check_app_update_button"),
    )
    assertFalse(
      "Expected Air Quality chip not to steal D-Pad Down focus from Refresh Weather",
      isFocusedTag("toggle_bottom_bar_air_quality_chip"),
    )

    // D-Pad Left from Refresh Weather MUST still allow crossing the middle plane intentionally
    refreshBtn.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
    composeTestRule.waitForIdle()
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    refreshBtn.performKeyInput {
      keyDown(androidx.compose.ui.input.key.Key.DirectionLeft)
      keyUp(androidx.compose.ui.input.key.Key.DirectionLeft)
    }
    composeTestRule.waitForIdle()
    assertFalse(
      "Expected intentional D-Pad Left from Refresh Weather to leave Refresh Weather toward Left Column",
      isFocusedTag("refresh_weather_button"),
    )
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `settings exposes system screensaver button, adb command, and ordered fallback intents`() {
    val intents = com.example.dream.buildScreensaverSettingsIntents()
    assertEquals(3, intents.size)
    assertEquals(android.provider.Settings.ACTION_DREAM_SETTINGS, intents[0].action)
    assertEquals(android.content.Intent.ACTION_MAIN, intents[1].action)
    assertEquals("com.android.tv.settings", intents[1].component?.packageName)
    assertEquals(
      "com.android.tv.settings.device.display.daydream.DaydreamActivity",
      intents[1].component?.className,
    )
    assertEquals(android.provider.Settings.ACTION_SETTINGS, intents[2].action)
    intents.forEach { intent ->
      assertTrue(
        "Expected FLAG_ACTIVITY_NEW_TASK on $intent",
        (intent.flags and android.content.Intent.FLAG_ACTIVITY_NEW_TASK) != 0,
      )
    }

    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = emptyList(),
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    val buttonNode =
      composeTestRule.onNode(
        androidx.compose.ui.test.hasTestTag("open_system_screensaver_settings_button")
      )
    buttonNode.performScrollTo()
    buttonNode.assertExists()

    val adbNode =
      composeTestRule.onNode(
        androidx.compose.ui.test.hasTestTag("adb_screensaver_command_text")
      )
    adbNode.performScrollTo()
    adbNode.assertExists()
    assertTrue(
      adbNode.fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
        .joinToString("")
        .contains("com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService")
    )
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `system screensaver card moves from top-left when unset to bottom-left when active`() {
    assertTrue(
      com.example.dream.isScreensaverComponentActive(
        screensaverComponents =
          "com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService",
        targetPackageName = "com.aistudio.plasmasky.tvxmpq",
        targetServiceClassName = "com.example.dream.WeatherDreamService",
        screensaverEnabled = true,
      )
    )
    assertTrue(
      com.example.dream.isScreensaverComponentActive(
        screensaverComponents =
          "com.google.android.backdrop/.Backdrop,com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService",
        targetPackageName = "com.aistudio.plasmasky.tvxmpq",
        targetServiceClassName = "com.example.dream.WeatherDreamService",
        screensaverEnabled = true,
      )
    )
    assertFalse(
      com.example.dream.isScreensaverComponentActive(
        screensaverComponents = "com.google.android.backdrop/.Backdrop",
        targetPackageName = "com.aistudio.plasmasky.tvxmpq",
        targetServiceClassName = "com.example.dream.WeatherDreamService",
        screensaverEnabled = true,
      )
    )
    assertFalse(
      com.example.dream.isScreensaverComponentActive(
        screensaverComponents =
          "com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService",
        targetPackageName = "com.aistudio.plasmasky.tvxmpq",
        targetServiceClassName = "com.example.dream.WeatherDreamService",
        screensaverEnabled = false,
      )
    )

    val isSetState = androidx.compose.runtime.mutableStateOf(false)
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = emptyList(),
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
            isSystemScreensaverActiveOverride = isSetState.value,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    val searchUnsetNode =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("city_search_input"))
    searchUnsetNode.performScrollTo()
    composeTestRule.waitForIdle()
    val cardUnsetBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("system_screensaver_card"))
        .fetchSemanticsNode()
        .boundsInRoot
    val searchUnsetBounds = searchUnsetNode.fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Expected system_screensaver_card (${cardUnsetBounds.bottom}) above city_search_input (${searchUnsetBounds.top}) when not set",
      cardUnsetBounds.bottom <= searchUnsetBounds.top + 1f,
    )
    assertTrue(
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("adb_screensaver_command_text"))
        .fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
        .joinToString("")
        .contains("com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService")
    )

    composeTestRule.runOnIdle { isSetState.value = true }
    composeTestRule.waitForIdle()
    val cardSetNode =
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("system_screensaver_card"))
    cardSetNode.performScrollTo()
    composeTestRule.waitForIdle()
    val aqiSetBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("toggle_bottom_bar_air_quality_chip"))
        .fetchSemanticsNode()
        .boundsInRoot
    val cardSetBounds = cardSetNode.fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Expected system_screensaver_card (${cardSetBounds.top}) below bottom bar toggles (${aqiSetBounds.bottom}) when active",
      cardSetBounds.top >= aqiSetBounds.bottom - 1f,
    )
    assertTrue(
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("adb_screensaver_command_text"))
        .fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
        .joinToString("")
        .contains("com.google.android.apps.tv.dreamx/.service.Backdrop")
    )
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `dpad right on rightmost right-column controls never jumps up to close or previous rows`() {
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(),
            citySearchState = com.example.ui.CitySearchUiState(),
            activeAlerts = emptyList(),
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {},
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()

    fun isFocusedTag(tag: String): Boolean =
      composeTestRule
        .onAllNodes(
          androidx.compose.ui.test.hasTestTag(tag) and androidx.compose.ui.test.isFocused()
        )
        .fetchSemanticsNodes()
        .isNotEmpty()

    // Pressing Right from temp unit should still step right to wind unit on the same row
    val unitChip = composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("unit_toggle_chip"))
    unitChip.performScrollTo()
    unitChip.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
    composeTestRule.waitForIdle()
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    unitChip.performKeyInput {
      keyDown(androidx.compose.ui.input.key.Key.DirectionRight)
      keyUp(androidx.compose.ui.input.key.Key.DirectionRight)
    }
    composeTestRule.waitForIdle()
    assertTrue("Expected Right from Temp to move to Wind", isFocusedTag("wind_unit_toggle_chip"))

    // Every rightmost control in the right column must keep focus on Right
    val rightEdgeTags =
      mutableListOf(
        "clock_toggle_chip",
        "motion_mode_brush_stroke_chip",
        "drift_fastest_chip",
        "text_color_dropdown",
        "refresh_weather_button",
      )
    val hasGrantBtn =
      composeTestRule
        .onAllNodes(androidx.compose.ui.test.hasTestTag("grant_install_permission_button"))
        .fetchSemanticsNodes()
        .isNotEmpty()
    rightEdgeTags.add(
      if (hasGrantBtn) "grant_install_permission_button" else "check_app_update_button"
    )

    rightEdgeTags.forEach { tag ->
      val node = composeTestRule.onNode(androidx.compose.ui.test.hasTestTag(tag))
      node.performScrollTo()
      node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
      composeTestRule.waitForIdle()
      assertTrue("Expected $tag to receive focus", isFocusedTag(tag))

      @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
      node.performKeyInput {
        keyDown(androidx.compose.ui.input.key.Key.DirectionRight)
        keyUp(androidx.compose.ui.input.key.Key.DirectionRight)
      }
      composeTestRule.waitForIdle()
      assertTrue(
        "Expected D-Pad Right on $tag to stay on $tag instead of jumping up",
        isFocusedTag(tag),
      )
    }
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `tapping location search box enters edit mode and accepts typed query`() {
    var latestQuery = ""
    composeTestRule.setContent {
      PlasmaSkyTheme {
        val queryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        Box(modifier = Modifier.size(960.dp, 540.dp)) {
          com.example.ui.screens.SettingsOverlay(
            settings = UserSettings(),
            citySearchState = com.example.ui.CitySearchUiState(query = queryState.value),
            activeAlerts = emptyList(),
            accentColor = AuroraCyan,
            onDismiss = {},
            onQueryChange = {
              queryState.value = it
              latestQuery = it
            },
            onSearchSubmit = {},
            onSelectCity = {},
            onSelectSavedLocation = {},
            onRemoveSavedLocation = {},
            onToggleAutoRotateLocations = {},
            onSelectUnit = {},
            onSelectWindUnit = {},
            onToggle24Hour = {},
            onToggle7DayForecast = {},
            onToggleBottomBarTemp24h = {},
            onToggleBottomBarWind = {},
            onToggleBottomBarAirQuality = {},
            onToggleSevereAlerts = {},
            onSelectDriftIntensity = {},
            onSelectDriftMotionMode = {},
            onSelectTextColor = {},
            onRefreshWeather = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    val searchBox = composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("city_search_input"))
    searchBox.performScrollTo()
    searchBox.performClick()
    composeTestRule.waitForIdle()

    // After tap, overlay interceptor disappears and BasicTextField becomes editable
    composeTestRule
      .onNode(androidx.compose.ui.test.hasText("Type address, city, or zip..."))
      .assertExists()
    searchBox.performTextInput("Castaic, CA")
    composeTestRule.waitForIdle()
    assertEquals("Castaic, CA", latestQuery)
  }

  @Test
  @Config(qualifiers = "w960dp-h540dp")
  fun `eight-face indicator rail fits within bottom bar height and new panels render values`() {
    val plasma =
      PlasmaShieldState(
        initialColors =
          PlasmaColors(
            primaryTextColor = SoftFrostText,
            secondaryTextColor = SoftFrostText.copy(alpha = 0.8f),
            primaryAccent = AuroraCyan,
            secondaryAccent = AuroraCyan.copy(alpha = 0.8f),
          ),
        offsetXDpFloatState = mutableFloatStateOf(0f),
        offsetYDpFloatState = mutableFloatStateOf(0f),
        pulseState = mutableFloatStateOf(0.5f),
      )
    val snapshot =
      WeatherSnapshot(
        locationName = "Castaic",
        latitude = 34.4889,
        longitude = -118.6229,
        currentTemp = 72,
        feelsLikeTemp = 78,
        todayHighTemp = 80,
        todayLowTemp = 54,
        currentCondition = WeatherCondition.SUNNY,
        tempUnit = TemperatureUnit.FAHRENHEIT,
        windSpeed = 6,
        windGusts = 11,
        windUnitLabel = "mph",
        humidityPercent = 65,
        hourlySlots =
          (0 until 12).map { idx ->
            HourlySlot(idx, 0, 70, WeatherCondition.SUNNY, 0, isDay = true, isNow = idx == 0)
          },
        next12Hours =
          (0 until 12).map { idx ->
            HourlyMetricSlot(
              hour24 = idx,
              minute = 0,
              precipProbability = 10,
              windSpeed = 6,
              windGusts = 11,
              windDirectionDeg = 180,
              usAqi = 42,
              precipAmountMm = 0.0,
              isSnow = false,
              feelsLikeTemp = 78,
              humidityPercent = 72,
              dewPointTemp = 59,
              uvIndex = 7.0,
            )
          },
        dailyForecasts = emptyList(),
        fetchedAtEpochMs = 1_000_000L,
      )

    val panelState = androidx.compose.runtime.mutableStateOf(HourlyCubeFace.entries.toList())
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PlasmaSkyTheme {
        Box(modifier = Modifier.size(900.dp, 200.dp)) {
          com.example.ui.components.RotatingHourlyCubePanel(
            snapshot = snapshot,
            use24Hour = false,
            plasma = plasma,
            isCompact = false,
            isShortHeight = false,
            expandHeight = true,
            enabledFaces = panelState.value,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    val panelBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("hourly_forecast_section"))
        .fetchSemanticsNode()
        .boundsInRoot
    val railBounds =
      composeTestRule
        .onNode(androidx.compose.ui.test.hasTestTag("bottom_bar_cube_indicator"))
        .fetchSemanticsNode()
        .boundsInRoot
    assertTrue(
      "Expected 8-face rail height (${railBounds.height}) to fit inside panel (${panelBounds.height})",
      railBounds.height <= panelBounds.height - 20f,
    )

    // Render each new panel individually to confirm values and labels appear cleanly
    panelState.value = listOf(HourlyCubeFace.FEELS_LIKE_12H)
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("78°"))[0].assertExists()
    composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Warm"))[0].assertExists()

    panelState.value = listOf(HourlyCubeFace.HUMIDITY_DEW_12H)
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("72%"))[0].assertExists()
    composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Dew 59°"))[0].assertExists()

    panelState.value = listOf(HourlyCubeFace.UV_INDEX_12H)
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("7"))[0].assertExists()
    composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("High"))[0].assertExists()
  }
}

