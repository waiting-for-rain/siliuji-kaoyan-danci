package com.waitingforrain.cetvocab

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

// ===== 总规范补齐（先出图不打版）：词书派生 / 范围 / 模式 / 设置 / 生词错题收藏 /
// 统计 / 复习列表 / 导出。数据诚实：高频与真题词由现有 examfreq.json
// 考频派生并在界面标注口径；词根词缀/易混无真实数据不编造（见 Detail）。
// 进度零丢失：派生词书共用来源词库的 progKey 与当日分账，切换不丢进度；
// 自定义词本用新增 progress.custom 与 state.customWords，旧存档缺字段自动补。

data class BookDef(val id: String, val name: String, val short: String, val level: String,
    val sourceBankId: String, val kind: String, val desc: String, val sourceNote: String)

val BOOKS = listOf(
    BookDef("cet4-core", "四级核心", "四级核心", "cet4", "cet4-core", "core",
        "四级精选核心词汇", "原四级精选词库 2607 词"),
    BookDef("cet6-core", "六级核心", "六级核心", "cet6", "cet6-core", "core",
        "六级精选核心词汇", "原六级精选词库 2345 词"),
    BookDef("cet4-freq", "四级高频", "四级高频", "cet4", "cet4-core", "freq",
        "先背最常考的四级词", "考频 ≥40 · 约 200 套试卷"),
    BookDef("cet6-freq", "六级高频", "六级高频", "cet6", "cet6-core", "freq",
        "先背最常考的六级词", "考频 ≥40 · 约 200 套试卷"),
    BookDef("cet4-exam", "四级真题词", "四级真题", "cet4", "cet4-full", "exam",
        "真题里出现过的四级词", "考频 >0 · 约 200 套试卷"),
    BookDef("cet6-exam", "六级真题词", "六级真题", "cet6", "cet6-full", "exam",
        "真题里出现过的六级词", "考频 >0 · 约 200 套试卷"),
    BookDef("cet4-full", "四级大纲词", "四级大纲", "cet4", "cet4-full", "full",
        "官方大纲四级全部词汇", "原四级完整词库 4025 词"),
    BookDef("cet6-full", "六级大纲词", "六级大纲", "cet6", "cet6-full", "full",
        "官方大纲全部词汇，含六级新增词", "原六级完整词库 5278 词"),
    BookDef("custom", "自定义词本", "自定义", "cet4", "custom", "custom",
        "自己添加的词，本地保存", "本地")
)
fun bookById(id: String?) = BOOKS.firstOrNull { it.id == id }

fun AppData.currentBook(): BookDef =
    bookById(prefs.optString("cet-book")) ?: bookById(state.optString("bankId")) ?: BOOKS[0]

fun AppData.effProgKey(): String =
    if (currentBook().kind == "custom") "custom" else currentBank().progKey

fun AppData.customEntries(): List<WordEntry> {
    val arr = state.optJSONArray("customWords") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val w = o.optString("word"); if (w.isEmpty()) null
        else WordEntry(w, o.optString("phonetic"), o.optString("pos"),
            o.optString("meaning"), o.optString("example"), o.optString("exampleCn"))
    }
}

fun AppData.bookWords(book: BookDef): List<WordEntry> {
    if (book.kind == "custom") return customEntries()
    val src = bankById(book.sourceBankId) ?: return emptyList()
    val all = repo.banksWords[src.wordsKey] ?: emptyList()
    return when (book.kind) {
        "freq" -> all.filter { (repo.freq[it.word.lowercase()] ?: 0) >= 40 }
            .sortedByDescending { repo.freq[it.word.lowercase()] ?: 0 }
        "exam" -> all.filter { (repo.freq[it.word.lowercase()] ?: 0) > 0 }
            .sortedByDescending { repo.freq[it.word.lowercase()] ?: 0 }
        else -> all
    }
}

fun AppData.setBook(book: BookDef) {
    prefs.put("cet-book", book.id)
    if (book.kind != "custom") {
        val src = bankById(book.sourceBankId)!!
        state.put("bankId", src.id).put("level", src.level)
    }
    save()
}

