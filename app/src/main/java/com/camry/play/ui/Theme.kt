package com.camry.play.ui

/** 把颜色替换成指定透明度（0..255）。 */
internal fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

/** 冰蓝驾驶舱主题色板（白天 / 黑夜两套固定单例，供主题切换与测试引用对比）。 */
class Palette(
    val bg: Int, val ctl: Int, val ctl2: Int, val ln: Int, val off: Int, val tx: Int, val mu: Int,
    val ac: Int, val acTx: Int, val sel: Int, val selTx: Int, val ok: Int, val warn: Int, val bad: Int, val badTx: Int,
    val scrim: Int, val veil: Int, val pop: Int, val press: Int,
    val bgTop: Int, val bgMid: Int, val bgBot: Int,
    val sideBg: Int, val sideLine: Int,
    val card: Int, val cardBorder: Int, val cardBevel: Int,
    val ac2: Int, val acSoft: Int, val okSoft: Int, val warnSoft: Int, val badSoft: Int,
    val glow: Int, val arc: Int, val badgeTop: Int, val badgeBot: Int,
    val isNight: Boolean,
)

object Theme {
    private fun c(v: Long) = v.toInt()

    val day = Palette(
        bg = c(0xFFEAF2FC), ctl = c(0xD8DEEAFA), ctl2 = c(0xE8E6F0FC), ln = c(0x1C1A56A4), off = c(0xFFB5C7DE),
        tx = c(0xFF0F223D), mu = c(0xFF526A8A), ac = c(0xFF0284C7), acTx = c(0xFFFFFFFF), sel = c(0x210284C7),
        selTx = c(0xFF026AA2), ok = c(0xFF059669), warn = c(0xFFB45309), bad = c(0xFFE11D48), badTx = c(0xFFFFFFFF),
        scrim = c(0x6B0F223D), veil = c(0x300F223D), pop = c(0xFFF6FAFF), press = c(0x1A0284C7),
        bgTop = c(0xFFEEF4FC), bgMid = c(0xFFE3ECF8), bgBot = c(0xFFEAF2FC),
        sideBg = c(0xB8FFFFFF), sideLine = c(0x1C1E407C),
        card = c(0xC9FFFFFF), cardBorder = c(0x241A56A4), cardBevel = c(0xEBFFFFFF),
        ac2 = c(0xFF2563EB), acSoft = c(0x1F0284C7), okSoft = c(0x1F059669), warnSoft = c(0x1FD97706), badSoft = c(0x1CE11D48),
        glow = c(0x2938BDF8), arc = c(0x210284C7), badgeTop = c(0xFFFFFFFF), badgeBot = c(0xFFE6F0FC),
        isNight = false,
    )
    val night = Palette(
        bg = c(0xFF070C17), ctl = c(0x9E1E3254), ctl2 = c(0xB8223961), ln = c(0x217DC6FF), off = c(0xFF334A6C),
        tx = c(0xFFECF4FF), mu = c(0xFF8FA8C8), ac = c(0xFF4AC8FF), acTx = c(0xFF041224), sel = c(0x294AC8FF),
        selTx = c(0xFF7DD3FC), ok = c(0xFF34D399), warn = c(0xFFFBBF24), bad = c(0xFFFB7185), badTx = c(0xFFFFFFFF),
        scrim = c(0xB8040810), veil = c(0x5202060E), pop = c(0xFF0F1A2E), press = c(0x294AC8FF),
        bgTop = c(0xFF060A13), bgMid = c(0xFF0B1323), bgBot = c(0xFF070C17),
        sideBg = c(0xB80A1222), sideLine = c(0x247DC6FF),
        card = c(0x9E121E34), cardBorder = c(0x2E7DC6FF), cardBevel = c(0x24C6E8FF),
        ac2 = c(0xFF2A7BFF), acSoft = c(0x294AC8FF), okSoft = c(0x2934D399), warnSoft = c(0x29FBBF24), badSoft = c(0x29FB7185),
        glow = c(0x2638BDF8), arc = c(0x247DD3FC), badgeTop = c(0xFF1A2D4F), badgeBot = c(0xFF0B1628),
        isNight = true,
    )

    /** 当前这一套。换了以后要重建界面。 */
    var c = day
}
