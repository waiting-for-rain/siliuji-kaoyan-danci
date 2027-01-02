package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// v1.47：例句整句网络音频、英美按钮涟漪独立、形近词卡不挤压竖条、底部磨砂按钮。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V147Test {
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

    @Test fun sentenceUrlsBaiduFirstYoudaoShortOnly() {
        val en = sentenceAudioUrls("We hoped that common sense would prevail.", 2)
        assertTrue(en[0].startsWith("https://fanyi.baidu.com/gettts?lan=en&"))
        assertTrue(en.any { it.startsWith("https://dict.youdao.com/dictvoice") })
        val uk = sentenceAudioUrls("We hoped that common sense would prevail.", 1)
        assertTrue(uk[0].contains("lan=uk"))
        val zh = sentenceAudioUrls("我们希望常识能占上风。", 2)
        assertTrue(zh[0].contains("lan=zh"))
        assertEquals(1, zh.size) // 中文不走有道
        val long = sentenceAudioUrls(
            "The committee decided to postpone the meeting until next week because several members were absent.", 2)
        assertEquals(1, long.size) // 长英文句有道实测 500，不作备源
    }

    @Test fun sentenceChunksBounded() {
        val text = (1..12).joinToString(" ") {
            "Learning a foreign language requires patience and consistent daily practice." }
        val chunks = sentenceChunks(text)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 280 })
        assertTrue(chunks.joinToString(" ").contains("patience"))
        assertEquals(1, sentenceChunks("We hoped that common sense would prevail.").size)
    }

    @Test fun speakTextUsesNetworkSentenceAudio() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Audio.enabled = true
        try {
            Audio.speakText(ctx, "We hoped that common sense would prevail.", 2)
            assertTrue(Audio.lastSentenceUrls.isNotEmpty())
            assertTrue(Audio.lastSentenceUrls[0].startsWith("https://fanyi.baidu.com/gettts"))
        } finally {
            Audio.stop(); Audio.enabled = false
        }
    }

    @Test fun audioBtnRippleIndependent() {
        val ui = Ui(PALETTES[0], true)
        rule.mainClock.autoAdvance = false
        rule.setContent { Column(Modifier.padding(20.dp)) { AudioBtns(ui, data, "prevail") } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("美式").performClick()
        rule.mainClock.advanceTimeBy(200)
        // 点美式只有美式涟漪，英式无触发效果
        rule.onNodeWithTag("audioRipple-2").assertExists()
        rule.onNodeWithTag("audioRipple-1").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("英式").performClick()
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithTag("audioRipple-1").assertExists()
        rule.onNodeWithTag("audioRipple-2").assertDoesNotExist()
    }

    @Test fun similarWordChipsNoSliver() {
        // 复现截图：buck/luck/sock 释义长，旧版同行挤出窄高竖条
        val ui = Ui(PALETTES[0], true)
        val words = listOf("buck", "luck", "sock", "duck", "tuck")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Column(Modifier.padding(horizontal = 20.dp)) {
                WrapChips(words, estWidthDp = { wordChipEstWidthDp(data, it) }) { w ->
                    WordChip(ui, data, holder, w) {}
                }
            }
        }
        rule.mainClock.advanceTimeBy(800)
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        words.forEach { w ->
            val b = rule.onNodeWithText(w).fetchSemanticsNode().boundsInRoot
            assertTrue("$w right ${b.right} root ${root.right}", b.right <= root.right + 1f)
        }
        // 每张卡宽都应接近整行（释义长），不存在被挤成竖条的卡：
        // 以卡内单词文本左缘与释义文本右缘估算，释义右缘不贴屏幕右缘外
        listOf("buck", "luck", "sock").forEach { w ->
            val sm = shortMeaning(data, resolveEntry(data, w))
            if (sm.isNotEmpty()) {
                val b = rule.onNodeWithText(sm).fetchSemanticsNode().boundsInRoot
                assertTrue("$w meaning width ${b.width}", b.width > 150f)
                assertTrue("$w meaning right ${b.right}", b.right <= root.right + 1f)
            }
        }
    }

    @Test fun favoriteExampleToggleExportMerge() {
        val en = "We hoped that common sense would prevail."
        assertTrue(data.toggleExampleFavorite("prevail", en, "我们希望常识能占上风。"))
        assertTrue(data.isExampleFavorite("prevail", en))
        assertEquals(1, data.favoriteExamples().size)
        // 全量导出带例句收藏；导入合并只增不减、去重
        val json = data.exportBackupJson()
        assertTrue(json.contains("favoriteExamples"))
        assertTrue(data.importBackupJson(json) != null)
        assertEquals(1, data.favoriteExamples().size)
        // 取消后旧备份再导入会并集回来（只增语义）
        assertFalse(data.toggleExampleFavorite("prevail", en, "我们希望常识能占上风。"))
        assertEquals(0, data.favoriteExamples().size)
        assertTrue(data.importBackupJson(json) != null)
        assertEquals(1, data.favoriteExamples().size)
    }

    @Test fun starConsistentAcrossScreens() {
        // 详情卡点星收藏单词+例句 -> 收藏页星实心且例句在列表；取消同步
        val e = data.words().first { it.example.isNotEmpty() }
        holder.detailStack.add(e to "full|cet4")
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("wordStar-outline", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("wordStar").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(600)
        assertTrue(data.isFavorite(e.word))
        rule.onNodeWithTag("wordStar-filled", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("exampleStar").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(600)
        assertTrue(data.isExampleFavorite(e.word, e.example))
        // 去收藏页：单词与例句都在，星实心
        holder.detailStack.clear()
        holder.screen = "wordbook"; holder.wordbookTab = "favorite"; holder.bump()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("例句收藏").performScrollTo().assertExists()
        rule.onNodeWithText(e.example).assertExists()
        rule.onNodeWithTag("favExampleStar-${e.word}-filled", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("wordStar-${e.word}-filled", useUnmergedTree = true).assertExists()
        // 收藏页取消例句星 -> 数据同步取消
        rule.onNodeWithTag("favExampleStar-${e.word}").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(600)
        assertFalse(data.isExampleFavorite(e.word, e.example))
    }

    @Test fun noUnfamiliarBookEntries() {
        holder.screen = "main"; holder.tab = "today"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("生词本").assertDoesNotExist()
        holder.screen = "wordbook"; holder.wordbookTab = "favorite"; holder.bump()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("生词本").assertDoesNotExist()
        rule.onNodeWithText("错题本").assertExists()
        rule.onAllNodesWithText("收藏").onFirst().assertExists()
        rule.onNodeWithText("自定义").assertExists()
        // 复习调度内部保留：答错仍标记生疏并排次日到期
        val e = data.words().first()
        data.markListenWrong(e)
        val p = data.peek(e.word)
        assertTrue(p?.optBoolean("unfamiliar") == true)
        assertTrue((p?.optString("next") ?: "") > todayStr())
    }

    @Test fun flameSheetAssetAndFrames() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sheet = loadFlameSheet(ctx)
        assertNotNull(sheet)
        assertEquals(FLAME_FRAME_W * FLAME_COLS, sheet!!.width)
        assertEquals(FLAME_FRAME_H * 4, sheet.height)
        assertEquals(14, flameFrameAt(99999, false)) // 动画关静止一帧
        assertTrue(flameFrameAt(0, true) in 0 until FLAME_FRAMES)
        assertTrue(flameFrameAt(83L * 40, true) in 0 until FLAME_FRAMES)
        // 分段旺盛保留
        assertTrue(flameVigor(0) < flameVigor(2))
        assertTrue(flameVigor(2) < flameVigor(6))
        assertTrue(flameVigor(6) < flameVigor(30))
    }

    @Test fun detailBottomButtonsExistFrosted() {
        // 背词详情相位：底部「✕ 不认识」+「下一个」磨砂悬浮（渲染核对见截图测试）
        holder.startDaily()
        val s = holder.session
        assertNotNull(s)
        holder.answerLearn(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("下一个").assertExists()
        rule.onAllNodesWithText("✕ 不认识").onFirst().assertExists()
        rule.onNodeWithText("朗读例句").assertExists()
    }
}
