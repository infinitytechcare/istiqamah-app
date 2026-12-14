package com.istiqamah.app.core

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

// =====================================================================
// v0.22: সূরার ফজিলত — পুরো সূরা ও আংশিক অংশ, "আজ পড়েছি" টিক
// =====================================================================

/** কখন পড়ার কথা — টিকের হিসাব এর ওপর */
enum class FazlWhen(val bn: String) { FRIDAY("প্রতি জুমাবার"), NIGHT("প্রতি রাতে"), DAILY("প্রতিদিন"), ANY("যখন সুযোগ হয়") }

data class SurahFazl(
    val key: String,
    val title: String,
    /** পুরো সূরা হলে শুধু সূরা নম্বর (আয়াত দেখানো হয় না, কুরআনে খোলে) */
    val surah: Int,
    /** আংশিক হলে কোন আয়াতগুলো — একাধিক টুকরো হতে পারে (যেমন বাকারার ১০ আয়াত) */
    val parts: List<AyahRef> = emptyList(),
    val whenRead: FazlWhen,
    val proofs: List<Dhikr.Proof>,
    /** বাস্তব পরামর্শ — কীভাবে নিয়মিত করা যায় */
    val tip: String,
) {
    val whole: Boolean get() = parts.isEmpty()
}

object SurahFazail {
    val ALL: List<SurahFazl> = listOf(
        SurahFazl(
            "kahf_friday", "সূরা কাহফ — পুরোটা, জুমার দিন", 18, whenRead = FazlWhen.FRIDAY,
            proofs = listOf(
                Dhikr.Proof("যে জুমার দিন সূরা কাহফ পড়ে, তার জন্য দুই জুমার মাঝের সময় নূরে আলোকিত হয়।", "মুস্তাদরাক হাকিম, বায়হাকি — আলবানি সহিহ বলেছেন (সহিহুল জামে ৬৪৭০)"),
            ),
            tip = "বৃহস্পতিবার মাগরিব থেকে শুক্রবার মাগরিব পর্যন্ত যেকোনো সময়। ১১০ আয়াত — ফজরের পর অর্ধেক আর আসরের পর অর্ধেক পড়লে ২০–২৫ মিনিটেই শেষ।",
        ),
        SurahFazl(
            "kahf_first10", "সূরা কাহফের প্রথম ১০ আয়াত", 18, listOf(AyahRef(18, 1, 10)), FazlWhen.ANY,
            proofs = listOf(
                Dhikr.Proof("যে সূরা কাহফের প্রথম দশ আয়াত মুখস্থ করে, সে দাজ্জাল থেকে রক্ষা পায়।", "সহিহ মুসলিম ৮০৯"),
                Dhikr.Proof("তোমাদের কেউ দাজ্জালকে পেলে তার সামনে সূরা কাহফের শুরুর আয়াতগুলো পড়বে।", "সহিহ মুসলিম ২৯৩৭"),
            ),
            tip = "দিনে একটা করে আয়াত মুখস্থ করলে দশ দিনে শেষ। মুখস্থ হলে নামাজে পড়ুন — তাতে ভুলবেন না।",
        ),
        SurahFazl(
            "kahf_last10", "সূরা কাহফের শেষ ১০ আয়াত", 18, listOf(AyahRef(18, 101, 110)), FazlWhen.ANY,
            proofs = listOf(
                Dhikr.Proof("একই হাদিসের আরেক বর্ণনায়: সূরা কাহফের শেষ দশ আয়াত — দাজ্জাল থেকে রক্ষা।", "সহিহ মুসলিম ৮০৯ (অন্য বর্ণনা)"),
            ),
            tip = "শেষ আয়াতটা (১৮:১১০) নিজেই এক জীবনের পাঠ — সৎকর্ম আর ইবাদতে কাউকে শরিক না করা।",
        ),
        SurahFazl(
            "baqarah_full", "সূরা বাকারা — পুরোটা", 2, whenRead = FazlWhen.ANY,
            proofs = listOf(
                Dhikr.Proof("তোমাদের ঘরগুলোকে কবর বানিয়ো না। যে ঘরে সূরা বাকারা পড়া হয়, শয়তান সেখান থেকে পালায়।", "সহিহ মুসলিম ৭৮০"),
                Dhikr.Proof("সূরা বাকারা পড়ো — এটা ধরে রাখা বরকত, ছেড়ে দেওয়া আফসোস, আর জাদুকররা এর মোকাবিলা করতে পারে না।", "সহিহ মুসলিম ৮০৪"),
            ),
            tip = "২৮৬ আয়াত — প্রতিদিন এক পৃষ্ঠা (প্রায় ১৫ আয়াত) পড়লে মাসে প্রায় দুইবার খতম হয়ে যায়। ঘরে জোরে পড়ুন, পরিবার যেন শোনে।",
        ),
        SurahFazl(
            "baqarah_last2", "সূরা বাকারার শেষ দুই আয়াত", 2, listOf(AyahRef(2, 285, 286)), FazlWhen.NIGHT,
            proofs = listOf(
                Dhikr.Proof("যে রাতে সূরা বাকারার শেষ দুই আয়াত পড়ে, তার জন্য এ দুটি যথেষ্ট হয়।", "সহিহ বুখারি ৫০০৯, সহিহ মুসলিম ৮০৭"),
            ),
            tip = "ইশার পর বা ঘুমের আগে — দুই মিনিটও লাগে না। মুখস্থ করে নিলে অন্ধকারেও পড়া যায়।",
        ),
        SurahFazl(
            "ayatul_kursi", "আয়াতুল কুরসি", 2, listOf(Dhikr.AYATUL_KURSI), FazlWhen.NIGHT,
            proofs = listOf(
                Dhikr.Proof("ঘুমানোর সময় আয়াতুল কুরসি পড়লে সকাল পর্যন্ত আল্লাহর পক্ষ থেকে একজন পাহারাদার থাকে, শয়তান কাছে আসে না।", "সহিহ বুখারি ২৩১১"),
                Dhikr.Proof("আল্লাহর কিতাবের সবচেয়ে মহান আয়াত — আয়াতুল কুরসি।", "সহিহ মুসলিম ৮১০"),
            ),
            tip = "প্রতি ফরজ নামাজের পরেও — যিকিরের পাতায় প্রতি ওয়াক্তের আলাদা টিক আছে।",
        ),
        SurahFazl(
            "baqarah_10", "সূরা বাকারার ১০ আয়াত — রাতের হেফাজত", 2,
            listOf(AyahRef(2, 1, 4), AyahRef(2, 255, 257), AyahRef(2, 284, 286)), FazlWhen.NIGHT,
            proofs = listOf(
                Dhikr.Proof("যে রাতে সূরা বাকারার দশ আয়াত পড়ে — শুরুর চার, আয়াতুল কুরসি ও তার পরের দুই, আর শেষের তিন — সেই রাতে শয়তান সে ঘরে ঢোকে না।",
                    "সুনানে দারিমি — ইবনে মাসউদ (রা.)-এর নিজের কথা (মাওকুফ); সনদ নিয়ে মতভেদ আছে", weak = true),
            ),
            tip = "ভেতরের আয়াতগুলো (আয়াতুল কুরসি, শেষ দুই আয়াত) নিজেরাই সহিহ হাদিসে প্রমাণিত — তাই পড়াটা সবদিক থেকে লাভ।",
        ),
    )

