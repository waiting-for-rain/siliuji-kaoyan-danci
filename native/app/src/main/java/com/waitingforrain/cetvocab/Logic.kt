package com.waitingforrain.cetvocab

import org.json.JSONObject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

data class Item(val w: WordEntry, val kind: String) // new/review/unfamiliar
class Mark {
    var kind = ""; var shown = 0; var passed = false; var done = false
    var everUnknown = false; var judgment: String? = null
    var snapshot: Snapshot? = null; var replacement: String? = null
    var repeatRounds: java.util.SortedSet<Int> = sortedSetOf(); var hintUsed = false
}
class Snapshot(val progJson: String?, val newWordList: List<String>?, val newDone: Int,
    val reviewDone: Int, val known: Int, val unknown: Int, val easy: Int,
    val everUnknown: Boolean, val repeatRounds: Set<Int>, val fuzzy: Int = 0)

class Session(val title: String, val list: MutableList<Item>) {
    var queue = ArrayDeque<Item>(); var round = listOf<Item>()
    var roundQueue = ArrayDeque<Item>(); var roundNo = 0
    val map = HashMap<String, Mark>()
    var current: Item? = null; var phase = "self" // self/detail
    var verdict: String? = null; var detailOrigin: String? = null
    var hintLevel = 0; var hintUsed = false
    var knownMarks = 0; var unknownMarks = 0; var easyMarks = 0; var fuzzyMarks = 0
    var mode = "card" // card/listen/dictation
    var total = list.size
    init { list.forEach { map[it.w.word] = Mark().apply { kind = it.kind } }; queue.addAll(list) }
}

class QuizQ(val word: WordEntry, val type: String, val stem: String, val answer: String,
    val options: List<String>) { var picked: String? = null }
class Quiz(val scope: String, val type: String, val qs: List<QuizQ>) {
    var idx = 0; var settled = false
    val correct get() = qs.count { it.picked == it.answer }
}

class Holder(val data: AppData) {
    var version by mutableIntStateOf(0)
    var tab = "today"; var screen = "main" // main/learn/summary/learnDone/learnEmpty/quizRun/quizResult/quizEmpty/search/settings/legal/flameLevels/bankList
    var searchFrom = "today"; var legalId = "about"
    var bankCat: Bank? = null; var bankBook: BookDef? = null
    var bankQuery = ""; var bankFilter = "全部"; var bankShown = 200
    var wordbookTab = "unfamiliar"; var selectMode = false
    val selectedWords = LinkedHashSet<String>(); var wordbookConfirm: String? = null
    var aiWord: WordEntry? = null; var aiResult = ""; var aiBusy = false
    var session: Session? = null; var quiz: Quiz? = null
    var quizScope = "learned"; var quizType = "en2cn"; var quizSize = 10
    val detailStack = ArrayList<Pair<WordEntry, String>>() // entry, mode core/full + progKey encoded mode|progKey
    var toast: String? = null
    var flamePopup = false; var exitConfirm: String? = null // learn/quiz
    var articleWord: String? = null
    var article: JSONObject? = null; var articleDate = ""; var articleIsLatest = false
    var articleGenerating = false; var netNote = ""
    var reportedAt = 0L; var pollingUntil = 0L
    var splashDone = false
    // v1.39 数据恢复：结果弹窗文案 / 是否附带「导入恢复词表」/ 设置内待确认动作(old/import)
    var recoveryMsg: String? = null; var recoveryOfferImport = false
    var recoveryConfirm: String? = null; var recoveryBusy = false
    var oldDataReaderOverride: (((OldDataResult) -> Unit) -> Unit)? = null // 自检注入样本
    fun bump() { version++ }
    fun showToast(t: String) { toast = t; bump() }

