package com.waitingforrain.cetvocab

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ===== 数据持久与同步（先出图不打版）=====
// 本地：全部学习数据存本机 state/prefs/articles（词书选择/单词状态/艾宾浩斯计划与
// 下次复习/生词/听力记录错题/打卡/设置含倍速英美音深色），离线正常背词复习听力打卡。
// 云端：腾讯云开发 CloudBase 免费环境同步客户端（用户定版，国内免费不需梯子）。
// 需用户实名后领免费体验兑换码建环境、开邮箱登录、建集合并设权限，把环境 ID 注入
// 下方占位符（仓库只留占位符）；未配置时界面如实明示，不假装能登录。
// 只同步学习状态 JSON，不传词库与音频；集合权限按账号隔离、HTTPS 传输（见指引）。
// 冲突：以服务器时间戳最新为准——服务器较新先拉取只增合并再上传合并结果，绝不清空本地；
// 失败进本地队列（cet-sync-queue），联网/启动/手动时重试。
val CLOUDBASE_ENV_ID: String = BuildConfig.CLOUDBASE_ENV_ID
fun cloudBaseHost() = "https://$CLOUDBASE_ENV_ID.api.tcloudbasegateway.com"

fun AppData.syncConfigured() = !CLOUDBASE_ENV_ID.startsWith("__") && CLOUDBASE_ENV_ID.isNotBlank()
fun AppData.syncLoggedIn() = prefs.optString("cet-sync-token").isNotBlank()
fun AppData.syncAuto() = prefs.optString("cet-sync-auto") != "off"
fun AppData.syncEmail() = prefs.optString("cet-sync-email")
fun AppData.syncLastAt() = prefs.optLong("cet-sync-last-at", 0L)
fun AppData.syncStatus() = prefs.optString("cet-sync-status")
fun AppData.dataUpdatedAt() = state.optLong("updatedAt", 0L)
fun fmtSyncTime(ms: Long): String =
    if (ms <= 0) "从未同步" else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ms))

// ---------- 全量备份 payload（导出 JSON / 云端同步共用；不含密钥与登录令牌）----------
fun AppData.buildBackupPayload(): JSONObject {
    val safePrefs = JSONObject(prefs.toString())
    safePrefs.remove("cet-sync-token")    // 登录令牌不进备份/云端
    safePrefs.remove("cet-device-id")     // 本机设备标识不进备份/云端
    return JSONObject()
        .put("app", "my-cet-vocab").put("version", 1)
        .put("exportedAt", System.currentTimeMillis())
        .put("dataUpdatedAt", dataUpdatedAt())
        .put("state", JSONObject(state.toString()))
        .put("prefs", safePrefs)
        .put("articles", JSONObject(articles.toString()))
}
fun AppData.exportBackupJson(): String = buildBackupPayload().toString(2)

