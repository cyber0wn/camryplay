package com.camry.play.ui

import android.graphics.Color
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.camry.play.BuildConfig
import com.camry.play.Car
import com.camry.play.Cast
import com.camry.play.Link
import com.camry.play.MainActivity
import com.camry.play.Meter
import com.camry.play.Prefs
import com.camry.play.R
import com.camry.play.Session
import com.camry.play.WifiMode
import com.camry.play.update.Updater

// ---------------------------------------------------------------- 首页（v3 实拍级复刻 · 方案 A）

fun connectPage(a: MainActivity): Page {
    val c = Theme.c
    val body = a.col()

    // 1) 实拍级全景 Hero 横幅（y=72..300，h=228dp，方案 A：右上双胶囊 + 左下耗时）
    val hero = FrameLayout(a)
    hero.addView(HeroBackdropView(a, c.isNight), FrameLayout.LayoutParams(MATCH, MATCH))

    val heroLeft = a.row(20, Gravity.CENTER_VERTICAL).apply {
        setPadding(a.dp(30), 0, a.dp(24), 0)
    }
    val badgeWrap = FrameLayout(a)
    val halo = ConnectionHaloView(a).apply { drawCenterBadge = false }
    val heroBadge = CarPlayHeroBadgeView(a)
    badgeWrap.put(halo, MATCH, MATCH, Gravity.CENTER)
    badgeWrap.put(heroBadge, 94, 94, Gravity.CENTER)
    heroLeft.add(badgeWrap, 144, 144)

    val infoCol = a.col(3)
    val headlineRow = a.row(12, Gravity.CENTER_VERTICAL)
    val title = headlineRow.add(a.label("", 42, c.tx, 600).apply { letterSpacing = -0.02f })
    val badgeHost = headlineRow.add(FrameLayout(a), WRAP, WRAP)
    infoCol.add(headlineRow, WRAP, WRAP)
    val subLine = infoCol.add(a.label("", 21, if (c.isNight) 0xFFC7DAF5.toInt() else 0xFF3E4C63.toInt(), 500), mt = 1)

    val metaFg = if (c.isNight) 0xFFDCE9FA.toInt() else 0xFF2C3A50.toInt()
    val metaRow = a.row(9, Gravity.CENTER_VERTICAL)
    metaRow.add(a.icon(R.drawable.ic_phone, metaFg), 16, 16)
    val metaLeft = metaRow.add(a.label("", 16, metaFg, 500))
    metaRow.add(a.label("|", 15, withAlpha(metaFg, 0x5C)))
    val metaLinkIcon = metaRow.add(a.icon(R.drawable.ic_wifi, metaFg), 16, 16)
    val metaRight = metaRow.add(a.label("", 16, metaFg, 500))

    // 左下可点击耗时徽章（直达诊断页查看四段比例时间轴）
    val timingPill = a.row(6, Gravity.CENTER_VERTICAL).apply {
        setPadding(a.dp(12), 0, a.dp(12), 0)
        setOnClickListener { a.show(MainActivity.LOG_PAGE) }
    }
    val timingIcon = timingPill.add(a.icon(R.drawable.ic_clock, c.okTx), 14, 14)
    val timingText = timingPill.add(a.label("", 14, c.okTx, 600).apply { fontFeatureSettings = "tnum" })
    metaRow.add(timingPill, WRAP, 30, ml = 2)

    val fixWifiPill = a.row(0, Gravity.CENTER_VERTICAL).apply {
        background = a.pressableGlassPill(c.warnSoft, 15, c.isNight, c.warn)
        setPadding(a.dp(12), 0, a.dp(12), 0)
        add(a.label("改成 Wi-Fi", 14, c.warnTx, 600))
        setOnClickListener { WifiMode.fix() }
    }
    metaRow.add(fixWifiPill, WRAP, 30)
    infoCol.add(metaRow, WRAP, WRAP, mt = 10)
    heroLeft.add(infoCol, 0, WRAP, 1f)
    hero.put(heroLeft, MATCH, MATCH, Gravity.CENTER_VERTICAL)

    // 右上角浮动双胶囊（方案 A：天空留白区，Liquid Glass 折射高光边）
    val topRight = a.row(10, Gravity.CENTER_VERTICAL)
    val switchBtn = a.row(8, Gravity.CENTER_VERTICAL).apply {
        background = a.pressableGlassPill(c.pillBg, 21, c.isNight)
        setPadding(a.dp(18), 0, a.dp(18), 0)
        add(a.icon(R.drawable.ic_swap, c.tx), 17, 17)
        add(a.label("切换手机", 16, c.tx, 600))
        setOnClickListener { a.openOverlay(::phonesSheet) }
    }
    topRight.add(switchBtn, WRAP, 42)

    val actionPill = a.row(7, Gravity.CENTER_VERTICAL).apply {
        setPadding(a.dp(18), 0, a.dp(18), 0)
    }
    val actionIcon = actionPill.add(a.icon(R.drawable.ic_power, c.bad), 16, 16)
    val actionLabel = actionPill.add(a.label("", 16, c.bad, 600))
    topRight.add(actionPill, WRAP, 42)
    hero.put(topRight, WRAP, WRAP, Gravity.TOP or Gravity.END, mr = 20, mt = 18)

    hero.setOnClickListener {
        when (Session.state) {
            Session.CONNECTED -> a.showProjection()
            Session.CONNECTING -> Unit
            else -> Link.retry(a)
        }
    }
    body.add(hero, MATCH, 228, mb = 18)

    // 2) 3×2 高光卡片宫格（2 × 112dp，行距 18dp，列距 19dp，下距 24dp）
    val tileSubs = arrayOfNulls<TextView>(6)
    val tileTitles = arrayOfNulls<TextView>(6)
    val tileClicks = arrayOfNulls<View>(6)
    val kinds = intArrayOf(
        AppBadgeView.NAVI, AppBadgeView.MEDIA, AppBadgeView.CAST,
        AppBadgeView.DISPLAY, AppBadgeView.SYSTEM, AppBadgeView.DIAG,
    )
    val baseNames = arrayOf("导航", "媒体", "投屏", "显示", "设置", "诊断")
    val grid = a.col(18)
    for (rowIdx in 0..1) {
        val r = a.row(19)
        for (colIdx in 0..2) {
            val idx = rowIdx * 3 + colIdx
            val card = a.row(16, Gravity.CENTER_VERTICAL).apply {
                background = a.pressableCard(c, 23)
                setPadding(a.dp(22), 0, a.dp(20), 0)
                add(AppBadgeView(a, kinds[idx]), 66, 66)
                val tc = a.col(3)
                tileTitles[idx] = tc.add(a.label(baseNames[idx], 23, c.tx, 600))
                tileSubs[idx] = tc.add(a.label("", 14, c.mu))
                add(tc, 0, WRAP, 1f)
                add(a.icon(R.drawable.ic_cr, withAlpha(c.mu, 0xCC)), 20, 20)
                elevateCard(3f)
            }
            tileClicks[idx] = card
            r.add(card, 0, MATCH, 1f)
        }
        grid.add(r, MATCH, 112)
    }
    tileClicks[0]!!.setOnClickListener { a.show(MainActivity.NAVI_PAGE) }
    tileClicks[1]!!.setOnClickListener { a.show(MainActivity.MEDIA_PAGE) }
    tileClicks[2]!!.setOnClickListener {
        if (Session.state == Session.CONNECTED) a.showProjection() else Link.retry(a)
    }
    tileClicks[3]!!.setOnClickListener { a.show(MainActivity.DISPLAY_PAGE) }
    tileClicks[4]!!.setOnClickListener { a.show(MainActivity.BASE_PAGE) }
    tileClicks[5]!!.setOnClickListener { a.show(MainActivity.LOG_PAGE) }
    body.add(grid, MATCH, WRAP, mb = 24)

    // 3) 底部全宽液态玻璃胶囊控制栏（h=114dp）：已连接 100% 复刻参考图音乐控制 + 音量滑块；未连接显示 4 段链路进度
    val bottomCard = FrameLayout(a).apply {
        background = cockpitCard(c, a.dp(24).toFloat(), maxOf(1, (1.6f * a.resources.displayMetrics.density).toInt()))
        elevateCard(3f)
    }

    // 音乐播放器（已连接态）
    val musicRow = a.row(20, Gravity.CENTER_VERTICAL).apply {
        setPadding(a.dp(28), 0, a.dp(26), 0)
    }
    musicRow.add(AlbumArtView(a), 72, 72)
    val trackCol = a.col(2)
    val trackTitle = trackCol.add(a.label("", 22, c.tx, 600))
    val trackArtist = trackCol.add(a.label("", 17, c.mu))
    musicRow.add(trackCol, 250, WRAP)

    val mediaCtrls = a.row(12, Gravity.CENTER_VERTICAL).apply { gravity = Gravity.CENTER }
    fun mediaBtn(res: Int, sz: Int, boxSz: Int, key: Int): FrameLayout = FrameLayout(a).apply {
        background = a.pressable(0, boxSz / 2)
        put(a.icon(res, c.tx), sz, sz, Gravity.CENTER)
        setOnClickListener { Cast.uiMediaKey(key) }
    }
    mediaCtrls.add(mediaBtn(R.drawable.ic_prev, 26, 50, 0), 50, 50)
    val playBtnIcon = a.icon(R.drawable.ic_pause, c.tx)
    val playBtn = FrameLayout(a).apply {
        background = a.pressable(0, 28)
        put(playBtnIcon, 28, 28, Gravity.CENTER)
        setOnClickListener { Cast.uiMediaKey(2) }
    }
    mediaCtrls.add(playBtn, 56, 56)
    mediaCtrls.add(mediaBtn(R.drawable.ic_next, 26, 50, 1), 50, 50)
    musicRow.add(mediaCtrls, 0, WRAP, 1f)

    musicRow.add(View(a).apply { setBackgroundColor(withAlpha(0xFF7891B4.toInt(), 0x4A)) }, maxOf(1, a.dp(1)), 42)
    val volWrap = a.row(10, Gravity.CENTER_VERTICAL)
    volWrap.add(a.icon(R.drawable.ic_volume, c.tx), 24, 24)
    volWrap.add(VolumeSliderView(a), 0, 38, 1f)
    val mediaMore = FrameLayout(a).apply {
        background = a.pressable(0, 18)
        put(a.icon(R.drawable.ic_chev_down, c.mu), 22, 22, Gravity.CENTER)
        setOnClickListener { a.show(MainActivity.MEDIA_PAGE) }
    }
    volWrap.add(mediaMore, 36, 36)
    musicRow.add(volWrap, 268, WRAP)
    bottomCard.put(musicRow, MATCH, MATCH)

    // 4 段进度条（未连接 / 连接中 / 失败态）
    val stageRow = a.row(14, Gravity.CENTER_VERTICAL).apply {
        setPadding(a.dp(22), 0, a.dp(22), 0)
    }
    val stageGrid = a.row(12, Gravity.CENTER_VERTICAL)
    val stageBoxes = Array(Session.STAGES) {
        a.col(2, Gravity.CENTER_VERTICAL).apply {
            setPadding(a.dp(15), 0, a.dp(12), 0)
            stageGrid.add(this, 0, 70, 1f)
        }
    }
    val stageNames = Array(Session.STAGES) { i -> stageBoxes[i].add(a.label("", 13, c.mu, 500)) }
    val stageVals = Array(Session.STAGES) { i -> stageBoxes[i].add(a.label("", 17, c.tx, 600).apply { fontFeatureSettings = "tnum" }) }
    stageRow.add(stageGrid, 0, MATCH, 1f)
    val stageBtn = a.row(0, Gravity.CENTER).apply {
        setPadding(a.dp(28), 0, a.dp(28), 0)
    }
    val stageBtnText = stageBtn.add(a.label("", 18, Color.WHITE, 600))
    stageRow.add(stageBtn, WRAP, 52)
    bottomCard.put(stageRow, MATCH, MATCH)

    body.add(bottomCard, MATCH, 114)

    var armed = false
    val disarm = Runnable {
        armed = false
        if (body.isAttachedToWindow) a.show(a.page)
    }

    fun refreshMusic() {
        val hasTrack = Car.title.isNotEmpty()
        trackTitle.text = if (hasTrack) Car.title else "CarPlay 音频"
        trackArtist.text = if (hasTrack) Car.artist.ifEmpty { Car.album.ifEmpty { "手机播放中" } } else "等待手机播放音乐"
        playBtnIcon.setImageResource(if (Car.playing) R.drawable.ic_pause else R.drawable.ic_play)
    }

    val tick = object : Runnable {
        override fun run() {
            if (Session.state != Session.CONNECTING) return
            timingText.text = seconds((SystemClock.uptimeMillis() - Session.startedAt).toInt()) + "s…"
            body.postDelayed(this, 120)
        }
    }

    fun refresh() {
        val s = Session
        val wired = s.wired
        val connected = s.state == Session.CONNECTED
        val connecting = s.state == Session.CONNECTING
        val failed = s.state == Session.FAILED
        val known = Session.total(s.prev) > 0
        val modeWrong = WifiMode.wrong

        heroBadge.update(s.state)
        halo.visibility = if (connecting) View.VISIBLE else View.GONE
        if (connecting) halo.update(s.state, s.stage, s.broken, wired)
        badgeHost.removeAllViews()
        body.removeCallbacks(tick)

        // Hero 状态标题与徽章
        title.text = TITLES[s.state]
        title.setTextColor(if (failed) c.bad else c.tx)
        when (s.state) {
            Session.CONNECTED -> {
                badgeHost.put(StatusCheckBadgeView(a, true), 30, 30, Gravity.CENTER)
                subLine.text = "Apple CarPlay"
                metaLeft.text = s.phone
                metaLinkIcon.setImageResource(if (wired) R.drawable.ic_usb else R.drawable.ic_wifi)
                metaRight.text = if (wired) "USB 直连" else "5GHz 稳定"
            }
            Session.CONNECTING -> {
                badgeHost.put(a.label("进行中", 14, c.selTx, 600).apply {
                    background = box(c.sel, a.dp(99).toFloat())
                    setPadding(a.dp(12), a.dp(4), a.dp(12), a.dp(4))
                }, WRAP, WRAP)
                subLine.text = s.hint.ifEmpty { if (wired) "正在切换 USB 直连" else "正在并行握手无线链路" }
                metaLeft.text = s.phone
                metaLinkIcon.setImageResource(if (wired) R.drawable.ic_usb else R.drawable.ic_wifi)
                metaRight.text = if (wired) "等待授权" else "等待入网 5GHz"
            }
            Session.FAILED -> {
                badgeHost.put(StatusCheckBadgeView(a, false), 30, 30, Gravity.CENTER)
                subLine.text = s.error.ifEmpty { if (wired) "USB 切换未响应" else "无线连接失败" }
                metaLeft.text = s.hint.ifEmpty { "点击重试连接" }
                metaLinkIcon.setImageResource(R.drawable.ic_warn)
                metaRight.text = if (wired) "USB 链路异常" else "无线链路异常"
            }
            else -> {
                badgeHost.put(a.label("待机", 14, c.mu, 600).apply {
                    background = box(c.ctl, a.dp(99).toFloat())
                    setPadding(a.dp(12), a.dp(4), a.dp(12), a.dp(4))
                }, WRAP, WRAP)
                subLine.text = "Apple CarPlay"
                metaLeft.text = if (modeWrong.isEmpty()) "靠近车机或插线自动连接" else "Wi-Fi 设成了「$modeWrong」"
                metaLinkIcon.setImageResource(if (wired) R.drawable.ic_usb else R.drawable.ic_wifi)
                metaRight.text = if (wired) "有线就绪" else "无线待机"
            }
        }

        // 左下耗时徽章（可点进诊断）
        fixWifiPill.visibility = if (!connected && !connecting && modeWrong.isNotEmpty()) View.VISIBLE else View.GONE
        when {
            connected -> {
                val sec = seconds(Session.total(s.ms)) + "s"
                timingPill.visibility = View.VISIBLE
                timingPill.background = a.pressableGlassPill(c.okSoft, 15, c.isNight, c.ok)
                timingIcon.setImageResource(if (wired) R.drawable.ic_bolt else R.drawable.ic_clock)
                timingIcon.setColorFilter(c.okTx)
                timingText.setTextColor(c.okTx)
                timingText.text = sec
            }
            connecting -> {
                timingPill.visibility = View.VISIBLE
                timingPill.background = a.pressableGlassPill(c.sel, 15, c.isNight, c.ac)
                timingIcon.setImageResource(R.drawable.ic_clock)
                timingIcon.setColorFilter(c.selTx)
                timingText.setTextColor(c.selTx)
                tick.run()
            }
            failed -> {
                timingPill.visibility = View.VISIBLE
                timingPill.background = a.pressableGlassPill(c.badSoft, 15, c.isNight, c.bad)
                timingIcon.setImageResource(R.drawable.ic_pulse)
                timingIcon.setColorFilter(c.bad)
                timingText.setTextColor(c.bad)
                timingText.text = "查看日志"
            }
            known -> {
                timingPill.visibility = View.VISIBLE
                timingPill.background = a.pressableGlassPill(c.pillBg, 15, c.isNight)
                timingIcon.setImageResource(if (wired) R.drawable.ic_bolt else R.drawable.ic_clock)
                timingIcon.setColorFilter(c.mu)
                timingText.setTextColor(c.mu)
                timingText.text = "上次 " + seconds(Session.total(s.prev)) + "s"
            }
            else -> timingPill.visibility = View.GONE
        }

        // 右上第二个胶囊（断开 / 确认断开 / 取消 / 立即连接 / 重试）
        when {
            connected -> {
                actionIcon.visibility = View.VISIBLE
                actionIcon.setImageResource(R.drawable.ic_power)
                val fg = if (armed) c.badTx else c.bad
                actionIcon.setColorFilter(fg)
                actionLabel.setTextColor(fg)
                actionLabel.text = if (armed) "确认断开" else "断开"
                actionPill.background = if (armed) a.pressable(c.bad, 21) else a.pressableGlassPill(c.badSoft, 21, c.isNight, c.bad)
                actionPill.setOnClickListener {
                    body.removeCallbacks(disarm)
                    if (armed) {
                        armed = false
                        Link.disconnect()
                    } else {
                        armed = true
                        refresh()
                        body.postDelayed(disarm, 3000)
                    }
                }
            }
            connecting -> {
                actionIcon.visibility = View.GONE
                actionLabel.setTextColor(c.tx)
                actionLabel.text = "取消"
                actionPill.background = a.pressableGlassPill(c.pillBg, 21, c.isNight)
                actionPill.setOnClickListener { Link.cancel() }
            }
            else -> {
                actionIcon.visibility = View.VISIBLE
                actionIcon.setImageResource(R.drawable.ic_cast)
                actionIcon.setColorFilter(Color.WHITE)
                actionLabel.setTextColor(Color.WHITE)
                actionLabel.text = if (failed) "重试" else "立即连接"
                actionPill.background = a.pressableGradient(c.ac, c.ac2, 21)
                actionPill.setOnClickListener { Link.retry(a) }
            }
        }

        // 3×2 卡片副标题（100% 反映真实设置状态）
        tileSubs[0]!!.text = if (Prefs.on(Prefs.HUD)) "出行更便捷 · HUD 同步" else "HUD 转向提示已关"
        tileSubs[1]!!.text = if (Prefs.on(Prefs.METER_NAME)) "畅享好音乐 · 仪表歌词" else "畅享好音乐 · 方向盘切歌"
        tileTitles[2]!!.text = if (connected) "投屏" else "连接"
        tileSubs[2]!!.text = if (connected) "随时进入 · ${if (Prefs[Prefs.FPS] == 1) 60 else 30} fps" else if (wired) "有线直连就绪" else "无线自动重连"
        val szName = arrayOf("小", "中", "大")[(Prefs[Prefs.UI_SIZE] - 1).coerceIn(0, 2)]
        val dockName = if (Prefs[Prefs.DOCK] == 1) "底部" else "左侧"
        tileSubs[3]!!.text = "${szName}尺寸 · ${dockName}程序坞"
        val disabledCount = intArrayOf(
            Prefs[Prefs.NO_SPEECH], Prefs[Prefs.NO_FLOW], Prefs[Prefs.NO_WECHAT],
            Prefs[Prefs.NO_AMAP], Prefs[Prefs.NO_TENCENT_MAP], Prefs[Prefs.NO_EOM], Prefs[Prefs.NO_SIM_PAGE],
        ).count { it != 0 }
        tileSubs[4]!!.text = if (disabledCount > 0) "个性化设置 · ${disabledCount} 项停用" else "开机自启 · 频段与屏蔽"
        tileSubs[5]!!.text = if (connected) "链路正常 · ${seconds(Session.total(s.ms))}s" else "四段耗时 · 扫码导出"

        // 底部胶囊切换
        musicRow.visibility = if (connected) View.VISIBLE else View.GONE
        stageRow.visibility = if (connected) View.GONE else View.VISIBLE
        if (connected) {
            refreshMusic()
        } else {
            val steps = if (wired) WIRED_STAGE_NAMES else WIFI_STAGE_NAMES
            for (i in 0 until Session.STAGES) {
                stageNames[i].text = steps[i]
                var bg = c.ctl2
                var fg = c.mu
                var strokeC = 0
                val txt = when {
                    connecting && i < s.stage -> {
                        bg = c.okSoft; fg = c.okTx
                        seconds(s.ms[i]) + "s"
                    }
                    connecting && i == s.stage -> {
                        bg = c.sel; fg = c.selTx; strokeC = c.ac
                        "进行中…"
                    }
                    failed && i < s.broken -> {
                        bg = c.okSoft; fg = c.okTx
                        if (s.ms[i] > 0) seconds(s.ms[i]) + "s" else "已通过"
                    }
                    failed && i == s.broken -> {
                        bg = c.badSoft; fg = c.bad; strokeC = c.bad
                        "超时失败"
                    }
                    known -> "上次 ${seconds(s.prev[i])}s"
                    else -> "等待"
                }
                stageBoxes[i].background = box(bg, a.dp(14).toFloat(), if (strokeC != 0) maxOf(1, a.dp(1)) else 0, strokeC)
                stageNames[i].setTextColor(withAlpha(fg, 0xDF))
                stageVals[i].setTextColor(fg)
                stageVals[i].text = txt
            }
            if (connecting) {
                stageBtn.background = a.pressable(c.ctl, 26)
                stageBtnText.setTextColor(c.tx)
                stageBtnText.text = "取消"
                stageBtn.setOnClickListener { Link.cancel() }
            } else {
                stageBtn.background = a.pressableGradient(c.ac, c.ac2, 26)
                stageBtnText.setTextColor(Color.WHITE)
                stageBtnText.text = if (failed) "重试" else "立即连接"
                stageBtn.setOnClickListener { Link.retry(a) }
            }
        }
    }

    val onSession = Runnable { refresh() }
    val onTrack = Runnable { if (Session.state == Session.CONNECTED) refreshMusic() }
    body.whileAttached({
        Session.listen(onSession)
        WifiMode.onChange = onSession
        Car.onTrack = onTrack
        refresh()
    }, {
        Session.unlisten(onSession)
        WifiMode.onChange = null
        Car.onTrack = null
        body.removeCallbacks(tick)
        body.removeCallbacks(disarm)
    })

    return Page(body)
}

