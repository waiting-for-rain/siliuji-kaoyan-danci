package com.waitingforrain.cetvocab

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

val IRREGULAR = mapOf(
    "went" to "go", "gone" to "go", "children" to "child", "men" to "man", "women" to "woman",
    "feet" to "foot", "teeth" to "tooth", "mice" to "mouse", "geese" to "goose",
    "better" to "good", "best" to "good", "worse" to "bad", "worst" to "bad",
    "was" to "be", "were" to "be", "been" to "be", "has" to "have", "had" to "have",
    "does" to "do", "did" to "do", "done" to "do", "said" to "say", "took" to "take", "taken" to "take",
    "saw" to "see", "seen" to "see", "came" to "come", "gave" to "give", "given" to "give",
    "found" to "find", "thought" to "think", "brought" to "bring", "bought" to "buy",
    "taught" to "teach", "caught" to "catch", "left" to "leave", "felt" to "feel",
    "kept" to "keep", "slept" to "sleep", "met" to "meet", "sat" to "sit", "stood" to "stand",
    "understood" to "understand", "wrote" to "write", "written" to "write",
    "spoke" to "speak", "spoken" to "speak", "broke" to "break", "broken" to "break",
    "chose" to "choose", "chosen" to "choose", "drove" to "drive", "driven" to "drive",
    "ate" to "eat", "eaten" to "eat", "fell" to "fall", "grew" to "grow", "grown" to "grow",
    "knew" to "know", "known" to "know", "threw" to "throw", "thrown" to "throw",
    "wore" to "wear", "worn" to "wear", "began" to "begin", "begun" to "begin",
    "drank" to "drink", "drunk" to "drink", "sang" to "sing", "sung" to "sing",
    "swam" to "swim", "ran" to "run", "won" to "win", "lost" to "lose", "paid" to "pay",
    "sent" to "send", "built" to "build", "spent" to "spend", "heard" to "hear",
    "held" to "hold", "told" to "tell", "became" to "become", "forgot" to "forget",
    "forgotten" to "forget", "got" to "get", "gotten" to "get", "made" to "make",
    "lives" to "life", "wives" to "wife", "knives" to "knife", "leaves" to "leaf",
    "wolves" to "wolf", "halves" to "half", "selves" to "self", "loaves" to "loaf")

fun lemmaCandidates(word: String): List<String> {
    val w = word.lowercase().removeSuffix("'s").removeSuffix("'")
    val out = ArrayList<String>()
    fun add(c: String?) { if (!c.isNullOrEmpty() && c.length >= 2 && c !in out) out.add(c) }
    fun undouble(s: String): String? =
        if (s.length >= 2 && s[s.length - 1] == s[s.length - 2] && s.last() in "bcdfghjklmnpqrstvwxz")
            s.dropLast(1) else null
    add(w); add(IRREGULAR[w])
    when {
        w.endsWith("ying") -> add(w.dropLast(4) + "ie")
        w.endsWith("ies") -> add(w.dropLast(3) + "y")
        w.endsWith("ied") -> add(w.dropLast(3) + "y")
        w.endsWith("ier") -> add(w.dropLast(3) + "y")
        w.endsWith("iest") -> add(w.dropLast(4) + "y")
        w.endsWith("ily") -> add(w.dropLast(3) + "y")
    }
    if (w.endsWith("ing") && w.length > 4) { val s = w.dropLast(3); add(s + "e"); add(undouble(s)); add(s) }
    if (w.endsWith("ed") && w.length > 3) { add(w.dropLast(1)); add(undouble(w.dropLast(2))); add(w.dropLast(2)) }
    if (w.endsWith("ves")) { add(w.dropLast(3) + "f"); add(w.dropLast(3) + "fe") }
    if (w.endsWith("es") && w.length > 3) add(w.dropLast(2))
    if (w.endsWith("s") && !w.endsWith("ss") && w.length > 2) add(w.dropLast(1))
    if (w.endsWith("est") && w.length > 4) { val s = w.dropLast(3); add(undouble(s)); add(s); add(s + "e") }
    if (w.endsWith("er") && w.length > 3) { val s = w.dropLast(2); add(undouble(s)); add(s); add(s + "e") }
    if (w.endsWith("iness")) add(w.dropLast(5) + "y")
    if (w.endsWith("ness") && w.length > 5) add(w.dropLast(4))
    if (w.endsWith("ly") && w.length > 3) add(w.dropLast(2))
    return out
}

