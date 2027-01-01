package com.camry.play.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.camry.play.Pref
import com.camry.play.Prefs
import com.camry.play.R

// 界面全部用代码搭原生 View，不走 XML 解析。尺寸按 1280×720、160 dpi 的稿子写，单位是 dp。

const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT

/**
 * 按 1280×720 车机设计基准自适应缩放系数：
 * 凯美瑞车机（1280×720 @ 160dpi）为精确 1.0；高 DPI 模拟器也自动保持 1:1 构图。
 */
fun Context.uiScale(): Float {
    val dm = resources.displayMetrics
    return if (dm.widthPixels > dm.heightPixels && dm.widthPixels > 0) dm.widthPixels / 1280f else dm.density
}

/** dp 转像素（按 1280 设计基准缩放）。0、WRAP、MATCH 原样返回。 */
fun Context.dp(v: Int): Int = if (v <= 0) v else (v * uiScale() + 0.5f).toInt()

/** dp 转像素（支持小数，用于 1.5dp 精细玻璃描边与字号）。 */
fun Context.dpf(v: Float): Float = v * uiScale()

/** 跟随「界面大小」（小 / 中 / 大）的应用自身实时缩放系数。 */
fun uiZoom(): Float = when ((Prefs[Prefs.UI_SIZE] - 1).coerceIn(0, 2)) {
    0 -> 0.90f
    2 -> 1.12f
    else -> 1.00f
}

/** 跟随「界面大小」缩放的 dp 转像素。0、WRAP、MATCH 原样返回。 */
fun Context.zdp(v: Int): Int = if (v <= 0) v else (v * uiScale() * uiZoom() + 0.5f).toInt()

/** 跟随「界面大小」缩放的 dp 转像素（支持小数，用于字号）。 */
fun Context.zdpf(v: Float): Float = v * uiScale() * uiZoom()

/** 通透圆角卡片（白天模式带极轻原生投影，黑夜模式靠液态玻璃折射高光边分层，零模糊开销）。 */
fun View.elevateCard(dpElev: Float = 2f) {
    outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
    clipToOutline = false
    elevation = if (Theme.c.isNight) 0f else context.dpf(dpElev)
}

fun box(color: Int, radius: Float = 0f, strokeW: Int = 0, stroke: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (strokeW > 0) setStroke(strokeW, stroke)
    }

/** 可按的底：圆角纯色（或描边），按下有水波。 */
fun Context.pressable(color: Int, radius: Int = 12, strokeW: Int = 0, stroke: Int = 0): Drawable {
    val r = dp(radius).toFloat()
    return RippleDrawable(ColorStateList.valueOf(Theme.c.press), box(color, r, dp(strokeW), stroke), box(Color.WHITE, r))
}

/** 可按的渐变底：用于亮蓝主操作按钮。 */
fun Context.pressableGradient(c1: Int, c2: Int, radius: Int = 12, strokeW: Int = 0, stroke: Int = 0): Drawable {
    val r = dp(radius).toFloat()
    return RippleDrawable(ColorStateList.valueOf(Theme.c.press), cockpitGradient(c1, c2, r, dp(strokeW), stroke), box(Color.WHITE, r))
}

/** 可按的液态玻璃胶囊底：用于 Hero 右上浮动按钮、耗时徽章与返回首页胶囊。 */
internal fun Context.pressableGlassPill(bg: Int, radius: Int, isNight: Boolean, accentRim: Int = 0): Drawable {
    val r = dp(radius).toFloat()
    val strokeW = maxOf(1, dpf(1.4f).toInt())
    return RippleDrawable(ColorStateList.valueOf(Theme.c.press), liquidPill(bg, r, strokeW, isNight, accentRim), box(Color.WHITE, r))
}

/** 可按的高透液态玻璃白卡底：用于首页 3×2 卡片与胶囊交互区。 */
internal fun Context.pressableCard(p: Palette, radiusDp: Int = 23): Drawable {
    val r = dp(radiusDp).toFloat()
    val strokeW = maxOf(1, dpf(1.6f).toInt())
    return RippleDrawable(ColorStateList.valueOf(p.press), cockpitCard(p, r, strokeW), box(Color.WHITE, r))
}

