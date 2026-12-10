package com.ihelpmaybe.hexcountdown

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** One-shot local alarm for next maturity/grace — no RPC until then / user refresh. */
object EventAlarm {
    private const val REQ = 71001

    fun scheduleNext(context: Context) {
        val snap = StakeStore.load(context) ?: return
        val day = HexMath.estimateHexDay()
        val nextDay = snap.stakes
            .filter { it.unlockedDay == 0 }
            .flatMap { listOf(it.endDay, it.graceEndDay) }
            .filter { it >= day }
            .minOrNull()
            ?: return
        val triggerAt = HexMath.hexDayToEpochMs(nextDay) + 12L * 60 * 60 * 1000 // noon UTC of that HEX day
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(context)
        am.cancel(pi)
        if (Build.VERSION.SDK_INT >= 31) {
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, EventAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQ,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class EventAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val snap = StakeStore.load(context) ?: return
        val local = StakeStore.refreshStatusesLocally(snap)
        StakeStore.save(context, local)
        CountdownWidget.push(context, local)
        EventAlarm.scheduleNext(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        EventAlarm.scheduleNext(context)
        StakeStore.load(context)?.let { CountdownWidget.push(context, StakeStore.refreshStatusesLocally(it)) }
    }
}
