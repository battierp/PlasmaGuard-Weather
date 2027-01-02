package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.data.model.TextColorOption
import com.example.data.model.normalizeVersionTag
import com.example.data.update.AppUpdateManager
import com.example.dream.ADB_AMBIENT_MODE_COMMAND
import com.example.dream.ADB_GRANT_SECURE_SETTINGS_COMMAND
import com.example.dream.ADB_GRANT_WRITE_SETTINGS_COMMAND
import com.example.dream.ADB_SCREENSAVER_COMMAND
import com.example.dream.AMBIENT_MODE_COMPONENT_NAME
import com.example.dream.SCREENSAVER_COMPONENT_NAME
import com.example.dream.SCREENSAVER_TIMEOUT_PRESETS
import com.example.dream.applySystemScreensaverComponent
import com.example.dream.applySystemScreensaverTimeoutMs
import com.example.dream.buildScreensaverTimeoutAdbCommand
import com.example.dream.formatScreensaverTimeoutLabel
import com.example.dream.openSystemScreensaverSettings
import com.example.ui.AppUpdateUiState
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.BrightCobalt
import com.example.ui.theme.BrightCoral
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SeafoamTeal
import com.example.ui.theme.SoftAmethyst
import com.example.ui.theme.SoftFrostText

@Composable
internal fun AppearanceSectionCard(
  selectedOption: TextColorOption,
  accentColor: Color,
  onSelectTextColor: (TextColorOption) -> Unit,
) {
  SettingsSectionCard {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_palette),
      title = "Appearance",
      tint = accentColor,
      badgeText = selectedOption.label,
    )
    TextColorDropdown(
      selectedOption = selectedOption,
      accentColor = accentColor,
      onSelectOption = onSelectTextColor,
    )
  }
}

