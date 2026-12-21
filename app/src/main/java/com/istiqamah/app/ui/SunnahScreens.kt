package com.istiqamah.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.istiqamah.app.core.AdhanReply
import com.istiqamah.app.core.Bn
import com.istiqamah.app.core.Gender
import com.istiqamah.app.core.MultiMarriage
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.SItem
import com.istiqamah.app.core.SSection
import com.istiqamah.app.core.Seerah
import com.istiqamah.app.core.Sunnah
import com.istiqamah.app.engine.Engine

// =====================================================================
// v0.28: সুন্নতের পথ, সীরাত, আযানের জবাব, লুকানো পারিবারিক অংশ,
// আর "পুরো পাতা ছবি হিসেবে শেয়ার" (লম্বা স্ক্রিনশটের বিকল্প)
// =====================================================================

/** লম্বা ছবির এক টুকরা লেখা */
internal data class ShotBlock(val text: String, val size: Float = 34f, val bold: Boolean = false, val color: Int = 0xFF1F2A24.toInt(), val rtl: Boolean = false, val gap: Int = 14)

/**
 * পুরো পাতার লেখা একটা লম্বা ছবি বানিয়ে শেয়ার — কিছু ফোনে (যেমন Xiaomi) "স্ক্রল করে স্ক্রিনশট"
 * এই অ্যাপের পাতায় কাজ না করলে এটাই বিকল্প। ছবি শুধু অ্যাপের cache-এ, শেয়ারের পর ফোনেই থাকে।
 */
internal fun shareLongImage(ctx: Context, name: String, blocks: List<ShotBlock>) = runCatching {
    val w = 1080; val pad = 64; val inner = w - pad * 2
    val layouts = blocks.map { b ->
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = b.size; color = b.color
            typeface = if (b.bold) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        StaticLayout.Builder.obtain(b.text, 0, b.text.length, tp, inner)
            .setAlignment(if (b.rtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.25f).build() to b.gap
    }
    val footer = "— ইস্তিকামাহ অ্যাপ"
    val h = pad * 2 + layouts.sumOf { it.first.height + it.second } + 60
    val bmp = Bitmap.createBitmap(w, h.coerceAtMost(30000), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(0xFFFAF6EE.toInt())
    var y = pad.toFloat()
    layouts.forEach { (l, gap) ->
        if (y > bmp.height - pad) return@forEach
        c.save(); c.translate(pad.toFloat(), y); l.draw(c); c.restore()
        y += l.height + gap
    }
    c.drawText(footer, pad.toFloat(), (bmp.height - pad / 2).toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 26f; color = 0xFF7A8580.toInt() })
    val dir = java.io.File(ctx.cacheDir, "shots").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val f = java.io.File(dir, "$name.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    ctx.startActivity(Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        "পুরো পাতা ছবি হিসেবে শেয়ার",
    ))
}

@Composable
internal fun ShareShotButton(name: String, blocks: () -> List<ShotBlock>) {
    val ctx = LocalContext.current
    TextButton(onClick = { shareLongImage(ctx, name, blocks()) }) { Text("🖼️ পুরো পাতা ছবি হিসেবে শেয়ার", color = Emerald700) }
}

internal fun sectionsToShot(title: String, intro: String?, sections: List<SSection>): List<ShotBlock> = buildList {
    add(ShotBlock(title, 46f, true, 0xFF0F4D3A.toInt(), gap = 20))
    intro?.let { add(ShotBlock(it, 32f, color = 0xFF14533F.toInt(), gap = 26)) }
    sections.forEach { sec ->
        add(ShotBlock(sec.heading, 36f, true, 0xFF0F4D3A.toInt(), gap = 12))
        sec.items.forEach { it ->
            it.arabic?.let { a -> add(ShotBlock(a, 36f, rtl = true, color = 0xFF0F4D3A.toInt(), gap = 6)) }
            add(ShotBlock((if (it.weak) "⚠ দুর্বল — " else "• ") + it.text, 31f, gap = if (it.ref == null) 12 else 2, color = if (it.weak) 0xFF9A6A00.toInt() else 0xFF1F2A24.toInt()))
            it.ref?.let { r -> add(ShotBlock("— $r", 24f, color = 0xFF7A8580.toInt(), gap = 14)) }
        }
        add(ShotBlock("", 10f, gap = 10))
    }
}

