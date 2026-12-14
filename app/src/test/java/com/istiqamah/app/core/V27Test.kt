package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class FixedTimesTest {
    private val dhaka = Location(23.8103, 90.4125, ZoneId.of("Asia/Dhaka"))
    private val d = LocalDate.of(2026, 12, 14)
    private fun min(t: LocalTime) = t.hour * 60 + t.minute

    @Test fun staticTimeUsedWhenAfterRealStart() {
        val base = PrayerTimesCalculator.compute(d, dhaka)
        val want = base.asr.toLocalTime().plusMinutes(20)
        val s = PrayerSettings(fixedMinutes = listOf(-1, -1, min(want), -1, -1))
        val t = PrayerTimesCalculator.compute(d, dhaka, s)
        assertEquals(want, t.asr.toLocalTime())
        assertEquals(base.fajr, t.fajr)
        assertFalse(PrayerTimesCalculator.fixedRejected(d, dhaka, s, Prayer.ASR))
    }

    @Test fun staticTimeBeforeRealStartIsRejected() {
        val base = PrayerTimesCalculator.compute(d, dhaka)
        val early = base.maghrib.toLocalTime().minusMinutes(10)
        val s = PrayerSettings(fixedMinutes = listOf(-1, -1, -1, min(early), -1))
        val t = PrayerTimesCalculator.compute(d, dhaka, s)
        assertEquals(base.maghrib, t.maghrib) // সূর্যাস্তের আগে মাগরিব কখনো নয়
        assertTrue(PrayerTimesCalculator.fixedRejected(d, dhaka, s, Prayer.MAGHRIB))
    }

    @Test fun staticFajrAfterSunriseIsRejected() {
        val base = PrayerTimesCalculator.compute(d, dhaka)
        val late = base.sunrise.toLocalTime().plusMinutes(5)
        val s = PrayerSettings(fixedMinutes = listOf(min(late), -1, -1, -1, -1))
        assertEquals(base.fajr, PrayerTimesCalculator.compute(d, dhaka, s).fajr)
    }

    @Test fun cleanFixed() {
        assertEquals(PrayerSettings.NO_FIXED, PrayerSettings.cleanFixed(null))
        assertEquals(PrayerSettings.NO_FIXED, PrayerSettings.cleanFixed(listOf(1, 2)))
        assertEquals(listOf(300, -1, -1, -1, -1), PrayerSettings.cleanFixed(listOf(300, 99999, -5, -1, 1440)))
    }
}

class CounterHalfTest {
    private val s100 = TasbihStep("", "x", 100)

    @Test fun halfSignal() {
        assertEquals(CounterSignal.HALF, CounterCue.after(s100, 50, true, emptySet(), half = true))
        assertNull(CounterCue.after(s100, 50, true, emptySet(), half = false))
        assertEquals(CounterSignal.HALF, CounterCue.after(TasbihStep("", "x", 33), 17, true, emptySet(), half = true))
        assertNull(CounterCue.after(TasbihStep("", "x", 7), 4, true, emptySet(), half = true)) // ১০-এর কম
        assertEquals(CounterSignal.ALL_DONE, CounterCue.after(s100, 100, true, setOf(50), half = true))
    }
}

class SunCareTest {
    private val dhaka = Location(23.8103, 90.4125, ZoneId.of("Asia/Dhaka"))

    @Test fun plannedOnChosenDaysOnly() {
        val mon = LocalDate.of(2026, 12, 14)
        assertEquals(DayOfWeek.MONDAY, mon.dayOfWeek)
        fun w(day: LocalDate) = PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(day, dhaka), PrayerTimesCalculator.compute(day.plusDays(1), dhaka))
        val ex = ExtraReminders(sunAt = LocalTime.of(10, 0), sunDays = setOf(DayOfWeek.MONDAY))
        val input = PlannerInput(mon.atStartOfDay(dhaka.zone), mapOf(mon to w(mon)), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ex)
        val sun = Planner.lifeExtrasFor(mon, w(mon), input).filter { it.kind == NotifKind.SUN }
        assertEquals(listOf(LocalTime.of(10, 0)), sun.map { it.fireAt.toLocalTime() })
        assertTrue(Planner.lifeExtrasFor(mon.plusDays(1), w(mon.plusDays(1)), input).none { it.kind == NotifKind.SUN })
        val off = input.copy(extras = ExtraReminders())
        assertTrue(Planner.lifeExtrasFor(mon, w(mon), off).none { it.kind == NotifKind.SUN })
    }

    @Test fun daysRoundTripAndNotes() {
        val days = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY)
        assertEquals(days, SunCare.decodeDays(SunCare.encodeDays(days)))
        assertEquals(DayOfWeek.entries.toSet(), SunCare.decodeDays(null))
        assertTrue(SunCare.NOTES.all { it.ref.startsWith("সহিহ") })
        assertTrue(AppSearch.search("রোদ").any { it.route == "body" })
        assertTrue(AppSearch.search("মসজিদ").any { it.route == "jamaat" })
        assertTrue(AppSearch.search("ওয়াক্ত শুরু").any { it.route == "mosquetimes" })
    }
}