data class SenseGroup(val pos: String, val senses: List<String>)
val POS_RE = Regex("""(^|[；;。\n])\s*(vt|vi|v|n|adj|adv|prep|conj|pron|art|num|int|aux|abbr|a|ad|pl)\.\s*""")
val DROP_RE = Regex("""\[(人名|计|医|法|经|化|物|生|地|军|体|乐|美|宗|哲|心|语|史|政|农|电|机|建|航|海|矿|冶|纺|食|药|天|气|水|林|牧|渔|商|贸|财|税|保|证|股|期|汇|银|保险)]""")

fun parseMeaningGroups(meaning: String, pos: String): List<SenseGroup> {
    val text = meaning.replace("\\r", "；").replace("\\n", "；").replace("\r", "；")
    val matches = POS_RE.findAll(text).toList()
    val groups = ArrayList<SenseGroup>()
    fun addGroup(p: String, body: String) {
        val senses = body.split(Regex("[；;]")).map { it.trim() }
            .filter { it.isNotEmpty() && !DROP_RE.containsMatchIn(it) }
        if (senses.isNotEmpty()) groups.add(SenseGroup(p, senses))
    }
    if (matches.isEmpty()) { addGroup(pos, text) }
    else {
        val pre = text.substring(0, matches[0].range.first).trim('；', ';', ' ', '。')
        if (pre.isNotEmpty()) addGroup(pos, pre)
        for (i in matches.indices) {
            val start = matches[i].range.last + 1
            val end = if (i + 1 < matches.size) matches[i + 1].range.first else text.length
            addGroup(matches[i].groupValues[2] + ".", text.substring(start, end))
        }
    }
    if (groups.isEmpty() && text.isNotBlank())
        groups.add(SenseGroup(pos, listOf(text.split(Regex("[；;\\n]")).first().trim())))
    return groups
}
fun trimSynonyms(s: String): String {
    val parts = ArrayList<String>(); var depth = 0; val cur = StringBuilder()
    for (ch in s) {
        if (ch == '（' || ch == '(') depth++
        if (ch == '）' || ch == ')') depth = maxOf(0, depth - 1)
        if ((ch == '，' || ch == ',' || ch == '、') && depth == 0) { parts.add(cur.toString()); cur.clear() }
        else cur.append(ch)
    }
    parts.add(cur.toString())
    return parts.map { it.trim() }.filter { it.isNotEmpty() }.take(3).joinToString("，")
}
fun coreSenses(data: AppData, e: WordEntry): List<SenseGroup> {
    val core = data.repo.core[e.word.lowercase()]
    if (!core.isNullOrEmpty()) return core.split(" / ").map { line ->
        val m = Regex("""^([a-z]+\.)\s*(.*)$""").find(line.trim())
        if (m != null) SenseGroup(m.groupValues[1], listOf(m.groupValues[2]))
        else SenseGroup("", listOf(line.trim()))
    }
    return parseMeaningGroups(e.meaning, e.pos).take(2)
        .map { SenseGroup(it.pos, listOf(trimSynonyms(it.senses.firstOrNull() ?: ""))) }
        .filter { it.senses.first().isNotEmpty() }
}
fun coreMeaningText(data: AppData, e: WordEntry): String {
    val core = data.repo.core[e.word.lowercase()]
    if (!core.isNullOrEmpty()) return core
    val s = coreSenses(data, e)
    if (s.isNotEmpty()) return s.joinToString("；") { (it.pos + " " + it.senses.joinToString("；")).trim() }
    return e.meaning.lineSequence().firstOrNull()?.trim() ?: ""
}
fun shortMeaning(data: AppData, e: WordEntry): String {
    val t = coreMeaningText(data, e)
    return if (t.length > 26) t.take(26) + "…" else t
}

