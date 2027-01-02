package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.hasTextExactly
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

// 交付前自检（用户 2026-12-23 定为长期规则）：逐页逐按钮实际点击并断言状态变化。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SelfCheckTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private var darkToggles = 0

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx)
        Audio.enabled = false
        data.repo.loadAll()
        data.normalize()
        data.prefs.put("lastBankCheck", todayStr()) // 跳过联网查词库
        val art = JSONObject().put("title", "Test Article")
            .put("paragraphs", JSONArray(listOf("We abandon nothing today.")))
            .put("words", JSONArray(listOf("abandon")))
            .put("translation", "我们今天不放弃任何东西。")
        data.prefs.put("cet-article-cache",
            JSONObject().put("date", todayStr()).put("article", art).toString())
        // 预填反义词缓存，详情页不联网（避免异步加载与测试布局相撞）
        data.words().forEach { data.antCache.put(it.word.lowercase(), JSONArray()) }
        holder = Holder(data)
        darkToggles = 0
    }

    private fun setApp() {
        rule.setContent {
            val v = holder.version // 与 MainActivity 一致：读 version 触发重组
            if (v >= 0) AppRoot(data, holder, false) { darkToggles++ }
        }
        rule.waitForIdle()
    }
    private fun clickText(text: String, index: Int = 0) {
        val nodes = rule.onAllNodesWithText(text)
        try { nodes[index].performScrollTo() } catch (e: AssertionError) { /* 无滚动父级时直接点 */ }
        nodes[index].performClick()
        rule.waitForIdle()
    }
    private fun assertState(desc: String, cond: Boolean) =
        rule.runOnIdle { assertTrue(desc, cond) }

    @Test fun todayPageButtons() {
        setApp()
        // 顶栏：六级切换、深浅色、打卡胶囊
        clickText("六级")
        assertState("切换六级", data.currentBank().level == "cet6")
        clickText("四级")
        assertState("切回四级", data.currentBank().level == "cet4")
        rule.onNodeWithTag("circle-☾").performClick(); rule.waitForIdle()
        assertState("深浅色切换回调", darkToggles == 1)
        clickText("打卡 0 天")
        assertState("进火苗等级", holder.screen == "flameLevels")
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        assertState("火苗页返回我的", holder.screen == "main" && holder.tab == "me")
        clickText("今日")
        assertState("底栏回今日", holder.tab == "today")
        // 去刷题
        clickText("去刷题")
        assertState("去刷题切页", holder.tab == "quiz")
        clickText("今日")
        // 搜索入口
        clickText("查单词")
        assertState("进搜索", holder.screen == "search")
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        assertState("搜索返回今日", holder.screen == "main" && holder.tab == "today")
    }

    @Test fun learnFlowButtons() {
        setApp()
        clickText("开始背词")
        assertState("进背词", holder.screen == "learn" && holder.session?.current != null)
        val s = holder.session!!
        // 提示卡点击（点提示文案）
        rule.onNodeWithTag("learnCard").performClick(); rule.waitForIdle()
        assertState("提示一级", s.hintLevel == 1 && s.hintUsed)
        // 发音钮不误触提示
        clickText("美式")
        assertState("发音不加提示", s.hintLevel == 1)
        // 用过提示点认识 -> 按不认识进详情
        clickText("✓ 认识")
        assertState("提示后认识按不认识", s.phase == "detail" && s.verdict == "unknown")
        // 详情小不认识改判取消 -> 恢复认识
        clickText("✕ 不认识")
        assertState("改判取消恢复认识", s.verdict == "known")
        clickText("✕ 不认识")
        assertState("再改判不认识", s.verdict == "unknown")
        // 下一个
        val prevWord = s.current!!.w.word
        clickText("下一个")
        assertState("下一个推进", holder.screen in listOf("learn", "summary", "learnDone") &&
            (holder.screen != "learn" || s.current!!.w.word != prevWord || s.phase == "self"))
        // 退出确认：取消
        if (holder.screen == "learn") {
            rule.onNodeWithTag("circle-✕").performClick(); rule.waitForIdle()
            assertState("退出确认弹出", holder.exitConfirm == "learn")
            clickText("取消")
            assertState("取消退出留在背词", holder.exitConfirm == null && holder.screen == "learn")
            rule.onNodeWithTag("circle-✕").performClick(); rule.waitForIdle()
            clickText("退出")
            assertState("确认退出回今日", holder.screen == "main" && holder.tab == "today")
        }
    }

    @Test fun learnUnknownAndEasy() {
        setApp()
        clickText("开始背词")
        val s = holder.session!!
        clickText("✕ 不认识")
        assertState("不认识进详情", s.phase == "detail" && s.verdict == "unknown")
        clickText("下一个")
        if (holder.screen == "learn" && s.phase == "self") {
            clickText("太简单，已掌握")
            assertState("太简单进详情", s.phase == "detail" && s.verdict == "easy")
            clickText("下一个")
        }
    }

    @Test fun quizFlowButtons() {
        setApp()
        clickText("刷题")
        assertState("刷题页", holder.tab == "quiz")
        clickText("整个词库")
        assertState("范围整个词库", holder.quizScope == "all")
        clickText("看中选英")
        assertState("题型看中选英", holder.quizType == "cn2en")
        clickText("看英选中")
        clickText("20 题")
        assertState("题量20", holder.quizSize == 20)
        clickText("10 题")
        clickText("开始刷题")
        assertState("进刷题", holder.screen == "quizRun" && holder.quiz != null)
        val q = holder.quiz!!
        val answer = q.qs[q.idx].answer
        clickText(answer)
        assertState("选项已选", q.qs[q.idx].picked == answer)
        clickText("查看单词详情")
        assertState("详情叠页打开", holder.detailStack.isNotEmpty())
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        assertState("详情叠页关闭", holder.detailStack.isEmpty())
        clickText("下一题")
        assertState("下一题推进", q.idx == 1)
        rule.onNodeWithTag("circle-✕").performClick(); rule.waitForIdle()
        assertState("刷题退出确认", holder.exitConfirm == "quiz")
        clickText("取消")
        assertState("取消留在刷题", holder.screen == "quizRun")
    }

    @Test fun bankFlowButtons() {
        setApp()
        clickText("词库")
        assertState("词库页", holder.tab == "bank")
        // 内层「背这个词库」只切换、不进列表（嵌套按钮子优先）
        rule.onAllNodes(hasTextExactly("背这本词书"))[0].performScrollTo().performClick()
        rule.waitForIdle()
        assertState("切换词库不进列表", holder.screen == "main" &&
            data.currentBank().id == "cet6-core")
        rule.mainClock.advanceTimeBy(3000)
        rule.onAllNodes(hasTextExactly("背这本词书"))[0].performScrollTo().performClick()
        rule.waitForIdle()
        assertState("切回四级精选", data.currentBank().id == "cet4-core")
        // 点卡片进列表
        clickText("四级核心")
        assertState("进词表", holder.screen == "bankList")
        clickText("未学")
        assertState("筛选未学", holder.bankFilter == "未学")
        clickText("全部")
        val firstWord = data.words().first().word
        clickText(firstWord, 0)
        assertState("点词开详情", holder.detailStack.isNotEmpty())
        rule.onAllNodesWithTag("circle-‹").let { it[it.fetchSemanticsNodes().size - 1] }
            .performClick(); rule.waitForIdle()
        assertState("详情关闭", holder.detailStack.isEmpty())
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        assertState("词表返回词库页", holder.screen == "main" && holder.tab == "bank")
    }

    @Test fun meAndSettingsButtons() {
        setApp()
        clickText("我的")
        assertState("我的页", holder.tab == "me")
        clickText("调整")
        // 目标滚轮保存（先多滚一点，让按钮避开居中底栏胶囊再点，如真机操作）
        rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }; rule.waitForIdle()
        clickText("保存目标")
        assertState("目标已保存", data.targetsNew() in 5..100)
        rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }; rule.waitForIdle()
        clickText("设置")
        assertState("进设置", holder.screen == "settings")
        val switches = rule.onAllNodesWithTag("switch-pill")
        try { switches[0].performScrollTo() } catch (e: AssertionError) {}; switches[0].performClick(); rule.waitForIdle()
        assertState("震动开关切换", data.prefs.optString("cet-haptics") == "off")
        try { switches[1].performScrollTo() } catch (e: AssertionError) {}; switches[1].performClick(); rule.waitForIdle()
        assertState("跳过开屏开关", data.prefs.optString("cet-skip-splash") == "on")
        clickText("无界玻璃")
        assertState("主题切换", data.prefs.optString("cet-palette") == "wujie")
        clickText("关于本应用")
        assertState("进关于页", holder.screen == "legal")
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        assertState("关于返回设置", holder.screen == "settings")
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        assertState("设置返回我的", holder.screen == "main" && holder.tab == "me")
    }

    @Test fun searchFlow() {
        setApp()
        clickText("查单词")
        rule.onNode(hasSetTextAction()).performTextInput("abandon")
        rule.waitForIdle()
        // 等联想结果（IO 线程查词典）
        // 输入框里也有 abandon，等结果计数出现才算联想加载完
        rule.waitUntil(timeoutMillis = 30000) {
            rule.onAllNodesWithText("个结果", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        // 输入框里也有 abandon 文本，结果行是最后一个
        val abandonNodes = rule.onAllNodesWithText("abandon")
        // 输入框光标闪烁是无限动画，关自动推进时钟手动点选，避免测试强制布局相撞
        abandonNodes[abandonNodes.fetchSemanticsNodes().size - 1].performClick()
        rule.waitUntil(timeoutMillis = 10000) { holder.detailStack.isNotEmpty() }
assertState("搜索结果开详情", holder.detailStack.isNotEmpty())
        rule.onAllNodesWithTag("circle-‹").let { it[it.fetchSemanticsNodes().size - 1] }
            .performClick(); rule.waitForIdle()
        assertState("详情关闭回搜索", holder.detailStack.isEmpty() && holder.screen == "search")
    }

    @Test fun sheetsAndPopups() {
        // 迁移弹窗（v1.34 点不动的直接挡页者）
        holder.recoveryMsg = "已迁移旧进度：已学 738 词 · 生疏 50 词"
        setApp()
        clickText("知道了")
        assertState("恢复弹窗知道了关闭", holder.recoveryMsg == null)
        // 火苗弹窗
        holder.flamePopup = true; holder.bump(); rule.waitForIdle()
        clickText("继续前行")
        assertState("火苗弹窗关闭", !holder.flamePopup)
        // 短文点词小窗
        holder.articleWord = "abandon"; holder.bump(); rule.waitForIdle()
        clickText("关闭")
        assertState("短文小窗关闭", holder.articleWord == null)
        // 退出确认双钮
        holder.exitConfirm = "learn"; holder.bump(); rule.waitForIdle()
        clickText("取消")
        assertState("退出确认取消", holder.exitConfirm == null)
    }

    @Test fun splashClickAndAuto() {
        var done = 0
        rule.setContent { Splash { done++ } }
        rule.onNodeWithText("人").performClick()
        rule.runOnIdle { assertTrue("开屏点击跳过", done >= 1) }
    }

    @Test fun dockAllTabs() {
        setApp()
        for ((label, tab) in listOf("刷题" to "quiz", "词库" to "bank",
            "我的" to "me", "今日" to "today")) {
            clickText(label)
            assertState("底栏切到$label", holder.tab == tab)
        }
    }
}

