package com.istiqamah.app.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.media.RingtoneManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import com.istiqamah.app.BuildConfig
import com.istiqamah.app.core.ExtraReminders
import com.istiqamah.app.core.NotifKind
import com.istiqamah.app.core.Planner
import com.istiqamah.app.data.SoundMode
import com.istiqamah.app.notify.Notifier
import com.istiqamah.app.core.AsrMadhab
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.Gender
import com.istiqamah.app.core.CalcMethod
import com.istiqamah.app.core.Intensity
import com.istiqamah.app.core.Location
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.engine.Engine
import java.time.LocalTime

@Composable
fun SettingsScreen(vm: AppVm, onOpenBattery: () -> Unit, requestUnlock: (() -> Unit) -> Unit, onOpenProfile: () -> Unit = {}, onOpenSync: () -> Unit = {}, open: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val p = vm.prefs
    // settingsVersion পড়লে সেটিং বদলের পর এই স্ক্রিন আবার আঁকা হয়
    key(vm.settingsVersion) {
        var dialog by remember { mutableStateOf<String?>(null) }
        /** শব্দ সংক্রান্ত যেকোনো বদলের পর নতুন চ্যানেল + অ্যালার্ম */
        val soundChanged = { Notifier.applySoundSettings(ctx); vm.settingsChanged() }
        val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                p.customSound = uri.toString()
                p.customSoundName = runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: ""
                p.soundMode = SoundMode.CUSTOM
                soundChanged()
            }
        }
        Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().verticalScroll(rememberRouteScroll()).padding(16.dp)) {
            Text("সেটিংস", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Spacer(Modifier.height(12.dp))

            SectionCard {
                Title("আমি ও জামাত")
                Item(
                    if (p.gender == Gender.UNSET) "পুরুষ না মহিলা — বেছে নিন" else p.gender.bn,
                    when (p.gender) {
                        Gender.MALE -> if (p.jamaatOn) "মসজিদ ও অফিসের জামাতের সময় ধরে রিমাইন্ডার" else "জামাতের রিমাইন্ডার বন্ধ"
                        Gender.FEMALE -> "আউয়াল ওয়াক্তে ঘরে · বিরতি মোড"
                        Gender.UNSET -> "রিমাইন্ডার ও আয়াত-হাদিস সেই অনুযায়ী হবে"
                    } + if (p.silentRepeat) " · নীরব রিমাইন্ডার চালু" else "",
                    onOpenProfile,
                )
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("ম্যাকের সাথে সিঙ্ক")
                Item(
                    p.syncPairs.takeIf { it.isNotEmpty() }?.let { l -> "✓ " + l.joinToString(", ") { p.syncMacName(it.macId).ifBlank { it.name } } } ?: "ম্যাকবুকে ইস্তিকামাহ",
                    if (p.syncPairs.isEmpty()) "ল্যাপটপে কাজের সময়ও নামাজের ডাক — একই Wi-Fi-তে, QR স্ক্যান করে জোড়া (বাসা, অফিস — একাধিক ম্যাক)"
                    else "নামাজের চিহ্ন সব জায়গায় মিলে থাকে — যে ম্যাক কাছে, তার সাথে",
                    onOpenSync,
                )
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("নামাজের সময়")
                Item("লোকেশন", p.placeName) { dialog = "location" }
                Item("হিসাব পদ্ধতি", p.method.bn) { dialog = "method" }
                Item("আসরের মাযহাব", p.madhab.bn) { dialog = "madhab" }
                Item("মসজিদের সময়ের সাথে মেলান", "প্রতি ওয়াক্তে মিনিট যোগ/বিয়োগ") { dialog = "adjust" }
                Item("হিজরি তারিখ সংশোধন", "${Bn.num(p.hijriAdjust)} দিন") { dialog = "hijri" }
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("রিমাইন্ডার")
                Item("তীব্রতা", "${p.intensity.bn} — ${p.intensity.desc}") { dialog = "intensity" }
                if (p.intensity == Intensity.STRONG) {
                    val ctx = LocalContext.current
                    Text(
                        "কড়া মাত্রায় প্রতিটা ডাক পুরো পর্দায় আসে, আর \"এখনই যাচ্ছি\", \"১০ মিনিট পরে\" বা \"পড়েছি\" না চাপা পর্যন্ত সরে না। " +
                            "\"অন্য অ্যাপের ওপরে দেখানো\" অনুমতি দিলে ফোন চালু থাকলেও পুরো পর্দা আসে, আর Home বা Back চাপলেও সরে না। " +
                            "ফোনে কথা বলার সময় পর্দা আসে না, কল এলে সরে যায়।",
                        fontSize = 13.sp, color = Muted, lineHeight = 19.sp,
                    )
                    if (Build.VERSION.SDK_INT >= 34 && !com.istiqamah.app.notify.Notifier.canFullScreen(ctx)) {
                        OutlinedButton(onClick = {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))) }
                        }, modifier = Modifier.padding(top = 6.dp)) { Text("লক স্ক্রিনে পুরো পর্দার অনুমতি দিন", color = Emerald800) }
                    }
                    if (!com.istiqamah.app.notify.Notifier.canOverlay(ctx)) {
                        OutlinedButton(onClick = {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))) }
                        }, modifier = Modifier.padding(top = 6.dp)) { Text("অন্য অ্যাপের ওপরে দেখানোর অনুমতি দিন", color = Emerald800) }
                    } else {
                        Text("✓ অন্য অ্যাপের ওপরেও পুরো পর্দা — Home চাপলেও সরবে না", fontSize = 13.sp, color = Emerald700, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("দৈনিক আয়াত", fontSize = 17.sp, color = Ink)
                        Text(p.dailyAyahAt?.let { Bn.time(it) } ?: "বন্ধ", fontSize = 14.sp, color = Muted)
                    }
                    Switch(
                        checked = p.dailyAyahAt != null,
                        onCheckedChange = { on -> p.dailyAyahAt = if (on) LocalTime.of(9, 0) else null; vm.settingsChanged() },
                        colors = SwitchDefaults.colors(checkedTrackColor = Emerald700),
                    )
                }
                if (p.dailyAyahAt != null) Item("দৈনিক আয়াতের সময়", Bn.time(p.dailyAyahAt!!)) { dialog = "ayahTime" }
                ToggleRow("সকাল-সন্ধ্যার আযকার", "ফজর ও আসরের পর মনে করিয়ে দেবে", p.azkarReminders) { p.azkarReminders = it; vm.settingsChanged() }
                ToggleRow("রাতের মুহাসাবা", p.muhasabaAt?.let { Bn.time(it) } ?: "বন্ধ", p.muhasabaAt != null) {
                    p.muhasabaAt = if (it) LocalTime.of(22, 0) else null; vm.settingsChanged()
                }
                if (p.muhasabaAt != null) Item("মুহাসাবার সময়", Bn.time(p.muhasabaAt!!)) { dialog = "muhTime" }
                ToggleRow("জুমার রিমাইন্ডার", "বৃহস্পতিবার রাতে সূরা কাহফ, শুক্রবার সকালে সুন্নত", p.jumuahReminders) { p.jumuahReminders = it; vm.settingsChanged() }
                ToggleRow("সাপ্তাহিক পর্যালোচনা", "শুক্রবার আসরের পর", p.weeklyReminders) { p.weeklyReminders = it; vm.settingsChanged() }
                Text("নামাজ ছাড়া অন্য রিমাইন্ডার দিনে সর্বোচ্চ ৪টি — বেশি হলে দৈনিক আয়াত আগে বাদ পড়ে।", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
                Item("ব্যাটারি গাইড", "রিমাইন্ডার না এলে এখানে দেখুন", onClick = onOpenBattery)
                Item("টেস্ট রিমাইন্ডার", "১ মিনিট পরে একটা টেস্ট নোটিফিকেশন — ফোন লক করে দেখুন") {
                    Engine.scheduleTestAlarm(ctx)
                    Toast.makeText(ctx, "১ মিনিট পরে টেস্ট রিমাইন্ডার আসবে", Toast.LENGTH_LONG).show()
                }
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("নোটিফিকেশনের শব্দ")
                Item(
                    "শব্দ",
                    if (p.soundMode == SoundMode.CUSTOM && p.customSoundName.isNotBlank()) "${p.soundMode.bn}: ${p.customSoundName}" else p.soundMode.bn,
                ) { dialog = "sound" }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val uri = Notifier.soundUri(ctx)
                        if (uri == null) Toast.makeText(ctx, "নীরব মোড — শুধু ভাইব্রেশন হবে", Toast.LENGTH_SHORT).show()
                        else runCatching { RingtoneManager.getRingtone(ctx, uri)?.play() }
                    }) { Text("শব্দ শুনুন") }
                    OutlinedButton(onClick = {
                        ringtonePicker.launch(
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "নোটিফিকেশনের শব্দ বেছে নিন")
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, p.customSound?.let(Uri::parse))
                        )
                    }) { Text("রিংটোন বেছে নিন") }
                }
                ToggleRow("ভাইব্রেশন", "নোটিফিকেশনে হালকা কাঁপুনি", p.vibrate) { p.vibrate = it; soundChanged() }
                ToggleRow("অন্য রিমাইন্ডারেও শব্দ", "আয়াত, আযকার, মুহাসাবা, সুন্নত দিনলিপি — বন্ধ করলে শুধু নামাজে শব্দ", p.soundForOthers) {
                    p.soundForOthers = it; soundChanged()
                }
                Text("ফোন সাইলেন্ট/ডু-নট-ডিস্টার্বে থাকলে শব্দ হবে না।", fontSize = 12.sp, color = Muted)
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("সুন্নত দিনলিপি")
                Text("নবী ﷺ ও সাহাবিদের দিনের ছন্দ — সময় প্রতিদিন নামাজের সময় থেকে হিসাব হয়।", fontSize = 13.sp, color = Muted, lineHeight = 19.sp)
                val todayTimes = remember(vm.settingsVersion) {
                    val today = Engine.today(ctx)
                    Engine.windows(ctx, today)?.let { w ->
                        Planner.routineFor(today, w, ExtraReminders(routine = NotifKind.ROUTINE.toSet(), qailulaBeforeDhuhr = p.qailulaBeforeDhuhr, ishraqMin = p.ishraqMin))
                            .associate { it.kind to it.fireAt.toLocalTime() }
                    } ?: emptyMap()
                }
                val labels = mapOf(
                    NotifKind.BREAKFAST to ("সকালের খাবার" to "সূর্যোদয়ের দেড় ঘণ্টা পরে"),
                    NotifKind.QAILULA to ("কাইলুলা (দুপুরের বিশ্রাম)" to if (p.qailulaBeforeDhuhr) "যোহরের ১ ঘণ্টা আগে" else "যোহরের ৪৫ মিনিট পরে"),
                    NotifKind.DINNER to ("রাতের খাবার" to "মাগরিবের ২০ মিনিট পরে, ইশার আগে"),
                    NotifKind.SLEEP_PREP to ("ঘুমের প্রস্তুতি" to "ইশার পরে, মধ্যরাতের আগে"),
                    NotifKind.FAST_EVE to ("নফল রোজা" to "আগের রাতে: সোম-বৃহস্পতি, আইয়ামে বীয, আরাফা, আশুরা, শাওয়াল"),
                    NotifKind.DUHA to ("ইশরাক/দোহা" to "সূর্যোদয়ের ${Bn.num(p.ishraqMin)} মিনিট পরে"),
                    NotifKind.AWWABIN to ("আওয়াবিন" to "মাগরিবের পর, ইশার আগে"),
                    NotifKind.TAHAJJUD to ("তাহাজ্জুদ" to "রাতের শেষ তৃতীয়াংশের শুরুতে"),
                )
                val enabled = p.routine
                NotifKind.ROUTINE.forEach { k ->
                    val (title, rule) = labels.getValue(k)
                    val time = todayTimes[k]?.let { " · আজ ${Bn.time(it)}" } ?: ""
                    ToggleRow(title, rule + time, k in enabled) { on ->
                        p.routine = if (on) p.routine + k else p.routine - k
                        vm.settingsChanged()
                    }
                }
                Item("কাইলুলার সময়", if (p.qailulaBeforeDhuhr) "যোহরের আগে" else "যোহরের পরে (খাবারের পর)") { dialog = "qailula" }
                Item("নিষিদ্ধ সময় ও ইশরাক", if (p.forbiddenOn) "নোটিফিকেশন চালু · ইশরাক সূর্যোদয়ের ${Bn.num(p.ishraqMin)} মিনিট পরে" else "নোটিফিকেশন বন্ধ") { open("forbidden") }
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("গোপনীয়তা")
                ToggleRow("গোপন অংশে ফোনের লক", "গুনাহ ট্র্যাকার ও মুহাসাবার লেখা দেখতে আঙুলের ছাপ/পিন", p.lockPrivate) { on ->
                    // লক বন্ধ করতে আগে আনলক — নইলে ফোন হাতে পাওয়া যে কেউ বন্ধ করে দেখে ফেলতে পারত
                    if (on) { p.lockPrivate = true; vm.settingsChanged() }
                    else requestUnlock { p.lockPrivate = false; vm.settingsChanged() }
                }
                Text("গুনাহের লক্ষ্য ও মুহাসাবার লেখা ফোনের Keystore দিয়ে এনক্রিপ্ট করা থাকে। নোটিফিকেশনে কখনো এদের নাম দেখানো হয় না।", fontSize = 12.sp, color = Muted, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Title("অ্যাপ সম্পর্কে")
                Text(
                    "ইস্তিকামাহ ${BuildConfig.VERSION_NAME}\n\n" +
                        "• আপনার সব তথ্য শুধু এই ফোনে। ইন্টারনেট শুধু তিলাওয়াতের অডিও নামাতে (everyayah.com) — কোনো তথ্য পাঠানো হয় না, বিজ্ঞাপন বা ট্র্যাকিং নেই।\n• কুরআনের আরবি ও বাংলা অনুবাদ (মুহিউদ্দীন খান): quran-json (CC BY-SA 4.0); পৃষ্ঠা-পারা: quran-meta (MIT)।\n" +
                        "• কুরআনের আরবি: Noble Qur'an Encyclopedia (quranenc.com), বাংলা অনুবাদ: মুহিউদ্দীন খান।\n" +
                        "• হাদিসের বাংলা ভাবার্থ ও সূত্র রিলিজের আগে আলেমের রিভিউ প্রয়োজন।\n" +
                        "• আযকারের আরবি: হিসনুল মুসলিম (Dua Speed Reader ডেটা, CC BY 4.0); উচ্চারণ ও অর্থ রিভিউ বাকি।\n" +
                        "• মাসআলা জানতে স্থানীয় আলেমকে জিজ্ঞেস করুন — এই অ্যাপ ফতোয়ার উৎস নয়।",
                    fontSize = 14.sp, color = Muted, lineHeight = 21.sp,
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        val close = { dialog = null }
        when (dialog) {
            "location" -> AlertDialog(
                onDismissRequest = close, confirmButton = { TextButton(onClick = close) { Text("বাতিল") } },
                containerColor = Cream,
                text = {
                    Column(Modifier.heightIn(max = 520.dp)) {
                        LocationStep(p.placeName) { name, loc: Location ->
                            p.placeName = name; p.location = loc; close(); vm.settingsChanged()
                        }
                    }
                },
            )
            "method" -> Choice("হিসাব পদ্ধতি", CalcMethod.entries.map { it.bn }, p.method.ordinal, close) {
                p.method = CalcMethod.entries[it]; vm.settingsChanged()
            }
            "madhab" -> Choice("আসরের মাযহাব", AsrMadhab.entries.map { it.bn }, p.madhab.ordinal, close) {
                p.madhab = AsrMadhab.entries[it]; vm.settingsChanged()
            }
            "intensity" -> Choice("রিমাইন্ডারের তীব্রতা", Intensity.entries.map { "${it.bn} — ${it.desc}" }, p.intensity.ordinal, close) {
                p.intensity = Intensity.entries[it]; vm.settingsChanged()
            }
            "hijri" -> Choice("হিজরি তারিখ সংশোধন", (-2..2).map { "${Bn.num(it)} দিন — ${Bn.hijri(java.time.LocalDate.now(), it)}" }, p.hijriAdjust + 2, close) {
                p.hijriAdjust = it - 2; vm.settingsChanged()
            }
            "muhTime" -> Choice("মুহাসাবার সময়", (19..23).map { Bn.time(LocalTime.of(it, 0)) }, (p.muhasabaAt?.hour ?: 22) - 19, close) {
                p.muhasabaAt = LocalTime.of(it + 19, 0); vm.settingsChanged()
            }
            "ayahTime" -> Choice("দৈনিক আয়াতের সময়", (5..22).map { Bn.time(LocalTime.of(it, 0)) }, (p.dailyAyahAt?.hour ?: 9) - 5, close) {
                p.dailyAyahAt = LocalTime.of(it + 5, 0); vm.settingsChanged()
            }
            "adjust" -> AdjustDialog(vm, close)
            "sound" -> Choice("নোটিফিকেশনের শব্দ", SoundMode.entries.map { it.bn }, p.soundMode.ordinal, close) {
                val mode = SoundMode.entries[it]
                if (mode == SoundMode.CUSTOM && p.customSound == null) {
                    // আগে রিংটোন বাছাই — বাছাই হলে picker নিজেই মোড বদলাবে
                    ringtonePicker.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    )
                } else {
                    p.soundMode = mode; soundChanged()
                }
            }
            "qailula" -> Choice(
                "কাইলুলা কখন?",
                listOf("যোহরের পরে (খাবারের পর) — কর্মজীবীদের জন্য সহজ", "যোহরের আগে — জুমার দিনের বর্ণনা অনুযায়ী সাহাবিদের সাধারণ অভ্যাস"),
                if (p.qailulaBeforeDhuhr) 1 else 0, close,
            ) { p.qailulaBeforeDhuhr = it == 1; vm.settingsChanged() }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, color = Ink)
            Text(subtitle, fontSize = 14.sp, color = Muted)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Emerald700))
    }
}

