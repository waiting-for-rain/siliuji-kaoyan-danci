/* 我的四六级 — 单页应用，无外部依赖，进度存在 localStorage
   v1.1：蓝色主题、7 词分组学习引擎（认识 4 次 / 不认识 7 次）、
   不认识详情页、有道近义词/短语/联想（联网获取 + IndexedDB 缓存）、
   美式/英式发音（有道 dictvoice，缓存 + 每次出现自动播放）
   v1.2：发音改用 <audio> 直播 dictvoice（不再 fetch 下载）；底部导航只留今日/刷题/题库/短文；
   今日页加联网状态提示；近义词/短语/联想继续走有道 jsonapi
   （注意：有道服务器拒绝一切跨域请求，浏览器里 fetch 会 403，见 README）
   v1.3：近义词/短语/联想改从 GitHub Pages 预拉好的分块文件取（data/extras/，
   服务端先拉有道 jsonapi 再分块发布，见 README）；直连有道仅作回退
   v1.4：顶栏去掉应用名与图标（启动图标不动）、四级/六级切换改小胶囊紧贴状态栏、
   连续打卡改成顶栏小胶囊（各页可见）、底部导航改为今日/刷题/题库/我的、
   今日短文移到今日页内、去掉刷题页错词本入口卡片（错词标记与只练错词/错词测验保留，
   题库加错词筛选）、新增「我的」页（学习总览 + 每日目标设置）
   v1.5：生疏模块替代错词本（错 1 次进生疏，复习答对 2 次移出，艾宾浩斯六阶段
   1/2/4/7/15/30 天）；混合背词会话（生疏→复习→新词，新词随机抽，拉词不跨种类）；
   认识也进详情页；背词页顶栏只留退出+颜色切换、带标签进度条、删“达标”文案；
   ColorOS 17 + 玻璃 + 液体流动按钮；单词按词长调字号单行显示；
   短文未出时先显示最近一篇已发布的，再不行用缓存，最后显示三态提示，绝不编造。
   v1.6：今日页板块顺序调整——今日进度（含开始背词/继续背词按钮）排最上面，
   其后依次是生疏词、最近 7 天，今日短文整段移到今日页最底部；其余功能不变。
   v1.7：修复今日页生疏词标题与按钮横向挤压溢出；认识/不认识按钮固定在
   背词页底部；背词页与单词详情页顶部避开手机状态栏；其余功能不变。
   v1.8：修复详情页贴底「下一个」按钮横向溢出屏幕；其余功能不变。
   v1.9：词库页改为四大类（四级/六级精选 + 四级/六级完整官方词库），
   点进分类才看单词，类内可搜索、筛选、分页显示更多；背词和刷题仍用精选词库。
   v1.10：切屏约 0.2 秒淡入上滑转场（减少动态效果时自动关）；按下任何按钮
   一记约 8 毫秒轻震；安卓返回键/手势在应用内生效——背词/刷题中途返回或点 ✕
   先弹退出确认框，词库分类里返回直接回四大类列表，背完/答完返回不弹框。
   v1.11：「我的」新增设置入口（小字显示当前主题与震动状态），点进独立
   设置页（左上角返回、返回键/手势退回「我的」）：按键震动开关（默认开，
   可手动关）与五种可换主题颜色（流光溢彩/青竹金雷/教父酒红/落日熔金/
   樱雪粉紫，只换颜色，按钮液体流光随主题换配色）；主题存
   localStorage["cet-palette"]、震动存 localStorage["cet-haptics"]，
   首帧由 index.html 内联脚本恢复。背词卡片切换为柔和淡入上滑过渡
   （九成以上不透明度、只挪几像素、减少动态效果时自动关）。
   v1.14：选择词库统一在「词库」栏目完成（分类卡片内一键切换，今日/刷题不再放
   选择入口）；响应优化（单遍统计、抽样代替全量洗牌、搜索索引缓存）；
   v1.15：今日短文缓存优先（拉到即存内存 + localStorage + IndexedDB，之后打开
   今日页/关弹窗都直接用缓存，不再重新加载、不闪「加载中」；背完今日单词后
   自动拉取并缓存今日短文）；短文里点单词改为当前页小弹窗，只显示发音与释义，
   不跳转、关弹窗文章与滚动位置原样保留。权限说明/隐私政策/用户协议/
   关于本应用/开源许可声明各自单独成页，设置页只留入口行、点进去才看内容。
   v1.18：ColorOS 16「光场设计」UI 翻新（光场背景、普通按钮去彩虹洗色只留
   主按钮液体流光、悬浮毛玻璃底栏、彩色图标瓷贴、灰色搜索框、分段选择器、
   绿色系统开关、弹窗弹性弹出）；搜索重做——今日页搜索框只是入口，点开进
   独立全屏搜索界面实时联想，点词跳单词详情页（释义/例句/单词联想/常用短语/
   近义词/形近词/反义词六模块共享组件，背词详情/词库/刷题都接上，近义/形近/
   反义词可叠页继续点开、返回逐级回退；反义词走 Datamuse/WordNet 联网拉取
   并缓存、离线留空不编造，形近词本地按拼写相近算）；火苗连续打卡——背完
   一组弹火苗动画（星火到大火随连续天数长大变亮，只写「已经连续 n 天」），
   20 级最高 100 天，等级入口在「我的」标题旁、点开看各级条件；开屏动画
   （一句话纵向四列错落逐字显现，轻触可跳过）。交互动画以翻新版为蓝本：
   流畅、丝滑、有细节。
   v1.19：设置新增「跳过开屏动画」开关（默认关，开启后打开软件直接进
   今日页不播开屏，存 localStorage["cet-skip-splash"]，index.html 首帧
   先藏开屏防闪）；设置目标重做——每日新词改滚轮选择（5/10/15…100，
   每 5 个一档，吸附停靠、过档轻震动），每日复习不再手动设置、随新词
   自动算（复习 = 新词 × 3，参考扇贝只定新词、复习由记忆曲线自动生成
   约 2–3 倍、默认推荐 50+150 的 1:3；原 35+105 正好对齐），并显示
   选中词库剩余未学词数、约多少天背完与预计完成日期（折叠/编辑都可见，
   滚轮滚动实时更新）。旧设置迁移：新词为滚轮档位值时复习按 ×3 对齐，
   超过 100 钳到 100，非档位旧手动值原样保留到下次保存（滚轮吸附到
   最近档），今日计数与全部进度不动，覆盖安装保数据、不用重新导入。
   计数口径（与空间的区别，见 README）：每词每天只计一次、每轮每词只进一阶，
   35 个新词指 35 个不同的词，艾宾浩斯每天最多进一阶。
   v1.20：背词逻辑完全按扇贝单词走（取代旧引擎：7 词分组补位、认识再现
   4 次、不认识再现 7 次、未到期生疏词加入今日、答对 2 次移出生疏）——
   今日队列到期复习在前（生疏到期排最前）、新词在后；分轮学习每轮 7 词
   自评「认识/不认识」（另有小「太简单」标记已掌握、不占新词配额自动补抽）；
   认识进六模块详情确认、本轮过关今天不再出现；不认识走提示阶梯
   （例句提示→联想提示→详情，无例句/无联想自动跳步）后回本轮尾部再现，
   直到认识过关；每轮背完出小结（曾不认识的词红标），今日全部完成时
   火苗弹窗优先、不重复弹小结；复习调度 1/2/4/7/15/30 天记忆曲线，
   到期认识过关进一级、不认识阶段重置次日再见，生疏按生词本语义
   （不认识自动进、到期认识过关移出）；扇贝拼写模式不加，刷题页承担
   测试验证。单词界面右上角小「不认识」补救按钮（自评/提示阶梯/详情
   三处，详情卡片为核心：点了「认识」进卡片发现实际不认识可改判，
   再点取消恢复，快照回滚计数不重复）。释义精简：背词详情/翻卡/小结/
   刷题/短文小窗只给 1–2 个高频常用义项并标「常考义项」，查词给全义项
   并加四级/六级高频（或四级词/六级词）徽标与词级「考频 N」徽标；
   考频为 exam-data/CETVocabulary 真实词频（约 200 套四六级/考研/
   专四专八混合试卷统计，CC BY-NC-SA 4.0，随包离线打包 data/examfreq.js），
   义项级次数无可靠数据、不拆编，无数据词不显示次数徽标。
   进度存储零改动迁移：旧阶段映射同一间隔表，到期日不提前不推后，
   覆盖安装保全部进度、不用重新导入。
   v1.21：按钮位置调整——自评页去掉右上角小「不认识」胶囊（底部
   左「✕ 不认识」右「✓ 认识」不变）；详情页「不认识」从卡片右上角
   移到底部与「下一个」同一行（左下小一号「✕ 不认识」保留选中生疏红
   与改判/取消快照回滚，右下「下一个」占主按钮位置）；提示阶梯页
   右上角小「不认识」保留。今日短文实时上报与拉取——新词首次判定
   按顺序记入当天 newWordList（去重、上限 60、随进度持久化，旧数据
   回退四库 firstSeen 为今天的词）；今日学习完成（背完当下或打开
   今日页检查）且短文未缓存、新词不少于 3 个时，把当天新词上报到
   中转服务触发短文生成（每天只上报一次、成功才写标记、失败静默
   不弹窗且下次打开今日页可重试），随后每约 30 秒轮询拉取今日
   短文（最多约 10 分钟，切走页面或进后台停轮询），拉到即缓存并
   刷新今日页；等待中保留上一篇并显示克制生成提示，没背完保持
   显示上一篇并标注日期，每天 22:00 左右定时发布作兜底。源码中
   中转令牌只写占位符，正式安装包打包时注入。
   v1.22：今日短文实时中转由 Cloudflare Worker 换成免登录的 ntfy
   随机频道（原路线因令牌/登录问题废弃）：背完后把 {日期, 当天新词}
   POST 到 ntfy 频道，本机脚本探到有效上报后触发生成发布，APK 轮询
   拉取行为不变；频道名源码只写占位符、打包时注入。
   v1.23：用户实测五处修正——释义按扇贝给法重做（data/core-meanings.js
   离线核心释义：按词性分行、每行高频常用义，多源合并按精选库权重与
   跨来源共识排序、过滤旧义/网络义/人名/专业义，约 200 个高频多义词
   人工校对；查词仍全义项）；「不认识」只保留自评页底部与详情页
   「下一个」旁小按钮，提示阶梯等其他位置去掉；组间小结全屏、
   「下一组」贴底固定；提示模式改主动点卡片出提示（例句挖空→联想），
   用过提示后点「认识」进详情并标注「不认识 / 用过提示」、按不认识
   处理；出现逻辑严格按扇贝——不认识/用过提示的词在后续两组各再现
   一次跨组巩固（不再本组尾部无限重复），最后一组有不认识词自动加
   巩固组，太简单补抽词进下一组。进度存储零改动。
   v1.24：ColorOS 17 按钮背景与生态交互（仿照用户视频通话界面）——
   半透明磨砂玻璃底、柔和渐变、顶部边缘高光、底部虹彩折射边、
   内发光/外光晕，主按钮光泽流动+边缘发光，不认识红色玻璃同形态；
   按下从触点亮起、液体高光跟随手指（委托 pointer 追踪 --tx/--ty
   与 data-touching，滑到相邻按钮光交接，松开/取消清除）、按压弹性
   微缩松开回弹；背词主操作全套，底栏/分段/开关/刷题选项轻一档。
   只动样式与触点追踪，不改背词逻辑与进度存储。
   v1.25：ColorOS 17 按钮返工（用户真机判定 v1.24 并不跟手、差很多，
   要求所有按钮都要视频效果）——真跟手：rAF 每帧直写触点坐标零过渡，
   白热核心+饱和主题色光晕，JS 弹簧物理驱动膨起/朝指拉伸/偏移/倾斜/
   速度拖拽，松开过冲回弹，--press 随按住时长/压力增长；全覆盖所有
   button/[role=button]/链接/表单按钮与词库卡片，闪卡/弹窗背板/开屏/
   滚轮弱光跟随不形变。只动样式与触点引擎，不改逻辑与进度存储。
   v1.26：UI 动画与效果细化（参考 ColorOS 17）——光场漂移、错落
   入场、卡片流体滑入、提示揭开、进度流光、主题平滑过渡等。
   v1.27：ColorOS 16/17 系统对照改造（规范 coloros-interaction-spec.md，
   空间版两轮先行后同步）五类——①过渡：火苗/退出确认/单词小卡自触点
   弹性展开、关闭沿原路缩回，搜索流体展开+取消逆向收缩，层级旧层
   轻缩变暗，错落统一量级，底栏横滑中途可反转；②细节：轮廓光系统、
   顶底渐进模糊边缘、按压阴影随 --press 收紧、圆角统一；③样式：
   分段胶囊药丸滑块、图标瓷砖更圆、标题粗重数字等宽、主题色只染
   光晕高光选中态；④布局：底栏浮岛更透明留空、分隔线弱化、一屏
   一主按钮；⑤交互：速度感知（慢拖阻力快甩拉伸）、分段/导航/筛选
   不抬指滑选（背词判定键与刷题选项排除）、按下即亮、选中回弹同步
   轻震。新增第六主题「无界玻璃」：静置按钮无背景填充只有文字/图标，
   主按钮极淡蓝色轮廓光、不认识红色文字淡红轮廓、选中靠轮廓光、
   开关轮廓环发光旋钮；触摸玻璃显形（填充随按压渐入、触点光跟随、
   边缘高光内发光、弹性形变回弹、松开消散），覆盖全部按钮位置，
   卡片光场不变，深浅色可读；按钮逐组对齐（认识/不认识等宽等高、
   改判小钮与下一个、导航四丸、分段、开关、六主题色块 3×2），
   保存目标与取消圆角统一。只动样式与交互呈现，背词逻辑/释义/
   进度存储/今日短文/火苗/设置目标零改动，新主题选择存现有
   cet-palette 设置键、不清数据。 */
