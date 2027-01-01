package com.elgansayer.shimasanpo.core.words

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** Result of local, non-scoring F0 pitch estimation for a single recorded word. */
data class PitchAnalysis(
    /** Estimated pitch in Hz per frame, or null when silent, unvoiced, or uncertain. */
    val frameHz: List<Double?>,
    /** Relative contour in 0.0..1.0 across voiced frames; unvoiced frames remain null. */
    val normalized: List<Double?>,
    /** Fraction of frames with a confident voiced pitch estimate. */
    val voicedFraction: Double,
    /** Plain-language explanation of confidence and limits. */
    val confidenceNote: String,
    /** True only when enough voiced frames exist for a meaningful visual comparison. */
    val hasUsablePitch: Boolean,
)

/**
 * Pure-Kotlin local pitch estimator (YIN difference function with cumulative mean normalization).
 * Unvoiced, quiet, or aperiodic segments stay null so diagrams never fabricate contours.
 * Strictly separate from SRS review scoring.
 */
object PitchPractice {
    const val SAMPLE_RATE_HZ: Int = 16_000
    const val MAX_RECORDING_SECONDS: Int = 4
    const val DEFAULT_FRAME_SIZE: Int = 512
    const val DEFAULT_HOP_SIZE: Int = 256
    private const val MIN_HZ: Double = 75.0
    private const val MAX_HZ: Double = 450.0
    private const val YIN_THRESHOLD: Double = 0.15
    private const val MIN_RMS: Double = 0.015
    private const val MIN_VOICED_FRAMES: Int = 4
    private const val MIN_VOICED_FRACTION: Double = 0.15

    fun hasVerifiedReference(patterns: List<PitchPattern>): Boolean = patterns.isNotEmpty()

    fun estimateFramePitchHz(
        samples: ShortArray,
        start: Int,
        frameSize: Int = DEFAULT_FRAME_SIZE,
        sampleRate: Int = SAMPLE_RATE_HZ,
        minHz: Double = MIN_HZ,
        maxHz: Double = MAX_HZ,
        threshold: Double = YIN_THRESHOLD,
        minRms: Double = MIN_RMS,
    ): Double? {
        if (frameSize < 32 || start < 0 || start + frameSize > samples.size) return null
        var sumSq = 0.0
        for (i in 0 until frameSize) {
            val v = samples[start + i] / 32768.0
            sumSq += v * v
        }
        val rms = sqrt(sumSq / frameSize)
        if (rms < minRms) return null

        val minLag = (sampleRate / maxHz).toInt().coerceAtLeast(2)
        val maxLag = (sampleRate / minHz).toInt().coerceAtMost(frameSize / 2 - 1)
        if (maxLag <= minLag) return null

        val diff = DoubleArray(maxLag + 1)
        val windowLen = frameSize - maxLag
        for (tau in 1..maxLag) {
            var acc = 0.0
            for (j in 0 until windowLen) {
                val d = (samples[start + j] - samples[start + j + tau]) / 32768.0
                acc += d * d
            }
            diff[tau] = acc
        }

        val cmndf = DoubleArray(maxLag + 1)
        cmndf[0] = 1.0
        var running = 0.0
        for (tau in 1..maxLag) {
            running += diff[tau]
            cmndf[tau] = if (running > 0.0) diff[tau] * tau / running else 1.0
        }

        var bestTau = -1
        var tau = minLag
        while (tau <= maxLag) {
            if (cmndf[tau] < threshold) {
                while (tau + 1 <= maxLag && cmndf[tau + 1] < cmndf[tau]) tau++
                bestTau = tau
                break
            }
            tau++
        }
        if (bestTau < 0) return null

        // Parabolic interpolation around bestTau for sub-sample precision.
        val refined = if (bestTau > minLag && bestTau < maxLag) {
            val s0 = cmndf[bestTau - 1]
            val s1 = cmndf[bestTau]
            val s2 = cmndf[bestTau + 1]
            val denom = s0 - 2.0 * s1 + s2
            if (abs(denom) > 1e-9) (bestTau + 0.5 * (s0 - s2) / denom).coerceIn(minLag.toDouble(), maxLag.toDouble())
            else bestTau.toDouble()
        } else bestTau.toDouble()

        val hz = sampleRate / refined
        return hz.takeIf { it in minHz..maxHz }
    }

