package com.waitingforrain.cetvocab

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.sin

// ---------- 今日短文 ----------
fun cacheArticle(data: AppData, holder: Holder, date: String, art: JSONObject, isLatest: Boolean) {
    holder.article = art; holder.articleDate = date; holder.articleIsLatest = isLatest
    data.articles.put(date, art); data.saveArticles()
    data.prefs.put("cet-article-cache",
        JSONObject().put("date", date).put("article", art).toString())
    data.save()
}
fun todayArticleCached(data: AppData, holder: Holder): Boolean {
    if (holder.articleDate == todayStr() && holder.article != null) return true
    val c = try { JSONObject(data.prefs.optString("cet-article-cache")) } catch (e: Exception) { null }
    return c?.optString("date") == todayStr() &&
        (c.optJSONObject("article")?.optJSONArray("paragraphs")?.length() ?: 0) > 0
}
suspend fun loadArticle(data: AppData, holder: Holder, force: Boolean) {
    val today = todayStr()
    if (!force && todayArticleCached(data, holder)) {
        if (holder.article == null) {
            val c = JSONObject(data.prefs.optString("cet-article-cache"))
            holder.article = c.optJSONObject("article"); holder.articleDate = today
            holder.articleIsLatest = false
        }
        return
    }
    if (holder.article == null) { // 先显缓存最近一篇
        val dates = data.articles.keys().asSequence().sorted().toList()
        dates.lastOrNull()?.let { d ->
            holder.article = data.articles.optJSONObject(d); holder.articleDate = d
            holder.articleIsLatest = d != today }
    }
    withContext(Dispatchers.IO) {
        var art = fetchArticle(today, force)
        if (art != null) { withContext(Dispatchers.Main) {
            cacheArticle(data, holder, today, art, false); holder.bump() }; return@withContext }
        for (i in 1..7) {
            val d = todayStr(-i)
            if (!force && holder.articleDate.isNotEmpty() && d <= holder.articleDate) continue
            art = fetchArticle(d, force)
            if (art != null) { withContext(Dispatchers.Main) {
                cacheArticle(data, holder, d, art, true); holder.bump() }; return@withContext }
        }
    }
}
suspend fun maybeReport(data: AppData, holder: Holder, forceRetry: Boolean) {
    if (!data.studyComplete() || todayArticleCached(data, holder)) return
    val all = data.todayNewWords()
    if (all.size < 3) return
    val words = all.filter { Regex("""^[a-z][a-z'-]*$""").matches(it) }.take(60)
    if (words.isEmpty()) return
    val today = todayStr()
    val reported = data.prefs.optString("cet-article-reported-$today") == "1"
    if (!reported) {
        val now = System.currentTimeMillis()
        if (!forceRetry && now - holder.reportedAt < 60000) return
        holder.reportedAt = now
        val ok = withContext(Dispatchers.IO) { reportArticle(today, words) }
        if (!ok) return
        data.prefs.put("cet-article-reported-$today", "1"); data.save()
    }
    holder.articleGenerating = true; holder.bump()
    if (holder.pollingUntil < System.currentTimeMillis())
        holder.pollingUntil = System.currentTimeMillis() + 10 * 60 * 1000
    while (System.currentTimeMillis() < holder.pollingUntil) {
        delay(30000)
        if (holder.screen != "main" || holder.tab != "today") break
        val art = withContext(Dispatchers.IO) { fetchArticle(today, true) }
        if (art != null) { cacheArticle(data, holder, today, art, false)
            holder.articleGenerating = false; holder.bump(); return }
    }
    holder.articleGenerating = false; holder.bump()
}

