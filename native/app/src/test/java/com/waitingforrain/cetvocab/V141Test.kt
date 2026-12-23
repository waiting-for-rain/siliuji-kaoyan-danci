package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// v1.41 自检：深色按钮对比度/文字可读 + 右下继续圆钮点击进学习界面。
// （云同步已按用户要求取消，不留入口。）
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V141Test {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx)
        Audio.enabled = false
        data.repo.loadAll()
        data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
    }

    @Test fun darkButtonContrastReadable() {
        fun lum(c: androidx.compose.ui.graphics.Color): Double {
            fun f(v: Float) = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
        }
        fun contrast(a: androidx.compose.ui.graphics.Color,
                     b: androidx.compose.ui.graphics.Color): Double {
            val (l1, l2) = listOf(lum(a), lum(b)).sortedDescending()
            return (l1 + 0.05) / (l2 + 0.05)
        }
        for (pal in PALETTES) {
            val dark = Ui(pal, true); val light = Ui(pal, false)
            // 深色深玻璃基底近似色（buttonBrush 深蓝灰层与页面底合成量级）
            val darkGlass = androidx.compose.ui.graphics.Color(0xFF232635)
            assertTrue("${pal.id} 深色按钮白字对比", contrast(dark.buttonInk, darkGlass) >= 7.0)
            assertTrue("${pal.id} 深色次级文字对比", contrast(dark.buttonMuted, darkGlass) >= 4.5)
            assertTrue("${pal.id} 深色链接对比", contrast(dark.link, darkGlass) >= 4.5)
            assertTrue("${pal.id} 浅色按钮深字对比",
                contrast(light.buttonInk, androidx.compose.ui.graphics.Color(0xFFF2F2F5)) >= 7.0)
            // 深色按钮不再是白色不透明大块：基底 alpha 量级为半透深玻璃
            assertTrue(BtnSpec.baseAlpha(BtnKind.Primary, true, false) <= 0.25f)
            assertTrue(BtnSpec.baseAlpha(BtnKind.Secondary, true, false) <= 0.15f)
        }
    }

    @Test fun dockContinueButtonEntersStudy() {
        // 当天背了一部分没背完 -> 右下继续圆钮出现，点击进学习界面
        val rec = data.dayRec(); rec.put("newDone", 1); rec.put("reviewDone", 1)
        holder.screen = "main"; holder.tab = "today"
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.onNodeWithText("▶").assertIsDisplayed().performClick()
        assertNotNull("点击继续圆钮应开始学习会话", holder.session)
        assertTrue(holder.screen in listOf("learn", "summary", "learnEmpty"))
    }
}
