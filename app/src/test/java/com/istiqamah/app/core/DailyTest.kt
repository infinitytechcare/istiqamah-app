package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class DailyTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val sun = LocalDate.of(2026, 11, 22)
    private val fri = LocalDate.of(2026, 11, 27)
    private val dhaka = Location(23.8103, 90.4125, zone)
    private fun windows(d: LocalDate) = PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(d, dhaka), PrayerTimesCalculator.compute(d.plusDays(1), dhaka))

    @Test fun gasSlotsGiveBeforeStartAndEndWarning() {
        val g = GasSettings(listOf(GasSlot(LocalTime.of(6, 0), LocalTime.of(8, 0)), GasSlot(LocalTime.of(15, 0), LocalTime.of(16, 0), on = false)), beforeMin = 10, endWarnMin = 20)
        val p = Daily.gasPlan(sun, g, zone)
        assertEquals(listOf(NotifKind.GAS_BEFORE, NotifKind.GAS_START, NotifKind.GAS_END_SOON), p.map { it.kind })
        assertEquals(LocalTime.of(5, 50), p[0].fireAt.toLocalTime())
        assertEquals(LocalTime.of(7, 40), p[2].fireAt.toLocalTime())
        // তিন স্লটের আইডি আলাদা
        val all = Daily.gasPlan(sun, GasSettings(), zone)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        // ছোট স্লটে শেষের সতর্কতা নয় (শুরু+১০ মিনিটের আগে পড়ে)
        val short = Daily.gasPlan(sun, GasSettings(listOf(GasSlot(LocalTime.of(10, 0), LocalTime.of(10, 25))), 0, 20), zone)
        assertEquals(listOf(NotifKind.GAS_START), short.map { it.kind })
    }

    @Test fun prayerInsideGasSlot() {
        val w = windows(sun)
        val asr = w.first { it.prayer == Prayer.ASR }.start.toLocalTime()
        val s = GasSlot(asr.minusMinutes(30), asr.plusMinutes(30))
        assertEquals(Prayer.ASR, Daily.prayerInside(sun, s, w, zone))
        assertNull(Daily.prayerInside(sun, GasSlot(LocalTime.of(10, 0), LocalTime.of(11, 0)), w, zone))
    }

    @Test fun exerciseShiftsAfterPrayerWhenClose() {
        val w = windows(sun)
        val asr = w.first { it.prayer == Prayer.ASR }
        val near = ExerciseTime(asr.start.toLocalTime().plusMinutes(5))
        assertEquals(asr.start.plusMinutes(Daily.AFTER_PRAYER_MIN), Daily.exerciseAt(sun, near, w, emptyMap(), zone))
        val jam = mapOf((sun to Prayer.ASR) to JamaatTime(asr.start.plusMinutes(20), false))
        assertEquals(asr.start.plusMinutes(20 + Daily.AFTER_PRAYER_MIN), Daily.exerciseAt(sun, near, w, jam, zone))
        val far = ExerciseTime(LocalTime.of(10, 0))
        assertEquals(LocalTime.of(10, 0), Daily.exerciseAt(sun, far, w, emptyMap(), zone)!!.toLocalTime())
        assertNull(Daily.exerciseAt(sun, far.copy(days = setOf(DayOfWeek.MONDAY)), w, emptyMap(), zone))
    }

    @Test fun jumuahDuroodOnlyFridayInsideAsr() {
        val asr = windows(fri).first { it.prayer == Prayer.ASR }
        assertEquals(asr.start.plusMinutes(25), Daily.jumuahDuroodAt(fri, asr, null))
        assertEquals(asr.start.plusMinutes(30), Daily.jumuahDuroodAt(fri, asr, JamaatTime(asr.start.plusMinutes(15), false)))
        assertNull(Daily.jumuahDuroodAt(sun, windows(sun).first { it.prayer == Prayer.ASR }, null))
    }

    @Test fun plannerIncludesDailyHelpers() {
        val ws = mapOf(fri to windows(fri))
        val ex = ExtraReminders(null, azkar = false, muhasabaAt = null, jumuah = false, weekly = false,
            gas = GasSettings(), exercise = ExerciseTime(LocalTime.of(10, 0)), jumuahDurood = true,
            struggleNightAt = LocalTime.of(22, 0), struggleTriggers = setOf(LocalTime.of(21, 0), LocalTime.of(23, 0)))
        val p = Planner.plan(PlannerInput(fri.atStartOfDay(zone), ws, Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ex))
        val kinds = p.map { it.kind }
        listOf(NotifKind.GAS_START, NotifKind.FIT_TIME, NotifKind.JUMUAH_DUROOD, NotifKind.STRUGGLE_NIGHT).forEach { assertTrue("$it", it in kinds) }
        assertEquals(2, p.count { it.kind == NotifKind.STRUGGLE_TRIGGER })
        assertEquals(p.size, p.map { it.id }.toSet().size)
        assertTrue(NotifKind.entries.all { it.ordinal < 100 })
        assertFalse(NotifKind.GAS_START.isPrayer || NotifKind.STRUGGLE_NIGHT.isPrayer || NotifKind.AFTER_PRAYER_DHIKR.isPrayer)
    }

    @Test fun slotIdsDoNotCollideWithOffsets() {
        val a = PlannedNotif(sun, null, NotifKind.GAS_START, sun.atStartOfDay(zone))
        val b = a.copy(slot = 2)
        assertTrue(a.id != b.id && a.id < 20_000_000 && b.id % 100_000_000 == a.id)
    }
}

