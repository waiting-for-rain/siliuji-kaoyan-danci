package com.waitingforrain.cetvocab

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ===== 听力训练（v1.46 重构：宁少而全通）=====
// 单词听音=有道 dictvoice（真机已验证可用，不动）；短句/篇章/泛听改用
// Tatoeba 真人例句录音（CC BY 2.0 FR，署名作者，联网流式+本机缓存），
// 旧版三板块全靠设备 TTS，真机无英文语音包时全程没声——这是根因。
// 音频流失败/超时自动回退设备 TTS，不许点了没反应。非四六级真题，界面明示。
// 答错内部标记生疏并重置艾宾浩斯阶段、次日到期复习（生词本界面已移除，调度保留）。

// ---------- 设置读取 ----------
fun AppData.listenAutoUnknown() = prefs.optString("cet-listen-auto-unknown") != "off"
fun AppData.listenPreviewQuestions() = prefs.optString("cet-listen-preview-q") != "off"
fun AppData.listenAutoNext() = prefs.optString("cet-listen-auto-next") == "on"
fun AppData.listenRecordOn() = prefs.optString("cet-listen-record") != "off"
fun AppData.listenWaveOn() = prefs.optString("cet-listen-wave") != "off" && animOn()
fun AppData.listenAccent(): Int = if (prefs.optString("cet-listen-accent") == "uk") 1 else 2
fun AppData.listenSpeed(): Float =
    prefs.optString("cet-listen-speed").toFloatOrNull()?.coerceIn(0.75f, 1.5f) ?: 1f
fun AppData.listenGoalMin(): Int = prefs.optString("cet-listen-goal-min").toIntOrNull() ?: 15
fun AppData.listenGoalCount(): Int = prefs.optString("cet-listen-goal-count").toIntOrNull() ?: 20
fun AppData.listenIntervalSec(): Int = prefs.optString("cet-listen-interval").toIntOrNull() ?: 2
fun AppData.listenLoop() = prefs.optString("cet-listen-loop") == "on"
val LISTEN_SPEEDS = listOf(0.75f, 0.85f, 1f, 1.25f, 1.5f)

// ---------- 统计 / 历史 / 错题（state.listening，旧存档缺字段自动补）----------
fun AppData.listenRoot(): JSONObject {
    var r = state.optJSONObject("listening")
    if (r == null) { r = JSONObject(); state.put("listening", r) }
    if (r.optJSONObject("days") == null) r.put("days", JSONObject())
    if (r.optJSONArray("history") == null) r.put("history", JSONArray())
    if (r.optJSONArray("wrong") == null) r.put("wrong", JSONArray())
    return r
}
fun AppData.listenDay(date: String = todayStr()): JSONObject {
    val days = listenRoot().getJSONObject("days")
    return days.optJSONObject(date) ?: JSONObject()
        .put("seconds", 0).put("total", 0).put("correct", 0).put("audios", 0)
        .also { days.put(date, it) }
}
data class ListenStats(val seconds: Int, val total: Int, val correct: Int, val audios: Int) {
    val accuracy get() = if (total > 0) Math.round(correct * 100.0 / total).toInt() else -1
    val minutes get() = seconds / 60
}
fun AppData.listenStatsToday(): ListenStats {
    val d = listenDay()
    return ListenStats(d.optInt("seconds"), d.optInt("total"), d.optInt("correct"), d.optInt("audios"))
}
fun AppData.listenHistory(): List<JSONObject> {
    val a = listenRoot().optJSONArray("history") ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.reversed()
}
fun AppData.listenWrongWords(): List<String> {
    val a = listenRoot().optJSONArray("wrong") ?: return emptyList()
    return (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() }
}

// 听力答错/陌生：内部生疏标记 + 艾宾浩斯重置（阶段0、次日到期），无生词本界面。
// 返回是否真的写入。
fun AppData.markListenWrong(entry: WordEntry): Boolean {
    val root = listenRoot(); val wrong = root.getJSONArray("wrong")
    val cur = (0 until wrong.length()).map { wrong.optString(it) }
    if (entry.word !in cur) wrong.put(entry.word)
    var wrote = false
    if (listenAutoUnknown()) {
        val p = prog(entry.word); val t = todayStr()
        if (!p.optBoolean("seen")) { p.put("seen", true)
            if (p.optString("firstSeen").isEmpty()) p.put("firstSeen", t) }
        p.put("unfamiliar", true).put("removeProg", 0)
            .put("stage", 0).put("next", addDays(t, intervalDays(1)))
            .put("wrong", p.optInt("wrong") + 1)
        wrote = true
    }
    save(); return wrote
}
fun AppData.markListenKnown(entry: WordEntry) {
    val p = prog(entry.word); val t = todayStr()
    if (!p.optBoolean("seen")) { p.put("seen", true)
        if (p.optString("firstSeen").isEmpty()) p.put("firstSeen", t)
        p.put("stage", 1).put("next", addDays(t, intervalDays(1))) }
    p.put("correctCount", p.optInt("correctCount") + 1)
    save()
}
// 一次练习结算：时长/题数/正确/音频数进当日统计，历史留一条（上限60）
fun AppData.recordListening(kind: String, title: String, seconds: Int, total: Int,
                            correct: Int, audios: Int, wrongWords: List<String>) {
    val d = listenDay()
    d.put("seconds", d.optInt("seconds") + max(0, seconds))
        .put("total", d.optInt("total") + total)
        .put("correct", d.optInt("correct") + correct)
        .put("audios", d.optInt("audios") + audios)
    val hist = listenRoot().getJSONArray("history")
    hist.put(JSONObject().put("date", todayStr()).put("kind", kind).put("title", title)
        .put("seconds", seconds).put("total", total).put("correct", correct)
        .put("wrong", JSONArray(wrongWords)))
    while (hist.length() > 60) hist.remove(0)
    save()
}

// ---------- 素材派生 ----------
fun AppData.listenPool(source: String, includeUnfamiliar: Boolean): List<WordEntry> {
    val base = when (source) {
        "due" -> dueWords()
        "unfamiliar" -> wordbookEntries("unfamiliar")
        "cet4" -> bookWords(bookById("cet4-core")!!)
        "cet6" -> bookWords(bookById("cet6-core")!!)
        "freq" -> bookWords(bookById(if (currentBook().level == "cet6") "cet6-freq" else "cet4-freq")!!)
        "wrong" -> listenWrongWords().map { resolveEntry(this, it) }
        else -> words()
    }
    if (!includeUnfamiliar || source == "unfamiliar") return base
    val seen = base.map { it.word }.toSet()
    return base + wordbookEntries("unfamiliar").filter { it.word !in seen }
}
fun AppData.sentencePool(): List<WordEntry> =
    words().filter { it.example.length in 25..140 && it.exampleCn.isNotEmpty() }
        .sortedByDescending { repo.freq[it.word.lowercase()] ?: 0 }

data class ListenQuestion(val stem: String, val options: List<String>, val answer: String,
                          val explain: String, val keyWord: String)
data class ListenPassage(val id: String, val category: String, val title: String,
    val sentences: List<String>, val translation: List<String>,
    val questions: List<ListenQuestion>, val keyWords: List<WordEntry>, val sourceNote: String)

// 篇章练习素材：词库高频词例句组合（短对话为问答式拼接），明确标注非真题。
// 题目由素材本身派生：细节词义/填空，解析给出处句，不编造考点结论。
fun AppData.makePassages(category: String): List<ListenPassage> {
    val pool = sentencePool()
    if (pool.size < 8) return emptyList()
    val seedBase = (todayStr() + category).hashCode()
    return (0 until 3).map { idx ->
        val rnd = kotlin.random.Random(seedBase + idx * 7919)
        val n = when (category) { "short" -> 4; "long" -> 8; "lecture" -> 10; else -> 6 }
        val picked = pool.shuffled(rnd).take(n)
        val sentences = picked.mapIndexed { i, w ->
            if (category == "short" || category == "long")
                (if (i % 2 == 0) "Woman: " else "Man: ") + w.example
            else w.example }
        val questions = picked.take(3).map { w ->
            val distract = pool.filter { it.word != w.word }.shuffled(rnd).take(3)
                .map { shortMeaning(this, it) }.filter { it.isNotEmpty() }
            ListenQuestion("What does the word “${w.word}” mean in the passage?",
                (listOf(shortMeaning(this, w)) + distract).shuffled(rnd),
                shortMeaning(this, w),
                "出处句：${w.example}（${w.exampleCn}）", w.word)
        }
        ListenPassage("$category-$idx", category,
            when (category) { "short" -> "短对话练习 ${idx + 1}"; "long" -> "长对话练习 ${idx + 1}"
                "lecture" -> "讲座篇章练习 ${idx + 1}"; else -> "短文理解练习 ${idx + 1}" },
            sentences, picked.map { it.exampleCn }, questions, picked,
            "练习素材：由词库高频词例句组合、设备语音朗读，非四六级真题录音")
    }
}

