package com.istiqamah.app.core

import java.time.LocalDate

/**
 * v0.6 — দৈনিক কুরআন।
 * আয়াতের ক্রমিক: ১ (১:১) থেকে ৬২৩৬ (১১৪:৬); ৬২৩৭ = শেষের পরের জায়গা (খতম)।
 * পৃষ্ঠা = মাদানি মুসহাফের ৬০৪ পৃষ্ঠা।
 */
class QuranIndex(
    /** প্রতিটি সূরার প্রথম আয়াতের ক্রমিক (১১৪টি) */
    private val surahStarts: IntArray,
    /** প্রতিটি পৃষ্ঠা/পারা/রুকুর প্রথম আয়াতের ক্রমিক */
    private val pageStarts: IntArray,
    private val juzStarts: IntArray,
    private val rukuStarts: IntArray,
    val sajda: Set<Int> = emptySet(),
) {
    val total: Int = TOTAL
    val pageCount: Int get() = pageStarts.size
    val juzCount: Int get() = juzStarts.size

    /** starts-এ id কোন ঘরে (১-ভিত্তিক) */
    private fun slot(starts: IntArray, id: Int): Int {
        var lo = 0
        var hi = starts.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (starts[mid] <= id) lo = mid else hi = mid - 1
        }
        return lo + 1
    }

    fun surahOf(id: Int): Int = slot(surahStarts, id.coerceIn(1, total))
    fun ayahNo(id: Int): Int = id.coerceIn(1, total) - surahStarts[surahOf(id) - 1] + 1
    fun pageOf(id: Int): Int = slot(pageStarts, id.coerceIn(1, total))
    fun juzOf(id: Int): Int = slot(juzStarts, id.coerceIn(1, total))
    fun idOf(surah: Int, ayah: Int): Int = surahStarts[surah - 1] + ayah - 1

    /** পৃষ্ঠার আয়াতগুলো (শেষটা বাদে-সীমানা) */
    fun pageRange(page: Int): IntRange {
        val p = page.coerceIn(1, pageCount)
        val end = if (p == pageCount) total else pageStarts[p] - 1
        return pageStarts[p - 1]..end
    }

    fun pageStart(page: Int): Int = pageStarts[page.coerceIn(1, pageCount) - 1]

    // ---- v0.29: রুকু ----
    val rukuCount: Int get() = rukuStarts.size
    /** কুরআনের ধারাবাহিক রুকু নম্বর (১–৫৫৬) */
    fun rukuOf(id: Int): Int = slot(rukuStarts, id.coerceIn(1, total))
    /** সূরার ভেতরে কততম রুকু */
    fun rukuInSurah(id: Int): Int = rukuOf(id) - rukuOf(surahStarts[surahOf(id) - 1]) + 1
    /** এই আয়াতে রুকু শেষ (পরের আয়াত থেকে নতুন রুকু) */
    fun isRukuEnd(id: Int): Boolean = id >= total || java.util.Arrays.binarySearch(rukuStarts, id + 1) >= 0
    fun juzStart(juz: Int): Int = juzStarts[juz.coerceIn(1, juzCount) - 1]

    /** from থেকে to-এর আগ পর্যন্ত পড়লে কয় একক — একক-শুরুর সীমানা কয়টা পেরোল (শেষের পরে ৬২৩৭ = সীমানা) */
    fun units(from: Int, to: Int, unit: QuranUnit): Int {
        if (to <= from) return 0
        if (unit == QuranUnit.AYAH) return to - from
        val starts = when (unit) {
            QuranUnit.PAGE -> pageStarts
            QuranUnit.RUKU -> rukuStarts
            QuranUnit.JUZ -> juzStarts
            QuranUnit.AYAH -> return to - from
        }
        // (from, to] এর ভেতরে কয়টা শুরু; শেষে খতম হলে শেষ এককটাও গোনা
        val inside = starts.count { it in (from + 1)..to }
        return inside + if (to > total) 1 else 0
    }

    companion object {
        const val TOTAL = 6236
    }
}

enum class QuranUnit(val code: Int, val bn: String) {
    AYAH(0, "আয়াত"),
    PAGE(1, "পৃষ্ঠা"),
    RUKU(2, "রুকু"),
    JUZ(3, "পারা");

