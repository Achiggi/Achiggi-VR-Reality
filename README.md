# Achiggi VR — Smartphone shell 0.3

Native Android prototype for a phone inserted into a passive VR viewer. No camera, no Quest runtime, SteamVR companion launcher; no integrated decoder or cloud streaming yet. Original UI inspired by headset launchers, not copied from HyperMagic.

- Landscape immersive dual-eye UI, configurable eye separation and gaze sensitivity.
- Rotation-vector tracking, head-gaze cursor and dwell activation. Volume up re-centres, volume down selects. Touch also works.
- Minimal icon dock, app library, three procedural backgrounds, battery/time and experimental roll tracking.
- Home, browser (HTTPS, Android WebView), gallery (Android document picker), settings.
- For URL entry or choosing gallery files, remove phone from viewer and use Android touch dialog; then put it back and recenter.
- Browser texture uses software drawing; some websites/video may not render; no desktop or video streaming support.
- No tracking of physical translation, optical calibration, lens-specific distortion correction or controller tracking.
- Android 8+. A rotation sensor is recommended; without it use touch. Take breaks if uncomfortable.

Build: GitHub Actions publishes a debug-signed APK to GitHub Releases (android-v0.3). The key can differ between runners; uninstall the previous experimental APK if Android refuses the update. Alternatively Android SDK 35, JDK 17, Gradle 8.9: gradle :app:assembleDebug.

This is an experimental interface only, not a tested production headset runtime.

## SteamVR Connect (0.3)

Achiggi opens the separately installed upstream PhoneVR Android application through its verified package ID `viritualisres.phonevr`. No GPL source code has been copied or repackaged. PhoneVR provides the streaming, lens rendering and tracking; Achiggi does not implement its protocol. A status of installed is not a connection status.

1. Install [PhoneVR v1.4.0-beta](https://github.com/PhoneVR-Developers/PhoneVR/releases/tag/v1.4.0-beta), preferably noGvr for ALVR.
2. On a VR-capable Windows host install SteamVR and [ALVR v20.7.1](https://github.com/alvr-org/ALVR/releases/tag/v20.7.1). This pair is documented in upstream release notes. Do not mix arbitrary releases.
3. Connect both devices to the same network. In Achiggi choose the headset icon, launch PhoneVR, choose ALVR, and approve the device in the ALVR dashboard; add the phone IP manually if needed.
4. Test SteamVR Home before starting games. Upstream PhoneVR requests camera permission; headset QR calibration may need an uncovered camera once. Achiggi itself uses no camera. Actual use with a covered lens needs verification.
5. Cloud host later: secure private network/VPN, suitable GPU and SteamVR-compatible host, manually trust the client. No cloud instance provisioned by this release. Do not expose ALVR ports to the public internet.

Upstream: [PhoneVR (GPL-3.0)](https://github.com/PhoneVR-Developers/PhoneVR), [ALVR](https://github.com/alvr-org/ALVR). No upstream binary bundled. No end-to-end SteamVR or VAIL test has been performed.
