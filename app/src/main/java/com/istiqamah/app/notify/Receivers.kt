package com.istiqamah.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.istiqamah.app.core.NotifKind
import com.istiqamah.app.core.PlannedNotif
import com.istiqamah.app.core.Prayer
import com.istiqamah.app.core.PrayerStatus
import com.istiqamah.app.engine.Engine
import com.istiqamah.app.engine.PhoneSync
import java.time.LocalDate
import kotlin.concurrent.thread

/** রিসিভারে ডেটাবেসের কাজ মূল থ্রেডের বাইরে করি; goAsync দিয়ে সিস্টেমকে অপেক্ষা করাই */
private inline fun BroadcastReceiver.work(crossinline block: () -> Unit) {
    val pending = goAsync()
    thread(name = "istiqamah-rx") {
        try { block() } finally { pending.finish() }
    }
}

/** নির্ধারিত সময়ে বাজে: নোটিফিকেশন দেখায় বা মাঝরাতে নতুন করে শিডিউল করে */
class AlarmReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_RESCHEDULE = "com.istiqamah.app.RESCHEDULE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        when (intent.action) {
            ACTION_RESCHEDULE -> work { Engine.reschedule(ctx) }
            Engine.ACTION_POLL -> work {
                val p = intent.getIntExtra(Engine.EXTRA_PRAYER, -1).takeIf { it in 0..4 }?.let(Prayer::fromOrdinal) ?: return@work
                val date = runCatching { LocalDate.parse(intent.getStringExtra(Engine.EXTRA_DATE)) }.getOrNull() ?: return@work
                Engine.poll(ctx, date, p, intent.getLongExtra(Engine.EXTRA_SINCE, System.currentTimeMillis()))
            }
            Engine.ACTION_ALARM -> work {
                val kind = runCatching { NotifKind.valueOf(intent.getStringExtra(Engine.EXTRA_KIND) ?: "") }.getOrNull() ?: return@work
                val p = intent.getIntExtra(Engine.EXTRA_PRAYER, -1).takeIf { it in 0..4 }?.let(Prayer::fromOrdinal)
                val date = runCatching { LocalDate.parse(intent.getStringExtra(Engine.EXTRA_DATE)) }.getOrElse { Engine.today(ctx) }
                val isTest = intent.getBooleanExtra(Engine.EXTRA_TEST, false)
                // v0.14: ডাকের ঠিক আগে ম্যাক থেকে খবর নিই — ম্যাকে পড়া হয়ে গেলে ফোন আর বাজবে না
                val paired = kind.isPrayer && p != null && !isTest && PhoneSync.hasPairs(ctx)
                var macHasIt = false
                if (paired) {
                    runCatching { PhoneSync.syncNow(ctx, budgetMs = 2500) }
                    // v0.19: যেখানে আছেন সেখানেই — এই মুহূর্তে ম্যাকে কাজ চলছে, ডাক ম্যাকেই দেখাবে; ফোন চুপ
                    macHasIt = PhoneSync.macActive && com.istiqamah.app.data.Prefs(ctx).routeToActive
                }
                // v0.29.1: পানির ডাকও — ম্যাকে কাজ চললে ম্যাকেই (সাথে গ্লাসের হিসাব মিলে যায়)
                if (kind == NotifKind.WATER && !isTest && PhoneSync.hasPairs(ctx)) {
                    runCatching { PhoneSync.syncNow(ctx, budgetMs = 2500) }
                    macHasIt = PhoneSync.macWaterActive && com.istiqamah.app.data.Prefs(ctx).routeToActive
                }
                if (!macHasIt) {
                    Notifier.showFor(ctx, kind, p, date, isTest = isTest, slot = intent.getIntExtra(Engine.EXTRA_SLOT, 0))
                    // ম্যাকে চিহ্ন দিলে ফোনের নোটিফিকেশন সরাতে কিছুক্ষণ পরপর খোঁজ
                    if (paired && p != null) Engine.schedulePoll(ctx, date, p)
                }
                // নীরব রিমাইন্ডার: পরেরটা বসাতে পুরো হিসাব আবার
                if (kind == NotifKind.SILENT_REPEAT || kind == NotifKind.STRONG_CALL) Engine.reschedule(ctx)
                // ওয়াক্ত শুরু হলে উইজেটে "এখন …" দেখাই
                if (kind.isPrayer) PrayerWidget.updateAll(ctx)
            }
        }
    }
}

