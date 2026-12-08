package app.zikirreminder

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
val GREY = Color.parseColor("#E8E8E8")
val MUTED = Color.parseColor("#555555")

fun Context.dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

fun box(fill: Int, radius: Float, stroke: Int = 0, strokeColor: Int = Color.BLACK): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(fill)
    g.cornerRadius = radius
    if (stroke > 0) g.setStroke(stroke, strokeColor)
    return g
}

fun Context.tv(text: String, sp: Float, bold: Boolean = false, color: Int = Color.BLACK): TextView {
    val t = TextView(this)
    t.text = text
    t.textSize = sp
    t.setTextColor(color)
    if (bold) t.setTypeface(Typeface.DEFAULT_BOLD)
    return t
}

fun Context.button(text: String, bg: Int, fg: Int, sp: Float = 16f, onClick: () -> Unit): Button {
    val b = Button(this)
    b.text = text
    b.isAllCaps = false
    b.textSize = sp
    b.setTextColor(fg)
    b.background = box(bg, dp(10).toFloat())
    b.stateListAnimator = null
    b.minWidth = 0
    b.minimumWidth = 0
    b.minHeight = 0
    b.minimumHeight = 0
    b.setPadding(dp(12), dp(8), dp(12), dp(8))
    b.setOnClickListener { onClick() }
    b.setOnTouchListener { v, e ->
        if (e.action == MotionEvent.ACTION_DOWN) {
            v.alpha = 0.6f
        } else if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) {
            v.alpha = 1f
        }
        false
    }
    return b
}

fun Context.edit(text: String, hint: String = "", number: Boolean = false): EditText {
    val e = EditText(this)
    e.setText(text)
    e.hint = hint
    e.setTextColor(Color.BLACK)
    e.textSize = 16f
    if (number) e.inputType = InputType.TYPE_CLASS_NUMBER
    return e
}

fun Context.section(t: String): TextView {
    val v = tv(t, 18f, true)
    v.setPadding(0, dp(16), 0, dp(6))
    return v
}

/** Standard screen: black title bar, scrolling body, optional fixed bottom bar. */
fun Activity.page(title: String, bottom: View?, build: (LinearLayout) -> Unit) {
    val root = LinearLayout(this)
    root.orientation = LinearLayout.VERTICAL
    root.setBackgroundColor(Color.WHITE)
    val bar = tv(title, 22f, true, Color.WHITE)
    bar.setBackgroundColor(Color.BLACK)
    bar.setPadding(dp(18), dp(16), dp(18), dp(16))
    root.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
    val body = LinearLayout(this)
    body.orientation = LinearLayout.VERTICAL
    body.setPadding(dp(14), dp(12), dp(14), dp(12))
    val sv = ScrollView(this)
    sv.addView(body)
    root.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f))
    if (bottom != null) root.addView(bottom)
    setContentView(root)
    build(body)
}

object Sound {
    fun chime() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            Handler(Looper.getMainLooper()).postDelayed({ tg.release() }, 600)
        } catch (e: Exception) {
        }
    }
}

/** A thin rounded progress bar that animates smoothly. */
class BarView(c: Context, private val track: Int, initialFill: Int) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var fraction = 0f
    var fillColor = initialFill
    private var anim: ValueAnimator? = null

    fun setFraction(f: Float, animate: Boolean = true) {
        anim?.cancel()
        if (!animate) {
            fraction = f
            invalidate()
            return
        }
        val a = ValueAnimator.ofFloat(fraction, f)
        a.duration = 300
        a.addUpdateListener { fraction = it.animatedValue as Float; invalidate() }
        a.start()
        anim = a
    }

    override fun onDraw(cv: Canvas) {
        val r = height / 2f
        paint.color = track
        cv.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, paint)
        paint.color = fillColor
        cv.drawRoundRect(0f, 0f, width * fraction.coerceIn(0f, 1f), height.toFloat(), r, r, paint)
    }
}

/** Black and grey confetti that falls when everything is done. */
class ConfettiView(c: Context) : View(c) {
    private class P(var x: Float, var y: Float, val vx: Float, val vy: Float, val r: Float, val color: Int)

    private val parts = mutableListOf<P>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors = intArrayOf(Color.BLACK, Color.parseColor("#444444"), Color.parseColor("#888888"), Color.parseColor("#BBBBBB"))

    fun burst() {
        parts.clear()
        val w = maxOf(width.toFloat(), 300f)
        val rnd = java.util.Random()
        for (i in 0 until 45) {
            parts.add(P(rnd.nextFloat() * w, -20f, (rnd.nextFloat() - 0.5f) * 3f, 4f + rnd.nextFloat() * 6f,
                4f + rnd.nextFloat() * 5f, colors[rnd.nextInt(colors.size)]))
        }
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 1600
        a.addUpdateListener {
            for (p in parts) {
                p.x += p.vx
                p.y += p.vy
            }
            invalidate()
        }
        a.start()
    }

