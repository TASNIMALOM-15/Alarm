package com.jhotpot.alarm

import android.app.*
import android.content.*
import android.media.RingtoneManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.util.Calendar

class MainActivity : Activity() {
    private val picked = mutableSetOf<Int>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }
    override fun onResume() { super.onResume(); load().forEach { set(it) }; show() }

    private val open = mutableSetOf<Int>()
    private var scroller: ScrollView? = null
    var tab = 1
    val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private var toneView: TextView? = null
    override fun onPause() { super.onPause(); ticker.removeCallbacksAndMessages(null) }

    private fun enable(ids: List<Int>, v: Boolean) {
        val all = load()
        all.filter { it.id in ids }.forEach { it.on = v; it.skip = 0; set(it); if (!v) cancel(SNOOZE + it.id) }
        save(all); show()
    }
    private fun pick(ids: List<Int>) {
        if (picked.containsAll(ids)) picked.removeAll(ids.toSet()) else picked.addAll(ids)
        show()
    }

    fun show() {
        ticker.removeCallbacksAndMessages(null)
        if (tab != 1) {
            val other = FrameLayout(this)
            other.addView(otherPage()); nav(other); screen(other)
            return
        }
        val list = load()
        val page = column().apply { setPadding(dp(18), dp(20), dp(18), dp(170)) }
        val head = line()
        head.addView(text("Alarms", 34f, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(text("⋯", 30f, ACCENT).apply { setPadding(dp(14), 0, dp(8), 0); setOnClickListener { settings() } })
        page.add(head)
        val next = list.filter { it.on }.minByOrNull { it.next() }
        val info0 = if (next == null) "No alarms are on" else {
            val left = (next.next() - System.currentTimeMillis()) / 60000 + 1
            "Next alarm in ${left / 60}h ${left % 60}m  (${next.time()})"
        }
        page.add(text(info0, 14f, MUTED).apply {
            background = round(CARD, 16); setPadding(dp(18), dp(15), dp(18), dp(15))
        }, 16)

        list.groupBy { it.group }.values.map { g -> g.sortedBy { it.id } }.sortedBy { it[0].min }.forEach { g ->
            val first = g[0]
            val ids = g.map { it.id }
            val on = g.count { it.on }
            val color = if (on > 0) -1 else MUTED
            val card = column().apply {
                setPadding(dp(20), dp(16), dp(16), dp(16))
                background = round(if (picked.containsAll(ids)) 0xFF4C2F99.toInt() else CARD)
                setOnLongClickListener { pick(ids); true }
                setOnClickListener {
                    if (picked.isNotEmpty()) pick(ids)
                    else if (g.size == 1) addDialog(g)
                    else { if (!open.remove(first.group)) open.add(first.group); show() }
                }
            }
            val top = line()
            val info = column()
            val range = if (g.size == 1) first.time()
                else "${first.time().substringBefore(' ')} – ${g.last().time()}"
            val big = text(range, 36f, color)
            big.typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
            if (g.size == 1) big.text = android.text.SpannableString(first.time()).apply {
                setSpan(android.text.style.RelativeSizeSpan(.45f), length - 2, length, 0)
            }
            info.add(big, 0)
            val step = if (g.size > 1) "${g.size} alarms · every ${(g[1].min - first.min + 1440) % 1440} min · " else ""
            val names = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            val rep = if (!first.daily) "Once" else if (first.days == 127) "Every day"
                else names.filterIndexed { i, _ -> first.days and (1 shl i) != 0 }.joinToString(" ")
            val title = if (first.label.isEmpty()) "" else first.label + " · "
            info.add(text(title + step + rep, 13f, MUTED), 4)
            top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(toggle(on > 0) { enable(ids, it) })
            card.add(top, 0)
            if (g.size > 1 && first.group in open) g.chunked(4).forEach { four ->
                val row = line()
                four.forEach { a ->
                    row.side(button(a.time().substringBefore(' '),
                        if (a.id in picked) 0xFFC0392B.toInt() else if (a.on) ACCENT else 0xFF333336.toInt()) {
                        if (picked.isNotEmpty()) pick(listOf(a.id)) else enable(listOf(a.id), !a.on)
                    }.apply { setPadding(0, dp(10), 0, dp(10)) })
                }
                repeat(4 - four.size) { row.side(android.view.View(this)) }
                card.add(row, 8)
            }
            if (g.size > 1 && first.group in open) card.add(button("✎ Edit range") { addDialog(g) }, 10)
            page.add(card, 14)
        }
        if (list.isEmpty()) page.add(text("Tap the button below to add your first alarm", 15f, MUTED).apply { gravity = Gravity.CENTER }, 60)

        val root = FrameLayout(this)
        val sv = ScrollView(this).apply { addView(page) }
        scroller = sv
        root.addView(sv)
        val bar = line().apply { setPadding(dp(16), 0, dp(16), dp(82)) }
        if (picked.isEmpty()) bar.side(button("＋  New alarm", ACCENT) { addDialog() })
        else {
            bar.side(button("Cancel") { picked.clear(); show() })
            bar.side(button("All") { picked.addAll(list.map { it.id }); show() })
            bar.side(button("Delete (${picked.size})", 0xFFC0392B.toInt()) { delete() })
        }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        val y = scroller?.scrollY ?: 0
        nav(root)
        screen(root)
        sv.post { sv.scrollY = y }
    }

    private fun delete() {
        val all = load()
        picked.forEach { cancel(it); cancel(SNOOZE + it) }
        all.removeAll { it.id in picked }
        save(all); picked.clear(); show()
    }

    private fun addDialog(edit: List<Alarm>? = null) {
        val old = edit?.first()
        val p = prefs()
        val now = Calendar.getInstance()
        var start = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE) + 1
        start %= 1440
        var end = start
        if (edit != null) {
            start = old!!.min; end = edit.last().min
            p.edit().putString("sound", old.sound).apply()
        }
        var step = if (edit != null && edit.size > 1) (edit[1].min - edit[0].min + 1440) % 1440
            else p.getInt("gap", 5)
        var sn = old?.snooze?.takeIf { it > 0 } ?: p.getInt("snooze", 5)
        var days = if (old == null) p.getInt("days", 0) else if (old.daily) old.days else 0
        var side = 0
        val dialog = Dialog(this, android.R.style.Theme_Material_NoActionBar)
        val box = column().apply { setPadding(dp(18), dp(14), dp(18), dp(28)) }
        fun times() = (0..(end - start + 1440) % 1440 step step).map { (start + it) % 1440 }
        fun label(m: Int) = Alarm(0, 0, m, false, false, false, 0, false, "").time()
        val tabs = List(2) { button("") {} }
        val presets = listOf(1, 2, 5, 10)
        val chips = List(5) { button("") {} }
        val dayViews = listOf("S", "M", "T", "W", "T", "F", "S").map {
            button(it) {}.apply { setPadding(0, dp(11), 0, dp(11)) } }
        val saveBtn = button("", ACCENT) {}
        fun wheel(lo: Int, hi: Int, names: Array<String>?) = NumberPicker(dialog.context).apply {
            minValue = lo; maxValue = hi; displayedValues = names
        }
        val h = wheel(1, 12, null)
        val mi = wheel(0, 59, Array(60) { "%02d".format(it) })
        val ap = wheel(0, 1, arrayOf("AM", "PM"))
        fun spin() {
            val t = if (side == 0) start else end
            h.value = (t / 60 + 11) % 12 + 1; mi.value = t % 60; ap.value = t / 720
        }
        fun refresh() {
            tabs.forEachIndexed { i, v ->
                v.text = (if (i == 0) "Start  " else "End  ") + label(if (i == 0) start else end)
                v.background = round(if (side == i) ACCENT else CARD, 40)
            }
            chips.forEachIndexed { i, v ->
                v.text = if (i < 4) "${presets[i]}" else if (step in presets) "Other" else "$step"
                val on = if (i < 4) step == presets[i] else step !in presets
                v.background = round(if (on) ACCENT else CARD, 40)
            }
            dayViews.forEachIndexed { i, v -> v.background = round(if (days and (1 shl i) != 0) ACCENT else 0x22FFFFFF, 14) }
            saveBtn.text = "Save ${times().size} alarm${if (times().size == 1) "" else "s"}"
        }
        box.add(text(if (old == null) "✕   New alarm" else "✕   Edit alarm", 22f, bold = true).apply { setOnClickListener { dialog.dismiss() } }, 0)
        val tabRow = line()
        tabs.forEachIndexed { i, v -> tabRow.side(v); v.setOnClickListener { side = i; spin(); refresh() } }
        box.add(tabRow, 20)
        val wheels = line().apply { gravity = Gravity.CENTER }
        listOf(h, mi, ap).forEach { w ->
            wheels.addView(w, LinearLayout.LayoutParams(dp(80), -2))
            w.setOnValueChangedListener { _, _, _ ->
                val t = (h.value % 12 + ap.value * 12) * 60 + mi.value
                if (side == 0) { if (end == start) end = t; start = t } else end = t
                refresh()
            }
        }
        box.add(wheels, 8)
        box.add(text("Repeat every (minutes)", 14f, MUTED), 8)
        val chipRow = line()
        chips.forEachIndexed { i, v ->
            chipRow.side(v)
            v.setOnClickListener {
                if (i < 4) { step = presets[i]; refresh() } else {
                    val e = EditText(dialog.context).apply { inputType = InputType.TYPE_CLASS_NUMBER }
                    AlertDialog.Builder(dialog.context).setTitle("Minutes").setView(e).setPositiveButton("OK") { _, _ ->
                        step = (e.text.toString().toIntOrNull() ?: step).coerceIn(1, 720); refresh()
                    }.show()
                }
            }
        }
        box.add(chipRow)
        val card = column().apply { background = round(CARD); setPadding(dp(16), dp(14), dp(16), dp(10)) }
        card.add(text("Repeat (select no day to ring once)", 14f, MUTED), 0)
        val dayRow = line()
        dayViews.forEachIndexed { i, v -> dayRow.side(v); v.setOnClickListener { days = days xor (1 shl i); refresh() } }
        card.add(dayRow)
        val name = EditText(dialog.context).apply { hint = "Label (e.g. Office)"; isSingleLine = true; setText(old?.label ?: "") }
        card.add(name)
        fun row(title: String, tail: android.view.View) {
            val r = line().apply { minimumHeight = dp(52) }
            r.addView(text(title, 16f), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(tail); card.add(r, 0)
        }
        val tone = text(toneName(p.getString("sound", "")!!), 15f, MUTED)
        toneView = tone
        tone.setPadding(dp(20), dp(12), 0, dp(12))
        tone.setOnClickListener {
            startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM), 2)
        }
        row("Sound", tone)
        val snoozeText = text("$sn min ›", 15f, ACCENT)
        snoozeText.setPadding(dp(20), dp(12), 0, dp(12))
        snoozeText.setOnClickListener {
            val opts = intArrayOf(1, 3, 5, 9, 10, 15, 30)
            AlertDialog.Builder(dialog.context).setItems(opts.map { "$it min" }.toTypedArray()) { _, i ->
                sn = opts[i]; snoozeText.text = "$sn min ›"
            }.show()
        }
        val snoozeOn = toggle(old == null || old.snooze > 0) {}
        row("Snooze", snoozeOn)
        row("Snooze duration", snoozeText)
        val vib = toggle(old?.vib ?: p.getBoolean("vib", true)) {}
        val del = toggle(old?.del ?: p.getBoolean("del", false)) {}
        row("Vibration", vib)
        row("Delete after ringing", del)
        box.add(card, 18)
        saveBtn.setOnClickListener {
            listOf(h, mi, ap).forEach { it.clearFocus() }
            val all = load()
            edit?.forEach { e -> cancel(e.id); cancel(SNOOZE + e.id); all.removeAll { it.id == e.id } }
            val t = times()
            if (all.size + t.size > 400) Toast.makeText(this, "You can keep up to 400 alarms", 1).show()
            else {
                var id = p.getInt("id", 1)
                val group = id
                t.forEach {
                    val a = Alarm(id++, group, it, days != 0, true, vib.isChecked, if (snoozeOn.isChecked) sn else 0, del.isChecked,
                        p.getString("sound", "")!!, 0, days, name.text.toString().trim())
                    all.add(a); set(a)
                }
                save(all)
                p.edit().putInt("id", id).putInt("gap", step).putInt("snooze", sn).putInt("days", days)
                    .putBoolean("vib", vib.isChecked).putBoolean("del", del.isChecked).apply()
                dialog.dismiss(); show()
            }
        }
        box.add(saveBtn, 22)
        spin(); refresh()
        val form = ScrollView(dialog.context).apply { addView(box) }
        dialog.setContentView(edge(dialog.window!!, form, android.graphics.drawable.ColorDrawable(0xFF0B0913.toInt())))
        dialog.show()
    }

    private fun settings() {
        val swipe = prefs().getBoolean("swipe", true)
        val items = arrayOf("Choose wallpaper", "Remove wallpaper",
            if (swipe) "Dismiss style: swipe (change)" else "Dismiss style: tap (change)",
            "Allow unrestricted battery", "App settings (Autostart)", "Allow full-screen alarms")
        AlertDialog.Builder(this).setItems(items) { _, n ->
            val me = Uri.parse("package:$packageName")
            when (n) {
                0 -> startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 3)
                1 -> { wallpaper().delete(); show() }
                2 -> prefs().edit().putBoolean("swipe", !swipe).apply()
                3 -> open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me))
                4 -> open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me))
                5 -> if (Build.VERSION.SDK_INT >= 34)
                    open(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, me))
            }
        }.show()
    }
    private fun open(i: Intent) = try { startActivity(i) } catch (e: Exception) {
        Toast.makeText(this, "This setting is not available on this phone", 0).show()
    }

    @Deprecated("") override fun onActivityResult(req: Int, res: Int, d: Intent?) {
        if (res != RESULT_OK || d == null) return
        if (req == 2) {
            val u = d.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            prefs().edit().putString("sound", u?.toString() ?: "").apply()
            toneView?.text = toneName(u?.toString() ?: "")
        }
        if (req == 3) d.data?.let { uri ->
            contentResolver.openInputStream(uri)?.use { i -> wallpaper().outputStream().use { i.copyTo(it) } }
            show()
        }
    }
}
