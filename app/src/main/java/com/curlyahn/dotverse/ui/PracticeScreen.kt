package com.curlyahn.dotverse.ui

import android.view.WindowManager
import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotverse.DotVerseApp
import com.curlyahn.dotverse.data.memory.Card as VerseCard
import com.curlyahn.dotverse.data.memory.PracticeSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Mode(val label: String) { READ("읽기"), LISTEN("듣기"), HIDE("가리기") }
enum class Source { TTS, MINE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PracticeScreen(app: DotVerseApp, cardId: Long, back: () -> Unit) {
    val repo = app.repository
    val dao = app.memoryDb.memoryDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var card by remember { mutableStateOf<VerseCard?>(null) }
    var ref by remember { mutableStateOf("") }
    var translation by remember { mutableStateOf("KRV") }
    var text by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(Mode.READ) }
    var target by remember { mutableIntStateOf(10) }
    var count by remember { mutableIntStateOf(0) }
    var fontSize by remember { mutableFloatStateOf(26f) }
    var voice by remember { mutableStateOf(VoiceSettings.load(context)) }
    fun updateVoice(v: VoiceSettings) { voice = v; VoiceSettings.save(context, v) }
    var source by remember { mutableStateOf(Source.TTS) }
    var recVersion by remember { mutableIntStateOf(0) }          // 녹음이 바뀌면 다시 확인
    var showVoiceSettings by remember { mutableStateOf(false) }
    var showRecorder by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    var hideLevel by remember { mutableStateOf(HideLevel.AUTO) }
    var session by remember { mutableStateOf<PracticeSession?>(null) }
    var finished by remember { mutableStateOf(false) }

    val speaker = remember(voice.engine) { Speaker(context, voice.engine) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    val recFile = remember(cardId, translation) { Recordings.file(context, cardId, translation) }
    val hasRecording = remember(recFile, recVersion) { recFile.exists() && recFile.length() > 0 }
    LaunchedEffect(hasRecording) { if (!hasRecording) source = Source.TTS }

    // 연습 중에는 화면이 꺼지지 않게
    val activity = context as? Activity
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    LaunchedEffect(cardId) {
        card = dao.getCard(cardId)
        card?.let { ref = repo.referenceLabel(it) }
    }
    LaunchedEffect(card, translation) {
        card?.let { text = repo.cardText(it, translation) }
    }

    suspend fun increment() {
        if (finished) return
        if (session == null) {
            val s = PracticeSession(cardId = cardId, translation = translation, mode = mode.name, targetCount = target)
            session = s.copy(id = dao.insertSession(s))
        }
        count += 1
        if (count >= target) {
            finished = true
            playing = false
            repo.finishSession(session!!, count)
        }
    }

    // 듣기 모드: 목표 횟수까지 계속 읽어줌
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        while (playing && !finished) {
            val ok = if (source == Source.MINE && hasRecording) playRecording(recFile, voice.rate.coerceIn(0.5f, 2f))
                     else speaker.speakVerse(text, translation, voice)
            if (!ok) { playing = false; break }
            increment()
            if (!finished) delay(voice.repeatGapMs.toLong())
        }
    }

    fun restart() {
        speaker.stop(); playing = false; count = 0; finished = false; session = null; peek = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ref, fontWeight = FontWeight.Bold)
                        card?.let {
                            val sub = listOf(it.label, it.topic).filter { s -> s.isNotBlank() }.joinToString(" · ")
                            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        // 중간에 나가도 한 만큼은 기록
                        val s = session
                        if (s != null && !finished && count > 0) scope.launch { repo.finishSession(s, count) }
                        back()
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") }
                },
                actions = {
                    TextButton(onClick = { fontSize = (fontSize - 2f).coerceAtLeast(16f) }) { Text("가-", fontSize = 16.sp) }
                    TextButton(onClick = { fontSize = (fontSize + 2f).coerceAtMost(44f) }) { Text("가+", fontSize = 20.sp) }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            // ---- 설정 ----
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("KRV" to "개역개정", "NIV" to "NIV").forEach { (id, label) ->
                    FilterChip(selected = translation == id, enabled = count == 0,
                        onClick = { translation = id }, label = { Text(label) })
                }
                Spacer(Modifier.width(8.dp))
                Mode.entries.forEach { m ->
                    FilterChip(selected = mode == m, enabled = count == 0 && !playing,
                        onClick = { mode = m }, label = { Text(m.label) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("반복", style = MaterialTheme.typography.titleMedium)
                IconButton(enabled = count == 0, onClick = { target = (target - 1).coerceAtLeast(1) }) { Icon(Icons.Default.Remove, "줄이기") }
                Text("$target", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                IconButton(enabled = count == 0, onClick = { target = (target + 1).coerceAtMost(999) }) { Icon(Icons.Default.Add, "늘리기") }
                listOf(5, 10, 30, 50).forEach { n ->
                    TextButton(enabled = count == 0, onClick = { target = n }) { Text("$n") }
                }
            }
            if (mode == Mode.HIDE) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
                    Text("가리기", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.CenterVertically))
                    HideLevel.entries.forEach { h ->
                        FilterChip(selected = hideLevel == h, onClick = { hideLevel = h }, label = { Text(h.label) })
                    }
                }
            }
            if (mode == Mode.LISTEN) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = source == Source.TTS, enabled = !playing,
                        onClick = { source = Source.TTS }, label = { Text("기계 음성") })
                    FilterChip(selected = source == Source.MINE, enabled = !playing && hasRecording,
                        onClick = { source = Source.MINE },
                        label = { Text(if (hasRecording) "내 녹음" else "내 녹음 (없음)") })
                    AssistChip(enabled = !playing, onClick = { showRecorder = true },
                        leadingIcon = { Icon(Icons.Default.Mic, null, Modifier.size(18.dp)) },
                        label = { Text(if (hasRecording) "다시 녹음" else "녹음하기") })
                    if (source == Source.TTS) {
                        AssistChip(enabled = !playing, onClick = { showVoiceSettings = true },
                            leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(18.dp)) },
                            label = { Text("목소리 설정") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("속도", style = MaterialTheme.typography.labelLarge)
                    Slider(value = voice.rate, onValueChange = { voice = voice.copy(rate = it) },
                        onValueChangeFinished = { updateVoice(voice) }, valueRange = 0.5f..1.5f,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    Text("${(voice.rate * 10).roundToInt() / 10f}x")
                }
            }