    override fun onDraw(cv: Canvas) {
        for (p in parts) {
            paint.color = p.color
            cv.drawCircle(p.x, p.y, p.r, paint)
        }
    }
}

class MaxScroll(c: Context, private val maxPx: Int) : ScrollView(c) {
    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxPx, View.MeasureSpec.AT_MOST))
    }
}

/** One zikir (or one item in a section) with a tap counter. */
class CounterCard(private val ctx: Context, private val cfg: Cfg, private val e: Entry, private val onChange: () -> Unit) {
    val target = maxOf(1, e.target)
    var count = e.count.coerceIn(0, target)
    val view = LinearLayout(ctx)
    private val bg = box(Color.WHITE, ctx.dp(14).toFloat(), ctx.dp(2))
    private val name = ctx.tv((if (e.pinned) "★ " else "") + e.label, 20f, true)
    private val sub = ctx.tv("", 14f, false, MUTED)
    private val big = ctx.tv("0", 28f, true)
    private val bar = BarView(ctx, Color.parseColor("#DDDDDD"), Color.parseColor("#666666"))

    init {
        view.orientation = LinearLayout.VERTICAL
        view.background = bg
        view.setPadding(ctx.dp(14), ctx.dp(12), ctx.dp(14), ctx.dp(12))
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val left = LinearLayout(ctx)
        left.orientation = LinearLayout.VERTICAL
        left.addView(name)
        left.addView(sub)
        row.addView(left, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (target > 1) {
            row.addView(ctx.button("−", GREY, Color.BLACK, 20f) { set(count - 1) }, LinearLayout.LayoutParams(ctx.dp(46), ctx.dp(52)))
            big.gravity = Gravity.CENTER
            big.minWidth = ctx.dp(54)
            row.addView(big)
            row.addView(ctx.button("+1", Color.BLACK, Color.WHITE, 22f) { set(count + 1) }, LinearLayout.LayoutParams(ctx.dp(70), ctx.dp(52)))
        }
        val single = target == 1
        val tick = ctx.button("✓", if (single) Color.BLACK else GREY, if (single) Color.WHITE else Color.BLACK, 20f) { set(target) }
        val lp = LinearLayout.LayoutParams(if (single) ctx.dp(70) else ctx.dp(48), ctx.dp(52))
        lp.leftMargin = ctx.dp(6)
        row.addView(tick, lp)
        view.addView(row)
        val bl = LinearLayout.LayoutParams(MATCH, ctx.dp(8))
        bl.topMargin = ctx.dp(10)
        view.addView(bar, bl)
        render(false)
    }

    private fun render(animate: Boolean) {
        val done = count >= target
        val split = e.total != target
        var t = if (done) (if (split) "Part done ✓" else "Completed ✓") else "$count / $target  ·  ${target - count} left"
        if (split) t += "  ·  today ${e.base + count} / ${e.total}"
        sub.text = t
        big.text = count.toString()
        bg.setColor(if (done) Color.parseColor("#EEEEEE") else Color.WHITE)
        bar.fillColor = if (done) Color.BLACK else Color.parseColor("#666666")
        bar.setFraction(count.toFloat() / target, animate)
    }

    fun set(n: Int) {
        val v = n.coerceIn(0, target)
        if (v == count) return
        val old = count
        count = v
        Store.setCount(ctx, cfg, e.key, e.total, e.base + v)
        render(true)
        big.animate().scaleX(1.35f).scaleY(1.35f).setDuration(90).withEndAction {
            big.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
        }.start()
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        if (v >= target && old < target) {
            val a = ValueAnimator.ofArgb(Color.parseColor("#B5B5B5"), Color.parseColor("#EEEEEE"))
            a.duration = 400
            a.addUpdateListener { bg.setColor(it.animatedValue as Int) }
            a.start()
            if (cfg.sound) Sound.chime()
        }
        onChange()
    }
}

interface Hooks {
    fun onClose()
    fun onSnooze()
    fun onSettings()
    fun onExpire()
}

/** The popup card: header with countdown, the zikir counters, and Snooze / Settings / Close. */
class PopupPanel(ctx: Context, private val cfg: Cfg, model: PopupModel, private val hooks: Hooks) : LinearLayout(ctx) {
    var expired = false
    private val cards = mutableListOf<CounterCard>()
    private val title = ctx.tv("Time for Zikir", 22f, true, Color.WHITE)
    private val timer = ctx.tv("", 44f, true, Color.WHITE)
    private val info = ctx.tv("", 13f, false, Color.parseColor("#CCCCCC"))
    private val timeBar = BarView(ctx, Color.parseColor("#666666"), Color.WHITE)
    private val confetti = ConfettiView(ctx)
    private var countdown: CountDownTimer? = null
    private var celebrated = false
    private val totalMs = maxOf(1, model.minutes) * 60000L

