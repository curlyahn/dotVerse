package com.curlyahn.dotverse.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val CONTACT_EMAIL = "curlyahn@hanmail.net"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(back: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
            "${info.versionName} (빌드 $code)"
        }.getOrDefault("")
    }
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("도움말 · 앱 정보") },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("도움말", fontSize = 17.sp) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("앱 정보", fontSize = 17.sp) })
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (tab == 0) HelpContent() else AboutContent(version) {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL"))
                        .putExtra(Intent.EXTRA_SUBJECT, "[닷버스] 문의")
                    runCatching { context.startActivity(intent) }
                }
            }
        }
    }
}

@Composable
private fun HelpContent() {
    Section("시작하기",
        "홈에서 카드 세트를 고르고 외울 구절을 누르면 반복 연습이 시작됩니다.\n" +
        "기본으로 '제자훈련 64구절'과 '네비게이토 주제별 60구절'이 들어 있습니다.")
    Section("구절 추가",
        "홈 오른쪽 아래 '구절 추가'를 누르고 구절을 입력하세요.\n" +
        "• 요 3:16  /  요한복음 3장 16절\n" +
        "• 롬 8:28-30  /  잠언 3장 5~6절\n" +
        "• 시편 23편 (장 전체)\n" +
        "• John 3:16  /  1 Jn 1:9\n" +
        "입력하면 본문이 바로 보이고, 넣을 세트를 고르거나 새 세트를 만들 수 있습니다. " +
        "직접 추가한 카드는 세트 화면에서 삭제할 수 있습니다.")
    Section("반복 연습",
        "번역본(개역개정·NIV)과 반복 횟수를 정하고 모드를 고르세요. 연습 중에는 화면이 꺼지지 않습니다.\n\n" +
        "• 읽기 — 한 번 읽을 때마다 '읽었어요 +1'\n" +
        "• 듣기 — 정한 횟수만큼 자동으로 읽어줍니다. '기계 음성' 또는 '내 녹음' 중에서 고르세요.\n" +
        "   - 목소리 설정: 음성 엔진·음성을 들어보고 고르고, 속도·높낮이·끊어 읽기·반복 사이 쉼을 조절합니다.\n" +
        "   - 녹음하기: 구절을 내 목소리로 한 번 녹음해 두면 그 녹음을 반복해 들려줍니다. 개역개정·NIV 따로 녹음됩니다.\n" +
        "• 가리기 — 단어를 가리고 외웁니다. '자동'은 반복할수록 더 많이 가리고, 1/3·2/3·전부로 고정할 수도 있습니다. " +
        "본문을 누르고 있는 동안만 전체가 보입니다.\n\n" +
        "오른쪽 위 '가-', '가+'로 글자 크기를 바꿀 수 있습니다.")
    Section("복습",
        "정한 횟수를 다 채우면 다음 복습일이 정해집니다. 1일 → 3일 → 7일 → 14일 → 30일 뒤로 점점 늘어나고, " +
        "다섯 번째 복습까지 마치면 '암송 완료' 표시가 붙습니다. 복습할 날이 된 구절은 홈 맨 위에 모입니다.\n" +
        "중간에 나가도 그때까지 반복한 횟수는 기록됩니다.")
    Section("듣기 모드에서 소리가 안 나면",
        "휴대폰 설정에서 '텍스트 음성 변환'을 검색해 한국어 음성 데이터가 설치되어 있는지 확인하세요. " +
        "NIV는 영어 음성이 필요합니다. 더 자연스러운 목소리를 원하면 Play 스토어에서 " +
        "'Google 음성 인식 및 합성'을 설치한 뒤 목소리 설정에서 Google 엔진을 고르세요.")
}

@Composable
private fun AboutContent(version: String, sendEmail: () -> Unit) {
    Column {
        Text("닷버스 (dotVerse)", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("하루 한 점씩, 말씀을 마음에", style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (version.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("버전 $version", style = MaterialTheme.typography.labelLarge)
        }
    }
    Section("성경 본문",
        "• 개역개정판 — 저작권: 대한성서공회\n" +
        "• NIV (New International Version) — 저작권: Biblica, Inc.\n" +
        "본문은 앱 안에 들어 있어 인터넷 없이 사용할 수 있습니다. " +
        "이 앱은 개인 암송용으로 만들었습니다.")
    Section("기본 암송 카드",
        "• 제자훈련 64구절 — 국제제자훈련원 제자훈련 교재(옥한흠) 1~3권 각 과의 암송 구절\n" +
        "• 네비게이토 주제별 60구절 — 5개 시리즈(A~E), 30주제 × 2구절\n" +
        "롬 11:36상, 렘 31:3하, 벧전 4:11상은 절의 일부만 외우는 구절이라 본문을 잘라 넣었습니다.")
    Section("개인정보",
        "암송 기록과 직접 추가한 구절은 이 휴대폰에만 저장되며, 어디로도 전송하지 않습니다. " +
        "녹음한 목소리도 휴대폰에만 저장됩니다. 앱을 삭제하면 기록과 녹음이 함께 지워집니다.")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("문의", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        TextButton(onClick = sendEmail, contentPadding = PaddingValues(0.dp)) {
            Text(CONTACT_EMAIL, fontSize = 17.sp)
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(body, fontSize = 17.sp, lineHeight = 27.sp)
    }
}
