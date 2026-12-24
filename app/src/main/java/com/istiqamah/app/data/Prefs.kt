package com.istiqamah.app.data

import android.content.Context
import android.content.SharedPreferences
import com.istiqamah.app.core.AsrMadhab
import com.istiqamah.app.core.CalcMethod
import com.istiqamah.app.core.Intensity
import com.istiqamah.app.core.Location
import com.istiqamah.app.core.NotifKind
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.PrayerSettings
import com.istiqamah.app.core.Stage
import com.istiqamah.app.core.StageState
import com.istiqamah.app.core.DayOverride
import com.istiqamah.app.core.Gender
import com.istiqamah.app.core.Hijri
import com.istiqamah.app.core.HijriDay
import com.istiqamah.app.core.NaflFast
import com.istiqamah.app.core.NisabBasis
import com.istiqamah.app.core.ZakatInput
import com.istiqamah.app.core.QuranGoal
import com.istiqamah.app.core.QuranIndex
import com.istiqamah.app.core.QuranUnit
import com.istiqamah.app.core.JamaatMode
import com.istiqamah.app.core.JamaatRule
import com.istiqamah.app.core.JamaatSettings
import com.istiqamah.app.core.HomeMode
import com.istiqamah.app.core.WorkSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** সব সেটিং এক জায়গায়। শুধু ফোনে থাকে। */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("istiqamah", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    // ---------- লোকেশন ----------
    var placeName: String
        get() = sp.getString("place", "") ?: ""
        set(v) = sp.edit().putString("place", v).apply()

    var location: Location?
        get() {
            if (!sp.contains("lat")) return null
            val zone = runCatching { ZoneId.of(sp.getString("zone", null) ?: "") }.getOrElse { ZoneId.systemDefault() }
            return Location(sp.getFloat("lat", 0f).toDouble(), sp.getFloat("lng", 0f).toDouble(), zone)
        }
        set(v) {
            val e = sp.edit()
            if (v == null) e.remove("lat").remove("lng").remove("zone")
            else e.putFloat("lat", v.latitude.toFloat()).putFloat("lng", v.longitude.toFloat()).putString("zone", v.zone.id)
            e.apply()
        }

    // ---------- হিসাব ----------
    var method: CalcMethod
        get() = CalcMethod.entries.getOrElse(sp.getInt("method", 0)) { CalcMethod.KARACHI }
        set(v) = sp.edit().putInt("method", v.ordinal).apply()

    var madhab: AsrMadhab
        get() = AsrMadhab.entries.getOrElse(sp.getInt("madhab", 0)) { AsrMadhab.HANAFI }
        set(v) = sp.edit().putInt("madhab", v.ordinal).apply()

    fun adjust(p: Prayer): Int = sp.getInt("adj_${p.ordinal}", 0)
    fun setAdjust(p: Prayer, minutes: Int) = sp.edit().putInt("adj_${p.ordinal}", minutes.coerceIn(-30, 30)).apply()

    /** v0.27: ওয়াক্ত শুরুর নির্দিষ্ট ঘড়ির সময় (দিনের মিনিট), null = হিসাবের সময় (+ যোগ-বিয়োগ) */
    fun fixedStart(p: Prayer): Int? = sp.getInt("fix_${p.ordinal}", -1).takeIf { it >= 0 }
    fun setFixedStart(p: Prayer, minuteOfDay: Int?) =
        sp.edit().putInt("fix_${p.ordinal}", minuteOfDay?.coerceIn(0, 24 * 60 - 1) ?: -1).apply()

    val prayerSettings: PrayerSettings
        get() = PrayerSettings(method, madhab, Prayer.entries.map { adjust(it) }) // v0.27.1: ওয়াক্ত শুরু সব সময় হিসাব মতো; নির্দিষ্ট সময় আর নেই

    var hijriAdjust: Int
        get() = sp.getInt("hijri_adj", -1) // বাংলাদেশে সাধারণত উম্মুল কুরা থেকে ১ দিন পিছিয়ে
        set(v) = sp.edit().putInt("hijri_adj", v.coerceIn(-2, 2)).apply()

    // ---------- নোটিফিকেশন ----------
    var intensity: Intensity
        get() = Intensity.fromCode(sp.getInt("intensity", Intensity.MEDIUM.code))
        set(v) = sp.edit().putInt("intensity", v.code).apply()

    /** null = দৈনিক আয়াতের নোটিফিকেশন বন্ধ */
    var dailyAyahAt: LocalTime?
        get() = if (sp.getBoolean("ayah_on", true)) LocalTime.of(sp.getInt("ayah_h", 9), sp.getInt("ayah_m", 0)) else null
        set(v) {
            if (v == null) sp.edit().putBoolean("ayah_on", false).apply()
            else sp.edit().putBoolean("ayah_on", true).putInt("ayah_h", v.hour).putInt("ayah_m", v.minute).apply()
        }

    /** বর্তমানে শিডিউল করা অ্যালার্মের requestCode — নতুন করে শিডিউলের আগে বাতিল করতে */
    var scheduledIds: Set<String>
        get() = sp.getStringSet("scheduled", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("scheduled", v).apply()

    // ---------- ধাপ ----------
    var stageState: StageState
        get() {
            val stage = Stage.fromNumber(sp.getInt("stage", 1))
            val focus = (sp.getString("focus", "") ?: "").split(',').mapNotNull { it.toIntOrNull()?.let(Prayer::fromOrdinal) }.toSet()
            val since = runCatching { LocalDate.parse(sp.getString("stage_since", "")) }.getOrElse { LocalDate.now() }
            return StageState(stage, focus.ifEmpty { setOf(Prayer.MAGHRIB) }, since)
        }
        set(v) = sp.edit()
            .putInt("stage", v.stage.number)
            .putString("focus", v.focus.map { it.ordinal }.sorted().joinToString(","))
            .putString("stage_since", v.since.toString())
            .apply()

    /** ধাপ ওঠার বার্তা — হোমে একবার দেখিয়ে মুছে ফেলা হয় */
    var pendingCelebration: String?
        get() = sp.getString("celebrate", null)
        set(v) = sp.edit().putString("celebrate", v).apply()

    var lastStageCheck: LocalDate?
        get() = runCatching { LocalDate.parse(sp.getString("stage_check", "")) }.getOrNull()
        set(v) = sp.edit().putString("stage_check", v?.toString()).apply()

    /** অনবোর্ডিং-এ বলা "দিনে গড়ে কয় ওয়াক্ত" — পরে তুলনার জন্য */
    var baselineDaily: Int
        get() = sp.getInt("baseline", 0)
        set(v) = sp.edit().putInt("baseline", v).apply()

    /** আজকের আয়াত — দিনে একবার বাছাই, হোম কার্ড ও নোটিফিকেশন একই আয়াত দেখায় */
    var dailyPick: Pair<LocalDate, String>?
        get() {
            val d = runCatching { LocalDate.parse(sp.getString("daily_date", "")) }.getOrNull() ?: return null
            val id = sp.getString("daily_id", null) ?: return null
            return d to id
        }
        set(v) = sp.edit().putString("daily_date", v?.first?.toString()).putString("daily_id", v?.second).apply()

    // ---------- v0.2: নামাজের বাইরের রিমাইন্ডার ----------
    var azkarReminders: Boolean
        get() = sp.getBoolean("azkar_on", true)
        set(v) = sp.edit().putBoolean("azkar_on", v).apply()

    /** null = মুহাসাবার রিমাইন্ডার বন্ধ */
    var muhasabaAt: LocalTime?
        get() = if (sp.getBoolean("muh_on", true)) LocalTime.of(sp.getInt("muh_h", 22), sp.getInt("muh_m", 0)) else null
        set(v) {
            if (v == null) sp.edit().putBoolean("muh_on", false).apply()
            else sp.edit().putBoolean("muh_on", true).putInt("muh_h", v.hour).putInt("muh_m", v.minute).apply()
        }

    var jumuahReminders: Boolean
        get() = sp.getBoolean("jumuah_on", true)
        set(v) = sp.edit().putBoolean("jumuah_on", v).apply()

    var weeklyReminders: Boolean
        get() = sp.getBoolean("weekly_on", true)
        set(v) = sp.edit().putBoolean("weekly_on", v).apply()

    val extras: com.istiqamah.app.core.ExtraReminders
        get() = com.istiqamah.app.core.ExtraReminders(
            dailyAyahAt, azkarReminders, muhasabaAt, jumuahReminders, weeklyReminders,
            routine = routine, qailulaBeforeDhuhr = qailulaBeforeDhuhr,
            dailyReport = dailyReport && partnerName.isNotBlank(),
            quran = quranOn, quranAt = quranAt,
            fasting = fastingOn, suhoorLeadMin = suhoorLead, nafl = naflFasts,
            zakatHijri = zakatHijri, sadaqahDay = sadaqahDay, dhulHijjah = dhulHijjahOn,
            kinDay = kinDay, debtDue = debtDue, halaqaDay = halaqaDay, ilmAt = ilmAt,
            walkAfterFajr = walkReminder,
            work = if (workRemindOn && workEnabled) workReminders else null,
            workSchedule = homeMode.schedule,
            dayOverrides = overrides,
            gas = if (gasOn) gasSettings else null,
            exercise = if (exerciseOn) exerciseTime else null,
            jumuahDurood = jumuahDurood,
            struggleNightAt = if (struggleCount > 0) struggleNightAt else null,
            struggleTriggers = if (struggleCount > 0) struggleTriggers else emptySet(),
            wazifas = wazifas,
            tabligh = tabligh.takeIf { it.enabled },
            ghusl = ghuslState,
            ishraqMin = ishraqMin,
            forbiddenMin = if (forbiddenOn) forbiddenMin else 0,
            meds = if (medsOn) meds else emptyList(),
            akhirahWeekly = akhirahWeekly,
            rajabDua = rajabDua,
            sunAt = if (sunOn) sunAt else null,
            sunDays = sunDays,
            adhanReply = adhanReply,
            sunnahDailyAt = if (sunnahDailyOn) sunnahDailyAt else null,
            istighfar3 = istighfar3On,
            surahNight = surahNight,
            water = if (waterOn) waterSettings else null,
            hardshipAt = if (hardshipOn) hardshipAt else null,
        )

    // ---------- v0.29 ----------
    var istighfar3On: Boolean
        get() = sp.getBoolean("istighfar3", false)
        set(v) = sp.edit().putBoolean("istighfar3", v).apply()
    /** রাতের সূরার ডাক: ০ = মুলক, ১ = ওয়াকিয়া */
    var surahNight: Set<Int>
        get() = (sp.getString("surah_night", "") ?: "").split(',').mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..1 } }.toSet()
        set(v) = sp.edit().putString("surah_night", v.sorted().joinToString(",")).apply()
    var waterOn: Boolean
        get() = sp.getBoolean("water_on", false)
        set(v) = sp.edit().putBoolean("water_on", v).apply()
    var waterSettings: com.istiqamah.app.core.WaterSettings
        get() = com.istiqamah.app.core.WaterSettings(
            sp.getInt("water_every", 60),
            LocalTime.of(sp.getInt("water_fh", 7), sp.getInt("water_fm", 0)),
            LocalTime.of(sp.getInt("water_th", 22), sp.getInt("water_tm", 0)),
        )
        set(v) = sp.edit().putInt("water_every", v.everyMin).putInt("water_fh", v.from.hour).putInt("water_fm", v.from.minute)
            .putInt("water_th", v.to.hour).putInt("water_tm", v.to.minute).apply()
    /** আজ কয় গ্লাস — শুধু আজকেরটা রাখা */
    fun waterGlasses(d: LocalDate): Int = sp.getString("water_g", "")!!.split('|').let { if (it.size == 2 && it[0] == d.toString()) it[1].toIntOrNull() ?: 0 else 0 }
    fun setWaterGlasses(d: LocalDate, n: Int) = sp.edit().putString("water_g", "$d|${n.coerceIn(0, 40)}").apply()
    var hardshipOn: Boolean
        get() = sp.getBoolean("hardship_on", false)
        set(v) = sp.edit().putBoolean("hardship_on", v).apply()
    var hardshipAt: LocalTime
        get() = LocalTime.of(sp.getInt("hardship_h", 21), sp.getInt("hardship_m", 0))
        set(v) = sp.edit().putInt("hardship_h", v.hour).putInt("hardship_m", v.minute).apply()

    // ---------- v0.28 ----------
    /** আযানের জবাবের উৎসাহ — কোন ওয়াক্তে */
    var adhanReply: Set<Prayer>
        get() = (sp.getString("adhan_reply", "") ?: "").split(',').mapNotNull { it.toIntOrNull()?.let(Prayer.entries::getOrNull) }.toSet()
        set(v) = sp.edit().putString("adhan_reply", v.sortedBy { it.ordinal }.joinToString(",") { it.ordinal.toString() }).apply()
    var sunnahDailyOn: Boolean
        get() = sp.getBoolean("sunnah_daily", false)
        set(v) = sp.edit().putBoolean("sunnah_daily", v).apply()
    var sunnahDailyAt: LocalTime
        get() = LocalTime.of(sp.getInt("sunnah_h", 8), sp.getInt("sunnah_m", 30))
        set(v) = sp.edit().putInt("sunnah_h", v.hour).putInt("sunnah_m", v.minute).apply()
    /** লুকানো পারিবারিক অংশ (একাধিক স্ত্রীর মধ্যে ইনসাফ) — শুধু চালু করলে দেখা যায়; সিঙ্ক হয় না */
    var mmOn: Boolean
        get() = sp.getBoolean("mm_on", false)
        set(v) = sp.edit().putBoolean("mm_on", v).apply()

    // ---------- v0.27: রোদ পোহানো ----------
    /** -1 = এখনো বলেননি, 0 = রোদ আসে না, 1 = আসে */
    var sunAtHome: Int
        get() = sp.getInt("sun_home", -1)
        set(v) = sp.edit().putInt("sun_home", v).apply()
    var sunOn: Boolean
        get() = sp.getBoolean("sun_on", false)
        set(v) = sp.edit().putBoolean("sun_on", v).apply()
    var sunAt: LocalTime
        get() = LocalTime.of(sp.getInt("sun_h", 10), sp.getInt("sun_m", 0))
        set(v) = sp.edit().putInt("sun_h", v.hour).putInt("sun_m", v.minute).apply()
    var sunDays: Set<java.time.DayOfWeek>
        get() = com.istiqamah.app.core.SunCare.decodeDays(sp.getString("sun_days", null))
        set(v) = sp.edit().putString("sun_days", com.istiqamah.app.core.SunCare.encodeDays(v)).apply()

    // ---------- v0.25: ওষুধ — শুধু এই ফোনে, কখনো সিঙ্ক নয় ----------
    var medsOn: Boolean
        get() = sp.getBoolean("meds_on", false)
        set(v) = sp.edit().putBoolean("meds_on", v).apply()
    var meds: List<com.istiqamah.app.core.MedDose>
        get() = com.istiqamah.app.core.Medicine.decode(sp.getString("meds", null))
        set(v) = sp.edit().putString("meds", com.istiqamah.app.core.Medicine.encode(v)).apply()
    /** নোটিফিকেশনে ওষুধের নাম দেখাবে (বন্ধ = শুধু "ওষুধের সময়") */
    var medsShowNames: Boolean
        get() = sp.getBoolean("meds_names", true)
        set(v) = sp.edit().putBoolean("meds_names", v).apply()
    var medsTaken: Set<String>
        get() = sp.getStringSet("meds_taken", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("meds_taken", v.sortedDescending().take(120).toSet()).apply()

    // ---------- v0.25: সফর ----------
    var travelOn: Boolean
        get() = sp.getBoolean("travel_on", false)
        set(v) = sp.edit().putBoolean("travel_on", v).apply()
    var travelSinceMs: Long
        get() = sp.getLong("travel_since", 0L)
        set(v) = sp.edit().putLong("travel_since", v).apply()

    // ---------- v0.25: আখিরাত, রজব, অন্তরের যত্ন ----------
    var akhirahWeekly: Boolean
        get() = sp.getBoolean("akhirah_weekly", true)
        set(v) = sp.edit().putBoolean("akhirah_weekly", v).apply()
    var rajabDua: Boolean
        get() = sp.getBoolean("rajab_dua", true)
        set(v) = sp.edit().putBoolean("rajab_dua", v).apply()
    var heartDone: Set<String>
        get() = sp.getStringSet("heart_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("heart_done", v.sortedDescending().take(300).toSet()).apply()

    // ---------- v0.25: ইশরাক ও নিষিদ্ধ সময় ----------
    /** সূর্যোদয়ের কত মিনিট পরে ইশরাক (১৫–২৩; উত্তম ২৩) */
    var ishraqMin: Int
        get() = sp.getInt("ishraq_min", 23)
        set(v) = sp.edit().putInt("ishraq_min", v).apply()

    var forbiddenOn: Boolean
        get() = sp.getBoolean("forbidden_on", true)
        set(v) = sp.edit().putBoolean("forbidden_on", v).apply()

    /** যাওয়াল ও সূর্যাস্তের আগে কত মিনিট নিষিদ্ধ ধরা হবে */
    var forbiddenMin: Int
        get() = sp.getInt("forbidden_min", 15)
        set(v) = sp.edit().putInt("forbidden_min", v).apply()

    // ---------- v0.25: তাকবিরে উলা ----------
    /** জামাতে পড়ার পর "প্রথম তাকবির পেয়েছি" টিক চাওয়া (পুরুষে শুরুতে চালু) */
    var takbirOn: Boolean
        get() = sp.getBoolean("tu_on", gender == Gender.MALE)
        set(v) = sp.edit().putBoolean("tu_on", v).apply()

    /** "তারিখ|ওয়াক্ত" — শেষ ৪৫০টা (৯০ দিন) */
    var takbirDone: Set<String>
        get() = sp.getStringSet("tu_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("tu_done", v.sortedDescending().take(450).toSet()).apply()

    fun markTakbir(d: LocalDate, p: Prayer, on: Boolean) {
        val k = com.istiqamah.app.core.TakbirUla.key(d, p)
        takbirDone = if (on) takbirDone + k else takbirDone - k
    }

    // ---------- v0.22: ফরজ গোসলের ডাক — শুধু এই ফোনে, কখনো সিঙ্ক নয় ----------
    /** ফিচারটা চালু (পর্দায় বোতাম দেখায়) */
    var ghuslOn: Boolean
        get() = sp.getBoolean("gh_on", false)
        set(v) = sp.edit().putBoolean("gh_on", v).apply()

    /** গোসলে কত মিনিট লাগে */
    var ghuslBathMin: Int
        get() = sp.getInt("gh_bath", 30)
        set(v) = sp.edit().putInt("gh_bath", v).apply()

    /** "ফরজ হয়েছে" চাপার সময় (epoch ms); 0 = নেই */
    var ghuslSinceMs: Long
        get() = sp.getLong("gh_since", 0L)
        set(v) = sp.edit().putLong("gh_since", v).apply()

    /** ১৮ ঘণ্টার বেশি পুরোনো হলে আর ডাকি না (ভুলে "করেছি" না দিলে সারাজীবন ডাকবে না) */
    val ghuslState: com.istiqamah.app.core.GhuslState?
        get() {
            val ms = ghuslSinceMs
            if (!ghuslOn || ms <= 0L || System.currentTimeMillis() - ms > 18 * 3600_000L) return null
            val zone = location?.zone ?: java.time.ZoneId.systemDefault()
            return com.istiqamah.app.core.GhuslState(java.time.Instant.ofEpochMilli(ms).atZone(zone), ghuslBathMin)
        }

    // ---------- v0.3: সুন্নত দিনলিপি ----------
    var routine: Set<NotifKind>
        get() {
            val raw = sp.getStringSet("routine", null) ?: return NotifKind.ROUTINE_DEFAULT
            return raw.mapNotNull { n -> NotifKind.entries.firstOrNull { it.name == n && it.isRoutine } }.toSet()
        }
        set(v) = sp.edit().putStringSet("routine", v.map { it.name }.toSet()).apply()

    var qailulaBeforeDhuhr: Boolean
        get() = sp.getBoolean("qailula_before", false)
        set(v) = sp.edit().putBoolean("qailula_before", v).apply()

    // ---------- v0.3: নোটিফিকেশনের শব্দ ----------
    var soundMode: SoundMode
        get() = SoundMode.entries.getOrElse(sp.getInt("sound_mode", 0)) { SoundMode.APP_CHIME }
        set(v) = sp.edit().putInt("sound_mode", v.ordinal).apply()

    /** নিজের বেছে নেওয়া রিংটোনের URI (SoundMode.CUSTOM) */
    var customSound: String?
        get() = sp.getString("custom_sound", null)
        set(v) = sp.edit().putString("custom_sound", v).apply()

    var customSoundName: String
        get() = sp.getString("custom_sound_name", "") ?: ""
        set(v) = sp.edit().putString("custom_sound_name", v).apply()

    var vibrate: Boolean
        get() = sp.getBoolean("vibrate", true)
        set(v) = sp.edit().putBoolean("vibrate", v).apply()

    /** আয়াত, আযকার, সুন্নত দিনলিপিতেও শব্দ (না হলে শুধু নামাজের রিমাইন্ডারে) */
    var soundForOthers: Boolean
        get() = sp.getBoolean("sound_others", true)
        set(v) = sp.edit().putBoolean("sound_others", v).apply()

    /**
     * Android 8+ এ চ্যানেল তৈরির পর তার শব্দ বদলানো যায় না — তাই শব্দ বদলালে নতুন সংস্করণের চ্যানেল বানাই।
     */
    var channelVersion: Int
        get() = sp.getInt("channel_ver", 1)
        set(v) = sp.edit().putInt("channel_ver", v).apply()

    /** গোপন অংশে (গুনাহ ট্র্যাকার, মুহাসাবার ইতিহাস) ঢুকতে ফোনের লক */
    var lockPrivate: Boolean
        get() = sp.getBoolean("lock_private", true)
        set(v) = sp.edit().putBoolean("lock_private", v).apply()

    /** এ সপ্তাহের লক্ষ্য — সাপ্তাহিক পর্যালোচনায় বাছাই করা, পরের শুক্রবার পর্যন্ত */
    var weeklyGoal: Pair<LocalDate, String>?
        get() {
            val d = runCatching { LocalDate.parse(sp.getString("wgoal_date", "")) }.getOrNull() ?: return null
            val g = sp.getString("wgoal", null) ?: return null
            return d to g
        }
        set(v) = sp.edit().putString("wgoal_date", v?.first?.toString()).putString("wgoal", v?.second).apply()

    // ---------- v0.8: যাকাত, সদকা, হজ (টাকার অঙ্ক Keystore দিয়ে এনক্রিপ্ট করা) ----------
    private fun secret(key: String): String = Vault.decrypt(sp.getString(key, null))
    private fun setSecret(key: String, v: String) = sp.edit().putString(key, if (v.isEmpty()) null else Vault.encrypt(v)).apply()

    var zakatInput: ZakatInput
        get() = runCatching {
            val o = org.json.JSONObject(secret("zakat_in").ifEmpty { "{}" })
            ZakatInput(
                o.optLong("cash"), o.optLong("savings"), o.optDouble("goldBhori", 0.0), o.optLong("goldP"),
                o.optDouble("silverBhori", 0.0), o.optLong("silverP"), o.optLong("business"), o.optLong("receivable"),
                o.optLong("investments"), o.optLong("debts"), NisabBasis.fromCode(o.optInt("basis")),
            )
        }.getOrDefault(ZakatInput())
        set(v) = setSecret("zakat_in", org.json.JSONObject().apply {
            put("cash", v.cash); put("savings", v.savings); put("goldBhori", v.goldBhori); put("goldP", v.goldPricePerBhori)
            put("silverBhori", v.silverBhori); put("silverP", v.silverPricePerBhori); put("business", v.business)
            put("receivable", v.receivable); put("investments", v.investments); put("debts", v.debts); put("basis", v.basis.code)
        }.toString())

    /** যাকাতের বার্ষিক হিজরি তারিখ (মাস, দিন) */
    var zakatHijri: Pair<Int, Int>?
        get() = sp.getInt("zakat_hm", 0).takeIf { it in 1..12 }?.let { it to sp.getInt("zakat_hd", 1) }
        set(v) = sp.edit().putInt("zakat_hm", v?.first ?: 0).putInt("zakat_hd", v?.second ?: 1).apply()

    /** এ বছর যাকাত দেওয়া (টাকা) আর কোন হিজরি বছরের */
    var zakatPaid: Long
        get() = secret("zakat_paid").toLongOrNull() ?: 0L
        set(v) = setSecret("zakat_paid", v.toString())

    var zakatPaidYear: Int
        get() = sp.getInt("zakat_paid_year", 0)
        set(v) = sp.edit().putInt("zakat_paid_year", v).apply()

    /** সাপ্তাহিক সদকার দিন (null = বন্ধ) */
    var sadaqahDay: java.time.DayOfWeek?
        get() = sp.getInt("sadaqah_dow", 0).takeIf { it in 1..7 }?.let { java.time.DayOfWeek.of(it) }
        set(v) = sp.edit().putInt("sadaqah_dow", v?.value ?: 0).apply()

    /** সদকার খাতা: "তারিখ:টাকা" — এনক্রিপ্ট করা, শেষ ২০০টি */
    var sadaqahLog: List<Pair<LocalDate, Long>>
        get() = secret("sadaqah_log").split(';').mapNotNull { e ->
            val d = runCatching { LocalDate.parse(e.substringBefore(':')) }.getOrNull() ?: return@mapNotNull null
            e.substringAfter(':').toLongOrNull()?.let { d to it }
        }
        set(v) = setSecret("sadaqah_log", v.takeLast(200).joinToString(";") { "${it.first}:${it.second}" })

    var dhulHijjahOn: Boolean
        get() = sp.getBoolean("dhul_hijjah", true)
        set(v) = sp.edit().putBoolean("dhul_hijjah", v).apply()

    // হজ/উমরাহ
    var hajjIntent: Boolean
        get() = sp.getBoolean("hajj_intent", false)
        set(v) = sp.edit().putBoolean("hajj_intent", v).apply()

    /** লক্ষ্য, জমা, মাসে কত — একসাথে এনক্রিপ্ট */
    var hajjMoney: Triple<Long, Long, Long>
        get() = secret("hajj_money").split(',').map { it.toLongOrNull() ?: 0L }.let { Triple(it.getOrElse(0) { 0 }, it.getOrElse(1) { 0 }, it.getOrElse(2) { 0 }) }
        set(v) = setSecret("hajj_money", "${v.first},${v.second},${v.third}")

    var hajjChecklist: Set<Int>
        get() = (sp.getStringSet("hajj_check", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = sp.edit().putStringSet("hajj_check", v.map { it.toString() }.toSet()).apply()

    // ---------- v0.7: রোজা ও রমজান ----------
    var fastingOn: Boolean
        get() = sp.getBoolean("fasting_on", true)
        set(v) = sp.edit().putBoolean("fasting_on", v).apply()

    /** ফজরের কত মিনিট আগে সাহরির ডাক */
    var suhoorLead: Int
        get() = sp.getInt("suhoor_lead", 45)
        set(v) = sp.edit().putInt("suhoor_lead", v.coerceIn(15, 120)).apply()

    var naflFasts: Set<NaflFast>
        get() = sp.getStringSet("nafl", null)?.mapNotNull { it.toIntOrNull()?.let(NaflFast::fromCode) }?.toSet() ?: NaflFast.entries.toSet()
        set(v) = sp.edit().putStringSet("nafl", v.map { it.code.toString() }.toSet()).apply()

    /** বাকি কাযা রোজা */
    var qazaFasts: Int
        get() = sp.getInt("qaza_fasts", 0)
        set(v) = sp.edit().putInt("qaza_fasts", v.coerceAtLeast(0)).apply()

    fun hijri(d: LocalDate): HijriDay? = Hijri.of(d, hijriAdjust)

    // ---------- v0.6: দৈনিক কুরআন ----------
    var quranOn: Boolean
        get() = sp.getBoolean("quran_on", true)
        set(v) = sp.edit().putBoolean("quran_on", v).apply()

    var quranGoal: QuranGoal
        get() = QuranGoal(QuranUnit.fromCode(sp.getInt("quran_unit", QuranUnit.PAGE.code)), sp.getInt("quran_amount", 1))
        set(v) = sp.edit().putInt("quran_unit", v.unit.code).putInt("quran_amount", v.amount).apply()

    /** null = ফজরের পরে (সূর্যোদয়ের ১৫ মিনিট আগে) */
    var quranAt: LocalTime?
        get() = sp.getInt("quran_at", -1).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }
        set(v) = sp.edit().putInt("quran_at", v?.let { it.hour * 60 + it.minute } ?: -1).apply()

    /** খতমের পরের আয়াত (১–৬২৩৬) */
    var quranBookmark: Int
        get() = sp.getInt("quran_bm", 1).coerceIn(1, QuranIndex.TOTAL)
        set(v) = sp.edit().putInt("quran_bm", v.coerceIn(1, QuranIndex.TOTAL)).apply()

    /** "আল-বাকারা ২:১৪২ · পৃষ্ঠা ২২" — নোটিফিকেশনে পুরো কুরআন লোড না করে দেখানোর জন্য */
    var quranBookmarkLabel: String
        get() = sp.getString("quran_bm_label", "আল-ফাতিহা ১:১ · পৃষ্ঠা ১") ?: ""
        set(v) = sp.edit().putString("quran_bm_label", v).apply()

    var quranKhatm: Int
        get() = sp.getInt("quran_khatm", 0)
        set(v) = sp.edit().putInt("quran_khatm", v).apply()

    /** কোন দিনগুলোতে লক্ষ্য পূরণ হয়েছে (শেষ ১০ দিন রাখি) — রিমাইন্ডার বন্ধ করার জন্য */
    var quranDoneDates: Set<LocalDate>
        get() = (sp.getStringSet("quran_done", emptySet()) ?: emptySet()).mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
        set(v) = sp.edit().putStringSet("quran_done", v.sortedDescending().take(10).map { it.toString() }.toSet()).apply()

    var reciter: Int
        get() = sp.getInt("reciter", 0)
        set(v) = sp.edit().putInt("reciter", v).apply()

    var quranShowBn: Boolean
        get() = sp.getBoolean("quran_bn", true)
        set(v) = sp.edit().putBoolean("quran_bn", v).apply()

    /** মুখস্থের জন্য প্রতিটি আয়াত কতবার বাজবে */
    var quranRepeat: Int
        get() = sp.getInt("quran_repeat", 1)
        set(v) = sp.edit().putInt("quran_repeat", v.coerceIn(1, 20)).apply()

    // ---------- v0.9: পাঠকের ধরন ----------
    /** ০ = আয়াত-আয়াত বাংলা অর্থসহ, ১ = শুধু আরবি (মুসহাফের মতো) */
    var quranMode: Int
        get() = sp.getInt("quran_mode", 0)
        set(v) = sp.edit().putInt("quran_mode", v.coerceIn(0, 1)).apply()

    /** ০ = পাক-ভারত (ইন্দোপাক) লিপি — বাংলাদেশে প্রচলিত, ১ = মাদানি (উসমানি) */
    var quranScript: Int
        get() = sp.getInt("quran_script", 0)
        set(v) = sp.edit().putInt("quran_script", v.coerceIn(0, 1)).apply()

    var quranArSize: Int
        get() = sp.getInt("quran_ar_size", 28)
        set(v) = sp.edit().putInt("quran_ar_size", v.coerceIn(20, 44)).apply()

    var quranBnSize: Int
        get() = sp.getInt("quran_bn_size", 17)
        set(v) = sp.edit().putInt("quran_bn_size", v.coerceIn(13, 26)).apply()

    /** আরবি হরফ মোটা করে দেখানো */
    var quranBold: Boolean
        get() = sp.getBoolean("quran_bold", true)
        set(v) = sp.edit().putBoolean("quran_bold", v).apply()

    // ---------- v0.13: মাসআলা ও পথের সঙ্গী ----------
    /** যে মাসআলার পাতাগুলো "শিখেছি" */
    var masailDone: Set<String>
        get() = sp.getStringSet("masail_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("masail_done", v).apply()

    /** পথের তিন সঙ্গীর কোনগুলো আছে */
    var companionsDone: Set<String>
        get() = sp.getStringSet("companions_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("companions_done", v).apply()

    /** আজ ট্যাবে "পথের তিন সঙ্গী" কার্ড আর দেখাব না */
    var companionsTipOff: Boolean
        get() = sp.getBoolean("companions_tip_off", false)
        set(v) = sp.edit().putBoolean("companions_tip_off", v).apply()

    /** আলেমকে জিজ্ঞেস করার প্রশ্নের খাতা — এনক্রিপ্ট করে */
    var questions: List<com.istiqamah.app.core.AlimQuestion>
        get() = runCatching {
            val a = org.json.JSONArray(secret("questions").ifEmpty { "[]" })
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                com.istiqamah.app.core.AlimQuestion(o.getLong("id"), o.optString("q"), o.optString("a"), LocalDate.parse(o.getString("d")), o.optBoolean("done"))
            }
        }.getOrDefault(emptyList())
        set(v) = setSecret("questions", org.json.JSONArray().apply {
            v.forEach { q -> put(org.json.JSONObject().apply { put("id", q.id); put("q", q.text); put("a", q.answer); put("d", q.asked.toString()); put("done", q.done) }) }
        }.toString())

    /** ওসিয়তের খসড়া — এনক্রিপ্ট করে */
    var wasiyyah: com.istiqamah.app.core.WasiyyahDraft
        get() = runCatching {
            val o = org.json.JSONObject(secret("wasiyyah").ifEmpty { return com.istiqamah.app.core.WasiyyahDraft() })
            val d = com.istiqamah.app.core.WasiyyahDraft()
            com.istiqamah.app.core.WasiyyahDraft(
                o.optString("debts"), o.optString("amanah"), o.optString("qaza"), o.optString("charity"),
                o.optString("burial", d.burial), o.optString("advice", d.advice), o.optString("contacts"),
            )
        }.getOrDefault(com.istiqamah.app.core.WasiyyahDraft())
        set(v) = setSecret("wasiyyah", org.json.JSONObject().apply {
            put("debts", v.debts); put("amanah", v.amanah); put("qaza", v.qaza); put("charity", v.charity)
            put("burial", v.burial); put("advice", v.advice); put("contacts", v.contacts)
        }.toString())

    /** শোকরের খাতা: দিনে তিনটি নিয়ামত — এনক্রিপ্ট করে (শেষ ৬০ দিন) */
    var shukr: Map<LocalDate, List<String>>
        get() = runCatching {
            val o = org.json.JSONObject(secret("shukr").ifEmpty { "{}" })
            o.keys().asSequence().associate { k -> LocalDate.parse(k) to o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getString(it) } } }
        }.getOrDefault(emptyMap())
        set(v) = setSecret("shukr", org.json.JSONObject().apply {
            v.keys.sortedDescending().take(60).forEach { d -> put(d.toString(), org.json.JSONArray(v.getValue(d))) }
        }.toString())

    /** এ সপ্তাহে মুসলিমের ছয় হকের কোনগুলো আদায় করেছি: "সপ্তাহ|key" */
    fun rightsDone(week: String): Set<String> =
        (sp.getStringSet("rights_done", emptySet()) ?: emptySet()).filter { it.startsWith("$week|") }.map { it.substringAfter('|') }.toSet()

    fun setRightsDone(week: String, keys: Set<String>) =
        sp.edit().putStringSet("rights_done", keys.map { "$week|$it" }.toSet()).apply()

    // ---------- v0.12: ইলম ও দাওয়াহ ----------
    /** মুখস্থের অবস্থা: "key|ধাপ|শেষ রিভিশন" */
    var hifz: Map<String, com.istiqamah.app.core.HifzState>
        get() = (sp.getStringSet("hifz", emptySet()) ?: emptySet()).mapNotNull { e ->
            val p = e.split('|')
            if (p.size != 3) return@mapNotNull null
            val d = runCatching { LocalDate.parse(p[2]) }.getOrNull() ?: return@mapNotNull null
            p[0] to com.istiqamah.app.core.HifzState(p[1].toIntOrNull() ?: 0, d)
        }.toMap()
        set(v) = sp.edit().putStringSet("hifz", v.map { (k, s) -> "$k|${s.level}|${s.last}" }.toSet()).apply()

    /** শেখার খাতা: "তারিখ|উৎস" (শেষ ১২০ দিন) */
    var ilmLog: Map<LocalDate, Set<com.istiqamah.app.core.IlmSource>>
        get() {
            val out = HashMap<LocalDate, MutableSet<com.istiqamah.app.core.IlmSource>>()
            (sp.getStringSet("ilm_log", emptySet()) ?: emptySet()).forEach { e ->
                val d = runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull() ?: return@forEach
                com.istiqamah.app.core.IlmSource.fromCode(e.substringAfter('|').toIntOrNull() ?: 0)?.let { out.getOrPut(d) { HashSet() }.add(it) }
            }
            return out
        }
        set(v) {
            val keep = v.keys.sortedDescending().take(120).toSet()
            sp.edit().putStringSet("ilm_log", v.filterKeys { it in keep }.flatMap { (d, ss) -> ss.map { "$d|${it.code}" } }.toSet()).apply()
        }

    /** যাদের নামাজের দাওয়াত দিতে চাই — এনক্রিপ্ট করে */
    var dawah: List<com.istiqamah.app.core.DawahPerson>
        get() = runCatching {
            val a = org.json.JSONArray(secret("dawah").ifEmpty { "[]" })
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                com.istiqamah.app.core.DawahPerson(
                    o.getLong("id"), o.optString("name"), com.istiqamah.app.core.DawahStage.fromCode(o.optInt("stage")),
                    o.optString("note"), o.optString("last").takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                )
            }
        }.getOrDefault(emptyList())
        set(v) = setSecret("dawah", org.json.JSONArray().apply {
            v.forEach { d -> put(org.json.JSONObject().apply { put("id", d.id); put("name", d.name); put("stage", d.stage.code); put("note", d.note); put("last", d.last?.toString() ?: "") }) }
        }.toString())

    /** প্রতিদিনের শেখার রিমাইন্ডার; null = বন্ধ */
    var ilmAt: LocalTime?
        get() = sp.getInt("ilm_at", -1).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }
        set(v) = sp.edit().putInt("ilm_at", v?.let { it.hour * 60 + it.minute } ?: -1).apply()

    /** আজ ট্যাবে "ইলম আজ" কার্ড */
    var ilmToday: Boolean
        get() = sp.getBoolean("ilm_today", true)
        set(v) = sp.edit().putBoolean("ilm_today", v).apply()

    // ---------- v0.11: পরিবার ----------
    var marital: com.istiqamah.app.core.Marital
        get() = com.istiqamah.app.core.Marital.fromCode(sp.getInt("marital", 0))
        set(v) = sp.edit().putInt("marital", v.code).apply()

    /** সন্তানদের নাম ও জন্মমাস — এনক্রিপ্ট করে */
    var children: List<com.istiqamah.app.core.Child>
        get() = runCatching {
            val a = org.json.JSONArray(secret("children").ifEmpty { "[]" })
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                com.istiqamah.app.core.Child(o.getLong("id"), o.optString("name"), java.time.YearMonth.parse(o.getString("born")))
            }
        }.getOrDefault(emptyList())
        set(v) = setSecret("children", org.json.JSONArray().apply {
            v.forEach { c -> put(org.json.JSONObject().apply { put("id", c.id); put("name", c.name); put("born", c.born.toString()) }) }
        }.toString())

    /** বাচ্চার দিনের নামাজ: "তারিখ|id|০-৫" (শেষ ৬০ দিন) */
    fun childSalah(childId: Long): Map<LocalDate, Int> =
        (sp.getStringSet("child_salah", emptySet()) ?: emptySet()).mapNotNull { e ->
            val p = e.split('|')
            if (p.size == 3 && p[1] == childId.toString()) {
                val d = runCatching { LocalDate.parse(p[0]) }.getOrNull() ?: return@mapNotNull null
                d to (p[2].toIntOrNull() ?: return@mapNotNull null)
            } else null
        }.toMap()

    fun setChildSalah(childId: Long, date: LocalDate, count: Int) {
        val keep = date.minusDays(60)
        val all = (sp.getStringSet("child_salah", emptySet()) ?: emptySet()).filterNot { it.startsWith("$date|$childId|") }
            .filter { e -> runCatching { !LocalDate.parse(e.substringBefore('|')).isBefore(keep) }.getOrDefault(false) }
        sp.edit().putStringSet("child_salah", (all + "$date|$childId|${count.coerceIn(0, 5)}").toSet()).apply()
    }

    /** সন্তানের ধাপের কাজগুলোর কোনটা হয়েছে: "id|ধাপের শুরু-বয়স|সূচি" */
    var childDone: Set<String>
        get() = sp.getStringSet("child_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("child_done", v).apply()

    /** সাপ্তাহিক পারিবারিক হালাকার দিন; null = বন্ধ */
    var halaqaDay: java.time.DayOfWeek?
        get() = sp.getInt("halaqa_day", 0).takeIf { it in 1..7 }?.let { java.time.DayOfWeek.of(it) }
        set(v) = sp.edit().putInt("halaqa_day", v?.value ?: 0).apply()

    /** যে সপ্তাহগুলোতে হালাকা হয়েছে (Ihsan.weekKey) */
    var halaqaDone: Set<String>
        get() = sp.getStringSet("halaqa_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("halaqa_done", v.sortedDescending().take(26).toSet()).apply()

    /** আজ ট্যাবে "পরিবার আজ" কার্ড */
    var familyToday: Boolean
        get() = sp.getBoolean("family_today", true)
        set(v) = sp.edit().putBoolean("family_today", v).apply()

    // ---------- v0.10: আখলাক ও হুকুকুল ইবাদ ----------
    /** সাপ্তাহিক আত্মীয়তার দিন; null = বন্ধ */
    var kinDay: java.time.DayOfWeek?
        get() = sp.getInt("kin_day", 0).takeIf { it in 1..7 }?.let { java.time.DayOfWeek.of(it) }
        set(v) = sp.edit().putInt("kin_day", v?.value ?: 0).apply()

    /** দেনা/পাওনা/আমানত — নাম, অঙ্ক, নোট এনক্রিপ্ট করে */
    var debts: List<com.istiqamah.app.core.DebtEntry>
        get() = runCatching {
            val a = org.json.JSONArray(secret("debts").ifEmpty { "[]" })
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                com.istiqamah.app.core.DebtEntry(
                    o.getLong("id"), com.istiqamah.app.core.DebtKind.fromCode(o.optInt("kind", 1)), o.optString("who"),
                    o.optLong("amount"), o.optString("note"),
                    o.optString("due").takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                    o.optBoolean("done"),
                )
            }
        }.getOrDefault(emptyList())
        set(v) {
            setSecret("debts", org.json.JSONArray().apply {
                v.forEach { e ->
                    put(org.json.JSONObject().apply {
                        put("id", e.id); put("kind", e.kind.code); put("who", e.who); put("amount", e.amount)
                        put("note", e.note); put("due", e.due?.toString() ?: ""); put("done", e.done)
                    })
                }
            }.toString())
            // রিমাইন্ডারের জন্য শুধু তারিখ আলাদা রাখি — নাম-অঙ্ক ছাড়া
            sp.edit().putStringSet("debt_due", com.istiqamah.app.core.Akhlaq.dueDates(v).map { it.toString() }.toSet()).apply()
        }

    val debtDue: Set<LocalDate>
        get() = (sp.getStringSet("debt_due", emptySet()) ?: emptySet()).mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    /** সাপ্তাহিক আত্মজিজ্ঞাসা: "সপ্তাহ|ক্ষেত্র|০-২" (শেষ ১২ সপ্তাহ) */
    fun akhlaqWeek(week: String): Map<String, Int> =
        (sp.getStringSet("akhlaq_check", emptySet()) ?: emptySet()).mapNotNull { e ->
            val p = e.split('|')
            if (p.size == 3 && p[0] == week) p[1] to (p[2].toIntOrNull() ?: return@mapNotNull null) else null
        }.toMap()

    fun setAkhlaqAnswer(week: String, area: String, score: Int) {
        val all = (sp.getStringSet("akhlaq_check", emptySet()) ?: emptySet()).filterNot { it.startsWith("$week|$area|") }
        val weeks = (all.map { it.substringBefore('|') } + week).distinct().sortedDescending().take(12).toSet()
        sp.edit().putStringSet("akhlaq_check", (all.filter { it.substringBefore('|') in weeks } + "$week|$area|$score").toSet()).apply()
    }

    /** আজকের ভালো আচরণ করা হয়েছে এমন দিন (শেষ ৬০) */
    var akhlaqDone: Set<LocalDate>
        get() = (sp.getStringSet("akhlaq_done", emptySet()) ?: emptySet()).mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
        set(v) = sp.edit().putStringSet("akhlaq_done", v.sortedDescending().take(60).map { it.toString() }.toSet()).apply()

    /** আজ ট্যাবে "আজকের ভালো আচরণ" কার্ড */
    var akhlaqToday: Boolean
        get() = sp.getBoolean("akhlaq_today", true)
        set(v) = sp.edit().putBoolean("akhlaq_today", v).apply()

    // ---------- v0.9.5: ইহসান ----------
    /** আজ ট্যাবে ১২ রাকাতের কার্ড — null হলে ধাপ অনুযায়ী (ঈমান ধাপ থেকে) */
    var sunnahCardOn: Boolean?
        get() = if (sp.contains("sunnah_card")) sp.getBoolean("sunnah_card", false) else null
        set(v) = sp.edit().apply { if (v == null) remove("sunnah_card") else putBoolean("sunnah_card", v) }.apply()

    /** নামাজের পর "মন কতটা ছিল?" জিজ্ঞেস করা */
    var khushuAsk: Boolean
        get() = sp.getBoolean("khushu_ask", true)
        set(v) = sp.edit().putBoolean("khushu_ask", v).apply()

    /** ইহসান ধাপে তাহাজ্জুদ চালুর পরামর্শ আর দেখাব না */
    var tahajjudTipOff: Boolean
        get() = sp.getBoolean("tahajjud_tip_off", false)
        set(v) = sp.edit().putBoolean("tahajjud_tip_off", v).apply()

    /** এ সপ্তাহের গোপন আমল — "সপ্তাহ:key"; শুধু এ ফোনে, কোনো নোটিফিকেশনে দেখানো হয় না */
    var secretDone: Set<String>
        get() = sp.getStringSet("secret_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("secret_done", v).apply()

    // ---------- v0.9: ঈমানের পাঠ ----------
    /** কুইজ পার হওয়া পাঠের key */
    var imanDone: Set<String>
        get() = sp.getStringSet("iman_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("iman_done", v).apply()

    // ---------- v0.5: পুরুষ/মহিলা, জামাত, বিরতি, নীরব রিমাইন্ডার ----------
    var gender: Gender
        get() = Gender.fromCode(sp.getInt("gender", 0))
        set(v) = sp.edit().putInt("gender", v.code).apply()

    var jamaatOn: Boolean
        get() = sp.getBoolean("jam_on", true)
        set(v) = sp.edit().putBoolean("jam_on", v).apply()

    fun jamaatRule(p: Prayer): JamaatRule {
        val def = JamaatSettings.DEFAULT_RULES.getValue(p)
        if (!sp.contains("jam_mode_${p.name}")) return def
        val fixed = sp.getInt("jam_fixed_${p.name}", -1).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }
        return JamaatRule(JamaatMode.fromCode(sp.getInt("jam_mode_${p.name}", 0)), sp.getInt("jam_min_${p.name}", 0), fixed)
    }

    fun setJamaatRule(p: Prayer, r: JamaatRule) = sp.edit()
        .putInt("jam_mode_${p.name}", r.mode.code)
        .putInt("jam_min_${p.name}", r.minutes)
        .putInt("jam_fixed_${p.name}", r.fixed?.let { it.hour * 60 + it.minute } ?: -1)
        .apply()

    /** অফিসের জামাত (null = নেই) */
    var officeDhuhr: LocalTime?
        get() = sp.getInt("office_dhuhr", 13 * 60 + 15).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }
        set(v) = sp.edit().putInt("office_dhuhr", v?.let { it.hour * 60 + it.minute } ?: -1).apply()

    var officeAsr: LocalTime?
        get() = sp.getInt("office_asr", -1).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }
        set(v) = sp.edit().putInt("office_asr", v?.let { it.hour * 60 + it.minute } ?: -1).apply()

    /** জামাতের কত মিনিট আগে ডাক */
    var jamaatLead: Int
        get() = sp.getInt("jam_lead", 15)
        set(v) = sp.edit().putInt("jam_lead", v.coerceIn(0, 60)).apply()

    /** v0.15: ওয়াক্ত ধরে জামাতের কত আগে ডাক — আগে এক মান বদলে থাকলে সেটাই সব ওয়াক্তের শুরু */
    fun jamaatLeadFor(p: Prayer): Int = when {
        sp.contains("jam_lead_${p.name}") -> sp.getInt("jam_lead_${p.name}", 15)
        sp.contains("jam_lead") -> sp.getInt("jam_lead", 15)
        else -> JamaatSettings.DEFAULT_LEADS.getValue(p)
    }

    fun setJamaatLeadFor(p: Prayer, v: Int) = sp.edit().putInt("jam_lead_${p.name}", v.coerceIn(0, 60)).apply()

    val jamaatSettings: JamaatSettings
        get() = JamaatSettings(jamaatOn, Prayer.entries.associateWith { jamaatRule(it) }, officeDhuhr, officeAsr, jamaatLead,
            leads = Prayer.entries.associateWith { jamaatLeadFor(it) }, officeLead = officeLead, officeAuto = officeAuto,
            officeLeads = Prayer.entries.associateWith { officeLeadFor(it) })

    /** v0.30.1: অফিসে জামাত হলে এই ওয়াক্তে কত মিনিট আগে ডাক (না বদলালে সাধারণটা) */
    fun officeLeadFor(p: Prayer): Int = sp.getInt("office_lead_${p.name}", officeLead)
    fun setOfficeLeadFor(p: Prayer, v: Int) = sp.edit().putInt("office_lead_${p.name}", v.coerceIn(0, 60)).apply()

    /** v0.29: অফিসে জামাত হলে কত মিনিট আগে ডাক */
    var officeLead: Int
        get() = sp.getInt("office_lead", 5)
        set(v) = sp.edit().putInt("office_lead", v.coerceIn(0, 60)).apply()
    var officeAuto: Boolean
        get() = sp.getBoolean("office_auto", true)
        set(v) = sp.edit().putBoolean("office_auto", v).apply()
    /** "আজ ঘরে" বাছা দিনগুলো — সেদিন অফিসের জামাত নয় */
    val homeDays: Set<LocalDate> get() = overrides.filterValues { it == com.istiqamah.app.core.DayOverride.HOME }.keys

    /** (মহিলা) বিরতি শুরুর তারিখ; null = নেই */
    var pausedFrom: LocalDate?
        get() = if (gender == Gender.FEMALE) runCatching { LocalDate.parse(sp.getString("paused_from", "")) }.getOrNull() else null
        set(v) = sp.edit().putString("paused_from", v?.toString() ?: "").apply()

    /** চেক-ইন না করা পর্যন্ত প্রতি ১০ মিনিটে নীরব রিমাইন্ডার */
    var silentRepeat: Boolean
        get() = sp.getBoolean("silent_repeat", false)
        set(v) = sp.edit().putBoolean("silent_repeat", v).apply()

    // ---------- v0.4: ঘরে-একা মোড ----------
    var homeModeOn: Boolean
        get() = sp.getBoolean("home_on", true)
        set(v) = sp.edit().putBoolean("home_on", v).apply()

    var workEnabled: Boolean
        get() = sp.getBoolean("work_on", true)
        set(v) = sp.edit().putBoolean("work_on", v).apply()

    var workDays: Set<DayOfWeek>
        get() = sp.getStringSet("work_days", null)?.mapNotNull { n -> DayOfWeek.entries.firstOrNull { it.name == n } }?.toSet()
            ?: WorkSchedule().days
        set(v) = sp.edit().putStringSet("work_days", v.map { it.name }.toSet()).apply()

    var workStart: LocalTime
        get() = LocalTime.of(sp.getInt("work_sh", 9), sp.getInt("work_sm", 0))
        set(v) = sp.edit().putInt("work_sh", v.hour).putInt("work_sm", v.minute).apply()

    var workEnd: LocalTime
        get() = LocalTime.of(sp.getInt("work_eh", 17), sp.getInt("work_em", 0))
        set(v) = sp.edit().putInt("work_eh", v.hour).putInt("work_em", v.minute).apply()

    /** "আজ ঘরে/বাইরে" — শুধু সাম্প্রতিক তারিখগুলো রাখি ("2026-11-20:1") */
    fun dayOverride(d: LocalDate): DayOverride = overrides[d] ?: DayOverride.AUTO

    fun setDayOverride(d: LocalDate, o: DayOverride) {
        val keep = overrides.filterKeys { !it.isBefore(d.minusDays(3)) && it != d }.toMutableMap()
        if (o != DayOverride.AUTO) keep[d] = o
        sp.edit().putStringSet("day_override", keep.map { (k, v) -> "$k:${v.code}" }.toSet()).apply()
    }

    internal val overrides: Map<LocalDate, DayOverride>
        get() = (sp.getStringSet("day_override", emptySet()) ?: emptySet()).mapNotNull { e ->
            val d = runCatching { LocalDate.parse(e.substringBefore(':')) }.getOrNull() ?: return@mapNotNull null
            d to DayOverride.fromCode(e.substringAfter(':').toIntOrNull() ?: 0)
        }.toMap()

    val homeMode: HomeMode
        get() = HomeMode(homeModeOn, WorkSchedule(workEnabled, workDays, workStart, workEnd), overrides)

    /** ঘরে-একা ওয়াক্তের শুরু ও শেষ সতর্কতায় অ্যালার্ম-ঘড়ির মতো পুরো পর্দার ডাক */
    var fullScreenCall: Boolean
        get() = sp.getBoolean("full_screen", true)
        set(v) = sp.edit().putBoolean("full_screen", v).apply()

    /** নিজের লেখা ওয়াদা ও "কেন" — ঘরে-একা নোটিফিকেশন আর ডাকের পর্দায় দেখায় */
    var pledge: String
        get() = sp.getString("pledge", "") ?: ""
        set(v) = sp.edit().putString("pledge", v.trim().take(200)).apply()

    var pledgeWhy: String
        get() = sp.getString("pledge_why", "") ?: ""
        set(v) = sp.edit().putString("pledge_why", v.trim().take(200)).apply()

    /** জবাবদিহি বন্ধু — শুধু নাম; পাঠানো হয় ইউজারের নিজের হাতে (শেয়ার) */
    var partnerName: String
        get() = sp.getString("partner", "") ?: ""
        set(v) = sp.edit().putString("partner", v.trim().take(40)).apply()

    var dailyReport: Boolean
        get() = sp.getBoolean("daily_report", true)
        set(v) = sp.edit().putBoolean("daily_report", v).apply()

    /** সাদাকার বাক্স: প্রতি কাযা/ছুটে যাওয়া ওয়াক্তে কত টাকা (০ = বন্ধ) */
    var sadaqahPerMiss: Int
        get() = sp.getInt("sadaqah_per", 0)
        set(v) = sp.edit().putInt("sadaqah_per", v.coerceIn(0, 100_000)).apply()

    var sadaqahFrom: LocalDate?
        get() = runCatching { LocalDate.parse(sp.getString("sadaqah_from", "")) }.getOrNull()
        set(v) = sp.edit().putString("sadaqah_from", v?.toString()).apply()

    var sadaqahPaid: Int
        get() = sp.getInt("sadaqah_paid", 0)
        set(v) = sp.edit().putInt("sadaqah_paid", v.coerceAtLeast(0)).apply()

    /** "ওযু করতে যাচ্ছি" চাপার পর এই সময় পর্যন্ত নাছোড় ডাক চুপ (একই দিনের একই ওয়াক্ত) */
    fun wuduUntil(d: LocalDate, p: Prayer): Long =
        if (sp.getString("wudu_key", "") == "$d:${p.ordinal}") sp.getLong("wudu_until", 0L) else 0L

    fun setWuduUntil(d: LocalDate, p: Prayer, millis: Long) =
        sp.edit().putString("wudu_key", "$d:${p.ordinal}").putLong("wudu_until", millis).apply()

    /** v0.15: কোন ওয়াক্তে কখন পর্যন্ত কড়া ডাক চুপ ("এখনই যাচ্ছি" / "১০ মিনিট পরে") */
    fun wuduEntry(): Pair<Pair<LocalDate, Prayer>, Long>? {
        val k = sp.getString("wudu_key", "") ?: return null
        val d = runCatching { LocalDate.parse(k.substringBefore(':')) }.getOrNull() ?: return null
        val p = k.substringAfter(':').toIntOrNull()?.takeIf { it in 0..4 }?.let(Prayer::fromOrdinal) ?: return null
        return (d to p) to sp.getLong("wudu_until", 0L)
    }

    /** v0.15: কড়া মাত্রায় অন্য অ্যাপের ওপরেও পুরো পর্দা (অনুমতি থাকলে) */
    var strongOverlay: Boolean
        get() = sp.getBoolean("strong_overlay", true)
        set(v) = sp.edit().putBoolean("strong_overlay", v).apply()

    /** ঘরের পরিবেশের চেকলিস্টে কোনগুলোতে টিক */
    var homeSetupDone: Set<Int>
        get() = (sp.getStringSet("home_setup", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = sp.edit().putStringSet("home_setup", v.map { it.toString() }.toSet()).apply()

    var batteryGuideSeen: Boolean
        get() = sp.getBoolean("battery_seen", false)
        set(v) = sp.edit().putBoolean("battery_seen", v).apply()

    // ---------- v0.18: সময়মতো কাজ — হালাল রুজি ----------
    var workRemindOn: Boolean
        get() = sp.getBoolean("work_rem_on", false)
        set(v) = sp.edit().putBoolean("work_rem_on", v).apply()

    var workReminders: com.istiqamah.app.core.WorkReminders
        get() = com.istiqamah.app.core.WorkReminders(
            leave = sp.getBoolean("work_rem_leave", true),
            start = sp.getBoolean("work_rem_start", true),
            end = sp.getBoolean("work_rem_end", false),
            commuteMin = sp.getInt("work_commute", 30),
        )
        set(v) = sp.edit().putBoolean("work_rem_leave", v.leave).putBoolean("work_rem_start", v.start)
            .putBoolean("work_rem_end", v.end).putInt("work_commute", v.commuteMin.coerceIn(0, 180)).apply()

    // ---------- v0.17: শরীরের হক ----------
    /** কোন দিন কোন কাজ হয়েছে (শেষ ১২০ দিন) */
    var bodyLog: Map<LocalDate, Set<com.istiqamah.app.core.BodyAct>>
        get() {
            val out = HashMap<LocalDate, MutableSet<com.istiqamah.app.core.BodyAct>>()
            (sp.getStringSet("body_log", emptySet()) ?: emptySet()).forEach { e ->
                val d = runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull() ?: return@forEach
                com.istiqamah.app.core.BodyAct.entries.firstOrNull { it.name == e.substringAfter('|') }?.let { out.getOrPut(d) { HashSet() }.add(it) }
            }
            return out
        }
        set(v) {
            val keep = v.keys.sortedDescending().take(120).toSet()
            sp.edit().putStringSet("body_log", v.filterKeys { it in keep }.flatMap { (d, ss) -> ss.map { "$d|${it.name}" } }.toSet()).apply()
        }

    fun toggleBody(d: LocalDate, a: com.istiqamah.app.core.BodyAct) {
        val m = bodyLog.toMutableMap()
        val cur = m[d].orEmpty()
        m[d] = if (a in cur) cur - a else cur + a
        bodyLog = m
    }

    var fitLevel: com.istiqamah.app.core.FitLevel
        get() = com.istiqamah.app.core.FitLevel.entries.firstOrNull { it.name == sp.getString("fit_level", null) } ?: com.istiqamah.app.core.FitLevel.START
        set(v) = sp.edit().putString("fit_level", v.name).apply()

    // ---------- v0.19: দৈনন্দিন সহায়ক ----------
    /** রান্নার গ্যাসের সময়সূচির ডাক */
    var gasOn: Boolean
        get() = sp.getBoolean("gas_on", false)
        set(v) = sp.edit().putBoolean("gas_on", v).apply()

    var gasSettings: com.istiqamah.app.core.GasSettings
        get() {
            val raw = sp.getString("gas_slots", null)
            val slots = raw?.split(';')?.mapNotNull { e ->
                val p = e.split(',')
                if (p.size < 3) return@mapNotNull null
                val a = runCatching { LocalTime.parse(p[0]) }.getOrNull() ?: return@mapNotNull null
                val b = runCatching { LocalTime.parse(p[1]) }.getOrNull() ?: return@mapNotNull null
                com.istiqamah.app.core.GasSlot(a, b, p[2] == "1")
            } ?: com.istiqamah.app.core.GasSettings.DEFAULT_SLOTS
            return com.istiqamah.app.core.GasSettings(slots, sp.getInt("gas_before", 10), sp.getInt("gas_endwarn", 20))
        }
        set(v) = sp.edit()
            .putString("gas_slots", v.slots.take(9).joinToString(";") { "${it.start},${it.end},${if (it.on) 1 else 0}" })
            .putInt("gas_before", v.beforeMin.coerceIn(0, 60)).putInt("gas_endwarn", v.endWarnMin.coerceIn(0, 60)).apply()

    /** পছন্দের সময়ে ব্যায়াম */
    var exerciseOn: Boolean
        get() = sp.getBoolean("ex_on", false)
        set(v) = sp.edit().putBoolean("ex_on", v).apply()

    var exerciseTime: com.istiqamah.app.core.ExerciseTime
        get() = com.istiqamah.app.core.ExerciseTime(
            LocalTime.of(sp.getInt("ex_h", 16), sp.getInt("ex_m", 30)),
            (sp.getStringSet("ex_days", null)?.mapNotNull { runCatching { java.time.DayOfWeek.valueOf(it) }.getOrNull() }?.toSet())
                ?: java.time.DayOfWeek.entries.toSet(),
        )
        set(v) = sp.edit().putInt("ex_h", v.at.hour).putInt("ex_m", v.at.minute).putStringSet("ex_days", v.days.map { it.name }.toSet()).apply()

    // ---------- v0.19: যিকির ----------
    /** নামাজে চিহ্ন দেওয়ার পর তাসবিহ-আয়াতুল কুরসির ছোট নোটিফিকেশন */
    var dhikrAfterPrayer: Boolean
        get() = sp.getBoolean("dhikr_after", true)
        set(v) = sp.edit().putBoolean("dhikr_after", v).apply()

    /** জুমার দিন আসরের পর দরুদের ডাক */
    var jumuahDurood: Boolean
        get() = sp.getBoolean("durood_on", true)
        set(v) = sp.edit().putBoolean("durood_on", v).apply()

    /** কোন দিন কোন যিকির শেষ হয়েছে ("2026-12-01|SLEEP") — শেষ ৬০ দিন */
    var dhikrDone: Set<String>
        get() = sp.getStringSet("dhikr_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("dhikr_done", v.sortedDescending().take(900).toSet()).apply()

    /** v0.21: টিক দেওয়া/তোলা — প্রতি নামাজের তাসবিহ, কুরসি ইত্যাদি */
    fun toggleDhikr(key: String, on: Boolean) { dhikrDone = if (on) dhikrDone + key else dhikrDone - key }

    /** v0.21: ফজর ও মাগরিবের পর ৭ বার "আজিরনি মিনান নার" — নিজে চালু করলে */
    var dhikrNar: Boolean
        get() = sp.getBoolean("dhikr_nar", false)
        set(v) = sp.edit().putBoolean("dhikr_nar", v).apply()

    /** v0.21: সকাল-সন্ধ্যার সব আযকার প্রতিদিন (false = মূলগুলো + দিনে দিনে ঘুরে আসা ৩টা) */
    var azkarAllDaily: Boolean
        get() = sp.getBoolean("azkar_all", false)
        set(v) = sp.edit().putBoolean("azkar_all", v).apply()

    /** v0.21: "সুবহানাল্লাহি ওয়া বিহামদিহি, সুবহানাল্লাহিল আযিম" একসাথে (false = শুধু প্রথম অংশ) */
    var azkarCombined: Boolean
        get() = sp.getBoolean("azkar_combined", true)
        set(v) = sp.edit().putBoolean("azkar_combined", v).apply()

    fun markDhikr(d: LocalDate, key: String) { dhikrDone = dhikrDone + "$d|$key" }

    // ---------- v0.19: ম্যাক-ফোনের ভাগাভাগি ----------
    /** যেখানে আছেন সেখানেই ডাক — ম্যাকে কাজ করলে ম্যাকে, নইলে ফোনে */
    var routeToActive: Boolean
        get() = sp.getBoolean("route_active", true)
        set(v) = sp.edit().putBoolean("route_active", v).apply()

    // ---------- v0.19: "আমার সংগ্রাম" — সব এনক্রিপ্টেড, কখনো সিঙ্ক নয় ----------
    var struggles: List<com.istiqamah.app.core.MyStruggle>
        get() = runCatching {
            val a = org.json.JSONArray(secret("struggles").ifEmpty { "[]" })
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val log = HashMap<LocalDate, Boolean>()
                o.optJSONObject("log")?.let { l -> l.keys().forEach { k -> runCatching { log[LocalDate.parse(k)] = l.getBoolean(k) } } }
                com.istiqamah.app.core.MyStruggle(
                    id = o.getString("id"),
                    key = o.optString("key").ifBlank { null },
                    name = o.optString("name"),
                    since = runCatching { LocalDate.parse(o.getString("since")) }.getOrDefault(LocalDate.now()),
                    whenAt = o.optString("when").split(',').mapNotNull { n -> com.istiqamah.app.core.StruggleWhen.entries.firstOrNull { it.name == n } }.toSet(),
                    goal = com.istiqamah.app.core.StruggleGoal.entries.firstOrNull { it.name == o.optString("goal") } ?: com.istiqamah.app.core.StruggleGoal.QUIT,
                    triggerAt = o.optString("trig").ifBlank { null }?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                    myPlan = o.optString("plan"),
                    log = log,
                )
            }
        }.getOrDefault(emptyList())
        set(v) {
            val a = org.json.JSONArray()
            v.forEach { m ->
                val keepLog = m.log.keys.sortedDescending().take(400).toSet()
                a.put(org.json.JSONObject().put("id", m.id).put("key", m.key ?: "").put("name", m.name.take(80))
                    .put("since", m.since.toString()).put("when", m.whenAt.joinToString(",") { it.name })
                    .put("goal", m.goal.name).put("trig", m.triggerAt?.toString() ?: "").put("plan", m.myPlan.take(500))
                    .put("log", org.json.JSONObject().also { l -> m.log.filterKeys { it in keepLog }.forEach { (d, b) -> l.put(d.toString(), b) } }))
            }
            setSecret("struggles", if (v.isEmpty()) "" else a.toString())
            // নোটিফিকেশনের জন্য শুধু সময় আর সংখ্যা — নাম নয় (সাধারণ প্রেফে)
            sp.edit().putInt("struggle_n", v.size)
                .putStringSet("struggle_trig", v.mapNotNull { it.triggerAt?.toString() }.toSet()).apply()
        }

    /** কয়টা সংগ্রাম চলছে — নাম ছাড়া (রিমাইন্ডারের জন্য, পিন ছাড়াই পড়া যায়) */
    val struggleCount: Int get() = sp.getInt("struggle_n", 0)

    val struggleTriggers: Set<LocalTime>
        get() = (sp.getStringSet("struggle_trig", emptySet()) ?: emptySet()).mapNotNull { runCatching { LocalTime.parse(it) }.getOrNull() }.toSet()

    /** রাতের নিরপেক্ষ খোঁজ */
    var struggleNightAt: LocalTime?
        get() = if (sp.getBoolean("struggle_night_on", true)) LocalTime.of(sp.getInt("struggle_night_h", 22), sp.getInt("struggle_night_m", 15)) else null
        set(v) {
            if (v == null) sp.edit().putBoolean("struggle_night_on", false).apply()
            else sp.edit().putBoolean("struggle_night_on", true).putInt("struggle_night_h", v.hour).putInt("struggle_night_m", v.minute).apply()
        }

    // ---------- v0.19: কুরআনের পাঠ ও আখিরাত ----------
    var qLessonSince: LocalDate?
        get() = sp.getString("qlesson_since", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        set(v) = sp.edit().putString("qlesson_since", v?.toString()).apply()

    var qLessonsDone: Set<String>
        get() = sp.getStringSet("qlesson_done", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("qlesson_done", v).apply()

    /** "আমার আসল ঠিকানা"-র হিসাবের জন্য জন্মসাল (শুধু ফোনে) */
    var birthYear: Int
        get() = sp.getInt("birth_year", 0)
        set(v) = sp.edit().putInt("birth_year", v).apply()

    // ---------- v0.20: উস্তাদের ওজিফা ----------
    var wazifas: List<com.istiqamah.app.core.Wazifa>
        get() = runCatching {
            val a = org.json.JSONArray(sp.getString("wazifas", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val items = o.optJSONArray("items")?.let { x -> (0 until x.length()).map { j -> x.getJSONObject(j).let { com.istiqamah.app.core.WazifaItem(it.optString("t"), it.optInt("n"), it.optInt("ce", 0), it.optString("cu", "")) } } }.orEmpty()
                val times = o.optJSONArray("times")?.let { x -> (0 until x.length()).mapNotNull { j -> runCatching { LocalTime.parse(x.getString(j)) }.getOrNull() } }.orEmpty()
                com.istiqamah.app.core.Wazifa(o.getString("id"), o.optString("title"), items, o.optString("from"), times)
            }
        }.getOrDefault(emptyList())
        set(v) {
            val a = org.json.JSONArray()
            v.take(com.istiqamah.app.core.Wazifas.MAX).map { com.istiqamah.app.core.Wazifas.clean(it) }.forEach { w ->
                a.put(org.json.JSONObject().put("id", w.id).put("title", w.title).put("from", w.from)
                    .put("items", org.json.JSONArray().also { x -> w.items.forEach { x.put(org.json.JSONObject().put("t", it.text).put("n", it.count).put("ce", it.cueEvery).put("cu", it.cue)) } })
                    .put("times", org.json.JSONArray(w.times.map { it.toString() })))
            }
            sp.edit().putString("wazifas", a.toString()).apply()
        }

    // ---------- v0.26: সম্প্রতি খোঁজা ----------
    var recentSearches: List<String>
        get() = sp.getString("recent_search", "")!!.split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("recent_search", v.take(8).joinToString("\n")).apply()
    fun addRecentSearch(q: String) { recentSearches = (listOf(q) + recentSearches.filter { it != q }).take(8) }

    // ---------- v0.26: কাউন্টারের সংকেত ----------
    /** ধাপ/আমল শেষে: 0 = শুধু ভাইব্রেশন, 1 = ভাইব্রেশন + ছোট শব্দ, 2 = কিছুই না */
    var counterDoneSignal: Int
        get() = sp.getInt("ctr_done_sig", 0)
        set(v) = sp.edit().putInt("ctr_done_sig", v).apply()
    /** v0.27: অর্ধেক হলে সংকেত */
    var counterHalf: Boolean
        get() = sp.getBoolean("ctr_half", true)
        set(v) = sp.edit().putBoolean("ctr_half", v).apply()
    /** v0.27: প্রতি চাপে হালকা টিক */
    var counterTapTick: Boolean
        get() = sp.getBoolean("ctr_tick", false)
        set(v) = sp.edit().putBoolean("ctr_tick", v).apply()
    /** মাঝের চিহ্ন — প্রতি এত বারে ছোট দুই টুক ভাইব্রেশন */
    var counterMarks: Set<Int>
        get() = sp.getString("ctr_marks", "")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = sp.edit().putString("ctr_marks", v.sorted().joinToString(",")).apply()

    /** ওজিফা মাঝপথে ছেড়ে গেলে কোথায় ছিলেন: (তারিখ, আইডি) → (ধাপ, সংখ্যা) — শুধু আজকেরটা */
    fun wazifaProgress(d: LocalDate, id: String): Pair<Int, Int> {
        val v = sp.getString("wz_prog_$id", null)?.split('|') ?: return 0 to 0
        if (v.size != 3 || v[0] != d.toString()) return 0 to 0
        return (v[1].toIntOrNull() ?: 0) to (v[2].toIntOrNull() ?: 0)
    }

    fun setWazifaProgress(d: LocalDate, id: String, step: Int, count: Int) =
        sp.edit().putString("wz_prog_$id", "$d|$step|$count").apply()

    // ---------- v0.20: দাওয়াত ও তাবলিগ ----------
    var tabligh: com.istiqamah.app.core.TablighSettings
        get() {
            val d = com.istiqamah.app.core.TablighSettings()
            fun prayer(k: String, def: Prayer?): Prayer? = when (val n = sp.getInt(k, -2)) { -2 -> def; -1 -> null; else -> Prayer.entries.getOrNull(n) ?: def }
            fun day(k: String): java.time.DayOfWeek? = sp.getInt(k, 0).takeIf { it in 1..7 }?.let { java.time.DayOfWeek.of(it) }
            return com.istiqamah.app.core.TablighSettings(
                enabled = sp.getBoolean("tb_on", false),
                mashwaraAfter = prayer("tb_mash", d.mashwaraAfter),
                talimMasjidAfter = prayer("tb_talim_m", d.talimMasjidAfter),
                talimHomeAt = when (val m = sp.getInt("tb_talim_h", -2)) { -2 -> d.talimHomeAt; -1 -> null; else -> LocalTime.of(m / 60, m % 60) },
                mehnatTargetMin = sp.getInt("tb_target", d.mehnatTargetMin),
                gashtOwn = day("tb_g1"),
                // v0.26: পুরোনো "পাশের মসজিদ" একটা দিন থাকলে সেটাই নতুন তালিকার প্রথম দিন
                gashtOther = sp.getString("tb_g_other", null)?.let { com.istiqamah.app.core.Tabligh.decodeOther(it) }
                    ?: day("tb_g2")?.let { mapOf(it to "") } ?: emptyMap(),
                gashtLeadMin = sp.getInt("tb_glead", d.gashtLeadMin),
                khurujStart = sp.getString("tb_kstart", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                khurujDays = sp.getInt("tb_kdays", d.khurujDays),
                halqaDay = day("tb_halqa_d"),
                halqaAfter = Prayer.entries.getOrNull(sp.getInt("tb_halqa_p", 0)) ?: Prayer.FAJR,
                halqaPlace = sp.getString("tb_halqa_at", "").orEmpty(),
                shabDay = day("tb_shab_d"),
                shabFrom = Prayer.entries.getOrNull(sp.getInt("tb_shab_p", Prayer.ASR.ordinal)) ?: Prayer.ASR,
                shabPlace = sp.getString("tb_shab_at", "").orEmpty(),
                jors = com.istiqamah.app.core.Tabligh.decodeJors(sp.getString("tb_jors", "")),
            )
        }
        set(v) {
            sp.edit().putBoolean("tb_on", v.enabled)
                .putInt("tb_mash", v.mashwaraAfter?.ordinal ?: -1)
                .putInt("tb_talim_m", v.talimMasjidAfter?.ordinal ?: -1)
                .putInt("tb_talim_h", v.talimHomeAt?.let { it.hour * 60 + it.minute } ?: -1)
                .putInt("tb_target", v.mehnatTargetMin.coerceIn(10, 600))
                .putInt("tb_g1", v.gashtOwn?.value ?: 0)
                .putString("tb_g_other", com.istiqamah.app.core.Tabligh.encodeOther(v.gashtOther))
                .putInt("tb_glead", v.gashtLeadMin.coerceIn(0, 120))
                .putString("tb_kstart", v.khurujStart?.toString())
                .putInt("tb_kdays", v.khurujDays.coerceIn(1, 120))
                .putInt("tb_halqa_d", v.halqaDay?.value ?: 0)
                .putInt("tb_halqa_p", v.halqaAfter.ordinal)
                .putString("tb_halqa_at", v.halqaPlace.trim().take(40))
                .putInt("tb_shab_d", v.shabDay?.value ?: 0)
                .putInt("tb_shab_p", v.shabFrom.ordinal)
                .putString("tb_shab_at", v.shabPlace.trim().take(40))
                .putString("tb_jors", com.istiqamah.app.core.Tabligh.encodeJors(v.jors))
                .apply()
        }

    /** কোন দিন কোন কাজ হয়েছে (শেষ ১২০ দিন) */
    var tablighLog: Map<LocalDate, Set<com.istiqamah.app.core.TablighTask>>
        get() {
            val out = HashMap<LocalDate, MutableSet<com.istiqamah.app.core.TablighTask>>()
            (sp.getStringSet("tb_log", emptySet()) ?: emptySet()).forEach { e ->
                val d = runCatching { LocalDate.parse(e.substringBefore('|')) }.getOrNull() ?: return@forEach
                com.istiqamah.app.core.TablighTask.entries.firstOrNull { it.name == e.substringAfter('|') }?.let { out.getOrPut(d) { HashSet() }.add(it) }
            }
            return out
        }
        set(v) {
            val keep = v.keys.sortedDescending().take(120).toSet()
            sp.edit().putStringSet("tb_log", v.filterKeys { it in keep }.flatMap { (d, ss) -> ss.map { "$d|${it.name}" } }.toSet()).apply()
        }

    fun toggleTabligh(d: LocalDate, t: com.istiqamah.app.core.TablighTask) {
        val m = tablighLog.toMutableMap()
        val cur = m[d].orEmpty()
        m[d] = if (t in cur) cur - t else cur + t
        tablighLog = m
    }

    /** দৈনিক মেহনতের মিনিট */
    var mehnatMin: Map<LocalDate, Int>
        get() = (sp.getStringSet("tb_min", emptySet()) ?: emptySet()).mapNotNull { e ->
            val d = runCatching { LocalDate.parse(e.substringBefore(':')) }.getOrNull() ?: return@mapNotNull null
            d to (e.substringAfter(':').toIntOrNull() ?: 0)
        }.toMap()
        set(v) {
            val keep = v.keys.sortedDescending().take(120).toSet()
            sp.edit().putStringSet("tb_min", v.filterKeys { it in keep }.filterValues { it > 0 }.map { (d, n) -> "$d:$n" }.toSet()).apply()
        }

    /** কোন মাসে আল্লাহর রাস্তায় বের হওয়া হয়েছে */
    var khurujDone: Set<java.time.YearMonth>
        get() = (sp.getStringSet("tb_kdone", emptySet()) ?: emptySet()).mapNotNull { runCatching { java.time.YearMonth.parse(it) }.getOrNull() }.toSet()
        set(v) = sp.edit().putStringSet("tb_kdone", v.map { it.toString() }.toSet()).apply()

    /** ফজরের পর হাঁটার রিমাইন্ডার */
    var walkReminder: Boolean
        get() = sp.getBoolean("walk_on", false)
        set(v) = sp.edit().putBoolean("walk_on", v).apply()

    // ---------- v0.14: ম্যাকের সাথে Wi-Fi সিঙ্ক; v0.18: একাধিক ম্যাক (বাসা, অফিস…) ----------
    /** জোড়া লাগানো সব ম্যাক (গোপন চাবিসহ লিংক) — এনক্রিপ্ট করে রাখা */
    var syncPairs: List<com.istiqamah.app.core.PairInfo>
        get() {
            val many = secret("sync_pairs").lines().mapNotNull { com.istiqamah.app.core.SyncPair.parse(it.ifBlank { null }) }
            if (many.isNotEmpty()) return many.distinctBy { it.macId }
            // ০.১৪–০.১৭-এর একটা জোড়া থেকে নতুন তালিকায়
            val old = com.istiqamah.app.core.SyncPair.parse(secret("sync_pair").ifBlank { null }) ?: return emptyList()
            setSecret("sync_pairs", com.istiqamah.app.core.SyncPair.uri(old))
            listOf("host", "at", "ok", "mac").forEach { k ->
                val v = sp.all["sync_$k"] ?: return@forEach
                val e = sp.edit()
                when (v) {
                    is String -> e.putString("sync_${k}_${old.macId}", v)
                    is Long -> e.putLong("sync_${k}_${old.macId}", v)
                    is Boolean -> e.putBoolean("sync_${k}_${old.macId}", v)
                }
                e.remove("sync_$k").apply()
            }
            setSecret("sync_pair", "")
            return listOf(old)
        }
        set(v) = setSecret("sync_pairs", v.distinctBy { it.macId }.joinToString("\n") { com.istiqamah.app.core.SyncPair.uri(it) })

    /** নতুন জোড়া যোগ বা একই ম্যাকের নতুন QR হলে বদলানো */
    fun addSyncPair(info: com.istiqamah.app.core.PairInfo) {
        syncPairs = syncPairs.filter { it.macId != info.macId } + info
        setSyncHost(info.macId, "")
        setSyncMacName(info.macId, info.name)
    }

    fun removeSyncPair(macId: String) {
        syncPairs = syncPairs.filter { it.macId != macId }
        sp.edit().remove("sync_host_$macId").remove("sync_at_$macId").remove("sync_ok_$macId").remove("sync_mac_$macId").apply()
    }

    /** এই ফোনের এলোমেলো আইডি (একবার তৈরি) */
    val syncDeviceId: String
        get() = sp.getString("sync_dev", null) ?: com.istiqamah.app.core.SyncPair.newId().also { sp.edit().putString("sync_dev", it).apply() }

    /** শেষবার যে ঠিকানায় এই ম্যাক পাওয়া গিয়েছিল (host:port) */
    fun syncHost(macId: String): String = sp.getString("sync_host_$macId", "") ?: ""
    fun setSyncHost(macId: String, v: String) = sp.edit().putString("sync_host_$macId", v).apply()
    fun syncAt(macId: String): Long = sp.getLong("sync_at_$macId", 0L)
    fun setSyncAt(macId: String, v: Long) = sp.edit().putLong("sync_at_$macId", v).apply()
    fun syncOk(macId: String): Boolean = sp.getBoolean("sync_ok_$macId", false)
    fun setSyncOk(macId: String, v: Boolean) = sp.edit().putBoolean("sync_ok_$macId", v).apply()
    fun syncMacName(macId: String): String = sp.getString("sync_mac_$macId", "") ?: ""
    fun setSyncMacName(macId: String, v: String) = sp.edit().putString("sync_mac_$macId", v.take(40)).apply()
}

/** নোটিফিকেশনের শব্দ কোথা থেকে */
enum class SoundMode(val bn: String) {
    APP_CHIME("অ্যাপের মৃদু \"টুম\" শব্দ"),
    PHONE_DEFAULT("ফোনের ডিফল্ট নোটিফিকেশন শব্দ"),
    CUSTOM("নিজের পছন্দের রিংটোন"),
    SILENT("নীরব (শুধু ভাইব্রেশন)"),
}
