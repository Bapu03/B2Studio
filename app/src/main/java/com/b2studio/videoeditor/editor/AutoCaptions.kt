package com.b2studio.videoeditor.editor

import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionPart
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.BufferedOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Language tags are requested from the installed Android speech service; actual availability is device/provider dependent. */
data class CaptionLanguage(val label: String, val tag: String, val autoSwitchHindiEnglish: Boolean = false)
data class CaptionWord(val text: String, val startMs: Long, val endMs: Long, val hasSourceTiming: Boolean)
data class CaptionTranscript(val words: List<CaptionWord>, val hasSourceWordTiming: Boolean)
val captionLanguages = listOf(
    CaptionLanguage("Hindi", "hi-IN"), CaptionLanguage("English (India)", "en-IN"),
    CaptionLanguage("Odia", "or-IN"), CaptionLanguage("Urdu", "ur-IN"),
    CaptionLanguage("Hinglish (Hindi + English auto-switch)", "hi-IN", autoSwitchHindiEnglish = true), CaptionLanguage("Tamil", "ta-IN"),
    CaptionLanguage("Telugu", "te-IN"), CaptionLanguage("Bengali", "bn-IN"),
    CaptionLanguage("Marathi", "mr-IN"), CaptionLanguage("Gujarati", "gu-IN"),
    CaptionLanguage("Punjabi", "pa-IN"), CaptionLanguage("Kannada", "kn-IN"),
    CaptionLanguage("Malayalam", "ml-IN"), CaptionLanguage("Assamese", "as-IN"),
    CaptionLanguage("Kashmiri", "ks-IN"), CaptionLanguage("Sanskrit", "sa-IN"),
    CaptionLanguage("Konkani", "kok-IN"), CaptionLanguage("Nepali", "ne-NP"),
    CaptionLanguage("Manipuri", "mni-IN"), CaptionLanguage("Sindhi", "sd-IN")
)

/**
 * Transcribes the selected video's audio using the device's installed Android speech-recognition
 * provider. Android 13+ audio-source injection is required; providers may still reject file input.
 */
suspend fun transcribeVideoAudio(context: Context, videoUri: Uri, language: CaptionLanguage, trimStartMs: Long = 0L, trimEndMs: Long = Long.MAX_VALUE, clipDurationMs: Long, playbackSpeed: Float = 1f): CaptionTranscript =
    suspendCancellableCoroutine { continuation ->
        if (Build.VERSION.SDK_INT < 33) {
            continuation.resumeWithException(IllegalStateException("Video se direct Auto Captions ke liye Android 13+ required hai."))
            return@suspendCancellableCoroutine
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            continuation.resumeWithException(IllegalStateException("Is device par speech recognition service available nahi hai."))
            return@suspendCancellableCoroutine
        }

        val pipe = try { ParcelFileDescriptor.createPipe() } catch (e: Exception) {
            continuation.resumeWithException(e); return@suspendCancellableCoroutine
        }
        val recognizer = try { SpeechRecognizer.createSpeechRecognizer(context) } catch (e: Exception) {
            pipe.forEach { runCatching { it.close() } }
            continuation.resumeWithException(e); return@suspendCancellableCoroutine
        }
        var finished = false
        fun finishError(message: String) {
            if (finished || !continuation.isActive) return
            finished = true
            runCatching { recognizer.destroy() }
            pipe.forEach { runCatching { it.close() } }
            continuation.resumeWithException(IllegalStateException(message))
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onSegmentResults(segmentResults: Bundle) = Unit
            override fun onEndOfSegmentedSession() = Unit
            override fun onError(error: Int) = finishError("Speech recognition failed (code $error). Language ya audio-source provider support nahi ho sakta.")
            override fun onResults(results: Bundle?) {
                if (finished || !continuation.isActive) return
                finished = true
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                val timedParts = if (Build.VERSION.SDK_INT >= 34 && results != null) {
                    runCatching { results.getParcelableArrayList<RecognitionPart>(SpeechRecognizer.RECOGNITION_PARTS).orEmpty() }.getOrDefault(emptyList())
                } else emptyList()
                runCatching { recognizer.destroy() }
                pipe.forEach { runCatching { it.close() } }
                if (text.isBlank()) continuation.resumeWithException(IllegalStateException("Speech recognizer ne koi clear speech detect nahi ki."))
                else continuation.resume(buildWordTranscript(text, timedParts, clipDurationMs, playbackSpeed))
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            if (Build.VERSION.SDK_INT >= 34) {
                putExtra(RecognizerIntent.EXTRA_REQUEST_WORD_TIMING, true)
                putExtra(RecognizerIntent.EXTRA_REQUEST_WORD_CONFIDENCE, true)
                if (language.autoSwitchHindiEnglish) {
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                    putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, arrayListOf("hi-IN", "en-IN"))
                    putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES, arrayListOf("hi-IN", "en-IN"))
                }
            }
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0])
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
        }
        try { recognizer.startListening(intent) } catch (e: Exception) { finishError("Recognizer start nahi hua: ${e.message}"); return@suspendCancellableCoroutine }

        // Decode selected video's audio track to mono 16 kHz PCM before feeding recognizer.
        Thread {
            try {
                decodeToPcm16kMono(context, videoUri, pipe[1], trimStartMs, trimEndMs)
            } catch (e: Exception) {
                finishError("Video audio decode nahi hua: ${e.message}")
            }
        }.start()

        continuation.invokeOnCancellation {
            runCatching { recognizer.cancel() }
            runCatching { recognizer.destroy() }
            pipe.forEach { runCatching { it.close() } }
        }
    }

