package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.dream.hasWriteSecureSettingsPermission
import com.example.dream.hasWriteSettingsPermission
import com.example.dream.isSystemScreensaverSet
import com.example.dream.readSystemScreensaverTimeoutMs
import com.example.data.local.MAX_SAVED_LOCATIONS
import com.example.data.local.UserSettings
import com.example.data.model.AlertTickerSpeed
import com.example.data.model.CitySearchResult
import com.example.data.model.DriftIntensity
import com.example.data.model.DriftMotionMode
import com.example.data.model.PrecipitationUnit
import com.example.data.model.SavedLocation
import com.example.data.model.TemperatureUnit
import com.example.data.model.TextColorOption
import com.example.data.model.WeatherAlert
import com.example.data.model.WindSpeedUnit
import com.example.data.model.normalizeVersionTag
import com.example.data.repository.formatSearchSuggestionLines
import com.example.ui.AppUpdateUiState
import com.example.ui.CitySearchUiState
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SoftFrostText
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsOverlay(
  settings: UserSettings,
  citySearchState: CitySearchUiState,
  activeAlerts: List<WeatherAlert>,
  liveObsSummary: String? = null,
  accentColor: Color,
  onDismiss: () -> Unit,
  onQueryChange: (String) -> Unit,
  onSearchSubmit: () -> Unit,
  onSelectCity: (CitySearchResult) -> Unit,
  onSelectSavedLocation: (SavedLocation) -> Unit,
  onRemoveSavedLocation: (SavedLocation) -> Unit,
  onToggleAutoRotateLocations: (Boolean) -> Unit,
  onSelectUnit: (TemperatureUnit) -> Unit,
  onSelectWindUnit: (WindSpeedUnit) -> Unit,
  onSelectPrecipitationUnit: (PrecipitationUnit) -> Unit = {},
  onToggle24Hour: (Boolean) -> Unit,
  onToggle7DayForecast: (Boolean) -> Unit,
  onToggleBottomBarTemp24h: (Boolean) -> Unit,
  onToggleBottomBarRainfall: (Boolean) -> Unit = {},
  onToggleBottomBarRainChance: (Boolean) -> Unit = {},
  onToggleBottomBarWind: (Boolean) -> Unit,
  onToggleBottomBarFeelsLike: (Boolean) -> Unit = {},
  onToggleBottomBarHumidityDew: (Boolean) -> Unit = {},
  onToggleBottomBarUvIndex: (Boolean) -> Unit = {},
  onToggleBottomBarAirQuality: (Boolean) -> Unit,
  onToggleSevereAlerts: (Boolean) -> Unit,
  onSelectAlertTickerSpeed: (AlertTickerSpeed) -> Unit = {},
  onSelectDriftIntensity: (DriftIntensity) -> Unit,
  onSelectDriftMotionMode: (DriftMotionMode) -> Unit,
  onSelectTextColor: (TextColorOption) -> Unit,
  onRefreshWeather: () -> Unit,
  appUpdateState: AppUpdateUiState = AppUpdateUiState.Idle,
  onCheckForAppUpdate: () -> Unit = {},
  onDownloadAndInstallUpdate: (String, String) -> Unit = { _, _ -> },
  onConsumeAutoInstallLaunch: () -> Unit = {},
  isSystemScreensaverActiveOverride: Boolean? = null,
) {
  BackHandler(onBack = onDismiss)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var detectedScreensaverSet by remember(context) {
    mutableStateOf(isSystemScreensaverSet(context))
  }
  var hasSecureSettingsPerm by remember(context) {
    mutableStateOf(hasWriteSecureSettingsPermission(context))
  }
  var hasWriteSettingsPerm by remember(context) {
    mutableStateOf(hasWriteSettingsPermission(context))
  }
  var systemScreensaverTimeoutMs by remember(context) {
    mutableStateOf(readSystemScreensaverTimeoutMs(context))
  }
  val refreshSystemScreensaverState: () -> Unit = {
    detectedScreensaverSet = isSystemScreensaverSet(context)
    hasSecureSettingsPerm = hasWriteSecureSettingsPermission(context)
    hasWriteSettingsPerm = hasWriteSettingsPermission(context)
    systemScreensaverTimeoutMs = readSystemScreensaverTimeoutMs(context)
  }
  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshSystemScreensaverState()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  val screensaverSet = isSystemScreensaverActiveOverride ?: detectedScreensaverSet

  val keyboardController = LocalSoftwareKeyboardController.current
  val closeButtonFocusRequester = remember { FocusRequester() }
  val searchBoxFocusRequester = remember { FocusRequester() }
  val searchFieldFocusRequester = remember { FocusRequester() }
  val firstResultFocusRequester = remember { FocusRequester() }

  var isSearchEditing by remember { mutableStateOf(false) }
  var searchBoxFocused by remember { mutableStateOf(false) }
  var searchFieldFocused by remember { mutableStateOf(false) }
  var searchBtnFocused by remember { mutableStateOf(false) }
  var searchFieldAcquiredFocus by remember { mutableStateOf(false) }
  var pendingFocusFirstResult by remember { mutableStateOf(false) }
  var pendingFocusSearchAfterSelect by remember { mutableStateOf(false) }

  // Ensure initial focus lands on Close so the search box / soft keyboard never auto-opens
  LaunchedEffect(Unit) {
    keyboardController?.hide()
    withFrameNanos {}
    runCatching { closeButtonFocusRequester.requestFocus() }
  }

  LaunchedEffect(isSearchEditing) {
    if (isSearchEditing) {
      searchFieldAcquiredFocus = false
      for (attempt in 0 until 6) {
        withFrameNanos {}
        if (searchFieldFocused) break
        runCatching { searchFieldFocusRequester.requestFocus() }
        if (!searchFieldFocused && attempt >= 2) {
          delay(24L)
        }
      }
      keyboardController?.show()
    } else {
      keyboardController?.hide()
      if (pendingFocusFirstResult && !searchBtnFocused && !searchBoxFocused) {
        withFrameNanos {}
        runCatching { searchBoxFocusRequester.requestFocus() }
      }
    }
  }

  LaunchedEffect(isSearchEditing, searchFieldFocused) {
    if (isSearchEditing && !searchFieldFocused && searchFieldAcquiredFocus) {
      delay(80L)
      if (!searchFieldFocused) {
        searchFieldAcquiredFocus = false
        isSearchEditing = false
      }
    }
  }

  LaunchedEffect(pendingFocusFirstResult, citySearchState.isSearching, citySearchState.results) {
    if (pendingFocusFirstResult && !citySearchState.isSearching) {
      if (citySearchState.results.isNotEmpty()) {
        withFrameNanos {}
        runCatching { firstResultFocusRequester.requestFocus() }
      }
      pendingFocusFirstResult = false
    }
  }

  LaunchedEffect(pendingFocusSearchAfterSelect, citySearchState.results) {
    if (pendingFocusSearchAfterSelect && citySearchState.results.isEmpty()) {
      searchFieldFocused = false
      searchFieldAcquiredFocus = false
      isSearchEditing = false
      withFrameNanos {}
      runCatching { searchBoxFocusRequester.requestFocus() }
      pendingFocusSearchAfterSelect = false
    }
  }

  BackHandler(enabled = isSearchEditing) {
    searchFieldFocused = false
    searchFieldAcquiredFocus = false
    isSearchEditing = false
    keyboardController?.hide()
    runCatching { searchBoxFocusRequester.requestFocus() }
  }

  val installedVersion = normalizeVersionTag(BuildConfig.VERSION_NAME).ifBlank { "1.01" }
  val panelTopColor = remember { lerp(MidnightSlate, ElevatedSurface, 0.22f).copy(alpha = 0.97f) }
  val panelBottomColor = remember { lerp(ObsidianBlack, MidnightSlate, 0.78f).copy(alpha = 0.98f) }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(ObsidianBlack.copy(alpha = 0.88f))
        .drawBehind {
          drawRect(
            brush =
              Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(size.width * 0.5f, 0f),
                radius = size.maxDimension * 0.72f,
              )
          )
        }
        .safeDrawingPadding()
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    val useTwoColumns = maxWidth >= 780.dp

    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = if (useTwoColumns) 1080.dp else 760.dp),
      shape = RoundedCornerShape(26.dp),
      color = Color.Transparent,
      border = BorderStroke(1.dp, SoftFrostText.copy(alpha = 0.10f)),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(panelTopColor, panelBottomColor)))
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        SettingsHeaderBar(
          cityName = settings.cityName,
          installedVersion = installedVersion,
          accentColor = accentColor,
          closeButtonFocusRequester = closeButtonFocusRequester,
          onClose = {
            keyboardController?.hide()
            onDismiss()
          },
        )

        SettingsSubDivider()

        val locationsContent: @Composable () -> Unit = {
          LocationsSectionCard(
            settings = settings,
            citySearchState = citySearchState,
            accentColor = accentColor,
            isSearchEditing = isSearchEditing,
            searchBoxFocused = searchBoxFocused,
            searchFieldFocused = searchFieldFocused,
            searchBtnFocused = searchBtnFocused,
            searchBoxFocusRequester = searchBoxFocusRequester,
            searchFieldFocusRequester = searchFieldFocusRequester,
            firstResultFocusRequester = firstResultFocusRequester,
            onSearchBoxFocusChange = { searchBoxFocused = it },
            onSearchFieldFocusChange = { focused ->
              searchFieldFocused = focused
              if (focused) searchFieldAcquiredFocus = true
            },
            onSearchBtnFocusChange = { searchBtnFocused = it },
            onStartEditing = {
              searchFieldAcquiredFocus = false
              isSearchEditing = true
            },
            onSubmitSearch = {
              pendingFocusFirstResult = true
              searchFieldFocused = false
              searchFieldAcquiredFocus = false
              isSearchEditing = false
              keyboardController?.hide()
              onSearchSubmit()
            },
            onSelectCity = { city ->
              searchFieldFocused = false
              searchFieldAcquiredFocus = false
              isSearchEditing = false
              pendingFocusSearchAfterSelect = true
              runCatching { searchBoxFocusRequester.requestFocus() }
              onSelectCity(city)
            },
            onQueryChange = onQueryChange,
            onSelectSavedLocation = onSelectSavedLocation,
            onRemoveSavedLocation = onRemoveSavedLocation,
            onToggleAutoRotateLocations = onToggleAutoRotateLocations,
            liveObsSummary = liveObsSummary,
          )
        }

        val unitsContent: @Composable () -> Unit = {
          UnitsAndClockSectionCard(
            settings = settings,
            accentColor = accentColor,
            onSelectUnit = onSelectUnit,
            onSelectWindUnit = onSelectWindUnit,
            onSelectPrecipitationUnit = onSelectPrecipitationUnit,
            onToggle24Hour = onToggle24Hour,
          )
        }

        val displayPanelsContent: @Composable () -> Unit = {
          DisplayPanelsSectionCard(
            settings = settings,
            activeAlerts = activeAlerts,
            accentColor = accentColor,
            onToggle7DayForecast = onToggle7DayForecast,
            onToggleSevereAlerts = onToggleSevereAlerts,
            onSelectAlertTickerSpeed = onSelectAlertTickerSpeed,
            onToggleBottomBarTemp24h = onToggleBottomBarTemp24h,
            onToggleBottomBarRainfall = onToggleBottomBarRainfall,
            onToggleBottomBarRainChance = onToggleBottomBarRainChance,
            onToggleBottomBarWind = onToggleBottomBarWind,
            onToggleBottomBarFeelsLike = onToggleBottomBarFeelsLike,
            onToggleBottomBarHumidityDew = onToggleBottomBarHumidityDew,
            onToggleBottomBarUvIndex = onToggleBottomBarUvIndex,
            onToggleBottomBarAirQuality = onToggleBottomBarAirQuality,
          )
        }

        val motionContent: @Composable () -> Unit = {
          MotionAndShieldSectionCard(
            settings = settings,
            accentColor = accentColor,
            onSelectDriftMotionMode = onSelectDriftMotionMode,
            onSelectDriftIntensity = onSelectDriftIntensity,
          )
        }

        val appearanceContent: @Composable () -> Unit = {
          AppearanceSectionCard(
            selectedOption = settings.textColorOption,
            accentColor = accentColor,
            onSelectTextColor = onSelectTextColor,
          )
        }

        val weatherDataContent: @Composable () -> Unit = {
          WeatherDataSectionCard(
            accentColor = accentColor,
            onRefreshWeather = onRefreshWeather,
          )
        }

        val updatesContent: @Composable () -> Unit = {
          AppUpdatesSectionCard(
            accentColor = accentColor,
            appUpdateState = appUpdateState,
            onCheckForAppUpdate = onCheckForAppUpdate,
            onDownloadAndInstallUpdate = onDownloadAndInstallUpdate,
            onConsumeAutoInstallLaunch = onConsumeAutoInstallLaunch,
          )
        }

        val systemScreensaverContent: @Composable () -> Unit = {
          SystemScreensaverSectionCard(
            accentColor = accentColor,
            isScreensaverSet = screensaverSet,
            hasSecureSettingsPermission = hasSecureSettingsPerm,
            hasWriteSettingsPermission = hasWriteSettingsPerm,
            currentTimeoutMs = systemScreensaverTimeoutMs,
            onRefreshSystemState = refreshSystemScreensaverState,
          )
        }

        if (useTwoColumns) {
          val leftColumnFocusRegistry = remember { ColumnFocusRegistry() }
          val rightColumnFocusRegistry = remember { ColumnFocusRegistry() }
          val rowTolerancePx = with(LocalDensity.current) { 18.dp.toPx() }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            CompositionLocalProvider(LocalColumnFocusRegistry provides leftColumnFocusRegistry) {
              Column(
                modifier =
                  Modifier.weight(1f)
                    .onGloballyPositioned { leftColumnFocusRegistry.columnCoords = it }
                    .onSizeChanged { leftColumnFocusRegistry.columnWidthPx = it.width.toFloat() }
                    .onPreviewKeyEvent { event ->
                      leftColumnFocusRegistry.handleVerticalKeyEvent(
                        event = event,
                        rowTolerancePx = rowTolerancePx,
                        onExitTop = { closeButtonFocusRequester.requestFocus() },
                      )
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                if (!screensaverSet) {
                  systemScreensaverContent()
                }
                locationsContent()
                displayPanelsContent()
                if (screensaverSet) {
                  systemScreensaverContent()
                }
              }
            }

            CompositionLocalProvider(LocalColumnFocusRegistry provides rightColumnFocusRegistry) {
              Column(
                modifier =
                  Modifier.weight(1f)
                    .onGloballyPositioned { rightColumnFocusRegistry.columnCoords = it }
                    .onSizeChanged { rightColumnFocusRegistry.columnWidthPx = it.width.toFloat() }
                    .onPreviewKeyEvent { event ->
                      rightColumnFocusRegistry.handleRightKeyEvent(event) ||
                        rightColumnFocusRegistry.handleVerticalKeyEvent(
                          event = event,
                          rowTolerancePx = rowTolerancePx,
                          onExitTop = { closeButtonFocusRequester.requestFocus() },
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                unitsContent()
                motionContent()
                appearanceContent()
                weatherDataContent()
                updatesContent()
              }
            }
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (!screensaverSet) {
              systemScreensaverContent()
            }
            locationsContent()
            unitsContent()
            displayPanelsContent()
            motionContent()
            appearanceContent()
            weatherDataContent()
            updatesContent()
            if (screensaverSet) {
              systemScreensaverContent()
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsHeaderBar(
  cityName: String,
  installedVersion: String,
  accentColor: Color,
  closeButtonFocusRequester: FocusRequester,
  onClose: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
              Brush.linearGradient(
                listOf(accentColor.copy(alpha = 0.24f), accentColor.copy(alpha = 0.08f))
              )
            )
            .border(1.dp, accentColor.copy(alpha = 0.36f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_shield),
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "PlasmaGuard Weather",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.SemiBold,
          color = SoftFrostText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SectionBadge(
            text = cityName,
            textColor = SoftFrostText.copy(alpha = 0.90f),
            containerColor = accentColor.copy(alpha = 0.12f),
            borderColor = accentColor.copy(alpha = 0.28f),
            icon = Icons.Rounded.LocationOn,
          )
          SectionBadge(
            text = "v$installedVersion",
            textColor = MutedSlateText,
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    var closeFocused by remember { mutableStateOf(false) }
    val closeScale by
      animateFloatAsState(
        targetValue = if (closeFocused) 1.08f else 1f,
        label = "close_scale",
      )
    IconButton(
      onClick = onClose,
      modifier =
        Modifier.scale(closeScale)
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .background(
            if (closeFocused) lerp(ElevatedSurface, BrightGold, 0.20f)
            else ElevatedSurface.copy(alpha = 0.72f),
            CircleShape,
          )
          .border(
            width = if (closeFocused) 2.5.dp else 1.dp,
            color = if (closeFocused) BrightGold else SettingsControlBorder,
            shape = CircleShape,
          )
          .focusRequester(closeButtonFocusRequester)
          .onFocusChanged { closeFocused = it.isFocused || it.hasFocus }
          .testTag("close_settings_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Close,
        contentDescription = "Resume screensaver",
        tint = if (closeFocused) BrightGold else SoftFrostText,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationsSectionCard(
  settings: UserSettings,
  citySearchState: CitySearchUiState,
  accentColor: Color,
  isSearchEditing: Boolean,
  searchBoxFocused: Boolean,
  searchFieldFocused: Boolean,
  searchBtnFocused: Boolean,
  searchBoxFocusRequester: FocusRequester,
  searchFieldFocusRequester: FocusRequester,
  firstResultFocusRequester: FocusRequester,
  onSearchBoxFocusChange: (Boolean) -> Unit,
  onSearchFieldFocusChange: (Boolean) -> Unit,
  onSearchBtnFocusChange: (Boolean) -> Unit,
  onStartEditing: () -> Unit,
  onSubmitSearch: () -> Unit,
  onSelectCity: (CitySearchResult) -> Unit,
  onQueryChange: (String) -> Unit,
  onSelectSavedLocation: (SavedLocation) -> Unit,
  onRemoveSavedLocation: (SavedLocation) -> Unit,
  onToggleAutoRotateLocations: (Boolean) -> Unit,
  liveObsSummary: String? = null,
) {
  SettingsSectionCard {
    SectionHeader(
      icon = Icons.Rounded.LocationOn,
      title = "Locations",
      tint = accentColor,
      badgeText = "${settings.savedLocations.size} / $MAX_SAVED_LOCATIONS",
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val isSearchHighlighted = searchBoxFocused || isSearchEditing || searchFieldFocused
      val searchScale by
        animateFloatAsState(
          targetValue = if (isSearchHighlighted) 1.015f else 1f,
          label = "search_scale",
        )
      Box(
        modifier = Modifier.weight(1f).scale(searchScale).defaultMinSize(minHeight = 48.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        Surface(
          modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
          shape = RoundedCornerShape(12.dp),
          color =
            if (isSearchHighlighted) lerp(ElevatedSurface, BrightGold, 0.14f)
            else ObsidianBlack.copy(alpha = 0.42f),
          border =
            BorderStroke(
              width = if (isSearchHighlighted) 2.5.dp else 1.dp,
              color = if (isSearchHighlighted) BrightGold else SettingsControlBorder,
            ),
        ) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            BasicTextField(
              value = citySearchState.query,
              onValueChange = onQueryChange,
              enabled = isSearchEditing,
              readOnly = !isSearchEditing,
              modifier =
                Modifier.fillMaxWidth()
                  .columnFocusable(
                    key = "city_search_field",
                    focusRequester = searchFieldFocusRequester,
                    enabled = isSearchEditing,
                    attachFocusRequester = false,
                  )
                  .focusRequester(searchFieldFocusRequester)
                  .onFocusChanged { focusState ->
                    onSearchFieldFocusChange(focusState.isFocused || focusState.hasFocus)
                  }
                  .then(if (isSearchEditing) Modifier.testTag("city_search_input") else Modifier),
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyLarge.copy(color = SoftFrostText),
              cursorBrush = SolidColor(BrightGold),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
              decorationBox = { innerTextField ->
                Box(
                  modifier = Modifier.fillMaxWidth(),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  if (citySearchState.query.isEmpty()) {
                    Text(
                      text =
                        if (isSearchEditing) "Type address, city, or zip..."
                        else "Search address, city, or zip (tap or OK)",
                      style = MaterialTheme.typography.bodyMedium,
                      color = SettingsHelperColor,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  innerTextField()
                }
              },
            )
          }
        }

        // Overlay interceptor sits ABOVE Surface while !isSearchEditing so both mouse/touch taps
        // in the emulator and TV D-pad OK reliably enter edit mode and open the soft keyboard.
        if (!isSearchEditing) {
          Box(
            modifier =
              Modifier.matchParentSize()
                .clip(RoundedCornerShape(12.dp))
                .columnFocusable(
                  key = "city_search_box",
                  focusRequester = searchBoxFocusRequester,
                  enabled = true,
                  attachFocusRequester = false,
                )
                .focusRequester(searchBoxFocusRequester)
                .focusProperties { canFocus = !searchFieldFocused }
                .onFocusChanged { onSearchBoxFocusChange(it.isFocused) }
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                ) {
                  onStartEditing()
                }
                .testTag("city_search_input"),
          )
        }
      }

      val searchBtnScale by
        animateFloatAsState(
          targetValue = if (searchBtnFocused) 1.05f else 1f,
          label = "search_btn_scale",
        )
      val searchBtnFocusRequester = remember { FocusRequester() }
      Button(
        onClick = {
          if (!citySearchState.isSearching) onSubmitSearch()
        },
        modifier =
          Modifier.height(48.dp)
            .scale(searchBtnScale)
            .columnFocusable(key = "city_search_button", focusRequester = searchBtnFocusRequester)
            .onFocusChanged { onSearchBtnFocusChange(it.isFocused || it.hasFocus) }
            .testTag("city_search_button"),
        shape = RoundedCornerShape(12.dp),
        border = if (searchBtnFocused) BorderStroke(2.5.dp, BrightGold) else null,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = ObsidianBlack,
          ),
      ) {
        if (citySearchState.isSearching) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = ObsidianBlack,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search street address, city, or zip code",
          )
        }
      }
    }

    if (citySearchState.statusMessage != null) {
      Text(
        text = citySearchState.statusMessage,
        style = MaterialTheme.typography.bodySmall,
        color = SoftFrostText.copy(alpha = 0.9f),
      )
    }

    if (citySearchState.results.isNotEmpty()) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBlack.copy(alpha = 0.45f))
            .border(1.dp, SettingsControlBorder, RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "Suggestions (press Down or Search to select)",
          style = MaterialTheme.typography.labelSmall,
          color = SettingsHelperColor,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
        citySearchState.results.take(5).forEachIndexed { index, city ->
          var focused by remember { mutableStateOf(false) }
          val resultRequester =
            if (index == 0) firstResultFocusRequester
            else remember(index) { FocusRequester() }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .background(
                  if (focused) lerp(ElevatedSurface, BrightGold, 0.16f) else Color.Transparent
                )
                .border(
                  width = if (focused) 2.5.dp else 0.dp,
                  color = if (focused) BrightGold else Color.Transparent,
                  shape = RoundedCornerShape(10.dp),
                )
                .columnFocusable(
                  key = "city_result_$index",
                  focusRequester = resultRequester,
                  attachFocusRequester = index != 0,
                )
                .then(if (index == 0) Modifier.focusRequester(firstResultFocusRequester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .clickable { onSelectCity(city) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("city_result_item"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            val (primaryLine, secondaryLine) = formatSearchSuggestionLines(city)
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
              Text(
                text = primaryLine,
                style = MaterialTheme.typography.bodyMedium,
                color = SoftFrostText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!secondaryLine.isNullOrBlank()) {
                Text(
                  text = secondaryLine,
                  style = MaterialTheme.typography.labelSmall,
                  color = SettingsHelperColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Save", style = MaterialTheme.typography.labelLarge, color = accentColor)
          }
        }
      }
    }

    if (settings.savedLocations.isNotEmpty()) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        settings.savedLocations.forEach { saved ->
          val isCurrent = saved.matches(settings.latitude, settings.longitude)
          SavedLocationPill(
            location = saved,
            selected = isCurrent,
            canRemove = settings.savedLocations.size > 1,
            accentColor = accentColor,
            onSelect = { onSelectSavedLocation(saved) },
            onRemove = { onRemoveSavedLocation(saved) },
          )
        }
      }
    }

    SettingsSubDivider()

    TvSelectableChip(
      label = if (settings.autoRotateLocations) "Auto-Rotate Cities: ON (2 min)" else "Auto-Rotate Cities: OFF",
      selected = settings.autoRotateLocations,
      accentColor = accentColor,
      leadingIcon = ImageVector.vectorResource(R.drawable.ic_sync),
      modifier = Modifier.fillMaxWidth(),
      centerContent = false,
      testTag = "auto_rotate_locations_chip",
      onClick = { onToggleAutoRotateLocations(!settings.autoRotateLocations) },
    )

    Text(
      text =
        if (settings.savedLocations.size > 1) {
          "D-pad Left / Right swaps your ${settings.savedLocations.size} saved locations • Up / Down steps the bottom bar."
        } else {
          "Save up to 5 locations above (address stays here; Hero shows city only)."
        },
      style = MaterialTheme.typography.labelSmall,
      color = SettingsHelperColor,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (!liveObsSummary.isNullOrBlank()) {
        Text(
          text = liveObsSummary,
          style = MaterialTheme.typography.labelSmall,
          color = accentColor.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).testTag("live_obs_source_text"),
        )
        Spacer(modifier = Modifier.width(8.dp))
      }
      Text(
        text = "Search © OpenStreetMap / Photon",
        style = MaterialTheme.typography.labelSmall,
        color = SettingsHelperColor.copy(alpha = 0.72f),
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun UnitsAndClockSectionCard(
  settings: UserSettings,
  accentColor: Color,
  onSelectUnit: (TemperatureUnit) -> Unit,
  onSelectWindUnit: (WindSpeedUnit) -> Unit,
  onSelectPrecipitationUnit: (PrecipitationUnit) -> Unit,
  onToggle24Hour: (Boolean) -> Unit,
) {
  SettingsSectionCard {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_schedule),
      title = "Units & Clock",
      tint = accentColor,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TvCyclerTile(
        label = "Temp",
        value = if (settings.temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C",
        accentColor = accentColor,
        modifier = Modifier.weight(1f),
        testTag = "unit_toggle_chip",
        onClick = {
          val next =
            if (settings.temperatureUnit == TemperatureUnit.FAHRENHEIT) TemperatureUnit.CELSIUS
            else TemperatureUnit.FAHRENHEIT
          onSelectUnit(next)
        },
      )
      TvCyclerTile(
        label = "Wind",
        value = if (settings.windSpeedUnit == WindSpeedUnit.MPH) "mph" else "kph",
        accentColor = accentColor,
        modifier = Modifier.weight(1f),
        testTag = "wind_unit_toggle_chip",
        onClick = {
          val next =
            if (settings.windSpeedUnit == WindSpeedUnit.MPH) WindSpeedUnit.KPH
            else WindSpeedUnit.MPH
          onSelectWindUnit(next)
        },
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TvCyclerTile(
        label = "Rain",
        value = settings.precipitationUnit.label,
        accentColor = accentColor,
        modifier = Modifier.weight(1f),
        testTag = "precip_unit_toggle_chip",
        onClick = {
          val next =
            if (settings.precipitationUnit == PrecipitationUnit.INCHES) PrecipitationUnit.MILLIMETERS
            else PrecipitationUnit.INCHES
          onSelectPrecipitationUnit(next)
        },
      )
      TvCyclerTile(
        label = "Clock",
        value = if (settings.use24HourClock) "24-Hour" else "12-Hour",
        accentColor = accentColor,
        modifier = Modifier.weight(1f),
        testTag = "clock_toggle_chip",
        onClick = { onToggle24Hour(!settings.use24HourClock) },
      )
    }
  }
}

@Composable
private fun DisplayPanelsSectionCard(
  settings: UserSettings,
  activeAlerts: List<WeatherAlert>,
  accentColor: Color,
  onToggle7DayForecast: (Boolean) -> Unit,
  onToggleSevereAlerts: (Boolean) -> Unit,
  onSelectAlertTickerSpeed: (AlertTickerSpeed) -> Unit,
  onToggleBottomBarTemp24h: (Boolean) -> Unit,
  onToggleBottomBarRainfall: (Boolean) -> Unit,
  onToggleBottomBarRainChance: (Boolean) -> Unit,
  onToggleBottomBarWind: (Boolean) -> Unit,
  onToggleBottomBarFeelsLike: (Boolean) -> Unit,
  onToggleBottomBarHumidityDew: (Boolean) -> Unit,
  onToggleBottomBarUvIndex: (Boolean) -> Unit,
  onToggleBottomBarAirQuality: (Boolean) -> Unit,
) {
  val enabledBottomBarCount =
    listOf(
      settings.showBottomBarTemp24h,
      settings.showBottomBarRainfall,
      settings.showBottomBarRainChance,
      settings.showBottomBarWind,
      settings.showBottomBarFeelsLike,
      settings.showBottomBarHumidityDew,
      settings.showBottomBarUvIndex,
      settings.showBottomBarAirQuality,
    ).count { it }

  SettingsSectionCard {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_dashboard_customize),
      title = "Display Panels & Alerts",
      tint = accentColor,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TvSelectableChip(
        label = if (settings.show7DayForecast) "7-Day Forecast: ON" else "7-Day Forecast: OFF",
        selected = settings.show7DayForecast,
        accentColor = accentColor,
        modifier = Modifier.weight(1f),
        centerContent = true,
        testTag = "toggle_7day_chip",
        onClick = { onToggle7DayForecast(!settings.show7DayForecast) },
      )
      TvSelectableChip(
        label = if (settings.showSevereWeatherAlerts) "Severe Alerts: ON" else "Severe Alerts: OFF",
        selected = settings.showSevereWeatherAlerts,
        accentColor = accentColor,
        leadingIcon = ImageVector.vectorResource(R.drawable.ic_warning_amber),
        modifier = Modifier.weight(1f),
        centerContent = true,
        testTag = "toggle_severe_alerts_chip",
        onClick = { onToggleSevereAlerts(!settings.showSevereWeatherAlerts) },
      )
    }

    if (settings.showSevereWeatherAlerts) {
      val hasActive = activeAlerts.isNotEmpty()
      val alertSummary =
        if (hasActive) {
          "Active advisory for ${settings.cityName}: ${activeAlerts.joinToString(" • ") { it.event }}"
        } else {
          "No active severe weather alerts for ${settings.cityName}."
        }
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (hasActive) WarmAmber.copy(alpha = 0.10f) else ObsidianBlack.copy(alpha = 0.36f),
        border =
          BorderStroke(
            width = 1.dp,
            color = if (hasActive) WarmAmber.copy(alpha = 0.32f) else SettingsInnerHairline,
          ),
      ) {
        Text(
          text = alertSummary,
          style = MaterialTheme.typography.labelSmall,
          color = if (hasActive) WarmAmber else SettingsHelperColor,
          modifier =
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("active_advisory_status_text"),
        )
      }

      Column(
        modifier = Modifier.fillMaxWidth().testTag("alert_ticker_speed_group"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubSectionLabel(title = "Severe Alerts Ticker Speed")
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AlertTickerSpeed.entries.forEach { speed ->
            TvSelectableChip(
              label = speed.label,
              selected = settings.alertTickerSpeed == speed,
              accentColor = accentColor,
              modifier = Modifier.weight(1f),
              centerContent = true,
              compactPadding = true,
              testTag = "alert_speed_${speed.name.lowercase()}_chip",
              onClick = { onSelectAlertTickerSpeed(speed) },
            )
          }
        }
      }
    }

    SettingsSubDivider()

    Column(
      modifier = Modifier.fillMaxWidth().testTag("bottom_bar_settings_group"),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SubSectionLabel(
        title = "Bottom Bar",
        trailingText =
          if (enabledBottomBarCount == 0) "Hidden (all off)"
          else "$enabledBottomBarCount / 8 enabled",
      )

      // Row 1 (Default ON): 24h Temp | Rainfall / hr
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvSelectableChip(
          label = if (settings.showBottomBarTemp24h) "24h Temp: ON" else "24h Temp: OFF",
          selected = settings.showBottomBarTemp24h,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_temp_24h_chip",
          onClick = { onToggleBottomBarTemp24h(!settings.showBottomBarTemp24h) },
        )
        TvSelectableChip(
          label = if (settings.showBottomBarRainfall) "Rainfall / hr: ON" else "Rainfall / hr: OFF",
          selected = settings.showBottomBarRainfall,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_rainfall_chip",
          onClick = { onToggleBottomBarRainfall(!settings.showBottomBarRainfall) },
        )
      }

      // Row 2 (Default ON): Rain Chance | Wind
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvSelectableChip(
          label = if (settings.showBottomBarRainChance) "Rain Chance: ON" else "Rain Chance: OFF",
          selected = settings.showBottomBarRainChance,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_rain_chance_chip",
          onClick = { onToggleBottomBarRainChance(!settings.showBottomBarRainChance) },
        )
        TvSelectableChip(
          label = if (settings.showBottomBarWind) "Wind: ON" else "Wind: OFF",
          selected = settings.showBottomBarWind,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_wind_chip",
          onClick = { onToggleBottomBarWind(!settings.showBottomBarWind) },
        )
      }

      // Row 3 (Default OFF): Feels Like | Humidity / Dew
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvSelectableChip(
          label = if (settings.showBottomBarFeelsLike) "Feels Like: ON" else "Feels Like: OFF",
          selected = settings.showBottomBarFeelsLike,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_feels_like_chip",
          onClick = { onToggleBottomBarFeelsLike(!settings.showBottomBarFeelsLike) },
        )
        TvSelectableChip(
          label = if (settings.showBottomBarHumidityDew) "Humidity / Dew: ON" else "Humidity / Dew: OFF",
          selected = settings.showBottomBarHumidityDew,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_humidity_dew_chip",
          onClick = { onToggleBottomBarHumidityDew(!settings.showBottomBarHumidityDew) },
        )
      }

      // Row 4 (Default OFF): UV Index | Air Quality
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvSelectableChip(
          label = if (settings.showBottomBarUvIndex) "UV Index: ON" else "UV Index: OFF",
          selected = settings.showBottomBarUvIndex,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_uv_index_chip",
          onClick = { onToggleBottomBarUvIndex(!settings.showBottomBarUvIndex) },
        )
        TvSelectableChip(
          label = if (settings.showBottomBarAirQuality) "Air Quality: ON" else "Air Quality: OFF",
          selected = settings.showBottomBarAirQuality,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "toggle_bottom_bar_air_quality_chip",
          onClick = { onToggleBottomBarAirQuality(!settings.showBottomBarAirQuality) },
        )
      }
    }
  }
}

@Composable
private fun MotionAndShieldSectionCard(
  settings: UserSettings,
  accentColor: Color,
  onSelectDriftMotionMode: (DriftMotionMode) -> Unit,
  onSelectDriftIntensity: (DriftIntensity) -> Unit,
) {
  SettingsSectionCard {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_open_with),
      title = "Motion & Burn-In Shield",
      tint = accentColor,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      DriftMotionMode.entries.forEach { motionMode ->
        TvSelectableChip(
          label = motionMode.label,
          selected = settings.driftMotionMode == motionMode,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "motion_mode_${motionMode.name.lowercase()}_chip",
          onClick = { onSelectDriftMotionMode(motionMode) },
        )
      }
    }

    Text(
      text =
        "Clockwise glides around the perimeter; DVD Bounce rebounds diagonally; Brush Stroke sweeps straight down and up, stepping sideways at each edge and reversing at the borders.",
      style = MaterialTheme.typography.labelSmall,
      color = SettingsHelperColor,
    )

    SettingsSubDivider()

    SubSectionLabel(
      title = "Drift Speed",
      leadingIcon = ImageVector.vectorResource(R.drawable.ic_shield),
      iconTint = accentColor,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      DriftIntensity.entries.forEach { mode ->
        TvSelectableChip(
          label = mode.label,
          selected = settings.driftIntensity == mode,
          accentColor = accentColor,
          modifier = Modifier.weight(1f),
          centerContent = true,
          compactPadding = true,
          testTag = "drift_${mode.name.lowercase()}_chip",
          onClick = { onSelectDriftIntensity(mode) },
        )
      }
    }
  }
}