    companion object {
        fun fromCode(c: Int) = entries.firstOrNull { it.code == c } ?: PAGE
    }
}

data class QuranGoal(val unit: QuranUnit = QuranUnit.PAGE, val amount: Int = 1) {
    val bn: String get() = "দিনে ${Bn.num(amount)} ${unit.bn}"

    companion object {
        /** বাছাইয়ের তালিকা — ছোট থেকে বড়; "দিনে ২০ পৃষ্ঠা" = মাসে এক খতম */
        val PRESETS = listOf(
            QuranGoal(QuranUnit.AYAH, 5), QuranGoal(QuranUnit.AYAH, 10), QuranGoal(QuranUnit.PAGE, 1),
            QuranGoal(QuranUnit.RUKU, 1), QuranGoal(QuranUnit.RUKU, 2), QuranGoal(QuranUnit.PAGE, 2),
            QuranGoal(QuranUnit.RUKU, 3), QuranGoal(QuranUnit.PAGE, 4),
            QuranGoal(QuranUnit.PAGE, 10), QuranGoal(QuranUnit.PAGE, 20), QuranGoal(QuranUnit.JUZ, 1),
        )
    }
}

/** এক বসার পড়া: from থেকে to-এর আগ পর্যন্ত */
data class ReadEvent(val date: LocalDate, val from: Int, val to: Int)

object QuranProgress {
    fun unitsOn(date: LocalDate, events: List<ReadEvent>, index: QuranIndex, unit: QuranUnit): Int =
        events.filter { it.date == date }.sumOf { index.units(it.from, it.to, unit) }

    fun isDone(date: LocalDate, events: List<ReadEvent>, index: QuranIndex, goal: QuranGoal): Boolean =
        unitsOn(date, events, index, goal.unit) >= goal.amount

    /** টানা কত দিন লক্ষ্য পূরণ — আজ এখনো না হলে গতকাল থেকে গোনা */
    fun streak(events: List<ReadEvent>, index: QuranIndex, goal: QuranGoal, today: LocalDate): Int {
        var d = if (isDone(today, events, index, goal)) today else today.minusDays(1)
        var n = 0
        while (isDone(d, events, index, goal) && n < 3650) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** শেষ ১৪ দিনে দিনে গড়ে কয় পৃষ্ঠা */
    fun pagesPerDay(events: List<ReadEvent>, index: QuranIndex, today: LocalDate, days: Int = 14): Double {
        val from = today.minusDays(days.toLong() - 1)
        val pages = events.filter { !it.date.isBefore(from) && !it.date.isAfter(today) }.sumOf { index.units(it.from, it.to, QuranUnit.PAGE) }
        return pages.toDouble() / days
    }

    /** এই গতিতে খতম হতে কত দিন (গতি শূন্য হলে null) */
    fun daysToKhatm(bookmark: Int, index: QuranIndex, perDay: Double): Int? {
        if (perDay <= 0.0) return null
        val remainingPages = index.pageCount - index.pageOf(bookmark) + 1
        return Math.ceil(remainingPages / perDay).toInt()
    }

    /** পড়ার পরে নতুন বুকমার্ক আর খতম হলো কি না */
    fun advance(to: Int): Pair<Int, Boolean> = if (to > QuranIndex.TOTAL) 1 to true else to.coerceAtLeast(1) to false
}

/**
 * কুরআনের পাঠ (quran-json, KFGQPC হাফস এনকোডিং) "খোলা তানবিন" লেখে U+0657/U+065E/U+0656 দিয়ে।
 * আমিরি ফন্টে এই কোডগুলো উল্টা পেশ/খাড়া যবর হিসেবে আঁকা হয় — ভুল দেখায়। ইউনিকোডের আসল কোড
 * U+08F0 (খোলা দুই যবর), U+08F1 (খোলা দুই পেশ), U+08F2 (খোলা দুই যের)-এ বদলে দিলে ঠিক দেখায়।
 * শুধু কুরআনের আরবিতে লাগাবেন।
 */
object QuranScript {
    fun forFont(s: String): String {
        if (s.none { it == '\u0657' || it == '\u065E' || it == '\u0656' }) return s
        val b = StringBuilder(s.length)
        for (c in s) b.append(
            when (c) {
                '\u0657' -> '\u08F0'
                '\u065E' -> '\u08F1'
                '\u0656' -> '\u08F2'
                else -> c
            },
        )
        return b.toString()
    }