// 导入/拉取合并：进度逐词只增合并、打卡取较大、听力统计取较大/历史错题并集、
// 自定义词并集、短文取较全；设置与词书选择以时间戳较新一方为准。绝不清空本地。
// 返回合并说明。payload 非法返回 null 且不改任何数据。
fun AppData.mergeBackupPayload(payload: JSONObject): String? {
    if (payload.optString("app") != "my-cet-vocab") return null
    val srcState = payload.optJSONObject("state") ?: return null
    val srcPrefs = payload.optJSONObject("prefs") ?: JSONObject()
    val srcArticles = payload.optJSONObject("articles") ?: JSONObject()
    val before = cet4Counts(this)
    // 进度逐词合并
    val prog = state.optJSONObject("progress") ?: JSONObject().also { state.put("progress", it) }
    val srcProg = srcState.optJSONObject("progress") ?: JSONObject()
    for (pk in srcProg.keyList()) {
        val srcRows = srcProg.optJSONObject(pk) ?: continue
        val dstRows = prog.optJSONObject(pk) ?: JSONObject().also { prog.put(pk, it) }
        for (w in srcRows.keyList()) {
            val src = srcRows.optJSONObject(w) ?: continue
            val dst = dstRows.optJSONObject(w)
            if (dst == null) dstRows.put(w, JSONObject(src.toString()))
            else mergeProgressRow(dst, src)
        }
    }
    mergeDays(state, srcState)
    // 听力：当日统计取较大、历史并集去重、错题并集
    val srcListen = srcState.optJSONObject("listening")
    if (srcListen != null) {
        val dst = listenRoot()
        val srcDays = srcListen.optJSONObject("days") ?: JSONObject()
        val dstDays = dst.getJSONObject("days")
        for (d in srcDays.keyList()) {
            val s = srcDays.optJSONObject(d) ?: continue
            val cur = dstDays.optJSONObject(d) ?: JSONObject()
                .put("seconds", 0).put("total", 0).put("correct", 0).put("audios", 0)
                .also { dstDays.put(d, it) }
            for (f in listOf("seconds", "total", "correct", "audios"))
                cur.put(f, maxOf(cur.optInt(f), s.optInt(f)))
        }
        val hist = dst.getJSONArray("history")
        val seen = (0 until hist.length()).map {
            val h = hist.optJSONObject(it)
            "${h?.optString("date")}|${h?.optString("title")}|${h?.optInt("total")}|${h?.optInt("correct")}"
        }.toMutableSet()
        val srcHist = srcListen.optJSONArray("history") ?: JSONArray()
        for (i in 0 until srcHist.length()) {
            val h = srcHist.optJSONObject(i) ?: continue
            val key = "${h.optString("date")}|${h.optString("title")}|${h.optInt("total")}|${h.optInt("correct")}"
            if (key !in seen) { hist.put(JSONObject(h.toString())); seen.add(key) }
        }
        while (hist.length() > 60) hist.remove(0)
        val wrong = dst.getJSONArray("wrong")
        val wrongSet = (0 until wrong.length()).map { wrong.optString(it) }.toMutableSet()
        val srcWrong = srcListen.optJSONArray("wrong") ?: JSONArray()
        for (i in 0 until srcWrong.length()) {
            val w = srcWrong.optString(i)
            if (w.isNotEmpty() && w !in wrongSet) { wrong.put(w); wrongSet.add(w) }
        }
    }
    // 自定义词并集
    val srcCustom = srcState.optJSONArray("customWords") ?: JSONArray()
    for (i in 0 until srcCustom.length()) {
        val o = srcCustom.optJSONObject(i) ?: continue
        val w = o.optString("word"); if (w.isEmpty()) continue
        addCustomWord(WordEntry(w, o.optString("phonetic"), o.optString("pos"),
            o.optString("meaning"), o.optString("example"), o.optString("exampleCn")))
    }
    // 短文取较全
    for (d in srcArticles.keyList()) {
        val art = srcArticles.optJSONObject(d) ?: continue
        val cur = articles.optJSONObject(d)
        val curLen = cur?.optJSONArray("paragraphs")?.length() ?: 0
        val newLen = art.optJSONArray("paragraphs")?.length() ?: 0
        if (cur == null || newLen > curLen) articles.put(d, art)
    }
    // 设置/词书/目标：时间戳较新一方为准（导入较新才覆盖设置，进度始终只增）
    val srcAt = maxOf(payload.optLong("dataUpdatedAt", 0L), payload.optLong("exportedAt", 0L))
    if (srcAt >= dataUpdatedAt()) {
        srcState.optJSONObject("targets")?.let { state.put("targets", JSONObject(it.toString())) }
        if (bankById(srcState.optString("bankId")) != null)
            state.put("bankId", srcState.optString("bankId"))
        for (k in srcPrefs.keyList()) {
            if (k == "cet-sync-token" || k == "cet-device-id") continue
            prefs.put(k, srcPrefs.opt(k))
        }
    } else {
        // 本地较新：只补本地缺失的设置键
        for (k in srcPrefs.keyList()) {
            if (k == "cet-sync-token" || k == "cet-device-id") continue
            if (prefs.optString(k).isEmpty()) prefs.put(k, srcPrefs.opt(k))
        }
    }
    state.put("updatedAt", maxOf(dataUpdatedAt(), srcAt))
    normalize(); save(); saveArticles()
    val after = cet4Counts(this)
    return "合并完成（只增不减，本地未清空）：四级精选已学 ${before[0]} → ${after[0]} 词，" +
        "生疏 ${before[1]} → ${after[1]} 词，打卡 ${activeDays(this)} 天，" +
        "听力错题 ${listenWrongWords().size} 词。"
}
fun AppData.importBackupJson(text: String): String? = try {
    mergeBackupPayload(JSONObject(text))
} catch (e: Exception) { null }

