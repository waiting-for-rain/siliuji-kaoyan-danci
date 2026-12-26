package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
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
import kotlin.math.abs

// 2026-12-26 两条：导航正常情况下居中；不允许后台播放（切后台直接打断停止）。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavAmbientTest {
    @get:Rule val rule = createComposeRule()
    private val ui = Ui(PALETTES[6], false)
    private lateinit var data: AppData
    private lateinit var holder: Holder

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx); Audio.enabled = false
        data.repo.loadAll(); data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
        AmbientQueue.items = emptyList(); AmbientQueue.playing = false; AmbientQueue.index = 0
    }

    private fun showDock(widthDp: Int = 390) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.width(widthDp.dp).height(120.dp)) {
                Dock(ui, data, holder, Modifier.fillMaxWidth())
            }
        }
        rule.mainClock.advanceTimeBy(2000)
    }

    @Test fun dockCenteredWhenNoContinueButton() {
        val rec = data.dayRec(); rec.put("newDone", 0); rec.put("reviewDone", 0)
        showDock()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val cap = rule.onNodeWithTag("dockCapsule").fetchSemanticsNode().boundsInRoot
        // 正常态：胶囊中心与屏幕中心偏差约 0（容差 2px），左右边距相等
        assertTrue("capsule center ${cap.center.x} vs root ${root.center.x}",
            abs(cap.center.x - root.center.x) <= 2f)
        assertTrue(abs(cap.left - (root.width - cap.right)) <= 2f)
        rule.onNodeWithTag("dockContinue").assertDoesNotExist()
        listOf("今日", "刷题", "听力", "词库", "我的").forEach {
            rule.onNodeWithText(it).assertExists() }
    }

    @Test fun dockYieldsAndNoOverlapWhenContinueShows() {
        val rec = data.dayRec(); rec.put("newDone", 12); rec.put("reviewDone", 40)
        showDock()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val cap = rule.onNodeWithTag("dockCapsule").fetchSemanticsNode().boundsInRoot
        val cont = rule.onNodeWithTag("dockContinue").fetchSemanticsNode().boundsInRoot
        // 圆钮出现：胶囊左让、不重叠、圆钮完整在屏内、五项标签不截断
        assertTrue("capsule right ${cap.right} cont left ${cont.left}", cap.right < cont.left)
        assertTrue(cont.right <= root.width + 1f)
        assertTrue(cap.left >= 0f)
        listOf("今日", "刷题", "听力", "词库", "我的").forEach {
            rule.onNodeWithText(it).assertExists() }
        // 两态可点：切 tab 与继续背圆钮都有点击动作
        rule.onNodeWithText("听力").performClick()
        rule.mainClock.advanceTimeBy(500)
        assertEquals("listen", holder.tab)
        rule.onNodeWithTag("circle-▶").assertHasClickAction()
    }

    @Test fun dockCenteredNarrowScreen() {
        val rec = data.dayRec(); rec.put("newDone", 0); rec.put("reviewDone", 0)
        showDock(320)
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val cap = rule.onNodeWithTag("dockCapsule").fetchSemanticsNode().boundsInRoot
        assertTrue(abs(cap.center.x - root.center.x) <= 2f)
        assertTrue(cap.left >= 0f && cap.right <= root.width + 1f)
    }

    @Test fun manifestHasNoForegroundServicePermission() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = ctx.packageManager.getPackageInfo(ctx.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS)
        val perms = info.requestedPermissions?.toList() ?: emptyList()
        assertFalse(perms.any { it.contains("FOREGROUND_SERVICE") })
        assertTrue(perms.contains("android.permission.RECORD_AUDIO"))
    }

    @Test fun interruptStopsAllAudioNotPauseResume() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        AmbientQueue.items = listOf("t1" to "Hello world, this is a test sentence.",
            "t2" to "Second item here.")
        AmbientQueue.index = 0
        ambientPlay(ctx)
        assertTrue(AmbientQueue.playing)
        // 切后台/锁屏：直接打断停止，状态回停止，不保留续播进度
        interruptAllAudio()
        assertFalse(AmbientQueue.playing)
        assertFalse(ListenAudio.playing)
        assertEquals("", ListenAudio.label)
        assertEquals(0f, ListenAudio.progress, 0.001f)
        // 重新点播放从当前条目开头播
        ambientPlay(ctx)
        assertTrue(AmbientQueue.playing)
        assertEquals(0, AmbientQueue.index)
        ambientPause()
        assertFalse(AmbientQueue.playing)
        assertFalse(ListenAudio.playing)
    }

    @Test fun chunkTextSplitsLongPassage() {
        val long = (1..30).joinToString(" ") { "This is sentence number $it for listening practice today." }
        val chunks = ListenAudio.chunkText(long)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 450 })
        assertEquals(listOf("Hello world."), ListenAudio.chunkText("Hello world."))
    }

    @Test fun correctAnswerAutoAdvancesWrongStays() {
        data.prefs.put("cet-autoplay", "off")
        val entries = data.words().take(3)
        val session = ListenSession("word", "identify", "单词听音", entries)
        holder.listen = session; holder.screen = "listenPractice"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.mainClock.advanceTimeBy(1200)
        // 答对：短暂反馈后自动下一题，不用再点按钮
        rule.onNodeWithText(entries[0].word).performClick()
        rule.mainClock.advanceTimeBy(900)
        assertEquals(1, session.idx)
        // 答错：停留讲解，不自动跳
        val wrongOpt = session.optionsFor(data, entries[1]).first { it != entries[1].word }
        rule.onNodeWithText(wrongOpt).performClick()
        rule.mainClock.advanceTimeBy(1500)
        assertEquals(1, session.idx)
        assertEquals(false, session.judged)
    }

    @Test fun ambientPageHasNoBackgroundPlaybackWording() {
        holder.screen = "listenAmbient"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("泛听磨耳朵").assertExists()
        rule.onNodeWithText("停止播放").assertExists()
        rule.onNodeWithText("停止后台播放").assertDoesNotExist()
        rule.onAllNodesWithText("后台播放", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("锁屏", substring = true).assertCountEquals(0)
    }
}
