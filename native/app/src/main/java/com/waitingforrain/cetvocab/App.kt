package com.waitingforrain.cetvocab

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.border
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun AppRoot(data: AppData, holder: Holder, dark: Boolean, onToggleDark: () -> Unit) {
    // v1.35 修复（页面点不动真根因）：必须在 AppRoot 作用域内读 holder.version 订阅状态。
    // 旧版只在 MainActivity 的 Box 外读，Box 的 content lambda 捕获不变被 Compose 跳过，
    // bump 后界面永不重组：开屏不消失、点什么都没反应。
    val versionTick = holder.version
    if (versionTick < 0) return
    // 不允许后台播放（2026-12-26）：离开听力页直接打断停止全部音频，不续播
    LaunchedEffect(holder.screen) {
        if (holder.screen !in listOf("listenSelect", "listenPractice",
                "listenPassage", "listenReview", "listenAmbient")) interruptAllAudio()
    }
    LaunchedEffect(Unit) {
        // 仅已配置+已登录+自动同步时才启动检测与队列重试循环（未配置不空转）
        if (data.syncConfigured() && data.syncLoggedIn() && data.syncAuto()) {
            withContext(Dispatchers.IO) { CloudSync.syncNow(data) }
            holder.bump()
            while (data.syncLoggedIn() && data.syncAuto()) {
                kotlinx.coroutines.delay(60000)
                if (CloudSync.hasPending(data)) {
                    withContext(Dispatchers.IO) { CloudSync.syncNow(data) }
                    holder.bump()
                }
            }
        }
    }
    val palette = PALETTES.firstOrNull { it.id == data.prefs.optString("cet-palette") } ?: PALETTES[0]
    val ui = Ui(palette, dark)
    AnimState.on = data.animOn(); Audio.rate = data.speechRate()
    val baseDensity = LocalDensity.current
    // 光场背景
    Box(Modifier.fillMaxSize().background(ui.bg)) {
        // 氛围光场（高级化）：克制纵深三层——顶部微光、主色晕染、底部暖意，
        // 饱和降低、过渡更长，玻璃按钮透出层次而不发脏；火苗暖光与之呼应。
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            ui.accent.copy(alpha = if (dark) 0.10f else 0.07f), Color.Transparent,
            Color(0xFFFF8A3D).copy(alpha = if (dark) 0.045f else 0.03f)))))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(
            ui.accent.copy(alpha = if (dark) 0.16f else 0.12f), Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(220f, 60f), radius = 1100f)))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(
            Color(palette.stops[3]).copy(alpha = if (dark) 0.12f else 0.09f), Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(1050f, 1700f), radius = 1200f)))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(
            Color(0xFFFF9A4D).copy(alpha = if (dark) 0.07f else 0.05f), Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(120f, 1500f), radius = 900f)))

        val inMain = holder.screen == "main"
        CompositionLocalProvider(LocalDensity provides
            Density(baseDensity.density, baseDensity.fontScale * data.fontScale())) {
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 760.dp).fillMaxSize().statusBarsPadding().padding(top = 14.dp)) { // 横屏限宽居中，触控友好
            if (inMain || holder.screen in listOf("settings", "legal", "flameLevels", "bankList", "reviewList", "stats", "wordbook", "listenSelect", "listenPractice", "listenPassage", "listenReview", "listenAmbient"))
                TopBar(ui, data, holder, dark, onToggleDark)
            Box(Modifier.weight(1f)) {
              AnimatedContent(targetState = holder.screen, label = "screenTransition",
                transitionSpec = {
                    // ColorOS 流体推拉：进入页横滑+淡入+微缩放，退出页反向让位
                    (slideInHorizontally(Cos.pageSpring()) { if (data.animOn()) it / 7 else 0 } +
                     fadeIn(androidx.compose.animation.core.tween(Cos.DurPage, easing = Cos.EaseFluid)) +
                     scaleIn(Cos.pageSpring(), initialScale = 0.985f)) togetherWith
                    (slideOutHorizontally(Cos.pageSpring()) { -it / 12 } +
                     fadeOut(androidx.compose.animation.core.tween(Cos.DurFade, easing = Cos.EaseExit)))
                }) { screen ->
                when (screen) {
                    "main" -> {
                        val tabOrder = listOf("today", "quiz", "listen", "bank", "me")
                        AnimatedContent(targetState = holder.tab, label = "tabTransition",
                            transitionSpec = {
                                val dir = if (tabOrder.indexOf(targetState) >=
                                    tabOrder.indexOf(initialState)) 1 else -1
                                (slideInHorizontally(
                                    spring(dampingRatio = 0.86f, stiffness = 340f)) { dir * it / 9 } +
                                 fadeIn(androidx.compose.animation.core.tween(260))) togetherWith
                                (slideOutHorizontally(
                                    spring(dampingRatio = 0.90f, stiffness = 380f)) { -dir * it / 16 } +
                                 fadeOut(androidx.compose.animation.core.tween(200)))
                            }) { tab ->
                            when (tab) {
                                "today" -> TodayScreen(ui, data, holder)
                                "quiz" -> QuizSetup(ui, data, holder)
                                "listen" -> ListeningHome(ui, data, holder)
                                "bank" -> BooksScreen(ui, data, holder)
                                else -> MeScreen(ui, data, holder)
                            }
                        }
                    }
                    "learn" -> LearnScreen(ui, data, holder)
                    "summary" -> SummaryScreen(ui, data, holder)
                    "learnDone" -> LearnDoneScreen(ui, data, holder)
                    "learnEmpty" -> EmptyScreen(ui, data, holder, "今日任务已经完成了")
                    "quizRun" -> QuizRun(ui, data, holder)
                    "quizResult" -> QuizResult(ui, data, holder)
                    "quizEmpty" -> EmptyScreen(ui, data, holder, "生疏词不足 4 个")
                    "search" -> SearchScreen(ui, data, holder)
                    "settings" -> SettingsScreen(ui, data, holder)
                    "legal" -> LegalScreen(ui, data, holder)
                    "flameLevels" -> FlameLevelsScreen(ui, data, holder)
                    "bankList" -> BankListScreen(ui, data, holder)
                    "reviewList" -> ReviewListScreen(ui, data, holder)
                    "stats" -> StatsScreen(ui, data, holder)
                    "wordbook" -> WordbookScreen(ui, data, holder)
                    "listenSelect" -> ListeningSelect(ui, data, holder)
                    "listenPractice" -> ListeningPractice(ui, data, holder)
                    "listenPassage" -> ListeningPassageScreen(ui, data, holder)
                    "listenReview" -> ListeningReview(ui, data, holder)
                    "listenAmbient" -> ListeningAmbient(ui, data, holder)
                }
              }
            }
        }
        } // CompositionLocalProvider（字体大小）
        if (inMain) Dock(ui, data, holder, Modifier.align(Alignment.BottomCenter))
        // 详情叠页
        holder.detailStack.lastOrNull()?.let { (entry, modeProg) ->
            val parts = modeProg.split("|")
            var detailShown by remember(entry.word) { mutableStateOf(false) }
            LaunchedEffect(entry.word) { detailShown = true }
            val detailScrim by androidx.compose.animation.core.animateFloatAsState(
                if (detailShown) 0.32f else 0f,
                androidx.compose.animation.core.tween(Cos.DurSheet, easing = Cos.EaseFluid),
                label = "detailScrim")
            val detailRise by androidx.compose.animation.core.animateFloatAsState(
                if (detailShown) 0f else 36f, Cos.sheetSpring(), label = "detailRise")
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = detailScrim))) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 12.dp)
                    .offset(y = detailRise.dp)
                    .clip(RoundedCornerShape(Cos.RadiusSheet)).background(ui.bg)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(14.dp))
                    Row { CircleBtn(ui, "‹", 48, hapticsOn(data)) {
                        holder.detailStack.removeAt(holder.detailStack.lastIndex); holder.bump() } }
                    DetailCard(ui, data, holder, entry, parts[0],
                        showProgress = true, progKey = parts.getOrNull(1))
                }
            }
        }
        if (holder.wordbookConfirm == "clear") {
            ConfirmSheet(ui, data, "一键清空？",
                "将清空当前列表的全部词（只清名单标记，不删学习进度）。确定吗？", "清空",
                onCancel = { holder.wordbookConfirm = null; holder.bump() },
                onConfirm = { holder.wordbookConfirm = null; holder.clearWordbook() })
        }
        holder.articleWord?.let { ArticleWordPopup(ui, data, holder, it) }
        if (holder.flamePopup) FlamePopup(ui, data, holder)
        holder.exitConfirm?.let { kind ->
            ConfirmSheet(ui, data,
                if (kind == "learn") "退出背词？" else "退出刷题？",
                if (kind == "learn") "这一轮还没背完，确定要退出吗？"
                else "这一轮还没答完，中途退出不记录成绩。",
                "退出",
                onCancel = { holder.exitConfirm = null; holder.bump() },
                onConfirm = {
                    holder.exitConfirm = null
                    if (kind == "learn") holder.session = null else holder.quiz = null
                    holder.screen = "main"; holder.tab = "today"; holder.bump() })
        }
        AnimatedVisibility(visible = holder.toast != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 18.dp),
            enter = slideInVertically(Cos.settleSpring()) { -it } +
                fadeIn(androidx.compose.animation.core.tween(Cos.DurToast, easing = Cos.EaseFluid)),
            exit = slideOutVertically(
                androidx.compose.animation.core.tween(Cos.DurFade, easing = Cos.EaseExit)) { -it / 2 } +
                fadeOut(androidx.compose.animation.core.tween(Cos.DurFade, easing = Cos.EaseExit))) {
            val t = holder.toast ?: ""
            LaunchedEffect(t) { if (t.isNotEmpty()) { delay(2200); holder.toast = null; holder.bump() } }
            Box(Modifier.buttonGlass(ui, Cos.RadiusPill)
                .padding(horizontal = 20.dp, vertical = 11.dp)) {
                Text(t, color = ui.buttonInk, fontSize = 14.sp)
            }
        }
        if (holder.recoveryMsg != null) {
            val offer = holder.recoveryOfferImport
            ConfirmSheet(ui, data, "数据恢复", holder.recoveryMsg!!,
                if (offer) "导入恢复词表" else "知道了",
                onCancel = { holder.recoveryMsg = null; holder.recoveryOfferImport = false; holder.bump() },
                onConfirm = {
                    holder.recoveryMsg = null
                    if (offer) doImportRecovery(data, holder)
                    else { holder.recoveryOfferImport = false; holder.bump() } },
                cancelLabel = if (offer) "稍后再说" else "取消")
        }
        holder.recoveryConfirm?.let { kind ->
            val entries = if (kind == "import") loadRecoveryEntries(data.ctx) else null
            ConfirmSheet(ui, data,
                if (kind == "old") "恢复旧版数据" else "导入恢复词表",
                if (kind == "old")
                    "将重新读取旧版（WebView 版）保存在本机的数据，并与当前进度逐词合并，" +
                    "只增不减、不会覆盖或清空现有进度。旧版若已卸载，数据通常已随卸载清除，" +
                    "届时会明确提示，并可改用恢复词表尽力恢复。开始恢复？"
                else recoveryImportIntro(entries),
                when { kind == "old" -> "开始恢复"; entries == null -> "知道了"; else -> "确认导入" },
                onCancel = { holder.recoveryConfirm = null; holder.bump() },
                onConfirm = {
                    holder.recoveryConfirm = null
                    when {
                        kind == "old" -> startOldRestore(data, holder)
                        entries != null -> doImportRecovery(data, holder)
                        else -> holder.bump()
                    } })
        }
    }
    BackHandler {
        when {
            holder.flamePopup -> { holder.flamePopup = false; holder.bump() }
            holder.detailStack.isNotEmpty() -> {
                holder.detailStack.removeAt(holder.detailStack.lastIndex); holder.bump() }
            holder.recoveryConfirm != null -> { holder.recoveryConfirm = null; holder.bump() }
            holder.recoveryMsg != null -> {
                holder.recoveryMsg = null; holder.recoveryOfferImport = false; holder.bump() }
            holder.articleWord != null -> { holder.articleWord = null; holder.bump() }
            holder.exitConfirm != null -> { holder.exitConfirm = null; holder.bump() }
            holder.screen in listOf("learn", "summary") -> { holder.exitConfirm = "learn"; holder.bump() }
            holder.screen == "quizRun" -> { holder.exitConfirm = "quiz"; holder.bump() }
            holder.screen in listOf("legal") -> { holder.screen = "settings"; holder.bump() }
            holder.screen in listOf("settings", "flameLevels") -> {
                holder.screen = "main"; holder.tab = "me"; holder.bump() }
            holder.screen == "bankList" -> { holder.screen = "main"; holder.tab = "bank"; holder.bump() }
            holder.wordbookConfirm != null -> { holder.wordbookConfirm = null; holder.bump() }
            holder.screen == "reviewList" -> { holder.screen = "main"; holder.tab = "today"; holder.bump() }
            holder.screen == "stats" -> { holder.screen = "main"; holder.tab = "me"; holder.bump() }
            holder.screen == "wordbook" -> { holder.screen = "main"; holder.tab = "today"; holder.bump() }
            holder.screen in listOf("listenSelect", "listenPractice", "listenPassage", "listenReview", "listenAmbient") -> {
                ListenAudio.stop(); holder.screen = "main"; holder.tab = "listen"; holder.bump() }
            holder.screen == "search" -> {
                holder.screen = "main"; holder.tab = holder.searchFrom; holder.bump() }
            holder.screen in listOf("learnDone", "learnEmpty", "quizResult") -> {
                holder.session = null; holder.quiz = null
                holder.screen = "main"; holder.tab = "today"; holder.bump() }
            holder.screen == "quizEmpty" -> { holder.screen = "main"; holder.tab = "quiz"; holder.bump() }
            holder.tab != "today" -> { holder.tab = "today"; holder.bump() }
            else -> (data.ctx as? android.app.Activity)?.finish()
        }
    }
}

