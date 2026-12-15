package com.istiqamah.app.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

// =====================================================================
// v0.20: দুই নতুন সুযোগ
//  ১) নিজের উস্তাদ/শায়খের দেওয়া ওজিফা — নিজের মতো যিকির ও সংখ্যা, কাউন্টারসহ
//  ২) দাওয়াত ও তাবলিগের মেহনত — মসজিদ আবাদের ৫ কাজ, সপ্তাহে ২ গাশত, মাসে ৩ দিন
// উস্তাদের আমল ও তাবলিগের তারতিব যার যার মুরুব্বির নির্দেশনায় — অ্যাপ শুধু মনে করায় আর হিসাব রাখে।
// =====================================================================

/** ওজিফার একটা যিকির — নিজের লেখা, যত বার */
/**
 * [cueEvery] > 0 হলে প্রতি এত বারে [cue] লেখাটা দেখাবে আর আলাদা ভাইব্রেশন দেবে
 * (যেমন প্রতি ৩৩-এ "এখন মুহাম্মাদুর রাসুলুল্লাহ যোগ করুন") — উস্তাদ যেমন বলেছেন।
 */
data class WazifaItem(val text: String, val count: Int, val cueEvery: Int = 0, val cue: String = "")

/** নিজের উস্তাদের দেওয়া আমল (ওজিফা) */
data class Wazifa(
    val id: String,
    val title: String,
    val items: List<WazifaItem>,
    /** কার দেওয়া (ইচ্ছা হলে) */
    val from: String = "",
    /** মনে করানোর সময়গুলো (সকাল/সন্ধ্যা…); খালি = ডাক নেই */
    val times: List<LocalTime> = emptyList(),
) {
    val total: Int get() = items.sumOf { it.count }
    fun steps(): List<TasbihStep> = items.filter { it.count > 0 && it.text.isNotBlank() }.map { TasbihStep("", it.text, it.count, it.cueEvery, it.cue) }
}

object Wazifas {
    const val MAX = 6
    const val MAX_ITEMS = 12
    const val MAX_COUNT = 10_000

    /** দ্রুত যোগ করার জন্য পরিচিত যিকির */
    val PRESETS = listOf(
        "লা ইলাহা ইল্লাল্লাহ",
        "আল্লাহ",
        "দরুদ শরীফ",
        "আস্তাগফিরুল্লাহ",
        "সুবহানাল্লাহ",
        "আলহামদুলিল্লাহ",
        "আল্লাহু আকবার",
        "সুবহানাল্লাহি ওয়া বিহামদিহি",
        "লা হাওলা ওয়ালা কুওয়াতা ইল্লা বিল্লাহ",
    )

    /** উদাহরণ — "প্রথম সবক": ২০০ লা ইলাহা ইল্লাল্লাহ, ২০০ আল্লাহ, ১০০ দরুদ */
    val EXAMPLE = listOf(WazifaItem("লা ইলাহা ইল্লাল্লাহ", 200), WazifaItem("আল্লাহ", 200), WazifaItem("দরুদ শরীফ", 100))

    /** বাছাই আর সংখ্যার সীমা ঠিক রেখে পরিষ্কার করা */
    fun clean(w: Wazifa): Wazifa = w.copy(
        title = w.title.trim().take(40).ifBlank { "উস্তাদের আমল" },
        from = w.from.trim().take(40),
        items = w.items.map { it.copy(text = it.text.trim().take(80), count = it.count.coerceIn(0, MAX_COUNT), cueEvery = it.cueEvery.coerceIn(0, it.count.coerceIn(0, MAX_COUNT)), cue = it.cue.trim().take(60)) }
            .filter { it.text.isNotBlank() && it.count > 0 }.take(MAX_ITEMS),
        times = w.times.distinct().sorted().take(3),
    )

    /** প্রতিটি ওজিফার প্রতিটি সময়ে একটা ডাক — slot = ওজিফার ক্রম*৩ + সময়ের ক্রম (সর্বোচ্চ ৯টা) */
    fun plan(date: LocalDate, list: List<Wazifa>, zone: ZoneId, done: Set<String> = emptySet()): List<PlannedNotif> {
        val out = ArrayList<PlannedNotif>()
        list.take(3).forEachIndexed { i, w ->
            if (doneKey(date, w.id) in done) return@forEachIndexed
            w.times.take(3).forEachIndexed { j, t -> out += PlannedNotif(date, null, NotifKind.WAZIFA, date.atTime(t).atZone(zone), slot = i * 3 + j) }
        }
        return out
    }

