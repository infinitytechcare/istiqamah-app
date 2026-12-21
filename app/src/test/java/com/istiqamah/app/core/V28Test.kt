package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SunnahContentTest {
    @Test fun topicsWellFormed() {
        assertEquals(21, Sunnah.ALL.size)
        assertEquals(Sunnah.ALL.size, Sunnah.ALL.map { it.key }.toSet().size)
        Sunnah.ALL.forEach { t ->
            assertTrue(t.key, t.sections.isNotEmpty() && t.sections.all { it.items.isNotEmpty() })
            assertTrue(t.key, t.today.isNotBlank() && t.intro.isNotBlank())
            // "নবী ﷺ" একা নয় — সব জায়গায় "নবী করিম ﷺ"
            val all = t.intro + t.sections.joinToString { s -> s.items.joinToString { it.text } }
            assertFalse(t.key, all.contains("নবী ﷺ"))
        }
        val d = LocalDate.of(2026, 12, 16)
        assertTrue(Sunnah.tipFor(d).second.ref != null)
        assertTrue((0L..40L).map { Sunnah.tipFor(d.plusDays(it)).second }.toSet().size > 20)
    }

    @Test fun seerahOrderAndLookup() {
        assertEquals((1..Seerah.LIFE.size).toList(), Seerah.LIFE.map { it.order })
        assertTrue(Seerah.SAHABA.size >= 12)
        assertEquals(Seerah.ALL.size, Seerah.ALL.map { it.key }.toSet().size)
        assertTrue(Seerah.ALL.all { it.ref.isNotBlank() && it.lesson.isNotBlank() })
        assertEquals("hijrah", Seerah.byKey("hijrah")!!.key)
    }

    @Test fun searchFindsNewPagesButNotHidden() {
        assertTrue(AppSearch.search("ইস্তিখারা").any { it.route == "sunnah:istikhara" })
        assertTrue(AppSearch.search("বিলাল").any { it.route.startsWith("seerah") })
        assertTrue(AppSearch.search("আযানের জবাব").any { it.route == "adhan" })
        assertTrue(AppSearch.search("জানাযা").any { it.route == "sunnah:funeral" })
        assertTrue(AppSearch.ALL.none { it.route == "mm" })
        assertTrue(AppSearch.search("স্ত্রী").none { it.route == "mm" })
    }

    @Test fun hiddenContentBothSides() {
        assertTrue(MultiMarriage.HUSBAND.size >= 4 && MultiMarriage.WIFE.size >= 3)
    }
}

class HalqaAndAdhanTest {
    private val dhaka = Location(23.8103, 90.4125, ZoneId.of("Asia/Dhaka"))
    private val zone = dhaka.zone
    private fun w(d: LocalDate) = PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(d, dhaka), PrayerTimesCalculator.compute(d.plusDays(1), dhaka))

    @Test fun halqaEveAndDay() {
        val wed = LocalDate.of(2026, 12, 16)
        assertEquals(DayOfWeek.WEDNESDAY, wed.dayOfWeek)
        val s = TablighSettings(enabled = true, mashwaraAfter = null, talimMasjidAfter = null, talimHomeAt = null,
            halqaDay = DayOfWeek.THURSDAY, halqaAfter = Prayer.FAJR, halqaPlace = "কৌতুলি")
        val eve = Tabligh.plan(wed, s, w(wed), emptyMap(), zone).filter { it.kind == NotifKind.TABLIGH_HALQA }
        assertEquals(listOf(0), eve.map { it.slot })
        val isha = w(wed).first { it.prayer == Prayer.ISHA }.start
        assertEquals(isha.plusMinutes(60), eve.single().fireAt)
        val thu = wed.plusDays(1)
        val day = Tabligh.plan(thu, s, w(thu), emptyMap(), zone).filter { it.kind == NotifKind.TABLIGH_HALQA }
        assertEquals(listOf(1), day.map { it.slot })
        assertEquals("ফজর বাদ কৌতুলি মসজিদে", Tabligh.halqaWhen(s))
        assertEquals("ফজর বাদ", Tabligh.halqaWhen(s.copy(halqaPlace = "")))
        assertTrue(Tabligh.plan(wed, s.copy(halqaDay = null), w(wed), emptyMap(), zone).none { it.kind == NotifKind.TABLIGH_HALQA })
    }

    @Test fun adhanReplyAndSunnahDaily() {
        val d = LocalDate.of(2026, 12, 16)
        val ex = ExtraReminders(adhanReply = setOf(Prayer.FAJR, Prayer.MAGHRIB), sunnahDailyAt = LocalTime.of(8, 30))
        val input = PlannerInput(d.atStartOfDay(zone), mapOf(d to w(d)), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ex)
        val out = Planner.lifeExtrasFor(d, w(d), input)
        val adhan = out.filter { it.kind == NotifKind.ADHAN_REPLY }
        assertEquals(setOf(Prayer.FAJR.ordinal, Prayer.MAGHRIB.ordinal), adhan.map { it.slot }.toSet())
        assertEquals(w(d).first { it.prayer == Prayer.MAGHRIB }.start, adhan.first { it.slot == Prayer.MAGHRIB.ordinal }.fireAt)
        assertEquals(1, out.count { it.kind == NotifKind.SUNNAH_DAILY })
        assertTrue(Planner.lifeExtrasFor(d, w(d), input.copy(extras = ExtraReminders())).none { it.kind == NotifKind.ADHAN_REPLY || it.kind == NotifKind.SUNNAH_DAILY })
        assertEquals(5, AdhanReply.PROOFS.size)
    }
}
