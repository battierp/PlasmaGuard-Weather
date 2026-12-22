package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.WeatherSnapshot
import com.example.data.model.formatSunTimeLabel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

internal enum class HeroDetailCubeFace(val label: String) {
  HUMIDITY_WIND("Humidity & Wind"),
  LOW_HIGH("Low & High"),
  SUNRISE_SUNSET("Sunrise & Sunset"),
}

// 9,200ms hold + 800ms 3D roll = 10,000ms (10 seconds) per face
internal const val HERO_DETAIL_HOLD_DURATION_MS = 9_200L
internal const val HERO_DETAIL_ROLL_DURATION_MS = 800
private val HeroDetailCubeRollEasing = CubicBezierEasing(0.32f, 0.0f, 0.22f, 1.0f)

@Composable
internal fun RotatingHeroDetailsCube(
  snapshot: WeatherSnapshot,
  use24Hour: Boolean,
  plasma: PlasmaShieldState,
  detailsStyle: TextStyle,
  detailIconDp: Dp,
  itemGapDp: Dp,
  modifier: Modifier = Modifier,
) {
  val faces = HeroDetailCubeFace.entries
  var currentFaceIndex by remember { mutableIntStateOf(0) }
  var nextFaceIndex by remember { mutableIntStateOf(1) }
  var isAnimating by remember { mutableStateOf(false) }
  val rollProgress = remember { Animatable(0f) }

  // Runs independently on a fixed 10-second cadence; intentionally unaffected by D-Pad input.
  LaunchedEffect(Unit) {
    rollProgress.snapTo(0f)
    Snapshot.withMutableSnapshot {
      isAnimating = false
      currentFaceIndex = 0
      nextFaceIndex = 1
    }
    while (true) {
      delay(HERO_DETAIL_HOLD_DURATION_MS)
      val upcoming = (currentFaceIndex + 1) % faces.size
      rollProgress.snapTo(0f)
      Snapshot.withMutableSnapshot {
        nextFaceIndex = upcoming
        isAnimating = true
      }
      rollProgress.animateTo(
        targetValue = 1f,
        animationSpec =
          tween(
            durationMillis = HERO_DETAIL_ROLL_DURATION_MS,
            easing = HeroDetailCubeRollEasing,
          ),
      )
      Snapshot.withMutableSnapshot {
        currentFaceIndex = upcoming
        nextFaceIndex = (upcoming + 1) % faces.size
        isAnimating = false
      }
      rollProgress.snapTo(0f)
    }
  }

  val currentFace = faces[currentFaceIndex.coerceIn(0, faces.lastIndex)]
  val nextFace = faces[nextFaceIndex.coerceIn(0, faces.lastIndex)]

  val humidityString = "${snapshot.humidityPercent}%"
  val windString = "${snapshot.windSpeed} ${snapshot.windUnitLabel}"
  val dailyRangeString = "Low ${snapshot.todayLowTemp}° · High ${snapshot.todayHighTemp}°"
  val sunriseString = formatSunTimeLabel(snapshot.sunriseHour24, snapshot.sunriseMinute, use24Hour)
  val sunsetString = formatSunTimeLabel(snapshot.sunsetHour24, snapshot.sunsetMinute, use24Hour)

  Box(
    modifier =
      modifier
        .width(IntrinsicSize.Max)
        .height(IntrinsicSize.Max)
        .semantics { stateDescription = currentFace.label }
        .testTag("hero_details_cube"),
    contentAlignment = Alignment.Center,
  ) {
    faces.forEach { face ->
      val isCurrent = face == currentFace
      val isNext = face == nextFace && face != currentFace
      key(face) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .zIndex(
                when {
                  isCurrent -> 2f
                  isNext -> 1f
                  else -> 0f
                }
              )
              .graphicsLayer {
                compositingStrategy =
                  if (isCurrent || isNext) CompositingStrategy.Offscreen
                  else CompositingStrategy.Auto
                val h = size.height
                if (!isAnimating || h <= 0f) {
                  transformOrigin = TransformOrigin.Center
                  translationY = 0f
                  rotationX = 0f
                  scaleX = 1f
                  scaleY = 1f
                  alpha =
                    when {
                      isCurrent -> 1f
                      isNext -> 0.01f
                      else -> 0f
                    }
                } else if (isCurrent) {
                  val p = rollProgress.value.coerceIn(0f, 1f)
                  val alphaRad = p * (PI.toFloat() / 2f)
                  val seamY = (h / 2f) * (1f - cos(alphaRad) + sin(alphaRad))
                  val protrude = (cos(alphaRad) + sin(alphaRad) - 1f).coerceAtLeast(0f)
                  val depthScale = 1f + 0.03f * protrude
                  transformOrigin = TransformOrigin(0.5f, 0f)
                  translationY = seamY
                  rotationX = -p * 90f
                  scaleX = depthScale
                  scaleY = depthScale
                  cameraDistance = 20f * density
                  alpha = if (p >= 0.995f) 0f else 1f
                } else if (isNext) {
                  val p = rollProgress.value.coerceIn(0f, 1f)
                  val alphaRad = p * (PI.toFloat() / 2f)
                  val seamY = (h / 2f) * (1f - cos(alphaRad) + sin(alphaRad))
                  val protrude = (cos(alphaRad) + sin(alphaRad) - 1f).coerceAtLeast(0f)
                  val depthScale = 1f + 0.03f * protrude
                  transformOrigin = TransformOrigin(0.5f, 1f)
                  translationY = seamY - h
                  rotationX = (1f - p) * 90f
                  scaleX = depthScale
                  scaleY = depthScale
                  cameraDistance = 20f * density
                  alpha = 1f
                } else {
                  alpha = 0f
                }
              }
              .drawWithContent {
                drawContent()
                if (isAnimating && (isCurrent || isNext)) {
                  val p = rollProgress.value.coerceIn(0f, 1f)
                  val alphaRad = p * (PI.toFloat() / 2f)
                  val shadeAlpha =
                    if (isCurrent) (0.95f * sin(alphaRad)).coerceIn(0f, 1f)
                    else (0.95f * cos(alphaRad)).coerceIn(0f, 1f)
                  if (shadeAlpha > 0.005f) {
                    drawRect(Color.Black.copy(alpha = shadeAlpha))
                  }
                }
              }
              .background(Color.Black)
              .padding(horizontal = 8.dp, vertical = 3.dp),
          contentAlignment = Alignment.Center,
        ) {
          val inlineGap = (itemGapDp.value * 0.30f).coerceAtLeast(4f).dp
          when (face) {
            HeroDetailCubeFace.HUMIDITY_WIND -> {
              Row(
                horizontalArrangement = Arrangement.spacedBy(itemGapDp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("humidity_wind_row"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(inlineGap),
                ) {
                  Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_water_drop),
                    contentDescription = "Humidity",
                    tint = plasma.secondaryAccent,
                    modifier = Modifier.size(detailIconDp),
                  )
                  Text(
                    text = humidityString,
                    style = detailsStyle,
                    color = plasma.secondaryTextColor,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(inlineGap),
                ) {
                  Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_air),
                    contentDescription = "Wind speed",
                    tint = plasma.secondaryAccent,
                    modifier = Modifier.size(detailIconDp),
                  )
                  Text(
                    text = windString,
                    style = detailsStyle,
                    color = plasma.secondaryTextColor,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }

            HeroDetailCubeFace.LOW_HIGH -> {
              Text(
                text = dailyRangeString,
                style = detailsStyle.copy(fontWeight = FontWeight.Medium),
                color = plasma.primaryTextColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("daily_range_text"),
              )
            }

            HeroDetailCubeFace.SUNRISE_SUNSET -> {
              Row(
                horizontalArrangement = Arrangement.spacedBy(itemGapDp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(inlineGap),
                ) {
                  SunriseSunGlyph(
                    accent = plasma.primaryAccent,
                    size = detailIconDp,
                  )
                  Text(
                    text = sunriseString,
                    style = detailsStyle,
                    color = plasma.secondaryTextColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("sunrise_time_text"),
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(inlineGap),
                ) {
                  SunsetMoonGlyph(
                    accent = plasma.secondaryAccent,
                    size = detailIconDp,
                  )
                  Text(
                    text = sunsetString,
                    style = detailsStyle,
                    color = plasma.secondaryTextColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("sunset_time_text"),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