    fun doneKey(date: LocalDate, id: String) = "$date|W:$id"

    /** ডাক বাজলে কোন ওজিফা — slot থেকে */
    fun bySlot(list: List<Wazifa>, slot: Int): Wazifa? = list.take(3).getOrNull(slot / 3)

    const val NOTE = "উস্তাদের দেওয়া আমল তাঁর নির্দেশনা অনুযায়ী করুন; সংখ্যা বা নিয়মে প্রশ্ন থাকলে তাঁকেই জিজ্ঞেস করুন। সাথে সকাল-সন্ধ্যার মাসনুন আযকারও ধরে রাখুন।"
}

// ---------------------------------------------------------------------
// দাওয়াত ও তাবলিগ — মসজিদ আবাদের মেহনত
// ---------------------------------------------------------------------

/** দৈনিক/সাপ্তাহিক কাজগুলো */
enum class TablighTask(val bn: String, val hint: String) {
    MASHWARA("মসজিদে দৈনিক মাশওয়ারা", "সবাই একসাথে — কে কোন কাজ করবেন"),
    TALIM_MASJID("মসজিদে তালিম", "ফাজায়েলের কিতাব থেকে"),
    TALIM_HOME("ঘরে তালিম", "পরিবারের সবাইকে নিয়ে"),
    MEHNAT("দাওয়াতের মেহনত", "দৈনিক আড়াই ঘণ্টা — না পারলে যতটুকু পারি"),
    GASHT("গাশত", "সাপ্তাহিক — আসর থেকে মাগরিব"),
    MASHWARA_HOME("ঘরে মাশওয়ারা", "প্রয়োজনমতো — দৈনিক নয়"),
    // v0.28
    HALQA("হালকার মাশওয়ারা", "সাপ্তাহিক — হালকার সব মসজিদের সাথীরা একসাথে"),
}

data class TablighSettings(
    val enabled: Boolean = false,
    /** কোন নামাজের পর মসজিদের মাশওয়ারা; null = ডাক নেই */
    val mashwaraAfter: Prayer? = Prayer.FAJR,
    /** কোন নামাজের পর মসজিদের তালিম; null = ডাক নেই */
    val talimMasjidAfter: Prayer? = Prayer.ASR,
    /** ঘরের তালিমের সময়; null = ডাক নেই */
    val talimHomeAt: LocalTime? = LocalTime.of(21, 0),
    /** দৈনিক মেহনতের লক্ষ্য (মিনিট) — মূল লক্ষ্য আড়াই ঘণ্টা */
    val mehnatTargetMin: Int = 150,
    /** নিজের মসজিদের গাশতের দিন */
    val gashtOwn: DayOfWeek? = null,
    /** v0.26: অন্য মসজিদের গাশত — একাধিক দিন, প্রতিটায় মসজিদের নাম (খালি = "অন্য মসজিদে") */
    val gashtOther: Map<DayOfWeek, String> = emptyMap(),
    /** আসরের কত মিনিট আগে গাশতের কথা মনে করাবে */
    val gashtLeadMin: Int = 20,
    /** আল্লাহর রাস্তায় বের হওয়ার শুরুর তারিখ */
    val khurujStart: LocalDate? = null,
    /** কত দিন (৩ দিন, ১০ দিন, ৪০ দিন…) */
    val khurujDays: Int = 3,
    /** v0.28: সাপ্তাহিক হালকার মাশওয়ারা — দিন (null = ডাক নেই), কোন নামাজের পর, কোন মসজিদে */
    val halqaDay: DayOfWeek? = null,
    val halqaAfter: Prayer = Prayer.FAJR,
    val halqaPlace: String = "",
)

object Tabligh {
    /** নামাজের পর ডাক — জামাত থাকলে জামাতের এত মিনিট পরে, নইলে ওয়াক্ত শুরুর এত মিনিট পরে */
    const val AFTER_JAMAAT_MIN = 12L
    const val AFTER_START_MIN = 25L
    /** বের হওয়ার আগের রাতে প্রস্তুতির ডাক */
    val KHURUJ_EVE_AT: LocalTime = LocalTime.of(20, 30)
    /** বের হওয়ার দিন সকালে */
    val KHURUJ_DAY_AT: LocalTime = LocalTime.of(7, 0)

