package com.waitingforrain.cetvocab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LEGAL = listOf(
    Triple("about", "关于本应用", listOf(
        "我的四六级 · 版本 $APP_VERSION",
        "一款大学英语四级 / 六级背单词与刷题应用：四个词库（四级精选、六级精选、四级完整、六级完整）可切换背诵，另有英汉词典可查词，带生疏词与艾宾浩斯复习、刷题、每日短文与打卡统计。学习进度保存在本机，联网时自动更新词库与拉取每日短文，没网照常用本地词库。")),
    Triple("permissions", "权限说明", listOf(
        "本应用只申请以下两项权限：",
        "· 联网：检查并更新词库、上报当天新词生成并拉取每日短文、播放单词发音、获取近义词 / 常用短语 / 单词联想与反义词数据。无网络时使用本地词库与缓存，核心背词功能不受影响。",
        "· 震动：点击按钮时的轻微震动反馈，可在「设置」页的「按键震动」开关中随时关闭。",
        "除此之外，本应用不申请通讯录、位置、相机、麦克风、相册、文件等任何其他权限。")),
    Triple("privacy", "隐私政策", listOf(
        "本应用可自愿用邮箱注册云同步账号（不注册也能完整使用）；不收集姓名、手机号等个人身份信息，不接入广告、统计分析或第三方追踪服务。",
        "学习进度、打卡记录与各项设置保存在本机（应用本地存储）中；登录云同步后，同一份进度会同步到你自己的云端账号（Supabase，行级权限只本人可读写），卸载或换机后登录即可恢复；退出登录后不再同步，云端数据可在云端项目中删除。密码只发给云端验证，不保存在本机。另一例外：每天背完今日单词后，应用会把当天新学的单词列表（仅单词与日期）上报到短文生成中转频道（ntfy），用于生成当天的今日短文，每天只上报一次。",
        "联网功能仅用于：从 GitHub 检查词库更新；上报当天新词并从 GitHub Pages 拉取每日短文与单词扩展数据；向有道词典请求单词发音与词典扩展内容；向 Datamuse（WordNet 词关联数据）请求单词反义词。这些请求只包含所查询的单词本身，不包含个人身份信息。网络服务提供方可能按其自身政策记录常规访问日志。")),
    Triple("agreement", "用户协议", listOf(
        "本应用供个人学习使用。词库、释义、例句与发音来自下述开源来源与在线词典服务，仅供学习参考，可能存在错漏，不保证与考试内容完全一致，也不保证考试结果。",
        "请勿将本应用用于任何违法用途。应用功能与内容可能随版本更新而调整；继续使用即表示接受更新后的说明。")),
    Triple("licenses", "开源许可声明", listOf(
        "· 四级精选词库（2607 词）来自开源项目 TypeWords（github.com/zyronon/TypeWords），遵循 GPL-3.0 协议。",
        "· 六级精选词库（2345 词）来自开源项目 qwerty-learner（github.com/Kaiyiwing/qwerty-learner），遵循 MIT 协议。",
        "· 四级完整词库（4025 词）与六级完整词库（5278 词）的收词范围按《全国大学英语四、六级考试大纲（2016 年修订版）》附录词表整理，转录数据来自 exam-data/CETVocabulary（github.com/exam-data/CETVocabulary），中文释义主要来自 ECDICT（github.com/skywind3000/ECDICT）。",
        "· 英汉词典（$DICT_WORD_COUNT 词）基础词条来自开源英汉词典 ECDICT（github.com/skywind3000/ECDICT），遵循 MIT 协议；其中俚语、口语、网络用语词条的中文释义为本应用整理，词义与语域标注核对参考 Wiktionary 英文俚语条目（en.wiktionary.org），该部分按 CC BY-SA 4.0 共享。",
        "· 单词考频（卡片上的「考频 N」）来自 exam-data/CETVocabulary（github.com/exam-data/CETVocabulary），按四六级、考研英语、专四专八约 200 套试卷文本统计词频（词形还原口径），数据按 CC BY-NC-SA 4.0 共享；为词级出现次数，义项级次数无可靠开放数据，故不拆分到义项。",
        "· 单词发音与近义词 / 常用短语 / 单词联想数据来自有道词典在线服务；反义词数据来自 Datamuse（api.datamuse.com，基于 WordNet 词关联）。形近词由本应用用本地词库按拼写相近计算。",
        "· 本应用为原生安卓应用，界面框架 Jetpack Compose 遵循 Apache-2.0 协议。")))

