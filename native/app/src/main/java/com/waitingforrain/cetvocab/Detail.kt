package com.waitingforrain.cetvocab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.graphicsLayer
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
    var ripple by remember(word) { mutableIntStateOf(0) }
    val rippleT by androidx.compose.animation.core.animateFloatAsState(
        if (ripple % 2 == 1) 1f else 0f,
        androidx.compose.animation.core.tween(if (AnimState.on) 520 else 0),
        label = "speakerRipple")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        listOf(2 to "🔊 美式", 1 to "🔊 英式").forEach { (type, label) ->
            Box(contentAlignment = Alignment.Center) {
                if (rippleT > 0.01f && rippleT < 0.99f) Box(Modifier.size(44.dp)
                    .graphicsLayer { val sc = 1f + rippleT * 0.9f; scaleX = sc; scaleY = sc
                        alpha = (1f - rippleT) * 0.5f }
                    .border(1.5.dp, ui.accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp)))
                LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
                    onClick = { ripple++; Audio.playSingle(ctx, word, type) }) {
                    Text(label, fontSize = 14.sp, color = ui.buttonInk,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) }
            }
        }
    }
}

@Composable
fun WordChip(ui: Ui, data: AppData, word: String, onOpen: (String) -> Unit) {
    val e = remember(word) { resolveEntry(data, word) }
    LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data), onClick = { onOpen(word) }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(word, fontFamily = PrintFont, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk)
            val sm = shortMeaning(data, e)
            if (sm.isNotEmpty()) Text(sm, fontSize = 12.sp, color = ui.buttonMuted, maxLines = 1)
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
        if (data.autoPlay()) Audio.playBoth(ctx, entry.word)
        withContext(Dispatchers.IO) {
            val ex = fetchExtras(data, entry.word)
            val ant = fetchAntonyms(data, entry.word)
            withContext(Dispatchers.Main) {
                extras = ex; extrasLoaded = true; antonyms = ant; antLoaded = true }
        }
    }
    fun openWord(w: String) {
        holder.detailStack.add(resolveEntry(data, w) to "full|${data.effProgKey()}")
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
        val ukPh = extras?.optString("uk_ph") ?: ""
        val usPh = extras?.optString("us_ph") ?: ""
        if (ukPh.isNotEmpty() || usPh.isNotEmpty())
            Text(listOfNotNull(
                usPh.takeIf { it.isNotEmpty() }?.let { "美 /$it/" },
                ukPh.takeIf { it.isNotEmpty() }?.let { "英 /$it/" }).joinToString("   "),
                fontSize = 14.sp, color = ui.muted, modifier = Modifier.padding(top = 4.dp))
        else if (extrasLoaded)
            Text("英美分开音标暂无（上方为词库音标），发音可点下方美式/英式",
                fontSize = 12.sp, color = ui.muted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        AudioBtns(ui, data, entry.word)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val fav = data.isFavorite(entry.word)
            Chip(ui, if (fav) "已收藏" else "收藏", fav, hapticsOn(data)) {
                data.prog(entry.word).put("favorite", !fav); data.save()
                holder.showToast(if (fav) "已取消收藏" else "已收藏") }
            Chip(ui, "加入自定义词本", false, hapticsOn(data)) {
                if (data.addCustomWord(entry)) holder.showToast("已加入自定义词本")
                else holder.showToast("自定义词本里已有这个词") }
            Chip(ui, "AI 助手", false, hapticsOn(data)) {
                holder.aiWord = entry; holder.aiResult = ""; holder.bump() }
        }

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
                        modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                GhostBtn(ui, "🔊 朗读例句", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                    Audio.speakText(ctx, entry.example, 2) } }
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
                                WrapChips((0 until segs.length()).mapNotNull { i ->
                                    segs.optJSONObject(i)?.let {
                                        it.optString("letters") + " · " + it.optString("association") } },
                                    maxCharsPerRow = 30) { label -> Badge(ui, label, ui.accent) } }
                        }
                        is String -> if (assoc.isNotEmpty()) Text(assoc, fontSize = 15.sp, color = ui.ink)
                            else Text("暂无。", color = ui.muted)
                        else -> Text("暂无。", color = ui.muted)
                    }
                }
            }
        }

        SectionTitle(ui, "固定搭配", hapticsOn = hapticsOn(data))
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
                        if (ws != null) Box(Modifier.padding(top = 6.dp)) {
                            WrapChips((0 until ws.length()).map { ws.optString(it) }
                                .filter { it.isNotEmpty() }) { w -> WordChip(ui, data, w, ::openWord) }
                        }
                    }
                }
            }
        }

        SectionTitle(ui, "形近词", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val sim = remember(entry.word) { similarWords(data, entry.word) }
            if (sim.isEmpty()) Text("暂无拼写相近的词。", color = ui.muted)
            else WrapChips(sim.map { it.word }) { w -> WordChip(ui, data, w, ::openWord) }
        }

        SectionTitle(ui, "易混辨析", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val sim = remember(entry.word) { similarWords(data, entry.word) }
            if (sim.isEmpty()) Text("暂无形近易混词。", color = ui.muted)
            else {
                Text("与拼写相近词的释义对照（本地形近计算；无人工辨析数据，不编造区别说明，"
                    + "想要详细辨析可用上方 AI 助手）。", fontSize = 12.sp, color = ui.muted)
                Spacer(Modifier.height(8.dp))
                (listOf(entry) + sim.take(4)).forEach { e ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text(e.word, fontFamily = PrintFont, fontWeight = FontWeight.Bold,
                            color = if (e.word == entry.word) ui.accent else ui.ink,
                            modifier = Modifier.width(110.dp))
                        Text(shortMeaning(data, e), fontSize = 13.sp, color = ui.muted,
                            modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        SectionTitle(ui, "词根词缀", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val assoc = extras?.opt("association")
            val segs = (assoc as? JSONObject)?.optJSONArray("segments")
            if (!extrasLoaded) Text("正在加载…", color = ui.muted)
            else if (segs != null && segs.length() > 0) {
                Text("暂无真实词根词缀数据；以下为现有联想拆分，仅作记忆辅助，不冒充词源。",
                    fontSize = 12.sp, color = ui.muted)
                Spacer(Modifier.height(8.dp))
                WrapChips((0 until segs.length()).mapNotNull { i ->
                    segs.optJSONObject(i)?.let {
                        it.optString("letters") + " · " + it.optString("association") } },
                    maxCharsPerRow = 30) { label -> Badge(ui, label, ui.accent) }
            } else Text("暂无真实词根词缀数据。", color = ui.muted)
        }

        SectionTitle(ui, "我的笔记", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            var noteInput by remember(entry.word) { mutableStateOf(data.noteOf(entry.word)) }
            Row(Modifier.buttonGlass(ui, 24.dp).focusGlow(ui, 24.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                Box(Modifier.weight(1f)) {
                    if (noteInput.isEmpty()) Text("写一句自己的记忆笔记…", color = ui.buttonMuted)
                    BasicTextField(noteInput, { noteInput = it }, singleLine = false,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = ui.buttonInk, fontSize = 15.sp),
                        modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(10.dp))
            GhostBtn(ui, "保存笔记", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                data.prog(entry.word).put("note", noteInput.trim()); data.save()
                holder.showToast("笔记已保存（本机）") }
        }

        SectionTitle(ui, "反义词", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            when {
                !antLoaded -> Text("正在加载…", color = ui.muted)
                antonyms.isNullOrEmpty() -> Text("暂无。", color = ui.muted)
                else -> WrapChips(antonyms!!) { w -> WordChip(ui, data, w, ::openWord) }
            }
        }

        if (showProgress) {
            Spacer(Modifier.height(18.dp))
            val pk = progKey ?: data.effProgKey()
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
