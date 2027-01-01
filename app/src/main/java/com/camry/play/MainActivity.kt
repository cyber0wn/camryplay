package com.camry.play

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.graphics.Color
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.camry.play.ui.CockpitBackdropDrawable
import com.camry.play.ui.CockpitClockView
import com.camry.play.ui.DayNightBtnView
import com.camry.play.ui.GridDotsView
import com.camry.play.ui.MATCH
import com.camry.play.ui.Page
import com.camry.play.ui.Projection
import com.camry.play.ui.StatusBarIconsView
import com.camry.play.ui.Theme
import com.camry.play.ui.WRAP
import com.camry.play.ui.add
import com.camry.play.ui.basePage
import com.camry.play.ui.box
import com.camry.play.ui.cockpitGradient
import com.camry.play.ui.col
import com.camry.play.ui.connectPage
import com.camry.play.ui.debugPage
import com.camry.play.ui.displayPage
import com.camry.play.ui.dp
import com.camry.play.ui.elevateCard
import com.camry.play.ui.icon
import com.camry.play.ui.label
import com.camry.play.ui.logPage
import com.camry.play.ui.mediaPage
import com.camry.play.ui.naviPage
import com.camry.play.ui.phonesSheet
import com.camry.play.ui.pressable
import com.camry.play.ui.pressableGlassPill
import com.camry.play.ui.put
import com.camry.play.ui.quickSheet
import com.camry.play.ui.row
import com.camry.play.ui.space
import com.camry.play.ui.updateSheet
import com.camry.play.ui.updateSourceSheet
import com.camry.play.ui.uploadSheet
import com.camry.play.ui.weight
import com.camry.play.ui.withAlpha
import com.camry.play.update.UpdateUploadServer
import java.util.EnumSet

/**
 * 唯一的 Activity。三层：应用界面（左侧 160dp 窄栏 + 极简顶栏 + 当前页）、投屏画面、盖在最上面的面板。
 * 换页、开关面板都只是换 View，不动投屏的 Surface。
 */
