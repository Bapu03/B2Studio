# B2 Studio – Phase 11 foundation

## Implemented in this update
- Local on-device project repository using app-private SharedPreferences JSON.
- Draft autosave after edits and when leaving the editor; playhead position is saved after playback pauses.
- Restore saved clips, clip speed/filter/effect, canvas ratio, music URI, mute state, text/media layers, layer position/scale/color/timing/crop/font/effect.
- Projects screen search, All/Drafts/Exported filtering, open, rename and delete actions.
- Home screen shows the three most recently saved drafts.
- Project title can be renamed from the editor.
- Attempts to persist read access to imported media URIs so drafts can reopen after app restarts.
- Exported status is updated when MediaStore save succeeds.

## Important limitations still requiring implementation/testing
- No build could be run in this environment because the ZIP has no Gradle wrapper and Gradle/Android SDK are not installed here. Run the included GitHub Actions workflow or build in Android Studio before installing.
- URI permission persistence depends on the document provider; providers that do not grant persistable access may still make a media item unavailable later. A robust follow-up is copying imported source media into app-private project storage.
- Undo/redo history is not persisted between app sessions.
- Project thumbnails, drag-reordering clips, timeline zoom, frame-accurate seeking, audio fade/volume controls, captions, real template workflows, settings actions, cache management, and device/performance testing remain future work.
- Export cancellation/error cleanup and codec compatibility need physical-device testing.

## Phase 12 — Timeline drag-and-drop
- Added clip reordering by dragging a clip horizontally in the main timeline.
- Reordering rebuilds the Media3 playlist in the new order and keeps the playhead on the same active clip/offset.
- Timeline tap-to-seek and zoom behavior are retained.
- Build/device verification is still required; this environment does not have the Android SDK/Gradle installation needed to assemble the APK.
