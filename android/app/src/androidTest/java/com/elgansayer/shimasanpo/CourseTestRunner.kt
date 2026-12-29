package com.elgansayer.shimasanpo

import android.app.Application
import androidx.test.runner.AndroidJUnitRunner
import java.io.File

/** Japanese journey tests run against a pre-existing course, packaged only with instrumentation. */
class CourseTestRunner : AndroidJUnitRunner() {
    override fun callApplicationOnCreate(app: Application) {
        val target = File(app.noBackupFilesDir, "content/content.db")
        target.parentFile!!.mkdirs()
        if (!target.exists()) context.assets.open("content/content.db").use { input ->
            target.outputStream().use { input.copyTo(it) }
        }
        File(target.parentFile, "content.sha256").writeText(context.assets.open("content/content.sha256").bufferedReader().use { it.readText() })
        super.callApplicationOnCreate(app)
    }
}
