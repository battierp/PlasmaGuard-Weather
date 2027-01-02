package com.example

import com.example.data.local.MAX_SAVED_LOCATIONS
import com.example.data.local.UserSettings
import com.example.data.local.upsertSavedLocationList
import com.example.data.model.DriftIntensity
import com.example.data.model.DriftMotionMode
import com.example.data.model.PrecipitationUnit
import com.example.data.model.SavedLocation
import com.example.data.model.TemperatureUnit
import com.example.data.model.TextColorOption
import com.example.data.model.WeatherCondition
import com.example.data.model.WindSpeedUnit
import com.example.data.model.aqiCategoryLabel
import com.example.data.model.degreesToCompass
import com.example.data.model.formatSunTimeLabel
import com.example.data.model.isRemoteVersionNewer
import com.example.data.model.normalizeCityAutocompleteQuery
import com.example.data.model.normalizeVersionTag
import com.example.data.model.precipCategoryLabel
import com.example.data.repository.deriveMeteorologicalAdvisories
import com.example.ui.components.HourlyCubeFace
import com.example.ui.components.computeClockwiseEdgeIndex
import com.example.ui.components.computeClockwisePerimeterOffset
import com.example.ui.components.formatFeelsLikeSubLabel
import com.example.ui.components.headerTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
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
  fun `text color and motion mode options cover decoupled clockwise and dvd bounce`() {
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
    assertEquals("Slowest", UserSettings().driftIntensity.label)
  }

  @Test
  fun `saved locations cap at 5 and preserve active entry when replacing`() {
    val c1 = SavedLocation("Seattle", "WA", "US", 47.6062, -122.3321)
    val c2 = SavedLocation("Portland", "OR", "US", 45.5152, -122.6784)
    val c3 = SavedLocation("Denver", "CO", "US", 39.7392, -104.9903)
    val c4 = SavedLocation("Chicago", "IL", "US", 41.8781, -87.6298)
    val c5 = SavedLocation("Austin", "TX", "US", 30.2672, -97.7431)
    val c6 = SavedLocation("Boston", "MA", "US", 42.3601, -71.0589)

    val updated =
      upsertSavedLocationList(
        current = listOf(c1, c2, c3, c4, c5),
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
  }

  @Test
  fun `clockwise perimeter drift hugs edges and reports edge index transitions`() {
    val maxX = 20.0
    val maxY = 10.0
    val topRight = computeClockwisePerimeterOffset(0.0, maxX, maxY)
    val bottomRight = computeClockwisePerimeterOffset(20.0 / 120.0, maxX, maxY)
    val bottomLeft = computeClockwisePerimeterOffset(60.0 / 120.0, maxX, maxY)
    val topLeft = computeClockwisePerimeterOffset(80.0 / 120.0, maxX, maxY)

    assertEquals(20.0, topRight.first, 0.0001)
    assertEquals(-10.0, topRight.second, 0.0001)
    assertEquals(20.0, bottomRight.first, 0.0001)
    assertEquals(10.0, bottomRight.second, 0.0001)
    assertEquals(-20.0, bottomLeft.first, 0.0001)
    assertEquals(10.0, bottomLeft.second, 0.0001)
    assertEquals(-20.0, topLeft.first, 0.0001)
    assertEquals(-10.0, topLeft.second, 0.0001)

    assertEquals(0, computeClockwiseEdgeIndex(0.0, maxX, maxY))
    assertEquals(1, computeClockwiseEdgeIndex(25.0 / 120.0, maxX, maxY))
    assertEquals(2, computeClockwiseEdgeIndex(65.0 / 120.0, maxX, maxY))
    assertEquals(3, computeClockwiseEdgeIndex(85.0 / 120.0, maxX, maxY))
  }

  @Test
  fun `bottom cube roll stays strictly inside vertical bounds across entire rotation`() {
    val h = 200f
    for (step in 0..20) {
      val p = step / 20f
      val alphaRad = p * (Math.PI.toFloat() / 2f)
      val geom = com.example.ui.components.computeCubeRollGeometry(progress = p, heightPx = h)
      val incomingTop = geom.seamY - h * geom.fitScale * kotlin.math.sin(alphaRad)
      val outgoingBottom = geom.seamY + h * geom.fitScale * kotlin.math.cos(alphaRad)

      assertEquals(0f, incomingTop, 0.01f)
      assertEquals(h, outgoingBottom, 0.01f)
    }
  }

  @Test
  fun `sliding cube indicator follows roll direction and wraps cleanly at rail edges`() {
    val pitch = 26f
    // Normal forward step 0 -> 1 moves strictly downward
    val forwardMid =
      com.example.ui.components.computeSlidingPillTops(
        count = 4,
        currentIndex = 0,
        nextIndex = 1,
        rollDirection = 1,
        isAnimating = true,
        progress = 0.5f,
        slotPitchPx = pitch,
      )
    assertEquals(listOf(13f), forwardMid)

    // Forward wrap 3 -> 0 exits downward off bottom and enters downward from top
    val wrapDownMid =
      com.example.ui.components.computeSlidingPillTops(
        count = 4,
        currentIndex = 3,
        nextIndex = 0,
        rollDirection = 1,
        isAnimating = true,
        progress = 0.5f,
        slotPitchPx = pitch,
      )
    assertEquals(listOf(91f, -13f), wrapDownMid)

    // Reverse step 2 -> 1 moves strictly upward
    val reverseMid =
      com.example.ui.components.computeSlidingPillTops(
        count = 4,
        currentIndex = 2,
        nextIndex = 1,
        rollDirection = -1,
        isAnimating = true,
        progress = 0.5f,
        slotPitchPx = pitch,
      )
    assertEquals(listOf(39f), reverseMid)

    // Reverse wrap 0 -> 3 exits upward off top and enters upward from bottom
    val wrapUpMid =
      com.example.ui.components.computeSlidingPillTops(
        count = 4,
        currentIndex = 0,
        nextIndex = 3,
        rollDirection = -1,
        isAnimating = true,
        progress = 0.5f,
        slotPitchPx = pitch,
      )
    assertEquals(listOf(-13f, 91f), wrapUpMid)
  }

  @Test
  fun `rotating cube cycles eight forecast modes and maps labels`() {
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
    assertEquals(
      listOf(
        "24-HOUR FORECAST (°F)",
        "12-HOUR RAINFALL (in)",
        "12-HOUR RAIN CHANCE",
        "12-HOUR WIND SPEED (mph)",
        "12-HOUR FEELS LIKE (°F)",
        "12-HOUR HUMIDITY & DEW",
        "12-HOUR UV INDEX",
        "12-HOUR AIR QUALITY",
      ),
      HourlyCubeFace.entries.map {
        it.headerTitle(TemperatureUnit.FAHRENHEIT, "mph", PrecipitationUnit.INCHES)
      },
    )
    assertEquals(
      listOf(
        "24-HOUR FORECAST (°C)",
        "12-HOUR RAINFALL (mm)",
        "12-HOUR RAIN CHANCE",
        "12-HOUR WIND SPEED (kph)",
        "12-HOUR FEELS LIKE (°C)",
        "12-HOUR HUMIDITY & DEW",
        "12-HOUR UV INDEX",
        "12-HOUR AIR QUALITY",
      ),
      HourlyCubeFace.entries.map {
        it.headerTitle(TemperatureUnit.CELSIUS, "kph", PrecipitationUnit.MILLIMETERS)
      },
    )
    assertEquals("Warmer +7°", formatFeelsLikeSubLabel(77, 7))
    assertEquals("Colder -5°", formatFeelsLikeSubLabel(65, -5))
    assertEquals("Same +2°", formatFeelsLikeSubLabel(72, 2))
    assertEquals("Same -3°", formatFeelsLikeSubLabel(67, -3))
    assertEquals("Same", formatFeelsLikeSubLabel(70, 0))
    assertEquals("--", formatFeelsLikeSubLabel(null, 0))
    assertEquals("SW", degreesToCompass(225))
    assertEquals("Chance", precipCategoryLabel(30))
    assertEquals("Poor", aqiCategoryLabel(165))
    assertEquals("N/A", aqiCategoryLabel(null))
  }

  @Test
  fun `clockwise scales to midpoint 90 percent between full size and 80 percent dvd bounce`() {
    val fullScale = 1.00f
    val dvdScale = com.example.ui.components.motionModeContentScale(DriftMotionMode.DVD_BOUNCE)
    val clockwiseScale = com.example.ui.components.motionModeContentScale(DriftMotionMode.CLOCKWISE)
    val brushScale = com.example.ui.components.motionModeContentScale(DriftMotionMode.BRUSH_STROKE)

    assertEquals(0.80f, dvdScale, 0.0001f)
    assertEquals((fullScale + dvdScale) / 2f, clockwiseScale, 0.0001f)
    assertEquals(0.90f, clockwiseScale, 0.0001f)
    assertEquals(0.90f, brushScale, 0.0001f)
  }

  @Test
  fun `brush stroke sweeps vertically, steps right, reverses at right border, and loops back`() {
    val maxX = 10.0
    val maxY = 20.0
    val step = 4.0
    val speed = 10.0

    // Starting at top-left going down: deltaSec=0 must not falsely trigger a border hit
    var s =
      com.example.ui.components.BrushStrokeState(
        x = -maxX,
        y = -maxY,
        xDir = 1.0,
        yDir = 1.0,
      )
    s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 0.0, stepDp = step)
    assertFalse(s.hitBorder)
    assertEquals(-10.0, s.x, 0.0001)
    assertEquals(-20.0, s.y, 0.0001)

    // Mid-stroke moves straight down with X completely unchanged
    s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 2.0, stepDp = step)
    assertFalse(s.hitBorder)
    assertEquals(-10.0, s.x, 0.0001)
    assertEquals(0.0, s.y, 0.0001)

    // Finish stroke 1 at bottom -> step right to -6, flip to going up
    s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 2.0, stepDp = step)
    assertTrue(s.hitBorder)
    assertEquals(-6.0, s.x, 0.0001)
    assertEquals(20.0, s.y, 0.0001)
    assertEquals(-1.0, s.yDir, 0.0001)
    assertEquals(1.0, s.xDir, 0.0001)

    // Finish strokes 2..5 (-6 -> -2 -> 2 -> 6 -> 10 with reversal)
    val expectedColumns = listOf(-2.0, 2.0, 6.0, 10.0)
    expectedColumns.forEachIndexed { idx, expectedX ->
      s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 4.0, stepDp = step)
      assertTrue(s.hitBorder)
      assertEquals(expectedX, s.x, 0.0001)
      if (idx == expectedColumns.lastIndex) {
        assertEquals(-1.0, s.xDir, 0.0001)
      }
    }

    // Stroke 6 runs on the right border (+10), then steps back left to +6
    s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 4.0, stepDp = step)
    assertTrue(s.hitBorder)
    assertEquals(6.0, s.x, 0.0001)
    assertEquals(-1.0, s.xDir, 0.0001)

    // Finish strokes back to left border (-10) and confirm reversal back to right (+1.0)
    val expectedReturn = listOf(2.0, -2.0, -6.0, -10.0)
    expectedReturn.forEachIndexed { idx, expectedX ->
      s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 4.0, stepDp = step)
      assertTrue(s.hitBorder)
      assertEquals(expectedX, s.x, 0.0001)
      if (idx == expectedReturn.lastIndex) {
        assertEquals(1.0, s.xDir, 0.0001)
      }
    }

    // Next turnaround steps right again from -10 to -6
    s = com.example.ui.components.advanceBrushStrokeState(s, maxX, maxY, speed, deltaSec = 4.0, stepDp = step)
    assertEquals(-6.0, s.x, 0.0001)
    assertEquals(1.0, s.xDir, 0.0001)
  }

  @Test
  fun `units default to fahrenheit, mph, 12-hour and bottom bar defaults to 4 on 4 off`() {
    val defaults = UserSettings()
    assertEquals(com.example.data.model.TemperatureUnit.FAHRENHEIT, defaults.temperatureUnit)
    assertEquals(WindSpeedUnit.MPH, defaults.windSpeedUnit)
    assertFalse(defaults.use24HourClock)
    assertTrue(defaults.showBottomBar)
    assertTrue(defaults.showBottomBarTemp24h)
    assertTrue(defaults.showBottomBarRainfall)
    assertTrue(defaults.showBottomBarRainChance)
    assertTrue(defaults.showBottomBarWind)
    assertFalse(defaults.showBottomBarFeelsLike)
    assertFalse(defaults.showBottomBarHumidityDew)
    assertFalse(defaults.showBottomBarUvIndex)
    assertFalse(defaults.showBottomBarAirQuality)
    assertEquals(
      listOf(
        HourlyCubeFace.FORECAST_24H,
        HourlyCubeFace.RAINFALL_12H,
        HourlyCubeFace.RAIN_CHANCE_12H,
        HourlyCubeFace.WIND_12H,
      ),
      com.example.ui.components.resolveEnabledBottomBarFaces(
        showTemp24h = defaults.showBottomBarTemp24h,
        showRainfall = defaults.showBottomBarRainfall,
        showRainChance = defaults.showBottomBarRainChance,
        showWind = defaults.showBottomBarWind,
        showFeelsLike = defaults.showBottomBarFeelsLike,
        showHumidityDew = defaults.showBottomBarHumidityDew,
        showUvIndex = defaults.showBottomBarUvIndex,
        showAirQuality = defaults.showBottomBarAirQuality,
      ),
    )

    assertEquals(
      HourlyCubeFace.entries,
      com.example.ui.components.resolveEnabledBottomBarFaces(
        showTemp24h = true,
        showRainfall = true,
        showRainChance = true,
        showWind = true,
        showFeelsLike = true,
        showHumidityDew = true,
        showUvIndex = true,
        showAirQuality = true,
      ),
    )

    val windOnly =
      defaults.copy(
        showBottomBarTemp24h = false,
        showBottomBarRainfall = false,
        showBottomBarRainChance = false,
        showBottomBarAirQuality = false,
      )
    assertTrue(windOnly.showBottomBar)
    assertEquals(
      listOf(HourlyCubeFace.WIND_12H),
      com.example.ui.components.resolveEnabledBottomBarFaces(
        showTemp24h = windOnly.showBottomBarTemp24h,
        showRainfall = windOnly.showBottomBarRainfall,
        showRainChance = windOnly.showBottomBarRainChance,
        showWind = windOnly.showBottomBarWind,
        showFeelsLike = windOnly.showBottomBarFeelsLike,
        showHumidityDew = windOnly.showBottomBarHumidityDew,
        showUvIndex = windOnly.showBottomBarUvIndex,
        showAirQuality = windOnly.showBottomBarAirQuality,
      ),
    )

    val allOff = windOnly.copy(showBottomBarWind = false)
    assertFalse(allOff.showBottomBar)
    assertTrue(
      com.example.ui.components.resolveEnabledBottomBarFaces(
        showTemp24h = allOff.showBottomBarTemp24h,
        showRainfall = allOff.showBottomBarRainfall,
        showRainChance = allOff.showBottomBarRainChance,
        showWind = allOff.showBottomBarWind,
        showFeelsLike = allOff.showBottomBarFeelsLike,
        showHumidityDew = allOff.showBottomBarHumidityDew,
        showUvIndex = allOff.showBottomBarUvIndex,
        showAirQuality = allOff.showBottomBarAirQuality,
      ).isEmpty(),
    )
  }

  @Test
  fun `uv category labels cover full uv index range`() {
    assertEquals("N/A", com.example.data.model.uvCategoryLabel(null))
    assertEquals("Low", com.example.data.model.uvCategoryLabel(2.4))
    assertEquals("Mod", com.example.data.model.uvCategoryLabel(4.5))
    assertEquals("High", com.example.data.model.uvCategoryLabel(6.2))
    assertEquals("VHigh", com.example.data.model.uvCategoryLabel(9.0))
    assertEquals("Ext", com.example.data.model.uvCategoryLabel(11.5))
  }

  @Test
  fun `sunrise and sunset times format for 12-hour, 24-hour, and missing data`() {
    assertEquals("6:45 AM", formatSunTimeLabel(6, 45, use24Hour = false))
    assertEquals("06:45", formatSunTimeLabel(6, 45, use24Hour = true))
    assertEquals("5:12 PM", formatSunTimeLabel(17, 12, use24Hour = false))
    assertEquals("17:12", formatSunTimeLabel(17, 12, use24Hour = true))
    assertEquals("12:05 AM", formatSunTimeLabel(0, 5, use24Hour = false))
    assertEquals("12:05 PM", formatSunTimeLabel(12, 5, use24Hour = false))
    assertEquals("--:--", formatSunTimeLabel(null, null, use24Hour = false))
  }

  @Test
  fun `autocomplete normalizes query and requires at least 2 non-whitespace characters`() {
    assertEquals(null, normalizeCityAutocompleteQuery(""))
    assertEquals(null, normalizeCityAutocompleteQuery(" "))
    assertEquals(null, normalizeCityAutocompleteQuery("a"))
    assertEquals(null, normalizeCityAutocompleteQuery(" a "))
    assertEquals("se", normalizeCityAutocompleteQuery(" se "))
    assertEquals("Seattle", normalizeCityAutocompleteQuery("  Seattle  "))
  }

  @Test
  fun `version comparison handles sequential 1_xx release tags accurately`() {
    assertEquals("1.01", normalizeVersionTag("v1.01"))
    assertEquals("1.02", normalizeVersionTag("V1.02-debug"))

    assertTrue(isRemoteVersionNewer("1.01", "v1.02"))
    assertTrue(isRemoteVersionNewer("1.09", "v1.10"))
    assertTrue(isRemoteVersionNewer("1.0", "v1.01"))

    assertFalse(isRemoteVersionNewer("1.01", "v1.01"))
    assertFalse(isRemoteVersionNewer("1.05", "v1.04"))
    assertFalse(isRemoteVersionNewer("1.01", "latest"))
  }

  @Test
  fun `apk header validation accepts zip magic bytes and rejects invalid payloads`() {
    val validApk = java.io.File.createTempFile("valid_test", ".apk")
    val invalidHtml = java.io.File.createTempFile("invalid_test", ".apk")
    try {
      validApk.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
      invalidHtml.writeText("<html>not an apk</html>")
      assertTrue(com.example.data.update.AppUpdateManager.hasZipApkHeader(validApk))
      assertFalse(com.example.data.update.AppUpdateManager.hasZipApkHeader(invalidHtml))
    } finally {
      validApk.delete()
      invalidHtml.delete()
    }
  }

  @Test
  fun `apk compatibility check catches signing mismatch and version downgrades`() {
    val compatible =
      com.example.data.update.AppUpdateManager.checkPackageCompatibility(
        installedPackageName = "com.aistudio.plasmasky.tvxmpq",
        installedVersionCode = 101L,
        installedSignerDigests = setOf("abc123"),
        archivePackageName = "com.aistudio.plasmasky.tvxmpq",
        archiveVersionCode = 103L,
        archiveSignerDigests = setOf("abc123"),
      )
    assertEquals(com.example.data.update.ApkCompatibilityResult.Compatible, compatible)

    val signatureMismatch =
      com.example.data.update.AppUpdateManager.checkPackageCompatibility(
        installedPackageName = "com.aistudio.plasmasky.tvxmpq",
        installedVersionCode = 101L,
        installedSignerDigests = setOf("abc123"),
        archivePackageName = "com.aistudio.plasmasky.tvxmpq",
        archiveVersionCode = 103L,
        archiveSignerDigests = setOf("def456"),
      )
    assertTrue(
      signatureMismatch is com.example.data.update.ApkCompatibilityResult.Incompatible &&
        signatureMismatch.reason.contains("signing certificates", ignoreCase = true)
    )

    val downgrade =
      com.example.data.update.AppUpdateManager.checkPackageCompatibility(
        installedPackageName = "com.aistudio.plasmasky.tvxmpq",
        installedVersionCode = 105L,
        installedSignerDigests = setOf("abc123"),
        archivePackageName = "com.aistudio.plasmasky.tvxmpq",
        archiveVersionCode = 103L,
        archiveSignerDigests = setOf("abc123"),
      )
    assertTrue(
      downgrade is com.example.data.update.ApkCompatibilityResult.Incompatible &&
        downgrade.reason.contains("older than", ignoreCase = true)
    )
  }

  @Test
  fun `active weather alert reserves top banner clearance across all panel configurations`() {
    assertEquals(
      0f,
      com.example.ui.screens.computeAlertBannerReserveTopDp(
        hasActiveAlertsBanner = false,
        measuredBannerHeightDp = 44f,
        isCompact = false,
        stageHeightDp = 540f,
      ),
      0.001f,
    )

    val tvReserved =
      com.example.ui.screens.computeAlertBannerReserveTopDp(
        hasActiveAlertsBanner = true,
        measuredBannerHeightDp = 44f,
        isCompact = false,
        stageHeightDp = 540f,
      )
    assertEquals(50f, tvReserved, 0.001f)

    val compactFallback =
      com.example.ui.screens.computeAlertBannerReserveTopDp(
        hasActiveAlertsBanner = true,
        measuredBannerHeightDp = 0f,
        isCompact = true,
        stageHeightDp = 540f,
      )
    assertEquals(46f, compactFallback, 0.001f)
  }

  @Test
  fun `frame delta smoother dampens vsync jitter while preserving dropped frames and cadence shifts`() {
    val smoother = com.example.ui.components.FrameDeltaSmoother()
    val nominal = 16_666_667L
    assertEquals(nominal / 1_000_000_000.0, smoother.recordDeltaSeconds(nominal), 0.0001)

    // Small 2ms jitter should be dampened toward nominal 16.67ms rather than passed raw
    val jittered = smoother.recordDeltaSeconds(18_666_667L)
    assertTrue(jittered > 0.01667 && jittered < 0.0172)

    // Single 2x frame drop passes through immediately without corrupting nominal cadence
    val dropped = smoother.recordDeltaSeconds(33_333_333L)
    assertEquals(0.0333333, dropped, 0.0001)

    // Next normal frame resumes smooth ~16.7ms cadence instead of sticking near 33ms
    val resumed = smoother.recordDeltaSeconds(nominal)
    assertTrue(resumed < 0.0175)

    // Two consecutive 120Hz frames (8.33ms) re-lock smoothed cadence to 120Hz
    smoother.recordDeltaSeconds(8_333_333L)
    smoother.recordDeltaSeconds(8_333_333L)
    val locked120Hz = smoother.recordDeltaSeconds(8_333_333L)
    assertEquals(0.0083333, locked120Hz, 0.0001)
  }

  @Test
  fun `bottom bar face stepping wraps cleanly and hold timer doubles once on manual navigation`() {
    assertEquals(1, com.example.ui.components.computeTargetFaceIndex(0, step = 1, count = 4))
    assertEquals(0, com.example.ui.components.computeTargetFaceIndex(3, step = 1, count = 4))
    assertEquals(3, com.example.ui.components.computeTargetFaceIndex(0, step = -1, count = 4))
    assertEquals(1, com.example.ui.components.computeTargetFaceIndex(2, step = -1, count = 4))

    assertEquals(
      com.example.ui.components.FACE_HOLD_DURATION_MS,
      com.example.ui.components.computeFaceHoldDurationMs(doubleNextHold = false),
    )
    assertEquals(
      com.example.ui.components.FACE_HOLD_DURATION_MS * 2L,
      com.example.ui.components.computeFaceHoldDurationMs(doubleNextHold = true),
    )
  }

  @Test
  fun `selective open-meteo query omits disabled panels and keeps defaults at 8 hourly vars`() {
    val minimal =
      UserSettings(
        show7DayForecast = false,
        showBottomBarTemp24h = false,
        showBottomBarRainfall = false,
        showBottomBarRainChance = false,
        showBottomBarWind = false,
        showBottomBarFeelsLike = false,
        showBottomBarHumidityDew = false,
        showBottomBarUvIndex = false,
        showBottomBarAirQuality = false,
        showSevereWeatherAlerts = false,
      )
    assertEquals(null, com.example.data.repository.buildOpenMeteoHourlyParam(minimal))
    assertEquals(
      "temperature_2m_max,temperature_2m_min,sunrise,sunset",
      com.example.data.repository.buildOpenMeteoDailyParam(include7DayForecast = false),
    )
    assertEquals(
      1,
      com.example.data.repository.resolveOpenMeteoForecastDays(minimal, include7DayForecast = false),
    )

    val defaultHourly = com.example.data.repository.buildOpenMeteoHourlyParam(UserSettings())!!.split(",")
    assertEquals(8, defaultHourly.size)
    assertFalse(defaultHourly.contains("apparent_temperature"))
    assertFalse(defaultHourly.contains("relative_humidity_2m"))
    assertFalse(defaultHourly.contains("uv_index"))

    val rainfallOnly = minimal.copy(showBottomBarRainfall = true)
    assertEquals(
      "precipitation,weather_code",
      com.example.data.repository.buildOpenMeteoHourlyParam(rainfallOnly),
    )
    assertEquals(
      2,
      com.example.data.repository.resolveOpenMeteoForecastDays(rainfallOnly, include7DayForecast = false),
    )

    val rainChanceOnly = minimal.copy(showBottomBarRainChance = true)
    assertEquals(
      "precipitation_probability",
      com.example.data.repository.buildOpenMeteoHourlyParam(rainChanceOnly),
    )

    val optionalPanels =
      minimal.copy(
        showBottomBarFeelsLike = true,
        showBottomBarHumidityDew = true,
        showBottomBarUvIndex = true,
      )
    assertEquals(
      "apparent_temperature,relative_humidity_2m,dew_point_2m,uv_index",
      com.example.data.repository.buildOpenMeteoHourlyParam(optionalPanels),
    )

    val sevenDayEnabled = minimal.copy(show7DayForecast = true)
    assertEquals(
      8,
      com.example.data.repository.resolveOpenMeteoForecastDays(sevenDayEnabled, include7DayForecast = true),
    )
    assertTrue(
      com.example.data.repository.buildOpenMeteoDailyParam(include7DayForecast = true)
        .contains("precipitation_probability_max")
    )
  }

  @Test
  fun `city cache planner enforces 20m core cadence, 1h 7-day cadence, and immediate fetch on toggle-on`() {
    val allEnabled =
      UserSettings(
        showBottomBarFeelsLike = true,
        showBottomBarHumidityDew = true,
        showBottomBarUvIndex = true,
        showBottomBarAirQuality = true,
      )
    val t0 = 1_000_000_000L
    val dummySnapshot =
      com.example.data.model.WeatherSnapshot(
        locationName = "Mountain View",
        latitude = allEnabled.latitude,
        longitude = allEnabled.longitude,
        currentTemp = 68,
        feelsLikeTemp = 68,
        todayHighTemp = 72,
        todayLowTemp = 54,
        humidityPercent = 45,
        windSpeed = 8,
        windUnitLabel = "mph",
        tempUnit = allEnabled.temperatureUnit,
        currentCondition = WeatherCondition.SUNNY,
        hourlySlots = emptyList(),
        dailyForecasts = emptyList(),
        fetchedAtEpochMs = t0,
      )
    val warmEntry =
      com.example.data.repository.CityWeatherCacheEntry(
        snapshot = dummySnapshot,
        lastCoreFetchEpochMs = t0,
        last7DayFetchEpochMs = t0,
        includedTemp24h = true,
        includedPrecip12h = true,
        includedWind12h = true,
        includedAirQuality = true,
        includedSevereAlerts = true,
        has7DayData = true,
        includedPrecipAmount = true,
        includedFeelsLike12h = true,
        includedHumidityDew12h = true,
        includedUvIndex12h = true,
      )

    // Legacy cached entry missing hourly rainfall volumes triggers an immediate core refetch
    val legacyEntry = warmEntry.copy(includedPrecipAmount = false)
    val upgradedPlan =
      com.example.data.repository.planCityFetch(
        cachedEntry = legacyEntry,
        settings = allEnabled,
        trigger = com.example.data.repository.WeatherRefreshTrigger.AUTO_OR_CACHE,
        nowMs = t0 + 2 * 60_000L,
      )
    assertTrue(upgradedPlan.fetchCoreForecast)

    // Auto-rotate 2 minutes later hits cache with zero network calls
    val twoMinutesLater =
      com.example.data.repository.planCityFetch(
        cachedEntry = warmEntry,
        settings = allEnabled,
        trigger = com.example.data.repository.WeatherRefreshTrigger.AUTO_OR_CACHE,
        nowMs = t0 + 2 * 60_000L,
      )
    assertFalse(twoMinutesLater.needsNetworkCall)

    // Scheduled 20m tick refreshes core, AQI, alerts — skips 7-day until 1 hour passes
    val at20m =
      com.example.data.repository.planCityFetch(
        cachedEntry = warmEntry,
        settings = allEnabled,
        trigger = com.example.data.repository.WeatherRefreshTrigger.SCHEDULED_20M,
        nowMs = t0 + 20 * 60_000L,
      )
    assertTrue(at20m.fetchCoreForecast)
    assertTrue(at20m.fetchAirQuality)
    assertTrue(at20m.fetchAlerts)
    assertFalse(at20m.fetch7DayForecast)

    // Scheduled tick at 60m refreshes 7-day forecast too
    val at60m =
      com.example.data.repository.planCityFetch(
        cachedEntry = warmEntry,
        settings = allEnabled,
        trigger = com.example.data.repository.WeatherRefreshTrigger.SCHEDULED_20M,
        nowMs = t0 + 60 * 60_000L,
      )
    assertTrue(at60m.fetch7DayForecast)

    // Toggling Air Quality back ON when it wasn't previously fetched triggers an AQI-only fetch
    val withoutAqiEntry = warmEntry.copy(includedAirQuality = false)
    val aqiToggledOn =
      com.example.data.repository.planCityFetch(
        cachedEntry = withoutAqiEntry,
        settings = allEnabled,
        trigger = com.example.data.repository.WeatherRefreshTrigger.AUTO_OR_CACHE,
        nowMs = t0 + 5 * 60_000L,
      )
    assertFalse(aqiToggledOn.fetchCoreForecast)
    assertFalse(aqiToggledOn.fetch7DayForecast)
    assertFalse(aqiToggledOn.fetchAlerts)
    assertTrue(aqiToggledOn.fetchAirQuality)

    // Manual Refresh Weather forces everything currently enabled
    val manual =
      com.example.data.repository.planCityFetch(
        cachedEntry = warmEntry,
        settings = allEnabled,
        trigger = com.example.data.repository.WeatherRefreshTrigger.MANUAL_FULL,
        nowMs = t0 + 10_000L,
      )
    assertTrue(manual.fetchCoreForecast)
    assertTrue(manual.fetch7DayForecast)
    assertTrue(manual.fetchAirQuality)
    assertTrue(manual.fetchAlerts)
  }

  @Test
  fun `persisted per-city cache prunes removed cities, prefers active units, and round-trips via moshi`() {
    val seattle = SavedLocation("Seattle", "WA", "US", 47.6062, -122.3321)
    val denver = SavedLocation("Denver", "CO", "US", 39.7392, -104.9903)
    val removed = SavedLocation("Miami", "FL", "US", 25.7617, -80.1918)

    fun makeEntry(loc: SavedLocation, tempUnit: com.example.data.model.TemperatureUnit, ts: Long) =
      com.example.data.repository.CityWeatherCacheEntry(
        snapshot =
          com.example.data.model.WeatherSnapshot(
            locationName = loc.name,
            latitude = loc.latitude,
            longitude = loc.longitude,
            currentTemp = 60,
            feelsLikeTemp = 60,
            todayHighTemp = 65,
            todayLowTemp = 50,
            humidityPercent = 50,
            windSpeed = 5,
            windUnitLabel = "mph",
            tempUnit = tempUnit,
            currentCondition = WeatherCondition.SUNNY,
            hourlySlots = emptyList(),
            dailyForecasts = emptyList(),
            fetchedAtEpochMs = ts,
          ),
        lastCoreFetchEpochMs = ts,
        last7DayFetchEpochMs = ts,
        includedTemp24h = true,
        includedPrecip12h = true,
        includedWind12h = true,
        includedAirQuality = true,
        includedSevereAlerts = true,
        has7DayData = true,
      )

    val cache =
      mapOf(
        com.example.data.repository.CityCacheKey.from(
          seattle.latitude,
          seattle.longitude,
          com.example.data.model.TemperatureUnit.CELSIUS,
          WindSpeedUnit.MPH,
        ) to makeEntry(seattle, com.example.data.model.TemperatureUnit.CELSIUS, 2_000L),
        com.example.data.repository.CityCacheKey.from(
          seattle.latitude,
          seattle.longitude,
          com.example.data.model.TemperatureUnit.FAHRENHEIT,
          WindSpeedUnit.MPH,
        ) to makeEntry(seattle, com.example.data.model.TemperatureUnit.FAHRENHEIT, 1_000L),
        com.example.data.repository.CityCacheKey.from(
          denver.latitude,
          denver.longitude,
          com.example.data.model.TemperatureUnit.FAHRENHEIT,
          WindSpeedUnit.MPH,
        ) to makeEntry(denver, com.example.data.model.TemperatureUnit.FAHRENHEIT, 1_500L),
        com.example.data.repository.CityCacheKey.from(
          removed.latitude,
          removed.longitude,
          com.example.data.model.TemperatureUnit.FAHRENHEIT,
          WindSpeedUnit.MPH,
        ) to makeEntry(removed, com.example.data.model.TemperatureUnit.FAHRENHEIT, 3_000L),
      )

    val settings =
      UserSettings(
        cityName = seattle.name,
        latitude = seattle.latitude,
        longitude = seattle.longitude,
        temperatureUnit = com.example.data.model.TemperatureUnit.FAHRENHEIT,
        windSpeedUnit = WindSpeedUnit.MPH,
        savedLocations = listOf(seattle, denver),
      )

    val pruned =
      com.example.data.repository.buildPrunedPersistedCityCache(
        cache = cache,
        savedLocations = settings.savedLocations,
        activeSettings = settings,
      )

    assertEquals(2, pruned.size)
    assertFalse(pruned.any { it.snapshot.locationName == "Miami" })
    val seattleEntry = pruned.first { it.snapshot.locationName == "Seattle" }
    assertEquals(com.example.data.model.TemperatureUnit.FAHRENHEIT, seattleEntry.tempUnit)

    val moshi = com.squareup.moshi.Moshi.Builder().build()
    val listType =
      com.squareup.moshi.Types.newParameterizedType(
        List::class.java,
        com.example.data.model.PersistedCityWeatherEntry::class.java,
      )
    val adapter = moshi.adapter<List<com.example.data.model.PersistedCityWeatherEntry>>(listType)
    val decoded = adapter.fromJson(adapter.toJson(pruned))
    assertEquals(pruned, decoded)
  }

  @Test
  fun `system screensaver launcher builds exact fallback chain and google tv adb command`() {
    assertEquals(
      "adb shell settings put secure screensaver_components com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService",
      com.example.dream.ADB_SCREENSAVER_COMMAND,
    )
    assertEquals(
      "adb shell settings put secure screensaver_components com.google.android.apps.tv.dreamx/.service.Backdrop",
      com.example.dream.ADB_AMBIENT_MODE_COMMAND,
    )
    assertEquals(
      "com.android.tv.settings.device.display.daydream.DaydreamActivity",
      com.example.dream.ANDROID_TV_DAYDREAM_ACTIVITY,
    )
    assertEquals(
      "com.android.tv.settings",
      com.example.dream.ANDROID_TV_SETTINGS_PACKAGE,
    )
  }

  @Test
  fun `nws present weather parsing catches drizzle rain snow fog and storm`() {
    val dz = listOf(com.example.data.model.NwsPresentWeatherDto(rawString = "-DZ"))
    assertEquals(
      WeatherCondition.DRIZZLE,
      com.example.data.repository.parseNwsConditionOverride(dz, "Overcast", isDay = true),
    )
    assertEquals(
      WeatherCondition.RAINY,
      com.example.data.repository.parseNwsConditionOverride(
        listOf(com.example.data.model.NwsPresentWeatherDto(rawString = "-RA")),
        "Light Rain",
        isDay = true,
      ),
    )
    assertEquals(
      WeatherCondition.SNOWY,
      com.example.data.repository.parseNwsConditionOverride(
        listOf(com.example.data.model.NwsPresentWeatherDto(rawString = "-SN")),
        "Light Snow",
        isDay = false,
      ),
    )
    assertEquals(
      WeatherCondition.STORMY,
      com.example.data.repository.parseNwsConditionOverride(
        listOf(com.example.data.model.NwsPresentWeatherDto(rawString = "TSRA")),
        "Thunderstorm",
        isDay = true,
      ),
    )
    assertEquals(
      WeatherCondition.DRIZZLE,
      com.example.data.repository.parseNwsConditionOverride(null, "Light Drizzle and Mist", isDay = true),
    )
    assertEquals(
      WeatherCondition.FOGGY,
      com.example.data.repository.parseNwsConditionOverride(
        listOf(com.example.data.model.NwsPresentWeatherDto(rawString = "BR")),
        "Mist",
        isDay = true,
      ),
    )
  }

  @Test
  fun `live condition resolver prefers fresh nearby nws obs and cross-checks open-meteo precip`() {
    val nowMs = 1_700_000_000_000L
    // Fresh nearby NWS drizzle beats Open-Meteo cloudy code 3
    val fromNws =
      com.example.data.repository.resolveLiveCondition(
        openMeteoCode = 3,
        isDay = true,
        currentPrecipitationMm = 0.0,
        currentRainMm = 0.0,
        currentSnowfallCm = 0.0,
        nwsStationId = "KLAX",
        nwsCondition = WeatherCondition.DRIZZLE,
        nwsTimestampMs = nowMs - 15 * 60_000L,
        nwsDistanceKm = 12.0,
        nowMs = nowMs,
      )
    assertEquals(WeatherCondition.DRIZZLE, fromNws.condition)
    assertEquals("NWS KLAX", fromNws.sourceLabel)

    // Stale (>90m) or distant (>30km) NWS observation is ignored in favor of Open-Meteo precip cross-check
    val fromPrecipCrossCheck =
      com.example.data.repository.resolveLiveCondition(
        openMeteoCode = 3,
        isDay = true,
        currentPrecipitationMm = 0.2,
        currentRainMm = 0.2,
        currentSnowfallCm = 0.0,
        nwsStationId = "KOLD",
        nwsCondition = WeatherCondition.SUNNY,
        nwsTimestampMs = nowMs - 120 * 60_000L,
        nwsDistanceKm = 10.0,
        nowMs = nowMs,
      )
    assertEquals(WeatherCondition.DRIZZLE, fromPrecipCrossCheck.condition)
    assertEquals("Open-Meteo precip", fromPrecipCrossCheck.sourceLabel)

    val heavyRainUpgrade =
      com.example.data.repository.resolveLiveCondition(
        openMeteoCode = 3,
        isDay = false,
        currentPrecipitationMm = 0.8,
        currentRainMm = 0.8,
        currentSnowfallCm = 0.0,
        nwsStationId = null,
        nwsCondition = null,
        nwsTimestampMs = null,
        nwsDistanceKm = null,
        nowMs = nowMs,
      )
    assertEquals(WeatherCondition.RAINY, heavyRainUpgrade.condition)

    val snowUpgrade =
      com.example.data.repository.resolveLiveCondition(
        openMeteoCode = 3,
        isDay = false,
        currentPrecipitationMm = 0.4,
        currentRainMm = 0.0,
        currentSnowfallCm = 0.3,
        nwsStationId = null,
        nwsCondition = null,
        nwsTimestampMs = null,
        nwsDistanceKm = null,
        nowMs = nowMs,
      )
    assertEquals(WeatherCondition.SNOWY, snowUpgrade.condition)
  }

  @Test
  fun `saved location matching distinguishes nearby street addresses while preserving city matching`() {
    val addrA =
      SavedLocation(
        name = "Castaic",
        admin1 = "California",
        country = "United States",
        latitude = 34.4889,
        longitude = -118.6229,
        addressLine = "123 Corsica Place, Castaic, California 91384",
      )
    assertTrue(addrA.hasStreetAddress)
    assertTrue(addrA.matches(34.4890, -118.6230))
    assertFalse(addrA.matches(34.4920, -118.6229)) // ~340m away -> distinct pin

    val legacyCity =
      SavedLocation(
        name = "Castaic",
        admin1 = "California",
        country = "United States",
        latitude = 34.4889,
        longitude = -118.6229,
      )
    assertFalse(legacyCity.hasStreetAddress)
    assertTrue(legacyCity.matches(34.4920, -118.6229)) // legacy wider tolerance preserved
  }

  @Test
  fun `nominatim formatter extracts city name and compact street address`() {
    val dto =
      com.example.data.model.NominatimResultDto(
        lat = "34.4889",
        lon = "-118.6229",
        address =
          com.example.data.model.NominatimAddressDto(
            houseNumber = "28300",
            road = "Corsica Place",
            town = "Castaic",
            state = "California",
            postcode = "91384",
            country = "United States",
          ),
      )
    val parsed = com.example.data.repository.formatNominatimResult(dto)
    assertEquals("Castaic", parsed?.name)
    assertEquals("28300 Corsica Place, Castaic, California 91384", parsed?.addressLine)
    assertTrue(parsed?.isAddressMatch == true)

    // Unincorporated community stored in suburb instead of town/city must NOT fall back to county ("Los Angeles")
    val suburbDto =
      com.example.data.model.NominatimResultDto(
        lat = "34.4889",
        lon = "-118.6229",
        name = "Corsica Place",
        displayName = "Corsica Place, Castaic, Los Angeles County, California, 91384, United States",
        address =
          com.example.data.model.NominatimAddressDto(
            road = "Corsica Place",
            suburb = "Castaic",
            county = "Los Angeles County",
            state = "California",
            postcode = "91384",
            country = "United States",
          ),
      )
    val suburbParsed = com.example.data.repository.formatNominatimResult(suburbDto)
    assertEquals("Castaic", suburbParsed?.name)
    assertEquals("Corsica Place, Castaic, California 91384", suburbParsed?.addressLine)

    // Unincorporated community present only in display_name (before county) must still win over county
    val displayFallbackDto =
      com.example.data.model.NominatimResultDto(
        lat = "34.4889",
        lon = "-118.6229",
        name = "Corsica Place",
        displayName = "Corsica Place, Castaic, Los Angeles County, California, 91384, United States",
        address =
          com.example.data.model.NominatimAddressDto(
            road = "Corsica Place",
            county = "Los Angeles County",
            state = "California",
            postcode = "91384",
            country = "United States",
          ),
      )
    val displayParsed = com.example.data.repository.formatNominatimResult(displayFallbackDto)
    assertEquals("Castaic", displayParsed?.name)
    assertEquals("Corsica Place, Castaic, California 91384", displayParsed?.addressLine)
  }

  @Test
  fun `formatPhotonResult parses GeoJSON coords prefers community over county and handles invalid items`() {
    // Street address with house number + unincorporated community in district/locality over Los Angeles County
    val streetFeature =
      com.example.data.model.PhotonFeatureDto(
        geometry = com.example.data.model.PhotonGeometryDto(coordinates = listOf(-118.6229, 34.4889)),
        properties =
          com.example.data.model.PhotonPropertiesDto(
            name = "Corsica Place",
            houseNumber = "28300",
            street = "Corsica Place",
            district = "Castaic",
            county = "Los Angeles County",
            state = "California",
            postcode = "91384",
            country = "United States",
            type = "house",
          ),
      )
    val streetParsed = com.example.data.repository.formatPhotonResult(streetFeature)
    assertEquals("Castaic", streetParsed?.name)
    assertEquals("28300 Corsica Place, Castaic, California 91384", streetParsed?.addressLine)
    assertEquals(true, streetParsed?.isAddressMatch)
    assertEquals(34.4889, streetParsed!!.latitude, 0.0001)
    assertEquals(-118.6229, streetParsed.longitude, 0.0001)

    // Place entry (city) keeps addressLine null and isAddressMatch false
    val cityFeature =
      com.example.data.model.PhotonFeatureDto(
        geometry = com.example.data.model.PhotonGeometryDto(coordinates = listOf(-118.5426, 34.3917)),
        properties =
          com.example.data.model.PhotonPropertiesDto(
            name = "Santa Clarita",
            county = "Los Angeles County",
            state = "California",
            country = "United States",
            type = "city",
          ),
      )
    val cityParsed = com.example.data.repository.formatPhotonResult(cityFeature)
    assertEquals("Santa Clarita", cityParsed?.name)
    assertEquals(null, cityParsed?.addressLine)
    assertEquals(false, cityParsed?.isAddressMatch)

    // Missing coordinates or properties returns null
    val noCoords =
      com.example.data.model.PhotonFeatureDto(
        geometry = com.example.data.model.PhotonGeometryDto(coordinates = listOf(-118.5)),
        properties = com.example.data.model.PhotonPropertiesDto(name = "Incomplete", type = "city"),
      )
    val noProps =
      com.example.data.model.PhotonFeatureDto(
        geometry = com.example.data.model.PhotonGeometryDto(coordinates = listOf(-118.5, 34.4)),
        properties = null,
      )
    assertEquals(null, com.example.data.repository.formatPhotonResult(noCoords))
    assertEquals(null, com.example.data.repository.formatPhotonResult(noProps))
  }

  @Test
  fun `formatSearchSuggestionLines puts street first and keeps cities single line`() {
    val streetMatch =
      com.example.data.model.CitySearchResult(
        name = "Santa Clarita",
        admin1 = "California",
        country = "United States",
        latitude = 34.434,
        longitude = -118.556,
        addressLine = "Decoro Drive, Santa Clarita, California 91350",
        isAddressMatch = true,
      )
    assertEquals(
      "Decoro Drive" to "Santa Clarita, California 91350",
      com.example.data.repository.formatSearchSuggestionLines(streetMatch),
    )

    val bareStreetMatch =
      streetMatch.copy(addressLine = "Declaration Road")
    assertEquals(
      "Declaration Road" to "Santa Clarita, California, United States",
      com.example.data.repository.formatSearchSuggestionLines(bareStreetMatch),
    )

    val cityMatch =
      com.example.data.model.CitySearchResult(
        name = "Val Verde",
        admin1 = "California",
        country = "United States",
        latitude = 34.445,
        longitude = -118.659,
        addressLine = null,
        isAddressMatch = false,
      )
    assertEquals(
      "Val Verde, California, United States" to null,
      com.example.data.repository.formatSearchSuggestionLines(cityMatch),
    )
  }

  @Test
  fun `iso timestamp parser and observation summary work reliably`() {
    val ts = com.example.data.repository.parseIsoTimestampEpochMs("2026-12-30T08:00:00+00:00")
    assertTrue(ts != null)
    val tsFrac = com.example.data.repository.parseIsoTimestampEpochMs("2026-12-30T08:00:00.123Z")
    assertEquals(ts, tsFrac)
    assertEquals(
      "Live: NWS KVNY · 8m ago",
      com.example.data.repository.formatLiveObservationSummary("NWS KVNY", ts, nowMs = ts!! + 8 * 60_000L),
    )
  }

  @Test
  fun `precipitation timeline groups contiguous intensity bands formats units and places solar markers`() {
    val slots =
      listOf(
        com.example.data.model.HourlyMetricSlot(5, 0, precipProbability = 60, windSpeed = 5, precipAmountMm = 0.6),
        com.example.data.model.HourlyMetricSlot(6, 0, precipProbability = 70, windSpeed = 5, precipAmountMm = 0.7),
        com.example.data.model.HourlyMetricSlot(7, 0, precipProbability = 90, windSpeed = 8, precipAmountMm = 3.0),
        com.example.data.model.HourlyMetricSlot(8, 0, precipProbability = 85, windSpeed = 9, precipAmountMm = 2.8),
        com.example.data.model.HourlyMetricSlot(9, 0, precipProbability = 5, windSpeed = 4, precipAmountMm = 0.0),
        com.example.data.model.HourlyMetricSlot(10, 0, precipProbability = 0, windSpeed = 4, precipAmountMm = 0.0),
      )
    val segments = com.example.ui.components.buildPrecipTimelineSegments(slots)
    assertEquals(3, segments.size)
    assertEquals(com.example.ui.components.PrecipIntensityBucket.LIGHT, segments[0].bucket)
    assertEquals(2, segments[0].spanHours)
    assertEquals(1.3, segments[0].totalAmountMm, 0.001)
    assertEquals(com.example.ui.components.PrecipIntensityBucket.MODERATE, segments[1].bucket)
    assertEquals(5.8, segments[1].totalAmountMm, 0.001)
    assertEquals(com.example.ui.components.PrecipIntensityBucket.DRY, segments[2].bucket)

    assertEquals("0.05 in", com.example.ui.components.formatPrecipAmount(1.27, useInches = true))
    assertEquals("0.2 in", com.example.ui.components.formatPrecipAmount(5.08, useInches = true))
    assertEquals("1.3 mm", com.example.ui.components.formatPrecipAmount(1.3, useInches = false))

    val markers =
      com.example.ui.components.computeSolarTimelineMarkers(
        slots = slots,
        sunriseHour24 = 7,
        sunriseMinute = 1,
        sunsetHour24 = 16,
        sunsetMinute = 53,
        use24Hour = false,
      )
    assertEquals(1, markers.size)
    assertTrue(markers[0].isSunrise)
    assertEquals("7:01", markers[0].label)
    assertTrue(markers[0].fraction > 0.30f && markers[0].fraction < 0.38f)

    // High % probability with 0.0 mm rainfall stays DRY (no % chance bar clutter)
    val dryWithChance =
      listOf(
        com.example.data.model.HourlyMetricSlot(5, 0, precipProbability = 65, windSpeed = 5, precipAmountMm = 0.0),
        com.example.data.model.HourlyMetricSlot(6, 0, precipProbability = 40, windSpeed = 5, precipAmountMm = 0.02),
      )
    val drySegments = com.example.ui.components.buildPrecipTimelineSegments(dryWithChance)
    assertEquals(1, drySegments.size)
    assertEquals(com.example.ui.components.PrecipIntensityBucket.DRY, drySegments[0].bucket)
    assertEquals(0f, com.example.ui.components.segmentHeightFraction(com.example.ui.components.PrecipIntensityBucket.DRY), 0.001f)
    assertEquals(0.34f, com.example.ui.components.segmentHeightFraction(com.example.ui.components.PrecipIntensityBucket.LIGHT), 0.001f)
    assertEquals(0.67f, com.example.ui.components.segmentHeightFraction(com.example.ui.components.PrecipIntensityBucket.MODERATE), 0.001f)
    assertEquals(1f, com.example.ui.components.segmentHeightFraction(com.example.ui.components.PrecipIntensityBucket.HEAVY), 0.001f)
  }

  @Test
  fun `screensaver timeout presets format cleanly and build valid adb commands`() {
    assertEquals(
      listOf("1m", "2m", "5m", "10m", "15m", "30m", "1 hr"),
      com.example.dream.SCREENSAVER_TIMEOUT_PRESETS.map { it.shortLabel },
    )
    assertEquals("5 min", com.example.dream.formatScreensaverTimeoutLabel(300_000L))
    assertEquals("1 hr", com.example.dream.formatScreensaverTimeoutLabel(3_600_000L))
    assertEquals("7 min", com.example.dream.formatScreensaverTimeoutLabel(420_000L))
    assertEquals("30 sec", com.example.dream.formatScreensaverTimeoutLabel(30_000L))
    assertEquals("Unknown", com.example.dream.formatScreensaverTimeoutLabel(null))
    assertEquals("Unknown", com.example.dream.formatScreensaverTimeoutLabel(0L))
    assertEquals(
      "adb shell settings put system screen_off_timeout 300000",
      com.example.dream.buildScreensaverTimeoutAdbCommand(300_000L),
    )
    assertEquals(
      "adb shell pm grant com.aistudio.plasmasky.tvxmpq android.permission.WRITE_SECURE_SETTINGS",
      com.example.dream.ADB_GRANT_SECURE_SETTINGS_COMMAND,
    )
    assertEquals(
      "adb shell appops set com.aistudio.plasmasky.tvxmpq WRITE_SETTINGS allow",
      com.example.dream.ADB_GRANT_WRITE_SETTINGS_COMMAND,
    )
  }
}