private val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

fun weight(w: Int): Typeface = if (w >= 600) Typeface.DEFAULT_BOLD else if (w >= 500) MEDIUM else Typeface.DEFAULT

fun Context.label(text: CharSequence?, size: Int, color: Int = Theme.c.tx, weight: Int = 400): TextView =
    TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_PX, zdpf(size.toFloat()))
        setTextColor(color)
        typeface = weight(weight)
        includeFontPadding = false
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

fun Context.icon(res: Int, color: Int = Theme.c.tx): ImageView = ImageView(this).apply {
    setImageResource(res)
    setColorFilter(color)
}

private fun Context.linear(o: Int, gap: Int, g: Int): LinearLayout = LinearLayout(this).apply {
    orientation = o
    gravity = g
    if (gap > 0) {
        dividerDrawable = GradientDrawable().apply { setSize(dp(gap), dp(gap)) }
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
    }
}

/** 横排。[gap] 是相邻两项的间距。 */
fun Context.row(gap: Int = 0, gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout = linear(LinearLayout.HORIZONTAL, gap, gravity)

/** 竖排。 */
fun Context.col(gap: Int = 0, gravity: Int = Gravity.NO_GRAVITY): LinearLayout = linear(LinearLayout.VERTICAL, gap, gravity)

fun <T : View> LinearLayout.add(
    v: T, w: Int = WRAP, h: Int = WRAP, weight: Float = 0f, ml: Int = 0, mt: Int = 0, mr: Int = 0, mb: Int = 0, gravity: Int = -1,
): T {
    val c = context
    val lp = LinearLayout.LayoutParams(c.dp(w), c.dp(h), weight)
    lp.setMargins(c.dp(ml), c.dp(mt), c.dp(mr), c.dp(mb))
    lp.gravity = gravity
    addView(v, lp)
    return v
}

/** 按「界面大小」缩放宽高的 LinearLayout.add（用于 UpdateSheet / 弹窗控件）。 */
fun <T : View> LinearLayout.addZ(
    v: T, w: Int = WRAP, h: Int = WRAP, weight: Float = 0f, ml: Int = 0, mt: Int = 0, mr: Int = 0, mb: Int = 0, gravity: Int = -1,
): T {
    val c = context
    val lp = LinearLayout.LayoutParams(c.zdp(w), c.zdp(h), weight)
    lp.setMargins(c.dp(ml), c.dp(mt), c.dp(mr), c.dp(mb))
    lp.gravity = gravity
    addView(v, lp)
    return v
}

/** 占掉剩下的空间。 */
fun LinearLayout.space() {
    addView(View(context), LinearLayout.LayoutParams(0, 0, 1f))
}

fun <T : View> FrameLayout.put(
    v: T, w: Int = MATCH, h: Int = MATCH, gravity: Int = Gravity.NO_GRAVITY, ml: Int = 0, mt: Int = 0, mr: Int = 0, mb: Int = 0,
): T {
    val c = context
    val lp = FrameLayout.LayoutParams(c.dp(w), c.dp(h), gravity)
    lp.setMargins(c.dp(ml), c.dp(mt), c.dp(mr), c.dp(mb))
    addView(v, lp)
    return v
}

/** 按「界面大小」缩放宽高的 FrameLayout.put。 */
fun <T : View> FrameLayout.putZ(
    v: T, w: Int = MATCH, h: Int = MATCH, gravity: Int = Gravity.NO_GRAVITY, ml: Int = 0, mt: Int = 0, mr: Int = 0, mb: Int = 0,
): T {
    val c = context
    val lp = FrameLayout.LayoutParams(c.zdp(w), c.zdp(h), gravity)
    lp.setMargins(c.dp(ml), c.dp(mt), c.dp(mr), c.dp(mb))
    addView(v, lp)
    return v
}

/** 一条细分隔线，加进竖排里。 */
fun LinearLayout.line() {
    addView(View(context).apply { setBackgroundColor(Theme.c.ln) }, LinearLayout.LayoutParams(MATCH, maxOf(1, context.dp(1))))
}

/** 按钮：可带图标，文字和样式可以随时换。 */
class Btn(ctx: Context) : LinearLayout(ctx) {
    private val icon = ImageView(ctx)
    private val text = ctx.label("", 22)

    init {
        gravity = Gravity.CENTER
        addView(icon, LayoutParams(ctx.dp(24), ctx.dp(24)).apply { rightMargin = ctx.dp(10) })
        addView(text)
    }

    fun set(label: String, iconRes: Int = 0, kind: Int = CTL): Btn {
        val c = Theme.c
        val fg = when (kind) {
            PRI -> c.acTx
            DANGER -> c.bad
            DANGER_ON -> c.badTx
            OFF -> c.mu
            else -> c.tx
        }
        background = when (kind) {
            PRI -> context.pressableGradient(c.ac, c.ac2, 12, 1, 0x38FFFFFF)
            CTL2 -> context.pressable(c.ctl2, 12, 1, c.cardBorder)
            DANGER -> context.pressable(c.badSoft, 12, 1, withAlpha(c.bad, 0x66))
            DANGER_ON -> context.pressable(c.bad, 12)
            OFF -> box(c.ctl, context.dp(12).toFloat(), maxOf(1, context.dp(1)), c.ln)
            else -> context.pressable(c.ctl, 12, 1, c.cardBorder)
        }
        val pad = context.dp(if (kind == PRI) 32 else 24)
        setPadding(pad, 0, pad, 0)
        text.text = label
        text.setTextColor(fg)
        text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (kind == PRI || kind == OFF) 24f else 22f)
        text.typeface = weight(if (kind == CTL || kind == CTL2) 500 else 600)
        icon.visibility = if (iconRes == 0) GONE else VISIBLE
        if (iconRes != 0) {
            icon.setImageResource(iconRes)
            icon.setColorFilter(fg)
        }
        isEnabled = kind != OFF
        return this
    }

    companion object {
        const val CTL = 0        // 灰底，普通操作
        const val CTL2 = 1       // 弹出面板上的灰底
        const val PRI = 2        // 主操作
        const val DANGER = 3     // 危险操作，红描边
        const val DANGER_ON = 4  // 危险操作等待确认，红底
        const val OFF = 5        // 不可用
    }
}

