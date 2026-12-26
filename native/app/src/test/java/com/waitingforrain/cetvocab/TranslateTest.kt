package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

// 搜索页联网翻译自查：方向识别/切换/缓存/超长提示/按钮点击/预览图（样例译文渲染）
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TranslateTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
    }

    @Test fun directionDetectAndChunkAndCache() {
        assertEquals("zh-en", detectTranslateDir("我想去图书馆学习英语。"))
        assertEquals("en-zh", detectTranslateDir("I want to study English."))
        assertTrue(splitForTranslate("第一句。第二句！第三句？".repeat(10)).size >= 2)
        // 缓存命中不联网
        data.prefs.put("cet-translate-cache",
            JSONObject().put("zh-en|你好", "Hello").toString())
        val r = translateText(data, "你好", "zh-en")
        assertTrue(r is TranslateResult.Ok && r.text == "Hello" && r.fromCache)
        // 超长如实提示
        val long = translateText(data, "a".repeat(TRANSLATE_MAX_CHARS + 1), "en-zh")
        assertTrue(long is TranslateResult.Fail && long.message.contains("最多"))
    }

    @Test fun searchTranslateSectionClicks() {
        holder.screen = "search"
        holder.searchPreset = "我想去图书馆学习英语。"
        holder.translatePreset = "I want to go to the library to study English."
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("联网翻译").assertExists()
        rule.onNodeWithText("中文 → 英文").assertExists()
        rule.onNodeWithText("I want to go to the library to study English.").assertExists()
        rule.onNodeWithText("复制译文").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("切换方向重译").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("英文 → 中文").assertExists()
        rule.onNodeWithText("翻译").assertExists()
    }

    @Test fun searchTranslateScreenshot() {
        System.setProperty("roborazzi.test.record", "true")
        holder.screen = "search"
        holder.searchPreset = "我想去图书馆学习英语。"
        holder.translatePreset = "I want to go to the library to study English."
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.mainClock.advanceTimeBy(2000)
        val out = File("/home/hatch/workspace/screenshots-listening/08-search-translate.png")
        out.parentFile?.mkdirs()
        rule.onRoot().captureRoboImage(out)
        assertTrue(out.length() > 10000)
    }
}
