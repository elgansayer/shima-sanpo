package com.elgansayer.shimasanpo

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import java.text.NumberFormat
import java.util.Locale

internal class LibraryEntry(
    val key: String, val name: String, val language: String,
    val open: () -> Unit, val remove: (() -> Unit)?, val lineCount: Int = 0,
)

@Composable
internal fun LanguagePair(
    learn: String, meaning: String, ui: Locale, change: (LanguageTarget) -> Unit,
) {
    val study = if (learn.isBlank()) stringResource(R.string.lib_choose) else languageName(learn, ui)
    LinkRow(study, stringResource(R.string.lib_learn).takeIf { learn.isNotBlank() }, Icons.AutoMirrored.Filled.MenuBook, Ri.c.blue) {
        change(LanguageTarget.Learning)
    }
    HorizontalDivider(Modifier.padding(start = 76.dp), color = Ri.c.borderSubtle)
    LinkRow(languageName(meaning, ui), stringResource(R.string.lib_mean), Icons.Filled.Translate, Ri.c.violet) {
        change(LanguageTarget.Meanings)
    }
}

@Composable
private fun RemoveCourse(item: LibraryEntry) {
    val remove = item.remove ?: return
    val title = stringResource(R.string.lib_delete)
    OverflowMenu(listOf(MenuItem(title, destructive = true, onClick = remove)), "$title · ${item.name}")
}

/** The first action opens a real island when available. Browsing and editing stay separate. */
@Composable
internal fun LibraryLanding(
    ui: Locale, entries: List<LibraryEntry>, busy: Boolean, languagePair: @Composable () -> Unit,
    find: () -> Unit, create: () -> Unit, load: () -> Unit, backup: () -> Unit,
    hasCourses: Boolean = true, progress: (() -> Unit)? = null,
) {
    val first = entries.firstOrNull()
    val context = LocalContext.current
    // The same bookmark that Reader restores determines where the boat rests on return.
    val bookmarkProgress = remember(first) {
        if (first == null || first.lineCount <= 1) 0f
        else context.getSharedPreferences("study", Context.MODE_PRIVATE).getInt(first.key, 0).toFloat() / (first.lineCount - 1)
    }
    LazyColumn(
        Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md),
        contentPadding = PaddingValues(bottom = Space.xl),
    ) {
        item("start") {
            IslandPostcard(bookmarkProgress) {
                languagePair()
                Row(
                    Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.gutter, bottom = Space.gutter, top = Space.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (first == null && !hasCourses) {
                        PrimaryButton(stringResource(R.string.lib_create), create, Modifier.fillMaxWidth(), Icons.Filled.Add, enabled = !busy)
                    } else if (first == null) {
                        PrimaryButton(stringResource(R.string.lib_courses), find, Modifier.fillMaxWidth(), Icons.Filled.Search, enabled = !busy)
                    } else {
                        PrimaryButton(first.name, first.open, Modifier.weight(1f), Icons.Filled.Landscape)
                        RemoveCourse(first)
                    }
                }
            }
        }
        items(entries.drop(1)) { item ->
            RiCard(padding = 0.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        LinkRow(item.name, languageName(item.language, ui), Icons.Filled.Landscape, onClick = item.open)
                    }
                    RemoveCourse(item)
                }
            }
        }
        if (first != null && hasCourses) item("discover") {
            TonalButton(stringResource(R.string.lib_courses), find, Modifier.fillMaxWidth(), Icons.Filled.Search, enabled = !busy)
        }
        if (!hasCourses && first == null) item("no-courses") {
            Text(stringResource(R.string.lib_empty), color = Ri.c.textSecondary)
        }
        if (progress != null) item("progress") {
            TonalButton(stringResource(R.string.lib_progress), progress, Modifier.fillMaxWidth())
        }
        item("personal") {
            BoxWithConstraints {
                val stack = maxWidth < 310.dp || Ri.fontScale > 1.3f
                FlowRow(
                    Modifier.fillMaxWidth(), maxItemsInEachRow = if (stack) 1 else 2,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    if (first != null || hasCourses) {
                        SecondaryButton(stringResource(R.string.lib_create), create, Modifier.weight(1f).testTag("library-create"), Icons.Filled.Add, enabled = !busy)
                    }
                    SecondaryButton(stringResource(R.string.lib_load), load, Modifier.weight(1f), Icons.Filled.FolderOpen, enabled = !busy)
                }
            }
            QuietButton(stringResource(R.string.lib_backup), backup, Modifier.fillMaxWidth(), Icons.Filled.SaveAlt)
        }
    }
}

