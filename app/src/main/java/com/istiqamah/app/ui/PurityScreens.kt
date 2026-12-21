package com.istiqamah.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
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
import com.istiqamah.app.core.FazlWhen
import com.istiqamah.app.core.Ghusl
import com.istiqamah.app.core.GhuslStage
import com.istiqamah.app.core.SurahFazail
import com.istiqamah.app.core.SurahFazl
import com.istiqamah.app.engine.Engine

// =====================================================================
// v0.22: সূরার ফজিলত · পবিত্রতা (ফরজ গোসলের ডাক)
// =====================================================================

internal val SoftGold = Color(0xFFFBF1E0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SurahFazailScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val data = rememberQuran()
    val today = remember { Engine.today(ctx) }
    var ticks by remember { mutableStateOf(p.dhikrDone) }
    var expanded by remember { mutableStateOf<String?>(null) }

    Page("সূরার ফজিলত", "পুরো সূরা আর ছোট অংশ — সহিহ দলিলসহ", onBack) {
        Sub("প্রতিটায় \"আজ পড়েছি\" টিক দিন — শেষ সাত দিনের হিসাব দেখাবে। হলুদ অংশ মানে বর্ণনাটির সনদে মতভেদ আছে।")
        Spacer(Modifier.height(10.dp))
        SurahNightCard(vm)
        Spacer(Modifier.height(10.dp))
        SurahFazail.ALL.forEach { f ->
            FazlCard(f, today, ticks, expanded == f.key, data, open, p.quranScript == 0,
                onExpand = { expanded = if (expanded == f.key) null else f.key },
                onTick = { on -> p.toggleDhikr(SurahFazail.key(today, f), on); ticks = p.dhikrDone },
            )
            Spacer(Modifier.height(10.dp))
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

@Composable
private fun FazlCard(
    f: SurahFazl, today: java.time.LocalDate, ticks: Set<String>, expanded: Boolean,
    data: com.istiqamah.app.data.QuranData?, open: (String) -> Unit, indoPak: Boolean,
    onExpand: () -> Unit, onTick: (Boolean) -> Unit,
) {
    val done = SurahFazail.key(today, f) in ticks
    val (n, of) = SurahFazail.streak(f, today, ticks)
    SectionCard {
        Text(f.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald800)
        Text(
            f.whenRead.bn + " · " + if (f.whenRead == FazlWhen.FRIDAY) "শেষ ${Bn.num(of)} জুমায় ${Bn.num(n)} বার" else "শেষ ৭ দিনে ${Bn.num(n)} দিন",
            fontSize = 13.sp, color = Gold,
        )
        Spacer(Modifier.height(4.dp))
        f.proofs.forEach { ProofLine(it) }
        if (expanded) {
            Spacer(Modifier.height(4.dp))
            Text(f.tip, fontSize = 14.sp, color = Emerald700, lineHeight = 21.sp)
            Spacer(Modifier.height(6.dp))
            f.parts.forEach { r ->
                AyahBlock(data, r, open, indoPak, SoftGold)
                Spacer(Modifier.height(6.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (SurahFazail.dueToday(f, today)) {
                if (done) Button(onClick = { onTick(false) }, contentPadding = TightPad, colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) {
                    Text("আজ পড়েছি ✓", maxLines = 1, softWrap = false)
                } else OutlinedButton(onClick = { onTick(true) }, contentPadding = TightPad) {
                    Text("আজ পড়েছি", color = Emerald800, maxLines = 1, softWrap = false)
                }
            } else Text("শুক্রবারে টিক দেওয়া যাবে", fontSize = 13.sp, color = Muted)
            Spacer(Modifier.weight(1f))
            if (f.whole) {
                TextButton(onClick = {
                    val d = data
                    open(if (d != null) "reader:${d.index.pageOf(d.index.idOf(f.surah, 1))}" else "reader")
                }, contentPadding = TightPad) { Text("কুরআনে খুলুন ›", color = Emerald700, maxLines = 1, softWrap = false) }
            }
            TextButton(onClick = onExpand, contentPadding = TightPad) {
                Text(if (expanded) "কম দেখুন" else if (f.whole) "পরামর্শ" else "আয়াত দেখুন", color = Emerald700, maxLines = 1, softWrap = false)
            }
        }
    }
}

// ---------------------------------------------------------------------
// পবিত্রতা — ফরজ গোসল বাকি থাকলে সময় হিসাব করে ডাক
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GhuslScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var v by remember { mutableIntStateOf(0) }
    val on = remember(v) { p.ghuslOn }
    val state = remember(v) { p.ghuslState }
    val bath = remember(v) { p.ghuslBathMin }
    fun changed() { v++; vm.settingsChanged() }

    Page("পবিত্রতা", "ফরজ গোসল — নামাজ যেন না ছোটে", onBack) {
        if (!on) {
            SectionCard {
                H("নিজে চালু করলে কাজ করবে")
                Text("ফরজ গোসল বাকি থাকলে একটা বোতাম চাপবেন। অ্যাপ পরের নামাজের জামাত আর ওয়াক্ত দেখে, আপনার গোসলে কত সময় লাগে সেটা হাতে রেখে আগেভাগে মনে করাবে — যতক্ষণ না \"করেছি\" দেন।",
                    fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                Spacer(Modifier.height(6.dp))
                Sub("গোপনীয়তা: নোটিফিকেশনে \"গোসল\" শব্দ থাকে না, শুধু \"পবিত্রতার কথাটা মনে আছে? 🤍\"। লক স্ক্রিনে লেখাও লুকানো। কিছুই ম্যাকে বা কোথাও যায় না — শুধু এই ফোনে।")
                Spacer(Modifier.height(8.dp))
                Button(onClick = { p.ghuslOn = true; changed() }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("চালু করুন") }
            }
        } else {
            SectionCard {
                if (state == null) {
                    Text("এখন কিছু বাকি নেই", fontSize = 15.sp, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { p.ghuslSinceMs = System.currentTimeMillis(); changed() }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    ) { Text("আমার গোসল ফরজ হয়েছে", fontSize = 16.sp) }
                    Sub("চাপলে পরের নামাজগুলোর আগে সময় হিসাব করে মনে করাবে।")
                } else {
                    H("মনে রাখা হচ্ছে 🤍")
                    val now = Engine.now(ctx)
                    val today = Engine.today(ctx)
                    val calls = remember(v) { (Engine.ghuslCalls(ctx, today, state) + Engine.ghuslCalls(ctx, today.plusDays(1), state)).filter { !it.at.isBefore(now) }.sortedBy { it.at } }
                    if (calls.isEmpty()) {
                        Text("আজকের বাকি ওয়াক্তে আর ডাকার সময় নেই — যত দ্রুত সম্ভব সেরে নিন, আর নামাজ কাযা হয়ে গেলে আদায় করে নিন।", fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                    } else {
                        val first = calls.first()
                        Text(
                            (if (first.jamaat) "${first.prayer.bnOf} জামাত ${Bn.time(first.target.toLocalTime())}" else "${first.prayer.bnOf} ওয়াক্ত শেষ ${Bn.time(first.waqtEnd.toLocalTime())}") +
                                " — ${Bn.num(state.bathMin)} মিনিট হাতে রেখে ${Bn.time(first.startBy.toLocalTime())}-এর মধ্যে শুরু করুন।",
                            fontSize = 16.sp, color = Emerald800, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("যে সময়ে মনে করাবে:", fontSize = 13.sp, color = Muted)
                        calls.take(6).forEach { c ->
                            Text(
                                "• ${Bn.time(c.at.toLocalTime())} — ${c.prayer.bn}: " + when (c.stage) {
                                    GhuslStage.PREP -> "প্রস্তুতির কথা"
                                    GhuslStage.NOW -> "এখনই শুরু"
                                    GhuslStage.LAST -> "ওয়াক্ত শেষের আগে শেষ সুযোগ"
                                },
                                fontSize = 14.sp, color = Ink,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { Engine.ghuslDone(ctx, again = false); changed() }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    ) { Text("গোসল করেছি ✓", fontSize = 16.sp) }
                    TextButton(onClick = { Engine.ghuslDone(ctx, again = false); changed() }) { Text("ভুল করে চেপেছিলাম — বাতিল", color = Muted) }
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionCard {
                Text("আমার গোসলে কত সময় লাগে", fontSize = 15.sp, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ghusl.BATH_CHOICES.forEach { m ->
                        FilterChip(
                            selected = bath == m, onClick = { p.ghuslBathMin = m; changed() }, label = { Text("${Bn.num(m)} মি.") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White),
                        )
                    }
                }
                Sub("কাপড় বদলানো, পানি গরম করা — সব মিলিয়ে। অ্যাপ এর সাথে আরও ৫ মিনিট যোগ করে, আর জামাত না থাকলে ওয়াক্ত শেষের ১৫ মিনিট আগে নামাজ শুরু ধরে হিসাব করে।")
                Sub("১৮ ঘণ্টা পরে নিজে থেকেই ডাকা বন্ধ হয় (\"করেছি\" দিতে ভুলে গেলে)।")
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("নির্দেশনা")
            Ghusl.STEPS.forEach { s ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = Gold, fontSize = 15.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(s, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                }
            }
            TextButton(onClick = { open("masail:ghusl") }) { Text("গোসলের মাসায়েল — ফরজ, সুন্নত, কখন ফরজ ›", color = Emerald700) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("দলিল — নবী করিম ﷺ ও সাহাবিরা কী করতেন")
            Ghusl.PROOFS.forEach { ProofLine(it) }
        }
        if (on) {
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { Engine.ghuslDone(ctx, again = false); p.ghuslOn = false; changed() }) { Text("এই ফিচার বন্ধ করুন", color = Muted) }
        }
        Spacer(Modifier.height(4.dp))
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

// ---------------------------------------------------------------------
// v0.23: মুসলমানের হাসি — প্রতিদিন একটা কার্ড
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoyScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val today = remember { Engine.today(ctx) }
    val order = remember { com.istiqamah.app.core.Joy.interleaved() }
    val todays = remember { com.istiqamah.app.core.Joy.forDay(today) }
    var idx by remember { mutableIntStateOf(order.indexOf(todays).coerceAtLeast(0)) }
    var filter by remember { mutableStateOf<com.istiqamah.app.core.JoyType?>(null) }
    var showRules by remember { mutableStateOf(false) }
    val list = remember(filter) { if (filter == null) order else order.filter { it.type == filter } }
    val card = list[Math.floorMod(idx, list.size)]

    Page("মুসলমানের হাসি", "নবীজি ﷺ রসিকতা করতেন — কিন্তু সত্য ছাড়া বলতেন না", onBack) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = filter == null, onClick = { filter = null; idx = order.indexOf(todays) }, label = { Text("আজকের") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
            com.istiqamah.app.core.JoyType.entries.forEach { t ->
                FilterChip(selected = filter == t, onClick = { filter = t; idx = 0 }, label = { Text("${t.emoji} ${t.bn.substringBefore(" —")}", fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
            }
        }
        Spacer(Modifier.height(8.dp))
        JoyCardView(card, isToday = filter == null && card == todays)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { idx-- }, contentPadding = TightPad) { Text("‹ আগেরটা", color = Emerald700) }
            Spacer(Modifier.weight(1f))
            Text("${Bn.num(Math.floorMod(idx, list.size) + 1)}/${Bn.num(list.size)}", fontSize = 13.sp, color = Muted)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { idx++ }, contentPadding = TightPad) { Text("পরেরটা ›", color = Emerald700) }
        }
        Spacer(Modifier.height(8.dp))
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("হাসির আদব ও সীমারেখা", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Emerald800, modifier = Modifier.weight(1f))
                TextButton(onClick = { showRules = !showRules }, contentPadding = TightPad) { Text(if (showRules) "লুকান" else "দেখুন", color = Emerald700) }
            }
            com.istiqamah.app.core.Joy.LIMITS.forEach { Text("• $it", fontSize = 14.sp, color = Ink, lineHeight = 21.sp) }
            if (showRules) {
                Spacer(Modifier.height(6.dp))
                com.istiqamah.app.core.Joy.PRINCIPLES.forEach { ProofLine(it) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Sub("📜 লোককথাগুলো শুধু শিক্ষার জন্য বানানো গল্প — হাদিস বা সত্য ঘটনা নয়। হলুদ চিহ্ন মানে বর্ণনার সনদে মতভেদ আছে। সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

@Composable
private fun JoyCardView(c: com.istiqamah.app.core.JoyCard, isToday: Boolean) {
    val folk = c.grade == com.istiqamah.app.core.JoyGrade.FOLK
    val disputed = c.grade == com.istiqamah.app.core.JoyGrade.DISPUTED
    SectionCard {
        Text((if (isToday) "আজকের কার্ড · " else "") + c.type.emoji + " " + c.type.bn, fontSize = 12.sp, color = if (folk) Color(0xFF7A5BA6) else Gold)
        Spacer(Modifier.height(4.dp))
        Text(c.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Emerald800, lineHeight = 27.sp)
        Spacer(Modifier.height(6.dp))
        Text(c.story, fontSize = 16.sp, color = Ink, lineHeight = 25.sp)
        Spacer(Modifier.height(8.dp))
        Text("🌱 " + c.lesson, fontSize = 15.sp, color = Emerald700, lineHeight = 23.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "— ${c.ref}" + if (!folk) " · ${c.grade.bn}" else "",
            fontSize = 12.sp, color = if (disputed) Color(0xFF9A6A00) else Muted,
            modifier = Modifier.fillMaxWidth()
                .background(if (disputed) SoftGold else if (folk) Color(0xFFF1ECF8) else Color.Transparent, RoundedCornerShape(8.dp))
                .padding(if (disputed || folk) 6.dp else 0.dp),
        )
    }
}

// ---------------------------------------------------------------------
// v0.24: জীবনের পথনির্দেশ — নিজের অবস্থা লিখে বা তালিকা থেকে
// ---------------------------------------------------------------------

@Composable
fun GuideListScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val found = remember(q) { com.istiqamah.app.core.Guidance.search(q) }
    Page("জীবনের পথনির্দেশ", "কুরআন, হাদিস আর সাহাবিদের জীবন থেকে", onBack) {
        androidx.compose.material3.OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("আপনার অবস্থা লিখুন — যেমন \"চাকরি নেই\", \"ঋণ\"") },
        )
        Spacer(Modifier.height(10.dp))
        if (found.isEmpty()) {
            Sub("এই কথায় মিল পাওয়া যায়নি — নিচের তালিকা থেকে বেছে নিন, বা অন্য শব্দে লিখুন।")
            Spacer(Modifier.height(8.dp))
        }
        (found.ifEmpty { com.istiqamah.app.core.Guidance.ALL }).forEach { g ->
            SectionCard(Modifier.clickable { open("guide:${g.key}") }) {
                Text("${g.emoji} ${g.title}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                Text(g.consolation, fontSize = 13.sp, color = Muted, lineHeight = 19.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(10.dp))
        }
        Sub("এগুলো সাধারণ নির্দেশনা — নিজের নির্দিষ্ট মাসআলায় আলেমের কাছে, আর অসুস্থতা বা বিপদে ডাক্তার ও বিশেষজ্ঞের কাছে যান। সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

@Composable
fun GuideScreen(vm: AppVm, key: String, open: (String) -> Unit, onBack: () -> Unit) {
    val g = com.istiqamah.app.core.Guidance.byKey(key) ?: run { Page("জীবনের পথনির্দেশ", null, onBack) { Sub("এই পাতাটা পাওয়া যায়নি।") }; return }
    Page("${g.emoji} ${g.title}", "জীবনের পথনির্দেশ", onBack) {
        SectionCard {
            Text(g.consolation, fontSize = 16.sp, color = Emerald800, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("কুরআন ও হাদিস যা বলে")
            g.proofs.forEach { ProofLine(it) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("নবী করিম ﷺ ও সাহাবিদের জীবনে")
            ProofLine(g.example)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("যা করবেন")
            g.steps.forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("${Bn.num(i + 1)}.", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Text(s, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("দোয়া")
            Text(g.dua.arabic, fontFamily = AmiriQuran, fontSize = 22.sp, lineHeight = 42.sp, color = Emerald800,
                textAlign = androidx.compose.ui.text.style.TextAlign.Right, modifier = Modifier.fillMaxWidth())
            Text(g.dua.bn, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
            Spacer(Modifier.height(4.dp))
            Text("অর্থ: ${g.dua.meaning}", fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
            Text("— ${g.dua.ref}", fontSize = 12.sp, color = Muted)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("যা এড়িয়ে চলবেন")
            g.avoid.forEach { Text("✕ $it", fontSize = 15.sp, color = Color(0xFF9A3B3B), lineHeight = 23.sp) }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().background(SoftGold, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Text("কখন সাহায্য নেবেন", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A6A00))
            Text(g.seekHelp, fontSize = 14.sp, color = Ink, lineHeight = 21.sp)
        }
        g.related?.let { r ->
            TextButton(onClick = { open(r) }) { Text("অ্যাপে সম্পর্কিত পাতা ›", color = Emerald700) }
        }
        // v0.28: লম্বা স্ক্রিনশট কাজ না করলে — পুরো পাতা এক ছবিতে
        ShareShotButton("guide-${g.key}") {
            fun ss(h: String, l: List<com.istiqamah.app.core.SItem>) = com.istiqamah.app.core.SSection(h, l)
            fun si(t: String, r: String? = null, a: String? = null) = com.istiqamah.app.core.SItem(t, r, a)
            sectionsToShot("${g.emoji} ${g.title}", g.consolation, listOf(
                ss("কুরআন ও হাদিস যা বলে", g.proofs.map { si(it.text, it.ref) }),
                ss("নবী করিম ﷺ ও সাহাবিদের জীবনে", listOf(si(g.example.text, g.example.ref))),
                ss("যা করবেন", g.steps.map { si(it) }),
                ss("দোয়া", listOf(si(g.dua.bn + "\nঅর্থ: " + g.dua.meaning, g.dua.ref, g.dua.arabic))),
                ss("যা এড়িয়ে চলবেন", g.avoid.map { si(it) }),
                ss("কখন সাহায্য নেবেন", listOf(si(g.seekHelp))),
            ))
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

// ---------------------------------------------------------------------
// v0.25: তাকবিরে উলা — জামাতের প্রথম তাকবির, টানা ৪০ দিনের ধারা
// ---------------------------------------------------------------------

@Composable
fun TakbirScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    val upTo = remember { Engine.windows(ctx, today)?.let { com.istiqamah.app.core.AfterPrayer.currentPrayer(Engine.now(ctx), it) } }
    var done by remember { mutableStateOf(p.takbirDone) }
    var on by remember { mutableStateOf(p.takbirOn) }
    val tu = com.istiqamah.app.core.TakbirUla
    val streak = tu.streak(today, upTo, done)
    val pr = tu.progress(streak)

    Page("তাকবিরে উলা", "জামাতের প্রথম তাকবিরের সাথে — টানা ৪০ দিন", onBack) {
        SectionCard {
            Text(
                if (pr.reached) "আলহামদুলিল্লাহ — ৪০ দিন পূর্ণ! 🤍" else "চলমান ধারা: ${Bn.num(pr.fullDays)} দিন",
                fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Emerald800,
            )
            Text("পরপর ${Bn.num(pr.prayers)} ওয়াক্ত প্রথম তাকবিরে" + if (!pr.reached) " · লক্ষ্য ${Bn.num(tu.TARGET_PRAYERS)} ওয়াক্ত (৪০ দিন × ৫)" else "",
                fontSize = 14.sp, color = Muted)
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.LinearProgressIndicator(
                progress = { (pr.prayers.toFloat() / tu.TARGET_PRAYERS).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(10.dp), color = Emerald700, trackColor = Emerald50,
            )
            Spacer(Modifier.height(6.dp))
            Sub(if (pr.reached) "এখানে থামবেন না — এটা এখন অভ্যাস। আল্লাহ কবুল করুন।" else "আর ${Bn.num(pr.left)} ওয়াক্ত। এখন পর্যন্ত মোট ${Bn.num(tu.total(done))} বার প্রথম তাকবির পেয়েছেন (শেষ ৯০ দিনে)।")
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("আজ")
            com.istiqamah.app.core.Prayer.entries.forEach { prayer ->
                val k = tu.key(today, prayer) in done
                val future = upTo == null || prayer.ordinal > upTo.ordinal
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(prayer.bn, fontSize = 16.sp, color = if (future) Muted else Ink, modifier = Modifier.weight(1f))
                    if (k) Button(onClick = { p.markTakbir(today, prayer, false); done = p.takbirDone }, contentPadding = TightPad,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("প্রথম তাকবির ✓", maxLines = 1, softWrap = false) }
                    else OutlinedButton(onClick = { p.markTakbir(today, prayer, true); done = p.takbirDone }, enabled = !future, contentPadding = TightPad) {
                        Text(if (future) "এখনো সময় হয়নি" else "পেয়েছি", color = if (future) Muted else Emerald800, maxLines = 1, softWrap = false)
                    }
                }
            }
            Sub("জামাতে \"পড়েছি\" দিলে নামাজের পরের নোটিফিকেশনেও \"প্রথম তাকবির ✓\" বোতাম আসবে। ধারা হিসাব হয় ওয়াক্ত ধরে — একটা ওয়াক্ত ছুটলে আবার শুরু।")
            SwitchLine("নোটিফিকেশনে টিকের বোতাম", "জামাতে পড়ার পর জিজ্ঞেস করবে", on) { on = it; p.takbirOn = it }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("ফজিলত")
            tu.PROOFS.forEach { ProofLine(it) }
            Sub(tu.WEAK_NOTE)
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("কীভাবে প্রথম তাকবির ধরবেন")
            tu.TIPS.forEach { Text("• $it", fontSize = 15.sp, color = Ink, lineHeight = 23.sp, modifier = Modifier.padding(vertical = 2.dp)) }
            TextButton(onClick = { open("jamaat") }) { Text("জামাতের সময় ও আগাম ডাক ঠিক করুন ›", color = Emerald700) }
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}