            // ---- 진행 ----
            LinearProgressIndicator(progress = { count / target.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Text("$count / $target", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally))

            // ---- 본문 ----
            val hiding = mode == Mode.HIDE && !peek && !finished
            val shown = if (hiding)
                hideWords(text, hideLevel.ratio(count, target), seed = cardId, hiddenColor = MaterialTheme.colorScheme.primary)
            else AnnotatedString(text)
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp)
                    .verticalScroll(rememberScrollState())
                    .pointerInput(mode) {
                        if (mode == Mode.HIDE) detectTapGestures(onPress = {
                            peek = true
                            tryAwaitRelease()
                            peek = false
                        })
                    }
            ) {
                Text(shown, fontSize = fontSize.sp, lineHeight = (fontSize * 1.6f).sp)
            }
            if (mode == Mode.HIDE && !finished) {
                Text(if (peek) "손을 떼면 다시 가려져요" else "본문을 누르고 있으면 전체가 보여요",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            // ---- 버튼 ----
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { restart() }, modifier = Modifier.height(64.dp)) {
                    Icon(Icons.Default.Replay, "처음부터")
                }
                when {
                    finished -> Button(onClick = back, modifier = Modifier.weight(1f).height(64.dp)) {
                        Text("완료! 목록으로", fontSize = 20.sp)
                    }
                    mode == Mode.LISTEN -> Button(
                        onClick = { if (playing) { playing = false; speaker.stop() } else playing = true },
                        modifier = Modifier.weight(1f).height(64.dp)
                    ) {
                        Icon(if (playing) Icons.Default.Stop else Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (playing) "멈춤" else "듣기 시작", fontSize = 20.sp)
                    }
                    else -> Button(
                        onClick = { peek = false; scope.launch { increment() } },
                        modifier = Modifier.weight(1f).height(64.dp)
                    ) { Text(if (mode == Mode.HIDE) "외웠어요 +1" else "읽었어요 +1", fontSize = 20.sp) }
                }
            }
        }
    }

    if (finished) {
        LaunchedEffect(Unit) { speaker.stop() }
    }

    if (showVoiceSettings) {
        VoiceSettingsDialog(
            speaker = speaker, translation = translation, sampleText = text, settings = voice,
            onChange = { updateVoice(it) }, onDismiss = { showVoiceSettings = false }
        )
    }
    if (showRecorder) {
        RecordDialog(
            ref = ref, text = text, file = recFile, hasRecording = hasRecording,
            onChanged = { recVersion++ },
            onDismiss = { showRecorder = false; recVersion++; if (recFile.exists() && recFile.length() > 0) source = Source.MINE }
        )
    }
}

/** 가리기 정도: 자동은 반복할수록 늘어나고(첫 회부터 일부 가림), 나머지는 고정 */
enum class HideLevel(val label: String) {
    AUTO("자동"), THIRD("1/3"), TWO_THIRDS("2/3"), ALL("전부");

    fun ratio(count: Int, target: Int): Float = when (this) {
        AUTO -> if (target <= 1) 1f else (0.2f + 0.8f * count / (target - 1)).coerceIn(0.2f, 1f)
        THIRD -> 1f / 3
        TWO_THIRDS -> 2f / 3
        ALL -> 1f
    }
}

/**
 * 단어를 가립니다. 가린 단어는 첫 글자만 남기고 나머지는 ○ 로 표시하고 색을 바꿉니다.
 * "하나님이" → "하○○○"   (같은 카드는 항상 같은 순서로 가려짐)
 */
fun hideWords(text: String, ratio: Float, seed: Long, hiddenColor: Color): AnnotatedString {
    val words = text.split(' ')
    val hideN = (words.size * ratio.coerceIn(0f, 1f)).roundToInt().coerceAtMost(words.size)
    val hidden = words.indices.shuffled(Random(seed)).take(hideN).toSet()
    return buildAnnotatedString {
        words.forEachIndexed { i, w ->
            if (i > 0) append(' ')
            if (i in hidden && w.isNotEmpty()) {
                append(w.first())
                withStyle(SpanStyle(color = hiddenColor, fontWeight = FontWeight.Bold)) {
                    append("○".repeat((w.length - 1).coerceAtLeast(1)))
                }
            } else append(w)
        }
    }
}