// ---------- 播放引擎（单词有道音频可缓存 / 句子设备 TTS / 倍速 / 进度）----------
object ListenAudio {
    var speed = 1f
    var playing = false; private set
    var progress = 0f; private set // 0..1（TTS 为估算）
    var label = ""; private set
    var currentKey = ""; private set // 当前播放条目标识，控件据此判断是续播还是新播
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeak: (() -> Unit)? = null
    private var gen = 0
    private var startedAt = 0L; private var estMs = 1L; private var pausedAt = 0L
    private var lastText = ""; private var lastType = 2
    private var pauseRequested = false
    private var onDone: (() -> Unit)? = null

    fun cacheFile(ctx: Context, word: String, type: Int): File {
        val dir = File(ctx.filesDir, "listening-cache").apply { mkdirs() }
        return File(dir, "${word.lowercase()}-$type.mp3")
    }
    fun isCached(ctx: Context, word: String, type: Int) = cacheFile(ctx, word, type).length() > 1024
    // 离线缓存：下载单词音频到本机（IO 线程调用）
    fun downloadWord(ctx: Context, word: String, type: Int): Boolean {
        val f = cacheFile(ctx, word, type)
        if (f.length() > 1024) return true
        return try {
            val url = "https://dict.youdao.com/dictvoice?audio=" +
                URLEncoder.encode(word, "UTF-8") + "&type=" + type
            val bytes = URL(url).openConnection().apply {
                connectTimeout = 12000; readTimeout = 12000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }.getInputStream().use { it.readBytes() }
            if (bytes.size > 1024) { f.writeBytes(bytes); true } else false
        } catch (e: Exception) { false }
    }
    fun cachedCount(ctx: Context): Int =
        File(ctx.filesDir, "listening-cache").listFiles()?.count { it.length() > 1024 } ?: 0

    // TTS 初始化是异步的：旧版创建后立刻 speak()，引擎未就绪时朗读被直接丢弃
    // （真机「除短句外全没声音」主因之一：先点的板块全丢，短句时引擎已就绪）。
    // 现就绪前排队最新一条，onInit 成功后立刻播。
    private fun ensureTts(ctx: Context) {
        if (tts == null) tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val p = pendingSpeak; pendingSpeak = null; p?.invoke()
            }
        }
    }
    // 长文分段：单条 utterance 过长会被引擎拒绝/截断，按句切成 ≤450 字小段排队朗读
    fun chunkText(text: String, maxLen: Int = 450): List<String> {
        val clean = text.replace(Regex("\\*\\*"), "").trim()
        if (clean.length <= maxLen) return listOf(clean)
        val parts = clean.split(Regex("(?<=[.!?。！？])\\s+")).filter { it.isNotBlank() }
        val out = ArrayList<String>(); var cur = ""
        for (part in parts) {
            var rest = part
            while (rest.length > maxLen) {
                if (cur.isNotEmpty()) { out.add(cur); cur = "" }
                out.add(rest.substring(0, maxLen)); rest = rest.substring(maxLen)
            }
            if (cur.length + rest.length + 1 > maxLen) { out.add(cur); cur = rest }
            else cur = if (cur.isEmpty()) rest else "$cur $rest"
        }
        if (cur.isNotBlank()) out.add(cur)
        return out.ifEmpty { listOf(clean) }
    }
    fun playWord(ctx: Context, word: String, type: Int, done: () -> Unit = {}) {
        stopInternal(); val g = ++gen; label = word; currentKey = "word:$word"; onDone = done
        lastText = word; lastType = type; pauseRequested = false; playing = true; progress = 0f
        val mp = MediaPlayer(); player = mp
        var prepared = false; var fellBack = false
        fun fallback() {
            if (fellBack || g != gen) return; fellBack = true
            try { mp.release() } catch (e: Exception) { }
            if (player === mp) player = null
            if (pauseRequested) { playing = false; return }
            speak(ctx, word, type, done)
        }
        try {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            val cached = cacheFile(ctx, word, type)
            if (cached.length() > 1024) mp.setDataSource(cached.absolutePath)
            else mp.setDataSource("https://dict.youdao.com/dictvoice?audio=" +
                URLEncoder.encode(word, "UTF-8") + "&type=" + type)
            mp.setOnPreparedListener { if (g == gen) {
                prepared = true
                try { it.playbackParams = it.playbackParams.setSpeed(speed) } catch (e: Exception) { }
                estMs = max(1, it.duration).toLong(); startedAt = System.currentTimeMillis()
                if (pauseRequested) playing = false else { playing = true; it.start() } } }
            mp.setOnCompletionListener { if (g == gen) { playing = false; progress = 1f; done() } }
            mp.setOnErrorListener { _, _, _ -> fallback(); true }
            mp.prepareAsync()
            // 有道音频加载超时兜底：旧版 prepare 卡住时既不报错也不出声，
            // 4 秒未就绪直接切设备 TTS（与短句同一条已验证路径）
            Handler(Looper.getMainLooper()).postDelayed({
                if (!prepared && g == gen) fallback() }, 4000)
        } catch (e: Exception) { fallback() }
    }
    // 真人录音流式播放（Tatoeba）：缓存命中播本地，否则流式播并后台存一份；
    // 7 秒未就绪/报错回退设备 TTS，绝不静默没声。
    fun playUrl(ctx: Context, url: String, key: String, fallbackText: String,
                type: Int, done: () -> Unit = {}) {
        stopInternal(); val g = ++gen; label = fallbackText; currentKey = key
        lastText = fallbackText; lastType = type; onDone = done; pauseRequested = false
        val cache = File(File(ctx.filesDir, "listening-cache").apply { mkdirs() },
            "url-" + url.hashCode().toString().replace("-", "n") + ".mp3")
        val mp = MediaPlayer(); player = mp
        var prepared = false; var fellBack = false
        fun fallback() {
            if (fellBack || g != gen) return; fellBack = true
            try { mp.release() } catch (e: Exception) { }
            if (player === mp) player = null
            if (pauseRequested) { playing = false; return }
            speak(ctx, fallbackText, type, done)
        }
        try {
            mp.setAudioAttributes(android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            if (cache.length() > 1024) mp.setDataSource(cache.absolutePath)
            else {
                mp.setDataSource(url)
                Thread {
                    try {
                        val bytes = URL(url).openConnection().apply {
                            connectTimeout = 12000; readTimeout = 12000
                            setRequestProperty("User-Agent", "Mozilla/5.0")
                        }.getInputStream().use { it.readBytes() }
                        if (bytes.size > 1024) {
                            val tmp = File(cache.absolutePath + ".tmp")
                            tmp.writeBytes(bytes); tmp.renameTo(cache) }
                    } catch (e: Exception) { }
                }.start()
            }
            mp.setOnPreparedListener { if (g == gen) {
                prepared = true
                try { it.playbackParams = it.playbackParams.setSpeed(speed) } catch (e: Exception) { }
                estMs = max(1, it.duration).toLong(); startedAt = System.currentTimeMillis()
                if (pauseRequested) playing = false else { playing = true; it.start() } } }
            mp.setOnCompletionListener { if (g == gen) { playing = false; progress = 1f; done() } }
            mp.setOnErrorListener { _, _, _ -> fallback(); true }
            playing = true; progress = 0f
            mp.prepareAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                if (!prepared && g == gen) fallback() }, 7000)
        } catch (e: Exception) { fallback() }
    }
    // 整句朗读（v1.47）：网络整句音频优先（百度 gettts→有道短句→设备 TTS），
    // 手机无英文 TTS 时旧版静默无声；分段逐段播，done 只在全部播完/彻底失败时回调一次。
    fun speak(ctx: Context, text: String, type: Int, done: () -> Unit = {}) {
        stopInternal(); val g = ++gen; label = text; currentKey = "tts:$text"; pauseRequested = false
        lastText = text; lastType = type; onDone = done
        playing = true; progress = 0f
        estMs = max(800L, (text.length * 62L / speed).toLong())
        startedAt = System.currentTimeMillis()
        playSentenceChunks(ctx, sentenceChunks(text), 0, type, g, done)
    }
    private fun playSentenceChunks(ctx: Context, chunks: List<String>, idx: Int,
                                   type: Int, g: Int, done: () -> Unit) {
        if (g != gen) return
        if (idx >= chunks.size) { playing = false; progress = 1f; done(); return }
        val chunk = chunks[idx]
        val cache = sentenceCacheFile(ctx, chunk, type)
        val sources: List<String?> =
            (if (cache.length() > 1024) listOf<String?>(null) else emptyList()) +
                sentenceAudioUrls(chunk, type)
        fun attempt(srcIdx: Int) {
            if (g != gen) return
            if (srcIdx >= sources.size) { // 网络全失败：剩余文本设备 TTS 兜底
                if (pauseRequested) { playing = false; return }
                speakTts(ctx, chunks.drop(idx).joinToString(" "), type, g, done); return }
            try { player?.release() } catch (e: Exception) { }
            val mp = MediaPlayer(); player = mp
            var prepared = false; var settled = false
            fun fail() {
                if (settled || g != gen) return; settled = true
                try { mp.release() } catch (e: Exception) { }
                if (player === mp) player = null
                attempt(srcIdx + 1)
            }
            try {
                mp.setAudioAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                val src = sources[srcIdx]
                if (src == null) mp.setDataSource(cache.absolutePath)
                else { mp.setDataSource(src); cacheSentenceAudio(ctx, src, chunk, type) }
                mp.setOnPreparedListener { if (g == gen) {
                    prepared = true
                    try { it.playbackParams = it.playbackParams.setSpeed(speed) } catch (e: Exception) { }
                    estMs = max(1, it.duration).toLong(); startedAt = System.currentTimeMillis()
                    if (pauseRequested) playing = false else { playing = true; it.start() } } }
                mp.setOnCompletionListener {
                    if (g == gen && !settled) { settled = true
                        playSentenceChunks(ctx, chunks, idx + 1, type, g, done) } }
                mp.setOnErrorListener { _, _, _ -> fail(); true }
                mp.prepareAsync()
                Handler(Looper.getMainLooper()).postDelayed({
                    if (!prepared && g == gen) fail() }, 6000)
            } catch (e: Exception) { fail() }
        }
        attempt(0)
    }
    private fun speakTts(ctx: Context, text: String, type: Int, g: Int, done: () -> Unit) {
        label = text; currentKey = "tts:$text"
        lastText = text; lastType = type; onDone = done
        ensureTts(ctx)
        estMs = max(800L, (text.length * 62L / speed).toLong())
        startedAt = System.currentTimeMillis(); playing = true; progress = 0f
        fun doSpeak() {
            if (g != gen) return
            try {
                val loc = if (type == 1) java.util.Locale.UK else java.util.Locale.US
                val r = tts?.setLanguage(loc)
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                    tts?.language = java.util.Locale.ENGLISH
                tts?.setSpeechRate(speed)
                val chunks = chunkText(text)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { }
                    override fun onDone(id: String?) {
                        if (id == "listen-$g-${chunks.size - 1}")
                            Handler(Looper.getMainLooper()).post {
                                if (g == gen) { playing = false; progress = 1f; done() } } }
                    @Deprecated("deprecated") override fun onError(id: String?) {
                        Handler(Looper.getMainLooper()).post {
                            if (g == gen) { playing = false; done() } } }
                })
                chunks.forEachIndexed { i, chunk ->
                    tts?.speak(chunk,
                        if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                        null, "listen-$g-$i")
                }
            } catch (e: Exception) { playing = false; done() }
        }
        if (ttsReady) doSpeak() else pendingSpeak = { doSpeak() }
    }
    fun tick(): Float {
        val mp = player
        progress = when {
            mp != null && estMs > 0 -> try {
                (mp.currentPosition.toFloat() / estMs).coerceIn(0f, 1f) } catch (e: Exception) { progress }
            playing -> ((System.currentTimeMillis() - startedAt).toFloat() / estMs).coerceIn(0f, 1f)
            else -> progress
        }
        return progress
    }
    fun pause() {
        pauseRequested = true
        try { player?.pause() } catch (e: Exception) { }
        try { tts?.stop() } catch (e: Exception) { } // TTS 无暂停：停在当前估算进度，继续时从该处重读
        pendingSpeak = null; pausedAt = System.currentTimeMillis(); playing = false
    }
    fun resume(ctx: Context) {
        pauseRequested = false
        val mp = player
        if (mp != null) { try { mp.start(); playing = true; return } catch (e: Exception) { } }
        if (lastText.isNotEmpty()) {
            val from = (progress * lastText.length).toInt().coerceIn(0, lastText.length - 1)
            val cut = lastText.indexOf(' ', from).let { if (it < 0) from else it + 1 }
            speak(ctx, lastText.substring(cut), lastType, onDone ?: {})
        }
    }
    // 拖动进度：单词音频真 seek；TTS 按比例从对应词重读
    fun seek(ctx: Context, frac: Float) {
        val mp = player
        if (mp != null && estMs > 0) {
            try { mp.seekTo((frac * estMs).toInt()); progress = frac; return } catch (e: Exception) { }
        }
        if (lastText.isNotEmpty()) {
            progress = frac
            val from = (frac * lastText.length).toInt().coerceIn(0, lastText.length - 1)
            val cut = lastText.lastIndexOf(' ', from).let { if (it < 0) 0 else it + 1 }
            speak(ctx, lastText.substring(cut), lastType, onDone ?: {})
        }
    }
    private fun stopInternal() {
        try { player?.stop(); player?.release() } catch (e: Exception) { }
        player = null
        try { tts?.stop() } catch (e: Exception) { }
        playing = false
    }
    fun stop() { gen++; pendingSpeak = null; pauseRequested = false; stopInternal(); progress = 0f; label = ""; currentKey = "" }
}

