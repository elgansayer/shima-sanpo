package com.elgansayer.shimasanpo

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.content.edit
import java.util.Locale

internal fun TextToSpeech.localVoices(language: String): List<Voice> {
    val locale = Locale.forLanguageTag(language)
    return voices.orEmpty().filter {
        !it.isNetworkConnectionRequired && it.locale.language == locale.language &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
    }.sortedByDescending { it.locale == locale }
}

@Composable
internal fun StudyVoices(strings: Context, languages: Set<String>, tracks: Set<String>) {
    val prefs = strings.getSharedPreferences("study", Context.MODE_PRIVATE)
    var catalog by remember { mutableStateOf<Map<String,List<Voice>>?>(null) }
    DisposableEffect(languages) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(strings.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) catalog = languages.associateWith { tts?.localVoices(it).orEmpty() }
            else catalog = emptyMap()
        }
        onDispose { tts?.shutdown(); tts = null }
    }
    val voices = catalog ?: return
    for (language in languages) {
        val key = "voice/$language"
        val options = voices[language].orEmpty()
        val names = (if (language in tracks) listOf("") else emptyList()) + options.map { it.name }
        val label = languageName(language, strings.resources.configuration.locales[0])
        if (options.isEmpty() && language !in tracks) Text(strings.getString(R.string.lib_voice) + " · " + label)
        if (names.isNotEmpty()) {
            var selected by remember(language) { mutableStateOf(prefs.getString(key, null)) }
            val current = names.firstOrNull { it == selected } ?: names.first()
            OutlinedButton(onClick = {
                selected = names[(names.indexOf(current) + 1) % names.size]
                prefs.edit { putString(key, selected) }
            }) { Text("$label · " + current.ifBlank { strings.getString(R.string.lib_download) + " ✓" }) }
        }
    }
}