@Composable
private fun Title(t: String) {
    Text(t, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun Item(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(title, fontSize = 17.sp, color = Ink)
        Text(subtitle, fontSize = 14.sp, color = Muted)
    }
}

@Composable
private fun Choice(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("বন্ধ") } },
        title = { Text(title) },
        containerColor = Cream,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(i); onDismiss() }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = { onPick(i); onDismiss() })
                        Text(label, fontSize = 16.sp)
                    }
                }
            }
        },
    )
}

@Composable
private fun AdjustDialog(vm: AppVm, onDismiss: () -> Unit) {
    val p = vm.prefs
    var tick by remember { mutableStateOf(0) }
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = { vm.settingsChanged(); onDismiss() },
        confirmButton = { TextButton(onClick = { vm.settingsChanged(); onDismiss() }) { Text("সংরক্ষণ") } },
        title = { Text("মিনিট যোগ/বিয়োগ") },
        containerColor = Cream,
        text = {
            key(tick) {
                val w = Engine.windows(ctx, Engine.today(ctx))
                Column {
                    Text("আপনার মসজিদের আজানের সময়ের সাথে মিলিয়ে নিন।", fontSize = 14.sp, color = Muted)
                    Prayer.entries.forEach { pr ->
                        val start = w?.firstOrNull { it.prayer == pr }?.start?.toLocalTime()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(pr.bn, fontSize = 16.sp)
                                start?.let { Text(Bn.time(it), fontSize = 13.sp, color = Muted) }
                            }
                            TextButton(onClick = { p.setAdjust(pr, p.adjust(pr) - 1); tick++ }) { Text("−", fontSize = 20.sp) }
                            Text(Bn.num(p.adjust(pr)), Modifier.width(36.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { p.setAdjust(pr, p.adjust(pr) + 1); tick++ }) { Text("+", fontSize = 20.sp) }
                        }
                    }
                }
            }
        },
    )
}

