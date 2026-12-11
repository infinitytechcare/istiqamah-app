package com.istiqamah.app.core

// =====================================================================
// v0.26: অ্যাপের ভেতরে খোঁজা — যেকোনো পাতা, আমল, যিকির, দোয়া, মাসআলা
// বাংলা/ইংরেজি দুটোই; বানানের ছোট পার্থক্য (ী/ি, ূ/ু, শরীফ/শরিফ) উপেক্ষা।
// =====================================================================

data class SearchEntry(val title: String, val group: String, val route: String, val keywords: List<String> = emptyList())

object AppSearch {
    private fun e(title: String, group: String, route: String, vararg k: String) = SearchEntry(title, group, route, k.toList())

    /** স্থির পাতাগুলো — রুট App.kt-এর সাথে মিলিয়ে */
    private val PAGES = listOf(
        e("আমার পথ", "পাতা", "path", "path", "হাব"),
        e("যিকির — নামাজের পরের তাসবিহ", "যিকির", "dhikr:AFTER_PRAYER_EASY", "তাসবিহ", "১০-১০-১০", "সুবহানাল্লাহ", "আলহামদুলিল্লাহ", "আল্লাহু আকবার", "dhikr", "tasbih"),
        e("আয়াতুল কুরসি — প্রতি নামাজের পর", "যিকির", "dhikr:AFTER_PRAYER_EASY", "কুরসি", "ayatul kursi", "kursi"),
        e("ঘুমের সময়ের যিকির (৩৩-৩৩-৩৪)", "যিকির", "dhikr:SLEEP", "ঘুম", "sleep"),
        e("জুমার দিন আসরের পর ৮০ দরুদ", "যিকির", "dhikr:DUROOD_80", "দরুদ", "জুমা", "durood"),
        e("আজিরনি মিনান নার — ফজর ও মাগরিবের পর ৭", "যিকির", "dhikr:NAR_7", "জাহান্নাম", "আজিরনি", "নার"),
        e("বাজারে ঢুকে দোয়া", "দোয়া", "dhikr:MARKET", "বাজার", "market", "দশ লক্ষ নেকি"),
        e("দুটি প্রিয় বাক্য ১০০ বার", "যিকির", "dhikr:TWO_WORDS", "সুবহানাল্লাহি ওয়া বিহামদিহি", "সুবহানাল্লাহিল আযিম"),
        e("সকালের আযকার", "আযকার", "azkar:MORNING", "সকাল", "morning", "ইস্তিগফার", "সাইয়্যিদুল ইস্তিগফার", "হাশর", "হাসবিয়াল্লাহ", "তাওবা"),
        e("সন্ধ্যার আযকার", "আযকার", "azkar:EVENING", "সন্ধ্যা", "evening"),
        e("নামাজের পরের পুরো আযকার", "আযকার", "azkar:AFTER_SALAH"),
        e("ঘুমের আমল", "আযকার", "azkar:SLEEP", "ঘুম"),
        e("উস্তাদের আমল (ওজিফা)", "আমল", "wazifa", "উস্তাদ", "ওজিফা", "ওযিফা", "wazifa"),
        e("দাওয়াত ও তাবলিগ — মাশওয়ারা, তালিম, গাশত, মেহনত", "আমল", "tabligh", "তাবলিগ", "গাশত", "মাশওয়ারা", "তালিম", "মেহনত", "খুরুজ", "tabligh"),
        e("তাকবিরে উলা — ৪০ দিন", "আমল", "takbir", "প্রথম তাকবির", "জামাত", "takbir"),
        e("সূরার ফজিলত — কাহফ, বাকারা", "কুরআন", "fazail", "কাহফ", "বাকারা", "সূরা", "ফজিলত", "kahf", "baqarah"),
        e("জুমার দ্বিতীয় খুতবা — অর্থসহ", "কুরআন", "khutbah", "খুতবা", "জুমা", "জুমআ", "khutbah", "friday"),
        e("কুরআন পড়ুন", "কুরআন", "reader", "কুরআন", "quran", "তিলাওয়াত"),
        e("কুরআনের পাঠ", "কুরআন", "qlessons", "পাঠ", "শিক্ষা"),
        e("পবিত্রতা — ফরজ গোসল", "আমল", "ghusl", "গোসল", "ফরজ গোসল", "পবিত্রতা", "তায়াম্মুম", "ghusl"),
        e("সফর — কসর ও দোয়া", "আমল", "travel", "সফর", "মুসাফির", "কসর", "travel", "ভ্রমণ"),
        e("ওষুধের মনে করানো", "সহায়ক", "meds", "ওষুধ", "ঔষধ", "বড়ি", "ট্যাবলেট", "medicine"),
        e("নিষিদ্ধ সময় ও ইশরাক", "নামাজ", "forbidden", "নিষিদ্ধ", "ইশরাক", "ইশরাক", "দোহা", "যাওয়াল", "সূর্যোদয়", "ishraq"),
        e("অন্তরের যত্ন — মরিচা, আখিরাত, কবর জিয়ারত", "অন্তর", "heart", "অন্তর", "মরিচা", "কবর", "জিয়ারত", "আখিরাত", "জিহাদ", "রজব", "মৃত্যু"),
        e("মুসলমানের হাসি", "অন্তর", "joy", "হাসি", "রসিকতা", "মজা", "গল্প"),
        e("জীবনের পথনির্দেশ", "জীবন", "guide", "পথনির্দেশ", "সমস্যা", "guide"),
        e("আসল ঠিকানা — আখিরাত", "অন্তর", "asl", "আখিরাত", "আসল ঠিকানা", "আয়ু"),
        e("দৈনন্দিন সহায়ক — গ্যাস, ব্যায়াম, যিকিরের ডাক", "সহায়ক", "daily", "গ্যাস", "ব্যায়াম", "কাউন্টার", "সংকেত", "ভাইব্রেশন"),
        e("আমার সংগ্রাম", "অন্তর", "struggle", "সংগ্রাম", "গুনাহ ছাড়া"),
        e("জামাতের সময়", "নামাজ", "jamaat", "জামাত", "মসজিদ", "ইকামত"),
        e("রোজা", "আমল", "fasting", "রোজা", "সাওম", "fasting"),
        e("যাকাত", "আমল", "zakat", "যাকাত", "zakat"),
        e("হজ", "আমল", "hajj", "হজ", "উমরা"),
        e("আখলাক — চরিত্র, ঋণ, আত্মীয়তা", "জীবন", "akhlaq", "আখলাক", "ঋণ", "আত্মীয়"),
        e("পরিবার", "জীবন", "family", "পরিবার", "সন্তান"),
        e("শরীরের হক", "জীবন", "body", "শরীর", "ঘুম", "স্বাস্থ্য"),
        e("ঈমানের পাঠ", "শিক্ষা", "iman", "ঈমান"),
        e("ইলম", "শিক্ষা", "ilm", "জ্ঞান"),
        e("দ্বীনের মাসায়েল", "শিক্ষা", "deen", "মাসআলা", "মাসায়েল", "ফিকহ"),
        e("ইহসান", "আমল", "ihsan"),
        e("মুহাসাবা — দিনের হিসাব", "অন্তর", "muhasaba", "মুহাসাবা", "হিসাব"),
        e("ঘরে-একা মোড", "নামাজ", "home", "ঘরে", "একা"),
        e("ম্যাকের সাথে সিঙ্ক", "সেটিংস", "sync", "ম্যাক", "সিঙ্ক", "mac"),
        e("ব্যাটারি গাইড — নোটিফিকেশন দেরিতে এলে", "সেটিংস", "battery", "ব্যাটারি", "নোটিফিকেশন আসে না"),
    )