@Composable
fun ArticleSection(ui: Ui, data: AppData, holder: Holder) {
    val scope = rememberCoroutineScope()
    var showTrans by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        loadArticle(data, holder, false)
        maybeReport(data, holder, false)
    }
    SectionTitle(ui, "今日短文" + if (holder.articleDate.isNotEmpty()) " · ${holder.articleDate}" else "",
        "换一篇", { scope.launch {
            loadArticle(data, holder, true); holder.bump() } }, hapticsOn(data))
    GlassCard(ui) {
        val art = holder.article
        if (art == null) {
            val rec = data.dayRec()
            when {
                holder.articleGenerating -> Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftRing(ui); Text("短文生成中，稍等片刻会自动出现。", color = ui.muted) }
                !data.studyComplete() -> {
                    Text("背完今日单词后，这里会生成用今天新词串成的短文。已新学 ${rec.optInt("newDone")} 个。",
                        color = ui.muted)
                    Spacer(Modifier.height(10.dp))
                    PrimaryBtn(ui, "去背词", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                        holder.startDaily() }
                }
                data.todayNewWords().size < 3 ->
                    Text("今天的新词太少，还串不成短文。", color = ui.muted)
                else -> {
                    Text("今天的短文还没发布，稍后再来看看。", color = ui.muted)
                    Spacer(Modifier.height(10.dp))
                    GhostBtn(ui, "重新拉取", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                        scope.launch { maybeReport(data, holder, true)
                            loadArticle(data, holder, true); holder.bump() } }
                }
            }
        } else {
            if (holder.articleIsLatest)
                Text("今天的短文还没发布，这是最近一篇（${holder.articleDate}）。",
                    fontSize = 13.sp, color = ui.muted, modifier = Modifier.padding(bottom = 8.dp))
            if (holder.articleGenerating)
                Text("短文生成中，稍等片刻会自动出现。", fontSize = 13.sp, color = ui.muted,
                    modifier = Modifier.padding(bottom = 8.dp))
            val title = art.optString("title")
            if (title.isNotEmpty()) Text(title, fontFamily = PrintFont, fontSize = 20.sp,
                fontWeight = FontWeight.Bold, color = ui.ink,
                modifier = Modifier.padding(bottom = 10.dp))
            val targets = HashSet<String>()
            art.optJSONArray("words")?.let { a ->
                for (i in 0 until a.length()) targets.add(a.optString(i).lowercase()) }
            val paras = art.optJSONArray("paragraphs")
            if (paras != null) for (i in 0 until paras.length()) {
                val p = paras.optString(i)
                val annotated = buildAnnotatedString {
                    var last = 0
                    for (m in Regex("""[A-Za-z][A-Za-z'-]*""").findAll(p)) {
                        append(p.substring(last, m.range.first))
                        val w = m.value
                        pushStringAnnotation("word", w)
                        if (w.lowercase() in targets)
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ui.accent)) { append(w) }
                        else append(w)
                        pop(); last = m.range.last + 1
                    }
                    append(p.substring(last))
                }
                androidx.compose.foundation.text.ClickableText(annotated,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = PrintFont,
                        fontSize = 16.sp, lineHeight = 24.sp, color = ui.ink),
                    modifier = Modifier.padding(bottom = 12.dp)) { offset ->
                    annotated.getStringAnnotations("word", offset, offset).firstOrNull()?.let {
                        holder.articleWord = it.item; holder.bump() }
                }
            }
            Text("点文中任意单词看发音和释义", fontSize = 12.sp, color = ui.muted)
            if (targets.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                WrapChips(targets.sorted(), maxCharsPerRow = 34) { w ->
                    LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
                        onClick = { holder.articleWord = w; holder.bump() }) {
                        Text(w, fontFamily = PrintFont, fontSize = 13.sp, color = ui.buttonInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }
                }
            }
            val trans = art.opt("translation")
            val transLines: List<String> = when (trans) {
                is org.json.JSONArray -> (0 until trans.length()).map { trans.optString(it) }
                is String -> trans.split("\n").filter { it.isNotBlank() }
                else -> emptyList() }
            if (transLines.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GhostBtn(ui, if (showTrans) "收起译文" else "看中文译文",
                    Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) { showTrans = !showTrans }
                if (showTrans) transLines.forEach {
                    Text(it, fontSize = 15.sp, lineHeight = 22.sp, color = ui.muted,
                        modifier = Modifier.padding(top = 10.dp)) }
            }
        }
    }
}

