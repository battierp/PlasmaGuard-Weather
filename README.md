# PlasmaGuard Weather

**PlasmaGuard Weather** is a burn-in-proof weather dashboard and Android TV screensaver built for OLED, QD-OLED, and Plasma displays. It renders live weather, hourly trends, severe advisories, and a clock over a pure `#000000` black canvas while continuously drifting content across the screen to protect pixels during long idle periods.

---

## Features

- **OLED & Plasma Burn-In Shield**
  - Pure true-black background with zero static boxes or harsh borders.
  - Continuous screen-wide pixel drift in **Clockwise** perimeter glide, **DVD Logo Bounce** diagonal rebound, or **Brush Stroke** vertical sweep mode, across 5 adjustable speeds.
  - Automatically expands available screen travel when side or bottom panels are turned off.
- **Main Weather Cluster**
  - Displays the active city, live clock & date, weather icon, current condition, actual temperature, and feels-like temperature.
  - Features an independent single-line **3D Cube Roll** at the bottom of the hero cluster that alternates **Humidity & Wind**, **Low / High**, and **Sunrise / Sunset** every 10 seconds.
  - Scales up cleanly to fill the screen when optional forecast panels are hidden.
- **7-Day Forecast Panel**
  - Optional vertical 7-day outlook alongside the hero cluster showing daily icons, precipitation chances, and high/low temperatures.
- **3D Rotating Bottom Forecast Bar**
  - Cycles through up to eight 3D cube faces roughly every 15 seconds (with a vertical indicator rail along the right edge):
    1. **24-Hour Forecast (°F/°C)** *(ON by default)* — Hourly temperatures and condition labels (without rain `%` clutter).
    2. **12-Hour Rainfall (in/mm)** *(ON by default)* — Stepped-height timeline ribbon (**Light** / **Moderate** / **Heavy**) showing expected rainfall/snowfall amounts in **in** or **mm**, with a combined 12-hour total and sunrise/sunset markers.
    3. **12-Hour Rain Chance** *(ON by default)* — Hourly rain/snow probability percentages and intensity labels (`Dry`, `Slight`, `Chance`, `Likely`, `High`).
    4. **12-Hour Wind Speed (mph/kph)** *(ON by default)* — Wind speeds with directional compass labels (`mph`/`kph` shown in the header).
    5. **12-Hour Feels Like (°F/°C)** *(OFF by default)* — Apparent temperatures with signed difference vs. actual temp (`Warmer +7°`, `Colder -5°`, `Same +2°`, `Same`).
    6. **12-Hour Humidity & Dew** *(OFF by default)* — Relative humidity percentages paired with hourly dew point temperatures.
    7. **12-Hour UV Index** *(OFF by default)* — UV index values and exposure ratings (`Low`, `Mod`, `High`, `VHigh`, `Ext`).
    8. **12-Hour Air Quality** *(OFF by default)* — US AQI values and health category badges (`Good`, `Mod`, `Sens`, etc.).
  - Automatically hides the entire bottom bar if all eight panels are toggled off.
- **Live Severe Weather Alerts**
  - Optional pinned top marquee banner displaying active NOAA / National Weather Service alerts (US locations), paired with global weather and air-quality data from Open-Meteo.
- **Multi-City Support**
  - Save up to 5 cities or zip codes and switch instantly with your TV remote or auto-rotate every 2 minutes.
- **Android TV Screensaver (Daydream)**
  - Runs as Android TV's native system **Screensaver** on devices that aren't locked to only daydream such as the mibox line (workaround for locked devices like chromecast w/gtv further down in install section).
- **In-App Updates**
  - Built-in updater checks GitHub Releases for newer `PlasmaGuardWeather-v*.apk` builds, downloads them inside the app, and launches Android's system Package Installer.

---

## Controls