fun resolveEntry(data: AppData, query: String): WordEntry {
    val q = query.lowercase()
    val order = listOf(data.currentBank()) + BANKS.filter { it.id != data.currentBank().id }
    for (b in order) data.repo.banksWords[b.wordsKey]?.firstOrNull { it.word.lowercase() == q }?.let { return it }
    data.repo.dictExact(q)?.let { return WordEntry(q, it[1], "", it[2]) }
    for (c in lemmaCandidates(q)) {
        for (b in order) data.repo.banksWords[b.wordsKey]?.firstOrNull { it.word.lowercase() == c }
            ?.let { return it.copy(word = q) }
        data.repo.dictExact(c)?.let { return WordEntry(q, it[1], "", it[2]) }
    }
    return WordEntry(q)
}
fun lookupArticleWord(data: AppData, query: String): WordEntry? {
    val q = query.lowercase(); var phon = ""
    val order = listOf(data.currentBank()) + BANKS.filter { it.id != data.currentBank().id }
    for (c in lemmaCandidates(q)) {
        for (b in order) data.repo.banksWords[b.wordsKey]?.firstOrNull { it.word.lowercase() == c }?.let {
            if (it.phonetic.isNotEmpty()) return it.copy(word = q)
            if (phon.isEmpty()) phon = it.phonetic
            return it.copy(word = q, phonetic = phon)
        }
        data.repo.dictExact(c)?.let {
            return WordEntry(q, if (it[1].isNotEmpty()) it[1] else phon, "", it[2]) }
    }
    return null
}

fun similarWords(data: AppData, word: String): List<WordEntry> {
    val w = word.lowercase(); val maxDist = if (w.length <= 4) 1 else 2
    val lemmas = lemmaCandidates(w).toSet()
    val pool = LinkedHashMap<String, WordEntry>()
    for (key in listOf("cet6Full", "cet6", "cet4Full", "cet4"))
        data.repo.banksWords[key]?.forEach { pool.putIfAbsent(it.word.lowercase(), it) }
    fun dist(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > maxDist) return maxDist + 1
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) { val cur = IntArray(b.length + 1); cur[0] = i
            var rowMin = cur[0]
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                rowMin = minOf(rowMin, cur[j]) }
            if (rowMin > maxDist) return maxDist + 1
            prev = cur }
        return prev[b.length]
    }
    return pool.values.mapNotNull { e ->
        val ew = e.word.lowercase()
        if (ew == w || ew in lemmas) null
        else { val d = dist(w, ew); if (d <= maxDist) Triple(d, kotlin.math.abs(ew.length - w.length), e) else null }
    }.sortedWith(compareBy({ it.first }, { it.second }, { it.third.word.lowercase() }))
        .take(8).map { it.third }
}

// ---- 发音：单路 + 代次令牌，美→英，TTS 兜底 ----
object Audio {
    var enabled = true
    var rate = 1f // 设置发音语速 // 自检时关闭，避免测试环境联网发音干扰布局时序
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeak: (() -> Unit)? = null
    private var gen = 0
    private var lastKey = ""; private var lastAt = 0L
    fun init(ctx: Context) {
        // TTS 异步初始化：就绪前排队最新一条，避免首播被丢弃无声
        if (tts == null) tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val p = pendingSpeak; pendingSpeak = null; p?.invoke()
            }
        }
    }
    fun stop() {
        gen++; pendingSpeak = null
        try { player?.stop() } catch (e: Exception) { }
        try { player?.release() } catch (e: Exception) { }
        player = null
        try { tts?.stop() } catch (e: Exception) { }
    }
    fun playBoth(ctx: Context, word: String) {
        if (!enabled) return
        val g = ++gen
        playOne(ctx, word, 2, g) { ok -> if (g == gen) playOne(ctx, word, 1, g) { } }
    }
    fun playSingle(ctx: Context, word: String, type: Int) {
        if (!enabled) return
        val g = ++gen; playOne(ctx, word, type, g) { }
    }
    private fun playOne(ctx: Context, word: String, type: Int, g: Int, done: (Boolean) -> Unit) {
        val key = "$word/$type"; val now = System.currentTimeMillis()
        if (key == lastKey && now - lastAt < 500) { done(true); return }
        lastKey = key; lastAt = now
        try { player?.release() } catch (e: Exception) { }
        val mp = MediaPlayer(); player = mp
        var finished = false
        fun finish(ok: Boolean) { if (!finished && g == gen) { finished = true; done(ok) } }
        try {
            mp.setDataSource("https://dict.youdao.com/dictvoice?audio=" +
                URLEncoder.encode(word, "UTF-8") + "&type=" + type)
            mp.setOnPreparedListener { if (g == gen) {
                try { it.playbackParams = it.playbackParams.setSpeed(rate) } catch (e: Exception) { }
                it.start() } else finish(false) }
            mp.setOnCompletionListener { finish(true) }
            mp.setOnErrorListener { _, _, _ -> speak(ctx, word, type); finish(true); true }
            mp.prepareAsync()
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!finished && g == gen) finish(false) }, 12000)
        } catch (e: Exception) { speak(ctx, word, type); finish(true) }
    }
    fun speakText(ctx: Context, text: String, type: Int = 2) { // 例句朗读（TTS）
        if (!enabled || text.isBlank()) return
        gen++; try { player?.stop(); player?.release() } catch (e: Exception) { }
        speak(ctx, text, type)
    }
    private fun speak(ctx: Context, word: String, type: Int) {
        init(ctx)
        val g = gen
        fun doSpeak() {
            if (g != gen) return
            try {
                val loc = if (type == 1) java.util.Locale.UK else java.util.Locale.US
                val r = tts?.setLanguage(loc)
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                    tts?.language = java.util.Locale.ENGLISH
                tts?.setSpeechRate(rate)
                tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "w")
            } catch (e: Exception) { }
        }
        if (ttsReady) doSpeak() else pendingSpeak = { doSpeak() }
    }
}

