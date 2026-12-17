package com.jhotpot.alarm

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.*
import android.view.Gravity
import java.text.SimpleDateFormat
import java.util.*

class RingActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private fun send(a: String) {
        startService(Intent(this, RingService::class.java).setAction(a)); finish()
    }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val box = column().apply { gravity = Gravity.CENTER; setPadding(dp(28), dp(40), dp(28), dp(40)) }
        fun center(s: String, size: Float, color: Int = -1) = text(s, size, color).apply { gravity = Gravity.CENTER }
        box.add(center(RingService.label.ifEmpty { "Alarm" }, 26f))
        val clock = center("", 92f).apply { typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL) }
        box.add(clock)
        box.add(center(SimpleDateFormat("EEEE, d MMMM", Locale.US).format(Date()), 17f, MUTED))
        var min = RingService.snooze
        val mid = button("") {}
        mid.setOnClickListener {
            startService(Intent(this, RingService::class.java).setAction("snooze").putExtra("m", min)); finish()
        }
        fun paint(d: Int) { min = (min + d).coerceIn(1, 60); mid.text = "Snooze $min min" }
        paint(0)
        val row = line()
        row.side(button("−") { paint(-1) })
        row.side(mid, 3f)
        row.side(button("＋") { paint(1) })
        if (RingService.snooze > 0) box.add(row, 64)
        box.add(DismissView(this, prefs().getBoolean("swipe", true)) { send("stop") }, 36)
        if (RingService.group > 0) box.add(center("Dismiss the rest of this range", 15f, 0xFFC4B5FD.toInt()).apply {
            setPadding(0, dp(14), 0, dp(14)); setOnClickListener { send("all") }
        })
        screen(box)
        handler.post(object : Runnable {
            override fun run() {
                clock.text = SimpleDateFormat("h:mm", Locale.US).format(Date())
                if (!RingService.ringing) finish() else handler.postDelayed(this, 500)
            }
        })
    }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
    @Deprecated("") override fun onBackPressed() {}
}
