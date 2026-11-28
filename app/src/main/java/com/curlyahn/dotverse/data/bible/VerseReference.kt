package com.curlyahn.dotverse.data.bible

/** "요3:16", "요한복음 3장 16절", "롬 8:28-30", "시편 23편", "1 John 1:9" 같은 입력을 해석합니다. */
data class VerseReference(
    val bookId: Int,
    val chapter: Int,
    val fromVerse: Int?,   // null 이면 장 전체
    val toVerse: Int?
)

object VerseReferenceParser {

    // (책) (장) [: 또는 장/편] [절] [- 또는 ~ 끝절]
    private val PATTERN = Regex(
        """^\s*(\d?\s*[가-힣A-Za-z]+\.?)\s*(\d+)\s*(?:(?:[:：]|장|편)\s*(?:(\d+)\s*절?)?)?\s*(?:[-~∼]\s*(\d+)\s*절?)?\s*$"""
    )

    fun normalizeAlias(s: String) = s.replace(Regex("""[\s.]"""), "").lowercase()

    suspend fun parse(input: String, dao: BibleDao): VerseReference? {
        val m = PATTERN.matchEntire(input.trim()) ?: return null
        val (bookRaw, ch, v1, v2) = m.destructured
        val bookId = dao.findBookId(normalizeAlias(bookRaw)) ?: return null
        val chapter = ch.toInt()
        val book = dao.getBook(bookId) ?: return null
        if (chapter !in 1..book.chapterCount) return null

        val from = v1.toIntOrNull()
        val to = v2.toIntOrNull() ?: from
        if (from != null && to != null && to < from) return null
        return VerseReference(bookId, chapter, from, to)
    }

    /** 해석한 구절의 본문을 가져옵니다. 장 전체면 1절~마지막 절. */
    suspend fun load(ref: VerseReference, translation: String, dao: BibleDao): List<Verse> {
        val from = ref.fromVerse ?: 1
        val to = ref.toVerse ?: dao.lastVerse(translation, ref.bookId, ref.chapter) ?: return emptyList()
        return dao.getVerses(translation, ref.bookId, ref.chapter, from, to)
    }
}
