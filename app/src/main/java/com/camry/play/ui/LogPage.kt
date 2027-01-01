package com.camry.play.ui

import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.camry.play.LogRing
import com.camry.play.Logs
import com.camry.play.MainActivity
import com.camry.play.Prefs
import com.camry.play.R

private const val SHOWN = 400

/** 一行在屏幕上最多排这么多字，够占满一行了。有的日志几千字，每次重画都整行排一遍太慢。 */
private const val WIDE = 160

/** 日志：一条按时间排的流。核心 / 全部的切换只在调试模式开着时有。 */
fun logPage(a: MainActivity): Page {
    val c = Theme.c
    val debug = Prefs.on(Prefs.DEBUG)
    var coreOnly = true
    var paused = false
    val cur = LogRing.Cursor(SHOWN)
    val sb = StringBuilder(16)

    class RowHolder(val time: TextView, val warn: View, val text: TextView, var tone: Int = -1)

    val adapter = object : BaseAdapter() {
        override fun getCount() = cur.count
        override fun getItem(i: Int) = null
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val r: LinearLayout
            val h: RowHolder
            if (old is LinearLayout && old.tag is RowHolder) {
                r = old
                h = old.tag as RowHolder
            } else {
                val timeView = a.label("", 19, c.mu).apply { typeface = Typeface.MONOSPACE }
                val warnView = a.icon(R.drawable.ic_warn, c.warn)
                val textView = a.label("", 22)
                r = a.row().apply {
                    add(timeView, 160, WRAP)
                    add(warnView, 20, 20, mr = 8)
                    add(textView, 0, WRAP, 1f)
                    layoutParams = AbsListView.LayoutParams(MATCH, a.dp(47))
                }
                h = RowHolder(timeView, warnView, textView)
                r.tag = h
            }
            sb.setLength(0)
            Logs.clock(sb, cur.time[i])
            h.time.text = sb
            val tone = cur.tone[i].toInt()
            if (h.tone != tone) {
                h.tone = tone
                h.warn.visibility = if (tone == Logs.WARN) View.VISIBLE else View.GONE
                h.text.setTextColor(if (tone == Logs.WARN) c.warn else if (tone == Logs.OK) c.ok else c.tx)
            }
            val s = cur.text[i]!!
            h.text.text = if (s.length > WIDE) s.substring(0, WIDE) else s
            return r
        }
    }
    val list = ListView(a)
    list.divider = ColorDrawable(c.ln)
    list.dividerHeight = maxOf(1, a.dp(1))
    list.selector = ColorDrawable(0)
    list.isVerticalScrollBarEnabled = false
    list.transcriptMode = AbsListView.TRANSCRIPT_MODE_NORMAL
    list.adapter = adapter

    val counts = a.label("", 20, c.mu)
    var ring: LogRing? = null
    var seq = 0
    fun load() {
        val now = if (coreOnly) Logs.core else Logs.all
        // 看着「核心」时，来的多半是只进「全部」的：列表没变就不重画
        if (now !== ring || now.seq != seq) {
            ring = now
            seq = now.seq
            cur.from = seq - SHOWN
            now.read(cur)
            adapter.notifyDataSetChanged()
        }
        counts.text = if (debug) "核心 ${Logs.core.seq} 行 · 全部 ${Logs.all.seq} 行" else "开启后记录全部日志，可导出"
    }
    val onLog = Runnable { if (!paused) load() }

    val timelineCard = a.col(6).apply {
        background = cockpitCard(c, a.dp(18).toFloat())
        setPadding(a.dp(18), a.dp(10), a.dp(18), a.dp(8))
        add(a.label("连接阶段耗时（按实测比例 · 单段上限 50%）", 14, c.mu, 500))
        add(Timeline(a), MATCH, WRAP)
    }
    val listCard = android.widget.FrameLayout(a).apply {
        background = cockpitCard(c, a.dp(16).toFloat())
        setPadding(a.dp(18), a.dp(8), a.dp(18), a.dp(8))
        addView(list, android.widget.FrameLayout.LayoutParams(MATCH, MATCH))
    }
    val body = a.col()
    body.add(timelineCard, MATCH, WRAP, mb = 12)
    body.add(listCard, MATCH, 0, 1f)
    val foot = a.row()
    foot.add(a.label("调试模式", 20, c.mu))
    foot.add(a.toggle(Prefs.DEBUG), ml = 12)
    foot.add(counts, 0, WRAP, 1f, ml = 20)
    foot.add(a.label(com.camry.play.BuildConfig.VERSION_NAME, 16, c.mu), mr = 14)
    val pause = a.btn("暂停", R.drawable.ic_pause)
    pause.setOnClickListener {
        paused = !paused
        pause.set(if (paused) "继续" else "暂停", if (paused) R.drawable.ic_play else R.drawable.ic_pause)
        if (!paused) load()
    }
    foot.add(pause, WRAP, 60)
    if (debug) foot.add(a.btn("导出", R.drawable.ic_export) { a.openOverlay(::exportSheet) }, WRAP, 60, ml = 8)
    foot.add(a.btn("清空", R.drawable.ic_trash) { Logs.clear() }, WRAP, 60, ml = 8)
    body.add(foot, MATCH, 68, mt = 8)

    body.whileAttached({
        Logs.onChange = onLog
        load()
        list.setSelection(adapter.count - 1)
    }, { Logs.onChange = null })

    val pick = if (!debug) null else Segmented(a, arrayOf("核心", "全部"), 0) {
        coreOnly = it == 0
        load()
        list.setSelection(adapter.count - 1)
    }
    return Page(body, pick)
}
