package com.waitingforrain.cetvocab

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

val PrintFont = FontFamily.Serif // 单词印刷体

data class Ui(val palette: Palette, val dark: Boolean) {
    val bg = if (dark) Color(0xFF0A0A0E) else Color(palette.bgLight)
    val ink = if (dark) Color(0xFFF5F5F7) else Color(0xFF111114)
    val muted = if (dark) Color(0xFFB4B4BE) else Color(0xFF5F5F68) // v1.38 深色对比达标不发灰
    val accent = Color(if (dark) palette.accentDark else palette.accentLight)
    val link = if (dark) Color(0xFF8AB4FF) else Color(0xFF3A6FE0) // 柔和低饱和
    val card = if (dark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.72f)
    val cardSolid = if (dark) Color(0xFF1C1C22) else Color.White
    val glassEdge = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
    val divider = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val danger = Color(0xFFD9534F)
    val green = Color(0xFF3FAE5A)
    fun glassBrush(): Brush = Brush.linearGradient(listOf(
        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.88f),
        if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f)))
    fun accentBrush(): Brush {
        val stops = palette.stops.map { Color(it) }
        return if (palette.id == "wujie") Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF2F6BFF)))
        else Brush.linearGradient(stops)
    }
    // v1.36 用户定：所有按键背景统一白色磨砂微微透明（深色下亦然），
    // 按键内文字改深色保证可读；页面/卡片背景保持原样不变。
    val buttonInk = Color(0xFF17171C)
    val buttonMuted = Color(0xFF5A5A63)
    val buttonEdge = Color.Black.copy(alpha = 0.08f)
    // v1.37：恢复原生改写前 WebView 版真玻璃（linear-gradient(160deg,
    // glass-1 白 .72, glass-2 主题色 tint .30) + inset 镜面顶边 + 折射底边 +
    // 斜向反光 + 内发光），白磨砂微微透明保留但降低不透明度让光场透过，
    // 不再是 flat 白面。深色保持白磨砂可读（用户 v1.36 定）但同样分层。
    fun buttonBrush(selected: Boolean = false): Brush {
        val tint = Color(palette.stops[2])
        return if (dark) Brush.linearGradient(listOf(
            Color.White.copy(alpha = if (selected) 0.88f else 0.78f),
            tint.copy(alpha = if (selected) 0.52f else 0.40f),
            Color.White.copy(alpha = if (selected) 0.70f else 0.58f)))
        else Brush.linearGradient(listOf(
            Color.White.copy(alpha = if (selected) 0.80f else 0.66f),
            tint.copy(alpha = if (selected) 0.34f else 0.24f),
            Color.White.copy(alpha = if (selected) 0.58f else 0.42f)))
    }
}

// 真玻璃面：半透明分层 + 镜面顶边 + 斜向反光带 + 折射底边 + 内发光描边 +
// 柔和外阴影，边界与厚度一眼可读（对照旧版 v1.32/v1.33 截图标准）。
fun Modifier.trueGlass(ui: Ui, radius: Dp = 999.dp, selected: Boolean = false,
                       press: Float = 0f): Modifier = this
    .shadow((5f - 2f * press).dp, RoundedCornerShape(radius), clip = false,
        ambientColor = ui.accent.copy(alpha = 0.16f),
        spotColor = ui.accent.copy(alpha = 0.16f))
    .clip(RoundedCornerShape(radius))
    .background(ui.buttonBrush(selected))
    .drawWithContent {
        val r = radius.toPx().coerceAtMost(size.minDimension / 2f)
        // 斜向反光带（左上→右下）
        drawRect(Brush.linearGradient(
            0.18f to Color.Transparent,
            0.38f to Color.White.copy(alpha = 0.34f + 0.10f * press),
            0.52f to Color.White.copy(alpha = 0.06f),
            0.72f to Color.Transparent,
            start = Offset(0f, 0f), end = Offset(size.width, size.height)))
        // 镜面顶边高光（inset 0 1px 0 glass-hi 的原生等效，带渐隐）
        drawRect(Brush.verticalGradient(listOf(
            Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.28f),
            Color.Transparent),
            startY = 0f, endY = size.height * 0.42f))
        drawContent()
        // 折射底边：底部主题色微光回折
        drawRect(Brush.verticalGradient(listOf(
            Color.Transparent, ui.accent.copy(alpha = 0.10f + 0.06f * press)),
            startY = size.height * 0.62f, endY = size.height))
        // 内发光描边 + 外轮廓（厚度感）
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.35f),
                ui.accent.copy(alpha = 0.28f))),
            cornerRadius = CornerRadius(r, r), style = Stroke(1.2f))
        drawRoundRect(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset(1.5f, 1.5f),
            size = Size(size.width - 3f, size.height - 3f),
            cornerRadius = CornerRadius(r, r), style = Stroke(1f))
    }

fun Modifier.buttonGlass(ui: Ui, radius: Dp = 999.dp): Modifier =
    this.trueGlass(ui, radius)

// v1.37 用户定：所有白框去掉。卡片容器不再有白面/阴影/描边，
// 内容直接落在背景光场上，层级靠留白与字重。
fun Modifier.glass(ui: Ui, radius: Dp = 26.dp): Modifier = this

