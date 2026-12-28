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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.AppRoot
import com.elgansayer.shimasanpo.ui.TABS

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()
    private var openPlayer by mutableIntStateOf(0)
    /** A screen to open from a reminder notification, with a counter so repeats still navigate. */
    private var openRoute by mutableStateOf<Pair<String, Int>?>(null)

    /**
     * Opens the screen a notification asked for, once: the extras are removed after use, and a
     * relaunch from Recents or a recreation (rotation, restored process) does not open it again.
     */
    private fun handle(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false)) openPlayer++
        intent.getStringExtra(EXTRA_OPEN_ROUTE)?.takeIf { it in OPENABLE }?.let { openRoute = it to ((openRoute?.second ?: 0) + 1) }
        packIn(intent)?.let { model.incomingPack.value = it }
        intent.removeExtra(EXTRA_OPEN_PLAYER)
        intent.removeExtra(EXTRA_OPEN_ROUTE)
    }

    /** The island pack another app opened or shared with this one. Only content links are read, never file paths. */
    private fun packIn(intent: Intent): Uri? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
    }?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent { AppRoot(model, openPlayer, openRoute) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        model.player.connect()
        model.graph.checkPlus()
    }

    override fun onStop() {
        // Release the controller so the service can stop when nothing plays (Media3 guidance).
        model.player.release()
        model.preview.stop()
        super.onStop()
    }

    /** Ctrl and 1 to 5 open the tabs, which Tab alone reaches only after everything on the screen. */
    override fun dispatchKeyShortcutEvent(event: KeyEvent): Boolean {
        val tab = event.keyCode - KeyEvent.KEYCODE_1
        if (tab !in TABS.indices || !event.isCtrlPressed || model.ready.value == null) return super.dispatchKeyShortcutEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) model.tabKey.tryEmit(tab)
        return true
    }

    /** What Android lists when the learner asks for the keyboard shortcuts (the search key and /). */
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data += KeyboardShortcutGroup(getString(R.string.app_name), TABS.mapIndexed { i, t -> KeyboardShortcutInfo(t.label, KeyEvent.KEYCODE_1 + i, KeyEvent.META_CTRL_ON) })
    }

    companion object {
        const val EXTRA_OPEN_PLAYER = "open_player"
        const val EXTRA_OPEN_ROUTE = "open_route"
        /** Screens a notification may open. */
        private val OPENABLE = setOf("listening", "offline")
    }
}
