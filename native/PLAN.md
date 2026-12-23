# 原生重写计划（v1.34 / vc37 起）
阶段1摸底结论见汇报。工程目录本处，不覆盖 Capacitor 工程。
- Kotlin 2.0.21 + Compose BOM 2024.12.01 + AGP 8.7.x，compileSdk 35，minSdk 沿现版，JDK21，Gradle 8.11.1（缓存已有）
- 数据：words*.json 直接入 assets；dict/core-meanings/examfreq/extras 由脚本转 JSON 入 assets，原样搬运
- 存储：原生 JSON 文件+DataStore 等价结构（state 结构与现版一致）
- 迁移：首次启动隐藏 WebView 以 https://localhost/ 源读 localStorage 全部键 + IndexedDB articles，JS 桥传原生，校验计数后落盘；失败保留旧数据并提示，可重试；旧 WebView 数据不删（回退保险）
- 阶段2 骨架四页+Dock+主题截图对照；阶段3 全功能；阶段4 短文+迁移样本验证+打包 Release

## 用户 2026-12-22 22:16 四点修改（v1.33 深色截图 workspace/user/files/13251_3_akgg.jpg）
1. 底栏左侧圆形搜索钮去掉，底栏回最初样式（无左侧圆钮）。
2. 顶栏右侧圆形搜索钮去掉。
3. 底栏右侧圆形设置钮保留，但只在当天单词背了一部分还没背完时出现；刚登录/没开始时没有，只有原版几个按钮。
4. 中部按钮区（继续背词/去刷题卡片一带）换成白色：该区域按钮/卡面白面深字，深色下亦然，与视频白玻璃一致。

## v1.35 紧急修复（2026-12-23）
- 根因：version 状态订阅位置在 Box 外导致界面不重组（页面点不动/开屏卡死）；
  LiquidSurface 自定义手势被祖先 clickable 吞 down（弹窗按钮点不动）。
- 修复：Box 内容与 AppRoot 内读 version；按钮改标准 clickable + 观察式形变。
- 自检硬标准：交付前 Robolectric+Compose UI 测试逐页逐按钮点击断言（15 项全过才交付）。
- vc38，下一个 vc39 起。

## v1.36（2026-12-23，用户真机截图三点+交互细化+ColorOS17再学习）
1. 顶栏日夜钮被吞：打卡+四六级胶囊固有宽超屏宽挤出日夜钮；改实测胶囊宽封顶打卡胶囊、单行省略，日夜钮 48dp 完整可见。
2. 所有按键背景统一白色磨砂微微透明（深色亦然、深色字），语义色只作薄 tint；选中加深+描边蓝字。
3. 中部容器背景改回原玻璃卡，页面背景不变，只按键面白磨砂。
- 交互细化：形变绑轨迹+速度、按下零延迟、松手快速回弹、触点光扩散+底部弧光、胶囊拖动拉伸+透镜、页切视差、弹窗遮罩先行弹簧升起。
- 自检 18 项（原15+窄屏顶栏/六主题深浅12组/逐种按键按下松手），全过才打包；Robolectric captureToImage 不支持，无渲染截图，以边界断言对照。
- vc39，下一个 vc40 起；v1.35 包备份 cet-vocab-v1.35-backup.apk。

## v1.38（2026-12-23，ColorOS 17 设计体系全套优化）
- 设计令牌 Design.kt（Cos）：圆角 30/26/20/16/999、间距、时长 120/220/340/380/300、EaseFluid/EaseEnter/EaseExit、page/sheet/settle 弹簧；SoftRing 柔和环形加载、focusGlow 输入聚焦高亮。
- 视觉：柔和低饱和、深色 muted 对比提升、软淡漫射阴影、分割线渐隐、光场降饱和；无白框/真玻璃/本体形变/日夜钮保留。
- 动画：子页面推拉过渡、toast 顶部滑入淡出玻璃面、详情叠页遮罩升起、BottomSheet 拖拽手柄+跟手下滑关闭、按压柔光水波纹扩散、进度条流体填充、开关旋钮高光。
- 火苗：保留 20 级分级，分段旺盛叠加（flameVigor 断卡.16/1-3天.34-.51/4-7天.56-.76/7+天.80-1），320ms 形变、2600ms 呼吸、3400ms 摇曳、通透渐变橙黄半透柔边弥散光晕、深色光晕降亮、点击放大 1.12 展示天数。
- 自检 25/25（原 21 + V138Test 4：令牌/环形加载弹窗/六主题深浅控件/火苗分段渲染点击）；vc41，下一个 vc42 起；v1.37 包备份 cet-vocab-v1.37-backup.apk。
- 构建注意：测试需 JAVA_TOOL_OPTIONS 带 truststore（jdk cacerts+出口 CA 生成 /tmp/truststore.p12）+代理参数+nonProxyHosts localhost+preferIPv4Stack，Robolectric 依赖联网拉取；build.gradle.kts 测试限内存 768m 单进程。

## v1.39 数据恢复版（2026-12-23，用户已卸载旧版、旧数据随卸载清除）
- 首启强制重读旧版 WebView 数据（https/http://localhost 双源，localStorage cetwords-v1 等键 +
  IndexedDB 短文），与原生逐词/逐日只增合并（progress 并集取大、days 分账取大、设置原生非默认优先、
  prefs 缺失补齐、短文并集），弹窗明示合并前后已学/生疏/打卡计数；读不到明确提示可能已随卸载清除、
  绝不清空现有数据；设置「数据恢复」可重复触发（幂等）。
- 尽力恢复词表：本地资产 recovery-words.json（同步种子 + 已发布今日短文新词，个人数据不入仓库、
  不进公开 Release，恢复包本地单独交付不发 GitHub Release；通用源码无此资产时入口如实说明）。
  只增导入、不标生疏、不编造打卡/火苗/逐词细节，stage 保守 1、到期按每天≤90 分散，导入前弹窗确认。
- 按钮专项（ColorOS 17 流体 CSS 规范原生等效）：胶囊圆角=短边50%、主按钮半透白0.65+淡凝光、
  次要薄磨砂0.45、单层软阴影 0 4 14 黑0.08（深色0.04）、极淡径向凝光、active scale0.96、
  松开弹性回弹约250ms+淡波纹；大内容卡（词库/主题）大圆角32不做胶囊防内容裁切。
  原生无真 backdrop blur，以半透明分层+光场+反光近似 blur16 量级。
- vc42，下一个 vc43 起；v1.38 包备份 cet-vocab-v1.38-backup.apk。
