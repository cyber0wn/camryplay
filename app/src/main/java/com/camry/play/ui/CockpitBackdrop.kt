package com.camry.play.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.widget.TextView
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 冰蓝驾驶舱主背景：深邃渐变底色 + 冰蓝环境光晕 + 顶部/底部仪表地平线弧与 29 根微刻度。
 * 只在尺寸变化时生成 Shader，绘制时不分配对象。
 */
internal class CockpitBackdropDrawable(private val p: Palette) : Drawable() {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow2Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private var cachedW = -1
    private var cachedH = -1

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        ensureShaders(bounds.width(), bounds.height())
    }

    private fun ensureShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0 || (w == cachedW && h == cachedH)) return
        cachedW = w
        cachedH = h
        bgPaint.shader = LinearGradient(
            0f, 0f, w.toFloat() * 0.85f, h.toFloat(),
            intArrayOf(p.bgTop, p.bgMid, p.bgBot),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        glowPaint.shader = RadialGradient(
            w * 0.72f, h * 0.25f, w * 0.48f,
            intArrayOf(p.glow, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        val g2 = if (p.isNight) 0x181C82FF else 0x122B7CF6
        glow2Paint.shader = RadialGradient(
            w * 0.90f, h * 0.88f, w * 0.34f,
            intArrayOf(g2, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        ensureShaders(b.width(), b.height())

        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        canvas.drawRect(0f, 0f, w, h, glowPaint)
        canvas.drawRect(0f, 0f, w, h, glow2Paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        bgPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bgPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/** 斜切磨砂玻璃卡片背景：顶底柔光渐变 + 细描边 + 顶部微弱高光线。 */
internal fun cockpitCard(p: Palette, radiusPx: Float, strokeW: Int = 2): Drawable {
    val body = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(p.cardTop, p.cardBot),
    ).apply {
        cornerRadius = radiusPx
        if (strokeW > 0) setStroke(strokeW, p.cardBorder)
    }
    val bevel = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(withAlpha(p.cardBevel, if (p.isNight) 0x1E else 0xA0), Color.TRANSPARENT),
    ).apply {
        cornerRadius = radiusPx
    }
    return LayerDrawable(arrayOf(body, bevel)).apply {
        setLayerInset(1, strokeW, strokeW, strokeW, (radiusPx * 1.5f).toInt())
    }
}

/** 对角线渐变圆角矩形（用于亮蓝主按钮、导航胶囊等）。 */
internal fun cockpitGradient(c1: Int, c2: Int, radiusPx: Float, strokeW: Int = 0, stroke: Int = 0): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c1, c2)).apply {
        cornerRadius = radiusPx
        if (strokeW > 0) setStroke(strokeW, stroke)
    }

/**
 * 轻量级时钟文本：不依赖 TextClock（规避 API 25 / Robolectric 环境下 Settings.System Shadow 异常）。
 * 只在窗口附着期间每 30 秒刷新一次，脱离窗口自动停止。
 */
internal class CockpitClockView(ctx: Context, sizeDp: Float = 28f) : TextView(ctx) {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 30_000L)
        }
    }

    init {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp)
        typeface = weight(600)
        includeFontPadding = false
        maxLines = 1
        letterSpacing = -0.015f
        fontFeatureSettings = "tnum"
        updateClock()
    }

    private fun updateClock() {
        val cal = Calendar.getInstance()
        val hh = cal.get(Calendar.HOUR_OF_DAY)
        val mm = cal.get(Calendar.MINUTE)
        text = "${if (hh < 10) "0" else ""}$hh:${if (mm < 10) "0" else ""}$mm"
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(tick)
        updateClock()
        handler.postDelayed(tick, 30_000L)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        super.onDetachedFromWindow()
    }
}