class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private var shell: View? = null
    private var content: FrameLayout? = null
    private var backPill: View? = null
    private var title: TextView? = null
    private var headRight: FrameLayout? = null
    private var moreLabel: TextView? = null
    private val items = arrayOfNulls<LinearLayout>(PAGES.size)
    /** 当前主题/缩放下的首页与默认顶栏操作缓存：切回零重建，外观或字号变化时在 [build] 中失效。 */
    private var cachedHomeBody: View? = null
    private var cachedDefaultActions: View? = null

    private lateinit var projection: Projection
    private var overlay: View? = null

    /** 车机顶栏的高度（像素）。 */
    private var topBar = 0
    private var overlayMaker: ((MainActivity) -> View)? = null
    /** 投屏或局域网传包进行中外观/缩放变化先挂起，等退回应用或关弹窗再重绘。 */
    private var themeDirty = false
    /** 用户在本次已连接会话中主动离开投屏回到主页/设置时为 true。 */
    private var userLeftProjection = false
    /** 界面在后台期间完成了 CarPlay 连接，回前台时自动切入投屏。 */
    private var pendingProjection = false
    private var paused = false
    /** 正在从系统同步原厂应用禁用状态回 Prefs，避免反向触发 pm 命令。 */
    private var syncingStock = false
    /** 启动查询只回填用户还没动过的开关。 */
    private val pendingStock = EnumSet.allOf(Stock::class.java)

    var page = 0
        private set

    /** 调试页当前的标签。 */
    var debugTab = 0

    private val onSession = Runnable { sessionChanged() }
    private val onNight = Runnable {
        Prefs[Prefs.NIGHT] = if (Car.night) 1 else 0
        applyTheme()
        Cast.night(night(Prefs.CAR_LOOK))
    }
    private val onPref: (Pref) -> Unit = {
        when (it) {
            Prefs.APPEARANCE -> applyTheme()
            Prefs.UI_SIZE -> applyUiSize()
            Prefs.CAR_LOOK -> Cast.night(night(it))
            Prefs.TOP_BAR, Prefs.BOTTOM_BAR -> applyBars()
            Prefs.STAY_CUT -> Bluetooth.recut()
            Prefs.AUTO_START -> Boot.sync(this)
            Prefs.DUCK -> Car.writeDuck { duckChanged() }
            Prefs.NO_SPEECH -> stockChanged(Stock.SPEECH)
            Prefs.NO_FLOW -> stockChanged(Stock.FLOW)
            Prefs.NO_WECHAT -> stockChanged(Stock.WECHAT)
            Prefs.NO_AMAP -> stockChanged(Stock.AMAP)
            Prefs.NO_TENCENT_MAP -> stockChanged(Stock.TENCENT_MAP)
            Prefs.NO_EOM -> stockChanged(Stock.EOM)
            Prefs.NO_SIM_PAGE -> SimPage.sync { if (page == BASE_PAGE) show(page) }
            Prefs.DEBUG -> {
                Logs.verbose = Prefs.on(Prefs.DEBUG)
                Logs.core(if (Logs.verbose) "调试模式已打开，开始记录全部日志" else "调试模式已关闭")
                val appCtx = applicationContext
                Thread({ Share.sync(appCtx) }, "share-sync").apply { isDaemon = true }.start()
                if (page == LOG_PAGE) show(page)
            }
        }
    }

    private fun stockChanged(stock: Stock) {
        if (syncingStock) return
        pendingStock.remove(stock)
        stock.sync(this) { if (page == BASE_PAGE) show(page) }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        root = FrameLayout(this)
        setContentView(root)
        topBar = topBarHeight()
        // 要赶在第一次排版之前：晚了系统会先按「有顶栏」给内容留出高度，之后不再改回来
        applyBars()
        // 投屏画面一直垫在最下面，应用界面盖在它上面
        projection = Projection(this) { openOverlay(::quickSheet) }
        root.addView(projection, FrameLayout.LayoutParams(MATCH, MATCH))
        pickTheme()
        Cast.night(night(Prefs.CAR_LOOK))
        // 界面起来以前就连上了：直接进投屏，等退回应用时再搭首页和设置栏
        wasOn = Session.state == Session.CONNECTED
        if (wasOn) showProjection() else build()
        Cast.onShow = Runnable { showProjection() }
        Cast.onLeave = Runnable { hideProjection() }
        Session.listen(onSession)
        Prefs.listen(onPref)
        Car.onNight = onNight
        if (BuildConfig.DEBUG) Demo.handle(this, intent)
        // 把 PackageManager 查询和广播组件同步移出主线程，加快冷启动首帧
        val appCtx = applicationContext
        Thread({
            Boot.sync(appCtx)
            val states = Stock.values().map { it to it.isDisabled(appCtx) }
            root.post {
                if (isDestroyed) return@post
                syncingStock = true
                try {
                    var changed = false
                    for ((stock, off) in states) {
                        if (stock !in pendingStock) continue
                        val want = if (off) 1 else 0
                        if (Prefs[stock.pref] != want) {
                            Prefs[stock.pref] = want
                            changed = true
                        }
                    }
                    if (changed && page == BASE_PAGE && shell != null) show(page)
                } finally {
                    syncingStock = false
                }
            }
        }, "startup-sync").apply { isDaemon = true }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (BuildConfig.DEBUG) Demo.handle(this, intent)
    }

    override fun onResume() {
        super.onResume()
        paused = false
        Video.front = true
        FlowPage.moved()
        Audio.back()
        Wired.power()       // 口子过流后没电的话，这时把电打开
        Car.readDuck { duckChanged() }   // 用户可能刚在原厂的声音设置里改过
        if (pendingProjection && Session.state == Session.CONNECTED && !userLeftProjection && !projection.active) {
            pendingProjection = false
            showProjection()
        }
    }

    /** 「播报降音」照车机的实际情况变了：媒体页和快捷面板上都有这个开关，重画正开着的。不打断传包/更新弹窗。 */
    private fun duckChanged() {
        if (page == MEDIA_PAGE && shell != null) show(page)
        if (overlayMaker === ::quickSheet) openOverlay(::quickSheet)
    }

    override fun onPause() {
        paused = true
        Video.front = false
        FlowPage.moved()
        Boot.left(this)
        super.onPause()
    }

    override fun onStop() {
        if (UpdateUploadServer.running) {
            UpdateUploadServer.stop()
            if (overlayMaker === ::uploadSheet) closeOverlay()
        }
        super.onStop()
    }

    override fun onDestroy() {
        Session.unlisten(onSession)
        Prefs.unlisten(onPref)
        Car.onNight = null
        Cast.onShow = null
        Cast.onLeave = null
        super.onDestroy()
    }

    override fun onWindowFocusChanged(has: Boolean) {
        super.onWindowFocusChanged(has)
        if (has) applyBars()
    }

    override fun onBackPressed() {
        when {
            overlay != null -> closeOverlay()
            !projection.active && Session.state == Session.CONNECTED -> showProjection()
            else -> moveTaskToBack(true)
        }
    }

    // ---------------------------------------------------------------- 主题和系统栏

    /** 这一项外观设置现在是不是黑夜：自动时跟车灯。 */
    private fun night(look: Pref): Boolean = when (Prefs[look]) {
        1 -> false
        2 -> true
        else -> Car.night
    }

    private fun pickTheme(): Boolean {
        val p = if (night(Prefs.APPEARANCE)) Theme.night else Theme.day
        if (p === Theme.c) return false
        Theme.c = p
        return true
    }

    /** 外观变了就重建我们自己的界面。投屏画面那一层不动。 */
    private fun applyTheme() {
        if (!pickTheme()) return
        rebuildUi()
    }

    /** 界面大小（小 / 中 / 大）变更时实时重绘本应用界面。 */
    private fun applyUiSize() {
        rebuildUi()
    }

    private fun rebuildUi() {
        if (projection.active || UpdateUploadServer.running) {
            themeDirty = true
            return
        }
        build()
        val make = overlayMaker
        if (make != null) openOverlay(make)
    }

    /**
     * 顶栏、底栏默认都不显示。窗口一直按整屏排，不跟着系统栏的显示隐藏跳动。
     * 顶栏是不透明的，显示它的时候整个界面（连投屏画面）自己往下让出它的高度；底栏是悬浮的，不让。
     */
    private fun applyBars() {
        val top = Prefs.on(Prefs.TOP_BAR)
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        if (!top) flags = flags or View.SYSTEM_UI_FLAG_FULLSCREEN
        if (!Prefs.on(Prefs.BOTTOM_BAR)) flags = flags or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        // 主题里为了启动时不闪，一开始就是不带顶栏的；要显示顶栏得把这个标志去掉
        window.setFlags(if (top) 0 else WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.decorView.systemUiVisibility = flags
        // 底栏不是系统导航栏，上面的标志管不了它，另走车机自己的办法。等我们的界面到了最上面再设
        if (hasWindowFocus()) Bars.bottom(this, Prefs.on(Prefs.BOTTOM_BAR))
        val pad = if (top) topBar else 0
        if (root.paddingTop != pad) root.setPadding(0, pad, 0, 0)
    }

    /**
     * 车机顶栏的高度，直接读系统里的那个尺寸。
     * 正式的办法是等系统把留白的数发过来（WindowInsets），在这台车机上试过，窗口按整屏排的时候收不到这个数。
     */
    @SuppressLint("InternalInsetResource", "DiscouragedApi")
    private fun topBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id != 0) resources.getDimensionPixelSize(id) else 0
    }

    // ---------------------------------------------------------------- 应用界面

    private fun build() {
        val c = Theme.c
        themeDirty = false
        cachedHomeBody = null
        cachedDefaultActions = null
        window.setBackgroundDrawable(box(c.bg))
        shell?.let { root.removeView(it) }

        val hasDebug = BuildConfig.DEBUG_PAGE
        val pillH = if (hasDebug) 58 else 68
        val pillGap = if (hasDebug) 8 else 10
        val pillRad = if (hasDebug) 20 else 24
        val iconSz = if (hasDebug) 20 else 22
        val textSz = if (hasDebug) 19 else 20
        val divMt = if (hasDebug) 28 else 24

        val side = col(gravity = Gravity.CENTER_HORIZONTAL)
        side.setBackgroundColor(c.sideBg)
        side.setPadding(dp(12), dp(20), dp(12), dp(22))
        val clock = CockpitClockView(this, 28f).apply {
            setTextColor(c.tx)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        side.add(clock, MATCH, 36, mb = 34)

        var lastVisible = 0
        for (i in PAGES.indices) if (i != DEBUG_PAGE || hasDebug) lastVisible = i
        for (i in PAGES.indices) {
            val item = row(13)
            item.setPadding(dp(17), 0, dp(12), 0)
            item.add(icon(ICONS[i]), iconSz, iconSz)
            item.add(label(PAGES[i], textSz, c.tx, 500))
            item.setOnClickListener { show(i) }
            val mb = if (i == lastVisible) 0 else pillGap
            items[i] = side.add(item, MATCH, pillH, mb = mb)
            if (i == DEBUG_PAGE && !hasDebug) item.visibility = View.GONE
        }

        side.add(View(this).apply { setBackgroundColor(c.sideLine) }, MATCH, maxOf(1, dp(1)), mt = divMt)
        val moreBtn = col(5, Gravity.CENTER).apply {
            background = pressable(0, 18)
            add(GridDotsView(this@MainActivity), 30, 30)
            moreLabel = add(label("更多", 18, withAlpha(c.tx, 0xDC), 500))
            setOnClickListener {
                if (Session.state == Session.CONNECTED) showProjection() else Link.retry(this@MainActivity)
            }
        }
        side.add(moreBtn, MATCH, 126)

        val main = col()
        main.setPadding(dp(22), dp(14), dp(28), dp(22))
        val head = row(12, Gravity.CENTER_VERTICAL)
        backPill = row(6, Gravity.CENTER_VERTICAL).apply {
            background = pressableGlassPill(c.pillBg, 17, c.isNight)
            setPadding(dp(14), 0, dp(16), 0)
            add(label("‹ 返回首页", 15, c.tx, 600))
            setOnClickListener { show(HOME_PAGE) }
        }
        head.add(backPill!!, WRAP, 34)
        title = head.add(label("", 22, c.tx, 600), ml = 4)
        head.space()
        headRight = head.add(FrameLayout(this), mr = 8)
        head.add(StatusBarIconsView(this), WRAP, 24)
        val themeBtn = DayNightBtnView(this, c.isNight).apply {
            setOnClickListener {
                Prefs[Prefs.APPEARANCE] = if (c.isNight) 1 else 2
            }
        }
        head.add(themeBtn, 34, 34, ml = 12)
        main.add(head, MATCH, 44, mb = 14)
        content = main.add(FrameLayout(this), MATCH, 0, 1f)

        val s = row(gravity = Gravity.FILL_VERTICAL)
        s.background = CockpitBackdropDrawable(c)
        s.add(side, 160, MATCH)
        s.add(View(this).apply { setBackgroundColor(c.sideLine) }, maxOf(1, dp(1)), MATCH)
        s.add(main, 0, MATCH, 1f)
        s.visibility = if (projection.active) View.GONE else View.VISIBLE
        shell = s
        root.addView(s, 1, FrameLayout.LayoutParams(MATCH, MATCH))
        sessionChanged()
        show(page)
    }

    /** 切到第 [i] 页：首页、导航、媒体、显示、设置、诊断、调试。 */
    fun show(i: Int) {
        val c = Theme.c
        val hasDebug = BuildConfig.DEBUG_PAGE
        val pillRad = if (hasDebug) 20 else 24
        page = i.coerceIn(0, PAGES.lastIndex)
        for (k in items.indices) {
            val item = items[k] ?: continue
            val on = k == page
            item.background = if (on) cockpitGradient(c.ac, c.ac2, dp(pillRad).toFloat()) else pressable(0, pillRad)
            (item.getChildAt(0) as ImageView).setColorFilter(if (on) Color.WHITE else withAlpha(c.tx, 0xDF))
            val t = item.getChildAt(1) as TextView
            t.setTextColor(if (on) Color.WHITE else withAlpha(c.tx, 0xE0))
            t.typeface = weight(if (on) 600 else 500)
        }
        val p: Page = when (page) {
            HOME_PAGE -> {
                val cached = cachedHomeBody
                if (cached != null) Page(cached) else connectPage(this).also { cachedHomeBody = it.content }
            }
            NAVI_PAGE -> naviPage(this)
            MEDIA_PAGE -> mediaPage(this)
            DISPLAY_PAGE -> displayPage(this)
            BASE_PAGE -> basePage(this)
            LOG_PAGE -> logPage(this)
            else -> debugPage(this)
        }
        val sub = page != HOME_PAGE
        backPill?.visibility = if (sub) View.VISIBLE else View.GONE
        title?.visibility = if (sub) View.VISIBLE else View.GONE
        title?.text = PAGES[page]
        headRight!!.removeAllViews()
        if (sub) {
            val rightView = p.right ?: defaultHeaderActions()
            (rightView.parent as? android.view.ViewGroup)?.removeView(rightView)
            headRight!!.visibility = View.VISIBLE
            headRight!!.addView(rightView)
        } else {
            headRight!!.visibility = View.GONE
        }
        content!!.removeAllViews()
        (p.content.parent as? android.view.ViewGroup)?.removeView(p.content)
        content!!.addView(if (page == LOG_PAGE) p.content else scroll(p.content), FrameLayout.LayoutParams(MATCH, MATCH))
    }

    internal fun defaultHeaderActions(): View = cachedDefaultActions ?: row(8, Gravity.CENTER_VERTICAL).apply {
        val c = Theme.c
        background = pressableGlassPill(c.pillBg, 17, c.isNight)
        setPadding(dp(12), 0, dp(14), 0)
        add(icon(R.drawable.ic_swap, c.tx), 14, 14)
        add(label("切换手机", 14, c.tx, 600))
        setOnClickListener { openOverlay(::phonesSheet) }
        layoutParams = FrameLayout.LayoutParams(WRAP, dp(34))
    }.also { cachedDefaultActions = it }

    /** 一屏放不下（比如显示着顶栏）时能上下滑；放得下时和直接放进去一样。日志页自己是列表，不用包。 */
    private fun scroll(v: View): View = ScrollView(this).apply {
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalScrollBarEnabled = false   // 会压在右边的开关和按钮上
        addView(v, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    private fun sessionChanged() {
        val on = Session.state == Session.CONNECTED
        moreLabel?.text = if (on) "投屏" else "更多"
        if (!on) {
            userLeftProjection = false
            pendingProjection = false
            if (projection.active) hideProjection()
        } else if (!wasOn) {
            if (Video.front && !projection.active && !userLeftProjection) {
                showProjection()
            } else if (paused && !userLeftProjection) {
                pendingProjection = true
            }
        }
        wasOn = on
    }

    private var wasOn = false

    // ---------------------------------------------------------------- 投屏画面和面板

    fun showProjection() {
        if (Session.state != Session.CONNECTED) return
        userLeftProjection = false
        pendingProjection = false
        projection.active = true
        shell?.visibility = View.GONE
        closeOverlay()
    }

    fun hideProjection() {
        if (Session.state == Session.CONNECTED) userLeftProjection = true
        pendingProjection = false
        projection.active = false
        if (shell == null || themeDirty) build()
        shell?.visibility = View.VISIBLE
        closeOverlay()
    }

    /** 在最上面盖一层面板。主题切换时会按 [make] 重新搭一遍。 */
    fun openOverlay(make: (MainActivity) -> View) {
        overlay?.let { root.removeView(it) }
        overlayMaker = make
        overlay = make(this)
        root.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    fun closeOverlay() {
        overlay?.let { root.removeView(it) }
        overlay = null
        overlayMaker = null
        if (themeDirty && !projection.active && !UpdateUploadServer.running) build()
    }

    /** 居中的 Liquid Glass 弹出面板，周围压暗。高不透明磨砂底避免背后控件透出干扰阅读。 */
    fun modal(width: Int, body: LinearLayout): View {
        val c = Theme.c
        val f = FrameLayout(this)
        f.setBackgroundColor(c.scrim)
        f.isClickable = true
        body.background = com.camry.play.ui.LiquidGlassDrawable(
            withAlpha(c.pop, 0xFC),
            withAlpha(c.pop, 0xF5),
            dp(24).toFloat(),
            maxOf(1f, 1.5f * resources.displayMetrics.density),
            c.isNight,
        )
        body.setPadding(dp(34), dp(30), dp(34), dp(30))
        body.elevateCard(6f)
        body.isClickable = true
        f.put(body, width, WRAP, Gravity.CENTER)
        return f
    }

    companion object {
        val PAGES = arrayOf("首页", "导航", "媒体", "显示", "设置", "诊断", "调试")
        val ICONS = intArrayOf(
            R.drawable.ic_home, R.drawable.ic_nav, R.drawable.ic_music, R.drawable.ic_screen,
            R.drawable.ic_sliders, R.drawable.ic_pulse, R.drawable.ic_log,
        )
        const val HOME_PAGE = 0
        const val NAVI_PAGE = 1
        const val MEDIA_PAGE = 2
        const val DISPLAY_PAGE = 3
        const val BASE_PAGE = 4
        const val LOG_PAGE = 5
        const val DEBUG_PAGE = 6
    }
}
