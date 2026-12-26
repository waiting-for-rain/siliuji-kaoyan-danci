package com.waitingforrain.cetvocab

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

// ===== 搜索页联网机器翻译（中英互译）=====
// 免密钥接口 MyMemory（匿名约 5000 字符/天/单次约 500 字节），手动点「翻译」才请求，
// 不发邮箱等个人信息；长句按句切分，结果本地缓存。非大模型接入，无需用户填密钥。
const val TRANSLATE_MAX_CHARS = 1000

fun detectTranslateDir(text: String): String =
    if (text.any { it in '一'..'鿿' }) "zh-en" else "en-zh"
fun translateDirLabel(dir: String) = if (dir == "zh-en") "中文 → 英文" else "英文 → 中文"

fun splitForTranslate(text: String): List<String> {
    val parts = ArrayList<String>()
    var cur = StringBuilder()
    for (ch in text.trim()) {
        cur.append(ch)
        if (ch in "。！？.!?；;\n" && cur.length >= 40) { parts.add(cur.toString()); cur = StringBuilder() }
        else if (cur.toString().toByteArray().size >= 420) { parts.add(cur.toString()); cur = StringBuilder() }
    }
    if (cur.isNotBlank()) parts.add(cur.toString())
    return parts.ifEmpty { listOf(text.trim()) }
}

sealed class TranslateResult {
    data class Ok(val text: String, val fromCache: Boolean) : TranslateResult()
    data class Fail(val message: String) : TranslateResult()
}

fun AppData.translateCache(): JSONObject = try {
    JSONObject(prefs.optString("cet-translate-cache").ifEmpty { "{}" })
} catch (e: Exception) { JSONObject() }

fun translateText(data: AppData, raw: String, dir: String): TranslateResult {
    val text = raw.trim()
    if (text.isEmpty()) return TranslateResult.Fail("先输入要翻译的文字。")
    if (text.length > TRANSLATE_MAX_CHARS)
        return TranslateResult.Fail("太长了：一次最多 $TRANSLATE_MAX_CHARS 字，请分段翻译。")
    val key = "$dir|$text"
    val cache = data.translateCache()
    cache.optString(key).takeIf { it.isNotEmpty() }
        ?.let { return TranslateResult.Ok(it, true) }
    val pair = if (dir == "zh-en") "zh-CN|en" else "en|zh-CN"
    val out = StringBuilder()
    for (chunk in splitForTranslate(text)) {
        val url = "https://api.mymemory.translated.net/get?q=" +
            URLEncoder.encode(chunk, "UTF-8") + "&langpair=" + URLEncoder.encode(pair, "UTF-8")
        val resp = Io.get(url, 20000)
            ?: return TranslateResult.Fail("翻译失败：可能离线或网络不通，本地搜索不受影响，可重试。")
        val obj = try { JSONObject(resp) } catch (e: Exception) { null }
            ?: return TranslateResult.Fail("翻译失败：接口返回异常，可重试。")
        val status = obj.optInt("responseStatus", 200)
        val translated = obj.optJSONObject("responseData")?.optString("translatedText") ?: ""
        if (status == 429 || translated.contains("YOU USED ALL AVAILABLE FREE TRANSLATIONS"))
            return TranslateResult.Fail("今日免费翻译额度已用完，明天再试；本地搜索不受影响。")
        if (translated.isBlank())
            return TranslateResult.Fail("翻译失败：没有拿到译文，可重试。")
        if (out.isNotEmpty()) out.append(" ")
        out.append(translated)
    }
    val result = out.toString()
    cache.put(key, result)
    while (cache.length() > 100) cache.remove(cache.keys().next())
    data.prefs.put("cet-translate-cache", cache.toString()); data.save()
    return TranslateResult.Ok(result, false)
}

@Composable
fun TranslateSection(ui: Ui, data: AppData, holder: Holder, query: String,
                     presetResult: String = "") {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var dirOverride by remember { mutableStateOf<String?>(null) }
    val dir = dirOverride ?: detectTranslateDir(query)
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf(presetResult) }
    var error by remember { mutableStateOf("") }
    fun run() {
        if (busy || query.isBlank()) return
        busy = true; error = ""
        scope.launch {
            when (val r = withContext(Dispatchers.IO) { translateText(data, query, dir) }) {
                is TranslateResult.Ok -> { result = r.text; if (r.fromCache) holder.showToast("本地缓存译文") }
                is TranslateResult.Fail -> error = r.message
            }
            busy = false; holder.bump()
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("联网翻译", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Chip(ui, translateDirLabel(dir), true, hapticsOn(data)) {
            dirOverride = if (dir == "zh-en") "en-zh" else "zh-en"; result = ""; error = "" }
        Spacer(Modifier.weight(1f))
        PrimaryBtn(ui, if (busy) "翻译中…" else "翻译", Modifier.width(110.dp),
            enabled = query.isNotBlank() && !busy, hapticsOn = hapticsOn(data)) { run() }
    }
    Text("中文句子译英文、英文译中文；点「翻译」才联网（免费额度有限），" +
        "一次最多 $TRANSLATE_MAX_CHARS 字。单个英文词以词典联想为主。",
        fontSize = 12.sp, color = ui.muted, modifier = Modifier.padding(top = 6.dp))
    if (busy) { Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SoftRing(ui); Spacer(Modifier.width(10.dp))
            Text("翻译中…", color = ui.muted, fontSize = 13.sp) } }
    if (error.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        GlassCard(ui) {
            Text(error, fontSize = 14.sp, lineHeight = 20.sp, color = ui.danger)
            Spacer(Modifier.height(8.dp))
            GhostBtn(ui, "重试翻译", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) { run() } } }
    if (result.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        GlassCard(ui) {
            Text(result, fontSize = 16.sp, lineHeight = 23.sp, color = ui.ink)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(ui, "复制译文", false, hapticsOn(data)) {
                    clipboard.setText(AnnotatedString(result)); holder.showToast("译文已复制") }
                Chip(ui, "朗读译文", false, hapticsOn(data)) {
                    ListenAudio.speed = data.listenSpeed()
                    ListenAudio.speak(ctx, result, data.listenAccent()) }
                Chip(ui, "切换方向重译", false, hapticsOn(data)) {
                    dirOverride = if (dir == "zh-en") "en-zh" else "zh-en"
                    result = ""; error = "" } } } }
}
