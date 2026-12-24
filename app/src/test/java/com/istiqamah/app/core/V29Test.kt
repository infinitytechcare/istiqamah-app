package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class V29Test {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val dhaka = Location(23.8103, 90.4125, zone)
    private val thu = LocalDate.of(2026, 12, 24) // বৃহস্পতিবার
    private fun windows(d: LocalDate) = PrayerTimesCalculator.windows(PrayerTimesCalculator.compute(d, dhaka), PrayerTimesCalculator.compute(d.plusDays(1), dhaka))
    private fun quietExtras(t: TablighSettings? = null, water: WaterSettings? = null, routine: Set<NotifKind> = emptySet()) =
        ExtraReminders(null, azkar = false, muhasabaAt = null, jumuah = false, weekly = false, tabligh = t, water = water, routine = routine)

    // ---------- ৩৯. অফিসে জামাত হলে কম আগে ডাক ----------
    @Test fun officeLeadIsShorter() {
        val w = windows(thu)
        val mg = w.first { it.prayer == Prayer.MAGHRIB }
        val jamAt = mg.start.plusMinutes(5)
        fun n1(office: Boolean): java.time.ZonedDateTime {
            val input = PlannerInput(thu.atStartOfDay(zone), mapOf(thu to w), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), quietExtras(),
                jamaat = mapOf((thu to Prayer.MAGHRIB) to JamaatTime(jamAt, office)), leadMin = 10, officeLead = 5)
            return Planner.plan(input).first { it.prayer == Prayer.MAGHRIB && it.kind == NotifKind.N1_INVITE }.fireAt
        }
        // ওয়াক্ত শুরুর আগে ডাক যায় না — তাই শুধু অফিসের ডাক পরে বা সমান
        assertFalse(n1(true).isBefore(n1(false)))
        val s = JamaatSettings(officeLead = 5)
        assertEquals(5, Jamaat.leadFor(JamaatTime(jamAt, true), Prayer.MAGHRIB, s))
        assertEquals(s.lead(Prayer.MAGHRIB), Jamaat.leadFor(JamaatTime(jamAt, false), Prayer.MAGHRIB, s))
    }

    // ---------- v0.30.1: অফিসের ডাক ওয়াক্ত ধরে ----------
    @Test fun officeLeadPerPrayer() {
        val s = JamaatSettings(officeLead = 5, officeLeads = mapOf(Prayer.DHUHR to 15))
        val at = windows(thu).first { it.prayer == Prayer.DHUHR }.start.plusMinutes(60)
        assertEquals(15, Jamaat.leadFor(JamaatTime(at, true), Prayer.DHUHR, s))
        assertEquals(5, Jamaat.leadFor(JamaatTime(at, true), Prayer.ASR, s))
        val w = windows(thu)
        val dh = w.first { it.prayer == Prayer.DHUHR }
        val jam = dh.start.plusMinutes(60)
        val input = PlannerInput(thu.atStartOfDay(zone), mapOf(thu to w), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), quietExtras(),
            jamaat = mapOf((thu to Prayer.DHUHR) to JamaatTime(jam, true)), leadMin = 10, officeLead = 5, officeLeads = mapOf(Prayer.DHUHR to 15L))
        assertEquals(jam.minusMinutes(15), Planner.plan(input).first { it.prayer == Prayer.DHUHR && it.kind == NotifKind.N1_INVITE }.fireAt)
    }

    // ---------- ৩৭. রুকু ----------
    @Test fun rukuIndex() {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        var f: File? = null
        while (dir != null && f == null) {
            listOf("app/src/main/assets/quran.json", "src/main/assets/quran.json").map { File(dir, it) }.firstOrNull { it.exists() }?.let { f = it }
            dir = dir.parentFile
        }
        val text = f!!.readText()
        fun arr(key: String): IntArray {
            val i = text.indexOf("\"$key\":[") + key.length + 4
            return text.substring(i, text.indexOf(']', i)).split(',').map { it.trim().toInt() }.toIntArray()
        }
        val sIdx = text.indexOf("\"surahs\":[") + 10
        val sEnd = text.indexOf("]]", sIdx)
        val starts = Regex("\\[(\\d+),").findAll(text.substring(sIdx, sEnd + 1)).map { it.groupValues[1].toInt() }.toList().toIntArray()
        val q = QuranIndex(starts, arr("pages"), arr("juz"), arr("ruku"), arr("sajda").toSet())
        assertTrue(q.rukuCount in 540..560)
        assertEquals(1, q.rukuOf(1))
        assertEquals(1, q.rukuInSurah(1))
        assertTrue(q.isRukuEnd(7))            // ফাতিহা একটা রুকু
        assertFalse(q.isRukuEnd(1))
        assertTrue(q.isRukuEnd(q.total))
        val baqarah1 = q.idOf(2, 1)
        assertEquals(1, q.rukuInSurah(baqarah1))
        assertEquals(q.rukuOf(baqarah1), 2)
        assertTrue(QuranGoal.PRESETS.any { it.unit == QuranUnit.RUKU && it.amount == 2 })
    }

    // ---------- ৪০. কুরআন শরীফের উৎসাহ ----------
    @Test fun mushafNudgeRotates() {
        val l = (0L..9L).map { MushafNudge.lineFor(thu.plusDays(it)) }.toSet()
        assertEquals(MushafNudge.LINES.size, l.size)
        assertTrue(MushafNudge.LINES.none { it.contains("নবী ﷺ") })
    }

    // ---------- ৪১, ৪২, ৪৬–৫৩. নতুন অধ্যায় ----------
    @Test fun newTopicsHonest() {
        val keys = setOf("istighfar3", "mushaf", "lottery", "janaza", "ziyarat", "kifayah", "hardship", "dawah", "akhlaq_ibadah")
        assertEquals(keys, SunnahV29.TOPICS.map { it.key }.toSet())
        SunnahV29.TOPICS.forEach { t ->
            val all = t.intro + t.sections.joinToString { s -> s.items.joinToString { it.text } }
            assertFalse(t.key, all.contains("নবী ﷺ"))
            // দুর্বল হলে সূত্র লেখা থাকতে হবে
            t.sections.flatMap { it.items }.filter { it.weak }.forEach { assertNotNull(t.key, it.ref) }
            t.counter.forEach { assertTrue(t.key, it.count > 0 && it.bn.isNotBlank()) }
            assertNotNull(Sunnah.byKey(t.key))
        }
        // দুর্বলগুলো ঠিক জায়গায় হলুদ
        fun weak(k: String) = SunnahV29.TOPICS.first { it.key == k }.sections.flatMap { it.items }.count { it.weak }
        assertEquals(1, weak("istighfar3")); assertEquals(1, weak("hardship")); assertEquals(1, weak("ziyarat"))
        assertEquals(0, weak("dawah")); assertEquals(0, weak("akhlaq_ibadah"))
        // মৃতের জন্য দোয়ার ধাপ: ফাতিহা ১ → ইখলাস ৩ → তাকাসুর ১ → দরুদ → ইস্তিগফার → দোয়া
        assertEquals(listOf(1, 3, 1, 1, 1, 1), Sunnah.byKey("ziyarat")!!.counter.map { it.count })
        // জামাতের ডাকে প্রথম কাতারের লাইন — কখনো দুর্বল বা নারীদের অংশ থেকে নয়
        (0L..30L).forEach { val it2 = SunnahV29.firstRowLine(thu.plusDays(it)); assertFalse(it2.weak); assertNotNull(it2.ref) }
        assertNotNull(SunnahV29.akhlaqLine(thu)); assertNull(SunnahV29.akhlaqLine(thu.plusDays(1)))
        // নিজের লিঙ্গের অংশ আগে
        val j = Sunnah.byKey("janaza")!!.sections
        assertTrue(Sunnah.ordered(j, 2).indexOfFirst { it.gender == 2 } < Sunnah.ordered(j, 2).indexOfFirst { it.gender == 1 })
        assertTrue(Sunnah.ordered(j, 1).indexOfFirst { it.gender == 1 } < Sunnah.ordered(j, 1).indexOfFirst { it.gender == 2 })
        // সূরার ফজিলত: নতুন সূরাগুলো
        listOf("mulk", "sajdah", "waqiah", "yasin", "rahman", "ikhlas", "kafirun", "muawwidhat").forEach { assertNotNull(it, SurahFazail.byKey(it)) }
        assertTrue(SurahFazail.byKey("waqiah")!!.proofs.all { it.weak })
        assertTrue(SurahFazail.byKey("mulk")!!.proofs.none { it.weak })
    }

    // ---------- ৪৫. ওজিফার বেলা ----------
    @Test fun wazifaSessions() {
        val w = Wazifa("a", "সবক", listOf(WazifaItem("আল্লাহ", 100)), times = listOf(LocalTime.of(6, 30), LocalTime.of(18, 30)))
        assertEquals(listOf("সকাল", "সন্ধ্যা"), Wazifas.sessionNames(w))
        val none = emptySet<String>()
        assertEquals("সকাল বাকি · সন্ধ্যা বাকি", Wazifas.status(thu, w, none))
        val morning = setOf(Wazifas.sessionKey(thu, "a", 0))
        assertEquals("সকাল ✓ · সন্ধ্যা বাকি", Wazifas.status(thu, w, morning))
        assertFalse(Wazifas.dayDone(thu, w, morning))
        assertTrue(Wazifas.dayDone(thu, w, morning + Wazifas.sessionKey(thu, "a", 1)))
        // সকাল হয়ে গেলে সকালের ডাক নেই, সন্ধ্যার আছে
        val plan = Wazifas.plan(thu, listOf(w), zone, morning)
        assertEquals(listOf(1), plan.map { it.slot })
        // বেলা বাছাই: দুপুরে সকালটা বাকি থাকলে সকাল; সকাল হয়ে গেলে সন্ধ্যা
        assertEquals(0, Wazifas.currentSession(thu, w, LocalTime.NOON, none))
        assertEquals(1, Wazifas.currentSession(thu, w, LocalTime.NOON, morning))
        assertEquals(1, Wazifas.currentSession(thu, w, LocalTime.of(19, 0), none))
        assertEquals("a#1", Wazifas.progId(w, 1))
        assertNull(Wazifas.status(thu, w.copy(times = listOf(LocalTime.of(6, 0))), none))
    }

    // ---------- ৪৩. পানি ----------
    @Test fun waterTimes() {
        val w = windows(thu)
        val s = WaterSettings(60, LocalTime.of(7, 0), LocalTime.of(22, 0))
        val t = Water.times(thu, s, w, emptyMap(), fasting = false)
        assertTrue(t.size in 12..16)
        assertTrue(t.all { !it.toLocalTime().isBefore(LocalTime.of(7, 0)) && !it.toLocalTime().isAfter(LocalTime.of(22, 0)) })
        // নামাজের শুরুর আশপাশে নয়
        w.forEach { win -> assertTrue(t.none { !it.isBefore(win.start.minusMinutes(Water.QUIET_BEFORE)) && it.isBefore(win.start.plusMinutes(Water.QUIET_AFTER)) }) }
        // রোজায় দিনের বেলা নেই
        val fast = Water.times(thu, s, w, emptyMap(), fasting = true)
        val mg = w.first { it.prayer == Prayer.MAGHRIB }.start
        assertTrue(fast.isNotEmpty() && fast.all { !it.isBefore(mg) })
        assertTrue(Water.times(thu, s.copy(everyMin = 120), w, emptyMap(), false).size < t.size)
        // রমজানে প্ল্যানারও চুপ রাখে
        val input = PlannerInput(thu.atStartOfDay(zone), mapOf(thu to w), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), quietExtras(water = s),
            hijri = mapOf(thu to HijriDay(1448, 9, 10)))
        assertTrue(Planner.plan(input).filter { it.kind == NotifKind.WATER }.all { !it.fireAt.isBefore(mg) })
    }

    // ---------- ৪৪. শবগুজারি ----------
    @Test fun shabguzari() {
        val s = TablighSettings(enabled = true, mashwaraAfter = null, talimMasjidAfter = null, talimHomeAt = LocalTime.of(21, 0),
            shabDay = DayOfWeek.THURSDAY, shabFrom = Prayer.MAGHRIB, shabPlace = "কৌতুলি")
        assertEquals("বৃহস্পতিবার মাগরিব বাদ কৌতুলি মসজিদে — শুক্রবার ইশরাক পর্যন্ত", Tabligh.shabWhen(s))
        val day = Tabligh.plan(thu, s, windows(thu), emptyMap(), zone).filter { it.kind == NotifKind.TABLIGH_SHAB }
        assertEquals(listOf(0, 1), day.map { it.slot }.sorted())
        val fri = thu.plusDays(1)
        val morning = Tabligh.plan(fri, s, windows(fri), emptyMap(), zone).filter { it.kind == NotifKind.TABLIGH_SHAB }
        assertEquals(listOf(2), morning.map { it.slot })
        assertTrue(morning.single().fireAt.isAfter(windows(fri).first { it.prayer == Prayer.FAJR }.end))
        // সে রাতে ঘরে তালিম আর রাতের খাবার/ঘুমের রুটিন চুপ, আগের দিন নয়
        fun plan(d: LocalDate) = Planner.plan(PlannerInput(d.atStartOfDay(zone), mapOf(d to windows(d), d.plusDays(1) to windows(d.plusDays(1))),
            Intensity.LIGHT, emptySet(), emptySet(), emptySet(), quietExtras(s, routine = setOf(NotifKind.DINNER, NotifKind.SLEEP_PREP))))
        val p = plan(thu).filter { it.date == thu }
        assertTrue(p.none { it.kind == NotifKind.TABLIGH_TALIM_HOME || it.kind == NotifKind.DINNER || it.kind == NotifKind.SLEEP_PREP })
        val wed = plan(thu.minusDays(1)).filter { it.date == thu.minusDays(1) }
        assertTrue(wed.any { it.kind == NotifKind.TABLIGH_TALIM_HOME } && wed.any { it.kind == NotifKind.DINNER })
    }

    // ---------- ৫১. জোড় ও ইজতেমা ----------
    @Test fun jorEvents() {
        val ij = JorEvent("x", JorKind.IJTEMA, thu.plusDays(7), Prayer.FAJR, place = "টঙ্গী")
        val jor = JorEvent("y", JorKind.QUARTERLY, thu.plusDays(1), Prayer.ASR)
        val s = TablighSettings(enabled = true, mashwaraAfter = null, talimMasjidAfter = null, talimHomeAt = null, jors = listOf(jor, ij))
        assertEquals(3, ij.days); assertEquals(thu.plusDays(9), ij.end); assertEquals("বিশ্ব ইজতেমা", ij.title)
        assertEquals(listOf(jor, ij), Tabligh.decodeJors(Tabligh.encodeJors(s.jors)))
        fun slots(d: LocalDate) = Tabligh.plan(d, s, windows(d), emptyMap(), zone).filter { it.kind == NotifKind.TABLIGH_JOR }.map { it.slot }.sorted()
        assertEquals(listOf(1, 3), slots(thu))                  // জোড়ের আগের দিন (০×৩+১), ইজতেমার এক সপ্তাহ আগে (১×৩+০)
        assertEquals(listOf(2), slots(thu.plusDays(1)))         // জোড়ের দিন রওনা
        assertEquals(listOf(5), slots(thu.plusDays(7)))         // ইজতেমার দিন
        assertEquals(jor, Tabligh.nextJor(s, thu))
        assertEquals("আগামীকাল", Tabligh.jorCountdown(jor, thu))
        assertEquals("আর ৭ দিন", Tabligh.jorCountdown(ij, thu))
        assertEquals("চলছে — দিন ২", Tabligh.jorCountdown(ij, thu.plusDays(8)))
        assertNotNull(Tabligh.inJor(s, thu.plusDays(9))); assertNull(Tabligh.inJor(s, thu.plusDays(10)))
        // জোড়ের দিনে ব্যায়াম/অফিসের ডাক চুপ
        val d = thu.plusDays(8)
        val work = WorkSchedule(enabled = true, days = DayOfWeek.entries.toSet())
        val ex = ExtraReminders(null, azkar = false, muhasabaAt = null, jumuah = false, weekly = false, work = WorkReminders(), workSchedule = work, tabligh = s)
        val plan = Planner.plan(PlannerInput(d.atStartOfDay(zone), mapOf(d to windows(d)), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ex))
        assertTrue(plan.none { it.kind == NotifKind.WORK_LEAVE })
    }

    // ---------- ৩৮, ৪১, ৪৯. নতুন ডাক ----------
    @Test fun extraCalls() {
        val w = windows(thu)
        val ex = ExtraReminders(null, azkar = false, muhasabaAt = null, jumuah = false, weekly = false,
            istighfar3 = true, surahNight = setOf(0, 1), hardshipAt = LocalTime.of(21, 0))
        val p = V29.plan(thu, w, PlannerInput(thu.atStartOfDay(zone), mapOf(thu to w), Intensity.LIGHT, emptySet(), emptySet(), emptySet(), ex))
        val ist = p.filter { it.kind == NotifKind.ISTIGHFAR_3 }
        assertEquals(2, ist.size)
        val fajr = w.first { it.prayer == Prayer.FAJR }; val asr = w.first { it.prayer == Prayer.ASR }
        assertTrue(ist[0].fireAt.isAfter(fajr.start) && ist[0].fireAt.isBefore(fajr.end))
        assertTrue(ist[1].fireAt.isAfter(asr.start) && ist[1].fireAt.isBefore(asr.end))
        val night = p.filter { it.kind == NotifKind.SURAH_NIGHT }.associateBy { it.slot }
        assertTrue(night.getValue(0).fireAt.isAfter(w.first { it.prayer == Prayer.ISHA }.start))
        assertTrue(night.getValue(1).fireAt.isAfter(w.first { it.prayer == Prayer.MAGHRIB }.start))
        assertEquals(1, p.count { it.kind == NotifKind.HARDSHIP })
        // নোটিফিকেশনের আইডি একে অপরের সাথে মেলে না, আর ক্রম ১০০-র নিচে
        assertTrue(NotifKind.entries.last().ordinal < 100)
        val ids = (0..17).map { PlannedNotif(thu, null, NotifKind.WATER, fajr.start, slot = it).id } +
            (0..17).map { PlannedNotif(thu, null, NotifKind.TABLIGH_JOR, fajr.start, slot = it).id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it > 0 })
    }
}
