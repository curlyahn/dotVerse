package com.curlyahn.dotverse

import android.app.Application
import com.curlyahn.dotverse.data.CardRepository
import com.curlyahn.dotverse.data.bible.BibleDatabase
import com.curlyahn.dotverse.data.memory.MemoryDatabase

class DotVerseApp : Application() {
    val bibleDb by lazy { BibleDatabase.get(this) }
    val memoryDb by lazy { MemoryDatabase.get(this) }
    val repository by lazy { CardRepository(bibleDb.bibleDao(), memoryDb.memoryDao()) }
}
