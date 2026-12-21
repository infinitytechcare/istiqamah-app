package com.istiqamah.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.media.AudioAttributes
import android.net.Uri
import android.provider.Settings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.istiqamah.app.MainActivity
import com.istiqamah.app.R
import com.istiqamah.app.core.AfterPrayer
import com.istiqamah.app.core.AfterPrayerItem
import com.istiqamah.app.core.Amal
import com.istiqamah.app.core.AzkarSet
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.ContentItem
import com.istiqamah.app.core.ContentPicker
import com.istiqamah.app.core.format
import com.istiqamah.app.core.formatSingle
import com.istiqamah.app.core.NotifKind
import com.istiqamah.app.core.PlannedNotif
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.PrayerStatus
import com.istiqamah.app.core.Weekly
import com.istiqamah.app.core.Report
import com.istiqamah.app.core.Gender
import com.istiqamah.app.core.Intensity
import com.istiqamah.app.core.Pause
import com.istiqamah.app.core.Fasting
import com.istiqamah.app.core.NaflFast
import com.istiqamah.app.core.Situation
import com.istiqamah.app.data.AzkarRepo
import com.istiqamah.app.data.ContentRepo
import com.istiqamah.app.data.LogStore
import com.istiqamah.app.data.Prefs
import com.istiqamah.app.data.SoundMode
import com.istiqamah.app.engine.Engine
import java.time.Duration
import java.time.LocalDate

object Notifier {
    const val CH_PRAYER = "prayer"
    const val CH_AYAH = "ayah"
    const val CH_SUNNAH = "sunnah"
    /** v0.5: চেক-ইন না করা পর্যন্ত প্রতি ১০ মিনিটে — শব্দ/ভাইব্রেশন ছাড়া */
    const val CH_SILENT = "silent"
    const val EXTRA_OPEN_CONTENT = "open_content"
    /** নোটিফিকেশন থেকে কোন স্ক্রিন খুলবে: "azkar:MORNING", "muhasaba", "weekly" */
    const val EXTRA_ROUTE = "route"

    /** চ্যানেলের আসল আইডি — শব্দ বদলালে সংস্করণ বাড়ে (Android 8+ এ পুরনো চ্যানেলের শব্দ বদলানো যায় না) */
    fun channelId(ctx: Context, base: String) = "${base}_v${Prefs(ctx).channelVersion}"

