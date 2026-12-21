package com.istiqamah.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.Dhikr
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.Tabligh
import com.istiqamah.app.core.TablighSettings
import com.istiqamah.app.core.TablighTask
import com.istiqamah.app.core.Wazifa
import com.istiqamah.app.core.WazifaItem
import com.istiqamah.app.core.Wazifas
import com.istiqamah.app.engine.Engine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

// =====================================================================
// v0.20: উস্তাদের দেওয়া ওজিফা · দাওয়াত ও তাবলিগের মেহনত
// =====================================================================

@Composable
private fun TPage(title: String, subtitle: String?, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().background(Cream).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberRouteScroll()).padding(horizontal = 16.dp),
    ) {
        ScreenHeader(title, subtitle, onBack)
        content()
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun THead(t: String) = Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)

@Composable
private fun TSub(t: String) = Text(t, fontSize = 13.sp, color = Muted, lineHeight = 19.sp)

@Composable
private fun Chip(sel: Boolean, label: String, onClick: () -> Unit) = FilterChip(
    selected = sel, onClick = onClick, label = { Text(label, fontSize = 13.sp) },
    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White),
)

private val DAYS = listOf(
    DayOfWeek.SATURDAY to "শনি", DayOfWeek.SUNDAY to "রবি", DayOfWeek.MONDAY to "সোম", DayOfWeek.TUESDAY to "মঙ্গল",
    DayOfWeek.WEDNESDAY to "বুধ", DayOfWeek.THURSDAY to "বৃহঃ", DayOfWeek.FRIDAY to "শুক্র",
)

private fun dayBn(d: DayOfWeek?): String = DAYS.firstOrNull { it.first == d }?.second ?: "—"

// ---------------------------------------------------------------------
// উস্তাদের আমল
// ---------------------------------------------------------------------

