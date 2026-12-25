package com.istiqamah.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.app.core.Azkar
import com.istiqamah.app.core.AzkarItem
import com.istiqamah.app.core.AzkarSet
import com.istiqamah.app.core.ContentItem
import com.istiqamah.app.core.DayLog
import com.istiqamah.app.core.Habit
import com.istiqamah.app.core.Intensity
import com.istiqamah.app.core.Location
import com.istiqamah.app.core.Planner
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.PrayerStatus
import com.istiqamah.app.core.PrayerWindow
import com.istiqamah.app.core.Progress
import com.istiqamah.app.core.SinEvent
import com.istiqamah.app.core.SinGoal
import com.istiqamah.app.core.SinStats
import com.istiqamah.app.core.Sins
import com.istiqamah.app.core.StageProgress
import com.istiqamah.app.core.StageState
import com.istiqamah.app.core.TriggerTag
import com.istiqamah.app.core.Weekly
import com.istiqamah.app.core.WeeklyReview
import com.istiqamah.app.data.AzkarRepo
import com.istiqamah.app.data.ContentRepo
import com.istiqamah.app.data.LogStore
import com.istiqamah.app.data.Prefs
import com.istiqamah.app.engine.Engine
import com.istiqamah.app.engine.PhoneSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime

/** হোম স্ক্রিনের এক নজরে সব তথ্য */
data class TodayState(
    val today: LocalDate,
    val windows: List<PrayerWindow>,
    val tomorrow: List<PrayerWindow>,
    val log: DayLog,
    val yesterdayPending: List<Prayer>,
    val stage: StageState,
    val progress: StageProgress?,
    val streak: Int,
    val daily: ContentItem?,
    val celebration: String?,
    val unreviewed: Int,
    val azkarDone: Set<AzkarSet>,
    val muhasabaDone: Boolean,
    val muhasabaStreak: Int,
    /** v0.30: গত ৭ দিনের কোন কোন দিন মুহাসাবা হয়েছে (আজসহ) — আগের দিনেরটা পরে লেখার জন্য */
    val muhasabaWeek: Set<LocalDate> = emptySet(),
    /** v0.30: গত ৬০ দিনে কখনো মুহাসাবা করেছেন কি না — না করলে "গতকালেরটা বাকি" দেখাই না */
    val muhasabaUser: Boolean = false,
    val weeklyGoal: String?,
    /** v0.9: সব আমল মিলিয়ে গত ৩০ দিনের ছবি */
    val wholeness: com.istiqamah.app.core.WholenessResult? = null,
    /** v0.9.5: আজ কোন সুন্নাত/নফল পড়া হয়েছে */
    val sunnahToday: Set<com.istiqamah.app.core.SunnahSlot> = emptySet(),
    /** আজ ট্যাবে ১২ রাকাতের কার্ড দেখাব কিনা */
    val showSunnah: Boolean = false,
    /** যে ওয়াক্তের খুশু এখনো জানানো হয়নি */
    val khushuPending: Prayer? = null,
    /** ইহসান ধাপে পৌঁছেছেন কিন্তু তাহাজ্জুদের রিমাইন্ডার বন্ধ */
    val suggestTahajjud: Boolean = false,
    /** v0.10: আজকের ভালো আচরণ (ক্ষেত্র, কাজ) */
    val akhlaqAction: Pair<com.istiqamah.app.core.HaqqArea, String>? = null,
    val akhlaqDoneToday: Boolean = false,
    /** v0.11: আজ স্বামী/স্ত্রীর জন্য একটি ছোট কাজ (বিবাহিত হলে) */
    val spouseAct: String? = null,
    /** ৭+ বছরের সন্তান আর আজ তাদের কয় ওয়াক্ত */
    val kidsSalah: List<Pair<com.istiqamah.app.core.Child, Int?>> = emptyList(),
    val showFamily: Boolean = false,
    /** v0.12: আজ রিভিশন বাকি এমন মুখস্থ অংশ, আর আজ শেখা হয়েছে কিনা */
    val hifzDue: List<String> = emptyList(),
    val ilmDoneToday: Boolean = false,
    val showIlm: Boolean = false,
    /** v0.13: পথের তিন সঙ্গীর কয়টি আছে (কার্ড বন্ধ থাকলে null) */
    val companions: Int? = null,
) {
    val isFriday: Boolean get() = today.dayOfWeek == DayOfWeek.FRIDAY
    fun prayerName(p: Prayer) = if (isFriday && p == Prayer.DHUHR) "জুমা / যোহর" else p.bn
}