// ---------- Tatoeba 真人例句（CC BY 2.0 FR，署名作者，联网流式+缓存）----------
data class TatoebaItem(val id: Int, val en: String, val cn: String, val author: String) {
    val audioUrl get() = "https://audio.tatoeba.org/sentences/eng/$id.mp3"
}
object TatoebaBank {
    private var cache: List<TatoebaItem>? = null
    fun load(ctx: Context): List<TatoebaItem> {
        cache?.let { return it }
        val list = try {
            val text = ctx.assets.open("data/tatoeba.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(text)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                TatoebaItem(o.optInt("id"), o.optString("en"), o.optString("cn"),
                    o.optString("author").ifEmpty { "Tatoeba contributor" })
            }.filter { it.id > 0 && it.en.isNotEmpty() && it.cn.isNotEmpty() }
        } catch (e: Exception) { emptyList() }
        cache = list; return list
    }
}
fun playTatoeba(ctx: Context, item: TatoebaItem, done: () -> Unit = {}) =
    ListenAudio.playUrl(ctx, item.audioUrl, "tatoeba:${item.id}", item.en, 2, done)
fun markSentenceWrong(data: AppData, item: TatoebaItem) {
    val kw = item.en.lowercase().split(Regex("[^a-z']+"))
        .filter { it.length >= 5 }.maxByOrNull { it.length } ?: return
    data.markListenWrong(resolveEntry(data, kw.trim('\'')))
}

@Composable
fun SpeedRow(ui: Ui, data: AppData, holder: Holder, onPick: (Float) -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LISTEN_SPEEDS.forEach { s ->
            Chip(ui, "${s}x", abs(data.listenSpeed() - s) < 0.01f, hapticsOn(data),
                modifier = Modifier.weight(1f)) {
                data.prefs.put("cet-listen-speed", s.toString()); data.save()
                ListenAudio.speed = s; AmbientQueue.speed = s; onPick(s); holder.bump() }
        }
    }
}

@Composable
fun CnOptions(ui: Ui, data: AppData, options: List<String>, answer: String,
              picked: String?, judged: Boolean?, onPick: (String) -> Unit) {
    options.forEach { opt ->
        val isPicked = picked == opt
        LiquidSurface(ui, Modifier.fillMaxWidth().padding(bottom = 8.dp).height(54.dp)
            .testTag("cnOption"),
            radius = 999.dp, selected = isPicked, hapticsOn = hapticsOn(data),
            onClick = { if (judged == null) onPick(opt) }) {
            Text(opt + when { judged != null && opt == answer -> "  ✓"
                    isPicked && judged == false -> "  ✕"; else -> "" },
                fontSize = 15.sp, color = ui.buttonInk, maxLines = 2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
    }
}

// ---------- 短句训练（真人句：听句选意思，一屏答完）----------
@Composable
fun SentenceQuiz(ui: Ui, data: AppData, holder: Holder) {
    val ctx = LocalContext.current
    val items = remember(holder.listenRun) { TatoebaBank.load(ctx).shuffled().take(10) }
    var idx by remember(holder.listenRun) { mutableIntStateOf(0) }
    var picked by remember(holder.listenRun) { mutableStateOf<String?>(null) }
    var judged by remember(holder.listenRun) { mutableStateOf<Boolean?>(null) }
    var correct by remember(holder.listenRun) { mutableIntStateOf(0) }
    var reveal by remember(holder.listenRun) { mutableStateOf(false) }
    var playingUi by remember { mutableStateOf(false) }
    val startedAt = remember(holder.listenRun) { System.currentTimeMillis() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { while (true) { delay(250); playingUi = ListenAudio.playing } }
    if (items.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            PageHead(ui, data, "短句训练") { holder.screen = "main"; holder.tab = "listen"; holder.bump() }
            Text("素材加载失败。", color = ui.muted) }
        return
    }
    val item = items[idx]
    val options = remember(holder.listenRun, idx) {
        val distract = TatoebaBank.load(ctx).filter { it.cn != item.cn }
            .shuffled(kotlin.random.Random(item.id)).distinctBy { it.cn }.take(3).map { it.cn }
        (listOf(item.cn) + distract).shuffled(kotlin.random.Random(item.id * 7)) }
    fun play() { ListenAudio.speed = data.listenSpeed(); playTatoeba(ctx, item) }
    LaunchedEffect(holder.listenRun, idx) { play() }
    fun finish() {
        data.recordListening("sentence", "短句训练 · 真人例句",
            ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
            items.size, correct, items.size, emptyList())
        holder.listen = ListenSession("sentence", "blind", "短句训练", emptyList())
            .apply { total = items.size; this.correct = correct }
        holder.passage = null; holder.screen = "listenReview"; holder.bump()
    }
    fun next() {
        ListenAudio.stop()
        if (idx + 1 >= items.size) finish()
        else { idx++; picked = null; judged = null; reveal = false }
    }
    fun judge(opt: String) {
        if (judged != null) return
        picked = opt; val ok = opt == item.cn; judged = ok; reveal = true
        if (ok) { correct++
            val at = idx; scope.launch { delay(900)
                if (idx == at && judged == true) next() } }
        else markSentenceWrong(data, item)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 4.dp)) {
        PageHead(ui, data, "短句训练") {
            ListenAudio.stop(); holder.screen = "main"; holder.tab = "listen"; holder.bump() }
        Text("第 ${idx + 1} / ${items.size} 题 · 已对 $correct 题 · Tatoeba CC BY · ${item.author}",
            color = ui.muted, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        ProgressBar(ui, (idx + 1).toFloat() / items.size)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            CircleBtn(ui, if (playingUi) "⏸" else "▶", 72, hapticsOn(data)) {
                if (playingUi) ListenAudio.pause() else play() }
            Spacer(Modifier.width(16.dp))
            Chip(ui, "重播", false, hapticsOn(data)) { play() }
            Spacer(Modifier.width(8.dp))
            Chip(ui, if (reveal) "藏原文" else "看原文", reveal, hapticsOn(data)) { reveal = !reveal }
        }
        Spacer(Modifier.height(12.dp))
        SpeedRow(ui, data, holder)
        Spacer(Modifier.height(16.dp))
        Text("选意思", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(10.dp))
        CnOptions(ui, data, options, item.cn, picked, judged) { judge(it) }
        Box(Modifier.fillMaxWidth().height(58.dp), contentAlignment = Alignment.CenterStart) {
            if (reveal) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.en, fontFamily = PrintFont, fontSize = 15.sp, color = ui.ink, maxLines = 2)
                    Text(item.cn, fontSize = 13.sp, color = ui.muted, maxLines = 1) }
                ExampleStarBtn(ui, data, holder, "", item.en, item.cn) }
            else Text("", fontSize = 13.sp, color = ui.muted)
        }
        Spacer(Modifier.weight(1f))
        PrimaryBtn(ui, if (idx + 1 >= items.size) "完成看复盘" else "下一题",
            Modifier.fillMaxWidth(), enabled = judged != null, hapticsOn = hapticsOn(data)) { next() }
        Spacer(Modifier.height(14.dp))
    }
}

