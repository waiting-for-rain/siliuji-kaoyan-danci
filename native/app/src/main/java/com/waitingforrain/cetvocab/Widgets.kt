package com.waitingforrain.cetvocab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SectionTitle(ui: Ui, title: String, action: String? = null, onAction: (() -> Unit)? = null,
                 hapticsOn: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(top = Cos.SectionGap, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.ink,
            modifier = Modifier.weight(1f))
        if (action != null && onAction != null)
            LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn,
                onClick = onAction) {
                Text(action, fontSize = 15.sp, color = ui.link,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
    }
}

@Composable
fun GlassCard(ui: Ui, modifier: Modifier = Modifier, radius: Int = 26,
              content: @Composable ColumnScope.() -> Unit) {
    // v1.37 去白框：无白面/阴影/描边，内容直接落光场，留白定层级
    Column(modifier.fillMaxWidth().padding(vertical = 10.dp), content = content)
}

@Composable
fun PrimaryBtn(ui: Ui, text: String, modifier: Modifier = Modifier, enabled: Boolean = true,
               hapticsOn: Boolean = true, frosted: Boolean = false, onClick: () -> Unit) {
    LiquidSurface(ui, modifier.height(56.dp), selected = true, kind = BtnKind.Primary, enabled = enabled,
        hapticsOn = hapticsOn, frosted = frosted, onClick = onClick) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            color = if (ui.dark) Color.White else ui.link)
    }
}
@Composable
fun GhostBtn(ui: Ui, text: String, modifier: Modifier = Modifier, enabled: Boolean = true,
             hapticsOn: Boolean = true, color: Color? = null, onClick: () -> Unit) {
    LiquidSurface(ui, modifier.height(56.dp), enabled = enabled, hapticsOn = hapticsOn, onClick = onClick) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color ?: ui.buttonInk)
    }
}
@Composable
fun CircleBtn(ui: Ui, label: String, size: Int = 52, hapticsOn: Boolean = true, onClick: () -> Unit) {
    LiquidSurface(ui, Modifier.size(size.dp).testTag("circle-$label"), radius = 999.dp, hapticsOn = hapticsOn, onClick = onClick) {
        Text(label, fontSize = 20.sp, color = ui.buttonInk, fontWeight = FontWeight.SemiBold)
    }
}
@Composable
fun ProgressBar(ui: Ui, frac: Float, color: Color? = null) {
    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
        .background(if (ui.dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f))) {
        val animFrac by animateFloatAsState(frac.coerceIn(0f, 1f),
            spring(dampingRatio = 0.86f, stiffness = 300f), label = "progressFill")
        Box(Modifier.fillMaxWidth(animFrac).fillMaxHeight()
            .clip(RoundedCornerShape(999.dp)).background(color ?: ui.accent))
    }
}
@Composable
fun Chip(ui: Ui, text: String, selected: Boolean, hapticsOn: Boolean = true,
         modifier: Modifier = Modifier, onClick: () -> Unit) {
    LiquidSurface(ui, modifier, radius = 999.dp, hapticsOn = hapticsOn,
        selected = selected, onClick = onClick) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = if (selected) ui.link else ui.buttonInk,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp))
    }
}
@Composable
fun SwitchPill(ui: Ui, on: Boolean, hapticsOn: Boolean = true, onToggle: () -> Unit) {
    val knobX by animateFloatAsState(if (on) 24f else 0f,
        spring(dampingRatio = 0.68f, stiffness = 460f), label = "switchKnob")
    val fill by animateColorAsState(
        if (on) ui.green.copy(alpha = 0.30f) else Color.Transparent, label = "switchFill")
    LiquidSurface(ui, Modifier.size(width = 56.dp, height = 32.dp).testTag("switch-pill"), radius = 999.dp,
        bgColor = fill, selected = on, hapticsOn = hapticsOn, onClick = onToggle) {
        Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.offset(x = knobX.dp).size(26.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f),
                    if (on) ui.green else Color(0xFFC6C6CF)))))
        }
    }
}
// 五角星收藏钮（v1.47 用户定）：矢量绘制，选中实心金黄、未选中空心描边；
// 走 LiquidSurface 液态触发，与邻近按钮状态独立。
@Composable
fun StarIcon(filled: Boolean, color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(22.dp)) {
        val cx = size.width / 2f; val cy = size.height / 2f
        val rOut = size.minDimension / 2f; val rIn = rOut * 0.45f
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = -Math.PI / 2 + i * Math.PI / 5
            val x = cx + (r * kotlin.math.cos(a)).toFloat()
            val y = cy + (r * kotlin.math.sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) drawPath(path, color)
        else drawPath(path, color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = size.minDimension * 0.09f,
                join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
fun StarBtn(ui: Ui, filled: Boolean, hapticsOn: Boolean = true,
            testTag: String = "starBtn", onClick: () -> Unit) {
    LiquidSurface(ui, Modifier.size(48.dp).testTag(testTag), radius = 999.dp,
        selected = filled, hapticsOn = hapticsOn, onClick = onClick) {
        StarIcon(filled,
            if (filled) Color(0xFFE8B84B) else ui.buttonMuted,
            Modifier.testTag(if (filled) "$testTag-filled" else "$testTag-outline"))
    }
}

@Composable
fun DividerLine(ui: Ui) {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.7.dp).background(
        Brush.horizontalGradient(listOf(ui.divider, ui.divider.copy(alpha = 0.25f),
            Color.Transparent))))
}

// 芯片分行：不用 FlowRow（其测量缓存与滚动列/异步内容变更相撞时
// 曾出现 LayoutNode detached 崩溃），按估算像素宽（dp）分行，普通 Row/Column。
// v1.47：旧版只按标签字符数分行，形近词卡实际宽由释义行决定（远超词长估算），
// 同行下一张卡被挤成贴右边缘的窄高竖条。现按容器实宽 + 每卡估算宽打包，
// 估算宁宽勿窄；单卡超宽独占一行（卡内文字省略，不挤压邻居）。
@Composable
fun WrapChips(labels: List<String>, maxCharsPerRow: Int = 26,
              estWidthDp: (String) -> Int = { it.length * 15 + 36 },
              chip: @Composable (String) -> Unit) {
    BoxWithConstraints {
        val budget = maxWidth.value.toInt().coerceAtLeast(120)
        val rows = ArrayList<List<String>>()
        var cur = ArrayList<String>(); var curW = 0
        for (label in labels) {
            val w = estWidthDp(label).coerceAtLeast(40)
            if (cur.isNotEmpty() && curW + 8 + w > budget) {
                rows.add(cur); cur = ArrayList(); curW = 0
            }
            curW += (if (cur.isEmpty()) 0 else 8) + w
            cur.add(label)
        }
        if (cur.isNotEmpty()) rows.add(cur)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { chip(it) }
                }
            }
        }
    }
}
