package com.waitingforrain.cetvocab

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// v1.39 数据恢复：
// 1) 强制重读旧版 WebView 数据（localStorage + IndexedDB 短文），与原生数据逐词/逐日合并，
//    只增不减，绝不覆盖丢失；旧数据读不到（多为卸载/清除数据后随之删除）时明确提示且不清空现有数据。
// 2) 尽力恢复词表（本地包内资产 recovery-words.json，个人数据不入仓库）：同步种子词表 +
//    已发布今日短文新词，合并去重后只增导入；不编造打卡/火苗/生疏，stage 用保守默认值 1，
//    复习到期日按每天上限 90 词分散。资产缺失（通用源码构建）时入口如实说明，不静默失败。

sealed class OldDataResult {
    class Found(val state: JSONObject, val prefs: JSONObject, val articles: JSONObject) : OldDataResult()
    class NotFound(val reason: String) : OldDataResult()
    class Failed(val reason: String) : OldDataResult()
}

data class RecoveryEntry(val word: String, val date: String,
    val banks: List<String>, val source: String) // source: seed / article

fun JSONObject.keyList(): List<String> = keys().asSequence().toList()

// 四级精选口径计数（与今日页「已学 x/2607」一致）；词库未加载时退化为全部进度行。
fun cet4Counts(data: AppData): IntArray { // learned, unfamiliar, mastered
    val words = data.repo.banksWords["cet4"]?.map { it.word }?.toSet()
    val rows = data.state.optJSONObject("progress")?.optJSONObject("cet4") ?: JSONObject()
    var learned = 0; var unf = 0; var mastered = 0
    for (w in rows.keyList()) {
        if (words != null && w !in words) continue
        val r = rows.optJSONObject(w) ?: continue
        if (r.optBoolean("seen")) { learned++; if (r.optInt("stage") >= 6) mastered++ }
        if (r.optBoolean("unfamiliar")) unf++
    }
    return intArrayOf(learned, unf, mastered)
}
fun activeDays(data: AppData): Int {
    val days = data.state.optJSONObject("days") ?: return 0
    return days.keyList().count { d ->
        val o = days.optJSONObject(d) ?: return@count false
        o.optInt("newDone") + o.optInt("reviewDone") + o.optInt("quizTotal") > 0 }
}

// 逐词合并：seen/unfamiliar/mastered 取或，计数与 stage 取较大，firstSeen 取较早，
// lastDone 取较晚，next 取 lastDone 较晚一方的（同日取较早到期）。只增不减、幂等。
fun mergeProgressRow(dst: JSONObject, src: JSONObject) {
    val dstLast = dst.optString("lastDone"); val srcLast = src.optString("lastDone")
    val srcNewer = srcLast > dstLast
    dst.put("seen", dst.optBoolean("seen") || src.optBoolean("seen"))
    dst.put("unfamiliar", dst.optBoolean("unfamiliar") || src.optBoolean("unfamiliar"))
    if (dst.optBoolean("favorite") || src.optBoolean("favorite")) dst.put("favorite", true)
    dst.put("mastered", dst.optBoolean("mastered") || src.optBoolean("mastered"))
    dst.put("stage", maxOf(dst.optInt("stage"), src.optInt("stage")).coerceIn(0, 6))
    dst.put("wrong", maxOf(dst.optInt("wrong"), src.optInt("wrong")))
    dst.put("seenCount", maxOf(dst.optInt("seenCount"), src.optInt("seenCount")))
    dst.put("correctCount", maxOf(dst.optInt("correctCount"), src.optInt("correctCount")))
    dst.put("removeProg", maxOf(dst.optInt("removeProg"), src.optInt("removeProg")))
    val firsts = listOf(dst.optString("firstSeen"), src.optString("firstSeen")).filter { it.isNotEmpty() }
    if (firsts.isNotEmpty()) dst.put("firstSeen", firsts.min())
    if (srcLast.isNotEmpty() && srcNewer) dst.put("lastDone", srcLast)
    val dstNext = dst.optString("next"); val srcNext = src.optString("next")
    val next = when {
        srcNewer && srcNext.isNotEmpty() -> srcNext
        dstNext.isEmpty() -> srcNext
        srcNext.isEmpty() -> dstNext
        srcLast == dstLast -> minOf(dstNext, srcNext)
        else -> dstNext
    }
    dst.put("next", if (dst.optInt("stage") >= 6) "" else next)
    // 其余未知字段：dst 缺失时补 src，不覆盖已有
    for (k in src.keyList()) if (!dst.has(k)) dst.put(k, src.opt(k))
}