### TV Remote (D-Pad) when launched as App
| Button | Action |
| :--- | :--- |
| **Left / Right** | Swap between your saved cities |
| **Up / Down** | Step backward / forward through the Bottom Bar 3D cube panels |
| **Center / OK / Enter / Menu** | Open **Settings** |
| **Back** | Close Settings and return to the screensaver |

- D-pad only works when screensaver is manually launched as an app, not from idle screensaver. Pressing D-pad when it's in screensaver form after auto-starting from idle just kicks you out of the screensaver.

- The top-right gear icon appears briefly after input and auto-hides after 15 seconds of inactivity.

---

## Settings Reference

Open **Settings** to customize every part of the display:

### Locations (`1/5` – `5/5`)
- **Search City, Street Address, or Zip:** Live type-ahead autocomplete biased toward your active/IP-detected area (street matches show the street on top with city/state/ZIP beneath; cities stay single-line). Save up to 5 locations.
- **Saved Location Pills:** Select an active location or remove saved cities (when more than one is saved).
- **Auto-Rotate Cities:** Toggle **ON (2 min)** or **OFF** to cycle through saved locations automatically every 2 minutes.

### Units & Clock
- **Temp:** Switch between **°F** and **°C**.
- **Wind:** Switch between **mph** and **kph**.
- **Rain:** Switch between **in** and **mm** for the 12-hour rainfall timeline.
- **Clock:** Switch between **12-Hour** and **24-Hour** time formats.

### Display Panels & Alerts
- **7-Day Forecast:** Show or hide the 7-day forecast panel (**ON** / **OFF**).
- **Severe Alerts:** Show or hide the top severe weather marquee banner (**ON** / **OFF**).
- **Severe Alerts Ticker Speed:** Choose **Slow**, **Normal**, or **Fast** for the scrolling severe weather banner.
- **Bottom Bar (`0/8` – `8/8 enabled`):** Independently toggle **24h Temp**, **Rainfall / hr**, **Rain Chance**, and **Wind** (ON by default), plus **Feels Like**, **Humidity / Dew**, **UV Index**, and **Air Quality** (OFF by default). Turning all eight **OFF** hides the bottom bar completely.

### Motion & Burn-In Shield
- **Motion Mode:**
  - **Clockwise:** Glides steadily along the edges of the screen.
  - **DVD Bounce:** Drifts diagonally and rebounds off each edge like a classic DVD logo bouncing screensaver.
  - **Brush Stroke:** Starts at the top-left corner and sweeps straight down and up across the full height (like painting a fence), stepping a few pixels sideways at each edge and reversing back when it reaches either side border.
- **Drift Speed:** Choose from **Slowest**, **Slow**, **Medium**, **Fast**, or **Fastest**.

### Appearance
Pick a **Display Text Color** theme for all screen typography and accents:
- **White (Default)**
- **Rainbow Timer (Smooth Blend)** — Smoothly cycles across spectrum hues over time.
- **Rainbow Bounce (Contrast Hit)** — Shifts to a contrasting hue whenever the layout bounces or steps edges.
- **Solid Accents:** **Electric Cyan**, **Mint**, **Solar Gold**, **Coral**, **Violet**, **Cobalt**.

### Weather Data
- **Refresh Weather:** Immediately fetch updated conditions, forecasts, and advisories (or reload if data looks missing). Otherwise, PlasmaGuard Weather automatically refreshes all saved cities together every 20 minutes (and updates the 7-day forecast hourly), skipping hidden panels to save bandwidth.

### App Updates
- **Check for Updates:** Check GitHub Releases for a newer APK. First-time in-app installs prompt you once via **Allow Updates** to grant Android's *Install Unknown Apps* permission, then open Android's Package Installer.

---

## Installation & Android TV Setup

### Install the APK
1. Download the latest **`PlasmaGuardWeather-v*.apk`** from the repository's **Releases** page.
2. Open or sideload the APK on your Android TV / streaming box or Android device (Android 7.0+ / API 24+).
3. Launch **PlasmaGuard Weather** from your apps drawer, search for your city, and adjust your burn-in shield and panel preferences.