// ---------- 篇章练习（连听 5 句真人录音，逐题选意思，一屏）----------
@Composable
fun PassageQuiz(ui: Ui, data: AppData, holder: Holder) {
    val ctx = LocalContext.current
    val items = remember(holder.listenRun) { TatoebaBank.load(ctx).shuffled().take(5) }
    var qIdx by remember(holder.listenRun) { mutableIntStateOf(0) }
    var picked by remember(holder.listenRun) { mutableStateOf<String?>(null) }
    var judged by remember(holder.listenRun) { mutableStateOf<Boolean?>(null) }
    var correct by remember(holder.listenRun) { mutableIntStateOf(0) }
    var playingAll by remember(holder.listenRun) { mutableStateOf(false) }
    var playingUi by remember { mutableStateOf(false) }
    val startedAt = remember(holder.listenRun) { System.currentTimeMillis() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { while (true) { delay(250); playingUi = ListenAudio.playing } }
    if (items.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            PageHead(ui, data, "篇章练习") { holder.screen = "main"; holder.tab = "listen"; holder.bump() }
            Text("真人例句素材加载失败。", color = ui.muted) }
        return
    }
    val item = items[qIdx]
    val options = remember(holder.listenRun, qIdx) {
        val distract = TatoebaBank.load(ctx).filter { it.cn != item.cn }
            .shuffled(kotlin.random.Random(item.id + 3)).distinctBy { it.cn }.take(3).map { it.cn }
        (listOf(item.cn) + distract).shuffled(kotlin.random.Random(item.id * 11)) }
    fun playOne(i: Int, chain: Boolean = false) {
        ListenAudio.speed = data.listenSpeed()
        playTatoeba(ctx, items[i]) {
            if (chain && playingAll) {
                if (i + 1 < items.size) playOne(i + 1, true) else playingAll = false } }
    }
    LaunchedEffect(holder.listenRun) { playingAll = true; playOne(0, true) }
    fun finish() {
        data.recordListening("passage", "篇章练习 · 真人例句组",
            ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
            items.size, correct, items.size, emptyList())
        holder.listen = ListenSession("passage", "group", "篇章练习", emptyList())
            .apply { total = items.size; this.correct = correct }
        holder.passage = null; holder.screen = "listenReview"; holder.bump()
    }
    fun next() {
        ListenAudio.stop(); playingAll = false
        if (qIdx + 1 >= items.size) finish()
        else { qIdx++; picked = null; judged = null }
    }
    fun judge(opt: String) {
        if (judged != null) return
        picked = opt; val ok = opt == item.cn; judged = ok
        if (ok) { correct++; val at = qIdx
            scope.launch { delay(900); if (qIdx == at && judged == true) next() } }
        else markSentenceWrong(data, item)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 4.dp)) {
        PageHead(ui, data, "篇章练习") {
            ListenAudio.stop(); holder.screen = "main"; holder.tab = "listen"; holder.bump() }
        Text("第 ${qIdx + 1}/${items.size} 题 · Tatoeba CC BY",
            color = ui.muted, fontSize = 13.sp, maxLines = 2)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleBtn(ui, if (playingUi) "⏸" else "▶", 60, hapticsOn(data)) {
                if (playingUi) { ListenAudio.pause(); playingAll = false }
                else { playingAll = true; playOne(qIdx, true) } }
            PrimaryBtn(ui, "从头连听整组", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                playingAll = true; playOne(0, true) }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEachIndexed { i, _ ->
                Chip(ui, "第${i + 1}句", i == qIdx, hapticsOn(data),
                    modifier = Modifier.weight(1f)) { playingAll = false; playOne(i) } }
        }
        Spacer(Modifier.height(10.dp))
        SpeedRow(ui, data, holder)
        Spacer(Modifier.height(14.dp))
        Text("第 ${qIdx + 1} 句 · 选意思", fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(10.dp))
        CnOptions(ui, data, options, item.cn, picked, judged) { judge(it) }
        Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.CenterStart) {
            if (judged != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.en, fontFamily = PrintFont, fontSize = 15.sp, color = ui.ink, maxLines = 2)
                    Text("${item.author}", fontSize = 12.sp, color = ui.muted) }
                ExampleStarBtn(ui, data, holder, "", item.en, item.cn) }
            else Text("", fontSize = 13.sp, color = ui.muted)
        }
        Spacer(Modifier.weight(1f))
        PrimaryBtn(ui, if (qIdx + 1 >= items.size) "完成看复盘" else "下一题",
            Modifier.fillMaxWidth(), enabled = judged != null, hapticsOn = hapticsOn(data)) { next() }
        Spacer(Modifier.height(14.dp))
    }
}

// ---------- 泛听前台播放（不允许后台播放，2026-12-26 用户定）----------
// 只在前台、停留在泛听页时播放：切后台/锁屏/离开听力页直接打断停止，
// 播放状态回停止，回到前台不自动续播，用户重新点播放从当前条目开头播。
// 无前台服务、无播放通知、无锁屏/耳机线控。
object AmbientQueue {
    var items: List<Pair<String, String>> = emptyList() // title to text
    var urls: List<String> = emptyList() // 与 items 平行的真人录音地址（可空）
    var index = 0; var playing = false; var speed = 1f; var type = 2
    var subtitleOn = true; var loop = false; var timerMin = 0
    val current get() = items.getOrNull(index)
}
private val ambientHandler = Handler(Looper.getMainLooper())
private var ambientTimer: Runnable? = null
private fun armAmbientTimer() {
    ambientTimer?.let { ambientHandler.removeCallbacks(it) }
    if (AmbientQueue.timerMin > 0) {
        ambientTimer = Runnable { interruptAllAudio() }
        ambientHandler.postDelayed(ambientTimer!!, AmbientQueue.timerMin * 60_000L)
    }
}
fun ambientPlay(ctx: Context) {
    val cur = AmbientQueue.current ?: return
    AmbientQueue.playing = true
    ListenAudio.speed = AmbientQueue.speed
    val url = AmbientQueue.urls.getOrNull(AmbientQueue.index).orEmpty()
    if (url.isNotEmpty())
        ListenAudio.playUrl(ctx, url, "ambient:${AmbientQueue.index}", cur.second,
            AmbientQueue.type) { ambientNext(ctx, 1) }
    else ListenAudio.speak(ctx, cur.second, AmbientQueue.type) { ambientNext(ctx, 1) }
    armAmbientTimer()
}
// 页内暂停：停当前朗读，状态回停止；再点播放从当前条目开头播（不续播半句）
fun ambientPause() {
    AmbientQueue.playing = false
    ambientTimer?.let { ambientHandler.removeCallbacks(it) }
    ListenAudio.stop()
}
fun ambientNext(ctx: Context, dir: Int) {
    val n = AmbientQueue.items.size; if (n == 0) { ambientPause(); return }
    var i = AmbientQueue.index + dir
    if (i >= n) { if (AmbientQueue.loop) i = 0 else { ambientPause(); return } }
    if (i < 0) i = 0
    AmbientQueue.index = i
    ambientPlay(ctx) // 上下条点了就播，不再停在「已暂停」
}
// 切后台/锁屏/离页：直接打断停止全部音频（泛听/单词/短句/篇章朗读全算），不续播
fun interruptAllAudio() {
    AmbientQueue.playing = false
    ambientTimer?.let { ambientHandler.removeCallbacks(it) }
    ListenAudio.stop()
    Audio.stop()
}