    fun khurujEnd(s: TablighSettings): LocalDate? = s.khurujStart?.plusDays((s.khurujDays.coerceIn(1, 120) - 1).toLong())

    /** এই দিনটা কি আল্লাহর রাস্তায় বের হওয়ার মধ্যে — তখন অফিস/গ্যাস/ব্যায়ামের ডাক চুপ */
    fun inKhuruj(s: TablighSettings?, date: LocalDate): Boolean {
        if (s == null || !s.enabled) return false
        val a = s.khurujStart ?: return false
        val b = khurujEnd(s) ?: return false
        return !date.isBefore(a) && !date.isAfter(b)
    }

    fun isGashtDay(s: TablighSettings, date: LocalDate): Boolean = date.dayOfWeek == s.gashtOwn || date.dayOfWeek in s.gashtOther

    /** আজকের গাশত কোন মসজিদে */
    fun gashtWhere(s: TablighSettings, date: LocalDate): String? = when (val d = date.dayOfWeek) {
        s.gashtOwn -> "নিজের মসজিদে"
        in s.gashtOther -> s.gashtOther[d].orEmpty().trim().let { if (it.isBlank()) "অন্য মসজিদে" else "$it মসজিদে".replace("মসজিদ মসজিদে", "মসজিদে") }
        else -> null
    }

    fun isHalqaDay(s: TablighSettings, date: LocalDate): Boolean = s.halqaDay != null && date.dayOfWeek == s.halqaDay

    /** "ফজর বাদ কৌতুলি মসজিদে" */
    fun halqaWhen(s: TablighSettings): String {
        val place = s.halqaPlace.trim().let { if (it.isBlank()) "" else " " + ("$it মসজিদে").replace("মসজিদ মসজিদে", "মসজিদে") }
        return "${s.halqaAfter.bn} বাদ$place"
    }

    /** আগের রাতে ইশার কত পরে */
    const val HALQA_EVE_AFTER_ISHA_MIN = 60L

    /** সপ্তাহে কয়টা গাশত ঠিক করা আছে */
    fun gashtPerWeek(s: TablighSettings): Int = (s.gashtOther.keys + listOfNotNull(s.gashtOwn)).toSet().size

    /** "3=বড় মসজিদ;5=" — নাম থেকে ; আর = বাদ */
    fun encodeOther(m: Map<DayOfWeek, String>): String =
        m.entries.sortedBy { it.key.value }.joinToString(";") { "${it.key.value}=${it.value.replace(";", " ").replace("=", " ").trim()}" }

    fun decodeOther(s: String?): Map<DayOfWeek, String> = s.orEmpty().split(';').mapNotNull { part ->
        val i = part.indexOf('=')
        if (i <= 0) return@mapNotNull null
        part.substring(0, i).toIntOrNull()?.takeIf { it in 1..7 }?.let { DayOfWeek.of(it) to part.substring(i + 1) }
    }.toMap()

    private fun afterPrayer(date: LocalDate, p: Prayer, w: Map<Prayer, PrayerWindow>, jamaat: Map<Pair<LocalDate, Prayer>, JamaatTime>): ZonedDateTime? {
        val win = w[p] ?: return null
        return jamaat[date to p]?.at?.plusMinutes(AFTER_JAMAAT_MIN) ?: win.start.plusMinutes(AFTER_START_MIN)
    }