@Composable
fun ArticleWordPopup(ui: Ui, data: AppData, holder: Holder, word: String) {
    val ctx = LocalContext.current
    val entry = remember(word) { lookupArticleWord(data, word) }
    LaunchedEffect(word) { Audio.playBoth(ctx, word) }
    BottomSheet(ui, onDismiss = { holder.articleWord = null; holder.bump() }) {
        Text(word.lowercase(), fontFamily = PrintFont, fontSize = 32.sp,
            fontWeight = FontWeight.Bold, color = ui.ink)
        if (entry != null && entry.phonetic.isNotEmpty())
            Text(entry.phonetic, color = ui.muted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp)); AudioBtns(ui, data, word)
        Spacer(Modifier.height(14.dp))
        if (entry == null) Text("这个词不在四级 / 六级词库里，暂无释义，可以听发音。", color = ui.muted)
        else coreSenses(data, entry).forEach { g ->
            Text((g.pos + " " + g.senses.joinToString("；")).trim(),
                fontSize = 16.sp, color = ui.ink, modifier = Modifier.padding(vertical = 3.dp)) }
        Spacer(Modifier.height(16.dp))
        GhostBtn(ui, "关闭", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            holder.articleWord = null; holder.bump() }
    }
}

@Composable
fun BottomSheet(ui: Ui, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scrim by animateFloatAsState(if (shown) 0.42f else 0f,
        tween(if (AnimState.on) Cos.DurSheet else 0, easing = Cos.EaseFluid), label = "sheetScrim")
    val rise by animateFloatAsState(if (shown || !AnimState.on) 0f else 56f,
        Cos.sheetSpring(), label = "sheetRise")
    val sheetScale by animateFloatAsState(if (shown) 1f else 0.985f,
        spring(dampingRatio = 0.86f, stiffness = 360f), label = "sheetScale")
    var dragY by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim))
        .clickable(interactionSource = remember { MutableInteractionSource() },
            indication = null) { onDismiss() },
        contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 12.dp)
            .offset(y = (rise + dragY).dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { if (dragY > 90f) onDismiss(); dragY = 0f },
                    onDragCancel = { dragY = 0f }
                ) { _, amount -> dragY = (dragY + amount).coerceAtLeast(0f) }
            }
            .graphicsLayer { scaleX = sheetScale; scaleY = sheetScale }
            // v1.37 去白框：弹窗改半透明玻璃面，不再实白卡
            .clip(RoundedCornerShape(Cos.RadiusSheet))
            .background(ui.bg.copy(alpha = 0.86f)).background(ui.glassBrush())
            .clickable(interactionSource = remember { MutableInteractionSource() },
                indication = null) { }
            .padding(horizontal = 22.dp, vertical = 14.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp)
                .clip(RoundedCornerShape(Cos.RadiusPill))
                .background(ui.muted.copy(alpha = 0.35f)))
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
@Composable
fun ConfirmSheet(ui: Ui, data: AppData, title: String, body: String, confirm: String,
                 onCancel: () -> Unit, onConfirm: () -> Unit, cancelLabel: String = "取消") {
    BottomSheet(ui, onCancel) {
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = ui.ink,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(body, fontSize = 15.sp, color = ui.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GhostBtn(ui, cancelLabel, Modifier.weight(1f), hapticsOn = hapticsOn(data)) { onCancel() }
            PrimaryBtn(ui, confirm, Modifier.weight(1f), hapticsOn = hapticsOn(data)) { onConfirm() }
        }
    }
}

