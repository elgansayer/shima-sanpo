package com.elgansayer.shimasanpo

import android.content.Context
import com.elgansayer.shimasanpo.core.study.SharedStudy
import com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun analyzeSharedStudy(context: Context, source: String): SharedStudy.Draft =
    withContext(Dispatchers.Default) {
        SharedStudy.draft(source, JapaneseAnalysisRuntime.analyzeUncached(context, source))
    }

internal suspend fun saveSharedStudy(
    context: Context,
    draft: SharedStudy.Draft,
    sentenceStarts: Set<Int>,
    wordStarts: Set<Int>,
): SharedStudy.SaveResult = withContext(Dispatchers.IO) {
    val repo = context.graph.ready.await().repo
    val idSeed = UUID.randomUUID().toString()
    var result = SharedStudy.SaveResult(0, 0)
    repo.updateStored { state ->
        val saved = SharedStudy.save(state, draft, sentenceStarts, wordStarts, idSeed)
        result = saved.result
        saved.state
    }
    result
}
