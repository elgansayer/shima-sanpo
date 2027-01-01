package com.elgansayer.shimasanpo

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.core.interop.StudyReviews
import com.elgansayer.shimasanpo.core.progress.ProgressRecord
import com.elgansayer.shimasanpo.core.time.Days
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun LibrarySettings(
    learning: String, meaning: String, ui: Locale, strings: Context,
    packs: List<StudyPack>, change: (LanguageTarget) -> Unit,
) {
    val aids = remember(packs) {
        packs.asSequence().flatMap { it.islands.asSequence() }.flatMap { it.items.asSequence() }
            .flatMap { it.forms.entries.asSequence() }
            .filter { it.key != "text" && !it.key.startsWith('@') }
            .map { it.value.name }.distinct().toList()
    }
    val tracks = remember(packs, learning, meaning) {
        packs.asSequence().flatMap { it.islands.asSequence() }.flatMap { it.items.asSequence() }
            .flatMap { it.forms.values.asSequence() }.filter { form ->
                form.audio != null && (studyLanguageMatches(form.language, learning) || studyLanguageMatches(form.language, meaning))
            }.map { it.language }.toSet()
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        RiCard {
            LanguagePair(learning, meaning, ui, change)
            HorizontalDivider(color = Ri.c.borderSubtle)
            InterfaceLanguage(ui) { change(LanguageTarget.Interface) }
        }
        RiCard {
            Heading(stringResource(R.string.lib_offline_voices))
            StudyVoices(strings, setOf(learning, meaning).filter(String::isNotBlank).toSet(), tracks)
        }
        if (aids.isNotEmpty()) RiCard {
            Heading(stringResource(R.string.lib_reading))
            Text(aids.joinToString(" · "), color = Ri.c.textSecondary)
            Text(stringResource(R.string.lib_reading_island), color = Ri.c.textSecondary)
        }
    }
}

internal data class LibraryProgressTotals(val reviewed: Int, val due: Int)

internal fun libraryProgressTotals(
    packs: List<StudyPack>, learning: String, meaning: String,
    records: Map<String, ProgressRecord>, today: String,
): LibraryProgressTotals {
    val reviews = packs.asSequence().filter { studyLanguageMatches(learning, it.language) }
        .flatMap { it.islands.asSequence() }
        .flatMap { island ->
            val schedule = StudyReviews(island, meaning)
            island.items.indices.asSequence().map(schedule::key)
        }.distinct().mapNotNull(records::get)
    var reviewed = 0
    var due = 0
    for (record in reviews) {
        if (record.attempts > 0) reviewed++
        if (!record.parked && record.nextReview?.let { it <= today } == true) due++
    }
    return LibraryProgressTotals(reviewed, due)
}

@Composable
internal fun LibraryProgress(learning: String, meaning: String, ui: Locale, store: Library, packs: List<StudyPack>) {
    val totals by produceState<Result<LibraryProgressTotals>?>(null, packs, learning, meaning) {
        value = try {
            Result.success(withContext(Dispatchers.IO) {
                libraryProgressTotals(packs, learning, meaning, store.reviews(), Days.of(System.currentTimeMillis()))
            })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        RiCard {
            Heading(languageName(learning, ui))
            Text(stringResource(R.string.lib_mean) + " · " + languageName(meaning, ui), color = Ri.c.textSecondary)
            val summary = totals
            when {
                summary == null -> Text(stringResource(R.string.lib_progress_loading))
                summary.isFailure -> Text(stringResource(R.string.lib_error), color = Ri.c.danger)
                else -> {
                    val counts = summary.getOrThrow()
                    Text(stringResource(R.string.lib_progress_reviewed, counts.reviewed))
                    Text(stringResource(R.string.lib_progress_due, counts.due))
                }
            }
        }
    }
}
