package com.elgansayer.shimasanpo.data

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.room.Room
import com.elgansayer.shimasanpo.core.backup.ContentIds
import com.elgansayer.shimasanpo.core.playback.Clock
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.core.words.WordToSave
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SharedStudyStoreTest {
    @Test fun failedSaveRollsBackAndConcurrentRetriesStoreOneLine() = runBlocking {
        Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), UserDatabase::class.java)
            .allowMainThreadQueries().build().use { db ->
                val ids = ContentIds(emptySet(), emptyMap(), emptySet(), emptySet(), emptyMap(), emptySet(), emptySet(), emptyMap())
                val repo = StateRepository(db, { ids }, Clock { 0L })
                val before = repo.load()
                val storedBefore = db.dao().sections().associate { it.name to it.json }
                val word = WordToSave("猫", "ねこ", "cat")
                val sqlite = db.openHelper.writableDatabase
                sqlite.execSQL("""
                    CREATE TRIGGER fail_study_import BEFORE INSERT ON sections
                    WHEN NEW.name = 'customSentences'
                    BEGIN SELECT RAISE(ABORT, 'test write failure'); END
                """.trimIndent())

                val failure = runCatching { repo.updateStored { WordIslands.save(it, word, "failed").state } }.exceptionOrNull()
                check(failure is SQLiteException) { "Expected the injected SQLite failure, got $failure" }
                assertSame(before, repo.state.value)
                assertEquals(storedBefore, db.dao().sections().associate { it.name to it.json })

                sqlite.execSQL("DROP TRIGGER fail_study_import")
                listOf("one", "two").map { seed ->
                    async { repo.updateStored { WordIslands.save(it, word, seed).state } }
                }.awaitAll()
                assertEquals(1, repo.state.value.customSentences.size)
                val reloaded = StateRepository(db, { ids }, Clock { 0L }).load()
                assertEquals(repo.state.value.customSentences, reloaded.customSentences)
            }
    }
}
