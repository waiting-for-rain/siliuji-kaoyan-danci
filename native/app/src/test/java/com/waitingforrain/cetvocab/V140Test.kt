package com.waitingforrain.cetvocab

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

// v1.40 云同步自检：mock Supabase（注册/登录/拉取只增合并/上传/令牌刷新/离线失败保本地）
// + 登录页与设置入口逐按钮点击。占位符未注入时如实提示未配置。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V140Test {
    @get:Rule val rule = createComposeRule()
    private lateinit var data: AppData
    private lateinit var holder: Holder

    // 内存版 Supabase：auth + user_progress 表
    class MockSupabase : CloudTransport {
        val users = HashMap<String, String>() // email -> password
        var cloudRow: JSONObject? = null
        var offline = false
        var expireAccess = false
        var pushes = 0
        override fun request(method: String, url: String,
                             headers: Map<String, String>, body: String?): Pair<Int, String?> {
            if (offline) return -1 to null
            val b = try { JSONObject(body ?: "{}") } catch (e: Exception) { JSONObject() }
            return when {
                url.contains("/auth/v1/signup") -> {
                    val email = b.optString("email")
                    if (users.containsKey(email)) 422 to """{"msg":"User already registered"}"""
                    else { users[email] = b.optString("password")
                        200 to sessionJson(email) } }
                url.contains("grant_type=password") -> {
                    val email = b.optString("email")
                    if (users[email] == b.optString("password") && email.isNotEmpty())
                        200 to sessionJson(email)
                    else 400 to """{"msg":"Invalid login credentials"}""" }
                url.contains("grant_type=refresh_token") -> {
                    expireAccess = false
                    200 to sessionJson(users.keys.firstOrNull() ?: "a@b.com") }
                url.contains("/rest/v1/user_progress") && method == "GET" -> {
                    if (expireAccess) 401 to """{"message":"JWT expired"}"""
                    else 200 to JSONArray().apply {
                        cloudRow?.let { put(JSONObject().put("data", it)
                            .put("updated_at", it.optString("updatedAt"))) } }.toString() }
                url.contains("/rest/v1/user_progress") && method == "POST" -> {
                    if (expireAccess) 401 to """{"message":"JWT expired"}"""
                    else { cloudRow = b.optJSONObject("data"); pushes++; 201 to null } }
                else -> 404 to """{"message":"not found"}"""
            }
        }
        fun sessionJson(email: String) = JSONObject()
            .put("access_token", "mock-access").put("refresh_token", "mock-refresh")
            .put("user", JSONObject().put("id", "user-1").put("email", email)).toString()
    }

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        data = AppData(ctx)
        Audio.enabled = false
        data.repo.loadAll()
        data.normalize()
        data.prefs.put("lastBankCheck", todayStr())
        saveCloudSession(data, null)
        holder = Holder(data)
    }

    private fun row(stage: Int, seen: Boolean, unf: Boolean) = JSONObject()
        .put("stage", stage).put("seen", seen).put("unfamiliar", unf)
        .put("firstSeen", "2026-12-01").put("lastDone", "2026-12-20")
        .put("next", "2026-12-27").put("seenCount", 2).put("correctCount", 1)
        .put("wrong", 0).put("removeProg", 0).put("mastered", stage >= 6)

    @Test fun placeholdersUnconfigured() {
        assertFalse("仓库源码占位符未注入", cloudConfigured())
        assertTrue(SUPABASE_URL.startsWith("__"))
        assertTrue(SUPABASE_ANON_KEY.startsWith("__"))
    }

    @Test fun payloadExcludesTokens() {
        saveCloudSession(data, CloudSession("user-1", "a@b.com", "secret-access", "secret-refresh"))
        data.prefs.put("cet-palette", "wujie")
        val payload = cloudPayload(data).toString()
        assertFalse(payload.contains("secret-access"))
        assertFalse(payload.contains("secret-refresh"))
        assertTrue(payload.contains("wujie"))
    }

    @Test fun mockRegisterSyncMergeOnlyIncreases() {
        val mock = MockSupabase()
        // 云端已有：abandon/ability 已学 + 昨天打卡
        val cloudState = data.defaultState()
        cloudState.getJSONObject("progress").getJSONObject("cet4")
            .put("abandon", row(3, true, false))
            .put("ability", row(0, true, true))
        cloudState.getJSONObject("days").put(todayStr(-1), JSONObject()
            .put("newDone", 35).put("reviewDone", 105).put("quizTotal", 0).put("quizCorrect", 0)
            .put("banks", JSONObject().put("cet4-core", JSONObject()
                .put("newDone", 35).put("reviewDone", 105)
                .put("quizTotal", 0).put("quizCorrect", 0))))
        mock.cloudRow = JSONObject().put("version", 1).put("state", cloudState)
            .put("prefs", JSONObject()).put("articles", JSONObject())
        // 本地已有 absent + abandon 更高阶段
        data.progRows("cet4").put("absent", row(1, true, true))
        data.progRows("cet4").put("abandon", row(5, true, false))
        val client = SupabaseClient("https://mock.supabase.co", "anon", mock)
        val (session, msg) = client.signUp("a@b.com", "123456")
        assertNotNull(msg, session)
        saveCloudSession(data, session)
        val (ok, status) = runCloudSync(data, client, session!!)
        assertTrue(status, ok)
        val c = cet4Counts(data)
        assertEquals("并集 abandon/ability/absent", 3, c[0])
        assertEquals("生疏 ability/absent", 2, c[1])
        assertEquals("abandon 阶段取较大不回退", 5,
            data.progRows("cet4").getJSONObject("abandon").optInt("stage"))
        assertTrue("合并结果已上传", mock.pushes >= 1)
        assertTrue("云端含本地 absent", mock.cloudRow.toString().contains("absent"))
        // 幂等：再同步计数不变
        val (ok2, _) = runCloudSync(data, client, session)
        assertTrue(ok2); assertEquals(3, cet4Counts(data)[0])
        // 错误密码登录被拒
        val (bad, badMsg) = client.signIn("a@b.com", "wrong-pass")
        assertNull(bad); assertTrue(badMsg.contains("不正确"))
    }

    @Test fun offlineAndExpiredTokenKeepLocal() {
        val mock = MockSupabase()
        val client = SupabaseClient("https://mock.supabase.co", "anon", mock)
        val (session, _) = client.signUp("a@b.com", "123456")
        saveCloudSession(data, session)
        data.progRows("cet4").put("abandon", row(2, true, false))
        mock.offline = true
        val (okOff, msgOff) = runCloudSync(data, client, session!!)
        assertFalse(okOff); assertTrue(msgOff.contains("本地进度完好"))
        assertEquals("离线不丢本地", 1, cet4Counts(data)[0])
        mock.offline = false; mock.expireAccess = true
        val (okRef, msgRef) = runCloudSync(data, client, session)
        assertTrue("令牌过期自动刷新重试：$msgRef", okRef)
    }

    @Test fun cloudPageClicks() {
        holder.cloudTransportOverride = MockSupabase()
        holder.cloudBaseUrlOverride = "https://mock.supabase.co"
        holder.cloudAnonKeyOverride = "anon"
        holder.screen = "cloud"
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("账号与云同步").assertIsDisplayed()
        rule.onNodeWithText("注册").performClick()
        rule.onNodeWithText("注册并同步").assertIsDisplayed()
        rule.onNodeWithText("登录").performClick()
        // 空邮箱点登录 -> 状态提示，不崩
        rule.onNodeWithText("登录并同步").performClick()
        rule.onNodeWithText("请输入正确的邮箱地址").assertIsDisplayed()
    }

    @Test fun settingsEntryClick() {
        holder.screen = "settings"
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("邮箱登录云同步").performScrollTo().performClick()
        assertEquals("cloud", holder.screen)
        rule.onNodeWithText("云同步尚未配置").assertIsDisplayed()
    }

    @Test fun loggedInPageButtons() {
        saveCloudSession(data, CloudSession("user-1", "a@b.com", "mock-access", "mock-refresh"))
        holder.cloudTransportOverride = MockSupabase()
        holder.cloudBaseUrlOverride = "https://mock.supabase.co"
        holder.cloudAnonKeyOverride = "anon"
        holder.screen = "cloud"
        rule.setContent { AppRoot(data, holder, false) {} }
        rule.onNodeWithText("a@b.com").assertIsDisplayed()
        rule.onNodeWithText("立即同步").assertIsDisplayed()
        rule.onNodeWithText("退出登录").performClick()
        assertNull(loadCloudSession(data))
        rule.onNodeWithText("登录并同步").assertIsDisplayed()
    }
}