    fun byKey(k: String) = ALL.firstOrNull { it.key == k }

    fun key(d: LocalDate, f: SurahFazl) = "$d|SF:${f.key}"

    /** জুমার আমল শুধু শুক্রবার "আজকের" — বাকিগুলো প্রতিদিন টিক দেওয়া যায় */
    fun dueToday(f: SurahFazl, d: LocalDate) = f.whenRead != FazlWhen.FRIDAY || d.dayOfWeek == java.time.DayOfWeek.FRIDAY

    /** শেষ ৭ দিনে কয় দিন পড়া হয়েছে (জুমারটা: শেষ ৪ জুমায় কয়টা) */
    fun streak(f: SurahFazl, today: LocalDate, done: Set<String>): Pair<Int, Int> =
        if (f.whenRead == FazlWhen.FRIDAY) {
            val fridays = (0L until 28L).map { today.minusDays(it) }.filter { it.dayOfWeek == java.time.DayOfWeek.FRIDAY }
            fridays.count { key(it, f) in done } to fridays.size
        } else (0L until 7L).count { key(today.minusDays(it), f) in done } to 7
}

// =====================================================================
// v0.22: ফরজ গোসলের ডাক — নিজে চালু করলে; পুরুষ-মহিলা সবার জন্য
// গোপনীয়তা: নোটিফিকেশনে "গোসল" শব্দ নেই, কখনো সিঙ্ক নয়, শুধু এই ফোনে।
// =====================================================================