@Composable
fun EmptyScreen(ui: Ui, data: AppData, holder: Holder, text: String) {
    Column(Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.ink,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        PrimaryBtn(ui, "返回", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
            holder.screen = "main"; holder.tab = "today"; holder.bump() }
    }
}

@Composable
fun TopBar(ui: Ui, data: AppData, holder: Holder, dark: Boolean, onToggleDark: () -> Unit) {
    // v1.36 修复日夜钮被吞：旧版打卡胶囊+四六级胶囊固有宽度之和超屏宽，
    // 把右侧日夜钮挤出屏幕只露一条边。现按实测四六级胶囊宽给打卡胶囊封顶，
    // 打卡文字单行省略，日夜钮固定 48dp 完整可见可点。
    var cetWidthPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        val cetW = if (cetWidthPx > 0f) with(density) { cetWidthPx.toDp() } else 118.dp
        val streakMax = (maxWidth - cetW - 48.dp - 16.dp).coerceAtLeast(76.dp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidSurface(ui, Modifier.widthIn(max = streakMax), radius = 999.dp,
                hapticsOn = hapticsOn(data), onClick = {
                    holder.screen = "flameLevels"; holder.bump() }) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    FlameGraphic(flameLevel(data.streak()), 26, data.streak(), ui.dark)
                    Text("打卡 ${data.streak()} 天", fontSize = 13.sp, color = ui.buttonInk,
                        maxLines = 1, softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.buttonGlass(ui, 999.dp).padding(4.dp)
                .onSizeChanged { cetWidthPx = it.width.toFloat() }) {
                listOf("cet4" to "四级", "cet6" to "六级").forEach { (level, label) ->
                    val selected = data.currentBook().level == level && data.currentBook().kind != "custom"
                    LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
                        selected = selected,
                        onClick = {
                            val kind = data.currentBook().kind
                            val target = BOOKS.firstOrNull { it.level == level && it.kind == kind }
                                ?: bookById("$level-core")!!
                            if (target.id != data.currentBook().id) {
                                data.setBook(target)
                                holder.session = null; holder.quiz = null
                                holder.showToast("已切换到${target.name}")
                            } }) {
                        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, softWrap = false,
                            color = if (selected) ui.link else ui.buttonMuted,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
            CircleBtn(ui, if (dark) "☀" else "☾", 48, hapticsOn(data)) { onToggleDark() }
        }
    }
}


// 底栏矢量图标：今日=日历格、刷题=铅笔、听力=耳机、词库=书、我的=人像
// 统一 22dp 画布、1.8dp 线宽、选中加粗，替代旧文字字形/emoji 混排
@Composable
fun DockIcon(id: String, color: Color, selected: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width; val h = size.height
        val sw = (if (selected) 2.1f else 1.7f) * density
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, androidx.compose.ui.geometry.Offset(w * x1, h * y1),
                androidx.compose.ui.geometry.Offset(w * x2, h * y2), sw,
                androidx.compose.ui.graphics.StrokeCap.Round)
        when (id) {
            "today" -> {
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(w * .14f, h * .20f),
                    androidx.compose.ui.geometry.Size(w * .72f, h * .66f),
                    androidx.compose.ui.geometry.CornerRadius(w * .10f), style = stroke)
                line(.14f, .38f, .86f, .38f); line(.32f, .12f, .32f, .28f); line(.68f, .12f, .68f, .28f)
                drawCircle(color, w * .055f, androidx.compose.ui.geometry.Offset(w * .50f, h * .60f))
            }
            "quiz" -> {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * .68f, h * .14f); lineTo(w * .86f, h * .32f)
                    lineTo(w * .38f, h * .80f); lineTo(w * .16f, h * .86f)
                    lineTo(w * .22f, h * .62f); close() }
                drawPath(p, color, style = stroke); line(.60f, .22f, .78f, .40f)
            }
            "listen" -> {
                drawArc(color, 180f, 180f, false,
                    androidx.compose.ui.geometry.Offset(w * .16f, h * .14f),
                    androidx.compose.ui.geometry.Size(w * .68f, h * .62f), style = stroke)
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(w * .10f, h * .48f),
                    androidx.compose.ui.geometry.Size(w * .18f, h * .34f),
                    androidx.compose.ui.geometry.CornerRadius(w * .08f), style = stroke)
                drawRoundRect(color, androidx.compose.ui.geometry.Offset(w * .72f, h * .48f),
                    androidx.compose.ui.geometry.Size(w * .18f, h * .34f),
                    androidx.compose.ui.geometry.CornerRadius(w * .08f), style = stroke)
            }
            "bank" -> {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * .50f, h * .24f)
                    cubicTo(w * .36f, h * .14f, w * .22f, h * .14f, w * .14f, h * .18f)
                    lineTo(w * .14f, h * .82f)
                    cubicTo(w * .26f, h * .76f, w * .38f, h * .76f, w * .50f, h * .84f)
                    cubicTo(w * .62f, h * .76f, w * .74f, h * .76f, w * .86f, h * .82f)
                    lineTo(w * .86f, h * .18f)
                    cubicTo(w * .78f, h * .14f, w * .64f, h * .14f, w * .50f, h * .24f)
                    close() }
                drawPath(p, color, style = stroke); line(.50f, .24f, .50f, .84f)
            }
            else -> {
                drawCircle(color, w * .17f, androidx.compose.ui.geometry.Offset(w * .50f, h * .32f),
                    style = stroke)
                drawArc(color, 200f, 140f, false,
                    androidx.compose.ui.geometry.Offset(w * .18f, h * .52f),
                    androidx.compose.ui.geometry.Size(w * .64f, h * .52f), style = stroke)
            }
        }
    }
}

