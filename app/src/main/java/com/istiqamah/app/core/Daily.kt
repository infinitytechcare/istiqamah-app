package com.istiqamah.app.core

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// =====================================================================
// v0.19: দৈনন্দিন সহায়ক
//  • রান্নার গ্যাসের সময়সূচি — লাইনের গ্যাস যে সময়ে আসে, তার ডাক
//  • পছন্দের সময়ে ব্যায়াম — নামাজের কাছে পড়লে নামাজের পরে সরে
//  • জুমার দিন আসরের পর দরুদ
// =====================================================================

/** গ্যাস আসার একটা সময় (যেমন সকাল ৬টা–৮টা) */
data class GasSlot(val start: LocalTime, val end: LocalTime, val on: Boolean = true)

data class GasSettings(
    val slots: List<GasSlot> = DEFAULT_SLOTS,
    /** গ্যাস আসার কত মিনিট আগে প্রস্তুতির ডাক (0 = নেই) */
    val beforeMin: Int = 10,
    /** গ্যাস চলে যাওয়ার কত মিনিট আগে "রান্না শেষ করুন" (0 = নেই) */
    val endWarnMin: Int = 20,
) {
    companion object {
        val DEFAULT_SLOTS = listOf(
            GasSlot(LocalTime.of(6, 0), LocalTime.of(8, 0)),
            GasSlot(LocalTime.of(15, 0), LocalTime.of(16, 0)),
            GasSlot(LocalTime.of(22, 0), LocalTime.of(23, 59)),
        )
    }
}

/** পছন্দের সময়ে ব্যায়ামের ডাক */
data class ExerciseTime(
    val at: LocalTime = LocalTime.of(16, 30),
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
)

object Daily {
    /** নামাজের এত মিনিটের মধ্যে পড়লে ব্যায়ামের ডাক নামাজের পরে সরে যায় */
    const val PRAYER_GAP_MIN = 15L
    /** সরে গেলে ওয়াক্ত শুরুর এত মিনিট পরে */
    const val AFTER_PRAYER_MIN = 30L

    /** একটা স্লটের ডাকগুলো: আগে, শুরু, শেষ হওয়ার আগে */
    fun gasPlan(date: LocalDate, g: GasSettings, zone: ZoneId): List<PlannedNotif> {
        val out = ArrayList<PlannedNotif>()
        g.slots.filter { it.on && it.end.isAfter(it.start) }.take(9).forEachIndexed { i, s ->
            val start = date.atTime(s.start).atZone(zone)
            val end = date.atTime(s.end).atZone(zone)
            if (g.beforeMin > 0) out += PlannedNotif(date, null, NotifKind.GAS_BEFORE, start.minusMinutes(g.beforeMin.toLong()), slot = i)
            out += PlannedNotif(date, null, NotifKind.GAS_START, start, slot = i)
            val warn = end.minusMinutes(g.endWarnMin.toLong())
            if (g.endWarnMin > 0 && warn.isAfter(start.plusMinutes(10))) out += PlannedNotif(date, null, NotifKind.GAS_END_SOON, warn, slot = i)
        }
        return out
    }

    /** গ্যাসের কোন স্লট এখন চলছে বা [at]-এ শুরু হচ্ছে */
    fun gasSlotAt(g: GasSettings, at: LocalTime): GasSlot? =
        g.slots.filter { it.on }.minByOrNull { s ->
            when {
                !at.isBefore(s.start) && at.isBefore(s.end) -> 0L
                else -> Math.abs(Duration.between(at, s.start).toMinutes())
            }
        }

    /** গ্যাসের সময়ের মাঝে কোন ওয়াক্ত শুরু হয় — নোটিফিকেশনে মনে করাতে */
    fun prayerInside(date: LocalDate, s: GasSlot, windows: List<PrayerWindow>, zone: ZoneId): Prayer? {
        val a = date.atTime(s.start).atZone(zone)
        val b = date.atTime(s.end).atZone(zone)
        return windows.firstOrNull { !it.start.isBefore(a) && it.start.isBefore(b) }?.prayer
    }

