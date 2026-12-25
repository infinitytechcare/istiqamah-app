package com.istiqamah.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.istiqamah.app.core.AzkarSet
import com.istiqamah.app.data.ContentRepo

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("আজ", Icons.Outlined.Today),
    Tab("কুরআন", Icons.AutoMirrored.Outlined.MenuBook),
    Tab("আমল", Icons.Outlined.AutoAwesome),
    Tab("ক্যালেন্ডার", Icons.Outlined.CalendarMonth),
    Tab("সেটিংস", Icons.Outlined.Settings),
)

/**
 * পুরো অ্যাপের মূল: অনবোর্ডিং, নিচের ট্যাব, আর ওপরের পূর্ণ পর্দা।
 * পূর্ণ পর্দার রুট: "azkar:MORNING" · "muhasaba" · "sins" · "weekly" · "battery" · "home" · "keys" · "prime" · "jamaat" · "reader[:পৃষ্ঠা]" · "fasting" · "zakat" · "hajj" · "iman" · "lesson:KEY" · "akhirah" · "ihsan" · "akhlaq[:KEY]" · "family" · "ilm" · "deen" · "companions" · "questions" · "masail:KEY"
 */
@Composable
fun App(
    vm: AppVm,
    openContentId: String?,
    onContentOpened: () -> Unit,
    openRoute: String?,
    onRouteOpened: () -> Unit,
    requestUnlock: (() -> Unit) -> Unit,
) {
    if (!vm.onboarded) {
        OnboardingScreen(vm)
        return
    }
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var content by remember { mutableStateOf<String?>(null) }
    var route by remember { mutableStateOf<String?>(null) }
    // v0.26: পেছনের পাতার তালিকা — "ফিরে যান" এখন আগের পাতায় যায়, সরাসরি মূল পর্দায় নয়
    val stack = remember { androidx.compose.runtime.mutableStateListOf<String>() }

    // নোটিফিকেশন থেকে এলে সরাসরি আয়াত বা স্ক্রিন খুলি
    LaunchedEffect(openContentId) {
        if (openContentId != null) {
            content = openContentId
            onContentOpened()
        }
    }
    LaunchedEffect(openRoute) {
        if (openRoute != null) {
            content = null
            stack.clear()
            route = openRoute
            onRouteOpened()
        }
    }
    // গোপন অংশ আবার তালাবদ্ধ হলে (অ্যাপ থেকে বের হলে) পর্দা বন্ধ
    LaunchedEffect(vm.privateUnlocked) {
        if (!vm.privateUnlocked && route == "sins") route = null
        // "আমার সংগ্রাম" নিজেই তালার পর্দা দেখায় — খোলা থাকলেও তালা পড়লে ভেতরের লেখা সরে যায়
    }

    val open: (String) -> Unit = { r -> route?.let { cur -> if (cur != r) stack.add(cur) }; route = r }
    val back: () -> Unit = { route?.let { ScrollMemory.forget(it) }; route = stack.removeLastOrNull() }
    /** নির্দিষ্ট তালিকা-পাতায় ফেরা — সেটা পেছনে থাকলে সেখানেই, নইলে সরাসরি */
    fun backTo(target: String) {
        route?.let { ScrollMemory.forget(it) }
        val i = stack.lastIndexOf(target)
        if (i >= 0) { while (stack.size > i) stack.removeAt(stack.lastIndex) }
        route = target
    }
    val item = content?.let { ContentRepo.byId(ctx, it) }
    val r = route
    androidx.compose.runtime.CompositionLocalProvider(LocalScreenKey provides (if (item != null) "content:${item.id}" else r ?: "tab:$tab")) {
    when {
        item != null -> ContentDetail(item) { ScrollMemory.forget("content:${item.id}"); content = null }
        r == "battery" -> BatteryGuide(vm, back)
        r != null && r.startsWith("azkar:") -> {
            val set = runCatching { AzkarSet.valueOf(r.removePrefix("azkar:")) }.getOrDefault(AzkarSet.MORNING)
            AzkarScreen(vm, set, back, onWazifa = if (set == AzkarSet.MORNING || set == AzkarSet.EVENING) ({ open("wazifa") }) else null)
        }
        r == "muhasaba" -> MuhasabaScreen(vm, requestUnlock, back)
        r != null && r.startsWith("muhasaba:") -> MuhasabaScreen(vm, requestUnlock, back,
            runCatching { java.time.LocalDate.parse(r.removePrefix("muhasaba:")) }.getOrNull())
        // v0.19: আমার পথ
        r == "path" -> PathHubScreen(vm, open, back)
        // v0.20
        r == "wazifa" -> WazifaListScreen(vm, open, back)
        r != null && r.startsWith("wazifa:") -> WazifaScreen(vm, r.removePrefix("wazifa:"), open) { backTo("wazifa") }
        r == "tabligh" -> TablighScreen(vm, open, back)
        r == "daily" -> DailyHelpersScreen(vm, open, back)
        r == "struggle" -> StruggleScreen(vm, requestUnlock, open, back)
        r == "qlessons" -> QuranLessonsScreen(vm, open, back)
        r != null && r.startsWith("qlesson:") -> QuranLessonScreen(vm, r.removePrefix("qlesson:"), open) { backTo("qlessons") }
        r == "asl" -> AslThikanaScreen(vm, open, back)
        r == "fazail" -> SurahFazailScreen(vm, open, back)
        r == "ghusl" -> GhuslScreen(vm, open, back)
        r == "joy" -> JoyScreen(vm, open, back)
        r == "forbidden" -> ForbiddenScreen(vm, open, back)
        r == "khutbah" -> KhutbahScreen(vm, open, back)
        // v0.28
        r == "sunnah" -> SunnahHubScreen(vm, open, back)
        r != null && r.startsWith("sunnahcount:") -> SunnahCountScreen(vm, r.removePrefix("sunnahcount:"), open) { backTo("sunnah:" + r.removePrefix("sunnahcount:")) }
        r != null && r.startsWith("sunnah:") -> SunnahTopicScreen(vm, r.removePrefix("sunnah:"), open) { backTo("sunnah") }
        r == "seerah" -> SeerahListScreen(vm, open, back)
        r != null && r.startsWith("seerah:") -> SeerahStoryScreen(vm, r.removePrefix("seerah:"), open) { backTo("seerah") }
        r == "adhan" -> AdhanReplyScreen(vm, open, back)
        r == "mm" -> MultiMarriageScreen(vm, open, back)
        r == "search" -> SearchScreen(vm, open, back)
        r == "mosquetimes" -> MosqueTimesScreen(vm, open, back)
        r == "travel" -> TravelScreen(vm, open, back)
        r == "meds" -> MedicineScreen(vm, open, back)
        r == "heart" -> HeartScreen(vm, open, back)
        r == "takbir" -> TakbirScreen(vm, open, back)
        r == "guide" -> GuideListScreen(vm, open, back)
        r != null && r.startsWith("guide:") -> GuideScreen(vm, r.removePrefix("guide:"), open) { backTo("guide") }
        r != null && r.startsWith("dhikr:") -> {
            // v0.21: "dhikr:SET@PRAYER" — নোটিফিকেশন থেকে এলে কোন নামাজের ঘরে টিক যাবে
            val (sName, pName) = r.removePrefix("dhikr:").split("@").let { it[0] to it.getOrNull(1) }
            val set = runCatching { com.istiqamah.app.core.DhikrSet.valueOf(sName) }.getOrDefault(com.istiqamah.app.core.DhikrSet.AFTER_PRAYER_EASY)
            val pr = pName?.let { n -> runCatching { com.istiqamah.app.core.Prayer.valueOf(n) }.getOrNull() }
            DhikrScreen(vm, set, open, pr, back)
        }
        r == "sins" -> SinsScreen(vm, back)
        r == "weekly" -> WeeklyScreen(vm, back)
        r == "home" -> HomeAloneScreen(vm, open, back)
        r == "keys" -> EaseKeysScreen(onOpenContent = { content = it }, onBack = back)
        r == "prime" -> PrimeScreen(vm, back)
        r == "jamaat" -> JamaatScreen(vm, open, back)
        r == "fasting" -> FastingScreen(vm, back)
        r == "zakat" -> ZakatScreen(vm, open, back)
        r == "hajj" -> HajjScreen(vm, back)
        r == "iman" -> ImanHomeScreen(vm, open, back)
        r != null && r.startsWith("lesson:") -> ImanLessonScreen(vm, r.removePrefix("lesson:"), open) { backTo("iman") }
        r == "akhirah" -> AkhirahScreen(vm, open, back)
        r == "ihsan" -> IhsanScreen(vm, open, back)
        r == "akhlaq" -> AkhlaqScreen(vm, open, back)
        r == "family" -> FamilyScreen(vm, open, back)
        r == "ilm" -> IlmScreen(vm, open, back)
        r == "body" -> BodyScreen(vm, open, back)
        r == "water" -> WaterScreen(vm, back)
        r != null && r.startsWith("surah:") -> SurahRouteScreen(vm, r.removePrefix("surah:").toIntOrNull() ?: 1, back)
        r == "deen" -> DeenHubScreen(vm, open, back)
        r == "companions" -> CompanionsScreen(vm, open, back)
        r == "questions" -> QuestionsScreen(vm, back)
        r == "sync" -> MacSyncScreen(vm, back)
        r != null && r.startsWith("masail:") -> MasailLessonScreen(vm, r.removePrefix("masail:"), open) { backTo("deen") }
        r != null && r.startsWith("akhlaq:") -> AkhlaqAreaScreen(vm, r.removePrefix("akhlaq:"), open) { backTo("akhlaq") }
        r != null && (r == "reader" || r.startsWith("reader:")) -> QuranReaderScreen(vm, r.removePrefix("reader").removePrefix(":").toIntOrNull(), back)
        else -> Scaffold(
            containerColor = Cream,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, null) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Emerald800, selectedTextColor = Emerald800, indicatorColor = Emerald50,
                            ),
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
                when (tab) {
                    0 -> TodayScreen(vm, onOpenContent = { content = it }, open = open)
                    1 -> QuranHomeScreen(vm, open)
                    2 -> AmalScreen(vm, open, requestUnlock)
                    3 -> CalendarScreen(vm, open)
                    4 -> SettingsScreen(vm, onOpenBattery = { open("battery") }, requestUnlock = requestUnlock, onOpenProfile = { open("jamaat") }, onOpenSync = { open("sync") }, open = open)
                }
            }
        }
    }
    }
}