/** গোপন অংশ — শুধু আনলক করার পর লোড হয় */
/** v0.30: মুহাসাবা কত দিন পেছনে লেখা যায় (আজ বাদে) — v0.31: দুই মাস, ক্যালেন্ডার থেকেও */
const val MUHASABA_BACK_DAYS = 60L
/** v0.31: ক্যালেন্ডারে আগের দিনের সুন্নাত/একসাথে হিসাব — কত দিন পেছনে */
const val EDIT_BACK_DAYS = 60L

data class PrivateState(
    val goals: List<SinGoal>,
    val stats: Map<Long, SinStats>,
    val events: List<SinEvent>,
    val muhasabaToday: LogStore.MuhasabaEntry?,
    val muhasabaRecent: List<LogStore.MuhasabaEntry>,
)

class AppVm(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    val prefs = Prefs(ctx)

    var onboarded by mutableStateOf(prefs.onboarded)
        private set
    var now by mutableStateOf(ZonedDateTime.now())
        private set
    var todayState by mutableStateOf<TodayState?>(null)
        private set
    var month by mutableStateOf(YearMonth.now())
        private set
    var monthLogs by mutableStateOf<Map<LocalDate, DayLog>>(emptyMap())
    /** v0.31: ক্যালেন্ডারের মাসের সুন্নাত (১২ রাকাত) */
    var monthSunnah by mutableStateOf<Map<LocalDate, Set<com.istiqamah.app.core.SunnahSlot>>>(emptyMap())
        private set
    var qaza by mutableStateOf<Map<Prayer, Int>>(emptyMap())
        private set
    /** সেটিং বদলালে UI আবার পড়ার সংকেত */
    var settingsVersion by mutableStateOf(0)
        private set

    // ---------- আযকার ----------
    var azkarCounts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    // ---------- সাপ্তাহিক ----------
    var weekly by mutableStateOf<WeeklyReview?>(null)
        private set

    // ---------- গোপন অংশ ----------
    var privateUnlocked by mutableStateOf(false)
        private set
    var privateState by mutableStateOf<PrivateState?>(null)
        private set

    init {
        refresh()
        // ঘড়ি: প্রতি ২০ সেকেন্ডে সময় হালনাগাদ, তারিখ বদলালে পুরো রিফ্রেশ
        viewModelScope.launch {
            while (true) {
                delay(20_000)
                val n = Engine.now(ctx)
                val dayChanged = n.toLocalDate() != now.toLocalDate()
                now = n
                if (dayChanged) refresh()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val store = LogStore.get(ctx)
            val (t, m, q) = withContext(Dispatchers.IO) {
                Triple(loadToday(), store.range(month.atDay(1), month.atEndOfMonth()), Prayer.entries.associateWith { store.qaza(it) })
            }
            val counts = withContext(Dispatchers.IO) { store.azkarCounts(Engine.today(ctx)) }
            val ms = withContext(Dispatchers.IO) { store.sunnah(month.atDay(1), month.atEndOfMonth()) }
            now = Engine.now(ctx)
            todayState = t
            monthLogs = m
            monthSunnah = ms
            qaza = q
            azkarCounts = counts
            if (privateUnlocked) loadPrivate()
        }
    }

    /** আমলের পূর্ণতা — শুধু নিজের ফোনের তথ্য থেকে; কুরআন পুরো লোড করতে হয় না (পড়ার দিন গুনি) */
    private fun wholeness(store: LogStore, logs: Map<java.time.LocalDate, com.istiqamah.app.core.DayLog>, today: java.time.LocalDate, muhDates: Set<java.time.LocalDate>): com.istiqamah.app.core.WholenessResult {
        val days = 30L
        val from = today.minusDays(days - 1)
        val readDays = store.reads(from, today).map { it.date }.toSet().size
        val azkarDays = store.azkarDone(from, today).filter { it.second == AzkarSet.MORNING || it.second == AzkarSet.EVENING }.map { it.first }.toSet().size
        val nafl = store.fasts(from, today).count { (d, st) -> st == com.istiqamah.app.core.FastStatus.FASTED && prefs.hijri(d)?.isRamadan != true }
        val log = prefs.sadaqahLog.filter { !it.first.isBefore(today.minusDays(27)) && !it.first.isAfter(today) }
        val weeks = log.map { java.time.temporal.ChronoUnit.DAYS.between(it.first, today) / 7 }.toSet().size
        return com.istiqamah.app.core.Wholeness.of(
            com.istiqamah.app.core.WholenessInput(
                days = days.toInt(),
                salahOnTime = Habit.onTimeRatio(logs, today, days.toInt()),
                quranDays = readDays.takeIf { prefs.quranOn || it > 0 },
                azkarDays = azkarDays,
                muhasabaDays = muhDates.count { !it.isBefore(from) },
                naflFasts = nafl.takeIf { prefs.fastingOn || it > 0 },
                sadaqahWeeks = weeks.takeIf { prefs.sadaqahDay != null || log.isNotEmpty() },
                imanLessons = prefs.imanDone.count { com.istiqamah.app.core.Iman.byKey(it) != null },
                ilmDays = prefs.ilmLog.keys.count { !it.isBefore(from) }.takeIf { it > 0 || prefs.ilmAt != null },
                familyPercent = prefs.halaqaDay?.let { com.istiqamah.app.core.Family.halaqaPercent(prefs.halaqaDone, today) },
                akhlaqPercent = com.istiqamah.app.core.Akhlaq.average((0 until 4).map { w -> prefs.akhlaqWeek(com.istiqamah.app.core.Ihsan.weekKey(today.minusWeeks(w.toLong()))) }),
                sunnahPercent = store.sunnah(from, today).takeIf { it.isNotEmpty() }?.let { com.istiqamah.app.core.Ihsan.percent(it, today, days.toInt()) },
            ),
        )
    }

    private fun loadToday(): TodayState? {
        if (!prefs.onboarded) return null
        Engine.evaluateStageIfNeeded(ctx)
        val store = LogStore.get(ctx)
        val today = Engine.today(ctx)
        val windows = Engine.windows(ctx, today) ?: return null
        val tomorrow = Engine.windows(ctx, today.plusDays(1)) ?: emptyList()
        val logs = Engine.logs(ctx, today.minusDays(400), today)
        val stage = prefs.stageState
        val yesterday = logs[today.minusDays(1)]
        val pending = stage.focus.filter { yesterday?.status(it) == null }.sortedBy { it.ordinal }
        val muhDates = store.muhasabaDates(today.minusDays(60), today)
        var muhStreak = if (today in muhDates) 1 else 0
        var d = today.minusDays(1)
        while (d in muhDates) { muhStreak++; d = d.minusDays(1) }
        // এ সপ্তাহের লক্ষ্য: বাছাইয়ের ৭ দিনের মধ্যে হলে দেখাই
        val goal = prefs.weeklyGoal?.takeIf { (on, _) -> !on.isBefore(today.minusDays(7)) }?.second
        return TodayState(
            today = today,
            windows = windows,
            tomorrow = tomorrow,
            log = logs[today] ?: DayLog(today, emptyMap()),
            yesterdayPending = pending,
            stage = stage,
            progress = Progress.of(stage, logs, today),
            streak = Habit.streak(stage.focus, logs, today),
            daily = Engine.dailyItem(ctx, today),
            celebration = prefs.pendingCelebration,
            unreviewed = ContentRepo.unreviewedCount(ctx) + AzkarRepo.all(ctx).count { it.reviewedBy == null },
            azkarDone = store.azkarDone(today, today).map { it.second }.toSet(),
            muhasabaDone = today in muhDates,
            muhasabaStreak = muhStreak,
            muhasabaWeek = muhDates.filter { !it.isBefore(today.minusDays(MUHASABA_BACK_DAYS)) }.toSet(),
            muhasabaUser = muhDates.isNotEmpty(),
            weeklyGoal = goal,
            wholeness = runCatching { wholeness(store, logs, today, muhDates) }.getOrNull(),
            sunnahToday = store.sunnah(today, today)[today].orEmpty(),
            showSunnah = prefs.sunnahCardOn ?: (stage.stage.number >= com.istiqamah.app.core.Stage.IMAN.number),
            khushuPending = if (prefs.khushuAsk) com.istiqamah.app.core.Ihsan.pendingKhushu(
                logs[today] ?: DayLog(today, emptyMap()), store.khushu(today, today)[today]?.keys.orEmpty(),
            ) else null,
            akhlaqAction = if (prefs.akhlaqToday) com.istiqamah.app.core.Akhlaq.actionFor(today) else null,
            akhlaqDoneToday = today in prefs.akhlaqDone,
            spouseAct = if (prefs.marital == com.istiqamah.app.core.Marital.MARRIED) com.istiqamah.app.core.Family.spouseActFor(prefs.gender, today) else null,
            kidsSalah = prefs.children.filter { com.istiqamah.app.core.Family.prays(it, today) }.map { it to prefs.childSalah(it.id)[today] },
            companions = prefs.companionsDone.size.takeIf { it < 3 && !prefs.companionsTipOff },
            hifzDue = com.istiqamah.app.core.Ilm.dueToday(prefs.hifz, today),
            ilmDoneToday = today in prefs.ilmLog,
            showIlm = prefs.ilmToday && (prefs.hifz.isNotEmpty() || prefs.ilmLog.isNotEmpty() || prefs.ilmAt != null),
            showFamily = prefs.familyToday && (prefs.marital == com.istiqamah.app.core.Marital.MARRIED || prefs.children.any { com.istiqamah.app.core.Family.prays(it, today) }),
            suggestTahajjud = stage.stage == com.istiqamah.app.core.Stage.IHSAN && !prefs.tahajjudTipOff &&
                com.istiqamah.app.core.NotifKind.TAHAJJUD !in prefs.routine,
        )
    }

    fun nextWindow(): PrayerWindow? {
        val t = todayState ?: return null
        return Planner.next(mapOf(t.today to t.windows, t.today.plusDays(1) to t.tomorrow), now)
    }

    fun currentWindow(): PrayerWindow? = todayState?.let { Planner.current(it.windows, now) }

    fun checkIn(date: LocalDate, prayer: Prayer, status: PrayerStatus?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Engine.checkIn(ctx, date, prayer, status) }
            refresh()
        }
    }

    /** সুন্নাত/নফল পড়া হলো বা বাতিল */
    fun toggleSunnah(slot: com.istiqamah.app.core.SunnahSlot) {
        val t = todayState ?: return
        val done = slot !in t.sunnahToday
        todayState = t.copy(sunnahToday = if (done) t.sunnahToday + slot else t.sunnahToday - slot)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).setSunnah(t.today, slot, done) }
            refresh()
        }
    }

    /** বাচ্চার আজকের নামাজের সংখ্যা */
    fun setKidSalah(child: com.istiqamah.app.core.Child, count: Int) {
        val t = todayState ?: return
        prefs.setChildSalah(child.id, t.today, count)
        todayState = t.copy(kidsSalah = t.kidsSalah.map { if (it.first.id == child.id) it.first to count else it })
    }

    /** আজকের ভালো আচরণ করা হলো / বাতিল */
    fun toggleAkhlaqToday() {
        val t = todayState ?: return
        val done = !t.akhlaqDoneToday
        prefs.akhlaqDone = if (done) prefs.akhlaqDone + t.today else prefs.akhlaqDone - t.today
        todayState = t.copy(akhlaqDoneToday = done)
    }

    /** নামাজের পর খুশুর মাপ */
    fun rateKhushu(prayer: Prayer, score: Int) {
        val t = todayState ?: return
        todayState = t.copy(khushuPending = null)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).setKhushu(t.today, prayer, score) }
            refresh()
        }
    }

    fun dismissCelebration() {
        prefs.pendingCelebration = null
        refresh()
    }

    fun showMonth(m: YearMonth) {
        month = m
        refresh()
    }

    /** v0.31: যেকোনো দিনের (দুই মাস পর্যন্ত পেছনে) সুন্নাত টিক — ক্যালেন্ডার থেকে */
    fun setSunnahOn(date: LocalDate, slot: com.istiqamah.app.core.SunnahSlot, done: Boolean) {
        val today = todayState?.today ?: return
        if (date.isAfter(today) || date.isBefore(today.minusDays(EDIT_BACK_DAYS))) return
        val cur = monthSunnah[date].orEmpty()
        monthSunnah = monthSunnah + (date to if (done) cur + slot else cur - slot)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).setSunnah(date, slot, done) }
            refresh()
        }
    }

    /** v0.31: একসাথে হিসাব — এক ওয়াক্তের ফাঁকা দিনগুলোতে একই চিহ্ন (ভুলে যাওয়া দিনগুলো) */
    fun bulkFill(prayer: Prayer, status: PrayerStatus, days: List<LocalDate>, done: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Engine.bulkCheckIn(ctx, prayer, status, days) }
            refresh()
            done()
        }
    }

    fun setQaza(p: Prayer, n: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).setQaza(p, n) }
            refresh()
        }
    }

    // ---------- আযকার ----------

    fun azkarItems(set: AzkarSet): List<AzkarItem> = AzkarRepo.forToday(ctx, set, todayState?.today ?: Engine.today(ctx))

    /** v0.21: "পুরো তালিকা" — আজকের ঘুরে আসা অতিরিক্তের বাইরেরগুলোসহ */
    fun azkarFullList(set: AzkarSet): List<AzkarItem> = AzkarRepo.fullList(ctx, set, todayState?.today ?: Engine.today(ctx))

    fun azkarCompletion(set: AzkarSet): Float = Azkar.completion(azkarItems(set), azkarCounts)

    /** একবার ট্যাপ = এক গণনা; লক্ষ্যে পৌঁছালে আর বাড়ে না। সেট শেষ হলে true। */
    fun azkarTap(item: AzkarItem, reset: Boolean = false, full: Boolean = false, to: Int? = null): Boolean {
        val cur = azkarCounts[item.id] ?: 0
        val next = if (to != null) to.coerceIn(0, item.count) else if (reset) 0 else if (full) item.count else minOf(cur + 1, item.count)
        if (next == cur && !reset) return false
        azkarCounts = azkarCounts + (item.id to next)
        val date = todayState?.today ?: Engine.today(ctx)
        val doneNow = Azkar.isDone(azkarItems(item.set), azkarCounts)
        viewModelScope.launch {
            val newlyDone = withContext(Dispatchers.IO) { Engine.azkarTap(ctx, date, item.set, item.id, next) }
            if (newlyDone) refresh()
        }
        return doneNow
    }

    // ---------- সাপ্তাহিক ----------

    fun loadWeekly() {
        viewModelScope.launch {
            weekly = withContext(Dispatchers.IO) {
                val store = LogStore.get(ctx)
                val today = Engine.today(ctx)
                Weekly.review(
                    store.range(today.minusDays(13), today), today,
                    store.muhasabaDates(today.minusDays(6), today),
                    store.azkarDone(today.minusDays(6), today),
                )
            }
        }
    }

    fun setWeeklyGoal(goal: String) {
        prefs.weeklyGoal = Engine.today(ctx) to goal
        refresh()
    }

    // ---------- গোপন অংশ ----------

    fun markPrivateUnlocked() {
        privateUnlocked = true
        loadPrivate()
    }

    fun lockPrivate() {
        privateUnlocked = false
        privateState = null
    }

    fun loadPrivate() {
        viewModelScope.launch {
            privateState = withContext(Dispatchers.IO) {
                val store = LogStore.get(ctx)
                val today = Engine.today(ctx)
                val goals = store.sinGoals()
                val events = store.sinEvents()
                PrivateState(
                    goals = goals,
                    stats = goals.associate { it.id to Sins.stats(it, events, today) },
                    events = events,
                    muhasabaToday = store.muhasaba(today),
                    muhasabaRecent = (1L..MUHASABA_BACK_DAYS).mapNotNull { store.muhasaba(today.minusDays(it)) },
                )
            }
        }
    }

    fun addSinGoal(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).addSinGoal(title, Engine.today(ctx)) }
            loadPrivate()
        }
    }

    fun archiveSinGoal(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).archiveSinGoal(id) }
            loadPrivate()
        }
    }

    fun recordSlip(goalId: Long, tags: Set<TriggerTag>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { LogStore.get(ctx).addSinEvent(goalId, Engine.now(ctx).toLocalDateTime(), tags) }
            loadPrivate()
        }
    }

    /** মুহাসাবা সংরক্ষণ — লেখা এনক্রিপ্ট হয়, টিক দেওয়া গুনাহ আজকের ঘটনা হিসেবে যোগ হয় */
    fun saveMuhasaba(good: String, slip: String, tomorrow: String, slipGoals: Set<Long>, date: LocalDate? = null) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // v0.30: আগের দিনের মুহাসাবাও — কিন্তু ভবিষ্যতের নয়, আর ৭ দিনের বেশি পেছনে নয়
                val today = Engine.today(ctx)
                val d = (date ?: today).coerceIn(today.minusDays(MUHASABA_BACK_DAYS), today)
                Engine.saveMuhasaba(ctx, LogStore.MuhasabaEntry(d, good, slip, tomorrow), slipGoals)
            }
            refresh()
            if (privateUnlocked) loadPrivate()
        }
    }

    // ---------- অনবোর্ডিং ও সেটিং ----------

    /** অনবোর্ডিং শেষ */
    fun finishOnboarding(place: String, loc: Location, avgDaily: Int, first: Prayer, intensity: Intensity) {
        prefs.placeName = place
        prefs.location = loc
        prefs.baselineDaily = avgDaily
        prefs.stageState = Habit.initialStage(avgDaily, first, LocalDate.now(loc.zone))
        prefs.intensity = intensity
        prefs.lastStageCheck = LocalDate.now(loc.zone) // প্রথম দিনেই মূল্যায়ন নয়
        prefs.onboarded = true
        onboarded = true
        settingsChanged()
    }

    /** যেকোনো সেটিং বদলের পর: অ্যালার্ম নতুন করে, UI রিফ্রেশ */
    fun settingsChanged() {
        settingsVersion++
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Engine.reschedule(ctx) }
            refresh()
        }
        syncMac()
    }

    fun onResume() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Engine.reschedule(ctx) }
            refresh()
        }
        syncMac()
    }

    // ---------- v0.14: ম্যাকের সাথে সিঙ্ক ----------
    var syncVersion by mutableStateOf(0)
        private set

    /** পেছনে সিঙ্ক; ম্যাক থেকে নতুন চিহ্ন এলে পর্দা হালনাগাদ */
    fun syncMac() {
        PhoneSync.syncAsync(ctx) { changed ->
            viewModelScope.launch {
                syncVersion++
                if (changed) refresh()
            }
        }
    }

    suspend fun pairMac(uri: String): PhoneSync.Result? {
        val r = withContext(Dispatchers.IO) { PhoneSync.pair(ctx, uri) }
        syncVersion++
        refresh()
        return r
    }

    suspend fun syncMacNow(): PhoneSync.Result {
        val r = withContext(Dispatchers.IO) { PhoneSync.syncNow(ctx) }
        syncVersion++
        refresh()
        return r
    }

    fun unpairMac(macId: String) {
        PhoneSync.unpair(ctx, macId)
        syncVersion++
    }
}
