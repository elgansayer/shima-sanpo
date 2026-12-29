package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.Page
import com.elgansayer.shimasanpo.ui.ReadingOtter
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.course.CourseData
import com.elgansayer.shimasanpo.ui.course.savedView
import com.elgansayer.shimasanpo.ui.course.sectionLabel
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space

/** The Study tab: every study tool beyond the islands, grouped by what it trains. */
@Composable
fun StudyScreen(model: AppModel, open: (String) -> Unit) {
    val t = Ri.c
    val ready by model.ready.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val s by model.learner.collectAsStateWithLifecycle()
    val journey = remember(content) { CourseData.journey(content) }
    val course = remember(journey, s.course) { journey.course(s) }
    val (caption, title) = remember(journey, course) {
        when (journey.savedView(course)) {
            "lesson" -> {
                // savedView only returns a lesson for a unit in this course.
                val unit = requireNotNull(journey.book.unit(course.unit))
                val section = sectionLabel(journey.book.stops(unit), course.part)
                "${course.level} · $section" to unit.name
            }
            "quiz" -> "Open your course check" to null
            "kana" -> "Kana guide" to null
            "grammar" -> "Grammar guide" to null
            "words" -> "Sentence search" to null
            else -> journey.next(course)?.let { "Up next in ${course.level}" to it.name }
                ?: ("${course.level} islands covered" to null)
        }
    }
    Page("Study") {
        RiCard(onClick = { open("course") }, padding = 0.dp) {
            Row(
                Modifier.fillMaxWidth().background(t.blue.container).padding(Space.card),
                horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Heading("Course journey", style = MaterialTheme.typography.headlineSmall)
                    Text(caption, style = MaterialTheme.typography.labelLarge, color = t.blue.fg)
                    if (title != null) Text(title, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                }
                ReadingOtter(Modifier.size(if (Ri.fontScale > 1.3f) 64.dp else 100.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.blue.fg)
            }
        }
        Section("Words and exams") {
            LinkCard {
                LinkRow("Vocabulary", "Search and practise words", Icons.AutoMirrored.Filled.LibraryBooks, t.blue) { open("dictionary") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Kanji journey", "Read and review characters", Icons.Filled.Translate, t.violet) { open("kanji") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Exam centre", "Timed practice papers", Icons.Filled.School, t.amber) { open("exams") }
            }
        }
        Section("Listen and speak") {
            LinkCard {
                LinkRow("Translate and talk", "English ↔ Japanese", Icons.Filled.RecordVoiceOver, t.green) { open("talk") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Native listening", "Time a video or podcast", Icons.Filled.Headphones, t.blue) { open("listening") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Coach (optional AI)", "Practise a conversation", Icons.Filled.Forum, t.pink) { open("coach") }
            }
        }
        Section("Make your own") {
            LinkCard {
                LinkRow("New personal island", "Use your own phrases", Icons.Filled.AddCircleOutline, t.green) { open("builder") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Lab (optional AI)", "Build from a transcript or topic", Icons.Filled.Science, t.violet) { open("lab") }
            }
        }
    }
}
