# PlasmaGuard Weather Release Notes

## Latest Updates
- Reduced GPU memory pressure and GC churn on Android TV / Chromecast: lowered Rainbow Timer recomposition frequency by 80%, gated pulse updates to loading/preview screens, switched permanent offscreen GPU layers on idle panels/cubes/alert pills to on-demand compositing, hid the idle next cube face, cached the alert marquee color tint filter, and eliminated per-frame lambda/list/stroke allocations in draw loops.
- Faster app startup and smaller APK: switched release builds to R8-optimized minified APKs, replaced the extended icon library with lightweight vector icons, persisted the per-city weather cache to disk for instant cold starts, deferred background refreshing of non-active saved cities until after startup settles, and eliminated duplicate preference parsing on launch.
- Added built-in data optimization: per-city caching across saved locations (all cities synced every 20 minutes, 7-day forecast refreshed hourly), HTTP conditional caching, skipping API requests for hidden panels with immediate refresh when toggled on, and removed the redundant Resume Screensaver button in favor of an auto-refresh helper note under Refresh Weather.
- Reordered Display Panels & Alerts so the active advisory summary and renamed **Severe Alerts Ticker Speed** controls appear directly beneath the 7-Day and Severe Alerts toggles above the Bottom Bar section.
- Fixed D-Pad Up and Down focus navigation in Settings so moving vertically stays inside the left or right column and only crosses the center divider on D-Pad Left or Right.
- Upgraded the scrolling severe weather banner to pre-rendered GPU image tiles with viewport culling, draw-time Rainbow color tinting, single-hitch frame smoothing, pixel-aligned scroll speeds, and a new Alert Ticker Speed setting (Slow, Normal, Fast).
- Added a single-line 3D cube roll at the bottom of the hero cluster that alternates Humidity/Wind, Low/High, and Sunrise/Sunset every 10 seconds independently of D-Pad controls, and expanded hero typography and spacing to fill the reclaimed space.
- Fixed vertical text clipping in the bottom forecast bar so descenders like "g" in Slight and "p" in mph render cleanly across all screen heights.
- Reworked D-Pad Up/Down navigation to step backward and forward through bottom forecast bar panels with a one-time doubled hold timer.
- Redesigned the Settings overlay into a borderless two-column dark-glass layout with equal-width toggle tiles and reorganized Units & Clock and App Updates placement.
- Switched in-app updates to open Android's system Package Installer ("App installed" with Done and Open) and removed the Auto-Relaunch option.
- Unified app, APK, and release naming under PlasmaGuard Weather.