// 旧版 days 顶层计数无 banks 分账时，先归入其级别精选库，避免 save() 按分账重算时清零。
private fun normalizeDayBanks(day: JSONObject, level: String) {
    var banks = day.optJSONObject("banks")
    if (banks == null) { banks = JSONObject(); day.put("banks", banks) }
    val top = day.optInt("newDone") + day.optInt("reviewDone") +
        day.optInt("quizTotal") + day.optInt("quizCorrect")
    if (banks.length() == 0 && top > 0) {
        banks.put("$level-core", JSONObject()
            .put("newDone", day.optInt("newDone")).put("reviewDone", day.optInt("reviewDone"))
            .put("quizTotal", day.optInt("quizTotal")).put("quizCorrect", day.optInt("quizCorrect")))
    }
}

// 打卡分账合并：逐日逐词库计数取较大，newWordList 并集保序。只增不减、幂等。
fun mergeDays(dstState: JSONObject, srcState: JSONObject) {
    val dstDays = dstState.optJSONObject("days") ?: JSONObject().also { dstState.put("days", it) }
    val srcDays = srcState.optJSONObject("days") ?: return
    val dstLevel = if (dstState.optString("level") == "cet6") "cet6" else "cet4"
    val srcLevel = if (srcState.optString("level") == "cet6") "cet6" else "cet4"
    for (date in srcDays.keyList()) {
        val src = srcDays.optJSONObject(date) ?: continue
        normalizeDayBanks(src, srcLevel)
        val dst = dstDays.optJSONObject(date) ?: JSONObject()
            .put("newDone", 0).put("reviewDone", 0).put("quizTotal", 0).put("quizCorrect", 0)
            .put("banks", JSONObject()).also { dstDays.put(date, it) }
        normalizeDayBanks(dst, dstLevel)
        val dstBanks = dst.getJSONObject("banks"); val srcBanks = src.optJSONObject("banks") ?: JSONObject()
        for (bk in srcBanks.keyList()) {
            val s = srcBanks.optJSONObject(bk) ?: continue
            val d = dstBanks.optJSONObject(bk) ?: JSONObject()
                .put("newDone", 0).put("reviewDone", 0).put("quizTotal", 0).put("quizCorrect", 0)
                .also { dstBanks.put(bk, it) }
            for (f in listOf("newDone", "reviewDone", "quizTotal", "quizCorrect"))
                d.put(f, maxOf(d.optInt(f), s.optInt(f)))
        }
        // 顶层合计取两边分账/顶层的较大口径，save() 还会按分账重算，这里先保底不减
        for (f in listOf("newDone", "reviewDone", "quizTotal", "quizCorrect"))
            dst.put(f, maxOf(dst.optInt(f), src.optInt(f)))
        val merged = ArrayList<String>()
        for (arr in listOf(dst.optJSONArray("newWordList"), src.optJSONArray("newWordList")))
            if (arr != null) for (i in 0 until arr.length()) {
                val w = arr.optString(i); if (w.isNotEmpty() && w !in merged) merged.add(w) }
        if (merged.isNotEmpty()) dst.put("newWordList", JSONArray(merged))
    }
}

// 设置合并规则：原生已有非默认值优先（原生版使用在后、视为较新）；原生为默认而旧版有自定义时取旧版。
// prefs 逐键：原生缺失才补旧版；短文缓存取日期较新者；上报标记取并集。
fun mergeSettingsAndPrefs(data: AppData, oldState: JSONObject, oldPrefs: JSONObject) {
    val state = data.state
    val dstTargets = state.optJSONObject("targets"); val srcTargets = oldState.optJSONObject("targets")
    if (srcTargets != null && (dstTargets == null || dstTargets.optInt("newWords", 35) == 35)) {
        val n = srcTargets.optInt("newWords", 0)
        if (n > 0) state.put("targets", JSONObject(srcTargets.toString()))
    }
    if (state.optString("bankId").ifEmpty { "cet4-core" } == "cet4-core" &&
        bankById(oldState.optString("bankId")) != null)
        state.put("bankId", oldState.optString("bankId"))
    for (k in oldPrefs.keyList()) {
        val v = oldPrefs.optString(k); if (v.isEmpty()) continue
        when {
            k == "cet-article-cache" -> {
                val cur = try { JSONObject(data.prefs.optString(k)) } catch (e: Exception) { null }
                val old = try { JSONObject(v) } catch (e: Exception) { null }
                if (old != null && (cur == null || old.optString("date") > cur.optString("date")))
                    data.prefs.put(k, v)
            }
            data.prefs.optString(k).isEmpty() -> data.prefs.put(k, v)
        }
    }
}

