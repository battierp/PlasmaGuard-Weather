package com.example.dream

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

const val APP_PACKAGE_NAME = "com.aistudio.plasmasky.tvxmpq"
const val ANDROID_TV_SETTINGS_PACKAGE = "com.android.tv.settings"
const val ANDROID_TV_DAYDREAM_ACTIVITY =
  "com.android.tv.settings.device.display.daydream.DaydreamActivity"
const val SCREENSAVER_COMPONENT_NAME =
  "$APP_PACKAGE_NAME/com.example.dream.WeatherDreamService"
const val ADB_SCREENSAVER_COMMAND =
  "adb shell settings put secure screensaver_components $SCREENSAVER_COMPONENT_NAME"
const val AMBIENT_MODE_COMPONENT_NAME =
  "com.google.android.apps.tv.dreamx/.service.Backdrop"
const val ADB_AMBIENT_MODE_COMMAND =
  "adb shell settings put secure screensaver_components $AMBIENT_MODE_COMPONENT_NAME"
const val ADB_GRANT_SECURE_SETTINGS_COMMAND =
  "adb shell pm grant $APP_PACKAGE_NAME android.permission.WRITE_SECURE_SETTINGS"
const val ADB_GRANT_WRITE_SETTINGS_COMMAND =
  "adb shell appops set $APP_PACKAGE_NAME WRITE_SETTINGS allow"

private const val SECURE_SCREENSAVER_COMPONENTS = "screensaver_components"
private const val SECURE_SCREENSAVER_ENABLED = "screensaver_enabled"
private const val SECURE_SCREENSAVER_ACTIVATE_ON_SLEEP = "screensaver_activate_on_sleep"

data class ScreensaverTimeoutPreset(
  val shortLabel: String,
  val displayLabel: String,
  val timeoutMs: Long,
)

val SCREENSAVER_TIMEOUT_PRESETS: List<ScreensaverTimeoutPreset> =
  listOf(
    ScreensaverTimeoutPreset("1m", "1 min", 60_000L),
    ScreensaverTimeoutPreset("2m", "2 min", 120_000L),
    ScreensaverTimeoutPreset("5m", "5 min", 300_000L),
    ScreensaverTimeoutPreset("10m", "10 min", 600_000L),
    ScreensaverTimeoutPreset("15m", "15 min", 900_000L),
    ScreensaverTimeoutPreset("30m", "30 min", 1_800_000L),
    ScreensaverTimeoutPreset("1 hr", "1 hr", 3_600_000L),
  )

fun buildScreensaverTimeoutAdbCommand(timeoutMs: Long): String =
  "adb shell settings put system screen_off_timeout $timeoutMs"

fun formatScreensaverTimeoutLabel(timeoutMs: Long?): String {
  if (timeoutMs == null || timeoutMs <= 0L) return "Unknown"
  SCREENSAVER_TIMEOUT_PRESETS.firstOrNull { it.timeoutMs == timeoutMs }?.let {
    return it.displayLabel
  }
  return when {
    timeoutMs % 3_600_000L == 0L -> "${timeoutMs / 3_600_000L} hr"
    timeoutMs % 60_000L == 0L -> "${timeoutMs / 60_000L} min"
    timeoutMs >= 1_000L -> "${timeoutMs / 1_000L} sec"
    else -> "${timeoutMs} ms"
  }
}

/**
 * Pure check matching Android's comma-separated `screensaver_components` secure setting value
 * against our DreamService package and class name (handling both full and shorthand component
 * strings like `pkg/.ClassName`).
 */
fun isScreensaverComponentActive(
  screensaverComponents: String?,
  targetPackageName: String,
  targetServiceClassName: String,
  screensaverEnabled: Boolean = true,
): Boolean {
  if (!screensaverEnabled || screensaverComponents.isNullOrBlank()) return false
  return screensaverComponents
    .split(',')
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .any { entry ->
      val parsed = ComponentName.unflattenFromString(entry)
      if (parsed != null) {
        parsed.packageName == targetPackageName && parsed.className == targetServiceClassName
      } else {
        entry == "$targetPackageName/$targetServiceClassName"
      }
    }
}

/**
 * Checks whether PlasmaGuard Weather's [WeatherDreamService] is currently selected as the active
 * system screensaver. Reading `Settings.Secure` requires no special permissions on Android.
 */
fun isSystemScreensaverSet(context: Context): Boolean =
  runCatching {
    val resolver = context.contentResolver
    val enabled = Settings.Secure.getInt(resolver, SECURE_SCREENSAVER_ENABLED, 1) != 0
    val components = Settings.Secure.getString(resolver, SECURE_SCREENSAVER_COMPONENTS)
    isScreensaverComponentActive(
      screensaverComponents = components,
      targetPackageName = context.packageName,
      targetServiceClassName = WeatherDreamService::class.java.name,
      screensaverEnabled = enabled,
    )
  }.getOrDefault(false)

/**
 * Fallback chain for opening the system screensaver / Daydream picker on Android TV and Android.
 */
fun buildScreensaverSettingsIntents(): List<Intent> =
  listOf(
    Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    Intent(Intent.ACTION_MAIN)
      .setClassName(ANDROID_TV_SETTINGS_PACKAGE, ANDROID_TV_DAYDREAM_ACTIVITY)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
  )

fun hasWriteSecureSettingsPermission(context: Context): Boolean =
  runCatching {
    context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
      PackageManager.PERMISSION_GRANTED
  }.getOrDefault(false)

fun hasWriteSettingsPermission(context: Context): Boolean =
  runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

fun readSystemScreensaverTimeoutMs(context: Context): Long? =
  runCatching {
    Settings.System.getLong(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)
      .takeIf { it > 0L }
  }.getOrNull()

fun applySystemScreensaverComponent(context: Context, componentName: String): Result<Unit> =
  runCatching {
    val resolver = context.contentResolver
    val enabledOk = Settings.Secure.putInt(resolver, SECURE_SCREENSAVER_ENABLED, 1)
    Settings.Secure.putInt(resolver, SECURE_SCREENSAVER_ACTIVATE_ON_SLEEP, 1)
    val componentOk = Settings.Secure.putString(resolver, SECURE_SCREENSAVER_COMPONENTS, componentName)
    check(enabledOk && componentOk) { "System rejected the screensaver setting update." }
  }

fun applySystemScreensaverTimeoutMs(context: Context, timeoutMs: Long): Result<Unit> =
  runCatching {
    require(timeoutMs > 0L && timeoutMs <= Int.MAX_VALUE.toLong()) { "Invalid timeout value." }
    val ok =
      Settings.System.putInt(
        context.contentResolver,
        Settings.System.SCREEN_OFF_TIMEOUT,
        timeoutMs.toInt(),
      )
    check(ok) { "System rejected the screensaver timer update." }
  }

/**
 * Resolves and launches the first working system screensaver settings intent.
 * Each launch attempt is wrapped in [runCatching] so firmwares that advertise an unexported
 * DaydreamActivity gracefully fall through to the next option.
 */
fun openSystemScreensaverSettings(context: Context): Result<Unit> {
  val pm = context.packageManager
  var lastError: Throwable? = null
  for (intent in buildScreensaverSettingsIntents()) {
    val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    if (resolved != null) {
      val launchResult = runCatching { context.startActivity(intent) }
      if (launchResult.isSuccess) {
        return Result.success(Unit)
      }
      lastError = launchResult.exceptionOrNull()
    }
  }
  return Result.failure(
    lastError ?: IllegalStateException("No system screensaver settings screen found on this device.")
  )
}