private val TITLES = arrayOf("未连接", "连接中…", "已连接", "连接失败")
private val WIFI_STAGE_NAMES = arrayOf("蓝牙握手", "MFi 鉴权", "5G 热点", "投屏画面")
private val WIRED_STAGE_NAMES = arrayOf("USB 切换", "MFi 鉴权", "NCM 网络", "投屏画面")

// ---------------------------------------------------------------- 设置

private val LOOKS = arrayOf("自动", "白天", "黑夜")

/** 界面大小的三个按钮，存的数字见 [Prefs.UI_SIZE]。 */
internal fun MainActivity.sizeChoice(itemW: Int = 0) =
    Segmented(this, arrayOf("小", "中", "大"), (Prefs[Prefs.UI_SIZE] - 1).coerceIn(0, 2), itemW) { Prefs[Prefs.UI_SIZE] = it + 1 }

fun commonPage(a: MainActivity): Page = Page(a.col().apply {
    // 上下留白必须为 0：显示顶栏（高 71px）时，6×84 + 5 = 509 <= 515
    background = cockpitCard(Theme.c, a.dp(18).toFloat())
    setPadding(a.dp(22), 0, a.dp(22), 0)
    setting("外观", "本应用界面，自动时跟随车灯", a.choice(Prefs.APPEARANCE, LOOKS), true)
    setting("投屏外观", "自动时跟随车灯", a.choice(Prefs.CAR_LOOK, LOOKS))
    setting("界面大小", "本应用即时生效，投屏重连生效", a.sizeChoice())
    setting("转向提示", "显示到仪表和 HUD", a.toggle(Prefs.HUD))
    setting("方向盘切歌", "左右键切换上一首、下一首", a.toggle(Prefs.WHEEL))
    setting("自动连接", "发现上次的手机时自动连接", a.toggle(Prefs.AUTO_CONNECT))
})

