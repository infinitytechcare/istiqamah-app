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

data class TasbihStep(val arabic: String, val bn: String, val count: Int)

enum class DhikrSet(val bn: String) { AFTER_PRAYER_EASY("নামাজের পর (সহজ ১০-১০-১০)"), AFTER_PRAYER_FULL("নামাজের পর (৩৩-৩৩-৩৪)"), SLEEP("ঘুমের সময় (৩৩-৩৩-৩৪)"), DUROOD_80("জুমার দিন আসরের পর দরুদ (৮০)") }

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
    }

    /** দলিল — grading সহ; দুর্বলটা স্পষ্ট করে চিহ্নিত */
    data class Proof(val text: String, val ref: String, val weak: Boolean = false)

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
            Proof("ঘুমের সময় ৩৩ বার সুবহানাল্লাহ, ৩৩ বার আলহামদুলিল্লাহ, ৩৪ বার আল্লাহু আকবার — নবী ﷺ ফাতিমা ও আলী (রা.)-কে শিখিয়ে বলেছেন, এটা তোমাদের জন্য খাদেমের চেয়ে উত্তম।", "সহিহ বুখারি ৩৭০৫, সহিহ মুসলিম ২৭২৭"),
            Proof("ঘুমের আগে আয়াতুল কুরসি পড়লে সকাল পর্যন্ত আল্লাহর পক্ষ থেকে একজন পাহারাদার থাকে, শয়তান কাছে আসে না।", "সহিহ বুখারি ২৩১১"),
        ),
        DhikrSet.DUROOD_80 to listOf(
            Proof("জুমার দিন আমার ওপর বেশি বেশি দরুদ পড়ো, কারণ তোমাদের দরুদ আমার কাছে পেশ করা হয়।", "সুনানে আবু দাউদ ১০৪৭ (সহিহ)"),
            Proof("জুমার দিনে একটা মুহূর্ত আছে, তখন আল্লাহর কাছে যা চাওয়া হয় তিনি দেন — তা আসরের পরের শেষ সময়ে খোঁজো।", "সুনানে আবু দাউদ ১০৪৮ (সহিহ)"),
            Proof("জুমার দিন আসরের পর জায়গা থেকে ওঠার আগে ৮০ বার এই দরুদ পড়লে ৮০ বছরের গুনাহ মাফ হয় এবং ৮০ বছরের ইবাদতের সওয়াব লেখা হয়।", "ইবনে শাহিন ও ইবনে বাশকুওয়াল; আল-কাওলুল বাদি' (সাখাভি) — ফজিলতের বর্ণনা, সনদ দুর্বল", weak = true),
        ),
    )

    /** আয়াতুল কুরসি — ২:২৫৫ */
    val AYATUL_KURSI = AyahRef(2, 255)
}
