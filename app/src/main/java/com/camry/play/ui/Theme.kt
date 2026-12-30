package com.camry.play.ui

/** 把颜色替换成指定透明度（0..255）。 */
internal fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

/** CamryPlay v3 晴空冰蓝 / 深海午夜双模式色板（白天 / 黑夜两套固定单例，供主题切换与测试引用对比）。 */
class Palette(
    val bg: Int, val ctl: Int, val ctl2: Int, val ln: Int, val off: Int, val tx: Int, val mu: Int,
    val ac: Int, val acTx: Int, val sel: Int, val selTx: Int,
    val ok: Int, val okTx: Int, val warn: Int, val warnTx: Int, val bad: Int, val badTx: Int,
    val scrim: Int, val veil: Int, val pop: Int, val press: Int,
    val bgTop: Int, val bgMid: Int, val bgBot: Int,
    val sideBg: Int, val sideLine: Int,
    val card: Int, val cardTop: Int, val cardBot: Int, val cardBorder: Int, val cardBevel: Int,
    val heroBorder: Int, val pillBg: Int, val pillBorder: Int,
    val ac2: Int, val acSoft: Int, val okSoft: Int, val warnSoft: Int, val badSoft: Int,
    val glow: Int, val arc: Int, val badgeTop: Int, val badgeBot: Int,
    val isNight: Boolean,
)

object Theme {
    private fun c(v: Long) = v.toInt()

    val day = Palette(
        bg = c(0xFFE3EEFC), ctl = c(0xFFE3ECF8), ctl2 = c(0xFFEFF5FE), ln = c(0x266482B4), off = c(0xFFC2CEE0),
        tx = c(0xFF1B2434), mu = c(0xFF68768C), ac = c(0xFF2B7CF6), acTx = c(0xFFFFFFFF), sel = c(0xFFDCEBFF),
        selTx = c(0xFF0F5CD9), ok = c(0xFF1AD152), okTx = c(0xFF128A38), warn = c(0xFFFF9500), warnTx = c(0xFFA85B00),
        bad = c(0xFFFF3B30), badTx = c(0xFFFFFFFF),
        scrim = c(0x6B101A2E), veil = c(0x38101A2E), pop = c(0xFFF7FAFF), press = c(0x1A2B7CF6),
        bgTop = c(0xFFEAF1FD), bgMid = c(0xFFDFEBFC), bgBot = c(0xFFCEDFFB),
        sideBg = c(0xCCF6F9FF), sideLine = c(0xD1FFFFFF),
        card = c(0xEBFFFFFF), cardTop = c(0xEBFFFFFF), cardBot = c(0xDCF4F8FF),
        cardBorder = c(0xF5FFFFFF), cardBevel = c(0xFFFFFFFF),
        heroBorder = c(0xF5FFFFFF), pillBg = c(0xE0FFFFFF), pillBorder = c(0xFAFFFFFF),
        ac2 = c(0xFF1A6BF0), acSoft = c(0xFFDCEBFF), okSoft = c(0xFFDBF7E4), warnSoft = c(0xFFFFF0D4), badSoft = c(0xFFFFE5E3),
        glow = c(0x2038BDF8), arc = c(0x1A2B7CF6), badgeTop = c(0xFFFFFFFF), badgeBot = c(0xFFE6F0FC),
        isNight = false,
    )
    val night = Palette(
        bg = c(0xFF0A1324), ctl = c(0xFF1F3050), ctl2 = c(0xFF182642), ln = c(0x266482B4), off = c(0xFF354768),
        tx = c(0xFFF2F7FF), mu = c(0xFF8FA4C6), ac = c(0xFF1C82FF), acTx = c(0xFFFFFFFF), sel = c(0xFF173461),
        selTx = c(0xFF78BAFF), ok = c(0xFF30D158), okTx = c(0xFF3CE068), warn = c(0xFFFF9F0A), warnTx = c(0xFFFFBC54),
        bad = c(0xFFFF453A), badTx = c(0xFFFFFFFF),
        scrim = c(0xB803070F), veil = c(0x6603070F), pop = c(0xFF121D32), press = c(0x261C82FF),
        bgTop = c(0xFF070D19), bgMid = c(0xFF0D182D), bgBot = c(0xFF132544),
        sideBg = c(0xE60A1222), sideLine = c(0x2480B2FF),
        card = c(0xEB152139), cardTop = c(0xEB182642), cardBot = c(0xEB101A2E),
        cardBorder = c(0x2E82B9FF), cardBevel = c(0x1FA4CEFF),
        heroBorder = c(0x4782BEFF), pillBg = c(0xCC12223E), pillBorder = c(0x5782B9FF),
        ac2 = c(0xFF0B5FE8), acSoft = c(0xFF173461), okSoft = c(0xFF113622), warnSoft = c(0xFF36250D), badSoft = c(0xFF3C181B),
        glow = c(0x2438BDF8), arc = c(0x227DD3FC), badgeTop = c(0xFF1A2D4F), badgeBot = c(0xFF0B1628),
        isNight = true,
    )

    /** 当前这一套。换了以后要重建界面。 */
    var c = day
}