@Composable
fun Dock(ui: Ui, data: AppData, holder: Holder, modifier: Modifier) {
    val tabs = listOf("today" to "今日", "quiz" to "刷题", "listen" to "听力", "bank" to "词库", "me" to "我的")
    // 底栏图标为 Canvas 矢量绘制（统一线宽/对位），不再用文字字形与 emoji 混排
    val selected = tabs.indexOfFirst { it.first == holder.tab }.coerceAtLeast(0)
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragVel by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    // 用户四点之三：右圆钮只在当天背了一部分没背完时出现；
    // v1.41 纠正：右下圆钮是继续背词入口（进未背完单词界面），不是设置
    val rec = data.dayRec()
    val partial = (rec.optInt("newDone") + rec.optInt("reviewDone")) > 0 && !data.studyComplete()
    BoxWithConstraints(modifier.navigationBarsPadding()
        .padding(horizontal = 12.dp).padding(bottom = 14.dp)) {
    // 导航居中（2026-12-26 用户定）：正常情况（继续背圆钮不出现）胶囊水平居中、
    // 左右边距相等；圆钮出现时胶囊等比收窄并平滑左让 (56+12)/2，圆钮贴右，
    // 两者间距始终 >=12dp 不重叠，出现/消失弹簧过渡不跳变。
    val itemWTarget = if (partial)
        ((maxWidth - 56.dp - 12.dp - 12.dp) / 5).coerceAtMost(64.dp) else 64.dp
    val itemW by animateDpAsState(itemWTarget,
        spring(dampingRatio = 0.86f, stiffness = 380f), label = "dockItemW")
    val capsuleOffset by animateDpAsState(if (partial) (-34).dp else 0.dp,
        spring(dampingRatio = 0.86f, stiffness = 380f), label = "dockCapsuleOffset")
    Box(Modifier.fillMaxWidth()) {
        // 中央胶囊（无左侧圆钮——用户四点之一，底栏最初样式）
        Box(Modifier.align(Alignment.Center).offset(x = capsuleOffset)
            .testTag("dockCapsule").clip(RoundedCornerShape(999.dp))
            .background(if (ui.dark) Color(0xFF10121A).copy(alpha = 0.62f)
                        else Color.White.copy(alpha = 0.45f))
            .buttonGlass(ui, 999.dp).padding(6.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; dragVel = 0f },
                    onDragEnd = {
                        val step = with(density) { itemW.toPx() }
                        val target = (selected + (dragX / step).roundToInt()).coerceIn(0, 4)
                        dragX = 0f; dragVel = 0f; dragging = false
                        if (tabs[target].first != holder.tab) {
                            holder.tab = tabs[target].first
                            if (holder.tab == "bank") { holder.bankCat = null }
                            holder.bump()
                        }
                    },
                    onDragCancel = { dragX = 0f; dragVel = 0f; dragging = false }
                ) { _, amount -> dragX += amount; dragVel = dragVel * 0.6f + amount * 0.4f }
            }) {
            val stepPx = with(density) { itemW.toPx() }
            val targetX = (selected * stepPx + if (dragging) dragX else 0f)
                .coerceIn(0f, stepPx * 4)
            // 胶囊液态流动：拖动直跟手，松手弹簧落定轻过冲；拉伸随位移+速度连续
            val indicatorX by androidx.compose.animation.core.animateFloatAsState(targetX,
                if (dragging) androidx.compose.animation.core.snap()
                else spring(dampingRatio = 0.66f, stiffness = 420f), label = "dockIndicator")
            val stretch = if (dragging)
                1f + (kotlin.math.abs(dragX) / stepPx * 0.16f +
                      kotlin.math.abs(dragVel) / stepPx * 0.55f).coerceAtMost(0.30f) else 1f
            val stretchAnim by androidx.compose.animation.core.animateFloatAsState(stretch,
                spring(dampingRatio = 0.70f, stiffness = 520f), label = "dockStretch")
            Box(Modifier.offset { IntOffset(
                    (indicatorX - (stretchAnim - 1f) * stepPx / 2f).roundToInt(), 0) }
                .size(width = itemW * stretchAnim, height = 52.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ui.accent.copy(alpha = 0.18f))
                .border(1.dp, ui.accent.copy(alpha = 0.35f),
                    RoundedCornerShape(999.dp)))
            Row {
                tabs.forEachIndexed { i, (id, label) ->
                    val sel = i == selected
                    Column(Modifier.width(itemW).height(52.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() },
                            indication = null) {
                            holder.tab = id
                            if (id == "bank") holder.bankCat = null
                            holder.bump() },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        val prox = 1f - (kotlin.math.abs(indicatorX / stepPx - i)
                            .coerceIn(0f, 1f))
                        val lens = 1f + prox * prox * 0.16f
                        DockIcon(id, if (sel) ui.link else ui.buttonMuted, sel,
                            Modifier.graphicsLayerScale(lens))
                        Text(label, fontSize = 11.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            color = if (sel) ui.link else ui.buttonMuted)
                    }
                }
            }
        }
        AnimatedVisibility(visible = partial, modifier = Modifier.align(Alignment.CenterEnd),
            enter = fadeIn(androidx.compose.animation.core.tween(220)) +
                scaleIn(spring(dampingRatio = 0.70f, stiffness = 420f), initialScale = 0.6f),
            exit = fadeOut(androidx.compose.animation.core.tween(160)) +
                scaleOut(androidx.compose.animation.core.tween(160), targetScale = 0.6f)) {
            Box(Modifier.testTag("dockContinue")) {
                CircleBtn(ui, "▶", 56, hapticsOn(data)) { holder.startDaily() }
            }
        }
    }
    }
}