    /** ০–৯ → ٠–٩ */
    fun digits(n: Int): String = n.toString().map { '\u0660' + (it - '0') }.joinToString("")
}

/** মুসহাফ-ধরনের পাতায় শব্দগুলো লাইনে সাজানো (লোভী পদ্ধতি — একই প্রস্থে সবসময় একই ভাঙন) */
object MushafLayout {
    /**
     * [widths] প্রতিটি শব্দের প্রস্থ, [max] লাইনের প্রস্থ, [gap] দুই শব্দের মাঝে ন্যূনতম ফাঁক।
     * ফল: প্রতিটি লাইনে কোন শব্দগুলো (সূচির পরিসর)। খুব চওড়া শব্দ একাই এক লাইনে।
     */
    fun breakLines(widths: List<Float>, max: Float, gap: Float): List<IntRange> {
        val out = ArrayList<IntRange>()
        var start = 0
        var used = 0f
        for (i in widths.indices) {
            val need = if (i == start) widths[i] else used + gap + widths[i]
            if (i > start && need > max) {
                out += start until i
                start = i
                used = widths[i]
            } else used = need
        }
        if (start < widths.size) out += start until widths.size
        return out
    }
}

/**
 * v0.29: কুরআন শরীফ (মুসহাফ) হাতে নিয়ে পড়ার উৎসাহ — দৈনিক কুরআনের ডাকে ঘুরে ঘুরে।
 * "মুসহাফ দেখে পড়া মুখস্থ পড়ার চেয়ে হাজার গুণ" ধরনের বর্ণনাগুলো দুর্বল — তাই সেগুলো দলিল হিসেবে নেই;
 * এখানে আদব, যত্ন আর কুরআনের নিজের কথা।
 */
object MushafNudge {
    val LINES = listOf(
        "📗 আজ পারলে কুরআন শরীফ হাতে নিয়ে পড়ুন — নিয়মিত খুললে কুরআন শরীফ ধুলো-ময়লা মুক্ত আর যত্নে থাকে, তাকে পড়ে থাকে না।",
        "📗 ওযু করে, কিবলামুখী হয়ে, কুরআন শরীফ উঁচু জায়গায় (রেহাল বা বালিশে) রেখে পড়া — এটাই আদব। পবিত্র অবস্থা ছাড়া কেউ তা স্পর্শ করে না (সূরা ওয়াকিয়া ৫৬:৭৯; হানাফি মতে মুসহাফ ছুঁতে ওযু লাগে)।",
        "📗 ঘরের কুরআন শরীফটা আজ খুলুন — সাথে হাদিসের কিতাবটাও। যে বই নিয়মিত খোলা হয়, তার যত্ন হয়; সন্তানরাও দেখে শেখে।",
        "📗 কুরআনে দক্ষ ব্যক্তি সম্মানিত ফেরেশতাদের সাথে; আর যে আটকে আটকে কষ্ট করে পড়ে, তার দ্বিগুণ সওয়াব (সহিহ বুখারি ৪৯৩৭, সহিহ মুসলিম ৭৯৮) — আজ কুরআন শরীফ দেখে কিছুটা পড়ুন।",
        "📗 এ এক বরকতময় কিতাব, যাতে মানুষ এর আয়াত নিয়ে চিন্তা করে (সূরা সোয়াদ ৩৮:২৯) — কুরআন শরীফ হাতে নিয়ে ধীরে পড়ুন, পাশে অর্থ দেখুন।",
    )
    const val NOTE = "অ্যাপে পড়লেও পূর্ণ সওয়াব — কুরআন শরীফ হাতে পড়া আদব আর যত্নের অংশ।"

    fun lineFor(date: LocalDate): String = LINES[Math.floorMod(date.toEpochDay(), LINES.size.toLong()).toInt()]
}