    fun analyzeContour(
        samples: ShortArray,
        sampleRate: Int = SAMPLE_RATE_HZ,
        frameSize: Int = DEFAULT_FRAME_SIZE,
        hopSize: Int = DEFAULT_HOP_SIZE,
    ): PitchAnalysis {
        if (samples.size < frameSize || hopSize <= 0) {
            return PitchAnalysis(
                frameHz = emptyList(),
                normalized = emptyList(),
                voicedFraction = 0.0,
                confidenceNote = "Recording was too short to estimate pitch. Try speaking the word again.",
                hasUsablePitch = false,
            )
        }
        val frameHz = mutableListOf<Double?>()
        var pos = 0
        while (pos + frameSize <= samples.size) {
            frameHz += estimateFramePitchHz(samples, pos, frameSize, sampleRate)
            pos += hopSize
        }
        val voiced = frameHz.filterNotNull()
        val voicedFraction = if (frameHz.isEmpty()) 0.0 else voiced.size.toDouble() / frameHz.size
        val hasUsable = voiced.size >= MIN_VOICED_FRAMES && voicedFraction >= MIN_VOICED_FRACTION

        val normalized = if (voiced.isEmpty()) {
            frameHz.map { null }
        } else {
            val logs = voiced.map { ln(it) }
            val lo = logs.min()
            val hi = logs.max()
            val span = (hi - lo).coerceAtLeast(0.18) // Avoid blowing up flat noise into full-height swings.
            val center = (lo + hi) / 2.0
            frameHz.map { hz ->
                if (hz == null) null
                else (((ln(hz) - (center - span / 2.0)) / span)).coerceIn(0.0, 1.0)
            }
        }

        val note = when {
            voiced.isEmpty() ->
                "No steady voiced pitch was detected. Unvoiced sounds, silence, or background noise stay blank."
            !hasUsable ->
                "Pitch tracking is uncertain for this take (few voiced frames). Gaps stay blank; try again closer to the mic."
            voicedFraction < 0.45 ->
                "Partial pitch contour detected. Unvoiced consonants and pauses are left blank."
            else ->
                "Schematic contour shown for comparison only. Unvoiced segments are left blank and this is not scored."
        }
        return PitchAnalysis(frameHz, normalized, voicedFraction, note, hasUsable)
    }

    /**
     * Bin normalized frames across [moraCount] equal segments of the voiced region.
     * Any segment without voiced frames stays null (never interpolated).
     */
    fun alignToMoras(analysis: PitchAnalysis, moraCount: Int): List<Double?> {
        if (moraCount <= 0) return emptyList()
        val firstVoiced = analysis.normalized.indexOfFirst { it != null }
        val lastVoiced = analysis.normalized.indexOfLast { it != null }
        if (firstVoiced < 0 || lastVoiced < firstVoiced) return List(moraCount) { null }
        val span = lastVoiced - firstVoiced + 1
        return List(moraCount) { moraIndex ->
            val start = firstVoiced + (moraIndex * span) / moraCount
            val endExclusive = (firstVoiced + ((moraIndex + 1) * span) / moraCount)
                .coerceAtLeast(start + 1)
                .coerceAtMost(lastVoiced + 1)
            val total = endExclusive - start
            val slice = analysis.normalized.subList(start, endExclusive).filterNotNull()
            // Leave the mora blank unless at least half of its frames are confidently voiced.
            if (slice.isEmpty() || slice.size * 2 < total) null else slice.sorted()[slice.size / 2]
        }
    }

    /** Plain-text description of a user take for TalkBack alongside a verified reference pattern. */
    fun describeComparison(pattern: PitchPattern, aligned: List<Double?>): String =
        pattern.moras.indices.joinToString(", ") { i ->
            val mora = pattern.moras[i]
            val ref = if (pattern.high[i]) "high" else "low"
            val user = when (val v = aligned.getOrNull(i)) {
                null -> "blank"
                in 0.5..1.0 -> "higher"
                else -> "lower"
            }
            "$mora ref $ref you $user"
        }
}
