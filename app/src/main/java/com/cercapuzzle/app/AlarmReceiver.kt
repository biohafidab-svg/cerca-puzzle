package com.cercapuzzle.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        val p = ctx.getSharedPreferences("cp", Context.MODE_PRIVATE)
        if (!p.getBoolean("sched_on", false)) return

        val svc = Intent(ctx, SearchService::class.java).apply {
            putExtra("target", p.getString("target", ""))
            putExtra("lo", p.getString("lo", "1"))
            putExtra("hi", p.getString("hi", "1"))
            putExtra("mode", p.getString("mode", "rnd"))
            putExtra("jump", p.getInt("jump", 1024))
            putExtra("bits", p.getInt("bits", 71))
            putExtra("durationMin", p.getInt("durationMin", 20))
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(svc)
            else ctx.startService(svc)
        } catch (_: Exception) {}

        val interval = p.getInt("interval", 0)
        if (interval > 0) {
            Scheduler.scheduleAt(ctx, System.currentTimeMillis() + interval * 60000L)
        } else {
            p.edit().putBoolean("sched_on", false).apply()
        }
    }
}
