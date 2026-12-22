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
