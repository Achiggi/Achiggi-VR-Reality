# Achiggi VR — Smartphone shell 0.2

Native Android prototype for a phone inserted into a passive VR viewer. No camera, no Quest runtime, no SteamVR/cloud streaming yet. Original UI inspired by headset launchers, not copied from HyperMagic.

- Landscape immersive dual-eye UI, configurable eye separation and gaze sensitivity.
- Rotation-vector tracking, head-gaze cursor and dwell activation. Volume up re-centres, volume down selects. Touch also works.
- Minimal icon dock, app library, three procedural backgrounds, battery/time and experimental roll tracking.
- Home, browser (HTTPS, Android WebView), gallery (Android document picker), settings.
- For URL entry or choosing gallery files, remove phone from viewer and use Android touch dialog; then put it back and recenter.
- Browser texture uses software drawing; some websites/video may not render; no desktop or video streaming support.
- No tracking of physical translation, optical calibration, lens-specific distortion correction or controller tracking.
- Android 8+. A rotation sensor is recommended; without it use touch. Take breaks if uncomfortable.

Build: GitHub Actions publishes a debug-signed APK to GitHub Releases (android-v0.2). The key can differ between runners; uninstall the previous experimental APK if Android refuses the update. Alternatively Android SDK 35, JDK 17, Gradle 8.9: gradle :app:assembleDebug.

This is an experimental interface only, not a tested production headset runtime.