@Composable
fun WazifaListScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    var v by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Wazifa?>(null) }
    val list = remember(v) { p.wazifas }

    editing?.let { w ->
        WazifaEditor(w, isNew = list.none { it.id == w.id },
            onSave = { n -> p.wazifas = if (list.any { it.id == n.id }) list.map { if (it.id == n.id) n else it } else list + n; v++; editing = null; vm.settingsChanged() },
            onDelete = { p.wazifas = list.filter { it.id != w.id }; v++; editing = null; vm.settingsChanged() },
            onBack = { editing = null })
        return
    }

    TPage("উস্তাদের দেওয়া আমল", "নিজের উস্তাদের ওজিফা", onBack) {
        SectionCard { TSub(Wazifas.NOTE) }
        Spacer(Modifier.height(12.dp))
        list.forEach { w ->
            val done = Wazifas.dayDone(today, w, p.dhikrDone)
            SectionCard(Modifier.clickable { open("wazifa:${w.id}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(w.title + if (done) "  ✓" else "", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                        if (w.from.isNotBlank()) TSub(w.from)
                        Text(w.items.joinToString(" · ") { "${Bn.num(it.count)} ${it.text}" }, fontSize = 14.sp, color = Ink, lineHeight = 21.sp)
                        if (w.times.isNotEmpty()) TSub("ডাক: " + w.times.joinToString(", ") { Bn.time(it) })
                        Wazifas.status(today, w, p.dhikrDone)?.let { Text("আজ: $it", fontSize = 13.sp, color = Emerald700) }
                    }
                    TextButton(onClick = { editing = w }, contentPadding = TightPad) { Text("বদলান", color = Emerald700, maxLines = 1) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (list.size < Wazifas.MAX) {
            Button(
                onClick = { editing = Wazifa(System.currentTimeMillis().toString(36), "", emptyList(), times = listOf(LocalTime.of(6, 30), LocalTime.of(18, 30))) },
                modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
            ) { Text("+ নতুন আমল যোগ করুন") }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { open("azkar:MORNING") }) { Text("সকালের মাসনুন আযকার ›", color = Emerald700) }
        TextButton(onClick = { open("azkar:EVENING") }) { Text("সন্ধ্যার মাসনুন আযকার ›", color = Emerald700) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WazifaEditor(start: Wazifa, isNew: Boolean, onSave: (Wazifa) -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(start.title) }
    var from by remember { mutableStateOf(start.from) }
    val items = remember { mutableStateListOf<WazifaItem>().apply { addAll(start.items) } }
    val times = remember { mutableStateListOf<LocalTime>().apply { addAll(start.times) } }
    var confirmDel by remember { mutableStateOf(false) }

    TPage(if (isNew) "নতুন আমল" else "আমল বদলান", "উস্তাদ যেমন দিয়েছেন, তেমন লিখুন", onBack) {
        OutlinedTextField(title, { title = it.take(40) }, label = { Text("নাম (যেমন: প্রথম সবক)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(from, { from = it.take(40) }, label = { Text("কার দেওয়া (ইচ্ছা হলে)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))

        SectionCard {
            THead("যিকিরগুলো — ক্রম অনুযায়ী")
            items.forEachIndexed { i, it ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    OutlinedTextField(it.text, { t -> items[i] = items[i].copy(text = t.take(80)) }, label = { Text("যিকির ${Bn.num(i + 1)}") }, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(
                        if (it.count == 0) "" else it.count.toString(),
                        { t -> items[i] = items[i].copy(count = t.filter { c -> c.isDigit() }.take(5).toIntOrNull() ?: 0) },
                        label = { Text("বার") }, singleLine = true, modifier = Modifier.width(78.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    RemoveButton { items.removeAt(i) }
                }
                // v0.26: মাঝপথে নিজের নির্দেশ — যেমন প্রতি ৩৩-এ "মুহাম্মাদুর রাসুলুল্লাহ যোগ করুন"
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)) {
                    OutlinedTextField(
                        if (it.cueEvery == 0) "" else it.cueEvery.toString(),
                        { t -> items[i] = items[i].copy(cueEvery = t.filter { c -> c.isDigit() }.take(4).toIntOrNull() ?: 0) },
                        label = { Text("প্রতি কত বারে", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.width(104.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(it.cue, { t -> items[i] = items[i].copy(cue = t.take(60)) },
                        label = { Text("মনে করাবে (ঐচ্ছিক)", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
            if (items.isNotEmpty()) TSub("যেমন: প্রতি ৩৩ বারে — \"এখন মুহাম্মাদুর রাসুলুল্লাহ যোগ করুন\"। ঘর খালি রাখলে কিছু হবে না।")
            if (items.size < Wazifas.MAX_ITEMS) {
                Text("এক ট্যাপে যোগ:", fontSize = 13.sp, color = Gold, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Wazifas.PRESETS.forEach { pr -> Chip(false, pr) { items.add(WazifaItem(pr, 100)) } }
                }
                TextButton(onClick = { items.add(WazifaItem("", 100)) }) { Text("+ নিজে লিখে যোগ", color = Emerald700) }
                if (items.isEmpty()) TextButton(onClick = { items.addAll(Wazifas.EXAMPLE) }) {
                    Text("উদাহরণ দিয়ে শুরু (২০০-২০০-১০০) ›", color = Emerald700)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            THead("কখন মনে করাবে")
            times.forEachIndexed { i, t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { pickTime(ctx, t) { n -> times[i] = n } }) { Text(Bn.time(t), color = Emerald800, fontSize = 16.sp) }
                    Spacer(Modifier.weight(1f))
                    RemoveButton { times.removeAt(i) }
                }
            }
            if (times.size < 3) TextButton(onClick = { pickTime(ctx, LocalTime.of(18, 30)) { times.add(it) } }, contentPadding = TightPad) { Text("+ সময় যোগ করুন", color = Emerald700) }
            TSub("সময় না দিলে ডাক আসবে না — শুধু অ্যাপে কাউন্টার থাকবে। আজ পূর্ণ হলে সেদিন আর ডাকবে না।")
        }
        Spacer(Modifier.height(12.dp))
        val ok = items.any { it.text.isNotBlank() && it.count > 0 }
        Button(
            onClick = { onSave(Wazifas.clean(start.copy(title = title, from = from, items = items.toList(), times = times.toList()))) },
            enabled = ok, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
        ) { Text("সংরক্ষণ") }
        if (!isNew) {
            if (!confirmDel) TextButton(onClick = { confirmDel = true }) { Text("এই আমল মুছে ফেলুন", color = Muted) }
            else Row {
                TextButton(onClick = onDelete) { Text("হ্যাঁ, মুছুন", color = Color(0xFFB3261E)) }
                TextButton(onClick = { confirmDel = false }) { Text("না", color = Emerald800) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JorCard(s: TablighSettings, today: LocalDate, set: (TablighSettings) -> Unit) {
    val ctx = LocalContext.current
    var adding by remember { mutableStateOf(false) }
    SectionCard {
        THead("📅 জোড় ও ইজতেমা")
        TSub("তিন মাসি জোড়, বিশ্ব ইজতেমা, তিন চিল্লার সাথীদের ৫ দিনের জোড় — তারিখ লিখে রাখুন। এক সপ্তাহ আগে, আগের রাতে আর রওনার দিন মনে করাবে; সেই দিনগুলোতে অফিস, গ্যাস, ব্যায়াম আর বাড়ির রুটিনের ডাক চুপ।")
        s.jors.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(e.title + (e.place.trim().takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                    TSub("${Bn.date(e.start)} ${e.from.bn} বাদ · ${Bn.num(e.days)} দিন · " + if (e.end.isBefore(today)) "শেষ হয়েছে" else Tabligh.jorCountdown(e, today))
                }
                TextButton(onClick = { set(s.copy(jors = s.jors.filter { it.id != e.id })) }, contentPadding = TightPad) { Text("মুছুন", color = Muted) }
            }
        }
        if (!adding && s.jors.size < Tabligh.MAX_JOR) TextButton(onClick = { adding = true }) { Text("+ তারিখ যোগ করুন", color = Emerald700) }
        if (adding) {
            var kind by remember { mutableStateOf(com.istiqamah.app.core.JorKind.QUARTERLY) }
            var start by remember { mutableStateOf(today.plusDays(14)) }
            var from by remember { mutableStateOf(Prayer.ASR) }
            var days by remember { mutableIntStateOf(kind.defDays) }
            var place by remember { mutableStateOf("") }
            var name by remember { mutableStateOf("") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.istiqamah.app.core.JorKind.entries.forEach { k -> Chip(kind == k, k.bn) { kind = k; days = k.defDays } }
            }
            if (kind == com.istiqamah.app.core.JorKind.OTHER) androidx.compose.material3.OutlinedTextField(
                value = name, singleLine = true, modifier = Modifier.fillMaxWidth(), onValueChange = { name = it.take(40) }, label = { Text("নাম") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("শুরু: ${Bn.date(start)}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    android.app.DatePickerDialog(ctx, { _, y, mo, da -> start = LocalDate.of(y, mo + 1, da) }, start.year, start.monthValue - 1, start.dayOfMonth).show()
                }) { Text("বদলান", color = Emerald700) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Prayer.FAJR, Prayer.ASR, Prayer.MAGHRIB).forEach { pr -> Chip(from == pr, "${pr.bn} বাদ") { from = pr } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("কত দিন: ${Bn.num(days)}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                TextButton(onClick = { days = (days - 1).coerceAtLeast(1) }) { Text("−", fontSize = 20.sp, color = Emerald700) }
                TextButton(onClick = { days = (days + 1).coerceAtMost(40) }) { Text("+", fontSize = 20.sp, color = Emerald700) }
            }
            androidx.compose.material3.OutlinedTextField(
                value = place, singleLine = true, modifier = Modifier.fillMaxWidth(), onValueChange = { place = it.take(40) },
                label = { Text("কোথায় (ঐচ্ছিক) — যেমন টঙ্গী, জেলা মারকাজ") })
            Row {
                Button(onClick = {
                    val e = com.istiqamah.app.core.JorEvent(System.currentTimeMillis().toString(36), kind, start, from, days, place.trim(), name.trim())
                    set(s.copy(jors = (s.jors + e).sortedBy { it.start }.take(Tabligh.MAX_JOR))); adding = false
                }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("রাখুন") }
                TextButton(onClick = { adding = false }) { Text("বাদ দিন", color = Muted) }
            }
        }
    }
}

@Composable
fun WazifaScreen(vm: AppVm, route: String, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    // v0.29: "id" বা "id:বেলা"
    val id = route.substringBefore(':')
    val w = remember(id) { p.wazifas.firstOrNull { it.id == id } } ?: run { LaunchedEffect(id) { onBack() }; return }
    val today = remember { Engine.today(ctx) }
    var sv by remember { mutableIntStateOf(0) }
    var session by remember(id) {
        mutableIntStateOf(route.substringAfter(':', "").toIntOrNull()?.coerceIn(0, Wazifas.sessionCount(w) - 1)
            ?: Wazifas.currentSession(today, w, java.time.LocalTime.now(), p.dhikrDone))
    }
    val names = remember(id) { Wazifas.sessionNames(w) }
    val multi = w.times.size > 1
    TPage(w.title, w.from.ifBlank { "উস্তাদের দেওয়া আমল" }, onBack) {
        if (multi) {
            // প্রতি বেলার আলাদা গোনা
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEachIndexed { j, n ->
                    val d = remember(sv) { Wazifas.sessionDone(today, w, j, p.dhikrDone) }
                    FilterChip(selected = session == j, onClick = { session = j }, label = { Text(n + if (d) " ✓" else "") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        key(session) {
            val pid = Wazifas.progId(w, session)
            val prog = remember(session) { p.wazifaProgress(today, pid) }
            val label = if (multi) "${names.getOrElse(session) { "" }}ের " else "আজকের "
            TasbihCounter(
                steps = w.steps(), doneTitle = "আলহামদুলিল্লাহ — $label${w.title} পূর্ণ ✓",
                alreadyDone = if (multi) Wazifas.sessionDone(today, w, session, p.dhikrDone) else Wazifas.doneKey(today, w.id) in p.dhikrDone,
                startStep = prog.first, startCount = prog.second,
                onProgress = { s, c -> p.setWazifaProgress(today, pid, s, c) },
                onDone = {
                    if (multi) {
                        p.markDhikr(today, "W:${w.id}#$session")
                        if (Wazifas.dayDone(today, w, p.dhikrDone)) p.markDhikr(today, "W:${w.id}")
                    } else p.markDhikr(today, "W:${w.id}")
                    sv++; vm.settingsChanged()
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            THead("পুরো আমল")
            w.items.forEachIndexed { i, it -> Text("${Bn.num(i + 1)}. ${it.text} — ${Bn.num(it.count)} বার", fontSize = 15.sp, color = Ink, modifier = Modifier.padding(vertical = 2.dp)) }
            TSub("মোট ${Bn.num(w.total)} বার। মাঝপথে বের হলে আজকের মধ্যে আবার খুললে সেখান থেকেই শুরু হবে।")
        }
        Spacer(Modifier.height(8.dp))
        TSub(Wazifas.NOTE)
        TextButton(onClick = { open("wazifa") }) { Text("সব আমল ›", color = Emerald700) }
    }
}

// ---------------------------------------------------------------------
// দাওয়াত ও তাবলিগ
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TablighScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    var v by remember { mutableIntStateOf(0) }
    val s = remember(v) { p.tabligh }
    val log = remember(v) { p.tablighLog }
    val mins = remember(v) { p.mehnatMin }
    val kdone = remember(v) { p.khurujDone }
    fun set(n: TablighSettings) { p.tabligh = n; v++; vm.settingsChanged() }
    val todayDone = log[today].orEmpty()

    TPage("দাওয়াত ও তাবলিগ", "মসজিদ আবাদের মেহনত", onBack) {
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("তাবলিগের আমল চালু", fontSize = 16.sp, color = Ink)
                    TSub("চালু করলে দৈনিক মাশওয়ারা, তালিম, গাশতের দিন আর বের হওয়ার তারিখের ডাক আসবে")
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = s.enabled, onCheckedChange = { set(s.copy(enabled = it)) }, colors = SwitchDefaults.colors(checkedTrackColor = Emerald700))
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!s.enabled) {
            SectionCard { Tabligh.PROOFS[null].orEmpty().take(3).forEach { ProofRow(it) } }
            return@TPage
        }

        // ---------- আজ ----------
        SectionCard {
            THead("আজ — ${Bn.date(today)}")
            if (Tabligh.inKhuruj(s, today)) Text("এখন আল্লাহর রাস্তায় — মহল্লার রুটিনের ডাক বন্ধ; অফিস/গ্যাসের ডাকও চুপ।", fontSize = 14.sp, color = Emerald700)
            val tasks = buildList {
                add(TablighTask.MASHWARA); add(TablighTask.TALIM_MASJID); add(TablighTask.TALIM_HOME)
                if (Tabligh.isGashtDay(s, today)) add(TablighTask.GASHT)
                if (Tabligh.isHalqaDay(s, today)) add(TablighTask.HALQA)
                add(TablighTask.MASHWARA_HOME)
            }
            tasks.forEach { t ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { p.toggleTabligh(today, t); v++ },
                ) {
                    Checkbox(t in todayDone, { p.toggleTabligh(today, t); v++ }, colors = CheckboxDefaults.colors(checkedColor = Emerald700))
                    Column(Modifier.weight(1f)) {
                        Text(t.bn + when (t) {
                            TablighTask.GASHT -> " — ${Tabligh.gashtWhere(s, today)}"
                            TablighTask.HALQA -> " — ${Tabligh.halqaWhen(s)}"
                            else -> ""
                        }, fontSize = 16.sp, color = Ink)
                        TSub(t.hint)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color(0xFFE6E0D2))
            val m = mins[today] ?: 0
            Text("দাওয়াতের মেহনত আজ", fontSize = 16.sp, color = Ink)
            Text("${Bn.num(m)} / ${Bn.num(s.mehnatTargetMin)} মিনিট", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (m >= s.mehnatTargetMin) Emerald700 else Emerald800)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(-15, 15, 30, 60).forEach { d ->
                    OutlinedButton(
                        onClick = { p.mehnatMin = mins + (today to (m + d).coerceIn(0, 900)); v++ },
                        modifier = Modifier.weight(1f), contentPadding = TightPad,
                    ) {
                        Text((if (d > 0) "+" else "−") + Bn.num(kotlin.math.abs(d)), color = Emerald800, maxLines = 1, softWrap = false)
                    }
                }
            }
            TSub("ঘরে-বাইরে, অফিসে, পরিচিতদের সাথে আল্লাহর কথা বলা, দাওয়াত দেওয়া, জিম্মাদারি — যতটুকু সময় দিলেন।")
        }
        Spacer(Modifier.height(12.dp))

        // ---------- এই সপ্তাহ ----------
        SectionCard {
            THead("শেষ ৭ দিন")
            listOf(TablighTask.MASHWARA, TablighTask.TALIM_MASJID, TablighTask.TALIM_HOME).forEach { t ->
                Text("${t.bn}: ${Bn.num(Tabligh.weekCount(log, t, today))}/৭ দিন", fontSize = 15.sp, color = Ink)
            }
            Text("এ সপ্তাহের গাশত: ${Bn.num(Tabligh.gashtPerWeek(s))}টার মধ্যে ${Bn.num(Tabligh.gashtThisWeek(log, today))}টা", fontSize = 15.sp, color = Ink)
            Text("গড় মেহনত: দিনে ${Bn.num(Tabligh.mehnatAvg(mins, today))} মিনিট", fontSize = 15.sp, color = Ink)
            Text("মাসে ৩ দিন: ${Tabligh.khurujThisMonth(s, kdone, today)}", fontSize = 15.sp, color = Emerald700)
        }
        Spacer(Modifier.height(12.dp))

        // ---------- আল্লাহর রাস্তায় বের হওয়া ----------
        SectionCard {
            THead("🕋 আল্লাহর রাস্তায় বের হওয়া")
            Text("শুরুর তারিখ: " + (s.khurujStart?.let { Bn.date(it) } ?: "ঠিক হয়নি"), fontSize = 16.sp, color = Ink)
            Row {
                TextButton(onClick = {
                    val d = s.khurujStart ?: today.plusDays(7)
                    android.app.DatePickerDialog(ctx, { _, y, mo, da -> set(s.copy(khurujStart = LocalDate.of(y, mo + 1, da))) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                }) { Text(if (s.khurujStart == null) "তারিখ বাছুন ›" else "তারিখ বদলান ›", color = Emerald700) }
                if (s.khurujStart != null) TextButton(onClick = { set(s.copy(khurujStart = null)) }) { Text("মুছুন", color = Muted) }
            }
            Text("কত দিন", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(3, 10, 40).forEach { n -> Chip(s.khurujDays == n, "${Bn.num(n)} দিন") { set(s.copy(khurujDays = n)) } }
            }
            TSub("আগের রাতে প্রস্তুতির তালিকা আর সেদিন সকালে ডাক। বের হওয়ার দিনগুলোতে অফিস, গ্যাস, ব্যায়াম আর মহল্লার রুটিনের ডাক চুপ থাকে।")
            val end = Tabligh.khurujEnd(s)
            if (s.khurujStart != null && end != null && !today.isBefore(s.khurujStart)) {
                val ym = YearMonth.from(s.khurujStart)
                if (ym !in kdone) Button(
                    onClick = { p.khurujDone = kdone + ym; v++ },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700), modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                ) { Text("বের হওয়া সম্পন্ন ✓") }
            }
            Spacer(Modifier.height(6.dp))
            Text("প্রস্তুতি", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gold)
            Tabligh.KHURUJ_PREP.forEach { Text("• $it", fontSize = 14.sp, color = Ink, lineHeight = 21.sp) }
        }
        Spacer(Modifier.height(12.dp))

        // ---------- সেটিং ----------
        SectionCard {
            THead("সাপ্তাহিক গাশত — আসর থেকে মাগরিব")
            Text("নিজের মসজিদে: ${dayBn(s.gashtOwn)}", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAYS.forEach { (d, n) -> Chip(s.gashtOwn == d, n) { set(s.copy(gashtOwn = if (s.gashtOwn == d) null else d)) } }
            }
            // v0.26: অন্য মসজিদে একাধিক দিন, প্রতিটায় মসজিদের নাম (ঐচ্ছিক)
            Text("অন্য মসজিদে (একাধিক দিন বাছা যায়)", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAYS.forEach { (d, n) ->
                    Chip(d in s.gashtOther, n) { set(s.copy(gashtOther = if (d in s.gashtOther) s.gashtOther - d else s.gashtOther + (d to ""))) }
                }
            }
            DAYS.filter { it.first in s.gashtOther }.forEach { (d, n) ->
                var name by remember(d) { mutableStateOf(s.gashtOther[d].orEmpty()) }
                androidx.compose.material3.OutlinedTextField(
                    value = name, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    onValueChange = { name = it; set(s.copy(gashtOther = s.gashtOther + (d to it))) },
                    label = { Text("$n — মসজিদের নাম (ঐচ্ছিক)") },
                )
            }
            Text("আসরের কত আগে মনে করাবে", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(10, 20, 30, 45).forEach { m -> Chip(s.gashtLeadMin == m, "${Bn.num(m)} মিনিট") { set(s.copy(gashtLeadMin = m)) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        // v0.28: সাপ্তাহিক হালকার মাশওয়ারা
        SectionCard {
            THead("সাপ্তাহিক হালকার মাশওয়ারা")
            Text("কোন দিন: ${dayBn(s.halqaDay)}", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAYS.forEach { (d, n) -> Chip(s.halqaDay == d, n) { set(s.copy(halqaDay = if (s.halqaDay == d) null else d)) } }
            }
            if (s.halqaDay != null) {
                Text("কোন নামাজের পর", fontSize = 14.sp, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Prayer.entries.forEach { pr -> Chip(s.halqaAfter == pr, pr.bn) { set(s.copy(halqaAfter = pr)) } }
                }
                var place by remember { mutableStateOf(s.halqaPlace) }
                androidx.compose.material3.OutlinedTextField(
                    value = place, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    onValueChange = { place = it; set(s.copy(halqaPlace = it)) },
                    label = { Text("কোন মসজিদে (ঐচ্ছিক) — প্রতি সপ্তাহে বদলালে এখানে ঠিক করুন") },
                )
                TSub("আগের রাতে ইশার পর ডাক: \"হালকার মাশওয়ারা কাল ${Tabligh.halqaWhen(s)}\"; সেদিন নামাজের ১০ মিনিট আগে আরেকবার।")
            }
        }
        Spacer(Modifier.height(12.dp))
        // v0.29: সাপ্তাহিক শবগুজারি
        SectionCard {
            THead("🌙 সাপ্তাহিক শবগুজারি")
            TSub("মসজিদে রাত কাটানো — সাধারণত বৃহস্পতিবার (জুমার রাত): আসর বা মাগরিব থেকে বয়ান, রাতে মসজিদে থাকা, ফজরের পর ছোট বয়ান, ইশরাক পড়ে শেষ।")
            Text("কোন দিন: ${dayBn(s.shabDay)}", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAYS.forEach { (d, n) -> Chip(s.shabDay == d, n) { set(s.copy(shabDay = if (s.shabDay == d) null else d)) } }
            }
            if (s.shabDay != null) {
                Text("কখন থেকে", fontSize = 14.sp, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Prayer.ASR, Prayer.MAGHRIB).forEach { pr -> Chip(s.shabFrom == pr, "${pr.bn} বাদ") { set(s.copy(shabFrom = pr)) } }
                }
                var place by remember { mutableStateOf(s.shabPlace) }
                androidx.compose.material3.OutlinedTextField(
                    value = place, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    onValueChange = { place = it; set(s.copy(shabPlace = it)) },
                    label = { Text("কোন মসজিদে (ঐচ্ছিক)") },
                )
                Text(Tabligh.shabWhen(s), fontSize = 14.sp, color = Emerald700, modifier = Modifier.padding(top = 6.dp))
                TSub("ডাক: সেদিন যোহরের পর মনে করানো, রওনার ৩০ মিনিট আগে, আর পরদিন সকালে \"ইশরাক পড়ে ফিরুন\"। সে রাতে বাড়ির রুটিনের ডাক (রাতের খাবার, ঘুম, ঘরে তালিম, পানি…) চুপ থাকবে।")
            }
        }
        Spacer(Modifier.height(12.dp))
        // v0.29: জোড় ও ইজতেমা
        JorCard(s, today) { set(it) }
        Spacer(Modifier.height(12.dp))
        PathTile("📣 সুন্নত তরিকায় দাওয়াত", "মুসলমান ভাইকে ও অমুসলিমকে — নবী করিম ﷺ ও সাহাবিদের পদ্ধতি, দিমাদ রা.-এর ঘটনা") { open("sunnah:dawah") }
        SectionCard {
            THead("দৈনিক কাজের ডাক")
            PrayerPick("মসজিদে মাশওয়ারা — কোন নামাজের পর", s.mashwaraAfter) { set(s.copy(mashwaraAfter = it)) }
            PrayerPick("মসজিদে তালিম — কোন নামাজের পর", s.talimMasjidAfter) { set(s.copy(talimMasjidAfter = it)) }
            Text("ঘরে তালিম: " + (s.talimHomeAt?.let { Bn.time(it) } ?: "ডাক নেই"), fontSize = 14.sp, color = Ink, modifier = Modifier.padding(top = 6.dp))
            Row {
                TextButton(onClick = { pickTime(ctx, s.talimHomeAt ?: LocalTime.of(21, 0)) { set(s.copy(talimHomeAt = it)) } }, contentPadding = TightPad) { Text("সময় বদলান", color = Emerald700) }
                if (s.talimHomeAt != null) TextButton(onClick = { set(s.copy(talimHomeAt = null)) }, contentPadding = TightPad) { Text("ডাক বন্ধ", color = Muted) }
            }
            Text("দৈনিক মেহনতের লক্ষ্য", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(150 to "আড়াই ঘণ্টা", 60 to "১ ঘণ্টা", 30 to "আধা ঘণ্টা", 15 to "কমপক্ষে কিছু সময়").forEach { (m, l) ->
                    Chip(s.mehnatTargetMin == m, l) { set(s.copy(mehnatTargetMin = m)) }
                }
            }
            TSub("নামাজের পরের ডাক জামাতের ১২ মিনিট পরে (জামাত না থাকলে ওয়াক্ত শুরুর ২৫ মিনিট পরে)।")
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            THead("দলিল")
            (Tabligh.PROOFS[null].orEmpty() + TablighTask.entries.flatMap { Tabligh.PROOFS[it].orEmpty() }).distinct().forEach { ProofRow(it) }
            Spacer(Modifier.height(4.dp))
            TSub(Tabligh.NOTE)
        }
        TextButton(onClick = { open("ilm") }) { Text("ইলম ও দাওয়াহ — যাদের দাওয়াত দিচ্ছি তাদের তালিকা ›", color = Emerald700) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrayerPick(label: String, cur: Prayer?, onPick: (Prayer?) -> Unit) {
    Text(label, fontSize = 14.sp, color = Ink, modifier = Modifier.padding(top = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Prayer.entries.forEach { pr -> Chip(cur == pr, pr.bn) { onPick(pr) } }
        Chip(cur == null, "ডাক নেই") { onPick(null) }
    }
}

@Composable
private fun ProofRow(p: Dhikr.Proof) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("“${p.text}”", fontSize = 15.sp, lineHeight = 23.sp, color = Ink)
        Text("— ${p.ref}", fontSize = 12.sp, color = Muted)
    }
}
