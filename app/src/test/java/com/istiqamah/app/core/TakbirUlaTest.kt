package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TakbirUlaTest {
    private val today = LocalDate.of(2026, 12, 5)
    private fun days(n: Int, from: LocalDate) = (1..n).flatMap { i -> Prayer.entries.map { TakbirUla.key(from.minusDays(i.toLong()), it) } }.toSet()

    @Test fun streakCountsBackAndGivesCurrentPrayerGrace() {
        val past = days(3, today) // গত ৩ দিন পুরো
        // আজ আসর চলছে, ফজর-যোহর পেয়েছে, আসর এখনো না — ধারা ভাঙে না
        val done = past + TakbirUla.key(today, Prayer.FAJR) + TakbirUla.key(today, Prayer.DHUHR)
        assertEquals(17, TakbirUla.streak(today, Prayer.ASR, done))
        // আসরও পেলে ১৮
        assertEquals(18, TakbirUla.streak(today, Prayer.ASR, done + TakbirUla.key(today, Prayer.ASR)))
        // আজ যোহর ছুটে গেছে (আসর চলছে) — শুধু চলমান ওয়াক্তের ছাড়, যোহরে ভাঙে
        assertEquals(0, TakbirUla.streak(today, Prayer.ASR, past + TakbirUla.key(today, Prayer.FAJR)))
        // ফজরের আগে — আজকের কিছুই গোনা নয়, গতকাল থেকে
        assertEquals(15, TakbirUla.streak(today, null, past))
        // গতকাল একটা ছুটলে সেখানে থামে
        assertEquals(1, TakbirUla.streak(today, null, past - TakbirUla.key(today.minusDays(1), Prayer.MAGHRIB))) // শুধু ইশা
    }

    @Test fun fortyDays() {
        val s = TakbirUla.streak(today, null, days(40, today))
        assertEquals(200, s)
        val p = TakbirUla.progress(s)
        assertTrue(p.reached); assertEquals(40, p.fullDays); assertEquals(0, p.left)
        assertFalse(TakbirUla.progress(199).reached)
    }

    @Test fun honestLabels() {
        val weak = TakbirUla.PROOFS.filter { it.weak }
        assertEquals(1, weak.size)
        assertTrue(weak.single().ref.contains("২৪১") && weak.single().ref.contains("মাওকুফ"))
        assertTrue(TakbirUla.PROOFS.count { !it.weak } >= 5 && TakbirUla.TIPS.size >= 4)
    }
}
