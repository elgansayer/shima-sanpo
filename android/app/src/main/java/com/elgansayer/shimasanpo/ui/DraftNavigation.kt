package com.elgansayer.shimasanpo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/** Navigation transitions can compose two screens together. Only the active screen can ask. */
internal class DraftNavigation {
    private val requests = mutableMapOf<LifecycleOwner, (() -> Unit) -> Unit>()

    fun register(owner: LifecycleOwner, request: (() -> Unit) -> Unit) {
        requests[owner] = request
    }

    fun unregister(owner: LifecycleOwner, request: (() -> Unit) -> Unit) {
        if (requests[owner] === request) requests.remove(owner)
    }

    fun leave(owner: LifecycleOwner?, navigate: () -> Unit) {
        val request = owner?.let(requests::get)
        if (request == null) navigate() else request(navigate)
    }
}

internal val LocalDraftNavigation = staticCompositionLocalOf<DraftNavigation?> { null }

/** Guards a screen whose inputs are held in memory. Saved drafts can leave without a prompt. */
@Composable
internal fun confirmDraftNavigation(dirty: Boolean, onDiscard: () -> Unit, onBack: () -> Unit): () -> Unit {
    val owner = LocalLifecycleOwner.current
    val lifecycle by owner.lifecycle.currentStateAsState()
    val navigation = LocalDraftNavigation.current
    val currentDirty by rememberUpdatedState(dirty)
    val discard by rememberUpdatedState(onDiscard)
    val keyboard = LocalSoftwareKeyboardController.current
    var pending by remember(owner) { mutableStateOf<(() -> Unit)?>(null) }
    val leave: (() -> Unit) -> Unit = { go ->
        if (currentDirty) {
            if (pending == null) {
                keyboard?.hide()
                pending = go
            }
        } else go()
    }
    DisposableEffect(owner, navigation, keyboard) {
        navigation?.register(owner, leave)
        onDispose { navigation?.unregister(owner, leave) }
    }
    BackHandler(enabled = dirty && lifecycle == Lifecycle.State.RESUMED) { leave(onBack) }
    pending?.let { go ->
        ConfirmDialog(
            "Leave this screen?",
            "Your unsaved text will be discarded.",
            "Discard and leave",
            onConfirm = { discard(); go() },
            onDismiss = { pending = null },
        )
    }
    return { leave(onBack) }
}
