package com.camry.play.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioManager
import android.view.MotionEvent
import android.view.View
import com.camry.play.R
import com.camry.play.Session
import kotlin.math.max

/**
 * CamryPlay v3 实拍级复刻界面自定义原生控件（纯 API 25 Canvas，零第三方依赖，零模糊开销）。
 */

/** 实拍级全景 Hero 横幅底图：静态缓存白天/黑夜 Bitmap，右对齐等比铺满并叠加左侧雾化与圆角描边。 */
internal class HeroBackdropView(ctx: Context, private val isNight: Boolean) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val featherPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clipPath = Path()
    private val rect = RectF()
    private val srcRect = Rect()
    private val dstRect = RectF()
    private var cachedW = -1
    private var cachedH = -1

    private val bmp: Bitmap? = loadBitmap(ctx, isNight)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = 24f * d
        rect.set(0f, 0f, w, h)
        if (width != cachedW || height != cachedH) {
            cachedW = width
            cachedH = height
            val f0 = if (isNight) 0xB80A142A.toInt() else 0x7CE2EEFF
            val f1 = if (isNight) 0x570A142A else 0x28E2EEFF
            val stopEnd = if (isNight) 0.64f else 0.60f
            featherPaint.shader = LinearGradient(
                0f, 0f, w, 0f,
                intArrayOf(f0, f1, Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, stopEnd),
                Shader.TileMode.CLAMP,
            )
            sheenPaint.shader = LinearGradient(
                0f, 0f, 0f, h * 0.34f,
                intArrayOf(if (isNight) 0x26CEE8FF else 0x75FFFFFF, Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
            strokePaint.shader = LinearGradient(
                0f, 0f, w, h,
                if (isNight) intArrayOf(0x9ED2ECFF.toInt(), 0x3D78B2FF, 0x17608ADC, 0x57A2D4FF)
                else intArrayOf(0xFFFFFFFF.toInt(), 0xA6DAEEFF.toInt(), 0x38AAD0FF, 0xE0FFFFFF.toInt()),
                floatArrayOf(0f, 0.34f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
        }

        c.save()
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        c.clipPath(clipPath)

        c.drawColor(if (isNight) 0xFF0C172E.toInt() else 0xFFC8E0FA.toInt())
        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
            val scale = max(w / bmp.width.toFloat(), h / bmp.height.toFloat())
            val dw = bmp.width * scale
            val dh = bmp.height * scale
            val left = w - dw // 右对齐，确保白色轿车与天际线始终完整
            val top = (h - dh) / 2f
            srcRect.set(0, 0, bmp.width, bmp.height)
            dstRect.set(left, top, left + dw, top + dh)
            c.drawBitmap(bmp, srcRect, dstRect, paint)
        }
        c.drawRect(rect, featherPaint)
        c.drawRect(0f, 0f, w, h * 0.34f, sheenPaint)
        c.restore()

        val sw = maxOf(1f, 1.8f * d)
        strokePaint.strokeWidth = sw
        c.drawRoundRect(sw / 2f, sw / 2f, w - sw / 2f, h - sw / 2f, r, r, strokePaint)
    }

    companion object {
        @Volatile private var dayBmp: Bitmap? = null
        @Volatile private var nightBmp: Bitmap? = null

        private fun loadBitmap(ctx: Context, night: Boolean): Bitmap? {
            if (night) {
                nightBmp?.let { if (!it.isRecycled) return it }
                synchronized(this) {
                    nightBmp?.let { if (!it.isRecycled) return it }
                    val b = BitmapFactory.decodeResource(ctx.resources, R.drawable.hero_camry_night)
                    nightBmp = b
                    return b
                }
            } else {
                dayBmp?.let { if (!it.isRecycled) return it }
                synchronized(this) {
                    dayBmp?.let { if (!it.isRecycled) return it }
                    val b = BitmapFactory.decodeResource(ctx.resources, R.drawable.hero_camry_day)
                    dayBmp = b
                    return b
                }
            }
        }
    }
}

/** Hero 左侧大号 CarPlay 圆角方标（94dp），随连接态切换渐变色。 */
internal class CarPlayHeroBadgeView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val tri = Path()
    private var state = Session.IDLE

    fun update(newState: Int) {
        if (state == newState) return
        state = newState
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = w * 0.24f
        rect.set(0f, 0f, w, h)
        val (c1, c2) = when (state) {
            Session.CONNECTED -> 0xFF3FE872.toInt() to 0xFF15BF49.toInt()
            Session.CONNECTING -> 0xFF47B4FF.toInt() to 0xFF196EFF.toInt()
            Session.FAILED -> 0xFFFF655C.toInt() to 0xFFE32C22.toInt()
            else -> 0xFF9AA6B8.toInt() to 0xFF677488.toInt()
        }
        fill.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, r, r, fill)
        fill.shader = null

        // 顶部柔和内高光
        stroke.color = 0x73FFFFFF
        stroke.strokeWidth = maxOf(1f, d)
        c.drawRoundRect(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f, r, r, stroke)

        // CarPlay C 弧 + 播放三角
        val cx = w / 2f
        val cy = h / 2f
        val er = w * 0.21f
        rect.set(cx - er, cy - er, cx + er, cy + er)
        stroke.color = Color.WHITE
        stroke.strokeWidth = w * 0.056f
        c.drawArc(rect, 46f, 268f, false, stroke)

        fill.color = Color.WHITE
        tri.reset()
        tri.moveTo(cx - w * 0.032f, cy - w * 0.105f)
        tri.lineTo(cx + w * 0.142f, cy)
        tri.lineTo(cx - w * 0.032f, cy + w * 0.105f)
        tri.close()
        c.drawPath(tri, fill)
    }
}