/** "আমার গোসল ফরজ হয়েছে" চাপার সময় আর গোসলে কত মিনিট লাগে */
data class GhuslState(val since: ZonedDateTime, val bathMin: Int = 30)

enum class GhuslStage { PREP, NOW, LAST }

/** একটা ডাক: কোন ওয়াক্তের জন্য, কোন ধাপে, কখন; [target] = জামাত বা ওয়াক্ত শেষের আগের সময় */
data class GhuslCall(
    val prayer: Prayer, val stage: GhuslStage, val at: ZonedDateTime,
    val target: ZonedDateTime, val startBy: ZonedDateTime, val jamaat: Boolean, val waqtEnd: ZonedDateTime, val slot: Int,
)

object Ghusl {
    val BATH_CHOICES = listOf(15, 30, 45, 60)
    /** ওয়াক্ত শেষের এত মিনিট আগে নামাজ শুরু হওয়া চাই */
    const val PRAY_MIN = 15L
    /** শুরুর সময়ের এত মিনিট আগে প্রথম ডাক */
    const val PREP_MIN = 30L
    /** কাপড়, পানি গরম ইত্যাদির বাড়তি সময় */
    const val SLACK_MIN = 5L
    /** একদিনে সর্বোচ্চ কয় ওয়াক্তের ডাক (স্লট ০–৮) */
    const val MAX_PRAYERS_PER_DAY = 3

    /**
     * একটা তারিখের ডাকগুলো। প্রতি ওয়াক্ত (চাপার পরের, এখনো না পড়া) —
     *  • PREP: শুরুর ৩০ মিনিট আগে — "হাতে X মিনিট রেখে Y-এর মধ্যে শুরু করুন"
     *  • NOW: শুরুর সময় — জামাত থাকলে জামাত ধরতে
     *  • LAST: (জামাত থাকলে) ওয়াক্ত শেষ হওয়ার আগে শেষ সুযোগ — নামাজ যেন কাযা না হয়
     * চাপার আগের সময়ের ডাক বাদ; সময় পার হয়ে গেলে পরের ধাপ।
     */
    fun plan(
        date: LocalDate, s: GhuslState, windows: List<PrayerWindow>,
        jamaat: Map<Pair<LocalDate, Prayer>, JamaatTime>, logged: Set<Pair<LocalDate, Prayer>>,
    ): List<GhuslCall> {
        val bath = s.bathMin.toLong().coerceIn(5, 120)
        val out = ArrayList<GhuslCall>()
        var n = 0
        for (w in windows.sortedBy { it.start }) {
            if (n >= MAX_PRAYERS_PER_DAY) break
            if (!w.end.isAfter(s.since) || (date to w.prayer) in logged) continue
            val waqtTarget = w.end.minusMinutes(PRAY_MIN)
            val j = jamaat[date to w.prayer]?.at?.takeIf { it.isAfter(s.since.plusMinutes(bath)) && it.isBefore(waqtTarget) }
            val target = j ?: waqtTarget
            val startBy = target.minusMinutes(bath + SLACK_MIN)
            val lastBy = waqtTarget.minusMinutes(bath + SLACK_MIN)
            val base = n * 3
            fun add(stage: GhuslStage, at: ZonedDateTime, k: Int) {
                if (at.isAfter(s.since)) out += GhuslCall(w.prayer, stage, at, target, startBy, j != null, w.end, base + k)
            }
            add(GhuslStage.PREP, startBy.minusMinutes(PREP_MIN), 0)
            add(GhuslStage.NOW, startBy, 1)
            if (j != null && Duration.between(startBy, lastBy).toMinutes() >= 10) add(GhuslStage.LAST, lastBy, 2)
            n++
        }
        return out
    }

    /** এখন থেকে পরের ডাক — পর্দায় "পরের ধাপ" দেখাতে */
    fun nextCall(calls: List<GhuslCall>, now: ZonedDateTime): GhuslCall? = calls.filter { !it.at.isBefore(now) }.minByOrNull { it.at }