    /**
     * ব্যায়ামের সময় — নামাজের শুরু বা জামাতের [PRAYER_GAP_MIN] মিনিটের মধ্যে পড়লে
     * সেই ওয়াক্ত শুরুর (জামাত থাকলে জামাতের) [AFTER_PRAYER_MIN] মিনিট পরে।
     */
    fun exerciseAt(
        date: LocalDate, e: ExerciseTime, windows: List<PrayerWindow>,
        jamaat: Map<Pair<LocalDate, Prayer>, JamaatTime>, zone: ZoneId,
    ): ZonedDateTime? {
        if (date.dayOfWeek !in e.days) return null
        val t = date.atTime(e.at).atZone(zone)
        for (w in windows) {
            val anchor = jamaat[date to w.prayer]?.at ?: w.start
            val nearStart = Math.abs(Duration.between(w.start, t).toMinutes()) < PRAYER_GAP_MIN
            val nearJamaat = Math.abs(Duration.between(anchor, t).toMinutes()) < PRAYER_GAP_MIN
            val betweenStartAndJamaat = !t.isBefore(w.start) && t.isBefore(anchor)
            if (nearStart || nearJamaat || betweenStartAndJamaat) return anchor.plusMinutes(AFTER_PRAYER_MIN)
        }
        return t
    }

    /** জুমার দিন আসরের পরের দরুদের ডাক: জামাত থাকলে জামাতের ১৫ মিনিট পরে, নইলে আসর শুরুর ২৫ মিনিট পরে */
    fun jumuahDuroodAt(date: LocalDate, asr: PrayerWindow, jamaat: JamaatTime?): ZonedDateTime? {
        if (date.dayOfWeek != DayOfWeek.FRIDAY) return null
        val t = jamaat?.at?.plusMinutes(15) ?: asr.start.plusMinutes(25)
        return if (t.isBefore(asr.end.minusMinutes(20))) t else null
    }
}

// ---------------------------------------------------------------------
// যিকির — "দুটি অভ্যাস সহজ, কিন্তু আমলকারী কম"
// ---------------------------------------------------------------------

data class TasbihStep(val arabic: String, val bn: String, val count: Int, val cueEvery: Int = 0, val cue: String = "")

/**
 * v0.26: চোখ না দেখেও টের পাওয়ার সংকেত।
 * STEP_DONE = একটা ধাপ শেষ, ALL_DONE = পুরো আমল শেষ, CUE = নিজের লেখা নির্দেশ, MARK = মাঝের চিহ্ন (৩৩/৫০/১০০…)।
 */
enum class CounterSignal { STEP_DONE, ALL_DONE, CUE, MARK, HALF }

object CounterCue {
    /** সেটিংসে বাছাইয়ের জন্য মাঝের চিহ্ন */
    val MARK_CHOICES = listOf(10, 33, 50, 100)

    fun halfOf(total: Int): Int = (total + 1) / 2

    /**
     * এক ট্যাপের পর কোন সংকেত — [count] নতুন সংখ্যা (এই ধাপে), [lastStep] শেষ ধাপ কিনা।
     * অগ্রাধিকার: শেষ > ধাপ শেষ > নিজের নির্দেশ > মাঝের চিহ্ন।
     */
    fun after(step: TasbihStep, count: Int, lastStep: Boolean, marks: Set<Int>, half: Boolean = false): CounterSignal? = when {
        count >= step.count -> if (lastStep) CounterSignal.ALL_DONE else CounterSignal.STEP_DONE
        step.cueEvery > 0 && count > 0 && count % step.cueEvery == 0 -> CounterSignal.CUE
        // v0.27: অর্ধেক — যত বারেরই হোক (১০-এর কম হলে নয়, বিজোড় হলে ওপরের দিকে: ৩৩ → ১৭)
        half && step.count >= 10 && count == halfOf(step.count) -> CounterSignal.HALF
        count > 0 && marks.any { it > 0 && count % it == 0 } -> CounterSignal.MARK
        else -> null
    }
}

