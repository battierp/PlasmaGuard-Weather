package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HourlyMetricSlot
import com.example.data.model.PrecipitationUnit
import com.example.data.model.WeatherSnapshot
import com.example.ui.screens.AutoShrinkSingleLineText
import com.example.ui.theme.SoftFrostText
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale
import kotlin.math.roundToInt

enum class PrecipIntensityBucket {
  DRY,
  LIGHT,
  MODERATE,
  HEAVY,
}

data class PrecipTimelineSegment(
  val startIndex: Int,
  val endIndexExclusive: Int,
  val bucket: PrecipIntensityBucket,
  val totalAmountMm: Double,
  val peakProbability: Int,
  val isSnow: Boolean,
) {
  val spanHours: Int
    get() = (endIndexExclusive - startIndex).coerceAtLeast(1)

  fun titleLabel(): String =
    when (bucket) {
      PrecipIntensityBucket.DRY -> "Dry"
      PrecipIntensityBucket.LIGHT -> if (isSnow) "Light Snow" else "Light Rain"
      PrecipIntensityBucket.MODERATE -> if (isSnow) "Snow" else "Rain"
      PrecipIntensityBucket.HEAVY -> if (isSnow) "Heavy Snow" else "Heavy"
    }
}

data class SolarTimelineMarker(
  val fraction: Float,
  val isSunrise: Boolean,
  val label: String,
)

fun classifyPrecipIntensity(amountMm: Double): PrecipIntensityBucket =
  when {
    amountMm >= 7.6 -> PrecipIntensityBucket.HEAVY
    amountMm >= 2.5 -> PrecipIntensityBucket.MODERATE
    amountMm >= 0.05 -> PrecipIntensityBucket.LIGHT
    else -> PrecipIntensityBucket.DRY
  }

fun buildPrecipTimelineSegments(slots: List<HourlyMetricSlot>): List<PrecipTimelineSegment> {
  if (slots.isEmpty()) return emptyList()
  val segments = mutableListOf<PrecipTimelineSegment>()
  var startIdx = 0
  var activeBucket = classifyPrecipIntensity(slots[0].precipAmountMm)
  var activeSnow = slots[0].isSnow
  var sumMm = slots[0].precipAmountMm.coerceAtLeast(0.0)
  var peakProb = slots[0].precipProbability.coerceIn(0, 100)

  for (i in 1 until slots.size) {
    val slot = slots[i]
    val bucket = classifyPrecipIntensity(slot.precipAmountMm)
    val sameGroup =
      bucket == activeBucket &&
        (bucket == PrecipIntensityBucket.DRY || slot.isSnow == activeSnow)
    if (sameGroup) {
      sumMm += slot.precipAmountMm.coerceAtLeast(0.0)
      peakProb = maxOf(peakProb, slot.precipProbability.coerceIn(0, 100))
    } else {
      segments +=
        PrecipTimelineSegment(
          startIndex = startIdx,
          endIndexExclusive = i,
          bucket = activeBucket,
          totalAmountMm = sumMm,
          peakProbability = peakProb,
          isSnow = activeSnow,
        )
      startIdx = i
      activeBucket = bucket
      activeSnow = slot.isSnow
      sumMm = slot.precipAmountMm.coerceAtLeast(0.0)
      peakProb = slot.precipProbability.coerceIn(0, 100)
    }
  }
  segments +=
    PrecipTimelineSegment(
      startIndex = startIdx,
      endIndexExclusive = slots.size,
      bucket = activeBucket,
      totalAmountMm = sumMm,
      peakProbability = peakProb,
      isSnow = activeSnow,
    )
  return segments
}

fun formatPrecipAmount(amountMm: Double, useInches: Boolean): String {
  val safeMm = amountMm.coerceAtLeast(0.0)
  return if (useInches) {
    val inches = safeMm / 25.4
    when {
      inches < 0.005 -> "<0.01 in"
      inches < 0.095 -> String.format(Locale.US, "%.2f in", inches)
      else -> String.format(Locale.US, "%.1f in", inches)
    }
  } else {
    when {
      safeMm < 0.05 -> "<0.1 mm"
      safeMm < 9.95 -> String.format(Locale.US, "%.1f mm", safeMm)
      else -> String.format(Locale.US, "%.0f mm", safeMm)
    }
  }
}