// ---------- 腾讯云开发 CloudBase 客户端（邮箱登录+云数据库；未配置/失败如实返回）----------
// 接口走 CloudBase HTTP API 网关：auth/v1 注册登录，云函数 syncPull/syncPush 读写
// user_progress 集合（函数内按登录 uid 隔离行级权限，部署步骤见指引）。
object CloudSync {
    private fun unconfigured() =
        "尚未配置腾讯云开发 CloudBase：需先实名领免费环境并注入环境 ID，见同步指引。"
    // 官方 HTTP API：POST /auth/v1/signin 的字段是 username/password
    // （username 可填邮箱），不是 email；请求头带 x-device-id（本机缓存）。
    // 2026-12-26 真机登录失败根因即旧版误传 email，服务器回 INVALID_ARGUMENT。
    fun signinBody(email: String, password: String): String =
        JSONObject().put("username", email.trim()).put("password", password).toString()
    private fun deviceId(data: AppData): String {
        var id = data.prefs.optString("cet-device-id")
        if (id.isBlank()) {
            id = java.util.UUID.randomUUID().toString()
            data.prefs.put("cet-device-id", id); data.save()
        }
        return id
    }
    // 把服务器错误码翻成用户能懂的话，不再一律「邮箱或密码不对」
    fun authErrorMessage(status: Int, body: String): String {
        val obj = try { JSONObject(body) } catch (e: Exception) { JSONObject() }
        val code = obj.optString("code").ifEmpty { obj.optString("error") }
        val desc = obj.optString("error_description").ifEmpty { obj.optString("message") }
        val hint = when {
            code.contains("INVALID_USERNAME_OR_PASSWORD") || code.contains("invalid_username_or_password") ->
                "账号不存在或密码不对：请确认已在腾讯云控制台建好该邮箱用户，且密码无误"
            code.contains("USER_NOT_FOUND") || desc.contains("not found", true) ->
                "这个邮箱还没有账号：请先在腾讯云控制台建用户，再回来登录"
            code.contains("INVALID_ARGUMENT") ->
                "请求被服务器拒绝（参数不对），请把这条提示截图反馈"
            desc.contains("verification", true) || code.contains("VERIFICATION") ->
                "注册需要邮箱验证码，当前版本请先在腾讯云控制台建用户，再用邮箱登录"
            desc.contains("disabled", true) || desc.contains("not enabled", true) ||
                code.contains("PROVIDER") ->
                "邮箱登录方式未开启：请在腾讯云控制台身份认证里开启邮箱/用户名密码登录"
            code.contains("ALREADY") || desc.contains("already", true) ->
                "这个邮箱已经注册过了，直接登录即可"
            status == 401 || status == 403 -> "服务器拒绝了这次登录（未授权）"
            status >= 500 -> "腾讯云服务器暂时出错，稍后再试"
            else -> "服务器返回了未预期的错误"
        }
        val detail = listOf(code, desc).filter { it.isNotBlank() }.joinToString("：")
        return "登录失败：$hint。" + (if (detail.isNotEmpty()) "（$detail）" else "") +
            "本地数据不受影响。"
    }
    fun register(data: AppData, email: String, password: String): String {
        if (!data.syncConfigured()) return unconfigured()
        // 官方 signup 只支持邮箱/手机验证码注册（需 verification_token），
        // 不支持纯邮箱+密码直接注册；不假装注册，明确指引控制台建用户。
        return "注册需要邮箱验证码，当前版本还没接验证码流程：" +
            "请先在腾讯云控制台建好该邮箱用户，再点「邮箱登录」。本地数据不受影响。"
    }
    fun login(data: AppData, email: String, password: String): String {
        if (!data.syncConfigured()) return unconfigured()
        val res = Io.postJsonFull("${cloudBaseHost()}/auth/v1/signin",
            signinBody(email, password),
            mapOf("x-device-id" to deviceId(data)), timeoutMs = 15000)
            ?: return "登录失败：网络不通或连接超时，请检查网络后重试，本地数据不受影响。"
        val (status, body) = res
        if (status !in 200..299) return authErrorMessage(status, body)
        val obj = try { JSONObject(body) } catch (e: Exception) { JSONObject() }
        val token = obj.optString("access_token").ifEmpty { obj.optString("token") }
        if (token.isBlank()) return "登录失败：服务器未返回令牌，本地数据不受影响。"
        data.prefs.put("cet-sync-token", token).put("cet-sync-email", email.trim())
        data.save()
        return "已登录 ${email.trim()}，本地进度保留，正在同步合并…"
    }
    fun logout(data: AppData) {
        data.prefs.remove("cet-sync-token"); data.prefs.remove("cet-sync-email")
        data.prefs.put("cet-sync-status", "已退出登录，本地数据保留")
        data.save()
    }
    fun syncNow(data: AppData): String {
        if (!data.syncConfigured())
            return "尚未配置腾讯云开发 CloudBase，未同步（本地数据安全，可先导出 JSON 备份）。"
        if (!data.syncLoggedIn()) return "未登录：数据仅保存在本机，卸载将清除且无法找回。"
        val headers = mapOf("Authorization" to "Bearer " + data.prefs.optString("cet-sync-token"))
        val pulled = Io.postJsonText("${cloudBaseHost()}/v1/functions/syncPull",
            JSONObject().toString(), headers, 20000)
        if (pulled == null) {
            data.prefs.put("cet-sync-queue", "pending")
                .put("cet-sync-status", "同步失败，已加入本地队列，联网后自动重试")
            data.save()
            return "同步失败，已加入本地队列，联网后自动重试（本地未清空）。"
        }
        var note = ""
        val remote = try { JSONObject(pulled) } catch (e: Exception) { null }
        val remotePayload = remote?.optJSONObject("data")
        val remoteAt = remote?.optLong("updatedAt", 0L) ?: 0L
        if (remotePayload != null) {
            note = data.mergeBackupPayload(remotePayload) ?: ""
            if (remoteAt > data.dataUpdatedAt()) data.state.put("updatedAt", remoteAt)
        }
        val pushed = Io.postJsonText("${cloudBaseHost()}/v1/functions/syncPush",
            JSONObject().put("updatedAt", maxOf(data.dataUpdatedAt(), System.currentTimeMillis()))
                .put("data", data.buildBackupPayload()).toString(), headers, 30000)
        return if (pushed != null) {
            data.prefs.remove("cet-sync-queue"); data.prefs.put("cet-sync-last-at", System.currentTimeMillis())
                .put("cet-sync-status", "同步成功")
            data.save(); "同步成功。" + note
        } else {
            data.prefs.put("cet-sync-queue", "pending")
                .put("cet-sync-status", "上传失败，已加入本地队列，联网后自动重试")
            data.save(); "上传失败，已加入本地队列，联网后自动重试（本地未清空）。" + note
        }
    }
    fun hasPending(data: AppData) = data.prefs.optString("cet-sync-queue") == "pending"
}

