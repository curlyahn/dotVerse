package com.curlyahn.dotverse.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curlyahn.dotverse.DotVerseApp
import com.curlyahn.dotverse.data.memory.Card as VerseCard
import com.curlyahn.dotverse.data.memory.CardWithProgress
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckScreen(
    app: DotVerseApp,
    deckId: String,
    back: () -> Unit,
    practice: (Long) -> Unit,
    addCard: () -> Unit
) {
    val dao = app.memoryDb.memoryDao()
    val isDue = deckId == DUE_DECK_ID
    val now = remember { System.currentTimeMillis() }
    val cards by remember(deckId) {
        if (isDue) dao.observeDueCards(now) else dao.observeCards(deckId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val deck by remember(deckId) {
        if (isDue) flowOf(null) else dao.observeDeck(deckId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<VerseCard?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isDue) "오늘 복습" else deck?.name ?: "") },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } }
            )
        },
        floatingActionButton = {
            if (!isDue && deck?.isBuiltin == false) {
                FloatingActionButton(onClick = addCard) { Icon(Icons.Default.Add, "구절 추가") }
            }
        }
    ) { pad ->
        if (cards.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (isDue) "복습할 구절이 없어요" else "아직 구절이 없어요.\n오른쪽 아래 + 로 추가하세요.",
                    style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(pad).fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(cards, key = { it.card.id }) { item ->
                    CardItem(app, item, onClick = { practice(item.card.id) },
                        onDelete = if (item.card.isBuiltin) null else ({ toDelete = item.card }))
                }
            }
        }
    }

    toDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("구절 삭제") },
            text = { Text("이 카드를 삭제할까요? 암송 기록도 함께 지워집니다.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { dao.deleteCard(card); Recordings.deleteAll(app, card.id) }; toDelete = null
                }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("취소") } }
        )
    }
}

@Composable
private fun CardItem(app: DotVerseApp, item: CardWithProgress, onClick: () -> Unit, onDelete: (() -> Unit)?) {
    val repo = app.repository
    val ref by produceState("", item.card) { value = repo.referenceLabel(item.card) }
    val text by produceState("", item.card) { value = repo.cardText(item.card, "KRV") }
    val p = item.progress

    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ref, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (p?.mastered == true) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.CheckCircle, "암송 완료", tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp))
                    }
                }
                val sub = listOf(item.card.label, item.card.topic).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(text, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (p != null && p.totalReps > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text("누적 ${p.totalReps}회 · 복습 ${p.reviewStep}단계",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "삭제") }
            }
        }
    }
}