// ---------- 练习会话 ----------
class ListenSession(val kind: String, val mode: String, val title: String,
                    val entries: List<WordEntry>) {
    var idx = 0; var picked: String? = null; var revealed = false
    var correct = 0; var total = 0; var settled = false
    var input = ""; var hintOn = false; var judged: Boolean? = null
    val wrongWords = ArrayList<String>()
    val startedAt = System.currentTimeMillis()
    val current get() = entries.getOrNull(idx)
    fun optionsFor(data: AppData, e: WordEntry): List<String> {
        val rnd = kotlin.random.Random(e.word.hashCode() + idx * 131)
        val distract = data.words().filter { it.word != e.word }.shuffled(rnd)
            .take(3).map { it.word }
        return (listOf(e.word) + distract).shuffled(rnd)
    }
}
class PassageSession(val passage: ListenPassage) {
    val answers = HashMap<Int, String>()
    var submitted = false; var revealedText = false
    val bookmarks = ArrayList<Float>()
    val startedAt = System.currentTimeMillis()
    val correct get() = passage.questions.count { answers[passage.questions.indexOf(it)] == it.answer }
}

@Composable
fun Waveform(ui: Ui, playing: Boolean, waveOn: Boolean) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, waveOn) {
        while (playing && waveOn) { delay(90); t += 0.35f }
    }
    Canvas(Modifier.fillMaxWidth().height(44.dp)) {
        val bars = 36; val gap = size.width / bars
        for (i in 0 until bars) {
            val amp = if (playing && waveOn)
                0.25f + 0.55f * abs(sin(t + i * 0.55f)) * (0.5f + 0.5f * sin(i * 0.3f))
            else 0.18f
            val h = size.height * amp
            drawLine(ui.accent.copy(alpha = 0.55f),
                Offset(gap * i + gap / 2, (size.height - h) / 2),
                Offset(gap * i + gap / 2, (size.height + h) / 2), strokeWidth = 4f)
        }
    }
}

// 音频控件：播放/暂停、进度拖动、倍速、英美音（练习页与篇章页共用）
@Composable
fun ListenControls(ui: Ui, data: AppData, holder: Holder,
                   onPlay: () -> Unit, onNext: (() -> Unit)? = null,
                   onPrev: (() -> Unit)? = null, playKey: String = "") {
    val ctx = LocalContext.current
    var frac by remember { mutableFloatStateOf(0f) }
    var playingUi by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) { delay(200); frac = ListenAudio.tick(); playingUi = ListenAudio.playing }
    }
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(2.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    val f = (change.position.x / size.width).coerceIn(0f, 1f)
                    frac = f; ListenAudio.seek(ctx, f)
                }
            }) {
            Box(Modifier.fillMaxWidth().height(6.dp).align(Alignment.Center)
                .clip(RoundedCornerShape(999.dp))
                .background(if (ui.dark) Color.White.copy(alpha = 0.14f)
                            else Color.Black.copy(alpha = 0.08f))) {
                Box(Modifier.fillMaxWidth(frac.coerceIn(0.01f, 1f)).fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp)).background(ui.accent))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            if (onPrev != null) CircleBtn(ui, "⏮", 48, hapticsOn(data)) { onPrev() }
            else Spacer(Modifier.width(48.dp))
            CircleBtn(ui, if (playingUi) "⏸" else "▶", 64, hapticsOn(data)) {
                if (playingUi) ListenAudio.pause()
                else if (playKey.isNotEmpty() && ListenAudio.currentKey == playKey &&
                    ListenAudio.progress in 0.01f..0.98f)
                    ListenAudio.resume(ctx)
                else onPlay()
                holder.bump()
            }
            if (onNext != null) CircleBtn(ui, "⏭", 48, hapticsOn(data)) { onNext() }
            else Spacer(Modifier.width(48.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(ui, "美音", data.listenAccent() == 2, hapticsOn(data),
                modifier = Modifier.weight(1f)) {
                data.prefs.put("cet-listen-accent", "us"); data.save(); holder.bump() }
            Chip(ui, "英音", data.listenAccent() == 1, hapticsOn(data),
                modifier = Modifier.weight(1f)) {
                data.prefs.put("cet-listen-accent", "uk"); data.save(); holder.bump() }
        }
        Spacer(Modifier.height(6.dp))
        SpeedRow(ui, data, holder)
    }
}

fun Holder.startListening(kind: String, mode: String, source: String,
                          includeUnfamiliar: Boolean) {
    val pool = data.listenPool(source, includeUnfamiliar)
    val entries = when (kind) {
        "sentence" -> data.sentencePool().let { sp ->
            val inPool = pool.map { it.word }.toSet()
            sp.filter { it.word in inPool }.ifEmpty { sp } }
        else -> pool
    }.shuffled().take(20)
    if (entries.isEmpty()) { showToast("这个范围里还没有词"); return }
    listen = ListenSession(kind, mode,
        when (kind) { "sentence" -> "短句听力"; else -> "单词听音" }, entries)
    screen = "listenPractice"; bump()
}
fun Holder.finishListening() {
    val s = listen ?: return
    if (!s.settled) {
        s.settled = true
        val seconds = ((System.currentTimeMillis() - s.startedAt) / 1000).toInt()
        data.recordListening(s.kind, s.title + " · " + s.mode, seconds,
            s.total, s.correct, s.idx + 1, s.wrongWords)
    }
    screen = "listenReview"; bump()
}

// ---------- 听力首页（tab）----------
@Composable
fun ListeningHome(ui: Ui, data: AppData, holder: Holder) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st = data.listenStatsToday()
    var goalEdit by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "听力训练")
        Spacer(Modifier.height(6.dp))
        GlassCard(ui) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("今日听力目标", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ui.ink)
                    Text("已听 ${st.minutes}/${data.listenGoalMin()} 分钟 · ${st.total}/${data.listenGoalCount()} 题" +
                        if (st.accuracy >= 0) " · 正确率 ${st.accuracy}%" else "",
                        fontSize = 14.sp, color = ui.muted)
                }
                LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
                    onClick = { goalEdit = !goalEdit }) {
                    Text(if (goalEdit) "收起" else "设置目标", color = ui.link,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            ProgressBar(ui, if (data.listenGoalMin() > 0)
                st.minutes.toFloat() / data.listenGoalMin() else 0f)
            if (goalEdit) {
                Spacer(Modifier.height(12.dp))
                Text("每日时长（分钟）", fontSize = 13.sp, color = ui.muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 20, 30).forEach { m ->
                        Chip(ui, "$m 分钟", data.listenGoalMin() == m, hapticsOn(data),
                            modifier = Modifier.weight(1f)) {
                            data.prefs.put("cet-listen-goal-min", m.toString())
                            data.save(); holder.bump() } }
                }
                Spacer(Modifier.height(10.dp))
                Text("每日题量", fontSize = 13.sp, color = ui.muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 20, 30, 50).forEach { n ->
                        Chip(ui, "$n 题", data.listenGoalCount() == n, hapticsOn(data),
                            modifier = Modifier.weight(1f)) {
                            data.prefs.put("cet-listen-goal-count", n.toString())
                            data.save(); holder.bump() } }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val cards = listOf(
            "word" to "单词听音", "sentence" to "短句训练",
            "passage" to "篇章练习", "ambient" to "泛听磨耳朵")
        cards.forEach { (kind, title) ->
            LiquidSurface(ui, Modifier.fillMaxWidth().padding(bottom = 12.dp),
                radius = 32.dp, capsule = false, hapticsOn = hapticsOn(data), onClick = {
                    holder.listenKind = kind; holder.listenRun++
                    holder.screen = when (kind) {
                        "ambient" -> "listenAmbient"
                        "passage" -> "listenPassage"
                        "sentence" -> "listenPractice"
                        else -> "listenSelect" }
                    holder.bump() }) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
            Chip(ui, "只刷听力错题（${data.listenWrongWords().size}）", false, hapticsOn(data),
                modifier = Modifier.fillMaxWidth()) {
                holder.startListening("word", "identify", "wrong", false) } }
            Box(Modifier.weight(1f)) {
            Chip(ui, if (downloading) "缓存中…" else "缓存单词音频（${ListenAudio.cachedCount(ctx)}）",
                false, hapticsOn(data), modifier = Modifier.fillMaxWidth()) {
                if (!downloading) {
                    downloading = true
                    scope.launch {
                        val words = data.listenPool("book", true).take(200)
                        var ok = 0
                        withContext(Dispatchers.IO) {
                            words.forEach { if (ListenAudio.downloadWord(ctx, it.word,
                                data.listenAccent())) ok++ } }
                        downloading = false
                        holder.showToast("已缓存 $ok 个单词音频")
                    }
                } } }
        }
        SectionTitle(ui, "最近听力记录", hapticsOn = hapticsOn(data))
        val hist = data.listenHistory().take(8)
        if (hist.isEmpty()) GlassCard(ui) {
            Text("还没有记录。", color = ui.muted) }
        else GlassCard(ui) {
            hist.forEachIndexed { i, h ->
                if (i > 0) { Spacer(Modifier.height(4.dp)); DividerLine(ui); Spacer(Modifier.height(4.dp)) }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h.optString("title"), fontSize = 15.sp, color = ui.ink)
                        Text("${h.optString("date")} · ${h.optInt("seconds") / 60} 分钟 · " +
                            "${h.optInt("correct")}/${h.optInt("total")} 题",
                            fontSize = 12.sp, color = ui.muted)
                    }
                    if (h.optInt("total") > 0)
                        Badge(ui, "${Math.round(h.optInt("correct") * 100.0 / h.optInt("total"))}%",
                            if (h.optInt("correct") * 2 >= h.optInt("total")) ui.green else ui.danger)
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}