// ---------- 火苗 ----------
// v1.38 火苗：保留 20 级分级体系，分段旺盛动画叠加其上。
// 断卡微弱偏暗；1-3 天小火苗纤细柔和；4-7 天舒展变大；
// 7 天以上饱满通透带淡光晕、轻微自然起伏。通透温润渐变橙黄、
// 半透光、边缘柔和虚化、弥散柔光，不做锐利卡通火焰。
fun flameVigor(streak: Int): Float = when {
    streak <= 0 -> 0.16f
    streak <= 3 -> 0.34f + streak * 0.055f
    streak <= 7 -> 0.56f + (streak - 3) * 0.05f
    else -> (0.80f + (streak - 7) * 0.008f).coerceAtMost(1f)
}
@Composable
fun FlameGraphic(level: Int, sizeDp: Int = 120, streak: Int = level, dark: Boolean = false) {
    // v1.42 预览火苗重设计：真实火焰感——外焰/内焰/焰心三层水滴形，
    // 舌尖随高度放大摇曳（根部稳、尖部活），呼吸起伏，火星缓升渐隐；
    // 保留 20 级分级与分段旺盛（flameVigor），打卡形变 320ms。
    val vigor by animateFloatAsState(flameVigor(streak),
        tween(320, easing = Cos.EaseFluid), label = "flameVigor")
    val levelT = if (level <= 0) 0f else (level - 1) / 19f
    val infinite = rememberInfiniteTransition(label = "flame")
    val phaseRaw by infinite.animateFloat(0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "phase")
    val phase = if (AnimState.on) phaseRaw else 0.8f // 动画关：火苗静止定格
    val breathRaw by infinite.animateFloat(0.97f, 1.03f,
        infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath")
    val breath = if (AnimState.on) breathRaw else 1f
    Canvas(Modifier.size(sizeDp.dp).semantics {
        contentDescription = "连续打卡 $streak 天火苗" }) {
        val cx = size.width / 2; val base = size.height * 0.90f
        val scale = (0.40f + vigor * 0.82f + levelT * 0.22f) * breath
        val h = size.height * 0.68f * scale
        val w = size.width * (0.145f + vigor * 0.11f)
        val dim = if (streak <= 0) 0.42f else 1f
        val swayTip = kotlin.math.sin(phase) * size.width * 0.045f * (0.4f + vigor)
        val swayMid = kotlin.math.sin(phase - 0.9f) * size.width * 0.022f * (0.4f + vigor)
        // 氛围光晕：弥散暖光融入页面，深色降亮
        val glowA = (0.12f + vigor * 0.30f) * dim * if (dark) 0.66f else 0.85f
        drawCircle(Brush.radialGradient(listOf(
            Color(0xFFFF8A3D).copy(alpha = glowA),
            Color(0xFFFF6A2A).copy(alpha = glowA * 0.35f), Color.Transparent)),
            radius = size.width * (0.36f + vigor * 0.22f),
            center = Offset(cx + swayMid * 0.4f, base - h * 0.40f))
        // 真实焰形：根部宽圆、腰部收、舌尖细长弯曲；摇曳随高度递增
        fun flame(hh: Float, ww: Float, brush: Brush, tip: Float, mid: Float) {
            val path = Path().apply {
                moveTo(cx - ww, base)
                cubicTo(cx - ww * 1.05f, base - hh * 0.26f,
                    cx - ww * 0.88f + mid, base - hh * 0.58f,
                    cx + tip, base - hh)
                cubicTo(cx + ww * 0.30f + mid, base - hh * 0.70f,
                    cx + ww * 1.05f, base - hh * 0.28f,
                    cx + ww, base)
                cubicTo(cx + ww * 0.55f, base + hh * 0.045f,
                    cx - ww * 0.55f, base + hh * 0.045f, cx - ww, base)
                close() }
            drawPath(path, brush)
        }
        // 外焰柔边虚化层
        flame(h * 1.07f, w * 1.16f, Brush.verticalGradient(listOf(
            Color(0xFFFF5A1F).copy(alpha = 0.20f * dim),
            Color(0xFFFF7A2A).copy(alpha = 0.12f * dim))), swayTip * 1.1f, swayMid)
        // 侧焰小舌：真实火焰的伴生火舌，偏一侧窜动
        flame(h * 0.58f, w * 0.42f, Brush.verticalGradient(listOf(
            Color(0xFFFFC46B).copy(alpha = 0.45f * dim),
            Color(0xFFFF7A1F).copy(alpha = 0.40f * dim))),
            swayTip * 1.5f + w * 0.85f, swayMid + w * 0.55f)
        // 外焰：深橙→橙
        flame(h, w, Brush.verticalGradient(listOf(
            Color(0xFFFFB03A).copy(alpha = 0.78f * dim),
            Color(0xFFFF7A1F).copy(alpha = 0.82f * dim),
            Color(0xFFF04E12).copy(alpha = 0.80f * dim))), swayTip, swayMid)
        // 内焰：金黄
        flame(h * 0.72f, w * 0.68f, Brush.verticalGradient(listOf(
            Color(0xFFFFE29A).copy(alpha = 0.82f * dim),
            Color(0xFFFFBE3D).copy(alpha = 0.86f * dim),
            Color(0xFFFF8A1F).copy(alpha = 0.80f * dim))), swayTip * 0.72f, swayMid * 0.7f)
        // 焰心：近白暖芯（高等级更白）
        flame(h * 0.44f, w * 0.40f, Brush.verticalGradient(listOf(
            (if (level >= 15) Color.White else Color(0xFFFFF3D6)).copy(alpha = 0.90f * dim),
            Color(0xFFFFD98A).copy(alpha = 0.82f * dim))), swayTip * 0.42f, swayMid * 0.4f)
        // 根部蓝焰微光（真实火焰根部特征，极淡克制）
        if (streak > 0) drawOval(
            Brush.radialGradient(listOf(
                Color(0xFF6AA8FF).copy(alpha = 0.20f * vigor), Color.Transparent)),
            topLeft = Offset(cx - w * 0.55f, base - h * 0.10f),
            size = androidx.compose.ui.geometry.Size(w * 1.1f, h * 0.16f))
        // 火星上升：各自周期缓升、横飘、渐隐
        if (streak > 0) {
            val sparks = minOf(3 + level / 2, 11)
            for (i in 0 until sparks) {
                val t = ((phase / (2 * Math.PI).toFloat()) + i * 0.618f) % 1f
                val sx = cx + kotlin.math.sin(i * 2.39996f + phase * 0.7f) *
                    size.width * (0.08f + (i % 4) * 0.035f) + swayTip * t
                val sy = base - h * (0.55f + t * 0.75f)
                drawCircle(Color(0xFFFFC46B).copy(alpha = (1f - t) * 0.55f * vigor),
                    radius = (2.6f - t * 1.6f).coerceAtLeast(0.8f) * (size.width / 240f + 0.6f),
                    center = Offset(sx, sy))
            }
        }
    }
}
fun flameLevel(days: Int): Int {
    var lv = 0; FLAME_LEVELS.forEachIndexed { i, f -> if (days >= f.first) lv = i + 1 }
    return lv
}
@Composable
fun FlamePopup(ui: Ui, data: AppData, holder: Holder) {
    val streak = data.streak(); val lv = flameLevel(streak)
    BottomSheet(ui, { holder.flamePopup = false; holder.bump() }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            var flameZoom by remember { mutableStateOf(false) }
            val flameScale by animateFloatAsState(if (flameZoom) 1.12f else 1f,
                tween(300, easing = Cos.EaseFluid), label = "flameZoom")
            Box(Modifier.graphicsLayer { scaleX = flameScale; scaleY = flameScale }
                .clickable(interactionSource = remember { MutableInteractionSource() },
                    indication = null) { flameZoom = !flameZoom }) {
                FlameGraphic(lv, 150, streak, ui.dark)
            }
            Text("已经连续 $streak 天", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ui.ink)
            Spacer(Modifier.height(18.dp))
            PrimaryBtn(ui, "继续前行", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                holder.flamePopup = false; holder.bump() }
        }
    }
}

