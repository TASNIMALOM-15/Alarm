package com.jhotpot.alarm

import android.app.Activity
import android.content.*
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.*
import android.view.*
import android.widget.*

val ACCENT = 0xFF8B5CF6.toInt()
fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
val CARD = 0xCC1B1830.toInt()
val MUTED = 0xFF8E8E93.toInt()
fun Context.round(color: Int, r: Int = 24) = GradientDrawable().apply {
    setColor(color); cornerRadius = dp(r).toFloat(); 
}
fun Context.text(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
    text = s; textSize = size; setTextColor(color); includeFontPadding = false
    setPadding(0, dp(3), 0, dp(3))
    if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
}
fun Context.button(s: String, color: Int = CARD, tap: () -> Unit) = text(s, 15f, bold = true).apply {
    gravity = Gravity.CENTER; background = round(color, 40)
    setPadding(dp(16), dp(15), dp(16), dp(15)); setOnClickListener { tap() }
}
fun LinearLayout.add(v: View, gap: Int = 10) =
    addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(gap) })
fun LinearLayout.side(v: View, weight: Float = 1f) =
    addView(v, LinearLayout.LayoutParams(0, -2, weight).apply { marginStart = context.dp(4); marginEnd = context.dp(4) })
fun Context.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun Context.line() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
fun Context.toggle(on: Boolean, change: (Boolean) -> Unit) = Switch(this).apply {
    isChecked = on
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, MUTED))
    trackTintList = ColorStateList(states, intArrayOf(ACCENT, 0xFF555558.toInt()))
    scaleX = 1.2f; scaleY = 1.2f
    setOnCheckedChangeListener { _, v -> change(v) }
}

class DismissView(c: Context, private val swipe: Boolean, private val done: () -> Unit) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dx = 0f; private var dy = 0f; private var x0 = 0f; private var y0 = 0f
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dp(220))
    override fun onDraw(c: Canvas) {
        val x = width / 2f; val y = height / 2f
        p.style = Paint.Style.FILL; p.color = 0x558B5CF6; c.drawCircle(x, y, context.dp(86).toFloat(), p)
        p.color = 0xFF07060D.toInt(); c.drawCircle(x + dx, y + dy, context.dp(62).toFloat(), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(1).toFloat(); p.color = ACCENT
        c.drawCircle(x + dx, y + dy, context.dp(62).toFloat(), p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER
        p.textSize = context.dp(18).toFloat()
        c.drawText(if (swipe) "Drag away" else "Dismiss", x + dx, y + dy + p.textSize / 3, p)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y }
            MotionEvent.ACTION_MOVE -> if (swipe) { dx = e.x - x0; dy = e.y - y0 }
            else -> {
                val far = Math.hypot(dx.toDouble(), dy.toDouble()) > context.dp(80)
                dx = 0f; dy = 0f
                if (e.action == MotionEvent.ACTION_UP && (far || !swipe)) done()
            }
        }
        invalidate(); return true
    }
}

fun Activity.screen(content: View) {
    val file = wallpaper()
    val bg: Drawable = if (file.exists()) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 1600)
        o.inJustDecodeBounds = false
        BitmapFactory.decodeFile(file.path, o)?.let { b ->
            object : Drawable() {
                override fun draw(c: Canvas) {
                    val s = maxOf(bounds.width() / b.width.toFloat(), bounds.height() / b.height.toFloat())
                    val w = b.width * s; val h = b.height * s
                    val x = (bounds.width() - w) / 2; val y = (bounds.height() - h) / 2
                    c.drawBitmap(b, null, RectF(x, y, x + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
                    c.drawColor(0x88000000.toInt())
                }
                override fun setAlpha(a: Int) {}
                override fun setColorFilter(f: ColorFilter?) {}
                @Deprecated("") override fun getOpacity() = PixelFormat.OPAQUE
            }
        } ?: ColorDrawable(Color.BLACK)
    } else object : Drawable() {
        override fun draw(c: Canvas) {
            c.drawColor(0xFF07060D.toInt())
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = RadialGradient(0f, 0f, bounds.width() * 1.1f,
                intArrayOf(0xCC5B3AA8.toInt(), 0x44311F6B, 0), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(bounds, p)
        }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("") override fun getOpacity() = PixelFormat.OPAQUE
    }
    setContentView(edge(window, content, bg))
}
fun edge(w: Window, content: View, bg: Drawable) = FrameLayout(content.context).apply {
    w.statusBarColor = 0
    w.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    background = bg; fitsSystemWindows = true; addView(content)
}