fun Context.btn(label: String, icon: Int = 0, kind: Int = Btn.CTL, onClick: (() -> Unit)? = null): Btn =
    Btn(this).apply {
        set(label, icon, kind)
        if (onClick != null) setOnClickListener { onClick() }
    }

/** 开关。 */
class Toggle(ctx: Context, on: Boolean, private val onChange: (Boolean) -> Unit) : View(ctx) {
    var on = on
        set(v) {
            field = v
            invalidate()
        }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = ctx.resources.displayMetrics.density

    init {
        setOnClickListener {
            this.on = !this.on
            onChange(this.on)
        }
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((80 * d).toInt(), (44 * d).toInt())

    private val trackRect = android.graphics.RectF()
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun onDraw(c: Canvas) {
        val t = Theme.c
        val h = height.toFloat()
        val w = width.toFloat()
        trackRect.set(0f, 0f, w, h)
        if (on) {
            paint.color = t.ok
            c.drawRoundRect(trackRect, h / 2, h / 2, paint)
        } else {
            paint.color = t.off
            c.drawRoundRect(trackRect, h / 2, h / 2, paint)
        }
        paint.color = Color.WHITE
        val r = 16.5f * d
        c.drawCircle(if (on) w - 5 * d - r else 5 * d + r, h / 2, r, paint)
    }
}

/** 几选一：参考图圆角胶囊底槽 + 亮蓝实心选中项。 */
class Segmented(ctx: Context, labels: Array<String>, sel: Int, itemW: Int = 0, private val onSel: (Int) -> Unit) : LinearLayout(ctx) {
    var sel = sel
        set(v) {
            field = v
            paint()
        }

