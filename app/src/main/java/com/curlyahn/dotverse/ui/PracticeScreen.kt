package com.curlyahn.dotverse.ui

import android.view.WindowManager
import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotverse.DotVerseApp
import com.curlyahn.dotverse.data.memory.Card as VerseCard
import com.curlyahn.dotverse.data.memory.PracticeSession
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Mode(val label: String) { READ("읽기"), LISTEN("듣기"), HIDE("가리기") }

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
    var speechRate by remember { mutableFloatStateOf(0.9f) }
    var playing by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<PracticeSession?>(null) }
    var finished by remember { mutableStateOf(false) }

    val speaker = remember { Speaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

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
            val ok = speaker.speak(text, translation, speechRate)
            if (!ok) { playing = false; break }
            increment()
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
            if (mode == Mode.LISTEN) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("읽기 속도", style = MaterialTheme.typography.labelLarge)
                    Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.5f..1.5f,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    Text("${(speechRate * 10).roundToInt() / 10f}x")
                }
            }

            // ---- 진행 ----
            LinearProgressIndicator(progress = { count / target.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Text("$count / $target", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally))

            // ---- 본문 ----
            val shown = if (mode == Mode.HIDE && !peek && !finished)
                hideWords(text, count, target, seed = cardId) else text
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp)
                    .verticalScroll(rememberScrollState())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        enabled = mode == Mode.HIDE
                    ) { peek = !peek }
            ) {
                Text(shown, fontSize = fontSize.sp, lineHeight = (fontSize * 1.6f).sp)
            }
            if (mode == Mode.HIDE && !finished) {
                Text(if (peek) "다시 누르면 가려져요" else "본문을 누르면 잠깐 전체를 볼 수 있어요",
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
}

/**
 * 반복할수록 단어를 점점 가립니다. (처음엔 0%, 마지막엔 100%)
 * 가린 단어는 첫 글자만 남깁니다: "하나님이" → "하○○○"
 */
fun hideWords(text: String, count: Int, target: Int, seed: Long): String {
    val words = text.split(' ')
    if (words.isEmpty() || target <= 0) return text
    val ratio = (count.toFloat() / target).coerceIn(0f, 1f)
    val hideN = (words.size * ratio).roundToInt()
    val order = words.indices.shuffled(Random(seed))
    val hidden = order.take(hideN).toSet()
    return words.mapIndexed { i, w ->
        if (i in hidden && w.length > 1) "${w.first()}" + "○".repeat(w.length - 1) else w
    }.joinToString(" ")
}
