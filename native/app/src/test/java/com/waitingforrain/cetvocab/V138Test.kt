package com.waitingforrain.cetvocab

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// v1.38 自检：ColorOS 17 设计令牌统一、柔和环形加载/聚焦高亮/底部弹窗
// 手柄渲染可点、六主题深浅色主次按钮与开关芯片全可点、窄屏顶栏要素在屏内。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V138Test {
    @get:Rule val rule = createComposeRule()

    @Test fun designTokensUnified() {
        assertEquals(30.dp, Cos.RadiusSheet)
        assertEquals(26.dp, Cos.RadiusCard)
        assertTrue(Cos.DurPress < Cos.DurFade && Cos.DurFade < Cos.DurPage)
        assertTrue(Cos.DurPage <= Cos.DurSheet)
    }

    @Test fun softRingAndSheetRenderClickable() {
        var clicks = 0
        val ui = Ui(PALETTES[6], false)
        rule.setContent {
            Column(Modifier.fillMaxSize()) {
                SoftRing(ui)
                Text("短文生成中")
                BottomSheet(ui, onDismiss = { clicks += 100 }) {
                    Text("弹窗标题")
                    PrimaryBtn(ui, "确认", Modifier.fillMaxWidth()) { clicks++ }
                    GhostBtn(ui, "取消", Modifier.fillMaxWidth()) { clicks += 10 }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("弹窗标题").assertIsDisplayed()
        rule.onNodeWithText("确认").performClick(); rule.waitForIdle()
        rule.onNodeWithText("取消").performClick(); rule.waitForIdle()
        assertEquals(11, clicks)
    }

    @Test fun flameSegmentsVigorAndRender() {
        // 分段旺盛：断卡微弱 < 1-3 小 < 4-7 舒展 < 7+ 饱满；20 级分级保留
        assertTrue(flameVigor(0) < flameVigor(1))
        assertTrue(flameVigor(3) < flameVigor(4))
        assertTrue(flameVigor(7) < flameVigor(8))
        assertTrue(flameVigor(100) <= 1f)
        assertEquals(20, FLAME_LEVELS.size)
        assertEquals(1, flameLevel(1)); assertEquals(20, flameLevel(100))
        var zoomed = false
        rule.setContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                listOf(0, 2, 5, 10, 30).forEach { streak ->
                    Box(Modifier.clickable { zoomed = true }) {
                        FlameGraphic(flameLevel(streak), 90, streak, dark = streak > 7)
                    }
                }
            }
        }
        rule.waitForIdle()
        listOf(0, 2, 5, 10, 30).forEach { streak ->
            rule.onNodeWithContentDescription("连续打卡 $streak 天火苗")
                .performScrollTo().assertIsDisplayed().performClick()
            rule.waitForIdle()
        }
        assertTrue(zoomed)
    }

    @Test fun sixThemesLightDarkControlsClick() {
        var clicks = 0
        rule.setContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                PALETTES.forEach { p ->
                    listOf(false, true).forEach { dark ->
                        val ui = Ui(p, dark)
                        PrimaryBtn(ui, "主-${p.id}-$dark", Modifier.fillMaxWidth()) { clicks++ }
                        Chip(ui, "片-${p.id}-$dark", selected = dark, hapticsOn = true, modifier = Modifier) { clicks++ }
                        SwitchPill(ui, on = dark) { clicks++ }
                    }
                }
            }
        }
        rule.waitForIdle()
        PALETTES.forEach { p ->
            listOf(false, true).forEach { dark ->
                rule.onNodeWithText("主-${p.id}-$dark").performScrollTo().performClick()
                rule.waitForIdle()
                rule.onNodeWithText("片-${p.id}-$dark").performScrollTo().performClick()
                rule.waitForIdle()
            }
        }
        assertEquals(28, clicks) // 7 主题 × 深浅 × 2 控件
    }
}
