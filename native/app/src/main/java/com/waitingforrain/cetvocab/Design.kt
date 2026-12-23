package com.waitingforrain.cetvocab

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// v1.38 ColorOS 17 设计令牌：全 app 一套语言。
// 理念：自然鲜活、轻量化、以人为本；自然流体、真实物理感但克制。
// 参数为公开拆解+视频反推逼近，非官方参数。
object Cos {
    // 圆角：大卡/弹窗大圆角，控件跟随比例，胶囊全圆
    val RadiusSheet = 30.dp
    val RadiusCard = 26.dp
    val RadiusControl = 20.dp
    val RadiusInner = 16.dp
    val RadiusPill = 999.dp
    // 间距：留白透气，靠间距分层少用分割线
    val PagePad = 20.dp
    val SectionGap = 22.dp
    val ItemGap = 12.dp
    // 动效时长统一节奏：按下即时、切换顺滑、弹窗从容
    const val DurPress = 120
    const val DurFade = 220
    const val DurPage = 340
    const val DurSheet = 380
    const val DurToast = 300
    // 缓动：先慢、中间顺滑、收尾柔和，无线性（加载环除外）
    val EaseFluid = CubicBezierEasing(0.22f, 0.68f, 0.26f, 1f)
    val EaseEnter = FastOutSlowInEasing
    val EaseExit = CubicBezierEasing(0.4f, 0f, 0.7f, 0.2f)
    fun <T> pageSpring() = spring<T>(dampingRatio = 0.88f, stiffness = 320f)
    fun <T> sheetSpring() = spring<T>(dampingRatio = 0.84f, stiffness = 300f)
    fun <T> settleSpring() = spring<T>(dampingRatio = 0.66f, stiffness = 420f)
}

// 柔和环形加载（ColorOS 同款思路）：细环、圆头、弧长呼吸，不用老式菊花。
@Composable
fun SoftRing(ui: Ui, size: Dp = 22.dp) {
    val inf = rememberInfiniteTransition(label = "softRing")
    val rot by inf.animateFloat(0f, 360f,
        infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "ringRot")
    val sweep by inf.animateFloat(50f, 250f,
        infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ringSweep")
    Canvas(Modifier.size(size)) {
        val stroke = size.toPx() * 0.11f
        val inset = stroke / 2f
        drawArc(color = ui.accent.copy(alpha = 0.16f), startAngle = 0f, sweepAngle = 360f,
            useCenter = false, topLeft = Offset(inset, inset),
            size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(color = ui.accent.copy(alpha = 0.85f), startAngle = rot, sweepAngle = sweep,
            useCenter = false, topLeft = Offset(inset, inset),
            size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

// 输入聚焦柔和高亮：边框 accent 柔光，失焦回落，无跳变。
@Composable
fun Modifier.focusGlow(ui: Ui, radius: Dp = Cos.RadiusPill): Modifier {
    var focused by remember { mutableStateOf(false) }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (focused) 0.55f else 0f,
        tween(Cos.DurFade, easing = Cos.EaseFluid), label = "focusGlow")
    return this.onFocusChanged { focused = it.isFocused }
        .border(1.2.dp, ui.accent.copy(alpha = alpha), RoundedCornerShape(radius))
}