    fun plan(
        date: LocalDate, s: TablighSettings, windows: List<PrayerWindow>,
        jamaat: Map<Pair<LocalDate, Prayer>, JamaatTime>, zone: ZoneId,
    ): List<PlannedNotif> {
        if (!s.enabled) return emptyList()
        val w = windows.associateBy { it.prayer }
        val out = ArrayList<PlannedNotif>()
        val away = inKhuruj(s, date)
        // বের হওয়ার দিনগুলোতে জামাতের সাথেই থাকেন — মহল্লার রুটিনের ডাক নয়
        if (!away) {
            s.mashwaraAfter?.let { p -> afterPrayer(date, p, w, jamaat)?.let { out += PlannedNotif(date, null, NotifKind.TABLIGH_MASHWARA, it) } }
            s.talimMasjidAfter?.let { p ->
                afterPrayer(date, p, w, jamaat)?.let { t ->
                    // একই নামাজের পর দুটো হলে তালিম ৩ মিনিট পরে
                    val at = if (p == s.mashwaraAfter) t.plusMinutes(3) else t
                    out += PlannedNotif(date, null, NotifKind.TABLIGH_TALIM_MASJID, at)
                }
            }
            s.talimHomeAt?.let { out += PlannedNotif(date, null, NotifKind.TABLIGH_TALIM_HOME, date.atTime(it).atZone(zone)) }
            if (isGashtDay(s, date)) {
                w[Prayer.ASR]?.let { asr -> out += PlannedNotif(date, null, NotifKind.TABLIGH_GASHT, asr.start.minusMinutes(s.gashtLeadMin.toLong().coerceIn(0, 120))) }
            }
            // v0.28: হালকার মাশওয়ারা — আগের রাতে (slot 0) আর সেদিন নামাজের সময় (slot 1)
            if (s.halqaDay != null && date.plusDays(1).dayOfWeek == s.halqaDay && !inKhuruj(s, date.plusDays(1)))
                w[Prayer.ISHA]?.let { out += PlannedNotif(date, null, NotifKind.TABLIGH_HALQA, it.start.plusMinutes(HALQA_EVE_AFTER_ISHA_MIN), slot = 0) }
            if (isHalqaDay(s, date))
                w[s.halqaAfter]?.let { out += PlannedNotif(date, null, NotifKind.TABLIGH_HALQA, (jamaat[date to s.halqaAfter]?.at ?: it.start).minusMinutes(10), slot = 1) }
        }
        s.khurujStart?.let { start ->
            if (date == start.minusDays(1)) out += PlannedNotif(date, null, NotifKind.TABLIGH_KHURUJ, date.atTime(KHURUJ_EVE_AT).atZone(zone), slot = 0)
            if (date == start) out += PlannedNotif(date, null, NotifKind.TABLIGH_KHURUJ, date.atTime(KHURUJ_DAY_AT).atZone(zone), slot = 1)
        }
        return out
    }

    // ---------- হিসাব ----------
    /** শেষ ৭ দিনে কোন কাজ কত দিন */
    fun weekCount(log: Map<LocalDate, Set<TablighTask>>, task: TablighTask, today: LocalDate): Int =
        (0L..6L).count { task in log[today.minusDays(it)].orEmpty() }

    /** এ সপ্তাহে (শনিবার থেকে) কয়টা গাশত হয়েছে */
    fun gashtThisWeek(log: Map<LocalDate, Set<TablighTask>>, today: LocalDate): Int {
        val back = (today.dayOfWeek.value - DayOfWeek.SATURDAY.value + 7) % 7
        return (0..back).count { TablighTask.GASHT in log[today.minusDays(it.toLong())].orEmpty() }
    }

    /** শেষ ৭ দিনের গড় মেহনত (মিনিট) */
    fun mehnatAvg(min: Map<LocalDate, Int>, today: LocalDate): Int = (0L..6L).sumOf { min[today.minusDays(it)] ?: 0 } / 7

    /** এ মাসে আল্লাহর রাস্তায় বের হওয়া হয়েছে / ঠিক করা আছে কি না */
    fun khurujThisMonth(s: TablighSettings, done: Set<YearMonth>, today: LocalDate): String {
        val ym = YearMonth.from(today)
        val start = s.khurujStart
        return when {
            ym in done -> "এ মাসে বের হওয়া হয়েছে — আলহামদুলিল্লাহ"
            start != null && !today.isAfter(khurujEnd(s)) && !start.isBefore(today) -> "তারিখ ঠিক আছে: ${Bn.date(start)} থেকে ${Bn.num(s.khurujDays)} দিন"
            start != null && inKhuruj(s, today) -> "এখন আল্লাহর রাস্তায় — আল্লাহ কবুল করুন"
            else -> "এ মাসের তারিখ এখনো ঠিক হয়নি"
        }
    }

