package com.curlyahn.dotverse.data

import com.curlyahn.dotverse.data.bible.BibleDao
import com.curlyahn.dotverse.data.bible.VerseReferenceParser
import com.curlyahn.dotverse.data.memory.*
import java.util.UUID
import java.util.concurrent.TimeUnit

/** 카드 추가·본문 조회·연습 기록을 한곳에서 처리합니다. */
class CardRepository(
    private val bible: BibleDao,
    private val memory: MemoryDao
) {
    sealed interface AddResult {
        data class Added(val cardId: Long) : AddResult
        data object NotUnderstood : AddResult      // 구절 입력을 해석하지 못함
        data object NoSuchVerse : AddResult        // 성경에 없는 장·절
        data object Duplicate : AddResult          // 같은 세트에 이미 있음
    }

    /** "롬 8:28", "요한복음 3장 16-18절" 처럼 입력한 구절을 카드로 추가 (기본: 내 암송 세트) */
    suspend fun addCard(
        input: String,
        deckId: String = MemoryDatabase.MY_DECK_ID,
        topic: String = "",
        memo: String? = null
    ): AddResult {
        val ref = VerseReferenceParser.parse(input, bible) ?: return AddResult.NotUnderstood
        val spec = when {
            ref.fromVerse == null -> ""                                   // 장 전체
            ref.toVerse == null || ref.toVerse == ref.fromVerse -> "${ref.fromVerse}"
            else -> "${ref.fromVerse}-${ref.toVerse}"
        }
        val check = if (spec.isEmpty()) listOf(1) else expandVerseSpec(spec)
        if (bible.getVersesIn("KRV", ref.bookId, ref.chapter, check).size != check.size) return AddResult.NoSuchVerse
        if (memory.countSame(deckId, ref.bookId, ref.chapter, spec) > 0) return AddResult.Duplicate

        val id = memory.insertCard(
            Card(
                deckId = deckId, topic = topic, bookId = ref.bookId, chapter = ref.chapter,
                verseSpec = spec, memo = memo, sortOrder = memory.nextSortOrder(deckId)
            )
        )
        return AddResult.Added(id)
    }

    /** 새 카드 세트 만들기 (예: "우리 다락방 암송") */
    suspend fun createDeck(name: String, description: String = ""): String {
        val id = UUID.randomUUID().toString()
        memory.insertDeck(Deck(id = id, name = name, description = description, sortOrder = 100))
        return id
    }

    /** 카드에 표시할 구절 이름: "롬 11:36상", "시 119:9,11" */
    suspend fun referenceLabel(card: Card): String {
        val book = bible.getBook(card.bookId) ?: return ""
        val verses = when {
            card.verseSpec.isNotEmpty() -> "${card.chapter}:${card.verseSpec}${card.part ?: ""}"
            card.bookId == 19 -> "${card.chapter}편"     // 시편은 '편'
            else -> "${card.chapter}장"
        }
        return "${book.abbrKo} $verses"
    }

    /** 카드 본문. 직접 지정한 본문이 있으면 그것을, 없으면 성경 DB에서 가져옵니다. */
    suspend fun cardText(card: Card, translation: String, hideHeadings: Boolean = true): String {
        val override = if (translation == "KRV") card.krvText else card.nivText
        if (!override.isNullOrBlank()) return override
        val verses = if (card.verseSpec.isEmpty()) {
            val last = bible.lastVerse(translation, card.bookId, card.chapter) ?: return ""
            bible.getVerses(translation, card.bookId, card.chapter, 1, last)
        } else {
            bible.getVersesIn(translation, card.bookId, card.chapter, expandVerseSpec(card.verseSpec))
        }
        return verses.joinToString(" ") { v ->
            if (hideHeadings) v.text.replace(HEADING, "").trim() else v.text
        }
    }

    /** 반복 연습을 마쳤을 때 호출: 기록 저장 + 다음 복습일 계산 */
    suspend fun finishSession(session: PracticeSession, completed: Int, now: Long = System.currentTimeMillis()) {
        memory.updateSession(session.copy(completedCount = completed, finishedAt = now))
        val old = memory.getProgress(session.cardId) ?: CardProgress(cardId = session.cardId)
        val reachedTarget = completed >= session.targetCount
        val step = if (reachedTarget) (old.reviewStep + 1).coerceAtMost(REVIEW_DAYS.size) else old.reviewStep
        val nextDays = REVIEW_DAYS[(step - 1).coerceIn(0, REVIEW_DAYS.lastIndex)]
        memory.upsertProgress(
            old.copy(
                totalReps = old.totalReps + completed,
                reviewStep = step,
                mastered = step >= REVIEW_DAYS.size,
                lastPracticedAt = now,
                nextReviewAt = now + TimeUnit.DAYS.toMillis(nextDays)
            )
        )
    }

    companion object {
        private val HEADING = Regex("""\[[^\]]*]""")      // 시편 표제 등 [다윗의 시]
        val REVIEW_DAYS = longArrayOf(1, 3, 7, 14, 30)    // 목표 횟수를 채울 때마다 다음 단계

        /** "9-10" → [9,10], "9,11" → [9,11], "3-4,6" → [3,4,6] */
        fun expandVerseSpec(spec: String): List<Int> = spec.split(',').flatMap { part ->
            val p = part.trim()
            if ('-' in p) {
                val (a, b) = p.split('-').map { it.trim().toInt() }
                (a..b).toList()
            } else listOf(p.toInt())
        }
    }
}