    /** সব খোঁজার জিনিস — স্থির পাতা + পথনির্দেশ + মাসায়েল + সূরার ফজিলত */
    val ALL: List<SearchEntry> by lazy {
        PAGES +
            Guidance.ALL.map { SearchEntry(it.title, "পথনির্দেশ", "guide:${it.key}", it.keywords) } +
            Masail.LESSONS.map { SearchEntry(it.title, "মাসআলা", "masail:${it.key}", listOf(it.group.title)) } +
            SurahFazail.ALL.map { SearchEntry(it.title, "সূরার ফজিলত", "fazail") }
    }

    /** বাংলা বানানের ছোট পার্থক্য মুছে তুলনা */
    fun norm(s: String): String = s.lowercase()
        .replace('ী', 'ি').replace('ূ', 'ু').replace("ঁ", "").replace("়", "")
        .replace('ঈ', 'ই').replace('ঊ', 'উ').replace('ণ', 'ন').replace('ষ', 'শ').replace('স', 'শ')
        .replace("য়", "য").replace('\u09DF', 'য').replace('\u09DC', 'ড').replace('\u09DD', 'ঢ').replace("‍", "").replace("‌", "")
        .replace(Regex("[\\s\\-—–,।?!.:()\"']+"), " ").trim()

    /**
     * খোঁজা — শিরোনামের শুরুতে মিল সবচেয়ে আগে, তারপর শিরোনামের ভেতরে, তারপর কি-ওয়ার্ডে।
     * একাধিক শব্দ হলে সবগুলো কোথাও না কোথাও মিলতে হবে।
     */
    fun search(q: String, limit: Int = 30): List<SearchEntry> {
        val words = norm(q).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return ALL.mapNotNull { en ->
            val t = norm(en.title)
            val k = en.keywords.map { norm(it) }
            var score = 0
            for (w in words) {
                score += when {
                    t.startsWith(w) -> 6
                    t.split(' ').any { it.startsWith(w) } -> 4
                    t.contains(w) -> 3
                    k.any { it.startsWith(w) || it == w } -> 2
                    k.any { it.contains(w) } -> 1
                    else -> return@mapNotNull null
                }
            }
            en to score
        }.sortedWith(compareByDescending<Pair<SearchEntry, Int>> { it.second }.thenBy { it.first.title.length })
            .map { it.first }.distinctBy { it.route + it.title }.take(limit)
    }
}