// ---------- ব্যাটারি গাইড ----------

private data class BrandGuide(val name: String, val steps: List<String>, val autostart: List<ComponentName>)

private fun brandGuide(): BrandGuide {
    val m = Build.MANUFACTURER.lowercase()
    return when {
        "xiaomi" in m || "redmi" in m || "poco" in m -> BrandGuide(
            "Xiaomi / Redmi / POCO",
            listOf(
                "নিচের \"অটোস্টার্ট\" বাটন চাপুন → ইস্তিকামাহ চালু করুন।",
                "Settings → Apps → ইস্তিকামাহ → Battery saver → \"No restrictions\"।",
                "সাম্প্রতিক অ্যাপের তালিকায় ইস্তিকামাহ-কে নিচে টেনে \"লক\" করে রাখুন।",
            ),
            listOf(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerSettings"),
            ),
        )
        "realme" in m || "oppo" in m || "oneplus" in m -> BrandGuide(
            "Realme / Oppo / OnePlus",
            listOf(
                "Settings → Battery → ইস্তিকামাহ → \"Allow background activity\" চালু।",
                "Settings → Apps → ইস্তিকামাহ → \"Auto launch\" চালু।",
                "সাম্প্রতিক অ্যাপের তালিকায় অ্যাপটা লক করে রাখুন।",
            ),
            listOf(
                ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
                ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            ),
        )
        "vivo" in m || "iqoo" in m -> BrandGuide(
            "Vivo / iQOO",
            listOf(
                "i Manager → App manager → Autostart → ইস্তিকামাহ চালু।",
                "Settings → Battery → Background power consumption → ইস্তিকামাহ \"Allow\"।",
            ),
            listOf(
                ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ),
        )
        "samsung" in m -> BrandGuide(
            "Samsung",
            listOf(
                "Settings → Battery → Background usage limits → \"Never sleeping apps\"-এ ইস্তিকামাহ যোগ করুন।",
                "Settings → Apps → ইস্তিকামাহ → Battery → \"Unrestricted\"।",
            ),
            emptyList(),
        )
        else -> BrandGuide(
            Build.MANUFACTURER,
            listOf("Settings → Apps → ইস্তিকামাহ → Battery → \"Unrestricted\" / \"No restrictions\" বেছে নিন।"),
            emptyList(),
        )
    }
}