enum class DhikrSet(val bn: String) {
    AFTER_PRAYER_EASY("নামাজের পর (সহজ ১০-১০-১০)"), AFTER_PRAYER_FULL("নামাজের পর (৩৩-৩৩-৩৪)"), SLEEP("ঘুমের সময় (৩৩-৩৩-৩৪)"), DUROOD_80("জুমার দিন আসরের পর দরুদ (৮০)"),
    // v0.21
    NAR_7("ফজর ও মাগরিবের পর — জাহান্নাম থেকে মুক্তি (৭)"), MARKET("বাজারে ঢুকে দোয়া"), TWO_WORDS("দুটি প্রিয় বাক্য (১০০)"),
}

object Dhikr {
    private fun three(n1: Int, n2: Int, n3: Int) = listOf(
        TasbihStep("سُبْحَانَ اللَّهِ", "সুবহানাল্লাহ", n1),
        TasbihStep("الْحَمْدُ لِلَّهِ", "আলহামদুলিল্লাহ", n2),
        TasbihStep("اللَّهُ أَكْبَرُ", "আল্লাহু আকবার", n3),
    )

    const val DUROOD_AR = "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ النَّبِيِّ الْأُمِّيِّ وَعَلَى آلِهِ وَسَلِّمْ تَسْلِيمًا"
    const val DUROOD_BN = "আল্লাহুম্মা সাল্লি আলা মুহাম্মাদিনিন নাবিয়্যিল উম্মিয়্যি ওয়া আলা আলিহি ওয়া সাল্লিম তাসলিমা"

    fun steps(s: DhikrSet): List<TasbihStep> = when (s) {
        DhikrSet.AFTER_PRAYER_EASY -> three(10, 10, 10)
        DhikrSet.AFTER_PRAYER_FULL -> three(33, 33, 34)
        DhikrSet.SLEEP -> three(33, 33, 34)
        DhikrSet.DUROOD_80 -> listOf(TasbihStep(DUROOD_AR, DUROOD_BN, 80))
        DhikrSet.NAR_7 -> listOf(TasbihStep(NAR_AR, NAR_BN, 7))
        DhikrSet.MARKET -> listOf(TasbihStep(MARKET_AR, MARKET_BN, 1))
        DhikrSet.TWO_WORDS -> listOf(TasbihStep(TWO_WORDS_AR, TWO_WORDS_BN, 100))
    }

    const val NAR_AR = "اللَّهُمَّ أَجِرْنِي مِنَ النَّارِ"
    const val NAR_BN = "আল্লাহুম্মা আজিরনি মিনান নার — হে আল্লাহ, আমাকে জাহান্নাম থেকে রক্ষা করুন"
    const val MARKET_AR = "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، يُحْيِي وَيُمِيتُ، وَهُوَ حَيٌّ لَا يَمُوتُ، بِيَدِهِ الْخَيْرُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ"
    const val MARKET_BN = "লা ইলাহা ইল্লাল্লাহু ওয়াহদাহু লা শারিকা লাহু, লাহুল মুলকু ওয়া লাহুল হামদু, ইউহয়ি ওয়া ইউমিতু, ওয়া হুয়া হাইয়ুন লা ইয়ামুতু, বিয়াদিহিল খাইরু, ওয়া হুয়া আলা কুল্লি শাইয়িন কাদির"
    const val MARKET_MEANING = "আল্লাহ ছাড়া কোনো ইলাহ নেই, তিনি একক, তাঁর কোনো শরিক নেই। রাজত্ব তাঁরই, প্রশংসা তাঁরই। তিনি জীবন দেন ও মৃত্যু দেন, আর তিনি চিরঞ্জীব — কখনো মরবেন না। কল্যাণ তাঁরই হাতে, আর তিনি সবকিছুর ওপর ক্ষমতাবান।"
    const val TWO_WORDS_AR = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ"
    const val TWO_WORDS_BN = "সুবহানাল্লাহি ওয়া বিহামদিহি, সুবহানাল্লাহিল আযিম"

