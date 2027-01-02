package com.waitingforrain.cetvocab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SessionHead(ui: Ui, data: AppData, holder: Holder) {
    val s = holder.session ?: return
    val passed = s.map.values.count { it.passed }
    val rec = data.dayRec()
    val newTotal = s.list.count { it.kind == "new" }
    val revTotal = s.list.count { it.kind != "new" }
    val newDone = s.map.entries.count { (w, m) -> m.kind == "new" && m.judgment != null }
    val revDone = s.map.entries.count { (w, m) -> m.kind != "new" && m.judgment != null }
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircleBtn(ui, "✕", 48, hapticsOn(data)) { holder.exitConfirm = "learn"; holder.bump() }
        Column(Modifier.weight(1f)) {
            Text(s.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.ink)
            Text("第 ${s.roundNo} 轮 · 本轮 ${s.round.size - s.roundQueue.size}/${s.round.size}",
                fontSize = 13.sp, color = ui.muted)
        }
    }
    Spacer(Modifier.height(12.dp))
    Row {
        Text("需要新背诵的 $newDone/$newTotal", fontSize = 13.sp, color = ui.muted,
            modifier = Modifier.weight(1f))
        Text("需要复习的 $revDone/$revTotal", fontSize = 13.sp, color = ui.muted)
    }
    Spacer(Modifier.height(6.dp))
    ProgressBar(ui, if (s.total > 0) passed.toFloat() / s.total else 0f)
}