fun AppData.addCustomWord(entry: WordEntry): Boolean {
    var arr = state.optJSONArray("customWords")
    if (arr == null) { arr = JSONArray(); state.put("customWords", arr) }
    for (i in 0 until arr.length())
        if (arr.optJSONObject(i)?.optString("word")?.equals(entry.word, true) == true) return false
    arr.put(JSONObject().put("word", entry.word).put("phonetic", entry.phonetic)
        .put("pos", entry.pos).put("meaning", entry.meaning)
        .put("example", entry.example).put("exampleCn", entry.exampleCn))
    save(); return true
}

fun AppData.removeCustomWords(words: Set<String>) {
    val arr = state.optJSONArray("customWords") ?: return
    val keep = JSONArray()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        if (o.optString("word") !in words) keep.put(o)
    }
    state.put("customWords", keep); save()
}

// ===== 设置读取（prefs 新键，旧存档无此键走默认，不改旧字段）=====
fun AppData.fontScale(): Float = prefs.optString("cet-font-scale").toFloatOrNull()?.coerceIn(0.85f, 1.3f) ?: 1f
fun AppData.themeMode(): String = prefs.optString("cet-theme-mode").ifEmpty {
    when (prefs.optString("cet-theme")) { "dark" -> "dark"; "light" -> "light"; else -> "auto" } }
fun AppData.speechRate(): Float = prefs.optString("cet-speech-rate").toFloatOrNull()?.coerceIn(0.5f, 1.6f) ?: 1f
fun AppData.autoPlay(): Boolean = prefs.optString("cet-autoplay") != "off"
fun AppData.animOn(): Boolean = prefs.optString("cet-anim") != "off"
fun AppData.learnModePref(): String = prefs.optString("cet-learn-mode").ifEmpty { "card" }
fun AppData.scopePref(): String = prefs.optString("cet-scope").ifEmpty { "all" }
fun AppData.reviewFactor(): Float = when (prefs.optString("cet-review-intensity")) {
    "gentle" -> 1.5f; "intensive" -> 0.7f; else -> 1f }
fun AppData.intervalDays(base: Int): Int = max(1, (base * reviewFactor()).roundToInt())
fun AppData.reminderOn(): Boolean = prefs.optString("cet-reminder") == "on"
fun AppData.reminderTime(): String = prefs.optString("cet-reminder-time").ifEmpty { "20:00" }

// ===== 收藏 / 笔记（progress 行新字段，旧行缺字段按未收藏/空笔记）=====
fun AppData.isFavorite(word: String, progKey: String = effProgKey()) =
    peek(word, progKey)?.optBoolean("favorite") == true
fun AppData.noteOf(word: String, progKey: String = effProgKey()) =
    peek(word, progKey)?.optString("note") ?: ""

// ===== 例句收藏（v1.47 用户定：五角星收藏例句）=====
// 存 state.favoriteExamples 数组 [{word,en,cn,at}]，随全量 JSON 导出/云同步走，
// 合并只增并集（见 Sync.mergeBackupPayload）；旧存档无此键按空处理，不丢已有收藏。
data class FavExample(val word: String, val en: String, val cn: String, val at: Long)
fun AppData.favoriteExamples(): List<FavExample> {
    val arr = state.optJSONArray("favoriteExamples") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val en = o.optString("en"); if (en.isEmpty()) null
        else FavExample(o.optString("word"), en, o.optString("cn"), o.optLong("at"))
    }.sortedByDescending { it.at }
}
fun AppData.isExampleFavorite(word: String, en: String) =
    favoriteExamples().any { it.word == word && it.en == en }
