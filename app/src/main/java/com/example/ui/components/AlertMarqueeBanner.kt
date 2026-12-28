package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AlertTickerSpeed
import com.example.data.model.WeatherAlert
import com.example.ui.theme.BrightCoral
import com.example.ui.theme.BrightGold
import java.util.Locale

internal const val MAX_MARQUEE_TILE_WIDTH_PX = 1536
private const val MAX_MARQUEE_BITMAP_HEIGHT_PX = 512

internal data class MarqueeTextTile(
  val offsetXPx: Int,
  val widthPx: Int,
  val bitmap: ImageBitmap,
)

internal fun sliceMarqueeTileRanges(
  totalWidthPx: Int,
  maxTileWidthPx: Int = MAX_MARQUEE_TILE_WIDTH_PX,
): List<IntRange> {
  if (totalWidthPx <= 0) return emptyList()
  val safeTileMax = maxTileWidthPx.coerceAtLeast(1)
  val ranges = ArrayList<IntRange>((totalWidthPx + safeTileMax - 1) / safeTileMax)
  var start = 0
  while (start < totalWidthPx) {
    val endExclusive = (start + safeTileMax).coerceAtMost(totalWidthPx)
    ranges.add(start until endExclusive)
    start = endExclusive
  }
  return ranges
}

@Composable
internal fun SevereWeatherAlertBanner(
  alerts: List<WeatherAlert>,
  plasma: PlasmaShieldState,
  tickerSpeed: AlertTickerSpeed,
  isCompact: Boolean,
  modifier: Modifier = Modifier,
) {
  val hasSevere =
    remember(alerts) {
      alerts.any {
        it.severity.equals("Extreme", ignoreCase = true) ||
          it.severity.equals("Severe", ignoreCase = true)
      }
    }
  val alertTint = if (hasSevere) BrightCoral else BrightGold
  val tickerText =
    remember(alerts) {
      alerts.joinToString("     •     ") { alert ->
        "${alert.event.uppercase(Locale.getDefault())}: ${alert.headline}"
      }
    }
  val tickerStyle =
    MaterialTheme.typography.titleMedium.copy(
      fontSize = if (isCompact) 16.sp else 21.sp,
      lineHeight = if (isCompact) 19.sp else 24.sp,
    )

  Surface(
    modifier = modifier.testTag("severe_weather_alert_banner"),
    shape = RoundedCornerShape(14.dp),
    color = Color.Transparent,
    border = null,
  ) {
    GpuTiledMarqueeTicker(
      tickerText = tickerText,
      tickerStyle = tickerStyle,
      textColorProvider = { plasma.primaryTextColor },
      velocityDpPerSec = tickerSpeed.velocityDpPerSec.dp,
      alwaysScroll = true,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = if (isCompact) 5.dp else 7.dp),
    ) {
      AlertSeverityPill(
        hasSevere = hasSevere,
        alertTint = alertTint,
        isCompact = isCompact,
      )
    }
  }
}

@Composable
private fun AlertSeverityPill(
  hasSevere: Boolean,
  alertTint: Color,
  isCompact: Boolean,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = alertTint.copy(alpha = 0.18f),
    border = null,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_warning_amber),
        contentDescription = "Weather Alert",
        tint = alertTint,
        modifier = Modifier.size(if (isCompact) 16.dp else 20.dp),
      )
      Text(
        text = if (hasSevere) "ALERT" else "ADVISORY",
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontSize = if (isCompact) 13.sp else 16.sp,
            lineHeight = if (isCompact) 15.sp else 18.sp,
            fontWeight = FontWeight.Bold,
          ),
        color = alertTint,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
