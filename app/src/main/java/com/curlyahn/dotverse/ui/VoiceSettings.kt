package com.curlyahn.dotverse.ui

import android.content.Context
import android.speech.tts.Voice
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 읽어주기 설정 (휴대폰에 저장) */
data class VoiceSettings(
    val engine: String? = null,          // null = 휴대폰 기본 엔진
    val voiceKrv: String? = null,
    val voiceNiv: String? = null,
    val rate: Float = 0.9f,
    val pitch: Float = 1.0f,
    val pauseMs: Int = 350,              // 구절 안에서 구와 구 사이 쉼
    val repeatGapMs: Int = 1200          // 한 번 읽고 다음 반복까지 쉼
) {
    fun voiceFor(translation: String) = if (translation == "NIV") voiceNiv else voiceKrv
    fun withVoice(translation: String, name: String?) =
        if (translation == "NIV") copy(voiceNiv = name) else copy(voiceKrv = name)

    companion object {
        private const val PREFS = "voice_settings"

        fun load(context: Context): VoiceSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return VoiceSettings(
                engine = p.getString("engine", null),
                voiceKrv = p.getString("voice_krv", null),
                voiceNiv = p.getString("voice_niv", null),
                rate = p.getFloat("rate", 0.9f),
                pitch = p.getFloat("pitch", 1.0f),
                pauseMs = p.getInt("pause_ms", 350),
                repeatGapMs = p.getInt("repeat_gap_ms", 1200)
            )
        }

        fun save(context: Context, s: VoiceSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("engine", s.engine)
                .putString("voice_krv", s.voiceKrv)
                .putString("voice_niv", s.voiceNiv)
                .putFloat("rate", s.rate)
                .putFloat("pitch", s.pitch)
                .putInt("pause_ms", s.pauseMs)
                .putInt("repeat_gap_ms", s.repeatGapMs)
                .apply()
        }
    }
}

/**
 * 목소리 설정 창: 엔진, 음성(들어보기), 속도, 높낮이, 끊어 읽기 쉼.
 * 엔진을 바꾸면 onEngineChange 로 Speaker 를 새로 만들어야 합니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsDialog(
    speaker: Speaker,
    translation: String,
    sampleText: String,
    settings: VoiceSettings,
    onChange: (VoiceSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var engines by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var currentEngine by remember { mutableStateOf<String?>(null) }
    var voices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var previewJob by remember { mutableStateOf<Job?>(null) }
    val sample = remember(sampleText, translation) {
        Speaker.splitPhrases(sampleText, translation).take(2).joinToString(" ").ifBlank {
            if (translation == "NIV") "The LORD is my shepherd, I lack nothing." else "여호와는 나의 목자시니 내게 부족함이 없으리로다"
        }
    }

    LaunchedEffect(speaker, translation) {
        engines = speaker.engines()
        currentEngine = settings.engine ?: speaker.currentEngine()
        voices = speaker.voices(translation)
    }
    DisposableEffect(Unit) { onDispose { previewJob?.cancel(); speaker.stop() } }

    fun preview(s: VoiceSettings) {
        previewJob?.cancel()
        previewJob = scope.launch { speaker.speakVerse(sample, translation, s) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
        title = { Text("목소리 설정") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 520.dp)) {
                if (engines.size > 1) {
                    item {
                        Text("음성 엔진", fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            engines.forEach { (pkg, label) ->
                                FilterChip(
                                    selected = currentEngine == pkg,
                                    onClick = {
                                        currentEngine = pkg
                                        // 엔진이 바뀌면 음성 이름도 달라지므로 초기화
                                        onChange(settings.copy(engine = pkg, voiceKrv = null, voiceNiv = null))
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text("구글 음성이 더 자연스러운 경우가 많아요. 없으면 Play 스토어에서 'Google 음성 인식 및 합성'을 설치하세요.",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                item { Text(if (translation == "NIV") "영어 음성" else "한국어 음성", fontWeight = FontWeight.Bold) }
                if (voices.isEmpty()) {
                    item { Text("음성을 불러오는 중이거나, 이 엔진에 해당 언어 음성이 없어요.") }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val s = settings.withVoice(translation, null); onChange(s); preview(s)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = settings.voiceFor(translation) == null, onClick = {
                            val s = settings.withVoice(translation, null); onChange(s); preview(s)
                        })
                        Text("기본 음성", fontSize = 16.sp, modifier = Modifier.weight(1f))
                    }
                }
                itemsIndexed(voices, key = { _, v -> v.name }) { i, v ->
                    val selected = settings.voiceFor(translation) == v.name
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val s = settings.withVoice(translation, v.name); onChange(s); preview(s)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = {
                            val s = settings.withVoice(translation, v.name); onChange(s); preview(s)
                        })
                        Column(Modifier.weight(1f)) {
                            Text("음성 ${i + 1}" + qualityLabel(v), fontSize = 16.sp)
                            Text(v.name, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { preview(settings.withVoice(translation, v.name)) }) {
                            Icon(Icons.Default.PlayArrow, "들어보기")
                        }
                    }
                }

                item {
                    LabeledSlider("속도", settings.rate, 0.5f..1.5f, "${(settings.rate * 10).roundToInt() / 10f}x") {
                        onChange(settings.copy(rate = it))
                    }
                    LabeledSlider("높낮이", settings.pitch, 0.7f..1.3f, "${(settings.pitch * 10).roundToInt() / 10f}") {
                        onChange(settings.copy(pitch = it))
                    }
                }
                item {
                    Text("끊어 읽기", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "안 끊음", 200 to "짧게", 350 to "보통", 600 to "길게").forEach { (ms, label) ->
                            FilterChip(selected = settings.pauseMs == ms, onClick = { onChange(settings.copy(pauseMs = ms)) },
                                label = { Text(label) })
                        }
                    }
                    Text("반복 사이 쉼", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(500 to "0.5초", 1200 to "1초", 2500 to "2.5초", 5000 to "5초").forEach { (ms, label) ->
                            FilterChip(selected = settings.repeatGapMs == ms, onClick = { onChange(settings.copy(repeatGapMs = ms)) },
                                label = { Text(label) })
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = { preview(settings) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("지금 설정으로 들어보기")
                    }
                }
            }
        }
    )
}

private fun qualityLabel(v: Voice): String {
    val q = when {
        v.quality >= Voice.QUALITY_VERY_HIGH -> " · 최고 품질"
        v.quality >= Voice.QUALITY_HIGH -> " · 고품질"
        else -> ""
    }
    return q + if (v.isNetworkConnectionRequired) " · 인터넷 필요" else ""
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(display, modifier = Modifier.width(44.dp))
    }
}