// 切换收藏，返回切换后是否已收藏
fun AppData.toggleExampleFavorite(word: String, en: String, cn: String): Boolean {
    val arr = state.optJSONArray("favoriteExamples")
        ?: JSONArray().also { state.put("favoriteExamples", it) }
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        if (o.optString("word") == word && o.optString("en") == en) {
            arr.remove(i); save(); return false
        }
    }
    arr.put(JSONObject().put("word", word).put("en", en).put("cn", cn)
        .put("at", System.currentTimeMillis()))
    save(); return true
}
// 全 app 同一颗星（v1.47 用户定：任何界面都能收藏单词/例句）：
// 状态直读存储、不缓存本地副本，点按后 holder.bump() 全局重组，
// A 界面收藏/取消，B 界面星态必然一致。
@Composable
fun WordStarBtn(ui: Ui, data: AppData, holder: Holder, word: String,
                testTag: String = "wordStar-$word") {
    val fav = data.isFavorite(word)
    StarBtn(ui, fav, hapticsOn(data), testTag = testTag) {
        data.prog(word).put("favorite", !fav); data.save()
        holder.showToast(if (!fav) "已收藏单词" else "已取消收藏")
        holder.bump()
    }
}
@Composable
fun ExampleStarBtn(ui: Ui, data: AppData, holder: Holder, word: String,
                   en: String, cn: String, testTag: String = "exampleStar-$word") {
    if (en.isBlank()) return
    val fav = data.isExampleFavorite(word, en)
    StarBtn(ui, fav, hapticsOn(data), testTag = testTag) {
        val now = data.toggleExampleFavorite(word, en, cn)
        holder.showToast(if (now) "已收藏例句" else "已取消收藏例句")
        holder.bump()
    }
}

// 合并只增：把 src 的例句收藏并集进本地（按 word+en 去重），返回新增数
fun AppData.mergeFavoriteExamples(srcState: JSONObject): Int {
    val src = srcState.optJSONArray("favoriteExamples") ?: return 0
    val arr = state.optJSONArray("favoriteExamples")
        ?: JSONArray().also { state.put("favoriteExamples", it) }
    val seen = (0 until arr.length()).mapNotNull { i ->
        arr.optJSONObject(i)?.let { it.optString("word") + "|" + it.optString("en") }
    }.toMutableSet()
    var added = 0
    for (i in 0 until src.length()) {
        val o = src.optJSONObject(i) ?: continue
        val key = o.optString("word") + "|" + o.optString("en")
        if (o.optString("en").isNotEmpty() && key !in seen) {
            arr.put(JSONObject(o.toString())); seen.add(key); added++
        }
    }
    return added
}

// ===== 错题 / 收藏列表与导出（unfamiliar 分支仅旧数据兼容，无入口）=====
fun AppData.wordbookEntries(tab: String): List<WordEntry> {
    val rows = progRows()
    val byWord = words().associateBy { it.word }
    fun entryOf(w: String) = byWord[w] ?: resolveEntry(this, w)
    val keys = rows.keys().asSequence().toList()
    return when (tab) {
        "wrong" -> keys.filter { (rows.optJSONObject(it)?.optInt("wrong") ?: 0) > 0 }
            .sortedByDescending { rows.optJSONObject(it)?.optInt("wrong") ?: 0 }.map(::entryOf)
        "favorite" -> keys.filter { rows.optJSONObject(it)?.optBoolean("favorite") == true }.map(::entryOf)
        "custom" -> customEntries()
        else -> keys.filter { rows.optJSONObject(it)?.optBoolean("unfamiliar") == true }.map(::entryOf)
    }
}

fun exportText(title: String, entries: List<WordEntry>, data: AppData): String = buildString {
    appendLine("我的四六级 · $title（${entries.size} 词）")
    appendLine("导出日期 ${todayStr()} · 词书 ${data.currentBook().name}")
    appendLine()
    entries.forEachIndexed { i, e ->
        append("${i + 1}. ${e.word}")
        if (e.phonetic.isNotEmpty()) append("  ${e.phonetic}")
        appendLine()
        val m = shortMeaning(data, e); if (m.isNotEmpty()) appendLine("   $m")
        val note = data.noteOf(e.word); if (note.isNotEmpty()) appendLine("   笔记：$note")
    }
}

