package com.istiqamah.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.app.core.AfterPrayer
import com.istiqamah.app.core.AfterPrayerItem
import com.istiqamah.app.core.Akhirah
import com.istiqamah.app.core.AyahRef
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.Dhikr
import com.istiqamah.app.core.DhikrSet
import com.istiqamah.app.core.GasSlot
import com.istiqamah.app.core.MyStruggle
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.QuizQ
import com.istiqamah.app.core.QuranLessons
import com.istiqamah.app.core.StruggleCard
import com.istiqamah.app.core.StruggleGoal
import com.istiqamah.app.core.StruggleWhen
import com.istiqamah.app.core.Struggles
import com.istiqamah.app.engine.Engine
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalTime

// =====================================================================
// v0.19: "আমার পথ" — যিকির, দৈনন্দিন সহায়ক, আমার সংগ্রাম, কুরআনের পাঠ, আসল ঠিকানা
// =====================================================================

private val Hope = Color(0xFFE6F4EC)

/** ছোট পর্দায় বোতামের লেখা যেন দুই লাইনে না ভাঙে */
internal val TightPad = PaddingValues(horizontal = 8.dp, vertical = 6.dp)

/** সারির শেষে ছোট "মুছুন" বোতাম — জায়গা কম নেয় */
@Composable
internal fun RemoveButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Outlined.Close, contentDescription = "মুছুন", tint = Muted, modifier = Modifier.size(18.dp))
    }
}
private val Warn = Color(0xFFFBF1E0)

@Composable
internal fun H(t: String) = Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)

@Composable
internal fun Sub(t: String) = Text(t, fontSize = 13.sp, color = Muted, lineHeight = 19.sp)

@Composable
internal fun ProofLine(p: Dhikr.Proof) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .background(if (p.weak) Warn else Color.Transparent, RoundedCornerShape(10.dp)).padding(if (p.weak) 8.dp else 0.dp),
    ) {
        Text("“${p.text}”", fontSize = 15.sp, lineHeight = 23.sp, color = Ink)
        Text("— ${p.ref}", fontSize = 12.sp, color = if (p.weak) Color(0xFF9A6A00) else Muted)
    }
}

@Composable
internal fun SwitchLine(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = Ink)
            sub?.let { Sub(it) }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = on, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Emerald700))
    }
}

