package com.elgansayer.shimasanpo.core.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VoicePackTest {
    private val good = mapOf(
        "id" to "\"v-n5\"", "voice" to "\"v\"", "name" to "\"Aoi\"", "level" to "\"N5\"", "credit" to "\"Aoi Studio\"", "sample" to "\"おはよう。\"",
        "clips" to "3", "bytes" to "1000", "sha256" to "\"${"a".repeat(64)}\"", "url" to "\"https://example.com/v-n5.zip\"",
    )

    private fun json(vararg packs: Map<String, String>) =
        """{"version":1,"packs":[${packs.joinToString(",") { p -> p.entries.joinToString(",", "{", "}") { "\"${it.key}\":${it.value}" } }}]}"""

    @Test fun readsACompletePack() {
        val pack = VoicePack.catalog(json(good)).single()
        assertEquals(listOf("v-n5", "v", "Aoi", "N5", "Aoi Studio"), listOf(pack.id, pack.voice, pack.name, pack.level, pack.credit))
        assertEquals(1000L, pack.bytes)
        assertEquals(emptyList<VoicePack>(), VoicePack.catalog(json()))
    }

    @Test fun refusesAnythingUnsafeOrIncomplete() {
        val bad = listOf(
            good + ("url" to "\"http://example.com/v-n5.zip\""),
            good + ("sha256" to "\"abc\""),
            good + ("id" to "\"../v\""),
            good + ("bytes" to "0"),
            good - "credit",
        )
        bad.forEach { p -> assertThrows("$p", IllegalArgumentException::class.java) { VoicePack.catalog(json(p)) } }
        assertThrows(IllegalArgumentException::class.java) { VoicePack.catalog(json(good, good)) }
        assertThrows(IllegalArgumentException::class.java) { VoicePack.catalog(json(good, good + ("id" to "\"v-other\""))) }
    }

    /** The same name is asserted in tools/voice-packs/test_build.py. */
    @Test fun clipNameMatchesTheBuilder() = assertEquals("cabb4cb5593d3031b36d851bf04c8256.opus", VoicePack.clipName("おはよう。"))
}