    // ---------- 背词 ----------
    fun startDaily(): Boolean {
        val rec = data.dayRec(); val scope = data.scopePref()
        if (scope == "unfamiliar") return startUnfamiliar()
        val reviewCap = maxOf(0, data.targetsReview() - rec.optInt("reviewDone"))
        val due = if (scope == "new") emptyList() else data.dueWords().take(reviewCap).map {
            Item(it, if (data.peek(it.word)?.optBoolean("unfamiliar") == true) "unfamiliar" else "review") }
        val newCap = maxOf(0, data.targetsNew() - rec.optInt("newDone"))
        val pool = data.words().filter { val p = data.peek(it.word)
            (p == null || !p.optBoolean("seen")) && p?.optBoolean("unfamiliar") != true }
        val news = if (scope == "due") emptyList() else sample(pool, newCap).map { Item(it, "new") }
        val items = due + news
        if (items.isEmpty()) { screen = "learnEmpty"; bump(); return false }
        session = Session("今日学习", items.toMutableList()).apply { mode = data.learnModePref() }
        startRound(); return true
    }
    fun startReview(): Boolean {
        val items = data.dueWords().take(maxOf(1, data.targetsReview())).map {
            Item(it, if (data.peek(it.word)?.optBoolean("unfamiliar") == true) "unfamiliar" else "review") }
        if (items.isEmpty()) { showToast("今天没有到期的复习词"); return false }
        session = Session("到期复习", items.toMutableList()).apply { mode = data.learnModePref() }
        startRound(); return true
    }
    fun startWordbook(entries: List<WordEntry>, title: String): Boolean {
        if (entries.isEmpty()) { showToast("这里还没有词"); return false }
        val items = entries.shuffled().take(105).map {
            Item(it, if (data.peek(it.word)?.optBoolean("seen") == true) "review" else "new") }
        session = Session(title, items.toMutableList()).apply { mode = data.learnModePref() }
        startRound(); return true
    }
    fun removeFromWordbook(words: Set<String>) {
        when (wordbookTab) {
            "custom" -> data.removeCustomWords(words)
            "wrong" -> words.forEach { data.prog(it).put("wrong", 0) }
            "favorite" -> words.forEach { data.prog(it).put("favorite", false) }
            else -> words.forEach { data.prog(it).put("unfamiliar", false).put("removeProg", 0) }
        }
        data.save(); showToast("已移除 ${words.size} 个词")
    }
    fun clearWordbook() {
        val all = data.wordbookEntries(wordbookTab).map { it.word }.toSet()
        if (all.isNotEmpty()) removeFromWordbook(all)
    }
    fun startUnfamiliar(): Boolean {
        val items = data.words().filter { data.peek(it.word)?.optBoolean("unfamiliar") == true }
            .shuffled().map { Item(it, "unfamiliar") }
        if (items.isEmpty()) { showToast("还没有生疏词，先背一组新词吧"); return false }
        session = Session("生疏词复习", items.toMutableList()).apply { mode = data.learnModePref() }
        startRound(); return true
    }
    fun startRound() {
        val s = session ?: return
        var nextNo = s.roundNo + 1
        fun repeatsFor(no: Int) = s.list.filter { s.map[it.w.word]?.repeatRounds?.contains(no) == true }
        var repeats = repeatsFor(nextNo)
        if (s.queue.isEmpty() && repeats.isEmpty()) {
            val future = s.list.flatMap { s.map[it.w.word]?.repeatRounds ?: emptySet() }
                .filter { it > s.roundNo }.minOrNull()
            if (future == null) { screen = "learnDone"; bump(); return }
            nextNo = future; repeats = repeatsFor(nextNo)
        }
        s.roundNo = nextNo
        val round = ArrayList<Item>()
        for (it in repeats) {
            if (round.size < 7) round.add(it)
            else { val m = s.map[it.w.word]!!; m.repeatRounds.remove(nextNo); m.repeatRounds.add(nextNo + 1) }
        }
        while (round.size < 7 && s.queue.isNotEmpty()) {
            val it = s.queue.removeFirst()
            if (round.none { r -> r.w.word == it.w.word }) round.add(it)
        }
        s.round = round; s.roundQueue = ArrayDeque(round)
        presentNext()
    }
    fun presentNext() {
        val s = session ?: return
        if (s.roundQueue.isEmpty()) { advanceLearn(); return }
        val it = s.roundQueue.removeFirst()
        s.current = it; s.phase = "self"; s.verdict = null; s.detailOrigin = null
        s.hintLevel = 0; s.hintUsed = false
        s.map[it.w.word]?.let { it.shown++; it.hintUsed = false }
        screen = "learn"; bump()
    }
    fun hasFutureWork(): Boolean {
        val s = session ?: return false
        return s.queue.isNotEmpty() || s.list.any { item ->
            s.map[item.w.word]?.repeatRounds?.any { it > s.roundNo } == true }
    }
    fun advanceLearn() {
        screen = if (hasFutureWork()) "summary" else "learnDone"
        bump()
    }
    fun snapshotOf(item: Item): Snapshot {
        val s = session!!; val m = s.map[item.w.word]!!
        val d = data.state.getJSONObject("days").optJSONObject(todayStr())
        val arr = d?.optJSONArray("newWordList")
        val rec = data.dayRec()
        return Snapshot(data.peek(item.w.word)?.toString(),
            arr?.let { a -> (0 until a.length()).map { a.optString(it) } },
            rec.optInt("newDone"), rec.optInt("reviewDone"),
            s.knownMarks, s.unknownMarks, s.easyMarks, m.everUnknown, m.repeatRounds.toSet(), s.fuzzyMarks)
    }
    fun restoreSnapshot(item: Item) {
        val s = session!!; val m = s.map[item.w.word]!!
        val snap = m.snapshot ?: return
        val rows = data.progRows()
        if (snap.progJson == null) rows.remove(item.w.word)
        else rows.put(item.w.word, JSONObject(snap.progJson))
        val d = data.dayObj(todayStr())
        if (snap.newWordList == null) d.remove("newWordList")
        else d.put("newWordList", org.json.JSONArray(snap.newWordList))
        val rec = data.dayRec()
        rec.put("newDone", snap.newDone).put("reviewDone", snap.reviewDone)
        s.knownMarks = snap.known; s.unknownMarks = snap.unknown; s.easyMarks = snap.easy; s.fuzzyMarks = snap.fuzzy
        m.everUnknown = snap.everUnknown
        m.repeatRounds = snap.repeatRounds.toSortedSet()
        m.replacement?.let { rep ->
            s.queue.removeAll { it.w.word == rep }
            s.roundQueue.removeAll { it.w.word == rep }
            s.list.removeAll { it.w.word == rep }
            s.map.remove(rep); s.total = s.list.size; m.replacement = null
        }
        m.judgment = null; m.snapshot = null
        data.save()
    }
    fun scheduleRepeats(item: Item) {
        val s = session!!; val m = s.map[item.w.word]!!
        m.repeatRounds.add(s.roundNo + 1); m.repeatRounds.add(s.roundNo + 2)
        m.passed = false; m.done = false
    }
    fun applyJudgment(item: Item, verdict: String): Boolean {
        val s = session!!; val m = s.map[item.w.word]!!
        if (m.judgment == verdict) return false
        if (m.judgment != null) restoreSnapshot(item)
        m.snapshot = snapshotOf(item)
        val p = data.prog(item.w.word); val t = todayStr()
        val isNew = !p.optBoolean("seen")
        if (isNew) { p.put("seen", true)
            if (p.optString("firstSeen").isEmpty()) p.put("firstSeen", t)
            data.recordTodayNewWord(item.w.word) }
        if (p.optString("firstSeen").isEmpty()) p.put("firstSeen", t)
        p.put("seenCount", p.optInt("seenCount") + 1)
        when (verdict) {
            "known" -> { p.put("correctCount", p.optInt("correctCount") + 1); s.knownMarks++
                val st = p.optInt("stage")
                if (st < 6) { p.put("stage", st + 1); p.put("next", addDays(t, data.intervalDays(INTERVALS[st + 1]))) }
                if (item.kind != "new" && p.optBoolean("unfamiliar")) {
                    p.put("unfamiliar", false).put("removeProg", 0) } }
            "unknown" -> { p.put("wrong", p.optInt("wrong") + 1); s.unknownMarks++
                m.everUnknown = true
                p.put("stage", 0).put("next", addDays(t, data.intervalDays(1))).put("unfamiliar", true).put("removeProg", 0) }
            // 模糊（总规范新增中间档，不替代扇贝认识/不认识）：阶段不升不降，
            // 间隔取下一档一半（至少1天），进生疏名单并跨组巩固，不计错。
            "fuzzy" -> { s.fuzzyMarks++
                val st = p.optInt("stage")
                val base = INTERVALS[minOf(st + 1, 6)]
                p.put("next", addDays(t, data.intervalDays(maxOf(1, (base + 1) / 2))))
                    .put("unfamiliar", true).put("removeProg", 0) }
            "easy" -> { p.put("correctCount", p.optInt("correctCount") + 1); s.easyMarks++
                p.put("stage", 6).put("next", "").put("unfamiliar", false).put("removeProg", 0) }
        }
        if (p.optString("lastDone") != t) {
            p.put("lastDone", t); val rec = data.dayRec()
            if (item.kind == "new") { if (verdict != "easy") rec.put("newDone", rec.optInt("newDone") + 1) }
            else rec.put("reviewDone", rec.optInt("reviewDone") + 1)
        }
        m.judgment = verdict; data.save()
        if (verdict == "easy" && item.kind == "new") drawReplacement(item)
        return true
    }
    fun drawReplacement(item: Item) {
        val s = session!!
        val inList = s.list.map { it.w.word }.toSet()
        val pool = data.words().filter { val p = data.peek(it.word)
            (p == null || !p.optBoolean("seen")) && p?.optBoolean("unfamiliar") != true &&
            it.word !in inList }
        if (pool.isEmpty()) return
        val rep = Item(pool.random(), "new")
        s.list.add(rep); s.queue.addLast(rep)
        s.map[rep.w.word] = Mark().apply { kind = "new" }
        s.total = s.list.size
        s.map[item.w.word]?.replacement = rep.w.word
    }
    fun answerLearn(known: Boolean) {
        val s = session ?: return; val item = s.current ?: return
        val m = s.map[item.w.word]!!
        if (known && !s.hintUsed) {
            if (m.judgment == null) applyJudgment(item, "known")
            s.verdict = "known"; s.detailOrigin = "known"
        } else if (known && s.hintUsed) {
            if (m.judgment != "unknown") applyJudgment(item, "unknown")
            scheduleRepeats(item); s.verdict = "unknown"; s.detailOrigin = "hint"
        } else {
            if (m.judgment != "unknown") applyJudgment(item, "unknown")
            scheduleRepeats(item); s.verdict = "unknown"; s.detailOrigin = "unknown"
        }
        s.phase = "detail"; bump()
    }
    fun answerFuzzy() {
        val s = session ?: return; val item = s.current ?: return
        val m = s.map[item.w.word]!!
        if (m.judgment != "fuzzy") applyJudgment(item, "fuzzy")
        scheduleRepeats(item); s.verdict = "fuzzy"; s.detailOrigin = "fuzzy"
        s.phase = "detail"; bump()
    }
    fun answerEasy() {
        val s = session ?: return; val item = s.current ?: return
        val m = s.map[item.w.word]!!
        if (m.judgment != null || s.hintUsed) return
        applyJudgment(item, "easy")
        s.verdict = "easy"; s.detailOrigin = "easy"; s.phase = "detail"; bump()
    }
    fun toggleUnknownInDetail() {
        val s = session ?: return; val item = s.current ?: return
        val m = s.map[item.w.word]!!
        if (s.verdict == "unknown" && s.detailOrigin in listOf("known", "easy", "hint", "fuzzy")) {
            val origin = s.detailOrigin
            restoreSnapshot(item)
            val back = when (origin) { "easy" -> "easy"; "fuzzy" -> "fuzzy"; else -> "known" }
            applyJudgment(item, back)
            if (back == "fuzzy") scheduleRepeats(item)
            s.verdict = back; s.detailOrigin = origin
        } else if (s.verdict == "unknown") {
            restoreSnapshot(item)
            s.phase = "self"; s.verdict = null; s.detailOrigin = null
            s.hintLevel = 0; s.hintUsed = false; m.hintUsed = false
        } else {
            val prev = s.verdict ?: "known"
            applyJudgment(item, "unknown"); scheduleRepeats(item)
            s.verdict = "unknown"; s.detailOrigin = prev
        }
        bump()
    }
    fun passCurrent() {
        val s = session ?: return; val item = s.current ?: return
        val m = s.map[item.w.word]!!
        if (m.repeatRounds.none { it > s.roundNo }) { m.passed = true; m.done = true }
        m.snapshot = null
        presentNext()
    }
    fun hintSteps(item: Item): List<String> =
        if (item.w.example.isNotEmpty()) listOf("example", "assoc") else listOf("assoc")