// 旧数据合并进原生并落盘，返回弹窗文案（含合并前后计数）。调用方负责 bump。
fun mergeOldInto(data: AppData, old: OldDataResult.Found): String {
    val before = cet4Counts(data); val beforeDays = activeDays(data); val beforeStreak = data.streak()
    val oldTmp = AppData(data.ctx); oldTmp.state = JSONObject(old.state.toString()); oldTmp.normalize()
    val oldCounts = cet4Counts(oldTmp.apply { repo.banksWords.putAll(data.repo.banksWords) })
    val prog = data.state.optJSONObject("progress") ?: JSONObject().also { data.state.put("progress", it) }
    val oldProg = old.state.optJSONObject("progress") ?: JSONObject()
    for (pk in oldProg.keyList()) {
        val srcRows = oldProg.optJSONObject(pk) ?: continue
        val dstRows = prog.optJSONObject(pk) ?: JSONObject().also { prog.put(pk, it) }
        for (w in srcRows.keyList()) {
            val src = srcRows.optJSONObject(w) ?: continue
            val dst = dstRows.optJSONObject(w)
            if (dst == null) dstRows.put(w, JSONObject(src.toString()))
            else mergeProgressRow(dst, src)
        }
    }
    mergeDays(data.state, old.state)
    data.mergeFavoriteExamples(old.state)
    mergeSettingsAndPrefs(data, old.state, old.prefs)
    for (d in old.articles.keyList()) {
        val art = old.articles.optJSONObject(d) ?: continue
        val cur = data.articles.optJSONObject(d)
        val curLen = cur?.optJSONArray("paragraphs")?.length() ?: 0
        val newLen = art.optJSONArray("paragraphs")?.length() ?: 0
        if (cur == null || newLen > curLen) data.articles.put(d, art)
    }
    data.normalize(); data.save(); data.saveArticles()
    data.store.write("migrated.flag", "1")
    val after = cet4Counts(data)
    return "已从旧版数据合并恢复（只增不减，现有进度不会被覆盖）。\n" +
        "旧版读到：四级精选已学 ${oldCounts[0]} 词 · 生疏 ${oldCounts[1]} 词。\n" +
        "合并前：已学 ${before[0]} 词 · 生疏 ${before[1]} 词 · 打卡 $beforeDays 天（连续 $beforeStreak 天）。\n" +
        "合并后：已学 ${after[0]} 词 · 生疏 ${after[1]} 词 · 打卡 ${activeDays(data)} 天（连续 ${data.streak()} 天）。\n" +
        "设置、短文缓存已一并合并；旧数据未删除，可在「设置 → 数据恢复」重复恢复（重复不会重复计数）。"
}

// 处理一次旧数据读取结果。读不到/失败绝不改动现有数据。返回 (是否已有定论, 弹窗文案)。
fun applyOldDataResult(data: AppData, result: OldDataResult): Pair<Boolean, String> = when (result) {
    is OldDataResult.Found -> true to mergeOldInto(data, result)
    is OldDataResult.NotFound -> {
        val c = cet4Counts(data)
        true to "没有读到旧版数据：${result.reason}\n" +
            "现有数据未做任何改动、没有清空（当前四级精选已学 ${c[0]} 词 · 生疏 ${c[1]} 词 · " +
            "连续打卡 ${data.streak()} 天）。\n" +
            "若旧版已卸载，旧数据通常已随卸载清除、无法再读回；可改用下方的「导入恢复词表」" +
            "按可核来源尽力恢复已学词（不编造打卡与生疏记录）。"
    }
    is OldDataResult.Failed -> {
        val c = cet4Counts(data)
        false to "读取旧版数据失败：${result.reason}\n" +
            "现有数据未做任何改动、没有清空（当前四级精选已学 ${c[0]} 词 · 生疏 ${c[1]} 词）。" +
            "可稍后在「设置 → 数据恢复 → 恢复旧版数据」重试，或先用「导入恢复词表」尽力恢复。"
    }
}