// ---------- 我的页：数据同步板块 ----------
@Composable
fun SyncSection(ui: Ui, data: AppData, holder: Holder) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(data.syncEmail()) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { try {
                ctx.contentResolver.openOutputStream(uri)?.use {
                    it.write(data.exportBackupJson().toByteArray()) }; true
            } catch (e: Exception) { false } }
            note = if (ok) "JSON 备份已导出（不含登录令牌），请妥善保管。"
                   else "导出失败，请换个位置重试。"
            holder.bump() } }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { try {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            } catch (e: Exception) { null } }
            note = if (text == null) "读取备份文件失败，本地数据未改动。"
                   else data.importBackupJson(text) ?: "这不是本应用的备份文件，本地数据未改动。"
            holder.bump() } }
    fun runSync() {
        if (busy) return; busy = true; note = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { CloudSync.syncNow(data) }
            busy = false; note = r; holder.bump() } }
    SectionTitle(ui, "数据同步", hapticsOn = hapticsOn(data))
    GlassCard(ui) {
        if (!data.syncConfigured()) {
            Text("云端同步尚未配置：需开通腾讯云开发 CloudBase 免费环境后注入环境 ID" +
                "（指引已备好）。未登录时数据仅保存在本机，卸载应用将清除且无法找回，" +
                "请先用下方「导出 JSON 备份」兜底。",
                fontSize = 13.sp, lineHeight = 19.sp, color = ui.danger)
            Spacer(Modifier.height(12.dp))
        } else if (!data.syncLoggedIn()) {
            Text("未登录：数据仅保存在本机，卸载将清除且无法找回。登录后一人一份云端数据，" +
                "只同步学习状态，不传词库与音频。",
                fontSize = 13.sp, lineHeight = 19.sp, color = ui.danger)
            Spacer(Modifier.height(12.dp))
        }
        Text("上次同步：${fmtSyncTime(data.syncLastAt())}" +
            (if (data.syncStatus().isNotEmpty()) " · ${data.syncStatus()}" else "") +
            (if (CloudSync.hasPending(data)) " · 有待重试队列" else ""),
            fontSize = 14.sp, color = ui.ink)
        if (data.syncLoggedIn())
            Text("已登录：${data.syncEmail()}（退出不清空本地，换账号也不自动清）",
                fontSize = 13.sp, color = ui.muted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(14.dp))
        if (!data.syncLoggedIn()) {
            Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (email.isEmpty()) Text("邮箱", color = ui.buttonMuted)
                    BasicTextField(email, { email = it }, singleLine = true,
                        textStyle = TextStyle(color = ui.buttonInk, fontSize = 16.sp),
                        modifier = Modifier.fillMaxWidth()) } }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).buttonGlass(ui, 999.dp).focusGlow(ui)
                    .padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (password.isEmpty()) Text("密码", color = ui.buttonMuted)
                        BasicTextField(password, { password = it }, singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            textStyle = TextStyle(color = ui.buttonInk, fontSize = 16.sp),
                            modifier = Modifier.fillMaxWidth()) } }
                GhostBtn(ui, "注册新账号", Modifier.weight(1f),
                    enabled = email.contains("@") && password.length >= 6 && !busy,
                    hapticsOn = hapticsOn(data)) {
                    busy = true
                    scope.launch {
                        note = withContext(Dispatchers.IO) {
                            val r = CloudSync.register(data, email, password)
                            if (r.startsWith("注册成功")) CloudSync.login(data, email, password) else r }
                        busy = false; holder.bump()
                        if (data.syncLoggedIn()) runSync() } }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryBtn(ui, "邮箱登录", Modifier.fillMaxWidth(),
                enabled = email.contains("@") && password.isNotBlank() && !busy,
                hapticsOn = hapticsOn(data)) {
                busy = true
                scope.launch {
                    note = withContext(Dispatchers.IO) { CloudSync.login(data, email, password) }
                    busy = false; holder.bump()
                    if (data.syncLoggedIn()) runSync() } }
            Spacer(Modifier.height(12.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("自动同步", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
                Text("启动检测与操作后异步同步，失败入队列重试", fontSize = 13.sp, color = ui.muted) }
            SwitchPill(ui, data.syncAuto(), hapticsOn(data)) {
                data.prefs.put("cet-sync-auto", if (data.syncAuto()) "off" else "on")
                data.save(); holder.bump() } }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryBtn(ui, if (busy) "同步中…" else "立即同步", Modifier.weight(1f),
                enabled = !busy, hapticsOn = hapticsOn(data)) { runSync() }
            GhostBtn(ui, "导出 JSON 备份", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                exportLauncher.launch("my-cet-vocab-backup-${todayStr()}.json") } }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostBtn(ui, "导入 JSON 备份", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                importLauncher.launch(arrayOf("application/json", "text/plain")) }
            if (data.syncLoggedIn())
                GhostBtn(ui, "退出登录", Modifier.weight(1f), hapticsOn = hapticsOn(data),
                    color = ui.danger) {
                    CloudSync.logout(data); note = "已退出登录，本地数据保留。"; holder.bump() }
            else Spacer(Modifier.weight(1f)) }
        if (busy) { Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoftRing(ui); Spacer(Modifier.width(10.dp))
                Text("同步中，不打断学习…", color = ui.muted, fontSize = 13.sp) } }
        if (note.isNotEmpty()) Text(note, fontSize = 13.sp, lineHeight = 19.sp,
            color = ui.muted, modifier = Modifier.padding(top = 12.dp))
    }
}