@Composable
fun LearnScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val s = holder.session ?: return
    val item = s.current ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var assocHint by remember(item.w.word, s.hintLevel) { mutableStateOf<String?>(null) }
    var revealed by remember(item.w.word, s.roundNo) { mutableStateOf(false) }
    var dictInput by remember(item.w.word, s.roundNo) { mutableStateOf("") }
    var dragX by remember(item.w.word, s.roundNo) { mutableFloatStateOf(0f) }
    LaunchedEffect(item.w.word, s.roundNo, s.map[item.w.word]?.shown) {
        if (s.phase == "self" && data.autoPlay()) Audio.playBoth(ctx, item.w.word)
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(14.dp))
            SessionHead(ui, data, holder)
            Spacer(Modifier.height(18.dp))
            if (s.phase == "self") {
                val steps = holder.hintSteps(item)
                GlassCard(ui, Modifier.testTag("learnCard")
                    .offset { IntOffset((dragX * 0.55f).roundToInt(), 0) } // 跟手轻微阻尼
                    .pointerInput(item.w.word, s.phase) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                // 左右滑动切换：右滑认识、左滑不认识（与按钮同一判定路径）
                                when { dragX > 220f -> holder.answerLearn(true)
                                       dragX < -220f -> holder.answerLearn(false) }
                                dragX = 0f },
                            onDragCancel = { dragX = 0f }
                        ) { _, amount -> dragX += amount }
                    }
                    .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null) {
                    if (s.hintLevel < steps.size) {
                        s.hintLevel++; s.hintUsed = true
                        s.map[item.w.word]?.hintUsed = true
                        if (steps[s.hintLevel - 1] == "assoc") {
                            scope.launch { withContext(Dispatchers.IO) {
                                val ex = fetchExtras(data, item.w.word)
                                val a = ex?.opt("association")
                                val story = when (a) {
                                    is org.json.JSONObject -> a.optString("story")
                                    is String -> a else -> "" }
                                withContext(Dispatchers.Main) {
                                    assocHint = story.ifEmpty { "暂无。" } } } }
                        }
                        holder.bump()
                    }
                }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Badge(ui, when (item.kind) {
                            "new" -> "新词"; "unfamiliar" -> "生疏词"; else -> "复习词" },
                            if (item.kind == "unfamiliar") ui.danger else ui.accent)
                        ExamBadges(ui, data, item.w.word)
                    }
                    Spacer(Modifier.height(18.dp))
                    val hideWord = (s.mode == "listen" && !revealed) ||
                        (s.mode == "dictation" && !revealed)
                    if (hideWord && s.mode == "listen") {
                        Text("听音辨词", fontSize = 34.sp, fontWeight = FontWeight.Bold,
                            color = ui.ink, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth())
                    } else if (hideWord && s.mode == "dictation") {
                        Text("默写自测", fontSize = 15.sp, color = ui.muted,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Text(coreMeaningText(data, item.w), fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold, color = ui.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        if (item.w.phonetic.isNotEmpty())
                            Text(item.w.phonetic, color = ui.muted, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    } else {
                        Text(item.w.word, fontFamily = PrintFont, fontWeight = FontWeight.Bold,
                            color = ui.ink, textAlign = TextAlign.Center,
                            fontSize = when { item.w.word.length <= 8 -> 48.sp
                                item.w.word.length <= 12 -> 38.sp; else -> 31.sp },
                            maxLines = 1, modifier = Modifier.fillMaxWidth())
                        if (item.w.phonetic.isNotEmpty())
                            Text(item.w.phonetic, color = ui.muted, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center) {
                        AudioBtns(ui, data, item.w.word)
                        Spacer(Modifier.width(10.dp))
                        WordStarBtn(ui, data, holder, item.w.word) }
                    if (s.mode == "dictation") {
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui)
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                if (dictInput.isEmpty())
                                    Text("拼写…", color = ui.buttonMuted)
                                BasicTextField(dictInput, { dictInput = it }, singleLine = true,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        color = ui.buttonInk, fontSize = 17.sp),
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        PrimaryBtn(ui, "检查拼写", Modifier.fillMaxWidth(),
                            enabled = dictInput.isNotBlank(), hapticsOn = hapticsOn(data)) {
                            val ok = dictInput.trim().equals(item.w.word, ignoreCase = true)
                            // 拼对但用过提示：answerLearn 按不认识处理（扇贝规则）
                            if (ok) holder.answerLearn(true)
                            else holder.answerLearn(false)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    // 提示区
                    for (i in 0 until s.hintLevel) {
                        when (steps.getOrNull(i)) {
                            "example" -> Row(Modifier.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(maskExample(item.w), fontFamily = PrintFont,
                                        fontSize = 16.sp, color = ui.ink)
                                    if (item.w.exampleCn.isNotEmpty())
                                        Text(item.w.exampleCn, fontSize = 14.sp, color = ui.muted,
                                            modifier = Modifier.padding(top = 4.dp)) }
                                ExampleStarBtn(ui, data, holder, item.w.word,
                                    item.w.example, item.w.exampleCn) }
                            "assoc" -> Text(assocHint ?: "正在加载联想…",
                                fontSize = 15.sp, color = ui.ink,
                                modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                    if (s.hintUsed) Text("已用提示", fontSize = 13.sp, color = ui.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    if ((s.mode == "listen" || s.mode == "dictation") && !revealed)
                        Chip(ui, "显示单词", false, hapticsOn(data)) {
                            revealed = true; s.hintUsed = true
                            s.map[item.w.word]?.hintUsed = true; holder.bump() }
                }
                val m = s.map[item.w.word]!!
                if (m.judgment == null && !s.hintUsed) {
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
                            onClick = { holder.answerEasy() }) {
                            Text("太简单，已掌握", fontSize = 14.sp, color = ui.buttonMuted,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) }
                    }
                }
                Spacer(Modifier.height(132.dp))
            } else {
                DetailCard(ui, data, holder, item.w, "core",
                    badge = when {
                        s.verdict == "easy" -> "太简单 · 已掌握"
                        s.verdict == "unknown" && s.detailOrigin == "hint" -> "不认识 / 用过提示"
                        s.verdict == "unknown" -> "不认识"
                        else -> "认识" })
                Spacer(Modifier.height(132.dp))
            }
        }
        // 底部判定区：不认识只此一处大钮 + 详情小钮
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (s.phase == "self") {
                LiquidSurface(ui, Modifier.weight(1f).height(56.dp), radius = 999.dp,
                    bgColor = ui.danger.copy(alpha = if (ui.dark) 0.20f else 0.10f),
                    hapticsOn = hapticsOn(data), frosted = true,
                    onClick = { holder.answerLearn(false) }) {
                    Text("✕ 不认识", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ui.danger) }
                PrimaryBtn(ui, "✓ 认识", Modifier.weight(1f), hapticsOn = hapticsOn(data),
                    frosted = true) {
                    holder.answerLearn(true) }
            } else {
                val selected = s.verdict == "unknown"
                LiquidSurface(ui, Modifier.height(54.dp), radius = 999.dp,
                    bgColor = ui.danger.copy(alpha = if (selected) 0.22f else 0.10f), selected = selected,
                    hapticsOn = hapticsOn(data), frosted = true,
                    onClick = { holder.toggleUnknownInDetail() }) {
                    Text("✕ 不认识", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        color = ui.danger,
                        modifier = Modifier.padding(horizontal = 18.dp)) }
                PrimaryBtn(ui, "下一个", Modifier.weight(1f), hapticsOn = hapticsOn(data),
                    frosted = true) {
                    holder.passCurrent() }
            }
        }
    }
}
fun maskExample(w: WordEntry): String =
    w.example.replace(Regex("""\b""" + Regex.escape(w.word) + """\w*""", RegexOption.IGNORE_CASE), "＿＿＿＿")

