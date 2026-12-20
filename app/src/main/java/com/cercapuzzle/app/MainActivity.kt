package com.cercapuzzle.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.math.BigInteger

class MainActivity : Activity() {

    private var bits = 71
    private var wb = 30
    private var pos = 0
    private var mode = "rnd"
    private val G = "#7dff9a"

    private lateinit var target: EditText
    private lateinit var jump: EditText
    private lateinit var readout: TextView
    private lateinit var status: TextView
    private lateinit var goBtn: Button
    private lateinit var wSeek: SeekBar
    private lateinit var pSeek: SeekBar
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
        root.setPadding(dp(14), dp(16), dp(14), dp(24))

        root.addView(label("⚡ CERCA-PUZZLE", 20))

        root.addView(small("INDIRIZZO TARGET"))
        target = field("1PWo3JeB9jrGwfHDNpdGK54CRas7fsVzXU")
        root.addView(target)

        root.addView(small("PUZZLE"))
        val pzRow = LinearLayout(this)
        val b71 = btn("71") { setPuzzle(71) }
        val b140 = btn("140") { setPuzzle(140) }
        pzRow.addView(b71, lp1()); pzRow.addView(b140, lp1())
        root.addView(pzRow)

        root.addView(small("LARGHEZZA (stringi ←→ allarga)"))
        wSeek = SeekBar(this)
        wSeek.max = bits - 1 - 10
        wSeek.progress = wb - 10
        wSeek.setOnSeekBarChangeListener(seek { wb = 10 + it; refresh() })
        root.addView(wSeek)

        root.addView(small("RAPIDI"))
        val qRow = LinearLayout(this)
        qRow.addView(btn("1 mln") { setWb(20) }, lp1())
        qRow.addView(btn("1 mld") { setWb(30) }, lp1())
        qRow.addView(btn("1000 mld") { setWb(40) }, lp1())
        root.addView(qRow)

        root.addView(small("POSIZIONE (sposta la fetta)"))
        pSeek = SeekBar(this)
        pSeek.max = 1000
        pSeek.progress = 0
        pSeek.setOnSeekBarChangeListener(seek { pos = it; refresh() })
        root.addView(pSeek)

        readout = small("")
        root.addView(readout)

        root.addView(small("MODALITÀ"))
        val mRow = LinearLayout(this)
        val mR = btn("casuale") { mode = "rnd"; refresh() }
        val mS = btn("in fila") { mode = "seq"; refresh() }
        mRow.addView(mR, lp1()); mRow.addView(mS, lp1())
        root.addView(mRow)

        root.addView(small("KEY PRIMA DEL SALTO"))
        jump = field("128"); jump.inputType = InputType.TYPE_CLASS_NUMBER
        root.addView(jump)

        goBtn = Button(this)
        goBtn.text = "▶ Avvia"
        goBtn.setOnClickListener { toggle() }
        val glp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52))
        glp.topMargin = dp(12)
        root.addView(goBtn, glp)

        status = small("—")
        status.textSize = 13f
        root.addView(status)

        val sv = ScrollView(this)
        sv.setBackgroundColor(Color.BLACK)
        sv.addView(root)
        setContentView(sv)

        refresh()
        poll()
    }

    private fun setPuzzle(b: Int) {
        bits = b
        wSeek.max = bits - 1 - 10
        if (wb > bits - 1) wb = bits - 1
        wSeek.progress = wb - 10
        target.setText(if (b == 71) "1PWo3JeB9jrGwfHDNpdGK54CRas7fsVzXU" else "")
        refresh()
    }

    private fun setWb(v: Int) { wb = minOf(v, bits - 1); wSeek.progress = wb - 10; refresh() }

    private fun bounds(): Pair<BigInteger, BigInteger> {
        val rb = bits - 1
        val base = BigInteger.ONE.shiftLeft(rb)
        val size = BigInteger.ONE.shiftLeft(rb)
        val win = BigInteger.ONE.shiftLeft(minOf(wb, rb))
        val start = base + (size - win) * BigInteger.valueOf(pos.toLong()) / BigInteger.valueOf(1000)
        return Pair(start, start + win - BigInteger.ONE)
    }

    private fun refresh() {
        val (lo, hi) = bounds()
        val keys = Math.pow(2.0, wb.toDouble())
        val frac = Math.pow(2.0, (wb - (bits - 1)).toDouble()) * 100
        val sec = keys / 300.0
        readout.text = "da: ${lo.toString(16)}\na:  ${hi.toString(16)}\n~${fmt(keys)} chiavi · ${"%.2g".format(frac)}% dello spazio #$bits\n≈ ${human(sec)} sul telefono"
    }

    private fun fmt(n: Double): String = if (n < 1e15) String.format("%,d", n.toLong()) else String.format("%.2e", n)

    private fun human(s: Double): String = when {
        !s.isFinite() -> "∞"
        s < 60 -> "${s.toInt()} sec"
        s < 3600 -> "${(s / 60).toInt()} min"
        s < 86400 -> "${(s / 3600).toInt()} ore"
        s < 31536000 -> "${(s / 86400).toInt()} giorni"
        else -> { val y = s / 31536000; if (y > 1e6) String.format("%.1e anni", y) else "${y.toLong()} anni" }
    }

    private fun toggle() {
        if (SearchState.running) {
            startService(Intent(this, SearchService::class.java).apply { action = "STOP" })
            SearchState.running = false
            goBtn.text = "▶ Avvia"
        } else {
            if (target.text.toString().trim().isEmpty()) { status.text = "Inserisci l'indirizzo target."; return }
            val (lo, hi) = bounds()
            val i = Intent(this, SearchService::class.java)
            i.putExtra("target", target.text.toString().trim())
            i.putExtra("lo", lo.toString(16))
            i.putExtra("hi", hi.toString(16))
            i.putExtra("mode", mode)
            i.putExtra("jump", jump.text.toString().toIntOrNull() ?: 128)
            i.putExtra("bits", bits)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
            goBtn.text = "■ Ferma"
        }
    }

    private fun poll() {
        h.postDelayed({
            val f = SearchState.foundHex
            if (f != null) {
                status.text = "✓ TROVATA!\nchiave: $f\nsalvata in CHIAVE_TROVATA.txt"
                goBtn.text = "▶ Avvia"
            } else if (SearchState.running) {
                status.text = "in corsa · ${String.format("%,d", SearchState.count)} chiavi · ${SearchState.rate.toInt()}/s"
            }
            poll()
        }, 600)
    }

    // helpers
    private fun label(t: String, sz: Int): TextView {
        val v = TextView(this); v.text = t; v.setTextColor(Color.parseColor(G)); v.textSize = sz.toFloat()
        v.setPadding(0, dp(4), 0, dp(8)); return v
    }
    private fun small(t: String): TextView {
        val v = TextView(this); v.text = t; v.setTextColor(Color.parseColor("#8fd48f")); v.textSize = 12f
        v.setPadding(0, dp(8), 0, dp(2)); return v
    }
    private fun field(t: String): EditText {
        val e = EditText(this); e.setText(t); e.setTextColor(Color.parseColor(G))
        e.setBackgroundColor(Color.parseColor("#0a140a")); e.setPadding(dp(8), dp(8), dp(8), dp(8)); return e
    }
    private fun btn(t: String, click: () -> Unit): Button {
        val b = Button(this); b.text = t; b.setOnClickListener { click() }; return b
    }
    private fun lp1(): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); p.setMargins(dp(3), dp(3), dp(3), dp(3)); return p
    }
    private fun seek(cb: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) = cb(p)
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    }
}