class DhikrTest {
    @Test fun countsMatchHadith() {
        assertEquals(listOf(10, 10, 10), Dhikr.steps(DhikrSet.AFTER_PRAYER_EASY).map { it.count })
        assertEquals(100, Dhikr.steps(DhikrSet.SLEEP).sumOf { it.count })
        assertEquals(100, Dhikr.steps(DhikrSet.AFTER_PRAYER_FULL).sumOf { it.count })
        assertEquals(80, Dhikr.steps(DhikrSet.DUROOD_80).single().count)
    }

    @Test fun weakNarrationIsLabelled() {
        val d = Dhikr.PROOFS.getValue(DhikrSet.DUROOD_80)
        assertTrue(d.first().ref.contains("১০৪৭") && !d.first().weak)
        val weak = d.filter { it.weak }
        assertEquals(1, weak.size)
        assertTrue(weak.single().ref.contains("দুর্বল"))
        DhikrSet.entries.forEach { s -> assertTrue(Dhikr.PROOFS.getValue(s).all { it.ref.isNotBlank() }) }
        assertTrue(Dhikr.PROOFS.getValue(DhikrSet.SLEEP).any { it.ref.contains("২৩১১") })
    }
}

class StruggleTest {
    private val today = LocalDate.of(2026, 12, 1)

    @Test fun catalogIsComplete() {
        assertTrue(Struggles.CARDS.size >= 14)
        assertEquals(Struggles.CARDS.size, Struggles.CARDS.map { it.key }.toSet().size)
        Struggles.CARDS.forEach { c ->
            assertTrue(c.key, c.proofs.isNotEmpty() && c.proofs.all { it.ref.isNotBlank() && !it.weak })
            assertEquals(c.key, listOf(1, 2, 3, 4), c.steps.map { it.week })
            assertTrue(c.key, c.ifThen.isNotEmpty() && c.replace.isNotEmpty())
            c.related?.let { r -> assertTrue(r, r.startsWith("masail:") || r.startsWith("qlesson:") || r.startsWith("azkar:") || r == "body") }
            c.related?.takeIf { it.startsWith("qlesson:") }?.let { assertNotNull(QuranLessons.lesson(it.removePrefix("qlesson:"))) }
            c.related?.takeIf { it.startsWith("masail:") }?.let { assertNotNull(it, Masail.byKey(it.removePrefix("masail:"))) }
        }
    }

