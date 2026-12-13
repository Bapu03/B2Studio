# Phase 14 - Auto Captions

## Implemented
- Added an Auto Captions tool to the editor toolbar.
- Added Indian language choices for Hindi, English (India), Odia, Urdu, Hinglish best-effort, Tamil, Telugu, Bengali, Marathi, Gujarati, Punjabi, Kannada, Malayalam, Assamese, Kashmiri, Sanskrit, Konkani, Nepali, Manipuri and Sindhi.
- Added Android SpeechRecognizer audio-source workflow for Android 13+ (API 33+) devices/providers that support `RecognizerIntent.EXTRA_AUDIO_SOURCE`.
- Added MediaExtractor + MediaCodec audio-track decoding, mono PCM16 resampling to 16 kHz, and trim-aware per-clip transcription.
- Added caption text layers positioned near the bottom of the video. They use the existing layer editor, project JSON autosave, undo, preview and export overlay path.
- Added caption text editing, styling, timing adjustment and delete through existing Text-layer controls.
- Added timeout/error feedback and a permission prompt.

## Important limitations
- This uses the device's installed Android speech recognition provider, not a bundled Whisper model or a dedicated cloud backend. The provider must support file audio input and the requested language tag. Availability and accuracy vary by device, installed speech service, network, accent and noise.
- Android documents that when a recognizer does not support `EXTRA_AUDIO_SOURCE`, it may open the microphone instead. The UI warns the user before requesting audio permission. Do not claim that all providers will process the supplied file.
- Phase 15 adds a separate Hinglish mode that requests Hindi-English language switching on Android 14+; actual support depends on the recognizer and downloaded language models. Roman-script Hinglish transliteration is not guaranteed.
- Phase 15 creates one caption layer per word. On Android 14+ when the provider returns `RecognitionPart` word timestamps, starts are audio-derived; if the provider omits them (or on Android 13), timings are proportional estimates and the UI warns the user.
- Multi-clip projects are transcribed clip-by-clip. Video clips without an audio track will report an error.
- Runtime testing on real Android 13+ devices and language-provider coverage testing are still required.

## Build verification
No Gradle executable or Android SDK is available in the current environment, so `assembleDebug` could not be run here. This archive is source code, not a verified APK.
