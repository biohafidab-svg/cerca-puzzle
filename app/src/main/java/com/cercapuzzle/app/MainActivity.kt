package com.cercapuzzle.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.*
import java.math.BigInteger
import java.util.Calendar

class MainActivity : Activity() {

    private var testMode = false
    private var mode = "rnd"
    private val W = "#ffffff"
    private val MUT = "#777777"

    private lateinit var target: EditText
    private lateinit var cbits: EditText
    private lateinit var jump: EditText
    private lateinit var atTime: EditText
    private lateinit var interval: EditText
    private lateinit var duration: EditText
    private lateinit var s0: SeekBar
    private lateinit var s1: SeekBar
    private lateinit var pct: TextView
    private lateinit var sub: TextView
    private lateinit var status: TextView
    private lateinit var save: TextView
    private lateinit var goBtn: Button
    private lateinit var mR: Button
    private lateinit var mS: Button
    private var blinkOn = false
    private val h = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.BLACK)
        root.setPadding(dp(14), dp(16), dp(14), dp(28))

        root.addView(title("● CERCA-PUZZLE"))

        root.addView(lab("PUZZLE"))
        val pzRow = LinearLayout(this)
        pzRow.addView(btn("71") { pick(71, "1PWo3JeB9jrGwfHDNpdGK54CRas7fsVzXU") }, lp1())
        pzRow.addView(btn("140") { pick(140, "1QKBaU6WAeycb3DbKbLBkX7vJiaS8r42Xo") }, lp1())
        pzRow.addView(btn("TEST") { pick(-1, "") }, lp1())
        root.addView(pzRow)

        root.addView(lab("BIT (altro puzzle)"))
        cbits = field("140"); cbits.inputType = InputType.TYPE_CLASS_NUMBER
        root.addView(cbits)

        root.addView(lab("INDIRIZZO TARGET"))
        target = field("1QKBaU6WAeycb3DbKbLBkX7vJiaS8r42Xo")
        root.addView(target)

        root.addView(lab("INIZIO FETTA %"))
        s0 = bar(176); root.addView(s0)
        root.addView(lab("FINE FETTA %"))
        s1 = bar(599); root.addView(s1)
        pct = big("—"); root.addView(pct)
        sub = sm(""); root.addView(sub)

        root.addView(lab("COME PARTE LA SCANSIONE"))
        val mRow = LinearLayout(this)
        mR = btn("casuale") { setMode("rnd") }
        mS = btn("sequenziale") { setMode("seq") }
        mRow.addView(mR, lp1()); mRow.addView(mS, lp1())
        root.addView(mRow)
        setMode("rnd")

        root.addView(lab("KEY PRIMA DEL SALTO"))
        jump = field("1024"); jump.inputType = InputType.TYPE_CLASS_NUMBER
        root.addView(jump)

        root.addView(lab("— PROGRAMMA (opzionale) —"))
        root.addView(lab("AVVIA ALLE (HH:MM, vuoto = subito)"))
        atTime = field(""); atTime.hint = "es. 02:00"
        root.addView(atTime)
        root.addView(lab("RIPETI OGNI (minuti, 0 = no)"))
        interval = field("0"); interval.inputType = InputType.TYPE_CLASS_NUMBER
        root.addView(interval)
        root.addView(lab("DURATA SESSIONE (minuti)"))
        duration = field("20"); duration.inputType = InputType.TYPE_CLASS_NUMBER
        root.addView(duration)

        goBtn = Button(this); goBtn.text = "▶ AVVIA ORA"; goBtn.setOnClickListener { toggle() }
        root.addView(goBtn, mlp())
        root.addView(btn2("⏱ ATTIVA PROGRAMMA") { activateSchedule() })
        root.addView(btn2("✕ DISATTIVA PROGRAMMA") { Scheduler.cancel(this); prefs().edit().putBoolean("sched_on", false).apply(); status.text = "Programma disattivato." })

        status = sm("in attesa"); status.textSize = 12f
        root.addView(status)
        save = sm(""); save.setTextColor(Color.WHITE); save.textSize = 12f
        root.addView(save)

        val sv = ScrollView(this); sv.setBackgroundColor(Color.BLACK); sv.addView(root)
        setContentView(sv)

        s0.setOnSeekBarChangeListener(seek { refresh() })
        s1.setOnSeekBarChangeListener(seek { refresh() })
        cbits.addTextChangedListener(watch { refresh() })
        refresh(); poll(); blink()
    }

    private fun prefs() = getSharedPreferences("cp", Context.MODE_PRIVATE)

    private fun pick(b: Int, addr: String) {
        if (b == -1) { testMode = true; target.setText(""); status.text = "TEST: premi Avvia, cerca una chiave nota." }
        else { testMode = false; cbits.setText(b.toString()); target.setText(addr) }
        refresh()
    }

    private fun setMode(m: String) {
        mode = m
        mR.setBackgroundColor(if (m == "rnd") Color.parseColor("#1c1c1c") else Color.parseColor("#0c0c0c"))
        mS.setBackgroundColor(if (m == "seq") Color.parseColor("#1c1c1c") else Color.parseColor("#0c0c0c"))
    }

    private fun curBits(): Int {
        if (testMode) return 24
        val b = cbits.text.toString().toIntOrNull() ?: 72
        return b.coerceIn(8, 160)
    }

    private fun bounds(): Pair<BigInteger, BigInteger> {
        val rb = curBits() - 1
        val base = BigInteger.ONE.shiftLeft(rb)
        val size = BigInteger.ONE.shiftLeft(rb)
        val a = minOf(s0.progress, s1.progress)
        val b = maxOf(s0.progress, s1.progress)
        val lo = base + size * BigInteger.valueOf(a.toLong()) / BigInteger.valueOf(1000)
        val hi = base + size * BigInteger.valueOf(b.toLong()) / BigInteger.valueOf(1000)
        return Pair(lo, if (hi > lo) hi - BigInteger.ONE else lo)
    }

    private fun refresh() {
        val a = minOf(s0.progress, s1.progress) / 10.0
        val b = maxOf(s0.progress, s1.progress) / 10.0
        pct.text = String.format("%.2f%% – %.2f%%", a, b)
        val frac = (b - a) / 100.0
        val keys = Math.pow(2.0, (curBits() - 1).toDouble()) * frac
        sub.text = "${fmt(keys)} chiavi · ${"%.2g".format(frac * 100)}% dello spazio #${curBits()}"
    }

    private fun fmt(n: Double): String = if (n < 1e15) String.format("%,d", n.toLong()) else String.format("%.2e", n)

    private fun storeParams(durationMin: Int) {
        val (lo, hi) = bounds()
        prefs().edit()
            .putString("target", target.text.toString().trim())
            .putString("lo", lo.toString(16))
            .putString("hi", hi.toString(16))
            .putString("mode", mode)
            .putInt("jump", jump.text.toString().toIntOrNull() ?: 1024)
            .putInt("bits", curBits())
            .putInt("durationMin", durationMin)
            .putInt("interval", interval.text.toString().toIntOrNull() ?: 0)
            .apply()
    }

    private fun toggle() {
        if (SearchState.running) {
            startService(Intent(this, SearchService::class.java).apply { action = "STOP" })
            SearchState.running = false
            goBtn.text = "▶ AVVIA ORA"
            return
        }
        val i = Intent(this, SearchService::class.java)
        val isTest = testMode
        if (isTest) {
            // chiave nota nascosta in una fetta piccola, trovata in meno di un minuto
            val lo = BigInteger.ONE.shiftLeft(23)
            val secret = lo + BigInteger.valueOf((Math.random() * 400000).toLong())
            val addr = Crypto.address(secret)
            i.putExtra("target", addr)
            i.putExtra("lo", lo.toString(16))
            i.putExtra("hi", (lo + BigInteger.valueOf(600000)).toString(16))
            i.putExtra("mode", "seq")
            i.putExtra("bits", 24)
            i.putExtra("jump", 1024)
            i.putExtra("durationMin", 0)
        } else {
            if (target.text.toString().trim().isEmpty()) { status.text = "Inserisci l'indirizzo target."; return }
            val (lo, hi) = bounds()
            i.putExtra("target", target.text.toString().trim())
            i.putExtra("lo", lo.toString(16)); i.putExtra("hi", hi.toString(16))
            i.putExtra("mode", mode)
            i.putExtra("jump", jump.text.toString().toIntOrNull() ?: 1024)
            i.putExtra("bits", curBits())
            i.putExtra("durationMin", duration.text.toString().toIntOrNull() ?: 0)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        goBtn.text = "■ FERMA"
    }

    private fun activateSchedule() {
        if (testMode) { status.text = "Il programma non vale per il TEST."; return }
        if (target.text.toString().trim().isEmpty()) { status.text = "Inserisci l'indirizzo target."; return }
        val dur = duration.text.toString().toIntOrNull() ?: 20
        storeParams(dur)
        prefs().edit().putBoolean("sched_on", true).apply()
        val t = atTime.text.toString().trim()
        val trigger: Long = if (t.matches(Regex("\\d{1,2}:\\d{2}"))) {
            val parts = t.split(":")
            val c = Calendar.getInstance()
            c.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
            c.set(Calendar.MINUTE, parts[1].toInt())
            c.set(Calendar.SECOND, 0)
            if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1)
            c.timeInMillis
        } else System.currentTimeMillis() + 2000
        Scheduler.scheduleAt(this, trigger)
        val iv = interval.text.toString().toIntOrNull() ?: 0
        status.text = "Programma attivo. " + (if (t.isNotEmpty()) "Parte alle $t" else "Parte ora") +
                (if (iv > 0) ", gira $dur min, ripete ogni $iv min." else ", gira $dur min.") +
                "\n(Se non parte, togli l'ottimizzazione batteria all'app.)"
    }

    private fun poll() {
        h.postDelayed({
            val f = SearchState.foundHex
            if (f != null) {
                save.text = "● CHIAVE TROVATA · salvata in Download/CHIAVE_TROVATA.txt\n$f\n(tocca per copiare)"
                save.setOnClickListener {
                    val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("chiave", f))
                    Toast.makeText(this, "Chiave copiata", Toast.LENGTH_SHORT).show()
                }
                goBtn.text = "▶ AVVIA ORA"
            } else if (SearchState.running) {
                status.text = "${if (blinkOn) "●" else "○"} in corsa · ${String.format("%,d", SearchState.count)} chiavi · ${SearchState.rate.toInt()}/s"
            }
            poll()
        }, 500)
    }

    private fun blink() { h.postDelayed({ blinkOn = !blinkOn; blink() }, 600) }

    // ---- helpers UI ----
    private fun title(t: String): TextView { val v = TextView(this); v.text = t; v.setTextColor(Color.WHITE); v.textSize = 16f; v.setShadowLayer(12f, 0f, 0f, Color.WHITE); v.setPadding(0, dp(2), 0, dp(8)); return v }
    private fun lab(t: String): TextView { val v = TextView(this); v.text = t; v.setTextColor(Color.parseColor(MUT)); v.textSize = 10f; v.setPadding(0, dp(10), 0, dp(2)); return v }
    private fun sm(t: String): TextView { val v = TextView(this); v.text = t; v.setTextColor(Color.parseColor("#bbbbbb")); v.textSize = 11f; v.setPadding(0, dp(6), 0, dp(2)); return v }
    private fun big(t: String): TextView { val v = TextView(this); v.text = t; v.setTextColor(Color.WHITE); v.textSize = 15f; v.gravity = android.view.Gravity.CENTER; v.setShadowLayer(10f, 0f, 0f, Color.WHITE); v.setPadding(0, dp(6), 0, dp(2)); return v }
    private fun field(t: String): EditText { val e = EditText(this); e.setText(t); e.setTextColor(Color.WHITE); e.setBackgroundColor(Color.parseColor("#0c0c0c")); e.setPadding(dp(8), dp(8), dp(8), dp(8)); e.textSize = 12f; return e }
    private fun bar(v: Int): SeekBar { val s = SeekBar(this); s.max = 1000; s.progress = v; return s }
    private fun btn(t: String, click: () -> Unit): Button { val b = Button(this); b.text = t; b.setTextColor(Color.WHITE); b.setBackgroundColor(Color.parseColor("#0c0c0c")); b.textSize = 11f; b.setOnClickListener { click() }; return b }
    private fun btn2(t: String, click: () -> Unit): Button { val b = Button(this); b.text = t; b.setTextColor(Color.WHITE); b.setBackgroundColor(Color.parseColor("#111111")); b.textSize = 12f; b.setOnClickListener { click() }; val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT); lp.topMargin = dp(8); b.layoutParams = lp; return b }
    private fun mlp(): LinearLayout.LayoutParams { val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)); p.topMargin = dp(14); return p }
    private fun lp1(): LinearLayout.LayoutParams { val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); p.setMargins(dp(3), dp(3), dp(3), dp(3)); return p }
    private fun seek(cb: () -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) = cb()
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    }
    private fun watch(cb: () -> Unit) = object : android.text.TextWatcher {
        override fun afterTextChanged(s: android.text.Editable?) = cb()
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    }
}