@Composable
fun SummaryScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val s = holder.session ?: return
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(14.dp))
            SessionHead(ui, data, holder)
            PageHead(ui, data, "第 ${s.roundNo} 组小结")
            val unknown = s.round.count { s.map[it.w.word]?.everUnknown == true }
            Text(if (unknown > 0) "${s.round.size} 个词 · $unknown 个曾不认识"
                else "${s.round.size} 个词 · 全部认识",
                color = ui.muted, modifier = Modifier.padding(bottom = 14.dp))
            GlassCard(ui) {
                s.round.forEachIndexed { i, item ->
                    if (i > 0) { Spacer(Modifier.height(4.dp)); DividerLine(ui); Spacer(Modifier.height(4.dp)) }
                    val m = s.map[item.w.word]!!
                    val red = m.everUnknown && m.repeatRounds.any { it > s.roundNo }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.w.word, fontFamily = PrintFont, fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (red) ui.danger else ui.ink)
                            Text(shortMeaning(data, item.w), fontSize = 13.sp, color = ui.muted)
                        }
                        if (red) Badge(ui, "曾不认识", ui.danger)
                        else if (m.judgment == "easy") Badge(ui, "太简单", ui.green)
                        WordStarBtn(ui, data, holder, item.w.word)
                    }
                }
            }
            Spacer(Modifier.height(132.dp))
        }
        PrimaryBtn(ui, "下一组", Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp),
            hapticsOn = hapticsOn(data)) { holder.startRound() }
    }
}

@Composable
fun LearnDoneScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val s = holder.session
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (data.streak() >= 1) { holder.flamePopup = true; holder.bump() }
        scope.launch { loadArticle(data, holder, false); maybeReport(data, holder, false) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        FlameGraphic(flameLevel(data.streak()), 130, data.streak(), ui.dark)
        Text("背完了", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ui.ink)
        if (s != null) Text(
            "${s.total} 个词 · 认识 ${s.knownMarks} 个 · 不认识 ${s.unknownMarks} 个" +
            (if (s.easyMarks > 0) " · 太简单 ${s.easyMarks} 个" else ""),
            color = ui.muted, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp, bottom = 26.dp))
        PrimaryBtn(ui, "返回", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            holder.session = null; holder.screen = "main"; holder.tab = "today"; holder.bump() }
    }
}