    /** দলিল — grading সহ; দুর্বলটা স্পষ্ট করে চিহ্নিত */
    data class Proof(val text: String, val ref: String, val weak: Boolean = false)

    /** বুখারির শেষ হাদিস + সকাল-সন্ধ্যার ১০০ বার — এক পাঠে দুটোই */
    val TWO_WORDS_PROOFS = listOf(
        Proof("দুটি বাক্য জিহ্বায় হালকা, মিজানে ভারী, দয়াময়ের কাছে প্রিয়: সুবহানাল্লাহি ওয়া বিহামদিহি, সুবহানাল্লাহিল আযিম।", "সহিহ বুখারি ৭৫৬৩ (বুখারির শেষ হাদিস), সহিহ মুসলিম ২৬৯৪"),
        Proof("যে সকালে ও সন্ধ্যায় ১০০ বার সুবহানাল্লাহি ওয়া বিহামদিহি বলে, কিয়ামতের দিন কেউ এর চেয়ে উত্তম কিছু নিয়ে আসবে না — শুধু সে ছাড়া যে সমান বা বেশি বলেছে।", "সহিহ মুসলিম ২৬৯২"),
        Proof("যে দিনে ১০০ বার সুবহানাল্লাহি ওয়া বিহামদিহি বলে, তার গুনাহ সমুদ্রের ফেনার সমান হলেও মাফ করা হয়।", "সহিহ বুখারি ৬৪০৫"),
        Proof("যে সুবহানাল্লাহিল আযিম ওয়া বিহামদিহি বলে, তার জন্য জান্নাতে একটি খেজুর গাছ লাগানো হয়।", "জামে তিরমিযি ৩৪৬৪ (হাসান সহিহ)"),
    )

