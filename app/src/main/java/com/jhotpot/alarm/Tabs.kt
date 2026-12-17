package com.jhotpot.alarm

import android.app.AlertDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.TimeZone

const val TIMER = 2000000

fun MainActivity.toneName(s: String): String = try {
    if (s.isEmpty()) "Default ›" else RingtoneManager.getRingtone(this, Uri.parse(s)).getTitle(this) + " ›"
} catch (e: Exception) { "Default ›" }

fun MainActivity.nav(root: FrameLayout) {
    val bar = line().apply { background = round(0xF2141124.toInt(), 0); setPadding(0, dp(6), 0, dp(6)) }
    listOf("◍\nWorld clock", "⏰\nAlarm", "⏱\nStopwatch", "⏳\nTimer").forEachIndexed { i, s ->
        bar.side(text(s, 12f, if (tab == i) ACCENT else MUTED, true).apply {
            gravity = Gravity.CENTER; setOnClickListener { tab = i; show() }
        })
    }
    root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
}

private fun MainActivity.every(ms: Long, block: () -> Unit) {
    ticker.post(object : Runnable { override fun run() { block(); ticker.postDelayed(this, ms) } })
}
private fun clockText(ms: Long) = "%02d:%02d:%02d".format(ms / 3600000, ms / 60000 % 60, ms / 1000 % 60)

fun MainActivity.otherPage(): View {
    val page = column().apply { setPadding(dp(18), dp(20), dp(18), dp(100)) }
    fun title(s: String) = page.add(text(s, 34f, bold = true), 0)
    fun big() = text("", 56f).apply { gravity = Gravity.CENTER }
    val p = prefs()
    when (tab) {
        0 -> {
            title("World clock")
            val zones = p.getString("zones", "Asia/Dhaka,Asia/Riyadh,Europe/London,America/New_York")!!
                .split(",").filter { it.isNotEmpty() }
            fun store(z: List<String>) { p.edit().putString("zones", z.joinToString(",")).apply(); show() }
            zones.forEach { z ->
                val row = line().apply {
                    background = round(CARD); setPadding(dp(18), dp(16), dp(18), dp(16))
                    setOnLongClickListener { store(zones - z); true }
                }
                row.addView(text(z.substringAfterLast('/').replace('_', ' '), 18f), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(TextClock(this).apply {
                    timeZone = z; format12Hour = "h:mm a"; format24Hour = "HH:mm"
                    textSize = 28f; setTextColor(-1)
                })
                page.add(row, 12)
            }
            page.add(button("＋ Add city", ACCENT) {
                val all = TimeZone.getAvailableIDs().filter { '/' in it && !it.startsWith("Etc") }.toTypedArray()
                AlertDialog.Builder(this).setItems(all) { _, i -> store((zones + all[i]).distinct()) }.show()
            }, 18)
            page.add(text("Long-press to remove", 13f, MUTED), 10)
        }
        2 -> {
            title("Stopwatch")
            val start = p.getLong("swStart", 0)
            val saved = p.getLong("swSaved", 0)
            fun now() = saved + if (start > 0) SystemClock.elapsedRealtime() - start else 0L
            fun fmt() = clockText(now()) + ".%d".format(now() / 100 % 10)
            val view = big()
            page.add(view, 70)
            every(100) { view.text = fmt() }
            page.add(button(if (start > 0) "Stop" else "Start", ACCENT) {
                p.edit().putLong("swSaved", now())
                    .putLong("swStart", if (start > 0) 0 else SystemClock.elapsedRealtime()).apply()
                show()
            }, 50)
            val laps = column()
            page.add(button(if (start > 0) "Lap" else "Reset") {
                if (start > 0) laps.add(text(fmt(), 18f, MUTED))
                else { p.edit().remove("swSaved").apply(); show() }
            })
            page.add(laps)
        }
        else -> {
            title("Timer")
            val end = p.getLong("timer", 0)
            if (end > System.currentTimeMillis()) {
                val view = big()
                page.add(view, 70)
                every(250) {
                    val left = end - System.currentTimeMillis()
                    view.text = clockText(maxOf(0L, left + 999))
                }
                page.add(button("Cancel") { cancel(TIMER); p.edit().remove("timer").apply(); show() }, 50)
            } else {
                val wheels = line().apply { gravity = Gravity.CENTER }
                val pickers = listOf(23, 59, 59).map { max -> NumberPicker(this).apply { maxValue = max } }
                pickers[1].value = 5
                listOf("Hours", "Minutes", "Seconds").forEachIndexed { i, s ->
                    val c = column().apply { gravity = Gravity.CENTER_HORIZONTAL }
                    c.addView(pickers[i]); c.addView(text(s, 13f, MUTED))
                    wheels.side(c)
                }
                page.add(wheels, 40)
                val name = EditText(this).apply { hint = "Timer label"; isSingleLine = true }
                page.add(name, 20)
                page.add(button("Start", ACCENT) {
                    pickers.forEach { it.clearFocus() }
                    val sec = pickers[0].value * 3600 + pickers[1].value * 60 + pickers[2].value
                    if (sec > 0) {
                        val at = System.currentTimeMillis() + sec * 1000L
                        exact(at, TIMER, Intent(this, AlarmReceiver::class.java).putExtra("snoozed", true)
                            .putExtra("s", 0).putExtra("snd", p.getString("sound", ""))
                            .putExtra("l", name.text.toString().ifEmpty { "Time's up" }))
                        p.edit().putLong("timer", at).apply(); show()
                    }
                }, 24)
            }
        }
    }
    return ScrollView(this).apply { addView(page) }
}