@Composable
internal fun WeatherDataSectionCard(
  accentColor: Color,
  onRefreshWeather: () -> Unit,
) {
  SettingsSectionCard {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_sync),
      title = "Weather Data",
      tint = accentColor,
      badgeText = "Every 20m",
    )

    var refreshFocused by remember { mutableStateOf(false) }
    val refreshFocusRequester = remember { FocusRequester() }
    val refreshScale by
      animateFloatAsState(
        targetValue = if (refreshFocused) 1.025f else 1f,
        label = "refresh_scale",
      )
    OutlinedButton(
      onClick = onRefreshWeather,
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .scale(refreshScale)
          .columnFocusable(key = "refresh_weather_button", focusRequester = refreshFocusRequester)
          .onFocusChanged { refreshFocused = it.isFocused || it.hasFocus }
          .testTag("refresh_weather_button"),
      shape = RoundedCornerShape(12.dp),
      border =
        BorderStroke(
          width = if (refreshFocused) 2.5.dp else 1.dp,
          color = if (refreshFocused) BrightGold else accentColor.copy(alpha = 0.45f),
        ),
      colors =
        ButtonDefaults.outlinedButtonColors(
          containerColor =
            if (refreshFocused) lerp(ElevatedSurface, BrightGold, 0.16f)
            else accentColor.copy(alpha = 0.12f),
        ),
    ) {
      Icon(
        imageVector = Icons.Rounded.Refresh,
        contentDescription = null,
        tint = if (refreshFocused) BrightGold else accentColor,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Refresh Weather",
        color = SoftFrostText,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Text(
      text =
        "Weather updates automatically when the screensaver starts and every 20m. Use Refresh Weather if you need an instant refresh or if data didn't load.",
      style = MaterialTheme.typography.bodySmall,
      color = SettingsHelperColor,
      modifier = Modifier.testTag("refresh_weather_helper_text"),
    )

    SettingsSubDivider()

    Text(
      text = "Forecast Data: Open-Meteo & NOAA/NWS Live Alerts",
      style = MaterialTheme.typography.labelSmall,
      color = MutedSlateText.copy(alpha = 0.68f),
      modifier = Modifier.testTag("forecast_data_attribution_text"),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemScreensaverSectionCard(
  accentColor: Color,
  isScreensaverSet: Boolean,
  hasSecureSettingsPermission: Boolean = false,
  hasWriteSettingsPermission: Boolean = false,
  currentTimeoutMs: Long? = null,
  onRefreshSystemState: () -> Unit = {},
) {
  val context = LocalContext.current
  var launchError by remember { mutableStateOf<String?>(null) }
  var actionMessage by remember { mutableStateOf<String?>(null) }
  var actionError by remember { mutableStateOf<String?>(null) }
  var buttonFocused by remember { mutableStateOf(false) }
  var applyBtnFocused by remember { mutableStateOf(false) }
  val buttonFocusRequester = remember { FocusRequester() }
  val applyBtnFocusRequester = remember { FocusRequester() }
  val buttonScale by
    animateFloatAsState(
      targetValue = if (buttonFocused) 1.025f else 1f,
      label = "system_screensaver_scale",
    )

  SettingsSectionCard(
    modifier = Modifier.testTag("system_screensaver_card"),
  ) {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_tv),
      title = "System Screensaver",
      tint = accentColor,
      badgeText = if (isScreensaverSet) "Active" else "Not Set",
      badgeColor = if (isScreensaverSet) SeafoamTeal else BrightGold,
      badgeContainerColor =
        if (isScreensaverSet) SeafoamTeal.copy(alpha = 0.14f)
        else BrightGold.copy(alpha = 0.14f),
    )

    OutlinedButton(
      onClick = {
        launchError = null
        openSystemScreensaverSettings(context).onFailure { err ->
          launchError =
            err.localizedMessage ?: "Unable to open system screensaver settings on this device."
        }
      },
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .scale(buttonScale)
          .columnFocusable(
            key = "open_system_screensaver_settings_button",
            focusRequester = buttonFocusRequester,
          )
          .onFocusChanged { buttonFocused = it.isFocused || it.hasFocus }
          .testTag("open_system_screensaver_settings_button"),
      shape = RoundedCornerShape(12.dp),
      border =
        BorderStroke(
          width = if (buttonFocused) 2.5.dp else 1.dp,
          color = if (buttonFocused) BrightGold else SettingsControlBorder,
        ),
      colors =
        ButtonDefaults.outlinedButtonColors(
          containerColor =
            if (buttonFocused) lerp(ElevatedSurface, BrightGold, 0.16f)
            else ElevatedSurface.copy(alpha = 0.56f),
        ),
    ) {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_tv),
        contentDescription = null,
        tint = if (buttonFocused) BrightGold else accentColor,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Open Screensaver Settings",
        color = SoftFrostText,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (launchError != null) {
      Text(
        text = launchError!!,
        style = MaterialTheme.typography.bodySmall,
        color = BrightCoral,
        modifier = Modifier.testTag("system_screensaver_error_text"),
      )
    }

    SettingsSubDivider()

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "For newer Android TVs that don't allow manual setting of screensaver",
        style = MaterialTheme.typography.labelMedium,
        color = SoftFrostText.copy(alpha = 0.92f),
        fontWeight = FontWeight.Medium,
      )

      Text(
        text = "Current screensaver timer: ${formatScreensaverTimeoutLabel(currentTimeoutMs)}",
        style = MaterialTheme.typography.labelSmall,
        color = accentColor.copy(alpha = 0.90f),
        modifier = Modifier.testTag("current_screensaver_timer_text"),
      )

      if (hasSecureSettingsPermission) {
        OutlinedButton(
          onClick = {
            actionError = null
            actionMessage = null
            val targetComponent =
              if (isScreensaverSet) AMBIENT_MODE_COMPONENT_NAME else SCREENSAVER_COMPONENT_NAME
            applySystemScreensaverComponent(context, targetComponent)
              .onSuccess {
                actionMessage =
                  if (isScreensaverSet) "Restored Google TV Ambient Mode."
                  else "PlasmaGuard Weather set as system screensaver."
                onRefreshSystemState()
              }
              .onFailure { err ->
                actionError = err.localizedMessage ?: "Unable to update system screensaver."
              }
          },
          modifier =
            Modifier.fillMaxWidth()
              .height(48.dp)
              .columnFocusable(
                key = "apply_system_screensaver_button",
                focusRequester = applyBtnFocusRequester,
              )
              .onFocusChanged { applyBtnFocused = it.isFocused || it.hasFocus }
              .testTag("apply_system_screensaver_button"),
          shape = RoundedCornerShape(12.dp),
          border =
            BorderStroke(
              width = if (applyBtnFocused) 2.5.dp else 1.dp,
              color =
                if (applyBtnFocused) BrightGold
                else if (isScreensaverSet) SettingsControlBorder
                else accentColor.copy(alpha = 0.65f),
            ),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor =
                if (applyBtnFocused) lerp(ElevatedSurface, BrightGold, 0.16f)
                else if (isScreensaverSet) ElevatedSurface.copy(alpha = 0.56f)
                else accentColor.copy(alpha = 0.16f),
            ),
        ) {
          Text(
            text = if (isScreensaverSet) "Restore Ambient Mode" else "Set as Screensaver",
            color = SoftFrostText,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (hasWriteSettingsPermission) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Screensaver Timer",
            style = MaterialTheme.typography.labelSmall,
            color = SettingsHelperColor,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SCREENSAVER_TIMEOUT_PRESETS.forEach { preset ->
              val selected = currentTimeoutMs == preset.timeoutMs
              var chipFocused by remember { mutableStateOf(false) }
              val chipFocusRequester = remember(preset.timeoutMs) { FocusRequester() }
              Surface(
                onClick = {
                  actionError = null
                  actionMessage = null
                  applySystemScreensaverTimeoutMs(context, preset.timeoutMs)
                    .onSuccess {
                      actionMessage = "Screensaver timer set to ${preset.displayLabel}."
                      onRefreshSystemState()
                    }
                    .onFailure { err ->
                      actionError = err.localizedMessage ?: "Unable to update screensaver timer."
                    }
                },
                shape = RoundedCornerShape(10.dp),
                color =
                  when {
                    chipFocused -> lerp(ElevatedSurface, BrightGold, 0.18f)
                    selected -> accentColor.copy(alpha = 0.22f)
                    else -> ElevatedSurface.copy(alpha = 0.52f)
                  },
                border =
                  BorderStroke(
                    width = if (chipFocused) 2.5.dp else 1.dp,
                    color =
                      when {
                        chipFocused -> BrightGold
                        selected -> accentColor
                        else -> SettingsControlBorder
                      },
                  ),
                modifier =
                  Modifier.height(48.dp)
                    .columnFocusable(
                      key = "screensaver_timeout_chip_${preset.timeoutMs}",
                      focusRequester = chipFocusRequester,
                    )
                    .onFocusChanged { chipFocused = it.isFocused || it.hasFocus }
                    .testTag("screensaver_timeout_chip_${preset.timeoutMs}"),
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = preset.shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected || chipFocused) SoftFrostText else MutedSlateText,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      if (actionMessage != null) {
        Text(
          text = actionMessage!!,
          style = MaterialTheme.typography.bodySmall,
          color = SeafoamTeal,
          modifier = Modifier.testTag("system_screensaver_action_message"),
        )
      }
      if (actionError != null) {
        Text(
          text = actionError!!,
          style = MaterialTheme.typography.bodySmall,
          color = BrightCoral,
          modifier = Modifier.testTag("system_screensaver_action_error"),
        )
      }

      if (!hasSecureSettingsPermission || !hasWriteSettingsPermission) {
        Text(
          text =
            "Enable Developer options → USB / Network debugging, then run once over ADB to unlock in-app controls:",
          style = MaterialTheme.typography.labelSmall,
          color = SettingsHelperColor,
        )
        if (!hasSecureSettingsPermission) {
          AdbCommandBox(
            command = ADB_GRANT_SECURE_SETTINGS_COMMAND,
            accentColor = accentColor,
            testTag = "adb_grant_secure_settings_text",
          )
        }
        if (!hasWriteSettingsPermission) {
          AdbCommandBox(
            command = ADB_GRANT_WRITE_SETTINGS_COMMAND,
            accentColor = accentColor,
            testTag = "adb_grant_write_settings_text",
          )
        }
      }

      Text(
        text =
          when {
            isScreensaverSet -> "Or switch back to Google TV Ambient Mode over ADB (all one line):"
            hasSecureSettingsPermission -> "Or set directly over ADB (all one line):"
            else -> "Or set directly over ADB without granting permissions (plus optional 5 min timer):"
          },
        style = MaterialTheme.typography.labelSmall,
        color = SettingsHelperColor,
      )
      AdbCommandBox(
        command = if (isScreensaverSet) ADB_AMBIENT_MODE_COMMAND else ADB_SCREENSAVER_COMMAND,
        accentColor = accentColor,
        testTag = "adb_screensaver_command_text",
      )
      if (!hasWriteSettingsPermission) {
        AdbCommandBox(
          command = buildScreensaverTimeoutAdbCommand(300_000L),
          accentColor = accentColor.copy(alpha = 0.78f),
          testTag = "adb_screensaver_timeout_command_text",
        )
      }
    }
  }
}

@Composable
private fun AdbCommandBox(
  command: String,
  accentColor: Color,
  testTag: String,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = ObsidianBlack.copy(alpha = 0.58f),
    border = BorderStroke(1.dp, SettingsControlBorder),
  ) {
    Text(
      text = command,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = FontFamily.Monospace,
          lineHeight = 16.sp,
        ),
      color = accentColor.copy(alpha = 0.92f),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp).testTag(testTag),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppUpdatesSectionCard(
  accentColor: Color,
  appUpdateState: AppUpdateUiState,
  onCheckForAppUpdate: () -> Unit,
  onDownloadAndInstallUpdate: (String, String) -> Unit,
  onConsumeAutoInstallLaunch: () -> Unit,
) {
  val context = LocalContext.current
  val installedVersion = normalizeVersionTag(BuildConfig.VERSION_NAME).ifBlank { "1.01" }
  var installActionError by remember(appUpdateState) { mutableStateOf<String?>(null) }
  var keepFocusInUpdates by remember { mutableStateOf(false) }
  val checkUpdateFocusRequester = remember { FocusRequester() }
  val downloadUpdateFocusRequester = remember { FocusRequester() }
  val grantPermissionFocusRequester = remember { FocusRequester() }
  val installApkFocusRequester = remember { FocusRequester() }
  var canInstallUnknownApps by remember {
    mutableStateOf(AppUpdateManager.canRequestPackageInstalls(context))
  }
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        canInstallUnknownApps = AppUpdateManager.canRequestPackageInstalls(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(appUpdateState, canInstallUnknownApps) {
    if (
      appUpdateState is AppUpdateUiState.ReadyToInstall &&
        appUpdateState.autoLaunchInstall &&
        canInstallUnknownApps
    ) {
      onConsumeAutoInstallLaunch()
      AppUpdateManager.launchApkInstallViaIntent(
          context = context,
          apkFile = appUpdateState.apkFile,
        )
        .onFailure { err ->
          installActionError =
            err.localizedMessage ?: "Unable to start Android package installer."
        }
    }
  }

  val updateFocusPhase =
    when (appUpdateState) {
      is AppUpdateUiState.Idle -> "idle_$canInstallUnknownApps"
      is AppUpdateUiState.Checking -> "checking_$canInstallUnknownApps"
      is AppUpdateUiState.UpToDate -> "up_to_date_$canInstallUnknownApps"
      is AppUpdateUiState.UpdateAvailable ->
        "available_${appUpdateState.latestVersion}_$canInstallUnknownApps"
      is AppUpdateUiState.Downloading ->
        "downloading_${appUpdateState.latestVersion}_$canInstallUnknownApps"
      is AppUpdateUiState.ReadyToInstall ->
        "ready_${appUpdateState.latestVersion}_$canInstallUnknownApps"
      is AppUpdateUiState.Error -> "error_$canInstallUnknownApps"
      is AppUpdateUiState.RepoNotConfigured -> "unconfigured_$canInstallUnknownApps"
    }

  LaunchedEffect(updateFocusPhase, keepFocusInUpdates) {
    if (!keepFocusInUpdates) return@LaunchedEffect
    withFrameNanos {}
    when (appUpdateState) {
      is AppUpdateUiState.Checking,
      is AppUpdateUiState.Downloading -> {
        runCatching { checkUpdateFocusRequester.requestFocus() }
      }
      is AppUpdateUiState.UpdateAvailable -> {
        runCatching { downloadUpdateFocusRequester.requestFocus() }
        keepFocusInUpdates = false
      }
      is AppUpdateUiState.ReadyToInstall -> {
        val targetRequester =
          if (canInstallUnknownApps) installApkFocusRequester else grantPermissionFocusRequester
        runCatching { targetRequester.requestFocus() }
        keepFocusInUpdates = false
      }
      is AppUpdateUiState.Idle,
      is AppUpdateUiState.UpToDate,
      is AppUpdateUiState.Error,
      is AppUpdateUiState.RepoNotConfigured -> {
        runCatching { checkUpdateFocusRequester.requestFocus() }
        keepFocusInUpdates = false
      }
    }
  }

  SettingsSectionCard {
    SectionHeader(
      icon = ImageVector.vectorResource(R.drawable.ic_system_update),
      title = "App Updates",
      tint = accentColor,
      badgeText = "v$installedVersion",
      badgeColor = SoftFrostText.copy(alpha = 0.90f),
    )

    val statusLine =
      when (appUpdateState) {
        is AppUpdateUiState.Idle ->
          "Check GitHub Releases to download and install updates in-app."
        is AppUpdateUiState.Checking ->
          "Checking GitHub Releases..."
        is AppUpdateUiState.UpToDate ->
          "You are up to date (v${appUpdateState.currentVersion})."
        is AppUpdateUiState.UpdateAvailable ->
          "New version ready: v${appUpdateState.latestVersion}"
        is AppUpdateUiState.Downloading -> {
          val pct =
            if (appUpdateState.totalBytes > 0L) {
              ((appUpdateState.downloadedBytes * 100L) / appUpdateState.totalBytes)
                .toInt()
                .coerceIn(0, 100)
            } else {
              null
            }
          val dlMbText = "%.1f".format(appUpdateState.downloadedBytes / (1024f * 1024f))
          if (pct != null) {
            val totalMbText = "%.1f".format(appUpdateState.totalBytes / (1024f * 1024f))
            "Downloading v${appUpdateState.latestVersion}... $pct% ($dlMbText / $totalMbText MB)"
          } else {
            "Downloading v${appUpdateState.latestVersion}... $dlMbText MB"
          }
        }
        is AppUpdateUiState.ReadyToInstall ->
          when {
            appUpdateState.incompatibilityReason != null ->
              appUpdateState.incompatibilityReason
            canInstallUnknownApps ->
              "v${appUpdateState.latestVersion} downloaded and ready to install."
            else ->
              "v${appUpdateState.latestVersion} downloaded. Tap Allow Updates below to install."
          }
        is AppUpdateUiState.Error ->
          appUpdateState.message
        is AppUpdateUiState.RepoNotConfigured ->
          "In-app updates are enabled on APKs built by GitHub Actions."
      }

    Text(
      text = installActionError ?: statusLine,
      style = MaterialTheme.typography.bodySmall,
      color =
        when {
          installActionError != null -> BrightCoral
          appUpdateState is AppUpdateUiState.UpdateAvailable -> BrightGold
          appUpdateState is AppUpdateUiState.Downloading -> accentColor
          appUpdateState is AppUpdateUiState.ReadyToInstall ->
            when {
              appUpdateState.incompatibilityReason != null -> BrightCoral
              canInstallUnknownApps -> SeafoamTeal
              else -> BrightGold
            }
          appUpdateState is AppUpdateUiState.Error -> BrightCoral
          appUpdateState is AppUpdateUiState.UpToDate -> SeafoamTeal
          else -> SettingsHelperColor
        },
    )

    if (!canInstallUnknownApps) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = BrightGold.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.28f)),
      ) {
        Text(
          text = "Allow Updates lets PlasmaGuard Weather install releases directly from inside the app.",
          style = MaterialTheme.typography.bodySmall,
          color = BrightGold,
          modifier =
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("update_permissions_helper_text"),
        )
      }
    }

    if (appUpdateState is AppUpdateUiState.Downloading) {
      if (appUpdateState.totalBytes > 0L) {
        val fraction =
          (appUpdateState.downloadedBytes.toFloat() / appUpdateState.totalBytes.toFloat())
            .coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { fraction },
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
          color = accentColor,
          trackColor = ElevatedSurface,
        )
      } else {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
          color = accentColor,
          trackColor = ElevatedSurface,
        )
      }
    }

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val isBusy =
        appUpdateState is AppUpdateUiState.Checking ||
          appUpdateState is AppUpdateUiState.Downloading
      var checkFocused by remember { mutableStateOf(false) }
      val checkScale by
        animateFloatAsState(
          targetValue = if (checkFocused) 1.03f else 1f,
          label = "update_check_scale",
        )
      OutlinedButton(
        onClick = {
          if (!isBusy) {
            keepFocusInUpdates = true
            installActionError = null
            onCheckForAppUpdate()
          }
        },
        modifier =
          Modifier.height(48.dp)
            .scale(checkScale)
            .columnFocusable(
              key = "check_app_update_button",
              focusRequester = checkUpdateFocusRequester,
              attachFocusRequester = false,
            )
            .focusRequester(checkUpdateFocusRequester)
            .onFocusChanged { checkFocused = it.isFocused || it.hasFocus }
            .testTag("check_app_update_button"),
        shape = RoundedCornerShape(12.dp),
        border =
          BorderStroke(
            width = if (checkFocused) 2.5.dp else 1.dp,
            color = if (checkFocused) BrightGold else SettingsControlBorder,
          ),
        colors =
          ButtonDefaults.outlinedButtonColors(
            containerColor =
              if (checkFocused) lerp(ElevatedSurface, BrightGold, 0.16f)
              else ElevatedSurface.copy(alpha = 0.56f),
          ),
      ) {
        if (isBusy) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = accentColor,
          )
        } else {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_system_update),
            contentDescription = null,
            tint = if (checkFocused) BrightGold else accentColor,
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text =
            when (appUpdateState) {
              is AppUpdateUiState.Checking -> "Checking..."
              is AppUpdateUiState.Downloading -> "Downloading..."
              else -> "Check for Updates"
            },
          color = SoftFrostText,
          fontWeight = FontWeight.Medium,
        )
      }

      if (appUpdateState is AppUpdateUiState.UpdateAvailable) {
        var installNowFocused by remember { mutableStateOf(false) }
        val installNowScale by
          animateFloatAsState(
            targetValue = if (installNowFocused) 1.03f else 1f,
            label = "download_install_scale",
          )
        Button(
          onClick = {
            keepFocusInUpdates = true
            installActionError = null
            onDownloadAndInstallUpdate(
              appUpdateState.latestVersion,
              appUpdateState.downloadUrl,
            )
          },
          modifier =
            Modifier.height(48.dp)
              .scale(installNowScale)
              .columnFocusable(
                key = "download_install_update_button",
                focusRequester = downloadUpdateFocusRequester,
                attachFocusRequester = false,
              )
              .focusRequester(downloadUpdateFocusRequester)
              .onFocusChanged { installNowFocused = it.isFocused || it.hasFocus }
              .testTag("download_install_update_button"),
          shape = RoundedCornerShape(12.dp),
          border = if (installNowFocused) BorderStroke(2.5.dp, SoftFrostText) else null,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = BrightGold,
              contentColor = ObsidianBlack,
            ),
        ) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_system_update),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Update to v${appUpdateState.latestVersion}",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      if (!canInstallUnknownApps) {
        var permFocused by remember { mutableStateOf(false) }
        val permScale by
          animateFloatAsState(
            targetValue = if (permFocused) 1.03f else 1f,
            label = "perm_install_scale",
          )
        Button(
          onClick = {
            keepFocusInUpdates = true
            installActionError = null
            AppUpdateManager.openUnknownSourcesPermissionSettings(context).onFailure { err ->
              installActionError =
                err.localizedMessage ?: "Unable to open Install Unknown Apps settings."
            }
          },
          modifier =
            Modifier.height(48.dp)
              .scale(permScale)
              .columnFocusable(
                key = "grant_install_permission_button",
                focusRequester = grantPermissionFocusRequester,
                attachFocusRequester = false,
              )
              .focusRequester(grantPermissionFocusRequester)
              .onFocusChanged { permFocused = it.isFocused || it.hasFocus }
              .testTag("grant_install_permission_button"),
          shape = RoundedCornerShape(12.dp),
          border = if (permFocused) BorderStroke(2.5.dp, SoftFrostText) else null,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = BrightGold,
              contentColor = ObsidianBlack,
            ),
        ) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_shield),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Allow Updates",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      if (appUpdateState is AppUpdateUiState.ReadyToInstall && canInstallUnknownApps) {
        var installFocused by remember { mutableStateOf(false) }
        val installScale by
          animateFloatAsState(
            targetValue = if (installFocused) 1.03f else 1f,
            label = "install_apk_scale",
          )
        Button(
          onClick = {
            installActionError = null
            AppUpdateManager.launchApkInstallViaIntent(
                context = context,
                apkFile = appUpdateState.apkFile,
              )
              .onFailure { err ->
                installActionError =
                  err.localizedMessage ?: "Unable to start Android package installer."
              }
          },
          modifier =
            Modifier.height(48.dp)
              .scale(installScale)
              .columnFocusable(
                key = "install_downloaded_apk_button",
                focusRequester = installApkFocusRequester,
                attachFocusRequester = false,
              )
              .focusRequester(installApkFocusRequester)
              .onFocusChanged { installFocused = it.isFocused || it.hasFocus }
              .testTag("install_downloaded_apk_button"),
          shape = RoundedCornerShape(12.dp),
          border = if (installFocused) BorderStroke(2.5.dp, SoftFrostText) else null,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = SeafoamTeal,
              contentColor = ObsidianBlack,
            ),
        ) {
          Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_system_update),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              if (appUpdateState.incompatibilityReason != null) "Try Install Anyway"
              else "Install v${appUpdateState.latestVersion}",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

