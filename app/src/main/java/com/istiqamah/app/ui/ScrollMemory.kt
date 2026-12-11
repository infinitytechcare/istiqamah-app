package com.istiqamah.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * v0.26: ভেতরের পাতা থেকে ফিরলে আগের পাতা ঠিক যেখানে ছিল সেখানেই থাকে।
 * প্রতিটা পাতার (রুট বা ট্যাব) স্ক্রল অবস্থা এখানে জমা থাকে; পেছনে গিয়ে পাতা বন্ধ হলে মুছে যায়,
 * যাতে নতুন করে খুললে ওপর থেকে শুরু হয়।
 */
object ScrollMemory {
    private val scroll = HashMap<String, ScrollState>()
    private val lazy = HashMap<String, LazyListState>()

    fun scroll(key: String): ScrollState = scroll.getOrPut(key) { ScrollState(0) }
    fun lazy(key: String): LazyListState = lazy.getOrPut(key) { LazyListState() }

    /** এই পাতা (আর তার ভেতরের অংশ) ভুলে যাও */
    fun forget(key: String) {
        scroll.keys.removeAll { it == key || it.startsWith("$key#") }
        lazy.keys.removeAll { it == key || it.startsWith("$key#") }
    }
}

/** এখন কোন পাতা — App এটা দেয় (রুট, নইলে "tab:N") */
val LocalScreenKey = staticCompositionLocalOf<String?> { null }

/** পাতার মূল স্ক্রল — ফিরে এলে আগের জায়গায় */
@Composable
fun rememberRouteScroll(part: String = ""): ScrollState {
    val k = LocalScreenKey.current ?: return rememberScrollState()
    return remember(k, part) { ScrollMemory.scroll(if (part.isEmpty()) k else "$k#$part") }
}

/** লম্বা তালিকার (LazyColumn) জন্য একই কাজ */
@Composable
fun rememberRouteLazy(part: String = ""): LazyListState {
    val k = LocalScreenKey.current ?: return rememberLazyListState()
    return remember(k, part) { ScrollMemory.lazy(if (part.isEmpty()) k else "$k#$part") }
}