@Composable
fun PageHead(ui: Ui, data: AppData, title: String, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) CircleBtn(ui, "‹", 48, hapticsOn(data), onBack)
        Text(title, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = ui.ink)
    }
}

@Composable
fun SettingsScreen(ui: Ui, data: AppData, holder: Holder) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "设置") { holder.screen = "main"; holder.tab = "me"; holder.bump() }
        SectionTitle(ui, "通用", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("按键震动", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
                    Text("点击按钮时轻微震动", fontSize = 13.sp, color = ui.muted) }
                SwitchPill(ui, hapticsOn(data), hapticsOn(data)) {
                    data.prefs.put("cet-haptics", if (hapticsOn(data)) "off" else "on")
                    data.save(); holder.bump() }
            }
            Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("跳过开屏动画", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ui.ink)
                    Text("打开应用直接进今日页", fontSize = 13.sp, color = ui.muted) }
                SwitchPill(ui, data.prefs.optString("cet-skip-splash") == "on", hapticsOn(data)) {
                    val on = data.prefs.optString("cet-skip-splash") == "on"
                    data.prefs.put("cet-skip-splash", if (on) "off" else "on")
                    data.save(); holder.bump() }
            }
        }
        SectionTitle(ui, "主题颜色", hapticsOn = hapticsOn(data))
        val current = data.prefs.optString("cet-palette").ifEmpty { "liuguang" }
        for (row in PALETTES.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 12.dp)) {
                row.forEach { p ->
                    LiquidSurface(ui, Modifier.weight(1f), radius = 32.dp, capsule = false,
                        hapticsOn = hapticsOn(data), onClick = {
                            data.prefs.put("cet-palette", p.id); data.save(); holder.bump() }) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Box(Modifier.fillMaxWidth().height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(p.stops.map { Color(it) })))
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.name, fontWeight = FontWeight.Bold, color = ui.buttonInk,
                                    modifier = Modifier.weight(1f))
                                if (p.id == current) Badge(ui, "当前", ui.accent)
                            }
                            Text(p.desc, fontSize = 12.sp, color = ui.buttonMuted)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        SectionTitle(ui, "账号与云同步", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val session = loadCloudSession(data)
            LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp,
                hapticsOn = hapticsOn(data), onClick = {
                    holder.screen = "cloud"; holder.bump() }) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (session != null) "云同步 · ${session.email}" else "邮箱登录云同步",
                            fontSize = 16.sp, color = ui.buttonInk)
                        Text(when {
                            session != null -> "已登录 · 进度自动存云端，点此管理"
                            cloudConfigured() -> "登录后进度存云端，重装可恢复"
                            else -> "功能已内置，待注入云端地址后启用"
                        }, fontSize = 13.sp, color = ui.buttonMuted)
                    }
                    Text("›", fontSize = 20.sp, color = ui.buttonMuted)
                }
            }
        }
        SectionTitle(ui, "数据恢复", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            val entries = loadRecoveryEntries(data.ctx)
            Text("旧版数据若还在本机，可重新读取并只增合并；若旧版已卸载，数据通常已随卸载清除，" +
                "可改用恢复词表（同步种子词表 + 已发布今日短文新词）尽力恢复已学词。" +
                "两种方式都不会清空或覆盖现有进度，可重复触发、不会重复计数；" +
                "打卡天数、火苗与生疏记录不会编造。",
                fontSize = 13.sp, lineHeight = 19.sp, color = ui.muted)
            Spacer(Modifier.height(14.dp)); DividerLine(ui); Spacer(Modifier.height(6.dp))
            LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp,
                hapticsOn = hapticsOn(data), onClick = {
                    holder.recoveryConfirm = "old"; holder.bump() }) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("恢复旧版数据", fontSize = 16.sp, color = ui.buttonInk)
                        Text("重读旧版 WebView 数据并合并", fontSize = 13.sp, color = ui.buttonMuted)
                    }
                    Text("›", fontSize = 20.sp, color = ui.buttonMuted)
                }
            }
            Spacer(Modifier.height(6.dp)); DividerLine(ui); Spacer(Modifier.height(6.dp))
            LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp,
                hapticsOn = hapticsOn(data), onClick = {
                    holder.recoveryConfirm = "import"; holder.bump() }) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("导入恢复词表", fontSize = 16.sp, color = ui.buttonInk)
                        Text(if (entries == null) "本包未包含恢复词表"
                            else "种子 + 短文新词合并去重 ${recoverySummary(entries).third} 词 · 只增导入",
                            fontSize = 13.sp, color = ui.buttonMuted)
                    }
                    Text("›", fontSize = 20.sp, color = ui.buttonMuted)
                }
            }
        }
        SectionTitle(ui, "关于与协议", hapticsOn = hapticsOn(data))
        GlassCard(ui) {
            LEGAL.forEachIndexed { i, page ->
                if (i > 0) { Spacer(Modifier.height(6.dp)); DividerLine(ui); Spacer(Modifier.height(6.dp)) }
                LiquidSurface(ui, Modifier.fillMaxWidth(), radius = 999.dp,
                    hapticsOn = hapticsOn(data), onClick = {
                        holder.legalId = page.first; holder.screen = "legal"; holder.bump() }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(page.second, fontSize = 16.sp, color = ui.buttonInk, modifier = Modifier.weight(1f))
                        Text("›", fontSize = 20.sp, color = ui.buttonMuted)
                    }
                }
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
fun LegalScreen(ui: Ui, data: AppData, holder: Holder) {
    val page = LEGAL.firstOrNull { it.first == holder.legalId } ?: LEGAL[0]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, page.second) { holder.screen = "settings"; holder.bump() }
        Spacer(Modifier.height(10.dp))
        GlassCard(ui) {
            page.third.forEach {
                Text(it, fontSize = 15.sp, lineHeight = 23.sp, color = ui.ink,
                    modifier = Modifier.padding(vertical = 6.dp)) }
        }
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
fun FlameLevelsScreen(ui: Ui, data: AppData, holder: Holder) {
    val streak = data.streak(); val lv = flameLevel(streak)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        PageHead(ui, data, "火苗等级") { holder.screen = "main"; holder.tab = "me"; holder.bump() }
        GlassCard(ui) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                FlameGraphic(lv, 140, streak, ui.dark)
                Text(if (lv == 0) "尚未点燃" else "Lv.$lv ${FLAME_LEVELS[lv - 1].second}",
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ui.ink)
                Text(when {
                    lv >= 20 -> "百日永燃，火苗已达最高等级"
                    lv == 0 -> "连续打卡 1 天点燃星火"
                    else -> "已连续 $streak 天 · 距 Lv.${lv + 1}「${FLAME_LEVELS[lv].second}」还差 ${FLAME_LEVELS[lv].first - streak} 天"
                }, fontSize = 14.sp, color = ui.muted, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(ui) {
            FLAME_LEVELS.forEachIndexed { i, f ->
                if (i > 0) { Spacer(Modifier.height(4.dp)); DividerLine(ui); Spacer(Modifier.height(4.dp)) }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Lv.${i + 1}", fontWeight = FontWeight.Bold,
                        color = if (i + 1 == lv) ui.accent else ui.ink, modifier = Modifier.width(56.dp))
                    Text(f.second, color = ui.ink, modifier = Modifier.weight(1f))
                    when {
                        i + 1 == lv -> Badge(ui, "当前", ui.accent)
                        streak >= f.first -> Badge(ui, "已达成", ui.green)
                        else -> Badge(ui, "连续 ${f.first} 天", ui.muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

fun planText(data: AppData, per: Int): String {
    val c = data.counts(); val remaining = c[0] - c[1]; val bank = data.currentBank()
    if (remaining <= 0) return "「${bank.short}」已全部学完，继续复习巩固吧。"
    val days = (remaining + per - 1) / per
    val date = addDays(todayStr(), days).split("-")
    return "${bank.short}还剩 $remaining 词未学 · 按每天 $per 个新词，约 $days 天背完，预计 ${date[0]} 年 ${date[1].toInt()} 月 ${date[2].toInt()} 日完成"
}

@Composable
fun TargetCard(ui: Ui, data: AppData, holder: Holder) {
    var editing by remember { mutableStateOf(false) }
    var wheel by remember { mutableIntStateOf(
        ((data.targetsNew() + 2) / 5 * 5).coerceIn(5, 100)) }
    GlassCard(ui) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("每日目标", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ui.ink)
                Text("每天新学 ${data.targetsNew()} 个 · 复习 ${data.targetsReview()} 个",
                    fontSize = 14.sp, color = ui.muted)
            }
            LiquidSurface(ui, radius = 999.dp, hapticsOn = hapticsOn(data),
                onClick = { editing = !editing
                    wheel = ((data.targetsNew() + 2) / 5 * 5).coerceIn(5, 100) }) {
                Text(if (editing) "收起" else "调整", color = ui.link,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
        }
        Text(planText(data, if (editing) wheel else data.targetsNew()),
            fontSize = 13.sp, color = ui.muted, modifier = Modifier.padding(top = 10.dp))
        if (editing) {
            Spacer(Modifier.height(16.dp))
            Text("每天新学", fontSize = 14.sp, color = ui.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth())
            // 滚轮：纵向吸附列表
            val listState = androidx.compose.foundation.lazy.rememberLazyListState(
                initialFirstVisibleItemIndex = (wheel / 5 - 1).coerceAtLeast(0))
            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }.collect { idx ->
                    val v = ((idx + 1) * 5).coerceIn(5, 100)
                    if (v != wheel) wheel = v
                }
            }
            Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ui.accent.copy(alpha = 0.12f)))
                androidx.compose.foundation.lazy.LazyColumn(
                    state = listState,
                    flingBehavior = androidx.compose.foundation.gestures.snapping
                        .rememberSnapFlingBehavior(listState),
                    contentPadding = PaddingValues(vertical = 58.dp),
                    modifier = Modifier.fillMaxSize()) {
                    items(20) { i ->
                        val v = (i + 1) * 5
                        Text("$v", fontSize = if (v == wheel) 26.sp else 19.sp,
                            fontWeight = if (v == wheel) FontWeight.Bold else FontWeight.Normal,
                            color = if (v == wheel) ui.accent else ui.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                                .wrapContentHeight(Alignment.CenterVertically))
                    }
                }
            }
            Text("每天复习 ${wheel * 3} 个 · 随新词自动（新词 × 3）",
                fontSize = 14.sp, color = ui.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostBtn(ui, "取消", Modifier.weight(1f), hapticsOn = hapticsOn(data)) { editing = false }
                PrimaryBtn(ui, "保存目标", Modifier.weight(1f), hapticsOn = hapticsOn(data)) {
                    data.state.getJSONObject("targets")
                        .put("newWords", wheel).put("review", wheel * 3)
                    data.save(); editing = false; holder.showToast("每日目标已更新") }
            }
        }
    }
}
