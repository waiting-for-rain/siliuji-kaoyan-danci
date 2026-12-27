package com.waitingforrain.cetvocab

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

// v1.46 全 app 大字体布局审计图：411x891dp、字体 1.2 倍逐页渲染。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V146ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private val outDir = File("/home/hatch/workspace/screenshots-v146").apply { mkdirs() }
    @Before fun setup() {
        System.setProperty("roborazzi.test.record", "true")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        data.prefs.put("cet-font-scale", "1.2")
        holder = Holder(data)
        val rec = data.dayRec(); rec.put("newDone", 12); rec.put("reviewDone", 40)
            .put("quizTotal", 20).put("quizCorrect", 16)
        data.words().take(60).forEachIndexed { i, w ->
            val p = data.prog(w.word)
            p.put("seen", true).put("stage", i % 7).put("next", todayStr())
            if (i % 3 == 0) p.put("unfamiliar", true).put("wrong", 2)
            if (i % 5 == 0) p.put("favorite", true)
        }
        data.recordListening("word", "单词听音", 480, 16, 13, 16, listOf("abandon"))
    }
    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(2000)
        rule.onRoot().captureRoboImage(File(outDir, name))
        assertTrue(name, File(outDir, name).length() > 10000)
    }
    private fun show(dark: Boolean = false) {
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, dark) {} }
    }
    @Test fun today() { holder.screen = "main"; holder.tab = "today"; show(); shot("01-today-large.png") }
    @Test fun quiz() { holder.screen = "main"; holder.tab = "quiz"; show(); shot("02-quiz-large.png") }
    @Test fun listenHome() { holder.screen = "main"; holder.tab = "listen"; show(); shot("03-listen-home-large.png") }
    @Test fun bank() { holder.screen = "main"; holder.tab = "bank"; show(); shot("04-bank-large.png") }
    @Test fun me() { holder.screen = "main"; holder.tab = "me"; show(); shot("05-me-large.png") }
    @Test fun sentence() {
        holder.listenKind = "sentence"; holder.listenRun++; holder.screen = "listenPractice"
        show(true); shot("06-sentence-large-dark.png") }
    @Test fun passage() {
        holder.listenKind = "passage"; holder.listenRun++; holder.screen = "listenPassage"
        show(true); shot("07-passage-large-dark.png") }
    @Test fun ambient() {
        holder.listenRun++; holder.screen = "listenAmbient"; show(true); shot("08-ambient-large-dark.png") }
    @Test fun wordListen() {
        holder.startListening("word", "identify", "book", true); show(); shot("09-word-listen-large.png") }
    @Test fun settings() { holder.screen = "settings"; show(true); shot("10-settings-large-dark.png") }
    @Test fun search() { holder.screen = "search"; show(); shot("11-search-large.png") }
    @Test fun detail() {
        val e = data.words().first { it.word == "abandon" }
        data.antCache.put("abandon", org.json.JSONArray())
        holder.detailStack.add(e to "full|cet4"); show(); shot("12-detail-large.png") }
    @Test fun wordbook() {
        holder.screen = "wordbook"; holder.wordbookTab = "unfamiliar"; show(); shot("13-wordbook-large.png") }
    @Test fun stats() { holder.screen = "stats"; show(); shot("14-stats-large.png") }
}