(function () {
  'use strict';

  var WORDS = window.CET_WORDS || window.WORDS || { cet4: [], cet6: [], cet4Full: [], cet6Full: [] };
  /* 四个可背词库（v1.13 起都可切换为正在背的词库）：
     精选库沿用原进度键 cet4/cet6（旧进度原样保留），完整库用新进度键 cet4Full/cet6Full，
     每库进度各自保留、切换不丢。state.bankId 记当前词库，state.level 始终与当前词库级别同步。 */
  var BANKS = [
    { id: 'cet4-core', name: '四级精选词库', short: '四级精选', level: 'cet4', core: true,
      wordsKey: 'cet4', progKey: 'cet4', desc: '四级精选核心词汇' },
    { id: 'cet6-core', name: '六级精选词库', short: '六级精选', level: 'cet6', core: true,
      wordsKey: 'cet6', progKey: 'cet6', desc: '六级精选核心词汇' },
    { id: 'cet4-full', name: '四级完整词库', short: '四级完整', level: 'cet4', core: false,
      wordsKey: 'cet4Full', progKey: 'cet4Full', desc: '官方大纲四级全部词汇' },
    { id: 'cet6-full', name: '六级完整词库', short: '六级完整', level: 'cet6', core: false,
      wordsKey: 'cet6Full', progKey: 'cet6Full', desc: '官方大纲全部词汇，含四级词汇和六级新增词' }
  ];
  function bankById(id) {
    for (var i = 0; i < BANKS.length; i++) if (BANKS[i].id === id) return BANKS[i];
    return null;
  }
  function currentBank() {
    return bankById(state.bankId) || bankById(state.level === 'cet6' ? 'cet6-core' : 'cet4-core');
  }
  var STORE_KEY = 'cetwords-v1';
  var INTERVALS = [0, 1, 2, 4, 7, 15, 30]; // 艾宾浩斯六阶段：答对后 stage+1，下次复习在 INTERVALS[新 stage] 天后；stage 6（30 天）= 已掌握
  var MAX_STAGE = 6;
  var STAGE_LABELS = ['当天', '1 天', '2 天', '4 天', '7 天', '15 天', '30 天'];
  var QUIZ_SIZE = 10;
  var APP_VERSION = '1.33';
  var DICT_WORD_COUNT = 36976; // 英汉词典（data/dict.js，ECDICT 裁剪 + v1.28 俚语/口语/网络用语扩充）词条数，与数据文件保持一致

  /* ---------- 小工具 ---------- */
  function $(sel, el) { return (el || document).querySelector(sel); }
  function $all(sel, el) { return Array.prototype.slice.call((el || document).querySelectorAll(sel)); }
  function esc(s) {
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
  function todayStr(d) {
    d = d || new Date();
    var m = d.getMonth() + 1, day = d.getDate();
    return d.getFullYear() + '-' + (m < 10 ? '0' + m : m) + '-' + (day < 10 ? '0' + day : day);
  }
  function addDays(dateStr, n) {
    var p = dateStr.split('-');
    var d = new Date(+p[0], +p[1] - 1, +p[2]);
    d.setDate(d.getDate() + n);
    return todayStr(d);
  }
  function shuffle(arr) {
    var a = arr.slice();
    for (var i = a.length - 1; i > 0; i--) {
      var j = Math.floor(Math.random() * (i + 1));
      var t = a[i]; a[i] = a[j]; a[j] = t;
    }
    return a;
  }
  /* 只抽 n 个时用部分 Fisher-Yates：大词库（5278 词）不必整表洗牌，
     点开始背词/刷题的响应更快；结果仍是均匀随机抽样。 */
  function sample(arr, n) {
    var a = arr.slice();
    var m = Math.min(Math.max(0, n), a.length);
    for (var i = 0; i < m; i++) {
      var j = i + Math.floor(Math.random() * (a.length - i));
      var t = a[i]; a[i] = a[j]; a[j] = t;
    }
    return a.slice(0, m);
  }

  /* ---------- 状态（localStorage） ---------- */
  var memFallback = null;
  function lsGet() {
    try { return window.localStorage.getItem(STORE_KEY); } catch (e) { return memFallback; }
  }
  function lsSet(v) {
    try { window.localStorage.setItem(STORE_KEY, v); } catch (e) { memFallback = v; }
  }
  function defaultState() {
    return {
      level: 'cet4',
      bankId: 'cet4-core',
      theme: 'auto', // auto | light | dark
      targets: { newWords: 35, review: 105 },
      progress: { cet4: {}, cet6: {}, cet4Full: {}, cet6Full: {} },
      days: {}
    };
  }
  /* ---------- 每日目标（v1.19）：新词滚轮档位 + 复习随新词自动 ----------
     新词 5/10/15…100，每 5 个一档；复习 = 新词 × 3（参考扇贝单词：
     只设定每日新词，复习量由记忆曲线自动生成、约为新词 2–3 倍，
     默认推荐 50 新词 + 150 复习即 1:3；原默认 35+105 正好对齐）。
     state.targets.review 仍存算好的值，今日页/会话上限等旧读取处不变。 */
  var TARGET_MIN = 5;
  var TARGET_MAX = 100;
  var TARGET_STEP = 5;
  var REVIEW_RATIO = 3;
  function snapNewWords(n) {
    n = Math.round(parseFloat(n));
    if (!isFinite(n)) return 35;
    n = Math.round(n / TARGET_STEP) * TARGET_STEP;
    return Math.max(TARGET_MIN, Math.min(TARGET_MAX, n));
  }
  function reviewForNew(n) { return snapNewWords(n) * REVIEW_RATIO; }
  /* 旧设置迁移（覆盖安装保数据）：只对齐目标数字，绝不动进度/今日计数。
     - 新词缺失/非法 → 回默认 35+105；
     - 新词超过滚轮上限 100 → 钳到 100，复习随之 300；
     - 新词是滚轮档位值（5 的倍数且 ≥5）→ 复习按 ×3 自动对齐
       （35 → 105，与迁移前一致，今日目标不改乱）；
     - 非档位旧手动值（如 33）原样保留，等用户在滚轮里保存时吸附到最近档。 */
  function normalizeTargets() {
    var tg = state.targets || {};
    var n = tg.newWords;
    if (typeof n !== 'number' || !isFinite(n)) {
      state.targets = { newWords: 35, review: 105 };
      return;
    }
    if (n > TARGET_MAX) {
      tg.newWords = TARGET_MAX;
      tg.review = TARGET_MAX * REVIEW_RATIO;
    } else if (n >= TARGET_MIN && n % TARGET_STEP === 0) {
      tg.review = n * REVIEW_RATIO;
    } else if (typeof tg.review !== 'number' || !isFinite(tg.review) || tg.review < 0) {
      tg.review = Math.max(0, Math.round(n * REVIEW_RATIO));
    }
    state.targets = tg;
  }
  /* 按每天 n 个新词，选中词库还要多少天背完（剩余未学 ÷ n，向上取整） */
  function planForNew(n) {
    var counts = bankCounts();
    var remaining = Math.max(0, counts.total - counts.learned);
    var per = Math.max(1, Math.round(parseFloat(n)) || 35);
    var days = remaining > 0 ? Math.ceil(remaining / per) : 0;
    return {
      bankShort: currentBank().short,
      remaining: remaining,
      days: days,
      finish: days > 0 ? addDays(todayStr(), days) : todayStr()
    };
  }
  function planText(n, remaining) {
    var bankShort = currentBank().short;
    if (remaining <= 0) return '「' + bankShort + '」已全部学完，继续复习巩固吧。';
    var per = Math.max(1, Math.round(parseFloat(n)) || 35);
    var days = Math.ceil(remaining / per);
    var p = addDays(todayStr(), days).split('-');
    return bankShort + '还剩 ' + remaining + ' 词未学 · 按每天 ' + per + ' 个新词，约 ' +
      days + ' 天背完，预计 ' + (+p[0]) + ' 年 ' + (+p[1]) + ' 月 ' + (+p[2]) + ' 日完成';
  }
  var state = defaultState();
  try {
    var raw = lsGet();
    if (raw) {
      var parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object') {
        state = parsed;
        state.targets = state.targets || { newWords: 35, review: 105 };
        state.progress = state.progress || {};
        BANKS.forEach(function (b) { state.progress[b.progKey] = state.progress[b.progKey] || {}; });
        state.days = state.days || {};
        state.level = state.level === 'cet6' ? 'cet6' : 'cet4';
        if (!bankById(state.bankId)) state.bankId = state.level + '-core';
        state.level = currentBank().level;
      }
    }
  } catch (e) { state = defaultState(); }
  normalizeTargets();
  migrateProgress();
  function save() {
    Object.keys(state.days || {}).forEach(function (date) {
      var e = state.days[date];
      if (!e || !e.banks) return;
      var sum = { newDone: 0, reviewDone: 0, quizTotal: 0, quizCorrect: 0 };
      Object.keys(e.banks).forEach(function (id) {
        var r = e.banks[id] || {};
        sum.newDone += r.newDone || 0;
        sum.reviewDone += r.reviewDone || 0;
        sum.quizTotal += r.quizTotal || 0;
        sum.quizCorrect += r.quizCorrect || 0;
      });
      e.newDone = sum.newDone;
      e.reviewDone = sum.reviewDone;
      e.quizTotal = sum.quizTotal;
      e.quizCorrect = sum.quizCorrect;
    });
    lsSet(JSON.stringify(state));
  }

  /* ---------- 联网：词库更新 + 每日短文（有网用联网的，没网用本地的） ---------- */
  var UPSTREAM = {
    cet4: 'https://raw.githubusercontent.com/zyronon/TypeWords/master/public/dicts/en/word/CET4_T.json',
    cet6: 'https://raw.githubusercontent.com/Kaiyiwing/qwerty-learner/master/public/dicts/CET6_T.json'
  };
  var ARTICLE_BASE = 'https://waiting-for-rain.github.io/siliuji-kaoyan-danci/data/articles/';
  var IDB_NAME = 'cetvocab-db';
  var IDB_VER = 2; // v2 新增 word_extras（近义词/短语/联想）、word_audio（v1.1 发音缓存；v1.2 起发音改 <audio> 直播，不再用该表）
  var bankHashes = {};

  /* 联网状态：在线/离线 + 最近一次同步结果（今日页显示） */
  var netInfo = { bank: '', article: '', checkedAt: '' };
  function netTime() {
    var d = new Date();
    function p(n) { return (n < 10 ? '0' : '') + n; }
    return p(d.getHours()) + ':' + p(d.getMinutes());
  }
  function netStatusLine() {
    var online = !(typeof navigator !== 'undefined' && navigator.onLine === false);
    var parts = ['联网：' + (online ? '在线' : '离线')];
    if (netInfo.bank) parts.push(netInfo.bank);
    if (netInfo.article) parts.push(netInfo.article);
    if (netInfo.checkedAt) parts.push(netInfo.checkedAt);
    return parts.join(' · ');
  }
  function refreshNetLine() {
    var el = document.getElementById('net-line');
    if (el) el.textContent = netStatusLine();
  }

  function toast(msg) {
    var t = document.getElementById('app-toast');
    if (!t) {
      t = document.createElement('div');
      t.id = 'app-toast';
      t.style.cssText = 'position:fixed;left:50%;top:calc(env(safe-area-inset-top, 0px) + 14px);transform:translate(-50%,-18px) scale(.96);opacity:0;transition:transform .42s cubic-bezier(.34,1.45,.64,1),opacity .3s ease;background:rgba(22,40,58,.92);backdrop-filter:blur(12px) saturate(1.5);-webkit-backdrop-filter:blur(12px) saturate(1.5);border:1px solid rgba(255,255,255,.22);color:#fff;padding:10px 16px;border-radius:999px;font-size:14px;z-index:99;box-shadow:inset 0 1px 0 rgba(255,255,255,.35),0 10px 28px rgba(0,0,0,.28);max-width:88vw;text-align:center;';
      document.body.appendChild(t);
    }
    t.textContent = msg;
    t.style.display = 'block';
    void t.offsetWidth;
    t.style.opacity = '1';
    t.style.transform = 'translate(-50%,0) scale(1)';
    clearTimeout(t._timer);
    t._timer = setTimeout(function () {
      t.style.opacity = '0';
      t.style.transform = 'translate(-50%,-14px) scale(.97)';
      setTimeout(function () { t.style.display = 'none'; }, 320);
    }, 3500);
  }

  function fnv1a(str) {
    var h = 0x811c9dc5;
    for (var i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
    return (h >>> 0).toString(16);
  }

  /* IndexedDB：词库缓存（banks）、文章缓存（articles）、元数据（meta）、
     单词扩展（word_extras）、发音缓存（word_audio） */
  function idbReq(store, mode, run) {
    return new Promise(function (resolve, reject) {
      if (!('indexedDB' in window)) { reject(new Error('no indexedDB')); return; }
      var openReq = window.indexedDB.open(IDB_NAME, IDB_VER);
      openReq.onupgradeneeded = function () {
        var db = openReq.result;
        if (!db.objectStoreNames.contains('banks')) db.createObjectStore('banks', { keyPath: 'level' });
        if (!db.objectStoreNames.contains('articles')) db.createObjectStore('articles', { keyPath: 'date' });
        if (!db.objectStoreNames.contains('meta')) db.createObjectStore('meta', { keyPath: 'key' });
        if (!db.objectStoreNames.contains('word_extras')) db.createObjectStore('word_extras', { keyPath: 'word' });
        if (!db.objectStoreNames.contains('word_audio')) db.createObjectStore('word_audio', { keyPath: 'key' });
      };
      openReq.onsuccess = function () {
        var db = openReq.result;
        var tx, st, req;
        try {
          tx = db.transaction(store, mode);
          st = tx.objectStore(store);
          req = run(st);
        } catch (e) { try { db.close(); } catch (_) {} reject(e); return; }
        req.onsuccess = function () { var v = req.result; try { db.close(); } catch (_) {} resolve(v); };
        req.onerror = function () { try { db.close(); } catch (_) {} reject(req.error || new Error('idb request failed')); };
        tx.onerror = function () { try { db.close(); } catch (_) {} reject(tx.error || new Error('idb tx failed')); };
      };
      openReq.onerror = function () { reject(openReq.error || new Error('idb open failed')); };
    });
  }
  function idbGet(store, key) {
    return idbReq(store, 'readonly', function (st) { return st.get(key); }).catch(function () { return undefined; });
  }
  function idbPut(store, val) {
    return idbReq(store, 'readwrite', function (st) { return st.put(val); }).catch(function () {});
  }
  /* 一次事务批量写入（分块整块缓存进 word_extras 时用） */
  function idbPutMany(store, vals) {
    return new Promise(function (resolve) {
      if (!('indexedDB' in window) || !vals.length) { resolve(); return; }
      var openReq = window.indexedDB.open(IDB_NAME, IDB_VER);
      openReq.onsuccess = function () {
        var db = openReq.result, tx, st;
        try { tx = db.transaction(store, 'readwrite'); st = tx.objectStore(store); } catch (e) { try { db.close(); } catch (_) {} resolve(); return; }
        vals.forEach(function (v) { try { st.put(v); } catch (e) {} });
        tx.oncomplete = function () { try { db.close(); } catch (_) {} resolve(); };
        tx.onerror = function () { try { db.close(); } catch (_) {} resolve(); };
      };
      openReq.onerror = function () { resolve(); };
    });
  }

  /* 上游原始词库 -> 应用内格式（与构建脚本转换规则一致，不编造内容） */
  function convertCET4(raw) {
    if (!raw || !raw.length) return null;
    var out = [];
    for (var i = 0; i < raw.length; i++) {
      var e = raw[i];
      if (!e || !e.word) continue;
      var trans = e.trans || [];
      var parts = [], pos = '';
      for (var j = 0; j < trans.length; j++) {
        var t = trans[j];
        if (!t || !t.pos) continue;
        // 跳过空释义的条目（如词形小标题 budgetary / Christianly），并去掉 [计] 这类方括号标注
        var cn = String(t.cn || '').replace(/\[[^\]]*\]/g, '').trim();
        if (!cn) continue;
        if (!pos) pos = t.pos;
        parts.push(t.pos + ' ' + cn);
      }
      var s = (e.sentences && e.sentences[0]) || null;
      out.push({
        word: e.word,
        phonetic: e.phonetic0 ? '/' + e.phonetic0 + '/' : '',
        pos: pos,
        meaning: parts.join('；'),
        example: s ? (s.c || '') : '',
        example_cn: s ? (s.cn || '') : ''
      });
    }
    out.sort(function (a, b) { return a.word.toLowerCase() < b.word.toLowerCase() ? -1 : (a.word.toLowerCase() > b.word.toLowerCase() ? 1 : 0); });
    return out;
  }
  function convertCET6(raw) {
    if (!raw || !raw.length) return null;
    var out = [];
    for (var i = 0; i < raw.length; i++) {
      var e = raw[i];
      if (!e || !e.name) continue;
      var ph = ((e.ukphone || e.usphone) || '').trim();
      var trans = e.trans || [];
      var parts = [], pos = '';
      for (var j = 0; j < trans.length; j++) {
        var t = String(trans[j] || '').trim();
        if (!t) continue;
        var m = t.match(/^(.*?)\s*\(([^()]*)\)\s*$/);
        if (m) { if (!pos) pos = m[2].trim(); parts.push(m[2].trim() + ' ' + m[1].trim()); }
        else parts.push(t);
      }
      out.push({
        word: e.name,
        phonetic: ph ? '/' + ph + '/' : '',
        pos: pos,
        meaning: parts.join('；'),
        example: '',
        example_cn: ''
      });
    }
    out.sort(function (a, b) { return a.word.toLowerCase() < b.word.toLowerCase() ? -1 : (a.word.toLowerCase() > b.word.toLowerCase() ? 1 : 0); });
    return out;
  }
  function validBank(list) {
    if (!list || list.length < 100) return false;
    var seen = {};
    for (var i = 0; i < list.length; i++) {
      var w = list[i];
      if (!w || !w.word || !w.meaning) return false;
      if (seen[w.word]) return false;
      seen[w.word] = 1;
    }
    return true;
  }

  /* 启动时先读 IndexedDB 里的词库缓存（有就替换内嵌版） */
  function loadCachedBanks() {
    return Promise.all([idbGet('banks', 'cet4'), idbGet('banks', 'cet6')]).then(function (rows) {
      var changed = false;
      rows.forEach(function (row) {
        if (row && row.level && validBank(row.words)) {
          WORDS[row.level] = row.words;
          bankHashes[row.level] = row.hash;
          changed = true;
        }
      });
      if (changed) {
        if (currentView === 'today') renderToday();
        else if (currentView === 'bank') renderBank();
      }
    }).catch(function () { /* 没缓存或 IndexedDB 不可用：静默用内嵌词库 */ });
  }

  function fetchWithTimeout(url, ms, options) {
    return new Promise(function (resolve, reject) {
      var ctrl = null, timer = null;
      try { ctrl = new AbortController(); } catch (e) {}
      if (ctrl) timer = setTimeout(function () { try { ctrl.abort(); } catch (e) {} }, ms || 20000);
      var opts = {};
      if (options) Object.keys(options).forEach(function (k) { opts[k] = options[k]; });
      if (ctrl) opts.signal = ctrl.signal;
      fetch(url, opts)
        .then(function (res) { if (timer) clearTimeout(timer); resolve(res); })
        .catch(function (err) { if (timer) clearTimeout(timer); reject(err); });
    });
  }

  /* 启动时检查上游词库更新：有网才查，每天最多一次；失败静默用本地。
     force=true 时忽略“每天一次”的限制（今日页“重新同步”按钮用） */
  function checkUpstreamUpdates(force) {
    if (typeof navigator !== 'undefined' && navigator.onLine === false) return Promise.resolve();
    return idbGet('meta', 'lastBankCheck').then(function (row) {
      if (row && row.value === todayStr() && !force) return;
      var levels = ['cet4', 'cet6'];
      var converters = { cet4: convertCET4, cet6: convertCET6 };
      return Promise.all(levels.map(function (level) {
        return fetchWithTimeout(UPSTREAM[level], 25000)
          .then(function (res) { if (!res.ok) throw new Error('http ' + res.status); return res.text(); })
          .catch(function () { return null; })
          .then(function (text) { return { level: level, text: text }; });
      })).then(function (results) {
        var updated = [];
        var jobs = [];
        var failed = 0, okCount = 0;
        results.forEach(function (r) {
          if (r.text == null) { failed += 1; return; } // 拉取失败：用本地，不报错
          okCount += 1;
          var parsed;
          try { parsed = JSON.parse(r.text); } catch (e) { return; }
          var list = converters[r.level](parsed);
          if (!validBank(list)) return;
          var hash = fnv1a(JSON.stringify(list));
          if (bankHashes[r.level] === hash) return; // 内容没变
          jobs.push(idbPut('banks', { level: r.level, hash: hash, count: list.length, words: list, updatedAt: todayStr() }).then(function () {
            WORDS[r.level] = list;
            bankHashes[r.level] = hash;
            updated.push(r.level);
          }));
        });
        return Promise.all(jobs).then(function () {
          return idbPut('meta', { key: 'lastBankCheck', value: todayStr() });
        }).then(function () {
          netInfo.checkedAt = netTime();
          if (updated.length) {
            netInfo.bank = '词库已更新（' + updated.map(function (l) { return l === 'cet4' ? '四级' : '六级'; }).join('、') + '）';
            toast(netInfo.bank);
            if (currentView === 'today') renderToday();
            else if (currentView === 'bank') renderBank();
          } else if (okCount > 0) {
            netInfo.bank = '词库已是最新';
          } else {
            netInfo.bank = '词库更新失败';
          }
          refreshNetLine();
        });
      });
    }).catch(function () { /* 静默失败：用本地词库 */ });
  }

  /* ---------- 今日短文 ---------- */
  var articleState = { mode: 'none', article: null, date: '', fromCache: false, isLatest: false, loadedFor: '' };
  var articleLoading = false; // 同一时刻只跑一条拉取链，避免重复请求
  /* 短文缓存（v1.15）：拉到文章后同时存内存、localStorage 与 IndexedDB。
     之后打开今日页、关单词弹窗都直接用缓存渲染，不再重新加载、不闪「加载中」；
     localStorage 是同步读，冷启动也能第一帧就显示缓存文章。 */
  var ARTICLE_LS_KEY = 'cet-article-cache';
  function lsArticleRead() {
    try {
      var row = JSON.parse(window.localStorage.getItem(ARTICLE_LS_KEY) || 'null');
      if (row && row.date && row.article && row.article.paragraphs && row.article.paragraphs.length) return row;
    } catch (e) {}
    return null;
  }
  function lsArticleWrite(dateStr, article) {
    try { window.localStorage.setItem(ARTICLE_LS_KEY, JSON.stringify({ date: dateStr, article: article })); } catch (e) {}
  }
  function setArticleState(mode, article, date, fromCache, isLatest) {
    articleState = { mode: mode, article: article, date: date, fromCache: !!fromCache,
      isLatest: !!isLatest, loadedFor: todayStr() };
  }
  /* 今天的文章已在手（内存或同步缓存）：之后一律直接用，不再联网重拉 */
  function todayArticleCached() {
    var t = todayStr();
    if (articleState.mode === 'article' && articleState.date === t) return true;
    var row = lsArticleRead();
    return !!(row && row.date === t);
  }
  function articleUrl(dateStr, bust) {
    return ARTICLE_BASE + dateStr + '.json' + (bust ? '?t=' + Date.now() : '');
  }
  /* 今日短文正文：每个英文单词都可点，点开在当前页弹小单词卡（只有发音和释义）；
     今日新词（目标词）加粗标示。只在今日短文里做，词库列表等其他地方不加。 */
  function highlightWords(text, words) {
    var targets = {};
    (words || []).forEach(function (w) { if (w) targets[String(w).toLowerCase()] = true; });
    return String(text || '').split(/([A-Za-z][A-Za-z'\-]*)/g).map(function (part) {
      if (/^[A-Za-z][A-Za-z'\-]*$/.test(part)) {
        var cls = targets[part.toLowerCase()] ? 'article-word hl' : 'article-word';
        return '<span class="' + cls + '" data-article-word="' + esc(part) + '" role="button" tabindex="0" ' +
          'aria-label="查看 ' + esc(part) + ' 的详情">' + esc(part) + '</span>';
      }
      return esc(part);
    }).join('');
  }
  /* 在四个词库里找词条（当前词库优先）；找不到返回 null */
  function findWordEntry(word) {
    var needle = String(word || '').toLowerCase().replace(/'s$/, '');
    var order = [currentBank()].concat(BANKS.filter(function (b) { return b.id !== currentBank().id; }));
    for (var i = 0; i < order.length; i++) {
      var list = WORDS[order[i].wordsKey] || [];
      for (var j = 0; j < list.length; j++) {
        if (list[j].word && list[j].word.toLowerCase() === needle) return list[j];
      }
    }
    return null;
  }
  /* 词形还原候选（v1.17）：exciting/studies/running/children 这类变形先还原
     到原形再查。返回候选数组，原词在最前、去重；规则只生成候选，
     是否命中由词库/词典里有没有该词决定，生成错了也不会显示错释义。 */
  var IRREGULAR_LEMMA = {
    went: 'go', gone: 'go', children: 'child', men: 'man', women: 'woman',
    feet: 'foot', teeth: 'tooth', mice: 'mouse', geese: 'goose',
    better: 'good', best: 'good', worse: 'bad', worst: 'bad',
    was: 'be', were: 'be', been: 'be', has: 'have', had: 'have',
    does: 'do', did: 'do', done: 'do', said: 'say', took: 'take', taken: 'take',
    saw: 'see', seen: 'see', came: 'come', gave: 'give', given: 'give',
    found: 'find', thought: 'think', brought: 'bring', bought: 'buy',
    taught: 'teach', caught: 'catch', left: 'leave', felt: 'feel',
    kept: 'keep', slept: 'sleep', met: 'meet', sat: 'sit', stood: 'stand',
    understood: 'understand', wrote: 'write', written: 'write',
    spoke: 'speak', spoken: 'speak', broke: 'break', broken: 'break',
    chose: 'choose', chosen: 'choose', drove: 'drive', driven: 'drive',
    ate: 'eat', eaten: 'eat', fell: 'fall', grew: 'grow', grown: 'grow',
    knew: 'know', known: 'know', threw: 'throw', thrown: 'throw',
    wore: 'wear', worn: 'wear', began: 'begin', begun: 'begin',
    drank: 'drink', drunk: 'drink', sang: 'sing', sung: 'sing',
    swam: 'swim', ran: 'run', won: 'win', lost: 'lose', paid: 'pay',
    sent: 'send', built: 'build', spent: 'spend', heard: 'hear',
    held: 'hold', told: 'tell', became: 'become', forgot: 'forget',
    forgotten: 'forget', got: 'get', gotten: 'get', made: 'make',
    lives: 'life', wives: 'wife', knives: 'knife', leaves: 'leaf',
    wolves: 'wolf', halves: 'half', selves: 'self', loaves: 'loaf'
  };
  function lemmaCandidates(word) {
    var w = String(word || '').toLowerCase().replace(/'s$/, '').replace(/'$/, '');
    var out = [], seen = {};
    function add(c) {
      if (c && c.length >= 2 && !seen[c]) { seen[c] = 1; out.push(c); }
    }
    function undouble(s) {
      return /([bcdfghjklmnpqrstvwxz])\1$/.test(s) ? s.slice(0, -1) : null;
    }
    add(w);
    if (IRREGULAR_LEMMA[w]) add(IRREGULAR_LEMMA[w]);
    if (/ying$/.test(w)) add(w.slice(0, -4) + 'ie');            // lying -> lie
    if (/ies$/.test(w)) add(w.slice(0, -3) + 'y');              // studies -> study
    if (/ied$/.test(w)) add(w.slice(0, -3) + 'y');              // studied -> study
    if (/ier$/.test(w)) add(w.slice(0, -3) + 'y');              // happier -> happy
    if (/iest$/.test(w)) add(w.slice(0, -4) + 'y');             // happiest -> happy
    if (/ily$/.test(w)) add(w.slice(0, -3) + 'y');              // happily -> happy
    if (/ing$/.test(w)) {
      var stem = w.slice(0, -3);
      add(stem + 'e');                                          // exciting -> excite
      add(undouble(stem));                                      // running -> run
      add(stem);                                                // reading -> read
    }
    if (/ed$/.test(w)) {
      add(w.slice(0, -1));                                      // loved -> love
      add(undouble(w.slice(0, -2)));                            // stopped -> stop
      add(w.slice(0, -2));                                      // played -> play
    }
    if (/ves$/.test(w)) { add(w.slice(0, -3) + 'f'); add(w.slice(0, -3) + 'fe'); }
    if (/es$/.test(w)) add(w.slice(0, -2));                     // watches -> watch, goes -> go
    if (/s$/.test(w) && !/ss$/.test(w)) add(w.slice(0, -1));    // cats -> cat
    if (/est$/.test(w)) { add(undouble(w.slice(0, -3))); add(w.slice(0, -3)); add(w.slice(0, -3) + 'e'); }
    if (/er$/.test(w)) { add(undouble(w.slice(0, -2))); add(w.slice(0, -2)); add(w.slice(0, -2) + 'e'); }
    if (/ly$/.test(w)) add(w.slice(0, -2));                     // quickly -> quick
    if (/iness$/.test(w)) add(w.slice(0, -5) + 'y');            // happiness -> happy
    if (/ness$/.test(w)) add(w.slice(0, -4));                   // kindness -> kind
    return out;
  }
  /* 英汉词典精确查词（二分查找，词典未加载时返回 null） */
  function dictExact(word) {
    if (!dictEntries) return null;
    var lo = 0, hi = dictEntries.length;
    while (lo < hi) {
      var mid = (lo + hi) >> 1;
      if (dictEntries[mid][0] < word) lo = mid + 1; else hi = mid;
    }
    return (lo < dictEntries.length && dictEntries[lo][0] === word) ? dictEntries[lo] : null;
  }
  /* 短文点词查释义（v1.17）：按候选顺序（原词 -> 还原原形）逐个在四库与
     英汉词典里找，先命中先用；命中条目没音标时再从其余候选补音标。
     词典还没加载时返回 null，由调用方懒加载后重试。 */
  function lookupArticleWord(word) {
    var cands = lemmaCandidates(word);
    var hit = null;
    for (var i = 0; i < cands.length && !hit; i++) {
      var bankEntry = findWordEntry(cands[i]);
      if (bankEntry) {
        hit = { phonetic: bankEntry.phonetic || '', pos: bankEntry.pos || '', meaning: bankEntry.meaning || '' };
        break;
      }
      var dictEntry = dictExact(cands[i]);
      if (dictEntry) {
        hit = { phonetic: dictEntry[1] || '', pos: '', meaning: dictEntry[2] || '' };
        break;
      }
    }
    if (hit && !hit.phonetic) {
      for (var j = 0; j < cands.length; j++) {
        var b2 = findWordEntry(cands[j]);
        if (b2 && b2.phonetic) { hit.phonetic = b2.phonetic; break; }
        var d2 = dictExact(cands[j]);
        if (d2 && d2[1]) { hit.phonetic = d2[1]; break; }
      }
    }
    return hit;
  }
  /* 点短文里的词 -> 当前页小弹窗（v1.15）：只有发音和释义，其他都不要；
     不跳转、不重渲染文章，关弹窗后文章与滚动位置原样保留。
     v1.17：四库查不到的词回退英汉词典（含词形还原）显示释义，
     不再轻易出现「暂无释义」；词典未加载时先弹卡片、加载完原地补释义。 */
  var articleWordOpen = false;
  var articleWordToken = 0;
  function closeArticleWord() {
    var m = document.getElementById('article-word-modal');
    if (m && m.parentNode) m.parentNode.removeChild(m);
    syncLayerRecede();
    articleWordOpen = false;
    articleWordToken += 1;
    stopAudio();
  }
  function openArticleWord(word) {
    var title = String(word || '').toLowerCase();
    var hit = lookupArticleWord(word);
    var entry = hit ? {
      word: title, phonetic: hit.phonetic, pos: hit.pos, meaning: hit.meaning
    } : {
      word: title, phonetic: '', pos: '',
      meaning: dictEntries ? '这个词不在四级 / 六级词库里，暂无释义，可以听发音。' : '正在查词典…'
    };
    closeArticleWord();
    var token = articleWordToken;
    var overlay = document.createElement('div');
    overlay.className = 'modal-overlay';
    overlay.id = 'article-word-modal';
    overlay.innerHTML =
      '<div class="modal-card article-word-card" role="dialog" aria-modal="true" aria-label="' + esc(entry.word) + ' 的发音和释义">' +
      '<button class="article-word-close" id="btn-aw-close" type="button" aria-label="关闭">✕</button>' +
      '<div class="article-word-title">' + esc(entry.word) + '</div>' +
      '<div class="article-word-ph" id="aw-ph"' + (entry.phonetic ? '' : ' style="display:none"') + '>' + esc(entry.phonetic || '') + '</div>' +
      '<div class="article-word-audio">' +
        '<button class="audio-btn" id="btn-aw-audio-us" type="button">▶ 美式</button>' +
        '<button class="audio-btn" id="btn-aw-audio-uk" type="button">▶ 英式</button>' +
      '</div>' +
      '<p class="article-word-meaning" id="aw-meaning">' + esc(coreMeaningText(entry)).replace(/\n/g, '<br>') + '</p>' +
      '</div>';
    document.body.appendChild(overlay);
    articleWordOpen = true;
    applyOriginPop(overlay);
    overlay.addEventListener('click', function (ev) {
      if (ev.target === overlay) requestOriginClose(overlay, closeArticleWord);
    });
    document.getElementById('btn-aw-close').addEventListener('click', function () {
      requestOriginClose(overlay, closeArticleWord);
    });
    document.getElementById('btn-aw-audio-us').addEventListener('click', function () { playSingleAccent(entry.word, 2); });
    document.getElementById('btn-aw-audio-uk').addEventListener('click', function () { playSingleAccent(entry.word, 1); });
    playWordAudio(entry.word);
    if (!hit && !dictEntries) {
      // 词典还没加载：懒加载后原地补释义（弹窗已关或已换词则不补）
      loadDict().then(function () {
        if (!articleWordOpen || token !== articleWordToken) return;
        var retry = lookupArticleWord(word);
        var phEl = document.getElementById('aw-ph');
        var meaningEl = document.getElementById('aw-meaning');
        if (!meaningEl) return;
        if (retry) {
          if (phEl && retry.phonetic) { phEl.textContent = retry.phonetic; phEl.style.display = ''; }
          meaningEl.innerHTML = esc(coreMeaningText(retry)).replace(/\n/g, '<br>');
        } else {
          meaningEl.textContent = '这个词不在四级 / 六级词库里，暂无释义，可以听发音。';
        }
      }).catch(function () {
        if (!articleWordOpen || token !== articleWordToken) return;
        var meaningEl = document.getElementById('aw-meaning');
        if (meaningEl) meaningEl.textContent = '这个词不在四级 / 六级词库里，暂无释义，可以听发音。';
      });
    }
  }
  /* 今日学习完成判定（短文生成门禁）：新词目标达成，且（复习目标达成 或 当天无到期词） */
  function studyComplete() {
    var rec = dayRec(todayStr());
    var newDone = rec.newDone >= state.targets.newWords;
    var reviewDone = rec.reviewDone >= state.targets.review;
    return newDone && (reviewDone || dueCount() === 0);
  }
  /* 今日任务全部完成（主按钮禁用条件，v1.20 扇贝式）：新词目标达成，
     且复习目标达成或当天已无到期词（不认识的词次日到期，不挡今天收尾） */
  function allDone() {
    return studyComplete();
  }
  /* 拉取某日短文并写入缓存；失败返回 null */
  function fetchArticleForDate(dateStr, bust) {
    return fetchWithTimeout(articleUrl(dateStr, bust), 10000)
      .then(function (res) { if (!res.ok) throw new Error('http ' + res.status); return res.json(); })
      .then(function (a) {
        if (!a || !a.paragraphs || !a.paragraphs.length) throw new Error('bad article');
        lsArticleWrite(dateStr, a);
        return idbPut('articles', { date: dateStr, article: a, fetchedAt: Date.now() }).then(function () { return a; });
      })
      .catch(function () { return null; });
  }
  /* 读 IndexedDB 里全部缓存文章（按日期倒序） */
  function idbAllArticles() {
    return new Promise(function (resolve) {
      if (!('indexedDB' in window)) { resolve([]); return; }
      var openReq = window.indexedDB.open(IDB_NAME, IDB_VER);
      openReq.onsuccess = function () {
        var db = openReq.result, rows = [];
        try {
          var tx = db.transaction('articles', 'readonly');
          var req = tx.objectStore('articles').getAll();
          req.onsuccess = function () { rows = req.result || []; try { db.close(); } catch (_) {} resolve(rows); };
          req.onerror = function () { try { db.close(); } catch (_) {} resolve([]); };
        } catch (e) { try { db.close(); } catch (_) {} resolve([]); }
      };
      openReq.onerror = function () { resolve([]); };
    });
  }
  /* 今日短文实时上报与拉取（v1.21 起，v1.22 中转换 ntfy）：背完今日单词后把当天新词上报到
     中转服务触发生成，随后轮询拉取今日短文；每天只上报一次（成功才写
     localStorage 标记），失败完全静默（中转未上线/离线都不报错不弹窗），
     下次打开今日页或背完时可重试（两次自动尝试至少间隔约 1 分钟，
     避免高频重试）。上报词表先过滤掉不符合单 token 规格的词条（如
     according to、baby boom、ought to、résumé 这类短语/带音标词，
     中转校验每词须匹配 /^[a-z][a-z'-]*$/），其余词照常上报，
     过滤后为空则不上报。没背完不触发，今日页保持显示上一篇并标注日期；
     每天 22:00 左右的定时发布与原有拉取行为保留作兜底。
     频道名：源码里只写占位符（仓库与 Pages 公开），正式安装包打包时
     把占位符替换为随机频道名；占位符状态下上报发往不存在的频道、
     静默降级靠定时兜底。接收侧强校验（日期窗口/词数/词库内真词/
     每天只处理第一份），频道名被提取也刷不动生成额度。 */
  var ARTICLE_RELAY_URL = 'https://ntfy.envs.net/__NTFY_TOPIC__';
  var ARTICLE_POLL_INTERVAL_MS = 30000; // 轮询间隔约 30 秒
  var ARTICLE_POLL_MAX_MS = 10 * 60 * 1000; // 最多轮询约 10 分钟
  var ARTICLE_REPORT_RETRY_MS = 60000; // 自动重试最小间隔，防高频打扰
  var articleReportInFlight = false;
  var articleReportAttemptAt = 0;
  var articleGenerating = false; // 已上报/上报中且今日短文未到：短文区显示生成提示
  var articlePollTimer = null;
  var articlePollDeadline = 0;
  var articleReportedMemory = {}; // localStorage 不可用时的会话内标记兜底
  function articleReportedKey(dateStr) { return 'cet-article-reported-' + dateStr; }
  function articleReported(dateStr) {
    if (articleReportedMemory[dateStr]) return true;
    try { return !!window.localStorage.getItem(articleReportedKey(dateStr)); } catch (e) { return false; }
  }
  function markArticleReported(dateStr) {
    articleReportedMemory[dateStr] = true;
    try { window.localStorage.setItem(articleReportedKey(dateStr), '1'); } catch (e) {}
  }
  /* 当天新词顺序表：新词首次判定时按顺序追加到 state.days[今天].newWordList
     （去重、上限 60，随 save 持久化）；改判/取消走快照回滚同步恢复该表。 */
  function recordTodayNewWord(word) {
    var t = todayStr();
    dayRec(t); // 确保当天记录与分库计数结构存在
    var e = state.days[t];
    if (!Array.isArray(e.newWordList)) e.newWordList = [];
    if (e.newWordList.indexOf(word) === -1 && e.newWordList.length < 60) {
      e.newWordList.push(word);
    }
  }
  /* 上报词表：优先当天顺序表；旧数据无此字段（或为空）时回退为
     四库进度中 firstSeen 为今天的词。去重、上限 60。 */
  function todayNewWords(dateStr) {
    var e = state.days[dateStr];
    var list = (e && Array.isArray(e.newWordList)) ? e.newWordList : null;
    var out = [], seen = {};
    function add(w) {
      if (w && !seen[w] && out.length < 60) { seen[w] = 1; out.push(w); }
    }
    if (list && list.length) {
      list.forEach(add);
      return out;
    }
    BANKS.forEach(function (b) {
      var prog = state.progress[b.progKey] || {};
      Object.keys(prog).forEach(function (w) {
        if (prog[w] && prog[w].firstSeen === dateStr) add(w);
      });
    });
    return out;
  }
  function stopArticlePolling() {
    if (articlePollTimer) { clearTimeout(articlePollTimer); articlePollTimer = null; }
  }
  /* 轮询拉取一次今日短文（带 bust 防缓存）；拉到即缓存（fetchArticleForDate
     内已写 localStorage + IndexedDB）并刷新今日页短文区。 */
  function pollTodayArticleOnce() {
    var t = todayStr();
    if (todayArticleCached()) {
      articleGenerating = false;
      stopArticlePolling();
      return Promise.resolve(true);
    }
    return fetchArticleForDate(t, true).then(function (a) {
      if (!a) return false;
      setArticleState('article', a, t, false, false);
      articleGenerating = false;
      stopArticlePolling();
      netInfo.article = '短文已拉到';
      netInfo.checkedAt = netTime();
      renderArticleView();
      return true;
    }).catch(function () { return false; });
  }
  function scheduleArticlePoll() {
    if (articlePollTimer) return;
    if (Date.now() >= articlePollDeadline) {
      // 轮询满约 10 分钟仍未生成：停轮询、撤生成提示，靠 22:00 定时发布兜底
      articleGenerating = false;
      renderArticleView();
      return;
    }
    articlePollTimer = setTimeout(function () {
      articlePollTimer = null;
      if (typeof document !== 'undefined' && document.hidden) { stopArticlePolling(); return; }
      pollTodayArticleOnce().then(function (found) {
        if (!found) scheduleArticlePoll();
      });
    }, ARTICLE_POLL_INTERVAL_MS);
    if (articlePollTimer && articlePollTimer.unref) articlePollTimer.unref();
  }
  function startArticlePolling() {
    if (todayArticleCached()) { articleGenerating = false; stopArticlePolling(); return; }
    articleGenerating = true;
    if (!articlePollDeadline || Date.now() >= articlePollDeadline) {
      articlePollDeadline = Date.now() + ARTICLE_POLL_MAX_MS;
    }
    scheduleArticlePoll();
    renderArticleView(); // 等待提示立即上屏（上一篇内容保留）
  }
  /* 触发检查：今日学习完成、短文未缓存、新词不少于 3 个时上报；
     已上报过则只恢复轮询拉取。forceRetry=true 时忽略重试间隔
     （用户手动点「重新拉取」）。全程静默，绝不弹窗。 */
  function maybeReportTodayArticle(forceRetry) {
    var t = todayStr();
    var allWords = todayNewWords(t);
    // 过滤不符合中转单 token 规格的词条（短语/带音标词），其余照常上报
    var words = allWords.filter(function (w) { return /^[a-z][a-z'-]*$/.test(w); });
    if (!studyComplete() || todayArticleCached() || allWords.length < 3 || !words.length) {
      return Promise.resolve(false);
    }
    if (articleReported(t)) {
      startArticlePolling();
      return Promise.resolve(true);
    }
    if (articleReportInFlight) return Promise.resolve(false);
    var now = Date.now();
    if (!forceRetry && articleReportAttemptAt && now - articleReportAttemptAt < ARTICLE_REPORT_RETRY_MS) {
      return Promise.resolve(false);
    }
    articleReportAttemptAt = now;
    articleReportInFlight = true;
    articleGenerating = true;
    renderArticleView();
    return fetchWithTimeout(ARTICLE_RELAY_URL, 10000, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ date: t, words: words.slice(0, 60) })
    }).then(function (res) {
      if (!res || !res.ok) throw new Error('relay http ' + (res && res.status));
      markArticleReported(t); // 成功才写标记，每天只上报一次
      articleReportInFlight = false;
      startArticlePolling();
      return true;
    }).catch(function () {
      // 中转未上线/离线/被拒：一律静默降级，不写标记，下次可重试
      articleReportInFlight = false;
      articleGenerating = false;
      renderArticleView();
      return false;
    });
  }
  /* 短文加载（缓存优先，绝不编造）：今天的文章一旦拉到就缓存下来，之后打开
     今日页/关弹窗都直接用缓存，不再重新加载、不闪「加载中」；只有手动
     「换一篇 / 重新拉取」(force) 才重新联网。今天的还没发布时先显示最近一篇
     （缓存或往前 7 天已发布），并在后台静默探一次今天的，探到即缓存并换上。 */
  function loadArticle(force) {
    var t = todayStr();
    var online = !(typeof navigator !== 'undefined' && navigator.onLine === false);
    // 1) 内存里就是今天的文章：直接渲染，零请求
    if (!force && articleState.mode === 'article' && articleState.date === t) {
      articleGenerating = false;
      stopArticlePolling();
      renderArticleView();
      return;
    }
    // 2) localStorage 同步缓存就是今天的文章：直接渲染，零请求
    if (!force) {
      var lsRow = lsArticleRead();
      if (lsRow && lsRow.date === t) {
        articleGenerating = false;
        stopArticlePolling();
        setArticleState('article', lsRow.article, t, true, false);
        netInfo.article = '短文用的缓存';
        netInfo.checkedAt = netTime();
        renderArticleView();
        return;
      }
      // 内存/同步缓存里有最近一篇：先原样显示（不闪加载中），下面再静默探今天的
      if (articleState.mode === 'article' && articleState.article) {
        renderArticleView();
      } else if (lsRow) {
        setArticleState('article', lsRow.article, lsRow.date, true, true);
        renderArticleView();
      }
    }
    if (articleLoading) return;
    function showStates() {
      setArticleState('none', null, t, false, false);
      netInfo.article = '短文未拉到';
      netInfo.checkedAt = netTime();
      renderArticleView();
    }
    function useCached() {
      return idbGet('articles', t).then(function (row) {
        if (row && row.article && row.article.paragraphs && row.article.paragraphs.length) {
          articleGenerating = false;
          stopArticlePolling();
          lsArticleWrite(t, row.article);
          setArticleState('article', row.article, t, true, false);
          netInfo.article = '短文用的缓存';
          netInfo.checkedAt = netTime();
          renderArticleView();
          return true;
        }
        return idbAllArticles().then(function (rows) {
          rows.sort(function (a, b) { return (a.date || '') < (b.date || '') ? 1 : -1; });
          var latest = rows[0];
          if (latest && latest.article && latest.article.paragraphs && latest.article.paragraphs.length) {
            lsArticleWrite(latest.date, latest.article);
            setArticleState('article', latest.article, latest.date, true, true);
            netInfo.article = '短文用的缓存';
            netInfo.checkedAt = netTime();
            renderArticleView();
            return true;
          }
          if (articleState.mode !== 'article') showStates();
          return false;
        });
      }).catch(function () { if (articleState.mode !== 'article') showStates(); });
    }
    if (!online) { articleLoading = true; useCached().then(done, done); return; }
    articleLoading = true;
    function done() { articleLoading = false; }
    fetchArticleForDate(t, force).then(function (a) {
      if (a) {
        articleGenerating = false;
        stopArticlePolling();
        setArticleState('article', a, t, false, false);
        netInfo.article = '短文已拉到';
        netInfo.checkedAt = netTime();
        renderArticleView();
        done();
        return;
      }
      // 今天的文件还没发布：往前探最近 7 天（v1.28 修复：即使已有缓存篇
      // 在显示也要探——补发的旧篇如昨天的短文今早才发布时，探到比缓存
      // 更新的就换上并更新缓存；探不到保留缓存显示，不闪烁）
      var showingDate = (!force && articleState.mode === 'article' && articleState.article)
        ? articleState.date : '';
      var chain = Promise.resolve(null);
      for (var back = 1; back <= 7; back++) {
        (function (d) {
          chain = chain.then(function (found) {
            if (found) return found;
            if (showingDate && d <= showingDate) return null; // 不比缓存新，不用探
            return fetchArticleForDate(d, false).then(function (aa) { return aa ? { article: aa, date: d } : null; });
          });
        })(addDays(t, -back));
      }
      chain.then(function (found) {
        if (found) {
          setArticleState('article', found.article, found.date, false, true);
          netInfo.article = '短文用的最近一篇';
          netInfo.checkedAt = netTime();
          renderArticleView();
          done();
        } else if (showingDate) {
          // 探不到更新的：保留缓存篇原样显示，不重渲染、不闪烁
          netInfo.article = '短文用的最近一篇';
          netInfo.checkedAt = netTime();
          refreshNetLine();
          done();
        } else {
          useCached().then(done, done);
        }
      });
    });
  }
  /* 今日短文嵌在今日页内展示：渲染进 #article-sec；用户已离开今日页时不写回 */
  function renderArticleView() {
    var sec = document.getElementById('article-sec');
    if (!sec) return;
    var t = articleState.date;
    var html = '';
    if (articleState.mode === 'article' && articleState.article) {
      var a = articleState.article;
      var words = a.words || [];
      var paras = a.paragraphs.map(function (p) { return '<p>' + highlightWords(p, words) + '</p>'; }).join('');
      var chips = words.map(function (w) { return '<button class="chip" type="button" data-article-word="' + esc(w) + '" aria-label="查看 ' + esc(w) + ' 的详情">' + esc(w) + '</button>'; }).join('');
      var trans = a.translation;
      var transHtml = '';
      if (trans) {
        var segs = Array.isArray(trans) ? trans : String(trans).split('\n');
        transHtml = '<button class="btn secondary block" id="btn-trans">看中文译文</button>' +
          '<div id="article-trans" style="display:none">' + segs.map(function (s) { return '<p>' + esc(s) + '</p>'; }).join('') + '</div>';
      }
      html += '<div class="card article-body">' +
        secHeadHtml('book', 'amber', '今日短文 · ' + esc(t)) +
        (a.title ? '<p class="article-title"><b>' + esc(a.title) + '</b></p>' : '') +
        paras +
        '<p class="muted article-tap-hint">点文中任意单词，查看它的发音和释义。</p>' +
        (chips ? '<div class="tag-row" aria-label="文中用到的今日新词，共 ' + words.length + ' 个">' + chips + '</div>' : '') +
        transHtml +
        '</div>' +
        (articleGenerating && articleState.isLatest
          ? '<p class="muted article-generating">短文生成中，稍等片刻会自动出现。</p>' : '') +
        (articleState.isLatest ? '<p class="muted">今天的短文还没发布，这是最近一篇（' + esc(t) + '）。</p>' : '') +
        (articleState.fromCache && articleState.isLatest ? '<p class="muted">这是缓存的文章，今天的短文发布后会自动换上。</p>' : '') +
        '<button class="btn block" id="btn-new-article">换一篇</button>';
    } else {
      var rec = dayRec(todayStr());
      var complete = studyComplete();
      var newWords = todayNewWords(todayStr());
      var note = '';
      var extraBtn = '';
      if (!complete) {
        note = '今天的单词还没学完。等今天的新词和复习都学完，这里会自动用今天新学的全部单词生成一篇短文，一个词都不会落下。' +
          (rec.newDone > 0 ? '（已新学 ' + rec.newDone + ' 个词）' : '');
        extraBtn = '<button class="btn secondary block" id="btn-go-learn">去背词</button>';
      } else if (newWords.length < 3) {
        note = '今天的单词学完了，不过新学的词太少（' + newWords.length + ' 个），还写不出一篇短文。';
        extraBtn = '<button class="btn secondary block" id="btn-go-learn">去背词</button>';
      } else if (articleGenerating) {
        note = '今天的新词都学完了，一共 ' + newWords.length + ' 个。短文生成中，稍等片刻会自动出现；每天 22:00 左右的定时发布也会作兜底。';
        extraBtn = '<button class="btn block" id="btn-retry-article">重新拉取</button>';
      } else {
        note = '今天的新词都学完了，一共 ' + newWords.length + ' 个。背完后短文会自动生成并推送到这里，稍等片刻会自动出现；若暂时没出现，每天 22:00 左右的定时发布会作兜底。';
        extraBtn = '<button class="btn block" id="btn-retry-article">重新拉取</button>';
      }
      html += '<div class="card">' + secHeadHtml('book', 'amber', '今日短文 · ' + esc(t)) + '<div class="empty">' + esc(note) + '</div></div>' + extraBtn;
    }
    sec.innerHTML = html;
    refreshNetLine();
    $all('[data-article-word]', sec).forEach(function (el) {
      el.addEventListener('click', function () { openArticleWord(el.getAttribute('data-article-word')); });
      el.addEventListener('keydown', function (ev) {
        if (ev.key === 'Enter' || ev.key === ' ') {
          ev.preventDefault();
          openArticleWord(el.getAttribute('data-article-word'));
        }
      });
    });
    var tb = document.getElementById('btn-trans');
    if (tb) tb.addEventListener('click', function () {
      var d = document.getElementById('article-trans');
      var show = d.style.display === 'none';
      d.style.display = show ? '' : 'none';
      tb.textContent = show ? '收起译文' : '看中文译文';
    });
    var nb = document.getElementById('btn-new-article');
    if (nb) nb.addEventListener('click', function () {
      var online = !(typeof navigator !== 'undefined' && navigator.onLine === false);
      if (online) { loadArticle(true); }
      else { toast('离线，暂时拉不到新短文'); }
    });
    var rb = document.getElementById('btn-retry-article');
    if (rb) rb.addEventListener('click', function () {
      maybeReportTodayArticle(true); // 手动重试：上报未成功时可立即再报
      loadArticle(true);
    });
    var gb = document.getElementById('btn-go-learn');
    if (gb) gb.addEventListener('click', function () { startDaily(); });
  }

  /* 今日页“重新同步”用的短文探测：只拉取并记录结果、缓存，不切换页面 */
  function probeArticle() {
    var t = todayStr();
    if (todayArticleCached()) {
      netInfo.article = '短文已缓存';
      netInfo.checkedAt = netTime();
      refreshNetLine();
      return;
    }
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      netInfo.article = '短文未拉到（离线）';
      netInfo.checkedAt = netTime();
      refreshNetLine();
      return;
    }
    fetchArticleForDate(t, true)
      .then(function (a) {
        if (a) setArticleState('article', a, t, false, false);
        netInfo.article = a ? '短文已拉到' : '短文未拉到';
        netInfo.checkedAt = netTime();
        refreshNetLine();
      })
      .catch(function () {
        netInfo.article = '短文未拉到';
        netInfo.checkedAt = netTime();
        refreshNetLine();
      });
  }

  /* ---------- 有道扩展：近义词 / 相关短语 / 单词联想（联网获取 + 缓存，绝不编造） ---------- */
  var YOUDAO_JSONAPI = 'https://dict.youdao.com/jsonapi?q=';
  var YOUDAO_DICTVOICE = 'https://dict.youdao.com/dictvoice?audio='; // type=1 英式，type=2 美式（有道 simple 字段自带 ukspeech/usspeech 证实）

  function posKey(pos) { return String(pos || '').replace(/[^a-z]/gi, '').toLowerCase(); }
  function posMatch(a, b) {
    a = posKey(a); b = posKey(b);
    if (!a || !b) return false;
    if (a === b) return true;
    var va = (a === 'v' || a === 'vt' || a === 'vi');
    var vb = (b === 'v' || b === 'vt' || b === 'vi');
    return va && vb;
  }
  function sortSynonymsByPos(synonyms, wordPos) {
    var match = [], rest = [];
    synonyms.forEach(function (s) {
      if (posMatch(s.pos, wordPos)) match.push(s); else rest.push(s);
    });
    return match.concat(rest);
  }

  /* 有道 jsonapi 原始结果 -> 应用内格式；字段缺失就留空，不编造 */
  function parseYoudaoExtras(word, d) {
    var ex = { word: word, source: 'web', synonyms: [], phrases: [], assoc: null, uk_ph: '', us_ph: '' };
    if (!d || typeof d !== 'object') return ex;
    try {
      var synos = (d.syno && d.syno.synos) || [];
      synos.forEach(function (entry) {
        var s = entry && entry.syno;
        if (!s) return;
        var words = (s.ws || []).map(function (x) { return x && x.w; }).filter(function (x) { return !!x; });
        if (!words.length) return;
        ex.synonyms.push({ pos: s.pos || '', tran: s.tran || '', words: words.slice(0, 8) });
      });
    } catch (e) {}
    try {
      var phrs = (d.phrs && d.phrs.phrs) || [];
      phrs.forEach(function (entry) {
        var ph = entry && entry.phr;
        if (!ph) return;
        var head = ph.headword && ph.headword.l && ph.headword.l.i;
        var tr = ph.trs && ph.trs[0] && ph.trs[0].tr && ph.trs[0].tr.l && ph.trs[0].tr.l.i;
        if (!head) return;
        ex.phrases.push({ phrase: head, trans: tr || '' });
      });
      ex.phrases = ex.phrases.slice(0, 8);
    } catch (e) {}
    try {
      var hm = d.wordMnemonic && d.wordMnemonic.homophoneMnemonics && d.wordMnemonic.homophoneMnemonics[0];
      if (hm && hm.story) {
        ex.assoc = {
          story: hm.story,
          segments: (hm.segments || []).map(function (seg) {
            return { letters: seg.letters || '', association: seg.association || '' };
          }).filter(function (x) { return !!x.letters; })
        };
      }
    } catch (e) {}
    try {
      var sw = d.simple && d.simple.word && d.simple.word[0];
      if (sw) { ex.us_ph = sw.usphone || ''; ex.uk_ph = sw.ukphone || ''; }
    } catch (e) {}
    return ex;
  }

  /* 扩展数据分块：服务端先拉有道 jsonapi，再按词库顺序每 500 词一块发到 GitHub Pages
     （data/extras/，Pages 带 CORS *，浏览器可直接拉）；分块字段格式见 README。
     查词流程：IndexedDB 缓存 -> 对应分块（整块缓存）-> 直连有道（浏览器里会 403，仅保留代码路径） */
  var EXTRAS_BASE = 'https://waiting-for-rain.github.io/siliuji-kaoyan-danci/data/extras/';
  var EXTRAS_CHUNK = 500;
  var chunkCache = {}; // 文件名 -> Promise（同一分块一次会话只拉一次；拉失败不缓存，下次重试）

  /* 分块文件里的词条 -> 应用内格式（与 parseYoudaoExtras 的输出形状一致） */
  function toExtrasRecord(word, words) {
    if (!words || !words[word]) return null;
    var e = words[word] || {};
    return { word: word, source: 'pages',
      synonyms: e.synonyms || [], phrases: e.phrases || [],
      assoc: e.association || null, uk_ph: '', us_ph: '', fetchedAt: Date.now() };
  }
  /* 按单词在当前级别词库里的下标算所在分块 */
  function extrasChunkFile(word) {
    var list = WORDS[state.level] || []; // 分块只覆盖精选库，按精选库下标定位
    var idx = -1;
    for (var i = 0; i < list.length; i++) { if (list[i].word === word) { idx = i; break; } }
    if (idx < 0) return null;
    var n = Math.floor(idx / EXTRAS_CHUNK);
    return (state.level === 'cet6' ? 'cet6-' : 'cet4-') + (n < 10 ? '0' + n : '' + n) + '.json';
  }
  function fetchExtrasChunk(word) {
    var file = extrasChunkFile(word);
    if (!file) return Promise.resolve(null);
    if (chunkCache[file]) {
      return chunkCache[file].then(function (words) { return toExtrasRecord(word, words); });
    }
    var p = fetchWithTimeout(EXTRAS_BASE + file, 15000)
      .then(function (res) { if (!res.ok) throw new Error('http ' + res.status); return res.json(); })
      .then(function (d) {
        var words = (d && d.words) || {};
        var vals = [];
        Object.keys(words).forEach(function (w) {
          var r = toExtrasRecord(w, words);
          if (r) vals.push(r);
        });
        if (vals.length) idbPutMany('word_extras', vals);
        return words;
      })
      .catch(function () { delete chunkCache[file]; return null; });
    chunkCache[file] = p;
    return p.then(function (words) { return toExtrasRecord(word, words); });
  }

  /* 先读缓存；没缓存且有网先拉 Pages 分块，拉不到再直连有道；都拉不到就返回缓存或 null（留空，不编造） */
  function fetchWordExtras(word) {
    return idbGet('word_extras', word).then(function (cached) {
      if (cached && cached.word) return cached;
      if (typeof navigator !== 'undefined' && navigator.onLine === false) return null;
      return fetchExtrasChunk(word).then(function (ex) {
        if (ex) return ex;
        return fetchWithTimeout(YOUDAO_JSONAPI + encodeURIComponent(word), 12000)
          .then(function (res) { if (!res.ok) throw new Error('http ' + res.status); return res.json(); })
          .then(function (d) {
            var e2 = parseYoudaoExtras(word, d);
            e2.fetchedAt = Date.now();
            idbPut('word_extras', e2);
            return e2;
          })
          .catch(function () { return (cached && cached.word) ? cached : null; });
      });
    });
  }

  /* ---------- 发音：美式 / 英式（有道 dictvoice 真人录音，<audio> 直播 + 每次出现自动播放） ----------
     v1.13 修真机重复播放/后台不停：单路播放 + 代次令牌。
     旧实现切词/退出/进后台只 pause 当前元素，旧播放的 12 秒定时器与 onended/onerror
     回调仍存活，之后会把连播链推进到英式、或触发设备语音兜底；设备语音又从不 cancel，
     多次兜底会在系统语音队列里排队，进后台后继续逐条念。
     现在：每次新播放/停止都递增代次，旧回调一律失效；停止时立即以 'stopped' 结算
     在途 Promise，连播链据此中止、不再播英式；设备语音播前先 cancel 清队列，
     停止时也 cancel；切后台（visibilitychange/pagehide + Capacitor pause/appStateChange）
     立即停；同一词同一口音 500ms 内重复触发直接复用在途播放，不叠加。 */
  var audioCur = null;        // 当前 <audio> 元素（设备语音兜底时为 null）
  var audioGen = 0;           // 代次令牌：新播放/停止时递增，旧回调凭此失效
  var audioTimer = null;      // 当前播放的超时定时器（停止/结算时清除）
  var audioSettle = null;     // 当前播放 Promise 的结算函数（停止时以 'stopped' 结算）
  var audioKey = '';          // 当前播放标识 word|type（防重复触发）
  var audioStartedAt = 0;     // 当前播放开始时刻（防重复触发窗口）
  var audioPromise = null;    // 当前播放 Promise（重复触发时复用）
  function clearAudioTimer() {
    if (audioTimer) { clearTimeout(audioTimer); audioTimer = null; }
  }
  function cancelSpeech() {
    try {
      if ('speechSynthesis' in window && window.speechSynthesis) window.speechSynthesis.cancel();
    } catch (e) {}
  }
  function stopAudio() {
    audioGen += 1;
    clearAudioTimer();
    cancelSpeech();
    if (audioCur) {
      var a = audioCur;
      audioCur = null;
      try { a.onended = null; a.onerror = null; } catch (e) {}
      try { a.pause(); } catch (e) {}
      try { a.removeAttribute('src'); a.load(); } catch (e) {}
    }
    audioKey = '';
    audioPromise = null;
    if (audioSettle) {
      var settle = audioSettle;
      audioSettle = null;
      settle('stopped');
    }
  }
  function audioUrl(word, type) {
    return YOUDAO_DICTVOICE + encodeURIComponent(word) + '&type=' + type;
  }
  /* 发音：<audio> 元素直接播 dictvoice 地址（媒体播放不受 CORS 限制）；
     dictvoice 不返回 Access-Control-Allow-Origin，所以不能再用 fetch 下载成 blob；
     播不出来时回退设备语音，不编造内容。
     返回 Promise：true 播完 / false 失败（含兜底失败）/ 'stopped' 被切词、退出或进后台中止。 */
  function playAccent(word, type) {
    var key = word + '|' + type;
    var now = Date.now();
    // 同一词同一口音短时间内重复触发（重复渲染、连点重播）：复用在途播放，不叠加新播放
    if (audioPromise && audioKey === key && now - audioStartedAt < 500) return audioPromise;
    stopAudio();
    var gen = audioGen;
    audioKey = key;
    audioStartedAt = now;
    var settledSync = false;
    audioPromise = new Promise(function (resolve) {
      var done = false;
      function fin(ok) {
        if (done) return;
        done = true;
        settledSync = true;
        if (gen === audioGen) {
          clearAudioTimer();
          audioCur = null;
          audioKey = '';
          audioPromise = null;
          audioSettle = null;
        }
        resolve(ok);
      }
      audioSettle = fin;
      function fallback() {
        if (done || gen !== audioGen) { fin('stopped'); return; }
        // 录音失败转设备语音前先清掉音频元素，避免残留回调
        if (audioCur) {
          var a0 = audioCur;
          audioCur = null;
          try { a0.onended = null; a0.onerror = null; a0.pause(); a0.removeAttribute('src'); a0.load(); } catch (e) {}
        }
        speakFallback(word, type === 1 ? 'en-GB' : 'en-US', gen).then(function (ok) {
          fin(gen === audioGen ? ok : 'stopped');
        });
      }
      var a;
      try { a = new Audio(); } catch (e) { fallback(); return; }
      audioCur = a;
      audioTimer = setTimeout(function () {
        if (gen !== audioGen) return;
        try { a.pause(); } catch (e) {}
        fin(false);
      }, 12000);
      a.onended = function () { if (gen === audioGen) fin(true); };
      a.onerror = function () { if (gen === audioGen) { clearAudioTimer(); fallback(); } };
      try { a.src = audioUrl(word, type); } catch (e) { clearAudioTimer(); fallback(); return; }
      var pr = null;
      try { pr = a.play(); } catch (e) { clearAudioTimer(); fallback(); return; }
      if (pr && pr.catch) pr.catch(function () {
        if (gen === audioGen) { clearAudioTimer(); fallback(); }
      });
    });
    if (settledSync) audioPromise = null;
    return audioPromise;
  }
  /* 设备语音兜底：录音拉不到时才用，不编造内容。
     播前先 cancel 清空系统语音队列，杜绝多次兜底排队重复念；停止时由 stopAudio cancel。 */
  function speakFallback(word, lang, gen) {
    return new Promise(function (resolve) {
      try {
        if (!('speechSynthesis' in window) || !window.speechSynthesis) { resolve(false); return; }
        if (gen !== audioGen) { resolve(false); return; }
        cancelSpeech();
        var u = new SpeechSynthesisUtterance(word);
        u.lang = lang;
        var done = false;
        var timer = setTimeout(function () {
          if (!done) { done = true; if (gen === audioGen) cancelSpeech(); resolve(false); }
        }, 6000);
        u.onend = function () { if (!done) { done = true; clearTimeout(timer); resolve(true); } };
        u.onerror = function () { if (!done) { done = true; clearTimeout(timer); resolve(false); } };
        window.speechSynthesis.speak(u);
      } catch (e) { resolve(false); }
    });
  }
  /* 每次出现自动播放：先美式，后英式；美式被中止（切词/退出/进后台）时不再播英式 */
  function playWordAudio(word) {
    return playAccent(word, 2).then(function (r) {
      if (r === 'stopped') return 'stopped';
      return playAccent(word, 1);
    }).catch(function () {});
  }
  function playSingleAccent(word, type) {
    playAccent(word, type).catch(function () {});
  }
  /* 进后台立即停发音与短文轮询：页面 visibilitychange/pagehide 与
     Capacitor App pause/appStateChange 双保险（浏览器里无插件时只靠前者） */
  var audioLifecycleBound = false;
  var audioLifecyclePlugin = null;
  function initAudioLifecycle() {
    if (!audioLifecycleBound) {
      audioLifecycleBound = true;
      document.addEventListener('visibilitychange', function () {
        if (document.hidden) { stopAudio(); stopArticlePolling(); }
      });
      window.addEventListener('pagehide', function () { stopAudio(); stopArticlePolling(); });
    }
    try {
      var cap = window.Capacitor;
      var appPlugin = cap && cap.Plugins && cap.Plugins.App;
      if (appPlugin && appPlugin.addListener && audioLifecyclePlugin !== appPlugin) {
        audioLifecyclePlugin = appPlugin;
        appPlugin.addListener('pause', function () { stopAudio(); stopArticlePolling(); });
        appPlugin.addListener('appStateChange', function (st) {
          if (st && st.isActive === false) { stopAudio(); stopArticlePolling(); }
        });
      }
    } catch (e) {}
  }

  /* ---------- 词库与进度 ---------- */
  function bank() { return WORDS[currentBank().wordsKey] || []; }
  function bankOf(level) { return WORDS[level] || []; }
  function peekLevel(progKey, word) { return (state.progress[progKey] || {})[word] || null; }
  function peek(word) { return peekLevel(currentBank().progKey, word); }
  /* 每词进度行（v1.5）：
     stage: 艾宾浩斯阶段 0-6（6 = 已掌握）；next: 下次复习日（YYYY-MM-DD，stage 0 = 当天）
     wrong: 累计错次数；correctCount: 累计答对次数；seenCount: 累计被记录的答题次数
     seen: 是否学过；lastDone: 当天计数日期（每词每天只计一次）
     firstSeen: 首次学到日期（建行时写死，永不更新；旧行用 lastDone 回填）
     unfamiliar: 是否在生疏名单（生词本语义：不认识自动进、到期认识过关移出）；removeProg: 旧字段保留兼容，不再使用 */
  function progLevel(level, word) {
    var p = state.progress[level];
    if (!p[word]) p[word] = { stage: 0, next: '', wrong: 0, mastered: false, seen: false, lastDone: '', firstSeen: '', unfamiliar: false, removeProg: 0, seenCount: 0, correctCount: 0 };
    return p[word];
  }
  function prog(word) { return progLevel(currentBank().progKey, word); }
  /* v1.4 -> v1.5 一次性迁移（旧数据在本机保留）：wrong > 0 的词进生疏；
     firstSeen 用 lastDone 回填；seenCount/correctCount 缺失时补 0；
     旧 mastered 标志不再使用，掌握判定改为 stage >= 6 */
  function migrateProgress() {
    BANKS.forEach(function (b) { var level = b.progKey;
      var p = state.progress[level] || {};
      Object.keys(p).forEach(function (w) {
        var r = p[w];
        if (typeof r.unfamiliar !== 'boolean') r.unfamiliar = (r.wrong || 0) > 0;
        if (typeof r.removeProg !== 'number') r.removeProg = 0;
        if (!r.firstSeen) r.firstSeen = r.lastDone || '';
        if (typeof r.seenCount !== 'number') r.seenCount = r.seen ? 1 : 0;
        if (typeof r.correctCount !== 'number') r.correctCount = 0;
        if (typeof r.stage !== 'number' || r.stage < 0) r.stage = 0;
        if (r.stage > MAX_STAGE) r.stage = MAX_STAGE;
      });
    });
  }
  /* 每日计数按词库分账（days[date].banks[bankId]），今日进度/目标/短文门禁跟随当前词库；
     顶层 newDone 等旧字段由 save() 同步为四库合计（打卡与近 7 天口径不变）。
     旧版只有顶层计数：首次访问时归到当前级别的精选库，今日显示不跳变。 */
  function dayRec(date) {
    if (!state.days[date]) state.days[date] = { newDone: 0, reviewDone: 0, quizTotal: 0, quizCorrect: 0, banks: {} };
    var e = state.days[date];
    if (!e.banks) {
      e.banks = {};
      if ((e.newDone || 0) + (e.reviewDone || 0) + (e.quizTotal || 0) + (e.quizCorrect || 0) > 0) {
        e.banks[state.level + '-core'] = {
          newDone: e.newDone || 0, reviewDone: e.reviewDone || 0,
          quizTotal: e.quizTotal || 0, quizCorrect: e.quizCorrect || 0
        };
      }
    }
    var id = currentBank().id;
    if (!e.banks[id]) e.banks[id] = { newDone: 0, reviewDone: 0, quizTotal: 0, quizCorrect: 0 };
    return e.banks[id];
  }

  // 今日新词：还没学过的，随机抽取（数量 = 每日新词目标 − 今天已学新词）
  function newWordsToday() {
    var cap = Math.max(0, state.targets.newWords - dayRec(todayStr()).newDone);
    return sample(bank().filter(function (w) { var p = peek(w.word); return !p || !p.seen; }), cap);
  }
  // 到期复习：已学、未掌握（stage < 6）、复习日 <= 今天；生疏词在前，其后按复习日升序（最逾期的先）
  function dueWords() {
    var t = todayStr();
    return bank().filter(function (w) {
      var p = peek(w.word);
      return p && p.seen && p.stage < MAX_STAGE && p.next && p.next <= t;
    }).sort(function (a, b) {
      var pa = peek(a.word), pb = peek(b.word);
      var ua = pa.unfamiliar ? 0 : 1, ub = pb.unfamiliar ? 0 : 1;
      if (ua !== ub) return ua - ub;
      return (pa.next || '') < (pb.next || '') ? -1 : ((pa.next || '') > (pb.next || '') ? 1 : 0);
    });
  }
  // 生疏名单：is_unfamiliar 的词（错 1 次即进，复习答对 2 次移出）
  function unfamiliarWords() {
    return bank().filter(function (w) { var p = peek(w.word); return p && p.unfamiliar; });
  }
  function wrongWords() { return unfamiliarWords(); } // 旧名保留，内部已是生疏口径
  function learnedCount() {
    return bank().filter(function (w) { var p = peek(w.word); return p && p.seen; }).length;
  }
  function unfamiliarCount() { return unfamiliarWords().length; }
  function dueCount() { return dueWords().length; }

  /* ---------- 打卡与统计 ---------- */
  function hasActivity(date) {
    var d = state.days[date];
    return !!d && (d.newDone + d.reviewDone + d.quizTotal) > 0;
  }
  function streak() {
    var n = 0;
    var cur = todayStr();
    if (!hasActivity(cur)) cur = addDays(cur, -1);
    while (hasActivity(cur)) { n++; cur = addDays(cur, -1); }
    return n;
  }
  function last7() {
    var out = [];
    for (var i = 6; i >= 0; i--) {
      var d = addDays(todayStr(), -i);
      var r = state.days[d] || { newDone: 0, reviewDone: 0, quizTotal: 0, quizCorrect: 0 };
      out.push({ date: d, label: d.slice(5), total: r.newDone + r.reviewDone, quiz: r.quizTotal });
    }
    return out;
  }
  function masteredCount() {
    return bank().filter(function (w) { var p = peek(w.word); return p && p.stage >= MAX_STAGE; }).length;
  }
  /* 当前词库四项计数单遍扫完：今日/刷题/我的页渲染时不再对大词库
     反复 filter（此前一页要扫 3-4 遍），切换页面响应更快。 */
  function bankCounts() {
    var words = bank();
    var prog = state.progress[currentBank().progKey] || {};
    var t = todayStr();
    var c = { total: words.length, learned: 0, mastered: 0, unfamiliar: 0, due: 0 };
    for (var i = 0; i < words.length; i++) {
      var p = prog[words[i].word];
      if (!p) continue;
      if (p.unfamiliar) c.unfamiliar += 1;
      if (!p.seen) continue;
      c.learned += 1;
      if (p.stage >= MAX_STAGE) c.mastered += 1;
      else if (p.next && p.next <= t) c.due += 1;
    }
    return c;
  }
  /* 最近 7 天柱状图（今日页与「我的」页共用） */
  function weekBarsHtml() {
    var stats = last7();
    var max = Math.max.apply(null, stats.map(function (s) { return s.total; }).concat([1]));
    return stats.map(function (s) {
      var h = Math.round((s.total / max) * 56);
      return '<div class="bar-wrap"><span class="bar-val">' + (s.total || '') + '</span>' +
        '<div class="bar" style="height:' + h + 'px"></div>' +
        '<span class="bar-lab">' + esc(s.label) + '</span></div>';
    }).join('');
  }

  /* ---------- 切屏转场 / 按键震动 / 返回键 ----------
     screen 记录当前屏，供返回键判断：today | quiz-setup | bank-cats | bank-list |
     me | settings | learn | learn-detail | learn-done | learn-empty | quiz | quiz-result |
     quiz-empty | detail-bank。各 render 函数负责更新。 */
  var screen = 'today';
  var pageAnimTimer = null;
  var lastSlideDir = null;
  var lastSlideAt = 0;
  var slideStartedAt = 0;
  /* full=true 为全屏页（背词/单词详情/刷题），用更淡稍慢的转场；
     slide='left'|'right' 为底栏四页水平滚动切换（CSS .page-slide-left/right，
     减少动态效果时关），与普通转场互斥、只加一种。 */
  function animatePage(full, slide) {
    var el = document.getElementById('app');
    if (!el) return;
    el.classList.remove('page-enter');
    el.classList.remove('page-enter-full');
    el.classList.remove('page-slide-left');
    el.classList.remove('page-slide-right');
    el.classList.remove('page-slide-reversed');
    el.style.animationDelay = '';
    void el.offsetWidth; // 强制回流，让动画可重播
    if (slide === 'left' || slide === 'right') {
      /* v1.27 横滑可打断反转：上一横滑未落定（460ms 内）就反向点回，
         不等播完、不硬切——反向重播并缩短时长，从当前节奏折返。 */
      var nowMs = Date.now();
      if (lastSlideDir && slide !== lastSlideDir && nowMs - lastSlideAt < 460) {
        el.classList.add('page-slide-reversed');
        /* v1.30 中途反向不跳变：负延迟把关键帧停在镜像进度处，
           从页面当前实际位置折返，而不是从头重播。 */
        var progress = Math.min(1, Math.max(0, (nowMs - slideStartedAt) / 300));
        el.style.animationDelay = (-(1 - progress) * 300) + 'ms';
        slideStartedAt = nowMs - (1 - progress) * 300;
      } else {
        slideStartedAt = nowMs;
      }
      lastSlideDir = slide;
      lastSlideAt = nowMs;
      el.classList.add('page-slide-' + slide);
      document.body.classList.add('parallax-' + slide);
    } else {
      el.classList.add('page-enter');
      if (full) el.classList.add('page-enter-full');
    }
    if (pageAnimTimer) clearTimeout(pageAnimTimer);
    // 动画结束后摘掉类名，避免后续局部重渲染（如词库搜索）整页再动画
    pageAnimTimer = setTimeout(function () {
      el.classList.remove('page-enter');
      el.classList.remove('page-enter-full');
      el.classList.remove('page-slide-left');
      el.classList.remove('page-slide-right');
      el.classList.remove('page-slide-reversed');
      document.body.classList.remove('parallax-left');
      document.body.classList.remove('parallax-right');
      el.style.animationDelay = '';
    }, 680);
  }
  /* 底栏四栏顺序：点到更靠右的栏页面向左滚（'left'），
     点到更靠左的栏页面向右滚回来（'right'），同栏/未知返回 null（走普通转场）。 */
  var NAV_ORDER = ['today', 'quiz', 'bank', 'me'];
  function navSlideDirection(from, to) {
    var a = NAV_ORDER.indexOf(from);
    var b = NAV_ORDER.indexOf(to);
    if (a < 0 || b < 0 || a === b) return null;
    return b > a ? 'left' : 'right';
  }
  /* 背词卡片柔和淡入上滑：九成以上不透明度起、只轻轻上移几像素、缓缓落定
     （CSS .card-soft-in；减少动态效果时关）。
     只动画卡片本身，顶栏/进度/贴底按钮不动，不闪。 */
  function animateCardSoft(el) {
    if (!el) return;
    el.classList.remove('card-soft-in');
    void el.offsetWidth;
    el.classList.add('card-soft-in');
    // 动画结束后摘类释放 will-change 合成层（令牌防快速连切时误摘新动画）
    var token = (el._softToken || 0) + 1;
    el._softToken = token;
    setTimeout(function () {
      if (el._softToken === token) el.classList.remove('card-soft-in');
    }, 450);
  }
  /* ---------- 触点起源弹窗（v1.27，ColorOS 无缝动画「从哪来、到哪去」）----------
     全局记住最近一次 pointerdown 位置；弹窗挂载后量自身中心与触点的
     偏移写 --origin-x/--origin-y，CSS origin-pop-in 自触点附近弹性展开，
     关闭时 origin-pop-out 沿原路缩回再真正卸载。键盘/程序打开无新鲜
     触点则自中心升起；reduced-motion 直接关闭不播动画。 */
  var lastTouchPoint = null;
  document.addEventListener('pointerdown', function (ev) {
    lastTouchPoint = { x: ev.clientX, y: ev.clientY, at: Date.now() };
  }, { capture: true, passive: true });
  function prefersReducedMotion() {
    try {
      return !!(window.matchMedia &&
        window.matchMedia('(prefers-reduced-motion: reduce)').matches);
    } catch (e) { return false; }
  }
  /* 层级加深时旧层轻缩变暗（v1.27）：弹窗/详情叠页打开时 body 打类，
     CSS 让 #app 变暗降饱和、顶/底栏轻缩；#app 本身不做 transform，
     免得成为贴底固定按钮（认识/下一个/下一组）的包含块把按钮带偏。
     详情叠页之间则由上一层 detail-page 自身轻缩（见 openWordDetail）。 */
  function syncLayerRecede() {
    var on = false;
    try {
      on = !!document.querySelector('.modal-overlay') ||
        (typeof detailStack !== 'undefined' && detailStack.length > 0);
    } catch (e) {}
    document.body.classList.toggle('layer-receded-on', on);
  }
  function applyOriginPop(overlay) {
    if (!overlay) return;
    syncLayerRecede();
    var card = overlay.querySelector('.modal-card');
    if (!card) return;
    card.classList.add('contour-glow');
    var ox = 0, oy = 24;
    if (lastTouchPoint && Date.now() - lastTouchPoint.at <= 4000) {
      var rect = card.getBoundingClientRect();
      if (rect && rect.width) {
        ox = Math.max(-120, Math.min(120, (lastTouchPoint.x - (rect.left + rect.width / 2)) * 0.55));
        oy = Math.max(-160, Math.min(160, (lastTouchPoint.y - (rect.top + rect.height / 2)) * 0.55));
      }
    }
    card.style.setProperty('--origin-x', ox.toFixed(1) + 'px');
    card.style.setProperty('--origin-y', oy.toFixed(1) + 'px');
    card.classList.add('origin-pop-in');
  }
  /* 沿原路缩回关闭：先播 230ms 逆向动画再执行 done（真正卸载/离开）；
     reduced-motion 或已在关闭中则不重复。程序性关闭（切页/返回键）仍走
     各自的立即关闭函数，不被动画拖住。 */
  function requestOriginClose(overlay, done) {
    if (!overlay || prefersReducedMotion()) { done(); return; }
    if (overlay.getAttribute('data-closing') === '1') return;
    overlay.setAttribute('data-closing', '1');
    var card = overlay.querySelector('.modal-card');
    overlay.classList.add('backdrop-out');
    if (card) { card.classList.remove('origin-pop-in'); card.classList.add('origin-pop-out'); }
    setTimeout(done, 230);
  }
  /* ---------- 设置：主题颜色（六套）+ 按键震动开关 + 跳过开屏开关 ----------
     只存 localStorage 独立键，不进学习状态：主题 cet-palette（默认流光溢彩），
     震动 cet-haptics（'on'/'off'，默认开、仅 'off' 为关），
     跳过开屏 cet-skip-splash（'on'/'off'，默认关、仅 'on' 为跳过）。
     首帧由 index.html 内联脚本打 data-palette 防闪回默认、跳过开屏时先藏
     开屏防闪；这里启动时再同步一次。 */
  var PALETTE_KEY = 'cet-palette';
  var HAPTICS_KEY = 'cet-haptics';
  var SKIP_SPLASH_KEY = 'cet-skip-splash';
  var PALETTES = [
    { id: 'liuguang', name: '流光溢彩', desc: '红金紫蓝液体流光', stops: ['#ff4054', '#ff7a3d', '#ffb020', '#d94fd0', '#7b5cff', '#00bfff', '#6495ed'] },
    { id: 'qingzhu', name: '青竹金雷', desc: '翠竹绿配金色雷光', stops: ['#0a7a52', '#17b26a', '#7ac74f', '#d9b23a', '#c9971c', '#0e9f8a', '#2fbf71'] },
    { id: 'jiaofu', name: '教父酒红', desc: '深酒红配旧金', stops: ['#4a0e1c', '#7f1d2d', '#a41623', '#c9a227', '#8e2a3c', '#5e1224', '#9b2226'] },
    { id: 'luori', name: '落日熔金', desc: '晚霞橙金玫瑰', stops: ['#ff4e50', '#fc913a', '#ffb347', '#ff6b9d', '#c94f7c', '#7b2d5b', '#ff7a45'] },
    { id: 'yinghua', name: '樱雪粉紫', desc: '樱粉配薰衣草紫', stops: ['#d6336c', '#f06595', '#f9a8c9', '#b388eb', '#9775fa', '#748ffc', '#e599f7'] },
    /* 无界玻璃（v1.27 第六主题）：按钮静置无背景填充，只有文字/图标与
       极淡轮廓光；触摸时 ColorOS 玻璃材质显形、松开消散。材质全在
       style.css :root[data-palette="wujie"] 段，色卡为清透玻璃虹彩。 */
    { id: 'wujie', name: '无界玻璃', desc: '视频同款 · 白磨砂玻璃', stops: ['#ffffff', '#dbeafe', '#bae6fd', '#e0e7ff', '#fae8ff', '#ccfbf1', '#eff6ff'] }
  ];
  function isPaletteId(id) {
    return PALETTES.some(function (p) { return p.id === id; });
  }
  function readStoredPalette() {
    try {
      var v = window.localStorage.getItem(PALETTE_KEY);
      return isPaletteId(v) ? v : 'liuguang';
    } catch (e) { return 'liuguang'; }
  }
  function readStoredHaptics() {
    try { return window.localStorage.getItem(HAPTICS_KEY) !== 'off'; } catch (e) { return true; }
  }
  function readStoredSkipSplash() {
    try { return window.localStorage.getItem(SKIP_SPLASH_KEY) === 'on'; } catch (e) { return false; }
  }
  var currentPalette = readStoredPalette();
  var hapticsOn = readStoredHaptics();
  var skipSplashOn = readStoredSkipSplash();
  function applyPalette() {
    document.documentElement.setAttribute('data-palette', currentPalette);
  }
  var themeAnimTimer = null;
  function markThemeAnim() {
    var root = document.documentElement;
    root.classList.add('theme-anim');
    if (themeAnimTimer) clearTimeout(themeAnimTimer);
    themeAnimTimer = setTimeout(function () { root.classList.remove('theme-anim'); }, 560);
  }
  function selectPalette(id) {
    if (!isPaletteId(id)) return;
    markThemeAnim();
    currentPalette = id;
    applyPalette();
    try { window.localStorage.setItem(PALETTE_KEY, id); } catch (e) {}
  }
  function toggleHaptics() {
    hapticsOn = !hapticsOn;
    try { window.localStorage.setItem(HAPTICS_KEY, hapticsOn ? 'on' : 'off'); } catch (e) {}
    // 由关转开时立即震一记作确认（按下那一下震动还关着，委托监听不会震）
    if (hapticsOn) buzz();
  }
  function toggleSkipSplash() {
    skipSplashOn = !skipSplashOn;
    try { window.localStorage.setItem(SKIP_SPLASH_KEY, skipSplashOn ? 'on' : 'off'); } catch (e) {}
  }
  /* 按下任何按钮一记轻震；设置里关掉按键震动后所有按钮都不震。
     真机优先走 @capacitor/haptics 原生插件（轻冲击）——安卓 WebView 里
     navigator.vibrate(8) 时长太短，许多机型线性马达根本感觉不到，
     v1.11 真机反馈按按键不震即因此；无插件时（浏览器/空间版）回退
     navigator.vibrate(15)，15 毫秒仍属轻微但能感觉到。
     VIBRATE 权限已在 AndroidManifest 声明。 */
  function buzz() {
    if (!hapticsOn) return;
    try {
      var cap = window.Capacitor;
      if (cap && cap.Plugins && cap.Plugins.Haptics && cap.Plugins.Haptics.impact) {
        var p = cap.Plugins.Haptics.impact({ style: 'LIGHT' });
        if (p && p.catch) p.catch(function () {});
        return;
      }
    } catch (e) {}
    try { if (navigator.vibrate) navigator.vibrate(15); } catch (e) {}
  }
  /* ---------- ColorOS 16 图标瓷贴（彩色圆角方块 + 白色线条图标） ---------- */
  var TILE_GLYPHS = {
    gear: '<circle cx="12" cy="12" r="3.2"/><path d="M12 2.8v3M12 18.2v3M2.8 12h3M18.2 12h3M5.5 5.5l2.1 2.1M16.4 16.4l2.1 2.1M18.5 5.5l-2.1 2.1M7.6 16.4l-2.1 2.1"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><circle cx="12" cy="8" r="0.6" fill="currentColor"/>',
    shield: '<path d="M12 3l7 2.6v5.2c0 4.6-3 8-7 10.2C8 18.8 5 15.4 5 10.8V5.6Z"/><path d="M9 11.6l2.2 2.2L15.4 9.6"/>',
    lock: '<rect x="5" y="10.5" width="14" height="9.5" rx="2.4"/><path d="M8 10.5V8a4 4 0 0 1 8 0v2.5"/><circle cx="12" cy="15.2" r="1.4" fill="currentColor"/>',
    doc: '<path d="M7 3h7l4 4v14H7Z"/><path d="M14 3v4h4M9.8 12h4.4M9.8 15.5h4.4"/>',
    book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20V2H6.5A2.5 2.5 0 0 0 4 4.5v15z"/><path d="M4 19.5A2.5 2.5 0 0 0 6.5 22H20v-5"/>',
    vibrate: '<rect x="8" y="4" width="8" height="16" rx="2.4"/><path d="M4.5 8.5v7M19.5 8.5v7"/>',
    palette: '<circle cx="12" cy="12" r="9"/><circle cx="8.6" cy="10" r="1.3" fill="currentColor"/><circle cx="12.4" cy="7.6" r="1.3" fill="currentColor"/><circle cx="16" cy="10.4" r="1.3" fill="currentColor"/><path d="M12 21c4.4 0 3.2-3.4 6-3.6"/>',
    chart: '<path d="M4 20V10M10 20V4M16 20v-8M21 20H3"/>',
    target: '<circle cx="12" cy="12" r="8.6"/><circle cx="12" cy="12" r="4.8"/><circle cx="12" cy="12" r="1.3" fill="currentColor"/>',
    calendar: '<rect x="3.5" y="5" width="17" height="16" rx="2.6"/><path d="M3.5 10h17M8 3v4M16 3v4"/>',
    alert: '<path d="M12 4L2.8 20h18.4Z"/><path d="M12 10v4.4"/><circle cx="12" cy="17.2" r="0.6" fill="currentColor"/>',
    search: '<circle cx="11" cy="11" r="6.6"/><path d="M16 16l4.6 4.6"/>',
    flame: '<path d="M8.5 14.5A2.5 2.5 0 0 0 11 12c0-1.38-.5-2-1-3-1.072-2.143-.224-4.054 2-6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5a7 7 0 1 1-14 0c0-1.153.433-2.294 1-3a2.5 2.5 0 0 0 2.5 2.5z"/>',
    skip: '<path d="M5.5 5.2v13.6L14 12Z"/><path d="M17.5 5.2v13.6"/>'
  };
  function tileHtml(glyph, color) {
    return '<span class="tile tile-' + color + '" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">' +
      (TILE_GLYPHS[glyph] || TILE_GLYPHS.info) + '</svg></span>';
  }
  function secHeadHtml(glyph, color, title) {
    return '<div class="sec-head">' + tileHtml(glyph, color) + '<h3>' + title + '</h3></div>';
  }

  /* ---------- 火苗连续打卡（v1.18）：20 级，最高 100 天 ----------
     背完一组单词弹出火苗动画：从一点星火长成一团大火、越来越明亮，
     底下只写「已经连续 n 天」，弹窗里不显示等级条件；等级入口在
     「我的」标题旁，点开看当前火苗、离下一级还差几天与 20 级各自条件。 */
  var FLAME_LEVELS = [
    { name: '星火乍现', days: 1 }, { name: '微光初现', days: 2 },
    { name: '小小火苗', days: 3 }, { name: '火苗渐旺', days: 5 },
    { name: '稳稳燃起', days: 7 }, { name: '焰光初盛', days: 10 },
    { name: '火光摇曳', days: 13 }, { name: '烈焰初成', days: 17 },
    { name: '火势渐盛', days: 21 }, { name: '火势正旺', days: 25 },
    { name: '焰火熊熊', days: 31 }, { name: '炽焰升腾', days: 37 },
    { name: '火光冲天', days: 43 }, { name: '烈焰当空', days: 49 },
    { name: '焰心炽白', days: 56 }, { name: '白焰无双', days: 64 },
    { name: '焰吞长夜', days: 72 }, { name: '火海无边', days: 81 },
    { name: '永焰长明', days: 90 }, { name: '百日永燃', days: 100 }
  ];
  function flameLevelFor(days) {
    var lv = 0;
    for (var i = 0; i < FLAME_LEVELS.length; i++) {
      if (days >= FLAME_LEVELS[i].days) lv = i + 1;
    }
    var cur = lv > 0 ? FLAME_LEVELS[lv - 1] : null;
    var next = lv < FLAME_LEVELS.length ? FLAME_LEVELS[lv] : null;
    return {
      level: lv,
      name: cur ? cur.name : '尚未点燃',
      next: next,
      remain: next ? Math.max(0, next.days - days) : 0
    };
  }
  /* 火苗图形：三层焰体（外焰/内焰/焰心）+ 光晕 + 升起的火星；
     等级越高火苗越大、光晕越亮、焰心越白、火星越多。size 为基准边长 px。 */
  var flameUid = 0;
  function flameHtml(level, size) {
    var lv = Math.max(1, Math.min(20, level || 1));
    var t = (lv - 1) / 19;
    var scale = 0.42 + t * 1.18;
    var glow = (0.22 + t * 0.68).toFixed(2);
    var bright = (0.82 + t * 0.5).toFixed(2);
    var core = lv >= 15 ? '#ffffff' : (lv >= 10 ? '#fff3c4' : '#ffd27a');
    var px = Math.round((size || 120) * scale);
    var sparks = '';
    var sparkCount = Math.min(3 + lv, 16);
    for (var i = 0; i < sparkCount; i++) {
      var sx = Math.round((Math.sin(i * 2.39) * 0.5) * px * 0.72);
      var sdx = Math.round(Math.cos(i * 1.71) * 16);
      sparks += '<span class="flame-spark" style="--s:' + i + ';--sx:' + sx + 'px;--sdx:' + sdx + 'px"></span>';
    }
    flameUid += 1;
    var gid = 'flame-g' + flameUid;
    return '<div class="flame-stage" style="width:' + px + 'px;height:' + px + 'px;--flame-glow:' + glow + '">' +
      '<div class="flame-glow"></div>' + sparks +
      '<svg class="flame-svg" viewBox="0 0 100 100" width="' + px + '" height="' + px + '" aria-hidden="true" style="filter:brightness(' + bright + ') drop-shadow(0 6px 18px rgba(255,122,24,' + glow + '))">' +
      '<defs>' +
      '<linearGradient id="' + gid + 'o" x1="0" y1="1" x2="0" y2="0">' +
      '<stop offset="0" stop-color="#e63e00"/><stop offset="0.55" stop-color="#ff7a18"/><stop offset="1" stop-color="#ffb347"/></linearGradient>' +
      '<linearGradient id="' + gid + 'i" x1="0" y1="1" x2="0" y2="0">' +
      '<stop offset="0" stop-color="#ff8a00"/><stop offset="1" stop-color="#ffd166"/></linearGradient>' +
      '</defs>' +
      '<path fill="url(#' + gid + 'o)" d="M50 2C56 16 74 26 80 44c5 15-1 32-13 41-10 7.4-24 7.4-34 0C21 76 15 59 20 44c3.4-10 10-16 14-24 2 6 5 9 8 11C41 20 45 10 50 2z"/>' +
      '<path fill="url(#' + gid + 'i)" d="M50 34c4 8 13 13 16 23 2.6 9-1 18-8 23-5.4 3.8-12.6 3.8-18 0-7-5-10.6-14-8-23 2-7 6-11 9-16 1.4 3.6 3.4 5.8 5.4 7.2C45.6 42 47.4 37.6 50 34z"/>' +
      '<path fill="' + core + '" d="M50 58c2.6 4.6 7 7.4 8.6 12.4 1.4 4.6-.6 9.4-4.4 12-2.8 1.9-6.6 1.9-9.4 0-3.8-2.6-5.8-7.4-4.4-12C42 65.4 46.4 62.6 50 58z"/>' +
      '</svg></div>';
  }
  var flamePopupOpen = false;
  function closeFlamePopup() {
    var m = document.getElementById('flame-modal');
    if (m && m.parentNode) m.parentNode.removeChild(m);
    syncLayerRecede();
    flamePopupOpen = false;
  }
  /* 背完一组单词后弹出：火苗 + 「已经连续 n 天」，不显示等级条件 */
  function showFlamePopup() {
    var days = streak();
    if (days < 1) return;
    closeFlamePopup();
    var info = flameLevelFor(days);
    var overlay = document.createElement('div');
    overlay.className = 'modal-overlay';
    overlay.id = 'flame-modal';
    overlay.innerHTML =
      '<div class="modal-card flame-pop-card" role="dialog" aria-modal="true" aria-label="已经连续 ' + days + ' 天">' +
      flameHtml(info.level, 132) +
      '<div class="flame-pop-days">已经连续 <b>' + days + '</b> 天</div>' +
      '<button class="btn flame-pop-btn" id="btn-flame-continue" type="button">继续前行</button>' +
      '</div>';
    document.body.appendChild(overlay);
    flamePopupOpen = true;
    applyOriginPop(overlay);
    overlay.addEventListener('click', function (ev) {
      if (ev.target === overlay) requestOriginClose(overlay, closeFlamePopup);
    });
    document.getElementById('btn-flame-continue').addEventListener('click', function () {
      requestOriginClose(overlay, closeFlamePopup);
    });
  }
  /* 火苗等级页：「我的」标题旁入口点开，显示当前火苗与 20 级各自条件 */
  function renderFlameLevels() {
    screen = 'flame-levels';
    var days = streak();
    var info = flameLevelFor(days);
    var heroSub = info.level >= 20
      ? '已连续 ' + days + ' 天 · 百日永燃，火苗已达最高等级'
      : '已连续 ' + days + ' 天 · 距 Lv.' + (info.level + 1) + '「' + info.next.name + '」还差 ' + info.remain + ' 天';
    app.innerHTML =
      '<div class="settings-head"><button class="icon-btn settings-back" id="btn-flame-back" type="button" title="返回「我的」" aria-label="返回">‹</button>' +
      '<h2>火苗等级</h2></div>' +
      '<div class="card flame-hero">' + flameHtml(Math.max(1, info.level), 120) +
      '<div class="flame-hero-name">Lv.' + info.level + ' · ' + esc(info.name) + '</div>' +
      '<div class="flame-hero-sub">' + esc(heroSub) + '</div></div>' +
      FLAME_LEVELS.map(function (f, i) {
        var lv = i + 1;
        var cls = lv === info.level ? ' current' : (lv < info.level ? ' reached' : '');
        var badge = lv === info.level ? '当前等级' : (lv < info.level ? '已达成' : '连续 ' + f.days + ' 天');
        return '<div class="flame-level-row' + cls + '" style="--d:' + i + '">' +
          flameHtml(lv, 34) +
          '<div class="flame-level-main"><div class="flame-level-name">Lv.' + lv + ' · ' + esc(f.name) + '</div>' +
          '<div class="flame-level-cond">连续背词 ' + f.days + ' 天</div></div>' +
          '<span class="flame-level-badge">' + badge + '</span></div>';
      }).join('');
    document.getElementById('btn-flame-back').addEventListener('click', function () { showView('me'); });
    window.scrollTo(0, 0);
    animatePage();
  }

  /* 退出确认弹框：背词/刷题中途按返回或点 ✕ 时弹出，防误触丢掉这一组 */
  var exitDialogKind = null; // 'learn' | 'quiz' | null
  function openExitDialog(kind) {
    closeExitDialog();
    exitDialogKind = kind;
    var isLearn = kind === 'learn';
    var overlay = document.createElement('div');
    overlay.className = 'modal-overlay';
    overlay.id = 'exit-modal';
    overlay.innerHTML =
      '<div class="modal-card" role="dialog" aria-modal="true" aria-labelledby="exit-modal-title">' +
      '<div class="modal-title" id="exit-modal-title">' + (isLearn ? '退出背词？' : '退出刷题？') + '</div>' +
      '<p class="modal-text">' + (isLearn
        ? '这一轮还没背完，确定要退出吗？'
        : '这一轮还没答完，中途退出不记录成绩。确定要退出吗？') + '</p>' +
      '<div class="btn-row">' +
      '<button class="btn secondary" id="btn-exit-cancel" type="button">' + (isLearn ? '继续背词' : '继续刷题') + '</button>' +
      '<button class="btn danger" id="btn-exit-confirm" type="button">退出</button>' +
      '</div></div>';
    document.body.appendChild(overlay);
    applyOriginPop(overlay);
    document.getElementById('btn-exit-cancel').addEventListener('click', function () {
      requestOriginClose(overlay, closeExitDialog);
    });
    document.getElementById('btn-exit-confirm').addEventListener('click', function () {
      var k = exitDialogKind;
      requestOriginClose(overlay, function () {
        closeExitDialog();
        if (k === 'learn') exitLearnMode();
        else { quiz = null; renderQuizSetup(); animatePage(); }
      });
    });
    overlay.addEventListener('click', function (ev) {
      if (ev.target === overlay) requestOriginClose(overlay, closeExitDialog);
    });
    var cancelBtn = document.getElementById('btn-exit-cancel');
    if (cancelBtn && cancelBtn.focus) cancelBtn.focus();
  }
  function closeExitDialog() {
    exitDialogKind = null;
    var m = document.getElementById('exit-modal');
    if (m && m.parentNode) m.parentNode.removeChild(m);
    syncLayerRecede();
  }
  function backToBankCats() {
    bankCategoryId = null;
    bankFilter = 'all';
    bankQuery = '';
    bankVisible = 200;
    bankOpenKey = null;
    renderBank();
    window.scrollTo(0, 0);
    animatePage();
  }
  function exitApp() {
    stopAudio();
    try {
      var cap = window.Capacitor;
      if (cap && cap.Plugins && cap.Plugins.App && cap.Plugins.App.exitApp) cap.Plugins.App.exitApp();
    } catch (e) {}
  }
  /* 安卓返回键/返回手势（Capacitor App 插件 backButton 事件）：
     背词/刷题中途先弹确认框；词库分类里直接回四大类列表；
     背完/答完等完成页直接走；顶层页先回今日页，今日页再按才退出应用。 */
  function handleBack() {
    if (flamePopupOpen) { closeFlamePopup(); return; }
    if (detailStack.length) { closeWordDetail(); return; }
    if (articleWordOpen) { closeArticleWord(); return; }
    if (exitDialogKind) { closeExitDialog(); return; }
    if (screen === 'learn' || screen === 'learn-detail' || screen === 'learn-summary') { openExitDialog('learn'); return; }
    if (screen === 'quiz') { openExitDialog('quiz'); return; }
    if (screen === 'settings-legal') { renderSettings(); return; }
    if (screen === 'settings') { showView('me', false, 'right'); return; }
    if (screen === 'flame-levels') { showView('me', false, 'right'); return; }
    if (screen === 'bank-list') { backToBankCats(); return; }
    if (screen === 'dict') { backFromDict(); return; }
    if (screen === 'learn-done' || screen === 'learn-empty' || screen === 'quiz-result') { showView('today'); return; }
    if (screen === 'quiz-empty') { showView('quiz'); return; }
    if (currentView !== 'today') { showView('today', false, 'right'); return; }
    exitApp();
  }
  function initBackButton() {
    try {
      var cap = window.Capacitor;
      if (cap && cap.Plugins && cap.Plugins.App && cap.Plugins.App.addListener) {
        cap.Plugins.App.addListener('backButton', function () { handleBack(); });
      }
    } catch (e) {}
  }

  /* ---------- 视图切换 ---------- */
  var currentView = 'today';
  var app = document.getElementById('app');
  /* v1.33 Dock 圆钮上下文（仿视频：照片页圆钮变功能钮、创作页无圆钮）：
     今日/词库右圆钮=设置（调节图标），刷题右圆钮=生疏复习（感叹图标），
     我的页左右圆钮收起、中央胶囊居中（设置入口就在本页）。左圆钮恒为查单词。 */
  function syncDockContext(name) {
    var right = document.getElementById('dock-settings');
    if (!right) return;
    if (name === 'quiz') {
      right.setAttribute('aria-label', '复习生疏词');
      right.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4L2.8 20h18.4Z"/><path d="M12 10v4.4"/><circle cx="12" cy="17.2" r="0.6" fill="currentColor"/></svg>';
    } else {
      right.setAttribute('aria-label', '设置');
      right.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M4 8h9M17.5 8H20M4 16h3.5M12 16h8"/><circle cx="15" cy="8" r="2.4"/><circle cx="9.5" cy="16" r="2.4"/></svg>';
    }
  }
  function showView(name, resetBank, slide) {
    stopAudio();
    if (name !== 'today') stopArticlePolling(); // 切走今日页停短文轮询，回今日页再恢复
    closeArticleWord();
    closeExitDialog();
    closeFlamePopup();
    closeAllWordDetails();
    currentView = name;
    document.body.setAttribute('data-view', name);
    syncDockContext(name);
    if (name === 'bank' && resetBank) {
      bankCategoryId = null;
      bankFilter = 'all';
      bankQuery = '';
      bankVisible = 200;
      bankOpenKey = null;
      dictQuery = '';
      dictOpenWord = null;
    }
    document.body.classList.remove('in-learn');
    syncStreakPill();
    $all('.nav-btn').forEach(function (b) {
      var on = b.getAttribute('data-view') === name;
      b.classList.toggle('active', on);
      b.setAttribute('aria-pressed', on ? 'true' : 'false');
    });
    if (name === 'today') renderToday();
    else if (name === 'quiz') renderQuizSetup();
    else if (name === 'bank') renderBank();
    else if (name === 'me') renderMe();
    window.scrollTo(0, 0);
    animatePage(false, slide);
  }

  function levelName() { return currentBank().short; }
  function syncLevelButtons() {
    document.getElementById('btn-cet4').classList.toggle('active', state.level === 'cet4');
    document.getElementById('btn-cet6').classList.toggle('active', state.level === 'cet6');
  }
  /* 顶栏打卡胶囊：各页共用，切换页面或完成一组背词后刷新天数 */
  function syncStreakPill() {
    var el = document.getElementById('streak-num');
    if (el) el.textContent = '连续打卡 ' + streak() + ' 天';
  }
  function setLevel(level) {
    // 顶栏四级/六级胶囊：切到同种类（精选/完整）的另一级别词库
    setBank(level + (currentBank().core ? '-core' : '-full'));
  }
  /* 切换正在背的词库：背词/刷题/今日进度/生疏与复习/短文取词都跟随，
     每库进度各自保留；切换时清掉进行中的会话与刷题，避免旧库题目残留。 */
  function setBank(id) {
    var b = bankById(id);
    if (!b) return;
    var changed = state.bankId !== id;
    state.bankId = id;
    state.level = b.level;
    if (changed) { session = null; quiz = null; }
    save();
    syncLevelButtons();
    showView(currentView);
    if (changed) toast('已切换到' + b.name);
  }
  /* 主题：手动选择存在 localStorage["cet-theme"]（light/dark 两档），无保存值时跟随系统。
     旧版 state.theme 的 auto/light/dark 三档在首次启动时迁移到新位置。 */
  var THEME_KEY = 'cet-theme';
  function lsThemeGet() {
    try { return window.localStorage.getItem(THEME_KEY); } catch (e) { return null; }
  }
  function lsThemeSet(v) {
    try { window.localStorage.setItem(THEME_KEY, v); } catch (e) {}
  }
  function systemTheme() {
    try {
      return window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    } catch (e) { return 'light'; }
  }
  function effectiveTheme() {
    var saved = lsThemeGet();
    if (saved === 'light' || saved === 'dark') return saved;
    return systemTheme();
  }
  function applyTheme() {
    var root = document.documentElement;
    var eff = effectiveTheme();
    root.setAttribute('data-theme', eff);
    root.style.colorScheme = eff;
    syncThemeButtons();
  }
  function syncThemeButtons() {
    var eff = effectiveTheme();
    var b = document.getElementById('btn-theme');
    if (b) b.textContent = eff === 'dark' ? '☾' : '☀';
    var lb = document.getElementById('btn-learn-theme');
    if (lb) lb.textContent = eff === 'dark' ? '☾' : '☀';
  }
  function toggleTheme() {
    markThemeAnim();
    var next = effectiveTheme() === 'dark' ? 'light' : 'dark';
    lsThemeSet(next);
    applyTheme();
  }

  /* ---------- 今日页 ---------- */
  function renderToday() {
    screen = 'today';
    var t = todayStr();
    var rec = dayRec(t);
    var counts = bankCounts();
    var uc = counts.unfamiliar;
    function pct(a, b) { return b > 0 ? Math.min(100, Math.round(a / b * 100)) : 0; }
    var lc = counts.learned, total = counts.total;
    var done = allDone();
    var chips = '<div class="tag-row">' +
      '<span class="chip static">待复习 ' + counts.due + ' 词</span>' +
      '<span class="chip static">生疏 ' + uc + ' 词</span>' +
      (rec.quizTotal > 0 ? '<span class="chip static">今日刷题 ' + rec.quizTotal + ' 题 · 对 ' + rec.quizCorrect + '</span>' : '') +
      '</div>';
    var unfamiliarSec = '';
    if (uc > 0) {
      unfamiliarSec = '<div class="card unfamiliar-sec" aria-label="生疏词">' +
        '<div class="unfamiliar-head"><span class="sec-head" style="margin:0">' + tileHtml('alert', 'red') +
        '<h3 style="margin:0">生疏词 · ' + uc + ' 个</h3></span>' +
        '<button class="btn danger unfamiliar-review-btn" id="btn-review-unfamiliar" type="button">复习生疏词</button></div>' +
        '<p class="muted">背词时不认识的词都在这里，到期时排在今日复习最前面，也可以单独复习一遍。到期复习时认识了，就移出生疏名单。</p>' +
        '</div>';
    }
    app.innerHTML =
      '<h2>今日</h2>' +
      /* 今日页顶部查词入口（v1.18）：只是入口，点开进入独立全屏搜索界面，
         不在主页展开结果；输入时在搜索界面里实时联想。 */
      '<div class="card today-dict-card">' +
      '<button class="search-entry" id="today-dict-entry" type="button" aria-label="查单词">' +
      '<span class="search-icon">⌕</span><span>查单词：输入英文或中文…</span></button></div>' +
      '<div class="card stat-trio"><div class="trio">' +
        '<div class="trio-item"><div class="num">' + rec.newDone + '<span class="num-suffix"> / ' + state.targets.newWords + '</span></div><div class="label">今日单词</div><div class="bar-track"><div class="bar-fill" style="transform:scaleX(' + (pct(rec.newDone, state.targets.newWords) / 100) + ');background:var(--accent)"></div></div></div>' +
        '<div class="trio-item"><div class="num">' + rec.reviewDone + '<span class="num-suffix"> / ' + state.targets.review + '</span></div><div class="label">今日复习</div><div class="bar-track"><div class="bar-fill" style="transform:scaleX(' + (pct(rec.reviewDone, state.targets.review) / 100) + ');background:var(--sky)"></div></div></div>' +
        '<div class="trio-item"><div class="num">' + lc + '<span class="num-suffix"> / ' + total + '</span></div><div class="label">已学单词</div><div class="bar-track"><div class="bar-fill" style="transform:scaleX(' + (pct(lc, total) / 100) + ');background:var(--cornflower)"></div></div></div>' +
      '</div></div>' +
      '<div class="card">' +
        '<button class="btn block" id="btn-start-daily"' + (done ? ' disabled' : '') + '>' +
          (done ? '今日任务已完成' : ((rec.newDone + rec.reviewDone) > 0 ? '继续背词' : '开始背词')) + '</button>' +
        '<button class="btn secondary block" id="btn-goto-quiz">去刷题</button>' +
      '</div>' +
      '<div class="net-line"><span id="net-line">' + esc(netStatusLine()) + '</span>' +
      '<button class="net-resync" id="btn-resync" type="button">重新同步</button></div>' +
      chips +
      unfamiliarSec +
      '<div class="card">' + secHeadHtml('calendar', 'indigo', '最近 7 天（新词 + 复习）') + '<div class="bars">' + weekBarsHtml() + '</div></div>' +
      '<div id="article-sec">' + (articleState.mode === 'article' || lsArticleRead()
        ? '' : '<div class="card"><p class="muted">正在加载今日短文…</p></div>') + '</div>';
    document.getElementById('today-dict-entry').addEventListener('click', function () { openSearch('today'); });
    document.getElementById('btn-start-daily').addEventListener('click', function () { startDaily(); });
    document.getElementById('btn-goto-quiz').addEventListener('click', function () { showView('quiz'); });
    var ru = document.getElementById('btn-review-unfamiliar');
    if (ru) ru.addEventListener('click', function () { startUnfamiliarReview(); });
    document.getElementById('btn-resync').addEventListener('click', function () {
      netInfo.bank = '正在同步…';
      netInfo.article = '';
      refreshNetLine();
      checkUpstreamUpdates(true);
      probeArticle();
    });
    loadArticle(false);
    // 打开今日页检查：已背完且短文未到时上报新词触发生成 / 恢复轮询拉取
    maybeReportTodayArticle(false);
  }

  /* ---------- 「我的」页：学习总览 + 每日目标设置 + 设置入口 ---------- */
  var editingTargets = false;
  var editingWheelValue = 35;
  /* 每日新词滚轮（v1.19）：5/10/15…100 每 5 个一档，上下滚动吸附停靠，
     过档轻震动（受按键震动开关门控）；复习数与背完计划随滚动实时更新。
     档高 40px 与 style.css 的 .wheel-item 一致，改一处须同步另一处。 */
  var WHEEL_ITEM_H = 40;
  function bindTargetWheel(remainingWords) {
    var wheel = document.getElementById('wheel-new');
    if (!wheel) return;
    editingWheelValue = snapNewWords(state.targets.newWords);
    var reviewEl = document.getElementById('targets-review-auto');
    var planEl = document.getElementById('targets-plan');
    var items = $all('.wheel-item', wheel);
    function indexOfValue(v) { return Math.round((v - TARGET_MIN) / TARGET_STEP); }
    function valueOfIndex(i) {
      var maxIdx = Math.round((TARGET_MAX - TARGET_MIN) / TARGET_STEP);
      i = Math.max(0, Math.min(maxIdx, i));
      return TARGET_MIN + i * TARGET_STEP;
    }
    function paint() {
      items.forEach(function (it) {
        var sel = +it.getAttribute('data-value') === editingWheelValue;
        it.classList.toggle('selected', sel);
        it.setAttribute('aria-selected', sel ? 'true' : 'false');
      });
      if (reviewEl) {
        reviewEl.innerHTML = '每天复习 <b>' + reviewForNew(editingWheelValue) +
          '</b> 个 · 随新词自动（新词 × 3）';
      }
      if (planEl) planEl.textContent = planText(editingWheelValue, remainingWords);
    }
    function setValue(v, fromScroll) {
      v = snapNewWords(v);
      if (v === editingWheelValue) { paint(); return; }
      editingWheelValue = v;
      paint();
      if (fromScroll) buzz(); // 过档轻震动
    }
    function scrollToValue(v, smooth) {
      var top = indexOfValue(snapNewWords(v)) * WHEEL_ITEM_H;
      var reduced = false;
      try { reduced = !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches); } catch (e) {}
      if (smooth && !reduced && wheel.scrollTo) {
        try { wheel.scrollTo({ top: top, behavior: 'smooth' }); return; } catch (e) {}
      }
      wheel.scrollTop = top;
    }
    // 初始定位：当前值居中（旧手动非档位值吸附到最近档显示，保存才写入）。
    // 下一帧再校一次防布局未完成时被钳到 0；用户已开始滚动则不打断。
    wheel.scrollTop = indexOfValue(editingWheelValue) * WHEEL_ITEM_H;
    if (window.requestAnimationFrame) {
      window.requestAnimationFrame(function () {
        if (wheel.scrollTop === 0 && editingWheelValue !== TARGET_MIN) {
          wheel.scrollTop = indexOfValue(editingWheelValue) * WHEEL_ITEM_H;
        }
      });
    }
    paint();
    /* v1.29 滚轮拖动态放大+残留确认（ColorOS 滑杆语言）：滚动/按住时
       wrap 打 wheel-active 放大亮起，停稳后保留 wheel-residual 约 800ms
       再退场，反馈不随操作结束立即中断。 */
    var wheelWrap = wheel.closest ? wheel.closest('.wheel-wrap') : null;
    var wheelResidualTimer = null;
    function wheelWake() {
      if (!wheelWrap) return;
      wheelWrap.classList.add('wheel-active');
      wheelWrap.classList.remove('wheel-residual');
      if (wheelResidualTimer) clearTimeout(wheelResidualTimer);
      wheelResidualTimer = setTimeout(function () {
        wheelWrap.classList.remove('wheel-active');
        wheelWrap.classList.add('wheel-residual');
        wheelResidualTimer = setTimeout(function () {
          wheelWrap.classList.remove('wheel-residual');
        }, 800);
      }, 180);
    }
    wheel.addEventListener('pointerdown', wheelWake, { passive: true });
    wheel.addEventListener('wheel', wheelWake, { passive: true });
    var rafPending = false;
    var snapTimer = null;
    wheel.addEventListener('scroll', function () {
      wheelWake();
      if (!rafPending) {
        rafPending = true;
        var tickFn = window.requestAnimationFrame || function (fn) { setTimeout(fn, 16); };
        tickFn(function () {
          rafPending = false;
          setValue(valueOfIndex(Math.round(wheel.scrollTop / WHEEL_ITEM_H)), true);
        });
      }
      // 停稳后吸附校正（原生 scroll-snap 之外再兜一层，偏移不到 1px 不动）
      if (snapTimer) clearTimeout(snapTimer);
      snapTimer = setTimeout(function () {
        var top = indexOfValue(editingWheelValue) * WHEEL_ITEM_H;
        if (Math.abs(wheel.scrollTop - top) > 1) scrollToValue(editingWheelValue, true);
      }, 140);
    }, { passive: true });
    items.forEach(function (it) {
      it.addEventListener('click', function () {
        var v = +it.getAttribute('data-value');
        setValue(v, false);
        scrollToValue(v, true);
      });
    });
    wheel.addEventListener('keydown', function (ev) {
      if (ev.key === 'ArrowDown' || ev.key === 'ArrowUp') {
        ev.preventDefault();
        var v = editingWheelValue + (ev.key === 'ArrowDown' ? TARGET_STEP : -TARGET_STEP);
        setValue(v, true);
        scrollToValue(editingWheelValue, true);
      }
    });
  }
  function renderMe() {
    screen = 'me';
    var t = todayStr();
    var rec = dayRec(t);
    var counts = bankCounts();
    var lc = counts.learned, mc = counts.mastered, uc = counts.unfamiliar, total = counts.total;
    var week = last7();
    var weekTotal = week.reduce(function (s, d) { return s + d.total; }, 0);
    var quizHtml = rec.quizTotal > 0
      ? '<div class="num">' + rec.quizCorrect + ' / ' + rec.quizTotal + '</div><div class="label">今日刷题</div><div class="cell-note">答对 / 总题数</div>'
      : '<div class="num">还没刷</div><div class="label">今日刷题</div><div class="cell-note">去刷题页练一组</div>';
    var targetsHtml;
    var remainingWords = Math.max(0, total - lc);
    if (editingTargets) {
      var wheelValue = snapNewWords(state.targets.newWords);
      var wheelItems = '';
      for (var wv = TARGET_MIN; wv <= TARGET_MAX; wv += TARGET_STEP) {
        wheelItems += '<div class="wheel-item' + (wv === wheelValue ? ' selected' : '') +
          '" role="option" aria-selected="' + (wv === wheelValue ? 'true' : 'false') +
          '" data-value="' + wv + '">' + wv + '</div>';
      }
      targetsHtml =
        '<label class="field">每天新词（个）· 上下滚动选择</label>' +
        '<div class="wheel-wrap"><div class="wheel-band" aria-hidden="true"></div>' +
        '<div class="wheel" id="wheel-new" tabindex="0" role="listbox" aria-label="每天新词数量">' +
        '<div class="wheel-list">' + wheelItems + '</div></div></div>' +
        '<div class="targets-auto" id="targets-review-auto">每天复习 <b>' + reviewForNew(wheelValue) +
        '</b> 个 · 随新词自动（新词 × 3）</div>' +
        '<p class="plan-line" id="targets-plan">' + planText(wheelValue, remainingWords) + '</p>' +
        '<div class="btn-row"><button class="btn" id="btn-save-targets">保存目标</button>' +
        '<button class="btn secondary" id="btn-cancel-targets">取消</button></div>';
    } else {
      targetsHtml =
        '<div class="targets-line"><span>每天新学 ' + state.targets.newWords + ' 个 · 复习 ' + state.targets.review + ' 个</span>' +
        '<button class="text-btn" id="btn-edit-targets" type="button">调整</button></div>' +
        '<p class="plan-line">' + planText(state.targets.newWords, remainingWords) + '</p>' +
        '<p class="muted">复习数量随新词自动（新词 × 3）；目标只影响今日新词与复习的取词数量，已学进度不受影响。</p>';
    }
    var paletteName = (PALETTES.filter(function (p) { return p.id === currentPalette; })[0] || PALETTES[0]).name;
    var settingsEntryHtml =
      '<div class="card settings-entry-card"><button class="settings-entry" id="btn-open-settings" type="button">' +
      tileHtml('gear', 'gray') +
      '<span class="settings-entry-main"><span class="setting-title">设置</span>' +
      '<span class="setting-desc">' + paletteName + ' · 震动' + (hapticsOn ? '开' : '关') + '</span></span>' +
      '<span class="settings-entry-chevron" aria-hidden="true">›</span></button></div>';
    var flameInfo = flameLevelFor(streak());
    app.innerHTML =
      '<div class="me-title-row"><h2>我的</h2>' +
      '<button class="flame-entry" id="btn-flame-entry" type="button" aria-label="火苗等级，当前 Lv.' + flameInfo.level + ' ' + esc(flameInfo.name) + '">' +
      flameHtml(Math.max(1, flameInfo.level), 30) +
      '<span>Lv.' + flameInfo.level + ' · ' + esc(flameInfo.name) + '</span></button></div>' +
      '<p class="subtitle">正在备考' + levelName() + ' · 词库共 ' + total + ' 词</p>' +
      '<div class="card">' + secHeadHtml('chart', 'blue', '学习总览') +
      '<div class="stat-grid">' +
        '<div class="stat"><div class="num">' + streak() + ' 天</div><div class="label">连续打卡</div><div class="cell-note">每天学一点，别断</div></div>' +
        '<div class="stat"><div class="num">' + lc + ' / ' + total + '</div><div class="label">已学单词</div><div class="cell-note">背过或刷过题的词</div></div>' +
        '<div class="stat"><div class="num">' + mc + ' 词</div><div class="label">已掌握</div><div class="cell-note">走完 30 天间隔、不再到期</div></div>' +
        '<div class="stat"><div class="num">' + uc + ' 词</div><div class="label">生疏</div><div class="cell-note">复习答对 2 次后移出</div></div>' +
        '<div class="stat"><div class="num">' + weekTotal + ' 次</div><div class="label">最近 7 天</div><div class="cell-note">新词 + 复习 + 刷题</div></div>' +
        '<div class="stat">' + quizHtml + '</div>' +
      '</div>' +
      '<h3>最近 7 天（新词 + 复习）</h3><div class="bars">' + weekBarsHtml() + '</div>' +
      '</div>' +
      '<div class="card">' + secHeadHtml('target', 'orange', '每日目标') + targetsHtml + '</div>' +
      settingsEntryHtml;
    var eb = document.getElementById('btn-edit-targets');
    if (eb) eb.addEventListener('click', function () { editingTargets = true; renderMe(); });
    var cb = document.getElementById('btn-cancel-targets');
    if (cb) cb.addEventListener('click', function () { editingTargets = false; renderMe(); });
    var sb = document.getElementById('btn-save-targets');
    if (sb) sb.addEventListener('click', function () {
      state.targets.newWords = editingWheelValue;
      state.targets.review = reviewForNew(editingWheelValue);
      save();
      editingTargets = false;
      renderMe();
    });
    if (editingTargets) bindTargetWheel(remainingWords);
    document.getElementById('btn-flame-entry').addEventListener('click', function () {
      renderFlameLevels();
    });
    document.getElementById('btn-open-settings').addEventListener('click', function () {
      renderSettings();
      window.scrollTo(0, 0);
      animatePage();
    });
  }

  /* ---------- 设置页（「我的」的子页：震动开关 + 五种主题） ----------
     currentView 保持 'me'，底部「我的」仍高亮；左上角返回按钮与
     安卓返回键/手势（handleBack）都退回「我的」。每日目标留在「我的」页。 */
  /* 说明类内容（v1.15 起各自单独成页）：设置页只留入口行，点进去才看具体内容 */
  var LEGAL_PAGES = [
    { id: 'about', tile: 'info', color: 'blue', title: '关于本应用', body: '<div class="card legal-card">' +
      '<p class="legal-text">我的四六级 · 版本 ' + APP_VERSION + '</p>' +
      '<p class="legal-text">一款大学英语四级 / 六级背单词与刷题应用：四个词库（四级精选、六级精选、四级完整、六级完整）可切换背诵，另有英汉词典可查词，带生疏词与艾宾浩斯复习、刷题、每日短文与打卡统计。学习进度保存在本机，联网时自动更新词库与拉取每日短文，没网照常用本地词库。</p></div>' },
    { id: 'permissions', tile: 'shield', color: 'green', title: '权限说明', body: '<div class="card legal-card">' +
      '<p class="legal-text">本应用只申请以下两项权限：</p>' +
      '<p class="legal-text">· 联网：检查并更新词库、上报当天新词生成并拉取每日短文、播放单词发音、获取近义词 / 常用短语 / 单词联想与反义词数据。无网络时使用本地词库与缓存，核心背词功能不受影响。</p>' +
      '<p class="legal-text">· 震动：点击按钮时的轻微震动反馈，可在「设置」页的「按键震动」开关中随时关闭。</p>' +
      '<p class="legal-text">除此之外，本应用不申请通讯录、位置、相机、麦克风、相册、文件等任何其他权限。</p></div>' },
    { id: 'privacy', tile: 'lock', color: 'purple', title: '隐私政策', body: '<div class="card legal-card">' +
      '<p class="legal-text">本应用不注册账号，不收集姓名、手机号等个人身份信息，不接入广告、统计分析或第三方追踪服务。</p>' +
      '<p class="legal-text">学习进度、打卡记录与各项设置保存在本机（浏览器 / 应用本地存储）中；卸载应用或清除应用数据即可删除。唯一例外：每天背完今日单词后，应用会把当天新学的单词列表（仅单词与日期）上报到短文生成中转频道（ntfy），用于生成当天的今日短文，每天只上报一次。</p>' +
      '<p class="legal-text">联网功能仅用于：从 GitHub 检查词库更新；上报当天新词并从 GitHub Pages 拉取每日短文与单词扩展数据；向有道词典请求单词发音与词典扩展内容；向 Datamuse（WordNet 词关联数据）请求单词反义词。这些请求只包含所查询的单词本身，不包含个人身份信息。网络服务提供方可能按其自身政策记录常规访问日志。</p></div>' },
    { id: 'agreement', tile: 'doc', color: 'orange', title: '用户协议', body: '<div class="card legal-card">' +
      '<p class="legal-text">本应用供个人学习使用。词库、释义、例句与发音来自下述开源来源与在线词典服务，仅供学习参考，可能存在错漏，不保证与考试内容完全一致，也不保证考试结果。</p>' +
      '<p class="legal-text">请勿将本应用用于任何违法用途。应用功能与内容可能随版本更新而调整；继续使用即表示接受更新后的说明。</p></div>' },
    { id: 'licenses', tile: 'book', color: 'indigo', title: '开源许可声明', body: '<div class="card legal-card">' +
      '<p class="legal-text">· 四级精选词库（2607 词）来自开源项目 TypeWords（github.com/zyronon/TypeWords），遵循 GPL-3.0 协议。</p>' +
      '<p class="legal-text">· 六级精选词库（2345 词）来自开源项目 qwerty-learner（github.com/Kaiyiwing/qwerty-learner），遵循 MIT 协议。</p>' +
      '<p class="legal-text">· 四级完整词库（4025 词）与六级完整词库（5278 词）的收词范围按《全国大学英语四、六级考试大纲（2016 年修订版）》附录词表整理，转录数据来自 exam-data/CETVocabulary（github.com/exam-data/CETVocabulary），中文释义主要来自 ECDICT（github.com/skywind3000/ECDICT）。</p>' +
      '<p class="legal-text">· 英汉词典（' + DICT_WORD_COUNT + ' 词）基础词条来自开源英汉词典 ECDICT（github.com/skywind3000/ECDICT），遵循 MIT 协议；其中俚语、口语、网络用语词条的中文释义为本应用整理，词义与语域标注核对参考 Wiktionary 英文俚语条目（en.wiktionary.org），该部分按 CC BY-SA 4.0 共享。</p>' +
      '<p class="legal-text">· 单词考频（卡片上的「考频 N」）来自 exam-data/CETVocabulary（github.com/exam-data/CETVocabulary），按四六级、考研英语、专四专八约 200 套试卷文本统计词频（词形还原口径），数据按 CC BY-NC-SA 4.0 共享；为词级出现次数，义项级次数无可靠开放数据，故不拆分到义项。</p>' +
      '<p class="legal-text">· 单词发音与近义词 / 常用短语 / 单词联想数据来自有道词典在线服务；反义词数据来自 Datamuse（api.datamuse.com，基于 WordNet 词关联）。形近词由本应用用本地词库按拼写相近计算。</p>' +
      '<p class="legal-text">· 安卓应用框架 Capacitor（capacitorjs.com）遵循 MIT 协议。</p></div>' }
  ];
  function renderLegalPage(id) {
    var page = null;
    for (var i = 0; i < LEGAL_PAGES.length; i++) if (LEGAL_PAGES[i].id === id) page = LEGAL_PAGES[i];
    if (!page) { renderSettings(); return; }
    screen = 'settings-legal';
    app.innerHTML =
      '<div class="settings-head"><button class="icon-btn settings-back" id="btn-legal-back" type="button" title="返回设置" aria-label="返回">‹</button>' +
      '<h2>' + page.title + '</h2></div>' + page.body;
    document.getElementById('btn-legal-back').addEventListener('click', function () {
      renderSettings();
      window.scrollTo(0, 0);
      animatePage();
    });
  }
  function renderSettings() {
    screen = 'settings';
    var themeCardsHtml = PALETTES.map(function (p) {
      var sel = p.id === currentPalette;
      return '<button class="theme-card' + (sel ? ' selected' : '') + '" type="button" data-palette-id="' + p.id + '" aria-pressed="' + (sel ? 'true' : 'false') + '">' +
        '<div class="theme-preview" style="background:linear-gradient(120deg,' + p.stops.join(',') + ')">' +
        (sel ? '<span class="theme-check">✓</span>' : '') + '</div>' +
        '<div class="theme-name">' + p.name + '</div>' +
        '<div class="theme-desc">' + p.desc + '</div></button>';
    }).join('');
    app.innerHTML =
      '<div class="settings-head"><button class="icon-btn settings-back" id="btn-settings-back" type="button" title="返回「我的」" aria-label="返回">‹</button>' +
      '<h2>设置</h2></div>' +
      '<div class="card">' +
      '<div class="setting-row"><div class="setting-row-main">' + tileHtml('vibrate', 'green') +
      '<div><div class="setting-title">按键震动</div>' +
      '<div class="setting-desc">每次点击按钮时轻微震动一下</div></div></div>' +
      '<button class="switch' + (hapticsOn ? ' on' : '') + '" id="switch-haptics" type="button" role="switch" aria-checked="' + (hapticsOn ? 'true' : 'false') + '" aria-label="按键震动"><span class="switch-knob"></span></button></div>' +
      '<div class="setting-row" style="margin-top:16px"><div class="setting-row-main">' + tileHtml('skip', 'orange') +
      '<div><div class="setting-title">跳过开屏动画</div>' +
      '<div class="setting-desc">开启后打开软件不再显示开屏动画</div></div></div>' +
      '<button class="switch' + (skipSplashOn ? ' on' : '') + '" id="switch-skip-splash" type="button" role="switch" aria-checked="' + (skipSplashOn ? 'true' : 'false') + '" aria-label="跳过开屏动画"><span class="switch-knob"></span></button></div>' +
      '<div class="setting-row-main" style="margin-top:16px">' + tileHtml('palette', 'pink') +
      '<div><div class="setting-title">主题颜色</div>' +
      '<div class="setting-desc">换一套主题，按钮的液体流光也会跟着换；无界玻璃是视频同款白磨砂玻璃，其余主题是主题色玻璃</div></div></div>' +
      '<div class="theme-grid">' + themeCardsHtml + '</div></div>' +
      '<div class="card settings-entry-card legal-entry-card">' +
      LEGAL_PAGES.map(function (pg) {
        return '<button class="settings-entry legal-entry" type="button" data-legal-id="' + pg.id + '">' +
          tileHtml(pg.tile, pg.color) +
          '<span class="settings-entry-main"><span class="setting-title">' + pg.title + '</span></span>' +
          '<span class="settings-entry-chevron" aria-hidden="true">›</span></button>';
      }).join('') + '</div>';
    document.getElementById('btn-settings-back').addEventListener('click', function () { showView('me'); });
    var sw = document.getElementById('switch-haptics');
    if (sw) sw.addEventListener('click', function () { toggleHaptics(); renderSettings(); });
    var swSkip = document.getElementById('switch-skip-splash');
    if (swSkip) swSkip.addEventListener('click', function () { toggleSkipSplash(); renderSettings(); });
    $all('.theme-card').forEach(function (card) {
      card.addEventListener('click', function () {
        selectPalette(card.getAttribute('data-palette-id'));
        renderSettings();
      });
    });
    $all('[data-legal-id]').forEach(function (row) {
      row.addEventListener('click', function () {
        renderLegalPage(row.getAttribute('data-legal-id'));
        window.scrollTo(0, 0);
        animatePage();
      });
    });
  }

  /* ---------- 背词：扇贝式学习逻辑（v1.20，完全按扇贝单词走） ----------
     今日队列：到期复习在前（生疏到期排最前、其后按逾期先后，截断至
     每日复习上限 − 今日已复习），新词在后（随机抽，数量 = 每日新词目标
     − 今日已学新词；复习上限为新词 ×3，见设置目标）。
     分轮学习：每轮 7 词自评「认识/不认识」，另有小「太简单」。
     - 认识 → 六模块详情确认 → 本轮过关、今天不再出现；
     - 不认识/用过提示 → 进详情，后续两组各再现一次跨组巩固
       （v1.23，不再本组尾部无限重复），仍不认识继续安排再现；
     - 太简单 → 标记已掌握（stage 6），不计今日新词配额、补抽词进下一组。
     每轮背完出小结（曾不认识的词红标）；今日全部完成时火苗弹窗优先、
     不重复弹小结。复习调度 1/2/4/7/15/30 天记忆曲线（INTERVALS 同表，
     旧阶段直接映射、到期日不提前不推后）：到期认识过关进一级，
     不认识阶段重置、次日再见；生疏按生词本语义（不认识自动进，
     到期认识过关移出）。判定只在首次自评时记录一次，轮内再现认识
     只过关不重复记录；小「不认识」改判/取消走快照回滚，
     计数不重复、重复提交幂等；进入下一个词后上一词锁定。
     计数口径：每词每天只计一次（lastDone 守卫），35 个新词指 35 个
     不同的词（太简单不占配额、补抽的新词才计）。 */
  var ROUND_SIZE = 7;
  var session = null; // { title, list, queue, round, roundQueue, roundNo, map, current, currentItem, phase, presentationVerdict, detailOrigin, hintLevel, hintToken, knownMarks, unknownMarks, easyMarks, total }

  function sessionState(word) {
    if (!session.map[word]) {
      session.map[word] = {
        kind: 'new', shown: 0, passed: false, done: false,
        everUnknown: false, judgment: null, snapshot: null, replacement: null,
        repeatRounds: [], hintUsed: false
      };
    }
    return session.map[word];
  }
  function isWordDone(word) {
    var s = session && session.map[word];
    return !!(s && s.passed);
  }
  function buildSession(items, title) {
    if (!items.length) return null;
    session = {
      title: title, list: items.slice(), queue: items.slice(),
      round: [], roundQueue: [], roundNo: 0, map: {},
      current: null, currentItem: null, phase: 'self',
      presentationVerdict: null, detailOrigin: null,
      hintLevel: 0, hintToken: 0,
      knownMarks: 0, unknownMarks: 0, easyMarks: 0, total: items.length
    };
    items.forEach(function (it) { sessionState(it.w.word).kind = it.kind; });
    return session;
  }
  function startDaily() {
    closeExitDialog();
    var t = todayStr();
    var rec = dayRec(t);
    var reviewCap = Math.max(0, state.targets.review - rec.reviewDone);
    var items = dueWords().slice(0, reviewCap).map(function (w) {
      var p = peek(w.word);
      return { w: w, kind: (p && p.unfamiliar) ? 'unfamiliar' : 'review' };
    });
    var newCap = Math.max(0, state.targets.newWords - rec.newDone);
    sample(bank().filter(function (w) {
      var p = peek(w.word);
      return (!p || !p.seen) && !(p && p.unfamiliar);
    }), newCap).forEach(function (w) { items.push({ w: w, kind: 'new' }); });
    if (!items.length) {
      screen = 'learn-empty';
      app.innerHTML = '<h2>背词 · ' + levelName() + '</h2><div class="card empty">' +
        '今日任务已经完成了，明天再来，或者去刷一组题巩固一下。' +
        '</div><button class="btn secondary block" id="btn-back-today">回今日页</button>';
      document.getElementById('btn-back-today').addEventListener('click', function () { showView('today'); });
      animatePage();
      return;
    }
    buildSession(items, '今日学习');
    enterLearnMode();
    startRound();
  }
  function startUnfamiliarReview() {
    closeExitDialog();
    var list = unfamiliarWords();
    if (!list.length) { toast('现在没有生疏词，背过的词都还记得不错。'); return; }
    var items = shuffle(list).map(function (w) { return { w: w, kind: 'unfamiliar' }; });
    buildSession(items, '生疏词复习');
    enterLearnMode();
    startRound();
  }
  function enterLearnMode() {
    stopArticlePolling(); // 切进背词页停短文轮询，背完/回今日页再恢复
    document.body.classList.add('in-learn');
  }
  function exitLearnMode() {
    document.body.classList.remove('in-learn');
    session = null;
    syncStreakPill();
    showView('today');
  }

  /* ---------- 判定记录与快照回滚 ----------
     首次自评判定记录一次（进度/阶段/生疏/当日计数）；改判或取消时
     先恢复判定前快照再重新判定（或不判定），计数不重复、幂等。 */
  function snapshotOf(item) {
    var rec = dayRec(todayStr());
    var dayEntry = state.days[todayStr()];
    return {
      prog: JSON.parse(JSON.stringify(prog(item.w.word))),
      newWordList: (dayEntry && Array.isArray(dayEntry.newWordList)) ? dayEntry.newWordList.slice() : null,
      newDone: rec.newDone, reviewDone: rec.reviewDone,
      knownMarks: session.knownMarks, unknownMarks: session.unknownMarks,
      easyMarks: session.easyMarks,
      everUnknown: sessionState(item.w.word).everUnknown,
      repeatRounds: sessionState(item.w.word).repeatRounds.slice()
    };
  }
  function restoreSnapshot(item) {
    var s = sessionState(item.w.word);
    if (!s.snapshot) return false;
    var snap = s.snapshot;
    state.progress[currentBank().progKey][item.w.word] = JSON.parse(JSON.stringify(snap.prog));
    var rec = dayRec(todayStr());
    var dayEntry = state.days[todayStr()];
    if (dayEntry) {
      if (snap.newWordList) dayEntry.newWordList = snap.newWordList.slice();
      else delete dayEntry.newWordList;
    }
    rec.newDone = snap.newDone;
    rec.reviewDone = snap.reviewDone;
    session.knownMarks = snap.knownMarks;
    session.unknownMarks = snap.unknownMarks;
    session.easyMarks = snap.easyMarks;
    s.everUnknown = snap.everUnknown;
    s.repeatRounds = (snap.repeatRounds || []).slice();
    if (s.replacement) {
      var rw = s.replacement;
      session.queue = session.queue.filter(function (it) { return it.w.word !== rw; });
      session.roundQueue = session.roundQueue.filter(function (it) { return it.w.word !== rw; });
      session.list = session.list.filter(function (it) { return it.w.word !== rw; });
      delete session.map[rw];
      session.total = session.list.length;
      s.replacement = null;
    }
    s.judgment = null;
    s.snapshot = null;
    save();
    return true;
  }
  function drawReplacement(item) {
    var inSession = {};
    session.list.forEach(function (it) { inSession[it.w.word] = 1; });
    var pool = bank().filter(function (w) {
      var p = peek(w.word);
      return (!p || !p.seen) && !(p && p.unfamiliar) && !inSession[w.word];
    });
    if (!pool.length) return;
    var w = sample(pool, 1)[0];
    var it = { w: w, kind: 'new' };
    session.list.push(it);
    session.queue.push(it); // 太简单补抽词进下一组，不塞当前组尾部
    session.total = session.list.length;
    sessionState(w.word).kind = 'new';
    sessionState(item.w.word).replacement = w.word;
  }
  /* verdict: 'known' | 'unknown' | 'easy'。同判定重复提交直接返回（幂等）；
     改判先回滚旧判定。返回是否真的记录了新判定。 */
  function applyJudgment(item, verdict) {
    var s = sessionState(item.w.word);
    if (s.judgment === verdict) return false;
    if (s.judgment) restoreSnapshot(item);
    s.snapshot = snapshotOf(item);
    var p = prog(item.w.word);
    var t = todayStr();
    var kind = item.kind;
    var isNew = !p.seen;
    if (isNew) {
      p.seen = true;
      if (!p.firstSeen) p.firstSeen = t;
      recordTodayNewWord(item.w.word); // 新词首次判定按顺序记入当天词表（短文上报用）
    }
    if (!p.firstSeen) p.firstSeen = t;
    p.seenCount += 1;
    if (verdict === 'known') {
      p.correctCount += 1;
      session.knownMarks += 1;
      if (p.stage < MAX_STAGE) {
        p.stage += 1;
        p.next = addDays(t, INTERVALS[p.stage]);
      }
      // 生词本语义：到期复习认识过关移出生疏（新词首次认识不移出——
      // 新词本就不在生疏里；改判回认识时快照已恢复原状态）
      if (kind !== 'new' && p.unfamiliar) { p.unfamiliar = false; p.removeProg = 0; }
    } else if (verdict === 'unknown') {
      p.wrong += 1;
      session.unknownMarks += 1;
      s.everUnknown = true;
      p.stage = 0;
      p.next = addDays(t, 1); // 阶段重置、次日再见
      p.unfamiliar = true;
      p.removeProg = 0;
    } else { // easy：太简单，标记已掌握
      p.correctCount += 1;
      session.easyMarks += 1;
      p.stage = MAX_STAGE;
      p.next = '';
      p.unfamiliar = false;
      p.removeProg = 0;
    }
    // 当日计数：每词每天只计一次；太简单的新词不占新词配额
    if (p.lastDone !== t) {
      p.lastDone = t;
      var rec = dayRec(t);
      if (kind === 'new') { if (verdict !== 'easy') rec.newDone += 1; }
      else rec.reviewDone += 1;
    }
    s.judgment = verdict;
    save();
    if (verdict === 'easy' && kind === 'new') drawReplacement(item);
    return true;
  }

  /* ---------- 轮次推进（v1.23 严格按扇贝出现逻辑） ----------
     每组 7 个、组末小结；认识的词当天不再出现；不认识/用过提示的词
     在后续两组各再现一次跨组巩固（不再本组尾部无限重复），再现时仍
     不认识/用提示则继续安排后续再现；最后一组有不认识词自动增加
     巩固组；太简单补抽词进下一组。 */
  function pendingRepeatRounds(word) {
    var st = sessionState(word);
    return st.repeatRounds.filter(function (r) { return r > session.roundNo; });
  }
  function hasPendingRepeat(word) { return pendingRepeatRounds(word).length > 0; }
  function scheduleRepeats(item) {
    var st = sessionState(item.w.word);
    [session.roundNo + 1, session.roundNo + 2].forEach(function (r) {
      if (st.repeatRounds.indexOf(r) === -1) st.repeatRounds.push(r);
    });
    st.repeatRounds.sort(function (a, b) { return a - b; });
    st.passed = false;
    st.done = false;
  }
  function dueRepeatItems(roundNo) {
    return session.list.filter(function (it) {
      return sessionState(it.w.word).repeatRounds.indexOf(roundNo) !== -1;
    });
  }
  function hasFutureWork() {
    if (session.queue.length) return true;
    return session.list.some(function (it) { return hasPendingRepeat(it.w.word); });
  }
  function startRound() {
    if (!session) return;
    var nextRoundNo = session.roundNo + 1;
    var repeats = dueRepeatItems(nextRoundNo);
    if (!session.queue.length && !repeats.length) {
      // 队列已空且无到期再现：若还有更远的再现安排，跳到最近一轮巩固
      var future = [];
      session.list.forEach(function (it) {
        pendingRepeatRounds(it.w.word).forEach(function (r) { future.push(r); });
      });
      if (!future.length) { renderLearnDone(); return; }
      nextRoundNo = Math.min.apply(null, future);
      repeats = dueRepeatItems(nextRoundNo);
    }
    session.roundNo = nextRoundNo;
    session.round = repeats.slice(0, ROUND_SIZE);
    var seen = {};
    session.round.forEach(function (it) { seen[it.w.word] = 1; });
    while (session.round.length < ROUND_SIZE && session.queue.length) {
      var it = session.queue.shift();
      if (seen[it.w.word]) continue;
      seen[it.w.word] = 1;
      session.round.push(it);
    }
    // 到期再现超过一组时溢出的顺延到下一组
    repeats.slice(ROUND_SIZE).forEach(function (it) {
      var st = sessionState(it.w.word);
      st.repeatRounds = st.repeatRounds.filter(function (r) { return r !== session.roundNo; });
      if (st.repeatRounds.indexOf(session.roundNo + 1) === -1) st.repeatRounds.push(session.roundNo + 1);
    });
    session.roundQueue = session.round.slice();
    presentNext();
  }
  function presentNext() {
    var item = session.roundQueue.shift();
    if (!item) { advanceLearn(); return; }
    session.currentItem = item;
    session.current = item.w;
    session.phase = 'self';
    session.presentationVerdict = null;
    session.detailOrigin = null;
    session.hintLevel = 0;
    session.hintToken += 1;
    sessionState(item.w.word).hintUsed = false;
    sessionState(item.w.word).shown += 1;
    renderLearnCard();
  }
  function advanceLearn() {
    session.current = null;
    session.currentItem = null;
    session.presentationVerdict = null;
    session.detailOrigin = null;
    if (session.roundQueue.length) { presentNext(); return; }
    if (hasFutureWork()) { renderRoundSummary(); return; }
    renderLearnDone();
  }
  function passCurrent() {
    var item = session.currentItem;
    if (!item) return;
    var s = sessionState(item.w.word);
    // 还有后续组再现安排的词尚未真正过关（跨组巩固完才算）
    if (!hasPendingRepeat(item.w.word)) { s.passed = true; s.done = true; }
    s.snapshot = null; // 进入下一个词后上一词锁定，不再回滚
    advanceLearn();
  }
  /* 详情页「下一个」/ 测试钩子：不认识已安排后续组再现，认识/太简单
     过关；小结页则开始下一组。 */
  function nextLearnCard() {
    if (!session) return;
    if (session.phase === 'summary') { startRound(); return; }
    if (!session.currentItem) { advanceLearn(); return; }
    passCurrent();
  }

  /* 会话内已过关词数（去重后） */
  function sessionDoneTotal() {
    var n = 0;
    session.list.forEach(function (it) { if (isWordDone(it.w.word)) n += 1; });
    return n;
  }
  /* 背词进度区：一条总进度条，条上方文字显示「需要新背诵的」与
     「需要复习的」进度（已过关/总数；生疏词计入需要复习的）。
     卡片页、详情页共用。 */
  function sessionProgressHtml() {
    var total = session.total || 0;
    var done = sessionDoneTotal();
    var pct = total > 0 ? Math.min(100, Math.round(done / total * 100)) : 0;
    var newTotal = 0, newDone = 0, revTotal = 0, revDone = 0;
    session.list.forEach(function (it) {
      var isDone = isWordDone(it.w.word);
      if (it.kind === 'new') { newTotal += 1; if (isDone) newDone += 1; }
      else { revTotal += 1; if (isDone) revDone += 1; }
    });
    function statHtml(label, d, t) {
      return '<div class="sp-stat"><span class="sp-label">' + label + '</span>' +
        '<span class="sp-count"><b>' + d + '</b><span class="sp-total"> / ' + t + '</span></span></div>';
    }
    return '<div class="session-progress">' +
      '<div class="sp-stats">' +
      statHtml('需要新背诵的', newDone, newTotal) +
      '<div class="sp-divider" aria-hidden="true"></div>' +
      statHtml('需要复习的', revDone, revTotal) +
      '</div>' +
      '<div class="bar-track" role="progressbar" aria-label="学习进度" aria-valuemin="0" aria-valuemax="100" aria-valuenow="' + pct + '">' +
      '<div class="bar-fill" style="transform:scaleX(' + (pct / 100) + ');background:var(--cornflower)"></div></div></div>';
  }
  function roundTitleLine() {
    var repeatCount = 0;
    session.list.forEach(function (it) { repeatCount += pendingRepeatRounds(it.w.word).length; });
    var remaining = session.queue.length + session.roundQueue.length +
      (session.currentItem ? 1 : 0) + repeatCount;
    var roundsLeft = Math.ceil(remaining / ROUND_SIZE);
    var totalRounds = session.roundNo + Math.max(0, roundsLeft - 1);
    var roundDone = session.round.filter(function (it) { return isWordDone(it.w.word); }).length;
    return '第 ' + session.roundNo + ' 轮 / 共 ' + Math.max(session.roundNo, totalRounds) +
      ' 轮 · 本轮 ' + roundDone + ' / ' + session.round.length;
  }
  function kindBadge(kind) {
    if (kind === 'unfamiliar') return '<span class="kind-badge kind-unfamiliar">生疏词</span>';
    if (kind === 'review') return '<span class="kind-badge kind-review">复习词</span>';
    return '<span class="kind-badge kind-new">新词</span>';
  }
  /* 单词按词长自动调字号（单行不折行）：卡片 lg 档 / 详情·题干 md 档 */
  function headwordSizeClass(word, size) {
    var len = (word || '').length;
    if (size === 'md') {
      if (len <= 12) return 'hw-30';
      if (len <= 17) return 'hw-24';
      return 'hw-20';
    }
    if (len <= 10) return 'hw-36';
    if (len <= 14) return 'hw-30';
    if (len <= 18) return 'hw-24';
    return 'hw-20';
  }

  function learnHeaderHtml(subtitle) {
    return '<div class="learn-head"><div class="learn-title"><div class="learn-title-main">' + esc(session.title) + ' · ' + levelName() + '</div>' +
      '<div class="learn-title-sub">' + subtitle + '</div></div>' +
      '<div class="learn-head-btns">' +
      '<button class="icon-btn" id="btn-learn-theme" type="button" title="切换深色 / 浅色">◐</button>' +
      '<button class="icon-btn" id="btn-learn-exit" type="button" title="退出背词">✕</button>' +
      '</div></div>';
  }
  function bindLearnHeader() {
    var th = document.getElementById('btn-learn-theme');
    if (th) {
      th.textContent = effectiveTheme() === 'dark' ? '☾' : effectiveTheme() === 'light' ? '☀' : '◐';
      th.addEventListener('click', function () { toggleTheme(); });
    }
    var ex = document.getElementById('btn-learn-exit');
    if (ex) ex.addEventListener('click', function () { openExitDialog('learn'); });
  }
  /* 小「不认识」补救按钮：未选中玻璃描边灰字，选中生疏红。
     v1.23 起全 app 只保留详情页底部这一处小按钮（自评页底部
     左「✕ 不认识」右「✓ 认识」已足够）；详情页在底部行左下
     （bottom=true，小一号行内按钮，与「下一个」同一行）。
     阶梯/详情里呈选中态，再点取消（详情里恢复原判定，
     阶梯/不认识详情里撤销判定回自评页）。 */
  function unknownToggleHtml(selected, bottom) {
    return '<button class="unknown-toggle' + (selected ? ' selected' : '') +
      (bottom ? ' unknown-toggle-bottom' : '') + '" id="btn-unknown-toggle" type="button" ' +
      'aria-pressed="' + (selected ? 'true' : 'false') + '" title="不认识">' +
      (bottom ? '✕ 不认识' : '不认识') + '</button>';
  }
  function bindUnknownToggle(handler) {
    var b = document.getElementById('btn-unknown-toggle');
    if (b) b.addEventListener('click', function (ev) { ev.stopPropagation(); handler(); });
  }
  function audioPillsHtml() {
    return '<div class="audio-row">' +
      '<span class="audio-btn" id="btn-audio-us" role="button" tabindex="0">▶ 美式</span>' +
      '<span class="audio-btn" id="btn-audio-uk" role="button" tabindex="0">▶ 英式</span>' +
      '</div>';
  }
  function bindAudioPills(word) {
    function bindOne(id, type) {
      var el = document.getElementById(id);
      if (!el) return;
      el.addEventListener('click', function (ev) { ev.stopPropagation(); playSingleAccent(word, type); });
      el.addEventListener('keydown', function (ev) {
        if (ev.key === 'Enter' || ev.key === ' ') { ev.preventDefault(); ev.stopPropagation(); playSingleAccent(word, type); }
      });
    }
    bindOne('btn-audio-us', 2);
    bindOne('btn-audio-uk', 1);
  }

  /* 自评页（v1.23 提示模式）：先自评认识/不认识（另有小「太简单」）；
     没想起来主动点卡片出提示——第一次例句挖空、再点联想提示；
     用过任一提示后点「认识」进详情并标注「不认识 / 用过提示」，
     按不认识处理；没用提示点「认识」照常认识过关。卡片不再点击
     翻释义；音频/太简单/底部按钮不误触提示。 */
  function hintStepsFor(item) {
    var steps = [];
    if (item.w.example) steps.push('example');
    steps.push('assoc');
    return steps;
  }
  function maskExampleWord(example, word) {
    var re = new RegExp('\\b' + String(word).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '\\w*', 'gi');
    return String(example || '').replace(re, '＿＿＿＿');
  }
  function renderLearnCard() {
    var item = session.currentItem;
    if (!item) { advanceLearn(); return; }
    var w = item.w;
    screen = 'learn';
    session.phase = 'self';
    var s = sessionState(w.word);
    var badges = examBadgesHtml(w.word) + registerBadgeHtml(w.tag);
    app.innerHTML =
      learnHeaderHtml(esc(roundTitleLine())) +
      sessionProgressHtml() +
      '<div class="flashcard" id="card">' +
        '<div class="front">' +
          '<div class="kind-row">' + kindBadge(s.kind) + badges + '</div>' +
          '<div class="word ' + headwordSizeClass(w.word, 'lg') + '">' + esc(w.word) + '</div>' +
          '<div class="phonetic">' + esc(w.phonetic) + '</div>' +
          audioPillsHtml() +
          '<div class="hint" id="learn-hint-line">先想一想，认识还是不认识 · 没想起来点卡片看提示</div>' +
          '<div class="hint-body" id="hint-area"></div>' +
        '</div>' +
      '</div>' +
      '<div class="btn-row learn-actions">' +
        '<button class="btn danger-ghost" id="btn-unknown">✕ 不认识</button>' +
        '<button class="btn" id="btn-known">✓ 认识</button>' +
      '</div>' +
      (!s.judgment
        ? '<div class="easy-row"><button class="easy-btn" id="btn-easy" type="button">太简单，已掌握</button></div>'
        : '');
    bindLearnHeader();
    var card = document.getElementById('card');
    card.addEventListener('click', function () { revealHint(); });
    bindAudioPills(w.word);
    document.getElementById('btn-known').addEventListener('click', function () { answerLearn(true); });
    document.getElementById('btn-unknown').addEventListener('click', function () { answerLearn(false); });
    var easyBtn = document.getElementById('btn-easy');
    if (easyBtn) easyBtn.addEventListener('click', function (ev) { ev.stopPropagation(); answerEasy(); });
    animateCardSoft(card);
    // 每次出现自动播放发音：先美式，后英式
    playWordAudio(w.word);
  }
  /* 主动点卡片逐级出提示：例句挖空 → 联想提示；用过提示即标记，
     之后点「认识」按不认识处理。无例句直接联想；无联想如实提示。 */
  function revealHint() {
    var item = session && session.currentItem;
    if (!item || session.phase !== 'self') return;
    var steps = hintStepsFor(item);
    if (session.hintLevel >= steps.length) return;
    var step = steps[session.hintLevel];
    session.hintLevel += 1;
    sessionState(item.w.word).hintUsed = true;
    var area = document.getElementById('hint-area');
    var line = document.getElementById('learn-hint-line');
    if (line) {
      line.textContent = session.hintLevel < steps.length
        ? '已用提示 · 再点卡片看下一级提示'
        : '已用提示 · 点「认识」将按不认识处理';
    }
    if (!area) return;
    var w = item.w;
    if (step === 'example') {
      area.innerHTML += '<div class="hint-step" id="hint-step-example">' +
        '<div class="hint-step-label">例句提示</div>' +
        '<div class="example hint-example">' + esc(maskExampleWord(w.example, w.word)) + '</div>' +
        (w.example_cn ? '<div class="example-cn">' + esc(w.example_cn) + '</div>' : '') + '</div>';
      animateCardSoft(document.getElementById('hint-step-example'));
    } else {
      var token = ++session.hintToken;
      area.innerHTML += '<div class="hint-step" id="hint-step-assoc">' +
        '<div class="hint-step-label">联想提示</div>' +
        '<div class="hint-assoc" id="hint-assoc-body"><p class="muted">正在整理联想…</p></div></div>';
      fetchWordExtras(w.word).then(function (ex) {
        if (!session || token !== session.hintToken || session.phase !== 'self') return;
        var body = document.getElementById('hint-assoc-body');
        if (!body) return;
        var story = ex && ex.assoc ? (ex.assoc.story || ex.assoc) : '';
        body.innerHTML = (story && typeof story === 'string')
          ? '<div class="assoc-box"><p style="margin:0">' + esc(story) + '</p></div>'
          : '<p class="muted">这个词暂无联想提示。</p>';
      }).catch(function () {
        if (!session || token !== session.hintToken) return;
        var body = document.getElementById('hint-assoc-body');
        if (body) body.innerHTML = '<p class="muted">这个词暂无联想提示。</p>';
      });
    }
  }

  function answerLearn(known) {
    var item = session && session.currentItem;
    if (!item) return;
    var s = sessionState(item.w.word);
    if (known && !s.hintUsed) {
      // 跨组再现认识只过关、不重复记录（判定已在首次自评时记录）
      if (!s.judgment) applyJudgment(item, 'known');
      session.presentationVerdict = 'known';
      session.detailOrigin = 'known';
      renderWordDetail(item.w, true, true, item.kind);
    } else if (known && s.hintUsed) {
      // 用过提示后点「认识」：跳详情卡片，标注不认识、按不认识处理
      if (s.judgment !== 'unknown') applyJudgment(item, 'unknown');
      scheduleRepeats(item);
      session.presentationVerdict = 'unknown';
      session.detailOrigin = 'hint';
      renderWordDetail(item.w, true, false, item.kind);
    } else {
      if (s.judgment !== 'unknown') applyJudgment(item, 'unknown');
      scheduleRepeats(item);
      session.presentationVerdict = 'unknown';
      session.detailOrigin = 'unknown';
      renderWordDetail(item.w, true, false, item.kind);
    }
  }
  function answerEasy() {
    var item = session && session.currentItem;
    if (!item) return;
    if (sessionState(item.w.word).judgment) return;
    if (sessionState(item.w.word).hintUsed) return; // 用过提示不能再标太简单
    applyJudgment(item, 'easy');
    session.presentationVerdict = 'easy';
    session.detailOrigin = 'easy';
    renderWordDetail(item.w, true, true, item.kind);
  }

  /* 不认识详情里点小「不认识」取消：撤销判定，回自评页 */
  function cancelUnknownToSelf() {
    var item = session && session.currentItem;
    if (!item) return;
    restoreSnapshot(item);
    session.presentationVerdict = null;
    session.detailOrigin = null;
    session.hintLevel = 0;
    sessionState(item.w.word).hintUsed = false;
    renderLearnCard();
  }
  /* 详情页底部左下小「不认识」（全 app 只保留此处与自评页底部）：
     点了「认识」进卡片发现实际不认识可改判，再点取消恢复原判定；
     用过提示标不认识的，取消恢复认识；直接点不认识进详情的，
     取消撤销判定回自评页。改判为不认识时安排后续两组再现，
     取消时快照回滚一并撤销再现安排，计数不重复。 */
  function toggleUnknownInDetail() {
    var item = session && session.currentItem;
    if (!item) return;
    if (session.presentationVerdict === 'unknown') {
      if (session.detailOrigin === 'known' || session.detailOrigin === 'easy' ||
          session.detailOrigin === 'hint') {
        var orig = session.detailOrigin === 'hint' ? 'known' : session.detailOrigin;
        restoreSnapshot(item);
        applyJudgment(item, orig);
        session.presentationVerdict = orig;
        session.detailOrigin = orig;
        renderWordDetail(item.w, true, true, item.kind);
      } else {
        cancelUnknownToSelf();
      }
    } else {
      applyJudgment(item, 'unknown');
      scheduleRepeats(item);
      session.presentationVerdict = 'unknown';
      renderWordDetail(item.w, true, false, item.kind);
    }
  }

  /* 组间小结（v1.23 全屏）：本组词一览，曾不认识且还会再现的词红标；
     「下一组」固定屏幕底部，不用滑到底。今日全部完成时不走小结、
     直接完成页 + 火苗弹窗（不重复弹）。 */
  function renderRoundSummary() {
    stopAudio();
    screen = 'learn-summary';
    session.phase = 'summary';
    var rows = session.round.map(function (it, ri) {
      var s = sessionState(it.w.word);
      var red = s.everUnknown && hasPendingRepeat(it.w.word);
      return '<div class="word-row summary-row' + (red ? ' summary-unknown' : '') + '" style="--d:' + ri + '">' +
        '<div class="row-top"><span class="w">' + esc(it.w.word) +
        (red ? ' <span class="kind-badge kind-unknown">曾不认识 · 还会再现</span>' : '') +
        (s.judgment === 'easy' ? ' <span class="kind-badge kind-known">太简单</span>' : '') +
        '</span><span class="ph">' + esc(it.w.phonetic || '') + '</span></div>' +
        '<div class="m">' + esc(coreMeaningText(it.w)) + '</div></div>';
    }).join('');
    var unknownCount = session.round.filter(function (it) {
      return sessionState(it.w.word).everUnknown && hasPendingRepeat(it.w.word);
    }).length;
    app.innerHTML =
      '<div class="summary-screen">' +
      learnHeaderHtml('第 ' + session.roundNo + ' 组小结') +
      sessionProgressHtml() +
      '<div class="card"><p class="result-big">第 ' + session.roundNo + ' 组背完了</p>' +
      '<p class="muted" style="text-align:center">本组 ' + session.round.length + ' 个词' +
      (unknownCount ? '，其中 ' + unknownCount + ' 个曾不认识（红标），已进生疏名单、后续组还会再现巩固。' : '，全部认识。') +
      '</p></div>' + rows +
      '<div class="summary-actions"><button class="btn block" id="btn-summary-next">下一组</button></div>' +
      '</div>';
    bindLearnHeader();
    var summaryLeaving = false;
    document.getElementById('btn-summary-next').addEventListener('click', function () {
      if (summaryLeaving) return;
      summaryLeaving = true;
      var scr = app.querySelector('.summary-screen');
      var reduced = false;
      try { reduced = !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches); } catch (e) {}
      if (scr && !reduced) { scr.classList.add('summary-out'); setTimeout(startRound, 200); }
      else startRound();
    });
    animatePage(true);
  }

  function renderLearnDone() {
    stopAudio();
    screen = 'learn-done';
    var total = session ? session.total : 0;
    var known = session ? session.knownMarks : 0;
    var unknown = session ? session.unknownMarks : 0;
    var easy = session ? session.easyMarks : 0;
    app.innerHTML =
      '<h2>这一轮背完了</h2>' +
      '<div class="card"><p class="result-big">' + total + ' 个词都背完了。</p>' +
      '<p class="muted" style="text-align:center">认识 ' + known + ' 个 · 不认识 ' + unknown + ' 个' +
      (easy ? ' · 太简单 ' + easy + ' 个' : '') +
      (unknown > 0 ? '，不认识的词已加入「生疏」名单，明天再见。' : '') + '</p>' +
      '<button class="btn block" id="btn-done-back">返回</button></div>';
    document.body.classList.remove('in-learn');
    session = null;
    syncStreakPill();
    animatePage();
    // 今日单词背完后：拉取并缓存今日短文，并上报当天新词触发生成、
    // 轮询拉取（已发布才有，拉不到静默，绝不编造）
    if (studyComplete() && !todayArticleCached()) loadArticle(false);
    maybeReportTodayArticle(false);
    document.getElementById('btn-done-back').addEventListener('click', function () { showView('today'); });
    // 背完一组单词：弹出火苗动画（只写「已经连续 n 天」，不显示等级条件）
    showFlamePopup();
  }

  /* ---------- 释义精简与考频标注（v1.20） ----------
     背词详情/小结/刷题/短文小窗给核心释义（按词性分行高频常用义，标「常考义项」），
     查词（全屏搜索/词库点词）给全义项，并加四级/六级高频（或四级词/六级词）
     徽标与词级「考频 N」徽标。义项取舍口径：现有数据无单义项频率字段，
     按词典释义顺序取每词性首个主干义项（最多 2 个词性、每义项最多 3 个
     同义 chunk），砍旧义/网络义/人名/专业领域义项；局限如 present 的
     vt.提出/呈现因顺序被砍，查词时全义可见。
     考频数据：data/examfreq.js（window.CET_EXAM_FREQ），exam-data/CETVocabulary
     真实词频，约 200 套四六级/考研/专四专八混合试卷统计（词形还原口径），
     CC BY-NC-SA 4.0，随包离线打包；义项级次数无可靠数据、不拆编；
     无数据词不显示次数徽标。分档：≥200 实心朱红、40–199 浅红、1–39 灰。 */
  var EXAM_FREQ = window.CET_EXAM_FREQ || {};
  function examFreqOf(word) {
    var n = EXAM_FREQ[String(word || '').toLowerCase()];
    return (typeof n === 'number' && n > 0) ? n : 0;
  }
  var wordLevelCache = null;
  function wordLevelOf(word) {
    // 词的考试级别：六级新增词为六级，其余大纲词为四级；只在六级精选出现的为六级
    var refs = [WORDS.cet4, WORDS.cet6, WORDS.cet4Full, WORDS.cet6Full];
    if (!wordLevelCache || wordLevelCache.refs.some(function (r, i) { return r !== refs[i]; })) {
      var map = {};
      (WORDS.cet6 || []).forEach(function (w) { if (w && w.word) map[w.word.toLowerCase()] = 'cet6'; });
      (WORDS.cet4 || []).forEach(function (w) { if (w && w.word) map[w.word.toLowerCase()] = 'cet4'; });
      (WORDS.cet4Full || []).forEach(function (w) { if (w && w.word) map[w.word.toLowerCase()] = 'cet4'; });
      (WORDS.cet6Full || []).forEach(function (w) {
        if (w && w.word) map[w.word.toLowerCase()] = w.cet6_addition ? 'cet6' : 'cet4';
      });
      wordLevelCache = { refs: refs, map: map };
    }
    return wordLevelCache.map[String(word || '').toLowerCase()] || null;
  }
  function examBadgesHtml(word) {
    var level = wordLevelOf(word);
    var freq = examFreqOf(word);
    var out = '';
    if (level) {
      var label = (level === 'cet4' ? '四级' : '六级') + (freq >= 40 ? '高频' : '词');
      out += '<span class="badge-in exam-badge exam-level' + (freq >= 40 ? ' is-hot' : '') + '">' + label + '</span>';
    }
    if (freq > 0) {
      var tier = freq >= 200 ? 'freq-high' : (freq >= 40 ? 'freq-mid' : 'freq-low');
      out += '<span class="badge-in exam-badge ' + tier + '" title="约 200 套四六级/考研/专四专八试卷文本中的出现次数">考频 ' + freq + '</span>';
    }
    return out;
  }
  /* 语域标注徽标（v1.28）：查词词典第 4 字段 tag（俚语/口语/网络用语/非正式） */
  function registerBadgeHtml(tag) {
    if (!tag) return '';
    return '<span class="exam-badge register-badge">' + esc(tag) + '</span>';
  }
  var POS_MARK_RE = /(^|[；;。\n])\s*(vt|vi|v|n|adj|adv|prep|conj|pron|art|num|int|aux|abbr|a|ad|pl)\.\s*/g;
  var DROP_SENSE_RE = /\[(人名|计|医|法|经|化|物|生|地|军|体|乐|美|宗|哲|心|语|史|政|农|电|机|建|航|海|矿|冶|纺|食|药|天|气|水|林|牧|渔|商|贸|财|税|保|证|股|期|汇|银|保险)\]/;
  /* 把释义拆成 [{pos, senses:[义项,...]}]：按词性标记分段，义项按 ； 分隔，
     砍掉网络义/人名/专业领域义项（整组砍空则丢弃该组；全砍空时回退原文首义）。 */
  function parseMeaningGroups(meaning, fallbackPos) {
    var text = String(meaning || '').replace(/\r/g, '').trim();
    if (!text) return [];
    var groups = [];
    var marks = [];
    var m;
    POS_MARK_RE.lastIndex = 0;
    while ((m = POS_MARK_RE.exec(text)) !== null) {
      marks.push({ pos: m[2] + '.', start: m.index, bodyStart: m.index + m[0].length });
    }
    function pushGroup(pos, body) {
      var senses = String(body || '').split(/[；;]/).map(function (x) { return x.trim(); })
        .filter(function (x) { return !!x; });
      var kept = senses.filter(function (x) { return !DROP_SENSE_RE.test(x); });
      if (kept.length) groups.push({ pos: pos || '', senses: kept });
      return kept.length > 0;
    }
    if (!marks.length) {
      if (!pushGroup(fallbackPos || '', text)) {
        var first = text.split(/[；;]/)[0].trim();
        if (first) groups.push({ pos: fallbackPos || '', senses: [first] });
      }
      return groups;
    }
    // 第一个词性标记之前的文字（如完整库的无词性释义）作为无词性组
    var head = text.slice(0, marks[0].start).trim();
    if (head) pushGroup('', head);
    marks.forEach(function (mk, i) {
      var end = (i + 1 < marks.length) ? marks[i + 1].start : text.length;
      pushGroup(mk.pos, text.slice(mk.bodyStart, end));
    });
    if (!groups.length) {
      var f = text.split(/[；;]/)[0].trim();
      if (f) groups.push({ pos: fallbackPos || '', senses: [f] });
    }
    return groups;
  }
  function trimSynonyms(sense) {
    // 每义项最多保留 3 个同义 chunk（按 ，、 分隔；括号内逗号不拆）
    var parts = [];
    var depth = 0, cur = '';
    var str = String(sense || '');
    for (var i = 0; i < str.length; i++) {
      var ch = str[i];
      if (ch === '（' || ch === '(') depth += 1;
      if (ch === '）' || ch === ')') depth = Math.max(0, depth - 1);
      if ((ch === '，' || ch === '、' || ch === ',') && depth === 0) {
        parts.push(cur.trim()); cur = '';
      } else cur += ch;
    }
    if (cur.trim()) parts.push(cur.trim());
    return parts.filter(function (x) { return !!x; }).slice(0, 3).join('，');
  }
  /* 核心释义（v1.23 扇贝式给法）：data/core-meanings.js 离线表
     window.CET_CORE_MEANINGS[word] = "adj. 现在的，目前的；出席的，
     在场的 / n. 礼物；现在 / v. 提出；呈现"——按词性分行、每行
     1–3 个高频常用义，多源合并排序 + 高频多义词人工校对生成。
     表里没有的词（词典词等）回退旧口径：最多 2 个词性组首义。 */
  var CORE_MEANINGS = window.CET_CORE_MEANINGS || {};
  function coreMeaningOf(entry) {
    if (!entry || !entry.word) return '';
    return CORE_MEANINGS[String(entry.word).toLowerCase()] || '';
  }
  function coreSenses(entry) {
    var core = coreMeaningOf(entry);
    if (core) {
      return core.split(' / ').map(function (line) {
        var m = line.match(/^([a-z]+\.)\s*(.*)$/);
        return m ? { pos: m[1], sense: m[2] } : { pos: '', sense: line };
      }).filter(function (x) { return !!x.sense; });
    }
    var groups = parseMeaningGroups(entry && entry.meaning, entry && entry.pos);
    return groups.slice(0, 2).map(function (g) {
      return { pos: g.pos, sense: trimSynonyms(g.senses[0]) };
    }).filter(function (x) { return !!x.sense; });
  }
  function coreMeaningText(entry) {
    var core = coreMeaningOf(entry);
    if (core) return core;
    if (!entry || !entry.meaning) return '';
    var senses = coreSenses(entry);
    if (!senses.length) return String(entry.meaning).split('\n')[0];
    return senses.map(function (c) { return (c.pos ? c.pos + ' ' : '') + c.sense; }).join('；');
  }
  /* 释义区 HTML：mode='core' 只给核心释义（按词性分行）；
     mode='full' 给全义项，核心义项逐条加「常考义项」小标注。 */
  /* 常考标注精确匹配（v1.28）：按词性 + 规范化义项 chunk 精确相等才标
     「常考义项」，不再子串包含（旧口径假阳性多：短 chunk 出现在核心表
     任意位置就误标，且不核词性）。规范化：去语域/领域标签与括号说明、
     去标点空格；词性 a.→adj.、ad.→adv.、vt./vi.→v. 归一。 */
  function normPosTag(pos) {
    var p = String(pos || '').trim();
    if (p === 'a.') return 'adj.';
    if (p === 'ad.') return 'adv.';
    if (p === 'vt.' || p === 'vi.') return 'v.';
    return p;
  }
  function normSenseChunk(chunk) {
    return String(chunk || '')
      .replace(/^\s*(<[^>]*>|\[[^\]]*\]|（[^）]*）|\([^)]*\))\s*/g, '')
      .replace(/（[^）]*）/g, '').replace(/\([^)]*\)/g, '')
      .replace(/[，。、；：…·\-—\s.,;:!?/]/g, '');
  }
  function coreChunkMap(entry) {
    var map = {};
    coreSenses(entry).forEach(function (c) {
      var pos = normPosTag(c.pos);
      if (!map[pos]) map[pos] = {};
      String(c.sense).split(/[；;，、,]/).forEach(function (chunk) {
        var k = normSenseChunk(chunk);
        if (k) map[pos][k] = 1;
      });
    });
    return map;
  }
  function meaningHtml(entry, mode) {
    if (!entry || (!entry.meaning && !coreMeaningOf(entry))) return '<span class="muted">正在查词典…</span>';
    if (mode === 'core') {
      // 「常考义项」徽标在释义标题处（detailCardHtml），不在第一行行尾误导
      return coreSenses(entry).map(function (c) {
        return '<div class="sense-row">' + (c.pos ? '<span class="pos">' + esc(c.pos) + '</span> ' : '') +
          '<b>' + esc(c.sense) + '</b></div>';
      }).join('');
    }
    var groups = parseMeaningGroups(entry.meaning, entry.pos);
    if (!groups.length) return '<b>' + esc(entry.meaning).replace(/\n/g, '<br>') + '</b>';
    var hasCore = !!coreMeaningOf(entry);
    var coreMap = hasCore ? coreChunkMap(entry) : null;
    return groups.map(function (g, gi) {
      var gpos = normPosTag(g.pos);
      return g.senses.map(function (sense, si) {
        var chunks = String(sense).split(/[，、,]/).map(function (x) { return x.trim(); }).filter(Boolean);
        var isCore;
        if (coreMap) {
          var set = coreMap[gpos] || coreMap[''] || {};
          isCore = chunks.some(function (ch) {
            var k = normSenseChunk(ch);
            return !!k && (k.length >= 2 || chunks.length === 1) && !!set[k];
          });
        } else {
          isCore = (gi < 2 && si === 0);
        }
        return '<div class="sense-row">' + (si === 0 && g.pos ? '<span class="pos">' + esc(g.pos) + '</span> ' : '') +
          '<b>' + esc(sense) + '</b>' + (isCore ? '<span class="core-badge">常考义项</span>' : '') + '</div>';
      }).join('');
    }).join('');
  }

  /* ---------- 单词详情六模块共享组件（v1.18） ----------
     释义 / 例句 / 单词联想 / 常用短语 / 近义词 / 形近词 / 反义词，
     背词详情页、词库页、刷题页（答题反馈与结算错词）、搜索页共用同一套。
     近义词/形近词/反义词里的词可继续点开下一层详情（叠页 push），
     返回逐级回退（pop），底层页面与滚动位置原样保留。
     数据口径：反义词走 Datamuse/WordNet 词关联数据，联网拉取并缓存到
     IndexedDB，离线或没有公认反义词时留空显示「暂无」，绝不编造；
     形近词用本地四库按拼写相近算（adapt→adopt/adept），真词带释义；
     例句/短语/近义词/联想沿用既有 extras 与词典数据。 */
  var detailStack = []; // 叠页栈：[{ el, word }]
  function localMeaningOf(word) {
    var b = findWordEntry(word);
    if (b && b.meaning) return b.meaning;
    var d = dictExact(String(word || '').toLowerCase());
    return d ? d[2] : '';
  }
  function shortMeaning(m) {
    var s = String(m || '').split('\n')[0];
    return s.length > 26 ? s.slice(0, 26) + '…' : s;
  }
  function wordChipHtml(word) {
    var m = shortMeaning(coreMeaningText({ word: word, meaning: localMeaningOf(word) }));
    return '<button class="word-chip" type="button" data-open-word="' + esc(word) + '">' + esc(word) +
      (m ? '<span class="chip-meaning">' + esc(m) + '</span>' : '') + '</button>';
  }
  function bindWordChips(rootEl) {
    $all('[data-open-word]', rootEl).forEach(function (b) {
      if (b.getAttribute('data-bound')) return;
      b.setAttribute('data-bound', '1');
      b.addEventListener('click', function () { openWordDetail(b.getAttribute('data-open-word')); });
    });
  }
  /* 形近词：本地四库去重后按编辑距离算拼写相近，排除自身与词形变化，
     真词带释义；距离越小、长度越接近越靠前，最多 8 个。 */
  var similarPool = null;
  function buildSimilarPool() {
    var map = {};
    ['cet6Full', 'cet6', 'cet4Full', 'cet4'].forEach(function (k) {
      (WORDS[k] || []).forEach(function (w) {
        if (w && w.word && !map[w.word]) map[w.word] = w;
      });
    });
    similarPool = Object.keys(map).map(function (k) { return map[k]; });
    return similarPool;
  }
  function editDistance(a, b, maxDist) {
    var la = a.length, lb = b.length;
    if (Math.abs(la - lb) > maxDist) return maxDist + 1;
    var prev = [], cur = [], i, j;
    for (j = 0; j <= lb; j++) prev[j] = j;
    for (i = 1; i <= la; i++) {
      cur[0] = i;
      var rowMin = cur[0];
      for (j = 1; j <= lb; j++) {
        cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
        if (cur[j] < rowMin) rowMin = cur[j];
      }
      if (rowMin > maxDist) return maxDist + 1;
      var tmp = prev; prev = cur; cur = tmp;
    }
    return prev[lb];
  }
  function similarWords(word) {
    var w = String(word || '').toLowerCase();
    if (!w) return [];
    var pool = similarPool || buildSimilarPool();
    var maxDist = w.length <= 4 ? 1 : 2;
    var lemmas = {};
    lemmaCandidates(w).forEach(function (c) { lemmas[c] = 1; });
    var out = [];
    for (var i = 0; i < pool.length; i++) {
      var cand = pool[i].word;
      if (!cand || cand === w || lemmas[cand]) continue;
      if (Math.abs(cand.length - w.length) > maxDist) continue;
      if (cand[0] !== w[0] && editDistance(w, cand, maxDist) > maxDist) continue;
      var d = editDistance(w, cand, maxDist);
      if (d <= maxDist) out.push({ word: cand, meaning: pool[i].meaning || '', dist: d, lenDiff: Math.abs(cand.length - w.length) });
    }
    out.sort(function (a, b) { return a.dist - b.dist || a.lenDiff - b.lenDiff || (a.word < b.word ? -1 : 1); });
    return out.slice(0, 8);
  }
  /* 反义词：Datamuse（WordNet 词关联）联网拉取 + IndexedDB 缓存；
     拉不到/离线返回 null，模块留空显示「暂无」，不硬凑、不编造。 */
  var antonymMemCache = {};
  function fetchAntonyms(word) {
    var w = String(word || '').toLowerCase();
    if (!w || !/^[a-z][a-z'-]*$/.test(w)) return Promise.resolve(null);
    if (antonymMemCache[w]) return Promise.resolve(antonymMemCache[w]);
    return idbGet('meta', 'ant:' + w).then(function (row) {
      if (row && Array.isArray(row.words)) {
        antonymMemCache[w] = row.words;
        return row.words;
      }
      return fetch('https://api.datamuse.com/words?rel_ant=' + encodeURIComponent(w) + '&max=12')
        .then(function (r) { if (!r.ok) throw new Error('datamuse ' + r.status); return r.json(); })
        .then(function (list) {
          var words = (Array.isArray(list) ? list : [])
            .map(function (x) { return x && x.word; })
            .filter(function (x) { return x && /^[a-z][a-z-]*$/.test(x) && x !== w; })
            .slice(0, 8);
          antonymMemCache[w] = words;
          idbPut('meta', { key: 'ant:' + w, words: words }).catch(function () {});
          return words;
        });
    }).catch(function () { return null; });
  }
  function modSecHtml(id, title, bodyHtml, delayIdx) {
    return '<div class="detail-sec mod-sec"' + (id ? ' id="' + id + '"' : '') +
      ' style="--d:' + (delayIdx || 0) + '"><h3>' + title + '</h3>' + bodyHtml + '</div>';
  }
  /* 详情卡片（六模块）：badgeRowHtml 可选（背词的种类/认识徽标）；
     异步模块（联想/短语/近义/形近/反义）先占位，loadDetailModules 填充。 */
  function detailCardHtml(w, badgeRowHtml, mode) {
    var badges = examBadgesHtml(w.word);
    return '<div class="card detail-card" data-meaning-mode="' + (mode === 'core' ? 'core' : 'full') + '">' +
      (badgeRowHtml || '') +
      '<div class="detail-word ' + headwordSizeClass(w.word, 'md') + '">' + esc(w.word) + '</div>' +
      '<div class="detail-ph" data-detail-ph>' + esc(w.phonetic || '') + '</div>' +
      (badges ? '<div class="exam-badge-row">' + badges + '</div>' : '') +
      '<div class="audio-row">' +
        '<button class="audio-btn" type="button" data-audio-accent="2">▶ 美式</button>' +
        '<button class="audio-btn" type="button" data-audio-accent="1">▶ 英式</button>' +
      '</div>' +
      modSecHtml('', mode === 'core' ? '释义<span class="core-badge">常考义项</span>' : '释义',
        '<div data-detail-meaning>' + meaningHtml(w, mode === 'core' ? 'core' : 'full') + '</div>', 0) +
      modSecHtml('', '例句',
        w.example
          ? '<div class="ex">' + esc(w.example) + '</div><div class="ex-cn">' + esc(w.example_cn || '') + '</div>'
          : '<p class="muted">这个词在词库里暂无例句。</p>', 1) +
      modSecHtml('sec-assoc', '单词联想', '<p class="muted">正在整理联想、近义词和常用短语…</p>', 2) +
      modSecHtml('sec-phrase', '常用短语', '<p class="muted">正在整理联想、近义词和常用短语…</p>', 3) +
      modSecHtml('sec-syno', '近义词', '<p class="muted">正在整理联想、近义词和常用短语…</p>', 4) +
      modSecHtml('sec-similar', '形近词', '<p class="muted">正在找拼写相近的词…</p>', 5) +
      modSecHtml('sec-antonym', '反义词', '<p class="muted">正在查找反义词…</p>', 6) +
    '</div>';
  }
  function bindDetailAudio(rootEl, word) {
    $all('[data-audio-accent]', rootEl).forEach(function (b) {
      b.addEventListener('click', function () { playSingleAccent(word, +b.getAttribute('data-audio-accent')); });
    });
  }
  /* 填充异步模块（作用域限定在 rootEl 内，叠页互不串扰） */
  function loadDetailModules(rootEl, w) {
    if (!rootEl) return;
    // 形近词：本地计算，同步填充
    var simEl = $('#sec-similar', rootEl);
    if (simEl) {
      var sims = similarWords(w.word);
      simEl.innerHTML = '<h3>形近词</h3>' + (sims.length
        ? sims.map(function (s) { return wordChipHtml(s.word); }).join('')
        : '<p class="muted">暂无拼写相近的词。</p>');
      bindWordChips(simEl);
    }
    // 反义词：联网拉取 + 缓存，离线/无公认反义词留空
    var antEl = $('#sec-antonym', rootEl);
    if (antEl) {
      fetchAntonyms(w.word).then(function (words) {
        if (!antEl.isConnected) return;
        antEl.innerHTML = '<h3>反义词</h3>' + (words && words.length
          ? words.map(wordChipHtml).join('')
          : '<p class="muted">暂无。</p>');
        bindWordChips(antEl);
      });
    }
    // 释义兜底：词条本身没释义（近义词点进来的词）时懒加载词典补上
    if (!w.meaning) {
      var meanEl = $('[data-detail-meaning]', rootEl);
      loadDict().then(function () {
        if (!meanEl || !meanEl.isConnected) return;
        var hit = lookupArticleWord(w.word);
        if (hit && hit.meaning) {
          var cardEl = rootEl.querySelector ? rootEl.querySelector('.detail-card') : null;
          var mode = cardEl && cardEl.getAttribute('data-meaning-mode') === 'core' ? 'core' : 'full';
          meanEl.innerHTML = meaningHtml({ word: w.word, pos: hit.pos, meaning: hit.meaning }, mode);
          var phEl = $('[data-detail-ph]', rootEl);
          if (phEl && !phEl.textContent && hit.phonetic) phEl.textContent = hit.phonetic;
        } else {
          meanEl.innerHTML = '<span class="muted">词典里暂无这个词的释义，可以听发音。</span>';
        }
      }).catch(function () {
        if (meanEl && meanEl.isConnected) meanEl.innerHTML = '<span class="muted">词典加载失败，暂无释义。</span>';
      });
    }
    // 联想 / 常用短语 / 近义词：沿用 extras（缓存/预取包/有道直连）
    fetchWordExtras(w.word).then(function (ex) {
      var assocEl = $('#sec-assoc', rootEl);
      var synoEl = $('#sec-syno', rootEl);
      var phraseEl = $('#sec-phrase', rootEl);
      if (!assocEl || !synoEl || !phraseEl || !assocEl.isConnected) return;
      if (!ex) {
        assocEl.innerHTML = '<h3>单词联想</h3><p class="muted">联想、近义词和常用短语这次没生成出来。</p>' +
          '<button class="btn secondary" type="button" data-extras-retry>重试</button>';
        synoEl.innerHTML = '<h3>近义词</h3><p class="muted">暂无。</p>';
        phraseEl.innerHTML = '<h3>常用短语</h3><p class="muted">暂无。</p>';
        var rb = $('[data-extras-retry]', assocEl);
        if (rb) rb.addEventListener('click', function () { loadDetailModules(rootEl, w); });
        return;
      }
      var phEl = $('[data-detail-ph]', rootEl);
      if (phEl && (ex.uk_ph || ex.us_ph)) {
        var parts = [];
        if (ex.uk_ph) parts.push('英 /' + ex.uk_ph + '/');
        if (ex.us_ph) parts.push('美 /' + ex.us_ph + '/');
        phEl.textContent = parts.join(' · ');
      }
      if (ex.assoc && ex.assoc.story) {
        var segs = (ex.assoc.segments || []).map(function (seg) {
          return '<span class="seg-chip">' + esc(seg.letters) + ' · ' + esc(seg.association) + '</span>';
        }).join('');
        assocEl.innerHTML = '<h3>单词联想</h3><div class="assoc-box"><p style="margin:0">' + esc(ex.assoc.story) + '</p>' +
          (segs ? '<div style="margin-top:8px">' + segs + '</div>' : '') + '</div>';
      } else if (ex.assoc) {
        assocEl.innerHTML = '<h3>单词联想</h3><div class="assoc-box"><p style="margin:0">' + esc(ex.assoc) + '</p></div>';
      } else {
        assocEl.innerHTML = '<h3>单词联想</h3><p class="muted">暂无。</p>';
      }
      var syns = sortSynonymsByPos(ex.synonyms || [], w.pos);
      if (syns.length) {
        synoEl.innerHTML = '<h3>近义词</h3>' + syns.map(function (g) {
          var words = g.words.map(wordChipHtml).join('');
          return '<div class="syno-group"><span class="syno-pos">' + esc(g.pos) + '</span>' +
            (g.tran ? '<span class="muted">' + esc(g.tran) + '</span>' : '') + '<div>' + words + '</div></div>';
        }).join('');
        bindWordChips(synoEl);
      } else {
        synoEl.innerHTML = '<h3>近义词</h3><p class="muted">暂无。</p>';
      }
      if ((ex.phrases || []).length) {
        phraseEl.innerHTML = '<h3>常用短语</h3>' + ex.phrases.map(function (p) {
          return '<div class="phrase-row"><span>' + esc(p.phrase) + '</span><span class="ph-tr">' + esc(p.trans) + '</span></div>';
        }).join('');
      } else {
        phraseEl.innerHTML = '<h3>常用短语</h3><p class="muted">暂无。</p>';
      }
      if (ex.source === 'web') {
        phraseEl.innerHTML += '<p class="muted">近义词与常用短语来自有道词典</p>';
      }
    }).catch(function () { /* 静默：保留加载文案或留空，不编造 */ });
  }
  /* 解析任意单词的详情条目：四库优先，其次英汉词典，再次词形还原，
     都没有也给一个空条目（发音照播、释义由词典懒加载兜底）。 */
  function resolveWordEntry(word) {
    var w = String(word || '').toLowerCase();
    var bankEntry = findWordEntry(w);
    if (bankEntry) return bankEntry;
    var d = dictExact(w);
    if (d) return { word: w, phonetic: d[1] || '', pos: '', meaning: d[2] || '', example: '', example_cn: '', tag: d[3] || '' };
    var cands = lemmaCandidates(w);
    for (var i = 1; i < cands.length; i++) {
      var b2 = findWordEntry(cands[i]);
      if (b2) return { word: w, phonetic: b2.phonetic || '', pos: b2.pos || '', meaning: b2.meaning || '', example: b2.example || '', example_cn: b2.example_cn || '' };
      var d2 = dictExact(cands[i]);
      if (d2) return { word: w, phonetic: d2[1] || '', pos: '', meaning: d2[2] || '', example: '', example_cn: '', tag: d2[3] || '' };
    }
    return { word: w, phonetic: '', pos: '', meaning: '', example: '', example_cn: '' };
  }
  /* 叠页打开单词详情（搜索/词库/刷题/近义形近反义词共用入口） */
  function openWordDetail(word, opts) {
    var entry = resolveWordEntry(word);
    var page = document.createElement('div');
    page.className = 'detail-page';
    page.setAttribute('role', 'dialog');
    page.setAttribute('aria-label', entry.word + ' 单词详情');
    var bankHit = findWordEntry(entry.word);
    var extraHtml = '';
    var hitProgKey = (opts && opts.progKey) || currentBank().progKey;
    if (bankHit) {
      if (!(opts && opts.progKey)) {
        var order = [currentBank()].concat(BANKS.filter(function (b) { return b.id !== currentBank().id; }));
        for (var bi = 0; bi < order.length; bi++) {
          var list = WORDS[order[bi].wordsKey] || [];
          var found = false;
          for (var bj = 0; bj < list.length; bj++) {
            if (list[bj].word && list[bj].word.toLowerCase() === entry.word) { found = true; break; }
          }
          if (found) { hitProgKey = order[bi].progKey; break; }
        }
      }
      var p = peekLevel(hitProgKey, entry.word);
      var isCet6Only = bankHit.cet6_addition;
      extraHtml = '<div class="detail-progress-line">' +
        (isCet6Only ? '<span class="kind-badge kind-review">六级新增词</span> ' : '') +
        esc(progressText(p)) + '</div>' +
        '<button class="btn secondary block" type="button" data-toggle-unfamiliar style="margin-top:10px">' +
        (p && p.unfamiliar ? '移出生疏名单' : '标记为生疏词') + '</button>';
    }
    page.innerHTML = '<div class="detail-page-inner">' +
      '<div class="detail-page-head">' +
      '<button class="icon-btn" type="button" data-detail-back title="返回" aria-label="返回">‹</button>' +
      '<h2>单词详情</h2></div>' +
      detailCardHtml(entry, '', (opts && opts.mode) || 'full') + extraHtml + '</div>';
    document.body.appendChild(page);
    if (detailStack.length) {
      detailStack[detailStack.length - 1].el.classList.add('layer-receded');
    }
    detailStack.push({ el: page, word: entry.word });
    syncLayerRecede();
    $('[data-detail-back]', page).addEventListener('click', closeWordDetail);
    bindDetailAudio(page, entry.word);
    var toggleBtn = $('[data-toggle-unfamiliar]', page);
    if (toggleBtn) {
      toggleBtn.addEventListener('click', function () {
        var rec = progLevel(hitProgKey, entry.word);
        rec.unfamiliar = !rec.unfamiliar;
        if (!rec.unfamiliar) rec.removeProg = 0;
        if (rec.unfamiliar && !rec.seen) { rec.seen = true; rec.firstSeen = rec.firstSeen || todayStr(); }
        save();
        toggleBtn.textContent = rec.unfamiliar ? '移出生疏名单' : '标记为生疏词';
        toast(rec.unfamiliar ? '已标记为生疏词' : '已移出生疏名单');
      });
    }
    playWordAudio(entry.word);
    loadDetailModules(page, entry);
    return entry;
  }
  function closeWordDetail() {
    var top = detailStack.pop();
    if (!top) return;
    stopAudio();
    var el = top.el;
    el.classList.add('pop-out');
    if (detailStack.length) {
      detailStack[detailStack.length - 1].el.classList.remove('layer-receded');
    }
    syncLayerRecede();
    setTimeout(function () { if (el.parentNode) el.parentNode.removeChild(el); }, 330);
  }
  function closeAllWordDetails() {
    while (detailStack.length) {
      var top = detailStack.pop();
      if (top.el.parentNode) top.el.parentNode.removeChild(top.el);
    }
    syncLayerRecede();
  }
  function progressText(p) {
    if (!p || !p.seen) return '还没学过这个词' + (p && p.unfamiliar ? ' · 生疏词' : '');
    var parts = ['已背 ' + (p.seenCount || 0) + ' 次', '答错 ' + (p.wrong || 0) + ' 次'];
    if (p.unfamiliar) {
      parts.push('生疏（到期复习认识后移出）');
    }
    if (p.stage >= MAX_STAGE) parts.push('已掌握（艾宾浩斯第 ' + MAX_STAGE + ' 阶段）');
    else parts.push('艾宾浩斯第 ' + p.stage + ' 阶段 · 当前复习间隔：' + STAGE_LABELS[p.stage] +
      (p.next ? ' · 下次复习 ' + p.next : ''));
    return parts.join(' · ');
  }

  /* ---------- 背词详情页（认识/太简单/不认识/用过提示都进） ----------
     六模块与叠页详情共用同一组件，释义只给常考义项（core 模式）；
     底部行左下小「✕ 不认识」补救按钮（v1.21 起从卡片右上角移至底部，
     与「下一个」同一行）：点了「认识」进卡片发现实际不认识可改判，
     再点取消恢复。非背词场景统一走 openWordDetail 叠页。 */
  function renderWordDetail(w, fromLearn, known, kind) {
    if (!fromLearn) { openWordDetail(w.word); return; }
    screen = 'learn-detail';
    if (session) session.phase = 'detail';
    var doneWords = session ? sessionDoneTotal() : 0;
    var totalWords = session ? session.total : 0;
    var verdict = session ? session.presentationVerdict : null;
    var verdictBadge = verdict === 'easy'
      ? '<span class="kind-badge kind-known">太简单 · 已掌握</span>'
      : (verdict === 'unknown' || known === false
        ? '<span class="kind-badge kind-unknown">' +
          (session && session.detailOrigin === 'hint' ? '不认识 / 用过提示' : '不认识') + '</span>'
        : '<span class="kind-badge kind-known">认识</span>');
    var badgeRow = '<div class="kind-row" style="text-align:center">' + kindBadge(kind || 'new') +
      verdictBadge + '</div>';
    app.innerHTML =
      '<div class="detail-head"><span class="detail-title">单词详情</span><span class="detail-count">' + doneWords + ' / ' + totalWords + '</span></div>' +
      '<div class="learn-detail-wrap">' +
      detailCardHtml(w, badgeRow, 'core') + '</div>' +
      '<div class="detail-actions">' + unknownToggleHtml(verdict === 'unknown', true) +
      '<button class="btn detail-next" id="btn-detail-next">下一个 ›</button></div>';
    sessionProgressHtmlInsert();
    bindDetailAudio(app, w.word);
    bindUnknownToggle(function () { toggleUnknownInDetail(); });
    document.getElementById('btn-detail-next').addEventListener('click', function () { nextLearnCard(); });
    animateCardSoft($('.detail-card'));
    // 详情页每次打开自动播放发音：先美式，后英式
    playWordAudio(w.word);
    loadDetailModules(app, w);
  }
  /* 详情页顶栏下方的会话进度条（与卡片页共用同一数据） */
  function sessionProgressHtmlInsert() {
    var head = document.querySelector('.detail-head');
    if (!head || !session) return;
    var div = document.createElement('div');
    div.innerHTML = sessionProgressHtml();
    head.parentNode.insertBefore(div.firstChild, head.nextSibling);
  }

  /* ---------- 刷题 ---------- */
  var quiz = null; // { questions, idx, correct, wrongList, scope, type }
  function renderQuizSetup() {
    screen = 'quiz-setup';
    var counts = bankCounts();
    var uc = counts.unfamiliar;
    var lc = counts.learned;
    var total = counts.total;
    app.innerHTML =
      '<h2>刷题 · ' + levelName() + '</h2>' +
      '<div class="card"><p class="muted" style="margin-top:0">四选一，答错的词会进「生疏」名单，可以只练生疏词；到期复习认识后移出。</p>' +
      '<h3 style="margin-top:0">出题范围</h3>' +
      '<div class="seg-track" id="scope-row"><span class="seg-thumb" aria-hidden="true"></span>' +
        '<button class="chip active" data-scope="learned" type="button">学过的词（' + lc + '）</button>' +
        '<button class="chip" data-scope="unfamiliar" type="button">只练生疏词（' + uc + '）</button>' +
        '<button class="chip" data-scope="all" type="button">整个词库（' + total + '）</button>' +
      '</div>' +
      '<h3>题型</h3>' +
      '<div class="seg-track" id="type-row"><span class="seg-thumb" aria-hidden="true"></span>' +
        '<button class="chip active" data-type="en2cn" type="button">看英选中</button>' +
        '<button class="chip" data-type="cn2en" type="button">看中选英</button>' +
        '<button class="chip" data-type="mixed" type="button">混合</button>' +
      '</div>' +
      '<h3>题量</h3>' +
      '<div class="seg-track" id="size-row"><span class="seg-thumb" aria-hidden="true"></span>' +
        '<button class="chip active" data-size="10" type="button">10 题</button>' +
        '<button class="chip" data-size="20" type="button">20 题</button>' +
        '<button class="chip" data-size="30" type="button">30 题</button>' +
      '</div>' +
      '<p class="muted">每轮按所选题量出题，答错自动标为生疏；范围词不足时，会从词库里补充。看英选中的题出现时会自动读发音。</p>' +
      '<button class="btn block" id="btn-start-quiz">开始刷题</button>' +
      (uc ? '<button class="btn secondary block" id="btn-u-quiz">生疏测验（' + uc + ' 个）</button>' : '') +
      '<p class="muted" id="quiz-scope-note" style="display:none"></p>' +
      '</div>';
    var scope = 'learned', type = 'en2cn', size = 10;
    function poolSize() {
      if (scope === 'unfamiliar') return uc;
      if (scope === 'all') return total;
      return lc;
    }
    function checkPool() {
      var n = poolSize();
      var note = document.getElementById('quiz-scope-note');
      var startBtn = document.getElementById('btn-start-quiz');
      if (n < 4) {
        startBtn.disabled = true;
        note.style.display = '';
        note.textContent = '这个范围里只有 ' + n + ' 个词，至少需要 4 个才能出题。先去背一组新词吧。';
      } else {
        startBtn.disabled = false;
        note.style.display = 'none';
      }
    }
    function positionSeg(trackId) {
      var track = document.getElementById(trackId);
      if (!track) return;
      var thumb = track.querySelector('.seg-thumb');
      var active = track.querySelector('.chip.active');
      if (!thumb || !active) return;
      thumb.style.width = active.offsetWidth + 'px';
      thumb.style.transform = 'translateX(' + active.offsetLeft + 'px)';
    }
    function positionAllSegs() { ['scope-row', 'type-row', 'size-row'].forEach(positionSeg); }
    positionAllSegs();
    if (window.requestAnimationFrame) requestAnimationFrame(positionAllSegs);
    $all('#scope-row .chip').forEach(function (c) {
      c.addEventListener('click', function () {
        $all('#scope-row .chip').forEach(function (x) { x.classList.remove('active'); });
        c.classList.add('active');
        scope = c.getAttribute('data-scope');
        positionSeg('scope-row');
        checkPool();
      });
    });
    $all('#type-row .chip').forEach(function (c) {
      c.addEventListener('click', function () {
        $all('#type-row .chip').forEach(function (x) { x.classList.remove('active'); });
        c.classList.add('active');
        type = c.getAttribute('data-type');
        positionSeg('type-row');
      });
    });
    $all('#size-row .chip').forEach(function (c) {
      c.addEventListener('click', function () {
        $all('#size-row .chip').forEach(function (x) { x.classList.remove('active'); });
        c.classList.add('active');
        size = parseInt(c.getAttribute('data-size'), 10) || 10;
        positionSeg('size-row');
      });
    });
    document.getElementById('btn-start-quiz').addEventListener('click', function () { startQuiz(scope, type, size); });
    var uq = document.getElementById('btn-u-quiz');
    if (uq) uq.addEventListener('click', function () { startQuiz('unfamiliar', 'mixed', 10); });
    checkPool();
  }

  function startQuiz(scope, type, size) {
    closeExitDialog();
    var pool;
    if (scope === 'unfamiliar') {
      pool = unfamiliarWords();
      if (pool.length < 4) {
        screen = 'quiz-empty';
        app.innerHTML = '<h2>刷题</h2><div class="card empty">这个范围里只有 ' + pool.length + ' 个词，至少需要 4 个才能出题。先去背一组新词吧。</div>' +
          '<button class="btn secondary block" id="btn-q-back">返回</button>';
        document.getElementById('btn-q-back').addEventListener('click', function () { renderQuizSetup(); animatePage(); });
        animatePage();
        return;
      }
    } else if (scope === 'learned') {
      pool = bank().filter(function (w) { var p = peek(w.word); return p && p.seen; });
    } else {
      pool = bank();
    }
    var count = Math.min(size || QUIZ_SIZE, pool.length);
    var all = bank();
    var picked = sample(pool, count);
    var questions = picked.map(function (w) {
      var t = type === 'mixed' ? (Math.random() < 0.5 ? 'en2cn' : 'cn2en') : type;
      var stem, answer, key;
      // 刷题只考常考义项（释义精简口径），干扰项同口径
      if (t === 'en2cn') { stem = w.word; answer = coreMeaningText(w); key = 'meaning'; }
      else { stem = coreMeaningText(w); answer = w.word; key = 'word'; }
      // 干扰项随机抽下标即可，不再为每道题整表 filter+洗牌（大词库出题更快）
      var distract = [];
      var usedIdx = {};
      var guard = 0;
      while (distract.length < 3 && guard < 60 && all.length > 1) {
        guard += 1;
        var di = Math.floor(Math.random() * all.length);
        if (usedIdx[di]) continue;
        usedIdx[di] = 1;
        var cand = all[di];
        var candVal = key === 'meaning' ? coreMeaningText(cand) : cand[key];
        if (cand.word === w.word || candVal === answer || distract.indexOf(candVal) !== -1) continue;
        distract.push(candVal);
      }
      if (distract.length < 3) {
        for (var fi = 0; fi < all.length && distract.length < 3; fi++) {
          var fv = key === 'meaning' ? coreMeaningText(all[fi]) : all[fi][key];
          if (all[fi].word !== w.word && fv !== answer && distract.indexOf(fv) === -1) distract.push(fv);
        }
      }
      var options = shuffle([answer].concat(distract));
      return { word: w, type: t, stem: stem, answer: answer, options: options, picked: null };
    });
    quiz = { questions: questions, idx: 0, correct: 0, wrongList: [], scope: scope, type: type };
    renderQuestion();
  }

  function renderQuestion() {
    screen = 'quiz';
    var q = quiz.questions[quiz.idx];
    var typeLabel = q.type === 'en2cn' ? '看英文，选中文释义' : '看中文，选英文单词';
    var opts = q.options.map(function (o, i) {
      return '<button class="opt" type="button" data-i="' + i + '">' + esc(o) + '</button>';
    }).join('');
    var answered = quiz.questions.filter(function (x) { return x.picked !== null; }).length;
    var pctQ = Math.round(answered / quiz.questions.length * 100);
    app.innerHTML =
      '<div class="quiz-head"><span class="quiz-title">刷题 · ' + levelName() + '</span>' +
      '<span class="quiz-count">' + (quiz.idx + 1) + ' / ' + quiz.questions.length + ' · 已对 ' + quiz.correct + '</span>' +
      '<button class="icon-btn" id="btn-quiz-exit" type="button" title="退出刷题">✕</button></div>' +
      '<div class="quiz-progress"><div class="quiz-progress-fill" style="transform:scaleX(' + (pctQ / 100) + ')"></div></div>' +
      '<div class="card"><div class="q-type">' + typeLabel + '</div>' +
      '<div class="q-stem ' + (q.type === 'en2cn' ? headwordSizeClass(q.stem, 'md') : 'q-stem-cn') + '">' + esc(q.stem) + '</div>' +
      (q.type === 'en2cn'
        ? '<div class="audio-row">' +
          '<button class="audio-btn" id="btn-q-audio-us" type="button">▶ 美式</button>' +
          '<button class="audio-btn" id="btn-q-audio-uk" type="button">▶ 英式</button>' +
          '</div>'
        : '') +
      '<div id="opts">' + opts + '</div>' +
      '<div id="q-feedback" class="muted" style="display:none"></div>' +
      '<button class="btn block" id="btn-next-q" style="display:none">下一题</button></div>';
    $all('#opts .opt').forEach(function (b) {
      b.addEventListener('click', function () { answerQuiz(b); });
    });
    document.getElementById('btn-next-q').addEventListener('click', function () {
      quiz.idx += 1;
      if (quiz.idx >= quiz.questions.length) renderQuizResult();
      else renderQuestion();
    });
    document.getElementById('btn-quiz-exit').addEventListener('click', function () { openExitDialog('quiz'); });
    if (q.type === 'en2cn') {
      document.getElementById('btn-q-audio-us').addEventListener('click', function () { playSingleAccent(q.word.word, 2); });
      document.getElementById('btn-q-audio-uk').addEventListener('click', function () { playSingleAccent(q.word.word, 1); });
      // 看英选中的题每次出现自动播放发音：先美式，后英式（看中选英不播，避免泄露答案）
      playWordAudio(q.word.word);
    }
    animatePage(true);
  }

  function answerQuiz(btn) {
    var q = quiz.questions[quiz.idx];
    if (q.picked !== null) return;
    var chosen = q.options[+btn.getAttribute('data-i')];
    q.picked = chosen;
    var ok = chosen === q.answer;
    if (ok) {
      quiz.correct += 1;
    } else {
      quiz.wrongList.push(q.word);
    }
    $all('#opts .opt').forEach(function (b) {
      b.disabled = true;
      if (b.textContent === q.answer) b.classList.add('correct');
      else if (b === btn) b.classList.add('wrong');
    });
    var fb = document.getElementById('q-feedback');
    fb.style.display = '';
    fb.innerHTML = (ok ? '答对了。' :
      '答错了，正确答案是「' + esc(q.answer) + '」。' +
      (q.word.example ? '<div class="ex">' + esc(q.word.example) + '</div><div class="ex-cn">' + esc(q.word.example_cn) + '</div>' : '')) +
      '<div style="margin-top:10px"><button class="btn secondary" id="btn-q-detail" type="button">查看单词详情</button></div>';
    document.getElementById('btn-q-detail').addEventListener('click', function () { openWordDetail(q.word.word, { mode: 'core' }); });
    var nextBtn = document.getElementById('btn-next-q');
    nextBtn.style.display = '';
    nextBtn.textContent = quiz.idx + 1 >= quiz.questions.length ? '看结果' : '下一题';
  }

  /* 整轮结算：点「看结果」时一次性记录本轮答题（中途退出不记录） */
  function submitQuizRound() {
    var t = todayStr();
    var rec = dayRec(t);
    rec.quizTotal += quiz.questions.length;
    rec.quizCorrect += quiz.correct;
    quiz.questions.forEach(function (q) {
      var ok = q.picked === q.answer;
      var p = prog(q.word.word);
      var isNew = !p.seen;
      if (isNew) { p.seen = true; p.firstSeen = t; }
      if (!p.firstSeen) p.firstSeen = t;
      p.seenCount += 1;
      if (ok) {
        p.correctCount += 1;
        // 生词本语义：到期复习认识过关移出生疏（刷题答对同口径）
        if (!isNew && p.unfamiliar) { p.unfamiliar = false; p.removeProg = 0; }
        if (isNew && p.stage === 0) { p.stage = 1; p.next = addDays(t, INTERVALS[1]); }
      } else {
        p.wrong += 1;
        p.unfamiliar = true;
        p.removeProg = 0;
        p.stage = 0;
        p.next = addDays(t, 1);
      }
    });
    save();
  }

  function renderQuizResult() {
    stopAudio();
    screen = 'quiz-result';
    submitQuizRound();
    var total = quiz.questions.length;
    var wrong = total - quiz.correct;
    var rate = total > 0 ? Math.round(quiz.correct / total * 100) : 0;
    var listHtml = quiz.wrongList.length
      ? quiz.wrongList.map(function (w) {
          return '<div class="word-row" data-word="' + esc(w.word) + '" role="button" tabindex="0" aria-label="查看 ' + esc(w.word) + ' 详情"><div class="row-top"><span class="w">' + esc(w.word) + '</span>' +
            '<span class="ph">' + esc(w.phonetic) + '</span></div><div class="m">' + esc(coreMeaningText(w)) + '</div></div>';
        }).join('')
      : '<p class="muted">全部答对，没有错词。</p>';
    app.innerHTML =
      '<h2>刷题结果</h2>' +
      '<div class="card"><p class="result-big">' + quiz.correct + ' / ' + total + '</p>' +
      '<p class="muted" style="text-align:center">' + total + ' 题答对 ' + quiz.correct + ' 题，正确率 ' + rate + '%。' +
      (quiz.wrongList.length ? '答错的 ' + quiz.wrongList.length + ' 个词已加入「生疏」名单。' : '') + '</p>' +
      '<button class="btn block" id="btn-quiz-again">再来一轮</button>' +
      (quiz.wrongList.length ? '<button class="btn secondary block" id="btn-quiz-wrong">生疏测验</button>' : '') +
      '<button class="btn ghost block" id="btn-quiz-today">回今日页</button></div>' +
      '<h3>本次错词</h3>' + listHtml;
    var scope = quiz.scope, type = quiz.type;
    quiz = null;
    document.getElementById('btn-quiz-again').addEventListener('click', function () { startQuiz(scope, type, QUIZ_SIZE); });
    var qw = document.getElementById('btn-quiz-wrong');
    if (qw) qw.addEventListener('click', function () { startQuiz('unfamiliar', 'mixed', 10); });
    document.getElementById('btn-quiz-today').addEventListener('click', function () { showView('today'); });
    $all('.word-row[data-word]').forEach(function (row) {
      row.addEventListener('click', function () { openWordDetail(row.getAttribute('data-word')); });
    });
    animatePage();
  }

  /* ---------- 词库 ---------- */
  var bankCategoryId = null; // null = 四类入口；否则为分类 id
  var bankFilter = 'all'; // all | new | learning | mastered | unfamiliar
  var bankQuery = '';
  var bankVisible = 200;
  var bankOpenKey = null;
  var bankCatsCache = null;
  function bankCategories() {
    // 分类对象缓存：词库数组引用没变就不重建（联网更新替换数组时自动失效）
    if (bankCatsCache && bankCatsCache.every(function (c, i) { return c.entries === (WORDS[BANKS[i].wordsKey] || []); })) {
      return bankCatsCache;
    }
    bankCatsCache = BANKS.map(function (b) {
      return { id: b.id, name: b.name, short: b.short, level: b.level, core: b.core,
        progKey: b.progKey, entries: WORDS[b.wordsKey] || [], desc: b.desc, _set: null, _search: null };
    });
    return bankCatsCache;
  }
  function categoryWordSet(category) {
    if (!category._set) {
      category._set = {};
      category.entries.forEach(function (e) { category._set[e.word] = 1; });
    }
    return category._set;
  }
  function categorySearchIndex(category) {
    // 搜索索引（小写单词 + 释义）只建一次，逐字输入搜索不再对全表反复 toLowerCase
    if (!category._search) {
      category._search = category.entries.map(function (w) {
        return w.word.toLowerCase() + '\n' + String(w.meaning || '');
      });
    }
    return category._search;
  }
  function statusOf(w, progKey) {
    var p = peekLevel(progKey || currentBank().progKey, w.word);
    if (p && p.unfamiliar) {
      return { tone: 'unfamiliar', label: '生疏' };
    }
    if (!p || !p.seen) return { tone: 'new', label: '未学' };
    if (p.stage >= MAX_STAGE) return { tone: 'mastered', label: '已掌握' };
    return { tone: 'learning', label: '学习中 · ' + p.stage + '/' + MAX_STAGE };
  }
  function learnedInCategory(category) {
    // 只遍历有进度的词（通常远少于词库总量），用缓存词集核对归属
    var set = categoryWordSet(category);
    var prog = state.progress[category.progKey] || {};
    var learned = 0;
    Object.keys(prog).forEach(function (word) {
      if (set[word] && prog[word] && prog[word].seen) learned += 1;
    });
    return learned;
  }
  function renderBank(q) {
    if (typeof q === 'string') bankQuery = q;
    var categories = bankCategories();
    var category = null;
    categories.forEach(function (c) { if (c.id === bankCategoryId) category = c; });
    if (!category) {
      screen = 'bank-cats';
      var curBank = currentBank();
      app.innerHTML =
        '<h2>词库</h2>' +
        '<p class="subtitle">点卡片看单词，点「背这个词库」直接切换正在背的词库；背词、刷题、今日进度自动跟随，每库进度各自保留。完整词库按《全国大学英语四、六级考试大纲（2016年修订版）》词表收录。英汉词典可查 ' + DICT_WORD_COUNT + ' 词。</p>' +
        '<div class="bank-cat-grid">' + categories.map(function (c) {
          var isCur = c.id === curBank.id;
          return '<div class="glass-card bank-cat-card' + (isCur ? ' is-current' : '') + '" data-category="' + c.id + '">' +
            '<button class="bank-cat-open" type="button" data-category-open="' + c.id + '" ' +
            'aria-label="打开' + esc(c.name) + '，共 ' + c.entries.length + ' 词">' +
            '<span class="bank-cat-head">' + tileHtml('book', c.core ? 'blue' : 'purple') + '<span class="bank-cat-name">' + esc(c.name) + '</span>' +
            '<span class="bank-cat-arrow" aria-hidden="true">›</span></span>' +
            '<span class="bank-cat-count">' + c.entries.length + '<small> 词</small></span>' +
            '<span class="bank-cat-desc">' + esc(c.desc) + '</span>' +
            '<span class="bank-cat-tags">' +
              (isCur ? '<span class="badge status-learning">正在背</span>' : '') +
              '<span class="badge status-new">已学 ' + learnedInCategory(c) + ' 词</span>' +
            '</span></button>' +
            (isCur
              ? '<button class="btn bank-cat-switch" type="button" data-bank-switch="' + c.id + '" aria-pressed="true" disabled>正在背这个词库</button>'
              : '<button class="btn secondary bank-cat-switch" type="button" data-bank-switch="' + c.id + '" aria-pressed="false">背这个词库</button>') +
            '</div>';
        }).join('') + '</div>' +
        '<div class="glass-card bank-cat-card dict-cat-card" id="dict-cat-card">' +
        '<button class="bank-cat-open" type="button" id="dict-cat-open" ' +
        'aria-label="打开英汉词典查词，共 ' + DICT_WORD_COUNT + ' 词">' +
        '<span class="bank-cat-head">' + tileHtml('search', 'teal') + '<span class="bank-cat-name">英汉词典</span>' +
        '<span class="bank-cat-arrow" aria-hidden="true">›</span></span>' +
        '<span class="bank-cat-count">' + DICT_WORD_COUNT + '<small> 词</small></span>' +
        '<span class="bank-cat-desc">开源英汉词典 ECDICT，输入英文或中文查词，带音标、释义与发音，离线可用</span>' +
        '</button>' +
        '<button class="btn bank-cat-switch" type="button" id="dict-cat-btn">查单词</button>' +
        '</div>';
      document.getElementById('dict-cat-open').addEventListener('click', openDict);
      document.getElementById('dict-cat-btn').addEventListener('click', openDict);
      $all('[data-bank-switch]').forEach(function (btn) {
        btn.addEventListener('click', function (ev) {
          ev.stopPropagation();
          setBank(btn.getAttribute('data-bank-switch'));
        });
      });
      $all('.bank-cat-card[data-category]').forEach(function (card) {
        card.addEventListener('click', function (ev) {
          if (ev.target && ev.target.closest && ev.target.closest('[data-bank-switch]')) return;
          bankCategoryId = card.getAttribute('data-category');
          bankFilter = 'all';
          bankQuery = '';
          bankVisible = 200;
          bankOpenKey = null;
          renderBank();
          window.scrollTo(0, 0);
          animatePage();
        });
      });
      return;
    }
    screen = 'bank-list';

    var query = bankQuery.trim().toLowerCase();
    var rawQuery = bankQuery.trim();
    var searchIdx = query ? categorySearchIndex(category) : null;
    var list = category.entries.filter(function (w, wi) {
      if (bankFilter !== 'all') {
        var tone = statusOf(w, category.progKey).tone;
        if (tone !== bankFilter) return false;
      }
      if (!query) return true;
      var hay = searchIdx[wi];
      return hay.indexOf(query) !== -1 || hay.indexOf(rawQuery) !== -1;
    });
    var shown = list.slice(0, bankVisible);
    var rows = shown.map(function (w) {
      var st = statusOf(w, category.progKey);
      var statusChip = '<span class="badge status-' + st.tone + '">' + esc(st.label) + '</span>';
      return '<div class="word-row" data-word="' + esc(w.word) + '" role="button" tabindex="0" aria-label="查看 ' + esc(w.word) + ' 详情">' +
        '<div class="row-top"><span class="w">' + esc(w.word) + ' ' + statusChip +
        (w.cet6_addition ? ' <span class="badge status-learning">六级新增词</span>' : '') +
        examBadgesHtml(w.word) + '</span>' +
        '<span class="ph">' + esc(w.phonetic || '') + '</span></div>' +
        '<div class="m bank-row-meaning">' + esc(shortMeaning(coreMeaningText(w))) + '</div>' +
        '</div>';
    }).join('');
    function filterChip(value, label) {
      return '<button class="chip' + (bankFilter === value ? ' active' : '') + '" data-slide-select="" data-f="' + value +
        '" type="button" aria-pressed="' + (bankFilter === value ? 'true' : 'false') + '">' + label + '</button>';
    }
    app.innerHTML =
      '<button class="btn ghost bank-back" id="btn-bank-back" type="button" aria-label="返回词库分类">‹ 全部词库</button>' +
      '<h2>' + esc(category.name) + '</h2>' +
      '<p class="subtitle">共 ' + category.entries.length + ' 词 · ' + esc(category.desc) + '，点开任意词看释义。</p>' +
      (category.id === currentBank().id
        ? '<button class="btn block" type="button" disabled>正在背这个词库</button>'
        : '<button class="btn block" id="btn-set-bank" type="button">设为正在背的词库</button>') +
      '<div class="card"><div class="search-wrap"><span class="search-icon">⌕</span>' +
        '<input type="search" id="bank-search" aria-label="搜索单词或中文释义" placeholder="搜索单词或中文释义…" value="' +
        esc(bankQuery) + '" autocomplete="off"></div>' +
      '<div class="tag-row">' +
        filterChip('all', '全部') + filterChip('new', '未学') + filterChip('learning', '学习中') +
        filterChip('mastered', '已掌握') + filterChip('unfamiliar', '生疏') +
      '</div><p class="bank-result-count">' + list.length + ' 个词</p></div>' +
      (list.length ? rows : '<div class="card empty">没有符合条件的词。</div>') +
      (list.length > bankVisible
        ? '<button class="btn ghost block bank-more" id="btn-bank-more" type="button" aria-label="显示更多单词，已显示 ' +
          bankVisible + ' 个，共 ' + list.length + ' 个">显示更多（已显示 ' + bankVisible + ' / ' + list.length + '）</button>'
        : '');
    document.getElementById('btn-bank-back').addEventListener('click', backToBankCats);
    var setBankBtn = document.getElementById('btn-set-bank');
    if (setBankBtn) setBankBtn.addEventListener('click', function () { setBank(category.id); });
    $all('.chip[data-f]').forEach(function (c) {
      c.addEventListener('click', function () {
        bankFilter = c.getAttribute('data-f');
        bankVisible = 200;
        bankOpenKey = null;
        renderBank();
      });
    });
    var input = document.getElementById('bank-search');
    input.addEventListener('input', function () {
      bankVisible = 200;
      bankOpenKey = null;
      renderBank(input.value);
    });
    // 搜索后保持焦点与光标
    if (bankQuery) { input.focus(); input.setSelectionRange(input.value.length, input.value.length); }
    $all('.word-row').forEach(function (row) {
      row.addEventListener('click', function () { openWordDetail(row.getAttribute('data-word'), { progKey: category.progKey }); });
    });
    var more = document.getElementById('btn-bank-more');
    if (more) more.addEventListener('click', function () {
      bankVisible += 200;
      renderBank();
    });
  }

  /* ---------- 英汉词典（查词，v1.16） ----------
     数据 data/dict.js：开源英汉词典 ECDICT（MIT）裁剪 + v1.28 俚语/口语/
     网络用语扩充的 36976 词，条目为 [单词, 音标, 中文释义, 语域标注?] 并按字母序排列。首次打开查词页才懒加载，
     不拖慢启动；英文前缀搜索走二分查找，包含/中文搜索线性扫描，均即时返回。
     词典只用于查词，不参与背词/刷题/进度，四个背诵词库不受影响。 */
  var dictEntries = null; // 加载完成后的条目数组
  var dictLoading = null; // 加载中的 Promise（防重复注入脚本）
  var dictQuery = '';
  var dictOpenWord = null;
  var dictTimer = null;
  function loadDict() {
    if (dictEntries) return Promise.resolve(dictEntries);
    if (window.CET_DICT && window.CET_DICT.length) {
      dictEntries = window.CET_DICT;
      return Promise.resolve(dictEntries);
    }
    if (dictLoading) return dictLoading;
    dictLoading = new Promise(function (resolve, reject) {
      var s = document.createElement('script');
      s.src = 'data/dict.js';
      s.onload = function () {
        dictLoading = null;
        if (window.CET_DICT && window.CET_DICT.length) {
          dictEntries = window.CET_DICT;
          resolve(dictEntries);
        } else {
          reject(new Error('dict empty'));
        }
      };
      s.onerror = function () { dictLoading = null; reject(new Error('dict load failed')); };
      document.head.appendChild(s);
    });
    return dictLoading;
  }
  function dictSearch(q) {
    var query = String(q || '').trim().toLowerCase();
    if (!query || !dictEntries) return [];
    var list = dictEntries, out = [], seen = {}, i, e;
    if (/^[a-z]/.test(query)) {
      // 二分找前缀区间起点，再顺序取前缀命中（精确词天然排最前）
      var lo = 0, hi = list.length;
      while (lo < hi) {
        var mid = (lo + hi) >> 1;
        if (list[mid][0] < query) lo = mid + 1; else hi = mid;
      }
      for (i = lo; i < list.length && out.length < 80; i++) {
        e = list[i];
        if (e[0].indexOf(query) !== 0) break;
        out.push(e); seen[e[0]] = 1;
      }
      // 前缀命中不够时补包含命中（如查 "port" 也能看到 "airport"）
      if (out.length < 80) {
        for (i = 0; i < list.length && out.length < 80; i++) {
          e = list[i];
          if (!seen[e[0]] && e[0].indexOf(query) !== -1) { out.push(e); seen[e[0]] = 1; }
        }
      }
    } else {
      // 中文反查：释义包含即命中
      for (i = 0; i < list.length && out.length < 80; i++) {
        e = list[i];
        if (e[2].indexOf(query) !== -1) out.push(e);
      }
    }
    return out;
  }
  /* 全屏搜索界面（v1.18）：今日页搜索框与词库「查单词」都进这里，
     不在主页展开；输入时实时列出联想单词（英文前缀/包含、中文反查），
     点任意单词直接跳单词详情页（叠页），返回逐级回退到搜索界面。 */
  var searchReturn = 'bank'; // 'today' 今日页入口 | 'bank' 词库栏目入口
  function dictResultsHtml() {
    if (!dictEntries) return '<div class="card empty">正在加载词典…</div>';
    if (!dictQuery.trim()) {
      return '<div class="card empty">输入英文单词或中文释义开始查词，共 ' + dictEntries.length + ' 词，离线可用。</div>';
    }
    var results = dictSearch(dictQuery);
    if (!results.length) {
      return '<div class="card empty">词典里没有查到「' + esc(dictQuery.trim()) + '」。</div>';
    }
    var q = dictQuery.trim().toLowerCase();
    return '<p class="bank-result-count">' + results.length + ' 个结果' +
      (results.length >= 80 ? '（只显示前 80 个，输入更完整可缩小范围）' : '') + '</p>' +
      '<div class="card suggest-card">' +
      results.map(function (e, i) {
        var wordHtml = esc(e[0]);
        var at = e[0].indexOf(q);
        if (/^[a-z]/.test(q) && at >= 0) {
          wordHtml = esc(e[0].slice(0, at)) + '<span class="match">' + esc(e[0].slice(at, at + q.length)) + '</span>' + esc(e[0].slice(at + q.length));
        }
        return '<button class="suggest-row dict-row" type="button" data-word="' + esc(e[0]) + '" style="--d:' + Math.min(i, 14) + '">' +
          '<span class="suggest-word">' + wordHtml + '</span>' + examBadgesHtml(e[0]) + registerBadgeHtml(e[3]) +
          '<span class="suggest-ph">' + esc(e[1] || '') + '</span>' +
          '<span class="suggest-meaning">' + esc(shortMeaning(coreMeaningText({ word: e[0], meaning: e[2] }))) + '</span></button>';
      }).join('') + '</div>';
  }
  function bindDictRows() {
    $all('.dict-row').forEach(function (row) {
      row.addEventListener('click', function () { openWordDetail(row.getAttribute('data-word')); });
    });
  }
  function refreshDictResults() {
    var box = document.getElementById('dict-results');
    if (!box) return;
    box.innerHTML = dictResultsHtml();
    bindDictRows();
  }
  function openSearch(from) {
    stopArticlePolling(); // 切进搜索页停短文轮询，回今日页再恢复
    searchReturn = from === 'today' ? 'today' : 'bank';
    dictQuery = '';
    dictOpenWord = null;
    renderDict();
    window.scrollTo(0, 0);
    /* v1.27 搜索流体展开：自顶部搜索入口弹性展开（CSS search-screen-in
       + search-form-in），不再走普通整页转场；reduced-motion 时 CSS 关动画。 */
    app.classList.remove('search-screen-out');
    app.classList.add('search-screen-in');
    setTimeout(function () { app.classList.remove('search-screen-in'); }, 460);
    var input = document.getElementById('dict-search');
    if (input) { try { input.focus(); } catch (e) {} }
  }
  function openDict() { openSearch('bank'); }
  function backFromDict() {
    stopAudio();
    app.classList.remove('search-screen-in');
    app.classList.remove('search-screen-out');
    if (searchReturn === 'today') showView('today');
    else backToBankCats();
  }
  /* 取消搜索：沿展开原路逆向收缩一拍再真正返回（返回键直接返回，
     与空间版一致）；reduced-motion 立即返回。 */
  var searchClosing = false;
  function cancelSearch() {
    if (searchClosing) return;
    if (prefersReducedMotion()) { backFromDict(); return; }
    searchClosing = true;
    app.classList.remove('search-screen-in');
    app.classList.add('search-screen-out');
    setTimeout(function () {
      searchClosing = false;
      backFromDict();
    }, 250);
  }
  function renderDict() {
    screen = 'dict';
    app.innerHTML =
      '<h2>查单词</h2>' +
      '<div class="search-head search-form-in">' +
      '<div class="search-wrap"><span class="search-icon">⌕</span>' +
      '<input type="search" id="dict-search" aria-label="查单词" placeholder="输入英文单词或中文释义…" value="' +
      esc(dictQuery) + '" autocomplete="off"></div>' +
      '<button class="btn ghost search-cancel" id="btn-dict-back" type="button">取消</button></div>' +
      '<p class="subtitle">英汉词典收录 ' + DICT_WORD_COUNT + ' 词，含俚语、口语与网络用语，输入时实时联想，点单词看详情，离线可用。</p>' +
      '<div id="dict-results">' + dictResultsHtml() + '</div>';
    document.getElementById('btn-dict-back').addEventListener('click', cancelSearch);
    var input = document.getElementById('dict-search');
    input.addEventListener('input', function () {
      dictQuery = input.value;
      dictOpenWord = null;
      if (dictTimer) clearTimeout(dictTimer);
      // 只刷新联想列表，不整页重渲染，输入焦点与光标不丢
      dictTimer = setTimeout(function () {
        if (screen !== 'dict') return;
        if (!dictEntries && dictQuery.trim()) {
          var box = document.getElementById('dict-results');
          if (box) box.innerHTML = '<div class="card empty">正在加载词典…</div>';
          loadDict().then(function () { if (screen === 'dict') refreshDictResults(); })
            .catch(function () {
              if (screen !== 'dict') return;
              var b = document.getElementById('dict-results');
              if (b) b.innerHTML = '<div class="card empty">词典加载失败，返回后重新打开本页再试。</div>';
            });
          return;
        }
        refreshDictResults();
      }, 40);
    });
    bindDictRows();
    if (!dictEntries) {
      loadDict().then(function () {
        if (screen === 'dict') refreshDictResults();
      }).catch(function () {
        if (screen !== 'dict') return;
        var box = document.getElementById('dict-results');
        if (box) box.innerHTML = '<div class="card empty">词典加载失败，返回后重新打开本页再试。</div>';
      });
    }
  }

  /* ---------- 开屏动画（v1.18） ----------
     深色底上只有一句话，纵向四列错落、逐字从模糊里显现，火星缓缓升起；
     几秒后自动淡出进入应用，轻触可跳过。安静克制，不花哨。 */
  var splashTimer = null;
  function dismissSplash() {
    var el = document.getElementById('splash');
    if (!el) return;
    if (splashTimer) { clearTimeout(splashTimer); splashTimer = null; }
    el.classList.add('hide');
    setTimeout(function () { if (el.parentNode) el.parentNode.removeChild(el); }, 760);
  }
  function initSplash() {
    var el = document.getElementById('splash');
    if (!el) return;
    // 设置里开启「跳过开屏动画」后直接进今日页（index.html 首帧已先藏起防闪）
    if (skipSplashOn) {
      if (el.parentNode) el.parentNode.removeChild(el);
      return;
    }
    el.addEventListener('click', dismissSplash);
    el.addEventListener('touchstart', dismissSplash, { passive: true });
    var reduced = false;
    try { reduced = !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches); } catch (e) {}
    splashTimer = setTimeout(dismissSplash, reduced ? 900 : 3400);
  }

  /* ---------- 启动 ---------- */
  document.getElementById('btn-cet4').addEventListener('click', function () { setLevel('cet4'); });
  document.getElementById('btn-cet6').addEventListener('click', function () { setLevel('cet6'); });
  document.getElementById('btn-theme').addEventListener('click', function () { toggleTheme(); });
  /* v1.33 图集式悬浮 Dock：左圆钮查单词、右圆钮进设置，顶栏搜索圆钮同左圆钮；
     都是现有入口的快捷位，原入口（今日页搜索框/词库词典卡/我的页设置行）保留 */
  function openSearchFromHere() { openSearch(currentView === 'bank' ? 'bank' : 'today'); }
  var dockSearch = document.getElementById('dock-search');
  if (dockSearch) dockSearch.addEventListener('click', openSearchFromHere);
  var topSearch = document.getElementById('btn-top-search');
  if (topSearch) topSearch.addEventListener('click', openSearchFromHere);
  var dockSettings = document.getElementById('dock-settings');
  if (dockSettings) dockSettings.addEventListener('click', function () {
    if (currentView === 'quiz') {
      if (bankCounts().unfamiliar > 0) startUnfamiliarReview();
      else toast('还没有生疏词，先背一组新词吧');
      return;
    }
    if (currentView !== 'me') showView('me');
    renderSettings();
  });
  $all('.nav-btn').forEach(function (b) {
    b.addEventListener('click', function () {
      var target = b.getAttribute('data-view');
      // 按栏位顺序决定水平滚动方向（须在 showView 改 currentView 之前算）
      showView(target, true, navSlideDirection(currentView, target));
    });
  });
  /* 按下任何按钮一记轻震（委托监听，含动态渲染的按钮；禁用按钮不震） */
  document.addEventListener('pointerdown', function (ev) {
    var t = ev.target;
    if (!t || !t.closest) return;
    var btn = t.closest('button, [role="button"]');
    if (!btn || btn.disabled) return;
    buzz();
  }, true);
  /* ColorOS 液体玻璃按钮引擎（视频1胶囊本体液态，空间版修正）：
     用户对比两段视频后确认：想要的是 ColorOS 电话「营业厅」底栏
     那种选中玻璃胶囊本体液态拉长——手指拖动时胶囊在栏内横向延展
     形变、高度略增、图标在指下被液态透镜轻放大、选中态随手指在
     tab 间流动转移，松手弹性缩回落定；形变始终收在栏与胶囊轮廓
     内，没有任何东西拖出按钮外。v1.30 的独立隆起长条（拖出按钮
     外几百 px 的尾巴）是做错的效果，已彻底移除。
     本引擎：按下轻收缩+亮起；拖动时按钮本体朝手指方向拉伸延展
     （transform-origin 偏向远端锚定、scaleX/scaleY 弹性形变、少量
     位移），触点光在按钮圆角内裁剪跟随手指，图标轻放大；松手
     欠阻尼弹性回位过冲衰减。底栏导航/分段/级别胶囊横向拉长流动
     （容器内钳制不出栏），其余所有按钮同口径本体形变。跟手实时
     零过渡、速度感知、coalesced 最新触点。长拖拽（>56px）回到
     原键松开不误触（滑选除外）；判定键滑过绝不提交。
     prefers-reduced-motion 时只亮光不形变。 */
  var LIQ_SEL = 'button, [role="button"], a[href], select, summary, ' +
    'input[type="button"], input[type="submit"], input[type="reset"], .bank-cat-card';
  var LIQ_WEAK_SEL = '.flashcard, .modal-overlay, .splash, .wheel';
  var liqReduced = false;
  try {
    liqReduced = !!(window.matchMedia &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches);
  } catch (e) {}
  var liqActive = null;   // 当前按压中的状态
  var liqSettling = [];   // 松开后弹簧回弹中的状态
  var liqRaf = 0;
  var liqDownEl = null, liqDownX = 0, liqDownY = 0, liqMaxTravel = 0;
  /* 不抬指滑选（v1.27，ColorOS 菜单/分段滑选）：按下始于分段 chip、
     底栏导航、词库筛选 chip 或顶栏级别胶囊时才武装，滑入相邻项即
     当场选中（光与选中一起交接），松开落定。背词判定键（认识/
     不认识/改判/太简单）与刷题选项明确排除——滑过绝不提交判定。 */
  var liqSlideSelected = null;
  var SLIDE_SELECT_SEL = '.seg-track .chip, .nav-btn, [data-slide-select], .level-btn';
  var SLIDE_EXCLUDE_SEL = '#btn-known, #btn-unknown, .unknown-toggle, .easy-btn, .opt';
  function slideSelectableOf(el) {
    if (!el || !el.closest) return null;
    if (el.closest(SLIDE_EXCLUDE_SEL)) return null;
    var hit = el.closest(SLIDE_SELECT_SEL);
    if (!hit || hit.disabled) return null;
    return hit;
  }
  function slideSelectableAt(x, y) {
    var el = null;
    try { el = document.elementFromPoint(x, y); } catch (e) {}
    return slideSelectableOf(el);
  }
  /* 选中回弹同步轻震：形变落定一拍（约 190ms）再震，与视觉回弹同步；
     受设置「按键震动」开关门控（buzz 内部判断）。 */
  function settleTick() { buzz(); }
  function liqNow() {
    return (window.performance && performance.now) ? performance.now() : Date.now();
  }
  function liqTargetAt(x, y, fallback) {
    var el = null;
    try { el = document.elementFromPoint(x, y); } catch (e) {}
    var btn = el && el.closest ? el.closest(LIQ_SEL) : null;
    if (!btn && fallback) btn = fallback;
    if (!btn || btn.disabled) return null;
    if (btn.classList && btn.classList.contains('nav-btn')) {
      return btn.querySelector('.nav-ico') || btn;
    }
    return btn;
  }
  function liqWeakAt(target) {
    if (!target || !target.closest) return null;
    return target.closest(LIQ_WEAK_SEL);
  }
  function liqWriteVar(st, name, value, eps, unit) {
    // 样式写缓存：变化小到看不见就不写，静止按住零样式重算
    var prev = st.cache[name];
    if (prev !== undefined && Math.abs(prev - value) < eps) return;
    st.cache[name] = value;
    st.el.style.setProperty(name, value.toFixed(unit === 'px' ? 1 : 3) + (unit || ''));
  }
  function liqWrite(st) {
    liqWriteVar(st, '--tx', st.tx, 0.4, 'px');
    liqWriteVar(st, '--ty', st.ty, 0.4, 'px');
    liqWriteVar(st, '--nx', st.nx, 0.004);
    liqWriteVar(st, '--ny', st.ny, 0.004);
    liqWriteVar(st, '--press', st.press, 0.002);
    liqWriteVar(st, '--fade', st.fade, 0.002);
    if (!st.weak && !liqReduced) {
      var origin = st.ox.toFixed(1) + '% ' + st.oy.toFixed(1) + '%';
      if (origin !== st.originCache) {
        st.originCache = origin;
        st.el.style.transformOrigin = origin;
      }
      liqWriteVar(st, '--lens', st.lens, 0.002);
      if (st.trackEl) {
        // 分段胶囊在滑块上拉长：变量写轨道，滑块以独立 scale 属性
        // 形变，不与 positionSeg 的 translateX 冲突。
        var tc = st.trackCache;
        var tv = [['--thumb-sx', st.thumbSx], ['--thumb-sy', st.thumbSy],
          ['--thumb-ox', st.ox]];
        for (var ti = 0; ti < tv.length; ti++) {
          if (tc[tv[ti][0]] === undefined ||
              Math.abs(tc[tv[ti][0]] - tv[ti][1]) > 0.002) {
            tc[tv[ti][0]] = tv[ti][1];
            st.trackEl.style.setProperty(tv[ti][0],
              tv[ti][1].toFixed(3) + (tv[ti][0] === '--thumb-ox' ? '%' : ''));
          }
        }
      }
      var transform =
        'translate3d(' + st.x.toFixed(2) + 'px,' + st.y.toFixed(2) + 'px,0) ' +
        'rotate(' + st.rot.toFixed(2) + 'deg) ' +
        'scale(' + st.sx.toFixed(4) + ',' + st.sy.toFixed(4) + ')';
      if (transform !== st.transformCache) {
        st.transformCache = transform;
        st.el.style.transform = transform;
      }
    }
  }
  function liqClamp(v, lo, hi) { return Math.max(lo, Math.min(hi, v)); }
  /* 胶囊判定：底栏选中丸/分段 chip/级别丸/滑选 chip 本体横向
     液态拉长（视频1），其余按钮本体朝指拉伸、幅度收敛。 */
  function liqCapsuleOf(el) {
    var c = el.classList;
    if (!c) return 0;
    if (c.contains('nav-ico')) return 0.6;
    if (c.contains('chip') && el.closest && el.closest('.seg-track')) return 0.46;
    if (c.contains('level-btn')) return 0.34;
    if (el.getAttribute && el.getAttribute('data-slide-select') !== null) return 0.3;
    return 0;
  }
  function liqContainerOf(el) {
    if (!el.closest) return null;
    return el.closest('.bottomnav, .seg-track, .level-switch');
  }
  function liqSpring(st, key, vkey, target, dt, zeta) {
    var k = st.released ? 265 : 250; // v1.30 调软：跟随带惯性不 snap
    var c = 2 * zeta * Math.sqrt(k);
    var a = -k * (st[key] - target) - c * st[vkey];
    st[vkey] += a * dt;
    st[key] += st[vkey] * dt;
  }
  function liqStep(ts) {
    liqRaf = 0;
    var now = ts || liqNow();
    var states = liqSettling.slice();
    if (liqActive) states.unshift(liqActive);
    var alive = false;
    states.forEach(function (st) {
      var dt = Math.min(0.033, Math.max(0.001, (now - st.last) / 1000));
      st.last = now;
      var zeta = st.released ? 0.46 : 0.9;
      // 按压深度：按住越久越深，压力大加深；松开衰减
      if (!st.released) {
        var hold = Math.min(1, (now - st.downAt) / 550);
        var target = Math.min(1, 0.45 + hold * 0.45 + st.pressure * 0.35);
        st.press += (target - st.press) * Math.min(1, dt * 14);
      } else {
        st.press += (0 - st.press) * Math.min(1, dt * 10);
        st.fade += (0 - st.fade) * Math.min(1, dt * 10);
      }
      if (!st.weak && !liqReduced) {
        var amp = st.amp;
        /* 本体液态形变（视频1）：按下轻收缩，拖动朝手指拉长延展。
           拉伸随手指离中心距离软饱和增长（无硬钳拐点），速度感知
           放大；远端锚定靠 transform-origin 偏向远端 + 小位移，
           形变只在按钮本体上呈现，没有外挂体、没有尾巴。 */
        var sf = st.speedFactor || 0.85;
        var rnx = Math.max(-2.4, Math.min(2.4, st.rawNx || 0));
        var rny = Math.max(-2.4, Math.min(2.4, st.rawNy || 0));
        var ax = Math.abs(rnx), ay = Math.abs(rny);
        var tanh = function (v) { return v / (1 + Math.abs(v) * 0.62); };
        var press = st.press;
        var cap = st.capsule || 0;
        var tSx, tSy;
        if (st.released) { tSx = 1; tSy = 1; }
        else if (cap) {
          tSx = 1 - press * 0.03 +
            press * cap * tanh(ax * 1.15) * sf + (st.drag || 0);
          tSy = 1 - press * 0.02 + press * 0.15 * tanh(ax * 0.95) +
            press * 0.06 * tanh(ay);
          // 胶囊不出栏：朝指一侧的形变边缘钳在容器内
          if (st.containerRect && st.rect.width > 0 && ax > 0.05) {
            var avail = rnx > 0
              ? st.containerRect.right - st.rect.left
              : st.rect.right - st.containerRect.left;
            tSx = Math.min(tSx, Math.max(1, avail / st.rect.width));
          }
          tSx = Math.min(tSx, 1.52); tSy = Math.min(tSy, 1.16);
        } else {
          // 拉伸百分比不随宽度衰减（宽按钮也要看得见本体延展），
          // 只以像素上限收尾：宽钮边缘最多延展约 22px、小钮约 13%。
          tSx = 1 - press * 0.035 +
            press * (0.13 + 0.09 * amp) * tanh(ax * 1.1) * sf +
            (st.drag || 0);
          tSy = 1 - press * 0.03 +
            press * (0.1 + 0.05 * amp) * tanh(ay * 1.1) * sf +
            press * 0.055 * tanh(ax * 0.9);
          tSx = Math.min(tSx, 1.13,
            1 + 22 / Math.max(st.rect.width, 1));
          tSy = Math.min(tSy, 1.11,
            1 + 14 / Math.max(st.rect.height, 1));
        }
        st.tSx = tSx; st.tSy = tSy;
        var tOx = st.released ? 50 :
          50 - Math.max(-1.4, Math.min(1.4, rnx)) / 1.4 * 34;
        var tOy = st.released ? 50 :
          50 - Math.max(-1.4, Math.min(1.4, rny)) / 1.4 * 28;
        st.tOx = tOx; st.tOy = tOy;
        st.lens = st.released ? 1 :
          1 + press * (cap ? 0.2 : 0.1) * (0.35 + 0.65 * tanh(ax + ay * 0.5));
        // 分段滑块胶囊拉长量（chip 本体只轻形变保文字可读）
        if (st.trackEl) {
          var thumbSx = st.released ? 1 :
            1 - press * 0.02 + press * 0.52 * tanh(ax * 1.15) * sf;
          if (st.containerRect && st.rect.width > 0 && ax > 0.05) {
            var tAvail = rnx > 0
              ? st.containerRect.right - st.rect.left
              : st.rect.right - st.containerRect.left;
            thumbSx = Math.min(thumbSx, Math.max(1, tAvail / st.rect.width));
          }
          st.thumbSx = Math.min(thumbSx, 1.5);
          st.thumbSy = st.released ? 1 :
            1 - press * 0.015 + press * 0.13 * tanh(ax * 0.95);
          // chip 本体收敛：文字不被拉长到不可读
          st.tSx = Math.min(tSx, 1.07); tSx = st.tSx;
        }
        st.tX = st.released ? 0 : liqClamp(
          Math.max(-1.6, Math.min(1.6, rnx)) * (cap ? 6 : 4.5) * press +
          liqClamp((st.velFastX || 0) / 1400, -3.5, 3.5) * press,
          cap ? -10 : -8, cap ? 10 : 8);
        st.tY = st.released ? 0 : liqClamp(
          Math.max(-1.6, Math.min(1.6, rny)) * 3.5 * press +
          liqClamp((st.velFastY || 0) / 1800, -2.5, 2.5) * press, -6, 6);
        st.tRot = st.released ? 0 : liqClamp(-rnx * rny * 0.7 * press, -1.1, 1.1);
        liqSpring(st, 'sx', 'vsx', tSx, dt, zeta);
        liqSpring(st, 'sy', 'vsy', tSy, dt, zeta);
        liqSpring(st, 'x', 'vx', st.tX, dt, zeta);
        liqSpring(st, 'y', 'vy', st.tY, dt, zeta);
        liqSpring(st, 'rot', 'vrot', st.tRot, dt, zeta);
        liqSpring(st, 'ox', 'vox', tOx, dt, zeta);
        liqSpring(st, 'oy', 'voy', tOy, dt, zeta);
        st.drag *= Math.pow(0.0018, dt); // 速度拖拽快速衰减
      }
      liqWrite(st);
      var holdSettled = !st.released && st.press > 0.85 &&
        Math.abs(st.sx - (st.tSx || 1)) < 0.002 && Math.abs(st.sy - (st.tSy || 1)) < 0.002 &&
        Math.abs(st.x - (st.tX || 0)) < 0.05 && Math.abs(st.y - (st.tY || 0)) < 0.05 &&
        Math.abs(st.rot - (st.tRot || 0)) < 0.05 &&
        Math.abs(st.ox - (st.tOx || 50)) < 0.4 && st.drag < 0.001;
      if (holdSettled) { /* 按住静止落定：停帧，pointermove 再唤醒 */ }
      var settled = st.released && st.press < 0.02 &&
        Math.abs(st.sx - 1) < 0.002 && Math.abs(st.sy - 1) < 0.002 &&
        Math.abs(st.x) < 0.05 && Math.abs(st.y) < 0.05 && Math.abs(st.rot) < 0.05;
      if (settled) {
        st.cache = {}; st.transformCache = ''; st.originCache = '';
        st.el.style.transform = '';
        st.el.style.transformOrigin = '';
        st.el.style.removeProperty('--press');
        st.el.style.removeProperty('--fade');
        st.el.style.removeProperty('--lens');
        if (st.trackEl) {
          st.trackEl.style.removeProperty('--thumb-sx');
          st.trackEl.style.removeProperty('--thumb-sy');
          st.trackEl.style.removeProperty('--thumb-ox');
          st.trackCache = {};
        }
        var i = liqSettling.indexOf(st);
        if (i >= 0) liqSettling.splice(i, 1);
      } else if (!holdSettled) {
        alive = true;
      }
    });
    states.forEach(function (st) {
      var decay = Math.exp(-Math.min(0.033, Math.max(0.001, (now - (st.lastDecayAt || now)) / 1000)) / 0.14);
      st.lastDecayAt = now;
      st.velX = (st.velX || 0) * decay; st.velY = (st.velY || 0) * decay;
      st.velFastX = (st.velFastX || 0) * decay; st.velFastY = (st.velFastY || 0) * decay;
    });
    liqStep.lastAt = now;
    if (alive || liqActive) liqKick();
  }
  function liqKick() {
    if (liqRaf) return;
    if (window.requestAnimationFrame) {
      liqRaf = window.requestAnimationFrame(liqStep);
    } else {
      liqRaf = setTimeout(function () { liqStep(liqNow()); }, 16);
    }
  }
  function liqRelease(st) {
    if (!st || st.released) return;
    st.released = true;
    st.el.removeAttribute('data-touching');
    if (liqActive === st) liqActive = null;
    liqSettling.push(st);
    liqKick();
  }
  function liqPress(el, x, y, pressure, weak, inherit) {
    // 同一元素重复按压：复用状态
    if (liqActive && liqActive.el === el) { liqMove(x, y, pressure); return; }
    if (liqActive) liqRelease(liqActive);
    for (var i = liqSettling.length - 1; i >= 0; i--) {
      if (liqSettling[i].el === el) liqSettling.splice(i, 1);
    }
    var r = el.getBoundingClientRect();
    var st = {
      el: el, weak: !!weak || (el.classList && el.classList.contains('article-word')),
      rect: r, tx: x - r.left, ty: y - r.top,
      nx: 0, ny: 0, rawNx: 0, rawNy: 0, press: 0.58, fade: 1, pressure: pressure || 0, speedFactor: 0.85,
      cache: {}, transformCache: '', pointerX: x, pointerY: y,
      velX: 0, velY: 0, velFastX: 0, velFastY: 0,
      sx: inherit ? 1 + (inherit.sx - 1) * 0.72 : 1,
      sy: inherit ? 1 + (inherit.sy - 1) * 0.72 : 1,
      x: 0, y: 0, rot: 0, ox: 50, oy: 50, vox: 0, voy: 0,
      tOx: 50, tOy: 50, lens: 1, originCache: '',
      capsule: liqCapsuleOf(el),
      containerRect: null, trackEl: null, trackCache: {},
      thumbSx: 1, thumbSy: 1,
      vsx: 0, vsy: 0, vx: 0, vy: 0, vrot: 0, drag: 0,
      downAt: liqNow(), last: liqNow(), released: false,
      startX: x, startY: y, lastX: x, lastY: y, lastMoveAt: liqNow(),
      amp: Math.max(0.35, Math.min(1, 170 / Math.max(r.width, r.height, 1)))
    };
    var container = liqContainerOf(el);
    if (container) st.containerRect = container.getBoundingClientRect();
    if (el.classList && el.classList.contains('chip') && container &&
        container.classList.contains('seg-track')) st.trackEl = container;
    liqActive = st;
    liqUpdatePoint(st, x, y, pressure);
    el.setAttribute('data-touching', '1');
    liqWrite(st); // 按下瞬间同步直写坐标，不等下一帧
    liqKick();
  }
  function liqUpdatePoint(st, x, y, pressure) {
    var r = st.el.getBoundingClientRect();
    st.rect = r;
    st.tx = x - r.left;
    st.ty = y - r.top;
    st.pointerX = x; st.pointerY = y;
    st.rawNx = r.width ? (st.tx - r.width / 2) / (r.width / 2) : 0;
    st.rawNy = r.height ? (st.ty - r.height / 2) / (r.height / 2) : 0;
    st.nx = Math.max(-1.3, Math.min(1.3, st.rawNx));
    st.ny = Math.max(-1.3, Math.min(1.3, st.rawNy));
    if (typeof pressure === 'number' && pressure > 0) st.pressure = pressure;
    // 滑出元素越远光效越淡（边缘饱和、远处衰减）
    var dx = Math.max(r.left - x, 0, x - r.right);
    var dy = Math.max(r.top - y, 0, y - r.bottom);
    var dist = Math.sqrt(dx * dx + dy * dy);
    var ft = Math.max(0, Math.min(1, 1 - dist / 230));
    st.fade = dist === 0 ? 1 : 0.16 + 0.84 * (ft * ft * (3 - 2 * ft));
  }
  function liqMove(x, y, pressure) {
    var st = liqActive;
    if (!st) return;
    // 纵滑滚动取消：纵向位移占主导时松开（页面滚动接管）
    var mdx = x - st.startX, mdy = y - st.startY;
    if (!st.weak && Math.abs(mdy) > 16 && Math.abs(mdy) > Math.abs(mdx) * 1.5) {
      liqRelease(st);
      return;
    }
    // 滑选交接：仅按下始于滑选控件时武装，滑入相邻项当场选中；
    // 松开的 click 落在共同祖先上不重复触发，滑回首项则松开重选。
    if (liqSlideSelected && !st.weak) {
      var slideTarget = slideSelectableAt(x, y);
      /* 筛选 chip 点击会整页重渲染、元素换新，用稳定键判同项，
         免得手指停在同一项上反复触发重渲染。 */
      var slideKey = function (el) {
        return el.id || el.getAttribute('data-view') || el.getAttribute('data-f') ||
          el.getAttribute('data-scope') || el.getAttribute('data-type') ||
          el.getAttribute('data-size') || '';
      };
      if (slideTarget && slideTarget !== liqSlideSelected &&
          !(slideKey(slideTarget) && slideKey(slideTarget) === slideKey(liqSlideSelected))) {
        liqSlideSelected = slideTarget;
        slideTarget.click();
        settleTick();
      } else if (slideTarget) {
        liqSlideSelected = slideTarget;
      }
    }
    // 滑到相邻按钮：光效交接
    var over = liqTargetAt(x, y, null);
    if (over && over !== st.el && !st.weak) {
      // 胶囊流动交接：新胶囊继承拉长量再弹性缩回，选中态随手指
      // 在 tab 间流动，而不是旧胶囊消失、新胶囊凭空弹入。
      var inherit = { sx: st.sx, sy: st.sy };
      liqRelease(st);
      liqPress(over, x, y, pressure, false, inherit);
      return;
    }
    // 速度：时间常数平滑（55ms 主通道 + 25ms 快通道喂位移前馈），
    // 同一滑动在任何事件率下速度一致，不 lurch（去生硬）
    var now = liqNow();
    var dtm = Math.max(1, now - st.lastMoveAt);
    var alpha = 1 - Math.exp(-dtm / 55);
    var alphaFast = 1 - Math.exp(-dtm / 25);
    st.velX = liqClamp(st.velX + ((x - st.lastX) / (dtm / 1000) - st.velX) * alpha, -4200, 4200);
    st.velY = liqClamp(st.velY + ((y - st.lastY) / (dtm / 1000) - st.velY) * alpha, -4200, 4200);
    st.velFastX = liqClamp(st.velFastX + ((x - st.lastX) / (dtm / 1000) - st.velFastX) * alphaFast, -4200, 4200);
    st.velFastY = liqClamp(st.velFastY + ((y - st.lastY) / (dtm / 1000) - st.velFastY) * alphaFast, -4200, 4200);
    var speed = Math.sqrt(st.velX * st.velX + st.velY * st.velY) / 1000; // px/ms
    st.drag = Math.min(0.035, Math.abs(st.velX) / 60000);
    st.speedFactor = 0.72 + Math.min(0.5, (speed * 1000) / 3000);
    liqMaxTravel = Math.max(liqMaxTravel, Math.sqrt(Math.pow(x - liqDownX, 2) + Math.pow(y - liqDownY, 2)));
    st.lastX = x; st.lastY = y; st.lastMoveAt = now;
    liqUpdatePoint(st, x, y, pressure);
    liqWrite(st); // 每帧/每次移动直写，高光中心实时等于触点
    liqKick();
    if (Math.abs(mdx) + Math.abs(mdy) > 320) liqRelease(st);
  }
  document.addEventListener('pointerdown', function (ev) {
    var t = ev.target;
    if (!t || !t.closest) return;
    var btn = t.closest(LIQ_SEL);
    if (btn && !btn.disabled) {
      liqSlideSelected = slideSelectableOf(t);
      liqDownEl = btn; liqDownX = ev.clientX; liqDownY = ev.clientY; liqMaxTravel = 0;
      var el = btn;
      if (btn.classList && btn.classList.contains('nav-btn')) {
        el = btn.querySelector('.nav-ico') || btn;
      }
      liqPress(el, ev.clientX, ev.clientY, ev.pressure, false);
      return;
    }
    var weak = liqWeakAt(t);
    if (weak) liqPress(weak, ev.clientX, ev.clientY, ev.pressure, true);
  }, true);
  document.addEventListener('pointermove', function (ev) {
    if (!liqActive) return;
    var point = ev;
    try {
      var coalesced = ev.getCoalescedEvents ? ev.getCoalescedEvents() : null;
      if (coalesced && coalesced.length) point = coalesced[coalesced.length - 1];
    } catch (e) {}
    liqMove(point.clientX, point.clientY, point.pressure);
  }, { passive: true, capture: true });
  function liqClearAll() {
    var settleEl = liqActive && liqActive.el;
    if (liqSlideSelected || (settleEl && settleEl.classList &&
        (settleEl.classList.contains('switch') ||
         (settleEl.classList.contains('chip') && settleEl.closest &&
          settleEl.closest('.seg-track'))))) {
      setTimeout(settleTick, 190);
    }
    var wasSlide = !!liqSlideSelected;
    liqSlideSelected = null;
    if (liqActive) liqRelease(liqActive);
    /* 长拖拽回到原键松开不误触（背词认识/不认识滑过不触发）；
       滑选会话豁免——选中已在交接时发生。 */
    if (liqMaxTravel > 56 && !wasSlide && liqDownEl) {
      var target = liqDownEl;
      var suppress = function (clickEvent) {
        if (clickEvent.target === target ||
            (target.contains && target.contains(clickEvent.target))) {
          clickEvent.preventDefault();
          clickEvent.stopPropagation();
        }
        document.removeEventListener('click', suppress, true);
      };
      document.addEventListener('click', suppress, true);
      setTimeout(function () { document.removeEventListener('click', suppress, true); }, 350);
    }
    liqDownEl = null; liqMaxTravel = 0;
  }
  document.addEventListener('pointerup', liqClearAll, true);
  document.addEventListener('pointercancel', liqClearAll, true);
  window.addEventListener('blur', liqClearAll);
  /* 安卓返回键/返回手势接管（Capacitor App 插件；浏览器里无此插件则不生效） */
  initBackButton();
  initAudioLifecycle();
  // 旧版 state.theme 三档迁移到 localStorage["cet-theme"]（仅当新位置无值时）
  (function migrateTheme() {
    if (!lsThemeGet() && state.theme && (state.theme === 'light' || state.theme === 'dark')) {
      lsThemeSet(state.theme);
    }
  })();
  applyTheme();
  applyPalette();
  syncLevelButtons();
  initSplash();
  showView('today');
  syncStreakPill();
  window.addEventListener('online', function () {
    toast('网络已连接');
    if (currentView === 'today') renderToday();
  });
  window.addEventListener('offline', function () {
    toast('网络已断开，用本地词库');
    if (currentView === 'today') renderToday();
  });
  /* 联网初始化：先用内嵌词库渲染，再异步读缓存、检查上游更新（失败静默） */
  try {
    bankHashes.cet4 = fnv1a(JSON.stringify(WORDS.cet4 || []));
    bankHashes.cet6 = fnv1a(JSON.stringify(WORDS.cet6 || []));
  } catch (e) {}
  loadCachedBanks();
  checkUpstreamUpdates();

  /* 测试钩子（不影响界面） */
  try {
    window.__cetTest = {
      getSession: function () { return session; },
      getState: function () { return state; },
      showView: showView,
      streak: streak,
      openDetail: function (word) { var w = null; bank().forEach(function (x) { if (x.word === word) w = x; }); if (w) renderWordDetail(w, false); return !!w; },
      WORDS: WORDS,
      startDaily: startDaily,
      startUnfamiliarReview: startUnfamiliarReview,
      dueWords: dueWords,
      unfamiliarWords: unfamiliarWords,
      newWordsToday: newWordsToday,
      studyComplete: studyComplete,
      allDone: allDone,
      headwordSizeClass: headwordSizeClass,
      effectiveTheme: effectiveTheme,
      toggleTheme: toggleTheme,
      getPalette: function () { return currentPalette; },
      selectPalette: selectPalette,
      palettes: PALETTES,
      hapticsOn: function () { return hapticsOn; },
      toggleHaptics: toggleHaptics,
      skipSplashOn: function () { return skipSplashOn; },
      toggleSkipSplash: toggleSkipSplash,
      snapNewWords: snapNewWords,
      reviewForNew: reviewForNew,
      planForNew: planForNew,
      getWheelValue: function () { return editingWheelValue; },
      answerLearn: answerLearn,
      answerEasy: answerEasy,
      nextLearnCard: nextLearnCard,
      toggleUnknownInDetail: toggleUnknownInDetail,
      applyJudgment: applyJudgment,
      coreMeaningText: coreMeaningText,
      coreSenses: coreSenses,
      parseMeaningGroups: parseMeaningGroups,
      meaningHtml: meaningHtml,
      examFreqOf: examFreqOf,
      examBadgesHtml: examBadgesHtml,
      wordLevelOf: wordLevelOf,
      startQuiz: startQuiz,
      answerQuiz: answerQuiz,
      getQuiz: function () { return quiz; },
      renderQuizResult: renderQuizResult,
      masteredCount: masteredCount,
      bankCounts: bankCounts,
      sample: sample,
      learnedCount: learnedCount,
      bankCategories: bankCategories,
      renderBank: renderBank,
      renderDict: renderDict,
      dictSearch: dictSearch,
      loadDict: loadDict,
      lemmaCandidates: lemmaCandidates,
      lookupArticleWord: lookupArticleWord,
      dictCount: function () { return dictEntries ? dictEntries.length : 0; },
      setBank: setBank,
      setLevel: setLevel,
      currentBank: currentBank,
      openArticleWord: openArticleWord,
      closeArticleWord: closeArticleWord,
      loadArticle: loadArticle,
      maybeReportTodayArticle: maybeReportTodayArticle,
      pollTodayArticleOnce: pollTodayArticleOnce,
      stopArticlePolling: stopArticlePolling,
      todayNewWords: todayNewWords,
      articleGenerating: function () { return articleGenerating; },
      getArticleState: function () { return articleState; },
      findWordEntry: findWordEntry,
      getBankId: function () { return state.bankId; },
      handleBack: handleBack,
      getScreen: function () { return screen; },
      animatePage: animatePage,
      navSlideDirection: navSlideDirection,
      animateCardSoft: animateCardSoft,
      renderSettings: renderSettings,
      renderLegalPage: renderLegalPage,
      playWordAudio: playWordAudio,
      playSingleAccent: playSingleAccent,
      stopAudio: stopAudio,
      initAudioLifecycle: initAudioLifecycle,
      audioState: function () { return { gen: audioGen, playing: !!audioPromise, key: audioKey }; },
      flameLevels: FLAME_LEVELS,
      flameLevelFor: flameLevelFor,
      flameHtml: flameHtml,
      showFlamePopup: showFlamePopup,
      closeFlamePopup: closeFlamePopup,
      renderFlameLevels: renderFlameLevels,
      openWordDetail: openWordDetail,
      closeWordDetail: closeWordDetail,
      detailStackDepth: function () { return detailStack.length; },
      openSearch: openSearch,
      similarWords: similarWords,
      fetchAntonyms: fetchAntonyms,
      dismissSplash: dismissSplash,
      renderMe: renderMe,
      renderQuizSetup: renderQuizSetup,
      cancelSearch: cancelSearch,
      slideSelectableOf: slideSelectableOf,
      liqActive: function () { return liqActive; },
      syncLayerRecede: syncLayerRecede
    };
  } catch (e) {}
})();
