package com.waitingforrain.cetvocab

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.random.Random

const val APP_VERSION = "1.45"
const val DICT_WORD_COUNT = 36976
const val NTFY_TOPIC = "__NTFY_TOPIC__"
val INTERVALS = intArrayOf(0, 1, 2, 4, 7, 15, 30)
val STAGE_LABELS = arrayOf("当天", "1 天", "2 天", "4 天", "7 天", "15 天", "30 天")

fun todayStr(offset: Int = 0): String {
    val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, offset)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
}
fun addDays(date: String, n: Int): String {
    val p = date.split("-"); val c = Calendar.getInstance()
    c.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()); c.add(Calendar.DAY_OF_YEAR, n)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
}
fun pct(a: Int, b: Int) = if (b > 0) min(100, Math.round(a * 100.0 / b).toInt()) else 0
fun <T> sample(list: List<T>, n: Int): List<T> {
    val a = list.toMutableList(); val m = min(n, a.size)
    for (i in 0 until m) { val j = i + Random.nextInt(a.size - i); val t = a[i]; a[i] = a[j]; a[j] = t }
    return a.subList(0, m).toList()
}

data class WordEntry(val word: String, val phonetic: String = "", val pos: String = "",
    val meaning: String = "", val example: String = "", val exampleCn: String = "",
    val cet6Addition: Boolean = false)
data class Bank(val id: String, val name: String, val short: String, val level: String,
    val core: Boolean, val wordsKey: String, val progKey: String, val desc: String, val file: String)
val BANKS = listOf(
    Bank("cet4-core", "四级精选词库", "四级精选", "cet4", true, "cet4", "cet4", "四级精选核心词汇", "words-cet4.json"),
    Bank("cet6-core", "六级精选词库", "六级精选", "cet6", true, "cet6", "cet6", "六级精选核心词汇", "words-cet6.json"),
    Bank("cet4-full", "四级完整词库", "四级完整", "cet4", false, "cet4Full", "cet4Full", "官方大纲四级全部词汇", "words-cet4-full.json"),
    Bank("cet6-full", "六级完整词库", "六级完整", "cet6", false, "cet6Full", "cet6Full", "官方大纲全部词汇，含四级词汇和六级新增词", "words-cet6-full.json"))
fun bankById(id: String?) = BANKS.firstOrNull { it.id == id }

data class Palette(val id: String, val name: String, val desc: String, val accentLight: Long,
    val accentDark: Long, val bgLight: Long, val stops: List<Long>)
val PALETTES = listOf(
    // 总规范：低饱和莫兰迪 + 柔和静谧蓝为新默认（已选过主题的用户保留原选择）
    Palette("morandi", "静谧莫兰迪", "静谧蓝配浅绿浅橙，低饱和长学不累", 0xFF5B7FA6, 0xFF8FB0CC, 0xFFF4F5F3,
        listOf(0xFF5B7FA6, 0xFF8FA8BF, 0xFFA8BFA5, 0xFFD9B48F, 0xFFB7C4CE, 0xFF93A8A0, 0xFFC9B8A8)),
    Palette("liuguang", "流光溢彩", "红金紫蓝液体流光", 0xFF2F6BFF, 0xFF5B8CFF, 0xFFF3F5F9,
        listOf(0xFFFF4054, 0xFFFF7A3D, 0xFFFFB020, 0xFFD94FD0, 0xFF7B5CFF, 0xFF00BFFF, 0xFF6495ED)),
    Palette("qingzhu", "青竹金雷", "翠竹绿配金色雷光", 0xFF0A7A52, 0xFF3ECF8E, 0xFFF1F7F2,
        listOf(0xFF0A7A52, 0xFF17B26A, 0xFF7AC74F, 0xFFD9B23A, 0xFFC9971C, 0xFF0E9F8A, 0xFF2FBF71)),
    Palette("jiaofu", "教父酒红", "深酒红配旧金", 0xFF8E1F2F, 0xFFE0657A, 0xFFF8F2F2,
        listOf(0xFF4A0E1C, 0xFF7F1D2D, 0xFFA41623, 0xFFC9A227, 0xFF8E2A3C, 0xFF5E1224, 0xFF9B2226)),
    Palette("luori", "落日熔金", "晚霞橙金玫瑰", 0xFFD94F30, 0xFFFF9E6B, 0xFFFBF4EE,
        listOf(0xFFFF4E50, 0xFFFC913A, 0xFFFFB347, 0xFFFF6B9D, 0xFFC94F7C, 0xFF7B2D5B, 0xFFFF7A45)),
    Palette("yinghua", "樱雪粉紫", "樱粉配薰衣草紫", 0xFFD6336C, 0xFFF78FB3, 0xFFFAF2F7,
        listOf(0xFFD6336C, 0xFFF06595, 0xFFF9A8C9, 0xFFB388EB, 0xFF9775FA, 0xFF748FFC, 0xFFE599F7)),
    Palette("wujie", "无界玻璃", "视频同款 · 白磨砂玻璃", 0xFF2F6BFF, 0xFF5B8CFF, 0xFFF2F2F4,
        listOf(0xFFFFFFFF, 0xFFDBEAFE, 0xFFBAE6FD, 0xFFE0E7FF, 0xFFFAE8FF, 0xFFCCFBF1, 0xFFEFF6FF)))