// 导入：粘贴导出的文本或纯词表，每行取首个英文词（去编号），去重保序
fun parseImportWords(text: String): List<String> =
    text.lines().mapNotNull { line ->
        Regex("""[A-Za-z][A-Za-z'\-]*""").find(line.trim().removePrefix("-").trim())
            ?.value?.lowercase()
    }.filter { it.length >= 2 }.distinct()

fun shareText(ctx: android.content.Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(intent, title))
}

// ===== 统计 =====
data class Stats(val todayNew: Int, val todayReview: Int, val due: Int, val learned: Int,
    val total: Int, val mastered: Int, val unfamiliar: Int, val streak: Int,
    val quizTotal: Int, val quizCorrect: Int, val stageDist: List<Int>) {
    val accuracy: Int get() = if (quizTotal > 0) Math.round(quizCorrect * 100.0 / quizTotal).toInt() else -1
}
fun AppData.stats(): Stats {
    val c = counts(); val rec = dayRec()
    var qt = 0; var qc = 0
    val days = state.getJSONObject("days")
    for (k in days.keys()) { val d = days.optJSONObject(k) ?: continue
        qt += d.optInt("quizTotal"); qc += d.optInt("quizCorrect") }
    val dist = IntArray(7)
    for (w in words()) { val p = peek(w.word)
        if (p?.optBoolean("seen") == true) dist[p.optInt("stage").coerceIn(0, 6)]++ }
    return Stats(rec.optInt("newDone"), rec.optInt("reviewDone"), c[4], c[1], c[0], c[2], c[3],
        streak(), qt, qc, dist.toList())
}

