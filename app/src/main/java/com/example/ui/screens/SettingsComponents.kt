package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SavedLocation
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DeepCardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SoftFrostText

internal val SettingsCardHairline: Color
  get() = SoftFrostText.copy(alpha = 0.08f)

internal val SettingsInnerHairline: Color
  get() = SoftFrostText.copy(alpha = 0.07f)

internal val SettingsControlBorder: Color
  get() = SoftFrostText.copy(alpha = 0.11f)

internal val SettingsHelperColor: Color
  get() = MutedSlateText.copy(alpha = 0.82f)

@Composable
internal fun SettingsSectionCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = DeepCardSurface.copy(alpha = 0.88f),
    border = BorderStroke(1.dp, SettingsCardHairline),
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      content = content,
    )
  }
}

@Composable
internal fun SectionHeader(
  icon: ImageVector,
  title: String,
  tint: Color,
  badgeText: String? = null,
  badgeColor: Color = MutedSlateText,
  badgeContainerColor: Color = ElevatedSurface.copy(alpha = 0.9f),
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = SoftFrostText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (badgeText != null) {
      Spacer(modifier = Modifier.size(8.dp))
      SectionBadge(
        text = badgeText,
        textColor = badgeColor,
        containerColor = badgeContainerColor,
      )
    }
  }
}

@Composable
internal fun SectionBadge(
  text: String,
  textColor: Color = MutedSlateText,
  containerColor: Color = ElevatedSurface.copy(alpha = 0.9f),
  borderColor: Color = SettingsControlBorder,
  icon: ImageVector? = null,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = textColor,
          modifier = Modifier.size(12.dp),
        )
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = textColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
internal fun SettingsSubDivider(modifier: Modifier = Modifier) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(SettingsInnerHairline)
  )
}

@Composable
internal fun SubSectionLabel(
  title: String,
  modifier: Modifier = Modifier,
  trailingText: String? = null,
  leadingIcon: ImageVector? = null,
  iconTint: Color = MutedSlateText,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(15.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = SoftFrostText.copy(alpha = 0.92f),
      )
    }
    if (trailingText != null) {
      Text(
        text = trailingText,
        style = MaterialTheme.typography.labelSmall,
        color = SettingsHelperColor,
      )
    }
  }
}

