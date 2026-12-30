package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.BrightCoral
import com.example.ui.theme.BrightGold
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SeafoamTeal
import com.example.ui.theme.SoftAmethyst
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun uvAccentColor(uvIndex: Double?, fallback: Color): Color =
  when {
    uvIndex == null -> fallback
    uvIndex < 3.0 -> SeafoamTeal
    uvIndex < 6.0 -> BrightGold
    uvIndex < 8.0 -> Color(0xFFFB923C)
    uvIndex < 11.0 -> BrightCoral
    else -> SoftAmethyst
  }

@Composable
internal fun FeelsLikeThermometerGlyph(
  feelsLikeTemp: Int?,
  deltaFromActual: Int,
  plasmaAccent: Color,
  size: Dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w * 0.5f
    val tubeW = w * 0.22f
    val tubeTop = h * 0.10f
    val tubeBottom = h * 0.64f
    val bulbRadius = w * 0.21f
    val bulbCy = h * 0.75f
    val strokeW = (w * 0.065f).coerceAtLeast(1.8f)

    val fillColor =
      when {
        feelsLikeTemp == null -> plasmaAccent.copy(alpha = 0.55f)
        deltaFromActual >= 5 -> BrightCoral
        deltaFromActual >= 2 -> Color(0xFFFB923C)
        deltaFromActual <= -5 -> AuroraCyan
        deltaFromActual <= -2 -> lerp(RainBlue, AuroraCyan, 0.5f)
        else -> lerp(BrightGold, plasmaAccent, 0.35f)
      }

    // Outer glass tube & bulb outline
    drawRoundRect(
      color = Color.White.copy(alpha = 0.12f),
      topLeft = Offset(cx - tubeW / 2f, tubeTop),
      size = Size(tubeW, bulbCy - tubeTop),
      cornerRadius = CornerRadius(tubeW / 2f, tubeW / 2f),
    )
    drawCircle(
      color = Color.White.copy(alpha = 0.12f),
      radius = bulbRadius,
      center = Offset(cx, bulbCy),
    )

    // Mercury column height reflects relative feel (warmer = higher)
    val levelFrac = (0.52f + deltaFromActual * 0.055f).coerceIn(0.18f, 0.90f)
    val mercuryTop = tubeBottom - (tubeBottom - (tubeTop + tubeW * 0.5f)) * levelFrac
    val innerW = (tubeW - strokeW * 1.15f).coerceAtLeast(2f)
    drawRoundRect(
      color = fillColor,
      topLeft = Offset(cx - innerW / 2f, mercuryTop),
      size = Size(innerW, bulbCy - mercuryTop),
      cornerRadius = CornerRadius(innerW / 2f, innerW / 2f),
    )
    drawCircle(
      color = fillColor,
      radius = (bulbRadius - strokeW * 0.75f).coerceAtLeast(2f),
      center = Offset(cx, bulbCy),
    )

    // Clean outline
    drawRoundRect(
      color = Color.White.copy(alpha = 0.72f),
      topLeft = Offset(cx - tubeW / 2f, tubeTop),
      size = Size(tubeW, tubeBottom - tubeTop + bulbRadius * 0.35f),
      cornerRadius = CornerRadius(tubeW / 2f, tubeW / 2f),
      style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    drawCircle(
      color = Color.White.copy(alpha = 0.72f),
      radius = bulbRadius,
      center = Offset(cx, bulbCy),
      style = Stroke(width = strokeW),
    )

    // Specular highlight dot on bulb
    drawCircle(
      color = Color.White.copy(alpha = 0.58f),
      radius = bulbRadius * 0.24f,
      center = Offset(cx - bulbRadius * 0.34f, bulbCy - bulbRadius * 0.30f),
    )
  }
}