@Composable
fun Last7(ui: Ui, data: AppData) {
    val days = (6 downTo 0).map { off ->
        val d = todayStr(-off)
        val obj = data.state.getJSONObject("days").optJSONObject(d)
        Triple(d.substring(5), (obj?.optInt("newDone") ?: 0) + (obj?.optInt("reviewDone") ?: 0),
            obj?.optInt("quizTotal") ?: 0)
    }
    val max = maxOf(1, days.maxOf { it.second })
    GlassCard(ui) {
        Text("最近 7 天", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ui.ink)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom) {
            days.forEach { (label, total, _) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (total > 0) Text("$total", fontSize = 11.sp, color = ui.muted)
                    Box(Modifier.width(26.dp)
                        .height(maxOf(4, total * 56 / max).dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (total > 0) ui.accentBrush()
                            else Brush.linearGradient(listOf(ui.divider, ui.divider))))
                    Text(label, fontSize = 10.sp, color = ui.muted,
                        modifier = Modifier.padding(top = 5.dp))
                }
            }
        }
    }
}

@Composable
fun TodayScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val scope = rememberCoroutineScope()
    val counts = data.counts(); val rec = data.dayRec()
    val complete = data.studyComplete()
    val started = rec.optInt("newDone") + rec.optInt("reviewDone") > 0
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val note = checkUpstream(data, false)
            withContext(Dispatchers.Main) { holder.netNote = note; holder.bump() } }
    }
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "今日")
        // 查词入口
        LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp, hapticsOn = hapticsOn(data),
            onClick = { holder.searchFrom = "today"; holder.screen = "search"; holder.bump() }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("查单词", color = ui.buttonMuted, fontSize = 15.sp) }
        }
        Spacer(Modifier.height(10.dp))
        // 三联统计
        GlassCard(ui) {
            Row {
                listOf(
                    Triple(rec.optInt("newDone"), data.targetsNew(), "今日单词"),
                    Triple(rec.optInt("reviewDone"), data.targetsReview(), "今日复习"),
                    Triple(counts[1], counts[0], "已学单词")).forEach { (done, total, label) ->
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$done", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ui.ink)
                            Text(" / $total", fontSize = 14.sp, color = ui.muted) }
                        Text(label, fontSize = 13.sp, color = ui.muted)
                        Spacer(Modifier.height(8.dp))
                        ProgressBar(ui, if (total > 0) done.toFloat() / total else 0f)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("card" to "卡片背词", "listen" to "听音背词", "dictation" to "默写自测")
                .forEach { (id, label) ->
                    Chip(ui, label, data.learnModePref() == id, hapticsOn(data),
                        modifier = Modifier.weight(1f)) {
                        data.prefs.put("cet-learn-mode", id); data.save(); holder.bump() } }
            Chip(ui, "选词测试", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.tab = "quiz"; holder.bump() }
        }
        Text("正在背 ${data.currentBook().name} · 范围：${when (data.scopePref()) {
            "unfamiliar" -> "只背不熟"; "due" -> "只复习到期"; "new" -> "只学新词"; else -> "全部" }}",
            fontSize = 13.sp, color = ui.muted, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
        // v1.37 去白框：开始背词外框卡去掉，按钮直接落光场
        Column(Modifier.fillMaxWidth()) {
            LiquidSurface(ui, Modifier.fillMaxWidth().height(58.dp), radius = 999.dp,
                selected = true, kind = BtnKind.Primary, enabled = !complete, hapticsOn = hapticsOn(data),
                onClick = { holder.startDaily() }) {
                Text(when { complete -> "今日任务已完成"; started -> "继续背词"; else -> "开始背词" },
                    fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (ui.dark) Color.White else Color(0xFF2F6BFF)) }
            Spacer(Modifier.height(12.dp))
            LiquidSurface(ui, Modifier.fillMaxWidth().height(58.dp), radius = 999.dp,
                kind = BtnKind.Secondary, hapticsOn = hapticsOn(data),
                onClick = { holder.tab = "quiz"; holder.bump() }) {
                Text("去刷题", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    color = ui.buttonInk) }
        }
        Spacer(Modifier.height(8.dp))
        ListeningHomeCard(ui, data, holder)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("联网：" + if (holder.netNote.isEmpty()) "在线" else "在线 · ${holder.netNote}" +
                when { holder.articleDate == todayStr() -> " · 短文已拉到"
                    holder.article != null -> " · 短文用的最近一篇"
                    else -> " · 短文未拉到" },
                fontSize = 13.sp, color = ui.muted, modifier = Modifier.weight(1f))
            LiquidSurface(ui, radius = 999.dp,
                hapticsOn = hapticsOn(data), onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val note = checkUpstream(data, true)
                            withContext(Dispatchers.Main) { holder.netNote = note } }
                        loadArticle(data, holder, true); maybeReport(data, holder, true)
                        holder.bump() } }) {
                Text("重新同步", fontSize = 14.sp, color = ui.link,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Badge(ui, "待复习 ${counts[4]} 词", ui.accent)
            Badge(ui, "生疏 ${counts[3]} 词", ui.danger)
            if (rec.optInt("quizTotal") > 0)
                Badge(ui, "今日刷题 ${rec.optInt("quizTotal")} 题 · 对 ${rec.optInt("quizCorrect")}", ui.green)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(ui, "复习列表", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.screen = "reviewList"; holder.bump() }
            Chip(ui, "收藏", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.wordbookTab = "favorite"; holder.screen = "wordbook"; holder.bump() }
            Chip(ui, "错题本", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.wordbookTab = "wrong"; holder.screen = "wordbook"; holder.bump() }
            Chip(ui, "数据看板", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.screen = "stats"; holder.bump() }
        }
        if (counts[3] > 0) {
            SectionTitle(ui, "生疏词 · ${counts[3]} 个", hapticsOn = hapticsOn(data))
            GlassCard(ui) {
                GhostBtn(ui, "复习生疏词", Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data),
                    color = ui.danger) { holder.startUnfamiliar() }
            }
        }
        SectionTitle(ui, "学习量", hapticsOn = hapticsOn(data))
        Last7(ui, data)
        ArticleSection(ui, data, holder)
        Spacer(Modifier.height(120.dp))
    }
}

