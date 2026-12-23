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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 离线渲染真实 Compose 界面出图（Robolectric NATIVE graphics + captureToImage），
// 真实主题材质参数，非手绘示意图。输出到 workspace/screenshots-v142-preview/
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder
    private val outDir = File("/home/hatch/workspace/screenshots-v142-preview").apply { mkdirs() }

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
        // 样本连续打卡 12 天：顶栏火苗胶囊呈旺盛态
        val days = data.state.getJSONObject("days")
        for (off in 1..11) days.put(todayStr(-off),
            org.json.JSONObject().put("newDone", 35).put("reviewDone", 105))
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

    @Test fun flameCloseup() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier
                    .background(androidx.compose.ui.graphics.Color(0xFF0A0A0E))
                    .padding(24.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom) {
                    listOf(0, 2, 5, 12, 60).forEach { d ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FlameGraphic(flameLevel(d), 72, d, true)
                            Text("${d}天", color = androidx.compose.ui.graphics.Color.White,
                                fontSize = 13.sp) } } }
                Spacer(Modifier.height(28.dp))
                FlameGraphic(flameLevel(12), 220, 12, true)
                Text("连续打卡 12 天", color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold)
            } }
        shot("flame-closeup.png")
    }

    @Test fun flameFrames() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0xFF0A0A0E)),
                contentAlignment = Alignment.Center) {
                FlameGraphic(flameLevel(12), 260, 12, true) } }
        for (i in 0 until 12) {
            rule.mainClock.advanceTimeBy(140)
            rule.onRoot().captureRoboImage(File(outDir, "flame-frame-%02d.png".format(i))) }
        assertTrue(File(outDir, "flame-frame-00.png").length() > 10000)
    }

    @Test fun learnDark() {
        holder.startDaily()
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        shot("learn-dark.png")
    }
}