internal fun GpuTiledMarqueeTicker(
  tickerText: String,
  tickerStyle: TextStyle,
  textColorProvider: () -> Color,
  modifier: Modifier = Modifier,
  alwaysScroll: Boolean = false,
  velocityDpPerSec: Dp = 60.dp,
  gapDp: Dp = 56.dp,
  pillGapDp: Dp = 10.dp,
  badgeContent: @Composable () -> Unit,
) {
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val textMeasurer = rememberTextMeasurer()

  val speedPxPerSec = with(density) { velocityDpPerSec.toPx() }
  val gapPx = with(density) { gapDp.roundToPx() }
  val pillGapPx = with(density) { pillGapDp.roundToPx() }

  // Pre-measure and rasterize ticker text once in pure white into <= 1536 px GPU bitmap tiles.
  // Draw-time ColorFilter.tint applies Rainbow/accent colors with zero recomposition or texture re-upload.
  val textLayout: TextLayoutResult =
    remember(tickerText, tickerStyle, density, layoutDirection) {
      textMeasurer.measure(
        text = AnnotatedString(tickerText),
        style = tickerStyle.copy(color = Color.White),
        softWrap = false,
        maxLines = 1,
      )
    }

  val textWidthPx = textLayout.size.width.coerceAtLeast(0)
  val textHeightPx = textLayout.size.height.coerceIn(1, MAX_MARQUEE_BITMAP_HEIGHT_PX)

  val tiles =
    remember(textLayout, textWidthPx, textHeightPx, density, layoutDirection) {
      val drawScope = CanvasDrawScope()
      sliceMarqueeTileRanges(textWidthPx).mapNotNull { range ->
        val tileWidth = (range.last - range.first + 1).coerceAtLeast(1)
        val androidBitmap =
          Bitmap.createBitmap(tileWidth, textHeightPx, Bitmap.Config.ARGB_8888)
            ?: return@mapNotNull null
        val bitmap = androidBitmap.asImageBitmap()
        val canvas = Canvas(bitmap)
        drawScope.draw(
          density = density,
          layoutDirection = layoutDirection,
          canvas = canvas,
          size = Size(tileWidth.toFloat(), textHeightPx.toFloat()),
        ) {
          drawText(
            textLayoutResult = textLayout,
            color = Color.White,
            topLeft = Offset(x = -range.first.toFloat(), y = 0f),
          )
        }
        bitmap.prepareToDraw()
        MarqueeTextTile(
          offsetXPx = range.first,
          widthPx = tileWidth,
          bitmap = bitmap,
        )
      }
    }

  var viewportWidthPx by remember { mutableIntStateOf(0) }
  var pillWidthPx by remember { mutableIntStateOf(0) }
  val scrollOffsetPx = remember { mutableFloatStateOf(0f) }
  val tintFilterCache = remember { TintFilterCache() }

  val itemWidthPx = pillWidthPx + (if (pillWidthPx > 0) pillGapPx else 0) + textWidthPx
  val shouldScroll = viewportWidthPx > 0 && itemWidthPx > 0 && (alwaysScroll || itemWidthPx > viewportWidthPx)
  val effectiveGapPx =
    if (alwaysScroll && viewportWidthPx > 0 && itemWidthPx < viewportWidthPx) {
      viewportWidthPx - itemWidthPx + gapPx
    } else {
      gapPx
    }
  val cyclePx = (itemWidthPx + effectiveGapPx).toFloat().coerceAtLeast(1f)

  val currentSpeedPxPerSec by rememberUpdatedState(speedPxPerSec)
  val currentCyclePx by rememberUpdatedState(cyclePx)

  LaunchedEffect(tickerText) {
    scrollOffsetPx.floatValue = 0f
  }

  LaunchedEffect(shouldScroll) {
    if (!shouldScroll) {
      scrollOffsetPx.floatValue = 0f
      return@LaunchedEffect
    }

    var lastFrameNanos = withFrameNanos { it }
    val deltaSmoother = FrameDeltaSmoother()
    while (true) {
      withFrameNanos { frameNanos ->
        val deltaSec = deltaSmoother.recordDeltaSeconds(frameNanos - lastFrameNanos)
        lastFrameNanos = frameNanos
        val cycle = currentCyclePx
        val speed = currentSpeedPxPerSec
        if (cycle > 0f && speed > 0f) {
          val next = (scrollOffsetPx.floatValue + (speed * deltaSec).toFloat()) % cycle
          scrollOffsetPx.floatValue = if (next < 0f) next + cycle else next
        }
      }
    }
  }

  Box(
    modifier =
      modifier
        .clipToBounds()
        .semantics { text = AnnotatedString(tickerText) },
  ) {
    Layout(
      content = {
        badgeContent()
        badgeContent()
      },
      modifier =
        Modifier.fillMaxWidth()
          .drawBehind {
            if (tiles.isEmpty()) return@drawBehind
            val viewportW = size.width
            if (viewportW <= 0f) return@drawBehind
            val tintColor = textColorProvider()
            val colorFilter = tintFilterCache.get(tintColor)
            val textOffsetInItem = (pillWidthPx + (if (pillWidthPx > 0) pillGapPx else 0)).toFloat()
            val textTopY = ((size.height - textHeightPx) / 2f).coerceAtLeast(0f)

            val copyCount = if (!shouldScroll) 1 else 2
            val offset = if (!shouldScroll) 0f else scrollOffsetPx.floatValue
            for (copyIdx in 0 until copyCount) {
              val copyOriginX = if (copyIdx == 0) -offset else (currentCyclePx - offset)
              val copyTextStart = copyOriginX + textOffsetInItem
              for (i in tiles.indices) {
                val tile = tiles[i]
                val tileLeft = copyTextStart + tile.offsetXPx
                val tileRight = tileLeft + tile.widthPx
                if (tileRight >= -2f && tileLeft <= viewportW + 2f) {
                  drawImage(
                    image = tile.bitmap,
                    topLeft = Offset(x = tileLeft, y = textTopY),
                    colorFilter = colorFilter,
                  )
                }
              }
            }
          },
    ) { measurables, constraints ->
      val maxW = constraints.maxWidth
      val unbounded = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
      val primaryPill = measurables[0].measure(unbounded)
      val secondaryPill = measurables[1].measure(unbounded)

      val vpW = if (constraints.hasBoundedWidth) maxW else (primaryPill.width + pillGapPx + textWidthPx)
      if (viewportWidthPx != vpW) viewportWidthPx = vpW
      if (pillWidthPx != primaryPill.width) pillWidthPx = primaryPill.width

      val height = maxOf(primaryPill.height, textHeightPx).coerceIn(constraints.minHeight, constraints.maxHeight)
      val totalItemW = primaryPill.width + (if (primaryPill.width > 0) pillGapPx else 0) + textWidthPx
      val scrollingNow = vpW > 0 && totalItemW > 0 && (alwaysScroll || totalItemW > vpW)
      val layoutGapPx =
        if (alwaysScroll && totalItemW < vpW) vpW - totalItemW + gapPx else gapPx
      val totalCycle = (totalItemW + layoutGapPx).toFloat().coerceAtLeast(1f)
      val pillY = ((height - primaryPill.height) / 2).coerceAtLeast(0)

      layout(vpW, height) {
        if (!scrollingNow) {
          primaryPill.placeRelative(0, pillY)
        } else {
          primaryPill.placeWithLayer(0, pillY) {
            compositingStrategy = CompositingStrategy.Auto
            translationX = -scrollOffsetPx.floatValue
          }
          secondaryPill.placeWithLayer(0, pillY) {
            compositingStrategy = CompositingStrategy.Auto
            translationX = totalCycle - scrollOffsetPx.floatValue
          }
        }
      }
    }

    if (shouldScroll) {
      Spacer(
        modifier =
          Modifier.matchParentSize()
            .drawWithCache {
              val fadePx = 16.dp.toPx().coerceAtMost(size.width * 0.12f)
              val leftBrush =
                Brush.horizontalGradient(
                  colors = listOf(Color.Black, Color.Transparent),
                  startX = 0f,
                  endX = fadePx,
                )
              val rightBrush =
                Brush.horizontalGradient(
                  colors = listOf(Color.Transparent, Color.Black),
                  startX = size.width - fadePx,
                  endX = size.width,
                )
              onDrawBehind {
                if (fadePx > 0f) {
                  drawRect(
                    brush = leftBrush,
                    topLeft = Offset.Zero,
                    size = Size(fadePx, size.height),
                  )
                  drawRect(
                    brush = rightBrush,
                    topLeft = Offset(size.width - fadePx, 0f),
                    size = Size(fadePx, size.height),
                  )
                }
              }
            }
      )
    }
  }
}

private class TintFilterCache {
  private var lastColor: Color = Color.Unspecified
  private var lastFilter: ColorFilter? = null

  fun get(color: Color): ColorFilter {
    val existing = lastFilter
    if (existing != null && lastColor == color) return existing
    return ColorFilter.tint(color).also {
      lastColor = color
      lastFilter = it
    }
  }
}