/** Keep authored titles intact, apart from the redundant language codes in old catalogue titles. */
private fun Course.displayTitle() = title.removeSuffix(" · $language → ${meanings.singleOrNull()}").ifBlank { title }

private fun Course.meaningsFor(preferred: String) = meanings.sortedByDescending { it.equals(preferred, true) }

private fun List<String>.summary(ui: Locale): String {
    if (isEmpty()) return ""
    val first = languageName(first(), ui)
    return if (size == 1) first else "$first +${NumberFormat.getIntegerInstance(ui).format(size - 1)}"
}

@Composable
internal fun CourseList(
    ui: Locale, meaning: String, courses: List<Course>, busy: Boolean, failed: Boolean,
    retry: () -> Unit, create: () -> Unit, open: (Course) -> Unit,
) {
    val context = LocalContext.current
    val sorted = remember(courses, meaning) {
        courses.sortedByDescending { course -> course.meanings.any { it.equals(meaning, true) } }
    }
    LazyColumn(
        Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.sm),
        contentPadding = PaddingValues(bottom = Space.xl),
    ) {
        if (!busy && (courses.isEmpty() || failed)) item("help") {
            RiCard {
                Column(
                    Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    if (courses.isEmpty()) ReadingOtter(Modifier.size(84.dp))
                    Text(stringResource(if (failed) R.string.lib_catalog_error else R.string.lib_empty))
                    if (failed) {
                        PrimaryButton(stringResource(R.string.lib_retry), retry, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
                        if (courses.isEmpty()) QuietButton(stringResource(R.string.lib_create), create, icon = Icons.Filled.Add)
                    } else {
                        PrimaryButton(stringResource(R.string.lib_create), create, Modifier.fillMaxWidth(), Icons.Filled.Add)
                    }
                }
            }
        }
        items(sorted) { course ->
            val languages = course.meaningsFor(meaning).summary(ui)
            val size = Formatter.formatShortFileSize(context, course.size)
            RiCard(padding = 0.dp) {
                LinkRow(
                    course.displayTitle(), listOf(languages, size).filter { it.isNotBlank() }.joinToString(" · "),
                    Icons.Filled.Download, Ri.c.blue,
                ) { if (!busy) open(course) }
            }
        }
    }
}

@Composable
internal fun DownloadDialog(
    course: Course, ui: Locale, meaning: String, dismiss: () -> Unit, download: () -> Unit,
) {
    val languages = remember(course, meaning) { course.meaningsFor(meaning) }
    var expanded by remember(course) { mutableStateOf(false) }
    RiDialog(dismiss, course.displayTitle(), text = {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Text(Formatter.formatShortFileSize(LocalContext.current, course.size))
            if (languages.none { it.equals(meaning, true) }) {
                Text(stringResource(R.string.lib_missing) + " · " + languageName(meaning, ui))
            }
            if (languages.isNotEmpty()) {
                val label = stringResource(R.string.lib_mean) + " · " + languages.summary(ui)
                if (languages.size == 1) Text(label)
                else QuietButton(
                    label, { expanded = !expanded },
                    icon = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                )
            }
            if (expanded) Text(languages.joinToString(" · ") { languageName(it, ui) })
        }
    }, confirmButton = { PrimaryButton(stringResource(R.string.lib_download), download) },
        dismissButton = { QuietButton(stringResource(R.string.lib_cancel), dismiss) })
}
