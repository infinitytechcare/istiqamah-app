package com.istiqamah.mac

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.istiqamah.app.core.Bn
import kotlinx.coroutines.delay
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.time.ZonedDateTime

// =====================================================================
// ইস্তিকামাহ — ম্যাকের মেনু বার অ্যাপ
// মেনু বারে চাঁদ; ক্লিকে আজকের ওয়াক্ত, চিহ্ন দেওয়া, সেটিংস।
// ওয়াক্ত/জামাতে কোণে ছোট জানালা; শেষ ২০ মিনিটে পুরো পর্দা।
// =====================================================================

private fun FrameWindowScope.bringToFront() {
    runCatching {
        val d = Desktop.getDesktop()
        if (d.isSupported(Desktop.Action.APP_REQUEST_FOREGROUND)) d.requestForeground(true)
    }
    window.toFront()
    window.requestFocus()
}

fun main() {
    System.setProperty("apple.awt.application.name", "Istiqamah")
    // ডকে আইকন নয় — শুধু মেনু বার (প্যাকেজে LSUIElement; ডেভেলপমেন্টে এটা)
    System.setProperty("apple.awt.UIElement", "true")
    application(exitProcessOnExit = true) { IstiqamahMac() }
}

@Composable
private fun ApplicationScope.IstiqamahMac() {
    val app = remember { MacApp() }

    // পুরো পর্দার ডাক খোলা থাকলে Cmd+Q / ডক থেকে Quit কাজ করে না
    LaunchedEffect(Unit) {
        runCatching {
            Desktop.getDesktop().setQuitHandler { _, response ->
                if (app.blocking) response.cancelQuit() else response.performQuit()
            }
        }
    }

    LaunchedEffect(Unit) {
        System.getenv("ISTIQAMAH_DEMO")?.let { delay(1500); app.demo(it) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            app.tick(ZonedDateTime.now())
            delay(15_000)
        }
    }

    val today = app.now.toLocalDate()
    Tray(
        icon = remember(app.pending) { CrescentPainter(dot = app.pending) },
        tooltip = "ইস্তিকামাহ — ${app.summary}",
        onAction = { app.showToday = true },
        menu = {
            if (app.summary.isNotBlank()) Item(app.summary, enabled = false, onClick = {})
            Separator()
            for (w in app.windows[today].orEmpty()) {
                val st = app.status(today, w.prayer)
                val mark = when {
                    st != null -> "✓ "
                    w.contains(app.now) -> "● "
                    else -> "   "
                }
                val label = "$mark${w.prayer.bn}  ${Bn.time(w.start.toLocalTime())}" + (st?.let { " · ${statusLabel(it, app.settings.gender)}" } ?: "")
                val started = !app.now.isBefore(w.start)
                if (started) {
                    Menu(label) {
                        for (c in statusChoices(app.settings.gender)) {
                            Item(statusLabel(c, app.settings.gender), onClick = { app.mark(today, w.prayer, c) })
                        }
                        if (st != null) {
                            Separator()
                            Item("চিহ্ন মুছে দিন", onClick = { app.mark(today, w.prayer, null) })
                        }
                    }
                } else {
                    Item(label, enabled = false, onClick = {})
                }
            }
            Separator()
            Item("আজকের নামাজ…", onClick = { app.showToday = true })
            // v1.5: পানি — এক ক্লিকে গ্লাস যোগ (ফোনের হিসাবের সাথে মেলে)
            if (app.settings.water != null) Item(
                "💧 এক গ্লাস পান করেছি (আজ ${com.istiqamah.app.core.Bn.num(MacEngine.glassesToday(app.settings, app.now.toLocalDate()))})",
                onClick = { app.drankWater() },
            )
            Item("সেটিংস…", onClick = { app.showSettings = true })
            Item(if (app.pair.paired) "ফোন: ${app.pair.phoneName ?: "জোড়া লাগানো"} ✓" else "ফোনের সাথে সিঙ্ক…", onClick = { app.showPair = true })
            // v1.4.2: সেটিংসে চালু থাকলে — আটকে যাওয়া অ্যাপ এক ক্লিকে বন্ধ করে আবার চালু
            if (app.settings.restartApps) {
                Separator()
                for (a in RestartApps.LIST) {
                    val busy = app.restarting == a.name
                    Item(if (busy) "🔄 ${a.name} রিস্টার্ট হচ্ছে…" else "🔄 ${a.name} রিস্টার্ট করুন", enabled = app.restarting == null, onClick = { app.restartApp(a) })
                }
            }
            Separator()
            Item("বন্ধ করুন", enabled = !app.blocking, onClick = { exitApplication() })
        },
    )

    if (app.showToday) {
        Window(
            onCloseRequest = { app.showToday = false }, title = "আজকের নামাজ — ইস্তিকামাহ",
            state = rememberWindowState(size = DpSize(440.dp, 720.dp), position = WindowPosition(Alignment.Center)),
        ) {
            LaunchedEffect(Unit) { bringToFront() }
            MacTheme { TodayScreen(app) }
        }
    }

    if (app.showSettings) {
        Window(
            onCloseRequest = { app.showSettings = false }, title = "সেটিংস — ইস্তিকামাহ",
            state = rememberWindowState(size = DpSize(520.dp, 760.dp), position = WindowPosition(Alignment.Center)),
        ) {
            LaunchedEffect(Unit) { bringToFront() }
            MacTheme { SettingsScreen(app) }
        }
    }

    if (app.showPair) {
        Window(
            onCloseRequest = { app.showPair = false }, title = "ফোনের সাথে সিঙ্ক — ইস্তিকামাহ",
            state = rememberWindowState(size = DpSize(460.dp, 720.dp), position = WindowPosition(Alignment.Center)),
        ) {
            LaunchedEffect(Unit) { bringToFront() }
            MacTheme { PairScreen(app) }
        }
    }

    // কোণের ডাক — একসাথে সর্বোচ্চ ২টা, একটার নিচে আরেকটা
    app.calls.takeLast(2).forEachIndexed { i, call ->
        key(call.id) {
            CallWindow(app, call, index = i)
        }
    }

    // ছোট কার্ড — কোণের ডাক থাকলে সেগুলোর নিচে
    app.toast?.let { t ->
        key(t.id) { ToastWindow(app, t, below = app.calls.takeLast(2).size * 510) }
    }

    app.fullScreen?.let { call ->
        key(call.id) { FullScreenWindows(app, call) }
    }
}