// ---------- 选择页（范围/模式/素材包）----------
@Composable
fun ListeningSelect(ui: Ui, data: AppData, holder: Holder) {
    val kind = holder.listenKind
    var source by remember { mutableStateOf("book") }
    var includeUnf by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf("identify") }
    var category by remember { mutableStateOf("short") }
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, when (kind) {
            "sentence" -> "短句训练"; "passage" -> "篇章练习"; else -> "单词听音" }) {
            holder.screen = "main"; holder.tab = "listen"; holder.bump() }
        if (kind != "word") {
            PrimaryBtn(ui, "开始", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                holder.listenRun++
                holder.screen = if (kind == "passage") "listenPassage" else "listenPractice"
                holder.bump() }
        } else {
            Text("练习模式", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
            Spacer(Modifier.height(8.dp))
            val modes = listOf("identify" to "听音识词", "spell" to "听音拼写", "meaning" to "盲听释义")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { (id, label) ->
                    Chip(ui, label, mode == id, hapticsOn(data),
                        modifier = Modifier.weight(1f)) { mode = id } }
            }
            Spacer(Modifier.height(16.dp))
            Text("单词范围", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
            Spacer(Modifier.height(8.dp))
            WrapChips(listOf("当前词书", "待复习", "四级", "六级", "高频词")) { label ->
                val id = when (label) { "待复习" -> "due"
                    "四级" -> "cet4"; "六级" -> "cet6"; "高频词" -> "freq"; else -> "book" }
                Chip(ui, label, source == id, hapticsOn(data)) { source = id } }
            Spacer(Modifier.height(14.dp))
            PrimaryBtn(ui, "开始练习", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                holder.startListening(kind, mode, source, includeUnf) }
        }
        Spacer(Modifier.height(120.dp))
    }
}

// ---------- 练习页（单词听音 / 短句）----------
@Composable
fun ListeningPractice(ui: Ui, data: AppData, holder: Holder) {
    if (holder.listenKind == "sentence") { SentenceQuiz(ui, data, holder); return }
    val ctx = LocalContext.current
    val s = holder.listen ?: run {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("还没有开始练习", color = ui.ink)
            Spacer(Modifier.height(16.dp))
            PrimaryBtn(ui, "回听力首页", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                holder.screen = "main"; holder.tab = "listen"; holder.bump() } }
        return }
    val entry = s.current
    val scope = rememberCoroutineScope()
    fun playCurrent() {
        val e = s.current ?: return
        ListenAudio.speed = data.listenSpeed()
        if (s.kind == "sentence") ListenAudio.speak(ctx, e.example, data.listenAccent()) {
            if (data.listenLoop()) playCurrent() }
        else ListenAudio.playWord(ctx, e.word, data.listenAccent()) {
            if (data.listenLoop() && s.judged == null) playCurrent() }
    }
    LaunchedEffect(s.idx) { if (data.autoPlay()) playCurrent() }
    fun judge(ok: Boolean) {
        val e = s.current ?: return
        if (s.judged != null) return
        s.judged = ok; s.total++
        if (ok) { s.correct++; data.markListenKnown(e) }
        else { s.wrongWords.add(e.word); data.markListenWrong(e) }
        holder.bump()
        // 答对自动下一题（2026-12-26 用户定，全部答题模式）：短暂显示正确反馈后
        // 自动进入，最后一题进小结；答错保留讲解、手动下一题。
        // 防连点：记录当题序号，期间手动跳题/换题后旧计时作废，不重复跳。
        if (ok) {
            val atIdx = s.idx
            scope.launch {
                delay(750)
                if (holder.listen === s && s.idx == atIdx && s.judged == true)
                    holder.nextListen()
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 4.dp)
        .pointerInput(s.idx) {
            detectHorizontalDragGestures { _, amount ->
                if (amount < -40) holder.nextListen()
                else if (amount > 40 && s.idx > 0) { s.idx--; s.resetItem(); holder.bump() }
            } }) {
        PageHead(ui, data, s.title) {
            ListenAudio.stop(); holder.screen = "main"; holder.tab = "listen"; holder.bump() }
        Text("第 ${s.idx + 1} / ${s.entries.size} 题 · 已对 ${s.correct} 题",
            color = ui.muted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        ProgressBar(ui, (s.idx + 1).toFloat() / max(1, s.entries.size))
        Spacer(Modifier.height(18.dp))
        if (entry == null) {
            PrimaryBtn(ui, "看复盘", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                holder.finishListening() }
        } else {
            ListenControls(ui, data, holder, onPlay = { playCurrent() },
                playKey = if (s.kind == "sentence") "tts:${entry.example}" else "word:${entry.word}",
                onNext = { holder.nextListen() },
                onPrev = if (s.idx > 0) ({ s.idx--; s.resetItem(); holder.bump() }) else null)
            Spacer(Modifier.height(18.dp))
            when {
                s.kind == "word" && s.mode == "identify" -> {
                    s.optionsFor(data, entry).forEach { opt ->
                        val picked = s.picked == opt
                        LiquidSurface(ui, Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            radius = 999.dp, selected = picked, hapticsOn = hapticsOn(data),
                            onClick = { if (s.judged == null) { s.picked = opt
                                judge(opt.equals(entry.word, true)) } }) {
                            Text(opt + when { s.judged != null && opt == entry.word -> "  ✓"
                                    picked && s.judged == false -> "  ✕"; else -> "" },
                                fontFamily = PrintFont, fontSize = 18.sp,
                                color = ui.buttonInk,
                                modifier = Modifier.padding(vertical = 14.dp)) }
                    }
                }
                s.kind == "word" && s.mode == "spell" -> {
                    if (s.hintOn) Text("首字母提示：${entry.word.first()}…",
                        color = ui.link, fontSize = 15.sp,
                        modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                        .padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Box(Modifier.weight(1f)) {
                            if (s.input.isEmpty()) Text("拼写…", color = ui.buttonMuted)
                            BasicTextField(s.input, { s.input = it; holder.bump() },
                                singleLine = true,
                                textStyle = TextStyle(color = ui.buttonInk, fontSize = 18.sp),
                                modifier = Modifier.fillMaxWidth()) } }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostBtn(ui, if (s.hintOn) "已给首字母" else "首字母提示",
                            Modifier.weight(1f), enabled = !s.hintOn,
                            hapticsOn = hapticsOn(data)) { s.hintOn = true; holder.bump() }
                        PrimaryBtn(ui, "提交", Modifier.weight(1f),
                            enabled = s.input.isNotBlank() && s.judged == null,
                            hapticsOn = hapticsOn(data)) {
                            judge(s.input.trim().equals(entry.word, true)) }
                    }
                    if (s.judged == false) Text("正确拼写：${entry.word}",
                        color = ui.danger, fontSize = 16.sp,
                        modifier = Modifier.padding(top = 10.dp))
                }
                s.kind == "word" && s.mode == "meaning" -> {
                    if (!s.revealed) PrimaryBtn(ui, "查看释义", Modifier.fillMaxWidth(),
                        hapticsOn = hapticsOn(data)) { s.revealed = true; holder.bump() }
                    else {
                        GlassCard(ui) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.word, fontFamily = PrintFont, fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold, color = ui.ink)
                                    Text(shortMeaning(data, entry), fontSize = 16.sp, color = ui.muted,
                                        modifier = Modifier.padding(top = 6.dp)) }
                                WordStarBtn(ui, data, holder, entry.word) } }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostBtn(ui, "没想起来", Modifier.weight(1f),
                                hapticsOn = hapticsOn(data), color = ui.danger) { judge(false) }
                            PrimaryBtn(ui, "想起来了", Modifier.weight(1f),
                                hapticsOn = hapticsOn(data)) { judge(true) } }
                    }
                }
                s.kind == "sentence" && s.mode == "blind" -> {
                    if (!s.revealed) PrimaryBtn(ui, "显示原文与翻译", Modifier.fillMaxWidth(),
                        hapticsOn = hapticsOn(data)) { s.revealed = true; holder.bump() }
                    else {
                        SentenceReveal(ui, data, holder, entry)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostBtn(ui, "没听懂", Modifier.weight(1f),
                                hapticsOn = hapticsOn(data), color = ui.danger) { judge(false) }
                            PrimaryBtn(ui, "听懂了", Modifier.weight(1f),
                                hapticsOn = hapticsOn(data)) { judge(true) } }
                    }
                }
                s.kind == "sentence" && s.mode == "cloze" -> {
                    val cloze = entry.example.replace(
                        Regex("(?i)\\b${Regex.escape(entry.word)}\\w*"), "＿＿＿＿")
                    GlassCard(ui) { Text(cloze, fontFamily = PrintFont, fontSize = 17.sp,
                        lineHeight = 24.sp, color = ui.ink) }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                        .padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Box(Modifier.weight(1f)) {
                            if (s.input.isEmpty()) Text("单词…", color = ui.buttonMuted)
                            BasicTextField(s.input, { s.input = it; holder.bump() },
                                singleLine = true,
                                textStyle = TextStyle(color = ui.buttonInk, fontSize = 18.sp),
                                modifier = Modifier.fillMaxWidth()) } }
                    Spacer(Modifier.height(12.dp))
                    PrimaryBtn(ui, "提交", Modifier.fillMaxWidth(),
                        enabled = s.input.isNotBlank() && s.judged == null,
                        hapticsOn = hapticsOn(data)) {
                        judge(s.input.trim().equals(entry.word, true)) }
                    if (s.judged != null) { Spacer(Modifier.height(12.dp))
                        SentenceReveal(ui, data, holder, entry) }
                }
                s.kind == "sentence" && s.mode == "shadow" -> {
                    ShadowPractice(ui, data, holder, entry) { ok -> judge(ok) }
                }
            }
            if (s.judged != null) {
                Spacer(Modifier.height(16.dp))
                Text(if (s.judged == true) "答对了" else "答错了",
                    color = if (s.judged == true) ui.green else ui.danger, fontSize = 15.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostBtn(ui, "单词详情", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                        holder.detailStack.add(entry to "full|${data.effProgKey()}"); holder.bump() }
                    PrimaryBtn(ui, if (s.idx + 1 >= s.entries.size) "完成看复盘" else "下一题",
                        Modifier.weight(1f), hapticsOn = hapticsOn(data)) { holder.nextListen() } }
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(14.dp))
    }
}
fun ListenSession.resetItem() {
    picked = null; revealed = false; input = ""; hintOn = false; judged = null
}
fun Holder.nextListen() {
    val s = listen ?: return
    ListenAudio.stop()
    if (s.idx + 1 >= s.entries.size) finishListening()
    else { s.idx++; s.resetItem(); bump() }
}

