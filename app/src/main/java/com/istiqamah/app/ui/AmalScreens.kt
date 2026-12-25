package com.istiqamah.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import com.istiqamah.app.core.AzkarItem
import com.istiqamah.app.core.AzkarSet
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.SIN_PRESETS
import com.istiqamah.app.core.TriggerTag
import com.istiqamah.app.core.Weekly
import com.istiqamah.app.data.AzkarRepo
import kotlinx.coroutines.launch

// =====================================================================
// "আমল" ট্যাব — সব নতুন ফিচারের প্রবেশপথ
// =====================================================================

@Composable
fun AmalScreen(vm: AppVm, open: (String) -> Unit, requestUnlock: (() -> Unit) -> Unit) {
    val t = vm.todayState ?: return
    Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().verticalScroll(rememberRouteScroll()).padding(16.dp)) {
        Text("আমল", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Emerald800)
        Text("নামাজের পরের ধাপ — যিকির, নিজের হিসাব আর গুনাহ ছাড়ার লড়াই", fontSize = 14.sp, color = Muted)
        Spacer(Modifier.height(12.dp))

        // v0.13: দ্বীনের মৌলিক শিক্ষা — সবার আগে
        SectionCard(Modifier.clickable { open("deen") }) {
            Text("দ্বীনের মৌলিক শিক্ষা", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("পথের তিন সঙ্গী (আলেম, সুহবত, মসজিদ) · তাহারাত · নামাজের মাসআলা · হালাল-হারাম · অন্তরের পরিশুদ্ধি · সমাজের হক · মৃত্যুর প্রস্তুতি · মহিলাদের মাসআলা · প্রশ্নের খাতা",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.17: শরীরের হক
        SectionCard(Modifier.clickable { open("body") }) {
            Text("শরীরের হক — শক্তিশালী মুমিন", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("ফজরের পর হাঁটা · সপ্তাহে ৩ দিন শক্তির ব্যায়াম · কাজের মাঝে উঠে দাঁড়ানো · কোরআন-হাদিসের উৎসাহ",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.12: ইলম ও দাওয়াহ
        SectionCard(Modifier.clickable { open("ilm") }) {
            Text("ইলম ও দাওয়াহ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("প্রতিদিন একটু শেখা, মুখস্থ সূরার রিভিশন, নামাজের দাওয়াতের তালিকা ও আদব, আজকের আয়াত শেয়ার",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.11: পরিবার
        SectionCard(Modifier.clickable { open("family") }) {
            Text("পরিবার", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("স্বামী-স্ত্রীর হক, বয়স অনুযায়ী সন্তানের তারবিয়াহ, বাচ্চাদের নামাজের হিসাব, সাপ্তাহিক পারিবারিক হালাকা",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.10: আখলাক ও হুকুকুল ইবাদ
        SectionCard(Modifier.clickable { open("akhlaq") }) {
            Text("আখলাক ও বান্দার হক", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("বাবা-মা, আত্মীয়, প্রতিবেশী, জবান, ঋণ ও আমানত, কাজে সততা — আজকের ভালো আচরণ, সাপ্তাহিক আত্মজিজ্ঞাসা, দেনা-পাওনার খাতা",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.9.5: ইহসান
        SectionCard(Modifier.clickable { open("ihsan") }) {
            Text("ইহসান — আল্লাহর সাথে", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("১২ রাকাত সুন্নাত, বিতর-তাহাজ্জুদ-দোহা, নামাজে খুশুর মাপ, নামাজে যা পড়ি তার অর্থ, গোপন আমল",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.9: ঈমানের ৬ রুকন ও আখিরাত কার্ড
        SectionCard(Modifier.clickable { open("iman") }) {
            val done = vm.prefs.imanDone.count { com.istiqamah.app.core.Iman.byKey(it) != null }
            Text("ঈমান ও আখিরাত", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("ঈমানের ৬ রুকনের পাঠ ও কুইজ (${com.istiqamah.app.core.Bn.num(done)}/৬) · আখিরাত কার্ড — ভয়ের সাথে আশা",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.4: ঘরে-একা নামাজ ও নামাজ সহজ করার চাবি
        SectionCard(Modifier.clickable { open("home") }) {
            Text("ঘরে-একা নামাজ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("ছুটির দিন বা অফিসের পরে ঘরে অলসতা লাগে? — পুরো পর্দার ডাক, ওয়াদা, জবাবদিহি বন্ধু, সাদাকার বাক্স",
                fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(Modifier.clickable { open("fasting") }) {
            Text("রোজা ও রমজান", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("সাহরি-ইফতার, কদরের রাত, রমজানে খতম, নফল রোজা, কাযা রোজার হিসাব", fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(Modifier.clickable { open("zakat") }) {
            Text("যাকাত, সদকা ও হজ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("যাকাতের হিসাব ও বার্ষিক দিন, গোপন সদকা, হজের সঞ্চয় ও প্রস্তুতি", fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(Modifier.clickable { open("keys") }) {
            Text("নামাজ কঠিন লাগে?", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("\"নিশ্চয়ই তা কঠিন, কিন্তু বিনয়ীদের জন্য নয়\" (২:৪৫) — কুরআন-হাদিসের ৮টি চাবি", fontSize = 14.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            Text("আযকার", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            AzkarSet.entries.forEach { s ->
                val done = s in t.azkarDone
                val frac = vm.azkarCompletion(s)
                Row(
                    Modifier.fillMaxWidth().clickable { open("azkar:${s.name}") }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.bn, fontSize = 17.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(s.whenBn, fontSize = 12.sp, color = Muted)
                        if (s == AzkarSet.MORNING || s == AzkarSet.EVENING) {
                            LinearProgressIndicator(
                                progress = { if (done) 1f else frac },
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(5.dp),
                                color = StatusJamaah, trackColor = Emerald50,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(if (done) "✓" else "›", fontSize = 22.sp, color = if (done) StatusJamaah else Muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // v0.20: উস্তাদের আমল আর তাবলিগ
        SectionCard(Modifier.clickable { open("wazifa") }) {
            Text("উস্তাদের দেওয়া আমল", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("নিজের শায়খ/উস্তাদের যিকির ও সংখ্যা — কাউন্টারসহ", fontSize = 13.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))
        SectionCard(Modifier.clickable { open("tabligh") }) {
            Text("দাওয়াত ও তাবলিগ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("মসজিদের ৫ কাজ · সপ্তাহে ২ গাশত · মাসে ৩ দিন", fontSize = 13.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        // v0.19: আমার পথ — কুরআনের পাঠ, যিকির, সংগ্রাম, আসল ঠিকানা এক জায়গায়
        SectionCard(Modifier.clickable { open("path") }) {
            Text("আমার পথ", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text("এই সপ্তাহের কুরআনের পাঠ · নামাজ ও ঘুমের যিকির · আমার সংগ্রাম · আসল ঠিকানা", fontSize = 13.sp, color = Muted)
        }
        Spacer(Modifier.height(12.dp))

        SectionCard(Modifier.clickable { open("muhasaba") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("রাতের মুহাসাবা", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                    Text(
                        if (t.muhasabaDone) "আজকের হিসাব হয়ে গেছে ✓" else "৯০ সেকেন্ডে আজকের হিসাব",
                        fontSize = 14.sp, color = if (t.muhasabaDone) StatusJamaah else Muted,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Bn.num(t.muhasabaStreak), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Gold)
                    Text("দিনের ধারা", fontSize = 11.sp, color = Muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard(Modifier.clickable { requestUnlock { open("sins") } }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("গুনাহ ছাড়ার লড়াই", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                    Text("শুধু আপনার জন্য — লেখা এনক্রিপ্ট করা, ঢুকতে ফোনের লক", fontSize = 13.sp, color = Muted)
                }
                Icon(Icons.Outlined.Lock, null, tint = Muted)
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard(Modifier.clickable { open("struggle") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("আমার সংগ্রাম", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                    Text("নাটক-গান, রাত জাগা, রাগ, গীবত, হিংসা… — নিজের মতো পথ, চার সপ্তাহে", fontSize = 13.sp, color = Muted)
                }
                Icon(Icons.Outlined.Lock, null, tint = Muted)
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard(Modifier.clickable { open("weekly") }) {
            Text("সাপ্তাহিক পর্যালোচনা", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            Text(
                t.weeklyGoal?.let { "এ সপ্তাহের লক্ষ্য: $it" } ?: "গত ৭ দিনের হিসাব আর পরের সপ্তাহের একটা লক্ষ্য",
                fontSize = 14.sp, color = Muted,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun ScreenHeader(title: String, subtitle: String? = null, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "ফিরে যান", tint = Emerald800) }
        Column {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Emerald800)
            subtitle?.let { Text(it, fontSize = 13.sp, color = Muted) }
        }
    }
}

// =====================================================================
// আযকার — একটা একটা করে, ট্যাপে গণনা
// =====================================================================

@Composable
fun AzkarScreen(vm: AppVm, set: AzkarSet, onBack: () -> Unit, onWazifa: (() -> Unit)? = null) {
    BackHandler(onBack = onBack)
    // v0.21: সকাল-সন্ধ্যায় মূল আযকার প্রতিদিন, বাকিগুলো দিনে দিনে ঘুরে আসে; চাইলে পুরো তালিকা
    val rotating = (set == AzkarSet.MORNING || set == AzkarSet.EVENING) && !vm.prefs.azkarAllDaily
    var showAll by remember(set) { mutableStateOf(false) }
    val todays = remember(set) { vm.azkarItems(set) }
    val items = remember(set, showAll) { if (showAll) vm.azkarFullList(set) else todays }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var finished by remember { mutableStateOf(false) }
    val counts = vm.azkarCounts
    // v0.27: ১০-এর বেশি বারের যিকির বড় গোল কাউন্টারে — শেষ করে এই পাতারই একই জায়গায় ফেরা
    var counting by remember { mutableStateOf<AzkarItem?>(null) }
    var countingIndex by remember { mutableStateOf(0) }
    val frac = vm.azkarCompletion(set)

    Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            ScreenHeader(set.bn, set.whenBn, onBack)
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(6.dp),
                color = StatusJamaah, trackColor = Emerald50,
            )
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            if (rotating) item {
                val extras = todays.count { !it.core }
                Text(
                    if (showAll) "পুরো তালিকা — আজকের হিসাবে শুধু মূল ${Bn.num(todays.size - extras)}টা আর আজকের ${Bn.num(extras)}টা অতিরিক্ত গোনা হবে"
                    else "আজ মূল ${Bn.num(todays.size - extras)}টা + আজকের ${Bn.num(extras)}টা অতিরিক্ত — বাকিগুলো পরের দিনগুলোতে ঘুরে আসবে",
                    fontSize = 13.sp, color = Muted, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
            itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
                val c = counts[item.id] ?: 0
                AzkarCard(item, c, onCounter = { counting = item; countingIndex = index }, onFull = {
                    // v0.25: হাতে গুনে পড়া হয়ে গেলে এক ট্যাপে পুরো
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (vm.azkarTap(item, full = true)) finished = true
                    if (index + 1 < items.size) scope.launch { listState.animateScrollToItem(index + 1) }
                }) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val setDone = vm.azkarTap(item)
                    if (c + 1 >= item.count) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (index + 1 < items.size) scope.launch { listState.animateScrollToItem(index + 1) }
                    }
                    if (setDone) finished = true
                }
            }
            if (rotating) item {
                TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "শুধু আজকের তালিকা" else "পুরো তালিকা দেখুন ›", color = Emerald700)
                }
            }
            // v0.20: নিজের উস্তাদের দেওয়া আমল — মাসনুন আযকারের পরে
            if (onWazifa != null) item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 10.dp).background(Color.White, RoundedCornerShape(18.dp))
                        .clickable(onClick = onWazifa).padding(16.dp),
                ) {
                    Text("📿 উস্তাদের দেওয়া আমল ›", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Emerald800)
                    Text("নিজের শায়খ/উস্তাদ যে যিকির ও সংখ্যা দিয়েছেন — গুনে গুনে", fontSize = 13.sp, color = Muted)
                }
            }
            item {
                Text(
                    AzkarRepo.attribution + "\nবাংলা উচ্চারণ, অর্থ ও সংখ্যা: আলেমের রিভিউ বাকি।",
                    fontSize = 11.sp, color = Muted, modifier = Modifier.padding(vertical = 20.dp),
                )
            }
        }
    }

    counting?.let { ci ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { counting = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(Modifier.fillMaxSize().background(Cream).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ci.titleBn, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800, modifier = Modifier.weight(1f))
                    TextButton(onClick = { counting = null }) { Text("✕ ফিরে যান", color = Emerald700) }
                }
                Spacer(Modifier.height(8.dp))
                TasbihCounter(
                    steps = listOf(com.istiqamah.app.core.TasbihStep(if (ci.arabic.length <= 60) ci.arabic else "", ci.titleBn, ci.count)),
                    doneTitle = "আলহামদুলিল্লাহ — ${Bn.num(ci.count)} বার হলো",
                    alreadyDone = (counts[ci.id] ?: 0) >= ci.count,
                    startCount = counts[ci.id] ?: 0,
                    onProgress = { _, n -> if (vm.azkarTap(ci, to = n)) finished = true },
                    onDone = {
                        if (vm.azkarTap(ci, full = true)) finished = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val next = countingIndex + 1
                        counting = null
                        if (next < items.size) scope.launch { listState.animateScrollToItem(next) }
                    },
                )
                if (ci.arabic.length > 60) Text(ci.arabic, fontFamily = Amiri, fontSize = 20.sp, lineHeight = 38.sp, color = Emerald900,
                    textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
    }

    if (finished) {
        AlertDialog(
            onDismissRequest = { finished = false; onBack() },
            confirmButton = { TextButton(onClick = { finished = false; onBack() }) { Text("আলহামদুলিল্লাহ") } },
            title = { Text("${set.bn} সম্পূর্ণ") },
            text = { Text("আল্লাহ কবুল করুন। “আমাকে স্মরণ কর, আমিও তোমাদের স্মরণ রাখবো।” (২:১৫২)") },
            containerColor = Cream,
        )
    }
}

@Composable
private fun AzkarCard(item: AzkarItem, count: Int, onCounter: () -> Unit = {}, onFull: () -> Unit = {}, onTap: () -> Unit) {
    val done = count >= item.count
    var showMeaning by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(if (done) Emerald50 else Color.White, RoundedCornerShape(18.dp))
            .clickable(enabled = !done, onClick = onTap)
            .padding(16.dp)
            .animateContentSize()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.titleBn, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Emerald800)
                if (!item.core) Text("অতিরিক্ত — দিনে দিনে ঘুরে আসে", fontSize = 11.sp, color = Gold)
            }
            Box(
                Modifier.size(52.dp).background(if (done) StatusJamaah else Gold, CircleShape)
                    .then(if (!done && item.count >= 10) Modifier.clip(CircleShape).clickable(onClick = onCounter) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (done) "✓" else "${Bn.num(count)}/${Bn.num(item.count)}",
                    color = if (done) Color.White else Emerald900, fontWeight = FontWeight.Bold,
                    fontSize = if (done) 22.sp else 13.sp,
                )
            }
        }
        if (!done) {
            Text(
                item.arabic, fontFamily = Amiri, fontSize = 22.sp, lineHeight = 42.sp, color = Emerald900,
                textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            if (item.pronunciationBn.isNotBlank()) {
                Text("উচ্চারণ: ${item.pronunciationBn}", fontSize = 15.sp, lineHeight = 23.sp, color = Ink, modifier = Modifier.padding(top = 8.dp))
            }
            if (showMeaning) {
                Text("অর্থ: ${item.meaningBn}", fontSize = 15.sp, lineHeight = 23.sp, color = Muted, modifier = Modifier.padding(top = 8.dp))
            }
            if (item.noteBn.isNotBlank()) {
                Text("ফজিলত: ${item.noteBn}", fontSize = 13.sp, lineHeight = 20.sp, color = Emerald700, modifier = Modifier.padding(top = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.refBn} · ${item.grading}", Modifier.weight(1f), fontSize = 11.sp, color = Muted)
                TextButton(onClick = { showMeaning = !showMeaning }) { Text(if (showMeaning) "অর্থ লুকান" else "অর্থ দেখুন") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(if (item.count >= 10) "কার্ডে ট্যাপ বা" else "কার্ডে ট্যাপ করে গুনুন", fontSize = 11.sp, color = Muted, modifier = Modifier.weight(1f))
                if (item.count >= 10) TextButton(onClick = onCounter) { Text("⭕ কাউন্টারে", color = Emerald700, maxLines = 1, softWrap = false) }
                if (item.count > 1) TextButton(onClick = onFull) { Text("পড়েছি ✓", color = Emerald700, maxLines = 1, softWrap = false) }
            }
        }
    }
}

// =====================================================================
// রাতের মুহাসাবা
// =====================================================================

private val GOOD_PRESETS = listOf("নামাজ সময়মতো", "কুরআন পড়েছি", "যিকির করেছি", "দান করেছি", "বাবা-মাকে সাহায্য", "কারো উপকার", "রাগ সামলেছি", "হালাল উপার্জন")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuhasabaScreen(vm: AppVm, requestUnlock: (() -> Unit) -> Unit, onBack: () -> Unit, startDate: LocalDate? = null) {
    BackHandler(onBack = onBack)
    val t = vm.todayState ?: return
    val priv = vm.privateState
    // v0.30: কোন দিনের মুহাসাবা — আজ, বা ভুলে যাওয়া আগের দিন (৭ দিন পর্যন্ত)
    val oldest = t.today.minusDays(MUHASABA_BACK_DAYS)
    var day by remember { mutableStateOf((startDate ?: t.today).coerceIn(oldest, t.today)) }
    val isToday = day == t.today
    val dayDone = day in t.muhasabaWeek || (isToday && t.muhasabaDone)
    val entry = if (isToday) priv?.muhasabaToday else priv?.muhasabaRecent?.firstOrNull { it.date == day }
    var goodChips by remember { mutableStateOf(setOf<String>()) }
    var goodText by remember { mutableStateOf("") }
    var slipText by remember { mutableStateOf("") }
    var slipGoals by remember { mutableStateOf(setOf<Long>()) }
    var tomorrow by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }

    // আগে লেখা থাকলে (আনলক করা অবস্থায়) ফর্মে দেখাই; দিন বদলালে সেই দিনেরটা, না থাকলে খালি
    LaunchedEffect(day, entry) {
        val e = entry
        if (e != null) {
            val parts = e.good.split(" · ")
            goodChips = parts.filter { it in GOOD_PRESETS }.toSet()
            goodText = parts.filterNot { it in GOOD_PRESETS }.joinToString(" · ")
            slipText = e.slip
            tomorrow = e.tomorrow
        } else {
            goodChips = emptySet(); goodText = ""; slipText = ""; tomorrow = ""; slipGoals = emptySet()
        }
    }
    val dayWord = if (isToday) "আজ" else "সেদিন"

    Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberRouteScroll()).padding(horizontal = 16.dp)) {
        ScreenHeader("রাতের মুহাসাবা", muhasabaDayLabel(day, t.today), onBack)
        // v0.30: দিন বদলানো — ভুলে গেলে পরের দিন আগের দিনেরটা লেখা যায়
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { day = day.minusDays(1) }, enabled = day.isAfter(oldest)) { Text("‹ আগের দিন", color = if (day.isAfter(oldest)) Emerald700 else Muted) }
            Text(
                muhasabaDayLabel(day, t.today) + if (dayDone) " ✓" else "",
                fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (isToday) Emerald800 else Gold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { day = day.plusDays(1) }, enabled = !isToday) { Text("পরের দিন ›", color = if (!isToday) Emerald700 else Muted) }
        }
        // গত ৭ দিনের ছোট সারি — কোন দিন বাকি
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            (6L downTo 0L).map { t.today.minusDays(it) }.forEach { d ->
                val done = d in t.muhasabaWeek || (d == t.today && t.muhasabaDone)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (d == day) Emerald700 else if (done) Emerald50 else Color.White)
                        .clickable { day = d }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Bn.num(d.dayOfMonth), fontSize = 13.sp, color = if (d == day) Color.White else Ink)
                    Text(if (done) "✓" else "·", fontSize = 12.sp, color = if (d == day) Color.White else if (done) StatusJamaah else Muted)
                }
            }
        }
        if (!isToday) {
            Text(
                if (dayDone) "এই দিনের মুহাসাবা আগে লেখা হয়েছে — বদলাতে পারেন।" else "ভুলে যাওয়া দিনের হিসাব — যতটুকু মনে পড়ে লিখুন। দিনের ধারাও (স্ট্রিক) সেই অনুযায়ী ঠিক হবে। আরও আগের দিন ক্যালেন্ডার থেকে খুলুন।",
                fontSize = 13.sp, color = Muted, modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            "“হে মুমিনগণ, আল্লাহকে ভয় কর। প্রত্যেক ব্যক্তির উচিত, আগামী কালের জন্যে সে কি প্রেরণ করে, তা চিন্তা করা।” — সূরা আল-হাশর ৫৯:১৮",
            fontSize = 14.sp, color = Emerald700, lineHeight = 21.sp,
        )
        if (dayDone && priv == null) {
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Text(if (isToday) "আজকের মুহাসাবা হয়ে গেছে ✓" else "এই দিনের মুহাসাবা হয়ে গেছে ✓", fontWeight = FontWeight.Bold, color = StatusJamaah)
                Text("লেখাগুলো দেখতে বা বদলাতে আনলক করুন।", fontSize = 14.sp, color = Muted)
                TextButton(onClick = { requestUnlock { } }) { Text("আনলক করুন") }
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard {
            Text("১. $dayWord আল্লাহকে খুশি করার মতো কী করেছি?", fontWeight = FontWeight.Bold, color = Emerald800)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                GOOD_PRESETS.forEach { g -> Chip(g, g in goodChips) { goodChips = if (g in goodChips) goodChips - g else goodChips + g } }
            }
            OutlinedTextField(goodText, { goodText = it }, label = { Text("নিজে লিখুন (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            Text("২. কোথায় ভুল হয়েছে?", fontWeight = FontWeight.Bold, color = Emerald800)
            Text("সৎভাবে লিখুন — শুধু আপনি আর আল্লাহ জানবেন। লেখা এনক্রিপ্ট হয়ে থাকে।", fontSize = 13.sp, color = Muted)
            val goals = priv?.goals.orEmpty()
            if (goals.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    goals.forEach { g -> Chip(g.title, g.id in slipGoals) { slipGoals = if (g.id in slipGoals) slipGoals - g.id else slipGoals + g.id } }
                }
            } else if (priv == null) {
                TextButton(onClick = { requestUnlock { } }) { Text("নিজের লক্ষ্যগুলো দেখতে আনলক করুন") }
            }
            OutlinedTextField(slipText, { slipText = it }, label = { Text("নিজে লিখুন (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            Text(if (isToday) "৩. কাল একটা জিনিস কী বদলাব?" else "৩. এখন থেকে একটা জিনিস কী বদলাব?", fontWeight = FontWeight.Bold, color = Emerald800)
            OutlinedTextField(tomorrow, { tomorrow = it }, label = { Text("যেমন: ফজরের অ্যালার্ম বিছানা থেকে দূরে রাখব") }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                val good = (goodChips.toList() + listOfNotNull(goodText.trim().ifBlank { null })).joinToString(" · ")
                vm.saveMuhasaba(good, slipText.trim(), tomorrow.trim(), slipGoals, day)
                saved = true
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
        ) { Text("সংরক্ষণ করে তাওবা করি", fontSize = 16.sp) }
        Spacer(Modifier.height(24.dp))
    }

    if (saved) {
        val istighfar = remember { vm.azkarItems(AzkarSet.MORNING).firstOrNull { it.id.startsWith("me_sayyidul_istighfar") } }
        AlertDialog(
            onDismissRequest = { saved = false; onBack() },
            confirmButton = { TextButton(onClick = { saved = false; onBack() }) { Text("আমিন") } },
            title = { Text("আল্লাহর কাছে ফিরে আসুন") },
            containerColor = Cream,
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("“প্রত্যেক আদম সন্তানই ভুল করে; আর ভুলকারীদের মধ্যে সর্বোত্তম তারা, যারা তাওবা করে।” — তিরমিযি ২৪৯৯", fontSize = 14.sp, color = Emerald700, lineHeight = 21.sp)
                    istighfar?.let {
                        Spacer(Modifier.height(10.dp))
                        Text("সাইয়্যিদুল ইস্তিগফার পড়ে ঘুমান:", fontWeight = FontWeight.Bold)
                        Text(it.arabic, fontFamily = Amiri, fontSize = 19.sp, lineHeight = 36.sp, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
                        Text(it.pronunciationBn, fontSize = 14.sp, lineHeight = 21.sp)
                        Text(it.meaningBn, fontSize = 13.sp, lineHeight = 20.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            },
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .background(if (selected) Emerald700 else Emerald50, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (selected) Color.White else Emerald800,
        fontSize = 14.sp,
    )
}

// =====================================================================
// গুনাহ ছাড়ার লড়াই (লক করা অংশ)
// =====================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SinsScreen(vm: AppVm, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val priv = vm.privateState
    var adding by remember { mutableStateOf(false) }
    var slipFor by remember { mutableStateOf<Long?>(null) }
    var comfort by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberRouteScroll()).padding(horizontal = 16.dp)) {
        ScreenHeader("গুনাহ ছাড়ার লড়াই", "সর্বোচ্চ ৩টা লক্ষ্য — একটা একটা করে জয়", onBack)
        if (priv == null) {
            Text("লোড হচ্ছে…", color = Muted)
            return@Column
        }
        if (priv.goals.isEmpty()) {
            SectionCard {
                Text("কোন অভ্যাসটা ছাড়তে চান?", fontWeight = FontWeight.Bold, color = Emerald800, fontSize = 17.sp)
                Text("ছোট থেকে শুরু করুন। কোনো নোটিফিকেশনে এর নাম কখনো দেখানো হবে না।", fontSize = 14.sp, color = Muted)
            }
        }
        priv.goals.forEach { g ->
            val st = priv.stats[g.id]
            Spacer(Modifier.height(10.dp))
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                        Text("শুরু ${Bn.date(g.startedOn)}", fontSize = 12.sp, color = Muted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Bn.num(st?.cleanDays ?: 0), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Gold)
                        Text("দিন পবিত্র", fontSize = 12.sp, color = Muted)
                    }
                }
                Text(
                    "সেরা ধারা ${Bn.num(st?.bestCleanDays ?: 0)} দিন · গত ৩০ দিনে ভুল ${Bn.num(st?.eventsLast30 ?: 0)} বার",
                    fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 4.dp),
                )
                st?.insights?.takeIf { it.isNotEmpty() }?.let { ins ->
                    Column(Modifier.padding(top = 8.dp).fillMaxWidth().background(Emerald50, RoundedCornerShape(12.dp)).padding(12.dp)) {
                        Text("প্যাটার্ন যা দেখা যাচ্ছে", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Emerald800)
                        ins.forEach { Text("• $it", fontSize = 14.sp, lineHeight = 21.sp) }
                        Text("এই সময়/পরিস্থিতিগুলো আগে থেকে এড়ানোর পরিকল্পনা করুন।", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { slipFor = g.id }) { Text("আজ ভুল হয়ে গেছে") }
                    TextButton(onClick = { vm.archiveSinGoal(g.id) }) { Text("লক্ষ্য সরান", color = Muted) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (priv.goals.size < 3) {
            Button(onClick = { adding = true }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700), modifier = Modifier.fillMaxWidth()) {
                Text("নতুন লক্ষ্য যোগ করুন")
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "“যারা বলে, আমাদের পালনকর্তা আল্লাহ, অতঃপর তাতেই অবিচল থাকে, তাদের কাছে ফেরেশতা অবতীর্ণ হয়।” — ৪১:৩০",
            fontSize = 13.sp, color = Emerald700, lineHeight = 20.sp,
        )
        Spacer(Modifier.height(24.dp))
    }

    if (adding) {
        var custom by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            confirmButton = {
                TextButton(onClick = { vm.addSinGoal(custom); adding = false }, enabled = custom.isNotBlank()) { Text("যোগ করুন") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("বাতিল") } },
            title = { Text("কী ছাড়তে চান?") },
            containerColor = Cream,
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SIN_PRESETS.forEach { p -> Chip(p, custom == p) { custom = p } }
                    }
                    OutlinedTextField(custom, { custom = it }, label = { Text("বা নিজে লিখুন") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
            },
        )
    }

    slipFor?.let { gid ->
        var tags by remember(gid) { mutableStateOf(setOf<TriggerTag>()) }
        AlertDialog(
            onDismissRequest = { slipFor = null },
            confirmButton = {
                TextButton(onClick = { vm.recordSlip(gid, tags); slipFor = null; comfort = true }) { Text("লিখে রাখি") }
            },
            dismissButton = { TextButton(onClick = { slipFor = null }) { Text("বাতিল") } },
            title = { Text("কী পরিস্থিতিতে হয়েছিল?") },
            containerColor = Cream,
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("ঐচ্ছিক — বারবার কোন পরিস্থিতিতে হয় বুঝতে সাহায্য করবে।", fontSize = 13.sp, color = Muted)
                    TriggerTag.entries.groupBy { it.group }.forEach { (group, list) ->
                        Text(group, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            list.forEach { tg -> Chip(tg.bn, tg in tags) { tags = if (tg in tags) tags - tg else tags + tg } }
                        }
                    }
                }
            },
        )
    }

    if (comfort) {
        AlertDialog(
            onDismissRequest = { comfort = false },
            confirmButton = { TextButton(onClick = { comfort = false }) { Text("আবার শুরু করি") } },
            title = { Text("হতাশ হবেন না") },
            containerColor = Cream,
            text = {
                Text(
                    "“তোমরা আল্লাহর রহমত থেকে নিরাশ হয়ো না। নিশ্চয় আল্লাহ সমস্ত গোনাহ মাফ করেন।” (৩৯:৫৩)\n\n" +
                        "এখনই দুই রাকাত নামাজ পড়ে আন্তরিকভাবে তাওবা করুন। আজ থেকে নতুন ধারা শুরু।",
                    lineHeight = 22.sp,
                )
            },
        )
    }
}

// =====================================================================
// সাপ্তাহিক পর্যালোচনা
// =====================================================================

@Composable
fun WeeklyScreen(vm: AppVm, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { vm.loadWeekly() }
    val r = vm.weekly
    val t = vm.todayState
    Column(Modifier.fillMaxSize().background(Cream).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberRouteScroll()).padding(horizontal = 16.dp)) {
        ScreenHeader("সাপ্তাহিক পর্যালোচনা", r?.let { "${Bn.date(it.from)} – ${Bn.date(it.to)}" }, onBack)
        if (r == null) {
            Text("হিসাব হচ্ছে…", color = Muted)
            return@Column
        }
        SectionCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Bn.num(r.onTimeTotal), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                Text(" / ৩৫ ওয়াক্ত সময়মতো", fontSize = 16.sp, color = Muted, modifier = Modifier.padding(bottom = 8.dp))
            }
            Text(
                when {
                    r.change > 0 -> "গত সপ্তাহের চেয়ে ${Bn.num(r.change)} ওয়াক্ত বেশি ↑ আলহামদুলিল্লাহ"
                    r.change < 0 -> "গত সপ্তাহের চেয়ে ${Bn.num(-r.change)} ওয়াক্ত কম ↓ — নতুন সপ্তাহে আবার শুরু"
                    else -> "গত সপ্তাহের সমান"
                },
                color = if (r.change >= 0) StatusJamaah else StatusQaza, fontWeight = FontWeight.SemiBold,
            )
            Text("জামাতে ${Bn.num(r.jamaahTotal)} ওয়াক্ত · মুহাসাবা ${Bn.num(r.muhasabaDays)} দিন · আযকার ${Bn.num(r.azkarSessions)} বার",
                fontSize = 14.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("ওয়াক্ত অনুযায়ী (৭ দিনে)", fontWeight = FontWeight.Bold, color = Emerald800)
            Prayer.entries.forEach { p ->
                val n = r.onTime.getValue(p)
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t?.prayerName(p) ?: p.bn, Modifier.width(92.dp), fontSize = 15.sp, color = if (p == r.hardest) StatusQaza else Ink,
                        fontWeight = if (p == r.hardest) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.weight(1f).height(10.dp).background(Emerald50, RoundedCornerShape(5.dp))) {
                        Box(Modifier.fillMaxWidth(n / 7f).height(10.dp).background(StatusJamaah, RoundedCornerShape(5.dp)))
                    }
                    Text("${Bn.num(n)}/৭", Modifier.width(44.dp).padding(start = 8.dp), fontSize = 14.sp, color = Muted)
                }
            }
            r.hardest?.let { Text("সবচেয়ে কঠিন: ${it.bn}", color = StatusQaza, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        SectionCard {
            Text("পরের সপ্তাহের একটা লক্ষ্য", fontWeight = FontWeight.Bold, color = Emerald800)
            Text("একটাই — ছোট আর নির্দিষ্ট। হোম স্ক্রিনে সারা সপ্তাহ দেখাবে।", fontSize = 13.sp, color = Muted)
            Weekly.suggestions(r.hardest).forEach { s ->
                val selected = t?.weeklyGoal == s
                Text(
                    (if (selected) "✓ " else "") + s,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(if (selected) Emerald50 else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { vm.setWeeklyGoal(s) }
                        .padding(12.dp),
                    color = if (selected) Emerald800 else Ink, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** v0.30: "আজ — ২৪ ডিসেম্বর" / "গতকাল — ২৩ ডিসেম্বর" / "৩ দিন আগে — ২১ ডিসেম্বর" */
internal fun muhasabaDayLabel(d: LocalDate, today: LocalDate): String {
    val n = java.time.temporal.ChronoUnit.DAYS.between(d, today)
    val w = when (n) { 0L -> "আজ"; 1L -> "গতকাল"; else -> "${Bn.num(n.toInt())} দিন আগে" }
    return "$w — ${Bn.date(d)}"
}