val FLAME_LEVELS = listOf(
    1 to "星火乍现", 2 to "微光初现", 3 to "小小火苗", 5 to "火苗渐旺", 7 to "稳稳燃起",
    10 to "火光渐盛", 13 to "火光摇曳", 17 to "烈焰初成", 21 to "火势渐盛", 25 to "火势正旺",
    31 to "焰火熊熊", 37 to "炽焰升腾", 43 to "火光冲天", 49 to "烈焰当空", 56 to "焰心炽白",
    64 to "白焰无双", 72 to "焰吞长夜", 81 to "火海无边", 90 to "永焰长明", 100 to "百日永燃")

object Io {
    val pool = Executors.newCachedThreadPool()
    fun get(url: String, timeoutMs: Int = 15000): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        if (c.responseCode in 200..299) c.inputStream.bufferedReader().readText() else null
    } catch (e: Exception) { null }
    fun postJson(url: String, body: String, timeoutMs: Int = 10000): Boolean = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toByteArray()) }
        c.responseCode in 200..299
    } catch (e: Exception) { false }
    fun postJsonText(url: String, body: String, headers: Map<String, String> = emptyMap(),
                     timeoutMs: Int = 30000): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        c.setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        c.outputStream.use { it.write(body.toByteArray()) }
        if (c.responseCode in 200..299) c.inputStream.bufferedReader().readText() else null
    } catch (e: Exception) { null }
    // 带状态码与错误体的版本：登录等需要把服务器错误码翻成用户能懂的话
    fun postJsonFull(url: String, body: String, headers: Map<String, String> = emptyMap(),
                     timeoutMs: Int = 30000): Pair<Int, String>? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        c.setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        c.outputStream.use { it.write(body.toByteArray()) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        code to (stream?.bufferedReader()?.readText() ?: "")
    } catch (e: Exception) { null }
}

class DataRepo(private val ctx: Context) {
    val banksWords = HashMap<String, List<WordEntry>>()
    var core: Map<String, String> = emptyMap()
    var freq: Map<String, Int> = emptyMap()
    var dict: List<Array<String>>? = null
    private val extrasCache = HashMap<String, JSONObject?>()
    var wordLevel: Map<String, String> = emptyMap()

