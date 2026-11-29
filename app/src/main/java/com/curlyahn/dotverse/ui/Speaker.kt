package com.curlyahn.dotverse.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * 안드로이드 TTS 로 구절을 읽어줍니다.
 * - 엔진(삼성/구글 등)과 음성을 고를 수 있고
 * - 구절을 의미 단위로 끊어서 사이사이 쉬면서 읽어 덜 기계적으로 들리게 합니다.
 */
class Speaker(context: Context, enginePackage: String?) {
    private val ready = CompletableDeferred<Boolean>()
    private val waiting = ConcurrentHashMap<String, (Boolean) -> Unit>()

    private val tts: TextToSpeech = TextToSpeech(
        context.applicationContext,
        { status -> ready.complete(status == TextToSpeech.SUCCESS) },
        enginePackage?.takeIf { it.isNotBlank() }
    ).apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {}
            override fun onDone(utteranceId: String) { waiting.remove(utteranceId)?.invoke(true) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) { waiting.remove(utteranceId)?.invoke(false) }
            override fun onError(utteranceId: String, errorCode: Int) { waiting.remove(utteranceId)?.invoke(false) }
            override fun onStop(utteranceId: String, interrupted: Boolean) { waiting.remove(utteranceId)?.invoke(false) }
        })
    }

    suspend fun isReady() = ready.await()

    /** 설치된 TTS 엔진 목록 (패키지명 to 이름) */
    suspend fun engines(): List<Pair<String, String>> {
        if (!ready.await()) return emptyList()
        return tts.engines.map { it.name to it.label }
    }

    suspend fun currentEngine(): String? = if (ready.await()) tts.defaultEngine else null

    /** 해당 언어로 쓸 수 있는 음성. 품질 높은 것, 기기 안에 있는 것 먼저 */
    suspend fun voices(translation: String): List<Voice> {
        if (!ready.await()) return emptyList()
        val lang = langOf(translation).language
        return (tts.voices ?: emptySet())
            .filter { it.locale.language == lang }
            .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in (it.features ?: emptySet()) }
            .sortedWith(compareByDescending<Voice> { it.quality }
                .thenBy { it.isNetworkConnectionRequired }
                .thenBy { it.name })
    }

    /** 구절 전체를 끊어 읽기로 한 번 읽습니다. 끝까지 읽으면 true */
    suspend fun speakVerse(text: String, translation: String, settings: VoiceSettings): Boolean {
        if (!ready.await()) return false
        applyVoice(translation, settings)
        val chunks = splitPhrases(text, translation)
        chunks.forEachIndexed { i, chunk ->
            if (!speakOnce(chunk)) return false
            if (i < chunks.lastIndex && settings.pauseMs > 0) delay(settings.pauseMs.toLong())
        }
        return true
    }

    private fun applyVoice(translation: String, s: VoiceSettings) {
        val wanted = s.voiceFor(translation)
        val voice = wanted?.let { name -> tts.voices?.firstOrNull { it.name == name } }
        if (voice != null) tts.voice = voice else tts.language = langOf(translation)
        tts.setSpeechRate(s.rate)
        tts.setPitch(s.pitch)
    }

    private suspend fun speakOnce(text: String): Boolean {
        val id = UUID.randomUUID().toString()
        return suspendCancellableCoroutine { cont ->
            waiting[id] = { ok -> if (cont.isActive) cont.resume(ok) }
            cont.invokeOnCancellation { waiting.remove(id); tts.stop() }
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) {
                waiting.remove(id); if (cont.isActive) cont.resume(false)
            }
        }
    }

    fun stop() = tts.stop()
    fun shutdown() { tts.stop(); tts.shutdown() }

    companion object {
        fun langOf(translation: String): Locale = if (translation == "NIV") Locale.US else Locale.KOREAN

        // 개역개정에서 숨을 쉬는 연결 어미들 (예: 사랑하사, 주셨으니, 믿는 자마다, 하고, 하며)
        private val KO_BREAK_ENDINGS = listOf(
            "사", "니", "고", "며", "매", "되", "면", "서", "여", "나", "라", "다", "요", "마다", "지라", "거늘", "도다", "니와", "에게는"
        )

        /** 구절을 의미 단위(구)로 나눕니다. 너무 짧게 끊기지 않도록 최소 3어절 */
        fun splitPhrases(text: String, translation: String): List<String> {
            val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.size <= 4) return listOf(text.trim())
            val out = mutableListOf<String>()
            var cur = mutableListOf<String>()
            for ((i, w) in words.withIndex()) {
                cur += w
                val remaining = words.size - i - 1
                val punct = w.last() in ",.;:!?”’\"'"
                val koBreak = translation != "NIV" && KO_BREAK_ENDINGS.any { w.endsWith(it) }
                if ((punct || koBreak) && cur.size >= 3 && remaining >= 2) {
                    out += cur.joinToString(" "); cur = mutableListOf()
                }
            }
            if (cur.isNotEmpty()) out += cur.joinToString(" ")
            return out
        }
    }
}
