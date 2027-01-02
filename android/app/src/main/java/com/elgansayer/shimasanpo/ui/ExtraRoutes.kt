package com.elgansayer.shimasanpo.ui

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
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

internal fun islandRoute(islandId: String, entry: String? = null): String {
    val query = entry?.let { "?entry=" + Uri.encode(it) }.orEmpty()
    return "island/${Uri.encode(islandId)}$query"
}

/** Opening a line is a reading action. It must not seek the player or change a study round. */
internal enum class LineLink(val prefix: String, val label: String?) {
    SEARCH("line", "search result"),
    EXAMPLE("example", "example"),
    REVIEW("review", "from review"),
    PLAYER("player", null);

    fun route(islandId: String, lineId: String?) = islandRoute(islandId, lineId?.let { "$prefix:$it" })
}

/** Feature screens reached from the main tabs and from links between screens. */
fun NavGraphBuilder.extraRoutes(model: AppModel, nav: NavHostController, onExamFocusChange: (Boolean) -> Unit) {
    val back: () -> Unit = { nav.popBackStack() }
    walkPage("exams") {
        ExamsScreen(
            model, onBack = back, onFocusChange = onExamFocusChange,
            onStudyKanji = { chars, title, missed -> nav.navigate(kanjiRoute(chars, title, missed)) },
            // exam.js `course-open`: the suggested unit opens as the course lesson.
            onOpenIsland = { id -> if (openCourseUnit(model, id)) nav.navigate("course") else nav.navigate("island/$id") },
        )
    }
    walkPage("course") {
        CourseScreen(
            model, onBack = back,
            onOpenIsland = { id, entry -> nav.navigate(islandRoute(id, entry)) },
            onOpenKanji = { chars, title -> nav.navigate(kanjiRoute(chars, title)) },
            onOpenDictionary = { nav.navigate("dictionary") },
            onOpenExams = { nav.navigate("exams") },
            onPlayFrom = { id -> model.playFrom(id); nav.navigate("player") { launchSingleTop = true } },
        )
    }
    walkPage("talk") { TalkScreen(model, onBack = back, open = { nav.navigate(it) }) }
    walkPage("ai") { AiSettingsScreen(model, onBack = back, open = { nav.navigate(it) }) }
    walkPage("coach") { CoachScreen(model, onBack = back) }
    walkPage("lab") { LabScreen(model, onBack = back) }
    val example: (String, String?) -> Unit = { islandId, lineId -> nav.navigate(LineLink.EXAMPLE.route(islandId, lineId)) }
    walkPage("dictionary") {
        DictionaryScreen(
            model, onBack = back, onOpenIsland = example,
            onOpenCourse = { view -> com.elgansayer.shimasanpo.ui.course.openCourseView(model, view); nav.navigate("course") },
        )
    }
    walkPage(
        "kanji?chars={chars}&title={title}&missed={missed}",
        arguments = listOf("chars", "title", "missed").map { n -> navArgument(n) { type = NavType.StringType; defaultValue = "" } },
    ) { entry ->
        val a = entry.arguments
        val chars = a?.getString("chars").orEmpty().codePoints().toArray().map { String(Character.toChars(it)) }
        KanjiScreen(
            model, onBack = back, onOpenIsland = example, chars = chars, title = a?.getString("title").orEmpty(),
            missedLevel = a?.getString("missed")?.takeIf { it.isNotEmpty() },
        )
    }
    walkPage("providers") { ProvidersScreen(model, onBack = back) }
    walkPage("listening") { com.elgansayer.shimasanpo.ui.screens.ListeningScreen(model, onBack = back, openLab = { nav.navigate("lab") }) }
}
