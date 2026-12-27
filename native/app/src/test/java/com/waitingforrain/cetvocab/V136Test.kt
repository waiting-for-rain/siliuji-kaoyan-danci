package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// v1.36 自检：顶栏日夜钮不被挤出（窄屏）、逐种按键按下/松手恢复、
// 六主题深浅色逐一渲染顶栏+底栏+主按钮并断言日夜钮完整在屏内可点。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V136Test {
    @get:Rule val rule = createComposeRule()

    private fun assertToggleInsideAndClickable(expectedToggles: () -> Int, before: Int) {
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val node = rule.onNodeWithTag("circle-☾").fetchSemanticsNode()
        val b = node.boundsInRoot
        assertTrue("日夜钮左界在屏内 ${b.left} >= ${root.left}", b.left >= root.left)
        assertTrue("日夜钮右界不被吞 ${b.right} <= ${root.right}", b.right <= root.right + 0.5f)
        assertTrue("日夜钮完整宽度 ${b.width}", b.width >= 40f)
        rule.onNodeWithTag("circle-☾").performClick(); rule.waitForIdle()
        assertEquals(before + 1, expectedToggles())
    }

    @Test fun topBarToggleNotSwallowedNarrow() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = AppData(ctx); val holder = Holder(data)
        var toggles = 0
        rule.setContent {
            Column(Modifier.fillMaxSize()) {
                TopBar(Ui(PALETTES[6], true), data, holder, true) { toggles++ }
            }
        }
        rule.waitForIdle()
        // 深色时图标为 ☀
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val b = rule.onNodeWithTag("circle-☀").fetchSemanticsNode().boundsInRoot
        assertTrue("深色日夜钮右界不被吞 ${b.right} <= ${root.right}", b.right <= root.right + 0.5f)
        assertTrue("深色日夜钮完整宽度 ${b.width}", b.width >= 40f)
        rule.onNodeWithTag("circle-☀").performClick(); rule.waitForIdle()
        assertEquals(1, toggles)
        // 四六级胶囊仍可点
        rule.onNodeWithText("六级").performClick(); rule.waitForIdle()
        assertEquals("cet6", data.currentBank().level)
    }

    @Test fun sixThemesLightDarkTopBarDock() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = AppData(ctx); val holder = Holder(data)
        var toggles = 0
        var paletteState = androidx.compose.runtime.mutableStateOf(PALETTES[0])
        var darkState = androidx.compose.runtime.mutableStateOf(false)
        rule.setContent {
            val palette = paletteState.value; val dark = darkState.value
            Column(Modifier.fillMaxSize()) {
                TopBar(Ui(palette, dark), data, holder, dark) { toggles++ }
                PrimaryBtn(Ui(palette, dark), "开始背词", Modifier.fillMaxWidth()) {}
                GhostBtn(Ui(palette, dark), "去刷题", Modifier.fillMaxWidth()) {}
                Dock(Ui(palette, dark), data, holder, Modifier)
            }
        }
        for (palette in PALETTES) for (dark in listOf(false, true)) {
            rule.runOnIdle { paletteState.value = palette; darkState.value = dark }
            rule.waitForIdle()
            val tag = if (dark) "circle-☀" else "circle-☾"
            val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
            val b = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue("${palette.name} dark=$dark 日夜钮不被吞", b.right <= root.right + 0.5f)
            val before = toggles
            rule.onNodeWithTag(tag).performClick(); rule.waitForIdle()
            assertEquals("${palette.name} dark=$dark 日夜钮可点", before + 1, toggles)
            rule.onNodeWithText("开始背词").assertIsDisplayed()
            rule.onNodeWithText("今日").assertIsDisplayed()
        }
    }

    @Test fun pressAndReleaseEveryButtonKind() {
        val ui = Ui(PALETTES[6], true)
        var primary = 0; var ghost = 0; var circle = 0; var chip = 0; var switch = 0
        rule.setContent {
            Column(Modifier.fillMaxSize()) {
                PrimaryBtn(ui, "主按钮", Modifier.fillMaxWidth()) { primary++ }
                GhostBtn(ui, "次按钮", Modifier.fillMaxWidth()) { ghost++ }
                CircleBtn(ui, "☾", 48) { circle++ }
                Chip(ui, "选项", true, true, Modifier) { chip++ }
                SwitchPill(ui, true) { switch++ }
            }
        }
        rule.waitForIdle()
        // 按下不触发、松手触发（按下态/恢复逐种验证）
        rule.onNodeWithText("主按钮").performTouchInput { down(center) }
        rule.waitForIdle()
        assertEquals("按下未松手不触发", 0, primary)
        rule.onNodeWithText("主按钮").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals("松手触发主按钮", 1, primary)
        // 拖出后松手不误触
        rule.onNodeWithText("次按钮").performTouchInput {
            down(center); moveBy(androidx.compose.ui.geometry.Offset(0f, 300f)); up() }
        rule.waitForIdle()
        assertEquals("拖出松手不误触次按钮", 0, ghost)
        rule.onNodeWithText("次按钮").performClick(); rule.waitForIdle()
        assertEquals(1, ghost)
        rule.onNodeWithTag("circle-☾").performClick(); rule.waitForIdle()
        assertEquals(1, circle)
        rule.onNodeWithText("选项").performClick(); rule.waitForIdle()
        assertEquals(1, chip)
        rule.onNodeWithTag("switch-pill").performClick(); rule.waitForIdle()
        assertEquals(1, switch)
    }

}
