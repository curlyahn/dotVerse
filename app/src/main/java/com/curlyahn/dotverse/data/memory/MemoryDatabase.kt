package com.curlyahn.dotverse.data.memory

import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/*
 * 암송 기록 DB (사용자 데이터, 기기에만 저장)
 * - 성경 본문 DB(bible.db)와 분리되어 있어서 본문 DB를 교체해도 기록이 남습니다.
 * - 처음 만들어질 때 assets/builtin_decks.json 의 기본 카드 세트를 넣습니다.
 */

/** 카드 묶음: 제자훈련 64구절, 네비게이토 60구절, 내 암송 등 */
@Entity(tableName = "decks")
data class Deck(
    @PrimaryKey val id: String,                         // "dmi64", "nav60", "my", 또는 UUID
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)

/** 암송 카드 한 장 = 구절 하나(또는 한 장 안의 여러 절) */
@Entity(
    tableName = "cards",
    foreignKeys = [ForeignKey(entity = Deck::class, parentColumns = ["id"], childColumns = ["deck_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("deck_id")]
)
data class Card(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "deck_id") val deckId: String,
    val label: String = "",                             // "1권 1과 A", "A-1"
    val topic: String = "",                             // "나의 신앙 고백과 간증"
    @ColumnInfo(name = "book_id") val bookId: Int,
    val chapter: Int,
    @ColumnInfo(name = "verse_spec") val verseSpec: String, // "16", "9-10", "9,11", "" = 장 전체
    val part: String? = null,                           // "상" / "하" (절의 일부만 외울 때)
    @ColumnInfo(name = "krv_text") val krvText: String? = null, // 본문 직접 지정(일부 절·수정한 본문)
    @ColumnInfo(name = "niv_text") val nivText: String? = null,
    val memo: String? = null,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

/** 카드별 누적 암송 상태 */
@Entity(
    tableName = "card_progress",
    foreignKeys = [ForeignKey(entity = Card::class, parentColumns = ["id"], childColumns = ["card_id"], onDelete = ForeignKey.CASCADE)]
)
data class CardProgress(
    @PrimaryKey @ColumnInfo(name = "card_id") val cardId: Long,
    @ColumnInfo(name = "total_reps") val totalReps: Int = 0,
    val mastered: Boolean = false,
    @ColumnInfo(name = "review_step") val reviewStep: Int = 0,          // 복습 단계 (1일→3일→7일→30일)
    @ColumnInfo(name = "last_practiced_at") val lastPracticedAt: Long? = null,
    @ColumnInfo(name = "next_review_at") val nextReviewAt: Long? = null
)

/** 한 번의 반복 연습 기록 */
@Entity(
    tableName = "practice_sessions",
    foreignKeys = [ForeignKey(entity = Card::class, parentColumns = ["id"], childColumns = ["card_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("card_id"), Index("started_at")]
)
data class PracticeSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "card_id") val cardId: Long,
    val translation: String,                            // "KRV" / "NIV"
    val mode: String,                                   // "LISTEN" / "READ" / "HIDE" / "SPEAK"
    @ColumnInfo(name = "target_count") val targetCount: Int,
    @ColumnInfo(name = "completed_count") val completedCount: Int = 0,
    @ColumnInfo(name = "started_at") val startedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null
)

data class CardWithProgress(
    @Embedded val card: Card,
    @Relation(parentColumn = "id", entityColumn = "card_id") val progress: CardProgress?
)

data class DeckSummary(
    @Embedded val deck: Deck,
    @ColumnInfo(name = "card_count") val cardCount: Int,
    @ColumnInfo(name = "mastered_count") val masteredCount: Int
)

@Dao
interface MemoryDao {
    // ---- 카드 세트 ----
    @Query("""
        SELECT d.*, COUNT(c.id) AS card_count, COALESCE(SUM(p.mastered), 0) AS mastered_count
        FROM decks d LEFT JOIN cards c ON c.deck_id = d.id LEFT JOIN card_progress p ON p.card_id = c.id
        GROUP BY d.id ORDER BY d.sort_order, d.name
    """)
    fun observeDecks(): Flow<List<DeckSummary>>

    @Query("SELECT * FROM decks ORDER BY sort_order, name") suspend fun getDecks(): List<Deck>
    @Query("SELECT * FROM decks WHERE id = :deckId") fun observeDeck(deckId: String): Flow<Deck?>

    @Query("SELECT COUNT(*) FROM card_progress WHERE next_review_at IS NOT NULL AND next_review_at <= :now")
    fun observeDueCount(now: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertDeck(deck: Deck)
    @Update suspend fun updateDeck(deck: Deck)
    @Query("DELETE FROM decks WHERE id = :deckId AND is_builtin = 0") suspend fun deleteCustomDeck(deckId: String)

    // ---- 카드 ----
    @Transaction
    @Query("SELECT * FROM cards WHERE deck_id = :deckId ORDER BY sort_order, id")
    fun observeCards(deckId: String): Flow<List<CardWithProgress>>

    @Query("SELECT * FROM cards WHERE id = :cardId") suspend fun getCard(cardId: Long): Card?
    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM cards WHERE deck_id = :deckId") suspend fun nextSortOrder(deckId: String): Int
    @Insert suspend fun insertCard(card: Card): Long
    @Update suspend fun updateCard(card: Card)
    @Delete suspend fun deleteCard(card: Card)

    @Query("SELECT COUNT(*) FROM cards WHERE deck_id = :deckId AND book_id = :bookId AND chapter = :chapter AND verse_spec = :verseSpec")
    suspend fun countSame(deckId: String, bookId: Int, chapter: Int, verseSpec: String): Int

    // ---- 복습 ----
    @Transaction
    @Query("""
        SELECT c.* FROM cards c JOIN card_progress p ON p.card_id = c.id
        WHERE p.next_review_at IS NOT NULL AND p.next_review_at <= :now
        ORDER BY p.next_review_at
    """)
    fun observeDueCards(now: Long): Flow<List<CardWithProgress>>

    // ---- 연습 기록 ----
    @Insert suspend fun insertSession(session: PracticeSession): Long
    @Update suspend fun updateSession(session: PracticeSession)
    @Query("SELECT * FROM card_progress WHERE card_id = :cardId") suspend fun getProgress(cardId: Long): CardProgress?
    @Upsert suspend fun upsertProgress(progress: CardProgress)
}

@Database(
    entities = [Deck::class, Card::class, CardProgress::class, PracticeSession::class],
    version = 1,
    exportSchema = false
)
abstract class MemoryDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao

    companion object {
        const val MY_DECK_ID = "my"
        @Volatile private var INSTANCE: MemoryDatabase? = null

        fun get(context: Context): MemoryDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, MemoryDatabase::class.java, "memory.db")
                .addCallback(SeedCallback(context.applicationContext))
                .build()
                .also { INSTANCE = it }
        }
    }

    /** 처음 설치할 때 기본 카드 세트와 빈 "내 암송" 세트를 넣습니다. */
    private class SeedCallback(private val context: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            val json = context.assets.open("builtin_decks.json").bufferedReader().use { it.readText() }
            val decks = JSONObject(json).getJSONArray("decks")
            val now = System.currentTimeMillis()
            db.beginTransaction()
            try {
                db.execSQL(
                    "INSERT INTO decks (id, name, description, is_builtin, sort_order) VALUES (?, ?, ?, 0, ?)",
                    arrayOf(MY_DECK_ID, "내 암송", "내가 직접 추가한 구절", -1)
                )
                for (i in 0 until decks.length()) {
                    val d = decks.getJSONObject(i)
                    val deckId = d.getString("id")
                    db.execSQL(
                        "INSERT INTO decks (id, name, description, is_builtin, sort_order) VALUES (?, ?, ?, 1, ?)",
                        arrayOf(deckId, d.getString("name"), d.getString("description"), d.getInt("sortOrder"))
                    )
                    val cards = d.getJSONArray("cards")
                    for (j in 0 until cards.length()) {
                        val c = cards.getJSONObject(j)
                        db.execSQL(
                            """INSERT INTO cards (deck_id, label, topic, book_id, chapter, verse_spec, part,
                               krv_text, niv_text, memo, is_builtin, sort_order, created_at)
                               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, 1, ?, ?)""",
                            arrayOf(
                                deckId, c.getString("label"), c.getString("topic"), c.getInt("bookId"),
                                c.getInt("chapter"), c.getString("verseSpec"), c.optStringOrNull("part"),
                                c.optStringOrNull("krvText"), c.optStringOrNull("nivText"), j, now
                            )
                        )
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (isNull(key)) null else getString(key)
    }
}
