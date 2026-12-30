package com.camry.play

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 禁用腾讯语音、爱趣听、车机微信：默认不动，只在用户拨了才动，各管各的，没弄成就拨回去。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [25], application = Application::class)
class StockTest {
    private val app = RuntimeEnvironment.getApplication()
    private val speech = "com.tencent.wecarspeech"
    private val flow = "com.tencent.wecarflow"
    private val wechat = "com.tencent.mm"
    private val amap = "com.autonavi.amapauto"
    private val tencentMap = "com.tencent.wecarnavi"
    private val eom = "jp.pioneer.ceam.eom"
    private val root = Stock.root
    private val ran = ArrayList<String>()

    @Before
    fun install() {
        Prefs.init(app)
        for (name in arrayOf(speech, flow, wechat, amap, tencentMap, eom)) shadowOf(app.packageManager).installPackage(PackageInfo().apply {
            packageName = name
            applicationInfo = ApplicationInfo().apply { packageName = name; enabled = true }
        })
        Stock.root = {
            ran.add(it)
            system(it.substringAfterLast(' '), "disable-user" in it)
            null
        }
    }

    @After
    fun restore() {
        Stock.root = root
    }

    private fun system(name: String, off: Boolean) = app.packageManager.setApplicationEnabledSetting(
        name, if (off) PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, 0,
    )

    @Test
    fun touchesNothingByDefault() {
        for (s in Stock.values()) {
            s.read(app)
            assertFalse(Prefs.on(s.pref))
            assertTrue(s.apply(app))
        }
        assertTrue(ran.isEmpty())
    }

    @Test
    fun disablesOnlyTheChosenOneAndRestoresFactoryState() {
        Prefs[Prefs.NO_FLOW] = 1
        for (s in Stock.values()) assertTrue(s.apply(app))
        assertTrue(Stock.FLOW.apply(app))
        Prefs[Prefs.NO_FLOW] = 0
        assertTrue(Stock.FLOW.apply(app))
        Prefs[Prefs.NO_SPEECH] = 1
        assertTrue(Stock.SPEECH.apply(app))
        Prefs[Prefs.NO_WECHAT] = 1
        for (s in Stock.values()) assertTrue(s.apply(app))
        assertEquals(
            listOf("pm disable-user --user 0 $flow", "pm default-state --user 0 $flow", "pm disable-user --user 0 $speech", "pm disable-user --user 0 $wechat"),
            ran,
        )
    }

    @Test
    fun disablesAndRestoresMapsAndEomIndependently() {
        Prefs[Prefs.NO_AMAP] = 1
        for (s in Stock.values()) assertTrue(s.apply(app))
        Prefs[Prefs.NO_TENCENT_MAP] = 1
        assertTrue(Stock.TENCENT_MAP.apply(app))
        Prefs[Prefs.NO_EOM] = 1
        assertTrue(Stock.EOM.apply(app))
        Prefs[Prefs.NO_AMAP] = 0
        assertTrue(Stock.AMAP.apply(app))
        assertEquals(
            listOf(
                "pm disable-user --user 0 $amap",
                "pm disable-user --user 0 $tencentMap",
                "pm disable-user --user 0 $eom",
                "pm default-state --user 0 $amap",
            ),
            ran,
        )
    }

    /** 重新装了我们、或者清过数据：开关照系统里的实际情况来，不然没法恢复。 */
    @Test
    fun followsTheSystemAfterReinstall() {
        system(speech, true)
        system(amap, true)
        for (s in Stock.values()) s.read(app)
        assertTrue(Prefs.on(Prefs.NO_SPEECH))
        assertTrue(Prefs.on(Prefs.NO_AMAP))
        assertFalse(Prefs.on(Prefs.NO_FLOW))
        assertFalse(Prefs.on(Prefs.NO_TENCENT_MAP))
        assertFalse(Prefs.on(Prefs.NO_EOM))
        assertTrue(ran.isEmpty())
    }

    @Test
    fun flipsBackWhenTheCommandFails() {
        Stock.root = { "命令没有成功" }
        Prefs[Prefs.NO_SPEECH] = 1
        assertFalse(Stock.SPEECH.apply(app))
        Stock.SPEECH.read(app)
        assertFalse(Prefs.on(Prefs.NO_SPEECH))
    }
}
