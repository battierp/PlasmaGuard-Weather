package com.example.dream

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

const val ANDROID_TV_SETTINGS_PACKAGE = "com.android.tv.settings"
const val ANDROID_TV_DAYDREAM_ACTIVITY =
  "com.android.tv.settings.device.display.daydream.DaydreamActivity"
const val SCREENSAVER_COMPONENT_NAME =
  "com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService"
const val ADB_SCREENSAVER_COMMAND =
  "adb shell settings put secure screensaver_components $SCREENSAVER_COMPONENT_NAME"
const val AMBIENT_MODE_COMPONENT_NAME =
  "com.google.android.apps.tv.dreamx/.service.Backdrop"
const val ADB_AMBIENT_MODE_COMMAND =
  "adb shell settings put secure screensaver_components $AMBIENT_MODE_COMPONENT_NAME"

private const val SECURE_SCREENSAVER_COMPONENTS = "screensaver_components"
private const val SECURE_SCREENSAVER_ENABLED = "screensaver_enabled"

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
