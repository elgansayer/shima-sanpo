package com.elgansayer.shimasanpo.core.words

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchAccentTest {
    @Test
    fun `match both spelling and reading even when one is shared`() {
        val accent = PitchAccent.parse("日本\tにほん\t2\n日本\tにっぽん\t3\n橋\tはし\t2\n箸\tはし\t1")

        assertEquals(2, accent.lookup("日本", "にほん").single().drop)
        assertEquals(3, accent.lookup("日本", "ニッポン").single().drop)
        assertEquals(2, accent.lookup("橋", "はし").single().drop)
        assertEquals(1, accent.lookup("箸", "はし").single().drop)
        assertTrue(accent.lookup("日本", "はし").isEmpty())
        assertTrue(accent.lookup("端", "はし").isEmpty())
        assertTrue(accent.lookup("橋", "").isEmpty())
    }

    @Test
    fun `split contracted kana and count long vowels and sokuon or nasal separately`() {
        val accent = PitchAccent.parse("スピーカー\tすぴーかー\t2\n急行\tきゅうこう\t0\n切手\tきって\t0\n本\tほん\t1")

        assertEquals(listOf("す", "ぴ", "ー", "か", "ー"), accent.lookup("スピーカー", "ｽﾋﾟｰｶｰ").single().moras)
        assertEquals(listOf("きゅ", "う", "こ", "う"), accent.lookup("急行", "きゅうこう").single().moras)
        assertEquals(listOf("き", "っ", "て"), accent.lookup("切手", "きって").single().moras)
        assertEquals(listOf("ほ", "ん"), accent.lookup("本", "ほん").single().moras)
    }

    @Test
    fun `keep variants and distinguish flat from a final drop with a following particle`() {
        val patterns = PitchAccent.parse("読み\tよみ\t0,2").lookup("読み", "よみ")

        assertEquals(listOf(0, 2), patterns.map { it.drop })
        assertEquals(listOf(false, true), patterns.first().high)
        assertEquals(patterns.first().high, patterns.last().high)
        assertTrue(patterns.first().particleHigh)
        assertFalse(patterns.last().particleHigh)
        assertEquals(listOf(true, false), PitchPattern(1, listOf("あ", "め")).high)
        assertEquals(listOf(false, true, false), PitchPattern(2, listOf("に", "ほ", "ん")).high)
    }

    @Test
    fun `leave conflicting rows and unsupported patterns unmarked`() {
        val accent = PitchAccent.parse("雨\tあめ\t1\n雨\tアメ\t0\n雨\tあめ\t1\n空\tそら\t0,3\n海\tうみ\tunknown")

        assertTrue(accent.lookup("雨", "あめ").isEmpty())
        assertTrue(accent.lookup("空", "そら").isEmpty())
        assertTrue(accent.lookup("海", "うみ").isEmpty())
    }
}
