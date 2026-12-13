# Phase 13 — Advanced Audio Controls

Implemented on top of Phase 12 (timeline drag-and-drop):

- Independent volume sliders for source-video audio and added background music.
- Existing source-video mute switch remains available; mute now composes with the video-volume setting.
- Shared timeline fade-in and fade-out controls (0–10 seconds), applied during preview and export to the source-video audio and background music.
- Audio settings are included in project JSON autosave and draft restore. Older drafts use safe defaults.
- Export audio processing uses Media3 GainProcessor / DefaultGainProvider for volume and linear fades; Media3 dependencies were aligned to 1.9.3.

Notes:
- Overlay-video audio remains controlled separately by its existing per-layer mute switch and is not affected by the main video/music volume sliders.
- Build and device playback/export tests could not be run in this environment because Gradle and the Android SDK are not installed. Verify on a device/emulator, especially audio mixing and fade behavior with clips that use different playback speeds.
