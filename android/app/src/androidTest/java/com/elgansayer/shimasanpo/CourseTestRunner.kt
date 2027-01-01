package com.elgansayer.shimasanpo

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.test.runner.AndroidJUnitRunner
import com.elgansayer.shimasanpo.core.content.ContentSchema
import java.io.File

/** Japanese journey tests run against a pre-existing course, packaged only with instrumentation. */
class CourseTestRunner : AndroidJUnitRunner() {
    override fun callApplicationOnCreate(app: Application) {
        val target = File(app.noBackupFilesDir, "content/content.db")
        target.parentFile!!.mkdirs()
        val expectedSha = context.assets.open("content/content.sha256").bufferedReader().use { it.readText().trim() }
        val compatible = runCatching {
            val db = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
            try {
                fun meta(key: String) = db.rawQuery("SELECT value FROM meta WHERE key=?", arrayOf(key)).use { c -> if (c.moveToFirst()) c.getString(0) else null }
                meta("schema") == ContentSchema.VERSION.toString() && meta("sha256") == expectedSha
            } finally { db.close() }
        }.getOrDefault(false)
        if (!compatible) {
            // An absent or stale test database is replaced with the generated current-course fixture.
            context.assets.open("content/content.db").use { input ->
                target.outputStream().use { input.copyTo(it); it.fd.sync() }
            }
            target.parentFile.resolve("content.sha256").writeText(expectedSha)
        }
        val library = app.getSharedPreferences("library", android.content.Context.MODE_PRIVATE)
        if (!library.contains("learn")) library.edit().putString("learn", "ja").commit()
        super.callApplicationOnCreate(app)
    }
}