    private fun assetText(path: String) = ctx.assets.open(path).bufferedReader().readText()
    fun loadAll() {
        for (b in BANKS) banksWords[b.wordsKey] = parseWords(JSONArray(assetText("data/${b.file}")))
        val co = JSONObject(assetText("data/core-meanings.json"))
        core = co.keys().asSequence().associateWith { co.optString(it) }
        val fo = JSONObject(assetText("data/examfreq.json"))
        freq = fo.keys().asSequence().associateWith { fo.optInt(it) }
        rebuildLevels()
    }
    fun parseWords(arr: JSONArray): List<WordEntry> = (0 until arr.length()).map {
        val o = arr.optJSONObject(it) ?: JSONObject()
        WordEntry(o.optString("word"), o.optString("phonetic"), o.optString("pos"),
            o.optString("meaning"), o.optString("example"), o.optString("example_cn"),
            o.optBoolean("cet6_addition"))
    }.filter { it.word.isNotEmpty() }
    fun rebuildLevels() {
        val m = HashMap<String, String>()
        banksWords["cet6"]?.forEach { m[it.word.lowercase()] = "cet6" }
        banksWords["cet4"]?.forEach { m[it.word.lowercase()] = "cet4" }
        banksWords["cet4Full"]?.forEach { m[it.word.lowercase()] = "cet4" }
        banksWords["cet6Full"]?.forEach { m[it.word.lowercase()] = if (it.cet6Addition) "cet6" else "cet4" }
        wordLevel = m
    }
    fun loadDict(): List<Array<String>> {
        dict?.let { return it }
        val arr = JSONArray(assetText("data/dict.json"))
        val out = ArrayList<Array<String>>(arr.length())
        for (i in 0 until arr.length()) {
            val a = arr.optJSONArray(i) ?: continue
            out.add(arrayOf(a.optString(0), a.optString(1), a.optString(2), a.optString(3)))
        }
        dict = out; return out
    }
    fun dictExact(w: String): Array<String>? {
        val d = loadDict(); var lo = 0; var hi = d.size - 1
        while (lo <= hi) { val mid = (lo + hi) / 2; val c = d[mid][0].compareTo(w)
            if (c == 0) return d[mid] else if (c < 0) lo = mid + 1 else hi = mid - 1 }
        return null
    }
    fun extrasFor(word: String, level: String): JSONObject? {
        val list = banksWords[level] ?: return null
        val idx = list.indexOfFirst { it.word == word }; if (idx < 0) return null
        val file = "%s-%02d.json".format(level, idx / 500)
        if (!extrasCache.containsKey(file)) {
            extrasCache[file] = try { JSONObject(assetText("data/extras/$file")).optJSONObject("words") }
                catch (e: Exception) { null }
        }
        return extrasCache[file]?.optJSONObject(word)
    }
}

class Store(private val ctx: Context) {
    private fun f(name: String) = File(ctx.filesDir, name)
    fun read(name: String): String? = try { f(name).takeIf { it.exists() }?.readText() } catch (e: Exception) { null }
    fun write(name: String, text: String) {
        try { val tmp = f("$name.tmp"); tmp.writeText(text); tmp.renameTo(f(name)) } catch (e: Exception) { }
    }
    fun exists(name: String) = f(name).exists()
}

class AppData(val ctx: Context) {
    val repo = DataRepo(ctx); val store = Store(ctx)
    var state: JSONObject = defaultState()
    private var lastSavedBody = ""
    var prefs: JSONObject = JSONObject() // cet-theme/cet-palette/cet-haptics/cet-skip-splash/cet-article-cache/reported
    var articles: JSONObject = JSONObject() // date -> article
    var antCache: JSONObject = JSONObject()
    var extrasWeb: JSONObject = JSONObject()
    var migrationNote: String? = null

    fun defaultState(): JSONObject = JSONObject()
        .put("level", "cet4").put("bankId", "cet4-core").put("theme", "auto")
        .put("targets", JSONObject().put("newWords", 35).put("review", 105))
        .put("progress", JSONObject().apply { listOf("cet4", "cet6", "cet4Full", "cet6Full").forEach { put(it, JSONObject()) } })
        .put("days", JSONObject())

    fun loadNative(): Boolean {
        val s = store.read("state.json") ?: return false
        return try {
            state = JSONObject(s)
            prefs = JSONObject(store.read("prefs.json") ?: "{}")
            articles = JSONObject(store.read("articles.json") ?: "{}")
            antCache = JSONObject(store.read("ant.json") ?: "{}")
            extrasWeb = JSONObject(store.read("extras-web.json") ?: "{}")
            normalize(); true
        } catch (e: Exception) { false }
    }
    fun save() {
        // 顶层 days 合计重算
        val days = state.optJSONObject("days") ?: JSONObject().also { state.put("days", it) }
        for (k in days.keys()) {
            val d = days.optJSONObject(k) ?: continue
            val banks = d.optJSONObject("banks") ?: continue
            var nd = 0; var rd = 0; var qt = 0; var qc = 0
            for (bk in banks.keys()) { val r = banks.optJSONObject(bk) ?: continue
                nd += r.optInt("newDone"); rd += r.optInt("reviewDone")
                qt += r.optInt("quizTotal"); qc += r.optInt("quizCorrect") }
            d.put("newDone", nd).put("reviewDone", rd).put("quizTotal", qt).put("quizCorrect", qc)
        }
        // 内容未变不刷新时间戳（重复合并/导入保持幂等）
        val prevAt = state.optLong("updatedAt", 0L)
        state.remove("updatedAt")
        val body = state.toString()
        if (body != lastSavedBody) {
            state.put("updatedAt", System.currentTimeMillis()); lastSavedBody = body
        } else if (prevAt > 0) state.put("updatedAt", prevAt)
        if (prefs.optString("cet-sync-token").isNotBlank() &&
            prefs.optString("cet-sync-auto") != "off")
            prefs.put("cet-sync-queue", "pending") // 操作后异步同步队列
        store.write("state.json", state.toString())
        store.write("prefs.json", prefs.toString())
    }
    fun saveArticles() = store.write("articles.json", articles.toString())
    fun saveAnt() = store.write("ant.json", antCache.toString())
    fun saveExtrasWeb() = store.write("extras-web.json", extrasWeb.toString())