@Composable
fun SentenceReveal(ui: Ui, data: AppData, holder: Holder, entry: WordEntry) {
    val ctx = LocalContext.current
    GlassCard(ui) {
        // 分句重放：按标点切分，点哪句播哪句
        val parts = entry.example.split(Regex("(?<=[,;.!?])\\s+")).filter { it.isNotBlank() }
        parts.forEach { part ->
            LiquidSurface(ui, Modifier.fillMaxWidth().padding(bottom = 6.dp),
                radius = 24.dp, capsule = false, hapticsOn = hapticsOn(data), onClick = {
                    ListenAudio.speed = data.listenSpeed()
                    ListenAudio.speak(ctx, part, data.listenAccent()) }) {
                Text(part, fontFamily = PrintFont, fontSize = 16.sp,
                    lineHeight = 22.sp, color = ui.buttonInk,
                    modifier = Modifier.fillMaxWidth().padding(12.dp)) }
        }
        if (entry.exampleCn.isNotEmpty()) Text(entry.exampleCn, fontSize = 14.sp,
            color = ui.muted, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Chip(ui, "重点词 ${entry.word} · 详情", false, hapticsOn(data)) {
                holder.detailStack.add(entry to "full|${data.effProgKey()}"); holder.bump() }
            WordStarBtn(ui, data, holder, entry.word)
            ExampleStarBtn(ui, data, holder, entry.word, entry.example, entry.exampleCn) }
    }
}

// 跟读：只录音与回放对比，不打分
@Composable
fun ShadowPractice(ui: Ui, data: AppData, holder: Holder, entry: WordEntry,
                   onJudge: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var recording by remember(entry.word) { mutableStateOf(false) }
    var recorded by remember(entry.word) { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var startedAt by remember { mutableLongStateOf(0L) }
    val file = remember(entry.word) { File(ctx.cacheDir, "shadow-${entry.word}.m4a") }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) holder.showToast("跟读需要麦克风权限，可在系统设置里开启") }
    SentenceReveal(ui, data, holder, entry)
    Spacer(Modifier.height(14.dp))
    if (!data.listenRecordOn()) {
        Text("跟读录音已关闭。", color = ui.muted)
        Spacer(Modifier.height(10.dp))
        PrimaryBtn(ui, "我读完了", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            onJudge(true) }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryBtn(ui, if (recording) "停止录音" else "开始跟读录音", Modifier.weight(1f),
            hapticsOn = hapticsOn(data)) {
            if (recording) {
                try { recorder?.stop(); recorder?.release() } catch (e: Exception) { }
                recorder = null; recording = false
                recorded = true; holder.bump()
            } else {
                val granted = ContextCompat.checkSelfPermission(ctx,
                    android.Manifest.permission.RECORD_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                if (!granted) { permLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    return@PrimaryBtn }
                try {
                    val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx)
                              else @Suppress("DEPRECATION") MediaRecorder()
                    rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                    rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    rec.setOutputFile(file.absolutePath)
                    rec.prepare(); rec.start()
                    recorder = rec; recording = true; recorded = false
                    startedAt = System.currentTimeMillis()
                } catch (e: Exception) { holder.showToast("录音启动失败") }
            } }
        GhostBtn(ui, "回放我的录音", Modifier.weight(1f),
            enabled = file.exists() && !recording, hapticsOn = hapticsOn(data)) {
            try {
                val mp = MediaPlayer(); mp.setDataSource(file.absolutePath)
                mp.setOnCompletionListener { it.release() }; mp.prepare(); mp.start()
            } catch (e: Exception) { holder.showToast("回放失败") } }
    }
    if (recorded) {
        Spacer(Modifier.height(12.dp))
        PrimaryBtn(ui, "完成本题", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            onJudge(true) }
    }
}

fun submitPassage(data: AppData, holder: Holder) {
    val ps = holder.passage ?: return; val p = ps.passage
    if (ps.submitted) return
    ps.submitted = true; ps.revealedText = true
    val wrong = p.questions.filterIndexed { i, q -> ps.answers[i] != q.answer }
    wrong.forEach { q -> data.markListenWrong(resolveEntry(data, q.keyWord)) }
    val seconds = ((System.currentTimeMillis() - ps.startedAt) / 1000).toInt()
    data.recordListening("passage", p.title, seconds,
        p.questions.size, ps.correct, 1, wrong.map { it.keyWord })
    holder.bump()
}

// ---------- 篇章做题页 ----------
@Composable
fun ListeningPassageScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    PassageQuiz(ui, data, holder)
}

// ---------- 复盘页（原文/译文/考点/关键词）----------
@Composable
fun ListeningReview(ui: Ui, data: AppData, holder: Holder) {
    val s = holder.listen; val ps = holder.passage
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "听力复盘") {
            holder.screen = "main"; holder.tab = "listen"; holder.bump() }
        val st = data.listenStatsToday()
        GlassCard(ui) {
            Text(when {
                ps != null && ps.submitted -> "${ps.passage.title} · 对 ${ps.correct}/${ps.passage.questions.size} 题"
                s != null -> "${s.title} · 对 ${s.correct}/${s.total} 题"
                else -> "今日听力 ${st.minutes} 分钟 · ${st.correct}/${st.total} 题" },
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ui.ink)
            Text("今日累计：${st.minutes} 分钟 · ${st.total} 题 · 听过 ${st.audios} 条音频" +
                if (st.accuracy >= 0) " · 正确率 ${st.accuracy}%" else "",
                fontSize = 13.sp, color = ui.muted, modifier = Modifier.padding(top = 6.dp))
        }
        val wrongWords = (s?.wrongWords ?: emptyList()) +
            (ps?.passage?.questions?.filterIndexed { i, q -> ps.answers[i] != q.answer }
                ?.map { it.keyWord } ?: emptyList())
        if (wrongWords.isNotEmpty()) {
            SectionTitle(ui, "本轮错词", hapticsOn = hapticsOn(data))
            WrapChips(wrongWords.distinct()) { w ->
                Chip(ui, w, false, hapticsOn(data)) {
                    holder.detailStack.add(resolveEntry(data, w) to "full|${data.effProgKey()}")
                    holder.bump() } }
        }
        if (ps != null) {
            SectionTitle(ui, "原文 / 翻译 / 重点词", hapticsOn = hapticsOn(data))
            GlassCard(ui) {
                ps.passage.sentences.forEachIndexed { i, sent ->
                    val isWrong = ps.passage.questions.any { q ->
                        ps.answers[ps.passage.questions.indexOf(q)] != q.answer &&
                        sent.contains(q.keyWord, true) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(sent, fontFamily = PrintFont, fontSize = 15.sp, lineHeight = 21.sp,
                                color = if (isWrong) Color(0xFFD97A2B) else ui.ink)
                            Text(ps.passage.translation.getOrElse(i) { "" }, fontSize = 13.sp,
                                color = ui.muted, modifier = Modifier.padding(bottom = 10.dp)) }
                        ExampleStarBtn(ui, data, holder, "", sent,
                            ps.passage.translation.getOrElse(i) { "" }) }
                }
                WrapChips(ps.passage.keyWords.map { it.word }) { w ->
                    Chip(ui, w, false, hapticsOn(data)) {
                        holder.detailStack.add(resolveEntry(data, w) to "full|${data.effProgKey()}")
                        holder.bump() } }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostBtn(ui, "只刷听力错题", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                holder.startListening("word", "identify", "wrong", false) }
            PrimaryBtn(ui, "回听力首页", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                holder.screen = "main"; holder.tab = "listen"; holder.bump() } }
        Spacer(Modifier.height(120.dp))
    }
}