// 按键反馈：本体液态形变（朝手指拉伸、远端锚定、形变不出轮廓）、
// 按下压暗+触点光、松手弹性落定；长拖出界不触发。
@Composable
fun LiquidSurface(
    ui: Ui,
    modifier: Modifier = Modifier,
    radius: Dp = 999.dp,
    bg: Brush? = null,
    bgColor: Color? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    hapticsOn: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    // v1.35 修复：点击判定改走标准 clickable（与滚动/祖先 clickable 正确仲裁，
    // 子按钮优先、滚动可取消点击）；形变只在 Initial pass 观察触点、不消费事件。
    // 旧实现 awaitFirstDown(requireUnconsumed=true) 被祖先 clickable（弹窗卡片/
    // 背词提示卡）先消费 down 后永远等不到点击，弹窗按钮点不动、整页被弹窗挡死。
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var drag by remember { mutableStateOf(Offset.Zero) }
    var velocity by remember { mutableStateOf(Offset.Zero) }
    var sizePx by remember { mutableStateOf(Offset(1f, 1f)) }
    // ColorOS 17 柔性反馈（公开拆解+视频反推，非官方参数）：按下零延迟快响应，
    // 松手快速回弹带轻微过冲；形变绑触点轨迹与速度/惯性，慢拖有阻力、快甩更活。
    val press by animateFloatAsState(if (pressed) 1f else 0f,
        if (pressed) spring(dampingRatio = 0.86f, stiffness = 950f)
        else spring(dampingRatio = 0.62f, stiffness = 520f), label = "press")
    val dragAnim by animateOffsetAsState(if (pressed) drag else Offset.Zero,
        if (pressed) spring(dampingRatio = 0.92f, stiffness = 1600f)
        else spring(dampingRatio = 0.60f, stiffness = 480f), label = "drag")
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed && enabled && hapticsOn)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!pressed) { drag = Offset.Zero; velocity = Offset.Zero }
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                // 形变量随位移连续饱和，速度只做小幅增益；远端锚定、形变不出轮廓
                val vx = (velocity.x / 2600f).coerceIn(-0.35f, 0.35f)
                val vy = (velocity.y / 2600f).coerceIn(-0.35f, 0.35f)
                val nx = ((dragAnim.x / sizePx.x) + vx * 0.35f).coerceIn(-0.65f, 0.65f)
                val ny = ((dragAnim.y / sizePx.y) + vy * 0.35f).coerceIn(-0.65f, 0.65f)
                scaleX = 1f - 0.020f * press + abs(nx) * 0.055f * press
                scaleY = 1f - 0.028f * press + abs(ny) * 0.045f * press
                translationX = nx * 7f * press
                translationY = ny * 5f * press
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    0.5f - nx * 0.38f, 0.5f - ny * 0.38f)
                alpha = if (enabled) 1f else 0.45f
            }
            // 真玻璃面（镜面顶边/斜反光/折射底边/内发光）；语义色只作薄 tint
            .trueGlass(ui, radius, selected, press)
            .then(if (bgColor != null && bgColor != Color.Transparent)
                      Modifier.background(bgColor.copy(alpha = minOf(bgColor.alpha, 0.30f)))
                  else Modifier)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    var lastPos: Offset? = null; var lastTime = 0L
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull() ?: continue
                        val sp = Offset(size.width.toFloat(), size.height.toFloat())
                        if (sp != sizePx) sizePx = sp
                        if (ch.pressed) {
                            val now = ch.uptimeMillis
                            val lp = lastPos
                            if (lp != null && now > lastTime) {
                                val inst = (ch.position - lp) * (1000f / (now - lastTime))
                                // 速度平滑：跟手但不抖，形变绑轨迹加速度/惯性
                                velocity = velocity * 0.55f + inst * 0.45f
                            }
                            lastPos = ch.position; lastTime = now
                            val d = ch.position - Offset(size.width / 2f, size.height / 2f)
                            if (d != drag) drag = d
                        } else { lastPos = null; lastTime = 0L }
                    }
                }
            }
            .clickable(interactionSource = interaction, indication = null,
                enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // 凝光视效近似：底部弧光常驻微光 + 按下触点光扩散/涟漪 + 轻压暗
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            Color.Transparent, Color.Transparent,
            ui.accent.copy(alpha = 0.05f + 0.05f * press)))))
        if (press > 0.01f) {
            val center = Offset(sizePx.x / 2f + dragAnim.x, sizePx.y / 2f + dragAnim.y)
            Box(Modifier.matchParentSize().background(Brush.radialGradient(
                listOf(ui.accent.copy(alpha = 0.14f * press),
                       Color.White.copy(alpha = 0.10f * press), Color.Transparent),
                center = center, radius = maxOf(sizePx.x, sizePx.y) * (0.30f + 0.55f * press)))) // 柔光水波纹扩散
            Box(Modifier.matchParentSize()
                .background(Color.Black.copy(alpha = 0.04f * press)))
        }
        content()
    }
}

@Composable
fun Badge(ui: Ui, text: String, color: Color = ui.accent, filled: Boolean = false) {
    Box(Modifier.clip(RoundedCornerShape(999.dp))
        .background(if (filled) color else color.copy(alpha = 0.13f))
        .padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            color = if (filled) Color.White else color)
    }
}
fun freqColor(freq: Int): Color = when {
    freq >= 200 -> Color(0xFFC0392B); freq >= 40 -> Color(0xFFE57373); else -> Color(0xFF8A8A93) }

@Composable
fun ExamBadges(ui: Ui, data: AppData, word: String) {
    val w = word.lowercase(); val freq = data.repo.freq[w] ?: 0
    val level = data.repo.wordLevel[w]
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
        if (level != null) Badge(ui, (if (level == "cet4") "四级" else "六级") +
            if (freq >= 40) "高频" else "词", ui.accent)
        if (freq > 0) Badge(ui, "考频 $freq", freqColor(freq), filled = freq >= 200)
    }
}
