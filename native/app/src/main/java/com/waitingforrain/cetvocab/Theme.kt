package com.waitingforrain.cetvocab

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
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
    val muted = if (dark) Color(0xFF9A9AA3) else Color(0xFF6E6E76)
    val accent = Color(if (dark) palette.accentDark else palette.accentLight)
    val link = if (dark) Color(0xFF6EA8FF) else Color(0xFF2F6BFF)
    val card = if (dark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.72f)
    val cardSolid = if (dark) Color(0xFF1C1C22) else Color.White
    val glassEdge = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
    val divider = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
    val danger = Color(0xFFE5484D)
    val green = Color(0xFF30C453)
    fun glassBrush(): Brush = Brush.linearGradient(listOf(
        if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.88f),
        if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f)))
    fun accentBrush(): Brush {
        val stops = palette.stops.map { Color(it) }
        return if (palette.id == "wujie") Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF2F6BFF)))
        else Brush.linearGradient(stops)
    }
}

fun Modifier.glass(ui: Ui, radius: Dp = 26.dp): Modifier = this
    .shadow(if (ui.dark) 2.dp else 6.dp, RoundedCornerShape(radius), clip = false)
    .clip(RoundedCornerShape(radius))
    .background(ui.glassBrush())
    .border(1.dp, ui.glassEdge, RoundedCornerShape(radius))

// 按键反馈：本体液态形变（朝手指拉伸、远端锚定、形变不出轮廓）、
// 按下压暗+触点光、松手弹性落定；长拖出界不触发。
@Composable
fun LiquidSurface(
    ui: Ui,
    modifier: Modifier = Modifier,
    radius: Dp = 999.dp,
    bg: Brush? = null,
    bgColor: Color? = null,
    enabled: Boolean = true,
    hapticsOn: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var sizePx by remember { mutableStateOf(Offset(1f, 1f)) }
    val press by animateFloatAsState(if (pressed) 1f else 0f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "press")
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .graphicsLayer {
                val nx = (drag.x / sizePx.x).coerceIn(-0.6f, 0.6f)
                val ny = (drag.y / sizePx.y).coerceIn(-0.6f, 0.6f)
                scaleX = 1f - 0.035f * press + abs(nx) * 0.10f * press
                scaleY = 1f - 0.045f * press + abs(ny) * 0.08f * press
                translationX = nx * 10f * press
                translationY = ny * 8f * press
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    0.5f - nx * 0.35f, 0.5f - ny * 0.35f)
                alpha = if (enabled) 1f else 0.45f
            }
            .shadow(4.dp, RoundedCornerShape(radius), clip = false)
            .clip(RoundedCornerShape(radius))
            .then(if (bg != null) Modifier.background(bg)
                  else if (bgColor != null) Modifier.background(bgColor)
                  else Modifier.background(ui.glassBrush()))
            .border(1.dp, ui.glassEdge, RoundedCornerShape(radius))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown()
                        sizePx = Offset(size.width.toFloat(), size.height.toFloat())
                        pressed = true
                        drag = down.position - Offset(size.width / 2f, size.height / 2f)
                        if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var up = false; var cancelled = false
                        while (!up && !cancelled) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null) { cancelled = true; break }
                            if (!ch.pressed) { up = true
                                drag = ch.position - Offset(size.width / 2f, size.height / 2f)
                            } else {
                                drag = ch.position - Offset(size.width / 2f, size.height / 2f)
                                if (ch.positionChange() != Offset.Zero) ch.consume()
                            }
                        }
                        val inside = abs(drag.x) <= size.width / 2f + with(density) { 24.dp.toPx() } &&
                            abs(drag.y) <= size.height / 2f + with(density) { 24.dp.toPx() }
                        pressed = false; drag = Offset.Zero
                        if (up && inside) onClick()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 按下压暗层 + 触点光
        if (press > 0.01f) Box(Modifier.matchParentSize()
            .background(Color.Black.copy(alpha = 0.10f * press)))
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
