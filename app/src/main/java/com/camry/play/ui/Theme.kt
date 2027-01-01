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
        bg = c(0xFFDFEBFC), ctl = c(0xFFE3ECF8), ctl2 = c(0xFFEFF5FE), ln = c(0x266482B4), off = c(0xFFC2CEE0),
        tx = c(0xFF1B2434), mu = c(0xFF5D6C84), ac = c(0xFF2B7CF6), acTx = c(0xFFFFFFFF), sel = c(0xFFDCEBFF),
        selTx = c(0xFF0F5CD9), ok = c(0xFF1AD152), okTx = c(0xFF128A38), warn = c(0xFFFF9500), warnTx = c(0xFFA85B00),
        bad = c(0xFFFF3B30), badTx = c(0xFFFFFFFF),
        scrim = c(0x8F0F1B30), veil = c(0x47101A2E), pop = c(0xFAF8FCFF), press = c(0x1A2B7CF6),
        bgTop = c(0xFFEAF2FF), bgMid = c(0xFFDCEBFE), bgBot = c(0xFFC9DDFB),
        sideBg = c(0x9EF6FAFF), sideLine = c(0xEBFFFFFF),
        card = c(0xC7FFFFFF), cardTop = c(0xC7FFFFFF), cardBot = c(0x94EBF5FF),
        cardBorder = c(0xFAFFFFFF), cardBevel = c(0xFFFFFFFF),
        heroBorder = c(0xFAFFFFFF), pillBg = c(0xA8FFFFFF), pillBorder = c(0xFAFFFFFF),
        ac2 = c(0xFF1A6BF0), acSoft = c(0xFFDCEBFF), okSoft = c(0xFFDBF7E4), warnSoft = c(0xFFFFF0D4), badSoft = c(0xFFFFE5E3),
        glow = c(0x2856CCF2), arc = c(0x1A2B7CF6), badgeTop = c(0xFFFFFFFF), badgeBot = c(0xFFE6F0FC),
        isNight = false,
    )
    val night = Palette(
        bg = c(0xFF0A142B), ctl = c(0xFF1F3050), ctl2 = c(0xFF182642), ln = c(0x2E74A2E8), off = c(0xFF354768),
        tx = c(0xFFF2F7FF), mu = c(0xFF94AAD0), ac = c(0xFF1C82FF), acTx = c(0xFFFFFFFF), sel = c(0xFF173461),
        selTx = c(0xFF78BAFF), ok = c(0xFF30D158), okTx = c(0xFF3CE068), warn = c(0xFFFF9F0A), warnTx = c(0xFFFFBC54),
        bad = c(0xFFFF453A), badTx = c(0xFFFFFFFF),
        scrim = c(0xCC03070F), veil = c(0x7303070F), pop = c(0xF6101B32), press = c(0x261C82FF),
        bgTop = c(0xFF050A16), bgMid = c(0xFF0A142B), bgBot = c(0xFF0F1E3C),
        sideBg = c(0xA30A1326), sideLine = c(0x47A4D0FF),
        card = c(0xA822365C), cardTop = c(0xA822365C), cardBot = c(0x8F0E182E),
        cardBorder = c(0x57B2DCFF), cardBevel = c(0x57D4EAFF),
        heroBorder = c(0x70B4DEFF), pillBg = c(0x9E122242), pillBorder = c(0x6EB4DEFF),
        ac2 = c(0xFF0B5FE8), acSoft = c(0xFF173461), okSoft = c(0xFF113622), warnSoft = c(0xFF36250D), badSoft = c(0xFF3C181B),
        glow = c(0x3438BDF8), arc = c(0x227DD3FC), badgeTop = c(0xFF1A2D4F), badgeBot = c(0xFF0B1628),
        isNight = true,
    )

    /** 当前这一套。换了以后要重建界面。 */
    var c = day
}