// ---------- 刷题 ----------
@Composable
fun QuizSetup(ui: Ui, data: AppData, holder: Holder) {
    val counts = data.counts()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "刷题")
        Text("${data.currentBook().short} · 已学 ${counts[1]} 词" +
            (data.stats().let { if (it.accuracy >= 0) " · 累计正确率 ${it.accuracy}%" else "" }),
            color = ui.muted, modifier = Modifier.padding(bottom = 6.dp))
        SectionTitle(ui, "范围", hapticsOn = hapticsOn(data))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip(ui, "学过的词", holder.quizScope == "learned", hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.quizScope = "learned"; holder.bump() }
            Chip(ui, "只练生疏词", holder.quizScope == "unfamiliar", hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.quizScope = "unfamiliar"; holder.bump() }
            Chip(ui, "整个词库", holder.quizScope == "all", hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.quizScope = "all"; holder.bump() }
        }
        SectionTitle(ui, "题型", hapticsOn = hapticsOn(data))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip(ui, "看英选中", holder.quizType == "en2cn", hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.quizType = "en2cn"; holder.bump() }
            Chip(ui, "看中选英", holder.quizType == "cn2en", hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.quizType = "cn2en"; holder.bump() }
            Chip(ui, "混合", holder.quizType == "mixed", hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.quizType = "mixed"; holder.bump() }
        }
        SectionTitle(ui, "题量", hapticsOn = hapticsOn(data))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(10, 20, 30).forEach { n ->
                Chip(ui, "$n 题", holder.quizSize == n, hapticsOn(data), modifier = Modifier.weight(1f)) {
                    holder.quizSize = n; holder.bump() } }
        }
        Spacer(Modifier.height(26.dp))
        val poolSize = holder.quizPool(holder.quizScope).size
        if (poolSize < 4) Text("只有 $poolSize 个词，至少需要 4 个。",
            color = ui.danger, modifier = Modifier.padding(bottom = 14.dp))
        PrimaryBtn(ui, "开始刷题", Modifier.fillMaxWidth(), enabled = poolSize >= 4,
            hapticsOn = hapticsOn(data)) {
            holder.startQuiz(holder.quizScope, holder.quizType, holder.quizSize) }
        if (counts[3] > 0) {
            Spacer(Modifier.height(12.dp))
            GhostBtn(ui, "生疏测验（${counts[3]} 个）", Modifier.fillMaxWidth(),
                hapticsOn = hapticsOn(data), color = ui.danger) {
                holder.startQuiz("unfamiliar", "mixed", 10) }
        }
        Spacer(Modifier.height(132.dp))
    }
}

