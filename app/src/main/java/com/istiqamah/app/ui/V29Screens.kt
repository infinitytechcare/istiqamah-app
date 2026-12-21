package com.istiqamah.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.Tabligh
import com.istiqamah.app.core.Water
import com.istiqamah.app.core.Wazifas
import com.istiqamah.app.engine.Engine

// =====================================================================
// v0.29: পানি, রাতের সূরা, বিষয়ের ডাক, আজকের কার্ড, সূরা খোলার পথ
// =====================================================================

/** "surah:67" — সূরার প্রথম পৃষ্ঠায় কুরআন পাঠক */
@Composable
fun SurahRouteScreen(vm: AppVm, surah: Int, onBack: () -> Unit) {
    val data = rememberQuran()
    if (data == null) { Page("কুরআন", null, onBack) { Sub("লোড হচ্ছে…") }; return }
    val page = remember(surah) { runCatching { data.index.pageOf(data.index.idOf(surah.coerceIn(1, 114), 1)) }.getOrNull() }
    QuranReaderScreen(vm, page, onBack)
}

// ---------- পানি ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterScreen(vm: AppVm, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    var v by remember { mutableIntStateOf(0) }
    val on = remember(v) { p.waterOn }
    val s = remember(v) { p.waterSettings }
    var glasses by remember { mutableIntStateOf(p.waterGlasses(today)) }
    fun changed() { v++; vm.settingsChanged() }

    Page("💧 পানি পান", "সুন্নত তরিকায় — বসে, বিসমিল্লাহ, তিন নিঃশ্বাসে", onBack) {
        SectionCard {
            Text("আজ ${Bn.num(glasses)} গ্লাস", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { glasses++; p.setWaterGlasses(today, glasses) }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("+ এক গ্লাস পান করেছি") }
                if (glasses > 0) TextButton(onClick = { glasses--; p.setWaterGlasses(today, glasses) }) { Text("একটা কমান", color = Muted) }
            }
            Sub(Water.TEXT)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            SwitchLine("পানির কথা মনে করানো", "জাগ্রত সময়ে নির্দিষ্ট সময় পরপর — নামাজের সময়, রমজানের রোজা আর রোজা লেখা দিনে দিনের বেলা চুপ", on) { p.waterOn = it; changed() }
            if (on) {
                Text("কত পরপর", fontSize = 14.sp, color = Ink, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Water.INTERVALS.forEach { m ->
                        FilterChip(selected = s.everyMin == m, onClick = { p.waterSettings = s.copy(everyMin = m); changed() },
                            label = { Text(if (m % 60 == 0) "${Bn.num(m / 60)} ঘণ্টা" else "দেড় ঘণ্টা") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("শুরু: ${Bn.time(s.from)}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                    TextButton(onClick = { pickTime(ctx, s.from) { t -> p.waterSettings = s.copy(from = t); changed() } }) { Text("বদলান", color = Emerald700) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("শেষ: ${Bn.time(s.to)}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                    TextButton(onClick = { pickTime(ctx, s.to) { t -> p.waterSettings = s.copy(to = t); changed() } }) { Text("বদলান", color = Emerald700) }
                }
                Sub("ঘুমের সময় (শেষের পর থেকে শুরু পর্যন্ত) কোনো ডাক নেই। শবগুজারি বা জোড়ের রাতেও চুপ।")
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("সুন্নত তরিকা")
            Water.PROOFS.forEach { ProofLine(it) }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.padding(4.dp)) { Text("⚕️ " + Water.DOCTOR, fontSize = 13.sp, color = Color(0xFF9A6A00), lineHeight = 19.sp) }
    }
}

// ---------- বিষয়ের পাতায় ডাক চালুর সুইচ ----------
@Composable
internal fun TopicReminderCard(vm: AppVm, key: String) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var v by remember { mutableIntStateOf(0) }
    when (key) {
        "istighfar3" -> {
            val on = remember(v) { p.istighfar3On }
            SectionCard { SwitchLine("ফজর ও আসরের পর মনে করানো", "নামাজের (জামাতের) একটু পরে — দোয়াসহ, ট্যাপ করলে কাউন্টার", on) { p.istighfar3On = it; v++; vm.settingsChanged() } }
            Spacer(Modifier.height(10.dp))
        }
        "hardship" -> {
            val on = remember(v) { p.hardshipOn }
            val at = remember(v) { p.hardshipAt }
            SectionCard {
                SwitchLine("কষ্টের সময়টায় দিনে একবার মনে করানো", "বিপদ কেটে গেলে বন্ধ করে দিন — আলহামদুলিল্লাহ বলে। লক স্ক্রিনে লেখা লুকানো।", on) { p.hardshipOn = it; v++; vm.settingsChanged() }
                if (on) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("সময়: ${Bn.time(at)}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                    TextButton(onClick = { pickTime(ctx, at) { t -> p.hardshipAt = t; v++; vm.settingsChanged() } }) { Text("বদলান", color = Emerald700) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

// ---------- সূরার ফজিলত পাতায়: রাতের সূরার ডাক ----------
@Composable
internal fun SurahNightCard(vm: AppVm) {
    val p = vm.prefs
    var set by remember { mutableStateOf(p.surahNight) }
    fun toggle(i: Int, on: Boolean) { set = if (on) set + i else set - i; p.surahNight = set; vm.settingsChanged() }
    SectionCard {
        H("রাতের সূরার ডাক")
        SwitchLine("সূরা মুলক — ইশার পর", "নবী করিম ﷺ মুলক ও সাজদা না পড়ে ঘুমাতেন না (তিরমিযি ২৮৯২)", 0 in set) { toggle(0, it) }
        SwitchLine("সূরা ওয়াকিয়া — মাগরিবের পর", "ফজিলতের বর্ণনা দুর্বল; তিলাওয়াতের সাধারণ সওয়াব নিশ্চিত", 1 in set) { toggle(1, it) }
        Sub("সেদিন \"আজ পড়েছি\" টিক দেওয়া থাকলে ডাক আসবে না। ট্যাপ করলে সূরাটা খুলবে।")
    }
}

// ---------- আজকের পাতায় v0.29-এর ছোট কার্ড ----------
@Composable
fun V29TodayCard(vm: AppVm, open: (String) -> Unit) {
    @Suppress("UNUSED_VARIABLE") val vv = vm.settingsVersion
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    val lines = ArrayList<Pair<String, String>>()
    // উস্তাদের আমল — একাধিক বেলা
    p.wazifas.take(3).forEach { w -> Wazifas.status(today, w, p.dhikrDone)?.let { lines += "📿 ${w.title}: $it" to "wazifa:${w.id}" } }
    // শবগুজারি আর জোড়
    val t = p.tabligh
    if (Tabligh.isShabDay(t, today)) lines += "🌙 আজ শবগুজারি — ${t.shabFrom.bn} বাদ" + (t.shabPlace.trim().takeIf { it.isNotBlank() }?.let { ", $it" } ?: "") to "tabligh"
    Tabligh.nextJor(t, today)?.let { e ->
        val d = java.time.temporal.ChronoUnit.DAYS.between(today, e.start)
        if (d <= 30) lines += "📅 ${e.title}: ${Tabligh.jorCountdown(e, today)}" to "tabligh"
    }
    if (p.waterOn) lines += "💧 আজ ${Bn.num(p.waterGlasses(today))} গ্লাস পানি" to "water"
    if (lines.isEmpty()) return
    Card16 {
        lines.forEach { (text, route) ->
            Text(text, fontSize = 15.sp, color = Emerald800, lineHeight = 22.sp, modifier = Modifier.clickable { open(route) }.padding(vertical = 3.dp))
        }
    }
}