// ===== 页面：词书选择（词库 tab）=====
@Composable
fun BooksScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    var customInput by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHead(ui, data, "词书选择")
        SectionTitle(ui, "背诵范围", hapticsOn = hapticsOn(data))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "全部", "unfamiliar" to "不熟", "due" to "到期", "new" to "新词")
                .forEach { (id, label) ->
                    Chip(ui, label, data.scopePref() == id, hapticsOn(data), modifier = Modifier.weight(1f)) {
                        data.prefs.put("cet-scope", id); data.save(); holder.bump() } }
        }
        Spacer(Modifier.height(16.dp))
        BOOKS.forEach { book ->
            val list = data.bookWords(book)
            val rows = data.progRows(if (book.kind == "custom") "custom"
                else bankById(book.sourceBankId)!!.progKey)
            val learned = list.count { rows.optJSONObject(it.word)?.optBoolean("seen") == true }
            val current = data.currentBook().id == book.id
            LiquidSurface(ui, Modifier.fillMaxWidth().padding(bottom = 12.dp), radius = 32.dp,
                capsule = false, hapticsOn = hapticsOn(data), onClick = {
                    holder.bankBook = book; holder.bankQuery = ""; holder.bankFilter = "全部"
                    holder.bankShown = 200; holder.screen = "bankList"; holder.bump() }) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(book.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk)
                        if (current) Badge(ui, "正在背", ui.accent)
                        Spacer(Modifier.weight(1f))
                        Text("${list.size} 词 · 已学 $learned", fontSize = 13.sp, color = ui.buttonMuted)
                    }
                    Text(book.sourceNote, fontSize = 11.sp, color = ui.buttonMuted,
                        modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.height(10.dp))
                    LiquidSurface(ui, Modifier.fillMaxWidth().height(44.dp), radius = 999.dp,
                        selected = !current, enabled = !current, hapticsOn = hapticsOn(data),
                        onClick = {
                            data.setBook(book); holder.session = null; holder.quiz = null
                            holder.showToast("已切换到${book.name}") }) {
                        Text(if (current) "正在背这本词书" else "背这本词书",
                            fontWeight = FontWeight.Bold,
                            color = if (current) ui.buttonMuted else ui.link) }
                }
            }
        }
        SectionTitle(ui, "添加自定义词", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (customInput.isEmpty()) Text("英文单词…", color = ui.buttonMuted)
                    BasicTextField(customInput, { customInput = it }, singleLine = true,
                        textStyle = TextStyle(color = ui.buttonInk, fontSize = 16.sp),
                        modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryBtn(ui, "加入自定义词本", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                val w = customInput.trim()
                if (w.isEmpty()) holder.showToast("先输入一个单词")
                else {
                    val e = resolveEntry(data, w)
                    if (data.addCustomWord(e)) { customInput = ""; holder.showToast("已加入自定义词本：${e.word}") }
                    else holder.showToast("自定义词本里已有这个词")
                    holder.bump()
                } }
        }
        Spacer(Modifier.height(12.dp))
        LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 32.dp, capsule = false,
            hapticsOn = hapticsOn(data),
            onClick = { holder.searchFrom = "bank"; holder.screen = "search"; holder.bump() }) {
            Column(Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("英汉词典", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk)
                Text("$DICT_WORD_COUNT 词", fontSize = 13.sp, color = ui.buttonMuted,
                    modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(10.dp))
                Text("查单词", fontWeight = FontWeight.Bold, color = ui.link)
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}

// ===== 页面：复习列表 =====
@Composable
fun ReviewListScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val due = data.dueWords()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHead(ui, data, "复习列表") { holder.screen = "main"; holder.tab = "today"; holder.bump() }
        Text("共 ${due.size} 词到期", color = ui.muted, fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 14.dp))
        if (due.isEmpty()) {
            GlassCard(ui) { Text("今天没有到期的复习词。", color = ui.muted) }
        } else {
            PrimaryBtn(ui, "开始复习（${minOf(due.size, data.targetsReview())} 词）",
                Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) { holder.startReview() }
            Spacer(Modifier.height(14.dp))
            GlassCard(ui) {
                due.take(100).forEachIndexed { i, w ->
                    if (i > 0) { Spacer(Modifier.height(3.dp)); DividerLine(ui); Spacer(Modifier.height(3.dp)) }
                    val p = data.peek(w.word)
                    LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 24.dp, capsule = false,
                        hapticsOn = hapticsOn(data), onClick = {
                            holder.detailStack.add(w to "full|${data.effProgKey()}"); holder.bump() }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(w.word, fontFamily = PrintFont, fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold, color = ui.buttonInk)
                                Text(shortMeaning(data, w), fontSize = 13.sp,
                                    color = ui.buttonMuted, maxLines = 1)
                            }
                            if (p?.optBoolean("unfamiliar") == true) Badge(ui, "生疏", ui.danger)
                            Badge(ui, "第 ${p?.optInt("stage") ?: 0} 阶段 · ${p?.optString("next")}", ui.accent)
                            WordStarBtn(ui, data, holder, w.word)
                        }
                    }
                }
                if (due.size > 100) Text("前 100 词", fontSize = 12.sp, color = ui.muted,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

// ===== 页面：数据看板 =====
@Composable
fun StatsScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val s = data.stats()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHead(ui, data, "数据看板") { holder.screen = "main"; holder.tab = "me"; holder.bump() }
        GlassCard(ui) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlameGraphic(flameLevel(s.streak), 64, s.streak, ui.dark)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("连续打卡 ${s.streak} 天", fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, color = ui.ink)
                    Text("正在背 ${data.currentBook().name} · 累计已学 ${s.learned}/${s.total} 词",
                        fontSize = 13.sp, color = ui.muted)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GlassCard(ui) {
            val cells = listOf(
                "今日新词" to "${s.todayNew}/${data.targetsNew()}",
                "今日复习" to "${s.todayReview}/${data.targetsReview()}",
                "待复习" to "${s.due} 词",
                "已掌握" to "${s.mastered} 词",
                "生疏" to "${s.unfamiliar} 词",
                (if (s.accuracy >= 0) "刷题正确率 ${s.quizCorrect}/${s.quizTotal}" else "刷题正确率") to
                    if (s.accuracy >= 0) "${s.accuracy}%" else "还没刷题")
            cells.chunked(3).forEach { row ->
                Row(Modifier.padding(vertical = 8.dp)) {
                    row.forEach { (label, num) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(num, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ui.accent,
                                textAlign = TextAlign.Center)
                            Text(label, fontSize = 12.sp, color = ui.muted)
                        } }
                }
            }
        }
        SectionTitle(ui, "学习量", hapticsOn = hapticsOn(data))
        Last7(ui, data)
        ListeningStatsSection(ui, data, holder)
        SectionTitle(ui, "艾宾浩斯阶段分布", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val maxV = max(1, s.stageDist.max())
            s.stageDist.forEachIndexed { stage, n ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (stage >= 6) "已掌握" else "间隔 ${STAGE_LABELS[stage]}",
                        fontSize = 13.sp, color = ui.muted, modifier = Modifier.width(84.dp))
                    Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp))
                        .background(ui.divider)) {
                        Box(Modifier.fillMaxHeight()
                            .fillMaxWidth(if (n == 0) 0.01f else n.toFloat() / maxV)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (stage >= 6) ui.green else ui.accent))
                    }
                    Text(" $n", fontSize = 13.sp, color = ui.ink, modifier = Modifier.width(52.dp))
                }
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