@Composable
internal fun HumidityDropletGlyph(
  humidityPercent: Int?,
  plasmaAccent: Color,
  size: Dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w * 0.5f
    val topY = h * 0.08f
    val bottomY = h * 0.92f
    val halfW = w * 0.33f
    val bellyY = h * 0.62f

    val droplet =
      Path().apply {
        moveTo(cx, topY)
        cubicTo(cx + halfW * 0.55f, h * 0.30f, cx + halfW, h * 0.48f, cx + halfW, bellyY)
        cubicTo(cx + halfW, h * 0.82f, cx + halfW * 0.55f, bottomY, cx, bottomY)
        cubicTo(cx - halfW * 0.55f, bottomY, cx - halfW, h * 0.82f, cx - halfW, bellyY)
        cubicTo(cx - halfW, h * 0.48f, cx - halfW * 0.55f, h * 0.30f, cx, topY)
        close()
      }

    val strokeColor = lerp(SeafoamTeal, plasmaAccent, 0.35f)
    val fillFrac = ((humidityPercent ?: 0).coerceIn(0, 100) / 100f)
    val liquidTop = bottomY - (bottomY - topY) * (fillFrac * 0.86f + 0.05f).coerceIn(0f, 1f)
    val liquidBrush =
      Brush.verticalGradient(
        colors = listOf(AuroraCyan.copy(alpha = 0.88f), SeafoamTeal.copy(alpha = 0.95f)),
        startY = liquidTop,
        endY = bottomY,
      )

    drawPath(droplet, color = strokeColor.copy(alpha = 0.14f))
    if (humidityPercent != null && fillFrac > 0f) {
      clipPath(droplet) {
        drawRect(
          brush = liquidBrush,
          topLeft = Offset(0f, liquidTop),
          size = Size(w, bottomY - liquidTop + 2f),
        )
      }
    }
    drawPath(
      path = droplet,
      color = strokeColor.copy(alpha = 0.92f),
      style = Stroke(width = (w * 0.06f).coerceAtLeast(1.8f), cap = StrokeCap.Round),
    )

    // Subtle interior percentage bar wave line
    if (humidityPercent != null && fillFrac > 0.12f) {
      drawLine(
        color = Color.White.copy(alpha = 0.55f),
        start = Offset(cx - halfW * 0.44f, liquidTop + 2f),
        end = Offset(cx + halfW * 0.24f, liquidTop + 2f),
        strokeWidth = (w * 0.042f).coerceAtLeast(1.4f),
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
internal fun UvIndexGaugeGlyph(
  uvIndex: Double?,
  plasmaAccent: Color,
  size: Dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val strokeW = (w * 0.11f).coerceAtLeast(2.4f)
    val pad = strokeW * 0.75f
    val diameter = minOf(w, h) - pad * 2f
    val topLeft = Offset((w - diameter) / 2f, (h - diameter) / 2f)
    val arcSize = Size(diameter, diameter)
    val cx = w / 2f
    val cy = h / 2f
    val radius = diameter / 2f

    val accent = uvAccentColor(uvIndex, lerp(BrightGold, plasmaAccent, 0.25f))

    // 240-degree UV arc track
    drawArc(
      color = accent.copy(alpha = 0.22f),
      startAngle = 150f,
      sweepAngle = 240f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    val uvSweep =
      if (uvIndex == null) 0f
      else (uvIndex.toFloat() / 11f).coerceIn(0.08f, 1f) * 240f
    if (uvSweep > 0f) {
      drawArc(
        color = accent.copy(alpha = 0.95f),
        startAngle = 150f,
        sweepAngle = uvSweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
      )
      val endRad = (150f + uvSweep) * (PI.toFloat() / 180f)
      drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = strokeW * 0.42f,
        center = Offset(cx + cos(endRad) * radius, cy + sin(endRad) * radius),
      )
    }

    // Minimal center sun disc + 6 short rays
    val sunR = radius * 0.26f
    drawCircle(
      color = accent.copy(alpha = if (uvIndex != null && uvIndex <= 0.1) 0.35f else 0.90f),
      radius = sunR,
      center = Offset(cx, cy + radius * 0.04f),
    )
    if (uvIndex == null || uvIndex > 0.1) {
      val rayInner = sunR * 1.42f
      val rayOuter = sunR * 1.90f
      val rayStroke = (w * 0.05f).coerceAtLeast(1.4f)
      for (i in 0 until 6) {
        val rad = i * (PI.toFloat() / 3f)
        drawLine(
          color = accent.copy(alpha = 0.72f),
          start = Offset(cx + cos(rad) * rayInner, cy + radius * 0.04f + sin(rad) * rayInner),
          end = Offset(cx + cos(rad) * rayOuter, cy + radius * 0.04f + sin(rad) * rayOuter),
          strokeWidth = rayStroke,
          cap = StrokeCap.Round,
        )
      }
    }
  }
}
