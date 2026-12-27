package com.darsh.cameraprompter.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread
import kotlin.math.sqrt

data class VoiceStatus(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val audioLevel: Float = 0f, // 0..1 normalized
    val lastTranscript: String = "",
    val modeFallbackMessage: String? = null,
    val speechAvailable: Boolean = true
)

/**
 * Dual-engine voice tracker:
 * 1. In VOICE_MATCH mode: runs Android SpeechRecognizer continuously with partial results
 *    and emits live transcript snippets for word-level tracking.
 * 2. In VOICE_PACE mode: runs low-latency AudioRecord RMS energy metering to scroll smoothly
 *    while the user speaks and pause automatically during silence.
 */
class VoiceTracker(
    private val context: Context,
    private val onTranscript: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechActive = false
    private var restartScheduled = false
    private var consecutiveErrors = 0

    @Volatile
    private var meterRunning = false
    private var meterThread: Thread? = null
    private var sensitivity = 0.45f

    private val _status = MutableStateFlow(
        VoiceStatus(speechAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val status: StateFlow<VoiceStatus> = _status.asStateFlow()

    fun updateSensitivity(value: Float) {
        sensitivity = value.coerceIn(0.1f, 1.0f)
    }

    fun startSpeechMatch() {
        stopAll()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _status.value = _status.value.copy(
                speechAvailable = false,
                isListening = false,
                modeFallbackMessage = "Speech recognition unavailable — using Voice Pace"
            )
            startVoiceLevelMeter()
            return
        }
        speechActive = true
        consecutiveErrors = 0
        mainHandler.post { initAndListen() }
    }

    @SuppressLint("MissingPermission")
    fun startVoiceLevelMeter() {
        stopSpeechOnly()
        if (meterRunning) return
        meterRunning = true
        _status.value = _status.value.copy(isListening = true, isSpeaking = false)

        meterThread = thread(name = "VoiceLevelMeter", isDaemon = true) {
            val sampleRate = 16000
            val channel = AudioFormat.CHANNEL_IN_MONO
            val encoding = AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channel, encoding).coerceAtLeast(1024)
            var record: AudioRecord? = null
            try {
                record = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channel,
                    encoding,
                    minBuf * 2
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    _status.value = _status.value.copy(
                        isListening = false,
                        modeFallbackMessage = "Mic busy — using steady auto-scroll"
                    )
                    meterRunning = false
                    return@thread
                }
                record.startRecording()
                val buffer = ShortArray(minBuf)
                var smoothed = 0f

                while (meterRunning) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            val v = buffer[i] / 32768.0
                            sum += v * v
                        }
                        val rms = sqrt(sum / read).toFloat()
                        val normalized = (rms * 11f).coerceIn(0f, 1f)
                        smoothed = smoothed * 0.65f + normalized * 0.35f
                        // Higher sensitivity => lower threshold to count as speaking
                        val threshold = (0.34f - sensitivity * 0.27f).coerceIn(0.05f, 0.30f)
                        _status.value = _status.value.copy(
                            isListening = true,
                            audioLevel = smoothed,
                            isSpeaking = smoothed >= threshold,
                            modeFallbackMessage = null
                        )
                    } else if (read < 0) {
                        _status.value = _status.value.copy(
                            isListening = false,
                            isSpeaking = false,
                            modeFallbackMessage = "Mic busy — using steady auto-scroll"
                        )
                        break
                    }
                }
            } catch (_: Throwable) {
                _status.value = _status.value.copy(
                    isListening = false,
                    isSpeaking = false,
                    modeFallbackMessage = "Mic unavailable — using steady auto-scroll"
                )
            } finally {
                try {
                    record?.stop()
                } catch (_: Throwable) {
                }
                try {
                    record?.release()
                } catch (_: Throwable) {
                }
                meterRunning = false
            }
        }
    }

    fun stopAll() {
        speechActive = false
        restartScheduled = false
        stopMeterOnly()
        mainHandler.post {
            stopSpeechOnly()
            _status.value = _status.value.copy(
                isListening = false,
                isSpeaking = false,
                audioLevel = 0f
            )
        }
    }

    private fun stopMeterOnly() {
        meterRunning = false
        meterThread = null
    }

    private fun stopSpeechOnly() {
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Throwable) {
        }
        speechRecognizer = null
    }

    private fun initAndListen() {
        if (!speechActive) return
        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createListener())
                }
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }
            speechRecognizer?.startListening(intent)
            _status.value = _status.value.copy(isListening = true, modeFallbackMessage = null)
        } catch (_: Throwable) {
            scheduleRestart(600L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!speechActive || restartScheduled) return
        restartScheduled = true
        mainHandler.postDelayed({
            restartScheduled = false
            if (speechActive) {
                // Recreate recognizer if repeated errors occur
                if (consecutiveErrors >= 3) {
                    try {
                        speechRecognizer?.destroy()
                    } catch (_: Throwable) {
                    }
                    speechRecognizer = null
                }
                initAndListen()
            }
        }, delayMs)
    }

    private fun createListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            _status.value = _status.value.copy(isListening = true, modeFallbackMessage = null)
        }

        override fun onBeginningOfSpeech() {
            _status.value = _status.value.copy(isSpeaking = true)
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Android typically reports -2..10 dB
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _status.value = _status.value.copy(audioLevel = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _status.value = _status.value.copy(isSpeaking = false)
        }

        override fun onError(error: Int) {
            _status.value = _status.value.copy(isSpeaking = false)
            if (!speechActive) return
            consecutiveErrors++

            // If mic is busy (e.g. during video recording on restricted devices)
            if (error == SpeechRecognizer.ERROR_AUDIO || error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                _status.value = _status.value.copy(
                    modeFallbackMessage = "Mic busy — using steady auto-scroll"
                )
            } else if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                _status.value = _status.value.copy(
                    modeFallbackMessage = "Offline — using Voice Pace"
                )
                speechActive = false
                startVoiceLevelMeter()
                return
            }

            val delay = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 120L
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 450L
                else -> 350L
            }
            scheduleRestart(delay)
        }

        override fun onResults(results: Bundle?) {
            handleResults(results)
            if (speechActive) {
                scheduleRestart(80L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            handleResults(partialResults)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        private fun handleResults(bundle: Bundle?) {
            val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                _status.value = _status.value.copy(
                    lastTranscript = best,
                    isSpeaking = true
                )
                onTranscript(best)
            }
        }
    }
}