@Composable
fun QuizRun(ui: Ui, data: AppData, holder: Holder) {
    val q = holder.quiz ?: return
    val qq = q.qs[q.idx]
    val ctx = LocalContext.current
    LaunchedEffect(q.idx) { if (qq.type == "en2cn" && data.autoPlay()) Audio.playBoth(ctx, qq.word.word) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleBtn(ui, "✕", 48, hapticsOn(data)) { holder.exitConfirm = "quiz"; holder.bump() }
            Text("${q.idx + 1}/${q.qs.size} · 已对 ${q.correct}",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ui.ink)
        }
        Spacer(Modifier.height(12.dp))
        ProgressBar(ui, q.qs.count { it.picked != null }.toFloat() / q.qs.size)
        Spacer(Modifier.height(20.dp))
        GlassCard(ui) {
            Text(qq.stem, fontFamily = if (qq.type == "en2cn") PrintFont else null,
                fontSize = if (qq.type == "en2cn") 40.sp else 20.sp,
                fontWeight = FontWeight.Bold, color = ui.ink)
            if (qq.type == "en2cn") {
                if (qq.word.phonetic.isNotEmpty())
                    Text(qq.word.phonetic, color = ui.muted, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AudioBtns(ui, data, qq.word.word)
                    Spacer(Modifier.width(10.dp))
                    WordStarBtn(ui, data, holder, qq.word.word) }
            }
        }
        Spacer(Modifier.height(16.dp))
        qq.options.forEach { opt ->
            val picked = qq.picked
            val bg = when {
                picked == null -> null
                opt == qq.answer -> ui.green.copy(alpha = 0.22f)
                opt == picked -> ui.danger.copy(alpha = 0.22f)
                else -> null }
            LiquidSurface(ui, Modifier.fillMaxWidth().padding(vertical = 5.dp), radius = 999.dp,
                bgColor = bg, enabled = picked == null, hapticsOn = hapticsOn(data),
                onClick = { qq.picked = opt; holder.bump() }) {
                Text(opt, fontFamily = if (qq.type == "cn2en") PrintFont else null,
                    fontSize = 16.sp, color = ui.buttonInk,
                    modifier = Modifier.fillMaxWidth().padding(18.dp))
            }
        }
        if (qq.picked != null) {
            Spacer(Modifier.height(14.dp))
            GlassCard(ui) {
                if (qq.picked == qq.answer) Text("答对了。", color = ui.green,
                    fontWeight = FontWeight.Bold)
                else {
                    Text("答错了，正确答案是「${qq.answer}」。", color = ui.danger,
                        fontWeight = FontWeight.Bold)
                    if (qq.word.example.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(qq.word.example, fontFamily = PrintFont, color = ui.ink,
                                    modifier = Modifier.padding(top = 8.dp))
                                if (qq.word.exampleCn.isNotEmpty())
                                    Text(qq.word.exampleCn, fontSize = 14.sp, color = ui.muted) }
                            ExampleStarBtn(ui, data, holder, qq.word.word,
                                qq.word.example, qq.word.exampleCn) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GhostBtn(ui, "查看单词详情", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                    holder.detailStack.add(qq.word to "core|${data.effProgKey()}")
                    holder.bump() }
            }
            Spacer(Modifier.height(14.dp))
            PrimaryBtn(ui, if (q.idx + 1 < q.qs.size) "下一题" else "看结果",
                Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                if (q.idx + 1 < q.qs.size) { q.idx++; holder.bump() }
                else { holder.settleQuiz(); holder.screen = "quizResult"; holder.bump() } }
        }
        Spacer(Modifier.height(60.dp))
    }
}

@Composable
fun QuizResult(ui: Ui, data: AppData, holder: Holder) {
    val q = holder.quiz ?: return
    val wrong = q.qs.filter { it.picked != it.answer }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text("${q.correct}/${q.qs.size}", fontSize = 52.sp, fontWeight = FontWeight.Bold, color = ui.ink)
        Text("正确率 ${if (q.qs.isEmpty()) 0 else Math.round(q.correct * 100.0 / q.qs.size)}%",
            color = ui.muted, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
        if (wrong.isNotEmpty()) {
            Text("答错 ${wrong.size} 个词", color = ui.danger)
            Spacer(Modifier.height(14.dp))
            GlassCard(ui) {
                wrong.forEachIndexed { i, qq ->
                    if (i > 0) { Spacer(Modifier.height(4.dp)); DividerLine(ui); Spacer(Modifier.height(4.dp)) }
                    LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp,
                        hapticsOn = hapticsOn(data), onClick = {
                            holder.detailStack.add(qq.word to "full|${data.effProgKey()}")
                            holder.bump() }) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(qq.word.word, fontFamily = PrintFont, fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold, color = ui.buttonInk)
                                Text(shortMeaning(data, qq.word), fontSize = 13.sp, color = ui.buttonMuted) }
                            WordStarBtn(ui, data, holder, qq.word.word) } }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        PrimaryBtn(ui, "再来一轮", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            holder.startQuiz(q.scope, q.type, 10) }
        if (wrong.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            GhostBtn(ui, "生疏测验", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data),
                color = ui.danger) { holder.startQuiz("unfamiliar", "mixed", 10) }
        }
        Spacer(Modifier.height(12.dp))
        GhostBtn(ui, "回今日页", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            holder.quiz = null; holder.screen = "main"; holder.tab = "today"; holder.bump() }
        Spacer(Modifier.height(60.dp))
    }
}
