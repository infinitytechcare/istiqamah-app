package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class TablighTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val mon = LocalDate.of(2026, 12, 7) // সোমবার
    private val dhaka = Location(23.8103, 90.4125, zone)
    private fun windows(d: LocalDate) = PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(d, dhaka), PrayerTimesCalculator.compute(d.plusDays(1), dhaka))
    private val on = TablighSettings(enabled = true, gashtOwn = DayOfWeek.MONDAY, gashtOther = mapOf(DayOfWeek.THURSDAY to ""))

    @Test fun offMeansNothing() {
        assertTrue(Tabligh.plan(mon, TablighSettings(), windows(mon), emptyMap(), zone).isEmpty())
    }

    @Test fun dailyTasksAfterPrayersAndGashtBeforeAsr() {
        val w = windows(mon)
        val asr = w.first { it.prayer == Prayer.ASR }
        val fajr = w.first { it.prayer == Prayer.FAJR }
        val jam = mapOf((mon to Prayer.FAJR) to JamaatTime(fajr.start.plusMinutes(20), false))
        val p = Tabligh.plan(mon, on, w, jam, zone)
        assertEquals(fajr.start.plusMinutes(20 + Tabligh.AFTER_JAMAAT_MIN), p.first { it.kind == NotifKind.TABLIGH_MASHWARA }.fireAt)
        assertEquals(asr.start.plusMinutes(Tabligh.AFTER_START_MIN), p.first { it.kind == NotifKind.TABLIGH_TALIM_MASJID }.fireAt)
        assertEquals(LocalTime.of(21, 0), p.first { it.kind == NotifKind.TABLIGH_TALIM_HOME }.fireAt.toLocalTime())
        assertEquals(asr.start.minusMinutes(20), p.first { it.kind == NotifKind.TABLIGH_GASHT }.fireAt)
        // মঙ্গলবার গাশত নেই
        assertTrue(Tabligh.plan(mon.plusDays(1), on, windows(mon.plusDays(1)), emptyMap(), zone).none { it.kind == NotifKind.TABLIGH_GASHT })
        assertEquals("নিজের মসজিদে", Tabligh.gashtWhere(on, mon))
        assertEquals("অন্য মসজিদে", Tabligh.gashtWhere(on, mon.plusDays(3)))
        assertNull(Tabligh.gashtWhere(on, mon.plusDays(1)))
        // একই নামাজের পর দুটো — আলাদা সময়
        val same = Tabligh.plan(mon, on.copy(talimMasjidAfter = Prayer.FAJR), w, emptyMap(), zone)
        assertTrue(same.first { it.kind == NotifKind.TABLIGH_MASHWARA }.fireAt.isBefore(same.first { it.kind == NotifKind.TABLIGH_TALIM_MASJID }.fireAt))
    }

    @Test fun khurujRemindersAndQuietDays() {
        val s = on.copy(khurujStart = mon.plusDays(2), khurujDays = 3)
        val eve = Tabligh.plan(mon.plusDays(1), s, windows(mon.plusDays(1)), emptyMap(), zone).filter { it.kind == NotifKind.TABLIGH_KHURUJ }
        assertEquals(listOf(Tabligh.KHURUJ_EVE_AT), eve.map { it.fireAt.toLocalTime() })
        val day = Tabligh.plan(mon.plusDays(2), s, windows(mon.plusDays(2)), emptyMap(), zone)
        assertEquals(listOf(NotifKind.TABLIGH_KHURUJ), day.map { it.kind })
        assertTrue(Tabligh.inKhuruj(s, mon.plusDays(4)) && !Tabligh.inKhuruj(s, mon.plusDays(5)) && !Tabligh.inKhuruj(s, mon.plusDays(1)))
        assertFalse(Tabligh.inKhuruj(s.copy(enabled = false), mon.plusDays(3)))
        assertEquals(mon.plusDays(4), Tabligh.khurujEnd(s))

        // বের হওয়ার দিনে অফিস/গ্যাসের ডাক চুপ
        val d = mon.plusDays(3)
        val work = WorkSchedule(enabled = true, days = DayOfWeek.entries.toSet())
        fun plan(t: TablighSettings?) = Planner.plan(PlannerInput(d.atStartOfDay(zone), mapOf(d to windows(d)), Intensity.LIGHT, emptySet(), emptySet(), emptySet(),
            ExtraReminders(null, azkar = false, muhasabaAt = null, jumuah = false, weekly = false, work = WorkReminders(), workSchedule = work, gas = GasSettings(), tabligh = t)))
        assertTrue(plan(null).any { it.kind == NotifKind.WORK_LEAVE } && plan(null).any { it.kind == NotifKind.GAS_START })
        assertTrue(plan(s).none { it.kind == NotifKind.WORK_LEAVE || it.kind == NotifKind.GAS_START || it.kind == NotifKind.TABLIGH_MASHWARA })
    }

    @Test fun counters() {
        val log = mapOf(mon to setOf(TablighTask.GASHT, TablighTask.TALIM_HOME), mon.minusDays(1) to setOf(TablighTask.TALIM_HOME), mon.minusDays(3) to setOf(TablighTask.GASHT))
        assertEquals(2, Tabligh.weekCount(log, TablighTask.TALIM_HOME, mon))
        // সোমবারের সপ্তাহ শুরু শনিবার (৫ ডিসেম্বর) — বৃহস্পতিবারের (৩ ডিসেম্বর) গাশত আগের সপ্তাহের
        assertEquals(1, Tabligh.gashtThisWeek(log, mon))
        assertEquals(60, Tabligh.mehnatAvg(mapOf(mon to 150, mon.minusDays(2) to 270), mon))
        assertTrue(Tabligh.khurujThisMonth(on, setOf(YearMonth.of(2026, 12)), mon).contains("হয়েছে"))
        assertTrue(Tabligh.khurujThisMonth(on, emptySet(), mon).contains("ঠিক হয়নি"))
        assertTrue(Tabligh.PROOFS.values.flatten().all { it.ref.isNotBlank() && !it.weak })
    }
}

class WazifaTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val d = LocalDate.of(2026, 12, 7)

    @Test fun cleanAndSteps() {
        val w = Wazifas.clean(Wazifa("a", "  ", Wazifas.EXAMPLE + WazifaItem(" ", 5) + WazifaItem("x", 0) + WazifaItem("y", 99_999),
            times = listOf(LocalTime.of(18, 0), LocalTime.of(6, 0), LocalTime.of(6, 0))))
        assertEquals("উস্তাদের আমল", w.title)
        assertEquals(listOf(200, 200, 100, Wazifas.MAX_COUNT), w.items.map { it.count })
        assertEquals(listOf(LocalTime.of(6, 0), LocalTime.of(18, 0)), w.times)
        assertEquals(500 + Wazifas.MAX_COUNT, w.total)
        assertEquals(4, w.steps().size)
    }

    @Test fun planOnePerTimeAndSlotsUnique() {
        val a = Wazifa("a", "প্রথম সবক", Wazifas.EXAMPLE, times = listOf(LocalTime.of(6, 0), LocalTime.of(18, 0)))
        val b = Wazifa("b", "দ্বিতীয়", Wazifas.EXAMPLE, times = listOf(LocalTime.of(21, 0)))
        val p = Wazifas.plan(d, listOf(a, b), zone)
        assertEquals(3, p.size)
        assertEquals(3, p.map { it.id }.toSet().size)
        assertEquals("b", Wazifas.bySlot(listOf(a, b), p.last().slot)!!.id)
        assertTrue(Wazifas.plan(d, listOf(a), zone, setOf(Wazifas.doneKey(d, "a"))).isEmpty())
        // প্ল্যানারে আসে
        val pl = Planner.plan(PlannerInput(d.atStartOfDay(zone), mapOf(d to PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(d, Location(23.8, 90.4, zone)), PrayerTimesCalculator.compute(d.plusDays(1), Location(23.8, 90.4, zone)))),
            Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ExtraReminders(null, azkar = false, muhasabaAt = null, jumuah = false, weekly = false, wazifas = listOf(a, b))))
        assertEquals(3, pl.count { it.kind == NotifKind.WAZIFA })
        assertTrue(NotifKind.entries.all { it.ordinal < 100 })
    }

    @Test fun severalOtherMosquesWithNames() {
        val mon = java.time.LocalDate.of(2026, 12, 7)
        val s = TablighSettings(enabled = true, gashtOwn = DayOfWeek.MONDAY, gashtOther = mapOf(DayOfWeek.WEDNESDAY to "বড় মসজিদ", DayOfWeek.SATURDAY to "বাজার"))
        val wed = mon.plusDays(2); val sat = mon.plusDays(5)
        assertEquals("বড় মসজিদে", Tabligh.gashtWhere(s, wed))
        assertEquals("বাজার মসজিদে", Tabligh.gashtWhere(s, sat))
        assertEquals(3, Tabligh.gashtPerWeek(s))
        assertTrue(Tabligh.isGashtDay(s, wed) && Tabligh.isGashtDay(s, sat) && !Tabligh.isGashtDay(s, mon.plusDays(3)))
        val back = Tabligh.decodeOther(Tabligh.encodeOther(s.gashtOther + (DayOfWeek.FRIDAY to "a;b=c")))
        assertEquals(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY, DayOfWeek.FRIDAY), back.keys)
        assertEquals("বড় মসজিদ", back[DayOfWeek.WEDNESDAY])
        assertTrue(Tabligh.decodeOther("x;9=a;=b").isEmpty())
    }
}
