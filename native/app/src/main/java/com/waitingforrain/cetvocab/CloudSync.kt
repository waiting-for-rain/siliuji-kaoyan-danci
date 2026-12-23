package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// v1.40 邮箱登录云同步（Supabase：Auth 邮箱密码 + Postgres user_progress 表存进度 JSON，
// RLS 只本人可读写）。项目 URL 与 anon key 为构建注入占位符，仓库只留占位符；
// 用户密码只发给 Supabase Auth，不经聊天、不进仓库、不落盘。会话令牌只存本机 cloud.json，
// 不进同步载荷。同步规则：离线本地优先；联网时先拉云端只增合并（复用 v1.39 合并逻辑，
// 已学/生疏/打卡火苗/设置/短文只增不减），再把合并结果上传。未注入配置时如实提示、
// 登录不可用，本地功能不受影响。

fun cloudConfigured() = !SUPABASE_URL.startsWith("__") && !SUPABASE_ANON_KEY.startsWith("__")

data class CloudSession(val userId: String, val email: String,
    val accessToken: String, val refreshToken: String)

fun loadCloudSession(data: AppData): CloudSession? = try {
    val o = JSONObject(data.store.read("cloud.json") ?: return null)
    val s = CloudSession(o.optString("userId"), o.optString("email"),
        o.optString("accessToken"), o.optString("refreshToken"))
    if (s.userId.isEmpty() || s.accessToken.isEmpty()) null else s
} catch (e: Exception) { null }

fun saveCloudSession(data: AppData, s: CloudSession?) {
    if (s == null) data.store.write("cloud.json", "{}")
    else data.store.write("cloud.json", JSONObject()
        .put("userId", s.userId).put("email", s.email)
        .put("accessToken", s.accessToken).put("refreshToken", s.refreshToken).toString())
}
fun cloudLastSync(data: AppData): String = try {
    JSONObject(data.store.read("cloud.json") ?: "{}").optString("lastSync")
} catch (e: Exception) { "" }
private fun markCloudSynced(data: AppData) {
    val o = try { JSONObject(data.store.read("cloud.json") ?: "{}") } catch (e: Exception) { JSONObject() }
    o.put("lastSync", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
    data.store.write("cloud.json", o.toString())
}

// 同步载荷：state + 白名单 prefs + articles。令牌/上报标记以外的本地杂项不上传。
val CLOUD_PREF_KEYS = listOf("cet-theme", "cet-palette", "cet-haptics",
    "cet-skip-splash", "cet-article-cache")
fun cloudPayload(data: AppData): JSONObject {
    val prefs = JSONObject()
    for (k in data.prefs.keyList())
        if (k in CLOUD_PREF_KEYS || k.startsWith("cet-article-reported-"))
            prefs.put(k, data.prefs.optString(k))
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return JSONObject().put("version", 1).put("appVersion", APP_VERSION)
        .put("updatedAt", fmt.format(Date()))
        .put("state", JSONObject(data.state.toString()))
        .put("prefs", prefs)
        .put("articles", JSONObject(data.articles.toString()))
}

// 云端载荷只增合并进本地（与 v1.39 旧数据合并同一套规则），返回合并后计数文案。
fun mergeCloudPayload(data: AppData, payload: JSONObject): String {
    val before = cet4Counts(data)
    val cloudState = payload.optJSONObject("state") ?: JSONObject()
    val prog = data.state.optJSONObject("progress") ?: JSONObject().also { data.state.put("progress", it) }
    val cloudProg = cloudState.optJSONObject("progress") ?: JSONObject()
    for (pk in cloudProg.keyList()) {
        val srcRows = cloudProg.optJSONObject(pk) ?: continue
        val dstRows = prog.optJSONObject(pk) ?: JSONObject().also { prog.put(pk, it) }
        for (w in srcRows.keyList()) {
            val src = srcRows.optJSONObject(w) ?: continue
            val dst = dstRows.optJSONObject(w)
            if (dst == null) dstRows.put(w, JSONObject(src.toString()))
            else mergeProgressRow(dst, src)
        }
    }
    mergeDays(data.state, cloudState)
    mergeSettingsAndPrefs(data, cloudState, payload.optJSONObject("prefs") ?: JSONObject())
    val cloudArticles = payload.optJSONObject("articles") ?: JSONObject()
    for (d in cloudArticles.keyList()) {
        val art = cloudArticles.optJSONObject(d) ?: continue
        val cur = data.articles.optJSONObject(d)
        val curLen = cur?.optJSONArray("paragraphs")?.length() ?: 0
        if (cur == null || (art.optJSONArray("paragraphs")?.length() ?: 0) > curLen)
            data.articles.put(d, art)
    }
    data.normalize(); data.save(); data.saveArticles()
    val after = cet4Counts(data)
    return "已学 ${before[0]} → ${after[0]} 词 · 生疏 ${after[1]} 词 · 连续打卡 ${data.streak()} 天"
}

// ---------- Supabase REST（可注入 transport 供自检 mock） ----------
interface CloudTransport {
    fun request(method: String, url: String, headers: Map<String, String>,
                body: String?): Pair<Int, String?>
}
object HttpCloudTransport : CloudTransport {
    override fun request(method: String, url: String, headers: Map<String, String>,
                         body: String?): Pair<Int, String?> = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method; c.connectTimeout = 15000; c.readTimeout = 20000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (body != null) { c.doOutput = true
            c.outputStream.use { it.write(body.toByteArray()) } }
        val code = c.responseCode
        val text = try { (if (code in 200..299) c.inputStream else c.errorStream)
            ?.bufferedReader()?.readText() } catch (e: Exception) { null }
        code to text
    } catch (e: Exception) { -1 to null }
}

