# B2Studio build fixes

Applied fixes for the GitHub Actions Kotlin compilation errors shown in the supplied screenshots:

1. Replaced direct `EditedMediaItemSequence(...)` constructor calls with Media3 1.9.3 factory methods. The main timeline uses `withAudioAndVideoFrom`; music and overlay audio tracks use `withAudioFrom`.
2. Marked `overlaySounds` as opting into Media3 `UnstableApi`, which owns the sequence API.
3. Converted the timeline drag area's `IntSize.width` to `Float` before passing it to `coerceIn`, fixing the Int/Float mismatch.

The archive was checked for ZIP integrity and the edited source references were checked. A full Android Gradle build was not run in this environment because Gradle/Android SDK tooling is not installed here.