    // ---------- দলিল (সব সহিহ; তারতিবটা মুরুব্বিদের অভিজ্ঞতা থেকে, ফরজ নয়) ----------
    val PROOFS: Map<TablighTask?, List<Dhikr.Proof>> = mapOf(
        null to listOf(
            Dhikr.Proof("তোমাদের মধ্যে এমন একদল থাকা চাই, যারা কল্যাণের দিকে ডাকবে, সৎকাজের আদেশ দেবে, অসৎকাজে নিষেধ করবে — তারাই সফল।", "সূরা আলে ইমরান ৩:১০৪"),
            Dhikr.Proof("তার কথার চেয়ে উত্তম কথা আর কার, যে আল্লাহর দিকে ডাকে, নিজে নেক আমল করে আর বলে: আমি মুসলিমদের একজন।", "সূরা ফুসসিলাত ৪১:৩৩"),
            Dhikr.Proof("আমার পক্ষ থেকে পৌঁছে দাও, একটা আয়াত হলেও।", "সহিহ বুখারি ৩৪৬১"),
            Dhikr.Proof("তোমার মাধ্যমে আল্লাহ একজন মানুষকেও হিদায়াত দিলে, তা তোমার জন্য লাল উটের চেয়েও উত্তম।", "সহিহ বুখারি ৩০০৯, সহিহ মুসলিম ২৪০৬"),
            Dhikr.Proof("যে ভালো কাজের পথ দেখায়, সে কাজটি যে করে তার সমান সওয়াব পায়।", "সহিহ মুসলিম ১৮৯৩"),
        ),
        TablighTask.MASHWARA to listOf(
            Dhikr.Proof("আর তাদের কাজ চলে পরস্পরের পরামর্শে।", "সূরা আশ-শূরা ৪২:৩৮"),
            Dhikr.Proof("কাজের ব্যাপারে তাদের সাথে পরামর্শ করো; সিদ্ধান্ত নিলে আল্লাহর ওপর ভরসা করো।", "সূরা আলে ইমরান ৩:১৫৯"),
        ),
        TablighTask.TALIM_MASJID to listOf(
            Dhikr.Proof("যখনই কোনো দল আল্লাহর ঘরে একত্র হয়ে কিতাব পড়ে ও পরস্পর আলোচনা করে, তাদের ওপর প্রশান্তি নামে, রহমত ঢেকে নেয়, ফেরেশতারা ঘিরে রাখে, আর আল্লাহ তাঁর কাছের ফেরেশতাদের কাছে তাদের কথা বলেন।", "সহিহ মুসলিম ২৬৯৯"),
        ),
        TablighTask.TALIM_HOME to listOf(
            Dhikr.Proof("হে মুমিনগণ, নিজেদের আর পরিবারকে আগুন থেকে বাঁচাও।", "সূরা আত-তাহরিম ৬৬:৬"),
            Dhikr.Proof("তোমাদের ঘরকে কবর বানিয়ো না।", "সহিহ মুসলিম ৭৮০"),
        ),
        TablighTask.MEHNAT to listOf(
            Dhikr.Proof("তোমরা শ্রেষ্ঠ উম্মত, মানুষের কল্যাণে তোমাদের বের করা হয়েছে — সৎকাজের আদেশ দাও, অসৎকাজে নিষেধ করো।", "সূরা আলে ইমরান ৩:১১০"),
        ),
        TablighTask.GASHT to listOf(
            Dhikr.Proof("এক ব্যক্তি আল্লাহর জন্য অন্য গ্রামে এক ভাইকে দেখতে গেলেন; পথে ফেরেশতা জানালেন — আল্লাহ তোমাকে ভালোবাসেন, যেমন তুমি তাকে আল্লাহর জন্য ভালোবেসেছ।", "সহিহ মুসলিম ২৫৬৭"),
            Dhikr.Proof("যে ইলমের খোঁজে কোনো পথে চলে, আল্লাহ তার জন্য জান্নাতের পথ সহজ করে দেন।", "সহিহ মুসলিম ২৬৯৯"),
        ),
    )

    const val NOTE = "৫ কাজ, গাশত, মাসে ৩ দিন — এগুলো তাবলিগের মুরুব্বিদের দেওয়া তারতিব; নিজের মসজিদের জিম্মাদার/মুরুব্বির সাথে মাশওয়ারা করে চলুন। দলিলগুলো দাওয়াতের সাধারণ ফজিলতের — আলেমের রিভিউয়ের অপেক্ষায়।"

    val KHURUJ_PREP = listOf(
        "পরিবারের খরচ ও প্রয়োজন গুছিয়ে দিন, তাদের মাশওয়ারায় রাখুন",
        "অফিস/কাজের ছুটি নিশ্চিত, দায়িত্ব কাউকে বুঝিয়ে দিন",
        "বিছানা, প্লেট-গ্লাস, মিসওয়াক, প্রয়োজনীয় ওষুধ",
        "নিজের খরচের টাকা — নিজের পকেট থেকে",
        "জামাতের আমির ও সাথীদের সাথে মাশওয়ারা; নিয়ত খাঁটি করা",
    )
}
