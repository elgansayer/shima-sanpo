package com.elgansayer.shimasanpo.ui

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.elgansayer.shimasanpo.tts.providers.ProvidersScreen
import com.elgansayer.shimasanpo.ui.ai.AiSettingsScreen
import com.elgansayer.shimasanpo.ui.ai.CoachScreen
import com.elgansayer.shimasanpo.ui.ai.LabScreen
import com.elgansayer.shimasanpo.ui.ai.TalkScreen
import com.elgansayer.shimasanpo.ui.course.CourseScreen
import com.elgansayer.shimasanpo.ui.course.openCourseUnit
import com.elgansayer.shimasanpo.ui.exams.ExamsScreen
import com.elgansayer.shimasanpo.ui.words.DictionaryScreen
import com.elgansayer.shimasanpo.ui.words.KanjiScreen

/** Route to the kanji journey on a selection of characters, or on one level's exam mistakes. */
fun kanjiRoute(chars: List<String> = emptyList(), title: String = "", missedLevel: String? = null): String =
    "kanji?chars=${Uri.encode(chars.joinToString(""))}&title=${Uri.encode(title)}&missed=${Uri.encode(missedLevel ?: "")}"

/** Feature screens reached from More and from links between screens. */
fun NavGraphBuilder.extraRoutes(model: AppModel, nav: NavHostController, onFocusChange: (Boolean) -> Unit) {
    val back: () -> Unit = { nav.popBackStack() }
    composable("exams") {
        ExamsScreen(
            model, onBack = back, onFocusChange = onFocusChange,
            onStudyKanji = { chars, title, missed -> nav.navigate(kanjiRoute(chars, title, missed)) },
            // exam.js `course-open`: the suggested unit opens as the course lesson.
            onOpenIsland = { id -> if (openCourseUnit(model, id)) nav.navigate("course") else nav.navigate("island/$id") },
        )
    }
    composable("course") {
        CourseScreen(
            model, onBack = back,
            onOpenIsland = { id, entry -> nav.navigate("island/$id" + entry?.let { "?entry=${Uri.encode(it)}" }.orEmpty()) },
            onOpenKanji = { chars, title -> nav.navigate(kanjiRoute(chars, title)) },
            onOpenDictionary = { nav.navigate("dictionary") },
            onOpenExams = { nav.navigate("exams") },
            onPlayFrom = { id -> model.playFrom(id); nav.navigate("player") { launchSingleTop = true } },
        )
    }
    composable("talk") { TalkScreen(model, onBack = back, open = { nav.navigate(it) }) }
    composable("ai") { AiSettingsScreen(model, onBack = back, open = { nav.navigate(it) }) }
    composable("coach") { CoachScreen(model, onBack = back) }
    composable("lab") { LabScreen(model, onBack = back) }
    composable("dictionary") {
        DictionaryScreen(
            model, onBack = back, onOpenIsland = { id -> nav.navigate("island/$id") },
            onOpenCourse = { view -> com.elgansayer.shimasanpo.ui.course.openCourseView(model, view); nav.navigate("course") },
        )
    }
    composable(
        "kanji?chars={chars}&title={title}&missed={missed}",
        arguments = listOf("chars", "title", "missed").map { n -> navArgument(n) { type = NavType.StringType; defaultValue = "" } },
    ) { entry ->
        val a = entry.arguments
        val chars = a?.getString("chars").orEmpty().codePoints().toArray().map { String(Character.toChars(it)) }
        KanjiScreen(model, onBack = back, chars = chars, title = a?.getString("title").orEmpty(), missedLevel = a?.getString("missed")?.takeIf { it.isNotEmpty() })
    }
    composable("providers") { ProvidersScreen(model, onBack = back) }
    composable("listening") { com.elgansayer.shimasanpo.ui.screens.ListeningScreen(model, onBack = back, openLab = { nav.navigate("lab") }) }
}
