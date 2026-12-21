package com.cercapuzzle.app

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import java.math.BigInteger
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var web: WebView

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    private fun prefs() = getSharedPreferences("cp", Context.MODE_PRIVATE)

    private fun startSvc(target: String, lo: String, hi: String, mode: String, jump: Int, bits: Int, dur: Int) {
        val i = Intent(this, SearchService::class.java)
        i.putExtra("target", target); i.putExtra("lo", lo); i.putExtra("hi", hi)
        i.putExtra("mode", mode); i.putExtra("jump", jump); i.putExtra("bits", bits); i.putExtra("durationMin", dur)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
    }

    inner class Bridge {
        @JavascriptInterface
        fun startManual(target: String, bits: Int, lo: String, hi: String, mode: String, jump: Int, dur: Int) {
            startSvc(target, lo, hi, mode, jump, bits, dur)
        }

        @JavascriptInterface
        fun startTest() {
            val lo = BigInteger.ONE.shiftLeft(23)
            val secret = lo + BigInteger.valueOf((Math.random() * 400000).toLong())
            val addr = Crypto.address(secret)
            startSvc(addr, lo.toString(16), (lo + BigInteger.valueOf(600000)).toString(16), "seq", 1024, 24, 0)
        }

        @JavascriptInterface
        fun stop() {
            startService(Intent(this@MainActivity, SearchService::class.java).apply { action = "STOP" })
            SearchState.running = false
        }

        @JavascriptInterface
        fun schedule(target: String, bits: Int, lo: String, hi: String, mode: String, jump: Int, dur: Int, at: String, interval: Int) {
            prefs().edit()
                .putString("target", target).putString("lo", lo).putString("hi", hi)
                .putString("mode", mode).putInt("jump", jump).putInt("bits", bits)
                .putInt("durationMin", dur).putInt("interval", interval)
                .putBoolean("sched_on", true).apply()
            val trigger: Long = if (at.matches(Regex("\\d{1,2}:\\d{2}"))) {
                val p = at.split(":")
                val c = Calendar.getInstance()
                c.set(Calendar.HOUR_OF_DAY, p[0].toInt()); c.set(Calendar.MINUTE, p[1].toInt()); c.set(Calendar.SECOND, 0)
                if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1)
                c.timeInMillis
            } else System.currentTimeMillis() + 2000
            Scheduler.scheduleAt(this@MainActivity, trigger)
        }

        @JavascriptInterface
        fun cancelSchedule() {
            prefs().edit().putBoolean("sched_on", false).apply()
            Scheduler.cancel(this@MainActivity)
        }

        @JavascriptInterface
        fun copy(text: String) {
            runOnUiThread {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("chiave", text))
                Toast.makeText(this@MainActivity, "Chiave copiata", Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface
        fun status(): String {
            val f = SearchState.foundHex
            val fv = if (f != null) "\"$f\"" else "null"
            return "{\"running\":${SearchState.running},\"count\":${SearchState.count},\"rate\":${SearchState.rate.toInt()}," +
                   "\"start\":\"${SearchState.startKey}\",\"cur\":\"${SearchState.curKey}\",\"found\":$fv}"
        }

        @JavascriptInterface
        fun saveUi(json: String) {
            getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("state", json).apply()
        }

        @JavascriptInterface
        fun loadUi(): String {
            return getSharedPreferences("ui", Context.MODE_PRIVATE).getString("state", "{}") ?: "{}"
        }
    }
}