// ===== 页面：错题本 / 收藏 / 自定义（生词本已移除）=====
@Composable
fun WordbookScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val ctx = LocalContext.current
    val tabs = listOf("wrong" to "错题本",
        "favorite" to "收藏", "custom" to "自定义")
    if (holder.wordbookTab !in tabs.map { it.first }) holder.wordbookTab = "favorite"
    val entries = data.wordbookEntries(holder.wordbookTab)
    val title = tabs.first { it.first == holder.wordbookTab }.second
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHead(ui, data, title) { holder.screen = "main"; holder.tab = "today"; holder.bump() }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEach { (id, label) ->
                Chip(ui, label, holder.wordbookTab == id, hapticsOn(data), modifier = Modifier.weight(1f)) {
                    holder.wordbookTab = id; holder.selectMode = false
                    holder.selectedWords.clear(); holder.bump() } }
        }
        Spacer(Modifier.height(12.dp))
        val favExamples = if (holder.wordbookTab == "favorite") data.favoriteExamples() else emptyList()
        Text(if (holder.wordbookTab == "favorite")
                "共 ${entries.size} 词 · ${favExamples.size} 句例句"
            else "共 ${entries.size} 词", color = ui.muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        var importOpen by remember { mutableStateOf(false) }
        var importText by remember { mutableStateOf("") }
        GhostBtn(ui, if (importOpen) "收起导入" else "导入词表（粘贴）",
            Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) { importOpen = !importOpen }
        if (importOpen) {
            Spacer(Modifier.height(10.dp))
            GlassCard(ui) {
                Row(Modifier.buttonGlass(ui, 24.dp).focusGlow(ui, 24.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (importText.isEmpty()) Text("在此粘贴…", color = ui.buttonMuted)
                        BasicTextField(importText, { importText = it }, singleLine = false,
                            textStyle = TextStyle(color = ui.buttonInk, fontSize = 15.sp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryBtn(ui, "确认导入", Modifier.fillMaxWidth(),
                    enabled = importText.isNotBlank(), hapticsOn = hapticsOn(data)) {
                    val words = parseImportWords(importText)
                    var added = 0
                    words.forEach { w ->
                        val e = resolveEntry(data, w)
                        when (holder.wordbookTab) {
                            "custom" -> if (data.addCustomWord(e)) added++
                            "favorite" -> { if (!data.isFavorite(e.word)) added++
                                data.prog(e.word).put("favorite", true) }
                            "wrong" -> { val p = data.prog(e.word)
                                if (p.optInt("wrong") == 0) { p.put("wrong", 1); added++ } }
                            else -> { val p = data.prog(e.word)
                                if (!p.optBoolean("unfamiliar")) added++
                                p.put("unfamiliar", true) }
                        }
                    }
                    data.save(); importText = ""; importOpen = false
                    holder.showToast("已导入 $added 个词（共识别 ${words.size} 个）")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (entries.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryBtn(ui, "单独刷一遍", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                    holder.startWordbook(entries, title) }
                GhostBtn(ui, "导出", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                    shareText(ctx, title, exportText(title, entries, data)) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostBtn(ui, if (holder.selectMode) "退出多选" else "批量移除",
                    Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                    holder.selectMode = !holder.selectMode
                    holder.selectedWords.clear(); holder.bump() }
                GhostBtn(ui, "一键清空", Modifier.weight(1f), hapticsOn = hapticsOn(data),
                    color = ui.danger) { holder.wordbookConfirm = "clear"; holder.bump() }
            }
            if (holder.selectMode) {
                Spacer(Modifier.height(10.dp))
                PrimaryBtn(ui, "移除所选（${holder.selectedWords.size}）",
                    Modifier.fillMaxWidth(), enabled = holder.selectedWords.isNotEmpty(),
                    hapticsOn = hapticsOn(data)) {
                    holder.removeFromWordbook(holder.selectedWords.toSet())
                    holder.selectMode = false; holder.selectedWords.clear() }
            }
            Spacer(Modifier.height(14.dp))
            GlassCard(ui) {
                entries.take(200).forEachIndexed { i, w ->
                    if (i > 0) { Spacer(Modifier.height(3.dp)); DividerLine(ui); Spacer(Modifier.height(3.dp)) }
                    val p = data.peek(w.word)
                    LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 24.dp, capsule = false,
                        selected = holder.selectMode && w.word in holder.selectedWords,
                        hapticsOn = hapticsOn(data), onClick = {
                            if (holder.selectMode) {
                                if (w.word in holder.selectedWords) holder.selectedWords.remove(w.word)
                                else holder.selectedWords.add(w.word)
                                holder.bump()
                            } else {
                                holder.detailStack.add(w to "full|${data.effProgKey()}"); holder.bump()
                            } }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (holder.selectMode)
                                Text(if (w.word in holder.selectedWords) "● " else "○ ",
                                    color = ui.accent, fontSize = 16.sp)
                            Column(Modifier.weight(1f)) {
                                Text(w.word, fontFamily = PrintFont, fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold, color = ui.buttonInk)
                                Text(shortMeaning(data, w), fontSize = 13.sp,
                                    color = ui.buttonMuted, maxLines = 1)
                                val note = data.noteOf(w.word)
                                if (note.isNotEmpty()) Text("笔记：$note", fontSize = 12.sp,
                                    color = ui.buttonMuted, maxLines = 1)
                            }
                            if (holder.wordbookTab == "wrong")
                                Badge(ui, "错 ${p?.optInt("wrong") ?: 0} 次", ui.danger)
                            WordStarBtn(ui, data, holder, w.word)
                        }
                    }
                }
                if (entries.size > 200) Text("前 200 词",
                    fontSize = 12.sp, color = ui.muted, modifier = Modifier.padding(top = 8.dp))
            }
        } else if (favExamples.isEmpty()) {
            GlassCard(ui) { Text("空。", color = ui.muted) }
        }
        // 例句收藏列表（v1.47）：收藏页签下展示，星钮取消收藏，点卡进单词详情
        if (holder.wordbookTab == "favorite" && favExamples.isNotEmpty()) {
            SectionTitle(ui, "例句收藏", hapticsOn = hapticsOn(data))
            GlassCard(ui) {
                favExamples.forEachIndexed { i, fe ->
                    if (i > 0) { Spacer(Modifier.height(3.dp)); DividerLine(ui); Spacer(Modifier.height(3.dp)) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            LiquidSurface(ui, radius = 24.dp, capsule = false,
                                hapticsOn = hapticsOn(data), onClick = {
                                    holder.detailStack.add(
                                        resolveEntry(data, fe.word) to "full|${data.effProgKey()}")
                                    holder.bump() }) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(fe.en, fontFamily = PrintFont, fontSize = 15.sp,
                                        color = ui.buttonInk)
                                    if (fe.cn.isNotEmpty()) Text(fe.cn, fontSize = 13.sp,
                                        color = ui.buttonMuted,
                                        modifier = Modifier.padding(top = 3.dp))
                                    Text(fe.word, fontFamily = PrintFont, fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold, color = ui.accent,
                                        modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        StarBtn(ui, true, hapticsOn(data),
                            testTag = "favExampleStar-${fe.word}") {
                            data.toggleExampleFavorite(fe.word, fe.en, fe.cn)
                            holder.showToast("已取消收藏例句"); holder.bump() }
                    }
                }
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

// ===== 设置新增分区 =====
@Composable
fun SettingsSpecSection(ui: Ui, data: AppData, holder: Holder) {
    val ctx = LocalContext.current
    fun switchRow(title: String, desc: String, on: Boolean, toggle: () -> Unit) { }
    SectionTitle(ui, "学习与显示", hapticsOn = hapticsOn(data))
    GlassCard(ui) {
        Text("深浅模式", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("auto" to "跟随系统", "light" to "浅色", "dark" to "深色").forEach { (id, label) ->
                Chip(ui, label, data.themeMode() == id, hapticsOn(data), modifier = Modifier.weight(1f)) {
                    data.prefs.put("cet-theme-mode", id)
                    if (id == "auto") data.prefs.remove("cet-theme")
                    else data.prefs.put("cet-theme", id)
                    data.save(); holder.bump() } }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Text("字体大小", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.9f to "小", 1f to "标准", 1.1f to "大", 1.2f to "特大").forEach { (v, label) ->
                Chip(ui, label, kotlin.math.abs(data.fontScale() - v) < 0.01f, hapticsOn(data), modifier = Modifier.weight(1f)) {
                    data.prefs.put("cet-font-scale", v.toString()); data.save(); holder.bump() } }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Text("发音语速", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.75f to "慢速", 1f to "标准", 1.25f to "快速").forEach { (v, label) ->
                Chip(ui, label, kotlin.math.abs(data.speechRate() - v) < 0.01f, hapticsOn(data), modifier = Modifier.weight(1f)) {
                    data.prefs.put("cet-speech-rate", v.toString())
                    Audio.rate = v; data.save(); holder.bump() } }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("自动播放发音", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
 }
            SwitchPill(ui, data.autoPlay(), hapticsOn(data)) {
                data.prefs.put("cet-autoplay", if (data.autoPlay()) "off" else "on")
                data.save(); holder.bump() }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("动画", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
 }
            SwitchPill(ui, data.animOn(), hapticsOn(data)) {
                data.prefs.put("cet-anim", if (data.animOn()) "off" else "on")
                data.save(); holder.bump() }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Text("复习强度", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("gentle" to "轻", "standard" to "标准", "intensive" to "强").forEach { (id, label) ->
                Chip(ui, label,
                    data.prefs.optString("cet-review-intensity").ifEmpty { "standard" } == id,
                    hapticsOn(data), modifier = Modifier.weight(1f)) {
                    data.prefs.put("cet-review-intensity", id); data.save(); holder.bump() } }
        }
        Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("复习提醒", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
 }
            SwitchPill(ui, data.reminderOn(), hapticsOn(data)) {
                val next = !data.reminderOn()
                data.prefs.put("cet-reminder", if (next) "on" else "off"); data.save()
                if (next) Reminder.schedule(ctx, data.reminderTime())
                else Reminder.cancel(ctx)
                holder.bump() }
        }
        if (data.reminderOn()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("08:00", "12:30", "20:00", "21:30").forEach { t ->
                    Chip(ui, t, data.reminderTime() == t, hapticsOn(data), modifier = Modifier.weight(1f)) {
                        data.prefs.put("cet-reminder-time", t); data.save()
                        Reminder.schedule(ctx, t); holder.bump() } }
            }
        }
    }
    SectionTitle(ui, "每日目标", hapticsOn = hapticsOn(data))
    TargetCard(ui, data, holder)
}
