package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClickTest {
    @get:Rule val rule = createComposeRule()
    private val ui = Ui(PALETTES[5], false)

    @Test fun liquidSurfaceClick() {
        var clicks = 0
        rule.setContent { PrimaryBtn(ui, "开始背词", Modifier.fillMaxWidth()) { clicks++ } }
        rule.onNodeWithText("开始背词").performClick()
        rule.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun liquidSurfaceInScrollClick() {
        var clicks = 0
        rule.setContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text("今日")
                PrimaryBtn(ui, "继续背词", Modifier.fillMaxWidth()) { clicks++ }
                GhostBtn(ui, "去刷题", Modifier.fillMaxWidth()) { clicks += 10 }
            }
        }
        rule.onNodeWithText("继续背词").performClick()
        rule.onNodeWithText("去刷题").performClick()
        rule.runOnIdle { assertEquals(11, clicks) }
    }

    @Test fun dockTabClick() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = AppData(ctx); val holder = Holder(data)
        rule.setContent { Dock(ui, data, holder, Modifier) }
        rule.onNodeWithText("刷题").performClick()
        rule.runOnIdle { assertEquals("quiz", holder.tab) }
        rule.onNodeWithText("词库").performClick()
        rule.runOnIdle { assertEquals("bank", holder.tab) }
    }

    @Test fun detailCardAlone() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.words().forEach { data.antCache.put(it.word.lowercase(), org.json.JSONArray()) }
        val holder = Holder(data)
        val entry = data.words().first { it.word == "abandon" }
        rule.setContent {
            androidx.compose.foundation.layout.Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                DetailCard(ui, data, holder, entry, "full", showProgress = true, progKey = "cet4")
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("释义").assertExists()
    }

    @Test fun confirmSheetButtons() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val data = AppData(ctx)
        var result = ""
        rule.setContent {
            ConfirmSheet(ui, data, "进度迁移", "已迁移", "知道了",
                onCancel = { result = "cancel" }, onConfirm = { result = "confirm" })
        }
        rule.onNodeWithText("知道了").performClick()
        rule.runOnIdle { assertEquals("confirm", result) }
    }
}
