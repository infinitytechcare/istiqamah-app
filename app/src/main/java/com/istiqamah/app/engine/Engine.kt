package com.istiqamah.app.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.istiqamah.app.core.Azkar
import com.istiqamah.app.core.AzkarSet
import com.istiqamah.app.core.ContentItem
import com.istiqamah.app.core.ContentPicker
import com.istiqamah.app.core.DayLog
import com.istiqamah.app.core.Habit
import com.istiqamah.app.core.NotifKind
import com.istiqamah.app.core.PlannedNotif
import com.istiqamah.app.core.Planner
import com.istiqamah.app.core.PlannerInput
import com.istiqamah.app.core.Intensity
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.PrayerStatus
import com.istiqamah.app.core.PrayerTimesCalculator
import com.istiqamah.app.core.PrayerWindow
import com.istiqamah.app.core.DayOverride
import com.istiqamah.app.core.Situation
import com.istiqamah.app.core.FastStatus
import com.istiqamah.app.core.QuranProgress
import com.istiqamah.app.data.QuranData
import com.istiqamah.app.core.Gender
import com.istiqamah.app.core.Jamaat
import com.istiqamah.app.core.JamaatTime
import com.istiqamah.app.data.AzkarRepo
import com.istiqamah.app.data.ContentRepo
import com.istiqamah.app.data.LogStore
import com.istiqamah.app.data.Prefs
import com.istiqamah.app.notify.AlarmReceiver
import com.istiqamah.app.notify.Notifier
import com.istiqamah.app.notify.PrayerWidget
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * অ্যাপের কেন্দ্র: নামাজের সময়, লগ, ধাপ আর অ্যালার্ম শিডিউল — UI ও রিসিভার দুজনেই এটা ব্যবহার করে।
 */
object Engine {
    private const val TAG = "Istiqamah"
    const val ACTION_ALARM = "com.istiqamah.app.ALARM"
    const val EXTRA_KIND = "kind"
    const val EXTRA_PRAYER = "prayer"
    const val EXTRA_DATE = "date"

    const val EXTRA_TEST = "test"
    /** v0.20: একই দিনে একই ধরনের কয়েকটা ডাকের কোনটা (ওজিফা…) */
    const val EXTRA_SLOT = "slot"

    private const val RC_RESCHEDULE = 1
    private const val RC_TEST = 2
    /** স্নুজের requestCode — মূল আইডির সাথে না মেলার জন্য অফসেট */
    const val SNOOZE_OFFSET = 20_000_000

    fun zone(ctx: Context): ZoneId = Prefs(ctx).location?.zone ?: ZoneId.systemDefault()
    fun now(ctx: Context): ZonedDateTime = ZonedDateTime.now(zone(ctx))
    fun today(ctx: Context): LocalDate = now(ctx).toLocalDate()

    /** একটা তারিখের ৫ ওয়াক্তের সময়সীমা; লোকেশন সেট না থাকলে null */
    fun windows(ctx: Context, date: LocalDate): List<PrayerWindow>? {
        val prefs = Prefs(ctx)
        val loc = prefs.location ?: return null
        val s = prefs.prayerSettings
        return PrayerTimesCalculator.windows(
            PrayerTimesCalculator.compute(date, loc, s),
            PrayerTimesCalculator.compute(date.plusDays(1), loc, s),
        )
    }

    fun logs(ctx: Context, from: LocalDate, to: LocalDate): Map<LocalDate, DayLog> = LogStore.get(ctx).range(from, to)

