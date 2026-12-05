package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidanceTest {
    @Test fun everyCardIsComplete() {
        val all = Guidance.ALL
        assertTrue(all.size >= 12)
        assertEquals(all.size, all.map { it.key }.toSet().size)
        all.forEach { g ->
            assertTrue(g.key, g.consolation.isNotBlank() && g.proofs.size >= 3 && g.steps.size >= 4 && g.avoid.size >= 3)
            assertTrue(g.key, g.proofs.all { it.ref.isNotBlank() } && g.example.ref.isNotBlank())
            assertTrue(g.key, g.dua.arabic.isNotBlank() && g.dua.meaning.isNotBlank() && g.dua.ref.isNotBlank())
            assertTrue(g.key, g.seekHelp.isNotBlank() && g.keywords.size >= 5)
            // মূল দলিলগুলো সহিহ/হাসান — দুর্বল নয়
            assertTrue(g.key, g.proofs.none { it.weak })
            g.related?.takeIf { it.startsWith("masail:") }?.let { assertNotNull(it, Masail.byKey(it.removePrefix("masail:"))) }
        }
    }

    @Test fun searchFindsTheRightCard() {
        assertEquals("jobless", Guidance.search("আমার চাকরি নেই").first().key)
        assertEquals("debt", Guidance.search("অনেক ঋণ হয়ে গেছে").first().key)
        assertEquals("spouse", Guidance.search("স্ত্রীর সাথে ঝগড়া").first().key)
        assertEquals("worry", Guidance.search("খুব টেনশন লাগে").first().key)
        assertEquals("sin", Guidance.search("porn addiction").first().key)
        assertEquals(Guidance.ALL.size, Guidance.search("  ").size)
        assertTrue(Guidance.search("ক্রিকেট").isEmpty())
    }
}