    // ---------- 刷题 ----------
    fun quizPool(scope: String): List<WordEntry> = when (scope) {
        "unfamiliar" -> data.words().filter { data.peek(it.word)?.optBoolean("unfamiliar") == true }
        "all" -> data.words()
        else -> data.words().filter { data.peek(it.word)?.optBoolean("seen") == true }
    }
    fun startQuiz(scope: String, type: String, size: Int) {
        val pool = quizPool(scope)
        if (pool.size < 4) { screen = "quizEmpty"; bump(); return }
        val picked = sample(pool, minOf(size, pool.size))
        val all = data.words()
        val qs = picked.map { w ->
            val qtype = if (type == "mixed") (if (kotlin.random.Random.nextBoolean()) "en2cn" else "cn2en") else type
            val answer = if (qtype == "en2cn") coreMeaningText(data, w) else w.word
            val distract = ArrayList<String>(); var guard = 0
            while (distract.size < 3 && guard < 60) { guard++
                val c = all.random()
                val v = if (qtype == "en2cn") coreMeaningText(data, c) else c.word
                if (c.word != w.word && v != answer && v !in distract && v.isNotEmpty()) distract.add(v) }
            if (distract.size < 3) for (c in all) {
                val v = if (qtype == "en2cn") coreMeaningText(data, c) else c.word
                if (c.word != w.word && v != answer && v !in distract && v.isNotEmpty()) distract.add(v)
                if (distract.size >= 3) break }
            QuizQ(w, qtype, if (qtype == "en2cn") w.word else coreMeaningText(data, w),
                answer, (listOf(answer) + distract).shuffled())
        }
        quiz = Quiz(scope, type, qs); screen = "quizRun"; bump()
    }
    fun settleQuiz() {
        val q = quiz ?: return; if (q.settled) return; q.settled = true
        val rec = data.dayRec(); val t = todayStr()
        rec.put("quizTotal", rec.optInt("quizTotal") + q.qs.size)
            .put("quizCorrect", rec.optInt("quizCorrect") + q.correct)
        for (qq in q.qs) {
            val p = data.prog(qq.word.word); val isNew = !p.optBoolean("seen")
            if (isNew) { p.put("seen", true)
                if (p.optString("firstSeen").isEmpty()) p.put("firstSeen", t) }
            p.put("seenCount", p.optInt("seenCount") + 1)
            if (qq.picked == qq.answer) {
                p.put("correctCount", p.optInt("correctCount") + 1)
                if (!isNew && p.optBoolean("unfamiliar")) p.put("unfamiliar", false).put("removeProg", 0)
                if (isNew && p.optInt("stage") == 0) p.put("stage", 1).put("next", addDays(t, data.intervalDays(1)))
            } else {
                p.put("wrong", p.optInt("wrong") + 1).put("unfamiliar", true)
                    .put("removeProg", 0).put("stage", 0).put("next", addDays(t, data.intervalDays(1)))
            }
        }
        data.save()
    }
}