    /** বেছে নেওয়া শব্দের URI; নীরব হলে null */
    fun soundUri(ctx: Context, prefs: Prefs = Prefs(ctx)): Uri? = when (prefs.soundMode) {
        // R.raw সরাসরি উল্লেখ — নইলে release বিল্ডের resource shrinker ফাইলটা মুছে ফেলত
        SoundMode.APP_CHIME -> Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${ctx.packageName}/${R.raw.notify_chime}")
        SoundMode.PHONE_DEFAULT -> Settings.System.DEFAULT_NOTIFICATION_URI
        SoundMode.CUSTOM -> prefs.customSound?.let(Uri::parse) ?: Settings.System.DEFAULT_NOTIFICATION_URI
        SoundMode.SILENT -> null
    }

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val prefs = Prefs(ctx)
        val v = prefs.channelVersion
        // পুরনো সংস্করণের চ্যানেল মুছে ফেলি (v0.1/v0.2-এর "prayer", "ayah" সহ)
        nm.notificationChannels
            .filter { c -> listOf(CH_PRAYER, CH_AYAH, CH_SUNNAH, CH_SILENT).any { c.id == it || c.id.startsWith("${it}_v") } && !c.id.endsWith("_v$v") }
            .forEach { nm.deleteNotificationChannel(it.id) }
        val sound = soundUri(ctx, prefs)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        fun ch(base: String, name: String, importance: Int, desc: String, withSound: Boolean) =
            NotificationChannel(channelId(ctx, base), name, importance).apply {
                description = desc
                if (withSound && sound != null) setSound(sound, attrs) else setSound(null, null)
                enableVibration(prefs.vibrate)
                if (prefs.vibrate) vibrationPattern = longArrayOf(0, 220, 120, 220)
            }
        nm.createNotificationChannel(ch(CH_PRAYER, "নামাজের রিমাইন্ডার", NotificationManager.IMPORTANCE_HIGH,
            "ওয়াক্ত শুরুতে পুরস্কার, ১০ মিনিট পরে ক্ষতি, শেষের আগে সতর্কতা", withSound = true))
        nm.createNotificationChannel(ch(CH_AYAH, "আয়াত, আযকার ও মুহাসাবা", NotificationManager.IMPORTANCE_DEFAULT,
            "দৈনিক আয়াত, সকাল-সন্ধ্যার আযকার, রাতের মুহাসাবা, জুমা", prefs.soundForOthers))
        nm.createNotificationChannel(ch(CH_SUNNAH, "সুন্নত দিনলিপি", NotificationManager.IMPORTANCE_DEFAULT,
            "খাবার, কাইলুলা, ঘুম, দোহা, তাহাজ্জুদ, সুন্নত রোজা", prefs.soundForOthers))
        nm.createNotificationChannel(NotificationChannel(channelId(ctx, CH_SILENT), "নীরব রিমাইন্ডার", NotificationManager.IMPORTANCE_LOW).apply {
            description = "চেক-ইন না করা পর্যন্ত প্রতি ১০ মিনিটে, শব্দ ছাড়া"
            setSound(null, null)
            enableVibration(false)
        })
    }

    /** শব্দ/ভাইব্রেশনের সেটিং বদলের পর — নতুন সংস্করণের চ্যানেল */
    fun applySoundSettings(ctx: Context) {
        val prefs = Prefs(ctx)
        prefs.channelVersion = prefs.channelVersion + 1
        createChannels(ctx)
    }

    fun canPost(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** অ্যালার্ম বাজলে: পরিস্থিতি যাচাই করে কন্টেন্টসহ নোটিফিকেশন দেখানো */
    fun showFor(ctx: Context, kind: NotifKind, prayer: Prayer?, date: LocalDate, isTest: Boolean = false, slot: Int = 0) {
        if (!canPost(ctx)) return
        createChannels(ctx)
        val store = LogStore.get(ctx)
        val today = Engine.today(ctx)
        val items = ContentRepo.forUser(ctx)
        val seen = store.seenMap()

        if (!kind.isPrayer || prayer == null) {
            showExtra(ctx, kind, date, slot)
            return
        }

        // ইতিমধ্যে লগ হয়ে গেলে আর বিরক্ত করব না
        if (!isTest && store.day(date).status(prayer) != null) return
        // বিরতিতে নামাজ মাফ
        if (!isTest && Pause.isPaused(date, Prefs(ctx).pausedFrom)) return

        val window = Engine.windows(ctx, date)?.firstOrNull { it.prayer == prayer } ?: return
        val now = Engine.now(ctx)
        if (!isTest && !now.isBefore(window.end)) return // ওয়াক্ত শেষ — দেরিতে বাজা অ্যালার্ম ফেলে দিই

        // v0.3: শুরুতে শুধু সবচেয়ে বড় পুরস্কার → ১০ মিনিট পরে (না পড়লে) বড় ক্ষতি → মাঝামাঝি আরেক পুরস্কার → শেষে ক্ষতি+পুরস্কার।
        // ৩০ দিনের মধ্যে একই আয়াত/হাদিস আবার আসে না; "major" আগে।
        val salt = prayer.ordinal * 3 + kind.ordinal
        val name = prayerName(date, prayer)
        // v0.4: ঘরে-একা ওয়াক্ত — ছোট প্রথম ধাপ, নিজের ওয়াদা, পুরো পর্দার ডাক, বাকি সময়ের কাউন্টডাউন
        val prefs = Prefs(ctx)
        val home = Situation.isHome(window.start, prefs.homeMode)
        val micro = Situation.microStep(salt + date.dayOfMonth)
        // "ওযু করতে যাচ্ছি" চাপার পরের ১২ মিনিট নাছোড় ডাক নয় (WUDU_CHECK নিজেই খোঁজ নেবে)
        if (!isTest && (kind.isHomeNudge || kind == NotifKind.STRONG_CALL) && System.currentTimeMillis() < prefs.wuduUntil(date, prayer)) return
        val pledgeLine = prefs.pledge.takeIf { home && it.isNotBlank() }?.let { "🤝 আপনার ওয়াদা: $it" + (prefs.pledgeWhy.takeIf(String::isNotBlank)?.let { w -> "\nকেন: $w" } ?: "") }
        val gainTags = ContentPicker.tagsFor(Amal.SALAH, prayer, gain = true)
        val lossTags = ContentPicker.tagsFor(Amal.SALAH, prayer, gain = false)
        // v0.5: পুরুষ — জামাতের সময় ধরে; মহিলা — আউয়াল ওয়াক্তে ঘরে
        val female = prefs.gender == Gender.FEMALE
        val jam = if (isTest) null else Engine.jamaat(ctx, date, prayer)
        val jamText = jam?.let { (if (it.office) "অফিসের জামাত " else "জামাত ") + Bn.time(it.at.toLocalTime()) + "-এ" }
        val evenDay = date.toEpochDay() % 2 == 0L
        val n1Tags = when {
            jam != null && evenDay -> listOf("jamaah")
            female && evenDay -> listOf("women", "early")
            else -> gainTags
        }
        val title: String
        val shortText: String
        val bigText: String
        val opened: ContentItem?
        when (kind) {
            NotifKind.N1_INVITE -> {
                val g = ContentPicker.pickMajorFirst(items, n1Tags, seen, today, salt)
                    ?: ContentPicker.pickMajorFirst(items, gainTags, seen, today, salt) ?: return
                store.markSeen(g.id, today)
                val (sh, body) = g.formatSingle(Amal.SALAH, gain = true)
                val go = jam?.let {
                    val left = Duration.between(now, it.at).toMinutes().coerceAtLeast(0)
                    if (it.office) "🏢 অফিসে $name — ওযু করে নিন, জামাতের ${Bn.num(left)} মিনিট বাকি।"
                    else "🏠 ওযু করে মসজিদে রওনা দিন — জামাতের ${Bn.num(left)} মিনিট বাকি।"
                }
                title = when {
                    jamText != null -> "$name — $jamText"
                    home -> "এখন $name — আপনি ঘরে আছেন"
                    female -> "$name-এর সময় হয়েছে — আউয়াল ওয়াক্তে পড়ুন"
                    else -> "$name-এর সময় হয়েছে"
                }
                shortText = go ?: if (home) micro else sh
                // v0.25: সফরে কসর, আর নবী করিম ﷺ-এর সুন্নত কিরাত
                val qasr = if (prefs.travelOn && prayer in setOf(Prayer.DHUHR, Prayer.ASR, Prayer.ISHA)) "🧳 সফরে আছেন — ফরজ দুই রাকাত (কসর)।" else null
                // v0.29: মসজিদের জামাতে যাওয়ার ডাকে প্রথম কাতারের উৎসাহ (দিনে দিনে বদলায়)
                val row = if (jam != null && !jam.office && !female) com.istiqamah.app.core.SunnahV29.firstRowLine(date.plusDays(prayer.ordinal.toLong())).let { "🎟️ ${it.text} — ${it.ref}" } else null
                bigText = listOfNotNull(go?.let { "👉 $it" } ?: if (home) "👉 $micro" else null, qasr, body, row, pledgeLine, qazaLine(ctx, date, prayer),
                    com.istiqamah.app.core.SunnahQiraah.line(prayer, date)).joinToString("\n\n")
                opened = g
            }
            NotifKind.JAMAAT_MISSED -> {
                val l = ContentPicker.pickAny(items, listOf("jamaah_miss"), seen, today, salt)
                    ?: ContentPicker.pickMajorFirst(items, lossTags, seen, today, salt) ?: return
                store.markSeen(l.id, today)
                val (sh, body) = l.formatSingle(Amal.SALAH, gain = false, hopeLine = "তবু ওয়াক্ত আছে — এখনই পড়ে নিন। পরের ওয়াক্তে একটু আগে রওনা দিন।")
                title = "$name-এর জামাত ছুটে গেছে"
                shortText = sh; bigText = body; opened = l
            }
            NotifKind.SILENT_REPEAT -> {
                val g = ContentPicker.pickAny(items, gainTags, seen, today, salt + now.minute)
                title = "$name এখনো পড়া হয়নি"
                shortText = micro
                bigText = listOfNotNull(g?.let { "${it.shortBn}\n— ${it.refBn}" }, "👉 $micro",
                    "চেক-ইন না করা পর্যন্ত প্রতি ১০ মিনিটে নীরবে মনে করাব।").joinToString("\n\n")
                opened = g
            }
            NotifKind.N1_LOSS -> {
                val l = ContentPicker.pickMajorFirst(items, lossTags, seen, today, salt) ?: return
                store.markSeen(l.id, today)
                val (sh, body) = l.formatSingle(Amal.SALAH, gain = false, hopeLine = "আল্লাহ ক্ষমাশীল — এখনো সময় আছে, এখনই উঠে দাঁড়ান।")
                title = jamText?.let { "$it — এখনো রওনা দেননি?" } ?: "$name এখনো পড়া হয়নি"
                shortText = sh; opened = l
                bigText = if (home) "$body\n\n👉 $micro" else body
            }
            NotifKind.N2_VIRTUE -> {
                val g = ContentPicker.pickAny(items, gainTags, seen, today, salt) ?: return
                store.markSeen(g.id, today)
                val (sh, body) = g.formatSingle(Amal.SALAH, gain = true)
                title = "$name-এর সময় চলছে"
                shortText = sh; bigText = body; opened = g
            }
            NotifKind.N3_LAST_CALL -> {
                val specific = Amal.specificFor(prayer)
                val gl = ContentPicker.gainLoss(
                    items, Amal.SALAH.gainGeneral, specific?.first, Amal.SALAH.lossGeneral, specific?.second,
                    seen, today, salt, preferSpecific = date.toEpochDay() % 2 == 0L,
                )
                listOfNotNull(gl.gain, gl.loss).forEach { store.markSeen(it.id, today) }
                val (sh, body) = gl.format(Amal.SALAH, lossFirst = true)
                val left = Duration.between(now, window.end).toMinutes().coerceAtLeast(1)
                title = "$name-এর আর ${Bn.duration(left)} বাকি"
                shortText = sh
                bigText = body + "\n\nএখনো সময় আছে — উঠে দাঁড়ান, আল্লাহ অপেক্ষা করছেন।"
                opened = gl.loss ?: gl.gain
            }
            NotifKind.HOME_NUDGE_1, NotifKind.HOME_NUDGE_2, NotifKind.HOME_NUDGE_3 -> {
                // ১: একা — কিন্তু আল্লাহ দেখছেন · ২: অলসতা শয়তানের গিঁট · ৩: নামাজ বোঝা নয়, প্রশান্তি
                val (tag, t, hope) = when (kind) {
                    NotifKind.HOME_NUDGE_1 -> Triple("alone", "কেউ দেখছে না? আল্লাহ দেখছেন", null)
                    NotifKind.HOME_NUDGE_2 -> Triple("lazy", "$name — অলসতাকে জিততে দেবেন না", "আল্লাহ ক্ষমাশীল — এখনই উঠলেই হবে।")
                    else -> Triple("ease", "$name — দুই মিনিটে শুরু, বাকিটা প্রশান্তি", null)
                }
                val pick = ContentPicker.pickAny(items, listOf(tag), seen, today, salt) ?: return
                store.markSeen(pick.id, today)
                title = t
                shortText = micro
                bigText = listOfNotNull(
                    "${pick.shortBn}\n— ${pick.refBn}", hope, "👉 $micro", pledgeLine,
                ).joinToString("\n\n")
                opened = pick
            }
            NotifKind.STRONG_CALL -> {
                // কড়া মাত্রার নাছোড় ডাক — পালা করে পুরস্কার আর ক্ষতি
                val gain = (now.minute / 10) % 2 == 0
                val pick = ContentPicker.pickAny(items, if (gain) gainTags else lossTags, seen, today, salt + now.minute)
                pick?.let { c -> store.markSeen(c.id, today) }
                val left = Duration.between(now, window.end).toMinutes().coerceAtLeast(1)
                title = when {
                    jam != null && now.isBefore(jam.at) -> "$name — $jamText, কাজ রেখে রওনা দিন"
                    else -> "$name এখনো পড়া হয়নি — আর ${Bn.duration(left)}"
                }
                shortText = pick?.shortBn ?: "কাজ একটু থামান — আগে আল্লাহর ডাক।"
                bigText = listOfNotNull(pick?.let { c -> "${c.shortBn}\n— ${c.refBn}" }, "👉 $micro", pledgeLine).joinToString("\n\n")
                opened = pick
            }
            NotifKind.WUDU_CHECK -> {
                val pick = ContentPicker.pickAny(items, listOf("ease"), seen, today, salt)
                pick?.let { c -> store.markSeen(c.id, today) }
                title = "ওযু হয়েছে? এবার জায়নামাজে দাঁড়ান"
                shortText = "\"আল্লাহু আকবার\" বলে শুরু করুন — বাকিটা আপনা-আপনি হবে।"
                bigText = listOfNotNull(shortText, pick?.let { c -> "${c.shortBn}\n— ${c.refBn}" }).joinToString("\n\n")
                opened = pick
            }
            else -> return // নামাজের বাইরের ধরন এখানে আসে না (showExtra)
        }
        // একই ওয়াক্তের আগের নোটিফিকেশন সরিয়ে নতুনটা — ট্রেতে জমে থাকবে না
        cancelFor(ctx, date, prayer)
        val id = PlannedNotif(date, prayer, kind, now).id
        // শুরু আর শেষ সতর্কতায় (ঘরে থাকলে) অ্যালার্ম-ঘড়ির মতো পুরো পর্দা — লক স্ক্রিনেও
        // v0.15: কড়া মাত্রা — নামাজের প্রতিটা ডাক পুরো পর্দায়; কোনো বোতাম না চাপা পর্যন্ত সরে না
        val strong = !isTest && prefs.intensity == Intensity.STRONG && kind != NotifKind.SILENT_REPEAT
        val callPi = when {
            strong -> PrayerCallActivity.pendingIntent(ctx, id, date, prayer, opened?.id, strong = true, title = title)
            home && prefs.fullScreenCall && (kind == NotifKind.N1_INVITE || kind == NotifKind.N3_LAST_CALL) && canFullScreen(ctx) ->
                PrayerCallActivity.pendingIntent(ctx, id, date, prayer, opened?.id)
            else -> null
        }
        val silent = kind == NotifKind.SILENT_REPEAT
        post(
            ctx, id, if (silent) CH_SILENT else CH_PRAYER, title, if (isTest) "টেস্ট: রিমাইন্ডার ঠিকমতো বাজছে ✓" else shortText, bigText, opened, prayer, date, kind,
            home = home, endsAtMillis = window.end.toInstant().toEpochMilli(), fullScreen = callPi,
            contentIntent = if (strong) callPi else null,
            female = female, countdown = home || silent || strong, sticky = silent || strong,
        )
        // ফোন চালু অবস্থায় Android পুরো পর্দা না দেখিয়ে ওপরে ছোট করে দেখায় — "অন্য অ্যাপের ওপরে" অনুমতি থাকলে সরাসরি খুলি
        // v0.16: Activity নয়, সব অ্যাপের ওপরে জানালা — Home চাপলেও সরে না
        if (strong && prefs.strongOverlay && canOverlay(ctx)) {
            CallOverlay.show(ctx, date, prayer, title, window.end.toInstant().toEpochMilli(), opened)
        }
    }

    /** "অন্য অ্যাপের ওপরে দেখানো" অনুমতি */
    fun canOverlay(ctx: Context): Boolean = android.provider.Settings.canDrawOverlays(ctx)

    /** Android 14+ এ পুরো পর্দার ডাকের জন্য আলাদা অনুমতি লাগে (ইউজার সেটিংস থেকে দেন) */
    fun canFullScreen(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        return ctx.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
    }

    /** v0.26: সরাসরি "Full screen notifications" সেটিংস পাতা (না থাকলে অ্যাপের নোটিফিকেশন সেটিংস) */
    fun openFullScreenSettings(ctx: Context) {
        val i = if (Build.VERSION.SDK_INT >= 34)
            Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:${ctx.packageName}"))
        else Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }.onFailure {
            runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /**
     * v0.26: আপডেট বা রিবুটের পর পুরো পর্দার অনুমতি হারালে একটা নোটিফিকেশন — ট্যাপে সরাসরি সেটিংস।
     * অ্যাপ নিজে অনুমতি ফিরিয়ে দিতে পারে না; ব্যবহারকারীকে একবার সুইচ চালু করতে হয়।
     */
    fun fullScreenLost(ctx: Context) {
        if (!canPost(ctx) || !Prefs(ctx).fullScreenCall || canFullScreen(ctx)) return
        createChannels(ctx)
        val target = if (Build.VERSION.SDK_INT >= 34)
            Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:${ctx.packageName}"))
        else Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        val pi = PendingIntent.getActivity(ctx, FULL_SCREEN_LOST_ID, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, channelId(ctx, CH_AYAH))
            .setSmallIcon(R.drawable.ic_notification).setColor(0xFF105440.toInt())
            .setContentTitle("পুরো পর্দার ডাক বন্ধ হয়ে গেছে")
            .setContentText("আপডেটের পর ফোন অনুমতিটা তুলে নিয়েছে — এক ট্যাপে আবার চালু করুন")
            .setStyle(NotificationCompat.BigTextStyle().bigText("আপডেটের পর ফোন \"Full screen notifications\" অনুমতি বন্ধ করে দিয়েছে। ট্যাপ করুন, তারপর সুইচটা চালু করুন — না হলে নামাজের ডাক লক স্ক্রিনের ওপরে আসবে না।"))
            .setContentIntent(pi).setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(FULL_SCREEN_LOST_ID, n) }
    }
    private const val FULL_SCREEN_LOST_ID = 777_001

    /** শুক্রবার যোহর = জুমা */
    private fun prayerName(date: LocalDate, p: Prayer) =
        if (p == Prayer.DHUHR && date.dayOfWeek == java.time.DayOfWeek.FRIDAY) "জুমা/যোহর" else p.bn

    private fun qazaLine(ctx: Context, date: LocalDate, prayer: Prayer): String? {
        if (prayer == Prayer.FAJR) return null
        val prev = Prayer.fromOrdinal(prayer.ordinal - 1)
        if (prev !in Prefs(ctx).stageState.focus) return null
        val s = LogStore.get(ctx).day(date).status(prev)
        return if (s == null || s == PrayerStatus.MISSED) "${prev.bn} কি ছুটে গেছে? এখনই কাযা করে নিন — আল্লাহ ক্ষমাশীল।" else null
    }

    @android.annotation.SuppressLint("MissingPermission") // canPost() আগে যাচাই করা হয়, SecurityException ধরা আছে
    private fun post(
        ctx: Context, id: Int, channel: String, title: String, text: String, bigText: String,
        item: ContentItem?, prayer: Prayer?, date: LocalDate, kind: NotifKind? = null, route: String? = null,
        home: Boolean = false, endsAtMillis: Long? = null, fullScreen: PendingIntent? = null,
        contentIntent: PendingIntent? = null, extraAction: NotificationCompat.Action? = null,
        female: Boolean = false, countdown: Boolean = home, sticky: Boolean = false,
        moreActions: List<NotificationCompat.Action> = emptyList(), quiet: Boolean = false,
        hideOnLock: Boolean = false,
    ) {
        val openIntent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        item?.let { openIntent.putExtra(EXTRA_OPEN_CONTENT, it.id) }
        route?.let { openIntent.putExtra(EXTRA_ROUTE, it) }
        val open = PendingIntent.getActivity(ctx, id, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(ctx, channelId(ctx, channel))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(contentIntent ?: open)
            .setAutoCancel(true)
            .setCategory(if (prayer != null) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(if (prayer != null) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setColor(0xFF105440.toInt())

        if (prayer != null && kind != null) {
            // ইচ্ছা করে "বন্ধ করো" বাটন নেই — শুধু পড়েছি বা একটু পরে
            b.addAction(0, "পড়েছি ✓", actionIntent(ctx, id * 10 + 1, ActionReceiver.ACTION_CHECKIN, date, prayer, kind, PrayerStatus.ALONE))
            if (home) {
                // ঘরে: "পরে" নয় — ছোট্ট প্রথম ধাপ। ১২ মিনিট পরে খোঁজ নেবে।
                b.addAction(0, "ওযু করছি", actionIntent(ctx, id * 10 + 3, ActionReceiver.ACTION_WUDU, date, prayer, kind, null))
                b.addAction(0, "জামাতে পড়েছি", actionIntent(ctx, id * 10 + 2, ActionReceiver.ACTION_CHECKIN, date, prayer, kind, PrayerStatus.JAMAAH))
            } else if (female) {
                // মহিলা: জামাতের বাটন নয়
                b.addAction(0, "১০ মিনিট পরে", actionIntent(ctx, id * 10 + 3, ActionReceiver.ACTION_SNOOZE, date, prayer, kind, null))
            } else {
                b.addAction(0, "জামাতে পড়েছি", actionIntent(ctx, id * 10 + 2, ActionReceiver.ACTION_CHECKIN, date, prayer, kind, PrayerStatus.JAMAAH))
                b.addAction(0, "১০ মিনিট পরে", actionIntent(ctx, id * 10 + 3, ActionReceiver.ACTION_SNOOZE, date, prayer, kind, null))
            }
        }
        extraAction?.let { b.addAction(it) }
        moreActions.forEach { b.addAction(it) }
        if (quiet) b.setOnlyAlertOnce(true)
        // v0.22: লক স্ক্রিনে শুধু "ইস্তিকামাহ — নতুন বার্তা"; খুললে পুরো লেখা
        if (hideOnLock) b.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(ctx, channelId(ctx, channel)).setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("ইস্তিকামাহ").setContentText("একটা মনে করানো").setColor(0xFF105440.toInt()).build())
        if (sticky) b.setOngoing(true).setOnlyAlertOnce(true).setAutoCancel(false)
        if (countdown && endsAtMillis != null) {
            // ওয়াক্ত শেষ হতে কত বাকি — নোটিফিকেশনেই উল্টো গোনা ঘড়ি
            b.setWhen(endsAtMillis).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                .setSubText("ওয়াক্ত শেষ হতে বাকি")
        }
        fullScreen?.let { b.setFullScreenIntent(it, true).setCategory(NotificationCompat.CATEGORY_ALARM) }
        try {
            NotificationManagerCompat.from(ctx).notify(id, b.build())
        } catch (e: SecurityException) {
            // অনুমতি নেই — কিছু করার নেই
        }
    }

    /**
     * নামাজের বাইরের রিমাইন্ডার। কাজটা ইতিমধ্যে হয়ে গেলে দেখায় না।
     * গোপনীয়তা: কোনো নোটিফিকেশনে গুনাহের নাম বা মুহাসাবার লেখা থাকে না।
     */
    private fun showExtra(ctx: Context, kind: NotifKind, date: LocalDate, slot: Int = 0) {
        val store = LogStore.get(ctx)
        val id = PlannedNotif(date, null, kind, Engine.now(ctx), slot = slot).id
        fun simple(title: String, body: String, route: String?) =
            post(ctx, id, CH_AYAH, title, body.lineSequence().first(), body, null, null, date, route = route)
        val items = ContentRepo.forUser(ctx)
        val seen = store.seenMap()
        val today = Engine.today(ctx)
        /** একটা পুরস্কার বা ক্ষতি (major আগে) — intro/hope থাকলে শেষে এক লাইন করে */
        fun single(title: String, amal: Amal, gain: Boolean, intro: String?, route: String?, salt: Int, hope: String? = null) {
            val tags = listOfNotNull(if (gain) amal.gainGeneral else amal.lossGeneral)
            val item = ContentPicker.pickMajorFirst(items, tags, seen, today, salt)
            if (item == null) {
                intro?.let { simple(title, it, route) }
                return
            }
            store.markSeen(item.id, today)
            val (sh, body) = item.formatSingle(amal, gain, hope)
            post(ctx, id, CH_AYAH, title, sh, listOfNotNull(body, intro).joinToString("\n\n"), null, null, date, route = route)
        }
        /** ক্ষতির নোটিফিকেশন এলে আগের পুরস্কারেরটা সরিয়ে দিই */
        fun cancelExtra(k: NotifKind) = NotificationManagerCompat.from(ctx).cancel(PlannedNotif(date, null, k, Engine.now(ctx)).id)
        when (kind) {
            NotifKind.DAILY_AYAH -> {
                val item = Engine.dailyItem(ctx, date) ?: return
                post(ctx, id, CH_AYAH, "আজকের ${if (item.type == "hadith") "হাদিস" else "আয়াত"}", item.shortBn,
                    "${item.shortBn}\n— ${item.refBn}", item, prayer = null, date = date)
            }
            NotifKind.AZKAR_MORNING, NotifKind.AZKAR_EVENING -> {
                val set = if (kind == NotifKind.AZKAR_MORNING) AzkarSet.MORNING else AzkarSet.EVENING
                if ((date to set) in store.azkarDone(date, date)) return
                val n = AzkarRepo.forToday(ctx, set, date).size
                single("${set.bn}ের সময়", Amal.DHIKR, gain = true, intro = "${set.whenBn} — ${Bn.num(n)}টি যিকির, ১০–১৫ মিনিট।", route = "azkar:${set.name}", salt = set.code)
            }
            NotifKind.AZKAR_MORNING_LOSS, NotifKind.AZKAR_EVENING_LOSS -> {
                val set = if (kind == NotifKind.AZKAR_MORNING_LOSS) AzkarSet.MORNING else AzkarSet.EVENING
                if ((date to set) in store.azkarDone(date, date)) return
                cancelExtra(if (set == AzkarSet.MORNING) NotifKind.AZKAR_MORNING else NotifKind.AZKAR_EVENING)
                single("${set.bn} এখনো বাকি", Amal.DHIKR, gain = false, intro = null, route = "azkar:${set.name}", salt = set.code,
                    hope = "এখনো দেরি হয়নি — ১০ মিনিটেই হয়ে যায়।")
            }
            NotifKind.MUHASABA -> {
                if (store.muhasaba(date) != null) return
                single("আজকের হিসাব — ৯০ সেকেন্ড", Amal.MUHASABA, gain = true, intro = "আজ কী ভালো করলেন, কোথায় ভুল হলো, কাল কী বদলাবেন?", route = "muhasaba", salt = 7)
            }
            NotifKind.MUHASABA_LOSS -> {
                if (store.muhasaba(date) != null) return
                cancelExtra(NotifKind.MUHASABA)
                single("আজকের হিসাব এখনো বাকি", Amal.MUHASABA, gain = false, intro = null, route = "muhasaba", salt = 7,
                    hope = "আল্লাহ রাতে ক্ষমার হাত প্রসারিত করেন — ঘুমানোর আগে ৯০ সেকেন্ড।")
            }
            NotifKind.JUMUAH_EVE -> {
                val g = ContentPicker.pickAny(items, listOf("kahf"), seen, today, 11) ?: return
                store.markSeen(g.id, today)
                val (sh, body) = g.formatSingle(Amal.JUMUAH, gain = true)
                post(ctx, id, CH_AYAH, "আগামীকাল জুমা", sh, body + "\n\nআজ মাগরিব থেকেই সূরা কাহফ শুরু করা যায়। বেশি বেশি দরুদ পড়ুন।", g, null, date)
            }
            NotifKind.JUMUAH_DAY -> single("আজ জুমা — সপ্তাহের সেরা দিন", Amal.JUMUAH, gain = true,
                intro = "গোসল, পরিষ্কার পোশাক, সূরা কাহফ, বেশি বেশি দরুদ — আর আগে আগে মসজিদে।", route = "fazail", salt = 12)
            NotifKind.JUMUAH_DAY_LOSS -> {
                cancelExtra(NotifKind.JUMUAH_DAY)
                single("জুমা — অবহেলা নয়", Amal.JUMUAH, gain = false, intro = null, route = null, salt = 12,
                    hope = "এখনই প্রস্তুতি নিন — আগে গেলে বেশি সওয়াব।")
            }
            NotifKind.BREAKFAST, NotifKind.QAILULA, NotifKind.DINNER, NotifKind.SLEEP_PREP,
            NotifKind.DUHA, NotifKind.TAHAJJUD -> routine(ctx, kind, date, id)
            NotifKind.FAST_EVE, NotifKind.SUHOOR, NotifKind.SUHOOR_END, NotifKind.IFTAR, NotifKind.QADR_NIGHT, NotifKind.RAMADAN_EVE ->
                fasting(ctx, kind, date, id)
            NotifKind.ZAKAT_SOON, NotifKind.ZAKAT_DAY, NotifKind.SADAQAH_WEEKLY, NotifKind.DHUL_HIJJAH_EVE,
            NotifKind.KIN_DAY, NotifKind.DEBT_DUE, NotifKind.FAMILY_HALAQA -> charity(ctx, kind, date, id)
            NotifKind.WORK_LEAVE, NotifKind.WORK_START, NotifKind.WORK_END -> {
                val prefs = Prefs(ctx)
                val proof = com.istiqamah.app.core.Rizq.proofFor(date)
                val s = prefs.homeMode.schedule
                when (kind) {
                    NotifKind.WORK_LEAVE -> simple(
                        "🏢 অফিসে রওনা দেওয়ার সময় — ${Bn.time(s.start)}-এ শুরু",
                        "সময়মতো পৌঁছানোও আমানত। বের হওয়ার দোয়া:\n${com.istiqamah.app.core.Rizq.LEAVE_DUA_AR}\n" +
                            "${com.istiqamah.app.core.Rizq.LEAVE_DUA_BN}\n— ${com.istiqamah.app.core.Rizq.LEAVE_DUA_REF}\n\n${proof.text}\n— ${proof.ref}",
                        "home",
                    )
                    NotifKind.WORK_START -> simple(
                        "বিসমিল্লাহ — কাজ শুরু",
                        "নিয়ত: ${com.istiqamah.app.core.Rizq.NIYYAH}\n\n${proof.text}\n— ${proof.ref}",
                        "home",
                    )
                    else -> simple(
                        "আলহামদুলিল্লাহ — আজকের কাজ শেষ",
                        "হালাল রুজির জন্য শুকরিয়া। এবার পরিবারের হক — সময়মতো বাড়ি ফিরুন।",
                        "home",
                    )
                }
            }
            NotifKind.GAS_BEFORE, NotifKind.GAS_START, NotifKind.GAS_END_SOON -> {
                val prefs = Prefs(ctx)
                val g = prefs.gasSettings
                val now = Engine.now(ctx)
                val slot = com.istiqamah.app.core.Daily.gasSlotAt(g, now.toLocalTime().plusMinutes(if (kind == NotifKind.GAS_BEFORE) g.beforeMin.toLong() else 0)) ?: return
                val range = "${Bn.time(slot.start)}–${Bn.time(slot.end)}"
                val pr = Engine.windows(ctx, date)?.let { com.istiqamah.app.core.Daily.prayerInside(date, slot, it, now.zone) }
                val prayerLine = pr?.let { "\n\n🕌 এর মাঝে ${it.bn}-এর ওয়াক্ত শুরু হবে — রান্নার ফাঁকে নামাজটা আগে সেরে নিন।" } ?: ""
                when (kind) {
                    NotifKind.GAS_BEFORE -> simple("🔥 ${Bn.num(g.beforeMin)} মিনিট পরে গ্যাস আসবে ($range)",
                        "চাল-ডাল ধুয়ে, সবজি কেটে প্রস্তুত রাখুন — গ্যাসের সময়টা পুরো কাজে লাগবে।$prayerLine", "daily")
                    NotifKind.GAS_START -> simple("🔥 গ্যাস এসেছে — $range",
                        "বিসমিল্লাহ বলে রান্না শুরু করুন। পরিবারের জন্য রান্না করাও সদকা ও সওয়াবের কাজ।$prayerLine", "daily")
                    else -> simple("⏳ ${Bn.num(g.endWarnMin)} মিনিট পরে গ্যাস চলে যাবে",
                        "রান্না গুছিয়ে নিন; পানি গরম বা পরের বেলার কিছু থাকলে এখনই।", "daily")
                }
            }
            NotifKind.FIT_TIME -> {
                val prefs = Prefs(ctx)
                val done = prefs.bodyLog[date].orEmpty()
                if (com.istiqamah.app.core.BodyAct.STRENGTH in done) return
                val p = com.istiqamah.app.core.Body.proofFor(date)
                simple(
                    "💪 ব্যায়ামের সময় — নিজের ঠিক করা সময়",
                    "আজকের ${Bn.num(prefs.fitLevel.walkMin)} মিনিট — হাঁটা, ঘরোয়া ব্যায়াম বা স্ট্রেচ। শক্তিশালী মুমিন আল্লাহর কাছে বেশি প্রিয়।\n\n${p.text}\n— ${p.ref}",
                    "body",
                )
            }
            NotifKind.JUMUAH_DUROOD -> {
                if (date.dayOfWeek != java.time.DayOfWeek.FRIDAY) return
                if ("$date|DUROOD_80" in Prefs(ctx).dhikrDone) return
                simple(
                    "🤍 জুমার দিনের দরুদ — আসরের পর",
                    "জুমার দিন বেশি বেশি দরুদ পড়ো, তোমাদের দরুদ আমার কাছে পেশ করা হয় (আবু দাউদ ১০৪৭, সহিহ)। আসরের পরের শেষ সময়টা দোয়া কবুলের মুহূর্ত (আবু দাউদ ১০৪৮)।\n\nট্যাপ করে গুনে গুনে পড়ুন।",
                    "dhikr:DUROOD_80",
                )
            }
            NotifKind.STRUGGLE_NIGHT -> {
                // নাম কোথাও নেই — খুললে পিন চায়
                if (Prefs(ctx).struggleCount == 0) return
                simple("আজকের খোঁজ", com.istiqamah.app.core.Struggles.NEUTRAL_NIGHT, "struggle")
            }
            NotifKind.STRUGGLE_TRIGGER -> {
                if (Prefs(ctx).struggleCount == 0) return
                simple("একটু থামুন 🤍", com.istiqamah.app.core.Struggles.NEUTRAL_TRIGGER, "struggle")
            }
            NotifKind.AFTER_PRAYER_DHIKR -> Unit // চেক-ইনের পরে সরাসরি [afterPrayerDhikr]
            NotifKind.WAZIFA -> {
                val prefs = Prefs(ctx)
                val w = com.istiqamah.app.core.Wazifas.bySlot(prefs.wazifas, slot) ?: return
                val j = slot % 3
                // v0.29: এই বেলা (বা পুরো দিন) হয়ে গেলে ডাক নয়
                if (com.istiqamah.app.core.Wazifas.sessionDone(date, w, j, prefs.dhikrDone)) return
                val list = w.items.joinToString(" · ") { "${Bn.num(it.count)} ${it.text}" }
                val bela = if (w.times.size > 1) " (" + com.istiqamah.app.core.Wazifas.sessionNames(w).getOrElse(j) { "" } + "ের)" else ""
                simple("📿 ${w.title}$bela" + (w.from.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                    "$list\n\nট্যাপ করে গুনে গুনে পড়ুন।", "wazifa:${w.id}:$j")
            }
            NotifKind.MEDICINE -> {
                // গোপনীয়তা: শুধু এই ফোনে; নাম দেখানো বন্ধ করা যায়; লক স্ক্রিনে লুকানো
                val prefs = Prefs(ctx)
                if (!prefs.medsOn) return
                val doses = com.istiqamah.app.core.Medicine.at(prefs.meds, date, slot)
                if (doses.isEmpty() || com.istiqamah.app.core.Medicine.takenKey(date, slot) in prefs.medsTaken) return
                val bela = com.istiqamah.app.core.Medicine.bela(doses.first().time)
                val title = (if (bela == "সন্ধ্যা") "সন্ধ্যার" else bela + "ের") + " ওষুধের সময় 💊"
                val list = doses.joinToString("\n") { d -> "• ${d.name}" + (if (d.amount.isNotBlank()) " — ${d.amount}" else "") + (if (d.food.bn.isNotBlank()) " (${d.food.bn})" else "") }
                val short = if (prefs.medsShowNames) doses.joinToString(", ") { it.name } else "${Bn.num(doses.size)}টা ওষুধ — খোলার পর দেখুন"
                val body = (if (prefs.medsShowNames) list else short) + "\n\nবিসমিল্লাহ বলে খান, আর আরোগ্যের দোয়া: আযহিবিল বা'স, রাব্বান নাস… (বুখারি ৫৭৪৩)"
                val taken = PendingIntent.getBroadcast(
                    ctx, id * 10 + 1, Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_MED_TAKEN)
                        .putExtra(Engine.EXTRA_DATE, date.toString()).putExtra(Engine.EXTRA_SLOT, slot),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                post(ctx, id, CH_AYAH, title, short, body, null, null, date, route = "meds",
                    extraAction = NotificationCompat.Action.Builder(0, "খেয়েছি ✓", taken).build(), hideOnLock = true)
            }
            NotifKind.AKHIRAH_WEEKLY -> {
                if (slot == 1) {
                    val d = com.istiqamah.app.core.RajabDua.DUA
                    post(ctx, id, CH_SUNNAH, "রজব এসেছে — রমজানের প্রস্তুতি 🌙", d.bn,
                        "${d.arabic}\n\n${d.bn}\n\nঅর্থ: ${d.meaning}\n— ${d.ref}\n\nএখন থেকেই কাযা রোজা, কুরআন খতমের পরিকল্পনা আর গুনাহ ছাড়ার নিয়ত শুরু হোক।",
                        null, null, date, route = "heart")
                } else {
                    val r = com.istiqamah.app.core.AkhirahReminder.forWeek(date)
                    post(ctx, id, CH_SUNNAH, "দুনিয়া ক্ষণস্থায়ী, আখিরাত চিরস্থায়ী 🤍", r.text,
                        "${r.text}\n— ${r.ref}\n\nএই সপ্তাহে একবার কাছের কবরস্থানে গিয়ে সালাম দিন, দোয়া করুন — কবর আখিরাতের কথা মনে করিয়ে দেয় (মুসলিম ৯৭৭)।",
                        null, null, date, route = "heart")
                }
            }
            NotifKind.ADHAN_REPLY -> {
                val pr = Prayer.entries.getOrNull(slot) ?: return
                val pf = com.istiqamah.app.core.AdhanReply.proofFor(date, pr)
                post(ctx, id, CH_SUNNAH, "🕌 ${pr.bn}-এর আযান — জবাব দিন", "মুয়াজ্জিন যা বলেন তা-ই বলুন; শেষে দরুদ ও আযানের দোয়া",
                    "মুয়াজ্জিন যা বলেন তা-ই বলুন; \"হাইয়্যা আলা…\" শুনলে — লা হাওলা ওয়ালা কুওয়্যাতা ইল্লা বিল্লাহ। শেষে দরুদ আর আযানের পরের দোয়া।\n\n“${pf.text}” — ${pf.ref}",
                    null, null, date, route = "adhan")
            }
            NotifKind.SUNNAH_DAILY -> {
                if (date.toEpochDay() % 2L == 0L) {
                    val (t, it) = com.istiqamah.app.core.Sunnah.tipFor(date)
                    post(ctx, id, CH_SUNNAH, "${t.emoji} আজকের সুন্নত", it.text, "${it.text}\n— ${it.ref.orEmpty()}\n\n${t.title}", null, null, date, route = "sunnah:${t.key}")
                } else {
                    val st = com.istiqamah.app.core.Seerah.storyFor(date)
                    post(ctx, id, CH_SUNNAH, "📜 ${st.person} — ${st.title}", st.lesson, "${st.story}\n\nআজ আমার শিক্ষা: ${st.lesson}\n— ${st.ref}", null, null, date, route = "seerah:${st.key}")
                }
            }
            NotifKind.SUN -> {
                val n = com.istiqamah.app.core.SunCare.noteFor(date)
                post(ctx, id, CH_SUNNAH, "একটু রোদে যাওয়ার সময় ☀️", n.health,
                    "${n.health}\n\n“${n.deen}” — ${n.ref}\n\n${com.istiqamah.app.core.SunCare.TIP}",
                    null, null, date, route = "body")
            }
            NotifKind.FORBIDDEN -> {
                val prefs = Prefs(ctx)
                val w = Engine.windows(ctx, date) ?: return
                val (from, to) = com.istiqamah.app.core.Planner.forbiddenSpan(slot, w, prefs.ishraqMin, prefs.forbiddenMin)
                val mins = java.time.Duration.between(from, to).toMinutes()
                val what = when (slot) { 0 -> "সূর্যোদয়"; 1 -> "ঠিক দুপুর (যাওয়াল)"; else -> "সূর্যাস্তের সময়" }
                val title = "এখন নিষিদ্ধ সময় — $what ⏳"
                val short = "${Bn.time(to.toLocalTime())} পর্যন্ত (প্রায় ${Bn.num(mins.toInt())} মিনিট) নামাজ পড়বেন না — কুরআন তিলাওয়াত, যিকির, দোয়া করা যায়।"
                val body = short + "\n\n" + when (slot) {
                    0 -> "সূর্য উঠে একটু উঁচু হওয়া পর্যন্ত নফল নামাজ নিষেধ। ${Bn.time(to.toLocalTime())}-এর পর ইশরাক পড়ে নিন।"
                    1 -> "সূর্য ঠিক মাথার ওপর থেকে হেলে পড়া পর্যন্ত — তারপর যোহরের ওয়াক্ত।"
                    else -> "সূর্য হলুদ হয়ে ডোবা পর্যন্ত — আজকের আসর না পড়ে থাকলে এখনই পড়ে নিন, নফল নয়।"
                } + "\n\nতিন সময়ে নবী করিম ﷺ নামাজ পড়তে ও মৃতদের দাফন করতে নিষেধ করতেন: সূর্য ওঠার সময় যতক্ষণ না উঁচু হয়, ঠিক দুপুরে যতক্ষণ না হেলে পড়ে, আর ডোবার সময় যতক্ষণ না ডুবে যায় — সহিহ মুসলিম ৮৩১।"
                post(ctx, id, CH_SUNNAH, title, short, body, null, null, date, route = "forbidden", quiet = true)
            }
            NotifKind.GHUSL -> {
                // গোপনীয়তা: শিরোনাম-লেখা কোথাও "গোসল" নেই; লক স্ক্রিনে লেখা লুকানো
                val prefs = Prefs(ctx)
                val g = prefs.ghuslState ?: return
                val call = Engine.ghuslCalls(ctx, date, g).firstOrNull { it.slot == slot } ?: return
                val pr = call.prayer
                val title = when (call.stage) {
                    com.istiqamah.app.core.GhuslStage.PREP -> "পবিত্রতার কথাটা মনে আছে? 🤍"
                    com.istiqamah.app.core.GhuslStage.NOW -> "এখনই শুরু করার সময় 🤍"
                    com.istiqamah.app.core.GhuslStage.LAST -> "ওয়াক্ত শেষ হওয়ার আগে 🤍"
                }
                val what = if (call.jamaat) "${pr.bnOf} জামাত ${Bn.time(call.target.toLocalTime())}" else "${pr.bnOf} ওয়াক্ত শেষ ${Bn.time(call.waqtEnd.toLocalTime())}"
                val body = when (call.stage) {
                    com.istiqamah.app.core.GhuslStage.PREP -> "$what — হাতে ${Bn.num(g.bathMin)} মিনিট রেখে ${Bn.time(call.startBy.toLocalTime())}-এর মধ্যে প্রস্তুতি শুরু করুন।"
                    com.istiqamah.app.core.GhuslStage.NOW -> "$what — এখন শুরু করলে সময়মতো নামাজ ধরা যাবে।"
                    com.istiqamah.app.core.GhuslStage.LAST -> "$what… ${pr.bnOf} ওয়াক্ত শেষ ${Bn.time(call.waqtEnd.toLocalTime())} — এখন শুরু না করলে নামাজ কাযা হয়ে যেতে পারে। পানি না থাকলে বা পানিতে ক্ষতির ভয় থাকলে তায়াম্মুম।"
                }
                val done = PendingIntent.getBroadcast(
                    ctx, id * 10 + 1, Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_GHUSL_DONE),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                post(ctx, id, CH_AYAH, title, body, body, null, null, date, route = "ghusl",
                    extraAction = NotificationCompat.Action.Builder(0, "হয়ে গেছে ✓", done).build(), hideOnLock = true)
            }
            // ---------- v0.29 ----------
            NotifKind.ISTIGHFAR_3 -> {
                val prefs = Prefs(ctx)
                if (!prefs.istighfar3On) return
                val pr = if (slot == 0) "ফজর" else "আসর"
                post(ctx, id, CH_SUNNAH, "🌊 $pr-এর পর তিনবার ইস্তিগফার", com.istiqamah.app.core.SunnahV29.ISTIGHFAR_BN,
                    "${com.istiqamah.app.core.SunnahV29.ISTIGHFAR_AR}\n\n${com.istiqamah.app.core.SunnahV29.ISTIGHFAR_BN}\n\n" +
                        "যে এটা বলে, তাকে ক্ষমা করা হয় — যদিও যুদ্ধের ময়দান থেকে পালিয়ে থাকে (আবু দাউদ ১৫১৭, তিরমিযি ৩৫৭৭ — সহিহ)।\n" +
                        "আর দিনে ১০০ বার \"সুবহানাল্লাহি ওয়া বিহামদিহি\" — সমুদ্রের ফেনার সমান গুনাহ মাফ (বুখারি ৬৪০৫)।",
                    null, null, date, route = "sunnahcount:istighfar3")
            }
            NotifKind.SURAH_NIGHT -> {
                val prefs = Prefs(ctx)
                if (slot !in prefs.surahNight) return
                val f = com.istiqamah.app.core.SurahFazail.byKey(com.istiqamah.app.core.V29.NIGHT_FAZL_KEY[slot.coerceIn(0, 1)]) ?: return
                if (com.istiqamah.app.core.SurahFazail.key(date, f) in prefs.dhikrDone) return
                val pf = f.proofs.first()
                val title = if (slot == 0) "🌙 ঘুমের আগে সূরা মুলক" else "🌙 মাগরিবের পর সূরা ওয়াকিয়া"
                val body = (if (pf.weak) "${pf.text}\n— ${pf.ref} (দুর্বল বর্ণনা)" else "“${pf.text}”\n— ${pf.ref}") + "\n\n" + f.tip
                post(ctx, id, CH_SUNNAH, title, if (slot == 0) "৩০ আয়াত — কবরের আযাব থেকে রক্ষাকারী" else "৯৬ আয়াত — প্রায় ১৫ মিনিট",
                    body, null, null, date, route = "surah:${com.istiqamah.app.core.V29.NIGHT_SURAH[slot.coerceIn(0, 1)]}")
            }
            NotifKind.WATER -> {
                val prefs = Prefs(ctx)
                if (!prefs.waterOn) return
                val n = prefs.waterGlasses(date)
                val drank = PendingIntent.getBroadcast(
                    ctx, id * 10 + 1, Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_WATER)
                        .putExtra(Engine.EXTRA_DATE, date.toString()).putExtra(Engine.EXTRA_SLOT, slot),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val pf = com.istiqamah.app.core.Water.PROOFS[slot % com.istiqamah.app.core.Water.PROOFS.size]
                post(ctx, id, CH_SUNNAH, "💧 পানির সময়" + if (n > 0) " — আজ ${Bn.num(n)} গ্লাস" else "", com.istiqamah.app.core.Water.TEXT,
                    "${com.istiqamah.app.core.Water.TEXT}\n\n“${pf.text}” — ${pf.ref}", null, null, date, route = "water",
                    extraAction = NotificationCompat.Action.Builder(0, "পান করেছি ✓", drank).build(), quiet = true)
            }
            NotifKind.HARDSHIP -> {
                val prefs = Prefs(ctx)
                if (!prefs.hardshipOn) return
                val lines = listOf(
                    "লা হাওলা ওয়ালা কুওয়াতা ইল্লা বিল্লাহ — জান্নাতের ভাণ্ডার (বুখারি ৬৩৮৪)",
                    "লা ইলাহা ইল্লা আনতা সুবহানাকা ইন্নি কুনতু মিনায যালিমিন — যে এ দোয়া করে, আল্লাহ কবুল করেন (তিরমিযি ৩৫০৫)",
                    "হাসবুনাল্লাহু ওয়া নি'মাল ওয়াকিল (বুখারি ৪৫৬৩)",
                    "নিশ্চয়ই কষ্টের সাথেই স্বস্তি আছে (সূরা ইনশিরাহ ৯৪:৬)",
                )
                val l = lines[Math.floorMod(date.toEpochDay(), lines.size.toLong()).toInt()]
                post(ctx, id, CH_SUNNAH, "🤲 আজকের দোয়া", l, "$l\n\nযে আল্লাহকে ভয় করে, আল্লাহ তার জন্য পথ বের করে দেন (৬৫:২)। ট্যাপ করে গুনে গুনে পড়ুন।",
                    null, null, date, route = "sunnahcount:hardship", hideOnLock = true)
            }
            NotifKind.TABLIGH_SHAB, NotifKind.TABLIGH_JOR -> {
                val prefs = Prefs(ctx)
                val t = prefs.tabligh
                if (!t.enabled) return
                val tb = com.istiqamah.app.core.Tabligh
                if (kind == NotifKind.TABLIGH_SHAB) {
                    if (t.shabDay == null) return
                    when (slot) {
                        0 -> simple("🌙 আজ শবগুজারি — ${tb.shabWhen(t)}", "রাতটা মসজিদে আল্লাহর জন্য। বিকেলের মধ্যে কাজ গুছিয়ে নিন, পরিবারকে জানিয়ে রাখুন; বিছানা, মিসওয়াক, ওযুর কাপড় সাথে।", "tabligh")
                        1 -> simple("🎒 শবগুজারির জন্য রওনা দিন", "${t.shabFrom.bn} বাদ থেকে বয়ান। ফজরের পর ছোট বয়ান, ইশরাক পড়ে শেষ।\n\nযখনই কোনো দল আল্লাহর ঘরে একত্র হয়ে কিতাব পড়ে ও আলোচনা করে, তাদের ওপর প্রশান্তি নামে, রহমত ঢেকে নেয় (মুসলিম ২৬৯৯)।", "tabligh")
                        else -> simple("☀️ ইশরাক পড়ে ফিরুন", "সূর্য একটু উঁচু হয়েছে — দুই রাকাত ইশরাক পড়ে বাড়ি ফিরুন। আল্লাহ কবুল করুন।", "tabligh")
                    }
                } else {
                    val e = t.jors.getOrNull(slot / 3) ?: return
                    val where = e.place.trim().let { if (it.isBlank()) "" else " — $it" }
                    when (slot % 3) {
                        0 -> simple("📅 এক সপ্তাহ পর ${e.title}$where", "${Bn.date(e.start)} ${e.from.bn} বাদ থেকে ${Bn.num(e.days)} দিন। ছুটি, খরচ আর পরিবারের ব্যবস্থা এখনই ঠিক করুন।", "tabligh")
                        1 -> simple("🎒 আগামীকাল ${e.title}$where", "প্রস্তুতি:\n" + tb.KHURUJ_PREP.joinToString("\n") { "• $it" }, "tabligh")
                        else -> simple("🕋 আজ ${e.title}$where", "${e.from.bn} বাদ থেকে শুরু — সময় থাকতে রওনা দিন। নিয়ত খাঁটি করুন; আল্লাহ সহজ করুন ও কবুল করুন।", "tabligh")
                    }
                }
            }
            NotifKind.TABLIGH_MASHWARA, NotifKind.TABLIGH_TALIM_MASJID, NotifKind.TABLIGH_TALIM_HOME,
            NotifKind.TABLIGH_GASHT, NotifKind.TABLIGH_KHURUJ, NotifKind.TABLIGH_HALQA -> {
                val prefs = Prefs(ctx)
                val t = prefs.tabligh
                if (!t.enabled) return
                val done = prefs.tablighLog[date].orEmpty()
                val tb = com.istiqamah.app.core.Tabligh
                fun proof(k: com.istiqamah.app.core.TablighTask?) = tb.PROOFS[k].orEmpty().let { l -> l.getOrNull(date.dayOfYear % maxOf(1, l.size)) }
                    ?.let { "\n\n${it.text}\n— ${it.ref}" } ?: ""
                when (kind) {
                    NotifKind.TABLIGH_MASHWARA -> if (com.istiqamah.app.core.TablighTask.MASHWARA !in done)
                        simple("🤝 মসজিদে দৈনিক মাশওয়ারা", "নামাজের পর সাথীদের সাথে বসুন — আজ কে কোন কাজ করবেন।" + proof(com.istiqamah.app.core.TablighTask.MASHWARA), "tabligh")
                    NotifKind.TABLIGH_TALIM_MASJID -> if (com.istiqamah.app.core.TablighTask.TALIM_MASJID !in done)
                        simple("📖 মসজিদে তালিম", "নামাজের পর তালিমে বসুন।" + proof(com.istiqamah.app.core.TablighTask.TALIM_MASJID), "tabligh")
                    NotifKind.TABLIGH_TALIM_HOME -> if (com.istiqamah.app.core.TablighTask.TALIM_HOME !in done)
                        simple("🏠 ঘরে তালিম", "পরিবারের সবাইকে নিয়ে কিছুক্ষণ তালিম।" + proof(com.istiqamah.app.core.TablighTask.TALIM_HOME), "tabligh")
                    NotifKind.TABLIGH_HALQA -> {
                        if (t.halqaDay == null) return
                        if (slot == 0) simple("🤝 হালকার মাশওয়ারা কাল ${tb.halqaWhen(t)}",
                            "সাপ্তাহিক হালকার মাশওয়ারা — নিয়ত করে রাখুন, আগে ঘুমিয়ে পড়ুন। জায়গা বদলালে অ্যাপের তাবলিগ পাতায় ঠিক করে নিন।" + proof(com.istiqamah.app.core.TablighTask.MASHWARA), "tabligh")
                        else if (com.istiqamah.app.core.TablighTask.HALQA !in done) simple("🤝 আজ হালকার মাশওয়ারা — ${tb.halqaWhen(t)}",
                            "নামাজের পর হালকার সাথীদের সাথে বসুন।" + proof(com.istiqamah.app.core.TablighTask.MASHWARA), "tabligh")
                    }
                    NotifKind.TABLIGH_GASHT -> {
                        val where = tb.gashtWhere(t, date) ?: return
                        simple("🚶 আজ গাশতের দিন — $where", "আসর থেকে মাগরিব। আসরের নামাজ সেই মসজিদেই পড়ুন, তারপর সাথীদের সাথে গাশতে।" + proof(com.istiqamah.app.core.TablighTask.GASHT), "tabligh")
                    }
                    else -> {
                        val start = t.khurujStart ?: return
                        if (date == start) simple("🕋 আজ আল্লাহর রাস্তায় বের হওয়ার দিন",
                            "${Bn.num(t.khurujDays)} দিন — নিয়ত খাঁটি করুন। আল্লাহ সহজ করুন ও কবুল করুন।" + proof(null), "tabligh")
                        else simple("🎒 আগামীকাল ${Bn.num(t.khurujDays)} দিনের জন্য বের হওয়া",
                            "প্রস্তুতি:\n" + tb.KHURUJ_PREP.joinToString("\n") { "• $it" }, "tabligh")
                    }
                }
            }
            NotifKind.FIT_WALK -> {
                val prefs = Prefs(ctx)
                if (com.istiqamah.app.core.BodyAct.WALK in prefs.bodyLog[date].orEmpty()) return
                val p = com.istiqamah.app.core.Body.proofFor(date)
                simple(
                    "🚶 ফজরের পর ${Bn.num(prefs.fitLevel.walkMin)} মিনিট হাঁটা",
                    "সকালের বরকতের সময় — শরীরেরও আপনার ওপর হক আছে।\n\n${p.text}\n— ${p.ref}",
                    "body",
                )
            }
            NotifKind.ILM_DAILY -> {
                val prefs = Prefs(ctx)
                if (date in prefs.ilmLog) return
                val due = com.istiqamah.app.core.Ilm.dueToday(prefs.hifz, date).size
                single("আজ একটু দ্বীন শেখা", Amal.QURAN, gain = true, route = "ilm", salt = 13,
                    intro = (if (due > 0) "আজ ${Bn.num(due)}টি মুখস্থ অংশের রিভিশন বাকি। " else "") + "১০ মিনিট — একটা হাদিস, একটা আয়াতের তাফসির বা একটা আলোচনা।")
            }
            NotifKind.QURAN_DAILY, NotifKind.QURAN_LOSS -> {
                val prefs = Prefs(ctx)
                if (date in prefs.quranDoneDates) return
                val where = "👉 এখান থেকে: ${prefs.quranBookmarkLabel}"
                if (kind == NotifKind.QURAN_DAILY) {
                    // v0.29: কুরআন শরীফ হাতে নিয়ে পড়ার উৎসাহ — ঘুরে ঘুরে
                    single("আজকের কুরআন — ${prefs.quranGoal.bn}", Amal.QURAN, gain = true,
                        intro = where + "\n\n" + com.istiqamah.app.core.MushafNudge.lineFor(date), route = "reader", salt = 7)
                } else {
                    cancelExtra(NotifKind.QURAN_DAILY)
                    single(
                        "আজকের কুরআন এখনো পড়া হয়নি", Amal.QURAN, gain = false, intro = where, route = "reader", salt = 8,
                        hope = "অল্প হলেও পড়ুন — আটকে আটকে পড়লেও দ্বিগুণ সওয়াব।",
                    )
                }
            }
            NotifKind.PAUSE_CHECK -> {
                // কারণ কখনো লেখা হয় না — শুধু "বিরতি"
                val from = Prefs(ctx).pausedFrom ?: return
                val n = Pause.dayNumber(date, from)
                val end = PendingIntent.getBroadcast(
                    ctx, id * 10 + 1,
                    Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_PAUSE_END),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                post(
                    ctx, id, CH_AYAH, "বিরতির ${Bn.num(n.toInt())}তম দিন", "শেষ হলে জানান — নামাজের রিমাইন্ডার আবার চালু হবে।",
                    "শেষ হলে জানান — নামাজের রিমাইন্ডার আবার চালু হবে। এর মধ্যে যিকির ও দোয়া চালু থাকুক।", null, null, date,
                    extraAction = NotificationCompat.Action.Builder(0, "শেষ হয়েছে", end).build(),
                )
            }
            NotifKind.DAILY_REPORT -> {
                val prefs = Prefs(ctx)
                if (prefs.partnerName.isBlank()) return
                val text = Report.daily(date, store.day(date), prefs.partnerName)
                val share = sharePendingIntent(ctx, id, text)
                post(
                    ctx, id, CH_AYAH, "আজকের হিসাব ${prefs.partnerName}-কে পাঠান",
                    "জবাবদিহি থাকলে ঘরে একাও অবিচল থাকা সহজ", text, null, null, date,
                    contentIntent = share,
                    extraAction = NotificationCompat.Action.Builder(0, "পাঠান", share).build(),
                )
            }
            NotifKind.WEEKLY_REVIEW -> {
                val logs = LogStore.get(ctx).range(date.minusDays(13), date)
                val r = Weekly.review(logs, date)
                val diff = when {
                    r.change > 0 -> "গত সপ্তাহের চেয়ে ${Bn.num(r.change)} ওয়াক্ত বেশি — আলহামদুলিল্লাহ!"
                    r.change < 0 -> "গত সপ্তাহের চেয়ে ${Bn.num(-r.change)} ওয়াক্ত কম — নতুন সপ্তাহে আবার শুরু।"
                    else -> "গত সপ্তাহের সমান।"
                }
                simple("এই সপ্তাহের হিসাব তৈরি", "এ সপ্তাহে সময়মতো ${Bn.num(r.onTimeTotal)} ওয়াক্ত। $diff\nদেখে নিন আর পরের সপ্তাহের একটা লক্ষ্য ঠিক করুন।", "weekly")
            }
            else -> Unit
        }
    }

    /**
     * v0.19: নামাজে "পড়েছি" দেওয়ার পর ছোট, নীরব মনে করানো — ১০-১০-১০ তাসবিহ আর আয়াতুল কুরসি।
     * "দুটি অভ্যাস সহজ, কিন্তু আমলকারী কম" (আবু দাউদ ৫০৬৫, তিরমিযি ৩৪১০)।
     * v0.21: প্রতিটার আলাদা "পড়েছি ✓" বোতাম — টিক দিলে বোতামটা সরে যায়, সব হলে নোটিফিকেশনও।
     * ফজর-মাগরিবে (নিজে চালু করলে) কথা বলার আগে ৭ বার "আজিরনি মিনান নার"।
     * [onlyIfShown] = অ্যাপ থেকে টিক দিলে — নোটিফিকেশন তখনো থাকলে শুধু হালনাগাদ।
     */
    fun afterPrayerDhikr(ctx: Context, date: LocalDate, prayer: Prayer, quiet: Boolean = false, onlyIfShown: Boolean = false) {
        val prefs = Prefs(ctx)
        // v0.25: জামাতে পড়লে "প্রথম তাকবির পেয়েছি" টিক — তাসবিহের ডাক বন্ধ থাকলেও
        val tuPending = prefs.takbirOn && LogStore.get(ctx).day(date).status(prayer) == PrayerStatus.JAMAAH &&
            com.istiqamah.app.core.TakbirUla.key(date, prayer) !in prefs.takbirDone
        if (!canPost(ctx) || (!prefs.dhikrAfterPrayer && !tuPending)) return
        val id = PlannedNotif(date, prayer, NotifKind.AFTER_PRAYER_DHIKR, Engine.now(ctx)).id
        if (onlyIfShown) {
            val shown = runCatching {
                (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).activeNotifications.any { it.id == id }
            }.getOrDefault(false)
            if (!shown) return
        }
        val left = if (prefs.dhikrAfterPrayer) AfterPrayer.remaining(date, prayer, prefs.dhikrDone, prefs.dhikrNar) else emptyList()
        if (left.isEmpty() && !tuPending) { NotificationManagerCompat.from(ctx).cancel(id); return }
        createChannels(ctx)
        val nar = AfterPrayerItem.NAR in left
        val title = if (nar) "কথা বলার আগে — ৭ বার আজিরনি মিনান নার 🤍" else if (left.isEmpty()) "জামাতে পড়েছেন — আলহামদুলিল্লাহ 🤍" else "নামাজের পর দুই মিনিট 🤍 · ${prayer.bn}"
        val short = (listOfNotNull(if (tuPending) "প্রথম তাকবির পেয়েছেন?" else null) + left.map { it.bn }).joinToString(" · ")
        val body = listOfNotNull(
            if (tuPending) "প্রথম তাকবিরের সাথে পেয়ে থাকলে টিক দিন — টানা ৪০ দিন ধরে রাখলে দুটি মুক্তির কথা এসেছে: জাহান্নাম থেকে আর মুনাফিকি থেকে (তিরমিযি ২৪১; সনদে মতভেদ আছে)।" else null,
            if (nar) "আল্লাহুম্মা আজিরনি মিনান নার (৭ বার) — ফজর ও মাগরিবের পর কারো সাথে কথা বলার আগে (আবু দাউদ ৫০৭৯; সনদে মতভেদ আছে)।" else null,
            if (AfterPrayerItem.TASBIH in left) "১০ বার সুবহানাল্লাহ, ১০ বার আলহামদুলিল্লাহ, ১০ বার আল্লাহু আকবার — জিহ্বায় দেড়শ, মিজানে দেড় হাজার (আবু দাউদ ৫০৬৫, তিরমিযি ৩৪১০)।" else null,
            if (AfterPrayerItem.KURSI in left) "আয়াতুল কুরসি — প্রতি ফরজ নামাজের পর পড়লে মৃত্যু ছাড়া জান্নাতের কোনো বাধা নেই (নাসায়ি আল-কুবরা, সহিহ)।" else null,
            // v0.29: সপ্তাহে দুদিন যোহরের পর — নামাজ আর আখলাক দুটোই
            if (prayer == Prayer.DHUHR) com.istiqamah.app.core.SunnahV29.akhlaqLine(date)?.let { "⚖️ ${it.text} (${it.ref})" } else null,
            "পড়া হলে নিচের বোতামে টিক দিন, বা ট্যাপ করে গুনে গুনে পড়ুন।",
        ).joinToString("\n")
        val actions = left.map { item ->
            val i = Intent(ctx, ActionReceiver::class.java)
                .setAction(ActionReceiver.ACTION_DHIKR_TICK)
                .putExtra(Engine.EXTRA_DATE, date.toString())
                .putExtra(Engine.EXTRA_PRAYER, prayer.ordinal)
                .putExtra(ActionReceiver.EXTRA_ITEM, item.name)
            val pi = PendingIntent.getBroadcast(ctx, id * 10 + 4 + item.ordinal, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val label = when (item) {
                AfterPrayerItem.TASBIH -> "তাসবিহ ✓"
                AfterPrayerItem.KURSI -> "আয়াতুল কুরসি ✓"
                AfterPrayerItem.NAR -> "আজিরনি ৭ ✓"
            }
            NotificationCompat.Action.Builder(0, label, pi).build()
        }.let { l ->
            if (!tuPending) l else {
                val i = Intent(ctx, ActionReceiver::class.java)
                    .setAction(ActionReceiver.ACTION_DHIKR_TICK)
                    .putExtra(Engine.EXTRA_DATE, date.toString())
                    .putExtra(Engine.EXTRA_PRAYER, prayer.ordinal)
                    .putExtra(ActionReceiver.EXTRA_ITEM, ActionReceiver.ITEM_TAKBIR)
                val pi = PendingIntent.getBroadcast(ctx, id * 10 + 7, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                listOf(NotificationCompat.Action.Builder(0, "প্রথম তাকবির ✓", pi).build()) + l
            }
        }.take(3)
        post(
            ctx, id, CH_SUNNAH, title, short, body, null, null, date,
            route = if (left.isEmpty()) "takbir" else "dhikr:AFTER_PRAYER_EASY@${prayer.name}", moreActions = actions, quiet = quiet,
        )
    }

    /** সুন্নত দিনলিপির নোটিফিকেশন: শিরোনাম + একটা হাদিস + একটা বাস্তব পরামর্শ */
    private fun routine(ctx: Context, kind: NotifKind, date: LocalDate, id: Int) {
        val store = LogStore.get(ctx)
        val today = Engine.today(ctx)
        val (tag, title, tip, route) = when (kind) {
            NotifKind.BREAKFAST -> Quad("sunnah_breakfast", "সকালের খাবারের সময়",
                "বিসমিল্লাহ বলে ডান হাতে খান, পেট ভরে নয় — শেষে আলহামদুলিল্লাহ। নবী করিম ﷺ বলতেন: পেটের এক-তৃতীয়াংশ খাবার, এক-তৃতীয়াংশ পানি, এক-তৃতীয়াংশ শ্বাসের জন্য (তিরমিযি ২৩৮০)।", null)
            NotifKind.QAILULA -> Quad("sunnah_qailula", "কাইলুলা — দুপুরের সুন্নত বিশ্রাম",
                "২০–৩০ মিনিট চোখ বন্ধ করে বিশ্রাম নিন — রাতে ইবাদত আর ফজরে ওঠা সহজ হয়। সাহাবিরা দুপুরে কাইলুলা করতেন (বুখারি ৯৩৯)।", null)
            NotifKind.DINNER -> Quad("sunnah_dinner", "রাতের খাবারের সময়",
                "ইশার আগে খেয়ে নিন — তাড়াতাড়ি ঘুমানো সহজ হবে। বিসমিল্লাহ, ডান হাত, পরিমিত।", null)
            NotifKind.SLEEP_PREP -> Quad("sunnah_sleep", "ঘুমের প্রস্তুতি — সুন্নত মেনে",
                "নবী করিম ﷺ ইশার আগে ঘুমানো আর ইশার পর গল্পগুজব অপছন্দ করতেন (বুখারি ৫৬৮)। ওযু, ডান কাতে শোয়া, আয়াতুল কুরসি (সারা রাত পাহারা — বুখারি ২৩১১), তারপর ৩৩ সুবহানাল্লাহ, ৩৩ আলহামদুলিল্লাহ, ৩৪ আল্লাহু আকবার — ট্যাপ করে গুনে গুনে।", "dhikr:SLEEP")
            NotifKind.DUHA -> Quad("sunnah_duha", "ইশরাক/দোহার সময়",
                "নবী করিম ﷺ ফজরের পর সূর্য ভালোভাবে ওঠা পর্যন্ত নিজের জায়গায় বসে থাকতেন (মুসলিম ৬৭০)। নিষিদ্ধ সময় শেষ — দুই রাকাত নফল পড়ে নিন। (সূর্যোদয়ের ১৫ মিনিট পরেও জায়েজ; ২৩ মিনিট পরে পড়া উত্তম।) ফজর জামাতে পড়ে সূর্যোদয় পর্যন্ত যিকিরে বসে থেকে দুই রাকাত পড়লে পূর্ণ হজ-উমরার সওয়াবের কথা এসেছে (তিরমিযি ৫৮৬ — আলবানি হাসান, কেউ দুর্বল বলেছেন)।", null)
            NotifKind.AWWABIN -> Quad("sunnah_awwabin", "আওয়াবিন — মাগরিবের পরের নফল",
                "মাগরিবের সুন্নতের পর ইশার আগে কয়েক রাকাত নফল (প্রচলিত ৬ রাকাত)। মাগরিব থেকে ইশা পর্যন্ত নফল পড়া সাহাবিদের আমল — হুযাইফা (রা.) নবী করিম ﷺ-এর সাথে মাগরিব পড়ে ইশা পর্যন্ত নামাজে ছিলেন (তিরমিযি ৩৭৮১, হাসান)। ৬ রাকাতে ১২ বছরের ইবাদতের সওয়াবের হাদিসটি দুর্বল (তিরমিযি ৪৩৫)। আর সহিহ হাদিসে \"সালাতুল আওয়াবিন\" নাম এসেছে দোহার নামাজের জন্য (মুসলিম ৭৪৮)।", null)
            NotifKind.TAHAJJUD -> Quad("sunnah_tahajjud", "তাহাজ্জুদের সময় — রাতের শেষ তৃতীয়াংশ",
                "ওযু করে দুই রাকাত হলেও পড়ুন, তারপর যা চাওয়ার চেয়ে নিন। প্রতি রাতের শেষ তৃতীয়াংশে আল্লাহ বলেন: কে আমাকে ডাকবে, আমি সাড়া দেব (বুখারি ১১৪৫)।", null)
            else -> return
        }
        val items = ContentRepo.forUser(ctx)
        val item = ContentPicker.pickAny(items, listOf(tag), store.seenMap(), today, kind.ordinal)
        item?.let { store.markSeen(it.id, today) }
        val body = listOfNotNull(item?.let { "${it.shortBn}\n— ${it.refBn}" }, tip).joinToString("\n\n")
        post(ctx, id, CH_SUNNAH, title, item?.shortBn ?: tip, body, if (route == null) item else null, null, date, route = route)
    }

    /** v0.7: রোজা ও রমজানের নোটিফিকেশন — সময় দেখায়, কারণ লেখে, ইফতারে "রোজা রেখেছি" বাটন */
    private fun fasting(ctx: Context, kind: NotifKind, date: LocalDate, id: Int) {
        val prefs = Prefs(ctx)
        val store = LogStore.get(ctx)
        val today = Engine.today(ctx)
        val items = ContentRepo.forUser(ctx)
        val seen = store.seenMap()
        val w = Engine.windows(ctx, date)?.associateBy { it.prayer } ?: return
        val h = prefs.hijri(date)
        fun pick(vararg tags: String) = ContentPicker.pickMajorFirst(items, tags.toList(), seen, today, kind.ordinal)?.also { store.markSeen(it.id, today) }
        fun body(item: ContentItem?, vararg lines: String?) =
            listOfNotNull(item?.let { (if (it.arabic.isNotBlank() && it.type == "hadith") "${it.arabic}\n" else "") + "${it.shortBn}\n— ${it.refBn}" }, *lines)
                .joinToString("\n\n")
        val fajr = w.getValue(Prayer.FAJR).start
        val maghrib = w.getValue(Prayer.MAGHRIB).start
        when (kind) {
            NotifKind.SUHOOR -> {
                val it = pick("suhoor")
                post(ctx, id, CH_AYAH, "সাহরির সময় — শেষ ${Bn.time(fajr.toLocalTime())}", "সাহরি খান, সাহরিতে বরকত আছে।",
                    body(it, "রমজানের ${Bn.num(h?.day ?: 0)}তম রোজার সাহরি। খেয়ে রোজার নিয়ত করুন।"), it, null, date, route = "fasting")
            }
            NotifKind.SUHOOR_END -> post(ctx, id, CH_AYAH, "সাহরি শেষ হতে ১০ মিনিট", "শেষ সময় ${Bn.time(fajr.toLocalTime())} — পানি খেয়ে নিন।",
                "শেষ সময় ${Bn.time(fajr.toLocalTime())} — পানি খেয়ে নিন, নিয়ত করুন। তারপর ফজর।", null, null, date, route = "fasting")
            NotifKind.IFTAR -> {
                if (store.fast(date) != null) return
                val it = pick("iftar")
                val done = PendingIntent.getBroadcast(
                    ctx, id * 10 + 1,
                    Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_FAST_DONE).putExtra(Engine.EXTRA_DATE, date.toString()),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                post(ctx, id, CH_AYAH, "ইফতারের ১০ মিনিট বাকি — ${Bn.time(maghrib.toLocalTime())}", it?.shortBn ?: "সময় হলেই দেরি না করে ইফতার করুন।",
                    body(it, "ইফতারের আগের মুহূর্ত দোয়ার সময় — নিজের, পরিবারের আর উম্মাহর জন্য চেয়ে নিন।"), it, null, date, route = "fasting",
                    extraAction = NotificationCompat.Action.Builder(0, "রোজা রেখেছি ✓", done).build())
            }
            NotifKind.QADR_NIGHT -> {
                val it = pick("qadr")
                val night = (h?.day ?: 20) + 1
                post(ctx, id, CH_AYAH, "আজ রমজানের ${Bn.num(night)}তম রাত — হতে পারে লাইলাতুল কদর", it?.shortBn ?: "হাজার মাসের চেয়ে উত্তম রাত।",
                    body(it, "তারাবিহ/তাহাজ্জুদ, কুরআন, ইস্তিগফার আর দোয়া — অল্প হলেও আজ রাতে।"), it, null, date, route = "fasting")
            }
            NotifKind.RAMADAN_EVE -> {
                val it = pick("gain_fast")
                post(ctx, id, CH_AYAH, "কাল থেকে রমজান ইনশাআল্লাহ", it?.shortBn ?: "রমজান মোবারক।",
                    body(it, "আজ রাতে তারাবিহ, সাহরির জন্য অ্যালার্ম, আর রমজানে খতমের নিয়ত।", "চাঁদ দেখার ঘোষণার সাথে না মিললে সেটিংস → হিজরি তারিখ সংশোধন।"),
                    it, null, date, route = "fasting")
            }
            NotifKind.FAST_EVE -> {
                val tomorrow = date.plusDays(1)
                val reasons = Fasting.naflReasons(tomorrow, prefs.hijri(tomorrow), Engine.shawwalDone(ctx, today)).filter { it in prefs.naflFasts }
                if (reasons.isEmpty()) return
                val tag = when {
                    NaflFast.ARAFAH in reasons -> "arafah"
                    NaflFast.ASHURA in reasons -> "ashura"
                    NaflFast.SHAWWAL in reasons -> "shawwal"
                    else -> "sunnah_fast"
                }
                val it = pick(tag) ?: pick("sunnah_fast")
                post(ctx, id, CH_SUNNAH, "আগামীকাল ${reasons.first().bn}", reasons.joinToString(" · ") { r -> r.bn },
                    body(it, "নিয়ত করে সাহরির জন্য অ্যালার্ম দিয়ে রাখুন।"), it, null, date, route = "fasting")
            }
            else -> return
        }
    }

    /** v0.8: যাকাত, সদকা, জিলহজ — টাকার অঙ্ক নোটিফিকেশনে দেখানো হয় না (লক স্ক্রিন) */
    private fun charity(ctx: Context, kind: NotifKind, date: LocalDate, id: Int) {
        val store = LogStore.get(ctx)
        val today = Engine.today(ctx)
        val items = ContentRepo.forUser(ctx)
        val seen = store.seenMap()
        fun pick(vararg tags: String) = ContentPicker.pickMajorFirst(items, tags.toList(), seen, today, kind.ordinal)?.also { store.markSeen(it.id, today) }
        fun show(title: String, item: ContentItem?, vararg lines: String, channel: String = CH_AYAH, route: String = "zakat") {
            val body = listOfNotNull(item?.let { "${it.shortBn}\n— ${it.refBn}" }, *lines).joinToString("\n\n")
            post(ctx, id, channel, title, item?.shortBn ?: lines.firstOrNull() ?: "", body, item, null, date, route = route)
        }
        when (kind) {
            NotifKind.ZAKAT_SOON -> show("এক সপ্তাহ পরে যাকাতের দিন", pick("gain_zakat"),
                "সোনা-রুপার আজকের দাম আর নগদ-সঞ্চয়-ঋণ মিলিয়ে হিসাবটা আপডেট করে নিন।")
            NotifKind.ZAKAT_DAY -> show("আজ যাকাতের দিন", pick("loss_zakat") ?: pick("gain_zakat"),
                "হিসাব মিলিয়ে হকদারদের কাছে পৌঁছে দিন — দেওয়ার পরে অ্যাপে লিখে রাখুন।", "আল্লাহ সম্পদে বরকত দিন।")
            NotifKind.SADAQAH_WEEKLY -> show("এ সপ্তাহের গোপন সদকা", pick("sadaqah"),
                "অল্প হলেও আজ কাউকে দিন — ডান হাত দিলে বাম হাত যেন না জানে।", channel = CH_SUNNAH)
            NotifKind.DHUL_HIJJAH_EVE -> show("কাল থেকে জিলহজের প্রথম দশ দিন", pick("dhul_hijjah"),
                "যিকির (তাকবির-তাহলিল-তাহমিদ), নফল রোজা, বিশেষ করে ৯ তারিখ আরাফার রোজা।",
                "কুরবানির নিয়ত থাকলে চাঁদ ওঠা থেকে কুরবানি পর্যন্ত চুল-নখ কাটবেন না (মুসলিম ১৯৭৭)।")
            // v0.10 — নাম, অঙ্ক বা কার দেনা তা কখনো নোটিফিকেশনে নয়
            NotifKind.KIN_DAY -> show("আজ আত্মীয়তার দিন", pick("kin", "parents"),
                "বাবা-মা বা কোনো আত্মীয়কে একটা ফোন — অনেকদিন কথা হয়নি এমন কাউকে আগে।", channel = CH_SUNNAH, route = "akhlaq:kin")
            NotifKind.FAMILY_HALAQA -> show("আজ পারিবারিক হালাকা", pick("family"),
                "সবাইকে নিয়ে ১৫ মিনিট: একটা আয়াত, একটা হাদিস, একটা প্রশ্ন, একটা দোয়া — অ্যাপে এ সপ্তাহের বিষয় তৈরি আছে।", channel = CH_SUNNAH, route = "family")
            NotifKind.DEBT_DUE -> show("ফেরত দেওয়ার তারিখ কাছে", pick("debt"),
                "আপনার তালিকার একটা দেনা বা আমানত ফেরতের তারিখ কাছে — অ্যাপে দেখে নিন। পুরোটা না পারলে অল্প হলেও দিন, আর জানিয়ে রাখুন।", route = "akhlaq:debt")
            else -> return
        }
    }

    /** জবাবদিহি বন্ধুকে পাঠানোর শেয়ার — হোয়াটসঅ্যাপ/মেসেঞ্জার/SMS যেটা ইউজার বাছাই করেন */
    fun shareIntent(text: String): Intent =
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "আজকের হিসাব পাঠান")

    private fun sharePendingIntent(ctx: Context, rc: Int, text: String): PendingIntent =
        PendingIntent.getActivity(ctx, rc, shareIntent(text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private data class Quad(val tag: String, val title: String, val tip: String, val route: String?)

    private fun actionIntent(
        ctx: Context, rc: Int, action: String, date: LocalDate, prayer: Prayer, kind: NotifKind, status: PrayerStatus?,
    ): PendingIntent {
        val i = Intent(ctx, ActionReceiver::class.java)
            .setAction(action)
            .putExtra(Engine.EXTRA_DATE, date.toString())
            .putExtra(Engine.EXTRA_PRAYER, prayer.ordinal)
            .putExtra(Engine.EXTRA_KIND, kind.name)
            .putExtra(ActionReceiver.EXTRA_STATUS, status?.code ?: 0)
        return PendingIntent.getBroadcast(ctx, rc, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** একটা ওয়াক্তের সব নোটিফিকেশন সরিয়ে দেয় (চেক-ইনের পর) */
    /** নামাজের বাইরের একটা নোটিফিকেশন সরানো (যেমন কুরআনের লক্ষ্য পূরণ হলে) */
    fun cancelExtra(ctx: Context, date: LocalDate, kind: NotifKind) =
        NotificationManagerCompat.from(ctx).cancel(PlannedNotif(date, null, kind, Engine.now(ctx)).id)

    fun cancelFor(ctx: Context, date: LocalDate, prayer: Prayer) {
        val nm = NotificationManagerCompat.from(ctx)
        for (k in NotifKind.entries) nm.cancel(PlannedNotif(date, prayer, k, Engine.now(ctx)).id)
        // v0.16: অন্য অ্যাপের ওপরের পুরো পর্দাও সরাই
        CallOverlay.resolve(date, prayer)
    }
}
