package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SurahFazailTest {
    @Test fun catalogIsHonest() {
        assertEquals(SurahFazail.ALL.size, SurahFazail.ALL.map { it.key }.toSet().size)
        SurahFazail.ALL.forEach { f ->
            assertTrue(f.key, f.proofs.isNotEmpty() && f.proofs.all { it.ref.isNotBlank() } && f.tip.isNotBlank())
            f.parts.forEach { assertEquals(f.key, f.surah, it.surah); assertTrue(it.from <= it.to) }
        }
        // শুধু দারিমির মাওকুফ বর্ণনাটা হলুদ
        assertEquals(listOf("baqarah_10", "waqiah", "yasin", "rahman"), SurahFazail.ALL.filter { f -> f.proofs.any { it.weak } }.map { it.key })
        assertEquals(10, SurahFazail.byKey("baqarah_10")!!.parts.sumOf { it.to - it.from + 1 })
        assertEquals(AyahRef(2, 285, 286), SurahFazail.byKey("baqarah_last2")!!.parts.single())
        assertTrue(SurahFazail.byKey("kahf_friday")!!.whole && SurahFazail.byKey("baqarah_full")!!.whole)
    }

    @Test fun fridayOnlyAndStreak() {
        val fri = LocalDate.of(2026, 12, 4)
        val kahf = SurahFazail.byKey("kahf_friday")!!
        val last2 = SurahFazail.byKey("baqarah_last2")!!
        assertTrue(SurahFazail.dueToday(kahf, fri))
        assertFalse(SurahFazail.dueToday(kahf, fri.plusDays(1)))
        assertTrue(SurahFazail.dueToday(last2, fri.plusDays(1)))
        val done = setOf(SurahFazail.key(fri, kahf), SurahFazail.key(fri.minusDays(14), kahf), SurahFazail.key(fri, last2), SurahFazail.key(fri.minusDays(2), last2))
        assertEquals(2 to 4, SurahFazail.streak(kahf, fri.plusDays(1), done))
        assertEquals(2 to 7, SurahFazail.streak(last2, fri, done))
    }
}

class GhuslTest {
    private val d = LocalDate.of(2026, 12, 5)
    private val z = ZoneId.of("Asia/Dhaka")
    private fun t(h: Int, m: Int = 0) = d.atTime(h, m).atZone(z)
    private fun w(p: Prayer, a: Int, b: Int) = PrayerWindow(p, t(a), t(b))
    private val ws = listOf(w(Prayer.FAJR, 5, 6), w(Prayer.DHUHR, 12, 15), w(Prayer.ASR, 15, 17), w(Prayer.MAGHRIB, 17, 18), w(Prayer.ISHA, 19, 23))
    private val asrJamaat = mapOf((d to Prayer.ASR) to JamaatTime(t(15, 30), false))

    @Test fun beforeJamaatWithBathTime() {
        // যোহর পড়া হয়ে গেছে, ২:০০-তে চাপলেন; গোসলে ৩০ মিনিট
        val calls = Ghusl.plan(d, GhuslState(t(14), 30), ws, asrJamaat, setOf(d to Prayer.DHUHR))
        val asr = calls.filter { it.prayer == Prayer.ASR }
        // জামাত ৩:৩০ − ৩০ − ৫ = ২:৫৫ থেকে শুরু; ডাক ২:২৫, ২:৫৫; শেষ সুযোগ ওয়াক্ত শেষ (৫:০০) − ১৫ − ৩৫ = ৪:১০
        assertEquals(listOf(GhuslStage.PREP to t(14, 25), GhuslStage.NOW to t(14, 55), GhuslStage.LAST to t(16, 10)), asr.map { it.stage to it.at })
        assertTrue(asr.all { it.jamaat && it.target == t(15, 30) })
        assertTrue(calls.none { it.prayer == Prayer.DHUHR || it.prayer == Prayer.FAJR })
        assertEquals(calls.size, calls.map { it.slot }.toSet().size)
        assertTrue(calls.all { it.slot in 0..8 })
    }

    @Test fun noJamaatUsesWaqtEndAndSkipsPast() {
        // ৪:৫০-এ চাপলেন: আসরের PREP/NOW পেরিয়ে গেছে (শুরু চাই ৪:১০) — কিছু নেই; মাগরিবের ডাক থাকে
        val calls = Ghusl.plan(d, GhuslState(t(16, 50), 30), ws, emptyMap(), emptySet())
        assertTrue(calls.none { it.prayer == Prayer.ASR && it.at.isBefore(t(16, 50)) })
        val mg = calls.filter { it.prayer == Prayer.MAGHRIB }
        // PREP (৪:৪০) চাপার আগেই পেরিয়ে গেছে — শুধু NOW
        assertEquals(listOf(GhuslStage.NOW), mg.map { it.stage })
        assertEquals(t(17, 10), mg.last().at) // ৬:০০ − ১৫ − ৩৫
        assertFalse(mg.any { it.jamaat })
        assertTrue(calls.map { it.prayer }.distinct().size <= Ghusl.MAX_PRAYERS_PER_DAY)
    }

    @Test fun nextCallAndCatalog() {
        val calls = Ghusl.plan(d, GhuslState(t(14), 30), ws, asrJamaat, setOf(d to Prayer.DHUHR))
        assertEquals(t(14, 25), Ghusl.nextCall(calls, t(14, 1))!!.at)
        assertNull(Ghusl.nextCall(emptyList(), t(14)))
        assertTrue(Ghusl.PROOFS.none { it.weak } && Ghusl.PROOFS.any { it.ref.contains("৩০৭") } && Ghusl.STEPS.size >= 5)
        assertNotNull(Ghusl.BATH_CHOICES.firstOrNull { it == 30 })
    }

    @Test fun plannerAddsSilentCallsOnlyWhenOn() {
        val ex = ExtraReminders(ghusl = GhuslState(t(14), 30))
        assertTrue(ex.ghusl != null)
        assertNull(ExtraReminders().ghusl)
    }
}