    /** ইউজার একটা ওয়াক্ত লগ করলেন (অ্যাপ বা নোটিফিকেশন থেকে) */
    fun checkIn(ctx: Context, date: LocalDate, prayer: Prayer, status: PrayerStatus?, sync: Boolean = true) {
        val store = LogStore.get(ctx)
        val old = store.day(date).status(prayer)
        store.setStatus(date, prayer, status)
        // কাযার হিসাব: "পড়িনি" দিলে এক বাড়ে; পরে কাযা/পড়া দিলে এক কমে
        val delta = (if (status == PrayerStatus.MISSED) 1 else 0) - (if (old == PrayerStatus.MISSED) 1 else 0)
        if (delta != 0) store.setQaza(prayer, store.qaza(prayer) + delta)
        Notifier.cancelFor(ctx, date, prayer)
        cancelSnooze(ctx, date, prayer)
        reschedule(ctx)
        cancelPoll(ctx, prayer)
        // v0.19: নামাজের পর দুই মিনিটের তাসবিহ — শুধু আজকের, সময়মতো পড়া নামাজে
        // (পরে পেছনের ওয়াক্তে চিহ্ন দিলে নয় — শুধু চলমান ওয়াক্তে)
        if (status != null && status.prayed && status.onTime && date == today(ctx) &&
            windows(ctx, date)?.firstOrNull { it.prayer == prayer }?.contains(now(ctx)) == true
        ) Notifier.afterPrayerDhikr(ctx, date, prayer)
        // v0.14: ম্যাক জোড়া থাকলে সাথে সাথে জানিয়ে দিই — ম্যাকে আর ডাক বাজবে না
        // (নোটিফিকেশনের বোতাম থেকে হলে রিসিভার নিজেই অপেক্ষা করে সিঙ্ক করে — [sync] = false)
        if (sync) PhoneSync.syncAsync(ctx)
    }

    /** v0.31: একসাথে অনেক দিনের এক ওয়াক্ত — শুধু ফাঁকা দিনে; শেষে একবার রিশিডিউল আর সিঙ্ক */
    fun bulkCheckIn(ctx: Context, prayer: Prayer, status: PrayerStatus, days: List<LocalDate>): Int {
        val store = LogStore.get(ctx)
        var n = 0
        var missed = 0
        days.forEach { d ->
            if (store.day(d).status(prayer) == null) {
                store.setStatus(d, prayer, status); n++
                if (status == PrayerStatus.MISSED) missed++
                Notifier.cancelFor(ctx, d, prayer)
            }
        }
        if (missed > 0) store.setQaza(prayer, store.qaza(prayer) + missed)
        if (n > 0) { reschedule(ctx); PhoneSync.syncAsync(ctx) }
        return n
    }

    /**
     * নোটিফিকেশন/পুরো পর্দার বোতাম থেকে চিহ্ন — একই থ্রেডে অপেক্ষা করে ম্যাককে জানাই।
     * (পেছনের সিঙ্ক থ্রেড অনেক সময় মাঝপথে বন্ধ হয়ে যেত, তাই ফোনে দিলেও ম্যাকের ডাক থেকে যেত।)
     */
    fun checkInAndSync(ctx: Context, date: LocalDate, prayer: Prayer, status: PrayerStatus?) {
        checkIn(ctx, date, prayer, status, sync = false)
        if (PhoneSync.hasPairs(ctx)) runCatching { PhoneSync.syncNow(ctx, budgetMs = 4000) }
    }

    // ---------- v0.19: ডাক দেখানোর পর ম্যাকে চিহ্ন দেওয়া হলো কি না, খোঁজ ----------
    const val ACTION_POLL = "com.istiqamah.app.SYNC_POLL"
    const val EXTRA_SINCE = "since"
    private const val POLL_OFFSET = 40_000_000
    /** প্রথম ১০ মিনিট প্রতি মিনিটে, তারপর প্রতি ২ মিনিটে, ৪৫ মিনিট পর্যন্ত */
    private const val POLL_FAST_MS = 60_000L
    private const val POLL_SLOW_MS = 120_000L
    private const val POLL_FAST_FOR_MS = 10 * 60_000L
    private const val POLL_MAX_MS = 45 * 60_000L

