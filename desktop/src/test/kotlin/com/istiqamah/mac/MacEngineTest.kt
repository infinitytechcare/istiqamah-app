package com.istiqamah.mac

import com.istiqamah.app.core.Gender
import com.istiqamah.app.core.LogEvent
import com.istiqamah.app.core.NotifKind
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.PrayerStatus
import com.istiqamah.app.core.SyncLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class MacEngineTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val day = LocalDate.of(2026, 11, 22) // রবিবার — অফিসের দিন
    private val men = MacSettings(gender = Gender.MALE)

    @Test fun windowsCoverYesterdayTodayTomorrow() {
        val ws = MacEngine.windowsByDate(men, day, zone)
        assertEquals(listOf(day.minusDays(1), day, day.plusDays(1)), ws.keys.sorted())
        // ইশা ইসলামি মধ্যরাতে শেষ (মাগরিব থেকে ফজরের অর্ধেক) — রাত ১১টায় চলমান, রাত ১টায় নয়
        assertEquals(Prayer.ISHA, MacEngine.current(ws, day.minusDays(1).atTime(23, 0).atZone(zone))?.prayer)
        assertNull(MacEngine.current(ws, day.atTime(1, 0).atZone(zone)))
        assertEquals(Prayer.FAJR, MacEngine.current(ws, day.atTime(5, 15).atZone(zone))?.prayer)
    }

    @Test fun officeDhuhrJamaatOnWorkday() {
        val ws = MacEngine.windowsByDate(men, day, zone)
        val j = MacEngine.jamaat(men, ws)[day to Prayer.DHUHR]!!
        assertEquals(LocalTime.of(13, 15), j.at.toLocalTime())
        assertTrue(j.office)
        // শুক্রবারে অফিস নেই — মসজিদের ১:৩০
        val fri = LocalDate.of(2026, 11, 27)
        val wf = MacEngine.windowsByDate(men, fri, zone)
        assertEquals(LocalTime.of(13, 30), MacEngine.jamaat(men, wf)[fri to Prayer.DHUHR]!!.at.toLocalTime())
    }

    @Test fun planOnlyPrayerCallsAndSkipsLogged() {
        val now = day.atTime(12, 0).atZone(zone)
        val plan = MacEngine.plan(men, now, emptySet())
        assertTrue(plan.isNotEmpty() && plan.all { it.kind.isPrayer && it.prayer != null })
        val dhuhrN1 = plan.first { it.date == day && it.prayer == Prayer.DHUHR && it.kind == NotifKind.N1_INVITE }
        assertEquals(LocalTime.of(13, 10), dhuhrN1.fireAt.toLocalTime()) // অফিস জামাত ১:১৫ − ৫ মিনিট (v1.5: অফিসের জামাতে কম আগে)
        val after = MacEngine.plan(men, now, setOf(day to Prayer.DHUHR))
        assertTrue(after.none { it.date == day && it.prayer == Prayer.DHUHR })
    }

    @Test fun dueSkipsStaleAndKeepsLatestPerPrayer() {
        val from = day.atTime(13, 5).atZone(zone)
        val to = day.atTime(13, 11).atZone(zone)
        val d = MacEngine.due(men, from, to, emptySet())
        assertEquals(1, d.size)
        assertEquals(NotifKind.N1_INVITE, d.single().kind)
        // ঘুম থেকে অনেক পরে জাগলে (২ ঘণ্টা) পুরনো ডাক আসে না
        val late = MacEngine.due(men, day.atTime(12, 0).atZone(zone), day.atTime(14, 30).atZone(zone), emptySet())
        assertTrue(late.all { Duration.between(it.fireAt, day.atTime(14, 30).atZone(zone)).toMinutes() <= MacEngine.STALE_MIN })
    }

    @Test fun alertStyles() {
        assertEquals(MacAlert.FULLSCREEN, MacEngine.alertFor(men, NotifKind.N3_LAST_CALL))
        assertEquals(MacAlert.CALL, MacEngine.alertFor(men, NotifKind.N1_INVITE))
        assertEquals(MacAlert.BANNER, MacEngine.alertFor(men, NotifKind.N1_LOSS))
        assertEquals(MacAlert.CALL, MacEngine.alertFor(men.copy(fullScreenLast = false), NotifKind.N3_LAST_CALL))
        assertEquals(MacAlert.BANNER, MacEngine.alertFor(men.copy(fullScreenLast = false, callWindow = false), NotifKind.N3_LAST_CALL))
    }

    @Test fun reminderTextUsesJamaat() {
        val now = day.atTime(12, 0).atZone(zone)
        val ws = MacEngine.windowsByDate(men, day, zone)
        val n = MacEngine.plan(men, now, emptySet()).first { it.prayer == Prayer.DHUHR && it.kind == NotifKind.N1_INVITE }
        val r = MacEngine.reminder(men, n, ws, MacEngine.jamaat(men, ws))
        assertTrue(r.title, r.title.contains("জামাত") && r.title.contains("অফিসে"))
        val women = MacSettings(gender = Gender.FEMALE)
        val nw = MacEngine.plan(women, now, emptySet()).first { it.prayer == Prayer.DHUHR && it.kind == NotifKind.N1_INVITE }
        assertTrue(MacEngine.reminder(women, nw, ws, emptyMap()).title.contains("সময় হয়েছে"))
    }

    @Test fun countdownAndSummary() {
        assertEquals("২৩ মিনিট", MacEngine.countdown(Duration.ofMinutes(23)))
        assertEquals("১ ঘণ্টা ৫ মিনিট", MacEngine.countdown(Duration.ofMinutes(65)))
        assertEquals("২ ঘণ্টা", MacEngine.countdown(Duration.ofMinutes(120)))
        val ws = MacEngine.windowsByDate(men, day, zone)
        val asrTime = ws.getValue(day).first { it.prayer == Prayer.ASR }.start
        assertTrue(MacEngine.summary(ws, asrTime.plusMinutes(5), emptySet()).startsWith("আসর চলছে"))
        assertTrue(MacEngine.summary(ws, asrTime.plusMinutes(5), setOf(day to Prayer.ASR)).startsWith("পরের: মাগরিব"))
    }

    @Test fun syncLogLatestWinsAndMergeIsStable() {
        val a = LogEvent(day, Prayer.FAJR, PrayerStatus.ALONE, 1000, "mac")
        val b = LogEvent(day, Prayer.FAJR, PrayerStatus.JAMAAH, 2000, "phone")
        val del = LogEvent(day, Prayer.ASR, null, 3000, "phone")
        val asr = LogEvent(day, Prayer.ASR, PrayerStatus.QAZA, 2500, "mac")
        val logs = SyncLog.dayLogs(listOf(b, a, asr, del))
        assertEquals(PrayerStatus.JAMAAH, logs.getValue(day).status(Prayer.FAJR))
        assertNull(logs.getValue(day).status(Prayer.ASR)) // মুছে ফেলাটা পরে — চিহ্ন ফিরে আসে না
        val m1 = SyncLog.merge(listOf(a, asr), listOf(b, del, a))
        val m2 = SyncLog.merge(listOf(b, del), listOf(asr, a))
        assertEquals(m1, m2)
        assertEquals(4, m1.size)
        assertEquals(m1, SyncLog.merge(m1, m1))
        assertEquals(2, SyncLog.compact(m1).size)
        // একই মুহূর্তে দুই যন্ত্র: স্থির নিয়ম (নামের ক্রম) — দুই দিকেই একই ফল
        val x = LogEvent(day, Prayer.ISHA, PrayerStatus.ALONE, 5000, "mac")
        val y = LogEvent(day, Prayer.ISHA, PrayerStatus.JAMAAH, 5000, "phone")
        assertEquals(SyncLog.latest(listOf(x, y)), SyncLog.latest(listOf(y, x)))
    }

    @Test fun pauseOnlyForWomen() {
        val now = day.atTime(12, 0).atZone(zone)
        val w = MacSettings(gender = Gender.FEMALE, pausedFrom = day)
        assertTrue(MacEngine.plan(w, now, emptySet()).none { it.date == day })
        // পুরুষের ক্ষেত্রে ভুলে থাকা বিরতি কিছু বন্ধ করে না
        assertTrue(MacEngine.plan(men.copy(pausedFrom = day), now, emptySet()).any { it.date == day })
        assertTrue(MacEngine.CITIES.any { it.bn == "ব্রাহ্মণবাড়িয়া" } && MacEngine.CITIES.size == 64)
    }

    @Test fun contentRespectsGenderAndGainLoss() {
        fun item(id: String, vararg tags: String) = com.istiqamah.app.core.ContentItem(
            id = id, tags = tags.toList(), type = "hadith", refBn = "", surah = null, ayahFrom = null, ayahTo = null,
            arabic = "", bn = "", bnSource = "", shortBn = "", tone = "", pairWith = null, grading = null, reviewedBy = null, link = null)
        val gainT = com.istiqamah.app.core.ContentPicker.tagsFor(com.istiqamah.app.core.Amal.SALAH, Prayer.ASR, gain = true)
        val lossT = com.istiqamah.app.core.ContentPicker.tagsFor(com.istiqamah.app.core.Amal.SALAH, Prayer.ASR, gain = false)
        val items = listOf(item("g_men", gainT.first(), "men"), item("g", gainT.first()), item("l", lossT.first()))
        val forWoman = MacEngine.pickContent(items, NotifKind.N1_INVITE, Prayer.ASR, Gender.FEMALE, emptyMap(), day)
        assertTrue(forWoman?.id == "g")
        assertEquals("l", MacEngine.pickContent(items, NotifKind.N3_LAST_CALL, Prayer.ASR, Gender.MALE, emptyMap(), day)?.id)
    }

    @Test fun strongIsFullScreenFromStartAndRepeats() {
        val strong = men.copy(intensity = com.istiqamah.app.core.Intensity.STRONG)
        assertEquals(MacAlert.FULLSCREEN, MacEngine.alertFor(strong, NotifKind.N1_INVITE))
        assertEquals(MacAlert.FULLSCREEN, MacEngine.alertFor(strong, NotifKind.STRONG_CALL))
        // মাঝারিতে শেষ সতর্কতা পুরো পর্দা, শুরু কোণের জানালা
        assertEquals(MacAlert.CALL, MacEngine.alertFor(men, NotifKind.N1_INVITE))
        val ws = MacEngine.windowsByDate(strong, day, zone)
        val asr = ws.getValue(day).first { it.prayer == Prayer.ASR }
        val jam = MacEngine.jamaat(strong, ws).getValue(day to Prayer.ASR).at
        val plan = MacEngine.plan(strong, asr.start.minusMinutes(1), emptySet())
        // আসরে জামাতের ৫ মিনিট আগে প্রথম ডাক
        assertEquals(jam.minusMinutes(5), plan.first { it.prayer == Prayer.ASR && it.kind == NotifKind.N1_INVITE }.fireAt)
        val first = plan.first { it.prayer == Prayer.ASR && it.kind == NotifKind.STRONG_CALL }
        // "এখনই যাচ্ছি" — ১২ মিনিট চুপ
        val quiet = first.fireAt.plusMinutes(12)
        val after = MacEngine.plan(strong, first.fireAt.minusMinutes(1), emptySet(), mapOf((day to Prayer.ASR) to quiet))
            .first { it.prayer == Prayer.ASR && it.kind == NotifKind.STRONG_CALL }
        assertTrue(after.fireAt.isAfter(quiet))
    }

    @Test fun standReminderRules() {
        val at = day.atTime(15, 0).atZone(zone)
        assertTrue(MacEngine.standDue(men, at.minusMinutes(61), at, idleSec = 10, nearPrayer = false))
        assertTrue(!MacEngine.standDue(men, at.minusMinutes(40), at, 10, false))     // এক ঘণ্টা হয়নি
        assertTrue(!MacEngine.standDue(men, at.minusMinutes(61), at, 200, false))    // কাজে নেই
        assertTrue(!MacEngine.standDue(men, at.minusMinutes(61), at, 10, true))      // নামাজের ডাকের কাছে
        assertTrue(!MacEngine.standDue(men.copy(standHourly = false), at.minusMinutes(61), at, 10, false))
        val night = day.atTime(23, 0).atZone(zone)
        assertTrue(!MacEngine.standDue(men, night.minusHours(2), night, 10, false))  // রাতে নয়
        val ws = MacEngine.windowsByDate(men, day, zone)
        val asr = ws.getValue(day).first { it.prayer == Prayer.ASR }.start
        val jam = MacEngine.jamaat(men, ws).getValue(day to Prayer.ASR).at
        assertTrue(MacEngine.nearPrayerCall(men, jam.minusMinutes(5), emptySet()))
        assertTrue(!MacEngine.nearPrayerCall(men, asr.minusHours(1), emptySet()))
    }

    @Test fun roleAndActiveRouting() {
        val work = com.istiqamah.app.core.WorkSchedule(enabled = true, days = setOf(java.time.DayOfWeek.SUNDAY), start = LocalTime.of(9, 30), end = LocalTime.of(18, 0))
        val office = men.copy(work = work, role = MacRole.OFFICE)
        val home = men.copy(work = work, role = MacRole.HOME)
        val noon = day.atTime(13, 0).atZone(zone)
        val night = day.atTime(20, 0).atZone(zone)
        val early = day.atTime(8, 45).atZone(zone)
        assertTrue(MacEngine.roleAllows(office, noon) && MacEngine.roleAllows(office, early))
        assertTrue(!MacEngine.roleAllows(office, night) && MacEngine.roleAllows(home, night))
        assertTrue(!MacEngine.roleAllows(home, noon))
        // "আজ ঘরে" — অফিসের ম্যাক চুপ, বাসার ম্যাক ডাকে
        assertTrue(!MacEngine.roleAllows(office.copy(homeDays = setOf(day)), noon))
        assertTrue(MacEngine.roleAllows(home.copy(homeDays = setOf(day)), noon))
        // ছুটির দিন (সোমবার নয় এখানে, শনিবার) — অফিসের ম্যাক চুপ
        assertTrue(!MacEngine.roleAllows(office, day.minusDays(1).atTime(13, 0).atZone(zone)))
        // অফিসের সময়সূচি না থাকলে সব ম্যাকই ডাকে
        assertTrue(MacEngine.roleAllows(men.copy(role = MacRole.OFFICE, work = work.copy(enabled = false)), night))

        val ms = noon.toInstant().toEpochMilli()
        val freshPhone = ms - 60_000
        // ফোন যুক্ত, কেউ ম্যাকে কাজ করছেন — ম্যাকে ডাক; দূরে থাকলে ফোনের দায়িত্ব
        assertTrue(MacEngine.shouldAlert(office, noon, idleSec = 10, phoneSyncAt = freshPhone))
        assertTrue(!MacEngine.shouldAlert(office, noon, idleSec = 600, phoneSyncAt = freshPhone))
        // ফোন অনেক দিন যুক্ত হয়নি বা জোড়াই নেই — ম্যাকই ডাকবে
        assertTrue(MacEngine.shouldAlert(office, noon, idleSec = 600, phoneSyncAt = 0))
        assertTrue(MacEngine.shouldAlert(office, noon, idleSec = 600, phoneSyncAt = ms - MacEngine.PHONE_FRESH_MS - 1))
        // ভাগাভাগি বন্ধ থাকলে আগের মতো দুই জায়গাতেই
        assertTrue(MacEngine.shouldAlert(office.copy(route = false), noon, idleSec = 600, phoneSyncAt = freshPhone))
        // অফিসে থাকলে বাসার ম্যাক কখনো নয়
        assertTrue(!MacEngine.shouldAlert(home, noon, idleSec = 0, phoneSyncAt = 0))
        assertTrue(MacEngine.activeForPhone(office, noon, 5) && !MacEngine.activeForPhone(office, noon, 500) && !MacEngine.activeForPhone(home, noon, 5))
    }

    // ---------- v1.5: পানি ----------
    @Test fun waterOnMacMatchesPhone() {
        val s = men.copy(water = com.istiqamah.app.core.WaterSettings())
        val ws = MacEngine.windowsByDate(s, day, zone)
        val jam = MacEngine.jamaat(s, ws)
        val times = MacEngine.waterTimes(s, day, ws, jam)
        // ফোনের হিসাবের সাথে হুবহু এক
        assertEquals(com.istiqamah.app.core.Water.times(day, s.water!!, ws[day]!!, jam, false), times)
        assertTrue(times.size in 10..16)
        val t = times[2]
        assertEquals(t, MacEngine.waterDue(s, t.minusSeconds(30), t.plusSeconds(5), ws, jam))
        assertNull(MacEngine.waterDue(s.copy(waterHere = false), t.minusSeconds(30), t.plusSeconds(5), ws, jam))
        assertNull(MacEngine.waterDue(men, t.minusSeconds(30), t.plusSeconds(5), ws, jam))
        // ২০ মিনিটের বেশি পুরনো ডাক আর নয় (ম্যাক ঘুম থেকে উঠলে একগাদা নয়)
        assertNull(MacEngine.waterDue(s, t.minusHours(3), t.plusMinutes(25), ws, jam)?.takeIf { it == t })
        // রোজার দিনে মাগরিবের আগে নয়
        val fast = s.copy(fastDay = day)
        val mg = ws[day]!!.first { it.prayer == Prayer.MAGHRIB }.start
        assertTrue(MacEngine.waterTimes(fast, day, ws, jam).all { !it.isBefore(mg) })
        // ফোনকে জানানো: কাজে থাকলে ম্যাকেই
        assertTrue(MacEngine.waterForPhone(s, t, 10) && !MacEngine.waterForPhone(s, t, 600) && !MacEngine.waterForPhone(men, t, 10))
    }

    @Test fun glassesMergeBothWays() {
        val today = LocalDate.now()
        val phone = com.istiqamah.app.sync.SyncedSettings("ঢাকা", 23.8, 90.4, men.method, men.madhab, men.adjust, Gender.MALE, men.intensity,
            men.jamaat, men.work, null, water = com.istiqamah.app.core.WaterSettings(90), glasses = today to 5)
        val mac = men.copy(glassDay = today, glassN = 3).withPhone(phone)
        assertEquals(5, MacEngine.glassesToday(mac, today))
        assertEquals(90, mac.water?.everyMin)
        val mac2 = men.copy(glassDay = today, glassN = 7).withPhone(phone)
        assertEquals(7, MacEngine.glassesToday(mac2, today))
        // পুরনো দিনের হিসাব আজকে গোনা হয় না
        assertEquals(0, MacEngine.glassesToday(men.copy(glassDay = today.minusDays(1), glassN = 4), today))
        // সংরক্ষণ
        val back = MacStore.parseSettings(MacStore.settingsJson(mac))
        assertEquals(mac.water, back.water); assertEquals(5, back.glassN)
    }
}
