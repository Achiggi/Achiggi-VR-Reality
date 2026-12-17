# Achiggi Reality
Mixed Reality room design prototype for Meta Quest 3S. Version 0.1 — source add-on, not an APK or standalone Unity project.

## Implemented in source
- Meta MRUK room geometry and world-lock tracking
- Blue grid revealing already captured room surfaces as the user looks at them
- Translucent sand, wood and modern wall/floor previews
- Original passthrough toggle; overlays hidden on tracking loss or app pause

## Install for development
Clone [Meta's MRUK sample](https://github.com/oculus-samples/Unity-MRUtilityKitSample) separately and use its ProjectSettings/ProjectVersion.txt Unity version (Android Build Support, SDK/NDK/OpenJDK). Copy this repository's Assets/AchiggiReality into the sample Assets folder. Open its MRUKBase scene, save a copy as Reality.unity. Disable the sample WorldLockTint and unrelated debug HUDs. Configure MRUK for real device scene data only, world lock on. Keep passthrough and boundary protection enabled. Run the Meta system Space Setup before starting this app. Configure EffectMesh to spawn for the current room, floor/wall/obstacle colliders, door/window cutouts and zero border. Ensure scene permission via Meta Project Setup Tool. Add an empty GameObject and attach RealityController, assign EffectMesh, CenterEyeAnchor and RealitySurface shader in Inspector. Build only Reality.unity for Android ARM64 using the sample XR settings and package com.achiggi.reality.

## Controls
A: toggle design after all sampled cells visited. X: cycle designs. B: show original passthrough or resume preview. Y: rebuild room review. The progress measures reviewed cells in known geometry, NOT completeness of sensor capture.

## Validation / roadmap
Source not yet compiled or tested on a headset. Test stereo, shaders, scene permissions, real room data, cutouts, tracking recovery, boundary and performance from a clear stationary area first. Stop if tracking shifts. Keep physical obstacles visible. Next: integrate system room capture, robust scan coverage, per-surface selection, persistent room designs, hand tracking, depth occlusion and higher quality PBR assets. No camera data or room data is uploaded. No automatic APK build yet.