/** Hero 标题旁的圆形状态徽章（绿勾 / 红叹号）。 */
internal class StatusCheckBadgeView(ctx: Context, private val isOk: Boolean) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        paint.color = if (isOk) 0xFF1CD156.toInt() else Theme.c.bad
        c.drawCircle(w / 2f, h / 2f, minOf(w, h) / 2f, paint)
        stroke.strokeWidth = w * 0.115f
        if (isOk) {
            path.reset()
            path.moveTo(w * 0.29f, h * 0.51f)
            path.lineTo(w * 0.44f, h * 0.67f)
            path.lineTo(w * 0.72f, h * 0.35f)
            c.drawPath(path, stroke)
        } else {
            c.drawLine(w / 2f, h * 0.28f, w / 2f, h * 0.56f, stroke)
            paint.color = Color.WHITE
            c.drawCircle(w / 2f, h * 0.71f, w * 0.065f, paint)
        }
    }
}

/** 首页 3×2 卡片的 iOS 风格高光矢量图标（66dp × 66dp）。 */
internal class AppBadgeView(ctx: Context, private val kind: Int) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val clipPath = Path()
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val s = w / 66f
        val r = 17f * s
        rect.set(0f, 0f, w, h)

        c.save()
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        c.clipPath(clipPath)

        when (kind) {
            NAVI -> {
                c.drawColor(0xFFEDF4FF.toInt())
                fill.color = 0xFF5EDB86.toInt()
                c.drawRect(0f, 16f * s, w, 30f * s, fill)
                fill.color = 0xFFFFD166.toInt()
                c.drawRect(39f * s, 0f, 53f * s, h, fill)
                stroke.color = Color.WHITE
                stroke.strokeWidth = 7f * s
                c.drawLine(0f, 43f * s, w, 43f * s, stroke)
                stroke.color = 0xFF4D94FF.toInt()
                stroke.strokeWidth = 7f * s
                c.drawLine(23f * s, 0f, 23f * s, h, stroke)
                fill.color = 0xFF2B7CF6.toInt()
                c.drawCircle(23f * s, 39f * s, 12f * s, fill)
                stroke.color = Color.WHITE
                stroke.strokeWidth = 2.6f * s
                c.drawCircle(23f * s, 39f * s, 12f * s, stroke)
                fill.color = Color.WHITE
                path.reset()
                path.moveTo(23f * s, 31.5f * s)
                path.lineTo(28.5f * s, 43f * s)
                path.lineTo(23f * s, 40f * s)
                path.lineTo(17.5f * s, 43f * s)
                path.close()
                c.drawPath(path, fill)
            }
            MEDIA -> {
                fill.shader = LinearGradient(0f, 0f, w, h, 0xFFFF5E80.toInt(), 0xFFFA2D48.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(rect, fill)
                fill.shader = null
                fill.color = Color.WHITE
                c.drawCircle(25.5f * s, 44.5f * s, 5.2f * s, fill)
                c.drawCircle(42.5f * s, 40.5f * s, 5.2f * s, fill)
                stroke.color = Color.WHITE
                stroke.strokeWidth = 3.2f * s
                c.drawLine(29.5f * s, 44f * s, 29.5f * s, 22.5f * s, stroke)
                c.drawLine(46.5f * s, 40f * s, 46.5f * s, 18.5f * s, stroke)
                path.reset()
                path.moveTo(28.5f * s, 22f * s)
                path.lineTo(47.5f * s, 18f * s)
                path.lineTo(47.5f * s, 25f * s)
                path.lineTo(28.5f * s, 29f * s)
                path.close()
                c.drawPath(path, fill)
            }
            CAST -> {
                fill.shader = LinearGradient(0f, 0f, w, h, 0xFF43EB74.toInt(), 0xFF15BF49.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(rect, fill)
                fill.shader = null
                val er = 14f * s
                val cx = w / 2f
                val cy = h / 2f
                stroke.color = Color.WHITE
                stroke.strokeWidth = 4f * s
                c.drawArc(cx - er, cy - er, cx + er, cy + er, 46f, 268f, false, stroke)
                fill.color = Color.WHITE
                path.reset()
                path.moveTo(cx - 2.2f * s, cy - 7.5f * s)
                path.lineTo(cx + 10.5f * s, cy)
                path.lineTo(cx - 2.2f * s, cy + 7.5f * s)
                path.close()
                c.drawPath(path, fill)
            }
            DISPLAY -> {
                fill.shader = LinearGradient(0f, 0f, w, h, 0xFF45D16E.toInt(), 0xFF1DB954.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(rect, fill)
                fill.shader = null
                stroke.color = Color.WHITE
                stroke.strokeWidth = 3.2f * s
                c.drawRoundRect(16f * s, 20f * s, 50f * s, 42f * s, 4.5f * s, 4.5f * s, stroke)
                c.drawLine(33f * s, 42f * s, 33f * s, 49f * s, stroke)
                c.drawLine(25f * s, 49f * s, 41f * s, 49f * s, stroke)
            }
            SYSTEM -> {
                fill.shader = LinearGradient(0f, 0f, w, h, 0xFFE2E6EC.toInt(), 0xFF9CA3AF.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(rect, fill)
                fill.shader = null
                val cx = w / 2f
                val cy = h / 2f
                stroke.color = 0xFF1F2937.toInt()
                stroke.strokeWidth = 3.2f * s
                c.drawCircle(cx, cy, 11.5f * s, stroke)
                c.drawCircle(cx, cy, 5.2f * s, stroke)
                stroke.strokeWidth = 5f * s
                for (i in 0 until 8) {
                    val a = i * Math.PI / 4.0
                    val x1 = cx + (Math.cos(a) * 12.2f * s).toFloat()
                    val y1 = cy + (Math.sin(a) * 12.2f * s).toFloat()
                    val x2 = cx + (Math.cos(a) * 16.5f * s).toFloat()
                    val y2 = cy + (Math.sin(a) * 16.5f * s).toFloat()
                    c.drawLine(x1, y1, x2, y2, stroke)
                }
            }
            else -> {
                fill.shader = RadialGradient(
                    w / 2f, h / 2f, w * 0.65f,
                    intArrayOf(0xFFE6FAFF.toInt(), 0xFF63D2FF.toInt(), 0xFF3B6CFF.toInt(), 0xFF171C3A.toInt(), 0xFF0D1226.toInt()),
                    floatArrayOf(0f, 0.22f, 0.48f, 0.78f, 1f),
                    Shader.TileMode.CLAMP,
                )
                c.drawRect(rect, fill)
                fill.shader = null
                stroke.color = Color.WHITE
                stroke.strokeWidth = 3.4f * s
                path.reset()
                path.moveTo(14f * s, 34f * s)
                path.lineTo(22f * s, 34f * s)
                path.lineTo(28f * s, 21f * s)
                path.lineTo(36f * s, 46f * s)
                path.lineTo(42f * s, 34f * s)
                path.lineTo(52f * s, 34f * s)
                c.drawPath(path, stroke)
            }
        }
        // Liquid Glass 顶部内侧柔高光弧
        fill.shader = LinearGradient(0f, 0f, 0f, h * 0.42f, 0x61FFFFFF, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h * 0.42f, fill)
        fill.shader = null
        c.restore()

        if (kind == NAVI) {
            stroke.color = 0x292684FF
            stroke.strokeWidth = maxOf(1f, s)
            c.drawRoundRect(0.5f * s, 0.5f * s, w - 0.5f * s, h - 0.5f * s, r, r, stroke)
        }
    }

    companion object {
        const val NAVI = 0
        const val MEDIA = 1
        const val CAST = 2
        const val DISPLAY = 3
        const val SYSTEM = 4
        const val DIAG = 5
    }
}

/** 底部音乐胶囊左侧默认风景专辑封面（72dp × 72dp）。 */
internal class AlbumArtView(ctx: Context) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clipPath = Path()
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = w * 0.21f
        rect.set(0f, 0f, w, h)
        c.save()
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        c.clipPath(clipPath)

        fill.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(0xFF5299E2.toInt(), 0xFF9FD1FF.toInt(), 0xFF1D5F7A.toInt(), 0xFF0E3A4D.toInt()),
            floatArrayOf(0f, 0.52f, 0.53f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawRect(rect, fill)
        fill.shader = null

        fill.color = 0xFF2A5B8C.toInt()
        path.reset()
        path.moveTo(0f, h * 0.58f)
        path.lineTo(w * 0.34f, h * 0.28f)
        path.lineTo(w * 0.64f, h * 0.58f)
        path.close()
        c.drawPath(path, fill)

        fill.color = 0xFF1F4A73.toInt()
        path.reset()
        path.moveTo(w * 0.36f, h * 0.58f)
        path.lineTo(w * 0.72f, h * 0.22f)
        path.lineTo(w, h * 0.58f)
        path.close()
        c.drawPath(path, fill)

        fill.color = 0x38FFFFFF
        path.reset()
        path.moveTo(0f, h * 0.58f)
        path.lineTo(w * 0.34f, h * 0.80f)
        path.lineTo(w * 0.64f, h * 0.58f)
        path.close()
        c.drawPath(path, fill)
        c.restore()
    }
}

/** 参考图同款亮蓝交互音量滑块（直连车机 AudioManager.STREAM_MUSIC，模拟器/无声卡时回退 62%）。 */
internal class VolumeSliderView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3318366C }
    private val rect = RectF()
    private var frac = readFraction()

    private fun readFraction(): Float {
        val m = am ?: return 0.62f
        val max = try { m.getStreamMaxVolume(AudioManager.STREAM_MUSIC) } catch (_: Exception) { 0 }
        if (max <= 0) return 0.62f
        val cur = try { m.getStreamVolume(AudioManager.STREAM_MUSIC) } catch (_: Exception) { (max * 0.62f).toInt() }
        return (cur.toFloat() / max).coerceIn(0.04f, 1f)
    }

    private fun writeFraction(f: Float) {
        frac = f.coerceIn(0.04f, 1f)
        val m = am
        if (m != null) {
            try {
                val max = m.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (max > 0) m.setStreamVolume(AudioManager.STREAM_MUSIC, (frac * max + 0.5f).toInt().coerceIn(0, max), 0)
            } catch (_: Exception) {}
        }
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val pad = 14f * d
        val usable = (width - pad * 2f).coerceAtLeast(1f)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                writeFraction((e.x - pad) / usable)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val p = Theme.c
        val pad = 14f * d
        val trackH = 9f * d
        val cy = h / 2f
        val left = pad
        val right = w - pad
        val usable = (right - left).coerceAtLeast(1f)
        val tx = left + usable * frac

        // 底槽（Liquid Glass 磨砂轨道）
        fill.shader = null
        fill.color = if (p.isNight) 0x5792B0DC else 0x478298BC
        rect.set(left, cy - trackH / 2f, right, cy + trackH / 2f)
        c.drawRoundRect(rect, trackH / 2f, trackH / 2f, fill)

        // 蓝色填充
        fill.shader = LinearGradient(left, cy, right, cy, p.ac, 0xFF479EFF.toInt(), Shader.TileMode.CLAMP)
        rect.set(left, cy - trackH / 2f, tx, cy + trackH / 2f)
        c.drawRoundRect(rect, trackH / 2f, trackH / 2f, fill)
        fill.shader = null

        // 白色玻璃滑块 + 柔影 + 高光边
        val thumbR = 13.5f * d
        c.drawCircle(tx, cy + 2f * d, thumbR, shadow)
        fill.color = Color.WHITE
        c.drawCircle(tx, cy, thumbR, fill)
        fill.style = Paint.Style.STROKE
        fill.strokeWidth = maxOf(1f, d)
        fill.color = 0x80FFFFFF.toInt()
        c.drawCircle(tx, cy, thumbR - 0.5f * d, fill)
        fill.style = Paint.Style.FILL
    }
}

