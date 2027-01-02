package com.elgansayer.shimasanpo

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.os.BundleCompat
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.AppRoot
import com.elgansayer.shimasanpo.ui.screens.IslandExportShareHost

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()
    private var routing: Job? = null
    private var sharedPack by mutableStateOf<IslandPackRequest?>(null)
    private var course by mutableStateOf(false)
    private var chooseLanguage by mutableStateOf(false)
    private var openPlayer by mutableIntStateOf(0)
    /** A screen to open from a reminder notification, with a counter so repeats still navigate. */
    private var openRoute by mutableStateOf<Pair<String, Int>?>(null)
    private var libraryTab by mutableStateOf<Pair<String, Int>?>(null)

    private fun hasJapaneseContent(): Boolean = java.io.File(noBackupFilesDir, "content/content.db").isFile

    private fun canOpenJapaneseCourse(): Boolean {
        val selection = getSharedPreferences("library", MODE_PRIVATE).getString("learn", "").orEmpty()
        return studyLanguageMatches(selection, "ja") && hasJapaneseContent()
    }

    private fun openJapanese(settings: Boolean = false) {
        if (!canOpenJapaneseCourse()) return
        StudySpeech.current?.finish()
        course = true
        chooseLanguage = false
        libraryTab = null
        if (settings) openRoute = "settings" to ((openRoute?.second ?: 0) + 1)
        model.player.connect()
    }

    private fun openLibrary(choosingLanguage: Boolean = false, pausePlayback: Boolean = choosingLanguage) {
        openPlayer = 0
        openRoute = null
        chooseLanguage = choosingLanguage
        course = false
        if (pausePlayback) model.player.pause()
        model.player.release()
        model.preview.stop()
    }

    /**
     * Opens the screen a notification asked for, once: the extras are removed after use, and a
     * relaunch from Recents or a recreation (rotation, restored process) does not open it again.
     */
    private fun handle(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (canOpenJapaneseCourse()) {
            if (intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false)) openPlayer++
            intent.getStringExtra(EXTRA_OPEN_ROUTE)?.takeIf { it in OPENABLE }?.let {
                openRoute = it to ((openRoute?.second ?: 0) + 1)
            }
        } else {
            intent.getStringExtra(EXTRA_OPEN_ROUTE)?.takeIf { it in setOf("study", "review", "progress") }?.let {
                libraryTab = it to ((libraryTab?.second ?: 0) + 1)
            }
        }
        packIn(intent)?.let { uri ->
            routing?.cancel()
            routing = lifecycleScope.launch {
                // A learner in the Japanese course keeps its v1 preview, Anki identity
                // and import diagnostics. A clean installation needs no course to import.
                if (course && !withContext(Dispatchers.IO) { usesLibrary(uri) }) {
                    model.incomingPack.value = IslandPackRequest(uri)
                } else {
                    if (course || openPlayer > 0 || openRoute != null) openLibrary(pausePlayback = true)
                    sharedPack = IslandPackRequest(uri)
                }
            }
        }
        intent.removeExtra(EXTRA_OPEN_PLAYER)
        intent.removeExtra(EXTRA_OPEN_ROUTE)
    }

    private fun usesLibrary(uri: Uri): Boolean = runCatching {
        val input = requireNotNull(contentResolver.openInputStream(uri))
        android.util.JsonReader(input.bufferedReader()).use { reader ->
            var format = ""
            var version = 0
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "format" -> format = reader.nextString()
                    "version" -> version = reader.nextInt()
                    else -> reader.skipValue()
                }
                if (format == "island-library" || format.isNotEmpty() && version > 0) break
            }
            format == "island-library" || (format == "island-pack" && version >= 2)
        }
    }.getOrDefault(false)

    /** The island pack another app opened or shared with this one. Only content links are read, never file paths. */
    private fun packIn(intent: Intent): Uri? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
    }?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A live course can contain an editor configured for a different language.
        // Restore its navigation on recreation while the course content is still installed.
        course = savedInstanceState?.let { it.getBoolean("course") && hasJapaneseContent() }
            ?: (canOpenJapaneseCourse() && java.io.File(noBackupFilesDir, "content/content.sha256").isFile)
        chooseLanguage = savedInstanceState?.getBoolean("chooseLanguage") ?: false
        sharedPack = savedInstanceState?.let { BundleCompat.getParcelable(it, "sharedPack", Uri::class.java) }
            ?.let(::IslandPackRequest)
        if (savedInstanceState == null) handle(intent)
        setContent {
            IslandExportShareHost(model)
            androidx.activity.compose.BackHandler(course || openPlayer > 0 || openRoute != null) { openLibrary() }
            if (course || openPlayer > 0 || openRoute != null) {
                CourseMenuLocale {
                    AppRoot(model, openPlayer, openRoute, changeLanguage = { openLibrary(choosingLanguage = true) })
                }
            } else {
                val request = sharedPack
                StudyHome(
                    request, { if (sharedPack === request) sharedPack = null },
                    japanese = { openJapanese() },
                    model = model,
                    startLanguagePicker = chooseLanguage,
                    languagePickerOpened = { chooseLanguage = false },
                    openTab = libraryTab,
                    learningChanged = { tag, first ->
                        if (studyLanguageMatches(tag, "ja")) openJapanese(settings = !first)
                    },
                    japaneseSettings = { openJapanese(settings = true) },
                )
            }
        }
    }

    /** The active screen advertises only the shortcuts it can handle. The first key can arrive
     * before any Compose item has focus, so route these shortcuts at the window. */
    internal var shortcuts = emptyMap<KeyboardShortcutInfo, () -> Unit>()

    // Ctrl+Tab can be routed to focus navigation before Android calls onKeyShortcut.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        handleShortcut(event) || super.onKeyDown(keyCode, event)

    // Android 8 can use the first Tab down after a tap to move focus out of touch mode.
    // It still sends the release. Only use that release if we missed the matching press.
    private var lastTabDown: Long? = null

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        handleShortcut(event) || super.onKeyUp(keyCode, event)

    internal fun handleShortcut(event: KeyEvent): Boolean {
        val tab = event.keyCode == KeyEvent.KEYCODE_TAB
        val firstPress = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        if (tab && firstPress) lastTabDown = event.downTime
        if (!event.isCtrlPressed) return false
        val match = shortcuts.entries.firstOrNull { (key, _) ->
            key.keycode == event.keyCode && event.hasModifiers(key.modifiers)
        } ?: return false
        val missedPress = tab && event.action == KeyEvent.ACTION_UP &&
            !event.isCanceled && event.downTime != lastTabDown
        if (firstPress || missedPress) match.value()
        return true
    }

    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        if (shortcuts.isNotEmpty()) data.add(KeyboardShortcutGroup("Shima Sanpo", shortcuts.keys.toList()))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("course", course)
        outState.putBoolean("chooseLanguage", chooseLanguage)
        outState.putParcelable("sharedPack", sharedPack?.uri)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        if (!course && openPlayer == 0 && openRoute == null) return
        model.player.connect()
        model.graph.checkPlus()
    }

    override fun onStop() {
        // Release the controller so the service can stop when nothing plays (Media3 guidance).
        if (!course && openPlayer == 0 && openRoute == null) { super.onStop(); return }
        model.player.release()
        model.preview.stop()
        super.onStop()
    }

    companion object {
        const val EXTRA_OPEN_PLAYER = "open_player"
        const val EXTRA_OPEN_ROUTE = "open_route"
        /** Screens a notification may open. */
        private val OPENABLE = setOf("listening", "offline")
    }
}