class SupabaseClient(val baseUrl: String, val anonKey: String,
                     val transport: CloudTransport = HttpCloudTransport) {
    private fun headers(token: String? = null, extra: Map<String, String> = emptyMap()) =
        mapOf("apikey" to anonKey, "Content-Type" to "application/json",
            "Authorization" to "Bearer ${token ?: anonKey}") + extra

    private fun parseSession(text: String?): CloudSession? = try {
        val o = JSONObject(text ?: return null)
        val user = o.optJSONObject("user") ?: return null
        val s = CloudSession(user.optString("id"), user.optString("email"),
            o.optString("access_token"), o.optString("refresh_token"))
        if (s.userId.isEmpty() || s.accessToken.isEmpty()) null else s
    } catch (e: Exception) { null }

    private fun errMsg(code: Int, text: String?): String {
        val m = try { val o = JSONObject(text ?: "{}")
            o.optString("msg").ifEmpty { o.optString("message") }
                .ifEmpty { o.optString("error_description") }
                .ifEmpty { o.optString("error") } } catch (e: Exception) { "" }
        return when {
            code == -1 -> "网络不通，请检查网络后重试（本地进度不受影响）"
            m.contains("Invalid login", true) -> "邮箱或密码不正确"
            m.contains("already registered", true) -> "该邮箱已注册，请直接登录"
            m.contains("at least 6", true) || m.contains("Password", true) ->
                "密码至少 6 位"
            m.contains("confirm", true) -> "请先到邮箱点确认链接，再回来登录"
            m.isNotEmpty() -> m
            else -> "请求失败（$code），请稍后重试"
        }
    }

    fun signUp(email: String, password: String): Pair<CloudSession?, String> {
        val (code, text) = transport.request("POST", "$baseUrl/auth/v1/signup",
            headers(), JSONObject().put("email", email).put("password", password).toString())
        if (code !in 200..299) return null to errMsg(code, text)
        val s = parseSession(text)
        return s to if (s != null) "注册成功并已登录"
            else "注册成功，请到邮箱点确认链接后回来登录"
    }
    fun signIn(email: String, password: String): Pair<CloudSession?, String> {
        val (code, text) = transport.request("POST",
            "$baseUrl/auth/v1/token?grant_type=password", headers(),
            JSONObject().put("email", email).put("password", password).toString())
        if (code !in 200..299) return null to errMsg(code, text)
        val s = parseSession(text)
        return s to if (s != null) "登录成功" else "登录失败，请重试"
    }
    fun refresh(s: CloudSession): CloudSession? {
        if (s.refreshToken.isEmpty()) return null
        val (code, text) = transport.request("POST",
            "$baseUrl/auth/v1/token?grant_type=refresh_token", headers(),
            JSONObject().put("refresh_token", s.refreshToken).toString())
        return if (code in 200..299) parseSession(text) else null
    }
    // 拉云端载荷：无记录返回空 JSONObject，失败返回 null
    fun pull(s: CloudSession): JSONObject? {
        val q = URLEncoder.encode(s.userId, "UTF-8")
        val (code, text) = transport.request("GET",
            "$baseUrl/rest/v1/user_progress?select=data,updated_at&user_id=eq.$q",
            headers(s.accessToken), null)
        if (code !in 200..299) return null
        return try {
            val arr = JSONArray(text ?: "[]")
            if (arr.length() == 0) JSONObject()
            else arr.optJSONObject(0)?.optJSONObject("data") ?: JSONObject()
        } catch (e: Exception) { null }
    }
    fun push(s: CloudSession, payload: JSONObject): Boolean {
        val body = JSONObject().put("user_id", s.userId).put("data", payload)
            .put("updated_at", payload.optString("updatedAt")).toString()
        val (code, _) = transport.request("POST",
            "$baseUrl/rest/v1/user_progress?on_conflict=user_id",
            headers(s.accessToken, mapOf("Prefer" to "resolution=merge-duplicates,return=minimal")),
            body)
        return code in 200..299
    }
}

