package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// 听力训练自查：入口/四板块/答错入生词+复习队列/统计/篇章素材标注/设置开关/泛听控件。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ListeningTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
        data.words().take(40).forEachIndexed { i, w ->
            val p = data.prog(w.word)
            p.put("seen", true).put("stage", 1).put("next", todayStr())
            if (i % 4 == 0) p.put("unfamiliar", true)
        }
    }
    private fun show(dark: Boolean = false) {
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, dark) {} }
        rule.mainClock.advanceTimeBy(1500)
    }

    @Test fun homeCardAndDockTabEnterListening() {
        holder.screen = "main"; holder.tab = "today"; show()
        rule.onNodeWithText("🎧 听力训练").assertExists().performClick()
        rule.mainClock.advanceTimeBy(800)
        assertEquals("listen", holder.tab)
        rule.onNodeWithText("今日听力目标").assertExists()
        rule.onNodeWithText("单词听音").assertExists()
        rule.onNodeWithText("篇章练习").assertExists()
    }

    @Test fun wordIdentifyWrongGoesToUnfamiliarAndReviewQueue() {
        holder.startListening("word", "identify", "book", true)
        val entry = holder.listen!!.current!!
        show()
        val wrongOpt = holder.listen!!.optionsFor(data, entry).first { it != entry.word }
        rule.onNodeWithText(wrongOpt).performClick()
        rule.mainClock.advanceTimeBy(500)
        val p = data.peek(entry.word)!!
        assertTrue(p.optBoolean("unfamiliar"))
        assertEquals(0, p.optInt("stage"))
        assertEquals(addDays(todayStr(), data.intervalDays(1)), p.optString("next"))
        assertTrue(entry.word in data.listenWrongWords())
        rule.onNodeWithText("答错了，已加入生词本并排进复习队列").assertExists()
    }

    @Test fun spellCaseInsensitiveAndHint() {
        holder.startListening("word", "spell", "book", false)
        val entry = holder.listen!!.current!!
        show()
        rule.onNodeWithText("首字母提示").performClick()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("首字母提示：${entry.word.first()}…").assertExists()
        rule.onNode(hasSetTextAction()).performTextInput(entry.word.uppercase())
        rule.onNodeWithText("提交").performClick()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(true, holder.listen!!.judged)
        assertEquals(1, holder.listen!!.correct)
    }

    @Test fun sentenceBlindRevealAndJudge() {
        holder.startListening("sentence", "blind", "book", false)
        show()
        rule.onNodeWithText("显示原文与翻译").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("没听懂").performClick()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(false, holder.listen!!.judged)
        assertTrue(holder.listen!!.wrongWords.isNotEmpty())
    }

    @Test fun passageMaterialHonestAndSubmitStats() {
        val passages = data.makePassages("short")
        assertTrue(passages.isNotEmpty())
        assertTrue(passages.all { it.sourceNote.contains("非四六级真题") })
        assertTrue(passages.all { it.questions.size == 3 })
        holder.passage = PassageSession(passages[0])
        holder.screen = "listenPassage"; show()
        rule.onNodeWithText(passages[0].title).assertExists()
        rule.onAllNodesWithText(passages[0].questions[0].answer).onFirst().performClick()
        rule.mainClock.advanceTimeBy(300)
        passages[0].questions.forEachIndexed { qi, q ->
            holder.passage!!.answers[qi] = q.answer }
        holder.bump(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("提交答案").assertExists()
        submitPassage(data, holder)
        rule.mainClock.advanceTimeBy(500)
        assertTrue(holder.passage!!.submitted)
        assertEquals(3, data.listenStatsToday().total)
        assertEquals(3, data.listenStatsToday().correct)
    }

    @Test fun examModeHidesQuestions() {
        data.prefs.put("cet-listen-preview-q", "off")
        val p = data.makePassages("passage")[0]
        holder.passage = PassageSession(p)
        holder.screen = "listenPassage"; show()
        rule.onNodeWithText("考试模式：题干已隐藏，先听完整篇再答题（设置里可改）。").assertExists()
        rule.onNodeWithText("听完了，显示题干").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("1. ${p.questions[0].stem}").assertExists()
    }

    @Test fun ambientControlsAndTimer() {
        holder.screen = "listenAmbient"; show(true)
        rule.onNodeWithText("泛听磨耳朵").assertExists()
        rule.onNodeWithText("例句合集").performClick()
        rule.onNodeWithText("30 分").performClick()
        rule.mainClock.advanceTimeBy(300)
        assertEquals(30, AmbientQueue.timerMin)
        rule.onNodeWithText("字幕开").performClick()
        assertFalse(AmbientQueue.subtitleOn)
    }

    @Test fun settingsSwitchesAndStatsRecord() {
        holder.screen = "settings"; show()
        rule.onNodeWithText("听力陌生词自动入生词本").assertExists()
        // 开关关后答错只记听力错题、不动生词
        data.prefs.put("cet-listen-auto-unknown", "off")
        val e = data.words().first { data.peek(it.word)?.optBoolean("unfamiliar") != true }
        assertFalse(data.markListenWrong(e))
        assertTrue(data.peek(e.word)?.optBoolean("unfamiliar") != true)
        assertTrue(e.word in data.listenWrongWords())
        data.recordListening("word", "单词听音", 600, 20, 15, 20, listOf(e.word))
        val st = data.listenStatsToday()
        assertEquals(10, st.minutes); assertEquals(20, st.total); assertEquals(75, st.accuracy)
        assertTrue(data.listenHistory().isNotEmpty())
    }

    @Test fun learnCardHasNoFlipEntry() {
        // 用户指令：翻面查看释义功能去掉（翻面后文字镜像），回扇贝自评+提示
        data.prefs.put("cet-learn-mode", "card")
        holder.startDaily(); show()
        rule.onNodeWithText("翻面看释义").assertDoesNotExist()
        rule.onNodeWithText("翻回正面").assertDoesNotExist()
        rule.onNodeWithText("✕ 不认识").assertExists()
        rule.onNodeWithText("✓ 认识").assertExists()
        rule.onNodeWithText("加入生词本").assertExists()
    }

    @Test fun reviewPageNoAiEntry() {
        holder.startListening("word", "identify", "book", false)
        holder.finishListening()
        show()
        rule.onNodeWithText("听力复盘").assertExists()
        rule.onNodeWithText("AI 助手（豆包）").assertDoesNotExist()
        rule.onNodeWithText("拆解听不懂的句子").assertDoesNotExist()
        rule.onNodeWithText("生成并朗读").assertDoesNotExist()
    }
}
