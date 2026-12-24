package com.waitingforrain.cetvocab

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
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

// 总规范预览图：真实 Compose 离线渲染到 workspace/screenshots-spec1/（先出图不打版）
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpecScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private val outDir = File("/home/hatch/workspace/screenshots-spec1").apply { mkdirs() }

    @Before fun setup() {
        System.setProperty("roborazzi.test.record", "true")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
        val rec = data.dayRec(); rec.put("newDone", 12); rec.put("reviewDone", 40)
            .put("quizTotal", 20).put("quizCorrect", 16)
        val days = data.state.getJSONObject("days")
        for (off in 1..11) days.put(todayStr(-off),
            JSONObject().put("newDone", 35).put("reviewDone", 105)
                .put("quizTotal", 20).put("quizCorrect", 16))
        // 样本进度：生疏/错题/收藏/到期
        data.words().take(60).forEachIndexed { i, w ->
            val p = data.prog(w.word)
            p.put("seen", true).put("stage", i % 7).put("seenCount", 3)
                .put("correctCount", 2).put("firstSeen", todayStr(-5))
            if (i % 3 == 0) p.put("unfamiliar", true).put("wrong", 2)
            if (i % 5 == 0) p.put("favorite", true)
            if (i % 2 == 0) p.put("next", todayStr()) else p.put("next", addDays(todayStr(), 3))
        }
        data.prog("abandon").put("note", "a-ban-don 三段记")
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

    @Test fun todayLight() { holder.screen = "main"; holder.tab = "today"; show(false); shot("01-today-light.png") }
    @Test fun todayDark() { holder.screen = "main"; holder.tab = "today"; show(true); shot("02-today-dark.png") }
    @Test fun books() { holder.screen = "main"; holder.tab = "bank"; show(false); shot("03-books.png") }
    @Test fun learnCard() {
        data.prefs.put("cet-learn-mode", "card"); holder.startDaily(); show(false); shot("04-learn-card.png") }
    @Test fun learnListen() {
        data.prefs.put("cet-learn-mode", "listen"); holder.startDaily(); show(true); shot("05-learn-listen-dark.png") }
    @Test fun learnDictation() {
        data.prefs.put("cet-learn-mode", "dictation"); holder.startDaily(); show(false); shot("06-learn-dictation.png") }
    @Test fun detail() {
        val e = data.words().first { it.word == "abandon" }
        data.antCache.put("abandon", org.json.JSONArray())
        holder.detailStack.add(e to "full|cet4"); show(false); shot("07-detail.png") }
    @Test fun stats() { holder.screen = "stats"; show(false); shot("08-stats.png") }
    @Test fun settings() { holder.screen = "settings"; show(true); shot("09-settings-dark.png") }
    @Test fun wordbook() {
        holder.screen = "wordbook"; holder.wordbookTab = "unfamiliar"; show(false); shot("10-wordbook.png") }
    @Test fun reviewList() { holder.screen = "reviewList"; show(false); shot("11-review-list.png") }
}