    init {
        orientation = VERTICAL
        background = box(Color.WHITE, ctx.dp(18).toFloat())
        clipToOutline = true

        val head = FrameLayout(ctx)
        head.setBackgroundColor(Color.BLACK)
        val hc = LinearLayout(ctx)
        hc.orientation = VERTICAL
        hc.gravity = Gravity.CENTER_HORIZONTAL
        hc.setPadding(ctx.dp(24), ctx.dp(16), ctx.dp(24), ctx.dp(14))
        title.gravity = Gravity.CENTER
        timer.gravity = Gravity.CENTER
        info.gravity = Gravity.CENTER
        hc.addView(title)
        hc.addView(timer)
        val tb = LayoutParams(MATCH, ctx.dp(6))
        tb.topMargin = ctx.dp(6)
        hc.addView(timeBar, tb)
        val il = LayoutParams(MATCH, WRAP)
        il.topMargin = ctx.dp(10)
        hc.addView(info, il)
        head.addView(hc, FrameLayout.LayoutParams(MATCH, WRAP))
        head.addView(confetti, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(head, LayoutParams(MATCH, WRAP))

        val maxH = (ctx.resources.displayMetrics.heightPixels * 0.5).toInt()
        val scroll = MaxScroll(ctx, maxH)
        val inner = LinearLayout(ctx)
        inner.orientation = VERTICAL
        inner.setPadding(ctx.dp(8), ctx.dp(8), ctx.dp(8), ctx.dp(8))
        for (e in model.entries) {
            if (e.heading != null) {
                val h = ctx.tv(e.heading, 18f, true)
                h.setPadding(ctx.dp(6), ctx.dp(10), 0, ctx.dp(2))
                inner.addView(h)
            } else {
                val card = CounterCard(ctx, cfg, e) { changed() }
                cards.add(card)
                val lp = LayoutParams(MATCH, WRAP)
                lp.setMargins(ctx.dp(4), ctx.dp(5), ctx.dp(4), ctx.dp(5))
                inner.addView(card.view, lp)
            }
        }
        scroll.addView(inner)
        addView(scroll, LayoutParams(MATCH, WRAP))

        val foot = LinearLayout(ctx)
        foot.orientation = HORIZONTAL
        foot.setPadding(ctx.dp(10), ctx.dp(8), ctx.dp(10), ctx.dp(12))
        val fl = { LayoutParams(0, ctx.dp(48), 1f).also { it.setMargins(ctx.dp(4), 0, ctx.dp(4), 0) } }
        foot.addView(ctx.button("Snooze ${cfg.snooze}m", GREY, Color.BLACK, 14f) { hooks.onSnooze() }, fl())
        foot.addView(ctx.button("Settings", GREY, Color.BLACK, 14f) { hooks.onSettings() }, fl())
        foot.addView(ctx.button("Close", Color.BLACK, Color.WHITE, 14f) { hooks.onClose() }, fl())
        addView(foot, LayoutParams(MATCH, WRAP))

        // fade and slide in
        alpha = 0f
        translationY = ctx.dp(30).toFloat()
        post { animate().alpha(1f).translationY(0f).setDuration(260).start() }
        updateInfo()
        countdown = object : CountDownTimer(totalMs, 1000) {
            override fun onTick(ms: Long) {
                val s = ms / 1000
                timer.text = "%d:%02d".format(s / 60, s % 60)
                timeBar.setFraction(ms.toFloat() / totalMs, false)
            }

            override fun onFinish() {
                timer.text = "Time's up"
                timeBar.setFraction(0f, false)
                expired = true
                hooks.onExpire()
            }
        }.start()
    }

    private fun updateInfo() {
        val s = Store.stats(context, cfg)
        info.text = "Today: ${s.ticks} done   |   Rounds: ${s.roundsToday}   |   Streak: ${s.streak} day(s)"
    }

    private fun changed() {
        updateInfo()
        val all = cards.all { it.count >= it.target }
        if (all && !celebrated) {
            celebrated = true
            title.text = "Alhamdulillah! All done"
            confetti.burst()
        } else if (!all && celebrated) {
            celebrated = false
            title.text = "Time for Zikir"
        }
    }

    override fun onDetachedFromWindow() {
        countdown?.cancel()
        super.onDetachedFromWindow()
    }
}