// ---- extras / 反义词 / 短文网络 ----
fun fetchExtras(data: AppData, word: String): JSONObject? {
    data.extrasWeb.optJSONObject(word)?.let { return it }
    data.repo.extrasFor(word, data.currentBank().level)?.let { return it }
    // 有道直连兜底（原生无 CORS）
    val text = Io.get("https://dict.youdao.com/jsonapi?q=" + URLEncoder.encode(word, "UTF-8"), 12000)
        ?: return null
    return try {
        val root = JSONObject(text); val out = JSONObject()
        val syns = JSONArray()
        root.optJSONObject("syno")?.optJSONArray("synos")?.let { arr ->
            for (i in 0 until arr.length()) { val s = arr.optJSONObject(i)?.optJSONObject("syno") ?: continue
                val ws = JSONArray(); s.optJSONArray("ws")?.let { warr ->
                    for (j in 0 until minOf(8, warr.length()))
                        ws.put(warr.optJSONObject(j)?.optString("w") ?: "") }
                syns.put(JSONObject().put("pos", s.optString("pos")).put("tran", s.optString("tran")).put("words", ws)) } }
        out.put("synonyms", syns)
        val phrs = JSONArray()
        root.optJSONObject("phrs")?.optJSONArray("phrs")?.let { arr ->
            for (i in 0 until minOf(8, arr.length())) { val p = arr.optJSONObject(i)?.optJSONObject("phr") ?: continue
                phrs.put(JSONObject()
                    .put("phrase", p.optJSONObject("headword")?.optJSONObject("l")?.optString("i") ?: "")
                    .put("trans", p.optJSONArray("trs")?.optJSONObject(0)?.optJSONObject("tr")
                        ?.optJSONObject("l")?.optString("i") ?: "")) } }
        out.put("phrases", phrs)
        val mn = root.optJSONObject("wordMnemonic")?.optJSONArray("homophoneMnemonics")?.optJSONObject(0)
        if (mn != null) out.put("association", mn) else out.put("association", JSONObject.NULL)
        // 英美音标（有道 ec 数据，无则不写、界面如实显暂无）
        val ecWord = root.optJSONObject("ec")?.optJSONArray("word")?.optJSONObject(0)
        ecWord?.optString("ukphone")?.takeIf { it.isNotEmpty() }?.let { out.put("uk_ph", it) }
        ecWord?.optString("usphone")?.takeIf { it.isNotEmpty() }?.let { out.put("us_ph", it) }
        out.put("source", "web")
        data.extrasWeb.put(word, out); data.saveExtrasWeb()
        out
    } catch (e: Exception) { null }
}
fun fetchAntonyms(data: AppData, word: String): List<String>? {
    val w = word.lowercase()
    if (!Regex("""^[a-z][a-z'-]*$""").matches(w)) return null
    data.antCache.optJSONArray(w)?.let { arr -> return (0 until arr.length()).map { arr.optString(it) } }
    val text = Io.get("https://api.datamuse.com/words?rel_ant=" + URLEncoder.encode(w, "UTF-8") + "&max=12")
        ?: return null
    return try {
        val arr = JSONArray(text); val out = ArrayList<String>()
        for (i in 0 until arr.length()) { val x = arr.optJSONObject(i)?.optString("word") ?: continue
            if (Regex("""^[a-z][a-z-]*$""").matches(x) && x != w && out.size < 8) out.add(x) }
        data.antCache.put(w, JSONArray(out)); data.saveAnt(); out
    } catch (e: Exception) { null }
}
fun fetchArticle(date: String, bust: Boolean): JSONObject? {
    val url = "https://waiting-for-rain.github.io/siliuji-kaoyan-danci/data/articles/$date.json" +
        if (bust) "?t=" + System.currentTimeMillis() else ""
    val text = Io.get(url, 15000) ?: return null
    return try { val o = JSONObject(text)
        if ((o.optJSONArray("paragraphs")?.length() ?: 0) > 0) o else null
    } catch (e: Exception) { null }
}
fun reportArticle(date: String, words: List<String>): Boolean {
    if (NTFY_TOPIC.startsWith("__")) return false
    val body = JSONObject().put("date", date).put("words", JSONArray(words)).toString()
    return Io.postJson("https://ntfy.envs.net/$NTFY_TOPIC", body, 10000)
}
fun checkUpstream(data: AppData, force: Boolean): String {
    val today = todayStr()
    if (!force && data.prefs.optString("lastBankCheck") == today) return "词库已是最新"
    var updated = ArrayList<String>()
    val urls = mapOf("cet4" to "https://raw.githubusercontent.com/zyronon/TypeWords/master/public/dicts/en/word/CET4_T.json",
        "cet6" to "https://raw.githubusercontent.com/Kaiyiwing/qwerty-learner/master/public/dicts/CET6_T.json")
    for ((level, url) in urls) {
        val text = Io.get(url, 25000) ?: continue
        try {
            val arr = JSONArray(text); val list = ArrayList<WordEntry>()
            for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue
                if (level == "cet4") {
                    val trans = o.optJSONArray("trans") ?: continue
                    val parts = ArrayList<String>(); var pos = ""
                    for (j in 0 until trans.length()) { val t = trans.optJSONObject(j) ?: continue
                        val cn = t.optString("cn").replace(Regex("""\[[^\]]*]"""), "").trim()
                        if (cn.isEmpty()) continue
                        val p = t.optString("pos"); if (pos.isEmpty()) pos = p
                        parts.add((p + " " + cn).trim()) }
                    if (parts.isEmpty()) continue
                    val s = o.optJSONArray("sentences")?.optJSONObject(0)
                    list.add(WordEntry(o.optString("word"), o.optString("phonetic0"), pos,
                        parts.joinToString("；"), s?.optString("c") ?: "", s?.optString("cn") ?: ""))
                } else {
                    val trans = o.optJSONArray("trans") ?: continue
                    val parts = ArrayList<String>(); var pos = ""
                    for (j in 0 until trans.length()) { var t = trans.optString(j)
                        val m = Regex("""\(([^)]*)\)\s*$""").find(t)
                        if (m != null) { if (pos.isEmpty()) pos = m.groupValues[1]; t = t.removeRange(m.range).trim() }
                        if (t.isNotEmpty()) parts.add(t) }
                    if (parts.isEmpty()) continue
                    list.add(WordEntry(o.optString("name"),
                        o.optString("ukphone").ifEmpty { o.optString("usphone") }, pos,
                        parts.joinToString("；"), "", ""))
                } }
            val sorted = list.filter { it.word.isNotEmpty() && it.meaning.isNotEmpty() }
                .distinctBy { it.word }.sortedBy { it.word.lowercase() }
            if (sorted.size >= 100 && sorted != data.repo.banksWords[level]) {
                data.repo.banksWords[level] = sorted
                val ja = JSONArray(); sorted.forEach { e -> ja.put(JSONObject()
                    .put("word", e.word).put("phonetic", e.phonetic).put("pos", e.pos)
                    .put("meaning", e.meaning).put("example", e.example).put("example_cn", e.exampleCn)) }
                data.store.write("bank-$level.json", ja.toString())
                updated.add(if (level == "cet4") "四级" else "六级")
            }
        } catch (e: Exception) { }
    }
    data.prefs.put("lastBankCheck", today); data.save()
    data.repo.rebuildLevels()
    return if (updated.isEmpty()) "词库已是最新" else "词库已更新（" + updated.joinToString("、") + "）"
}
fun loadCachedBanks(data: AppData) {
    for (level in listOf("cet4", "cet6")) {
        val text = data.store.read("bank-$level.json") ?: continue
        try { val list = data.repo.parseWords(JSONArray(text))
            if (list.size >= 100) data.repo.banksWords[level] = list } catch (e: Exception) { }
    }
    data.repo.rebuildLevels()
}
