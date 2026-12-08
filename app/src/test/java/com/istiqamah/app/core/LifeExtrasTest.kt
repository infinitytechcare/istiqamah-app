package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class LifeExtrasTest {
    private val d = LocalDate.of(2026, 12, 10) // বৃহস্পতিবার
    private val dhaka = Location(23.81, 90.41, ZoneId.of("Asia/Dhaka"))
    private fun windows(day: LocalDate) =
        PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(day, dhaka), PrayerTimesCalculator.compute(day.plusDays(1), dhaka))

    @Test fun medicineRoundTripAndGrouping() {
        val l = listOf(
            MedDose("a", "প্যারাসিটামল|৫০০", "১টা", LocalTime.of(8, 0), MedFood.AFTER),
            MedDose("b", "ভিটামিন", "", LocalTime.of(8, 0)),
            MedDose("c", "অ্যান্টিবায়োটিক", "১টা", LocalTime.of(20, 0), MedFood.BEFORE, until = d.plusDays(4)),
        )
        val back = Medicine.decode(Medicine.encode(l))
        assertEquals(3, back.size)
        assertEquals("প্যারাসিটামল/৫০০", back[0].name)
        assertEquals(d.plusDays(4), back[2].until)
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), Medicine.times(back, d))
        assertEquals(2, Medicine.at(back, d, 0).size)
        assertEquals(listOf(LocalTime.of(8, 0)), Medicine.times(back, d.plusDays(5))) // মেয়াদ শেষ
        assertTrue(Medicine.decode("garbage\n").isEmpty())
    }

    @Test fun plannerAddsMedsAkhirahAndForbidden() {
        val w = windows(d)
        val meds = listOf(MedDose("a", "x", "", LocalTime.of(8, 0)), MedDose("b", "y", "", LocalTime.of(21, 0)))
        val input = PlannerInput(d.atStartOfDay(dhaka.zone), mapOf(d to w), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ExtraReminders(meds = meds, akhirahWeekly = true, forbiddenMin = 15))
        val life = Planner.lifeExtrasFor(d, w, input)
        assertEquals(listOf(0, 1), life.filter { it.kind == NotifKind.MEDICINE }.map { it.slot })
        assertEquals(1, life.count { it.kind == NotifKind.AKHIRAH_WEEKLY })
        assertTrue(Planner.lifeExtrasFor(d.plusDays(1), windows(d.plusDays(1)), input).none { it.kind == NotifKind.AKHIRAH_WEEKLY })
        val f = Planner.forbiddenFor(d, w, input.extras)
        assertEquals(listOf(0, 1, 2), f.map { it.slot })
        val dhuhr = w.first { it.prayer == Prayer.DHUHR }.start
        assertEquals(dhuhr.minusMinutes(15), f[1].fireAt)
        assertTrue(Planner.forbiddenFor(d, w, ExtraReminders()).isEmpty())
        val (a, b) = Planner.forbiddenSpan(0, w, 23, 15)
        assertEquals(23, java.time.Duration.between(a, b).toMinutes())
    }

    @Test fun ishraqAt23AndAwwabinBeforeIsha() {
        val w = windows(d)
        val r = Planner.routineFor(d, w, ExtraReminders(routine = NotifKind.ROUTINE.toSet())).associate { it.kind to it.fireAt }
        assertEquals(w[0].end.plusMinutes(23), r[NotifKind.DUHA])
        val aw = r.getValue(NotifKind.AWWABIN)
        assertTrue(aw.isAfter(w[3].start) && aw.isBefore(w[4].start))
    }

    @Test fun qiraahAndContentLabels() {
        Prayer.entries.forEach { p -> assertTrue(SunnahQiraah.forPrayer(p, d).isNotEmpty()) }
        assertTrue(SunnahQiraah.forPrayer(Prayer.FAJR, LocalDate.of(2026, 12, 11)).first().text.contains("সাজদা")) // শুক্রবার
        assertTrue(RajabDua.isDue(HijriDay(1448, 7, 1)) && !RajabDua.isDue(HijriDay(1448, 7, 4)) && !RajabDua.isDue(null))
        assertEquals(1, HeartCare.PROOFS.count { it.weak })
        assertTrue(JihadNiyyah.PROOFS.none { it.weak } && JihadNiyyah.GUARD.contains("৫:৩২"))
        assertTrue(Safar.DUAS.size >= 5 && Safar.RULES.size >= 5)
        assertFalse(AkhirahReminder.REMINDERS.isEmpty())
        assertTrue(Guidance.byKey("employee") != null && Guidance.byKey("officer") != null)
    }
}
