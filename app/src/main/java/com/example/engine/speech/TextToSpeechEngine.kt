package com.example.engine.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class TtsVoiceInfo(
    val name: String,
    val localeLabel: String,
    val isOffline: Boolean
)

data class TtsUiState(
    val isInitialized: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val currentBookTitle: String = "",
    val currentChapterTitle: String = "",
    val currentParagraphIndex: Int = 0,
    val totalParagraphs: Int = 0,
    val currentParagraphPreview: String = "",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val selectedVoiceName: String = "",
    val availableVoices: List<TtsVoiceInfo> = emptyList(),
    val sleepTimerRemainingSeconds: Int = 0,
    val stopAtEndOfChapter: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Genuine Android TextToSpeech read-aloud & audiobook-style listening engine
 * with paragraph-level navigation, offline/network voice distinction, and sleep timer.
 */
class TextToSpeechEngine(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tts: TextToSpeech? = null
    private var paragraphs: List<String> = emptyList()
    private var onChapterFinishedCallback: (() -> Unit)? = null
    private var sleepTimerJob: Job? = null

    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                engine?.language = Locale.getDefault()
                val voices = runCatching {
                    engine?.voices.orEmpty()
                        .sortedBy { it.isNetworkConnectionRequired }
                        .take(30)
                        .map { v ->
                            TtsVoiceInfo(
                                name = v.name,
                                localeLabel = v.locale.displayName,
                                isOffline = !v.isNetworkConnectionRequired
                            )
                        }
                }.getOrDefault(emptyList())

                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        scope.launch { advanceAfterUtterance() }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        scope.launch {
                            _state.update { it.copy(isPlaying = false, errorMessage = "Speech synthesis encountered an error.") }
                        }
                    }
                })

                _state.update {
                    it.copy(
                        isInitialized = true,
                        availableVoices = voices,
                        selectedVoiceName = engine?.voice?.name.orEmpty(),
                        errorMessage = null
                    )
                }
            } else {
                _state.update {
                    it.copy(isInitialized = false, errorMessage = "Android Text-to-Speech engine unavailable on this device.")
                }
            }
        }
    }

    fun startReading(
        bookTitle: String,
        chapterTitle: String,
        chapterParagraphs: List<String>,
        startIndex: Int = 0,
        rate: Float = _state.value.speechRate,
        pitch: Float = _state.value.pitch,
        onChapterFinished: (() -> Unit)? = null
    ) {
        val cleaned = chapterParagraphs.map { it.trim() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) {
            _state.update { it.copy(errorMessage = "No readable text found on this page.") }
            return
        }
        paragraphs = cleaned
        onChapterFinishedCallback = onChapterFinished
        val safeIdx = startIndex.coerceIn(0, paragraphs.lastIndex)
        tts?.setSpeechRate(rate)
        tts?.setPitch(pitch)
        _state.update {
            it.copy(
                currentBookTitle = bookTitle,
                currentChapterTitle = chapterTitle,
                currentParagraphIndex = safeIdx,
                totalParagraphs = paragraphs.size,
                currentParagraphPreview = paragraphs[safeIdx],
                speechRate = rate,
                pitch = pitch,
                isPlaying = true,
                isPaused = false,
                errorMessage = null
            )
        }
        speakCurrentParagraph()
    }

    fun speakSingleWord(word: String) {
        if (!_state.value.isInitialized || word.isBlank()) return
        tts?.speak(word.trim(), TextToSpeech.QUEUE_FLUSH, Bundle(), "word_${System.currentTimeMillis()}")
    }

    fun pause() {
        tts?.stop()
        _state.update { it.copy(isPlaying = false, isPaused = paragraphs.isNotEmpty()) }
    }

    fun resume() {
        if (paragraphs.isEmpty()) return
        _state.update { it.copy(isPlaying = true, isPaused = false) }
        speakCurrentParagraph()
    }

    fun stop() {
        tts?.stop()
        sleepTimerJob?.cancel()
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                sleepTimerRemainingSeconds = 0,
                stopAtEndOfChapter = false
            )
        }
    }

    fun nextParagraph() {
        if (paragraphs.isEmpty()) return
        val next = (_state.value.currentParagraphIndex + 1).coerceAtMost(paragraphs.lastIndex)
        _state.update { it.copy(currentParagraphIndex = next, currentParagraphPreview = paragraphs[next]) }
        if (_state.value.isPlaying) speakCurrentParagraph()
    }

    fun previousParagraph() {
        if (paragraphs.isEmpty()) return
        val prev = (_state.value.currentParagraphIndex - 1).coerceAtLeast(0)
        _state.update { it.copy(currentParagraphIndex = prev, currentParagraphPreview = paragraphs[prev]) }
        if (_state.value.isPlaying) speakCurrentParagraph()
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 2.5f)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
        if (_state.value.isPlaying) speakCurrentParagraph()
    }

    fun setPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.6f, 1.6f)
        tts?.setPitch(clamped)
        _state.update { it.copy(pitch = clamped) }
        if (_state.value.isPlaying) speakCurrentParagraph()
    }

    fun selectVoice(voiceName: String) {
        val match = tts?.voices?.firstOrNull { it.name == voiceName }
        if (match != null) {
            tts?.voice = match
            _state.update { it.copy(selectedVoiceName = voiceName) }
            if (_state.value.isPlaying) speakCurrentParagraph()
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSeconds = 0, stopAtEndOfChapter = false) }
            return
        }
        val totalSec = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSeconds = totalSec, stopAtEndOfChapter = false) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSeconds = remaining) }
            }
            pause()
        }
    }

    fun setStopAtEndOfChapter(enabled: Boolean) {
        sleepTimerJob?.cancel()
        _state.update { it.copy(sleepTimerRemainingSeconds = 0, stopAtEndOfChapter = enabled) }
    }

    private fun speakCurrentParagraph() {
        val idx = _state.value.currentParagraphIndex
        if (idx !in paragraphs.indices) return
        val text = paragraphs[idx]
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "para_$idx")
    }

    private fun advanceAfterUtterance() {
        val st = _state.value
        if (!st.isPlaying) return
        val next = st.currentParagraphIndex + 1
        if (next < paragraphs.size) {
            _state.update { it.copy(currentParagraphIndex = next, currentParagraphPreview = paragraphs[next]) }
            speakCurrentParagraph()
        } else {
            if (st.stopAtEndOfChapter) {
                stop()
            } else {
                _state.update { it.copy(isPlaying = false, isPaused = false) }
                onChapterFinishedCallback?.invoke()
            }
        }
    }

    fun shutdown() {
        sleepTimerJob?.cancel()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }
}
