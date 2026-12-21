package com.istiqamah.app.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

// =====================================================================
// v0.29: পানি পানের ডাক, ফজর-আসরের ইস্তিগফার, রাতের সূরা, বিপদের আমল,
// শবগুজারি/জোড়ের রাতে বাড়ির রুটিন চুপ।
// =====================================================================

/** পানি পান — কত মিনিট পরপর, কখন থেকে কখন পর্যন্ত (জাগ্রত সময়) */
data class WaterSettings(
    val everyMin: Int = 60,
    val from: LocalTime = LocalTime.of(7, 0),
    val to: LocalTime = LocalTime.of(22, 0),
)

object Water {
    val INTERVALS = listOf(60, 90, 120)
    const val MAX_PER_DAY = 18
    /** নামাজের জামাত/ওয়াক্তের আগে-পরে কত মিনিট চুপ */
    const val QUIET_BEFORE = 15L
    const val QUIET_AFTER = 20L

    const val TEXT = "এক গ্লাস পানি — বসে, বিসমিল্লাহ বলে, তিন নিঃশ্বাসে; শেষে আলহামদুলিল্লাহ।"
    val PROOFS = listOf(
        Dhikr.Proof("নবী করিম ﷺ পান করার সময় তিনবার নিঃশ্বাস নিতেন (পাত্রের বাইরে)।", "সহিহ মুসলিম ২০২৮"),
        Dhikr.Proof("দাঁড়িয়ে পান করতে নিষেধ করেছেন।", "সহিহ মুসলিম ২০২৪"),
        Dhikr.Proof("বান্দা খেয়ে আল্লাহর প্রশংসা করে, পান করে আল্লাহর প্রশংসা করে — আল্লাহ তাতে সন্তুষ্ট হন।", "সহিহ মুসলিম ২৭৩৪"),
    )
    const val DOCTOR = "কিডনি বা হার্টের রোগ থাকলে, বা ডাক্তার পানি মেপে খেতে বললে — এই ডাক চালুর আগে ডাক্তারের পরামর্শ নিন।"

    /**
     * দিনের ডাকের সময় — জাগ্রত সময়ের মধ্যে, নামাজের সময় বাদ দিয়ে;
     * রোজার দিনে সাহরি থেকে ইফতার পর্যন্ত কোনো ডাক নেই।
     */
    fun times(
        date: LocalDate, s: WaterSettings, windows: List<PrayerWindow>,
        jamaat: Map<Pair<LocalDate, Prayer>, JamaatTime>, fasting: Boolean,
    ): List<ZonedDateTime> {
        if (windows.isEmpty()) return emptyList()
        val zone = windows.first().start.zone
        val every = s.everyMin.coerceIn(30, 240).toLong()
        val w = windows.associateBy { it.prayer }
        val quiet = windows.map { win ->
            val c = jamaat[date to win.prayer]?.at ?: win.start
            c.minusMinutes(QUIET_BEFORE) to c.plusMinutes(QUIET_AFTER)
        }
        val fastFrom = w[Prayer.FAJR]?.start
        val fastTo = w[Prayer.MAGHRIB]?.start
        val end = date.atTime(s.to).atZone(zone)
        val out = ArrayList<ZonedDateTime>()
        var t = date.atTime(s.from).atZone(zone)
        while (!t.isAfter(end) && out.size < MAX_PER_DAY) {
            var at = t
            // নামাজের মাঝে পড়লে নামাজের পরে সরিয়ে দেওয়া (পরের ডাকের আগে পর্যন্ত)
            quiet.firstOrNull { (a, b) -> !at.isBefore(a) && at.isBefore(b) }?.let { (_, b) -> at = b }
            val inFast = fasting && fastFrom != null && fastTo != null && !at.isBefore(fastFrom) && at.isBefore(fastTo)
            if (!inFast && !at.isAfter(end) && at.isBefore(t.plusMinutes(every)) && (out.isEmpty() || at.isAfter(out.last().plusMinutes(20)))) out += at
            t = t.plusMinutes(every)
        }
        return out
    }

    fun glassKey(d: LocalDate) = d.toString()
}

object V29 {
    /** রাতের সূরা: ০ = মুলক (ইশার পর), ১ = ওয়াকিয়া (মাগরিবের পর) */
    val NIGHT_SURAH = listOf(67, 56)
    val NIGHT_FAZL_KEY = listOf("mulk", "waqiah")

    /** নামাজের পরের ডাক — জামাত থাকলে জামাতের পরে, নইলে ওয়াক্ত শুরুর পরে */
    fun afterPrayer(date: LocalDate, p: Prayer, w: Map<Prayer, PrayerWindow>, jamaat: Map<Pair<LocalDate, Prayer>, JamaatTime>, jamaatAfter: Long, startAfter: Long): ZonedDateTime? {
        val win = w[p] ?: return null
        val at = jamaat[date to p]?.at?.plusMinutes(jamaatAfter) ?: win.start.plusMinutes(startAfter)
        return if (at.isBefore(win.end)) at else win.end.minusMinutes(10)
    }

