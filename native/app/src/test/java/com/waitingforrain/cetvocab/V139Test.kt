package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.test.*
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

// v1.39 数据恢复自检：旧数据合并只增不减 / 旧数据缺失不清空 / 种子+短文词合并去重 /
// 重复触发幂等 / 设置恢复入口与恢复弹窗逐按钮点击。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V139Test {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx)
        Audio.enabled = false
        data.repo.loadAll()
        data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        data.words().forEach { data.antCache.put(it.word.lowercase(), JSONArray()) }
        holder = Holder(data)
    }

    private fun row(stage: Int, seen: Boolean, unf: Boolean, first: String,
                    last: String, next: String, seenCount: Int = 1) = JSONObject()
        .put("stage", stage).put("seen", seen).put("unfamiliar", unf)
        .put("firstSeen", first).put("lastDone", last).put("next", next)
        .put("seenCount", seenCount).put("correctCount", 0).put("wrong", 0)
        .put("removeProg", 0).put("mastered", stage >= 6)

    private fun oldSample(): OldDataResult.Found {
        val state = data.defaultState()
        val cet4 = state.getJSONObject("progress").getJSONObject("cet4")
        cet4.put("abandon", row(3, true, false, "2026-12-01", "2026-12-20", "2026-12-27", 4))
        cet4.put("ability", row(0, true, true, "2026-12-02", "2026-12-21", "2026-12-22", 2))
        cet4.put("abroad", row(6, true, false, "2026-11-25", "2026-12-10", "", 8))
        state.getJSONObject("progress").getJSONObject("cet6")
            .put("abandon", row(1, true, false, "2026-12-05", "2026-12-19", "2026-12-21"))
        val days = state.getJSONObject("days")
        days.put(todayStr(-1), JSONObject().put("newDone", 35).put("reviewDone", 105)
            .put("quizTotal", 10).put("quizCorrect", 8)
            .put("newWordList", JSONArray(listOf("abandon", "ability"))))
        days.put(todayStr(), JSONObject().put("newDone", 20).put("reviewDone", 0)
            .put("quizTotal", 0).put("quizCorrect", 0)
            .put("banks", JSONObject().put("cet4-core", JSONObject()
                .put("newDone", 20).put("reviewDone", 0).put("quizTotal", 0).put("quizCorrect", 0))))
        state.put("targets", JSONObject().put("newWords", 50).put("review", 150))
        val prefs = JSONObject().put("cet-palette", "wujie").put("cet-haptics", "off")
            .put("cet-article-reported-2026-12-18", "1")
        val articles = JSONObject().put("2026-12-18", JSONObject()
            .put("title", "Old").put("paragraphs", JSONArray(listOf("p1")))
            .put("words", JSONArray(listOf("abandon"))).put("translation", "译"))
        return OldDataResult.Found(state, prefs, articles)
    }

    @Test fun mergeOldOnlyIncreases() {
        // 原生已有部分数据：abandon 阶段更高、今日已学 10，合并后只增不减
        val rows = data.progRows("cet4")
        rows.put("abandon", row(5, true, false, "2026-12-03", todayStr(), addDays(todayStr(), 15), 6))
        rows.put("absent", row(1, true, true, todayStr(), todayStr(), addDays(todayStr(), 2)))
        data.dayRec().put("newDone", 10)
        data.prefs.put("cet-palette", "qingzhu") // 原生已有设置优先
        val msg = mergeOldInto(data, oldSample())
        val c = cet4Counts(data)
        assertEquals("已学并集 abandon/ability/abroad/absent", 4, c[0])
        assertEquals("生疏并集 ability/absent", 2, c[1])
        assertEquals("已掌握 abroad", 1, c[2])
        assertEquals("abandon stage 取较大不回退", 5, rows.getJSONObject("abandon").optInt("stage"))
        assertEquals("firstSeen 取较早", "2026-12-01",
            rows.getJSONObject("abandon").optString("firstSeen"))
        assertEquals("今日 newDone 取较大", 20, data.dayRec().optInt("newDone"))
        assertEquals("昨日打卡恢复", 35,
            data.state.getJSONObject("days").getJSONObject(todayStr(-1)).optInt("newDone"))
        assertTrue("连续打卡含今昨", data.streak() >= 2)
        assertEquals("原生主题设置优先", "qingzhu", data.prefs.optString("cet-palette"))
        assertEquals("缺失设置补旧版", "off", data.prefs.optString("cet-haptics"))
        assertEquals("上报标记合并", "1", data.prefs.optString("cet-article-reported-2026-12-18"))
        assertTrue("短文缓存合并", data.articles.has("2026-12-18"))
        assertEquals("目标取旧版自定义（原生默认时）", 50, data.targetsNew())
        assertTrue("弹窗含合并前后计数", msg.contains("合并前") && msg.contains("合并后"))
        // 幂等：重复合并计数与状态不变
        val snapshot = data.state.toString()
        mergeOldInto(data, oldSample())
        assertEquals("重复恢复幂等", snapshot, data.state.toString())
        assertEquals(4, cet4Counts(data)[0])
    }

    @Test fun oldMissingKeepsExisting() {
        val rows = data.progRows("cet4")
        rows.put("abandon", row(2, true, true, "2026-12-01", todayStr(), addDays(todayStr(), 4)))
        data.dayRec().put("newDone", 7)
        val snapshot = data.state.toString()
        val (definitive, msg) = applyOldDataResult(data,
            OldDataResult.NotFound("旧版存储中没有学习进度记录，可能已随卸载或清除数据被删除。"))
        assertTrue(definitive)
        assertEquals("旧数据缺失不清空", snapshot, data.state.toString())
        assertTrue("提示卸载清除原因", msg.contains("卸载"))
        assertTrue("明示未清空", msg.contains("没有清空"))
        assertTrue("给出尽力恢复路径", msg.contains("导入恢复词表"))
        val (def2, msg2) = applyOldDataResult(data, OldDataResult.Failed("读取旧数据超时。"))
        assertFalse("失败非定论可重试", def2)
        assertEquals(snapshot, data.state.toString())
        assertTrue(msg2.contains("重试"))
    }

    @Test fun recoveryImportMergesAndIdempotent() {
        // 原生已有 abandon 已学 stage4 生疏，导入不得覆盖
        val rows = data.progRows("cet4")
        rows.put("abandon", row(4, true, true, "2026-12-01", "2026-12-20", "2026-12-27", 5))
        val entries = ArrayList<RecoveryEntry>()
        entries.add(RecoveryEntry("abandon", "2026-11-25", listOf("cet4", "cet4Full"), "seed"))
        entries.add(RecoveryEntry("ability", "2026-12-01", listOf("cet4"), "seed"))
        entries.add(RecoveryEntry("ability", "2026-12-14", listOf("cet4"), "article")) // 重叠去重
        entries.add(RecoveryEntry("abroad", "2026-12-14", listOf("cet4"), "article"))
        // 200 个真实四级词验证到期分散上限
        val extra = data.words().map { it.word }
            .filter { it !in listOf("abandon", "ability", "abroad") }.take(200)
        extra.forEach { entries.add(RecoveryEntry(it, "2026-12-10", listOf("cet4"), "seed")) }
        val msg = importRecovery(data, entries)
        val c = cet4Counts(data)
        assertEquals("去重后已学 3+200", 203, c[0])
        assertEquals("不编造生疏（仅原有 abandon）", 1, c[1])
        assertEquals("已有 stage 不覆盖", 4, rows.getJSONObject("abandon").optInt("stage"))
        assertTrue("已有生疏保留", rows.getJSONObject("abandon").optBoolean("unfamiliar"))
        assertEquals("新恢复 stage 保守 1", 1, rows.getJSONObject("ability").optInt("stage"))
        assertEquals("firstSeen 取最早来源", "2026-12-01",
            rows.getJSONObject("ability").optString("firstSeen"))
        assertEquals("不编造打卡天数", 0, activeDays(data))
        assertEquals("不编造火苗", 0, data.streak())
        val perDay = rows.keyList().mapNotNull { w ->
            rows.optJSONObject(w)?.optString("next")?.takeIf { it.isNotEmpty() } }
            .groupingBy { it }.eachCount()
        assertTrue("到期每天≤90: $perDay", perDay.values.all { it <= RECOVERY_DAILY_CAP })
        assertTrue("文案明示来源与未编造", msg.contains("同步种子") && msg.contains("未编造"))
        // 幂等：重复导入状态不变
        val snapshot = data.state.toString()
        val msg2 = importRecovery(data, entries)
        assertEquals("重复导入幂等", snapshot, data.state.toString())
        assertTrue(msg2.contains("新恢复四级精选 0 词"))
    }

    @Test fun settingsRecoveryEntriesAndDialogs() {
        // 注入旧数据样本，手动入口全链路：设置→恢复旧版数据→确认→结果弹窗→知道了
        holder.oldDataReaderOverride = { cb -> cb(oldSample()) }
        holder.screen = "settings"
        rule.setContent {
            val v = holder.version
            if (v >= 0) AppRoot(data, holder, false) { }
        }
        rule.waitForIdle()
        fun clickText(text: String) {
            val n = rule.onNodeWithText(text)
            try { n.performScrollTo() } catch (e: AssertionError) { }
            n.performClick(); rule.waitForIdle()
        }
        clickText("恢复旧版数据")
        rule.runOnIdle { assertEquals("old", holder.recoveryConfirm) }
        clickText("开始恢复")
        rule.runOnIdle {
            assertTrue("合并后已学 3", cet4Counts(data)[0] == 3)
            assertTrue("结果弹窗", holder.recoveryMsg?.contains("合并后") == true)
        }
        // 结果弹窗按钮：有恢复词表时为导入入口，否则知道了
        if (holder.recoveryOfferImport) {
            clickText("稍后再说")
            rule.runOnIdle { assertNull(holder.recoveryMsg) }
            // 再走导入入口：确认弹窗→确认导入→结果→知道了
            clickText("导入恢复词表")
            rule.runOnIdle { assertEquals("import", holder.recoveryConfirm) }
            clickText("确认导入")
            rule.runOnIdle {
                assertTrue("导入后已学增加", cet4Counts(data)[0] > 3)
                assertTrue(holder.recoveryMsg?.contains("导入完成") == true)
            }
            clickText("知道了")
            rule.runOnIdle { assertNull(holder.recoveryMsg) }
            // 重复导入幂等（UI 再触发一次计数不变）
            val learned = cet4Counts(data)[0]
            clickText("导入恢复词表")
            clickText("确认导入")
            rule.runOnIdle { assertEquals("重复导入计数不变", learned, cet4Counts(data)[0]) }
            clickText("知道了")
        } else {
            clickText("知道了")
            rule.runOnIdle { assertNull(holder.recoveryMsg) }
            clickText("导入恢复词表")
            rule.runOnIdle { assertEquals("import", holder.recoveryConfirm) }
            clickText("知道了") // 无词表时确认钮为知道了，只关闭不导入
            rule.runOnIdle { assertNull(holder.recoveryConfirm) }
        }
        // 设置返回（先滚回顶部，返回钮在页头）
        try { rule.onNodeWithTag("circle-‹").performScrollTo() } catch (e: AssertionError) { }
        rule.onNodeWithTag("circle-‹").performClick(); rule.waitForIdle()
        rule.runOnIdle { assertTrue(holder.screen == "main" && holder.tab == "me") }
    }

    @Test fun buttonSpecParams() {
        // ColorOS 17 按钮 CSS 规范参数断言
        assertEquals("圆角=短边50%胶囊", 0.5f, BtnSpec.CORNER_FRACTION)
        assertEquals("backdrop blur 16 量级", 16f, BtnSpec.BLUR_DP)
        assertEquals("主按钮底色白0.65", 0.65f, BtnSpec.BASE_ALPHA_PRIMARY)
        assertTrue("次要更薄更淡", BtnSpec.BASE_ALPHA_SECONDARY < BtnSpec.BASE_ALPHA_PRIMARY)
        assertEquals("阴影单层", 1, BtnSpec.SHADOW_LAYERS)
        assertEquals("阴影偏移4", 4f, BtnSpec.SHADOW_OFFSET_DP)
        assertEquals("阴影模糊14", 14f, BtnSpec.SHADOW_BLUR_DP)
        assertEquals("阴影黑0.08", 0.08f, BtnSpec.SHADOW_ALPHA)
        assertTrue("深色阴影降低", BtnSpec.shadowAlpha(true) < BtnSpec.shadowAlpha(false))
        assertTrue("深色底色适配", BtnSpec.baseAlpha(BtnKind.Primary, true, false) <
            BtnSpec.baseAlpha(BtnKind.Primary, false, false))
        assertEquals("active scale 0.96", 0.96f, BtnSpec.PRESS_SCALE)
        assertEquals("回弹250ms量级", 250, BtnSpec.RELEASE_MS)
        for (p in PALETTES) for (dark in listOf(false, true)) {
            val ui = Ui(p, dark)
            assertNotNull(ui.buttonBrush(kind = BtnKind.Primary))
            assertNotNull(ui.buttonBrush(kind = BtnKind.Secondary))
        }
    }

    @Test fun primaryAndSecondaryButtonsClick() {
        var clicks = 0
        val ui = Ui(PALETTES[6], false)
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                PrimaryBtn(ui, "去刷题", androidx.compose.ui.Modifier.fillMaxWidth()) { clicks++ }
                GhostBtn(ui, "重新同步", androidx.compose.ui.Modifier.fillMaxWidth()) { clicks += 10 }
                Chip(ui, "四级", true, true, androidx.compose.ui.Modifier) { clicks += 100 }
                CircleBtn(ui, "☾", 48) { clicks += 1000 }
            }
        }
        rule.onNodeWithText("去刷题").performClick()
        rule.onNodeWithText("重新同步").performClick()
        rule.onNodeWithText("四级").performClick()
        rule.onNodeWithTag("circle-☾").performClick()
        rule.runOnIdle { assertEquals(1111, clicks) }
    }

    @Test fun recoveryDialogCancelKeepsData() {
        holder.recoveryMsg = "没有读到旧版数据：可能已随卸载清除。现有数据没有清空。"
        holder.recoveryOfferImport = true
        rule.setContent {
            val v = holder.version
            if (v >= 0) AppRoot(data, holder, false) { }
        }
        rule.waitForIdle()
        rule.onNodeWithText("稍后再说").performClick(); rule.waitForIdle()
        rule.runOnIdle {
            assertNull(holder.recoveryMsg)
            assertEquals("未导入不产生进度", 0, cet4Counts(data)[0])
        }
    }
}