    fun normalize() {
        // 升级清理：旧版 AI 接入配置已移除，清本机残留密钥/接入点，不触碰学习进度
        prefs.remove("cet-doubao-key"); prefs.remove("cet-doubao-model")
        if (state.optJSONObject("targets") == null) state.put("targets", JSONObject().put("newWords", 35).put("review", 105))
        if (state.optJSONObject("progress") == null) state.put("progress", JSONObject())
        val prog = state.getJSONObject("progress")
        listOf("cet4", "cet6", "cet4Full", "cet6Full", "custom").forEach { if (prog.optJSONObject(it) == null) prog.put(it, JSONObject()) }
        if (state.optJSONArray("customWords") == null) state.put("customWords", JSONArray())
        if (state.optJSONObject("days") == null) state.put("days", JSONObject())
        var level = if (state.optString("level") == "cet6") "cet6" else "cet4"
        if (bankById(state.optString("bankId")) == null) state.put("bankId", "$level-core")
        level = currentBank().level; state.put("level", level)
        normalizeTargets(); migrateProgress()
        if (prefs.optString("cet-theme").isEmpty()) {
            val t = state.optString("theme")
            if (t == "light" || t == "dark") prefs.put("cet-theme", t)
        }
    }
    fun normalizeTargets() {
        val t = state.getJSONObject("targets"); var n = t.optInt("newWords", 0)
        if (n <= 0) { t.put("newWords", 35).put("review", 105); return }
        if (n > 100) { t.put("newWords", 100).put("review", 300); return }
        if (n >= 5 && n % 5 == 0) t.put("review", n * 3)
        else if (t.optInt("review", 0) <= 0) t.put("review", Math.round(n * 3.0).toInt())
    }
    fun migrateProgress() {
        val prog = state.getJSONObject("progress")
        for (pk in prog.keys()) { val rows = prog.optJSONObject(pk) ?: continue
            for (w in rows.keys()) { val r = rows.optJSONObject(w) ?: continue
                if (!r.has("unfamiliar") || r.opt("unfamiliar") !is Boolean) r.put("unfamiliar", r.optInt("wrong") > 0)
                if (r.opt("removeProg") !is Number) r.put("removeProg", 0)
                if (r.optString("firstSeen").isEmpty()) r.put("firstSeen", r.optString("lastDone"))
                if (r.opt("seenCount") !is Number) r.put("seenCount", if (r.optBoolean("seen")) 1 else 0)
                if (r.opt("correctCount") !is Number) r.put("correctCount", 0)
                val st = if (r.opt("stage") is Number) r.optInt("stage") else 0
                r.put("stage", st.coerceIn(0, 6))
            } }
    }
    fun currentBank(): Bank = bankById(state.optString("bankId"))
        ?: if (state.optString("level") == "cet6") BANKS[1] else BANKS[0]
    fun words(): List<WordEntry> = bookWords(currentBook())
    fun targetsNew() = state.getJSONObject("targets").optInt("newWords", 35)
    fun targetsReview() = state.getJSONObject("targets").optInt("review", 105)
    fun progRows(progKey: String = effProgKey()): JSONObject =
        state.getJSONObject("progress").optJSONObject(progKey) ?: JSONObject().also {
            state.getJSONObject("progress").put(progKey, it) }
    fun peek(word: String, progKey: String = effProgKey()): JSONObject? = progRows(progKey).optJSONObject(word)
    fun prog(word: String, progKey: String = effProgKey()): JSONObject {
        val rows = progRows(progKey)
        return rows.optJSONObject(word) ?: JSONObject()
            .put("stage", 0).put("next", "").put("wrong", 0).put("mastered", false)
            .put("seen", false).put("lastDone", "").put("firstSeen", "")
            .put("unfamiliar", false).put("removeProg", 0).put("seenCount", 0).put("correctCount", 0)
            .also { rows.put(word, it) }
    }
    fun dayObj(date: String): JSONObject {
        val days = state.getJSONObject("days")
        return days.optJSONObject(date) ?: JSONObject()
            .put("newDone", 0).put("reviewDone", 0).put("quizTotal", 0).put("quizCorrect", 0)
            .put("banks", JSONObject()).also { days.put(date, it) }
    }
    fun dayRec(date: String = todayStr()): JSONObject {
        val d = dayObj(date)
        var banks = d.optJSONObject("banks")
        if (banks == null) { banks = JSONObject(); d.put("banks", banks) }
        val id = if (currentBook().kind == "custom") "custom" else currentBank().id
        banks.optJSONObject(id)?.let { return it }
        val rec = JSONObject().put("newDone", 0).put("reviewDone", 0).put("quizTotal", 0).put("quizCorrect", 0)
        val topSum = d.optInt("newDone") + d.optInt("reviewDone") + d.optInt("quizTotal") + d.optInt("quizCorrect")
        if (banks.length() == 0 && topSum > 0 && id == state.optString("level") + "-core") {
            rec.put("newDone", d.optInt("newDone")).put("reviewDone", d.optInt("reviewDone"))
                .put("quizTotal", d.optInt("quizTotal")).put("quizCorrect", d.optInt("quizCorrect"))
        }
        banks.put(id, rec); return rec
    }
    fun counts(): IntArray { // total learned mastered unfamiliar due
        val ws = words(); var learned = 0; var mastered = 0; var unf = 0; var due = 0; val t = todayStr()
        for (w in ws) { val p = peek(w.word) ?: continue
            if (p.optBoolean("seen")) { learned++; if (p.optInt("stage") >= 6) mastered++
                val nx = p.optString("next"); if (p.optInt("stage") < 6 && nx.isNotEmpty() && nx <= t) due++ }
            if (p.optBoolean("unfamiliar")) unf++ }
        return intArrayOf(ws.size, learned, mastered, unf, due)
    }
    fun dueWords(): List<WordEntry> {
        val t = todayStr()
        return words().filter { val p = peek(it.word)
            p != null && p.optBoolean("seen") && p.optInt("stage") < 6 &&
            p.optString("next").isNotEmpty() && p.optString("next") <= t }
            .sortedWith(compareBy({ if (peek(it.word)?.optBoolean("unfamiliar") == true) 0 else 1 },
                { peek(it.word)?.optString("next") ?: "" }))
    }
    fun studyComplete(): Boolean {
        val rec = dayRec()
        return rec.optInt("newDone") >= targetsNew() &&
            (rec.optInt("reviewDone") >= targetsReview() || counts()[4] == 0)
    }
    fun hasActivity(date: String): Boolean {
        val d = state.getJSONObject("days").optJSONObject(date) ?: return false
        return d.optInt("newDone") + d.optInt("reviewDone") + d.optInt("quizTotal") > 0
    }
    fun streak(): Int {
        var start = if (hasActivity(todayStr())) 0 else -1
        if (!hasActivity(todayStr(start))) return 0
        var n = 0; while (hasActivity(todayStr(start - n))) n++
        return n
    }
    fun todayNewWords(date: String = todayStr()): List<String> {
        val d = state.getJSONObject("days").optJSONObject(date)
        val arr = d?.optJSONArray("newWordList")
        if (arr != null && arr.length() > 0)
            return (0 until arr.length()).map { arr.optString(it) }.distinct().take(60)
        val out = ArrayList<String>()
        for (b in BANKS + listOf(Bank("custom", "", "", "cet4", false, "custom", "custom", "", ""))) { val rows = progRows(b.progKey)
            for (w in rows.keys()) if (rows.optJSONObject(w)?.optString("firstSeen") == date && w !in out) out.add(w) }
        return out.take(60)
    }
    fun recordTodayNewWord(word: String) {
        val d = dayObj(todayStr())
        var arr = d.optJSONArray("newWordList")
        if (arr == null) { arr = JSONArray(); d.put("newWordList", arr) }
        val cur = (0 until arr.length()).map { arr.optString(it) }
        if (word !in cur && arr.length() < 60) arr.put(word)
    }
}