/** একটা পর্দার পরিচয় আর সীমা — মনিটর লাগানো/খোলা হলে তালিকা বদলায় */
private data class Screen(val id: String, val x: Int, val y: Int, val w: Int, val h: Int)

private fun screens(): List<Screen> = runCatching {
    GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { d ->
        val b = d.defaultConfiguration.bounds
        Screen(d.iDstring + "@" + b.x + "," + b.y, b.x, b.y, b.width, b.height)
    }
}.getOrDefault(emptyList())

/**
 * v1.4: পুরো পর্দার ডাক — প্রতিটি মনিটরে একটা করে সীমানাহীন, সবার ওপরে থাকা জানালা।
 * আগে AWT-এর "এক্সক্লুসিভ ফুল স্ক্রিন" (setFullScreenWindow) ব্যবহার হতো — সেটা ডিসপ্লে দখল করে,
 * আর বাড়তি মনিটর থাকলে ডাক শেষ হওয়ার পরও সেটা আটকে থাকত (খুলে আবার লাগানো পর্যন্ত)।
 * এখন কোনো ডিসপ্লে দখল হয় না: জানালা বন্ধ হলেই সব মনিটর আগের মতো।
 */
@Composable
private fun FullScreenWindows(app: MacApp, call: ActiveCall) {
    var list by remember { mutableStateOf(screens()) }
    // মনিটর লাগানো/খোলা হলে নতুন তালিকা
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000)
            val now = screens()
            if (now.isNotEmpty() && now != list) list = now
        }
    }
    val fallback = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
    val shown = list.ifEmpty { listOf(Screen("main", fallback.x, fallback.y, fallback.width, fallback.height)) }
    shown.forEach { sc ->
        key(sc.id) {
            Window(
                // ✕/Cmd+W দিয়ে বন্ধ হয় না — একটা বোতাম বেছে নিতে হয়
                onCloseRequest = {}, title = "ইস্তিকামাহ",
                undecorated = true, alwaysOnTop = true, resizable = false,
                state = remember { WindowState(position = WindowPosition(sc.x.dp, sc.y.dp), size = DpSize(sc.w.dp, sc.h.dp)) },
                onPreviewKeyEvent = { e ->
                    // Esc, Cmd+W, Cmd+Q, Cmd+H, Cmd+M — কিছুই এই পর্দা সরায় না
                    e.key == Key.Escape || (e.isMetaPressed && (e.key == Key.W || e.key == Key.Q || e.key == Key.H || e.key == Key.M))
                },
            ) {
                LaunchedEffect(Unit) {
                    runCatching { window.setBounds(sc.x, sc.y, sc.w, sc.h) }
                    // প্রধান পর্দার জানালাটাই ফোকাস নেয়; বাকিগুলো সবার ওপরে থাকে (alwaysOnTop)
                    if (sc == shown.first()) bringToFront() else runCatching { window.toFront() }
                }
                // সব মনিটরেই একই বোতাম — যেদিকে তাকিয়ে আছেন সেখান থেকেই বেছে নিন
                MacTheme { FullScreenCall(app, call) }
            }
        }
    }
}

/** v1.4.1: ছোট কার্ডের জানালা — ওপরে ডানে, ফোকাস কেড়ে নেয় না, কিছুক্ষণ পর নিজে সরে */
@Composable
private fun ToastWindow(app: MacApp, t: MacToast, below: Int) {
    val b = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
    val w = 380
    val h = 170
    Window(
        onCloseRequest = { app.closeToast() }, title = "ইস্তিকামাহ",
        undecorated = true, transparent = true, alwaysOnTop = true, resizable = false, focusable = false,
        state = remember(below) { WindowState(position = WindowPosition((b.x + b.width - w - 16).dp, (b.y + 12 + below).dp), size = DpSize(w.dp, h.dp)) },
    ) {
        LaunchedEffect(t.id) { delay(t.showMs); if (app.toast?.id == t.id) app.closeToast() }
        MacTheme { Box(Modifier.fillMaxSize().padding(4.dp)) { ToastCard(app, t) } }
    }
}

@Composable
private fun CallWindow(app: MacApp, call: ActiveCall, index: Int) {
    val b = remember { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
    val w = 400
    val h = 500
    Window(
        onCloseRequest = { app.dismiss(call) },
        title = call.reminder.title,
        undecorated = true, transparent = true, alwaysOnTop = true, resizable = false,
        state = remember(index) {
            WindowState(
                position = WindowPosition((b.x + b.width - w - 16).dp, (b.y + 12 + index * (h + 10)).dp),
                size = DpSize(w.dp, h.dp),
            )
        },
    ) {
        LaunchedEffect(Unit) { window.toFront() }
        MacTheme {
            Box(Modifier.fillMaxSize().padding(4.dp)) { CallCard(app, call) }
        }
    }
}
