# Phase 15 - Word-level captions and Hinglish improvements

- Captions are now created one recognized word/recognition part at a time instead of sentence-sized blocks.
- On Android 14+ (API 34+) the app requests Android's word timestamps and confidence metadata, then reads `SpeechRecognizer.RECOGNITION_PARTS` / `RecognitionPart` when the provider returns them.
- Source word start times are converted to timeline time using the clip playback speed. The next word's start is used as the current word's end; the final word ends at the clip boundary.
- If the speech provider does not return timestamped recognition parts, the app still creates one caption per word but uses proportional estimated timings and displays a status warning. These are not represented as acoustic-exact timings.
- Hinglish is a separate mode that requests Hindi-English language switching and language detection (`hi-IN`, `en-IN`) on Android 14+, where the recognizer and both language models support it.
- Android 13/API 33 and older provider implementations cannot provide this API's per-word RecognitionPart timestamps; the fallback timing is estimated.
- Recognition accuracy and language switching depend on the installed Android speech provider, supported language models, network, and recording quality. Roman Hinglish spelling is not guaranteed.
- No Android build/device test was possible in this environment because Android SDK/Gradle tooling is unavailable. ZIP integrity and static source checks only are performed.
