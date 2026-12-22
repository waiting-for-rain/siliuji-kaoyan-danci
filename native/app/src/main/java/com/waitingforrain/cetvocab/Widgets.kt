package com.waitingforrain.cetvocab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SectionTitle(ui: Ui, title: String, action: String? = null, onAction: (() -> Unit)? = null,
                 hapticsOn: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.ink,
            modifier = Modifier.weight(1f))
        if (action != null && onAction != null)
            LiquidSurface(ui, radius = 999.dp, bgColor = Color.Transparent, hapticsOn = hapticsOn,
                onClick = onAction) {
                Text(action, fontSize = 15.sp, color = ui.link,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
    }
}

@Composable
fun GlassCard(ui: Ui, modifier: Modifier = Modifier, radius: Int = 26,
              content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass(ui, radius.dp).padding(18.dp), content = content)
}

@Composable
fun PrimaryBtn(ui: Ui, text: String, modifier: Modifier = Modifier, enabled: Boolean = true,
               hapticsOn: Boolean = true, onClick: () -> Unit) {
    LiquidSurface(ui, modifier.height(56.dp), bg = ui.accentBrush(), enabled = enabled,
        hapticsOn = hapticsOn, onClick = onClick) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}
@Composable
fun GhostBtn(ui: Ui, text: String, modifier: Modifier = Modifier, enabled: Boolean = true,
             hapticsOn: Boolean = true, color: Color? = null, onClick: () -> Unit) {
    LiquidSurface(ui, modifier.height(56.dp), enabled = enabled, hapticsOn = hapticsOn, onClick = onClick) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color ?: ui.ink)
    }
}
@Composable
fun CircleBtn(ui: Ui, label: String, size: Int = 52, hapticsOn: Boolean = true, onClick: () -> Unit) {
    LiquidSurface(ui, Modifier.size(size.dp), radius = 999.dp, hapticsOn = hapticsOn, onClick = onClick) {
        Text(label, fontSize = 20.sp, color = ui.ink, fontWeight = FontWeight.SemiBold)
    }
}
@Composable
fun ProgressBar(ui: Ui, frac: Float, color: Color? = null) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
        .background(if (ui.dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f))) {
        Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight()
            .clip(RoundedCornerShape(999.dp)).background(color ?: ui.accent))
    }
}
@Composable
fun Chip(ui: Ui, text: String, selected: Boolean, hapticsOn: Boolean = true, onClick: () -> Unit) {
    LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn,
        bg = if (selected) ui.accentBrush() else null, onClick = onClick) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else ui.ink,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
    }
}
@Composable
fun SwitchPill(ui: Ui, on: Boolean, hapticsOn: Boolean = true, onToggle: () -> Unit) {
    LiquidSurface(ui, Modifier.size(width = 56.dp, height = 32.dp), radius = 999.dp,
        bgColor = if (on) ui.green else if (ui.dark) Color.White.copy(alpha = 0.18f)
                  else Color.Black.copy(alpha = 0.14f),
        hapticsOn = hapticsOn, onClick = onToggle) {
        Box(Modifier.fillMaxSize().padding(3.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White))
        }
    }
}
@Composable
fun DividerLine(ui: Ui) {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.7.dp).background(ui.divider))
}