// 一次完整同步：拉云端只增合并 → 上传合并结果。401 时刷新令牌重试一次。
// 返回 (是否成功, 状态文案)。离线/失败只报状态，绝不改动本地已有进度之外的东西。
fun runCloudSync(data: AppData, client: SupabaseClient,
                 session: CloudSession): Pair<Boolean, String> {
    var s = session
    var cloud = client.pull(s)
    if (cloud == null) {
        val refreshed = client.refresh(s)
        if (refreshed != null) { s = refreshed; saveCloudSession(data, s); cloud = client.pull(s) }
    }
    if (cloud == null) return false to "同步失败：拉取云端数据不成功（网络或登录已过期），本地进度完好，稍后重试"
    val merged = if (cloud.length() > 0) mergeCloudPayload(data, cloud) else null
    if (!client.push(s, cloudPayload(data)))
        return false to "云端已合并到本地（${merged ?: "云端暂无数据"}），但上传失败，稍后点「立即同步」重试"
    markCloudSynced(data)
    return true to "同步完成 · ${merged ?: "本地进度已上传云端"}"
}

// ---------- UI 动作（后台线程执行，状态回主线程刷新） ----------
private fun cloudClient(holder: Holder) = SupabaseClient(
    holder.cloudBaseUrlOverride ?: SUPABASE_URL,
    holder.cloudAnonKeyOverride ?: SUPABASE_ANON_KEY,
    holder.cloudTransportOverride ?: HttpCloudTransport)

fun cloudAuth(data: AppData, holder: Holder, email: String, password: String, register: Boolean) {
    if (holder.cloudBusy) return
    if (!cloudConfigured() && holder.cloudTransportOverride == null) {
        holder.cloudStatus = "云同步尚未配置：需先建 Supabase 项目并注入地址后才能登录（见设置说明）"
        holder.bump(); return
    }
    holder.cloudBusy = true; holder.cloudStatus = if (register) "正在注册…" else "正在登录…"
    holder.bump()
    Io.pool.execute {
        val client = cloudClient(holder)
        val (session, msg) = if (register) client.signUp(email, password)
            else client.signIn(email, password)
        var status = msg
        if (session != null) {
            saveCloudSession(data, session)
            val (ok, syncMsg) = runCloudSync(data, client, session)
            status = "$msg · $syncMsg"
            if (!ok) status = "$msg · $syncMsg"
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            holder.cloudBusy = false; holder.cloudStatus = status
            holder.showToast(if (session != null) "已登录云同步" else msg)
            holder.bump() }
    }
}

fun cloudSyncNow(data: AppData, holder: Holder) {
    if (holder.cloudBusy) return
    val session = loadCloudSession(data)
    if (session == null) { holder.cloudStatus = "尚未登录"; holder.bump(); return }
    holder.cloudBusy = true; holder.cloudStatus = "正在同步…"; holder.bump()
    Io.pool.execute {
        val (_, msg) = runCloudSync(data, cloudClient(holder), session)
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            holder.cloudBusy = false; holder.cloudStatus = msg; holder.bump() }
    }
}

fun cloudSignOut(data: AppData, holder: Holder) {
    saveCloudSession(data, null)
    holder.cloudStatus = "已退出登录，本地进度保留；重新登录后继续同步"
    holder.bump()
}

// 登录后/启动时自动同步（已登录才跑，失败静默只更新状态文案）
fun cloudAutoSync(data: AppData, holder: Holder) {
    if (!cloudConfigured() && holder.cloudTransportOverride == null) return
    if (loadCloudSession(data) == null || holder.cloudBusy) return
    cloudSyncNow(data, holder)
}

