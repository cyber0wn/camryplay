package com.camry.play.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import com.camry.play.Session
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 60fps 精密星轨光环（纯 Android API 25+ Canvas，零第三方依赖，onDraw 零对象分配）。
 * 包含：环境光晕、双层呼吸波纹、60 刻度扫光表圈、反向虚线雷达弧、星芒渐变进度弧、
 * 8 颗轨道光粒、里程碑扩散波、斜切高光徽章（CarPlay / 成功勾 / 异常叹号）。
 */
internal class ConnectionHaloView(context: Context) : View(context) {
    var drawCenterBadge = true
    private var p = Theme.c
    private var targetProgress = 0f
    private var displayProgress = 0f
    private var hasSyncedOnce = false
    private var connState = Session.IDLE
    private var lastConnState = Session.IDLE
    private var lastStage = 0

    private var animClockSec = 0f
    private var lastFrameNanos = 0L

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2_600L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            val now = System.nanoTime()
            val dt = if (lastFrameNanos == 0L) 0.016f
            else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = now
            advance(dt)
            invalidate()
        }
    }

    // 预分配绘图对象
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(12f, 16f, 4f, 16f), 0f)
    }
    private val arcRect = RectF()
    private val badgeRect = RectF()
    private val clipPath = Path()
    private val emblemPath = Path()

    // 60 刻度三角函数缓存
    private val tickAngles = FloatArray(60) { i -> (i / 60f) * (2f * PI.toFloat()) - (PI.toFloat() / 2f) }
    private val tickCos = FloatArray(60) { i -> cos(tickAngles[i]) }
    private val tickSin = FloatArray(60) { i -> sin(tickAngles[i]) }

    // 4 槽位里程碑扩散波池
    private val pulseActive = BooleanArray(4)
    private val pulseProgress = FloatArray(4)
    private val pulseColor = IntArray(4)
    private var pulseWrite = 0

    // 尺寸与主题缓存
    private var cachedSizeKey = 0L
    private var badgeShader: LinearGradient? = null
    private var sheenShader: LinearGradient? = null
    private var arcShaderAccent: LinearGradient? = null
    private var arcShaderOk: LinearGradient? = null
    private var arcShaderBad: LinearGradient? = null
    private var auraAccent: RadialGradient? = null
    private var auraOk: RadialGradient? = null
    private var auraBad: RadialGradient? = null
    private var flareAccent: RadialGradient? = null

    fun applyPalette(palette: Palette) {
        if (p === palette) return
        p = palette
        cachedSizeKey = 0L
        invalidate()
    }

    fun update(state: Int, stage: Int, broken: Int, wired: Boolean) {
        p = Theme.c
        connState = state
        val target = when (state) {
            Session.CONNECTED -> 1f
            Session.CONNECTING -> {
                val base = (stage.coerceIn(0, Session.STAGES - 1) + 0.52f) / Session.STAGES
                if (wired) base.coerceIn(0.16f, 0.94f) else base.coerceIn(0.14f, 0.94f)
            }
            Session.FAILED -> ((broken.coerceIn(0, Session.STAGES - 1) + 0.5f) / Session.STAGES).coerceIn(0.18f, 0.85f)
            else -> 0f
        }
        targetProgress = target
        if (!hasSyncedOnce) {
            displayProgress = target
            hasSyncedOnce = true
        }

        if (state == Session.CONNECTED && lastConnState != Session.CONNECTED) {
            triggerPulse(p.ok)
        } else if (state == Session.FAILED && lastConnState != Session.FAILED) {
            triggerPulse(p.bad)
        } else if (state == Session.CONNECTING && lastConnState == Session.CONNECTING && stage > lastStage) {
            triggerPulse(p.ac)
        }

        lastConnState = state
        lastStage = stage
        invalidate()
    }

    private fun triggerPulse(color: Int) {
        pulseActive[pulseWrite] = true
        pulseProgress[pulseWrite] = 0f
        pulseColor[pulseWrite] = color
        pulseWrite = (pulseWrite + 1) % pulseActive.size
    }

    private fun advance(dt: Float) {
        animClockSec += dt
        val diff = targetProgress - displayProgress
        displayProgress += diff * min(1f, dt * 6.5f)
        for (i in pulseActive.indices) {
            if (!pulseActive[i]) continue
            pulseProgress[i] += dt * 0.92f
            if (pulseProgress[i] >= 1f) {
                pulseActive[i] = false
                pulseProgress[i] = 0f
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimator()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        lastFrameNanos = 0L
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimator()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        syncAnimator()
    }

    private fun syncAnimator() {
        val run = isAttachedToWindow && visibility == VISIBLE && windowVisibility == VISIBLE
        if (run && !animator.isRunning) {
            lastFrameNanos = 0L
            animator.start()
        } else if (!run && animator.isRunning) {
            animator.cancel()
            lastFrameNanos = 0L
        }
    }

    private fun ensureShaders(size: Float) {
        val key = (size.toInt().toLong() shl 16) or (if (p.isNight) 1L else 0L) or ((p.ac.toLong() and 0xFFFFL) shl 32)
        if (key == cachedSizeKey) return
        cachedSizeKey = key

        val cx = size / 2f
        val cy = size / 2f
        val s = size / 216f
        val halfBadge = 37f * s

        badgeShader = LinearGradient(
            cx - halfBadge, cy - halfBadge, cx + halfBadge, cy + halfBadge,
            p.badgeTop, p.badgeBot, Shader.TileMode.CLAMP,
        )
        sheenShader = LinearGradient(
            cx - halfBadge, cy - halfBadge, cx + halfBadge * 0.8f, cy + halfBadge * 0.8f,
            if (p.isNight) 0x2BFFFFFF else 0xD9FFFFFF.toInt(),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
        arcShaderAccent = LinearGradient(
            cx - 74f * s, cy - 74f * s, cx + 74f * s, cy + 74f * s,
            p.ac2, p.ac, Shader.TileMode.CLAMP,
        )
        val ok2 = if (p.isNight) 0xFF10B981.toInt() else 0xFF047857.toInt()
        arcShaderOk = LinearGradient(
            cx - 74f * s, cy - 74f * s, cx + 74f * s, cy + 74f * s,
            ok2, p.ok, Shader.TileMode.CLAMP,
        )
        val bad2 = if (p.isNight) 0xFFF43F5E.toInt() else 0xFFBE123C.toInt()
        arcShaderBad = LinearGradient(
            cx - 74f * s, cy - 74f * s, cx + 74f * s, cy + 74f * s,
            bad2, p.bad, Shader.TileMode.CLAMP,
        )

        val a1 = if (p.isNight) 0x3D else 0x29
        val a2 = if (p.isNight) 0x14 else 0x0D
        auraAccent = RadialGradient(
            cx, cy, 104f * s,
            intArrayOf(withAlpha(p.ac, a1), withAlpha(p.ac2, a2), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        auraOk = RadialGradient(
            cx, cy, 104f * s,
            intArrayOf(withAlpha(p.ok, a1), withAlpha(ok2, a2), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        auraBad = RadialGradient(
            cx, cy, 104f * s,
            intArrayOf(withAlpha(p.bad, a1), withAlpha(bad2, a2), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        flareAccent = RadialGradient(
            0f, 0f, 13f * s,
            intArrayOf(Color.WHITE, withAlpha(p.ac, 0xD8), Color.TRANSPARENT),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val size = min(w, h)
        if (size <= 4f) return
        ensureShaders(size)

        val s = size / (if (drawCenterBadge) 216f else 192f)
        val cx = w / 2f
        val cy = h / 2f
        val t = animClockSec
        val spinning = connState == Session.CONNECTING
        val isOk = connState == Session.CONNECTED
        val isBad = connState == Session.FAILED

        val accent = if (isOk) p.ok else if (isBad) p.bad else p.ac
        val arcShader = if (isOk) arcShaderOk else if (isBad) arcShaderBad else arcShaderAccent
        val aura = if (isOk) auraOk else if (isBad) auraBad else auraAccent

        // 1. 环境光晕
        paint.shader = aura
        paint.alpha = 255
        canvas.drawCircle(cx, cy, 104f * s, paint)
        paint.shader = null

        // 2. 双层呼吸波纹
        val rippleSpeed = if (spinning) 0.48f else 0.22f
        val rippleMaxA = if (spinning) 76f else 36f
        for (i in 0 until 2) {
            val ph = (t * rippleSpeed + i * 0.5f) % 1f
            val rr = (64f + ph * 38f) * s
            strokePaint.color = withAlpha(accent, ((1f - ph) * rippleMaxA).toInt())
            strokePaint.strokeWidth = 1.3f * s
            canvas.drawCircle(cx, cy, rr, strokePaint)
        }

        // 3. 里程碑扩散波
        for (i in pulseActive.indices) {
            if (!pulseActive[i]) continue
            val ph = pulseProgress[i]
            strokePaint.color = withAlpha(pulseColor[i], ((1f - ph) * 168f).toInt())
            strokePaint.strokeWidth = (3.2f * (1f - ph * 0.6f)) * s
            canvas.drawCircle(cx, cy, (56f + ph * 48f) * s, strokePaint)
        }

        // 4. 60 刻度扫光表圈
        val sweep = (t * if (spinning) 1.85f else 0.45f) % (2f * PI.toFloat())
        val baseTickColor = if (p.isNight) 0xFF9BC8F5.toInt() else 0xFF2563EB.toInt()
        val rOuter = if (drawCenterBadge) 94f * s else 93f * s
        val rMajorIn = if (drawCenterBadge) 85f * s else 84f * s
        val rMinorIn = if (drawCenterBadge) 89f * s else 87.5f * s
        val ringR = if (drawCenterBadge) 74f * s else 80f * s
        for (i in 0 until 60) {
            val ang = tickAngles[i]
            val delta = abs(atan2(sin(ang - sweep), cos(ang - sweep)))
            val boost = (1f - delta / 0.72f).coerceIn(0f, 1f)
            val major = i % 5 == 0
            val rInner = if (major) rMajorIn else rMinorIn
            val baseA = if (major) 0.34f else 0.15f
            val alpha = ((baseA + boost * 0.55f) * 255f).toInt().coerceIn(0, 255)
            strokePaint.color = withAlpha(if (boost > 0.2f) accent else baseTickColor, alpha)
            strokePaint.strokeWidth = (if (major) 1.9f else 1.05f) * s
            canvas.drawLine(
                cx + tickCos[i] * rInner, cy + tickSin[i] * rInner,
                cx + tickCos[i] * rOuter, cy + tickSin[i] * rOuter,
                strokePaint,
            )
        }

        // 5. 玻璃底环
        strokePaint.shader = null
        strokePaint.color = withAlpha(accent, if (p.isNight) 0x24 else 0x22)
        strokePaint.strokeWidth = 7f * s
        canvas.drawCircle(cx, cy, ringR, strokePaint)

        // 6. 反向虚线雷达弧
        if (drawCenterBadge) {
            canvas.save()
            canvas.rotate(-t * (if (spinning) 62f else 15f), cx, cy)
            radarPaint.color = withAlpha(accent, if (p.isNight) 0x5E else 0x47)
            radarPaint.strokeWidth = 1.6f * s
            canvas.drawCircle(cx, cy, 62f * s, radarPaint)
            canvas.restore()
        }

        // 7. 渐变进度弧 + 尖端四角星芒
        val prog = displayProgress.coerceIn(0f, 1f)
        if (prog > 0.01f) {
            val r = ringR
            arcRect.set(cx - r, cy - r, cx + r, cy + r)
            strokePaint.shader = null
            strokePaint.color = withAlpha(accent, if (p.isNight) 0x40 else 0x28)
            strokePaint.strokeWidth = 12f * s
            canvas.drawArc(arcRect, -90f, prog * 360f, false, strokePaint)

            strokePaint.shader = arcShader
            strokePaint.color = Color.WHITE
            strokePaint.strokeWidth = 6.5f * s
            canvas.drawArc(arcRect, -90f, prog * 360f, false, strokePaint)
            strokePaint.shader = null

            if (spinning) {
                val endRad = (-90f + prog * 360f) * (PI.toFloat() / 180f)
                val tx = cx + cos(endRad) * r
                val ty = cy + sin(endRad) * r
                val f = (8.5f + sin(t * 7f) * 2.2f) * s
                canvas.save()
                canvas.translate(tx, ty)
                paint.shader = flareAccent
                canvas.drawCircle(0f, 0f, 13f * s, paint)
                paint.shader = null
                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = 1.6f * s
                canvas.drawLine(-f, 0f, f, 0f, strokePaint)
                canvas.drawLine(0f, -f, 0f, f, strokePaint)
                canvas.restore()
            }
        }

        // 8. 8 颗轨道光粒
        for (i in 0 until 8) {
            val spd = (if (i % 2 == 0) 1f else -0.7f) * (if (spinning) 0.95f else 0.28f)
            val ang = t * spd + (i / 8f) * (2f * PI.toFloat())
            val rad = (if (i % 2 == 0) 81f else 65f) * s
            val alpha = ((0.25f + 0.55f * (0.5f + 0.5f * sin(t * 3f + i * 1.3f))) * 255f).toInt().coerceIn(0, 255)
            paint.color = withAlpha(if (i % 3 == 0) Color.WHITE else accent, alpha)
            canvas.drawCircle(cx + cos(ang) * rad, cy + sin(ang) * rad, (if (i % 2 == 0) 2.1f else 1.5f) * s, paint)
        }

        if (!drawCenterBadge) return

        // 9. 中心斜切圆角方徽章
        val half = 37f * s
        val cr = 22f * s
        badgeRect.set(cx - half, cy - half, cx + half, cy + half)
        paint.shader = badgeShader
        paint.alpha = 255
        canvas.drawRoundRect(badgeRect, cr, cr, paint)
        paint.shader = null

        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(badgeRect, cr, cr, Path.Direction.CW)
        canvas.clipPath(clipPath)
        paint.shader = sheenShader
        canvas.drawRect(badgeRect, paint)
        paint.shader = null
        canvas.restore()

        strokePaint.color = withAlpha(accent, if (p.isNight) 0x94 else 0x6B)
        strokePaint.strokeWidth = 1.6f * s
        canvas.drawRoundRect(badgeRect, cr, cr, strokePaint)

        // 中心图标（CarPlay / Check / Alert）
        if (isOk) {
            strokePaint.color = accent
            strokePaint.strokeWidth = 4.2f * s
            emblemPath.reset()
            emblemPath.moveTo(cx - 13f * s, cy + 1f * s)
            emblemPath.lineTo(cx - 4f * s, cy + 10f * s)
            emblemPath.lineTo(cx + 14f * s, cy - 10f * s)
            canvas.drawPath(emblemPath, strokePaint)
        } else if (isBad) {
            strokePaint.color = accent
            strokePaint.strokeWidth = 4f * s
            canvas.drawLine(cx, cy - 12f * s, cx, cy + 3f * s, strokePaint)
            paint.color = accent
            canvas.drawCircle(cx, cy + 11f * s, 2.6f * s, paint)
        } else {
            val er = 15.5f * s
            arcRect.set(cx - er, cy - er, cx + er, cy + er)
            strokePaint.color = accent
            strokePaint.strokeWidth = 2.6f * s
            canvas.drawArc(arcRect, 50f, 260f, false, strokePaint)
            paint.color = accent
            emblemPath.reset()
            emblemPath.moveTo(cx - 3f * s, cy - 8f * s)
            emblemPath.lineTo(cx + 10f * s, cy)
            emblemPath.lineTo(cx - 3f * s, cy + 8f * s)
            emblemPath.close()
            canvas.drawPath(emblemPath, paint)
        }
    }
}
