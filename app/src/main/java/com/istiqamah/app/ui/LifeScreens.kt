package com.istiqamah.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.HeartCare
import com.istiqamah.app.core.JihadNiyyah
import com.istiqamah.app.core.AkhirahReminder
import com.istiqamah.app.core.MedDose
import com.istiqamah.app.core.MedFood
import com.istiqamah.app.core.Medicine
import com.istiqamah.app.core.Planner
import com.istiqamah.app.core.RajabDua
import com.istiqamah.app.core.Safar
import com.istiqamah.app.core.TravelDua
import com.istiqamah.app.engine.Engine
import java.time.LocalTime

// =====================================================================
// v0.25: নিষিদ্ধ সময় · সফর · ওষুধ · অন্তরের যত্ন (আখিরাত, জিহাদের নিয়ত, রজব)
// =====================================================================

private val Soft = Color(0xFFFBF1E0)

@Composable
private fun DuaBlock(d: TravelDua, weak: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(d.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Emerald800)
        Text(d.arabic, fontFamily = AmiriQuran, fontSize = 21.sp, lineHeight = 40.sp, color = Emerald800, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
        Text(d.bn, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
        Text("অর্থ: ${d.meaning}", fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
        Text("— ${d.ref}", fontSize = 12.sp, color = if (weak) Color(0xFF9A6A00) else Muted,
            modifier = if (weak) Modifier.fillMaxWidth().background(Soft, RoundedCornerShape(8.dp)).padding(6.dp) else Modifier)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinuteChips(label: String, choices: List<Int>, value: Int, onPick: (Int) -> Unit) {
    Text(label, fontSize = 15.sp, color = Ink)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        choices.forEach { m ->
            FilterChip(selected = value == m, onClick = { onPick(m) }, label = { Text("${Bn.num(m)} মি.") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
        }
    }
}

// ---------------------------------------------------------------------
// নিষিদ্ধ সময় ও ইশরাক
// ---------------------------------------------------------------------

@Composable
fun ForbiddenScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var v by remember { mutableIntStateOf(0) }
    fun changed() { v++; vm.settingsChanged() }
    val today = remember { Engine.today(ctx) }
    val w = remember { Engine.windows(ctx, today) }
    Page("নিষিদ্ধ সময় ও ইশরাক", "যে তিন সময়ে নামাজ নয় — তিলাওয়াত ও যিকির চলে", onBack) {
        SectionCard {
            H("আজ")
            if (w == null) Sub("লোকেশন ঠিক হলে সময় দেখাবে।") else listOf("সূর্যোদয়", "ঠিক দুপুর (যাওয়াল)", "সূর্যাস্তের আগে").forEachIndexed { i, name ->
                val (a, b) = remember(v) { Planner.forbiddenSpan(i, w, p.ishraqMin, p.forbiddenMin) }
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(name, fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                    Text("${Bn.time(a.toLocalTime())} – ${Bn.time(b.toLocalTime())}", fontSize = 15.sp, color = Emerald800, fontWeight = FontWeight.SemiBold)
                }
            }
            if (w != null) Sub("ইশরাক: ${Bn.time(w.first().end.plusMinutes(remember(v) { p.ishraqMin }.toLong()).toLocalTime())} থেকে।")
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            val on = remember(v) { p.forbiddenOn }
            SwitchLine("নিষিদ্ধ সময়ের নোটিফিকেশন", "নীরবে — \"এখন নিষিদ্ধ সময়, এত মিনিট নামাজ নয়\"", on) { p.forbiddenOn = it; changed() }
            MinuteChips("যাওয়াল ও সূর্যাস্তের আগে কত মিনিট ধরে হিসাব", listOf(10, 15, 20, 25), remember(v) { p.forbiddenMin }) { p.forbiddenMin = it; changed() }
            Spacer(Modifier.height(6.dp))
            MinuteChips("ইশরাক সূর্যোদয়ের কত মিনিট পরে", listOf(15, 20, 23), remember(v) { p.ishraqMin }) { p.ishraqMin = it; changed() }
            Sub("১৫ মিনিট পরেও জায়েজ, ২৩ মিনিট পরে পড়া উত্তম — সতর্কতার জন্য।")
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("দলিল")
            ProofLine(com.istiqamah.app.core.Dhikr.Proof("তিন সময়ে নবী করিম ﷺ আমাদের নামাজ পড়তে ও মৃতদের দাফন করতে নিষেধ করতেন: সূর্য ওঠার সময় যতক্ষণ না উঁচু হয়, ঠিক দুপুরে যতক্ষণ না হেলে পড়ে, আর ডোবার সময় যতক্ষণ না ডুবে যায়।", "সহিহ মুসলিম ৮৩১ — উকবা ইবনে আমির (রা.)"))
            ProofLine(com.istiqamah.app.core.Dhikr.Proof("ফজর পড়ে সূর্য উঠে উঁচু হওয়া পর্যন্ত নামাজ থেকে বিরত থাকো — কারণ তা শয়তানের দুই শিংয়ের মাঝে ওঠে, আর তখন কাফিররা সূর্যকে সিজদা করে।", "সহিহ মুসলিম ৮৩২ — আমর ইবনে আবাসা (রা.)"))
            ProofLine(com.istiqamah.app.core.Dhikr.Proof("ফজরের পর সূর্য ওঠা পর্যন্ত আর আসরের পর সূর্য ডোবা পর্যন্ত কোনো নামাজ নেই।", "সহিহ বুখারি ৫৮৬"))
            ProofLine(com.istiqamah.app.core.Dhikr.Proof("যে ফজর জামাতে পড়ে সূর্য ওঠা পর্যন্ত বসে আল্লাহর যিকির করে, তারপর দুই রাকাত পড়ে — তার জন্য পূর্ণ হজ ও উমরার সওয়াব।", "জামে তিরমিযি ৫৮৬ — আলবানি হাসান বলেছেন, কেউ কেউ দুর্বল", weak = true))
            Sub("নিষেধ নফল নামাজের জন্য। এ সময়ে কাযা ফরজ বা জানাযা পড়া যাবে কিনা — মাযহাবভেদে মতভেদ আছে, নিজের আলেমের কাছে জেনে নিন। কুরআন তিলাওয়াত, যিকির, দরুদ, দোয়া সবসময় চলে।")
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

// ---------------------------------------------------------------------
// সফর মোড
// ---------------------------------------------------------------------

@Composable
fun TravelScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val p = vm.prefs
    var on by remember { mutableStateOf(p.travelOn) }
    Page("সফর", "মুসাফিরের জন্য আল্লাহর দেওয়া সহজতা", onBack) {
        SectionCard {
            if (on) {
                Text("🧳 আপনি সফরে আছেন", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                val since = p.travelSinceMs
                if (since > 0) Sub("শুরু: ${Bn.num(((System.currentTimeMillis() - since) / 86_400_000L).toInt())} দিন আগে। হানাফি মতে কোথাও ১৫ দিন বা বেশি থাকার নিয়ত করলে আর মুসাফির নন।")
                Sub("নামাজের নোটিফিকেশনে যোহর, আসর, ইশায় \"কসর — দুই রাকাত\" লেখা থাকবে।")
                Button(onClick = { p.travelOn = false; p.travelSinceMs = 0; on = false; vm.settingsChanged() }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("বাড়ি ফিরেছি — সফর শেষ") }
            } else {
                Text("সফরে বের হলে চালু করুন", fontSize = 16.sp, color = Ink)
                Button(onClick = { p.travelOn = true; p.travelSinceMs = System.currentTimeMillis(); on = true; vm.settingsChanged() }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("আমি সফরে আছি") }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("নামাজের নিয়ম")
            Safar.RULES.forEachIndexed { i, r -> Text("${Bn.num(i + 1)}. $r", fontSize = 15.sp, color = Ink, lineHeight = 23.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("সফরের দোয়া")
            Safar.DUAS.forEach { DuaBlock(it) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("নবী করিম ﷺ ও সাহাবিদের সফরের সুন্নত")
            Safar.SUNNAH.forEach { Text("• $it", fontSize = 15.sp, color = Ink, lineHeight = 23.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("দলিল")
            Safar.PROOFS.forEach { ProofLine(it) }
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

// ---------------------------------------------------------------------
// ওষুধ — নিজের মতো লিখে রাখা, সময়মতো মনে করানো
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var v by remember { mutableIntStateOf(0) }
    fun changed() { v++; vm.settingsChanged() }
    val on = remember(v) { p.medsOn }
    val meds = remember(v) { p.meds }
    var editing by remember { mutableStateOf<MedDose?>(null) }
    val today = remember { Engine.today(ctx) }

    Page("ওষুধের মনে করানো", "সকাল, দুপুর, সন্ধ্যা, রাত — নিজের মতো", onBack) {
        SectionCard {
            SwitchLine("ওষুধের নোটিফিকেশন", "সময় হলে জানাবে, \"খেয়েছি ✓\" চাপলে সরে যাবে", on) { p.medsOn = it; changed() }
            SwitchLine("নোটিফিকেশনে ওষুধের নাম দেখাবে", "বন্ধ করলে শুধু \"ওষুধের সময়\" — লক স্ক্রিনে সবসময় লুকানো", remember(v) { p.medsShowNames }) { p.medsShowNames = it; changed() }
            Sub("এই তালিকা শুধু এই ফোনে থাকে — কখনো ম্যাকে বা কোথাও যায় না।")
        }
        Spacer(Modifier.height(10.dp))
        val e = editing
        if (e != null) {
            MedEditor(e, onSave = { d ->
                p.meds = (meds.filter { it.id != d.id } + d).sortedBy { it.time }
                editing = null; changed()
            }, onDelete = { p.meds = meds.filter { it.id != e.id }; editing = null; changed() }, onCancel = { editing = null })
        } else {
            if (meds.isEmpty()) Sub("এখনো কোনো ওষুধ যোগ করা হয়নি।")
            Medicine.times(meds, today).forEachIndexed { slot, t ->
                val taken = Medicine.takenKey(today, slot) in remember(v) { p.medsTaken }
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("${Medicine.bela(t)} · ${Bn.time(t)}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Emerald800, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val k = Medicine.takenKey(today, slot)
                            p.medsTaken = if (taken) p.medsTaken - k else p.medsTaken + k; v++
                        }) { Text(if (taken) "আজ খেয়েছি ✓" else "খেয়েছি", color = Emerald700, maxLines = 1, softWrap = false) }
                    }
                    Medicine.at(meds, today, slot).forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("• ${d.name}" + (if (d.amount.isNotBlank()) " — ${d.amount}" else "") + (if (d.food.bn.isNotBlank()) " (${d.food.bn})" else "") +
                                (d.until?.let { " · ${Bn.date(it)} পর্যন্ত" } ?: ""), fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                            TextButton(onClick = { editing = d }) { Text("বদলান", color = Muted) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            // মেয়াদ শেষ হওয়াগুলো
            meds.filter { !it.activeOn(today) }.takeIf { it.isNotEmpty() }?.let { old ->
                Sub("মেয়াদ শেষ: " + old.joinToString(", ") { it.name })
            }
            Button(onClick = { editing = MedDose(System.currentTimeMillis().toString(36), "", "", LocalTime.of(8, 0)) }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("+ ওষুধ যোগ করুন") }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("চিকিৎসা নেওয়াও সুন্নত")
            Medicine.PROOFS.forEach { ProofLine(it) }
            TextButton(onClick = { open("guide:illness") }) { Text("অসুস্থতায় পথনির্দেশ ›", color = Emerald700) }
        }
        Sub("ওষুধ ডাক্তারের পরামর্শ অনুযায়ী — এই অ্যাপ শুধু মনে করায়।")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedEditor(start: MedDose, onSave: (MedDose) -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
    var name by remember { mutableStateOf(start.name) }
    var amount by remember { mutableStateOf(start.amount) }
    var time by remember { mutableStateOf(start.time) }
    var food by remember { mutableStateOf(start.food) }
    var days by remember { mutableIntStateOf(0) }
    val chip = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White)
    SectionCard {
        H(if (start.name.isBlank()) "নতুন ওষুধ" else "ওষুধ বদলান")
        OutlinedTextField(name, { name = it }, label = { Text("ওষুধের নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(amount, { amount = it }, label = { Text("পরিমাণ — যেমন ১টা, আধা চামচ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text("কখন", fontSize = 15.sp, color = Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Medicine.PRESETS.forEach { (label, t) -> FilterChip(selected = time == t, onClick = { time = t }, label = { Text(label) }, colors = chip) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { time = time.minusMinutes(15) }) { Text("−১৫ মি.", color = Muted) }
            Text(Bn.time(time), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Emerald800, modifier = Modifier.padding(horizontal = 8.dp))
            TextButton(onClick = { time = time.plusMinutes(15) }) { Text("+১৫ মি.", color = Muted) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MedFood.entries.forEach { f -> FilterChip(selected = food == f, onClick = { food = f }, label = { Text(f.bn.ifBlank { "যেকোনো সময়" }) }, colors = chip) }
        }
        Spacer(Modifier.height(6.dp))
        Text("কত দিন", fontSize = 15.sp, color = Ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "চলতে থাকবে", 3 to "৩ দিন", 5 to "৫ দিন", 7 to "৭ দিন", 14 to "১৪ দিন", 30 to "৩০ দিন").forEach { (d, l) ->
                FilterChip(selected = days == d, onClick = { days = d }, label = { Text(l) }, colors = chip)
            }
        }
        if (start.until != null && days == 0) Sub("এখন ${Bn.date(start.until)} পর্যন্ত — বদলাতে ওপরে বেছে নিন।")
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val until = if (days > 0) java.time.LocalDate.now().plusDays(days - 1L) else if (start.name.isNotBlank()) start.until else null
                onSave(start.copy(name = name.trim(), amount = amount.trim(), time = time, food = food, until = until))
            }, enabled = name.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("সেভ") }
            OutlinedButton(onClick = onCancel) { Text("বাতিল", color = Muted) }
            if (start.name.isNotBlank()) TextButton(onClick = onDelete) { Text("মুছুন", color = Color(0xFF9A3B3B)) }
        }
    }
}

// ---------------------------------------------------------------------
// অন্তরের যত্ন — মরিচা পরিষ্কার, আখিরাতের স্মরণ, জিহাদের নিয়ত, রজব
// ---------------------------------------------------------------------

@Composable
fun HeartScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    var done by remember { mutableStateOf(p.heartDone) }
    var v by remember { mutableIntStateOf(0) }
    Page("অন্তরের যত্ন", "মরিচা পরিষ্কার · আখিরাতের স্মরণ · খাঁটি নিয়ত", onBack) {
        SectionCard {
            H("আজকের তালিকা")
            val n = HeartCare.TASKS.count { HeartCare.key(today, it) in done }
            Sub("আজ ${Bn.num(n)}/${Bn.num(HeartCare.TASKS.size)}")
            HeartCare.TASKS.forEach { t ->
                val k = HeartCare.key(today, t) in done
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontSize = 15.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(t.why, fontSize = 12.sp, color = Muted, lineHeight = 17.sp)
                    }
                    t.route?.let { r -> TextButton(onClick = { open(r) }, contentPadding = TightPad) { Text("›", color = Emerald700, fontSize = 18.sp) } }
                    if (k) Button(onClick = { p.heartDone = p.heartDone - HeartCare.key(today, t); done = p.heartDone }, contentPadding = TightPad,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("✓") }
                    else OutlinedButton(onClick = { p.heartDone = p.heartDone + HeartCare.key(today, t); done = p.heartDone }, contentPadding = TightPad) { Text("করেছি", color = Emerald800, maxLines = 1, softWrap = false) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("অন্তরের মরিচা — দলিল")
            HeartCare.PROOFS.forEach { ProofLine(it) }
            Sub("হলুদটির সনদ দুর্বল; মূল কথা ওপরের সহিহ হাদিসগুলোতে প্রমাণিত।")
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("দুনিয়া ক্ষণস্থায়ী, আখিরাত চিরস্থায়ী")
            val r = AkhirahReminder.forWeek(today)
            ProofLine(r)
            val by = remember { p.birthYear }
            if (by > 0) {
                val age = today.year - by
                Text("আপনার বয়স প্রায় ${Bn.num(age)}। গড় আয়ু ৬০–৭০ ধরলে হাতে হয়তো ${Bn.num((65 - age).coerceAtLeast(0))} বছর — আর তারপর অনন্তকাল। প্রতিটা দিন সেই অনন্তের প্রস্তুতি।",
                    fontSize = 15.sp, color = Emerald800, lineHeight = 23.sp)
            }
            SwitchLine("সাপ্তাহিক স্মরণ", "প্রতি বৃহস্পতিবার রাতে ছোট একটা নোটিফিকেশন", remember(v) { p.akhirahWeekly }) { p.akhirahWeekly = it; v++; vm.settingsChanged() }
            TextButton(onClick = { open("asl") }) { Text("আসল ঠিকানা — আখিরাতের পাতা ›", color = Emerald700) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("কবর জিয়ারত")
            DuaBlock(AkhirahReminder.GRAVE_DUA)
            AkhirahReminder.GRAVE_ADAB.forEach { Text("• $it", fontSize = 15.sp, color = Ink, lineHeight = 23.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("অন্তরে আল্লাহর পথে সংগ্রামের নিয়ত")
            JihadNiyyah.PROOFS.forEach { ProofLine(it) }
            DuaBlock(JihadNiyyah.DUA)
            Text("আজকের ছোট সংগ্রাম: " + JihadNiyyah.DAILY[Math.floorMod(today.toEpochDay(), JihadNiyyah.DAILY.size.toLong()).toInt()],
                fontSize = 15.sp, color = Emerald700, lineHeight = 23.sp)
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().background(Soft, RoundedCornerShape(12.dp)).padding(10.dp)) {
                Text(JihadNiyyah.GUARD, fontSize = 13.sp, color = Color(0xFF7A5600), lineHeight = 20.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("রজব এলে — রমজানের প্রস্তুতি")
            DuaBlock(RajabDua.DUA, weak = true)
            SwitchLine("রজবের প্রথম তিন দিন মনে করাবে", "আসরের পর", remember(v) { p.rajabDua }) { p.rajabDua = it; v++; vm.settingsChanged() }
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

// ---------------------------------------------------------------------
// v0.26: জুমার দ্বিতীয় খুতবা — অর্থসহ
// ---------------------------------------------------------------------

@Composable
fun KhutbahScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    Page("জুমার দ্বিতীয় খুতবা", "আরবি · উচ্চারণ · অর্থ", onBack) {
        Sub(com.istiqamah.app.core.Khutbah.NOTE)
        Spacer(Modifier.height(10.dp))
        com.istiqamah.app.core.Khutbah.SECOND.forEachIndexed { i, k ->
            SectionCard {
                Text("${Bn.num(i + 1)}. ${k.title}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (k.isQuran) Gold else Emerald800)
                Text(k.arabic, fontFamily = AmiriQuran, fontSize = 21.sp, lineHeight = 40.sp, color = Emerald800, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
                Text(k.pron, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                Spacer(Modifier.height(4.dp))
                Text("অর্থ: ${k.meaning}", fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
                k.ref?.let { Text("— $it", fontSize = 12.sp, color = Muted) }
            }
            Spacer(Modifier.height(8.dp))
        }
        SectionCard {
            H("খুতবা শোনার আদব")
            com.istiqamah.app.core.Khutbah.ADAB.forEach { ProofLine(it) }
        }
        TextButton(onClick = { open("fazail") }) { Text("জুমার দিন সূরা কাহফ ›", color = Emerald700) }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

// ---------------------------------------------------------------------
// v0.26: অ্যাপে খুঁজুন
// ---------------------------------------------------------------------

@Composable
fun SearchScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val p = vm.prefs
    var q by remember { mutableStateOf("") }
    var recent by remember { mutableStateOf(p.recentSearches) }
    val found = remember(q) { com.istiqamah.app.core.AppSearch.search(q) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun go(e: com.istiqamah.app.core.SearchEntry) {
        if (q.isNotBlank()) { p.addRecentSearch(q.trim()); recent = p.recentSearches }
        open(e.route)
    }
    Page("অ্যাপে খুঁজুন", "আমল, যিকির, দোয়া, মাসআলা, পাতা", onBack) {
        OutlinedTextField(q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text("যেমন: ইশরাক, সফর, কুরসি, গাশত") })
        Spacer(Modifier.height(8.dp))
        if (q.isBlank()) {
            if (recent.isNotEmpty()) {
                Text("সম্প্রতি খুঁজেছেন", fontSize = 13.sp, color = Muted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    recent.forEach { r -> FilterChip(selected = false, onClick = { q = r }, label = { Text(r) }) }
                }
                TextButton(onClick = { p.recentSearches = emptyList(); recent = emptyList() }) { Text("মুছে দিন", color = Muted) }
            } else Sub("কী খুঁজছেন লিখুন — বাংলা বা ইংরেজিতে, বানান একটু আলাদা হলেও মিলবে।")
        } else if (found.isEmpty()) {
            Sub("কিছু মেলেনি — অন্য শব্দে লিখে দেখুন।")
        } else {
            found.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 3.dp).background(Color.White, RoundedCornerShape(12.dp))
                    .clickable { go(e) }.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title, fontSize = 15.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(e.group, fontSize = 12.sp, color = Muted)
                    }
                    Text("›", fontSize = 20.sp, color = Emerald700)
                }
            }
        }
    }
}

// ---------- v0.27: মসজিদের নিয়মে ওয়াক্তের সময় ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MosqueTimesScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var tick by remember { mutableIntStateOf(0) }
    val done = { tick++; vm.settingsChanged() }
    Page("🕌 মসজিদের সময়ের সাথে মেলান", "প্রতি ওয়াক্তে হিসাবের সময় ± মিনিট, অথবা নির্দিষ্ট ঘড়ির সময়", { vm.settingsChanged(); onBack() }) {
        @Suppress("UNUSED_VARIABLE") val t = tick
        val today = Engine.today(ctx)
        val w = Engine.windows(ctx, today)
        val loc = p.location
        com.istiqamah.app.core.Prayer.entries.forEach { pr ->
            val fixed = p.fixedStart(pr)
            val start = w?.firstOrNull { it.prayer == pr }?.start?.toLocalTime()
            val rejected = loc != null && com.istiqamah.app.core.PrayerTimesCalculator.fixedRejected(today, loc, p.prayerSettings, pr)
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pr.bn, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald800, modifier = Modifier.weight(1f))
                    start?.let { Text("আজ শুরু ${Bn.time(it)}", fontSize = 14.sp, color = Muted) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = fixed == null, onClick = { p.setFixedStart(pr, null); done() },
                        label = { Text("ডাইনামিক — হিসাব ± মিনিট") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                    FilterChip(selected = fixed != null, onClick = {
                        val cur = fixed?.let { LocalTime.of(it / 60, it % 60) } ?: start ?: LocalTime.NOON
                        pickTime(ctx, cur) { lt -> p.setFixedStart(pr, lt.hour * 60 + lt.minute); done() }
                    }, label = { Text("স্ট্যাটিক — নির্দিষ্ট সময়") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                }
                if (fixed == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("হিসাবের সময়ের সাথে", fontSize = 14.sp, color = Muted, modifier = Modifier.weight(1f))
                        TextButton(onClick = { p.setAdjust(pr, p.adjust(pr) - 1); done() }) { Text("−", fontSize = 20.sp) }
                        Text("${if (p.adjust(pr) > 0) "+" else ""}${Bn.num(p.adjust(pr))} মি.", Modifier.width(64.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { p.setAdjust(pr, p.adjust(pr) + 1); done() }) { Text("+", fontSize = 20.sp) }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("প্রতিদিন ${Bn.time(LocalTime.of(fixed / 60, fixed % 60))}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                        TextButton(onClick = { pickTime(ctx, LocalTime.of(fixed / 60, fixed % 60)) { lt -> p.setFixedStart(pr, lt.hour * 60 + lt.minute); done() } }) {
                            Text("বদলান", color = Emerald700)
                        }
                    }
                    if (rejected) Text(
                        "⚠️ আজ এই সময়টা আসল ওয়াক্ত শুরুর আগে (বা পরের ওয়াক্তে) পড়ছে, তাই হিসাবের সময় ধরা হলো — ওয়াক্তের আগে নামাজ হয় না। মসজিদের নতুন সময় দেখে বদলে নিন।",
                        fontSize = 13.sp, color = Color(0xFF8A5A00),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(
            "ডাইনামিক: সূর্যের হিসাবের সাথে প্রতিদিন নিজে থেকে সরে। স্ট্যাটিক: মসজিদের ক্যালেন্ডারের মতো একই সময় — কিন্তু আসল ওয়াক্তের আগে কখনো ডাকবে না। " +
                "রিমাইন্ডার, পুরো পর্দার ডাক, নিষিদ্ধ সময় আর ম্যাক — সব এই সময় মেনে চলে।",
            fontSize = 13.sp, color = Muted,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { open("jamaat") }) { Text("জামাতের সময় (নির্দিষ্ট / ওয়াক্তের এত মিনিট পরে) ঠিক করুন ›", color = Emerald700) }
    }
}
