package com.curlyahn.dotverse.data.bible

import android.content.Context
import androidx.room.*

/*
 * 성경 본문 DB (읽기 전용, assets/database/bible.db 에서 복사)
 * - 사용자 기록(암송 기록, 반복 횟수 등)은 이 DB에 넣지 말고 별도 DB로 분리하세요.
 *   그래야 나중에 bible.db를 교체해도 사용자 기록이 지워지지 않습니다.
 */

@Entity(tableName = "translations")
data class Translation(
    @PrimaryKey val id: String,            // "KRV", "NIV"
    val name: String,                      // "개역개정"
    val language: String                   // "ko", "en"
)

@Entity(tableName = "books")
data class Book(
    @PrimaryKey val id: Int,               // 1(창세기) ~ 66(요한계시록)
    @ColumnInfo(name = "name_ko") val nameKo: String,
    @ColumnInfo(name = "abbr_ko") val abbrKo: String,
    @ColumnInfo(name = "name_en") val nameEn: String,
    @ColumnInfo(name = "abbr_en") val abbrEn: String,
    val testament: String,                 // "OT" / "NT"
    @ColumnInfo(name = "chapter_count") val chapterCount: Int
)

@Entity(tableName = "book_aliases")
data class BookAlias(
    @PrimaryKey val alias: String,         // 소문자, 공백·점 제거 ("요", "요한복음", "john", "1jn")
    @ColumnInfo(name = "book_id") val bookId: Int
)

@Entity(
    tableName = "verses",
    primaryKeys = ["translation_id", "book_id", "chapter", "verse"]
)
data class Verse(
    @ColumnInfo(name = "translation_id") val translationId: String,
    @ColumnInfo(name = "book_id") val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val text: String
)

@Dao
interface BibleDao {
    @Query("SELECT book_id FROM book_aliases WHERE alias = :alias")
    suspend fun findBookId(alias: String): Int?

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getBook(bookId: Int): Book?

    @Query("SELECT * FROM books ORDER BY id")
    suspend fun getBooks(): List<Book>

    @Query("""
        SELECT * FROM verses
        WHERE translation_id = :translation AND book_id = :bookId AND chapter = :chapter
          AND verse BETWEEN :from AND :to
        ORDER BY verse
    """)
    suspend fun getVerses(translation: String, bookId: Int, chapter: Int, from: Int, to: Int): List<Verse>

    @Query("""
        SELECT * FROM verses
        WHERE translation_id = :translation AND book_id = :bookId AND chapter = :chapter AND verse IN (:verses)
        ORDER BY verse
    """)
    suspend fun getVersesIn(translation: String, bookId: Int, chapter: Int, verses: List<Int>): List<Verse>

    @Query("SELECT MAX(verse) FROM verses WHERE translation_id = :translation AND book_id = :bookId AND chapter = :chapter")
    suspend fun lastVerse(translation: String, bookId: Int, chapter: Int): Int?
}

@Database(
    entities = [Translation::class, Book::class, BookAlias::class, Verse::class],
    version = 1,
    exportSchema = false
)
abstract class BibleDatabase : RoomDatabase() {
    abstract fun bibleDao(): BibleDao

    companion object {
        @Volatile private var INSTANCE: BibleDatabase? = null

        fun get(context: Context): BibleDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, BibleDatabase::class.java, "bible.db")
                .createFromAsset("database/bible.db")
                .fallbackToDestructiveMigration() // 본문 DB 버전 올리면 새 asset으로 교체
                .build()
                .also { INSTANCE = it }
        }
    }
}