// ---------- 登录 / 云同步页 ----------
@Composable
fun CloudScreen(ui: Ui, data: AppData, holder: Holder) {
    var email by remember { mutableStateOf(loadCloudSession(data)?.email ?: "") }
    var password by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    val session = loadCloudSession(data)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "账号与云同步") {
            holder.screen = "settings"; holder.bump() }
        if (!cloudConfigured() && holder.cloudTransportOverride == null) {
            GlassCard(ui) {
                Text("云同步尚未配置", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ui.ink)
                Spacer(Modifier.height(8.dp))
                Text("本版已内置邮箱登录与云同步功能，但尚未注入云端项目地址。" +
                    "按随包指引注册免费 Supabase 项目、建表后，把项目 URL 与 anon key " +
                    "发给宫司注入打包，即可登录同步。配置前本地背词不受影响，进度照常保存在本机。",
                    fontSize = 14.sp, lineHeight = 21.sp, color = ui.muted)
            }
            Spacer(Modifier.height(16.dp))
        }
        if (session != null) {
            GlassCard(ui) {
                Text("已登录", fontSize = 13.sp, color = ui.muted)
                Text(session.email, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ui.ink)
                val last = cloudLastSync(data)
                Text(if (last.isEmpty()) "尚未完成首次同步" else "上次同步：$last",
                    fontSize = 13.sp, color = ui.muted,
                    modifier = Modifier.padding(top = 4.dp))
                Text("已学、生疏、打卡火苗、设置与短文记录自动存云端；" +
                    "换手机或重装后登录同一邮箱即可恢复，合并只增不减。",
                    fontSize = 13.sp, lineHeight = 19.sp, color = ui.muted,
                    modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(16.dp))
            PrimaryBtn(ui, if (holder.cloudBusy) "同步中…" else "立即同步",
                Modifier.fillMaxWidth(), enabled = !holder.cloudBusy,
                hapticsOn = hapticsOn(data)) { cloudSyncNow(data, holder) }
            Spacer(Modifier.height(12.dp))
            GhostBtn(ui, "退出登录", Modifier.fillMaxWidth(),
                hapticsOn = hapticsOn(data)) { cloudSignOut(data, holder) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(ui, "登录", !register, hapticsOn(data)) { register = false }
                Chip(ui, "注册", register, hapticsOn(data)) { register = true }
            }
            Spacer(Modifier.height(16.dp))
            GlassCard(ui) {
                Text("邮箱", fontSize = 13.sp, color = ui.muted)
                Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (email.isEmpty()) Text("you@example.com", color = ui.buttonMuted)
                        BasicTextField(email, { email = it.trim() }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = ui.buttonInk, fontSize = 16.sp),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("密码（至少 6 位，只发给云端验证，不保存在本机）",
                    fontSize = 13.sp, color = ui.muted)
                Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (password.isEmpty()) Text("输入密码", color = ui.buttonMuted)
                        BasicTextField(password, { password = it }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = ui.buttonInk, fontSize = 16.sp),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(16.dp))
                PrimaryBtn(ui, when {
                        holder.cloudBusy -> "处理中…"
                        register -> "注册并同步"
                        else -> "登录并同步" },
                    Modifier.fillMaxWidth(), enabled = !holder.cloudBusy,
                    hapticsOn = hapticsOn(data)) {
                    when {
                        !email.contains("@") ->
                            { holder.cloudStatus = "请输入正确的邮箱地址"; holder.bump() }
                        password.length < 6 ->
                            { holder.cloudStatus = "密码至少 6 位"; holder.bump() }
                        else -> { cloudAuth(data, holder, email, password, register)
                            password = "" }
                    } }
                Text(if (register) "新邮箱注册后若提示查收确认邮件，点邮件里的确认链接再回来登录。"
                    else "登录后自动拉取云端进度只增合并，再上传本地进度；离线时本地优先，联网后同步。",
                    fontSize = 13.sp, lineHeight = 19.sp, color = ui.muted,
                    modifier = Modifier.padding(top = 12.dp))
            }
        }
        if (holder.cloudStatus.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            GlassCard(ui) {
                Text("同步状态", fontSize = 13.sp, color = ui.muted)
                Text(holder.cloudStatus, fontSize = 14.sp, lineHeight = 20.sp, color = ui.ink)
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}
