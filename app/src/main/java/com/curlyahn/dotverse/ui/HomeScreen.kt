package com.curlyahn.dotverse.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curlyahn.dotverse.DotVerseApp
import com.curlyahn.dotverse.data.memory.DeckSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(app: DotVerseApp, openDeck: (String) -> Unit, addCard: () -> Unit, openHelp: () -> Unit) {
    val dao = app.memoryDb.memoryDao()
    val decks by remember { dao.observeDecks() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val now = remember { System.currentTimeMillis() }
    val due by remember { dao.observeDueCount(now) }.collectAsStateWithLifecycle(initialValue = 0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("닷버스", fontWeight = FontWeight.Bold)
                        Text("말씀 암송", style = MaterialTheme.typography.labelMedium)
                    }
                },
                actions = {
                    IconButton(onClick = openHelp) { Icon(Icons.Default.Info, "도움말 · 앱 정보") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = addCard,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("구절 추가") }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = due > 0) { openDeck(DUE_DECK_ID) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DateRange, null)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (due > 0) "오늘 복습할 구절 ${due}개" else "오늘 복습할 구절이 없어요",
                            fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            items(decks, key = { it.deck.id }) { DeckItem(it) { openDeck(it.deck.id) } }
        }
    }
}

@Composable
private fun DeckItem(s: DeckSummary, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(20.dp)) {
            Text(s.deck.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (s.deck.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(s.deck.description, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            val ratio = if (s.cardCount == 0) 0f else s.masteredCount.toFloat() / s.cardCount
            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text("${s.cardCount}구절 · 암송 완료 ${s.masteredCount}", style = MaterialTheme.typography.labelLarge)
        }
    }
}
