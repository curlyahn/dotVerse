package com.curlyahn.dotverse.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun RecordDialog(
    ref: String,
    text: String,
    file: File,
    hasRecording: Boolean,
    onChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { VoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(hasRecording) }
    var seconds by remember { mutableIntStateOf(0) }
    var playJob by remember { mutableStateOf<Job?>(null) }
    var playingBack by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun startRecording() {
        playJob?.cancel()
        runCatching { recorder.start(file) }
            .onSuccess { recording = true; seconds = 0; message = null }
            .onFailure { message = "녹음을 시작하지 못했어요." }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else message = "마이크 권한이 있어야 녹음할 수 있어요."
    }

    fun requestStart() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) startRecording() else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun stopRecording() {
        val ok = recorder.stop(save = true)
        recording = false
        if (ok) { saved = true; onChanged() } else message = "녹음이 너무 짧아요. 다시 해 주세요."
    }

    LaunchedEffect(recording) {
        while (recording) { delay(1000); seconds++ }
    }
    DisposableEffect(Unit) {
        onDispose { recorder.stop(save = false); playJob?.cancel() }
    }

    AlertDialog(
        onDismissRequest = { if (!recording) onDismiss() },
        title = { Text("내 목소리로 녹음") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("녹음 버튼을 누르고 아래 구절을 읽어 주세요. 듣기 모드에서 이 녹음을 정한 횟수만큼 반복해 들려줍니다.",
                    style = MaterialTheme.typography.bodyMedium)
                Card {
                    Column(Modifier.padding(14.dp).heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        Text(ref, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(text, fontSize = 20.sp, lineHeight = 32.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (recording) {
                        Button(onClick = { stopRecording() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                            Icon(Icons.Default.Stop, null); Spacer(Modifier.width(6.dp)); Text("정지")
                        }
                        Text("녹음 중 %d:%02d".format(seconds / 60, seconds % 60), fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error)
                    } else {
                        Button(onClick = { requestStart() }) {
                            Icon(Icons.Default.FiberManualRecord, null); Spacer(Modifier.width(6.dp))
                            Text(if (saved) "다시 녹음" else "녹음 시작")
                        }
                        if (saved) {
                            IconButton(onClick = {
                                if (playingBack) { playJob?.cancel(); playingBack = false }
                                else {
                                    playingBack = true
                                    playJob = scope.launch { playRecording(file, 1f); playingBack = false }
                                }
                            }) { Icon(if (playingBack) Icons.Default.Stop else Icons.Default.PlayArrow, "들어보기") }
                            IconButton(onClick = {
                                playJob?.cancel(); file.delete(); saved = false; onChanged()
                            }) { Icon(Icons.Default.Delete, "녹음 삭제") }
                        }
                    }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !recording, onClick = onDismiss) { Text("완료") } }
    )
}
