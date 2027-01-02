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

// 冲突标注：新规范要求系统无衬线，用户此前明确定的「单词英文印刷体」保留，
// 仅用于英文单词本体；其余界面文字均为系统无衬线（默认字体）。
val PrintFont = FontFamily.Serif
object AnimState { var on = true } // 设置「动画」总开关，AppRoot 同步

// v1.39 按钮专项（ColorOS 17 流体，CSS 规范原生等效映射）：
// border-radius 50% 胶囊 / backdrop blur 16px + rgba(255,255,255,0.65) 半透磨砂 /
// box-shadow 0 4px 14px rgba(0,0,0,0.08) 单层软阴影 / 极淡径向凝光 /
// active scale(0.96) 松开弹性回弹约 250ms + 淡波纹。原生无真 backdrop blur，
// 以半透明分层 + 背景光场 + 斜向反光近似（参数按数值对齐，差距见交付说明）。
enum class BtnKind { Primary, Secondary }
object BtnSpec {
    const val CORNER_FRACTION = 0.5f          // 圆角 = 短边一半（胶囊/正圆）
    const val BLUR_DP = 16f                   // backdrop blur 16px 的近似量级
    const val BASE_ALPHA_PRIMARY = 0.65f      // rgba(255,255,255,0.65)
    const val BASE_ALPHA_SECONDARY = 0.45f    // 次要/标签/切换更薄更淡
    const val BASE_ALPHA_PRIMARY_DARK = 0.18f // 深色半透深玻璃（白光层量级）
    const val BASE_ALPHA_SECONDARY_DARK = 0.11f
    const val SHADOW_OFFSET_DP = 4f           // 0 4px 14px
    const val SHADOW_BLUR_DP = 14f
    const val SHADOW_ALPHA = 0.08f            // rgba(0,0,0,0.08)，单层
    const val SHADOW_ALPHA_DARK = 0.04f       // 深色降低阴影强度
    const val SHADOW_LAYERS = 1
    const val PRESS_SCALE = 0.96f             // active scale(0.96)
    const val RELEASE_MS = 250                // 松开弹性回弹量级
    fun baseAlpha(kind: BtnKind, dark: Boolean, selected: Boolean): Float {
        val base = when {
            kind == BtnKind.Primary && dark -> BASE_ALPHA_PRIMARY_DARK
            kind == BtnKind.Primary -> BASE_ALPHA_PRIMARY
            dark -> BASE_ALPHA_SECONDARY_DARK
            else -> BASE_ALPHA_SECONDARY
        }
        return if (selected) minOf(base + 0.10f, 0.80f) else base
    }
    fun shadowAlpha(dark: Boolean) = if (dark) SHADOW_ALPHA_DARK else SHADOW_ALPHA
}

