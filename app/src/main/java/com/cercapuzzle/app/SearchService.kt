package com.cercapuzzle.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import java.io.File
import java.math.BigInteger

class SearchService : Service() {

    private val CH = "cerca_puzzle"
    private val NID = 1
    @Volatile private var worker: Thread? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSearch()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val target = intent?.getStringExtra("target")?.trim() ?: ""
        val loHex = intent?.getStringExtra("lo") ?: "0"
        val hiHex = intent?.getStringExtra("hi") ?: "0"
        val mode = intent?.getStringExtra("mode") ?: "rnd"
        val jump = intent?.getIntExtra("jump", 128) ?: 128
        SearchState.bits = intent?.getIntExtra("bits", 71) ?: 71

        createChannel()
        startForeground(NID, buildNotification("Avvio ricerca…"))

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cercapuzzle:wl").apply { acquire() }

        startSearch(target, BigInteger(loHex, 16), BigInteger(hiHex, 16), mode, jump)
        return START_STICKY
    }

    private fun startSearch(target: String, lo: BigInteger, hi: BigInteger, mode: String, jump: Int) {
        stopSearch()
        SearchState.running = true
        SearchState.count = 0
        SearchState.foundHex = null
        val t = Thread {
            val t0 = System.currentTimeMillis()
            var k: BigInteger
            var pt: Crypto.Pt
            var steps = 0
            if (mode == "seq") { k = lo; pt = Crypto.mul(lo) } else { k = Crypto.randomInRange(lo, hi); pt = Crypto.mul(k); steps = jump }
            var lastUi = 0L
            while (SearchState.running) {
                val a = Crypto.addressFromPoint(pt)
                SearchState.count++
                if (a == target) {
                    val hx = k.toString(16)
                    SearchState.foundHex = hx
                    SearchState.running = false
                    saveFound(target, hx)
                    updateNotification("TROVATA! chiave: $hx")
                    break
                }
                if (mode == "seq") {
                    k = k.add(BigInteger.ONE)
                    if (k > hi) break
                    pt = Crypto.add(pt, Crypto.G)!!
                } else {
                    steps--
                    if (steps <= 0) { k = Crypto.randomInRange(lo, hi); pt = Crypto.mul(k); steps = jump }
                    else {
                        k = k.add(BigInteger.ONE)
                        if (k > hi) { steps = 0 } else { pt = Crypto.add(pt, Crypto.G)!! }
                    }
                }
                val now = System.currentTimeMillis()
                if (now - lastUi > 1000) {
                    lastUi = now
                    val el = (now - t0) / 1000.0
                    SearchState.rate = if (el > 0) SearchState.count / el else 0.0
                    SearchState.lastKey = k.toString(16)
                    updateNotification("${SearchState.count} chiavi · ${SearchState.rate.toInt()}/s")
                }
            }
            if (SearchState.foundHex == null) {
                SearchState.running = false
                updateNotification("Ricerca ferma · ${SearchState.count} chiavi")
            }
            releaseWake()
        }
        worker = t
        t.start()
    }

    private fun stopSearch() {
        SearchState.running = false
        worker?.let { try { it.join(200) } catch (_: Exception) {} }
        worker = null
    }

    private fun saveFound(target: String, hx: String) {
        try {
            val dir = getExternalFilesDir(null) ?: filesDir
            File(dir, "CHIAVE_TROVATA.txt").writeText(
                "PUZZLE #${SearchState.bits}\nindirizzo: $target\nchiave hex: $hx\n")
        } catch (_: Exception) {}
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(CH, "Cerca-Puzzle", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(text: String): Notification {
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CH) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Cerca-Puzzle in esecuzione")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NID, buildNotification(text))
    }

    private fun releaseWake() {
        try { if (wake?.isHeld == true) wake?.release() } catch (_: Exception) {}
    }

    override fun onDestroy() {
        stopSearch()
        releaseWake()
        super.onDestroy()
    }
}
