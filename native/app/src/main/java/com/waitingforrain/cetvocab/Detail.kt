package com.waitingforrain.cetvocab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

fun hapticsOn(data: AppData) = data.prefs.optString("cet-haptics") != "off"

@Composable
fun AudioBtns(ui: Ui, data: AppData, word: String) {
    val ctx = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
            onClick = { Audio.playSingle(ctx, word, 2) }) {
            Text("🔊 美式", fontSize = 14.sp, color = ui.ink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) }
        LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
            onClick = { Audio.playSingle(ctx, word, 1) }) {
            Text("🔊 英式", fontSize = 14.sp, color = ui.ink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) }
    }
}

@Composable
fun WordChip(ui: Ui, data: AppData, word: String, onOpen: (String) -> Unit) {
    val e = remember(word) { resolveEntry(data, word) }
    LiquidSurface(ui, radius = 16.dp, hapticsOn = hapticsOn(data), onClick = { onOpen(word) }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(word, fontFamily = PrintFont, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ui.ink)
            val sm = shortMeaning(data, e)
            if (sm.isNotEmpty()) Text(sm, fontSize = 12.sp, color = ui.muted, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailCard(ui: Ui, data: AppData, holder: Holder, entry: WordEntry, mode: String,
               badge: String? = null, showProgress: Boolean = false, progKey: String? = null) {
    val ctx = LocalContext.current
    var extras by remember(entry.word) { mutableStateOf<JSONObject?>(null) }
    var extrasLoaded by remember(entry.word) { mutableStateOf(false) }
    var antonyms by remember(entry.word) { mutableStateOf<List<String>?>(null) }
    var antLoaded by remember(entry.word) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(entry.word) {
        Audio.playBoth(ctx, entry.word)
        withContext(Dispatchers.IO) {
            val ex = fetchExtras(data, entry.word)
            val ant = fetchAntonyms(data, entry.word)
            withContext(Dispatchers.Main) {
                extras = ex; extrasLoaded = true; antonyms = ant; antLoaded = true }
        }
    }
    fun openWord(w: String) {
        holder.detailStack.add(resolveEntry(data, w) to "full|${data.currentBank().progKey}")
        holder.bump()
    }
    Column(Modifier.fillMaxWidth()) {
        if (badge != null) Row { Badge(ui, badge, if (badge.contains("不认识")) ui.danger else ui.accent) }
        Text(entry.word, fontFamily = PrintFont, fontWeight = FontWeight.Bold, color = ui.ink,
            fontSize = when { entry.word.length <= 8 -> 44.sp; entry.word.length <= 12 -> 36.sp; else -> 30.sp },
            maxLines = 1)
        if (entry.phonetic.isNotEmpty())
            Text(entry.phonetic, fontSize = 16.sp, color = ui.muted)
        Spacer(Modifier.height(8.dp))
        ExamBadges(ui, data, entry.word)
        Spacer(Modifier.height(12.dp))
        AudioBtns(ui, data, entry.word)

        SectionTitle(ui, "释义", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            if (entry.meaning.isEmpty()) Text("词典里暂无这个词的释义，可以听发音。", color = ui.muted)
            else if (mode == "core") {
                Row { Badge(ui, "常考义项", ui.accent) }; Spacer(Modifier.height(8.dp))
                coreSenses(data, entry).forEach { g ->
                    Text((g.pos + " " + g.senses.joinToString("；")).trim(),
                        fontSize = 16.sp, color = ui.ink, modifier = Modifier.padding(vertical = 3.dp)) }
            } else {
                val coreChunks = HashSet<String>()
                data.repo.core[entry.word.lowercase()]?.split(" / ")?.forEach { line ->
                    line.replace(Regex("""^[a-z]+\.\s*"""), "").split(Regex("[；;，,、]"))
                        .forEach { coreChunks.add(it.trim().replace(Regex("""[（(].*?[）)]"""), "").trim()) } }
                parseMeaningGroups(entry.meaning, entry.pos).forEach { g ->
                    g.senses.forEachIndexed { i, sense ->
                        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(((if (i == 0) g.pos + " " else "     ") + sense).trim(),
                                fontSize = 16.sp, color = ui.ink, modifier = Modifier.weight(1f))
                            val hit = sense.split(Regex("[，,、]")).any { c ->
                                c.trim().replace(Regex("""[（(].*?[）)]"""), "").trim() in coreChunks }
                            if (hit) Badge(ui, "常考义项", ui.accent)
                        } } }
            }
        }

        SectionTitle(ui, "例句", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            if (entry.example.isEmpty()) Text("这个词在词库里暂无例句。", color = ui.muted)
            else { Text(entry.example, fontFamily = PrintFont, fontSize = 16.sp, color = ui.ink)
                if (entry.exampleCn.isNotEmpty())
                    Text(entry.exampleCn, fontSize = 14.sp, color = ui.muted,
                        modifier = Modifier.padding(top = 6.dp)) }
        }

        SectionTitle(ui, "单词联想", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            when {
                !extrasLoaded -> Text("正在加载…", color = ui.muted)
                extras == null -> {
                    Text("联想、近义词和常用短语这次没生成出来。", color = ui.muted)
                    Spacer(Modifier.height(8.dp))
                    GhostBtn(ui, "重试", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                        scope.launch { withContext(Dispatchers.IO) {
                            val ex = fetchExtras(data, entry.word)
                            withContext(Dispatchers.Main) { extras = ex } } } }
                }
                else -> {
                    val assoc = extras!!.opt("association")
                    when (assoc) {
                        is JSONObject -> {
                            Text(assoc.optString("story"), fontSize = 15.sp, color = ui.ink)
                            val segs = assoc.optJSONArray("segments")
                            if (segs != null && segs.length() > 0) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (i in 0 until segs.length()) {
                                        val s = segs.optJSONObject(i) ?: continue
                                        Badge(ui, s.optString("letters") + " · " + s.optString("association"), ui.accent)
                                    } } }
                        }
                        is String -> if (assoc.isNotEmpty()) Text(assoc, fontSize = 15.sp, color = ui.ink)
                            else Text("暂无。", color = ui.muted)
                        else -> Text("暂无。", color = ui.muted)
                    }
                }
            }
        }

        SectionTitle(ui, "常用短语", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val phrs = extras?.optJSONArray("phrases")
            when {
                !extrasLoaded -> Text("正在加载…", color = ui.muted)
                phrs == null || phrs.length() == 0 -> Text("暂无。", color = ui.muted)
                else -> for (i in 0 until phrs.length()) {
                    val p = phrs.optJSONObject(i) ?: continue
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(p.optString("phrase"), fontFamily = PrintFont,
                            fontWeight = FontWeight.SemiBold, color = ui.ink)
                        Text(p.optString("trans"), fontSize = 14.sp, color = ui.muted)
                    } }
            }
            if (extras?.optString("source") == "web")
                Text("近义词与常用短语来自有道词典", fontSize = 12.sp, color = ui.muted,
                    modifier = Modifier.padding(top = 8.dp))
        }

        SectionTitle(ui, "近义词", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val syns = extras?.optJSONArray("synonyms")
            when {
                !extrasLoaded -> Text("正在加载…", color = ui.muted)
                syns == null || syns.length() == 0 -> Text("暂无。", color = ui.muted)
                else -> {
                    val groups = (0 until syns.length()).mapNotNull { syns.optJSONObject(it) }
                        .sortedByDescending { g ->
                            val gp = g.optString("pos").filter { it.isLetter() }.lowercase()
                            val ep = entry.pos.filter { it.isLetter() }.lowercase()
                            gp == ep || (gp in listOf("v", "vt", "vi") && ep in listOf("v", "vt", "vi")) }
                    groups.forEach { g ->
                        Text((g.optString("pos") + " " + g.optString("tran")).trim(),
                            fontSize = 14.sp, color = ui.muted, modifier = Modifier.padding(top = 6.dp))
                        val ws = g.optJSONArray("words")
                        if (ws != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)) {
                            for (i in 0 until ws.length()) WordChip(ui, data, ws.optString(i), ::openWord)
                        }
                    }
                }
            }
        }

        SectionTitle(ui, "形近词", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val sim = remember(entry.word) { similarWords(data, entry.word) }
            if (sim.isEmpty()) Text("暂无拼写相近的词。", color = ui.muted)
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sim.forEach { WordChip(ui, data, it.word, ::openWord) } }
        }

        SectionTitle(ui, "反义词", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            when {
                !antLoaded -> Text("正在加载…", color = ui.muted)
                antonyms.isNullOrEmpty() -> Text("暂无。", color = ui.muted)
                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    antonyms!!.forEach { WordChip(ui, data, it, ::openWord) } }
            }
        }

        if (showProgress) {
            Spacer(Modifier.height(18.dp))
            val pk = progKey ?: data.currentBank().progKey
            val p = data.peek(entry.word, pk)
            GlassCard(ui) {
                if (entry.cet6Addition) { Badge(ui, "六级新增词", ui.accent); Spacer(Modifier.height(8.dp)) }
                val text = when {
                    p == null || !p.optBoolean("seen") ->
                        "还没学过这个词" + if (p?.optBoolean("unfamiliar") == true) " · 生疏词" else ""
                    else -> buildString {
                        append("已背 ${p.optInt("seenCount")} 次 · 答错 ${p.optInt("wrong")} 次")
                        if (p.optBoolean("unfamiliar")) append(" · 生疏（到期复习认识后移出）")
                        if (p.optInt("stage") >= 6) append(" · 已掌握（艾宾浩斯第 6 阶段）")
                        else append(" · 艾宾浩斯第 ${p.optInt("stage")} 阶段 · 当前复习间隔：${STAGE_LABELS[p.optInt("stage")]}")
                        if (p.optString("next").isNotEmpty()) append(" · 下次复习 ${p.optString("next")}")
                    }
                }
                Text(text, fontSize = 14.sp, color = ui.ink)
                Spacer(Modifier.height(12.dp))
                val unf = p?.optBoolean("unfamiliar") == true
                GhostBtn(ui, if (unf) "移出生疏名单" else "标记为生疏词",
                    Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data),
                    color = if (unf) ui.green else ui.danger) {
                    val row = data.prog(entry.word, pk)
                    if (unf) { row.put("unfamiliar", false).put("removeProg", 0)
                        holder.showToast("已移出生疏名单") }
                    else { row.put("unfamiliar", true)
                        if (!row.optBoolean("seen")) { row.put("seen", true)
                            if (row.optString("firstSeen").isEmpty()) row.put("firstSeen", todayStr()) }
                        holder.showToast("已标记为生疏词") }
                    data.save(); holder.bump()
                }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}