    private fun pollIntent(ctx: Context, date: LocalDate, prayer: Prayer, since: Long): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_POLL)
            .putExtra(EXTRA_PRAYER, prayer.ordinal).putExtra(EXTRA_DATE, date.toString()).putExtra(EXTRA_SINCE, since)
        return PendingIntent.getBroadcast(ctx, POLL_OFFSET + prayer.ordinal, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /**
     * নামাজের ডাক ফোনে দেখানো হলো আর ম্যাক জোড়া আছে — কিছুক্ষণ পরপর ম্যাক থেকে খবর নিই,
     * যেন ম্যাকে "পড়েছি" দিলে ফোনের নোটিফিকেশন নিজে থেকেই সরে যায়।
     */
    fun schedulePoll(ctx: Context, date: LocalDate, prayer: Prayer, since: Long = System.currentTimeMillis()) {
        if (!PhoneSync.hasPairs(ctx)) return
        val nowMs = System.currentTimeMillis()
        if (nowMs - since > POLL_MAX_MS) return
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val step = if (nowMs - since < POLL_FAST_FOR_MS) POLL_FAST_MS else POLL_SLOW_MS
        setAlarm(ctx, am, POLL_OFFSET + prayer.ordinal, nowMs + step, pollIntent(ctx, date, prayer, since))
    }

    fun cancelPoll(ctx: Context, prayer: Prayer) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_POLL)
        PendingIntent.getBroadcast(ctx, POLL_OFFSET + prayer.ordinal, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            ?.let { am.cancel(it); it.cancel() }
    }

    /** খোঁজের অ্যালার্ম বাজলে: পড়া হয়ে গেলে বা ওয়াক্ত শেষ হলে থামি, নইলে সিঙ্ক করে আবার */
    fun poll(ctx: Context, date: LocalDate, prayer: Prayer, since: Long) {
        if (LogStore.get(ctx).day(date).status(prayer) != null) return
        val w = windows(ctx, date)?.firstOrNull { it.prayer == prayer } ?: return
        if (!now(ctx).isBefore(w.end)) return
        runCatching { PhoneSync.syncNow(ctx, budgetMs = 3000) }
        if (LogStore.get(ctx).day(date).status(prayer) == null) schedulePoll(ctx, date, prayer, since)
    }

    /** দিনে একবার ধাপ মূল্যায়ন */
    fun evaluateStageIfNeeded(ctx: Context) {
        val prefs = Prefs(ctx)
        val today = today(ctx)
        if (prefs.lastStageCheck == today) return
        val logs = logs(ctx, today.minusDays(31), today.minusDays(1))
        Habit.evaluateStage(prefs.stageState, logs, today)?.let { change ->
            prefs.stageState = change.newState
            prefs.pendingCelebration = change.messageBn
        }
        prefs.lastStageCheck = today
    }

    /**
     * আগের সব অ্যালার্ম বাতিল করে আজ ও আগামীকালের অ্যালার্ম নতুন করে বসায়।
     * ডাকা হয়: অ্যাপ খোলা, চেক-ইন, সেটিং বদল, মাঝরাত, রিবুট, সময়/টাইমজোন বদল।
     */
    fun reschedule(ctx: Context) {
        val prefs = Prefs(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        // পুরনো অ্যালার্ম বাতিল
        for (idStr in prefs.scheduledIds) idStr.toIntOrNull()?.let { cancelAlarm(ctx, am, it) }
        prefs.scheduledIds = emptySet()
        if (!prefs.onboarded || prefs.location == null) {
            PrayerWidget.updateAll(ctx)
            return
        }

        evaluateStageIfNeeded(ctx)

        val now = now(ctx)
        val today = now.toLocalDate()
        val dates = listOf(today, today.plusDays(1))
        val windowsByDate = dates.associateWith { windows(ctx, it)!! }
        markPausedExcused(ctx, prefs, now)
        val recent = logs(ctx, today.minusDays(15), today.plusDays(1))
        val logged = recent.flatMap { (d, log) -> log.statuses.keys.map { d to it } }.toSet()
        val stage = prefs.stageState
        val habitFormed = Prayer.entries.filter { Habit.isHabitFormed(it, recent, today) }.toSet()

        val store = LogStore.get(ctx)
        val plan = Planner.plan(
            PlannerInput(
                now, windowsByDate, prefs.intensity, stage.focus, habitFormed, logged,
                extras = prefs.extras,
                azkarDone = store.azkarDone(today, today.plusDays(1)),
                muhasabaDone = store.muhasabaDates(today, today.plusDays(1)),
                home = Situation.homePrayers(windowsByDate, prefs.homeMode),
                jamaat = Jamaat.times(windowsByDate, prefs.gender, prefs.jamaatSettings, prefs.homeMode.schedule, prefs.homeDays),
                officeLead = prefs.officeLead.toLong(),
                officeLeads = Prayer.entries.associateWith { prefs.officeLeadFor(it).toLong() },
                leadMin = prefs.jamaatLead.toLong(),
                leads = Prayer.entries.associateWith { prefs.jamaatLeadFor(it).toLong() },
                goingUntil = prefs.wuduEntry()?.let { (k, ms) ->
                    mapOf(k to java.time.Instant.ofEpochMilli(ms).atZone(now.zone))
                } ?: emptyMap(),
                pausedFrom = prefs.pausedFrom,
                silentRepeat = prefs.silentRepeat,
                quranDone = prefs.quranDoneDates,
                hijri = (0L..8L).mapNotNull { n -> today.plusDays(n).let { d -> prefs.hijri(d)?.let { d to it } } }.toMap(),
                fastLogged = store.fasts(today, today.plusDays(1)).keys,
                shawwalDone = shawwalDone(ctx, today),
            )
        )
        val ids = HashSet<String>()
        for (p in plan) {
            setAlarm(ctx, am, p.id, p.fireAt.toInstant().toEpochMilli(), alarmIntent(ctx, p))
            ids += p.id.toString()
        }
        prefs.scheduledIds = ids

        // মাঝরাতের পরে আবার পুরো হিসাব
        val midnight = today.plusDays(1).atTime(0, 2).atZone(now.zone).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(
            ctx, RC_RESCHEDULE,
            Intent(ctx, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RESCHEDULE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        setAlarm(ctx, am, RC_RESCHEDULE, midnight, pi)
        Log.d(TAG, "scheduled ${plan.size} reminders")
        PrayerWidget.updateAll(ctx)
    }

    /** ১০ মিনিট পরে আবার মনে করানো */
    fun snooze(ctx: Context, date: LocalDate, prayer: Prayer, kind: NotifKind, minutes: Long = 10) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        // কড়া মাত্রা: "১০ মিনিট পরে" মানে এই ১০ মিনিট নাছোড় ডাকও চুপ
        if (kind.isPrayer && kind != NotifKind.WUDU_CHECK && Prefs(ctx).intensity == Intensity.STRONG) {
            Prefs(ctx).setWuduUntil(date, prayer, System.currentTimeMillis() + minutes * 60_000)
            Notifier.cancelFor(ctx, date, prayer)
        }
        val p = PlannedNotif(date, prayer, kind, now(ctx).plusMinutes(minutes))
        val rc = SNOOZE_OFFSET + p.id
        setAlarm(ctx, am, rc, p.fireAt.toInstant().toEpochMilli(), alarmIntent(ctx, p, rc))
        if (kind.isPrayer && kind != NotifKind.WUDU_CHECK && Prefs(ctx).intensity == Intensity.STRONG) reschedule(ctx)
    }

    fun cancelSnooze(ctx: Context, date: LocalDate, prayer: Prayer) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        for (k in NotifKind.entries) cancelAlarm(ctx, am, SNOOZE_OFFSET + PlannedNotif(date, prayer, k, now(ctx)).id)
    }

    /** আজকের আয়াত: দিনে একবার বাছাই করে সংরক্ষণ — হোম ও নোটিফিকেশনে একই */
    fun dailyItem(ctx: Context, date: LocalDate = today(ctx)): ContentItem? {
        val prefs = Prefs(ctx)
        val items = ContentRepo.forUser(ctx)
        prefs.dailyPick?.let { (d, id) -> if (d == date) items.firstOrNull { it.id == id }?.let { return it } }
        val store = LogStore.get(ctx)
        val item = ContentPicker.pick(items, "daily", store.seenMap(), date) ?: return null
        store.markSeen(item.id, date)
        prefs.dailyPick = date to item.id
        return item
    }

    /**
     * QA-র জন্য: ১ মিনিট পরে আসল অ্যালার্ম-পথে একটা টেস্ট নোটিফিকেশন।
     * ফোন লক করে রেখে দেখুন বাজে কিনা — ব্যাটারি সেটিং ঠিক আছে কিনা বোঝা যায়।
     */
    fun scheduleTestAlarm(ctx: Context, delayMinutes: Long = 1) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val now = now(ctx)
        val prayer = windows(ctx, now.toLocalDate())?.let { Planner.current(it, now)?.prayer } ?: Prayer.MAGHRIB
        val p = PlannedNotif(now.toLocalDate(), prayer, NotifKind.N3_LAST_CALL, now.plusMinutes(delayMinutes))
        val i = Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_ALARM)
            .putExtra(EXTRA_KIND, p.kind.name)
            .putExtra(EXTRA_PRAYER, prayer.ordinal)
            .putExtra(EXTRA_DATE, p.date.toString())
            .putExtra(EXTRA_TEST, true)
        val pi = PendingIntent.getBroadcast(ctx, RC_TEST, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        setAlarm(ctx, am, RC_TEST, p.fireAt.toInstant().toEpochMilli(), pi)
    }

    // ---------- v0.7: রোজা ----------

    /**
     * রোজার অবস্থা লেখা। রমজানের দিন "রাখিনি" বা "অসুস্থ/সফর/বিরতি" হলে কাযা রোজা এক বাড়ে;
     * পরে বদলালে আবার কমে।
     */
    fun logFast(ctx: Context, date: LocalDate, status: FastStatus?) {
        val prefs = Prefs(ctx)
        val store = LogStore.get(ctx)
        val old = store.fast(date)
        store.setFast(date, status)
        if (prefs.hijri(date)?.isRamadan == true) {
            fun owes(s: FastStatus?) = if (s == FastStatus.MISSED || s == FastStatus.EXCUSED) 1 else 0
            val delta = owes(status) - owes(old)
            if (delta != 0) prefs.qazaFasts = prefs.qazaFasts + delta
        }
        Notifier.cancelExtra(ctx, date, NotifKind.IFTAR)
        reschedule(ctx)
    }

    /** একটা কাযা রোজা আদায় হলো (আজকের দিন রোজা হিসেবে লেখা) */
    fun qazaFastDone(ctx: Context) {
        val prefs = Prefs(ctx)
        if (prefs.qazaFasts > 0) prefs.qazaFasts = prefs.qazaFasts - 1
        LogStore.get(ctx).setFast(today(ctx), FastStatus.FASTED)
        reschedule(ctx)
    }

    /** এ বছরের শাওয়ালে (২ তারিখ থেকে) কয়টা রোজা রাখা হয়েছে */
    fun shawwalDone(ctx: Context, today: LocalDate): Int {
        val prefs = Prefs(ctx)
        val h = prefs.hijri(today) ?: return 0
        if (h.month != 10) return 0
        return LogStore.get(ctx).fasts(today.minusDays(35), today).count { (d, st) ->
            st == FastStatus.FASTED && prefs.hijri(d)?.let { it.year == h.year && it.month == 10 && it.day >= 2 } == true
        }
    }

    // ---------- v0.6: দৈনিক কুরআন ----------

    /**
     * এক বসার পড়া লগ করা। বুকমার্ক এগোয় শুধু তখন, যখন পড়া বুকমার্ক থেকে শুরু (ধারাবাহিক খতম) —
     * অন্য জায়গা (যেমন জুমায় সূরা কাহফ) পড়লে লক্ষ্যে গোনা হয়, বুকমার্ক নড়ে না।
     * @return খতম হলো কি না
     */
    fun logQuranRead(ctx: Context, data: QuranData, from: Int, to: Int, moveBookmark: Boolean): Boolean {
        val prefs = Prefs(ctx)
        val today = today(ctx)
        val store = LogStore.get(ctx)
        store.addRead(today, from, to)
        var khatm = false
        if (moveBookmark) {
            val (bm, done) = QuranProgress.advance(to)
            khatm = done
            if (done) prefs.quranKhatm = prefs.quranKhatm + 1
            prefs.quranBookmark = bm
            prefs.quranBookmarkLabel = data.label(bm)
        }
        if (QuranProgress.isDone(today, store.reads(today, today), data.index, prefs.quranGoal)) {
            prefs.quranDoneDates = prefs.quranDoneDates + today
            Notifier.cancelExtra(ctx, today, NotifKind.QURAN_DAILY)
            Notifier.cancelExtra(ctx, today, NotifKind.QURAN_LOSS)
        }
        reschedule(ctx)
        return khatm
    }

    /** v0.29: "আজ কুরআন শরীফ থেকে পড়েছি" — আজকের লক্ষ্য পূরণ ধরা, ডাক বন্ধ */
    fun markMushafRead(ctx: Context) {
        val prefs = Prefs(ctx)
        prefs.quranDoneDates = prefs.quranDoneDates + today(ctx)
    }

    /** লক্ষ্য বদলালে আজকের "পূরণ" আবার হিসাব */
    fun recheckQuranToday(ctx: Context, data: QuranData) {
        val prefs = Prefs(ctx)
        val today = today(ctx)
        val done = QuranProgress.isDone(today, LogStore.get(ctx).reads(today, today), data.index, prefs.quranGoal)
        prefs.quranDoneDates = if (done) prefs.quranDoneDates + today else prefs.quranDoneDates - today
        reschedule(ctx)
    }

    // ---------- v0.22: ফরজ গোসলের ডাক ----------

    /** একটা তারিখের পবিত্রতার ডাকগুলো — নোটিফিকেশন ও পর্দা একই হিসাব দেখে */
    fun ghuslCalls(ctx: Context, date: LocalDate, g: com.istiqamah.app.core.GhuslState): List<com.istiqamah.app.core.GhuslCall> {
        val w = windows(ctx, date) ?: return emptyList()
        val jm = Prayer.entries.mapNotNull { p -> jamaat(ctx, date, p)?.let { (date to p) to it } }.toMap()
        val logged = LogStore.get(ctx).day(date).statuses.keys.map { date to it }.toSet()
        return com.istiqamah.app.core.Ghusl.plan(date, g, w, jm, logged)
    }

    /** "ফরজ হয়েছে" — এখন থেকে হিসাব */
    fun ghuslStart(ctx: Context) {
        Prefs(ctx).ghuslSinceMs = System.currentTimeMillis()
        reschedule(ctx)
    }

    /** "হয়ে গেছে" — সব ডাক বন্ধ ([again] = false হলে ডাকগুলো পরে পর্দা থেকে আবার বসানো হবে) */
    fun ghuslDone(ctx: Context, again: Boolean = true) {
        Prefs(ctx).ghuslSinceMs = 0L
        val nm = NotificationManagerCompat.from(ctx)
        val t = today(ctx)
        for (d in listOf(t.minusDays(1), t, t.plusDays(1))) for (s in 0..8) nm.cancel(PlannedNotif(d, null, NotifKind.GHUSL, now(ctx), slot = s).id)
        if (again) reschedule(ctx)
    }

    // ---------- v0.5: জামাত ও বিরতি ----------

    /** (পুরুষ) এই ওয়াক্তের জামাত — অফিস না মসজিদ */
    fun jamaat(ctx: Context, date: LocalDate, prayer: Prayer): JamaatTime? {
        val prefs = Prefs(ctx)
        if (prefs.gender != Gender.MALE || !prefs.jamaatOn) return null
        val w = windows(ctx, date)?.firstOrNull { it.prayer == prayer } ?: return null
        val sch = if (date in prefs.homeDays) prefs.homeMode.schedule.copy(enabled = false) else prefs.homeMode.schedule
        return Jamaat.at(w, prefs.jamaatSettings, sch)
    }

    fun startPause(ctx: Context, from: LocalDate) {
        Prefs(ctx).pausedFrom = from
        for (p in Prayer.entries) Notifier.cancelFor(ctx, from, p)
        reschedule(ctx)
    }

    /** বিরতি শেষ: আজকের যে ওয়াক্তগুলো "বিরতি" হিসেবে বসেছিল কিন্তু এখনো চলছে, সেগুলো খুলে দিই */
    fun endPause(ctx: Context) {
        val prefs = Prefs(ctx)
        prefs.pausedFrom = null
        val now = now(ctx)
        val today = now.toLocalDate()
        val store = LogStore.get(ctx)
        windows(ctx, today)?.filter { it.contains(now) && store.day(today).status(it.prayer) == PrayerStatus.EXCUSED }
            ?.forEach { store.setStatus(today, it.prayer, null) }
        reschedule(ctx)
    }

    /** বিরতিতে যে ওয়াক্ত শুরু হয়ে গেছে আর কিছু লেখা নেই, তা "বিরতি" — স্ট্রিক ভাঙে না */
    private fun markPausedExcused(ctx: Context, prefs: Prefs, now: java.time.ZonedDateTime) {
        val from = prefs.pausedFrom ?: return
        val store = LogStore.get(ctx)
        var d = maxOf(from, now.toLocalDate().minusDays(15))
        while (!d.isAfter(now.toLocalDate())) {
            val log = store.day(d)
            windows(ctx, d)?.filter { !it.start.isAfter(now) && log.status(it.prayer) == null }
                ?.forEach { store.setStatus(d, it.prayer, PrayerStatus.EXCUSED) }
            // রমজানের বিরতির দিন: রোজা "বিরতি" — পরে কাযা করতে হয়
            if (prefs.hijri(d)?.isRamadan == true && store.fast(d) == null) {
                store.setFast(d, FastStatus.EXCUSED)
                prefs.qazaFasts = prefs.qazaFasts + 1
            }
            d = d.plusDays(1)
        }
    }

    // ---------- v0.4: ঘরে-একা মোড ----------

    /** এই ওয়াক্তটা কি ঘরে পড়ার কথা (ঘরে মোড চালু থাকলে) */
    fun isHome(ctx: Context, date: LocalDate, prayer: Prayer): Boolean {
        val w = windows(ctx, date)?.firstOrNull { it.prayer == prayer } ?: return false
        return Situation.isHome(w.start, Prefs(ctx).homeMode)
    }

    /** "ওযু করতে যাচ্ছি" — এখনকার নোটিফিকেশন সরিয়ে ১২ মিনিট পরে খোঁজ */
    fun wuduGoing(ctx: Context, date: LocalDate, prayer: Prayer) {
        Notifier.cancelFor(ctx, date, prayer)
        // এর মধ্যে নাছোড় ডাক এলে বিরক্ত লাগবে — ১২ মিনিট চুপ
        Prefs(ctx).setWuduUntil(date, prayer, System.currentTimeMillis() + Situation.WUDU_CHECK_MIN * 60_000)
        snooze(ctx, date, prayer, NotifKind.WUDU_CHECK, Situation.WUDU_CHECK_MIN)
        // কড়া মাত্রার পরের ডাক চুপ থাকার পরে বসুক
        if (Prefs(ctx).intensity == Intensity.STRONG) reschedule(ctx)
    }

    fun setDayOverride(ctx: Context, date: LocalDate, o: DayOverride) {
        Prefs(ctx).setDayOverride(date, o)
        reschedule(ctx)
    }

    // ---------- v0.2: আযকার, মুহাসাবা, গুনাহ ট্র্যাকার ----------

    /** একটা আযকারে একবার ট্যাপ। সেট শেষ হলে true (তখন রিমাইন্ডার বাতিল হয়)। */
    fun azkarTap(ctx: Context, date: LocalDate, set: AzkarSet, itemId: String, newCount: Int): Boolean {
        val store = LogStore.get(ctx)
        store.setAzkarCount(date, itemId, newCount)
        val items = AzkarRepo.forToday(ctx, set, date)
        val done = Azkar.isDone(items, store.azkarCounts(date))
        if (done && (date to set) !in store.azkarDone(date, date)) {
            store.markAzkarDone(date, set)
            NotificationManagerCompat.from(ctx).cancel(PlannedNotif(date, null, if (set == AzkarSet.EVENING) NotifKind.AZKAR_EVENING else NotifKind.AZKAR_MORNING, now(ctx)).id)
            reschedule(ctx)
            return true
        }
        return done
    }

    fun saveMuhasaba(ctx: Context, e: LogStore.MuhasabaEntry, slipGoalIds: Set<Long>) {
        val store = LogStore.get(ctx)
        store.saveMuhasaba(e)
        // মুহাসাবায় টিক দেওয়া গুনাহ = আজকের একটা ঘটনা (দিনে একবারই গোনা)
        val day = e.date
        val already = store.sinEvents().filter { it.at.toLocalDate() == day }.map { it.goalId }.toSet()
        // v0.30: আগের দিনের মুহাসাবা হলে ঘটনাটা সেদিনের রাতেই ধরা
        val at = if (day == today(ctx)) now(ctx).toLocalDateTime() else day.atTime(22, 0)
        for (id in slipGoalIds - already) store.addSinEvent(id, at, emptySet())
        NotificationManagerCompat.from(ctx).cancel(PlannedNotif(day, null, NotifKind.MUHASABA, now(ctx)).id)
        reschedule(ctx)
    }

    /** নির্দিষ্ট সময়ে অ্যালার্ম বাজার অনুমতি আছে কিনা (Android 12+) */
    fun canExact(ctx: Context): Boolean {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    // ---------- ভেতরের কাজ ----------

    private fun alarmIntent(ctx: Context, p: PlannedNotif, requestCode: Int = p.id): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_ALARM)
            .putExtra(EXTRA_KIND, p.kind.name)
            .putExtra(EXTRA_PRAYER, p.prayer?.ordinal ?: -1)
            .putExtra(EXTRA_DATE, p.date.toString())
            .putExtra(EXTRA_SLOT, p.slot)
        return PendingIntent.getBroadcast(ctx, requestCode, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun cancelAlarm(ctx: Context, am: AlarmManager, requestCode: Int) {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_ALARM)
        PendingIntent.getBroadcast(ctx, requestCode, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            ?.let { am.cancel(it); it.cancel() }
    }

    private fun setAlarm(ctx: Context, am: AlarmManager, rc: Int, atMillis: Long, pi: PendingIntent) {
        try {
            if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi) // কয়েক মিনিট দেরি হতে পারে
        } catch (e: SecurityException) {
            Log.w(TAG, "exact alarm denied for $rc, falling back", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }
}
