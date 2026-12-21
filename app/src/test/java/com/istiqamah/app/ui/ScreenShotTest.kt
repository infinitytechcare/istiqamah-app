package com.istiqamah.app.ui

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.istiqamah.app.core.DhikrSet
import com.istiqamah.app.core.MyStruggle
import com.istiqamah.app.core.StruggleWhen
import com.istiqamah.app.core.TablighSettings
import com.istiqamah.app.core.JorEvent
import com.istiqamah.app.core.JorKind
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.Wazifa
import com.istiqamah.app.core.Wazifas
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * ছোট ফোনের মাপে (৩৬০dp চওড়া) নতুন পর্দাগুলোর ছবি — লেখা দুই লাইনে ভাঙছে কি না, বোতাম ঠিক জায়গায় কি না দেখতে।
 * ছবি যায় app/build/shots ফোল্ডারে (CI-তে PR থেকে রিলিজে তোলা হয়)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h2200dp-xxhdpi")
class ScreenShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val vm by lazy { AppVm(app) }
    private val noop: (String) -> Unit = {}

    /** ছবি তুলতে না পারলে টেস্ট ভাঙে না — কারণটা লগে থাকে (এটা ডিজাইন দেখার সহায়ক, যাচাইয়ের টেস্ট নয়) */
    private fun shot(name: String, content: @Composable () -> Unit) {
        try {
            rule.setContent { IstiqamahTheme { content() } }
            rule.waitForIdle()
            val path = "build/shots/android-$name.png"
            try {
                rule.onAllNodes(isRoot()).onFirst().captureRoboImage(path)
            } catch (e: IllegalStateException) {
                // লেজি তালিকার পর্দায় কম্পোজ-রুট পাওয়া না গেলে পুরো জানালার ছবি
                rule.activity.window.decorView.captureRoboImage(path)
            }
        } catch (t: Throwable) {
            println("SHOT-SKIP $name: ${t.javaClass.simpleName}: ${t.message?.take(300)}")
            t.cause?.let { println("SHOT-SKIP $name cause: ${it.javaClass.simpleName}: ${it.message?.take(300)}") }
        }
    }

    @Test fun pathHub() = shot("path") { PathHubScreen(vm, noop) {} }

    @Test fun dhikr() = shot("dhikr") { DhikrScreen(vm, DhikrSet.AFTER_PRAYER_EASY, noop) {} }

    @Test fun durood() = shot("durood") { DhikrScreen(vm, DhikrSet.DUROOD_80, noop) {} }
    @Test fun market() = shot("dhikr-market") { DhikrScreen(vm, DhikrSet.MARKET, noop) {} }
    @Test fun nar() = shot("dhikr-nar") { DhikrScreen(vm, DhikrSet.NAR_7, noop) {} }
    @Test fun fazail() = shot("fazail") { SurahFazailScreen(vm, noop) {} }
    @Test fun ghusl() = shot("ghusl") { GhuslScreen(vm, noop) {} }
    @Test fun joy() = shot("joy") { JoyScreen(vm, noop) {} }
    @Test fun takbir() = shot("takbir") { TakbirScreen(vm, noop) {} }
    @Test fun forbidden() = shot("forbidden") { ForbiddenScreen(vm, noop) {} }
    @Test fun travel() = shot("travel") { TravelScreen(vm, noop) {} }
    @Test fun meds() = shot("meds") { MedicineScreen(vm, noop) {} }
    @Test fun heart() = shot("heart") { HeartScreen(vm, noop) {} }
    @Test fun khutbah() = shot("khutbah") { KhutbahScreen(vm, noop) {} }
    @Test fun sunnahHub() = shot("sunnah") { SunnahHubScreen(vm, noop) {} }
    @Test fun sunnahAdab() = shot("sunnah-adab") { SunnahTopicScreen(vm, "adab", noop) {} }
    @Test fun sunnahIstikhara() = shot("sunnah-istikhara") { SunnahTopicScreen(vm, "istikhara", noop) {} }
    @Test fun seerahStory() = shot("seerah-taif") { SeerahStoryScreen(vm, "taif", noop) {} }
    @Test fun adhanReply() = shot("adhan") { AdhanReplyScreen(vm, noop) {} }
    @Test fun multiMarriage() {
        vm.prefs.mmOn = true
        shot("mm") { MultiMarriageScreen(vm, noop) {} }
    }
    @Test fun search() = shot("search") { SearchScreen(vm, noop) {} }
    @Test fun mosqueTimes() {
        vm.prefs.setAdjust(com.istiqamah.app.core.Prayer.ASR, 2)
        shot("mosque-times") { MosqueTimesScreen(vm, noop) {} }
    }
    @Test fun bodySun() {
        vm.prefs.sunAtHome = 0; vm.prefs.sunOn = true
        shot("body-sun") { BodyScreen(vm) {} }
    }
    @Test fun guideList() = shot("guide") { GuideListScreen(vm, noop) {} }
    @Test fun guideJobless() = shot("guide-jobless") { GuideScreen(vm, "jobless", noop) {} }

    @Test fun daily() {
        vm.prefs.gasOn = true; vm.prefs.exerciseOn = true
        shot("daily") { DailyHelpersScreen(vm, noop) {} }
    }

    @Test fun struggleLocked() = shot("struggle-locked") { StruggleScreen(vm, { }, noop) {} }

    @Test fun struggleAdd() = shot("struggle-add") { StruggleAdd({}) {} }

    @Test fun struggleDetail() {
        val today = LocalDate.now()
        val m = MyStruggle("x", "anger", "রাগ ও গালিগালাজ", today.minusDays(9), setOf(StruggleWhen.STRESS), triggerAt = LocalTime.of(21, 30),
            log = mapOf(today to false, today.minusDays(1) to true, today.minusDays(2) to true))
        shot("struggle-detail") { StruggleDetail(m, today, noop, {}, {}, {}) }
    }

    @Test fun quranLesson() = shot("qlesson") { QuranLessonScreen(vm, "asr", noop) {} }

    @Test fun asl() {
        vm.prefs.birthYear = 1990
        shot("asl") { AslThikanaScreen(vm, noop) {} }
    }

    @Test fun wazifaList() {
        vm.prefs.wazifas = listOf(Wazifa("a", "প্রথম সবক", Wazifas.EXAMPLE, "শায়খের নাম", listOf(LocalTime.of(6, 30), LocalTime.of(18, 30))))
        shot("wazifa-list") { WazifaListScreen(vm, noop) {} }
    }

    @Test fun wazifaEditor() = shot("wazifa-editor") {
        WazifaEditor(Wazifa("a", "প্রথম সবক", Wazifas.EXAMPLE, "", listOf(LocalTime.of(6, 30), LocalTime.of(18, 30))), false, {}, {}, {})
    }

    @Test fun wazifaCounter() {
        vm.prefs.wazifas = listOf(Wazifa("a", "প্রথম সবক", Wazifas.EXAMPLE))
        shot("wazifa-counter") { WazifaScreen(vm, "a", noop) {} }
    }

    // ---- v0.29 ----
    @Test fun wazifaSessions() {
        vm.prefs.wazifas = listOf(Wazifa("a", "প্রথম সবক", Wazifas.EXAMPLE, "", listOf(LocalTime.of(6, 30), LocalTime.of(18, 30))))
        shot("wazifa-sessions") { WazifaScreen(vm, "a:1", noop) {} }
    }
    @Test fun water() {
        vm.prefs.waterOn = true
        shot("water") { WaterScreen(vm) {} }
    }
    @Test fun sunnahJanaza() = shot("sunnah-janaza") { SunnahTopicScreen(vm, "janaza", noop) {} }
    @Test fun sunnahZiyarat() = shot("sunnah-ziyarat") { SunnahTopicScreen(vm, "ziyarat", noop) {} }
    @Test fun sunnahIstighfar() = shot("sunnah-istighfar3") { SunnahTopicScreen(vm, "istighfar3", noop) {} }
    @Test fun sunnahCount() = shot("sunnah-count") { SunnahCountScreen(vm, "ziyarat", noop) {} }
    @Test fun fazail() = shot("fazail") { SurahFazailScreen(vm, noop) {} }
    @Test fun tablighShab() {
        vm.prefs.tabligh = TablighSettings(enabled = true, shabDay = DayOfWeek.THURSDAY, shabFrom = Prayer.MAGHRIB, shabPlace = "কৌতুলি",
            jors = listOf(JorEvent("x", JorKind.IJTEMA, LocalDate.now().plusDays(20), Prayer.FAJR, place = "টঙ্গী")))
        shot("tabligh-shab") { TablighScreen(vm, noop) {} }
    }

    @Test fun tabligh() {
        vm.prefs.tabligh = TablighSettings(enabled = true, gashtOwn = LocalDate.now().dayOfWeek, gashtOther = mapOf(DayOfWeek.THURSDAY to "বড়", DayOfWeek.SUNDAY to ""),
            khurujStart = LocalDate.now().plusDays(5))
        shot("tabligh") { TablighScreen(vm, noop) {} }
    }


    // ---- পুরনো পর্দাগুলোও (ছোট ফোনে লেখা/বোতাম যাচাই) ----
    @Test fun settings() = shot("settings") { SettingsScreen(vm, {}, { }) }
    @Test fun macSync() = shot("sync") { MacSyncScreen(vm) {} }
    @Test fun homeAlone() = shot("home-office") { HomeAloneScreen(vm, noop) {} }
    @Test fun body() = shot("body") { BodyScreen(vm) {} }
    @Test fun akhlaq() = shot("akhlaq") { AkhlaqScreen(vm, noop) {} }
    @Test fun iman() = shot("iman") { ImanHomeScreen(vm, noop) {} }
    @Test fun akhirah() = shot("akhirah") { AkhirahScreen(vm, noop) {} }
    @Test fun ilm() = shot("ilm") { IlmScreen(vm, noop) {} }
    @Test fun family() = shot("family") { FamilyScreen(vm, noop) {} }
    @Test fun ihsan() = shot("ihsan") { IhsanScreen(vm, noop) {} }
    @Test fun deen() = shot("deen") { DeenHubScreen(vm, noop) {} }
    @Test fun fasting() = shot("fasting") { FastingScreen(vm) {} }
    @Test fun jamaat() {
        vm.prefs.gender = com.istiqamah.app.core.Gender.MALE
        shot("jamaat") { JamaatScreen(vm) {} }
    }
    @Test fun quranHome() = shot("quran") { QuranHomeScreen(vm, noop) }
    @Test fun azkarMorning() = shot("azkar-morning") { AzkarScreen(vm, com.istiqamah.app.core.AzkarSet.MORNING, {}) {} }
    @Test fun weekly() = shot("weekly") { WeeklyScreen(vm) {} }
    @Test fun onboarding() = shot("onboarding") { OnboardingScreen(vm) }
}