private fun textColorDisplayLabel(option: TextColorOption): String =
  when (option) {
    TextColorOption.WHITE -> "White (Default)"
    TextColorOption.RAINBOW -> "Rainbow Timer (Smooth Blend)"
    TextColorOption.RAINBOW_BOUNCE -> "Rainbow Bounce (Contrast Hit)"
    else -> option.label
  }

@Composable
private fun TextColorDropdown(
  selectedOption: TextColorOption,
  accentColor: Color,
  onSelectOption: (TextColorOption) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  var focused by remember { mutableStateOf(false) }
  val dropdownScale by
    animateFloatAsState(
      targetValue = if (focused) 1.015f else 1f,
      label = "dropdown_scale",
    )
  val density = LocalDensity.current

  SubcomposeLayout(modifier = Modifier.fillMaxWidth()) { constraints ->
    val itemMeasureConstraints = constraints.copy(minWidth = 0, minHeight = 0)
    val measuredWidths =
      subcompose("measure_options") {
        TextColorOption.entries.forEach { option ->
          Row(
            modifier =
              Modifier.clearAndSetSemantics {}
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .border(2.5.dp, Color.Transparent, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextColorSwatch(option = option)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = textColorDisplayLabel(option),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Row(
          modifier =
            Modifier.clearAndSetSemantics {}
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextColorSwatch(option = selectedOption)
          Spacer(modifier = Modifier.width(12.dp))
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Display Text Color",
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              softWrap = false,
            )
            Text(
              text = textColorDisplayLabel(selectedOption),
              style = MaterialTheme.typography.bodyLarge,
              maxLines = 1,
              softWrap = false,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Icon(
            imageVector = Icons.Rounded.ArrowDropDown,
            contentDescription = null,
          )
        }
      }.map { it.measure(itemMeasureConstraints).width }

    val dropdownWidthPx =
      (measuredWidths.maxOrNull() ?: constraints.maxWidth).coerceAtMost(constraints.maxWidth)
    val dropdownWidth = with(density) { dropdownWidthPx.toDp() }

    val contentPlaceables =
      subcompose("content") {
        Box(modifier = Modifier.width(dropdownWidth)) {
          val dropdownFocusRequester = remember { FocusRequester() }
          Surface(
            modifier =
              Modifier.width(dropdownWidth)
                .scale(dropdownScale)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .columnFocusable(key = "text_color_dropdown", focusRequester = dropdownFocusRequester)
                .onFocusChanged { focused = it.isFocused }
                .clickable { expanded = true }
                .testTag("text_color_dropdown"),
            shape = RoundedCornerShape(12.dp),
            color =
              if (focused) lerp(ElevatedSurface, BrightGold, 0.16f)
              else ElevatedSurface.copy(alpha = 0.56f),
            border =
              BorderStroke(
                width = if (focused || expanded) 2.5.dp else 1.dp,
                color = if (focused || expanded) BrightGold else SettingsControlBorder,
              ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                TextColorSwatch(option = selectedOption)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "DISPLAY TEXT COLOR",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                    color = if (focused || expanded) BrightGold.copy(alpha = 0.92f) else SettingsHelperColor,
                    maxLines = 1,
                    softWrap = false,
                  )
                  Text(
                    text = textColorDisplayLabel(selectedOption),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = SoftFrostText,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
              Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = "Choose display text color",
                tint = if (focused || expanded) BrightGold else accentColor,
              )
            }
          }

          DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier =
              Modifier.width(dropdownWidth)
                .background(ElevatedSurface)
                .testTag("text_color_dropdown_menu"),
          ) {
            TextColorOption.entries.forEach { option ->
              val isSelected = option == selectedOption
              var itemFocused by remember { mutableStateOf(false) }
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                      when {
                        itemFocused -> lerp(ElevatedSurface, BrightGold, 0.20f)
                        isSelected -> accentColor.copy(alpha = 0.12f)
                        else -> Color.Transparent
                      },
                      RoundedCornerShape(10.dp),
                    )
                    .border(
                      width = if (itemFocused) 2.5.dp else 0.dp,
                      color = if (itemFocused) BrightGold else Color.Transparent,
                      shape = RoundedCornerShape(10.dp),
                    )
                    .onFocusChanged { itemFocused = it.isFocused || it.hasFocus }
                    .clickable {
                      onSelectOption(option)
                      expanded = false
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("text_color_option_${option.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TextColorSwatch(option = option)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = textColorDisplayLabel(option),
                  style = MaterialTheme.typography.bodyLarge,
                  color = SoftFrostText,
                  fontWeight = if (isSelected || itemFocused) FontWeight.SemiBold else FontWeight.Normal,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                  Spacer(modifier = Modifier.width(10.dp))
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }
      }.map { it.measure(itemMeasureConstraints) }

    val totalHeight = contentPlaceables.maxOfOrNull { it.height } ?: 0
    layout(dropdownWidthPx, totalHeight) {
      contentPlaceables.forEach { it.placeRelative(0, 0) }
    }
  }
}

@Composable
private fun TextColorSwatch(option: TextColorOption) {
  val swatchModifier =
    Modifier.size(16.dp)
      .clip(CircleShape)
      .border(1.dp, SoftFrostText.copy(alpha = 0.22f), CircleShape)

  if (option == TextColorOption.RAINBOW || option == TextColorOption.RAINBOW_BOUNCE) {
    Box(
      modifier =
        swatchModifier.background(
          Brush.sweepGradient(
            listOf(
              AuroraCyan,
              SeafoamTeal,
              BrightGold,
              BrightCoral,
              SoftAmethyst,
              BrightCobalt,
              AuroraCyan,
            )
          )
        ),
      contentAlignment = Alignment.Center,
    ) {
      if (option == TextColorOption.RAINBOW_BOUNCE) {
        Box(
          modifier =
            Modifier.size(6.dp)
              .clip(CircleShape)
              .background(ObsidianBlack)
        )
      }
    }
  } else {
    val swatchColor =
      when (option) {
        TextColorOption.WHITE -> SoftFrostText
        TextColorOption.ELECTRIC_CYAN -> AuroraCyan
        TextColorOption.MINT -> SeafoamTeal
        TextColorOption.SOLAR_GOLD -> BrightGold
        TextColorOption.CORAL -> BrightCoral
        TextColorOption.VIOLET -> SoftAmethyst
        TextColorOption.COBALT -> BrightCobalt
        TextColorOption.RAINBOW,
        TextColorOption.RAINBOW_BOUNCE -> SoftFrostText
      }
    Box(modifier = swatchModifier.background(swatchColor))
  }
}