private fun decodeToPcm16kMono(context: Context, uri: Uri, writeFd: ParcelFileDescriptor, trimStartMs: Long, trimEndMs: Long) {
    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    try {
        extractor.setDataSource(context, uri, null)
        var track = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { track = i; format = f; break }
        }
        if (track < 0 || format == null) throw IllegalArgumentException("Video mein audio track nahi mila.")
        val audioFormat = format
        val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
        extractor.selectTrack(track)
        val startUs = trimStartMs.coerceAtLeast(0L) * 1000L
        val endUs = if (trimEndMs == Long.MAX_VALUE) Long.MAX_VALUE else trimEndMs.coerceAtLeast(trimStartMs) * 1000L
        if (startUs > 0) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        val codec = MediaCodec.createDecoderByType(mime)
        decoder = codec
        codec.configure(audioFormat, null, null, 0)
        codec.start()
        val output = BufferedOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(writeFd), 64 * 1024)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var outputRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var outputChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var resampler = Pcm16Resampler(outputRate, outputChannels, 16000)
        while (!outputDone) {
            if (!inputDone) {
                val inputIndex = codec.dequeueInputBuffer(10_000)
                if (inputIndex >= 0) {
                    val input = codec.getInputBuffer(inputIndex)!!
                    var size = extractor.readSampleData(input, 0)
                    var sampleTime = extractor.sampleTime
                    while (size >= 0 && sampleTime < startUs) {
                        extractor.advance()
                        size = extractor.readSampleData(input, 0)
                        sampleTime = extractor.sampleTime
                    }
                    if (size < 0 || sampleTime >= endUs) {
                        codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, size, sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            when (val outIndex = codec.dequeueOutputBuffer(info, 10_000)) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outFormat = codec.outputFormat
                    outputRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    outputChannels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    resampler = Pcm16Resampler(outputRate, outputChannels, 16000)
                }
                else -> if (outIndex >= 0) {
                    val buffer = codec.getOutputBuffer(outIndex)
                    if (buffer != null && info.size > 0) {
                        val pcm = ByteArray(info.size)
                        buffer.position(info.offset); buffer.limit(info.offset + info.size); buffer.get(pcm)
                        output.write(resampler.convert(pcm))
                    }
                    outputDone = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    codec.releaseOutputBuffer(outIndex, false)
                }
            }
        }
        output.flush()
        output.close()
    } finally {
        runCatching { decoder?.stop() }; runCatching { decoder?.release() }
        runCatching { extractor.release() }
        runCatching { writeFd.close() }
    }
}