// ---------- 开屏 ----------
@Composable
fun Splash(onDone: () -> Unit) {
    val cols = listOf("人生苦短", "终归尘土", "有些路", "终究要一个人走")
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val total = cols.sumOf { it.length }
        while (shown < total) { delay(120); shown++ }
        delay(900); onDone()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF07070B))
        .clickable(interactionSource = remember { MutableInteractionSource() },
            indication = null) { onDone() }, contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            var idx = 0
            cols.forEachIndexed { ci, col ->
                Column(Modifier.padding(top = (ci * 34).dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    col.forEach { ch ->
                        val my = idx++
                        Text(ch.toString(), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = if (my < shown) 0.95f else 0.06f))
                    }
                }
            }
        }
    }
}

// ---------- 搜索 ----------
@Composable
fun SearchScreen(ui: Ui, data: AppData, holder: Holder) {
    val focusManager = LocalFocusManager.current
    var query by remember { mutableStateOf(holder.searchPreset) }
    var results by remember { mutableStateOf<List<Array<String>>>(emptyList()) }
    LaunchedEffect(query) {
        delay(40)
        results = withContext(Dispatchers.IO) { dictSearch(data, query) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleBtn(ui, "‹", 48, hapticsOn(data)) {
                holder.screen = "main"; holder.tab = holder.searchFrom; holder.bump() }
            Row(Modifier.weight(1f).buttonGlass(ui, 999.dp).focusGlow(ui).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("🔍 ", color = ui.buttonMuted)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("查单词或输入句子翻译…", color = ui.buttonMuted)
                    BasicTextField(query, { query = it }, singleLine = false, maxLines = 3,
                        textStyle = androidx.compose.ui.text.TextStyle(color = ui.buttonInk, fontSize = 16.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(ui.accent),
                        modifier = Modifier.fillMaxWidth())
                }
                if (query.isNotEmpty()) Text("✕", color = ui.buttonMuted,
                    modifier = Modifier.clickable { query = "" }.padding(4.dp))
            }
        }
        TranslateSection(ui, data, holder, query, holder.translatePreset)
        Spacer(Modifier.height(14.dp))
        if (query.isBlank()) Text("英汉词典共 $DICT_WORD_COUNT 词，输入英文或中文开始查。",
            color = ui.muted)
        else if (results.isEmpty()) Text("词典里没有查到「$query」。", color = ui.muted)
        else {
            Text("${results.size} 个结果" + if (results.size >= 80) "（只显示前 80 个，输入更完整可缩小范围）" else "",
                fontSize = 13.sp, color = ui.muted)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                results.forEach { row ->
                    val e = WordEntry(row[0], row[1], "", row[2])
                    LiquidSurface(ui, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        radius = 999.dp, hapticsOn = hapticsOn(data), onClick = {
                            focusManager.clearFocus()
                            holder.detailStack.add(resolveEntry(data, row[0]) to
                                "full|${data.effProgKey()}"); holder.bump() }) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(row[0], fontFamily = PrintFont, fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold, color = ui.buttonInk)
                                ExamBadges(ui, data, row[0])
                                if (row.size > 3 && row[3].isNotEmpty()) Badge(ui, row[3], ui.muted)
                            }
                            if (row[1].isNotEmpty()) Text(row[1], fontSize = 13.sp, color = ui.buttonMuted)
                            Text(shortMeaning(data, e), fontSize = 14.sp, color = ui.buttonMuted, maxLines = 2)
                        }
                    }
                }
                Spacer(Modifier.height(110.dp))
            }
        }
    }
}
fun dictSearch(data: AppData, raw: String): List<Array<String>> {
    val q = raw.trim().lowercase(); if (q.isEmpty()) return emptyList()
    val dict = data.repo.loadDict(); val out = ArrayList<Array<String>>()
    if (q[0] in 'a'..'z') {
        var lo = 0; var hi = dict.size
        while (lo < hi) { val mid = (lo + hi) / 2
            if (dict[mid][0] < q) lo = mid + 1 else hi = mid }
        var i = lo
        while (i < dict.size && out.size < 80 && dict[i][0].startsWith(q)) { out.add(dict[i]); i++ }
        if (out.size < 80) { val seen = out.map { it[0] }.toSet()
            for (row in dict) { if (out.size >= 80) break
                if (row[0].contains(q) && row[0] !in seen) out.add(row) } }
    } else {
        for (row in dict) { if (out.size >= 80) break
            if (row[2].contains(q)) out.add(row) }
    }
    return out
}