@Composable
private fun SItemRow(it: SItem) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .background(if (it.weak) Color(0xFFFBF1E0) else Color.Transparent, RoundedCornerShape(10.dp)).padding(if (it.weak) 8.dp else 0.dp),
    ) {
        if (it.weak) Text("দুর্বল বর্ণনা — দলিল হিসেবে নয়", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A6A00))
        it.arabic?.let { a ->
            Text(a, fontFamily = AmiriQuran, fontSize = 21.sp, lineHeight = 40.sp, color = Emerald800, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
        }
        Row {
            Text("•", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Text(it.text, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
        }
        it.ref?.let { r -> Text("— $r", fontSize = 12.sp, color = if (it.weak) Color(0xFF9A6A00) else Muted, modifier = Modifier.padding(start = 14.dp)) }
    }
}

@Composable
private fun Sections(sections: List<SSection>) {
    sections.forEach { sec ->
        SectionCard {
            H(sec.heading)
            sec.items.forEach { SItemRow(it) }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// ---------- সুন্নতের পথ — তালিকা ----------
@Composable
fun SunnahHubScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val today = remember { Engine.today(ctx) }
    val (tt, tip) = remember { Sunnah.tipFor(today) }
    val story = remember { Seerah.storyFor(today) }
    Page("🌿 সুন্নতের পথ", "নবী করিম ﷺ ও সাহাবিদের আলোয় — প্রতিদিনের জীবন", onBack) {
        SectionCard(Modifier.clickable { open("sunnah:${tt.key}") }) {
            Text("আজকের সুন্নত", fontSize = 13.sp, color = Gold, fontWeight = FontWeight.Bold)
            Text(tip.text, fontSize = 16.sp, color = Emerald800, lineHeight = 24.sp)
            tip.ref?.let { Sub("— $it") }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard(Modifier.clickable { open("seerah:${story.key}") }) {
            Text("আজকের ঘটনা — ${story.person}", fontSize = 13.sp, color = Gold, fontWeight = FontWeight.Bold)
            Text(story.title, fontSize = 17.sp, color = Emerald800, fontWeight = FontWeight.Bold)
            Sub(story.lesson)
        }
        Spacer(Modifier.height(10.dp))
        PathTile("📜 সীরাত ও সাহাবিদের জীবনী", "নবী করিম ﷺ-এর জীবন ধারাবাহিক · ${Bn.num(Seerah.SAHABA.size)}টি সাহাবির ঘটনা") { open("seerah") }
        PathTile("🕌 আযানের জবাব", "নিয়ম, দোয়া, ফজিলত — চাইলে আযানের সময় মনে করানো") { open("adhan") }
        Sunnah.ALL.forEach { t -> PathTile("${t.emoji} ${t.title}", t.subtitle) { open("sunnah:${t.key}") } }
        if (vm.prefs.mmOn) PathTile("⚖️ পরিবারে ইনসাফ", "একাধিক স্ত্রী — স্বামীর দায়িত্ব, স্ত্রীর অধিকার ও করণীয়") { open("mm") }
        SunnahDailyCard(vm)
        Sub(Sunnah.REVIEW)
    }
}

@Composable
private fun SunnahDailyCard(vm: AppVm) {
    val ctx = LocalContext.current
    val p = vm.prefs
    var on by remember { mutableStateOf(p.sunnahDailyOn) }
    var at by remember { mutableStateOf(p.sunnahDailyAt) }
    SectionCard {
        SwitchLine("দিনে একবার মনে করানো", "একদিন আজকের সুন্নত, পরদিন সীরাত/সাহাবির একটা ঘটনা", on) { on = it; p.sunnahDailyOn = it; vm.settingsChanged() }
        if (on) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("সময়: ${Bn.time(at)}", fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
            TextButton(onClick = { pickTime(ctx, at) { t -> at = t; p.sunnahDailyAt = t; vm.settingsChanged() } }) { Text("বদলান", color = Emerald700) }
        }
    }
    Spacer(Modifier.height(10.dp))
}

// ---------- একটা বিষয় ----------
@Composable
fun SunnahTopicScreen(vm: AppVm, key: String, open: (String) -> Unit, onBack: () -> Unit) {
    val t = Sunnah.byKey(key) ?: run { Page("সুন্নতের পথ", null, onBack) { Sub("এই পাতাটা পাওয়া যায়নি।") }; return }
    Page("${t.emoji} ${t.title}", t.subtitle, onBack) {
        SectionCard { Text(t.intro, fontSize = 16.sp, color = Emerald800, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(10.dp))
        val g = when (vm.prefs.gender) { com.istiqamah.app.core.Gender.MALE -> 1; com.istiqamah.app.core.Gender.FEMALE -> 2; else -> 0 }
        // v0.29: গুনে গুনে পড়ার কাউন্টার
        if (t.counter.isNotEmpty()) {
            Button(onClick = { open("sunnahcount:${t.key}") }, modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald700)) { Text("📿 গুনে গুনে পড়ুন") }
            Spacer(Modifier.height(10.dp))
        }
        TopicReminderCard(vm, t.key)
        Sections(Sunnah.ordered(t.sections, g))
        Column(Modifier.fillMaxWidth().background(SoftGold, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Text("আজ থেকে শুরু", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A6A00))
            Text(t.today, fontSize = 15.sp, color = Ink, lineHeight = 22.sp)
        }
        t.note?.let { Spacer(Modifier.height(8.dp)); Sub(it) }
        t.related?.let { r -> TextButton(onClick = { open(r) }) { Text("অ্যাপে সম্পর্কিত পাতা ›", color = Emerald700) } }
        ShareShotButton("sunnah-${t.key}") { sectionsToShot("${t.emoji} ${t.title}", t.intro, t.sections) + ShotBlock("আজ থেকে শুরু: " + t.today, 30f, true) }
        Sub(Sunnah.REVIEW)
    }
}

// ---------- v0.29: বিষয়ের কাউন্টার ----------
@Composable
fun SunnahCountScreen(vm: AppVm, key: String, open: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val t = Sunnah.byKey(key)?.takeIf { it.counter.isNotEmpty() } ?: run { LaunchedEffect(key) { onBack() }; return }
    val today = remember { Engine.today(ctx) }
    val p = vm.prefs
    val prog = remember(key) { p.wazifaProgress(today, "S:$key") }
    Page("${t.emoji} ${t.title}", "গুনে গুনে", onBack) {
        TasbihCounter(
            steps = t.counter, doneTitle = "আলহামদুলিল্লাহ — পূর্ণ ✓ আল্লাহ কবুল করুন",
            alreadyDone = "$today|S:$key" in p.dhikrDone,
            startStep = prog.first, startCount = prog.second,
            onProgress = { s, c -> p.setWazifaProgress(today, "S:$key", s, c) },
            onDone = { p.markDhikr(today, "S:$key"); vm.settingsChanged() },
        )
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { open("sunnah:$key") }) { Text("পুরো পাতা ও দলিল ›", color = Emerald700) }
    }
}

// ---------- সীরাত ও সাহাবি ----------
@Composable
fun SeerahListScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    Page("📜 সীরাত ও সাহাবিদের জীবনী", "প্রতিটা ঘটনা ছোট — শেষে আজকের শিক্ষা", onBack) {
        H("নবী করিম ﷺ-এর জীবন — ধারাবাহিক")
        Spacer(Modifier.height(6.dp))
        Seerah.LIFE.forEach { s -> PathTile("${Bn.num(s.order)}. ${s.title}", s.lesson) { open("seerah:${s.key}") } }
        H("সাহাবিদের জীবন থেকে")
        Spacer(Modifier.height(6.dp))
        Seerah.SAHABA.forEach { s -> PathTile("${s.person} — ${s.title}", s.lesson) { open("seerah:${s.key}") } }
        Sub("ঘটনাগুলো সহিহ সূত্র থেকে নিজের ভাষায় সংক্ষেপে; ইতিহাসগ্রন্থের বর্ণনা আলাদা করে লেখা। আলেমের রিভিউয়ের অপেক্ষায়।")
    }
}

@Composable
fun SeerahStoryScreen(vm: AppVm, key: String, open: (String) -> Unit, onBack: () -> Unit) {
    val s = Seerah.byKey(key) ?: run { Page("সীরাত", null, onBack) { Sub("এই পাতাটা পাওয়া যায়নি।") }; return }
    val all = Seerah.LIFE + Seerah.SAHABA
    val idx = all.indexOfFirst { it.key == key }
    Page(s.title, s.person, onBack) {
        SectionCard {
            Text(s.story, fontSize = 16.sp, color = Ink, lineHeight = 26.sp)
            Spacer(Modifier.height(6.dp))
            Sub("— ${s.ref}")
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().background(SoftGold, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Text("আজ আমার শিক্ষা", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A6A00))
            Text(s.lesson, fontSize = 15.sp, color = Ink, lineHeight = 22.sp)
        }
        Row {
            if (idx > 0) TextButton(onClick = { open("seerah:${all[idx - 1].key}") }) { Text("‹ আগের", color = Emerald700) }
            Spacer(Modifier.weight(1f))
            if (idx in 0 until all.lastIndex) TextButton(onClick = { open("seerah:${all[idx + 1].key}") }) { Text("পরের ›", color = Emerald700) }
        }
        ShareShotButton("seerah-${s.key}") {
            listOf(ShotBlock(s.title, 46f, true, 0xFF0F4D3A.toInt()), ShotBlock(s.person, 28f, color = 0xFF7A8580.toInt(), gap = 20),
                ShotBlock(s.story, 32f, gap = 10), ShotBlock("— ${s.ref}", 24f, color = 0xFF7A8580.toInt(), gap = 24),
                ShotBlock("আজ আমার শিক্ষা: ${s.lesson}", 31f, true, 0xFF9A6A00.toInt()))
        }
    }
}

// ---------- আযানের জবাব ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdhanReplyScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val p = vm.prefs
    var sel by remember { mutableStateOf(p.adhanReply) }
    Page("🕌 আযানের জবাব", "শাফায়াত, জান্নাত আর গুনাহ মাফের আমল", onBack) {
        SectionCard {
            H("আযানের সময় মনে করানো (ঐচ্ছিক)")
            Sub("বাছাই করা ওয়াক্তের শুরুতে একটা ছোট, শান্ত নোটিফিকেশন — সাথে একটা ফজিলত।")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Prayer.entries.forEach { pr ->
                    FilterChip(selected = pr in sel, onClick = {
                        sel = if (pr in sel) sel - pr else sel + pr; p.adhanReply = sel; vm.settingsChanged()
                    }, label = { Text(pr.bn) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White))
                }
            }
            Row {
                TextButton(onClick = { sel = Prayer.entries.toSet(); p.adhanReply = sel; vm.settingsChanged() }) { Text("সব ওয়াক্ত", color = Emerald700) }
                if (sel.isNotEmpty()) TextButton(onClick = { sel = emptySet(); p.adhanReply = sel; vm.settingsChanged() }) { Text("বন্ধ", color = Muted) }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("কীভাবে জবাব দেবেন")
            AdhanReply.STEPS.forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("${Bn.num(i + 1)}.", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Text(s, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("মুয়াজ্জিন বললে — আপনি বলবেন")
            AdhanReply.LINES.forEach { l ->
                Text(l.arabic, fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 36.sp, color = Emerald800, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
                l.replyArabic?.let { Text(it, fontFamily = AmiriQuran, fontSize = 18.sp, lineHeight = 32.sp, color = Gold, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth()) }
                Text("→ ${l.reply}", fontSize = 14.sp, color = Ink, lineHeight = 21.sp)
                Spacer(Modifier.height(6.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("শাহাদাতের পর — গুনাহ মাফের বাক্য")
            Text(AdhanReply.SHAHADAH_AR, fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 38.sp, color = Emerald800, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
            Text(AdhanReply.SHAHADAH_BN, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
            Sub("অর্থ: ${AdhanReply.SHAHADAH_MEANING}")
            Sub("— সহিহ মুসলিম ৩৮৬")
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("আযানের পরের দোয়া")
            Sub("আগে দরুদ শরীফ (দরুদে ইবরাহিম), তারপর —")
            Text(AdhanReply.DUA_AR, fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 38.sp, color = Emerald800, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth())
            Text(AdhanReply.DUA_BN, fontSize = 15.sp, color = Ink, lineHeight = 23.sp)
            Sub("অর্থ: ${AdhanReply.DUA_MEANING}")
            Sub("— সহিহ বুখারি ৬১৪")
        }
        Spacer(Modifier.height(10.dp))
        SectionCard {
            H("ফজিলত")
            AdhanReply.PROOFS.forEach { ProofLine(it) }
        }
        Spacer(Modifier.height(8.dp))
        Sub(AdhanReply.NOTE)
    }
}

// ---------- লুকানো: পরিবারে ইনসাফ ----------
@Composable
fun MultiMarriageScreen(vm: AppVm, open: (String) -> Unit, onBack: () -> Unit) {
    val p = vm.prefs
    if (!p.mmOn) { Page("পাতাটা বন্ধ", null, onBack) { Sub("সেটিংস → গোপনীয়তা → উন্নত থেকে চালু করলে দেখা যাবে।") }; return }
    var wife by remember { mutableStateOf(p.gender == Gender.FEMALE) }
    Page("⚖️ পরিবারে ইনসাফ", "একাধিক স্ত্রী — কুরআন, সুন্নাহ ও সাহাবিদের আলোয়", onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val c = FilterChipDefaults.filterChipColors(selectedContainerColor = Emerald700, selectedLabelColor = Color.White)
            FilterChip(selected = !wife, onClick = { wife = false }, label = { Text("স্বামীর দায়িত্ব") }, colors = c)
            FilterChip(selected = wife, onClick = { wife = true }, label = { Text("স্ত্রীর অধিকার ও করণীয়") }, colors = c)
        }
        Spacer(Modifier.height(8.dp))
        Sections(if (wife) MultiMarriage.WIFE else MultiMarriage.HUSBAND)
        Sub(MultiMarriage.NOTE)
        Sub("এই অংশ শুধু এই ফোনে — ম্যাকে যায় না, কোনো নোটিফিকেশন নেই, খোঁজার তালিকায়ও আসে না।")
    }
}