@Composable
internal fun SavedLocationPill(
  location: SavedLocation,
  selected: Boolean,
  canRemove: Boolean,
  accentColor: Color,
  onSelect: () -> Unit,
  onRemove: () -> Unit,
) {
  var selectFocused by remember { mutableStateOf(false) }
  var removeFocused by remember { mutableStateOf(false) }
  val pillScale by
    animateFloatAsState(
      targetValue = if (selectFocused || removeFocused) 1.03f else 1f,
      label = "saved_pill_scale",
    )
  val bgColor by
    animateColorAsState(
      targetValue =
        when {
          selected -> accentColor.copy(alpha = 0.16f)
          else -> ElevatedSurface.copy(alpha = 0.52f)
        },
      label = "saved_pill_bg",
    )
  val outerBorderColor =
    when {
      selected -> accentColor.copy(alpha = 0.58f)
      else -> SettingsControlBorder
    }

  val selectFocusRequester = remember(location.latitude, location.longitude) { FocusRequester() }
  val removeFocusRequester = remember(location.latitude, location.longitude) { FocusRequester() }

  Surface(
    modifier = Modifier.scale(pillScale),
    shape = RoundedCornerShape(12.dp),
    color = bgColor,
    border = BorderStroke(1.dp, outerBorderColor),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Row(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (selectFocused) lerp(ElevatedSurface, BrightGold, 0.18f) else Color.Transparent
            )
            .border(
              width = if (selectFocused) 2.5.dp else 0.dp,
              color = if (selectFocused) BrightGold else Color.Transparent,
              shape = RoundedCornerShape(12.dp),
            )
            .columnFocusable(
              key = "saved_select_${location.latitude}_${location.longitude}",
              focusRequester = selectFocusRequester,
            )
            .onFocusChanged { selectFocused = it.isFocused }
            .clickable(onClick = onSelect)
            .padding(start = 12.dp, end = if (canRemove) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp)
            .testTag("saved_location_chip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (selected) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Active location",
            tint = accentColor,
            modifier = Modifier.size(15.dp),
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = location.displayLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected || selectFocused) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected || selectFocused) SoftFrostText else SoftFrostText.copy(alpha = 0.84f),
            maxLines = 1,
          )
          if (!location.addressLine.isNullOrBlank()) {
            Text(
              text = location.addressLine,
              style = MaterialTheme.typography.labelSmall,
              color = SettingsHelperColor,
              maxLines = 1,
              overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (canRemove) {
        IconButton(
          onClick = onRemove,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(
                if (removeFocused) lerp(ElevatedSurface, BrightGold, 0.18f) else Color.Transparent,
                CircleShape,
              )
              .border(
                width = if (removeFocused) 2.5.dp else 0.dp,
                color = if (removeFocused) BrightGold else Color.Transparent,
                shape = CircleShape,
              )
              .columnFocusable(
                key = "saved_remove_${location.latitude}_${location.longitude}",
                focusRequester = removeFocusRequester,
              )
              .onFocusChanged { removeFocused = it.isFocused || it.hasFocus }
              .testTag("remove_saved_location_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Remove ${location.shortLabel}",
            tint = if (removeFocused) BrightGold else MutedSlateText.copy(alpha = 0.8f),
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

@Composable
internal fun TvSelectableChip(
  label: String,
  selected: Boolean,
  accentColor: Color,
  testTag: String,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  centerContent: Boolean = false,
  compactPadding: Boolean = false,
  onClick: () -> Unit,
) {
  var focused by remember { mutableStateOf(false) }
  val chipFocusRequester = remember(testTag) { FocusRequester() }
  val scale by animateFloatAsState(targetValue = if (focused) 1.025f else 1f, label = "chip_scale")
  val bgColor by
    animateColorAsState(
      targetValue =
        when {
          focused && selected -> lerp(accentColor.copy(alpha = 0.22f), BrightGold, 0.18f)
          focused -> lerp(ElevatedSurface, BrightGold, 0.16f)
          selected -> accentColor.copy(alpha = 0.15f)
          else -> ElevatedSurface.copy(alpha = 0.48f)
        },
      label = "chip_bg",
    )
  val borderColor =
    when {
      focused -> BrightGold
      selected -> accentColor.copy(alpha = 0.56f)
      else -> SettingsControlBorder
    }

  Surface(
    modifier =
      modifier
        .scale(scale)
        .defaultMinSize(minHeight = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .columnFocusable(key = testTag, focusRequester = chipFocusRequester)
        .onFocusChanged { focused = it.isFocused }
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(12.dp),
    color = bgColor,
    border =
      BorderStroke(
        width = if (focused) 2.5.dp else 1.dp,
        color = borderColor,
      ),
  ) {
    Row(
      modifier =
        Modifier.padding(
          horizontal = if (compactPadding) 6.dp else 12.dp,
          vertical = 10.dp,
        ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement =
        if (centerContent) Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        else Arrangement.spacedBy(8.dp),
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint =
            when {
              focused -> BrightGold
              selected -> accentColor
              else -> MutedSlateText.copy(alpha = 0.85f)
            },
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = label,
        style =
          if (compactPadding) MaterialTheme.typography.labelMedium
          else MaterialTheme.typography.labelLarge,
        fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
        color = if (selected || focused) SoftFrostText else SoftFrostText.copy(alpha = 0.82f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Calm value-cycler tile used for multi-option non-toggle settings (temperature unit, wind unit,
 * 12/24-hour clock) so they don't visually masquerade as ON/OFF toggles.
 */
@Composable
internal fun TvCyclerTile(
  label: String,
  value: String,
  accentColor: Color,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  var focused by remember { mutableStateOf(false) }
  val tileFocusRequester = remember(testTag) { FocusRequester() }
  val scale by animateFloatAsState(targetValue = if (focused) 1.025f else 1f, label = "cycler_scale")
  val bgColor by
    animateColorAsState(
      targetValue =
        if (focused) lerp(ElevatedSurface, BrightGold, 0.16f)
        else ElevatedSurface.copy(alpha = 0.56f),
      label = "cycler_bg",
    )

  Surface(
    modifier =
      modifier
        .scale(scale)
        .defaultMinSize(minHeight = 56.dp)
        .clip(RoundedCornerShape(12.dp))
        .columnFocusable(key = testTag, focusRequester = tileFocusRequester)
        .onFocusChanged { focused = it.isFocused }
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(12.dp),
    color = bgColor,
    border =
      BorderStroke(
        width = if (focused) 2.5.dp else 1.dp,
        color = if (focused) BrightGold else SettingsControlBorder,
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = label.uppercase(),
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
          color = if (focused) BrightGold.copy(alpha = 0.92f) else SettingsHelperColor,
          maxLines = 1,
        )
        Text(
          text = value,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = SoftFrostText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_swap_horiz),
        contentDescription = "Change $label",
        tint = if (focused) BrightGold else accentColor.copy(alpha = 0.85f),
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

internal val LocalColumnFocusRegistry = staticCompositionLocalOf<ColumnFocusRegistry?> { null }

internal class ColumnFocusEntry(
  val key: Any,
  val focusRequester: FocusRequester,
) {
  var coords: LayoutCoordinates? = null
  var isFocused: Boolean = false
  var enabled: Boolean = true
}

internal class ColumnFocusRegistry {
  private val entries = LinkedHashMap<Any, ColumnFocusEntry>()
  var columnWidthPx: Float = 0f
  var columnCoords: LayoutCoordinates? = null

  fun obtain(key: Any, focusRequester: FocusRequester, enabled: Boolean): ColumnFocusEntry {
    val existing = entries[key]
    if (existing != null && existing.focusRequester === focusRequester) {
      existing.enabled = enabled
      return existing
    }
    return ColumnFocusEntry(key, focusRequester).also {
      it.enabled = enabled
      entries[key] = it
    }
  }

  fun remove(key: Any, entry: ColumnFocusEntry) {
    if (entries[key] === entry) {
      entries.remove(key)
    }
  }

  private fun rectFor(entry: ColumnFocusEntry): Rect? {
    val child = entry.coords?.takeIf { it.isAttached } ?: return null
    val parent = columnCoords?.takeIf { it.isAttached }
    return runCatching {
      parent?.localBoundingBoxOf(child, clipBounds = false) ?: child.boundsInRoot()
    }.getOrNull()
  }

  /**
   * Moves focus to the nearest enabled sibling on the same horizontal row to the right,
   * or consumes the event so Compose doesn't jump diagonally up to the Close button or an
   * unrelated row above.
   */
  fun handleRightKeyEvent(event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionRight) return false
    val current = entries.values.firstOrNull { it.isFocused } ?: return false
    val currentRect = rectFor(current) ?: return false
    val next = findSameRowRightTarget(current, currentRect)
    if (next != null) {
      runCatching { next.focusRequester.requestFocus() }
    }
    return true
  }

  private fun findSameRowRightTarget(
    current: ColumnFocusEntry,
    currentRect: Rect,
  ): ColumnFocusEntry? {
    var bestEntry: ColumnFocusEntry? = null
    var bestHorizGap = Float.MAX_VALUE
    var bestVertDiff = Float.MAX_VALUE

    for (candidate in entries.values) {
      if (candidate === current || !candidate.enabled) continue
      val candRect = rectFor(candidate) ?: continue
      if (candRect.isEmpty) continue

      val overlapY = minOf(candRect.bottom, currentRect.bottom) - maxOf(candRect.top, currentRect.top)
      val minHeight = minOf(candRect.height, currentRect.height).coerceAtLeast(1f)
      val sameRow = overlapY >= minHeight * 0.4f
      val strictlyRight =
        candRect.center.x > currentRect.center.x + 4f && candRect.left >= currentRect.right - 6f
      if (!sameRow || !strictlyRight) continue

      val horizGap = (candRect.left - currentRect.right).coerceAtLeast(0f)
      val vertDiff = kotlin.math.abs(candRect.center.y - currentRect.center.y)
      val isBetter =
        when {
          horizGap != bestHorizGap -> horizGap < bestHorizGap
          else -> vertDiff < bestVertDiff
        }
      if (isBetter) {
        bestEntry = candidate
        bestHorizGap = horizGap
        bestVertDiff = vertDiff
      }
    }
    return bestEntry
  }

  fun handleVerticalKeyEvent(
    event: KeyEvent,
    rowTolerancePx: Float,
    onExitTop: () -> Unit,
  ): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val directionDown =
      when (event.key) {
        Key.DirectionDown -> true
        Key.DirectionUp -> false
        else -> return false
      }

    val current = entries.values.firstOrNull { it.isFocused } ?: return false
    val currentRect = rectFor(current) ?: return false
    val next = findVerticalTarget(current, currentRect, directionDown, rowTolerancePx)
    if (next != null) {
      runCatching { next.focusRequester.requestFocus() }
      return true
    }
    if (!directionDown) {
      runCatching { onExitTop() }
      return true
    }
    return true
  }

  private fun findVerticalTarget(
    current: ColumnFocusEntry,
    currentRect: Rect,
    directionDown: Boolean,
    rowTolerancePx: Float,
  ): ColumnFocusEntry? {
    val isFullWidthSource = columnWidthPx > 0f && currentRect.width >= columnWidthPx * 0.65f
    var bestEntry: ColumnFocusEntry? = null
    var bestBucket = Int.MAX_VALUE
    var bestHorizGap = Float.MAX_VALUE
    var bestSecondaryX = Float.MAX_VALUE
    var bestVertGap = Float.MAX_VALUE

    for (candidate in entries.values) {
      if (candidate === current || !candidate.enabled) continue
      val candRect = rectFor(candidate) ?: continue
      if (candRect.isEmpty) continue

      val validDirection =
        if (directionDown) {
          candRect.center.y > currentRect.center.y + 4f && candRect.top >= currentRect.bottom - 6f
        } else {
          candRect.center.y < currentRect.center.y - 4f && candRect.bottom <= currentRect.top + 6f
        }
      if (!validDirection) continue

      val vertGap =
        if (directionDown) (candRect.top - currentRect.bottom).coerceAtLeast(0f)
        else (currentRect.top - candRect.bottom).coerceAtLeast(0f)
      val bucket = (vertGap / rowTolerancePx.coerceAtLeast(1f)).toInt()

      val horizGap =
        when {
          candRect.right < currentRect.left -> currentRect.left - candRect.right
          candRect.left > currentRect.right -> candRect.left - currentRect.right
          else -> 0f
        }
      val secondaryX =
        if (isFullWidthSource && horizGap == 0f) candRect.left
        else kotlin.math.abs(candRect.center.x - currentRect.center.x)

      val isBetter =
        when {
          bucket != bestBucket -> bucket < bestBucket
          horizGap != bestHorizGap -> horizGap < bestHorizGap
          secondaryX != bestSecondaryX -> secondaryX < bestSecondaryX
          else -> vertGap < bestVertGap
        }
      if (isBetter) {
        bestEntry = candidate
        bestBucket = bucket
        bestHorizGap = horizGap
        bestSecondaryX = secondaryX
        bestVertGap = vertGap
      }
    }
    return bestEntry
  }
}

@Composable
internal fun Modifier.columnFocusable(
  key: Any,
  focusRequester: FocusRequester,
  enabled: Boolean = true,
  attachFocusRequester: Boolean = true,
): Modifier {
  val registry = LocalColumnFocusRegistry.current ?: return this
  val entry =
    remember(registry, key, focusRequester) {
      registry.obtain(key, focusRequester, enabled)
    }
  entry.enabled = enabled
  DisposableEffect(registry, key, entry) {
    onDispose { registry.remove(key, entry) }
  }
  return this
    .onGloballyPositioned { coords ->
      entry.coords = if (coords.isAttached) coords else null
    }
    .then(if (attachFocusRequester) Modifier.focusRequester(focusRequester) else Modifier)
    .onFocusChanged { focusState ->
      entry.isFocused = focusState.isFocused || focusState.hasFocus
    }
}
