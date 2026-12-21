package com.cercapuzzle.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Scheduler {
    private fun op(ctx: Context): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
        return PendingIntent.getBroadcast(ctx, 100, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleAt(ctx: Context, triggerAtMillis: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val show = PendingIntent.getActivity(ctx, 101, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, show), op(ctx))
        } catch (_: Exception) {
            am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, op(ctx))
        }
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(op(ctx))
    }
}