// ---------- 尽力恢复词表（本地资产，个人数据不入仓库） ----------
private var recoveryEntriesCache: List<RecoveryEntry>? = null
private var recoveryEntriesLoaded = false
fun loadRecoveryEntries(ctx: Context): List<RecoveryEntry>? {
    if (recoveryEntriesLoaded) return recoveryEntriesCache
    recoveryEntriesLoaded = true
    recoveryEntriesCache = loadRecoveryEntriesUncached(ctx)
    return recoveryEntriesCache
}
private fun loadRecoveryEntriesUncached(ctx: Context): List<RecoveryEntry>? = try {
    val root = JSONObject(ctx.assets.open("recovery-words.json").bufferedReader().readText())
    val out = ArrayList<RecoveryEntry>()
    for (source in listOf("seed", "article")) {
        val arr = root.optJSONArray(source) ?: continue
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val banks = o.optJSONArray("banks")?.let { a ->
                (0 until a.length()).map { a.optString(it) } } ?: listOf("cet4")
            if (o.optString("word").isNotEmpty())
                out.add(RecoveryEntry(o.optString("word"), o.optString("date"), banks, source))
        }
    }
    out.ifEmpty { null }
} catch (e: Exception) { null }

fun recoverySummary(entries: List<RecoveryEntry>): Triple<Int, Int, Int> {
    val seed = entries.filter { it.source == "seed" && "cet4" in it.banks }.map { it.word }.toSet()
    val art = entries.filter { it.source == "article" && "cet4" in it.banks }.map { it.word }.toSet()
    return Triple(seed.size, art.size, (seed + art).size)
}

const val RECOVERY_DAILY_CAP = 90

// 只增导入：已有已学词不重复计数、不动其 stage/生疏/到期日；新恢复词 stage 保守取 1、
// 不标生疏、不写打卡天数，到期日按每天上限分散（从今天起）。重复导入幂等。
fun importRecovery(data: AppData, entries: List<RecoveryEntry>, today: String = todayStr()): String {
    val before = cet4Counts(data)
    // 同词多来源合并：日期取最早，词库取并集
    val byWord = LinkedHashMap<String, RecoveryEntry>()
    for (e in entries.sortedWith(compareBy({ it.date }, { it.word }))) {
        val cur = byWord[e.word]
        byWord[e.word] = if (cur == null) e else cur.copy(
            date = minOf(cur.date.ifEmpty { e.date }, e.date.ifEmpty { cur.date }),
            banks = (cur.banks + e.banks).distinct())
    }
    var newlyCet4 = 0; var alreadyCet4 = 0
    val prog = data.state.optJSONObject("progress") ?: JSONObject().also { data.state.put("progress", it) }
    for (bank in listOf("cet4", "cet4Full")) {
        val rows = prog.optJSONObject(bank) ?: JSONObject().also { prog.put(bank, it) }
        // 到期分散须计入已有到期量，避免与原有复习叠加后单日超上限
        val dueCounts = HashMap<String, Int>()
        for (w in rows.keyList()) {
            val r0 = rows.optJSONObject(w) ?: continue
            if (!r0.optBoolean("seen")) continue
            val nx = r0.optString("next")
            if (nx.isNotEmpty() && nx >= today) dueCounts[nx] = (dueCounts[nx] ?: 0) + 1
        }
        for (e in byWord.values.filter { bank in it.banks }) {
            val row = rows.optJSONObject(e.word)
            if (row != null && row.optBoolean("seen")) {
                if (bank == "cet4") alreadyCet4++
                val firsts = listOf(row.optString("firstSeen"), e.date).filter { it.isNotEmpty() }
                if (firsts.isNotEmpty()) row.put("firstSeen", firsts.min())
                continue
            }
            val r = row ?: JSONObject().also { rows.put(e.word, it) }
            r.put("seen", true)
            r.put("stage", maxOf(r.optInt("stage"), 1))
            r.put("seenCount", maxOf(r.optInt("seenCount"), 1))
            if (!r.has("unfamiliar")) r.put("unfamiliar", false)
            if (!r.has("wrong")) r.put("wrong", 0)
            if (!r.has("correctCount")) r.put("correctCount", 0)
            if (!r.has("removeProg")) r.put("removeProg", 0)
            if (!r.has("mastered")) r.put("mastered", false)
            val firsts = listOf(r.optString("firstSeen"), e.date).filter { it.isNotEmpty() }
            if (firsts.isNotEmpty()) r.put("firstSeen", firsts.min())
            if (r.optString("lastDone").isEmpty() && e.date.isNotEmpty()) r.put("lastDone", e.date)
            var offset = 0
            while ((dueCounts[addDays(today, offset)] ?: 0) >= RECOVERY_DAILY_CAP) offset++
            val dueDate = addDays(today, offset)
            dueCounts[dueDate] = (dueCounts[dueDate] ?: 0) + 1
            r.put("next", dueDate)
            if (bank == "cet4") newlyCet4++
        }
    }
    data.normalize(); data.save()
    val after = cet4Counts(data)
    val (seedN, artN, unionN) = recoverySummary(entries)
    val spreadDays = if (newlyCet4 == 0) 0 else (newlyCet4 + RECOVERY_DAILY_CAP - 1) / RECOVERY_DAILY_CAP
    return "恢复词表导入完成（只增不减，重复导入不会重复计数）。\n" +
        "来源：同步种子词表四级精选 $seedN 词 + 已发布今日短文新词 $artN 词，合并去重后 $unionN 词。\n" +
        "本次新恢复四级精选 $newlyCet4 词，原已学未重复计数 $alreadyCet4 词。\n" +
        "已学 ${before[0]} → ${after[0]} 词 · 生疏 ${after[1]} 词（未编造生疏记录）· " +
        "连续打卡 ${data.streak()} 天（未编造打卡/火苗）。\n" +
        if (spreadDays > 0) "新恢复词复习到期日已按每天最多 $RECOVERY_DAILY_CAP 词分散到 $spreadDays 天" +
            "（从今天起），逐词阶段为保守默认值，复习时按真实判定重新调度。"
        else "没有需要新恢复的词，现有进度保持不变。"
}

