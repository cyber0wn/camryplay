package com.camry.play.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.widget.TextView
import java.util.Calendar

/**
 * Liquid Glass 流光丝带背景：半分辨率离线位图缓存（640×360 ≈ 900 KB），
 * 将多层径向光晕与斜向贝塞尔丝绸光带压缩为单次纹理贴图，API 25 / i.MX6 零模糊开销、60fps 流畅。
 * 替换旧位图时不主动 recycle()，交由 GC 回收以保障 API 25 RenderThread 安全。
 */
internal class CockpitBackdropDrawable(private val p: Palette) : Drawable() {
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = Rect()

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return
        val bw = maxOf(1, w / 2)
        val bh = maxOf(1, h / 2)
        val night = p.isNight
        var bmp = cachedBmp
        if (bmp == null || bmp.isRecycled || cachedW != bw || cachedH != bh || cachedNight != night) {
            bmp = try {
                Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also {
                    renderWallpaper(Canvas(it), bw.toFloat(), bh.toFloat(), p)
                }
            } catch (_: OutOfMemoryError) {
                null
            }
            if (bmp != null) {
                cachedBmp = bmp
                cachedW = bw
                cachedH = bh
                cachedNight = night
            }
        }
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        if (bmp != null) {
            dst.set(0, 0, w, h)
            canvas.drawBitmap(bmp, null, dst, bmpPaint)
        } else {
            renderWallpaper(canvas, w.toFloat(), h.toFloat(), p)
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        bmpPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bmpPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    companion object {
        @Volatile internal var cachedBmp: Bitmap? = null
        @Volatile private var cachedW = 0
        @Volatile private var cachedH = 0
        @Volatile private var cachedNight = false

        private fun renderWallpaper(cv: Canvas, w: Float, h: Float, p: Palette) {
            val night = p.isNight
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val path = Path()

            // 1) 基底斜向渐变（晴空冰蓝 / 深海午夜）
            paint.shader = LinearGradient(
                0f, 0f, w * 0.85f, h,
                intArrayOf(p.bgTop, p.bgMid, p.bgBot),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            cv.drawRect(0f, 0f, w, h, paint)

            // 2) 三层柔和环境折射光晕
            paint.shader = RadialGradient(
                w * 0.24f, h * 0.18f, w * 0.52f,
                if (night) 0x5238BDF8 else 0x5756CCF2,
                0x00000000,
                Shader.TileMode.CLAMP,
            )
            cv.drawRect(0f, 0f, w, h, paint)

            paint.shader = RadialGradient(
                w * 0.84f, h * 0.82f, w * 0.56f,
                if (night) 0x577C5CFA else 0x4DC4B5FD,
                0x00000000,
                Shader.TileMode.CLAMP,
            )
            cv.drawRect(0f, 0f, w, h, paint)

            paint.shader = RadialGradient(
                w * 0.72f, h * 0.20f, w * 0.44f,
                if (night) 0x4D2563EB else 0x4760A5FA,
                0x00000000,
                Shader.TileMode.CLAMP,
            )
            cv.drawRect(0f, 0f, w, h, paint)

            // 3) 丝绸流光波带 #1（主对角液态玻璃光带）
            path.reset()
            path.moveTo(-w * 0.05f, h * 0.72f)
            path.cubicTo(w * 0.22f, h * 0.36f, w * 0.54f, h * 0.88f, w * 1.05f, h * 0.22f)
            path.lineTo(w * 1.05f, h * 0.68f)
            path.cubicTo(w * 0.62f, h * 1.08f, w * 0.28f, h * 0.62f, -w * 0.05f, h * 0.98f)
            path.close()
            paint.shader = LinearGradient(
                0f, h * 0.30f, w, h * 0.70f,
                if (night) intArrayOf(0x6B1E3A8A, 0x5238BDF8, 0x4D8B5CF6)
                else intArrayOf(0x9EFFFFFF.toInt(), 0x6193C5FD, 0x57DDD6FE),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            cv.drawPath(path, paint)

            // 4) 丝绸流光波带 #2（交叉冰霜柔光带）
            path.reset()
            path.moveTo(w * 0.12f, -h * 0.05f)
            path.cubicTo(w * 0.44f, h * 0.42f, w * 0.72f, h * 0.08f, w * 1.05f, h * 0.56f)
            path.lineTo(w * 1.05f, h * 0.34f)
            path.cubicTo(w * 0.70f, -h * 0.06f, w * 0.46f, h * 0.26f, w * 0.28f, -h * 0.05f)
            path.close()
            paint.shader = LinearGradient(
                w * 0.15f, 0f, w, h * 0.55f,
                if (night) intArrayOf(0x38BAE6FD, 0x423B82F6, 0x38A855F7)
                else intArrayOf(0xB8FFFFFF.toInt(), 0x5CBAE6FD, 0x47E0E7FF),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP,
            )
            cv.drawPath(path, paint)
            paint.shader = null
        }
    }
}

/**
 * 纯原生 API 25 Liquid Glass 玻璃质感表面：
 * 1) 左上→右下高透磨砂渐变填充；
 * 2) 顶部内侧柔霜弧光层（top 36%）；
 * 3) 左上亮→右下柔的斜向折射高光描边（Specular Rim Highlight）。
 * 全部 Shader 仅在尺寸变化时创建，绘制零对象分配。
 */
internal class LiquidGlassDrawable(
    private val topColor: Int,
    private val botColor: Int,
    private val radiusPx: Float,
    private val strokePx: Float,
    private val isNight: Boolean,
    private val accentRim: Int = 0,
) : Drawable() {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private val sheenRect = RectF()
    private val clipPath = Path()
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
        val wf = w.toFloat()
        val hf = h.toFloat()
        fillPaint.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(topColor, botColor),
            null,
            Shader.TileMode.CLAMP,
        )
        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, hf * 0.40f,
            intArrayOf(if (isNight) 0x29CEE8FF else 0x9EFFFFFF.toInt(), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
        val rimColors = when {
            accentRim != 0 -> intArrayOf(
                withAlpha(accentRim, if (isNight) 0xCC else 0xB8),
                withAlpha(accentRim, if (isNight) 0x66 else 0x52),
                withAlpha(accentRim, if (isNight) 0x99 else 0x80),
            )
            isNight -> intArrayOf(0x9ED2ECFF.toInt(), 0x3D78B2FF, 0x17608ADC, 0x57A2D4FF)
            else -> intArrayOf(0xFFFFFFFF.toInt(), 0xA6DAEEFF.toInt(), 0x38AAD0FF, 0xE0FFFFFF.toInt())
        }
        val rimStops = if (accentRim != 0) floatArrayOf(0f, 0.55f, 1f) else floatArrayOf(0f, 0.34f, 0.62f, 1f)
        rimPaint.shader = LinearGradient(0f, 0f, wf, hf, rimColors, rimStops, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return
        ensureShaders(w, h)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val r = radiusPx.coerceAtMost(minOf(wf, hf) / 2f)

        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        rect.set(0f, 0f, wf, hf)
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRoundRect(rect, r, r, fillPaint)
        sheenRect.set(0f, 0f, wf, hf * 0.40f)
        canvas.drawRect(sheenRect, sheenPaint)
        canvas.restore()

        if (strokePx > 0f) {
            val half = strokePx / 2f
            rimPaint.strokeWidth = strokePx
            rect.set(half, half, wf - half, hf - half)
            canvas.drawRoundRect(rect, (r - half).coerceAtLeast(0f), (r - half).coerceAtLeast(0f), rimPaint)
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        sheenPaint.alpha = alpha
        rimPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        rimPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** 液态玻璃圆角卡片背景：高透斜向渐变 + 顶部柔霜光 + 左上亮/右下柔折射高光边。 */
internal fun cockpitCard(p: Palette, radiusPx: Float, strokeW: Int = 2): Drawable =
    LiquidGlassDrawable(p.cardTop, p.cardBot, radiusPx, maxOf(1, strokeW).toFloat(), p.isNight)

/** 液态玻璃胶囊背景（用于 Hero 右上浮动按钮、耗时徽章、返回首页胶囊）。 */
internal fun liquidPill(
    bg: Int,
    radiusPx: Float,
    strokeW: Int,
    isNight: Boolean,
    accentRim: Int = 0,
): Drawable {
    val aTop = (Color.alpha(bg) * 1.06f).toInt().coerceIn(0, 255)
    val aBot = (Color.alpha(bg) * 0.88f).toInt().coerceIn(0, 255)
    return LiquidGlassDrawable(withAlpha(bg, aTop), withAlpha(bg, aBot), radiusPx, maxOf(1, strokeW).toFloat(), isNight, accentRim)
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