/** 左侧窄栏底部 3×3 圆点图标（投屏 / 更多）。 */
internal class GridDotsView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        paint.color = withAlpha(Theme.c.tx, 0xD2)
        val r = w * 0.095f
        val xs = floatArrayOf(w * 0.21f, w * 0.5f, w * 0.79f)
        val ys = floatArrayOf(h * 0.25f, h * 0.5f, h * 0.75f)
        for (y in ys) for (x in xs) c.drawCircle(x, y, r, paint)
    }
}

/** 右上角极简状态图标组：4 格信号 / Wi-Fi / 蓝牙 | 小车轮廓。 */
internal class StatusBarIconsView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val path = Path()

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((138 * d).toInt(), (24 * d).toInt())

    override fun onDraw(c: Canvas) {
        val p = Theme.c
        val fg = p.tx
        val cy = height / 2f
        fill.color = fg
        stroke.color = fg

        // 1) 4 格信号
        val sx = 4f * d
        val heights = floatArrayOf(5f, 7.5f, 10.5f, 13.5f)
        for (i in heights.indices) {
            val bh = heights[i] * d
            val bx = sx + i * 5.4f * d
            rect.set(bx, cy + 7f * d - bh, bx + 3.4f * d, cy + 7f * d)
            c.drawRoundRect(rect, 1f * d, 1f * d, fill)
        }

        // 2) Wi-Fi
        val wx = 44f * d
        val wy = cy + 6.5f * d
        stroke.strokeWidth = 2.1f * d
        c.drawArc(wx - 9.5f * d, wy - 13.5f * d, wx + 9.5f * d, wy + 5.5f * d, 224f, 92f, false, stroke)
        c.drawArc(wx - 6f * d, wy - 10f * d, wx + 6f * d, wy + 2f * d, 224f, 92f, false, stroke)
        c.drawCircle(wx, wy - 0.5f * d, 1.4f * d, fill)

        // 3) 蓝牙
        val bx = 74f * d
        stroke.strokeWidth = 1.9f * d
        path.reset()
        path.moveTo(bx - 4.5f * d, cy - 3.8f * d)
        path.lineTo(bx + 4.5f * d, cy + 3.8f * d)
        path.lineTo(bx, cy + 7.8f * d)
        path.lineTo(bx, cy - 7.8f * d)
        path.lineTo(bx + 4.5f * d, cy - 3.8f * d)
        path.lineTo(bx - 4.5f * d, cy + 3.8f * d)
        c.drawPath(path, stroke)

        // 4) 分隔线
        fill.color = withAlpha(0xFF647DA5.toInt(), 0x62)
        c.drawRect(95f * d, cy - 9f * d, 96.5f * d, cy + 9f * d, fill)

        // 5) 小车
        val cx = 119f * d
        stroke.color = fg
        stroke.strokeWidth = 1.9f * d
        path.reset()
        path.moveTo(cx - 8f * d, cy + 3.5f * d)
        path.lineTo(cx - 8f * d, cy - 1.5f * d)
        path.lineTo(cx - 5.5f * d, cy - 6.5f * d)
        path.lineTo(cx + 5.5f * d, cy - 6.5f * d)
        path.lineTo(cx + 8f * d, cy - 1.5f * d)
        path.lineTo(cx + 8f * d, cy + 3.5f * d)
        path.close()
        c.drawPath(path, stroke)
        fill.color = fg
        c.drawCircle(cx - 4.5f * d, cy + 5.2f * d, 1.9f * d, fill)
        c.drawCircle(cx + 4.5f * d, cy + 5.2f * d, 1.9f * d, fill)
    }
}