@Composable
internal fun Page(title: String, subtitle: String?, onBack: () -> Unit, content: @Composable () -> Unit) {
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

private val WEEK_BN = listOf(
    DayOfWeek.SATURDAY to "শনি", DayOfWeek.SUNDAY to "রবি", DayOfWeek.MONDAY to "সোম", DayOfWeek.TUESDAY to "মঙ্গল",
    DayOfWeek.WEDNESDAY to "বুধ", DayOfWeek.THURSDAY to "বৃহঃ", DayOfWeek.FRIDAY to "শুক্র",
)

// ---------------------------------------------------------------------
// যিকির — গুনে গুনে
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DhikrScreen(vm: AppVm, start: DhikrSet, open: (String) -> Unit, forPrayer: Prayer? = null, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val data = rememberQuran()
    val today = remember { Engine.today(ctx) }
    var set by remember { mutableStateOf(start) }
    var ticks by remember { mutableStateOf(p.dhikrDone) }
    val done = "$today|${set.name}" in ticks
    val steps = Dhikr.steps(set)
    // কাউন্টার শেষ হলে কোন নামাজের ঘরে টিক যাবে
    var target by remember {
        mutableStateOf(forPrayer ?: Engine.windows(ctx, today)?.let { AfterPrayer.currentPrayer(Engine.now(ctx), it) })
    }
    val afterPrayer = set == DhikrSet.AFTER_PRAYER_EASY || set == DhikrSet.AFTER_PRAYER_FULL || set == DhikrSet.NAR_7
    fun tick(pr: Prayer, item: AfterPrayerItem, on: Boolean) {
        p.toggleDhikr(AfterPrayer.key(today, pr, item), on)
        ticks = p.dhikrDone
        com.istiqamah.app.notify.Notifier.afterPrayerDhikr(ctx, today, pr, quiet = true, onlyIfShown = true)
    }

    Page("যিকির", "সহজ আমল — কিন্তু আমলকারী কম", onBack) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DhikrSet.entries.forEach { s ->
                FilterChip(
                    selected = s == set, onClick = { set = s }, label = { Text(s.bn, fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White),
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (afterPrayer) {
            AfterPrayerGrid(ticks, today, target, p.dhikrNar || set == DhikrSet.NAR_7, onTarget = { target = it }, onTick = ::tick)
            Spacer(Modifier.height(10.dp))
        }

        key(set, target) {
            TasbihCounter(
                steps = steps,
                doneTitle = when {
                    afterPrayer && target != null -> "আলহামদুলিল্লাহ — ${target!!.bnOf} ঘরে টিক দেওয়া হলো ✓"
                    else -> "আলহামদুলিল্লাহ — আজ ${set.bn} পূর্ণ ✓"
                },
                alreadyDone = when {
                    set == DhikrSet.NAR_7 -> target?.let { AfterPrayerItem.NAR.appliesTo(it) && AfterPrayer.key(today, it, AfterPrayerItem.NAR) in ticks } ?: done
                    afterPrayer -> target?.let { AfterPrayer.key(today, it, AfterPrayerItem.TASBIH) in ticks } ?: done
                    else -> done
                },
                onDone = {
                    p.markDhikr(today, set.name)
                    val t = target
                    if (t != null && set == DhikrSet.NAR_7 && AfterPrayerItem.NAR.appliesTo(t)) tick(t, AfterPrayerItem.NAR, true)
                    else if (t != null && afterPrayer && set != DhikrSet.NAR_7) tick(t, AfterPrayerItem.TASBIH, true)
                    ticks = p.dhikrDone
                },
            )
        }
        if (set == DhikrSet.NAR_7) Sub("ফজর বা মাগরিবের সালাম ফিরিয়ে, কারো সাথে কথা বলার আগে।")
        if (set == DhikrSet.MARKET) {
            Spacer(Modifier.height(6.dp))
            SectionCard {
                Text("অর্থ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Gold)
                Text(Dhikr.MARKET_MEANING, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                Spacer(Modifier.height(4.dp))
                Sub("বাজার, শপিং মল বা দোকানে ঢোকার সময় একবার। বাজারে মানুষ সাধারণত আল্লাহকে ভুলে থাকে — সেখানে তাঁকে স্মরণ করাই এই আমলের সৌন্দর্য।")
            }
        }
        Spacer(Modifier.height(12.dp))

        if (afterPrayer && set != DhikrSet.NAR_7 || set == DhikrSet.SLEEP) {
            Text("আয়াতুল কুরসি", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold)
            Spacer(Modifier.height(4.dp))
            AyahBlock(data, Dhikr.AYATUL_KURSI, open, p.quranScript == 0)
            val t = target
            if (afterPrayer && t != null) {
                val k = AfterPrayer.key(today, t, AfterPrayerItem.KURSI) in ticks
                OutlinedButton(onClick = { tick(t, AfterPrayerItem.KURSI, !k) }, contentPadding = TightPad, modifier = Modifier.padding(top = 6.dp)) {
                    Text(if (k) "${t.bn} — আয়াতুল কুরসি পড়েছি ✓" else "${t.bn} — আয়াতুল কুরসি পড়েছি", color = Emerald800, maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        SectionCard {
            H("দলিল")
            Dhikr.PROOFS[set].orEmpty().forEach { ProofLine(it) }
            Dhikr.weakNote(set)?.let { Sub(it) }
        }
        Spacer(Modifier.height(8.dp))
        when (set) {
            DhikrSet.AFTER_PRAYER_EASY, DhikrSet.AFTER_PRAYER_FULL ->
                TextButton(onClick = { open("azkar:AFTER_SALAH") }) { Text("নামাজের পরের পুরো আযকার ›", color = Emerald700) }
            DhikrSet.SLEEP -> TextButton(onClick = { open("azkar:SLEEP") }) { Text("ঘুমের পুরো আমল ›", color = Emerald700) }
            DhikrSet.TWO_WORDS -> TextButton(onClick = { open("azkar:MORNING") }) { Text("সকালের আযকারেও এটা আছে ›", color = Emerald700) }
            else -> Unit
        }
        Sub("সব কিছু আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

/**
 * আজকের পাঁচ ওয়াক্ত × (তাসবিহ, কুরসি, আজিরনি) — প্রতিটা ঘরে সরাসরি টিক।
 * নামাজের নামে ট্যাপ করলে কাউন্টার সেই ওয়াক্তের ঘরে টিক দেবে।
 */
@Composable
private fun AfterPrayerGrid(
    ticks: Set<String>, today: java.time.LocalDate, target: Prayer?, withNar: Boolean,
    onTarget: (Prayer) -> Unit, onTick: (Prayer, AfterPrayerItem, Boolean) -> Unit,
) {
    val cols = AfterPrayerItem.entries.filter { it != AfterPrayerItem.NAR || withNar }
    val s = AfterPrayer.summary(today, ticks)
    SectionCard {
        Text("আজ নামাজের পরে", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Emerald800)
        Sub("তাসবিহ ${Bn.num(s.tasbih)}/৫ · কুরসি ${Bn.num(s.kursi)}/৫" + if (withNar) " · আজিরনি ${Bn.num(s.nar)}/২" else "")
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(72.dp))
            cols.forEach { c ->
                Text(when (c) { AfterPrayerItem.TASBIH -> "তাসবিহ"; AfterPrayerItem.KURSI -> "কুরসি"; AfterPrayerItem.NAR -> "আজিরনি" },
                    fontSize = 12.sp, color = Muted, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
            }
        }
        Prayer.entries.forEach { pr ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (pr == target) "▸ " else "") + pr.bn, fontSize = 15.sp, maxLines = 1, softWrap = false,
                    color = if (pr == target) Emerald700 else Ink, fontWeight = if (pr == target) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.width(72.dp).clickable { onTarget(pr) }.padding(vertical = 8.dp),
                )
                cols.forEach { c ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (c.appliesTo(pr)) {
                            val on = AfterPrayer.key(today, pr, c) in ticks
                            Box(
                                Modifier.size(36.dp).background(if (on) Emerald700 else Emerald50, CircleShape).clickable { onTick(pr, c, !on) },
                                contentAlignment = Alignment.Center,
                            ) { Text(if (on) "✓" else "", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        } else Text("—", color = Muted, fontSize = 13.sp)
                    }
                }
            }
        }
        Sub("ঘরে ট্যাপ করে সরাসরি টিক দিন — গুনে পড়তে চাইলে নিচের কাউন্টার। নামাজের নামে ট্যাপ করলে কাউন্টার সেই ওয়াক্তের ঘরে টিক দেবে।")
    }
}

// ---------------------------------------------------------------------
// দৈনন্দিন সহায়ক — গ্যাস, ব্যায়ামের সময়, নামাজের পরের যিকির, জুমার দরুদ
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyHelpersScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var v by remember { mutableIntStateOf(0) }
    val gasOn = remember(v) { p.gasOn }
    val gas = remember(v) { p.gasSettings }
    val exOn = remember(v) { p.exerciseOn }
    val ex = remember(v) { p.exerciseTime }
    fun changed() { v++; vm.settingsChanged() }

    Page("দৈনন্দিন সহায়ক", "গ্যাস, ব্যায়াম, যিকিরের ডাক", onBack) {
        SectionCard {
            H("🔥 রান্নার গ্যাসের সময়")
            SwitchLine("গ্যাসের সময়সূচির ডাক", "লাইনের গ্যাস যে সময়ে আসে — আগে প্রস্তুতি, আসলে জানানো, যাওয়ার আগে সতর্কতা", gasOn) { p.gasOn = it; changed() }
            if (gasOn) {
                gas.slots.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { pickTime(ctx, s.start) { t -> p.gasSettings = gas.copy(slots = gas.slots.toMutableList().also { it[i] = s.copy(start = t) }); changed() } }, contentPadding = TightPad) {
                                Text(Bn.time(s.start), color = Emerald800, fontSize = 15.sp, maxLines = 1, softWrap = false)
                            }
                            Text("–", color = Muted)
                            TextButton(onClick = { pickTime(ctx, s.end) { t -> p.gasSettings = gas.copy(slots = gas.slots.toMutableList().also { it[i] = s.copy(end = t) }); changed() } }, contentPadding = TightPad) {
                                Text(Bn.time(s.end), color = Emerald800, fontSize = 15.sp, maxLines = 1, softWrap = false)
                            }
                        }
                        Switch(checked = s.on, onCheckedChange = { on -> p.gasSettings = gas.copy(slots = gas.slots.toMutableList().also { it[i] = s.copy(on = on) }); changed() },
                            colors = SwitchDefaults.colors(checkedTrackColor = Emerald700))
                        RemoveButton { p.gasSettings = gas.copy(slots = gas.slots.filterIndexed { j, _ -> j != i }); changed() }
                    }
                    if (!s.end.isAfter(s.start)) Sub("শেষের সময় শুরুর পরে হতে হবে (মাঝরাত পেরোলে ১১:৫৯ দিন)")
                }
                if (gas.slots.size < 9) TextButton(onClick = { p.gasSettings = gas.copy(slots = gas.slots + GasSlot(LocalTime.of(12, 0), LocalTime.of(13, 0))); changed() }) {
                    Text("+ আরেকটা সময় যোগ করুন", color = Emerald700)
                }
                Text("কত মিনিট আগে প্রস্তুতির ডাক", fontSize = 14.sp, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 15, 30).forEach { m ->
                        FilterChip(selected = gas.beforeMin == m, onClick = { p.gasSettings = gas.copy(beforeMin = m); changed() },
                            label = { Text(if (m == 0) "নয়" else "${Bn.num(m)} মি.") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                    }
                }
                Text("গ্যাস যাওয়ার কত আগে সতর্ক করবে", fontSize = 14.sp, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 10, 20, 30).forEach { m ->
                        FilterChip(selected = gas.endWarnMin == m, onClick = { p.gasSettings = gas.copy(endWarnMin = m); changed() },
                            label = { Text(if (m == 0) "নয়" else "${Bn.num(m)} মি.") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                    }
                }
                Sub("গ্যাসের সময়ের মাঝে কোনো ওয়াক্ত শুরু হলে নোটিফিকেশনে মনে করিয়ে দেবে — রান্নার ফাঁকে নামাজ আগে।")
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            H("💪 নিজের পছন্দের সময়ে ব্যায়াম")
            SwitchLine("ব্যায়ামের ডাক", "নামাজের শুরু বা জামাতের কাছাকাছি পড়লে নামাজের ৩০ মিনিট পরে সরে যাবে; শক্তির ব্যায়াম টিক দেওয়া থাকলে আসবে না", exOn) { p.exerciseOn = it; changed() }
            if (exOn) {
                TextButton(onClick = { pickTime(ctx, ex.at) { t -> p.exerciseTime = ex.copy(at = t); changed() } }) {
                    Text("সময়: ${Bn.time(ex.at)} ›", color = Emerald800, fontSize = 16.sp)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEK_BN.forEach { (d, n) ->
                        FilterChip(selected = d in ex.days, onClick = {
                            val nd = if (d in ex.days) ex.days - d else ex.days + d
                            if (nd.isNotEmpty()) { p.exerciseTime = ex.copy(days = nd); changed() }
                        }, label = { Text(n) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                    }
                }
            }
            TextButton(onClick = { open("body") }) { Text("শরীরের হক — ব্যায়ামের তালিকা ›", color = Emerald700) }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            H("🤍 যিকির")
            SwitchLine("নামাজের পর ১০-১০-১০ আর আয়াতুল কুরসি", "\"পড়েছি\" দেওয়ার পর ছোট একটা নীরব নোটিফিকেশন", p.dhikrAfterPrayer) { p.dhikrAfterPrayer = it; v++ }
            SwitchLine("ফজর ও মাগরিবের পর ৭ বার \"আজিরনি মিনান নার\"", "কথা বলার আগে — নামাজের পরের নোটিফিকেশনে আলাদা টিক (হাদিসটির সনদে মতভেদ আছে, দলিলে লেখা)", p.dhikrNar) { p.dhikrNar = it; v++ }
            SwitchLine("জুমার দিন আসরের পর দরুদ", "জামাতের ১৫ মিনিট পরে (নইলে আসরের ২৫ মিনিট পরে); ৮০ বার গোনার কাউন্টার", p.jumuahDurood) { p.jumuahDurood = it; changed() }
            Sub("ঘুমের প্রস্তুতির নোটিফিকেশনে এখন ৩৩-৩৩-৩৪ আর আয়াতুল কুরসির কাউন্টার খোলে।")
            Spacer(Modifier.height(6.dp))
            Text("কাউন্টারের সংকেত — চোখ না দেখেও টের পাবেন", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("ধাপ বা পুরো আমল শেষ হলে", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "শুধু ভাইব্রেশন", 1 to "ভাইব্রেশন + শব্দ", 2 to "কিছু না").forEach { (m, l) ->
                    FilterChip(selected = p.counterDoneSignal == m, onClick = { p.counterDoneSignal = m; v++ }, label = { Text(l, fontSize = 13.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                }
            }
            Text("মাঝের চিহ্ন — প্রতি এত বারে দুইবার টুক-টুক", fontSize = 14.sp, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.istiqamah.app.core.CounterCue.MARK_CHOICES.forEach { m ->
                    val on = m in p.counterMarks
                    FilterChip(selected = on, onClick = { p.counterMarks = if (on) p.counterMarks - m else p.counterMarks + m; v++ }, label = { Text("প্রতি ${Bn.num(m)}") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                }
            }
            SwitchLine("অর্ধেক হলে জানাও", "যিকির যত বারেরই হোক — ১০০-তে ৫০, ২০০-তে ১০০ বারে দুইবার টুক-টুক", p.counterHalf) { p.counterHalf = it; v++ }
            SwitchLine("প্রতি চাপে হালকা টিক", "প্রতিটা গোনা আঙুলে টের পাবেন", p.counterTapTick) { p.counterTapTick = it; v++ }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val tctx = LocalContext.current
                TextButton(onClick = { CounterFeel.mark(tctx, if (p.counterDoneSignal == 2) 0 else p.counterDoneSignal) }) { Text("🔔 মাঝের সংকেত পরীক্ষা", color = Emerald700) }
                TextButton(onClick = { CounterFeel.done(tctx, if (p.counterDoneSignal == 2) 0 else p.counterDoneSignal, all = true) }) { Text("✅ শেষের সংকেত পরীক্ষা", color = Emerald700) }
            }
            Sub("কিছু টের না পেলে: ফোনের ভাইব্রেশন চালু আছে কি না, আর শব্দের জন্য মিডিয়া ভলিউম বাড়ানো কি না দেখুন। মসজিদে থাকলে \"শুধু ভাইব্রেশন\" রাখুন। উস্তাদের আমলে প্রতিটা যিকিরে আলাদা নির্দেশও দেওয়া যায় — আমল বদলানোর পাতায়।")
            Spacer(Modifier.height(6.dp))
            Text("সকাল-সন্ধ্যার আযকার", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            SwitchLine("সব আযকার প্রতিদিন", "বন্ধ থাকলে: মূল ৭–৮টা প্রতিদিন, বাকিগুলো থেকে দিনে ৩টা করে ঘুরে আসে — অল্প হলেও নিয়মিত", p.azkarAllDaily) { p.azkarAllDaily = it; changed() }
            SwitchLine("১০০ বার — দুটি বাক্য একসাথে", "\"সুবহানাল্লাহি ওয়া বিহামদিহি, সুবহানাল্লাহিল আযিম\" — এক পাঠে বুখারির শেষ হাদিস আর মুসলিম ২৬৯২ দুটোই। বন্ধ করলে শুধু প্রথম অংশ।", p.azkarCombined) { p.azkarCombined = it; changed() }
            TextButton(onClick = { open("dhikr:AFTER_PRAYER_EASY") }) { Text("যিকিরের কাউন্টার খুলুন ›", color = Emerald700) }
        }
    }
}

// ---------------------------------------------------------------------
// আমার সংগ্রাম — পিন দিয়ে খোলা, কখনো সিঙ্ক নয়
// ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StruggleScreen(vm: AppVm, requestUnlock: (() -> Unit) -> Unit, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    var v by remember { mutableIntStateOf(0) }
    var openId by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }

    if (!vm.privateUnlocked) {
        Page("আমার সংগ্রাম", "শুধু আপনার আর আল্লাহর মাঝে", onBack) {
            SectionCard {
                Text("এই অংশটা তালাবদ্ধ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                Sub("এখানে লেখা সবকিছু শুধু এই ফোনে, এনক্রিপ্ট করে রাখা — কোনো ম্যাক বা সার্ভারে যায় না, নোটিফিকেশনেও নাম থাকে না।")
                Spacer(Modifier.height(8.dp))
                Button(onClick = { requestUnlock { v++ } }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("আনলক করুন") }
            }
        }
        return
    }
    val list = remember(v) { p.struggles }
    fun save(l: List<MyStruggle>) { p.struggles = l; v++; vm.settingsChanged() }

    when {
        adding -> StruggleAdd(onCancel = { adding = false }) { m -> save(list + m); adding = false; openId = m.id }
        openId != null -> {
            val m = list.firstOrNull { it.id == openId }
            if (m == null) { openId = null; return }
            StruggleDetail(m, today, open,
                onChange = { n -> save(list.map { if (it.id == n.id) n else it }) },
                onDelete = { save(list.filter { it.id != m.id }); openId = null },
                onBack = { openId = null })
        }
        else -> Page("আমার সংগ্রাম", "নিজের সাথে লড়াই, আল্লাহর জন্য", onBack) {
            SectionCard {
                ProofLine(Struggles.LEAVE_FOR_ALLAH)
                Sub("যারা আমার পথে চেষ্টা করে, আমি তাদের অবশ্যই আমার পথ দেখাব (সূরা আনকাবুত ২৯:৬৯)।")
            }
            Spacer(Modifier.height(12.dp))
            if (list.isEmpty()) {
                SectionCard {
                    Text("যে অভ্যাসটা ছাড়তে চান, সেটা বেছে নিন বা নিজের ভাষায় লিখুন — কয়েকটা প্রশ্নের উত্তর ধরে পথ সাজিয়ে দেব।", fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                }
            }
            list.forEach { m ->
                val card = Struggles.card(m.key)
                SectionCard(Modifier.clickable { openId = m.id }) {
                    Text(m.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                    val streak = Struggles.streak(m.log, today)
                    Sub("সপ্তাহ ${Bn.num(Struggles.week(m.since, today))}/৪ · এ সপ্তাহে ${Bn.num(Struggles.keptThisWeek(m.log, today))}/৭ দিন" +
                        (if (streak >= 2) " · টানা ${Bn.num(streak)} দিন" else "") + (if (card == null) " · নিজের লেখা" else ""))
                    when (m.log[today]) {
                        true -> Text("আজ: পেরেছি ✓", fontSize = 14.sp, color = Emerald700)
                        false -> Text("আজ: পড়ে গিয়েছিলাম — তাওবার দরজা খোলা", fontSize = 14.sp, color = Color(0xFF9A6A00))
                        null -> Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { save(list.map { if (it.id == m.id) it.copy(log = it.log + (today to true)) else it }) }, modifier = Modifier.weight(1f), contentPadding = TightPad) {
                                Text("আজ পেরেছি", color = Emerald800, maxLines = 1)
                            }
                            OutlinedButton(onClick = { save(list.map { if (it.id == m.id) it.copy(log = it.log + (today to false)) else it }); openId = m.id }, modifier = Modifier.weight(1f), contentPadding = TightPad) {
                                Text("পড়ে গেছি", color = Muted, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) {
                Text("+ নতুন সংগ্রাম")
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                val night = p.struggleNightAt
                SwitchLine("রাতের খোঁজ", "নাম ছাড়া একটা ছোট প্রশ্ন: \"আজকের দিনটা কেমন গেল?\"" + (night?.let { " · ${Bn.time(it)}" } ?: ""), night != null) { on ->
                    p.struggleNightAt = if (on) LocalTime.of(22, 15) else null; v++; vm.settingsChanged()
                }
                night?.let { n -> TextButton(onClick = { pickTime(ctx, n) { t -> p.struggleNightAt = t; v++; vm.settingsChanged() } }) { Text("সময় বদলান ›", color = Emerald700) } }
                Sub("কেউ নোটিফিকেশন দেখলেও কিছু বুঝবে না — খুলতে পিন লাগে। কখনো কোনো ম্যাকে সিঙ্ক হয় না।")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StruggleAdd(onCancel: () -> Unit, onSave: (MyStruggle) -> Unit) {
    val ctx = LocalContext.current
    val today = remember { Engine.today(ctx) }
    var text by remember { mutableStateOf("") }
    var card by remember { mutableStateOf<StruggleCard?>(null) }
    var custom by remember { mutableStateOf(false) }
    val whenAt = remember { mutableStateListOf<StruggleWhen>() }
    var goal by remember { mutableStateOf(StruggleGoal.QUIT) }
    var trig by remember { mutableStateOf<LocalTime?>(null) }
    val matches = Struggles.match(text)

    Page("নতুন সংগ্রাম", "যা লিখবেন শুধু এই ফোনে থাকবে", onCancel) {
        if (card == null && !custom) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(80) }, label = { Text("নিজের ভাষায় লিখুন (ইচ্ছা হলে)") },
                placeholder = { Text("যেমন: রাতে ফোনে নাটক দেখি") }, modifier = Modifier.fillMaxWidth(),
            )
            if (matches.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("কাছাকাছি পথ:", fontSize = 14.sp, color = Gold, fontWeight = FontWeight.SemiBold)
                matches.take(3).forEach { c -> TextButton(onClick = { card = c }) { Text("${c.title} ›", color = Emerald800) } }
            }
            if (text.isNotBlank()) TextButton(onClick = { custom = true }) { Text("নিজের লেখা হিসেবেই রাখি ›", color = Emerald700) }
            Spacer(Modifier.height(8.dp))
            Text("অথবা তালিকা থেকে:", fontSize = 14.sp, color = Gold, fontWeight = FontWeight.SemiBold)
            Struggles.CARDS.forEach { c ->
                Text(c.title, fontSize = 16.sp, color = Ink, modifier = Modifier.fillMaxWidth().clickable { card = c }.padding(vertical = 10.dp))
                HorizontalDivider(color = Color(0xFFE6E0D2))
            }
            return@Page
        }
        SectionCard {
            Text(card?.title ?: text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            if (card != null && text.isNotBlank()) Sub("নিজের লেখা নাম: $text")
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("কখন বেশি হয়?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StruggleWhen.entries.forEach { w ->
                    FilterChip(selected = w in whenAt, onClick = { if (w in whenAt) whenAt.remove(w) else whenAt.add(w) }, label = { Text(w.bn) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("লক্ষ্য", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            StruggleGoal.entries.forEach { g ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { goal = g }) {
                    RadioButton(selected = goal == g, onClick = { goal = g }, colors = RadioButtonDefaults.colors(selectedColor = Emerald700))
                    Text(g.bn, fontSize = 15.sp, color = Ink)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("ঝুঁকির সময়ে মনে করাব? (নাম ছাড়া)", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { pickTime(ctx, trig ?: LocalTime.of(21, 30)) { trig = it } }) {
                    Text(trig?.let { "সময়: ${Bn.time(it)} ›" } ?: "সময় বেছে নিন ›", color = Emerald800)
                }
                if (trig != null) TextButton(onClick = { trig = null }) { Text("দরকার নেই", color = Muted) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                onSave(MyStruggle(
                    id = System.currentTimeMillis().toString(36), key = card?.key,
                    name = (text.takeIf { it.isNotBlank() } ?: card?.title ?: "আমার সংগ্রাম").take(80),
                    since = today, whenAt = whenAt.toSet(), goal = goal, triggerAt = trig,
                ))
            },
            modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
        ) { Text("বিসমিল্লাহ — শুরু করি") }
        TextButton(onClick = { card = null; custom = false }) { Text("‹ আবার বাছাই", color = Muted) }
    }
}

@Composable
internal fun StruggleDetail(
    m: MyStruggle, today: java.time.LocalDate, open: (String) -> Unit,
    onChange: (MyStruggle) -> Unit, onDelete: () -> Unit, onBack: () -> Unit,
) {
    val card = Struggles.card(m.key)
    val week = Struggles.week(m.since, today)
    var plan by remember(m.id) { mutableStateOf(m.myPlan) }
    var pause by remember { mutableIntStateOf(0) }
    var confirmDel by remember { mutableStateOf(false) }
    LaunchedEffect(pause) { if (pause > 0) { delay(1000); pause-- } }

    Page(m.name, "সপ্তাহ ${Bn.num(week)}/৪ · ${m.goal.bn}", onBack) {
        // আজ
        SectionCard {
            Text("আজ", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = m.log[today] == true, onClick = { onChange(m.copy(log = m.log + (today to true))) }, label = { Text("পেরেছি") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                FilterChip(selected = m.log[today] == false, onClick = { onChange(m.copy(log = m.log + (today to false))) }, label = { Text("পড়ে গিয়েছিলাম") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF9A6A00), selectedLabelColor = Color.White))
            }
            Sub("টানা ${Bn.num(Struggles.streak(m.log, today))} দিন · এ সপ্তাহে ${Bn.num(Struggles.keptThisWeek(m.log, today))}/৭")
        }
        if (m.log[today] == false) {
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().background(Hope, RoundedCornerShape(16.dp)).padding(14.dp)) {
                Text("পড়ে গেলে আবার ওঠা — এটাই মুজাহাদা", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Emerald700)
                Struggles.TAWBAH.forEach { ProofLine(it) }
                Text("এখনই: ওযু, দুই রাকাত, আন্তরিক তাওবা — \"আস্তাগফিরুল্লাহা ওয়া আতুবু ইলাইহ\"। তারপর আজকের পরিকল্পনাটা আবার পড়ুন। একটা ভুলে সব চেষ্টা নষ্ট হয় না।", fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
            }
        }
        Spacer(Modifier.height(12.dp))

        if (m.key == "anger") {
            SectionCard {
                if (pause > 0) {
                    Text("أَعُوذُ بِاللَّهِ مِنَ الشَّيْطَانِ الرَّجِيمِ", fontFamily = AmiriQuran, fontSize = 26.sp, color = Emerald800, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text("চুপ থাকুন · বসে পড়ুন · ধীরে শ্বাস নিন — ${Bn.num(pause)}", fontSize = 16.sp, color = Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else {
                    Button(onClick = { pause = 60 }, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E))) {
                        Text("✋ থামুন — ৬০ সেকেন্ড", fontSize = 18.sp)
                    }
                    Sub("রাগ উঠলেই চাপুন: আউযুবিল্লাহ, চুপ, বসে পড়া (বুখারি ৩২৮২, আবু দাউদ ৪৭৮২)।")
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (card != null) {
            SectionCard {
                H("কেন ছাড়ব")
                card.proofs.forEach { ProofLine(it) }
                Spacer(Modifier.height(4.dp))
                Text("দুনিয়ার ক্ষতি: ${card.worldly}", fontSize = 14.sp, color = Ink, lineHeight = 21.sp)
                ProofLine(Struggles.LEAVE_FOR_ALLAH)
            }
            Spacer(Modifier.height(12.dp))
        }

        SectionCard {
            H("চার সপ্তাহের পথ")
            (card?.steps ?: Struggles.GENERIC_STEPS).forEach { s ->
                val now = s.week == week
                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(if (now) Emerald50 else Color.Transparent, RoundedCornerShape(10.dp)).padding(if (now) 8.dp else 0.dp)) {
                    Text("সপ্তাহ ${Bn.num(s.week)}" + if (now) " — এখন" else "", fontSize = 13.sp, color = if (now) Emerald700 else Muted, fontWeight = FontWeight.SemiBold)
                    Text(s.text, fontSize = 15.sp, color = Ink, lineHeight = 22.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            H("যদি… তাহলে…")
            card?.let { c -> Struggles.plansFor(c, m.whenAt).forEach { Text("• $it", fontSize = 15.sp, color = Ink, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 2.dp)) } }
            OutlinedTextField(
                value = plan, onValueChange = { plan = it.take(500) }, label = { Text("নিজের পরিকল্পনা") },
                placeholder = { Text("যদি … হয়, তাহলে আমি …") }, modifier = Modifier.fillMaxWidth(),
            )
            if (plan != m.myPlan) TextButton(onClick = { onChange(m.copy(myPlan = plan)) }) { Text("সংরক্ষণ", color = Emerald700) }
            card?.replace?.takeIf { it.isNotEmpty() }?.let { r -> Sub("বদলে যা করা যায়: " + r.joinToString(" · ")) }
        }
        Spacer(Modifier.height(12.dp))

        card?.dua?.let { d -> SectionCard { Text("দোয়া", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold); Text(d, fontSize = 15.sp, color = Ink, lineHeight = 22.sp) }; Spacer(Modifier.height(12.dp)) }
        if (card?.dua == null) {
            SectionCard {
                Text("দোয়া", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold)
                Text("ইয়া মুকাল্লিবাল কুলুব, সাব্বিত কালবি আলা দীনিক — হে অন্তর পরিবর্তনকারী, আমার অন্তর তোমার দ্বীনের ওপর অটল রাখো। (জামে তিরমিযি ২১৪০)", fontSize = 15.sp, color = Ink, lineHeight = 22.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
        card?.note?.let { Sub("নোট: $it"); Spacer(Modifier.height(6.dp)) }
        card?.proNote?.let { Column(Modifier.fillMaxWidth().background(Warn, RoundedCornerShape(12.dp)).padding(12.dp)) { Text(it, fontSize = 14.sp, color = Ink) } ; Spacer(Modifier.height(8.dp)) }
        card?.related?.let { r -> TextButton(onClick = { open(r) }) { Text("সংশ্লিষ্ট পাঠ ›", color = Emerald700) } }

        SectionCard {
            Text("ঝুঁকির সময়ের ডাক: " + (m.triggerAt?.let { Bn.time(it) } ?: "নেই"), fontSize = 15.sp, color = Ink)
            val ctx = LocalContext.current
            Row {
                TextButton(onClick = { pickTime(ctx, m.triggerAt ?: LocalTime.of(21, 30)) { t -> onChange(m.copy(triggerAt = t)) } }, contentPadding = TightPad) { Text(if (m.triggerAt == null) "সময় দিন" else "বদলান", color = Emerald700) }
                if (m.triggerAt != null) TextButton(onClick = { onChange(m.copy(triggerAt = null)) }, contentPadding = TightPad) { Text("বন্ধ করুন", color = Muted) }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!confirmDel) TextButton(onClick = { confirmDel = true }) { Text("এই সংগ্রাম মুছে ফেলুন", color = Muted) }
        else Row {
            TextButton(onClick = onDelete) { Text("হ্যাঁ, মুছুন", color = Color(0xFFB3261E)) }
            TextButton(onClick = { confirmDel = false }) { Text("না", color = Emerald800) }
        }
        Sub("দলিলগুলো আলেমের রিভিউয়ের অপেক্ষায়। মন বেশি খারাপ থাকলে বিশ্বস্ত কারও সাথে কথা বলুন।")
    }
}

// ---------------------------------------------------------------------
// কুরআনের পাঠ
// ---------------------------------------------------------------------

@Composable
fun QuranLessonsScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    val since = remember { p.qLessonSince ?: today.also { p.qLessonSince = it } }
    val week = QuranLessons.forWeek(since, today)
    val done = p.qLessonsDone
    Page("কুরআনের পাঠ", "প্রতি সপ্তাহে একটা অংশ", onBack) {
        SectionCard(Modifier.clickable { open("qlesson:${week.key}") }) {
            Text("এই সপ্তাহের পাঠ", fontSize = 13.sp, color = Gold, fontWeight = FontWeight.SemiBold)
            Text(week.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Sub(week.intro)
        }
        Spacer(Modifier.height(12.dp))
        QuranLessons.LESSONS.forEach { l ->
            Row(Modifier.fillMaxWidth().clickable { open("qlesson:${l.key}") }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${Bn.num(l.no)}.", fontSize = 15.sp, color = Muted, modifier = Modifier.padding(end = 8.dp))
                Text(l.title, fontSize = 16.sp, color = Ink, modifier = Modifier.weight(1f))
                if (l.key in done) Text("✓", color = Emerald700, fontSize = 16.sp)
            }
            HorizontalDivider(color = Color(0xFFE6E0D2))
        }
        Spacer(Modifier.height(8.dp))
        Sub(QuranLessons.SOURCE)
    }
}

@Composable
fun QuranLessonScreen(vm: AppVm, key: String, open: (String) -> Unit, onBack: () -> Unit) {
    val l = QuranLessons.lesson(key) ?: run { LaunchedEffect(key) { onBack() }; return }
    val p = vm.prefs
    val data = rememberQuran()
    var v by remember { mutableIntStateOf(0) }
    Page("পাঠ ${Bn.num(l.no)}", l.title, onBack) {
        SectionCard { Text(l.intro, fontSize = 16.sp, color = Ink, lineHeight = 25.sp) }
        Spacer(Modifier.height(12.dp))
        l.ayat.forEach { r -> AyahBlock(data, r, open, p.quranScript == 0); Spacer(Modifier.height(8.dp)) }
        SectionCard {
            H("মূল শিক্ষা")
            l.takeaways.forEach { Text("• $it", fontSize = 15.sp, lineHeight = 23.sp, color = Ink, modifier = Modifier.padding(vertical = 3.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("এই সপ্তাহের কাজ", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold)
            Text(l.action, fontSize = 16.sp, lineHeight = 24.sp, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text("ভাবুন", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold)
            Text(l.reflect, fontSize = 16.sp, lineHeight = 24.sp, color = Ink)
        }
        Spacer(Modifier.height(12.dp))
        QuizSection(l.quiz, key) { ok ->
            if (ok && l.key !in p.qLessonsDone) { p.qLessonsDone = p.qLessonsDone + l.key; v++ }
        }
        val doneNow = remember(v) { p.qLessonsDone }
        QuranLessons.next(doneNow)?.takeIf { it.key != l.key }?.let { n ->
            TextButton(onClick = { open("qlesson:${n.key}") }) { Text("পরের পাঠ: ${n.title} ›", color = Emerald700) }
        }
        Sub(QuranLessons.SOURCE)
    }
}

@Composable
private fun QuizSection(quiz: List<QuizQ>, key: String, onResult: (Boolean) -> Unit) {
    val picks = remember(key) { mutableStateListOf<Int?>().apply { repeat(quiz.size) { add(null) } } }
    var checked by remember(key) { mutableStateOf(false) }
    Text("ছোট কুইজ", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold, modifier = Modifier.padding(bottom = 6.dp))
    quiz.forEachIndexed { qi, q ->
        SectionCard {
            Text("${Bn.num(qi + 1)}. ${q.q}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            q.options.forEachIndexed { oi, o ->
                val right = checked && oi == q.answer
                val wrong = checked && picks[qi] == oi && oi != q.answer
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !checked) { picks[qi] = oi }.padding(vertical = 2.dp)
                        .background(if (right) Hope else if (wrong) Warn else Color.Transparent, RoundedCornerShape(8.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = picks[qi] == oi, onClick = { if (!checked) picks[qi] = oi }, colors = RadioButtonDefaults.colors(selectedColor = Emerald700))
                    Text(o + if (right) "  ✓" else if (wrong) "  ✗" else "", fontSize = 15.sp, color = Ink)
                }
            }
            if (checked) Text(q.why, fontSize = 14.sp, lineHeight = 21.sp, color = Emerald700, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
    }
    if (!checked) {
        Button(
            onClick = { checked = true; onResult(quiz.indices.all { picks[it] == quiz[it].answer }) },
            enabled = picks.all { it != null }, modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
        ) { Text("উত্তর মিলিয়ে দেখুন") }
    } else if (quiz.indices.all { picks[it] == quiz[it].answer }) {
        Text("আলহামদুলিল্লাহ — পাঠ সম্পূর্ণ ✓", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald700)
    } else {
        OutlinedButton(onClick = { for (i in picks.indices) picks[i] = null; checked = false }) { Text("আবার চেষ্টা", color = Emerald800) }
    }
    Spacer(Modifier.height(8.dp))
}

// ---------------------------------------------------------------------
// আমার আসল ঠিকানা — দুনিয়া বনাম আখিরাত
// ---------------------------------------------------------------------

@Composable
fun AslThikanaScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val data = rememberQuran()
    val today = remember { Engine.today(ctx) }
    var year by remember { mutableStateOf(p.birthYear.takeIf { it > 0 }?.toString() ?: "") }
    val life = year.toIntOrNull()?.let { Akhirah.lifespan(it, today) }
    Page("আমার আসল ঠিকানা", "দুনিয়া পথ, আখিরাত গন্তব্য", onBack) {
        SectionCard {
            Text("আমার উম্মতের আয়ু ষাট থেকে সত্তরের মাঝে, খুব কম মানুষই তা পেরোয়।", fontSize = 16.sp, color = Ink, lineHeight = 24.sp)
            Sub("— ${Akhirah.LIFESPAN_REF}")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = year, onValueChange = { s -> year = s.filter { it.isDigit() }.take(4); year.toIntOrNull()?.takeIf { it in 1900..today.year }?.let { p.birthYear = it } },
                label = { Text("জন্মসাল (শুধু এই ফোনে থাকে)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            life?.let { l ->
                Spacer(Modifier.height(8.dp))
                Text("বয়স ${Bn.num(l.age)}।" + if (l.to60 > 0) " ষাট পর্যন্ত আর প্রায় ${Bn.num(l.to60)} বছর — মোটামুটি ${Bn.num(l.fridaysTo60)}টা জুমা।" else " আল্লাহ যে সময় দিয়েছেন তার প্রতিটি দিন এখন উপহার।",
                    fontSize = 16.sp, color = Emerald800, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
                Sub("এটা ভবিষ্যদ্বাণী নয় — মৃত্যুর সময় শুধু আল্লাহ জানেন। এটা শুধু মনে করানো: সময় সীমিত, আখিরাত চিরস্থায়ী।")
            }
        }
        Spacer(Modifier.height(12.dp))
        Akhirah.DUNYA.forEach { c ->
            SectionCard {
                Text(c.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                c.ayah?.let { Spacer(Modifier.height(6.dp)); AyahBlock(data, it, open, p.quranScript == 0, Warn) }
                Spacer(Modifier.height(6.dp))
                Text(c.reflection, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                c.hadith?.let { Spacer(Modifier.height(6.dp)); HadithBlock(it, Hope) }
                Spacer(Modifier.height(6.dp))
                Text(c.hope, fontSize = 15.sp, color = Emerald700, lineHeight = 23.sp)
                c.hopeAyah?.let { Spacer(Modifier.height(6.dp)); AyahBlock(data, it, open, p.quranScript == 0, Hope) }
                Spacer(Modifier.height(6.dp))
                Text("আজকের কাজ: ${c.action}", fontSize = 14.sp, color = Gold, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
        }
        SectionCard {
            Text("সপ্তাহে একবার", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Gold)
            Text("সাপ্তাহিক হিসাবের দিনে মৃত্যুর কথা একবার স্মরণ করুন — \"স্বাদ ভঙ্গকারী মৃত্যুকে বেশি বেশি স্মরণ করো\" (জামে তিরমিযি ২৩০৭) — তারপর আগামী সপ্তাহের একটা আখিরাতের লক্ষ্য ঠিক করুন।", fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
            TextButton(onClick = { open("muhasaba") }) { Text("মুহাসাবা ›", color = Emerald700) }
        }
        TextButton(onClick = { open("akhirah") }) { Text("আখিরাত কার্ড ›", color = Emerald700) }
    }
}

@Composable
internal fun PathTile(title: String, sub: String, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Emerald800)
        Sub(sub)
    }
    Spacer(Modifier.height(10.dp))
}

// ---------------------------------------------------------------------
// আমার পথ — এক জায়গায় সব
// ---------------------------------------------------------------------

@Composable
fun PathHubScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.prefs
    val today = remember { Engine.today(ctx) }
    val since = remember { p.qLessonSince ?: today.also { p.qLessonSince = it } }
    val lesson = QuranLessons.forWeek(since, today)
    val dhikr = p.dhikrDone
    val n = p.struggleCount
    val dunya = Akhirah.DUNYA[(today.toEpochDay() % Akhirah.DUNYA.size).toInt()]

    val Tile: @Composable (String, String, String) -> Unit = { title, sub, route -> PathTile(title, sub) { open(route) } }

    Page("আমার পথ", "অল্প হলেও নিয়মিত", onBack) {
        Tile("🔍 অ্যাপে খুঁজুন", "যেকোনো আমল, যিকির, দোয়া বা পাতার নাম লিখে সরাসরি যান", "search")
        Tile("📖 এই সপ্তাহের কুরআনের পাঠ", lesson.title + if (lesson.key in p.qLessonsDone) " ✓" else "", "qlesson:${lesson.key}")
        val ap = AfterPrayer.summary(today, dhikr)
        Tile(
            "🤍 আজকের যিকির",
            "নামাজের পর: তাসবিহ ${Bn.num(ap.tasbih)}/৫ · কুরসি ${Bn.num(ap.kursi)}/৫" + (if (p.dhikrNar) " · আজিরনি ${Bn.num(ap.nar)}/২" else "") + "\n" +
                listOf("ঘুমের আগে" to "$today|SLEEP").joinToString(" · ") { (t, k) -> t + if (k in dhikr) " ✓" else "" } +
                (if (today.dayOfWeek == DayOfWeek.FRIDAY) " · আসরের পর দরুদ" + if ("$today|DUROOD_80" in dhikr) " ✓" else "" else "") +
                " · বাজারের দোয়া · দুটি প্রিয় বাক্য",
            "dhikr:AFTER_PRAYER_EASY",
        )
        val sf = com.istiqamah.app.core.SurahFazail.ALL.count { com.istiqamah.app.core.SurahFazail.key(today, it) in dhikr }
        val tuStreak = com.istiqamah.app.core.TakbirUla.streak(today, Engine.windows(ctx, today)?.let { AfterPrayer.currentPrayer(Engine.now(ctx), it) }, p.takbirDone)
        Tile("🕌 তাকবিরে উলা — ৪০ দিন", if (tuStreak == 0) "জামাতের প্রথম তাকবির — দুটি মুক্তির ফজিলত" else "চলমান ধারা ${Bn.num(tuStreak / 5)} দিন · ${Bn.num(tuStreak)}/২০০ ওয়াক্ত", "takbir")
        Tile("🕌 জুমার দ্বিতীয় খুতবা", "আরবি, উচ্চারণ ও অর্থ — খুতবা বুঝে শুনুন", "khutbah")
        Tile("🌿 সুন্নতের পথ", "প্রতিদিনের আদব, সীরাত ও সাহাবি, আযানের জবাব, ইস্তিখারা, হালাল লেনদেন…", "sunnah")
        Tile("🌙 সূরার ফজিলত", (if (today.dayOfWeek == DayOfWeek.FRIDAY) "আজ জুমা — সূরা কাহফ · " else "") + "বাকারার শেষ দুই আয়াত, কাহফের ১০ আয়াত" + if (sf > 0) " · আজ ${Bn.num(sf)}টি ✓" else "", "fazail")
        Tile("🫀 অন্তরের যত্ন", "মরিচা পরিষ্কারের দৈনিক তালিকা · আখিরাতের স্মরণ · কবর জিয়ারত · খাঁটি নিয়ত", "heart")
        Tile("🧳 সফর", if (p.travelOn) "সফরে আছেন — কসর চালু" else "কসরের নিয়ম, সফরের দোয়া, সুন্নত আমল", "travel")
        Tile("💊 ওষুধের মনে করানো", if (p.medsOn) "চালু · ${Bn.num(p.meds.size)}টা ওষুধ" else "সকাল-দুপুর-সন্ধ্যা-রাত — নিজে চালু করলে", "meds")
        Tile("⏳ নিষিদ্ধ সময় ও ইশরাক", "সূর্যোদয়, দুপুর, সূর্যাস্ত — নামাজ নয়, তিলাওয়াত চলে", "forbidden")
        Tile("🧭 জীবনের পথনির্দেশ", "বেকারত্ব, ঋণ, সংসার, দুশ্চিন্তা, শোক… — কুরআন-হাদিস থেকে করণীয়", "guide")
        Tile("😊 মুসলমানের হাসি", "আজ: " + com.istiqamah.app.core.Joy.forDay(today).title, "joy")
        Tile("🤍 পবিত্রতা", if (p.ghuslState != null) "মনে রাখা হচ্ছে — খুলে দেখুন" else "ফরজ গোসল — নামাজ যেন না ছোটে (নিজে চালু করলে)", "ghusl")
        // নাম বা সংখ্যার বিস্তারিত নয় — খুলতে পিন
        Tile("📿 উস্তাদের দেওয়া আমল", p.wazifas.let { w -> if (w.isEmpty()) "নিজের শায়খ/উস্তাদের ওজিফা — কাউন্টারসহ" else w.joinToString(" · ") { it.title + (com.istiqamah.app.core.Wazifas.status(today, it, dhikr)?.let { st -> " ($st)" } ?: if (com.istiqamah.app.core.Wazifas.dayDone(today, it, dhikr)) " ✓" else "") } }, "wazifa")
        Tile("🕌 দাওয়াত ও তাবলিগ", if (p.tabligh.enabled) "আজকের ৫ কাজ, গাশত, মাসে ৩ দিন" else "চালু করলে মাশওয়ারা, তালিম, গাশত আর বের হওয়ার ডাক", "tabligh")
        Tile("🛡️ আমার সংগ্রাম", if (n == 0) "যে অভ্যাস ছাড়তে চান — গোপনে, পিন দিয়ে" else "${Bn.num(n)}টি চলছে · খুলতে পিন লাগবে", "struggle")
        Tile("🏡 আমার আসল ঠিকানা", dunya.title, "asl")
        Tile("🌿 আখলাক", "রাগ, জিহ্বা, মানুষের হক", "akhlaq")
        Tile("💪 শরীরের হক", "হাঁটা, শক্তির ব্যায়াম, ঘুম", "body")
        Tile("⏰ দৈনন্দিন সহায়ক", "গ্যাসের সময়, ব্যায়ামের সময়, যিকিরের ডাক", "daily")
        Tile("🏢 অফিস ও হালাল রুজি", "সময়মতো রওনা, কাজ শুরু-শেষের ডাক", "home")
    }
}


/**
 * গুনে গুনে পড়ার কাউন্টার — বড় গোল বোতামে ট্যাপ। [startStep]/[startCount] থেকে শুরু,
 * প্রতিটি ট্যাপে [onProgress] (মাঝপথে বের হলে পরে সেখান থেকে)।
 */
@Composable
internal fun TasbihCounter(
    steps: List<com.istiqamah.app.core.TasbihStep>, doneTitle: String, alreadyDone: Boolean,
    startStep: Int = 0, startCount: Int = 0,
    onProgress: (Int, Int) -> Unit = { _, _ -> }, onDone: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var step by remember { mutableIntStateOf(startStep.coerceIn(0, maxOf(0, steps.lastIndex))) }
    var count by remember { mutableIntStateOf(startCount.coerceAtLeast(0)) }
    var done by remember { mutableStateOf(alreadyDone) }
    if (steps.isEmpty()) return
    // v0.25: প্রতি ট্যাপে স্টোরেজে না লিখে — থামার ৪০০ মি.সে. পরে একবার, আর পাতা ছাড়লে শেষবার
    val saveProgress by rememberUpdatedState(onProgress)
    LaunchedEffect(step, count) { kotlinx.coroutines.delay(400); saveProgress(step, count) }
    val latest by rememberUpdatedState(step to count)
    DisposableEffect(Unit) { onDispose { saveProgress(latest.first, latest.second) } }
    // v0.26: চোখ না দেখেও টের পাওয়ার সংকেত — ভাইব্রেশন/শব্দ, মাঝের চিহ্ন, নিজের নির্দেশ
    val ctx = LocalContext.current
    val prefs = remember { com.istiqamah.app.data.Prefs(ctx) }
    val marks = remember { prefs.counterMarks }
    val doneSig = remember { prefs.counterDoneSignal }
    val half = remember { prefs.counterHalf }
    val tapTick = remember { prefs.counterTapTick }
    var cueMsg by remember { mutableStateOf<String?>(null) }
    // v0.27: পানির ফোঁটা আর ঢেউ — প্রতি চাপে ০→১ (দেড় সেকেন্ড), বিশ্রামে ১; ফোনে অ্যানিমেশন বন্ধ থাকলে চলে না
    val splash = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val motionOk = remember {
        runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) > 0f
    }
    fun add(n: Int) {
        if (done) return
        val cur = steps[step]
        val before = count
        count = minOf(cur.count, count + n)
        if (motionOk) scope.launch {
            splash.snapTo(0f)
            splash.animateTo(1f, androidx.compose.animation.core.tween(1800, easing = androidx.compose.animation.core.LinearEasing))
        }
        // +১০ চাপলে মাঝের সংখ্যাগুলোও পার হতে পারে — শেষ সংখ্যাটাই দেখি
        val sig = com.istiqamah.app.core.CounterCue.after(cur, count, step == steps.lastIndex, marks, half)
            ?: if (n > 1) (before + 1..count).firstNotNullOfOrNull { c -> com.istiqamah.app.core.CounterCue.after(cur, c, step == steps.lastIndex, marks, half) } else null
        when (sig) {
            com.istiqamah.app.core.CounterSignal.ALL_DONE, com.istiqamah.app.core.CounterSignal.STEP_DONE -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                CounterFeel.done(ctx, doneSig, all = sig == com.istiqamah.app.core.CounterSignal.ALL_DONE)
                cueMsg = null
            }
            com.istiqamah.app.core.CounterSignal.CUE -> { CounterFeel.mark(ctx, doneSig); cueMsg = cur.cue.ifBlank { "${Bn.num(count)} বার হলো" } }
            com.istiqamah.app.core.CounterSignal.HALF -> { CounterFeel.mark(ctx, doneSig); cueMsg = "অর্ধেক হলো — ${Bn.num(count)}/${Bn.num(cur.count)}" }
            com.istiqamah.app.core.CounterSignal.MARK -> CounterFeel.mark(ctx, doneSig)
            null -> if (tapTick && doneSig != 2) CounterFeel.tick(ctx)
        }
        if (count >= cur.count) {
            if (step < steps.lastIndex) { step++; count = 0 } else { done = true; saveProgress(step, count); onDone() }
        }
    }
    val addNow by rememberUpdatedState<(Int) -> Unit>({ n -> add(n) })
    SectionCard {
        if (done) {
            Text(doneTitle, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald700)
            TextButton(onClick = { done = false; step = 0; count = 0; onProgress(0, 0) }, contentPadding = TightPad) { Text("আবার পড়ব", color = Emerald800) }
        } else {
            val cur = steps[step]
            Text("ধাপ ${Bn.num(step + 1)}/${Bn.num(steps.size)}" + if (steps.size > 1) " · পরেরটা: " + (steps.getOrNull(step + 1)?.bn ?: "শেষ") else "",
                fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (cur.arabic.isNotBlank()) {
                Text(cur.arabic, fontFamily = AmiriQuran, fontSize = if (cur.arabic.length > 40) 24.sp else 30.sp, color = Emerald800,
                    textAlign = TextAlign.Center, lineHeight = 44.sp, modifier = Modifier.fillMaxWidth())
                Text(cur.bn, fontSize = 15.sp, color = Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else {
                Text(cur.bn, fontSize = 24.sp, color = Emerald800, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                // v0.26: নিচ থেকে ভরাট — শুরুতে খালি, পূর্ণ হলে পুরো সবুজ
                val fill by androidx.compose.animation.core.animateFloatAsState(
                    (count.toFloat() / cur.count.coerceAtLeast(1)).coerceIn(0f, 1f), label = "fill")
                Box(
                    // v0.25: আঙুল ছোঁয়ানোর মুহূর্তেই গোনা — একাধিক আঙুলে দ্রুত চাপলেও কোনোটা বাদ পড়ে না
                    Modifier.size(170.dp).clip(CircleShape).background(Emerald50)
                        .border(3.dp, Emerald700, CircleShape)
                        .drawBehind { drawWater(fill, splash.value) }
                        .semantics { role = androidx.compose.ui.semantics.Role.Button; onClick { addNow(1); true } }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    ev.changes.forEach { c -> if (c.changedToDown()) { c.consume(); addNow(1) } }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    // লেখা মাঝখানে — ভরাট অর্ধেক পার হলে সাদা, নইলে গাঢ় সবুজ
                    val onFill = fill >= 0.5f
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Bn.num(count), fontSize = 46.sp, color = if (onFill) Color.White else Emerald800, fontWeight = FontWeight.Bold)
                        Text("/ ${Bn.num(cur.count)} · ট্যাপ করুন", fontSize = 13.sp, color = if (onFill) Color(0xFFD8EDE3) else Muted)
                    }
                }
            }
            cueMsg?.let { m ->
                Text("🔔 $m", fontSize = 16.sp, color = Gold, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = { if (count > 0) { count--; onProgress(step, count) } }, contentPadding = TightPad) { Text("−১", color = Muted, fontSize = 16.sp) }
                if (cur.count >= 50) TextButton(onClick = { add(10) }, contentPadding = TightPad) { Text("+১০", color = Muted, fontSize = 16.sp) }
                TextButton(onClick = { count = 0; onProgress(step, 0) }, contentPadding = TightPad) { Text("শূন্য থেকে", color = Muted, fontSize = 16.sp) }
            }
            if (cur.count >= 50) Text("হাতের তাসবিহে গুনলে প্রতি ১০-এ \"+১০\" চাপুন", fontSize = 12.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            // v0.25: হাতে বা তাসবিহ দানায় পুরোটা গুনে ফেললে — এক ট্যাপে টিক (যত বেশিই পড়ুন)
            if (cur.count > 1 || steps.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OutlinedButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    step = steps.lastIndex; count = steps.last().count; onProgress(step, count); done = true; onDone()
                }, contentPadding = TightPad) { Text("হাতে গুনে পড়েছি ✓", color = Emerald800, maxLines = 1, softWrap = false) }
            }
        }
    }
}


/**
 * v0.26: কাউন্টারের অনুভূতি — চোখ না দেখেও টের পাওয়া।
 * মাঝের চিহ্ন: দুইবার ছোট টুক-টুক। ধাপ শেষ: একটা লম্বা। পুরো শেষ: লম্বা দুইবার (+ চাইলে ছোট শব্দ)।
 */
/**
 * v0.27.2: কাউন্টারের পানি — ওপর থেকে একটা নীল বৃষ্টির ফোঁটা (💧-এর মতো) ধীরে পড়ে, পড়তে পড়তে একটু লম্বা হয়,
 * পানিতে লাগলে ছোট ছিটে আর ঢেউ, তারপর থেমে যায়। [fill] ০–১ ভরাট, [s] চাপের পরের সময় ০→১ (১ = স্থির)।
 */
private const val DROP_END = 0.38f

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWater(fill: Float, s: Float) {
    val w = size.width; val h = size.height
    val surface = h * (1f - fill)
    val pi = Math.PI.toFloat()
    // ঢেউ: ফোঁটা পড়ার পর শুরু, উঁচু থেকে ধীরে মিলিয়ে যায়
    val wt = ((s - DROP_END) / (1f - DROP_END)).coerceIn(0f, 1f)
    val amp = if (s < 1f && s > DROP_END && fill > 0f && fill < 1f) 7.dp.toPx() * (1f - wt) * (1f - wt) else 0f
    val phase = wt * 4f * pi
    if (fill > 0f) {
        val path = androidx.compose.ui.graphics.Path()
        path.moveTo(0f, h)
        path.lineTo(0f, surface)
        val steps = 28
        for (i in 0..steps) {
            val x = w * i / steps
            // মাঝখান থেকে ঢেউ ছড়ায় — মাঝে বেশি, কিনারায় কম
            val fromMid = kotlin.math.abs(x - w / 2f) / (w / 2f)
            val y = surface + amp * (1f - 0.5f * fromMid) * kotlin.math.sin(phase - fromMid * 3f * pi)
            path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, Emerald700)
    }
    if (fill >= 1f || s >= 1f) return
    val r = 8.dp.toPx()
    val cx = w / 2f
    if (s < DROP_END) {
        // পড়া: ধীরে শুরু, শেষে একটু জোরে; পড়তে পড়তে লম্বা
        val t = s / DROP_END
        val stretch = 1f + 0.25f * t * t
        val startY = minOf(r * 2.9f, surface) // শুরুতেই পুরো ফোঁটা দেখা যায়
        val bottomY = startY + (surface - startY) * t * t
        val rh = r * stretch
        val tipY = bottomY - r * 2.9f * stretch
        // 💧-এর মতো: ওপরে সরু চূড়া, নিচে গোল
        val p = androidx.compose.ui.graphics.Path()
        p.moveTo(cx, tipY)
        p.cubicTo(cx + r * 0.2f, tipY + rh * 0.55f, cx + r, bottomY - r * 1.75f, cx + r, bottomY - r)
        p.cubicTo(cx + r, bottomY - r * 0.45f, cx + r * 0.55f, bottomY, cx, bottomY)
        p.cubicTo(cx - r * 0.55f, bottomY, cx - r, bottomY - r * 0.45f, cx - r, bottomY - r)
        p.cubicTo(cx - r, bottomY - r * 1.75f, cx - r * 0.2f, tipY + rh * 0.55f, cx, tipY)
        p.close()
        drawPath(p, androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(Color(0xFFB9E6FF), Color(0xFF4FB3F0), Color(0xFF1E88D6)), startY = tipY, endY = bottomY))
        // ছোট্ট ঝিলিক
        drawOval(Color.White.copy(alpha = 0.75f),
            topLeft = androidx.compose.ui.geometry.Offset(cx - r * 0.58f, bottomY - r * 1.35f),
            size = androidx.compose.ui.geometry.Size(r * 0.32f, r * 0.6f))
    } else if (s < DROP_END + 0.22f) {
        // ছিটে: দুই পাশে দুটো ছোট্ট ফোঁটা লাফিয়ে উঠে নামে, আর একটা হালকা বৃত্ত
        val k = (s - DROP_END) / 0.22f
        val up = 4f * k * (1f - k)
        val a = (1f - k).coerceIn(0f, 1f)
        for (dir in listOf(-1f, 1f)) {
            drawCircle(Color(0xFF4FB3F0).copy(alpha = a), radius = r * 0.32f,
                center = androidx.compose.ui.geometry.Offset(cx + dir * r * (0.8f + 2.2f * k), surface - up * r * 2.2f))
        }
        drawCircle(Color.White.copy(alpha = 0.55f * a), radius = r * (0.6f + 2.4f * k),
            center = androidx.compose.ui.geometry.Offset(cx, surface),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
    }
}

internal object CounterFeel {
    /**
     * v0.27: আগে কিছু ফোনে (বিশেষ করে Xiaomi/MIUI-তে "স্পর্শে কাঁপুনি" বন্ধ থাকলে) ভাইব্রেশন চুপ হয়ে যেত।
     * এখন অ্যালার্ম-ধরনের ভাইব্রেশন — ফোনের স্পর্শ-সেটিং এটাকে থামায় না। শব্দ মিডিয়া ভলিউমে
     * (নোটিফিকেশন ভলিউম অনেকের শূন্য থাকে)।
     */
    private fun vibrator(ctx: android.content.Context): android.os.Vibrator? = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 31)
            (ctx.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator)
    }.getOrNull()?.takeIf { it.hasVibrator() }

    private fun play(ctx: android.content.Context, effect: android.os.VibrationEffect) = runCatching {
        val v = vibrator(ctx) ?: return@runCatching
        if (android.os.Build.VERSION.SDK_INT >= 33)
            v.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") v.vibrate(effect,
            android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
    }

    private fun wave(ctx: android.content.Context, pattern: LongArray) {
        val amps = IntArray(pattern.size) { if (it % 2 == 1) 255 else 0 }
        val v = vibrator(ctx)
        play(ctx, if (v?.hasAmplitudeControl() == true) android.os.VibrationEffect.createWaveform(pattern, amps, -1)
            else android.os.VibrationEffect.createWaveform(pattern, -1))
    }

    private fun beep(tone: Int, ms: Int) = runCatching {
        val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 85)
        tg.startTone(tone, ms)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { tg.release() } }, ms + 200L)
    }

    /** প্রতি চাপে হালকা টিক */
    fun tick(ctx: android.content.Context) {
        if (android.os.Build.VERSION.SDK_INT >= 29) play(ctx, android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_TICK))
        else play(ctx, android.os.VibrationEffect.createOneShot(15, 180))
    }

    /** মাঝের চিহ্ন / অর্ধেক / নিজের নির্দেশ: দুইবার টুক-টুক (+ চাইলে ছোট শব্দ) */
    fun mark(ctx: android.content.Context, mode: Int = 0) {
        if (mode == 2) return
        wave(ctx, longArrayOf(0, 60, 110, 60))
        if (mode == 1) beep(android.media.ToneGenerator.TONE_PROP_BEEP2, 150)
    }

    fun done(ctx: android.content.Context, mode: Int, all: Boolean) {
        if (mode == 2) return
        wave(ctx, if (all) longArrayOf(0, 350, 150, 350) else longArrayOf(0, 300))
        if (mode == 1) beep(if (all) android.media.ToneGenerator.TONE_PROP_ACK else android.media.ToneGenerator.TONE_PROP_BEEP, 250)
    }
}