    val PROOFS = listOf(
        Dhikr.Proof("আর তোমরা যদি জুনুব (নাপাক) অবস্থায় থাকো, তবে ভালো করে পবিত্র হও।", "সূরা আল-মায়িদাহ ৫:৬"),
        Dhikr.Proof("জুনুব অবস্থায় নামাজের কাছে যেও না, যতক্ষণ না গোসল করো — তবে পথচারী হলে ভিন্ন কথা।", "সূরা আন-নিসা ৪:৪৩"),
        Dhikr.Proof("ধ্বংস সেই নামাজিদের, যারা নিজেদের নামাজের ব্যাপারে উদাসীন।", "সূরা আল-মাউন ১০৭:৪–৫ — ওয়াক্ত পার করে দেওয়াও এর মধ্যে পড়ে"),
        Dhikr.Proof("আবু হুরায়রা (রা.) জুনুব অবস্থায় নবী করিম ﷺ-কে দেখে সরে গিয়ে গোসল করে এলেন। নবী করিম ﷺ বললেন: সুবহানাল্লাহ! মুমিন নাপাক হয় না।", "সহিহ বুখারি ২৮৩"),
        Dhikr.Proof("নবী করিম ﷺ জুনুব অবস্থায় ঘুমাতে চাইলে লজ্জাস্থান ধুয়ে নামাজের মতো ওযু করে নিতেন।", "সহিহ বুখারি ২৮৮"),
        Dhikr.Proof("আয়েশা (রা.)-কে জিজ্ঞেস করা হলো, নবী করিম ﷺ কি ঘুমের আগে গোসল করতেন, না পরে? বললেন: দুটোই করতেন — কখনো গোসল করে ঘুমাতেন, কখনো ওযু করে ঘুমাতেন। প্রশ্নকারী বললেন: আলহামদুলিল্লাহ, যিনি বিষয়টা প্রশস্ত করেছেন।", "সহিহ মুসলিম ৩০৭"),
        Dhikr.Proof("নবী করিম ﷺ গোসল শুরু করতেন দুই হাত ধুয়ে, তারপর নামাজের মতো ওযু, তারপর আঙুল দিয়ে চুলের গোড়ায় পানি পৌঁছাতেন, মাথায় তিন আঁজলা পানি দিতেন, তারপর সারা শরীরে পানি ঢালতেন।", "সহিহ বুখারি ২৪৮ — আয়েশা (রা.)-এর বর্ণনা"),
        Dhikr.Proof("এক সাহাবি জুনুব ছিলেন, পানি ছিল না। নবী করিম ﷺ বললেন: মাটি ব্যবহার করো (তায়াম্মুম), তা-ই তোমার জন্য যথেষ্ট।", "সহিহ বুখারি ৩৪৪"),
        Dhikr.Proof("তোমাদের কেউ জুমায় এলে যেন গোসল করে আসে।", "সহিহ বুখারি ৮৭৭ — জুমার সুন্নত গোসল (জুমার দিনের নোটিফিকেশনে আগে থেকেই আছে)"),
    )

    /** ধাপে ধাপে করণীয় — পর্দায় দেখাই */
    val STEPS = listOf(
        "লজ্জা নয় — এটা স্বাভাবিক মানবিক বিষয়, আর \"মুমিন নাপাক হয় না\" (বুখারি ২৮৩)। শুধু নামাজের আগে পবিত্র হয়ে নিন।",
        "রাতে হলে: চাইলে ওযু করে ঘুমিয়ে ফজরের আগে গোসল — এটা সুন্নত (বুখারি ২৮৮, মুসলিম ৩০৭)। অ্যাপ ফজরের আগে সময় হিসাব করে ডাকবে।",
        "দিনে হলে: পরের ওয়াক্তের জামাতের আগেই সেরে নিন — দেরি করলে কাজের চাপে নামাজ ছুটে যাওয়ার ভয়।",
        "ফরজ তিনটি: কুলি করা, নাকে পানি দেওয়া, সারা শরীরে পানি পৌঁছানো (চুল পরিমাণ জায়গাও শুকনো না থাকা)।",
        "পানি না পেলে বা অসুস্থতায় পানিতে ক্ষতির ভয় থাকলে তায়াম্মুম (বুখারি ৩৪৪) — তবু নামাজ কাযা নয়।",
        "মহিলাদের হায়েজ/নিফাস শেষ হলে একই নিয়ম — রক্ত বন্ধ হওয়া নিশ্চিত হলেই, ওয়াক্তের মধ্যে গোসল করে নামাজ শুরু।",
    )
}
