package com.waitingforrain.cetvocab

import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

// 离线渲染真实 Compose 界面出图（Robolectric NATIVE graphics + captureToImage），
// 真实主题材质参数，非手绘示意图。输出到 workspace/screenshots-v141/
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private val outDir = File("/home/hatch/workspace/screenshots-v141").apply { mkdirs() }

    @Before fun setup() {
        System.setProperty("roborazzi.test.record", "true")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx)
        Audio.enabled = false
        data.repo.loadAll()
        data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        holder = Holder(data)
        // 模拟背了一部分：右下继续圆钮出现、继续背词文案
        val rec = data.dayRec(); rec.put("newDone", 12); rec.put("reviewDone", 40)
    }

    private fun shot(name: String) {
        // 火苗呼吸等持续动画使 waitForIdle 永不空闲：停自动时钟手动推进定格
        rule.mainClock.advanceTimeBy(2000)
        rule.onRoot().captureRoboImage(File(outDir, name))
        assertTrue(File(outDir, name).length() > 10000)
    }

    @Test fun todayLight() {
        holder.screen = "main"; holder.tab = "today"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, false) {} }
        shot("today-light.png")
    }

    @Test fun todayDark() {
        holder.screen = "main"; holder.tab = "today"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        shot("today-dark.png")
    }

    @Test fun learnDark() {
        holder.startDaily()
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        shot("learn-dark.png")
    }
}