@Composable
fun BankScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "词库")
        BANKS.forEach { bank ->
            val words = data.repo.banksWords[bank.wordsKey] ?: emptyList()
            val rows = data.progRows(bank.progKey)
            val learned = words.count { rows.optJSONObject(it.word)?.optBoolean("seen") == true }
            val current = data.currentBank().id == bank.id
            LiquidSurface(ui, Modifier.fillMaxWidth().padding(bottom = 14.dp), radius = 32.dp, capsule = false,
                hapticsOn = hapticsOn(data), onClick = {
                    holder.bankCat = bank; holder.bankQuery = ""; holder.bankFilter = "全部"
                    holder.bankShown = 200; holder.screen = "bankList"; holder.bump() }) {
                Column(Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(bank.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk)
                        if (current) Badge(ui, "正在背", ui.accent)
                    }
                    Text("${words.size} 词 · 已学 $learned 词", fontSize = 14.sp, color = ui.buttonMuted,
                        modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(14.dp))
                    LiquidSurface(ui, Modifier.fillMaxWidth().height(48.dp), radius = 999.dp,
                        selected = !current, enabled = !current,
                        hapticsOn = hapticsOn(data), onClick = {
                            data.state.put("bankId", bank.id).put("level", bank.level)
                            holder.session = null; holder.quiz = null; data.save()
                            holder.showToast("已切换到${bank.name}") }) {
                        Text(if (current) "正在背这个词库" else "背这个词库",
                            fontWeight = FontWeight.Bold,
                            color = if (current) ui.buttonMuted else ui.link) }
                }
            }
        }
        LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 32.dp, capsule = false, hapticsOn = hapticsOn(data),
            onClick = { holder.searchFrom = "bank"; holder.screen = "search"; holder.bump() }) {
            Column(Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("英汉词典", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk)
                Text("$DICT_WORD_COUNT 词", fontSize = 14.sp, color = ui.buttonMuted,
                    modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                Text("查单词", fontWeight = FontWeight.Bold, color = ui.link)
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}

@Composable
fun BankListScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val bank = holder.bankBook ?: holder.bankCat?.let { bookById(it.id) } ?: return
    val words = data.bookWords(bank)
    val rows = data.progRows(if (bank.kind == "custom") "custom"
        else bankById(bank.sourceBankId)!!.progKey)
    fun status(w: WordEntry): String {
        val p = rows.optJSONObject(w.word)
        return when {
            p?.optBoolean("unfamiliar") == true -> "生疏"
            p == null || !p.optBoolean("seen") -> "未学"
            p.optInt("stage") >= 6 -> "已掌握"
            else -> "学习中" } }
    val q = holder.bankQuery.trim().lowercase()
    val filtered = words.filter { w ->
        (holder.bankFilter == "全部" || status(w) == holder.bankFilter) &&
        (q.isEmpty() || w.word.lowercase().contains(q) || w.meaning.contains(holder.bankQuery.trim())) }
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, bank.name) {
            holder.screen = "main"; holder.tab = "bank"; holder.bump() }
        Text("共 ${words.size} 词\n${bank.sourceNote}", color = ui.muted, fontSize = 14.sp)
        Spacer(Modifier.height(14.dp))
        val current = data.currentBook().id == bank.id
        PrimaryBtn(ui, if (current) "正在背这本词书" else "设为正在背的词书",
            Modifier.fillMaxWidth(), enabled = !current, hapticsOn = hapticsOn(data)) {
            data.setBook(bank)
            holder.session = null; holder.quiz = null
            holder.showToast("已切换到${bank.name}") }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.buttonGlass(ui, 999.dp).focusGlow(ui).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("搜索  ", color = ui.buttonMuted, fontSize = 13.sp)
            Box(Modifier.weight(1f)) {
                if (holder.bankQuery.isEmpty()) Text("搜索…", color = ui.buttonMuted)
                BasicTextField(holder.bankQuery, { holder.bankQuery = it; holder.bankShown = 200; holder.bump() },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = ui.buttonInk, fontSize = 16.sp),
                    modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("全部", "未学", "学习中", "已掌握", "生疏").forEach { f ->
                Chip(ui, f, holder.bankFilter == f, hapticsOn(data), modifier = Modifier.weight(1f)) {
                    holder.bankFilter = f; holder.bankShown = 200; holder.bump() } }
        }
        Text("${filtered.size} 个词", fontSize = 13.sp, color = ui.muted,
            modifier = Modifier.padding(vertical = 12.dp))
        GlassCard(ui) {
            filtered.take(holder.bankShown).forEachIndexed { i, w ->
                if (i > 0) { Spacer(Modifier.height(3.dp)); DividerLine(ui); Spacer(Modifier.height(3.dp)) }
                LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp,
                    hapticsOn = hapticsOn(data), onClick = {
                        holder.detailStack.add(w to "full|${if (bank.kind == "custom") "custom" else bankById(bank.sourceBankId)!!.progKey}"); holder.bump() }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                      Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(w.word, fontFamily = PrintFont, fontSize = 17.sp,
                                fontWeight = FontWeight.Bold, color = ui.buttonInk)
                            val st = status(w)
                            Badge(ui, if (st == "学习中")
                                "学习中 · ${rows.optJSONObject(w.word)?.optInt("stage")}/6" else st,
                                when (st) { "生疏" -> ui.danger; "已掌握" -> ui.green
                                    "学习中" -> ui.accent; else -> ui.muted })
                            if (w.cet6Addition) Badge(ui, "六级新增词", ui.accent)
                            ExamBadges(ui, data, w.word)
                        }
                        if (w.phonetic.isNotEmpty())
                            Text(w.phonetic, fontSize = 12.sp, color = ui.buttonMuted)
                        Text(shortMeaning(data, w), fontSize = 13.sp, color = ui.buttonMuted, maxLines = 1)
                      }
                      WordStarBtn(ui, data, holder, w.word) }
                }
            }
        }
        if (filtered.size > holder.bankShown) {
            Spacer(Modifier.height(14.dp))
            GhostBtn(ui, "显示更多（已显示 ${holder.bankShown} / ${filtered.size}）",
                Modifier.fillMaxWidth(), hapticsOn = hapticsOn(data)) {
                holder.bankShown += 200; holder.bump() }
        }
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
fun MeScreen(ui: Ui, data: AppData, holder: Holder) {
    val versionTick = holder.version // 订阅 bump，防 AnimatedContent 跳过重组
    val counts = data.counts(); val rec = data.dayRec()
    val streak = data.streak(); val lv = flameLevel(streak)
    val weekTotal = (0..6).sumOf { off ->
        val o = data.state.getJSONObject("days").optJSONObject(todayStr(-off))
        (o?.optInt("newDone") ?: 0) + (o?.optInt("reviewDone") ?: 0) }
    Column(Modifier.fillMaxSize().padding(bottom = 104.dp).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("我的", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = ui.ink,
                modifier = Modifier.weight(1f).padding(top = 10.dp))
            LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data), onClick = {
                holder.screen = "flameLevels"; holder.bump() }) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    FlameGraphic(lv, 26, streak, ui.dark)
                    Text("Lv.$lv " + if (lv > 0) FLAME_LEVELS[lv - 1].second else "尚未点燃",
                        fontSize = 14.sp, color = ui.buttonInk) } }
        }
        Text("${data.currentBook().short} · ${counts[0]} 词",
            color = ui.muted, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        GlassCard(ui) {
            val cells = listOf(
                Triple("$streak 天", "连续打卡", ""),
                Triple("${counts[1]}/${counts[0]}", "已学单词", ""),
                Triple("${counts[2]} 词", "已掌握", ""),
                Triple("${counts[3]} 词", "生疏", ""),
                Triple("$weekTotal 次", "最近 7 天", ""),
                Triple(if (rec.optInt("quizTotal") > 0)
                    "${rec.optInt("quizCorrect")}/${rec.optInt("quizTotal")}" else "还没刷",
                    "今日刷题", ""))
            cells.chunked(3).forEach { row ->
                Row(Modifier.padding(vertical = 8.dp)) {
                    row.forEach { (num, label, note) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(num, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = ui.accent)
                            Text(label, fontSize = 13.sp, color = ui.ink)
                            if (note.isNotEmpty()) Text(note, fontSize = 10.sp, color = ui.muted,
                                textAlign = TextAlign.Center)
                        } }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Last7(ui, data)
        SectionTitle(ui, "目标", hapticsOn = hapticsOn(data))
        TargetCard(ui, data, holder)
        SyncSection(ui, data, holder)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(ui, "数据看板", false, hapticsOn(data), modifier = Modifier.weight(1f)) { holder.screen = "stats"; holder.bump() }
            Chip(ui, "错题本", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.wordbookTab = "wrong"; holder.screen = "wordbook"; holder.bump() }
            Chip(ui, "收藏", false, hapticsOn(data), modifier = Modifier.weight(1f)) {
                holder.wordbookTab = "favorite"; holder.screen = "wordbook"; holder.bump() }
        }
        Spacer(Modifier.height(16.dp))
        LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp, hapticsOn = hapticsOn(data),
            onClick = { holder.screen = "settings"; holder.bump() }) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("设置", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ui.buttonInk)
                    val palette = PALETTES.firstOrNull {
                        it.id == data.prefs.optString("cet-palette") } ?: PALETTES[0]
                    Text("${palette.name} · 震动${if (hapticsOn(data)) "开" else "关"}",
                        fontSize = 13.sp, color = ui.buttonMuted) }
                Text("›", fontSize = 22.sp, color = ui.buttonMuted)
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}

fun Modifier.graphicsLayerScale(scale: Float): Modifier =
    this.graphicsLayer { scaleX = scale; scaleY = scale }