fun displayPage(a: MainActivity): Page = Page(a.col().apply {
    // 上下留白必须为 0：显示顶栏（高 71px）时，7×72 + 6 = 510 <= 515
    background = cockpitCard(Theme.c, a.dp(18).toFloat())
    setPadding(a.dp(22), 0, a.dp(22), 0)
    val h = 72
    setting("外观", "本应用界面，自动时跟随车灯", a.choice(Prefs.APPEARANCE, LOOKS), true, h)
    setting("投屏外观", "自动时跟随车灯", a.choice(Prefs.CAR_LOOK, LOOKS), h = h)
    setting("界面大小", "本应用即时生效，投屏重连生效", a.sizeChoice(), h = h)
    setting("帧率", "60 更流畅，重连生效", a.choice(Prefs.FPS, arrayOf("30", "60")), h = h)
    setting("程序坞", "CarPlay 的图标栏位置，重连生效", a.choice(Prefs.DOCK, arrayOf("左侧", "底部")), h = h)
    setting("车机顶栏", "显示车机的状态栏", a.toggle(Prefs.TOP_BAR), h = h)
    setting("车机底栏", "显示车机的快捷条", a.toggle(Prefs.BOTTOM_BAR), h = h)
})

fun naviPage(a: MainActivity): Page = Page(a.col().apply {
    val c = Theme.c
    background = cockpitCard(c, a.dp(18).toFloat())
    setPadding(a.dp(22), a.dp(6), a.dp(22), a.dp(6))
    val h = 72
    setting("转向提示", "显示到仪表和 HUD", a.toggle(Prefs.HUD), true, h)
    setting("一直显示", "不按提前距离，全程显示下一个转向", a.toggle(Prefs.HUD_ALWAYS), h = h)
    setting("屏蔽车机导航", "投屏时仪表和 HUD 不显示高德、腾讯的导航", a.toggle(Prefs.PHONE_NAVI), h = h)
    setting("仪表指南针", "手机导航时跟着车头方向转", a.toggle(Prefs.COMPASS), h = h)
    line()
    add(a.row().apply { add(a.caption("提前距离", "按车速（km/h）分四档，越快越早提示")) }, MATCH, h)
    val now = if (Car.speed < 0) -1 else if (Car.speed < 40) 0 else if (Car.speed < 80) 1 else if (Car.speed < 120) 2 else 3
    for (i in BANDS.indices) {
        line()
        val r = a.row(20)
        r.add(a.label(BANDS[i], 24), 124, WRAP)
        if (i == now) r.add(a.label("当前 ${Car.speed} km/h", 20, c.selTx, 600))
        r.space()
        val p = Prefs.LEAD[i]
        r.add(Stepper(a, Prefs[p], "米", 50, 2000, 50) { Prefs[p] = it })
        add(r, MATCH, 64)
    }
    setting("默认车速", "取不到车速时用", a.choice(Prefs.SPEED, arrayOf("慢 30", "中 60", "快 100")), h = h)
})

