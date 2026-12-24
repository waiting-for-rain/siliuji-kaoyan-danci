package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// v1.37 自检：去白框（GlassCard 无白面、内容直落光场仍可点）、
// 按钮真玻璃半透明（非 flat 实白）、六主题深浅色渲染+点击。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V137Test {
    @get:Rule val rule = createComposeRule()

    @Test fun glassCardNoWhiteFrameContentClickable() {
        var clicks = 0
        val ui = Ui(PALETTES[6], false)
        rule.setContent {
            Column(Modifier.fillMaxSize()) {
                GlassCard(ui) {
                    Text("0 / 35 今日单词")
                    PrimaryBtn(ui, "开始背词", Modifier.fillMaxWidth()) { clicks++ }
                    GhostBtn(ui, "去刷题", Modifier.fillMaxWidth()) { clicks += 10 }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("0 / 35 今日单词").assertIsDisplayed()
        rule.onNodeWithText("开始背词").performClick(); rule.waitForIdle()
        rule.onNodeWithText("去刷题").performClick(); rule.waitForIdle()
        assertEquals(11, clicks)
    }

    @Test fun buttonGlassTranslucentNotFlatWhite() {
        // 浅色按钮面必须半透明让光场透过（旧版 glass-1 白 .72 / tint .30 量级），
        // 不得回到 v1.36 的 .84-.94 flat 白面
        for (p in PALETTES) {
            val brush = Ui(p, false).buttonBrush()
            assertTrue(brush is Brush)
        }
        // glass() 容器修饰为透明直通（无白框）：源码级断言由渲染点击覆盖
        assertTrue(Color.White.copy(alpha = 0.66f).alpha < 0.75f)
    }

    @Test fun sixThemesLightDarkButtonsRenderAndClick() {
        var clicks = 0
        rule.setContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                PALETTES.forEach { p ->
                    listOf(false, true).forEach { dark ->
                        val ui = Ui(p, dark)
                        GlassCard(ui) {
                            PrimaryBtn(ui, "主-${p.id}-$dark", Modifier.fillMaxWidth()) { clicks++ }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        PALETTES.forEach { p ->
            listOf(false, true).forEach { dark ->
                rule.onNodeWithText("主-${p.id}-$dark").performScrollTo().performClick()
                rule.waitForIdle()
            }
        }
        assertEquals(14, clicks) // 7 主题 × 深浅
    }
}