data class Ui(val palette: Palette, val dark: Boolean) {
    val bg = if (dark) Color(0xFF171A1F) else Color(palette.bgLight) // 深色非纯黑深灰
    val ink = if (dark) Color(0xFFEDEEF0) else Color(0xFF23272E)
    val muted = if (dark) Color(0xFFB4B4BE) else Color(0xFF5F5F68) // v1.38 深色对比达标不发灰
    val accent = Color(if (dark) palette.accentDark else palette.accentLight)
    val link = if (dark) Color(0xFF9DBBD6) else Color(0xFF4E7296) // 柔和静谧蓝
    val card = if (dark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.72f)
    val cardSolid = if (dark) Color(0xFF1C1C22) else Color.White
    val glassEdge = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
    val divider = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val danger = Color(0xFFC46A5E) // 莫兰迪浅橙红，状态标记不刺眼
    val green = Color(0xFF7FA98C) // 莫兰迪浅绿
    val orange = Color(0xFFD9A066) // 莫兰迪浅橙
    fun glassBrush(): Brush = Brush.linearGradient(listOf(
        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.88f),
        if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f)))
    fun accentBrush(): Brush {
        val stops = palette.stops.map { Color(it) }
        return if (palette.id == "wujie") Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF2F6BFF)))
        else Brush.linearGradient(stops)
    }
    // v1.41 用户真机判定深色白磨砂大块廉价：深色改半透深玻璃+白字高对比，
    // 浅色保留白色磨砂微微透明+深字。两套材质同一语言、明暗互换。
    val buttonInk = if (dark) Color(0xFFF7F7FA) else Color(0xFF17171C)
    val buttonMuted = if (dark) Color(0xFFC9C9D4) else Color(0xFF5A5A63)
    val buttonEdge = if (dark) Color.White.copy(alpha = 0.20f)
                     else Color.Black.copy(alpha = 0.08f)
    // v1.37：恢复原生改写前 WebView 版真玻璃（linear-gradient(160deg,
    // glass-1 白 .72, glass-2 主题色 tint .30) + inset 镜面顶边 + 折射底边 +
    // 斜向反光 + 内发光），白磨砂微微透明保留但降低不透明度让光场透过，
    // 不再是 flat 白面。深色保持白磨砂可读（用户 v1.36 定）但同样分层。
    // frosted（v1.47 用户定）：悬浮在正文上的按钮改磨砂半透明，能透出后面文字、
    // 按钮字仍清晰；原生无真 backdrop blur，以更低 alpha 分层近似。
    fun buttonBrush(selected: Boolean = false, kind: BtnKind = BtnKind.Secondary,
                    frosted: Boolean = false): Brush {
        // v1.42 预览高级化：去掉发脏的主题色大面积 tint（旧版深色发灰发棕的根源），
        // 改干净分层——深色深蓝灰半透玻璃、浅色白磨砂；主按钮只带一层淡蓝凝光，
        // 次按钮中性薄透。高级感来自克制：薄、透、边缘一道凝光，无大块渐变。
        val base = BtnSpec.baseAlpha(kind, dark, selected)
        val primary = kind == BtnKind.Primary
        return if (dark) {
            val a = if (frosted) 0.46f else if (primary) 0.78f else 0.58f
            Brush.verticalGradient(listOf(
                Color(0xFF2B3040).copy(alpha = a),
                Color(0xFF1B1E29).copy(alpha = a + 0.04f),
                Color(0xFF12141C).copy(alpha = a + 0.08f)))
        } else if (frosted) {
            Brush.verticalGradient(listOf(
                Color(0xFFF2F6FA).copy(alpha = 0.52f),
                Color(0xFFE3ECF4).copy(alpha = 0.44f),
                Color(0xFFF4F6FB).copy(alpha = 0.40f)))
        } else {
            Brush.verticalGradient(listOf(
                (if (primary) Color(0xFFF2F6FA) else Color.White).copy(alpha = minOf(base + 0.14f, 0.86f)),
                (if (primary) Color(0xFFE3ECF4) else Color.White).copy(alpha = base),
                Color(0xFFF4F6FB).copy(alpha = base * 0.92f))) // 主按钮悬浮柔和静谧蓝渐变
        }
    }
    // 主按钮淡蓝凝光层（叠在玻璃面上，极淡，不抢文字）
    fun primaryGlow(): Brush = Brush.verticalGradient(listOf(
        Color(0xFF5B8CFF).copy(alpha = if (dark) 0.20f else 0.14f),
        Color(0xFF5B8CFF).copy(alpha = if (dark) 0.07f else 0.05f),
        Color.Transparent))
}

