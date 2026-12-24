package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// 总规范自查：词书派生/范围/多模式/模糊分级/生词错题收藏/统计/设置/AI未配置/旧存档兼容。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpecTest {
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

    @Test fun derivedBooksHonestCounts() {
        val freq4 = data.bookWords(bookById("cet4-freq")!!)
        assertTrue(freq4.isNotEmpty())
        assertTrue(freq4.all { (data.repo.freq[it.word.lowercase()] ?: 0) >= 40 })
        assertTrue(freq4.zipWithNext().all { (a, b) ->
            (data.repo.freq[a.word.lowercase()] ?: 0) >= (data.repo.freq[b.word.lowercase()] ?: 0) })
        val exam4 = data.bookWords(bookById("cet4-exam")!!)
        assertTrue(exam4.all { (data.repo.freq[it.word.lowercase()] ?: 0) > 0 })
        assertEquals(4025, data.bookWords(bookById("cet4-full")!!).size)
        assertEquals(9, BOOKS.size)
        // 切换派生词书共用来源进度账
        data.prog("abandon", "cet4").put("seen", true)
        data.setBook(bookById("cet4-freq")!!)
        assertEquals("cet4", data.effProgKey())
        assertTrue(data.peek("abandon")!!.optBoolean("seen"))
    }

    @Test fun customBookLocalAndProgress() {
        val e = data.words().first { it.word == "abandon" }
        assertTrue(data.addCustomWord(e)); assertFalse(data.addCustomWord(e))
        data.setBook(bookById("custom")!!)
        assertEquals(1, data.words().size); assertEquals("custom", data.effProgKey())
        data.removeCustomWords(setOf("abandon"))
        assertEquals(0, data.words().size)
    }

    @Test fun fuzzyJudgmentIntervalAndRepeats() {
        holder.startDaily()
        val item = holder.session!!.current!!
        holder.answerFuzzy()
        val p = data.peek(item.w.word)!!
        assertEquals("fuzzy", holder.session!!.verdict)
        assertTrue(p.optBoolean("unfamiliar"))
        assertEquals(0, p.optInt("wrong"))
        assertEquals(addDays(todayStr(), 1), p.optString("next"))
        assertTrue(holder.session!!.map[item.w.word]!!.repeatRounds.isNotEmpty())
        // 详情改判不认识再改回模糊
        holder.toggleUnknownInDetail()
        assertEquals("unknown", holder.session!!.verdict)
        holder.toggleUnknownInDetail()
        assertEquals("fuzzy", holder.session!!.verdict)
        assertEquals(0, data.peek(item.w.word)!!.optInt("wrong"))
    }

    @Test fun reviewIntensityFactors() {
        assertEquals(7, data.intervalDays(7)) // 标准档保持 1/2/4/7/15/30
        data.prefs.put("cet-review-intensity", "intensive")
        assertEquals(5, data.intervalDays(7))
        data.prefs.put("cet-review-intensity", "gentle")
        assertEquals(11, data.intervalDays(7))
    }

    @Test fun scopeOnlyUnfamiliarAndDue() {
        data.prog("abandon").put("seen", true).put("unfamiliar", true)
            .put("stage", 1).put("next", todayStr())
        data.prefs.put("cet-scope", "unfamiliar")
        assertTrue(holder.startDaily())
        assertTrue(holder.session!!.list.all {
            data.peek(it.w.word)?.optBoolean("unfamiliar") == true })
        data.prefs.put("cet-scope", "due")
        assertTrue(holder.startDaily())
        assertTrue(holder.session!!.list.all { it.kind != "new" })
    }

    @Test fun wordbookBatchClearExportFavoriteNote() {
        listOf("abandon", "ability").forEach {
            data.prog(it).put("seen", true).put("unfamiliar", true).put("wrong", 2) }
        data.prog("abandon").put("favorite", true).put("note", "a-ban-don")
        assertEquals(2, data.wordbookEntries("unfamiliar").size)
        assertEquals(2, data.wordbookEntries("wrong").size)
        assertEquals(1, data.wordbookEntries("favorite").size)
        val text = exportText("生词本", data.wordbookEntries("unfamiliar"), data)
        assertTrue(text.contains("abandon") && text.contains("笔记：a-ban-don"))
        holder.wordbookTab = "unfamiliar"
        holder.removeFromWordbook(setOf("abandon"))
        assertEquals(1, data.wordbookEntries("unfamiliar").size)
        holder.clearWordbook()
        assertEquals(0, data.wordbookEntries("unfamiliar").size)
        assertTrue(data.peek("ability")!!.optBoolean("seen")) // 清名单不删进度
    }

    @Test fun importParse() {
        val words = parseImportWords("我的四六级 · 生词本（2 词）\n1. abandon  /ə/\n2. ability\nabandon")
        assertTrue(words.containsAll(listOf("abandon", "ability")))
        assertEquals(words.size, words.distinct().size)
    }

    @Test fun oldStateCompatNewFields() {
        val old = JSONObject("""{"level":"cet4","bankId":"cet4-core","theme":"auto",
            "targets":{"newWords":35,"review":105},
            "progress":{"cet4":{"abandon":{"stage":2,"next":"2026-12-25","wrong":1,
            "seen":true,"lastDone":"2026-12-23","unfamiliar":true}}},"days":{}}""")
        data.state = old; data.prefs = JSONObject(); data.normalize()
        assertEquals(2, data.peek("abandon")!!.optInt("stage"))
        assertFalse(data.isFavorite("abandon")); assertEquals("", data.noteOf("abandon"))
        assertEquals(0, data.customEntries().size)
        assertEquals("cet4-core", data.currentBook().id)
        assertEquals(35, data.targetsNew()); assertEquals(105, data.targetsReview())
    }

    @Test fun doubaoUnconfiguredHonestAndParse() {
        assertFalse(Doubao.configured(data))
        assertTrue(Doubao.ask(data, "hi").contains("尚未配置"))
        val body = JSONObject(Doubao.buildBody("m1", "hello"))
        assertEquals("m1", body.optString("model"))
        assertEquals("答案", Doubao.parse(
            """{"choices":[{"message":{"content":"答案"}}]}"""))
        assertNull(Doubao.parse("not json")); assertNull(Doubao.parse(null))
    }

    @Test fun statsAndReminderCalc() {
        val rec = data.dayRec(); rec.put("newDone", 10); rec.put("reviewDone", 20)
        data.dayObj(todayStr()).put("quizTotal", 10).put("quizCorrect", 8)
        val s = data.stats()
        assertEquals(10, s.todayNew); assertEquals(80, s.accuracy)
        val now = java.util.Calendar.getInstance().apply {
            set(2026, 11, 24, 21, 0, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
        val next = Reminder.nextTriggerMs("20:00", now)
        assertTrue(next > now && next - now <= 24 * 3600_000L)
    }

    @Test fun booksScreenClicks() {
        holder.screen = "main"; holder.tab = "bank"
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("词书选择").assertIsDisplayed()
        rule.onNodeWithText("只背不熟").performScrollTo().performClick()
        assertEquals("unfamiliar", data.scopePref())
        rule.onNodeWithText("四级高频").performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithText("背这本词书")[0].performScrollTo().performClick()
        assertTrue(data.currentBook().id != "cet4-core")
    }

    @Test fun learnModesAndFuzzyButtonsClick() {
        data.prefs.put("cet-learn-mode", "listen")
        holder.startDaily()
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("听音辨词").assertIsDisplayed()
        rule.onNodeWithText("显示单词").performScrollTo().performClick()
        rule.onNodeWithText("模糊").performClick()
        assertEquals("fuzzy", holder.session!!.verdict)
        rule.onNodeWithText("下一个").performClick()
    }

    @Test fun dictationModeClick() {
        data.prefs.put("cet-learn-mode", "dictation")
        holder.startDaily()
        val word = holder.session!!.current!!.w.word
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("默写自测").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput(word)
        rule.onNodeWithText("检查拼写").performScrollTo().performClick()
        assertEquals("known", holder.session!!.verdict)
    }

    @Test fun wordbookAndStatsScreensClick() {
        data.prog("abandon").put("seen", true).put("unfamiliar", true).put("wrong", 3)
        holder.screen = "wordbook"; holder.wordbookTab = "unfamiliar"
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onAllNodesWithText("生词本")[0].assertIsDisplayed()
        rule.onNodeWithText("批量移除").performClick()
        rule.onNodeWithText("abandon").performClick()
        rule.onNodeWithText("移除所选（1）").performClick()
        assertEquals(0, data.wordbookEntries("unfamiliar").size)
        holder.screen = "stats"; holder.bump()
        rule.onNodeWithText("数据看板").assertIsDisplayed()
        rule.onNodeWithText("艾宾浩斯阶段分布").performScrollTo().assertIsDisplayed()
    }

    @Test fun settingsSpecClicks() {
        holder.screen = "settings"
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("跟随系统").performScrollTo().performClick()
        assertEquals("auto", data.themeMode())
        rule.onNodeWithText("特大").performScrollTo().performClick()
        assertEquals(1.2f, data.fontScale(), 0.01f)
        rule.onNodeWithText("慢速").performScrollTo().performClick()
        assertEquals(0.75f, data.speechRate(), 0.01f)
        rule.onNodeWithText("AI 助手（豆包）").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("当前状态：未配置").performScrollTo().assertIsDisplayed()
    }

    @Test fun detailFavoriteNoteAiClicks() {
        val entry = data.words().first { it.word == "abandon" }
        data.antCache.put("abandon", org.json.JSONArray())
        holder.detailStack.add(entry to "full|cet4")
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("收藏").performScrollTo().performClick()
        assertTrue(data.isFavorite("abandon"))
        rule.onNodeWithText("易混辨析").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("词根词缀").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("AI 助手").performScrollTo().performClick()
        rule.onNodeWithText("释义补充").performClick()
        rule.onNodeWithText("尚未配置豆包：请在「设置 · AI 助手」填写自己的 API 密钥与模型/接入点 ID 后再用。")
            .assertIsDisplayed()
    }
}
