package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

// 听力训练预览图：真实 Compose 离线渲染（先出图不打版）
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ListeningScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private val outDir = File("/home/hatch/workspace/screenshots-listening").apply { mkdirs() }

    @Before fun setup() {
        System.setProperty("roborazzi.test.record", "true")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
        val rec = data.dayRec(); rec.put("newDone", 12); rec.put("reviewDone", 40)
        data.words().take(60).forEachIndexed { i, w ->
            val p = data.prog(w.word)
            p.put("seen", true).put("stage", i % 7).put("next", todayStr())
            if (i % 3 == 0) p.put("unfamiliar", true).put("wrong", 2)
        }
        data.recordListening("word", "单词听音 · identify", 480, 16, 13, 16, listOf("abandon"))
        data.recordListening("passage", "短对话练习 1", 300, 3, 2, 1, emptyList())
    }
    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(2000)
        rule.onRoot().captureRoboImage(File(outDir, name))
        assertTrue(name, File(outDir, name).length() > 10000)
    }
    private fun show(dark: Boolean) {
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, dark) {} }
    }

    @Test fun homeLight() { holder.screen = "main"; holder.tab = "listen"; show(false); shot("01-listen-home-light.png") }
    @Test fun homeDark() { holder.screen = "main"; holder.tab = "listen"; show(true); shot("02-listen-home-dark.png") }
    @Test fun practice() {
        holder.startListening("word", "identify", "book", true); show(false)
        shot("03-listen-practice.png") }
    @Test fun passage() {
        holder.passage = PassageSession(data.makePassages("short")[0])
        holder.screen = "listenPassage"; show(false); shot("04-listen-passage.png") }
    @Test fun review() {
        holder.passage = PassageSession(data.makePassages("short")[0]).apply {
            submitted = true; revealedText = true
            passage.questions.forEachIndexed { i, q -> answers[i] = q.answer } }
        holder.screen = "listenReview"; show(false); shot("05-listen-review.png") }
    @Test fun ambient() { holder.screen = "listenAmbient"; show(true); shot("06-listen-ambient-dark.png") }
    // 导航两态截图前清掉示例听力历史：历史行正确率徽标（67%）会从半透明
    // 胶囊后透出、酷似圆钮露边，干扰对导航本身的目视确认；真实圆钮由
    // dockContinue 节点断言把关（正常态不存在、出现态不与胶囊重叠）。
    private fun clearHistoryForNavShot() {
        val hist = data.listenRoot().getJSONArray("history")
        while (hist.length() > 0) hist.remove(0)
    }
    private fun assertDockState(continueVisible: Boolean) {
        rule.mainClock.advanceTimeBy(2000)
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val cap = rule.onNodeWithTag("dockCapsule").fetchSemanticsNode().boundsInRoot
        if (continueVisible) {
            rule.onNodeWithTag("dockContinue").assertExists()
            val cont = rule.onNodeWithTag("dockContinue").fetchSemanticsNode().boundsInRoot
            assertTrue("capsule right ${cap.right} cont left ${cont.left}", cap.right < cont.left)
            assertTrue(cont.right <= root.width + 1f)
        } else {
            rule.onNodeWithTag("dockContinue").assertDoesNotExist()
            assertTrue("capsule center ${cap.center.x} vs root ${root.center.x}",
                kotlin.math.abs(cap.center.x - root.center.x) <= 2f)
            assertTrue(kotlin.math.abs(cap.left - (root.width - cap.right)) <= 2f)
        }
    }
    // 2026-12-26 导航居中：正常态（无继续背圆钮）胶囊居中
    @Test fun navCentered() {
        val rec = data.dayRec(); rec.put("newDone", 0); rec.put("reviewDone", 0)
        clearHistoryForNavShot()
        holder.screen = "main"; holder.tab = "listen"; show(false)
        assertDockState(false); shot("09-nav-centered.png") }
    // 继续背圆钮出现态：胶囊左让、圆钮贴右不重叠
    @Test fun navContinue() {
        clearHistoryForNavShot()
        holder.screen = "main"; holder.tab = "listen"; show(false)
        assertDockState(true); shot("10-nav-continue.png") }
}