// 真玻璃面：半透明分层 + 镜面顶边 + 斜向反光带 + 折射底边 + 内发光描边 +
// 柔和外阴影，边界与厚度一眼可读（对照旧版 v1.32/v1.33 截图标准）。
fun Modifier.trueGlass(ui: Ui, radius: Dp = 999.dp, selected: Boolean = false,
                       press: Float = 0f, kind: BtnKind = BtnKind.Secondary,
                       capsule: Boolean = true, frosted: Boolean = false): Modifier {
    // 胶囊：圆角=短边 50%（RoundedCornerShape percent 以短边计）；大内容卡 capsule=false 用大圆角
    val shape = if (capsule) RoundedCornerShape(percent = 50) else RoundedCornerShape(radius)
    val shadowA = BtnSpec.shadowAlpha(ui.dark) *
        (if (kind == BtnKind.Primary) 1f else 0.65f) * (1f - 0.35f * press)
    return this
        // 单层柔和漫射软阴影（0 4px 14px rgba(0,0,0,0.08) 近似：elevation 6dp 量级），
        // 无硬黑边、无多重阴影；深色自动降强度。Compose 阴影偏移不可逐像素指定，为近似。
        .shadow(6.dp, shape, clip = false,
            ambientColor = Color.Black.copy(alpha = shadowA),
            spotColor = Color.Black.copy(alpha = shadowA))
        .clip(shape)
        .background(ui.buttonBrush(selected, kind, frosted))
        .then(if (kind == BtnKind.Primary) Modifier.background(ui.primaryGlow()) else Modifier)
        .drawWithContent {
            val r = if (capsule) size.minDimension / 2f
                    else radius.toPx().coerceAtMost(size.minDimension / 2f)
            val hi = (if (kind == BtnKind.Primary) 1f else 0.55f) *
                (if (ui.dark) 0.55f else 1f) // 次要无强高光；深色凝光克制不发灰
            // 极淡径向凝光（左上）+ 斜向反光带，克制不刺眼
            drawRect(Brush.radialGradient(listOf(
                Color.White.copy(alpha = (0.10f + 0.05f * press) * hi), Color.Transparent),
                center = Offset(size.width * 0.28f, size.height * 0.18f),
                radius = maxOf(size.width, size.height) * 0.75f))
            drawRect(Brush.linearGradient(
                0.22f to Color.Transparent,
                0.42f to Color.White.copy(alpha = (0.08f + 0.04f * press) * hi),
                0.60f to Color.Transparent,
                start = Offset(0f, 0f), end = Offset(size.width, size.height)))
            // 边缘极淡凝光高光：顶部镜面边渐隐
            drawRect(Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.34f * hi), Color.White.copy(alpha = 0.08f * hi),
                Color.Transparent),
                startY = 0f, endY = size.height * 0.40f))
            drawContent()
            // 底部折射微光（极淡）
            drawRect(Brush.verticalGradient(listOf(
                Color.Transparent, ui.accent.copy(alpha = (0.05f + 0.03f * press) * hi)),
                startY = size.height * 0.66f, endY = size.height))
            // 内发光描边：极淡凝光轮廓，不刺眼
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.42f * hi),
                    Color.White.copy(alpha = 0.13f * hi),
                    ui.accent.copy(alpha = 0.10f * hi))),
                cornerRadius = CornerRadius(r, r), style = Stroke(1.1f))
        }
}

fun Modifier.buttonGlass(ui: Ui, radius: Dp = 999.dp,
                         kind: BtnKind = BtnKind.Secondary): Modifier =
    this.trueGlass(ui, radius, kind = kind, capsule = radius >= 999.dp)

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
    kind: BtnKind = BtnKind.Secondary,
    capsule: Boolean = true,
    enabled: Boolean = true,
    hapticsOn: Boolean = true,
    frosted: Boolean = false,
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
    val press by animateFloatAsState(if (pressed && AnimState.on) 1f else 0f,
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
                // active scale(0.96) 轻微挤压 + 本体液态拉伸（不出轮廓、远端锚定）
                val squeeze = 1f - (1f - BtnSpec.PRESS_SCALE) * press
                scaleX = squeeze + abs(nx) * 0.045f * press
                scaleY = squeeze + abs(ny) * 0.038f * press
                translationX = nx * 7f * press
                translationY = ny * 5f * press + 2f * press // 按压下沉
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    0.5f - nx * 0.38f, 0.5f - ny * 0.38f)
                alpha = if (!enabled) 0.45f else 1f - 0.06f * press // 按压轻微虚化近似
            }
            // 真玻璃面（镜面顶边/斜反光/折射底边/内发光）；语义色只作薄 tint
            .trueGlass(ui, radius, selected, press, kind, capsule, frosted)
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
                .background(Color.Black.copy(alpha = 0.03f * press)))
            // 点击瞬间一圈极淡水波纹高光，自触点扩散
            Box(Modifier.matchParentSize().drawWithContent {
                drawContent()
                val c = Offset(size.width / 2f + dragAnim.x, size.height / 2f + dragAnim.y)
                drawCircle(color = Color.White.copy(alpha = 0.16f * press),
                    radius = size.maxDimension * (0.16f + 0.42f * press),
                    center = c, style = Stroke(1.4f))
            })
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
    freq >= 200 -> Color(0xFFB45F52); freq >= 40 -> Color(0xFFC98A6B); else -> Color(0xFF8A9299) }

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