    val PROOFS: Map<DhikrSet, List<Proof>> = mapOf(
        DhikrSet.AFTER_PRAYER_EASY to listOf(
            Proof("দুটি অভ্যাস — যে মুসলিম এগুলো ধরে রাখবে সে জান্নাতে যাবে; দুটোই সহজ, কিন্তু আমলকারী কম: প্রতি নামাজের পর ১০ বার সুবহানাল্লাহ, ১০ বার আলহামদুলিল্লাহ, ১০ বার আল্লাহু আকবার — জিহ্বায় দেড়শ, মিজানে দেড় হাজার; আর ঘুমের সময় ৩৩-৩৩-৩৪ — জিহ্বায় একশ, মিজানে এক হাজার।", "সুনানে আবু দাউদ ৫০৬৫, জামে তিরমিযি ৩৪১০ (সহিহ)"),
            Proof("যে প্রতি ফরজ নামাজের পর আয়াতুল কুরসি পড়ে, মৃত্যু ছাড়া তার জান্নাতে যাওয়ার আর কোনো বাধা নেই।", "সুনানে নাসায়ি আল-কুবরা (ইবনে হিব্বান ও আলবানি: সহিহ)"),
        ),
        DhikrSet.AFTER_PRAYER_FULL to listOf(
            Proof("প্রতি নামাজের পর ৩৩ বার সুবহানাল্লাহ, ৩৩ বার আলহামদুলিল্লাহ, ৩৩ বার আল্লাহু আকবার, আর একবার লা ইলাহা ইল্লাল্লাহু ওয়াহদাহু… — সমুদ্রের ফেনার সমান গুনাহও মাফ হয়।", "সহিহ মুসলিম ৫৯৭"),
            Proof("যে প্রতি ফরজ নামাজের পর আয়াতুল কুরসি পড়ে, মৃত্যু ছাড়া তার জান্নাতে যাওয়ার আর কোনো বাধা নেই।", "সুনানে নাসায়ি আল-কুবরা (ইবনে হিব্বান ও আলবানি: সহিহ)"),
        ),
        DhikrSet.SLEEP to listOf(
            Proof("ঘুমের সময় ৩৩ বার সুবহানাল্লাহ, ৩৩ বার আলহামদুলিল্লাহ, ৩৪ বার আল্লাহু আকবার — নবী করিম ﷺ ফাতিমা ও আলী (রা.)-কে শিখিয়ে বলেছেন, এটা তোমাদের জন্য খাদেমের চেয়ে উত্তম।", "সহিহ বুখারি ৩৭০৫, সহিহ মুসলিম ২৭২৭"),
            Proof("ঘুমের আগে আয়াতুল কুরসি পড়লে সকাল পর্যন্ত আল্লাহর পক্ষ থেকে একজন পাহারাদার থাকে, শয়তান কাছে আসে না।", "সহিহ বুখারি ২৩১১"),
        ),
        DhikrSet.DUROOD_80 to listOf(
            Proof("জুমার দিন আমার ওপর বেশি বেশি দরুদ পড়ো, কারণ তোমাদের দরুদ আমার কাছে পেশ করা হয়।", "সুনানে আবু দাউদ ১০৪৭ (সহিহ)"),
            Proof("জুমার দিনে একটা মুহূর্ত আছে, তখন আল্লাহর কাছে যা চাওয়া হয় তিনি দেন — তা আসরের পরের শেষ সময়ে খোঁজো।", "সুনানে আবু দাউদ ১০৪৮ (সহিহ)"),
            Proof("জুমার দিন আসরের পর জায়গা থেকে ওঠার আগে ৮০ বার এই দরুদ পড়লে ৮০ বছরের গুনাহ মাফ হয় এবং ৮০ বছরের ইবাদতের সওয়াব লেখা হয়।", "ইবনে শাহিন ও ইবনে বাশকুওয়াল; আল-কাওলুল বাদি' (সাখাভি) — ফজিলতের বর্ণনা, সনদ দুর্বল", weak = true),
        ),
        DhikrSet.NAR_7 to listOf(
            Proof("যে আল্লাহর কাছে তিনবার জান্নাত চায়, জান্নাত বলে: হে আল্লাহ, তাকে জান্নাতে প্রবেশ করান। আর যে তিনবার জাহান্নাম থেকে আশ্রয় চায়, জাহান্নাম বলে: হে আল্লাহ, তাকে জাহান্নাম থেকে রক্ষা করুন।", "জামে তিরমিযি ২৫৭২, সুনানে ইবনে মাজাহ ৪৩৪০ (সহিহ)"),
            Proof("ফজরের নামাজ শেষে কারো সাথে কথা বলার আগে সাতবার বলো: আল্লাহুম্মা আজিরনি মিনান নার — সেদিন মারা গেলে আল্লাহ তোমার জন্য জাহান্নাম থেকে মুক্তি লিখে দেবেন। মাগরিবের পরও একইভাবে — সেই রাতে মারা গেলে একই।", "সুনানে আবু দাউদ ৫০৭৯ — ইবনে হিব্বান সহিহ, ইবনে হাজার হাসান বলেছেন; আলবানি দুর্বল বলেছেন (সিলসিলা দয়িফা ১৬২৪)", weak = true),
        ),
        DhikrSet.MARKET to listOf(
            Proof("যে বাজারে প্রবেশ করে এই দোয়া পড়ে, আল্লাহ তার জন্য দশ লক্ষ নেকি লেখেন, দশ লক্ষ গুনাহ মুছে দেন, দশ লক্ষ মর্যাদা বাড়ান (এক বর্ণনায়: আর জান্নাতে তার জন্য একটি ঘর বানান)।", "জামে তিরমিযি ৩৪২৮–৩৪২৯, সুনানে ইবনে মাজাহ ২২৩৫ — আলবানি হাসান বলেছেন; কিছু মুহাদ্দিসের মতে দুর্বল", weak = true),
            Proof("আল্লাহর কাছে সবচেয়ে প্রিয় জায়গা মসজিদ, আর সবচেয়ে অপছন্দের জায়গা বাজার।", "সহিহ মুসলিম ৬৭১"),
        ),
        DhikrSet.TWO_WORDS to TWO_WORDS_PROOFS,
    )

