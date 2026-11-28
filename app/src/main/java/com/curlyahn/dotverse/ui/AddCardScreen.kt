package com.curlyahn.dotverse.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curlyahn.dotverse.DotVerseApp
import com.curlyahn.dotverse.data.CardRepository.AddResult
import com.curlyahn.dotverse.data.bible.VerseReferenceParser
import com.curlyahn.dotverse.data.memory.Deck
import com.curlyahn.dotverse.data.memory.MemoryDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddCardScreen(app: DotVerseApp, initialDeckId: String, back: () -> Unit, added: (Long) -> Unit) {
    val repo = app.repository
    val bibleDao = app.bibleDb.bibleDao()
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<String?>(null) }
    var previewRef by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var decks by remember { mutableStateOf<List<Deck>>(emptyList()) }
    var deckId by remember { mutableStateOf(initialDeckId.ifBlank { MemoryDatabase.MY_DECK_ID }) }
    var newDeckDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        decks = app.memoryDb.memoryDao().getDecks().filter { !it.isBuiltin }
        if (decks.none { it.id == deckId }) deckId = MemoryDatabase.MY_DECK_ID
    }

    // 입력할 때마다 잠시 뒤 미리보기
    LaunchedEffect(input) {
        error = null
        if (input.isBlank()) { preview = null; return@LaunchedEffect }
        delay(300)
        val ref = VerseReferenceParser.parse(input, bibleDao)
        if (ref == null) { preview = null; previewRef = ""; return@LaunchedEffect }
        val verses = VerseReferenceParser.load(ref, "KRV", bibleDao)
        val book = bibleDao.getBook(ref.bookId)
        previewRef = buildString {
            append(book?.nameKo ?: ""); append(" "); append(ref.chapter)
            when {
                ref.fromVerse == null -> append(if (ref.bookId == 19) "편" else "장")
                ref.toVerse != null && ref.toVerse != ref.fromVerse -> append(":${ref.fromVerse}-${ref.toVerse}")
                else -> append(":${ref.fromVerse}")
            }
        }
        preview = verses.joinToString(" ") { it.text }.ifBlank { null }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("구절 추가") },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                label = { Text("구절") },
                placeholder = { Text("예: 요 3:16, 롬 8:28-30, 시편 23편") },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 20.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )

            when {
                preview != null -> Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(previewRef, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(preview!!, fontSize = 18.sp, lineHeight = 28.sp)
                    }
                }
                input.isNotBlank() -> Text("구절을 찾는 중이거나, 성경에 없는 장·절이에요.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            OutlinedTextField(
                value = topic, onValueChange = { topic = it },
                label = { Text("주제 (선택)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )

            Text("넣을 세트", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                decks.forEach { d ->
                    FilterChip(selected = d.id == deckId, onClick = { deckId = d.id }, label = { Text(d.name) })
                }
                AssistChip(onClick = { newDeckDialog = true }, label = { Text("+ 새 세트") })
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                onClick = {
                    scope.launch {
                        when (val r = repo.addCard(input, deckId, topic.trim())) {
                            is AddResult.Added -> added(r.cardId)
                            AddResult.NotUnderstood -> error = "구절을 이해하지 못했어요. 예: 요 3:16"
                            AddResult.NoSuchVerse -> error = "성경에 없는 장·절이에요."
                            AddResult.Duplicate -> error = "이 세트에 이미 있는 구절이에요."
                        }
                    }
                },
                enabled = preview != null,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text("추가하고 바로 암송하기", fontSize = 18.sp) }
        }
    }

    if (newDeckDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newDeckDialog = false },
            title = { Text("새 세트") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    placeholder = { Text("예: 다락방 암송") }, singleLine = true)
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    scope.launch {
                        val id = repo.createDeck(name.trim())
                        decks = app.memoryDb.memoryDao().getDecks().filter { !it.isBuiltin }
                        deckId = id
                        newDeckDialog = false
                    }
                }) { Text("만들기") }
            },
            dismissButton = { TextButton(onClick = { newDeckDialog = false }) { Text("취소") } }
        )
    }
}
