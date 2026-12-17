# Achiggi Reality — Quest 3S
Mixed reality room design preview (0.2). This repository contains the app source overlay and automated Unity build instructions. No compiled APK has yet been verified.

## APK download
[GitHub Releases](https://github.com/Achiggi/Achiggi-VR-Reality/releases) — an APK appears here only after a successful build. Preview builds are debug-signed; do not assume future builds can update without uninstalling. A working headset and developer-mode sideloading are required.

## Build from GitHub Actions
1. Obtain a valid Unity Personal license with a Unity account eligible for that license. Follow [GameCI activation](https://game.ci/docs/github/activation/).
2. In repository Settings → Secrets and variables → Actions, add UNITY_LICENSE, UNITY_EMAIL and UNITY_PASSWORD as private repository secrets. Never commit or share credentials in chat.
3. In [Actions](https://github.com/Achiggi/Achiggi-VR-Reality/actions), open Quest APK → Run workflow.
4. The workflow downloads the official [Meta MRUK sample](https://github.com/oculus-samples/Unity-MRUtilityKitSample), overlays our source, selects the MRUKBase scene, sets Android ARM64, and invokes Unity. The exact upstream commit is recorded with each build. It checks APK ZIP integrity and publishes a prerelease with the APK and SHA-256. A successful build alone does not establish headset compatibility.

## Local build
Clone the Meta MRUK sample, use the Unity version from its ProjectSettings/ProjectVersion.txt with Android SDK/NDK/OpenJDK, copy Assets/AchiggiReality into its Assets folder, then open it in Unity and choose Achiggi → Build Quest APK. Keep the Meta XR loaders, permissions, boundary and passthrough enabled. Meta SDK terms apply to the dependencies.

## Controls (preview)
- Y: launch Meta Space Setup and reload room geometry.
- Look around to review the captured floor and wall cells. The blue grid disappears in reviewed cells. This is coverage of existing geometry, not a sensor coverage guarantee.
- A: toggle design mode after 85% review (some cells can be physically inaccessible).
- Primary index trigger: select a surface with head gaze; aim at empty space for all surfaces.
- X: cycle sand, wood, cool modern color and marble; selection is saved locally using the room anchor UUID.
- Primary thumbstick click: restore previously saved designs after room load.
- B: hide or resume overlays. Tracking loss and app pause hide overlays.

## Limits and safety
This is uncompiled, untested source. Only translucent procedural previews are implemented. Furniture appearance is tinted on detected mesh geometry; arbitrary shape replacement, high-fidelity photorealism, depth occlusion and hand-only operation are not implemented. Room IDs can change after recapture and stored styles may need to be reapplied. The sample scene may need further configuration for permissions, furniture colliders, scene model choice or device-only mode. Keep physical obstacles visible, keep the boundary active and first test stationary in a clear area. Do not rely on the overlay to navigate. No room geometry is uploaded by our code.