/** নোটিফিকেশনের বাটন: পড়েছি / জামাতে / ১০ মিনিট পরে */
class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CHECKIN = "com.istiqamah.app.CHECKIN"
        const val ACTION_SNOOZE = "com.istiqamah.app.SNOOZE"
        /** v0.4: ঘরে — "ওযু করতে যাচ্ছি" (১২ মিনিট পরে খোঁজ) */
        const val ACTION_WUDU = "com.istiqamah.app.WUDU"
        /** v0.5: বিরতি শেষ */
        const val ACTION_PAUSE_END = "com.istiqamah.app.PAUSE_END"
        /** v0.7: ইফতারের নোটিফিকেশন থেকে "রোজা রেখেছি" */
        const val ACTION_FAST_DONE = "com.istiqamah.app.FAST_DONE"
        const val EXTRA_STATUS = "status"
        /** v0.21: নামাজের পরের যিকিরে টিক (তাসবিহ / কুরসি / আজিরনি) */
        const val ACTION_DHIKR_TICK = "com.istiqamah.app.DHIKR_TICK"
        /** v0.22: পবিত্রতার ডাক থেকে "হয়ে গেছে" */
        const val ACTION_GHUSL_DONE = "com.istiqamah.app.GHUSL_DONE"
        /** v0.25: ওষুধ "খেয়েছি" */
        const val ACTION_MED_TAKEN = "com.istiqamah.app.MED_TAKEN"
        const val ACTION_WATER = "com.istiqamah.app.WATER"
        const val EXTRA_ITEM = "item"
        /** v0.25: [EXTRA_ITEM]-এ এটা থাকলে — জামাতের প্রথম তাকবির */
        const val ITEM_TAKBIR = "TAKBIR"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        if (intent.action == ACTION_FAST_DONE) {
            val d = runCatching { LocalDate.parse(intent.getStringExtra(Engine.EXTRA_DATE)) }.getOrNull() ?: Engine.today(ctx)
            work { Engine.logFast(ctx, d, com.istiqamah.app.core.FastStatus.FASTED) }
            return
        }
        if (intent.action == ACTION_WATER) {
            val d = intent.getStringExtra(Engine.EXTRA_DATE)?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() } ?: return
            val slot = intent.getIntExtra(Engine.EXTRA_SLOT, 0)
            val p = com.istiqamah.app.data.Prefs(ctx)
            p.setWaterGlasses(d, p.waterGlasses(d) + 1)
            com.istiqamah.app.engine.PhoneSync.syncAsync(ctx)
            androidx.core.app.NotificationManagerCompat.from(ctx).cancel(
                com.istiqamah.app.core.PlannedNotif(d, null, com.istiqamah.app.core.NotifKind.WATER, Engine.now(ctx), slot = slot).id)
            return
        }
        if (intent.action == ACTION_MED_TAKEN) {
            val d = intent.getStringExtra(Engine.EXTRA_DATE)?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() } ?: return
            val slot = intent.getIntExtra(Engine.EXTRA_SLOT, 0)
            val p = com.istiqamah.app.data.Prefs(ctx)
            p.medsTaken = p.medsTaken + com.istiqamah.app.core.Medicine.takenKey(d, slot)
            androidx.core.app.NotificationManagerCompat.from(ctx).cancel(
                com.istiqamah.app.core.PlannedNotif(d, null, com.istiqamah.app.core.NotifKind.MEDICINE, Engine.now(ctx), slot = slot).id)
            return
        }
        if (intent.action == ACTION_GHUSL_DONE) {
            work { Engine.ghuslDone(ctx) }
            return
        }
        if (intent.action == ACTION_PAUSE_END) {
            NotificationManagerCompat.from(ctx).cancel(PlannedNotif(Engine.today(ctx), null, NotifKind.PAUSE_CHECK, Engine.now(ctx)).id)
            work { Engine.endPause(ctx) }
            return
        }
        val prayer = intent.getIntExtra(Engine.EXTRA_PRAYER, -1).takeIf { it in 0..4 }?.let(Prayer::fromOrdinal) ?: return
        val date = runCatching { LocalDate.parse(intent.getStringExtra(Engine.EXTRA_DATE)) }.getOrNull() ?: return
        val kind = runCatching { NotifKind.valueOf(intent.getStringExtra(Engine.EXTRA_KIND) ?: "") }.getOrNull() ?: NotifKind.N1_INVITE
        when (intent.action) {
            ACTION_CHECKIN -> {
                val status = PrayerStatus.fromCode(intent.getIntExtra(EXTRA_STATUS, 0)) ?: return
                // v0.19: রিসিভার শেষ হওয়ার আগেই ম্যাককে জানাই
                work { Engine.checkInAndSync(ctx, date, prayer, status) }
            }
            ACTION_SNOOZE -> {
                NotificationManagerCompat.from(ctx).cancel(PlannedNotif(date, prayer, kind, Engine.now(ctx)).id)
                work { Engine.snooze(ctx, date, prayer, kind) }
            }
            ACTION_WUDU -> work { Engine.wuduGoing(ctx, date, prayer) }
            ACTION_DHIKR_TICK -> {
                if (intent.getStringExtra(EXTRA_ITEM) == ITEM_TAKBIR) {
                    com.istiqamah.app.data.Prefs(ctx).markTakbir(date, prayer, true)
                    Notifier.afterPrayerDhikr(ctx, date, prayer, quiet = true)
                    return
                }
                val item = runCatching { com.istiqamah.app.core.AfterPrayerItem.valueOf(intent.getStringExtra(EXTRA_ITEM) ?: "") }.getOrNull() ?: return
                com.istiqamah.app.data.Prefs(ctx).toggleDhikr(com.istiqamah.app.core.AfterPrayer.key(date, prayer, item), true)
                Notifier.afterPrayerDhikr(ctx, date, prayer, quiet = true)
            }
        }
    }
}

/** রিবুট, অ্যাপ আপডেট, সময় বা টাইমজোন বদল → সব অ্যালার্ম আবার বসাই */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        work {
            Engine.reschedule(ctx)
            // v0.26: আপডেট/রিবুটের পর পুরো পর্দার অনুমতি গেছে কিনা
            if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED || intent.action == Intent.ACTION_BOOT_COMPLETED) Notifier.fullScreenLost(ctx)
        }
    }
}
