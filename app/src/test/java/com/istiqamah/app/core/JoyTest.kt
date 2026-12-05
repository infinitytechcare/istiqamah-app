package com.istiqamah.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JoyTest {
    @Test fun catalog() {
        val c = Joy.CARDS
        println("joy cards: " + c.size + " " + JoyType.entries.map { t -> t.name + "=" + c.count { it.type == t } })
        assertTrue(c.size >= 60)
        assertEquals(c.size, c.map { it.key }.toSet().size)
        JoyType.entries.forEach { t -> assertTrue(t.name, c.count { it.type == t } >= 6) }
        c.forEach { assertTrue(it.key, it.title.isNotBlank() && it.story.length > 40 && it.lesson.isNotBlank() && it.ref.isNotBlank()) }
        // লোককথা কখনো হাদিসের মান পায় না, আর হাদিস কখনো লোককথা নয়
        assertTrue(c.filter { it.type == JoyType.FOLK }.all { it.grade == JoyGrade.FOLK })
        assertTrue(c.filter { it.type != JoyType.FOLK }.none { it.grade == JoyGrade.FOLK })
        // মতভেদপূর্ণগুলোর রেফারেন্সে তা লেখা
        c.filter { it.grade == JoyGrade.DISPUTED }.forEach { assertTrue(it.key, it.ref.contains("দুর্বল") || it.ref.contains("মুরসাল")) }
        assertTrue(Joy.PRINCIPLES.none { it.weak } && Joy.LIMITS.size >= 4)
    }

    @Test fun dailyRotation() {
        val d = LocalDate.of(2026, 12, 5)
        val order = Joy.interleaved()
        assertEquals(Joy.CARDS.toSet(), order.toSet())
        // পুরো চক্রে প্রতিটা একবার, পরপর দুই দিন আলাদা কার্ড
        val cycle = (0 until order.size).map { Joy.forDay(d.plusDays(it.toLong())).key }
        assertEquals(order.size, cycle.toSet().size)
        (0 until 30).forEach { assertNotEquals(Joy.forDay(d.plusDays(it.toLong())).key, Joy.forDay(d.plusDays(it + 1L)).key) }
        // প্রথম দিকে ধরন পালা করে আসে
        assertEquals(JoyType.entries.toList(), order.take(4).map { it.type })
    }
}
