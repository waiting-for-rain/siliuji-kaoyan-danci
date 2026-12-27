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

// v1.46：真人音源、一屏布局、倍速不截断、选项不被压、说明小字已删。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V146Test {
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
    private fun show(dark: Boolean = true) {
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, dark) {} }
        rule.mainClock.advanceTimeBy(1500)
    }
    @Test fun tatoebaBankRealVoiceUrls() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val items = TatoebaBank.load(ctx)
        assertTrue("items=${items.size}", items.size >= 150)
        assertTrue(items.all { it.audioUrl.startsWith("https://audio.tatoeba.org/sentences/eng/") })
        assertTrue(items.all { it.en.isNotEmpty() && it.cn.isNotEmpty() && it.author.isNotEmpty() })
    }
    @Test fun speedRowAllFiveWithinScreen() {
        holder.listenKind = "sentence"; holder.listenRun++; holder.screen = "listenPractice"
        show()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("0.75x", "0.85x", "1.0x", "1.25x", "1.5x").forEach { label ->
            val b = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            assertTrue("$label right ${b.right} root ${root.right}", b.right <= root.right + 1f)
            assertTrue("$label left ${b.left}", b.left >= root.left - 1f)
        }
        // 下一题一屏常驻、选项不与它重叠
        val next = rule.onNodeWithText("下一题").fetchSemanticsNode().boundsInRoot
        assertTrue(next.bottom <= root.bottom + 1f)
        rule.onAllNodesWithTag("cnOption").fetchSemanticsNodes().forEach { n ->
            assertTrue("option bottom ${n.boundsInRoot.bottom} next top ${next.top}",
                n.boundsInRoot.bottom <= next.top + 1f)
        }
    }
    @Test fun passageOptionsNotCovered() {
        holder.listenKind = "passage"; holder.listenRun++; holder.screen = "listenPassage"
        show()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val next = rule.onNodeWithText("下一题").fetchSemanticsNode().boundsInRoot
        assertTrue(next.bottom <= root.bottom + 1f)
        rule.onAllNodesWithTag("cnOption").fetchSemanticsNodes().forEach { n ->
            assertTrue(n.boundsInRoot.bottom <= next.top + 1f)
            assertTrue(n.boundsInRoot.right <= root.right + 1f)
        }
        val speed = rule.onNodeWithText("1.5x").fetchSemanticsNode().boundsInRoot
        assertTrue(speed.right <= root.right + 1f)
    }
    @Test fun ambientOneScreenControls() {
        holder.listenRun++; holder.screen = "listenAmbient"; show()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("字幕开", "循环关", "1.5x", "60 分", "停止播放").forEach { label ->
            val b = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            assertTrue("$label in screen", b.right <= root.right + 1f && b.bottom <= root.bottom + 1f)
        }
    }
    @Test fun noExplanatorySmallTextOnListeningHome() {
        holder.screen = "main"; holder.tab = "listen"; show(false)
        rule.onAllNodesWithText("由易到难", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("听音识词 · 拼写", substring = true).assertCountEquals(0)
        rule.onNodeWithText("听力训练").assertExists()
        rule.onNodeWithText("泛听磨耳朵").assertExists()
    }
}