    fun plan(date: LocalDate, windows: List<PrayerWindow>, input: PlannerInput): List<PlannedNotif> {
        val ex = input.extras
        val w = windows.associateBy { it.prayer }
        val zone = windows.first().start.zone
        val out = ArrayList<PlannedNotif>()
        // ফজর ও আসরের পর তিনবার ইস্তিগফার
        if (ex.istighfar3) {
            afterPrayer(date, Prayer.FAJR, w, input.jamaat, 12, 20)?.let { out += PlannedNotif(date, null, NotifKind.ISTIGHFAR_3, it, slot = 0) }
            afterPrayer(date, Prayer.ASR, w, input.jamaat, 12, 20)?.let { out += PlannedNotif(date, null, NotifKind.ISTIGHFAR_3, it, slot = 1) }
        }
        // রাতের সূরা
        if (0 in ex.surahNight) afterPrayer(date, Prayer.ISHA, w, input.jamaat, 20, 40)?.let { out += PlannedNotif(date, null, NotifKind.SURAH_NIGHT, it, slot = 0) }
        if (1 in ex.surahNight) afterPrayer(date, Prayer.MAGHRIB, w, input.jamaat, 20, 30)?.let { out += PlannedNotif(date, null, NotifKind.SURAH_NIGHT, it, slot = 1) }
        // পানি
        ex.water?.let { s ->
            val fasting = input.hijri[date]?.isRamadan == true || date in input.fastLogged
            Water.times(date, s, windows, input.jamaat, fasting).forEachIndexed { i, t -> out += PlannedNotif(date, null, NotifKind.WATER, t, slot = i) }
        }
        // বিপদের আমল — চালু থাকা পর্যন্ত দিনে একবার
        ex.hardshipAt?.let { out += PlannedNotif(date, null, NotifKind.HARDSHIP, date.atTime(it).atZone(zone)) }
        return out
    }

    /** শবগুজারি/জোড়ের সময় যে ডাকগুলো চুপ — বাড়ির রুটিন */
    val HOME_KINDS: Set<NotifKind> get() = NotifKind.ROUTINE.toSet() + setOf(
        NotifKind.TABLIGH_TALIM_HOME, NotifKind.FAMILY_HALAQA, NotifKind.KIN_DAY,
        NotifKind.FIT_TIME, NotifKind.FIT_WALK, NotifKind.WATER,
        NotifKind.GAS_BEFORE, NotifKind.GAS_START, NotifKind.GAS_END_SOON,
        NotifKind.WORK_LEAVE, NotifKind.WORK_START, NotifKind.WORK_END,
    )

    /** শবগুজারির রাত (শুরু থেকে পরদিন ইশরাক) আর জোড়ের দিনগুলো */
    fun awaySpans(input: PlannerInput): List<Pair<ZonedDateTime, ZonedDateTime>> {
        val s = input.extras.tabligh ?: return emptyList()
        if (!s.enabled) return emptyList()
        val out = ArrayList<Pair<ZonedDateTime, ZonedDateTime>>()
        val dates = input.windowsByDate.keys.sorted()
        dates.forEach { d ->
            val today = input.windowsByDate[d].orEmpty().associateBy { it.prayer }
            if (Tabligh.isShabDay(s, d)) {
                Tabligh.shabSpan(d, s, today, input.windowsByDate[d.plusDays(1)]?.associateBy { it.prayer }, input.jamaat, input.extras.ishraqMin)?.let { out += it }
            }
            // আগের দিনের শবগুজারি আজ সকালে শেষ হয়
            if (Tabligh.isShabDay(s, d.minusDays(1))) today[Prayer.FAJR]?.let { f ->
                out += f.start.minusHours(6) to f.end.plusMinutes(input.extras.ishraqMin.toLong() + 10)
            }
            Tabligh.inJor(s, d)?.let { e ->
                val z = today[Prayer.FAJR]?.start?.zone ?: return@let
                val from = if (d == e.start) today[e.from]?.let { input.jamaat[d to e.from]?.at ?: it.start }?.minusMinutes(Tabligh.JOR_LEAVE_BEFORE_MIN) ?: d.atStartOfDay(z) else d.atStartOfDay(z)
                out += from to d.plusDays(1).atStartOfDay(z)
            }
        }
        return out
    }

    fun quietFilter(list: List<PlannedNotif>, input: PlannerInput): List<PlannedNotif> {
        val spans = awaySpans(input)
        if (spans.isEmpty()) return list
        val home = HOME_KINDS
        return list.filter { p -> p.prayer != null || p.kind !in home || spans.none { (a, b) -> !p.fireAt.isBefore(a) && p.fireAt.isBefore(b) } }
    }
}