fun formatSolarMarkerTime(hour24: Int, minute: Int, use24Hour: Boolean): String =
  if (use24Hour) {
    String.format(Locale.US, "%02d:%02d", hour24, minute)
  } else {
    val h12 =
      when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
      }
    String.format(Locale.US, "%d:%02d", h12, minute)
  }

fun formatAxisHourLabel(hour24: Int, use24Hour: Boolean): String =
  if (use24Hour) {
    String.format(Locale.US, "%02d:00", hour24)
  } else {
    val h12 =
      when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
      }
    val suffix = if (hour24 < 12) "am" else "pm"
    "$h12$suffix"
  }

fun computeSolarTimelineMarkers(
  slots: List<HourlyMetricSlot>,
  sunriseHour24: Int?,
  sunriseMinute: Int?,
  sunsetHour24: Int?,
  sunsetMinute: Int?,
  use24Hour: Boolean,
): List<SolarTimelineMarker> {
  if (slots.isEmpty()) return emptyList()
  val startMinOfDay = slots.first().hour24 * 60 + slots.first().minute
  val windowMinutes = slots.size * 60
  val markers = mutableListOf<SolarTimelineMarker>()

  fun tryAdd(hour: Int?, minute: Int?, isSunrise: Boolean) {
    if (hour == null || minute == null) return
    val eventMin = hour * 60 + minute
    val deltaMin = (eventMin - startMinOfDay).mod(24 * 60)
    if (deltaMin in 0..windowMinutes) {
      markers +=
        SolarTimelineMarker(
          fraction = (deltaMin.toFloat() / windowMinutes.toFloat()).coerceIn(0f, 1f),
          isSunrise = isSunrise,
          label = formatSolarMarkerTime(hour, minute, use24Hour),
        )
    }
  }

  tryAdd(sunriseHour24, sunriseMinute, isSunrise = true)
  tryAdd(sunsetHour24, sunsetMinute, isSunrise = false)
  return markers.sortedBy { it.fraction }
}

fun segmentHeightFraction(bucket: PrecipIntensityBucket): Float =
  when (bucket) {
    PrecipIntensityBucket.DRY -> 0f
    PrecipIntensityBucket.LIGHT -> 0.34f
    PrecipIntensityBucket.MODERATE -> 0.67f
    PrecipIntensityBucket.HEAVY -> 1f
  }

private fun segmentFillColor(bucket: PrecipIntensityBucket, isSnow: Boolean): Color =
  if (isSnow) {
    when (bucket) {
      PrecipIntensityBucket.DRY -> Color(0xFF14181F).copy(alpha = 0.72f)
      PrecipIntensityBucket.LIGHT -> Color(0xFF8FB3D9).copy(alpha = 0.42f)
      PrecipIntensityBucket.MODERATE -> Color(0xFFB4D2F0).copy(alpha = 0.56f)
      PrecipIntensityBucket.HEAVY -> Color(0xFFD6E7FA).copy(alpha = 0.70f)
    }
  } else {
    when (bucket) {
      PrecipIntensityBucket.DRY -> Color(0xFF14181F).copy(alpha = 0.72f)
      PrecipIntensityBucket.LIGHT -> Color(0xFF6DA6E8).copy(alpha = 0.50f)
      PrecipIntensityBucket.MODERATE -> Color(0xFF3E7BD0).copy(alpha = 0.66f)
      PrecipIntensityBucket.HEAVY -> Color(0xFF288CE0).copy(alpha = 0.80f)
    }
  }

private fun segmentCapColor(bucket: PrecipIntensityBucket, isSnow: Boolean): Color =
  if (isSnow) {
    when (bucket) {
      PrecipIntensityBucket.DRY -> Color.Transparent
      PrecipIntensityBucket.LIGHT -> Color(0xFFC6DFF7).copy(alpha = 0.85f)
      PrecipIntensityBucket.MODERATE -> Color(0xFFD9ECFC).copy(alpha = 0.90f)
      PrecipIntensityBucket.HEAVY -> Color(0xFFEFF6FF).copy(alpha = 0.92f)
    }
  } else {
    when (bucket) {
      PrecipIntensityBucket.DRY -> Color.Transparent
      PrecipIntensityBucket.LIGHT -> Color(0xFF9AC6F7).copy(alpha = 0.86f)
      PrecipIntensityBucket.MODERATE -> Color(0xFF7CB4FA).copy(alpha = 0.90f)
      PrecipIntensityBucket.HEAVY -> Color(0xFF68C2FF).copy(alpha = 0.95f)
    }
  }