private fun tryStart(ctx: Context, intents: List<Intent>): Boolean {
    for (i in intents) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (e: ActivityNotFoundException) { } catch (e: SecurityException) { }
    }
    return false
}

@Composable
fun BatteryGuide(vm: AppVm, onBack: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = onBack)
    val g = remember { brandGuide() }
    val pm = ctx.getSystemService(PowerManager::class.java)
    val ignoring = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberRouteScroll()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "ফিরে যান", tint = Emerald800) }
            Text("ব্যাটারি গাইড", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Emerald800)
        }
        Text(
            "অনেক ফোন ব্যাটারি বাঁচাতে ব্যাকগ্রাউন্ডের অ্যাপ বন্ধ করে দেয় — তখন নামাজের রিমাইন্ডার আসে না। নিচের ধাপগুলো একবার করে নিন।",
            fontSize = 15.sp, color = Ink, lineHeight = 23.sp, modifier = Modifier.padding(vertical = 8.dp),
        )
        SectionCard {
            Text("১. ব্যাটারি সীমা তুলে দিন", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (ignoring) Text("✓ হয়ে গেছে", color = Emerald700)
            else Button(
                onClick = {
                    tryStart(ctx, listOf(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")),
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    ))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
            ) { Text("সীমা তুলে দিন") }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            Text("২. আপনার ফোন: ${g.name}", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            g.steps.forEachIndexed { i, s -> Text("${Bn.num(i + 1)}) $s", fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 3.dp)) }
            if (g.autostart.isNotEmpty()) {
                OutlinedButton(onClick = {
                    if (!tryStart(ctx, g.autostart.map { Intent().setComponent(it) })) {
                        Toast.makeText(ctx, "এই ফোনে সরাসরি খোলা গেল না — উপরের ধাপ অনুযায়ী সেটিংসে যান", Toast.LENGTH_LONG).show()
                    }
                }) { Text("অটোস্টার্ট সেটিং খুলুন") }
            }
            OutlinedButton(onClick = {
                tryStart(ctx, listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))))
            }) { Text("অ্যাপের সেটিংস খুলুন") }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            Text("৩. পরীক্ষা করুন", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("বাটন চেপে ফোন লক করে রেখে দিন। ১ মিনিট পরে রিমাইন্ডার এলে সব ঠিক আছে।", fontSize = 15.sp, lineHeight = 22.sp)
            Button(
                onClick = {
                    Engine.scheduleTestAlarm(ctx)
                    vm.prefs.batteryGuideSeen = true
                    Toast.makeText(ctx, "১ মিনিট পরে টেস্ট রিমাইন্ডার আসবে", Toast.LENGTH_LONG).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Emerald900),
            ) { Text("টেস্ট রিমাইন্ডার পাঠান") }
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Divider)
        Text("আরও তথ্য: dontkillmyapp.com", fontSize = 13.sp, color = Muted)
    }
}