/** 顶栏最右侧白天/黑夜切换圆钮（夜间显示暖金太阳，日间显示蓝月亮）。 */
internal class DayNightBtnView(ctx: Context, private val isNight: Boolean) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val p = Theme.c
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f - d * 0.5f

        fill.color = p.pillBg
        c.drawCircle(cx, cy, r, fill)
        stroke.shader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            if (isNight) intArrayOf(0xB8D2ECFF.toInt(), 0x3D78B2FF, 0x6EB4DEFF)
            else intArrayOf(0xFFFFFFFF.toInt(), 0x80C8E0FF.toInt(), 0xE6FFFFFF.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
        stroke.strokeWidth = maxOf(1f, 1.3f * d)
        c.drawCircle(cx, cy, r, stroke)
        stroke.shader = null

        if (isNight) {
            stroke.color = 0xFFFFBC54.toInt()
            stroke.strokeWidth = 1.9f * d
            c.drawCircle(cx, cy, 4.1f * d, stroke)
            for (i in 0 until 8) {
                val a = i * Math.PI / 4.0
                c.drawLine(
                    cx + (Math.cos(a) * 6.5f * d).toFloat(),
                    cy + (Math.sin(a) * 6.5f * d).toFloat(),
                    cx + (Math.cos(a) * 8.6f * d).toFloat(),
                    cy + (Math.sin(a) * 8.6f * d).toFloat(),
                    stroke,
                )
            }
        } else {
            fill.color = 0xFF2B7CF6.toInt()
            path.reset()
            path.addCircle(cx - 0.8f * d, cy, 6.2f * d, Path.Direction.CW)
            c.drawCircle(cx - 0.8f * d, cy, 6.2f * d, fill)
            fill.color = p.pillBg
            c.drawCircle(cx + 2.4f * d, cy - 2.2f * d, 5.4f * d, fill)
        }
    }
}