    init {
        val p = ctx.dp(4)
        setPadding(p, p, p, p)
        background = box(Theme.c.ctl, ctx.dp(14).toFloat())
        dividerDrawable = GradientDrawable().apply { setSize(ctx.dp(4), 0) }
        showDividers = SHOW_DIVIDER_MIDDLE
        for (i in labels.indices) {
            val t = ctx.label(labels[i], 20)
            t.gravity = Gravity.CENTER
            if (itemW == 0) {
                t.minWidth = ctx.dp(88)
                t.setPadding(ctx.dp(18), 0, ctx.dp(18), 0)
            }
            t.setOnClickListener {
                if (!isEnabled) return@setOnClickListener
                if (this.sel != i) {
                    this.sel = i
                    onSel(i)
                }
            }
            addView(t, LayoutParams(if (itemW == 0) WRAP else ctx.dp(itemW), ctx.dp(46)))
        }
        paint()
    }

    private fun paint() {
        val c = Theme.c
        background = box(c.ctl, context.dp(14).toFloat())
        for (i in 0 until childCount) {
            val t = getChildAt(i) as TextView
            val on = i == sel
            t.background = if (on) context.pressable(c.ac, 10) else context.pressable(0, 10)
            t.setTextColor(if (on) c.acTx else c.tx)
            t.typeface = weight(if (on) 600 else 500)
        }
    }
}

/** 加减一个数。 */
class Stepper(
    ctx: Context, value: Int, private val unit: String, private val min: Int, private val max: Int, private val step: Int,
    private val onChange: (Int) -> Unit,
) : LinearLayout(ctx) {
    var value = value
        private set
    private val text = ctx.label("", 28, weight = 600)

    init {
        gravity = Gravity.CENTER_VERTICAL
        addView(key(R.drawable.ic_minus, -step), LayoutParams(ctx.dp(64), ctx.dp(56)))
        text.gravity = Gravity.CENTER
        addView(text, LayoutParams(ctx.dp(152), WRAP))
        addView(key(R.drawable.ic_plus, step), LayoutParams(ctx.dp(64), ctx.dp(56)))
        show()
    }

    private fun key(icon: Int, by: Int): View = FrameLayout(context).apply {
        val c = Theme.c
        background = context.pressable(c.ctl, 11, 1, c.cardBorder)
        put(context.icon(icon), 26, 26, Gravity.CENTER)
        setOnClickListener {
            val v = (value + by).coerceIn(min, max)
            if (v != value) {
                value = v
                show()
                onChange(v)
            }
        }
    }

    private fun show() {
        val n = value.toString()
        val s = SpannableString("$n $unit")
        s.setSpan(AbsoluteSizeSpan(20, true), n.length, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.setSpan(ForegroundColorSpan(Theme.c.mu), n.length, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.text = s
    }
}

/** 设置项左边的名字和说明：名字是短名词，说明是下面的灰色小字。 */
fun Context.caption(title: String, sub: String): LinearLayout = col(2).apply {
    add(label(title, 26, weight = 500))
    add(label(sub, 20, Theme.c.mu))
}

/** 一行设置：左边名字和说明，右边控件。[first] 为假时上面带分隔线。右边是开关时点整行都能切换。 */
fun LinearLayout.setting(title: String, sub: String, control: View, first: Boolean = false, h: Int = 84) {
    if (!first) line()
    val r = context.row()
    r.add(context.caption(title, sub), 0, WRAP, 1f)
    r.add(control, ml = 16)
    if (control is Toggle) r.setOnClickListener { control.performClick() }
    add(r, MATCH, h)
}

fun Context.toggle(p: Pref): Toggle = Toggle(this, Prefs.on(p)) { Prefs[p] = if (it) 1 else 0 }

fun Context.choice(p: Pref, labels: Array<String>, itemW: Int = 0): Segmented =
    Segmented(this, labels, Prefs[p], itemW) { Prefs[p] = it }

/** View 在窗口上时订阅，离开时退订。 */
fun View.whileAttached(on: () -> Unit, off: () -> Unit) {
    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = on()
        override fun onViewDetachedFromWindow(v: View) = off()
    })
}

/** 一页：内容，加上标题右边可选的一块。 */
class Page(val content: View, val right: View? = null)