    @Test fun keywordMatch() {
        assertEquals("anger", Struggles.match("আমার খুব রাগ হয়, মাথা গরম").first().key)
        assertEquals("screen", Struggles.match("রাতে ইউটিউবে নাটক দেখি").first().key)
        assertEquals("ghibat", Struggles.match("অফিসে গীবত").first().key)
        assertTrue(Struggles.match("").isEmpty())
        assertTrue(Struggles.match("xyz qqq").isEmpty())
    }

    @Test fun weekStreakAndPlans() {
        assertEquals(1, Struggles.week(today, today))
        assertEquals(2, Struggles.week(today.minusDays(7), today))
        assertEquals(4, Struggles.week(today.minusDays(100), today))
        val log = mapOf(today.minusDays(1) to true, today.minusDays(2) to true, today.minusDays(3) to false, today.minusDays(4) to true)
        assertEquals(2, Struggles.streak(log, today))
        assertEquals(3, Struggles.streak(log + (today to true), today))
        assertEquals(3, Struggles.keptThisWeek(log, today))
        val anger = Struggles.card("anger")!!
        assertEquals(1, Struggles.plansFor(anger, setOf(StruggleWhen.STRESS)).size)
        assertEquals(2, Struggles.plansFor(anger, emptySet()).size)
    }

    @Test fun neutralTextsHaveNoNames() {
        Struggles.CARDS.forEach { c ->
            assertFalse(Struggles.NEUTRAL_NIGHT.contains(c.title)); assertFalse(Struggles.NEUTRAL_TRIGGER.contains(c.title))
        }
        assertTrue(Struggles.LEAVE_FOR_ALLAH.ref.contains("২৩০৭৪"))
        assertTrue(Struggles.TAWBAH.any { it.ref.contains("২৪৯৯") })
    }
}

class QuranLessonsTest {
    @Test fun lessonsWellFormed() {
        assertTrue(QuranLessons.LESSONS.size >= 6)
        assertEquals(QuranLessons.LESSONS.size, QuranLessons.LESSONS.map { it.key }.toSet().size)
        listOf("asr", "baqarah_start", "hujurat", "luqman", "furqan", "isra").forEach { assertNotNull(QuranLessons.lesson(it)) }
        QuranLessons.LESSONS.forEach { l ->
            assertTrue(l.key, l.ayat.isNotEmpty() && l.takeaways.isNotEmpty() && l.quiz.isNotEmpty())
            l.quiz.forEach { q -> assertTrue(q.answer in q.options.indices) }
            l.ayat.forEach { a -> assertTrue(a.from <= a.to && a.surah in 1..114) }
        }
        val start = LocalDate.of(2026, 1, 1)
        assertEquals("asr", QuranLessons.forWeek(start, start).key)
        assertEquals("baqarah_start", QuranLessons.forWeek(start, start.plusDays(7)).key)
        assertEquals("asr", QuranLessons.forWeek(start, start.plusWeeks(QuranLessons.LESSONS.size.toLong())).key)
    }

    @Test fun akhirahDunyaAndLifespan() {
        assertEquals(4, Akhirah.DUNYA.size)
        assertTrue(Akhirah.DUNYA.any { it.hadith == "h_bukhari_6416" })
        val l = Akhirah.lifespan(1990, LocalDate.of(2026, 12, 1))!!
        assertEquals(36, l.age); assertEquals(24, l.to60); assertEquals(34, l.to70); assertEquals(24 * 52, l.fridaysTo60)
        assertEquals(0, Akhirah.lifespan(1950, LocalDate.of(2026, 1, 1))!!.to70)
        assertNull(Akhirah.lifespan(2030, LocalDate.of(2026, 1, 1)))
    }
}
