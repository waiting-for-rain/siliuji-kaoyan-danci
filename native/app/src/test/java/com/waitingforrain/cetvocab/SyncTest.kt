package com.waitingforrain.cetvocab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

// 数据同步自查：本地持久/JSON导出导入只增合并/未配置明示/退出不清空/我的页板块。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SyncTest {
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

    @Test fun exportExcludesSecretsAndImportMergesOnlyAdd() {
        data.prefs.put("cet-sync-token", "tok")
        data.prog("abandon").put("seen", true).put("unfamiliar", true)
            .put("stage", 2).put("next", addDays(todayStr(), 4)).put("lastDone", todayStr())
        data.markListenWrong(data.words().first { it.word == "ability" })
        val json = data.exportBackupJson()
        assertFalse(json.contains("\"tok\""))
        // 另一台设备：更多进度
        val other = AppData(data.ctx); other.repo.banksWords.putAll(data.repo.banksWords)
        other.normalize()
        other.prog("abandon").put("seen", true).put("stage", 4)
            .put("next", addDays(todayStr(), 15)).put("lastDone", todayStr())
        other.prog("abroad").put("seen", true).put("unfamiliar", true)
        val note = data.importBackupJson(other.exportBackupJson())
        assertNotNull(note)
        assertEquals(4, data.peek("abandon")!!.optInt("stage"))
        assertTrue(data.peek("abandon")!!.optBoolean("unfamiliar")) // 只增不减
        assertTrue(data.peek("abroad")!!.optBoolean("unfamiliar"))
        assertTrue("ability" in data.listenWrongWords())
        // 非法备份不改数据
        val before = data.state.toString()
        assertNull(data.importBackupJson("{\"app\":\"other\"}"))
        assertNull(data.importBackupJson("not json"))
        assertEquals(before, data.state.toString())
    }

    @Test fun cloudConfiguredAndLogoutKeepsLocal() {
        // 环境 ID 已由本地 sync.local.properties 注入（仓库占位符）
        assertTrue(data.syncConfigured())
        assertTrue(CloudSync.syncNow(data).contains("未登录"))
        // 退出不清空本地
        data.prog("abandon").put("seen", true)
        data.prefs.put("cet-sync-token", "tok").put("cet-sync-email", "a@b.com")
        CloudSync.logout(data)
        assertFalse(data.syncLoggedIn())
        assertTrue(data.peek("abandon")!!.optBoolean("seen"))
    }

    @Test fun signinUsesUsernameFieldAndErrorMapping() {
        // 官方协议字段是 username（可填邮箱），旧版误传 email 导致真机登录失败
        val body = JSONObject(CloudSync.signinBody(" a@b.com ", "pw123456"))
        assertEquals("a@b.com", body.optString("username"))
        assertFalse(body.has("email"))
        val wrong = CloudSync.authErrorMessage(400,
            "{\"code\":\"INVALID_USERNAME_OR_PASSWORD\",\"error_description\":\"Username or password incorrect.\"}")
        assertTrue(wrong.contains("账号不存在或密码不对"))
        val verify = CloudSync.authErrorMessage(400,
            "{\"code\":\"INVALID_ARGUMENT\",\"error_description\":\"verification_token required\"}")
        assertTrue(verify.contains("验证码") || verify.contains("参数不对"))
    }

    @Test fun mePageSyncSectionClicks() {
        holder.screen = "main"; holder.tab = "me"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("数据同步").performScrollTo().assertExists()
        rule.onAllNodesWithText("未登录：数据仅保存在本机", substring = true)
            .onFirst().assertExists()
        rule.onNodeWithText("导出 JSON 备份").assertExists()
        rule.onNodeWithText("导入 JSON 备份").assertExists()
        rule.onNodeWithText("自动同步").assertExists()
        rule.onNodeWithText("立即同步").assertExists()
    }

    @Test fun meSyncScreenshot() {
        System.setProperty("roborazzi.test.record", "true")
        data.recordListening("word", "单词听音", 600, 20, 16, 20, emptyList())
        holder.screen = "main"; holder.tab = "me"
        rule.mainClock.autoAdvance = false
        rule.setContent { AppRoot(data, holder, true) {} }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithText("数据同步").performScrollTo()
        rule.mainClock.advanceTimeBy(800)
        val out = File("/home/hatch/workspace/screenshots-listening/07-me-sync-dark.png")
        out.parentFile?.mkdirs()
        rule.onRoot().captureRoboImage(out)
        assertTrue(out.length() > 10000)
    }
}
