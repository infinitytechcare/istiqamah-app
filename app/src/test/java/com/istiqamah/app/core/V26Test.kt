package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {
    private fun first(q: String) = AppSearch.search(q).firstOrNull()?.route

    @Test fun findsPagesByCommonWords() {
        assertEquals("forbidden", first("ইশরাক"))
        assertEquals("travel", first("সফর"))
        assertEquals("meds", first("ওষুধ"))
        assertEquals("tabligh", first("গাশত"))
        assertEquals("khutbah", first("খুতবা"))
        assertTrue(AppSearch.search("কুরসি").any { it.route.startsWith("dhikr:") })
        assertTrue(AppSearch.search("দরুদ শরীফ").isNotEmpty() || AppSearch.search("দরুদ").isNotEmpty())
        assertTrue(AppSearch.search("travel").any { it.route == "travel" })
    }

    @Test fun spellingVariantsMatch() {
        assertEquals(AppSearch.norm("শরীফ"), AppSearch.norm("শরিফ"))
        assertEquals(AppSearch.norm("দোয়া"), AppSearch.norm("দোযা"))
        assertTrue(AppSearch.search("জিয়ারত").any { it.route == "heart" })
        assertTrue(AppSearch.search("জিযারত").any { it.route == "heart" })
    }

    @Test fun includesGuidesAndMasailAndEmptyQuery() {
        assertTrue(AppSearch.search("ঋণ").any { it.route == "guide:debt" })
        assertTrue(AppSearch.ALL.any { it.route.startsWith("masail:") })
        assertTrue(AppSearch.search("   ").isEmpty())
        assertTrue(AppSearch.search("zzzzqqq").isEmpty())
        // সব রুট খালি নয়
        assertTrue(AppSearch.ALL.all { it.route.isNotBlank() && it.title.isNotBlank() })
    }
}

class KhutbahTest {
    @Test fun secondKhutbahHasQuranAndRefs() {
        val k = Khutbah.SECOND
        assertTrue(k.size >= 7)
        assertTrue(k.all { it.arabic.isNotBlank() && it.pron.isNotBlank() && it.meaning.isNotBlank() })
        assertEquals(setOf("সূরা আল-আহযাব ৩৩:৫৬", "সূরা আন-নাহল ১৬:৯০"), k.filter { it.isQuran }.mapNotNull { it.ref }.toSet())
        assertTrue(Khutbah.ADAB.none { it.weak } && Khutbah.NOTE.contains("প্রচলিত"))
    }
}

class CounterCueTest {
    private val s = TasbihStep("", "লা ইলাহা ইল্লাল্লাহ", 100, cueEvery = 33, cue = "মুহাম্মাদুর রাসুলুল্লাহ যোগ করুন")

    @Test fun signals() {
        assertEquals(CounterSignal.CUE, CounterCue.after(s, 33, false, setOf(50)))
        assertEquals(CounterSignal.MARK, CounterCue.after(s, 50, false, setOf(50)))
        assertNull(CounterCue.after(s, 51, false, setOf(50)))
        assertEquals(CounterSignal.STEP_DONE, CounterCue.after(s, 100, false, setOf(50)))
        assertEquals(CounterSignal.ALL_DONE, CounterCue.after(s, 100, true, setOf(50)))
        assertEquals(CounterSignal.CUE, CounterCue.after(s, 66, false, emptySet()))
        assertNull(CounterCue.after(s.copy(cueEvery = 0), 33, false, emptySet()))
    }

    @Test fun wazifaCarriesCue() {
        val w = Wazifa("x", "t", listOf(WazifaItem("লা ইলাহা", 200, 33, "যোগ করুন"), WazifaItem("আল্লাহ", 100)))
        val st = w.steps()
        assertEquals(33, st[0].cueEvery); assertEquals("যোগ করুন", st[0].cue); assertEquals(0, st[1].cueEvery)
        val c = Wazifas.clean(w.copy(items = listOf(WazifaItem("a", 10, 50, "  x  "))))
        assertEquals(10, c.items[0].cueEvery); assertEquals("x", c.items[0].cue)
    }
}