private val BANDS = arrayOf("40 以下", "40 – 80", "80 – 120", "120 以上")

fun mediaPage(a: MainActivity): Page = Page(a.col().apply {
    background = cockpitCard(Theme.c, a.dp(18).toFloat())
    setPadding(a.dp(22), a.dp(6), a.dp(22), a.dp(6))
    val h = 72
    setting("仪表曲目", "歌名和歌手显示到仪表", a.toggle(Prefs.METER_TRACK), true, h)
    // 图标要先有音源名才用得上：音源名关着时不显示那一行
    var icon = emptyList<View>()
    setting("仪表音源名", "投屏时显示 CarPlay 和专辑；切到爱趣听就打开本应用", Toggle(a, Prefs.on(Prefs.METER_NAME)) { on ->
        Prefs[Prefs.METER_NAME] = if (on) 1 else 0
        for (v in icon) v.visibility = if (on) View.VISIBLE else View.GONE
    }, h = h)
    setting("仪表图标", "仪表自带的 0 到 ${Meter.ICONS} 号",
        Stepper(a, Prefs[Prefs.METER_ICON], "", 0, Meter.ICONS, 1) { Prefs[Prefs.METER_ICON] = it }, h = h)
    icon = listOf(getChildAt(childCount - 2), getChildAt(childCount - 1))
    if (!Prefs.on(Prefs.METER_NAME)) for (v in icon) v.visibility = View.GONE
    setting("仪表歌词", "有车载歌词时显示歌词，否则显示歌名", a.toggle(Prefs.METER_LYRICS), h = h)
    setting("播报降音", "播报时压低音乐", a.toggle(Prefs.DUCK), h = h)
    setting("方向盘切歌", "左右键切换上一首、下一首", a.toggle(Prefs.WHEEL), h = h)
    setting("双击暂停", "连按两下上一首暂停；上一首会慢 0.4 秒", a.toggle(Prefs.DOUBLE_PAUSE), h = h)
    setting("语音键", "方向盘语音键叫 Siri 还是车机", a.choice(Prefs.VOICE_KEY, arrayOf("Siri", "车机语音")), h = h)
})