### Set as Your Android TV System Screensaver
1. Open Android TV **Settings**.
2. Go to **Device Preferences** → **Screen saver** *(location may vary slightly by Android TV / Google TV version)*.
3. Select **Screen saver** → **PlasmaGuard Weather**.
4. Adjust **When to start** to your preferred idle timeout.

### Google TV / Chromecast (Android 12+) ADB Commands
On newer Google TV devices where third-party screensavers are hidden from the system picker, connect with ADB and use **either** the one-time in-app unlock commands below **or** the direct commands *(if you are already inside `adb shell`, drop `adb shell` from the front of the command)*.

- **One-time unlock for in-app controls (PlasmaGuard Weather Settings → System Screensaver):**
  After running these once, you can toggle **Set as Screensaver / Restore Ambient Mode** and change the **Screensaver Timer** (`1m`–`1 hr`) straight from your TV remote:
  ```bash
  adb shell pm grant com.aistudio.plasmasky.tvxmpq android.permission.WRITE_SECURE_SETTINGS
  ```
  ```bash
  adb shell appops set com.aistudio.plasmasky.tvxmpq WRITE_SETTINGS allow
  ```

  *(To undo/revoke those permissions later:)*
  ```bash
  adb shell pm revoke com.aistudio.plasmasky.tvxmpq android.permission.WRITE_SECURE_SETTINGS
  ```
  ```bash
  adb shell appops set com.aistudio.plasmasky.tvxmpq WRITE_SETTINGS default
  ```

- **Or set directly without granting permissions:**

- **Set PlasmaGuard Weather as the default screensaver:**
  ```bash
  adb shell settings put secure screensaver_components com.aistudio.plasmasky.tvxmpq/com.example.dream.WeatherDreamService
  ```

- **Revert back to Google TV Ambient Mode:**
  ```bash
  adb shell settings put secure screensaver_components com.google.android.apps.tv.dreamx/.service.Backdrop
  ```

- **Set the idle timer before the screensaver starts** *(in milliseconds)*:

  **2 minutes (`120000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 120000
  ```

  **5 minutes (`300000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 300000
  ```

  **10 minutes (`600000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 600000
  ```

  **15 minutes (`900000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 900000
  ```

  **30 minutes (`1800000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 1800000
  ```

  **45 minutes (`2700000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 2700000
  ```

  **60 minutes (`3600000` ms):**
  ```bash
  adb shell settings put system screen_off_timeout 3600000
  ```

- **Check current values:**

  **Active screensaver:**
  ```bash
  adb shell settings get secure screensaver_components
  ```

  **Current idle timer (ms):**
  ```bash
  adb shell settings get system screen_off_timeout
  ```

---

## Troubleshooting: Screensaver Not Starting with Projectivy Launcher

If you use **Projectivy Launcher** and the screensaver never triggers automatically—even with *Prevent system screensaver* turned off—Projectivy's **Accessibility Service** may be resetting Android's idle timer in the background every few seconds.

**The Fix:**
1. Open Android **Settings** → **System** → **Accessibility** and toggle **Projectivy Launcher** **OFF**. You can use Projectivy's own "Change default launcher" setting instead.
2. *(Alternate)* If fix 1 didn't work, you can bypass the stock Google TV home screen without Projectivy's Accessibility Service or "Change default launcher" setting by disabling the stock launcher via ADB:

   > **Warning:** Only run this **after** Projectivy Launcher is installed and working as a home screen. Disabling the stock Google TV launcher without a replacement installed can leave your TV booting to a **black screen** (requiring ADB to re-enable it or a factory reset).

   ```bash
   adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
   ```

   *(To re-enable the stock launcher later:)*

   ```bash
   adb shell pm enable com.google.android.apps.tv.launcherx
   ```

3. Set your device's automatic sleep timer to **Never** in Android **Settings** so the TV doesn't power off while the screensaver is running (if you prefer).