fun recoveryImportIntro(entries: List<RecoveryEntry>?): String {
    if (entries == null) return "本安装包未包含恢复词表，无法导入。" +
        "恢复词表为个人数据，只随本地恢复包交付，不进公开仓库。"
    val (seedN, artN, unionN) = recoverySummary(entries)
    return "将按可核来源尽力恢复已学词：同步种子词表四级精选 $seedN 词 + " +
        "已发布今日短文新词 $artN 词，合并去重后 $unionN 词。\n" +
        "只增不减：已有进度不覆盖、不重复计数；不标生疏，不编造打卡天数、火苗与逐词细节，" +
        "复习到期日按每天最多 $RECOVERY_DAILY_CAP 词分散。确认导入？"
}

// ---------- UI 动作 ----------
fun startOldRestore(data: AppData, holder: Holder, firstLaunch: Boolean = false,
                    onComplete: () -> Unit = {}) {
    if (holder.recoveryBusy) { onComplete(); return }
    holder.recoveryBusy = true
    if (!firstLaunch) holder.showToast("正在尝试读取旧版数据…")
    val done: (OldDataResult) -> Unit = { result ->
        holder.recoveryBusy = false
        val (definitive, msg) = applyOldDataResult(data, result)
        if (firstLaunch && definitive) data.store.write("restore139.done", "1")
        // 短文缓存合并后刷新今日短文展示
        if (result is OldDataResult.Found && holder.article == null) {
            val dates = data.articles.keyList().sorted()
            dates.lastOrNull()?.let { d ->
                holder.article = data.articles.optJSONObject(d); holder.articleDate = d
                holder.articleIsLatest = d != todayStr() }
        }
        holder.recoveryMsg = msg
        holder.recoveryOfferImport = loadRecoveryEntries(data.ctx) != null
        holder.bump(); onComplete()
    }
    val override = holder.oldDataReaderOverride
    if (override != null) override(done) else OldDataReader(data.ctx, done).start()
}

fun doImportRecovery(data: AppData, holder: Holder) {
    val entries = loadRecoveryEntries(data.ctx)
    holder.recoveryOfferImport = false
    holder.recoveryMsg = if (entries == null) recoveryImportIntro(null)
        else importRecovery(data, entries)
    holder.bump()
}
