package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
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

// v1.47 布局核对图：详情底部磨砂按钮（深/浅）、形近词卡无竖条、英美按钮。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V147ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private val outDir = File("/home/hatch/workspace/screenshots-v147").apply { mkdirs() }
    @Before fun setup() {
        System.setProperty("roborazzi.test.record", "true")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        data.prefs.put("cet-font-scale", "1.2")
        holder = Holder(data)
    }
    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(2000)
        rule.onRoot().captureRoboImage(File(outDir, name))
        assertTrue(name, File(outDir, name).length() > 10000)
    }
    private fun showLearnDetail(dark: Boolean) {
        holder.startDaily()
        holder.answerLearn(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, dark) {} }
    }
    @Test fun learnDetailDark() { showLearnDetail(true); shot("01-learn-detail-dark.png") }
    @Test fun learnDetailLight() { showLearnDetail(false); shot("02-learn-detail-light.png") }
    @Test fun similarChipsDark() {
        val ui = Ui(PALETTES[0], true)
        val words = listOf("buck", "luck", "sock", "duck", "tuck")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                SectionTitle(ui, "形近词")
                WrapChips(words, estWidthDp = { wordChipEstWidthDp(data, it) }) { w ->
                    WordChip(ui, data, holder, w) {}
                }
            }
        }
        shot("03-similar-chips-dark.png")
    }
    @Test fun flameDarkLight() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Column(Modifier.padding(20.dp)) {
                androidx.compose.foundation.layout.Row {
                    FlameGraphic(10, 150, 30, true)
                    FlameGraphic(3, 150, 2, false)
                }
                androidx.compose.foundation.layout.Row {
                    FlameGraphic(1, 80, 1, true)
                    FlameGraphic(0, 80, 0, false)
                }
            }
        }
        shot("05-flame.png")
    }
    @Test fun favoritesPage() {
        val e = data.words().first { it.example.isNotEmpty() }
        data.prog(e.word).put("favorite", true)
        data.toggleExampleFavorite(e.word, e.example, e.exampleCn)
        holder.screen = "wordbook"; holder.wordbookTab = "favorite"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        shot("06-favorites-dark.png")
    }
    @Test fun similarChipsLight() {
        val ui = Ui(PALETTES[0], false)
        val words = listOf("buck", "luck", "sock", "duck", "tuck")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                SectionTitle(ui, "形近词")
                WrapChips(words, estWidthDp = { wordChipEstWidthDp(data, it) }) { w ->
                    WordChip(ui, data, holder, w) {}
                }
            }
        }
        shot("04-similar-chips-light.png")
    }
}