    /** আয়াতুল কুরসি — ২:২৫৫ */
    val AYATUL_KURSI = AyahRef(2, 255)

    /** দুর্বল/মতভেদপূর্ণ বর্ণনার নিচে যে ব্যাখ্যা দেখাই */
    fun weakNote(s: DhikrSet): String? = when (s) {
        DhikrSet.DUROOD_80 -> "হলুদ অংশটা ফজিলতের বর্ণনা — সনদ দুর্বল, তবে জাল নয়; আলেমদের মতে ফজিলতের ক্ষেত্রে আমল করা যায়। মূল ভিত্তি ওপরের সহিহ হাদিস দুটি।"
        DhikrSet.NAR_7 -> "হলুদ হাদিসটির সনদ নিয়ে মুহাদ্দিসদের মতভেদ আছে — কেউ হাসান, কেউ দুর্বল বলেছেন। জাহান্নাম থেকে আশ্রয় চাওয়ার মূল ভিত্তি ওপরের সহিহ হাদিস, আর দোয়াটির অর্থ নিজেই সুন্দর।"
        DhikrSet.MARKET -> "হলুদ হাদিসটি হাসান — কিছু মুহাদ্দিসের মতে দুর্বল। বাজার গাফিলতির জায়গা; সেখানে আল্লাহকে স্মরণ করা নিজেই বড় আমল।"
        else -> null
    }
}

// ---------------------------------------------------------------------
// v0.21: প্রতি নামাজের পর আলাদা চেকমার্ক — ১০-১০-১০ তাসবিহ, আয়াতুল কুরসি,
// আর ফজর-মাগরিবের পর ৭ বার "আজিরনি মিনান নার"
// ---------------------------------------------------------------------

enum class AfterPrayerItem(val code: String, val bn: String) {
    TASBIH("AP", "তাসবিহ ১০-১০-১০"), KURSI("AK", "আয়াতুল কুরসি"), NAR("NAR", "আজিরনি মিনান নার ৭");

    /** কোন নামাজের পরে প্রযোজ্য */
    fun appliesTo(p: Prayer) = this != NAR || p == Prayer.FAJR || p == Prayer.MAGHRIB
}

object AfterPrayer {
    fun key(d: LocalDate, p: Prayer, item: AfterPrayerItem) = "$d|${item.code}:${p.name}"

    data class Summary(val tasbih: Int, val kursi: Int, val nar: Int)

    fun summary(d: LocalDate, done: Set<String>) = Summary(
        Prayer.entries.count { key(d, it, AfterPrayerItem.TASBIH) in done },
        Prayer.entries.count { key(d, it, AfterPrayerItem.KURSI) in done },
        Prayer.entries.count { AfterPrayerItem.NAR.appliesTo(it) && key(d, it, AfterPrayerItem.NAR) in done },
    )

    /**
     * কাউন্টার শেষ হলে কোন নামাজের ঘরে টিক যাবে: যে ওয়াক্ত চলছে সেটা, নইলে
     * আজকের সর্বশেষ শুরু হওয়া ওয়াক্ত (ইশার পর মাঝরাতে = ইশা)। ফজরের আগে কিছুই না।
     */
    fun currentPrayer(now: ZonedDateTime, windows: List<PrayerWindow>): Prayer? =
        windows.firstOrNull { it.contains(now) }?.prayer
            ?: windows.filter { !it.start.isAfter(now) }.maxByOrNull { it.start }?.prayer

    /** নোটিফিকেশনের বোতামে টিক দেওয়ার পর বাকি কী আছে */
    fun remaining(d: LocalDate, p: Prayer, done: Set<String>, withNar: Boolean): List<AfterPrayerItem> =
        AfterPrayerItem.entries.filter { (it != AfterPrayerItem.NAR || withNar) && it.appliesTo(p) && key(d, p, it) !in done }
}