/** Small linear resampler + stereo-to-mono converter for PCM16 decoder output. */
private class Pcm16Resampler(private val sourceRate: Int, private val channels: Int, private val targetRate: Int) {
    private var sourceFramesSeen = 0L
    private var nextTargetSourcePosition = 0.0
    fun convert(bytes: ByteArray): ByteArray {
        if (sourceRate <= 0 || channels <= 0 || bytes.size < channels * 2) return ByteArray(0)
        val frames = bytes.size / (channels * 2)
        val mono = ShortArray(frames)
        for (f in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) {
                val p = (f * channels + c) * 2
                sum += ((bytes[p].toInt() and 0xff) or (bytes[p + 1].toInt() shl 8)).toShort().toInt()
            }
            mono[f] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val out = java.io.ByteArrayOutputStream()
        val step = sourceRate.toDouble() / targetRate
        while (nextTargetSourcePosition < sourceFramesSeen + frames) {
            val local = (nextTargetSourcePosition - sourceFramesSeen).toInt().coerceIn(0, frames - 1)
            val sample = mono[local].toInt()
            out.write(sample and 0xff); out.write((sample shr 8) and 0xff)
            nextTargetSourcePosition += step
        }
        sourceFramesSeen += frames
        return out.toByteArray()
    }
}

/**
 * API 34+ recognizers may return one RecognitionPart per word with its real start timestamp.
 * If a provider omits those parts, preserve word-by-word editing but clearly mark timings as estimated.
 */
private fun buildWordTranscript(text: String, parts: List<RecognitionPart>, durationMs: Long, playbackSpeed: Float): CaptionTranscript {
    val cleanWords = text.replace('\n', ' ').trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (cleanWords.isEmpty() || durationMs <= 0L) return CaptionTranscript(emptyList(), false)

    val usableParts = parts.mapNotNull { part ->
        val token = (part.formattedText ?: part.rawText).trim()
        val timestamp = (part.timestampMillis / playbackSpeed.coerceAtLeast(0.1f)).toLong()
        if (token.isBlank() || timestamp < 0L || timestamp > durationMs) null else token to timestamp
    }.filter { it.first.isNotBlank() }

    // RecognitionPart can contain punctuation attached to a word. Keep that text intact.
    val timed = usableParts.size == cleanWords.size && usableParts.zipWithNext().all { it.first.second <= it.second.second } &&
        (usableParts.size <= 1 || usableParts.any { it.second > 0L })
    if (timed) {
        val words = usableParts.mapIndexedNotNull { index, (token, start) ->
            val nextStart = usableParts.getOrNull(index + 1)?.second ?: durationMs
            val end = nextStart.coerceAtMost(durationMs).coerceAtLeast(start + 80L)
            if (start >= durationMs || end <= start) null else CaptionWord(token, start, end, true)
        }
        if (words.isNotEmpty()) return CaptionTranscript(words, true)
    }

    // Honest fallback: one caption per word, with proportional estimated timing (not acoustic alignment).
    val weights = cleanWords.map { it.codePointCount(0, it.length).coerceAtLeast(1).toLong() }
    val total = weights.sum().coerceAtLeast(1L)
    var cursor = 0L
    val estimated = cleanWords.mapIndexedNotNull { index, word ->
        val start = cursor
        val end = if (index == cleanWords.lastIndex) durationMs else
            (start + durationMs * weights[index] / total).coerceAtLeast(start + 80L).coerceAtMost(durationMs)
        cursor = end
        if (end > start) CaptionWord(word, start, end, false) else null
    }
    return CaptionTranscript(estimated, false)
}