// ---------- 泛听播放页（真人句连播，一屏全控件）----------
@Composable
fun ListeningAmbient(ui: Ui, data: AppData, holder: Holder) {
    val ctx = LocalContext.current
    val items = remember(holder.listenRun) { TatoebaBank.load(ctx).shuffled() }
    var index by remember(holder.listenRun) { mutableIntStateOf(0) }
    var playing by remember(holder.listenRun) { mutableStateOf(false) }
    var subtitleOn by remember { mutableStateOf(true) }
    var loop by remember { mutableStateOf(false) }
    var timerMin by remember { mutableIntStateOf(0) }
    fun syncQueue() {
        AmbientQueue.items = items.map { it.en to it.en }
        AmbientQueue.urls = items.map { it.audioUrl }
        AmbientQueue.index = index; AmbientQueue.playing = playing
        AmbientQueue.subtitleOn = subtitleOn; AmbientQueue.loop = loop
        AmbientQueue.timerMin = timerMin
    }
    fun playAt(i: Int) {
        if (items.isEmpty()) return
        val target = when { i >= items.size -> if (loop) 0 else { playing = false; syncQueue(); return }
            i < 0 -> 0; else -> i }
        index = target; playing = true
        AmbientQueue.items = items.map { it.en to it.en }
        AmbientQueue.urls = items.map { it.audioUrl }
        AmbientQueue.index = target; AmbientQueue.playing = true
        ListenAudio.speed = data.listenSpeed()
        playTatoeba(ctx, items[target]) { playAt(target + 1) }
    }
    fun pause() {
        playing = false; AmbientQueue.playing = false; ListenAudio.stop() }
    LaunchedEffect(holder.listenRun) { if (items.isNotEmpty()) playAt(0) }
    LaunchedEffect(timerMin, playing) {
        if (timerMin > 0 && playing) { delay(timerMin * 60_000L); pause() } }
    val cur = items.getOrNull(index)
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 4.dp)) {
        PageHead(ui, data, "泛听磨耳朵") {
            pause(); holder.screen = "main"; holder.tab = "listen"; holder.bump() }
        Text("Tatoeba · CC BY", color = ui.muted, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (subtitleOn && cur != null) {
                    Text(cur.en, fontFamily = PrintFont, fontSize = 19.sp, lineHeight = 26.sp,
                        color = ui.ink, textAlign = TextAlign.Center, maxLines = 3)
                    Text(cur.cn, fontSize = 14.sp, color = ui.muted,
                        textAlign = TextAlign.Center, maxLines = 2,
                        modifier = Modifier.padding(top = 10.dp))
                    ExampleStarBtn(ui, data, holder, "", cur.en, cur.cn)
                } else Text("♪", fontSize = 40.sp, color = ui.muted)
                Text(if (items.isEmpty()) "素材加载失败" else
                    "第 ${index + 1} / ${items.size} 条 · " + if (playing) "播放中" else "已暂停",
                    fontSize = 13.sp, color = ui.muted, modifier = Modifier.padding(top = 12.dp))
            }
        }
        Waveform(ui, playing, data.listenWaveOn())
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            CircleBtn(ui, "⏮", 56, hapticsOn(data)) { playAt(index - 1) }
            CircleBtn(ui, if (playing) "⏸" else "▶", 76, hapticsOn(data)) {
                if (playing) pause() else playAt(index) }
            CircleBtn(ui, "⏭", 56, hapticsOn(data)) { playAt(index + 1) }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(ui, "字幕${if (subtitleOn) "开" else "关"}", subtitleOn, hapticsOn(data),
                modifier = Modifier.weight(1f)) { subtitleOn = !subtitleOn; syncQueue() }
            Chip(ui, "循环${if (loop) "开" else "关"}", loop, hapticsOn(data),
                modifier = Modifier.weight(1f)) { loop = !loop; syncQueue() }
        }
        Spacer(Modifier.height(8.dp))
        SpeedRow(ui, data, holder) { if (playing) playAt(index) }
        Spacer(Modifier.height(14.dp))
        Text("定时关闭", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "不定时", 10 to "10 分", 20 to "20 分", 30 to "30 分", 60 to "60 分")
                .forEach { (m, label) ->
                    Chip(ui, label, timerMin == m, hapticsOn(data),
                        modifier = Modifier.weight(1f)) {
                        timerMin = m; syncQueue()
                        holder.showToast(if (m == 0) "已取消定时" else "$m 分钟后自动停止") } }
        }
        Spacer(Modifier.weight(1f))
        GhostBtn(ui, "停止播放", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data),
            color = ui.danger) { pause() }
        Spacer(Modifier.height(14.dp))
    }
}

// ---------- 设置：听力开关 ----------
@Composable
fun SettingsListeningSection(ui: Ui, data: AppData, holder: Holder) {
    SectionTitle(ui, "听力训练", hapticsOn = hapticsOn(data))
    GlassCard(ui) {
        val rows = listOf(
            Triple("音频波纹动画", "",
                (data.prefs.optString("cet-listen-wave") != "off") to "cet-listen-wave"),
            Triple("单词循环播放", "",
                data.listenLoop() to "cet-listen-loop"))
        rows.forEachIndexed { i, (title, desc, state) ->
            if (i > 0) { Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink) }
                SwitchPill(ui, state.first, hapticsOn(data)) {
                    data.prefs.put(state.second, if (state.first) "off" else "on")
                    data.save(); holder.bump() } }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Text("听力倍速", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(8.dp))
        SpeedRow(ui, data, holder)
    }
}

// ---------- 首页显眼卡片 + 看板听力曲线 ----------
@Composable
fun ListeningHomeCard(ui: Ui, data: AppData, holder: Holder) {
    val st = data.listenStatsToday()
    LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 32.dp, capsule = false,
        hapticsOn = hapticsOn(data), onClick = {
            holder.screen = "main"; holder.tab = "listen"; holder.bump() }) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("听力训练", fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    color = ui.buttonInk, modifier = Modifier.weight(1f))
                Text("进入 ›", color = ui.link, fontSize = 15.sp) }
            Text("今日 ${st.minutes}/${data.listenGoalMin()} 分钟 · ${st.total} 题" +
                if (st.accuracy >= 0) " · 正确率 ${st.accuracy}%" else "",
                fontSize = 13.sp, color = ui.buttonMuted, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(10.dp))
            ProgressBar(ui, if (data.listenGoalMin() > 0)
                st.minutes.toFloat() / data.listenGoalMin() else 0f)
        }
    }
}
@Composable
fun ListeningStatsSection(ui: Ui, data: AppData, holder: Holder) {
    val st = data.listenStatsToday()
    SectionTitle(ui, "听力", hapticsOn = hapticsOn(data))
    GlassCard(ui) {
        Row {
            listOf("${st.minutes} 分钟" to "今日听力时长",
                "${st.total} 题" to "今日练习",
                (if (st.accuracy >= 0) "${st.accuracy}%" else "还没练") to "正确率",
                "${st.audios} 条" to "听过音频").forEach { (num, label) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(num, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ui.accent)
                    Text(label, fontSize = 12.sp, color = ui.muted) } }
        }
        Spacer(Modifier.height(16.dp))
        Text("最近 7 天听力分钟", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(10.dp))
        val days = (6 downTo 0).map { off ->
            val d = todayStr(-off)
            val obj = data.listenRoot().getJSONObject("days").optJSONObject(d)
            d.substring(5) to ((obj?.optInt("seconds") ?: 0) / 60) }
        val maxV = max(1, days.maxOf { it.second })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom) {
            days.forEach { (label, mins) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (mins > 0) Text("$mins", fontSize = 11.sp, color = ui.muted)
                    Box(Modifier.width(26.dp).height(max(4, mins * 52 / maxV).dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (mins > 0) ui.accent else ui.divider))
                    Text(label, fontSize = 10.sp, color = ui.muted,
                        modifier = Modifier.padding(top = 5.dp)) } }
        }
    }
}