// 顺序：开机自启、自动连接在最前（用户 2026-12-28），再是怎么连，停用车机自带的应用；屏蔽激活页放最底下（用户 2026-12-27）
fun basePage(a: MainActivity): Page = Page(a.col().apply {
    background = cockpitCard(Theme.c, a.dp(18).toFloat())
    setPadding(a.dp(22), a.dp(6), a.dp(22), a.dp(6))
    val h = 72
    setting("开机自启", "车机上电后自动打开", a.toggle(Prefs.AUTO_START), true, h)
    setting("自动连接", "发现上次的手机时自动连接", a.toggle(Prefs.AUTO_CONNECT), h = h)
    setting("断开蓝牙", "投屏时手机蓝牙连回来就再断开", a.toggle(Prefs.STAY_CUT), h = h)
    setting("热点频段", "5 GHz 更快，重连生效", a.choice(Prefs.BAND, arrayOf("5 GHz", "2.4 GHz")), h = h)
    setting("有线连接", "插上 iPhone 时走有线；无线投屏时只充电", a.toggle(Prefs.WIRED), h = h)
    setting("拦截 MODE", "投屏时 MODE 键不切音源", a.toggle(Prefs.BLOCK_MODE), h = h)
    // 软件更新（在线检查 + 手机热点传包升级）
    line()
    val updRow = a.row(12)
    val updCap = a.col(2)
    updCap.add(a.label("软件更新", 26, weight = 500))
    val updSub = updCap.add(a.label("", 20, Theme.c.mu))
    updRow.add(updCap, 0, WRAP, 1f)
    val updBtns = a.row(10)
    updBtns.addZ(a.btn("手机传包", R.drawable.ic_phone, Btn.CTL2) { a.openOverlay(::uploadSheet) }, WRAP, 54)
    val checkBtn = updBtns.addZ(a.btn("检查更新", R.drawable.ic_update, Btn.CTL) { a.openOverlay(::updateSheet) }, WRAP, 54)
    updRow.add(updBtns, ml = 12)
    add(updRow, MATCH, h)
    fun refreshUpd() {
        val avail = Updater.available
        if (avail != null) {
            updSub.text = "发现新版本 ${avail.version}，点击更新"
            updSub.setTextColor(Theme.c.okTx)
            checkBtn.set("立即更新", R.drawable.ic_update, Btn.PRI)
        } else {
            updSub.text = "当前 ${BuildConfig.VERSION_NAME} · 支持在线更新与手机传包"
            updSub.setTextColor(Theme.c.mu)
            checkBtn.set("检查更新", R.drawable.ic_update, Btn.CTL)
        }
    }
    val onUpd = Runnable { refreshUpd() }
    updRow.whileAttached({ Updater.listen(onUpd); refreshUpd() }, { Updater.unlisten(onUpd) })
    refreshUpd()
    setting("自动检查更新", "启动后定期后台静默检查（仅提示，不自动下载）", a.toggle(Prefs.AUTO_UPDATE), h = h)
    setting("停用车机语音", "省处理器；卸载前先关", a.toggle(Prefs.NO_SPEECH), h = h)
    setting("停用爱趣听", "省处理器；卸载前先关", a.toggle(Prefs.NO_FLOW), h = h)
    setting("停用车机微信", "省处理器；卸载前先关", a.toggle(Prefs.NO_WECHAT), h = h)
    setting("停用高德地图", "省内存且不抢仪表，不影响手机高德；卸载前先关", a.toggle(Prefs.NO_AMAP), h = h)
    setting("停用腾讯地图", "省处理器且停后台定位扫描；卸载前先关", a.toggle(Prefs.NO_TENCENT_MAP), h = h)
    setting("停用电子用户手册", "避免开机预加载拖慢启动；卸载前先关", a.toggle(Prefs.NO_EOM), h = h)
    setting("屏蔽激活页", "上电不弹 4G 激活和实名页；需开机自启，卸载前先关", a.toggle(Prefs.NO_SIM_PAGE), h = h)
})

/** 两列等宽的格子，每格一个 View。 */
fun MainActivity.grid(columns: Int, gap: Int, cellH: Int, cells: List<View>): LinearLayout {
    val g = col(gap)
    var i = 0
    while (i < cells.size) {
        val r = row(gap)
        for (k in 0 until columns) {
            if (i + k < cells.size) r.add(cells[i + k], 0, MATCH, 1f) else r.add(View(this), 0, 0, 1f)
        }
        g.add(r, MATCH, cellH)
        i += columns
    }
    return g
}