@Composable
internal fun PrecipitationTimelinePanel(
  slots: List<HourlyMetricSlot>,
  snapshot: WeatherSnapshot,
  precipitationUnit: PrecipitationUnit = PrecipitationUnit.INCHES,
  use24Hour: Boolean,
  plasma: PlasmaShieldState,
  isCompact: Boolean,
  isShortHeight: Boolean,
  expandHeight: Boolean,
  modifier: Modifier = Modifier,
) {
  val useInches = precipitationUnit == PrecipitationUnit.INCHES
  val segments = remember(slots) { buildPrecipTimelineSegments(slots) }
  val allDry = remember(segments) { segments.all { it.bucket == PrecipIntensityBucket.DRY } }
  val solarMarkers =
    remember(slots, snapshot.sunriseHour24, snapshot.sunriseMinute, snapshot.sunsetHour24, snapshot.sunsetMinute, use24Hour) {
      computeSolarTimelineMarkers(
        slots = slots,
        sunriseHour24 = snapshot.sunriseHour24,
        sunriseMinute = snapshot.sunriseMinute,
        sunsetHour24 = snapshot.sunsetHour24,
        sunsetMinute = snapshot.sunsetMinute,
        use24Hour = use24Hour,
      )
    }

  val totalHours = slots.size.coerceAtLeast(1)
  val barHeightDp =
    when {
      isCompact -> 46.dp
      isShortHeight -> 48.dp
      else -> 58.dp
    }
  val titleFontSp = if (isCompact || isShortHeight) 11.sp else 13.sp
  val amountFontSp = if (isCompact || isShortHeight) 12.sp else 14.sp
  val tickFontSp = if (isCompact || isShortHeight) 10.sp else 12.sp
  val barShape = RoundedCornerShape(10.dp)

  val cardCompact = isCompact || isShortHeight
  val unclippedLineHeightStyle =
    LineHeightStyle(
      alignment = LineHeightStyle.Alignment.Center,
      trim = LineHeightStyle.Trim.None,
    )

  Box(
    modifier = modifier.background(Color.Black).testTag("precip_timeline_panel"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .then(if (expandHeight) Modifier.fillMaxSize() else Modifier)
          .padding(
            start = 8.dp,
            end = 8.dp,
            top = if (cardCompact) 4.dp else 8.dp,
            bottom = if (cardCompact) 6.dp else 10.dp,
          ),
      verticalArrangement =
        Arrangement.spacedBy(if (isShortHeight) 4.dp else 6.dp, Alignment.CenterVertically),
    ) {
      // Centered header matching every other bottom forecast cube face
      Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      ) {
        AutoShrinkSingleLineText(
          text =
            HourlyCubeFace.RAINFALL_12H.headerTitle(
              tempUnit = snapshot.tempUnit,
              windUnitLabel = snapshot.windUnitLabel,
              precipitationUnit = precipitationUnit,
            ),
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontSize = if (cardCompact) 15.sp else 18.sp,
              lineHeight = if (cardCompact) 20.sp else 24.sp,
              lineHeightStyle = unclippedLineHeightStyle,
            ),
          color = plasma.primaryTextColor,
          minFontSize = 11.sp,
          textAlign = TextAlign.Center,
          modifier =
            Modifier.align(Alignment.Center)
              .fillMaxWidth()
              .padding(horizontal = if (!allDry) 84.dp else 42.dp),
        )
        if (!allDry) {
          val totalPrecipMm = segments.sumOf { it.totalAmountMm }
          Text(
            text = "Total ${formatPrecipAmount(totalPrecipMm, useInches)}",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontSize = if (cardCompact) 10.sp else 12.sp,
                fontWeight = FontWeight.Medium,
              ),
            color = plasma.primaryAccent.copy(alpha = 0.90f),
            maxLines = 1,
            modifier = Modifier.align(Alignment.CenterEnd),
          )
        }
      }

      BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
      ) {
        val trackWidthDp = maxWidth
        val density = LocalDensity.current

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.Center,
        ) {
          // Contiguous banded rainfall ribbon
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(barHeightDp)
            .clip(barShape)
            .background(Color(0xFF0E1218))
            .border(1.dp, Color.White.copy(alpha = 0.10f), barShape),
      ) {
        if (!allDry) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val guideColor = Color.White.copy(alpha = 0.06f)
            val strokePx = 1.dp.toPx()
            listOf(
              segmentHeightFraction(PrecipIntensityBucket.LIGHT),
              segmentHeightFraction(PrecipIntensityBucket.MODERATE),
            ).forEach { frac ->
              val y = size.height * (1f - frac)
              drawLine(
                color = guideColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx,
              )
            }
          }
        }

        Row(modifier = Modifier.fillMaxSize()) {
          segments.forEachIndexed { idx, segment ->
            val segWeight = segment.spanHours.toFloat()
            val segWidthDp = trackWidthDp * (segWeight / totalHours.toFloat())
            val showTwoLines = segWidthDp >= (if (isCompact) 58.dp else 68.dp)
            val showSingleLine = !showTwoLines && segWidthDp >= (if (isCompact) 36.dp else 40.dp)
            val stepFraction = segmentHeightFraction(segment.bucket)
            val valueText =
              if (segment.bucket == PrecipIntensityBucket.DRY) ""
              else formatPrecipAmount(segment.totalAmountMm, useInches)

            Box(
              modifier = Modifier.weight(segWeight).fillMaxHeight(),
            ) {
              if (stepFraction > 0f) {
                Box(
                  modifier =
                    Modifier.align(Alignment.BottomCenter)
                      .fillMaxWidth()
                      .fillMaxHeight(stepFraction)
                      .background(segmentFillColor(segment.bucket, segment.isSnow)),
                ) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(segmentCapColor(segment.bucket, segment.isSnow)),
                  )
                }
              }

              if (idx > 0) {
                Box(
                  modifier =
                    Modifier.align(Alignment.CenterStart)
                      .width(1.dp)
                      .fillMaxHeight()
                      .background(Color.Black.copy(alpha = 0.42f)),
                )
              }

              if (segment.bucket != PrecipIntensityBucket.DRY && !allDry) {
                // Keep Light labels above the low 34% step on dark background; center Moderate/Heavy inside the step.
                val labelContainerModifier =
                  if (segment.bucket == PrecipIntensityBucket.LIGHT) {
                    Modifier.align(Alignment.TopCenter)
                      .fillMaxWidth()
                      .fillMaxHeight(1f - stepFraction)
                  } else {
                    Modifier.align(Alignment.BottomCenter)
                      .fillMaxWidth()
                      .fillMaxHeight(stepFraction)
                  }
                Box(
                  modifier = labelContainerModifier,
                  contentAlignment = Alignment.Center,
                ) {
                  when {
                    showTwoLines -> {
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 3.dp),
                      ) {
                        Text(
                          text = segment.titleLabel(),
                          style =
                            MaterialTheme.typography.labelMedium.copy(
                              fontSize = titleFontSp,
                              lineHeight = (titleFontSp.value + 1.5f).sp,
                              fontWeight = FontWeight.Medium,
                            ),
                          color = SoftFrostText.copy(alpha = 0.94f),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          textAlign = TextAlign.Center,
                        )
                        Text(
                          text = valueText,
                          style =
                            MaterialTheme.typography.labelMedium.copy(
                              fontFamily = SpaceGroteskFontFamily,
                              fontSize = amountFontSp,
                              lineHeight = (amountFontSp.value + 1.5f).sp,
                              fontWeight = FontWeight.SemiBold,
                            ),
                          color = SoftFrostText,
                          maxLines = 1,
                          textAlign = TextAlign.Center,
                        )
                      }
                    }
                    showSingleLine -> {
                      Text(
                        text = valueText,
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = (amountFontSp.value - 1f).sp,
                            fontWeight = FontWeight.SemiBold,
                          ),
                        color = SoftFrostText.copy(alpha = 0.92f),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 2.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        if (allDry) {
          Text(
            text = "No rain expected",
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontSize = if (isCompact || isShortHeight) 12.sp else 14.sp,
                fontWeight = FontWeight.Normal,
              ),
            color = plasma.secondaryTextColor.copy(alpha = 0.78f),
            modifier = Modifier.align(Alignment.Center),
            maxLines = 1,
          )
        }

        // Subtle "now" indicator hairline near left edge (OLED-safe opacity)
        Box(
          modifier =
            Modifier.align(Alignment.CenterStart)
              .padding(start = 6.dp)
              .width(1.5.dp)
              .fillMaxHeight()
              .background(Color(0xFFFF6E6E).copy(alpha = 0.62f)),
        )
      }

      // Tick line + miniature sunrise/sunset arc markers
      Box(modifier = Modifier.fillMaxWidth().height(if (isCompact || isShortHeight) 14.dp else 16.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val tickTop = 0f
          val tickBottom = size.height * 0.48f
          for (i in 0 until totalHours) {
            if (i % 2 == 0) {
              val x = (i.toFloat() / totalHours.toFloat()) * w + (w / (totalHours * 2f))
              drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(x, tickTop),
                end = Offset(x, tickBottom),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
              )
            }
          }

          solarMarkers.forEach { marker ->
            val mx = (marker.fraction * w).coerceIn(10.dp.toPx(), (w - 10.dp.toPx()).coerceAtLeast(10.dp.toPx()))
            val arcRadius = 4.5.dp.toPx()
            val arcColor =
              if (marker.isSunrise) Color(0xFFFFD07A).copy(alpha = 0.85f)
              else Color(0xFFFFA570).copy(alpha = 0.80f)
            // Small half-sun sitting on baseline just like Merry Sky
            drawArc(
              color = arcColor,
              startAngle = 180f,
              sweepAngle = 180f,
              useCenter = true,
              topLeft = Offset(mx - arcRadius, 1.dp.toPx() - arcRadius * 0.1f),
              size = Size(arcRadius * 2f, arcRadius * 2f),
            )
            drawLine(
              color = arcColor.copy(alpha = 0.55f),
              start = Offset(mx - arcRadius * 1.4f, 1.dp.toPx() + arcRadius * 0.95f),
              end = Offset(mx + arcRadius * 1.4f, 1.dp.toPx() + arcRadius * 0.95f),
              strokeWidth = 1.dp.toPx(),
              cap = StrokeCap.Round,
            )
            // Subtle vertical hairline glow on event
            drawCircle(
              color = arcColor.copy(alpha = 0.20f),
              radius = arcRadius * 1.35f,
              center = Offset(mx, 1.dp.toPx() + arcRadius * 0.6f),
              style = Stroke(width = 0.8.dp.toPx()),
            )
          }
        }

        // Compact sunrise/sunset time labels positioned safely inside bar bounds
        val trackWidthPx = with(density) { trackWidthDp.toPx() }
        val markerHalfWidthPx = with(density) { 22.dp.toPx() }
        solarMarkers.forEach { marker ->
          val rawX = marker.fraction * trackWidthPx
          val clampedX =
            (rawX - markerHalfWidthPx)
              .coerceIn(0f, (trackWidthPx - markerHalfWidthPx * 2f).coerceAtLeast(0f))
              .roundToInt()
          Text(
            text = marker.label,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontSize = if (isCompact || isShortHeight) 8.5.sp else 9.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Medium,
              ),
            color =
              if (marker.isSunrise) Color(0xFFFFD891).copy(alpha = 0.82f)
              else Color(0xFFFFB68B).copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier =
              Modifier.width(44.dp)
                .offset { IntOffset(clampedX, with(density) { 6.dp.roundToPx() }) },
          )
        }
      }

      // Hour labels every 2 hours across the 12-hour ribbon
      Row(modifier = Modifier.fillMaxWidth()) {
        slots.forEachIndexed { idx, slot ->
          if (idx % 2 == 0) {
            Box(
              modifier = Modifier.weight(2f),
              contentAlignment = Alignment.CenterStart,
            ) {
              Text(
                text = formatAxisHourLabel(slot.hour24, use24Hour),
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = tickFontSp,
                    fontWeight = FontWeight.Medium,
                  ),
                color = plasma.secondaryTextColor.copy(alpha = 0.78f),
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp),
              )
            }
          }
        }
        if (slots.size % 2 == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
        }
      }
    }
  }
}
}
