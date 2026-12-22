# 我的四六级 — 原生 Kotlin/Compose 重写逻辑规格（SPEC）

> 来源：`~/workspace/siliuji-kaoyan-danci/app.js`（5231 行，`APP_VERSION='1.33'`）精读；数据格式另核对了同目录 `data/` 下实际文件与 `index.html`（开屏句、首帧键恢复、脚本加载顺序只在那里）。本文只抽**逻辑与数据口径**，不含 CSS 视觉参数（玻璃/液体按钮/光场在 `style.css`，原生重写需另行对照）。
> 约定：日期一律本地时区 `YYYY-MM-DD` 字符串（`todayStr()` 用本地年月日补零）；日期加减 `addDays` 用本地 `Date` 构造后 `setDate`。所有随机为 `Math.random` 均匀抽样：`shuffle` 全 Fisher-Yates；`sample(arr,n)` 部分 Fisher-Yates 取前 n（不重复）。原生等价实现即可，不要求同种子。

---

## 1. 状态与存储

### 1.1 主状态 `cetwords-v1`（localStorage，整包 JSON）

`STORE_KEY='cetwords-v1'`，`save()` 每次全量 `JSON.stringify(state)` 写回；localStorage 抛错时退内存变量 `memFallback`（不持久）。默认状态 `defaultState()`：

```json
{
  "level": "cet4",            // "cet4" | "cet6"，始终与当前词库 level 同步（冗余字段）
  "bankId": "cet4-core",      // 当前词库 id，见 §2.1
  "theme": "auto",            // 旧字段 auto|light|dark，现版只作迁移源（见 §1.3 cet-theme），toggle 不再写它；旧数据里有什么原样保留在 JSON 中
  "targets": { "newWords": 35, "review": 105 },
  "progress": { "cet4": {}, "cet6": {}, "cet4Full": {}, "cet6Full": {} },
  "days": {}
}
```

启动加载容错：解析失败/非对象 → 默认状态；`targets/progress/days` 缺失补默认；四个 `progress[progKey]` 缺失补 `{}`；`level` 非 `cet6` 一律归 `cet4`；`bankId` 非法 → `level+'-core'`；最后强制 `level = currentBank().level`。随后依次 `normalizeTargets()`（§8.4）、`migrateProgress()`（§1.2）。

`currentBank()` = `bankById(state.bankId)`，找不到退 `level==='cet6' ? cet6-core : cet4-core`。`setBank(id)`：改 `bankId+level`，若真切换则清进行中 `session/quiz`，`save()`，重渲染当前页，toast「已切换到{name}」。顶栏四级/六级胶囊 `setLevel(level)` = 切到同种类（精选/完整）的另一级别：`level + (core?'-core':'-full')`。

### 1.2 progress 每词字段

`progress[progKey]` 是 `{ [word: string]: ProgRow }`，键为词条原文（词库内大小写原样，一般小写）。`prog(word)` 建行默认值（当前词库 progKey）：

| 字段 | 类型/默认 | 语义与写入点 |
|---|---|---|
| `stage` | int 0–6，默认 0 | 艾宾浩斯阶段；6=已掌握。间隔表 `INTERVALS=[0,1,2,4,7,15,30]`，`MAX_STAGE=6`，`STAGE_LABELS=['当天','1 天','2 天','4 天','7 天','15 天','30 天']` |
| `next` | string `''` | 下次复习日 `YYYY-MM-DD`；`''`=无到期（如已掌握/未学） |
| `wrong` | int 0 | 累计判错次数（背词 unknown + 刷题答错各 +1/次结算） |
| `mastered` | bool false | **旧字段，现版从不更新**；掌握判定一律 `stage>=6`。迁移保留原值 |
| `seen` | bool false | 是否学过（背词首次判定/刷题结算/详情手动标生疏时置 true） |
| `lastDone` | string `''` | 当天计数守卫日期：每词每天只计一次当日计数（§3.6）。**没有 `lastSeen` 字段**（任务单提及但代码不存在） |
| `firstSeen` | string `''` | 首次学到日期，建行后首次判定写死、永不更新；旧行迁移用 `lastDone` 回填 |
| `unfamiliar` | bool false | 是否在生疏名单（生词本语义，§3.6） |
| `removeProg` | int 0 | 旧字段保留兼容，现版只在移出生疏/判错/太简单时重置 0，不参与判定 |
| `seenCount` | int 0 | 累计被记录的判定次数（背词首次判定 +1、刷题每题结算 +1；跨组再现不重复记） |
| `correctCount` | int 0 | 累计答对（known/easy/刷题答对 +1） |

`migrateProgress()`（每次启动跑，幂等）：每行 `unfamiliar` 非 bool → `wrong>0`；`removeProg` 非 number → 0；`firstSeen` 空 → `lastDone||''`；`seenCount` 非 number → `seen?1:0`；`correctCount` 非 number → 0；`stage` 非 number 或 <0 → 0，>6 → 6。

只读访问用 `peek(word)`（不建行，返回 null）；写入用 `prog(word)`（建行）。注意：仅打开详情看进度不建行；详情「标记为生疏词」会建行（§5.5）。

### 1.3 days 结构

```json
"days": {
  "2026-12-22": {
    "newDone": 0, "reviewDone": 0, "quizTotal": 0, "quizCorrect": 0,   // 顶层=四库合计，save() 时重算
    "banks": { "cet4-core": {"newDone":0,"reviewDone":0,"quizTotal":0,"quizCorrect":0}, ... },
    "newWordList": ["abandon", ...]   // 可选，当天新词顺序表（短文用，§7.1），顶层不分库
  }
}
```

- `dayRec(date)` 返回**当前词库**的 `days[date].banks[currentBank().id]`（不存在则建全零）；今日进度/目标/短文门禁都跟随当前词库分账。
- 旧版只有顶层计数：首次访问时若顶层合计 >0，整笔归到 `state.level+'-core'` 的 banks 账。
- `save()` 写盘前遍历所有 days，把顶层四数重算为其 `banks` 各账之和（无 `banks` 的旧条目跳过不重算）。打卡/近 7 天用顶层合计（跨库），今日页用当前库分账。
- `newWordList`：当天新词首次判定按顺序追加、去重、上限 60（§7.1）；改判回滚同步恢复（§3.5）。不分词库——同日切库背的新词混在同一表。

### 1.4 targets

`{newWords, review}`，默认 35/105。滚轮档位与迁移规则见 §8.4。`review` 存算好的值（=新词×3），各读取处直接用。

### 1.5 独立 localStorage 键全清单

除 `cetwords-v1` 外，app.js + index.html 共用以下键（迁移时须全读）：

| 键 | 值 | 默认/判定 |
|---|---|---|
| `cet-theme` | `'light'`/`'dark'` | 无值或非法 → 跟随系统 `prefers-color-scheme`。旧 `state.theme` 为 light/dark 且此键无值时启动迁移写入 |
| `cet-palette` | 主题 id（§8.1 六个） | 非法/无值 → `liuguang` |
| `cet-haptics` | `'on'`/`'off'` | 默认开，仅 `'off'` 为关 |
| `cet-skip-splash` | `'on'`/`'off'` | 默认关，仅 `'on'` 为跳过开屏 |
| `cet-article-cache` | JSON `{date, article}` | 最近一篇短文同步缓存（§7.3）；校验 `date && article.paragraphs.length` |
| `cet-article-reported-<YYYY-MM-DD>` | `'1'` | 当天短文已上报标记，每天一键、只增不删（§7.2）；另有内存兜底表 |

无其他键（无 token/账号类存储；ntfy 频道名是打包注入的源码占位符，§7.2）。

### 1.6 IndexedDB `cetvocab-db`（version 2）

五张表，`onupgradeneeded` 时缺哪张建哪张；所有读写失败静默（get 失败返回 undefined）：

| 表 | keyPath | 记录形状 | 用途 |
|---|---|---|---|
| `banks` | `level` | `{level:'cet4'\|'cet6', hash, count, words:[WordEntry], updatedAt:'YYYY-MM-DD'}` | 上游更新后的精选词库缓存（§2.3），启动时替换内嵌 cet4/cet6 |
| `articles` | `date` | `{date, article:{...§7.4}, fetchedAt: epochMs}` | 短文缓存（多日保留，取最新篇兜底） |
| `meta` | `key` | `{key:'lastBankCheck', value:'YYYY-MM-DD'}`；`{key:'ant:<word>', words:[string]}` | 词库更新日检标记；反义词缓存（§5.4，含空数组也缓存） |
| `word_extras` | `word` | `{word, source:'pages'\|'web', synonyms, phrases, assoc, uk_ph, us_ph, fetchedAt}` | 近义/短语/联想缓存（§2.5）；分块拉取时整块批量写入 |
| `word_audio` | `key` | — | v1.1 发音缓存遗留表，v1.2 起**不再读写**，仅建表保留；原生可不迁 |

---

## 2. 词库与数据文件

### 2.1 四词库 BANKS

| id | name | short | level | core | wordsKey（WORDS 键） | progKey（progress 键） | desc | 词数（现数据） |
|---|---|---|---|---|---|---|---|---|
| `cet4-core` | 四级精选词库 | 四级精选 | cet4 | true | `cet4` | `cet4` | 四级精选核心词汇 | 2607 |
| `cet6-core` | 六级精选词库 | 六级精选 | cet6 | true | `cet6` | `cet6` | 六级精选核心词汇 | 2345 |
| `cet4-full` | 四级完整词库 | 四级完整 | cet4 | false | `cet4Full` | `cet4Full` | 官方大纲四级全部词汇 | 4025 |
| `cet6-full` | 六级完整词库 | 六级完整 | cet6 | false | `cet6Full` | `cet6Full` | 官方大纲全部词汇，含四级词汇和六级新增词 | 5278（其中 `cet6_addition:true` 1253） |

四库都可设为正在背的词库；背词/刷题/今日进度/生疏/到期/短文取词全部跟随当前库，每库进度独立。`bank()`=当前库词表，`bankOf(level)` 按 WORDS 键取。

### 2.2 WORDS 来源（data/words.js）

`index.html` 依次加载 `data/words.js`→`data/examfreq.js`→`data/core-meanings.js`→`app.js`（dict.js 懒加载，§6）。`words.js` 定义 `window.CET_WORDS={cet4,cet6,cet4Full,cet6Full}`（app.js 读 `window.CET_WORDS||window.WORDS`，缺失退四空数组）。词条形状（四库一致，完整库多一字段）：

```json
{"word":"abandon","phonetic":"/əˈbændən/","pos":"v.","meaning":"v. 抛弃，遗弃；…；n. 放任，放纵",
 "example":"Abandon hope…","example_cn":"汝等进入此地…","cet6_addition":false}
```

- `meaning` 为带词性前缀的整串，多词性以 `；` 分隔、每段 `pos. 义项；义项`（解析见 §5.2）；完整库部分词条无词性前缀、`pos:''`，且释义含字面 `\r`/`\n` 残留，解析时容忍。
- `cet6_addition` 仅完整库有（cet4Full 全 false，cet6Full 1253 个 true=六级新增词）；精选库无此字段。
- 例句覆盖：cet4 精选仅 3 词空例句；**cet6 精选 2345 词例句全空**（提示阶梯自动跳例句步，§3.4）；完整库例句全有。
- 词表顺序即文件顺序（大体字母序）；extras 分块下标、词库页列表都依赖此顺序，**原生打包不得重排精选库**（§2.5）。

### 2.3 精选库联网更新（上游）

启动：先内嵌渲染 → `loadCachedBanks()` 读 IDB `banks` 两行，`validBank` 通过则替换 `WORDS.cet4/cet6` 并记 hash → `checkUpstreamUpdates()`（离线跳过；`meta.lastBankCheck===今天` 且非 force 跳过；今日页「重新同步」force）。
上游 URL：cet4=`https://raw.githubusercontent.com/zyronon/TypeWords/master/public/dicts/en/word/CET4_T.json`，cet6=`https://raw.githubusercontent.com/Kaiyiwing/qwerty-learner/master/public/dicts/CET6_T.json`，超时 25s。
转换：CET4 取 `word/phonetic0/trans[{pos,cn}]/sentences[0]{c,cn}`，跳过空 cn、去 `[计]` 类方括号标注，`meaning=parts.join('；')` 每段 `pos cn`，`pos`=首个；CET6 取 `name/ukphone||usphone/trans[]`（字符串尾 `(pos)` 拆出词性），例句恒空。两者按 `word.toLowerCase()` 字母序排序。
`validBank`：长度 ≥100、每词有 `word&&meaning`、无重复 word。`fnv1a(JSON.stringify(list))` 与缓存 hash 相同则不更新；不同则写 IDB 并替换内存。无论成败都写 `lastBankCheck=今天`（拉取全失败也写——当天不再自动重试，force 除外）。完整库不联网更新。注意：更新后精选库词序/词集变化会影响 extras 分块定位（§2.5 的存疑点）。

### 2.4 core-meanings / dict / examfreq 数据格式

- **core-meanings.js**：`window.CET_CORE_MEANINGS = { [word小写]: "adj. 现在的，目前的；出席的 / n. 礼物；现在 / v. 提出；呈现" }`，共 **6266** 词（四库并集口径）。格式：词性行以 ` / ` 分隔，每行 `pos. 义项；义项`（每行 1–3 个高频义）。用法见 §5.2。
- **dict.js**（懒加载，§6）：`window.CET_DICT = [[word, phonetic, meaning, tag?], ...]`，共 **36976** 条（`DICT_WORD_COUNT=36976` 硬编码须与数据一致），字母序；36527 条 3 元、449 条带第 4 元语域标注 `tag`（俚语/口语/网络用语/非正式）。`meaning` 可含 `\n` 多行。含短语条目（如 `a bit`）。只用于查词/短文点词/详情兜底，不参与背词刷题进度。
- **examfreq.js**：`window.CET_EXAM_FREQ = { [word小写]: int }`，共 **4974** 词，只收词频 >0；词级出现次数（约 200 套四六级/考研/专四专八试卷、词形还原口径），无义项级数据。徽标分档见 §5.3。

### 2.5 extras（近义词/短语/联想）与分块定位

预取分块在 `data/extras/`：`cet4-00..05.json`（500×5+107=2607）、`cet6-00..04.json`（500×4+345=2345），与精选库词序一一对应。文件形状：

```json
{"words": {"abandon": {
  "synonyms": [{"pos":"vt.","tran":"遗弃；放弃","words":["desert","yield","quit"]}],
  "phrases":  [{"phrase":"with abandon","trans":"恣意地，放纵地"}],
  "association": {"story":"这箱子…放弃！","segments":[{"letters":"a","association":"一"},…]} | null
}}}
```

定位算法 `extrasChunkFile(word)`：在 **`WORDS[state.level]`（当前级别的精选库）** 里线性找 `list[i].word===word`（精确匹配、大小写敏感）的下标 i，块号 `n=floor(i/500)`，文件名 `(cet4-|cet6-)+两位数n+.json`；找不到返回 null。注意用的是 level 精选库而非当前 bank——背完整库时，词不在同级精选库里就定位不到分块。
拉取链 `fetchWordExtras(word)`：① IDB `word_extras` 命中直接用；② 离线返回 null；③ 拉 `https://waiting-for-rain.github.io/siliuji-kaoyan-danci/data/extras/<file>`（15s 超时），整块每词转记录批量写 IDB（`source:'pages', uk_ph/us_ph:''`），内存 `chunkCache[file]` 同会话只拉一次、失败删缓存可重试；④ 分块没有该词/拉不到 → 直连有道 `https://dict.youdao.com/jsonapi?q=<word>`（12s，浏览器里通常 403，原生无 CORS 限制可能真通——行为差异见 §10）解析 `parseYoudaoExtras`：`syno.synos[].syno{pos,tran,ws[].w}` 每组词截 8、`phrs.phrs[].phr{headword.l.i, trs[0].tr.l.i}` 截 8、`wordMnemonic.homophoneMnemonics[0]{story,segments[]}`、`simple.word[0]{usphone,ukphone}`，`source:'web'` 写 IDB；⑤ 全失败返回 null（模块显「暂无」，绝不编造）。
应用内记录形状：`{word, source, synonyms:[{pos,tran,words[]}], phrases:[{phrase,trans}], assoc:{story,segments[{letters,association}]}|string|null, uk_ph, us_ph, fetchedAt}`（assoc 兼容纯字符串旧格式）。

### 2.6 反义词 Datamuse

见 §5.4。`GET https://api.datamuse.com/words?rel_ant=<word>&max=12`，过滤后截 8，IDB `meta` 键 `ant:<word>` + 内存缓存。

---

## 3. 扇贝背词全逻辑

常量：`ROUND_SIZE=7`。会话对象 `session={title,list,queue,round,roundQueue,roundNo,map,current,currentItem,phase,presentationVerdict,detailOrigin,hintLevel,hintToken,knownMarks,unknownMarks,easyMarks,total}`；`list/queue/round/roundQueue` 元素为 `{w:WordEntry, kind:'new'|'review'|'unfamiliar'}`；`map[word]={kind,shown,passed,done,everUnknown,judgment:null|'known'|'unknown'|'easy',snapshot,replacement,repeatRounds:[int],hintUsed}`。会话不持久化，退出/切库即弃（已判定进度已落盘）。

### 3.1 队列构成 startDaily / startUnfamiliarReview

`startDaily()`（今日学习）：
1. 复习段：`dueWords().slice(0, reviewCap)`，`reviewCap=max(0, targets.review - 今日当前库 reviewDone)`。`dueWords()`=当前库中 `seen && stage<6 && next && next<=今天`，排序：生疏（unfamiliar）在前，其余按 `next` 升序（最逾期先），同键保持词表序。kind：生疏→`'unfamiliar'`，否则 `'review'`。
2. 新词段：`sample(当前库中 (!seen) && !unfamiliar 的词, newCap)`，`newCap=max(0, targets.newWords - 今日 newDone)`，kind=`'new'`，接在复习段之后。
3. 两段皆空 → 「今日任务已经完成了」空页；否则 `buildSession(items,'今日学习')` 后 `startRound()`。

即顺序恒为**到期复习（生疏到期最前）→ 新词**，不跨种类补位：复习不足上限不拿新词补、新词不足不拿复习补。未到期的生疏词**不**进今日队列（v1.20 起取消旧逻辑），只能走生疏专项。
`startUnfamiliarReview()`（生疏词复习）：当前库全部 unfamiliar 词 `shuffle` 后 kind 全 `'unfamiliar'`，**无数量上限、不看到期、不占今日复习配额上限**（但判定仍计 reviewDone，§3.6）；无生疏词 toast 不进会话。
`newWordsToday()` 辅助函数存在但现版无调用方（startDaily 内联同逻辑且多排除 unfamiliar）。

### 3.2 7 词轮 startRound / presentNext / advanceLearn

- `startRound`：`nextRoundNo=roundNo+1`；`repeats=dueRepeatItems(nextRoundNo)`（list 中 repeatRounds 含该轮号的词，按 list 序）。若 queue 空且无到期再现：找所有未来再现轮号最小值跳轮（巩固组），一个都没有 → `renderLearnDone()`。
- 本轮构成：先取 `repeats.slice(0,7)`，再从 queue 头部补满 7（跳过已在本轮的词，被跳过的 queue 项直接丢弃——正常流程不应发生）；repeats 超 7 的溢出顺延：从其 repeatRounds 删本轮号、加下一轮号。
- `roundQueue=round.slice()`，逐个 `presentNext`：重置 `phase='self', presentationVerdict=null, detailOrigin=null, hintLevel=0, hintUsed=false, shown++`，渲染自评卡并自动发音（美→英，§5.6）。
- 轮内全部走完 `advanceLearn`：`hasFutureWork()`（queue 非空或有未来再现）→ 组间小结；否则完成页。注意最后一组有不认识词时 hasFutureWork 为真，先出小结、「下一组」进巩固组，不直接完成。

### 3.3 自评三判定

自评卡：词+音标+种类徽标（新词/复习词/生疏词）+考频徽标（§5.3）+发音钮；底部左「✕ 不认识」右「✓ 认识」；`judgment` 为空时另有小「太简单，已掌握」（再现轮 judgment 已有则不显示）。点卡片出提示（§3.4），音频/太简单/底部按钮不误触提示。

- **认识**（`answerLearn(true)`，未用提示）：judgment 为空才 `applyJudgment('known')`（再现轮认识只过关不重复记录）；进详情（core 释义，徽标「认识」）。
- **不认识**（`answerLearn(false)`）：judgment 非 unknown 时 `applyJudgment('unknown')`；`scheduleRepeats`；进详情（徽标「不认识」，小「不认识」呈选中态）。
- **用过提示后点认识**：按不认识处理——`applyJudgment('unknown')`（若 judgment 已是 unknown 不重复）+ `scheduleRepeats`，进详情徽标「不认识 / 用过提示」。
- **太简单**（`answerEasy`）：judgment 已有或用过提示则无效；`applyJudgment('easy')`；进详情徽标「太简单 · 已掌握」。
- 详情「下一个」`passCurrent`：无未来再现安排才置 `passed=done=true`（有再现的词尚未过关，进度条不计）；清 snapshot 锁定该词（之后不可改判）；推进下一词/小结/完成。

### 3.4 提示两级

`hintStepsFor(item)`：有 `example` 先 `'example'`，恒有 `'assoc'`（故 1 或 2 级；六级精选无例句直接联想）。点卡片 `revealHint` 逐级：① 例句挖空：`maskExampleWord` 用正则 `\b<word转义>\w*`（gi）把例句中该词及其词形后缀替换为 `＿＿＿＿`，附例句中文；② 联想：异步 `fetchWordExtras` 取 `assoc.story`（或字符串 assoc），无则「这个词暂无联想提示。」。任一级用过即 `hintUsed=true`（当次呈现内；下次再现 presentNext 重置）。提示行文案：未用「先想一想，认识还是不认识 · 没想起来点卡片看提示」→ 还有下一级「已用提示 · 再点卡片看下一级提示」→ 到顶「已用提示 · 点「认识」将按不认识处理」。用提示的后果见 §3.3；太简单被禁用。

### 3.5 跨组再现 scheduleRepeats 与改判回滚

`scheduleRepeats(item)`：把 `roundNo+1`、`roundNo+2` 加入该词 repeatRounds（去重、排序），置 `passed=done=false`。即不认识/用提示的词在**后续两组各再现一次**；再现时仍不认识/用提示则再次 schedule（再往后两组，旧轮号保留在表里但 pending 只算 >roundNo 的）；再现认识则不再安排，等既有安排走完才 passed。溢出顺延见 §3.2。
改判只发生在详情页底部左下小「✕ 不认识」（全 app 仅此一处小按钮 + 自评页底部大按钮）`toggleUnknownInDetail`：
- 当前呈现为 unknown 且来源 known/easy/hint（即改判来的）：`restoreSnapshot` 后按原判定重判（hint 来源恢复为 known），回认识详情。注意 hint 恢复 known 时 hintUsed 仍为 true，但判定已直接 apply，不经 answerLearn，故成立。
- 当前 unknown 且来源 unknown（直接点不认识进的）：`cancelUnknownToSelf`——回滚判定、清 hint、回自评卡重选。
- 当前非 unknown：`applyJudgment('unknown')`（内部先回滚旧判定）+ scheduleRepeats，进不认识详情。
快照 `snapshotOf`：判定前深拷贝 `{prog 行, days[今天].newWordList 副本或 null, 当前库 newDone/reviewDone, session 三 marks, everUnknown, repeatRounds 副本}`。`restoreSnapshot`：整行 prog 覆盖回、newWordList 恢复/删除、计数与 marks 恢复、everUnknown/repeatRounds 恢复；若该词太简单补抽过 replacement，则把补抽词从 queue/roundQueue/list 移除、删其 map、total 重算；清 judgment/snapshot；`save()`。`applyJudgment` 同判定重复提交直接 return false（幂等）；改判先 restore 再 snapshot 再判。进入下一个词后 snapshot 清空锁定，不可再回滚。
太简单补抽 `drawReplacement`（仅 kind=new 且 easy 时，applyJudgment 末尾）：从当前库 `!seen && !unfamiliar && 不在 session.list` 随机抽 1 个 kind=new 追加到 list **与 queue 尾部**（进下一组，不塞本组），total+1，记 `replacement` 供回滚撤销；池空则不补。kind 非 new 的太简单不补抽。

### 3.6 applyJudgment 判定落账

```
applyJudgment(item, verdict):  // known|unknown|easy
  if judgment===verdict return false
  if judgment: restoreSnapshot(item)
  snapshot = snapshotOf(item)
  p = prog(word); t = 今天; isNew = !p.seen
  if isNew: p.seen=true; p.firstSeen ||= t; recordTodayNewWord(word)
  p.firstSeen ||= t
  p.seenCount += 1
  known:   correctCount++; knownMarks++;
           if stage<6: stage++; next = t + INTERVALS[新stage] 天
           if kind!=='new' && unfamiliar: unfamiliar=false, removeProg=0   // 到期/专项认识移出生疏；新词首次认识不移（本不在名单，改判情形靠快照）
  unknown: wrong++; unknownMarks++; everUnknown=true;
           stage=0; next=t+1天; unfamiliar=true; removeProg=0
  easy:    correctCount++; easyMarks++;
           stage=6; next=''; unfamiliar=false; removeProg=0
  当日计数（lastDone 守卫，每词每天一次）:
    if p.lastDone !== t:
      p.lastDone = t
      kind==='new' ? (verdict!=='easy' 时 newDone++) : reviewDone++
  judgment = verdict; save()
  if easy && kind==='new': drawReplacement(item)
```

要点：known 时 stage 已 6 则 next 不动（保持原值）；unknown 恒次日到期；easy 的新词不占 newDone 配额但仍记 newWordList 与 firstSeen（短文词表含太简单词，见 §10 存疑）；review/unfamiliar 的 easy 计 reviewDone；同日重复进入会话的词（lastDone=今天）判定照常改 stage/next/unfamiliar，但当日计数不再加。`recordTodayNewWord` 见 §7.1。

### 3.7 轮末小结与完成页、火苗触发

组间小结 `renderRoundSummary`（全屏）：标题「第 N 组小结」+ 会话进度 + 「第 N 组背完了 / 本组 X 个词，其中 Y 个曾不认识（红标），已进生疏名单、后续组还会再现巩固。/ 全部认识。」；逐词行：词+音标+core 释义，`everUnknown && 有未来再现` 的红标「曾不认识 · 还会再现」，easy 标「太简单」；底部固定「下一组」→ startRound。**小结不弹火苗**。
完成页 `renderLearnDone`：`{total} 个词都背完了。认识 a 个 · 不认识 b 个（· 太简单 c 个），不认识的词已加入「生疏」名单，明天再见。`+「返回」；清 session；若 `studyComplete() && !todayArticleCached()` 则 `loadArticle(false)`；`maybeReportTodayArticle(false)`；**弹火苗** `showFlamePopup()`（streak≥1 才弹，只写「已经连续 n 天」+「继续前行」，§8.6）。即火苗在每次会话完成（今日/生疏专项都算）时弹，不在每组小结弹（文件头注释「背完一组弹」与实现不完全一致，以实现为准）。
会话进度条：已过关（passed）/total 百分比；分项「需要新背诵的 newDone/newTotal」「需要复习的 revDone/revTotal」（生疏计入复习，total 含补抽词）。轮次行：`第 roundNo 轮 / 共 max(roundNo, roundNo+ceil(剩余呈现数/7)-1) 轮 · 本轮 roundDone/round.length`，剩余呈现数=queue+roundQueue+当前1+未来再现总次数（估算值）。
退出：背词中途返回/✕ 弹确认「退出背词？这一轮还没背完，确定要退出吗？」确认后弃会话回今日（已判定落账不回滚）。

### 3.8 完成判定 studyComplete / allDone

```
studyComplete(): rec=dayRec(今天)  // 当前库分账
  return rec.newDone >= targets.newWords && (rec.reviewDone >= targets.review || dueCount()===0)
allDone() = studyComplete()   // 今日页主按钮禁用条件
```
dueCount 为当前库当前到期数（判错词 next=明天不挡今天收尾；但若复习未达标且仍有到期词未背，则未完成）。短文门禁、主按钮文案（「今日任务已完成」禁用 / 「继续背词」/「开始背词」）共用此判定。

---

## 4. 刷题

### 4.1 设置页与选题

范围三选（默认学过的词）：`learned`=当前库 seen 词、`unfamiliar`=只练生疏词、`all`=整个词库；题型三选（默认看英选中）：`en2cn` 看英选中 / `cn2en` 看中选英 / `mixed` 混合（每题独立 50% 随机）；题量 10/20/30（默认 10，`QUIZ_SIZE=10`）。范围词数 <4 时开始按钮禁用并提示「这个范围里只有 n 个词，至少需要 4 个才能出题。先去背一组新词吧。」另有快捷「生疏测验（n 个）」= unfamiliar+mixed+10（uc>0 才显示；结果页同名按钮同参数）。
`startQuiz(scope,type,size)`：pool 按范围取（unfamiliar <4 时进 quiz-empty 页；learned/all 不再校验，靠设置页禁用）；`count=min(size, pool.length)`；`picked=sample(pool,count)` 不重复抽题。**范围词不足题量时不补词**（设置页文案「范围词不足时，会从词库里补充」与实现不符——实际少出题，见 §10）。

### 4.2 题目与干扰项

每题 `{word:WordEntry, type, stem, answer, options[4], picked:null}`：
- en2cn：stem=word，answer=`coreMeaningText(w)`（常考义项口径 §5.2）；cn2en：stem=coreMeaningText，answer=word。
- 干扰项 3 个：从**整个当前词库**（不限范围）随机抽下标（guard 上限 60 次），候选值同口径（meaning 用 coreMeaningText，word 用原文），排除：同词、值等于 answer、与已选干扰值重复；随机凑不够再从头线性扫描补齐。options=`shuffle([answer,...distract])`。不做词性/难度匹配，纯随机。
- en2cn 题出现自动发音美→英并有发音钮；cn2en 不播不显示（防泄露）。

### 4.3 判定与反馈

点选项即判定（`picked` 非空后锁定不可改）：对错按字符串相等；正确项标绿、误选项标红；反馈「答对了。」/「答错了，正确答案是「X」。」+（有例句时附例句+译文，仅答错时）；「查看单词详情」开 core 模式叠页详情（§5.5）；「下一题/看结果」推进。答题过程**不落账**，wrongList 仅内存收集答错词条。题头计数 `idx+1/total · 已对 correct`，进度条按已答数。退出中途弹确认「退出刷题？这一轮还没答完，中途退出不记录成绩。」

### 4.4 结算 submitQuizRound（点看结果进结果页时一次性）

```
rec.quizTotal += 题数; rec.quizCorrect += correct   // 当前库分账
每题: p=prog(word); isNew=!p.seen
  if isNew: seen=true, firstSeen=t（已有 firstSeen 不覆盖）
  seenCount++
  答对: correctCount++
        if !isNew && unfamiliar: unfamiliar=false, removeProg=0   // 刷题答对移出生疏（不要求到期！与背词口径不同，见下）
        if isNew && stage===0: stage=1, next=t+1天               // 新词答对只进 1 阶段；老词答对 stage/next 不动
  答错: wrong++; unfamiliar=true; removeProg=0; stage=0; next=t+1天
save()
```
不写 lastDone、不计 newDone/reviewDone、不记 newWordList（刷题学到的新词不进短文词表、但 seen 后不再算新词抽取池）。注意答对移出生疏不要求到期，与背词「到期认识移出」及多处文案口径不一致（§10）。结算无幂等守卫，靠流程只进一次结果页；原生须防重入重复结算。
结果页：`correct/total`、正确率 `round(correct/total*100)%`、「答错的 n 个词已加入「生疏」名单。」、错词列表（词+音标+core 释义，点开 full 详情）、「再来一轮」（同 scope/type 但**题量重置为 QUIZ_SIZE=10**，非原选题量）、有错词时「生疏测验」、「回今日页」。

---

## 5. 单词详情（六模块）与释义口径

### 5.1 模块构成与数据来源

详情卡 `detailCardHtml(w, badgeRow, mode)` 自上而下：词（按长调字号）→ 音标 → 考频徽标行 → 美式/英式发音钮 → 释义 → 例句 → 单词联想 → 常用短语 → 近义词 → 形近词 → 反义词（任务单称六模块，代码实为释义+例句+五扩展共七段）。异步段先占位文案，`loadDetailModules` 填充：
- **释义**：§5.2，mode=core（背词详情/刷题反馈详情）或 full（搜索/词库/结果错词/叠页默认）。
- **例句**：词条 example/example_cn；无例句「这个词在词库里暂无例句。」
- **联想/短语/近义**：extras（§2.5）。联想显 story+segments chips（`letters · association`）；近义按 `sortSynonymsByPos` 词性匹配组排前（posMatch：去非字母小写相等，或 v/vt/vi 互通），每组 pos+tran+词 chips；短语行 phrase+trans。extras 为 null：联想段显「联想、近义词和常用短语这次没生成出来。」+重试钮，近义/短语显「暂无。」；extras 有但某项空：该段「暂无。」。source=web 时短语段尾加「近义词与常用短语来自有道词典」。extras 带 uk/us 音标时覆盖音标行（`英 /x/ · 美 /y/`，仅有道直连路径有）。
- **形近词**：§5.4 本地算，空显「暂无拼写相近的词。」
- **反义词**：§5.4 Datamuse，空/失败显「暂无。」
- 词 chips（近义/形近/反义）带短释义（coreMeaningText 截 26 字加…），点开叠页详情（full），可多层叠、返回逐级 pop。
- 词条无 meaning（近义词点入等）：懒加载 dict 后 `lookupArticleWord` 补释义/音标；查不到「词典里暂无这个词的释义，可以听发音。」加载失败「词典加载失败，暂无释义。」

### 5.2 释义 core/full 口径

- `coreSenses(entry)`：先查 CORE_MEANINGS[小写词]，有则按 ` / ` 拆行、行首 `pos.` 拆出；无则回退：`parseMeaningGroups(meaning,pos)` 取前 2 个词性组的首义项，每义项 `trimSynonyms` 保留最多 3 个同义 chunk（按 ，、, 分隔、括号内逗号不拆）。
- `coreMeaningText(entry)`：有核心表直接返回整串（含 ` / `）；无则 coreSenses 拼 `pos sense；pos sense`；再无则 meaning 首行。用于小结/刷题题干选项/词库行/搜索行/短文小窗/chips。
- `parseMeaningGroups`：正则 `POS_MARK_RE=/(^|[；;。\n])\s*(vt|vi|v|n|adj|adv|prep|conj|pron|art|num|int|aux|abbr|a|ad|pl)\.\s*/g` 切词性段，段内按 `；;` 拆义项，砍含领域标签的义项（`DROP_SENSE_RE`：[人名][计][医][法][经][化][物][生][地][军][体][乐][美][宗][哲][心][语][史][政][农][电][机][建][航][海][矿][冶][纺][食][药][天][气][水][林][牧][渔][商][贸][财][税][保][证][股][期][汇][银][保险]）；首个词性标记前文字成无词性组；全砍空回退原文首义。
- full 模式 `meaningHtml`：逐词性组逐义项一行（pos 只标组首行），核心义项加「常考义项」小徽标。标注精确匹配：核心表 chunk 按词性归一（a.→adj.、ad.→adv.、vt./vi.→v.）+ 规范化（去行首标签/括号说明、去标点空格）建集合，义项任一 chunk 规范化后（长度≥2 或单 chunk）命中同词性集合（无则查无词性集合）才标；无核心表时标前 2 组首义项。core 模式标题「释义+常考义项徽标」，只列 coreSenses 行。

### 5.3 考频与级别徽标

`examBadgesHtml(word)`：
- 级别徽标：`wordLevelOf` 建表顺序 cet6 精选先标 cet6 → cet4 精选覆盖 cet4 → cet4Full 覆盖 cet4 → cet6Full 按 cet6_addition 标 cet6/cet4（后写覆盖先写；词表引用变化时重建）。有级别才显：`四级/六级 + (freq>=40 ? '高频' : '词')`，freq≥40 加 is-hot 样式。
- 考频徽标：freq>0 才显「考频 N」，分档 ≥200 `freq-high`（实心朱红）/ 40–199 `freq-mid`（浅红）/ 1–39 `freq-low`（灰）。
- 语域徽标 `registerBadgeHtml(tag)`：dict 第 4 字段原样显（自评卡/搜索行）。
徽标出现处：自评卡、详情卡、词库列表行、搜索结果行。

### 5.4 形近词与反义词算法

形近词 `similarWords(word)`：池=四库按 cet6Full→cet6→cet4Full→cet4 顺序按 word 去重（先到先得，决定释义版本），缓存复用。`maxDist = 词长<=4 ? 1 : 2`；排除自身与 lemmaCandidates 词形变化；长度差 >maxDist 跳过；编辑距离（带 maxDist 早停的 Levenshtein）≤maxDist 入选（首字母不同也算，只要距离达标——代码中首字母判断为冗余条件）；排序 dist 升序→lenDiff 升序→字母序；截 8。
反义词 `fetchAntonyms(word)`：词须匹配 `/^[a-z][a-z'-]*$/`（小写化后）否则 null；内存缓存→IDB `meta ant:<word>`→`GET https://api.datamuse.com/words?rel_ant=<enc>&max=12`（无超时控制，用原生 fetch）；取 `word` 字段过滤 `/^[a-z][a-z-]*$/` 且 ≠原词，截 8；成功（含空）写内存+IDB；失败 null 不缓存。

### 5.5 叠页详情 openWordDetail 与进度行

入口：搜索/词库/刷题/近义形近反义 chips。`resolveWordEntry(word)`：小写化→四库找（当前库优先，其余按 BANKS 序）→dict 精确→lemma 候选逐个四库/dict（命中时 word 保留原查询词、借用其音标释义例句）→空条目（发音照播）。打开自动发音美→英，loadDetailModules。
若四库命中，卡下加进度行：六级新增词徽标（cet6_addition）+ `progressText(p)`：未学「还没学过这个词（· 生疏词）」；已学「已背 seenCount 次 · 答错 wrong 次（· 生疏（到期复习认识后移出））· 已掌握（艾宾浩斯第 6 阶段）/ 艾宾浩斯第 stage 阶段 · 当前复习间隔：STAGE_LABELS[stage]（· 下次复习 next）」。进度归属 progKey：调用方传 opts.progKey（词库页传该分类）优先，否则按当前库优先顺序找首个含该词的库。另有「标记为生疏词/移出生疏名单」钮：翻转 unfamiliar；移出时 removeProg=0；标记且未 seen 时置 seen=true、firstSeen=今天（不写 lastDone/计数）；save+toast。

### 5.6 发音 URL、顺序与兜底

- URL：`https://dict.youdao.com/dictvoice?audio=<encodeURIComponent(word)>&type=<1|2>`，type=1 英式、2 美式。
- 自动播放 `playWordAudio`：先美式（2）播完再英式（1）；美式被中止（切词/退出/进后台）则不播英式。出现处：自评卡、背词详情、叠页详情、短文点词小窗、刷题 en2cn 题。手动钮 `playSingleAccent` 只播所选口音。
- 单路+代次令牌：新播放/停止递增 gen，旧回调失效；同词同口音 500ms 内重复触发复用在途播放；录音 12s 超时判失败（不转兜底，直接 fin(false)，连播链继续英式）；audio error/play() reject → 设备语音兜底 `speakFallback`（en-GB/en-US，播前 cancel 清队列，6s 超时）；停止时 cancel 语音+pause+清 src。进后台（visibilitychange/pagehide/Capacitor pause/appStateChange）立即停发音+停短文轮询。原生等价：MediaPlayer/ExoPlayer 播 URL + TextToSpeech 兜底，须复刻「美→英顺序、中止不续播、防叠播」语义。

---

## 6. 搜索联想

全屏搜索页（今日页搜索入口、Dock/顶栏查词钮、词库英汉词典卡进入；返回按来源回今日或词库分类）。数据源**仅 dict 词典**（不搜四词库；但点结果进详情后 resolveWordEntry 四库优先）。输入 40ms 防抖后只刷结果区；词典未加载先显「正在加载词典…」懒加载 `data/dict.js`（脚本注入，失败显「词典加载失败，返回后重新打开本页再试。」）。
`dictSearch(q)`：query=trim+小写，空返回 []，上限 **80** 条：
- 英文（`/^[a-z]/` 开头）：二分找前缀区间起点，顺序取前缀命中（精确词天然最前）；不足 80 再全表线性补包含命中（word 含 query、去重），按词典序。
- 中文/其他：线性扫描 meaning 包含 query（query 已小写化，中文不受影响；释义原文不小写化，含英文的释义大小写敏感）。
结果行：词（英文查询时首个匹配子串高亮）+考频/语域徽标+音标+core 短释义（26 字截断）；计数行「n 个结果（只显示前 80 个，输入更完整可缩小范围）」；无结果「词典里没有查到「q」。」；空查询提示共 36976 词。点行开 full 叠页详情。
词库分类内搜索是另一套（§9.3）：分类 entries 内 word小写+meaning 包含匹配，无上限、分页 200 显示。

---

## 7. 今日短文

### 7.1 当天新词表

`recordTodayNewWord(word)`：新词首次判定（applyJudgment isNew，含太简单）按顺序追加 `days[今天].newWordList`，去重、上限 60。`todayNewWords(date)`：优先该表（去重截 60）；表缺失/为空时回退四库 progress 中 `firstSeen===date` 的词（按 BANKS 序、对象键序，去重截 60）。刷题新词不入表（§4.4）。

### 7.2 上报（ntfy 中转）

触发点：打开今日页、背词完成页、「重新拉取」手动（forceRetry）。`maybeReportTodayArticle(forceRetry)` 条件全满足才报：`studyComplete()` 且今日短文未缓存（§7.3）且 `todayNewWords` 原始数 ≥3 且过滤后非空。过滤正则 `/^[a-z][a-z'-]*$/`（滤掉短语/带音标词如 according to、résumé；注意大写开头词也会被滤）。已上报（`cet-article-reported-<今天>` 或内存标记）→ 只恢复轮询不重报；上报在途防重入；自动重试最小间隔 60s（forceRetry 忽略）。
请求：`POST https://ntfy.envs.net/__NTFY_TOPIC__`（源码占位符，正式包打包注入随机频道名——**原生包须同样注入、不得把真实频道名提交进公开仓库**），`Content-Type: application/json`，body `{"date":"YYYY-MM-DD","words":[过滤后截60]}`，超时 10s。成功（res.ok）才写上报标记并开始轮询；失败静默不写标记、不弹窗，下次可重试。接收侧（本机 hook）强校验日期窗口/词数/词库真词/每天首份，22:00 定时发布兜底——属服务端约定，原生只须复刻客户端行为。

### 7.3 拉取、探 7 天、缓存与轮询

短文 URL：`https://waiting-for-rain.github.io/siliuji-kaoyan-danci/data/articles/<date>.json`，bust 时加 `?t=<epochMs>`。校验 `paragraphs` 非空数组才算拉到；拉到即写 `cet-article-cache`（单篇）+ IDB `articles`。
`todayArticleCached()`：内存 articleState 是今天篇，或 LS 缓存 date=今天。
`loadArticle(force)` 顺序：① 非 force 且内存/LS 已是今天篇 → 直接渲染零请求；② 有最近一篇（内存/LS）先原样显示不闪加载中；③ 离线 → IDB：今天篇→全部缓存最新篇→三态提示；④ 在线拉今天（force 带 bust）：拉到换上；拉不到往前探 1–7 天（逐日顺序、探到即停；非 force 时不探 ≤ 当前显示日期的，即只找比缓存更新的），探到显为「最近一篇 isLatest」；探不到保留缓存显示；无缓存则 IDB 兜底（同③）。同刻只跑一条拉取链（articleLoading 守卫，force 也不打断在途链）。
轮询：上报成功/已上报恢复时 `startArticlePolling`：每 30s 带 bust 拉今天篇，最多约 10 分钟（deadline 首次设定、已过期才重置）；拉到缓存+刷新+停；超时停轮询撤生成提示靠 22:00 兜底；切走今日页/进搜索/进背词/进后台停轮询（回今日页靠 maybeReport 恢复）。等待中保留上一篇并显「短文生成中，稍等片刻会自动出现。」
「换一篇」按钮语义：**不是换随机新篇**，仅在线时 `loadArticle(true)` 强制重拉今天篇（探 7 天逻辑同上），离线 toast「离线，暂时拉不到新短文」。无文章三态文案：未学完（附已新学数+「去背词」）/新词 <3/生成中或已学完待发布（附「重新拉取」=maybeReport(true)+loadArticle(true)）。

### 7.4 短文渲染与点词小窗

article JSON 形状：`{date, title, paragraphs:[string], translation:[string]|string, words:[string]}`。渲染：标题「今日短文 · <date>」+ title 加粗 + 段落（每英文 token 可点，words 中的目标词加粗 hl；token 正则 `[A-Za-z][A-Za-z'-]*`，按小写精确匹配目标词——变形词不加粗）+「点文中任意单词…」+ words chips（点开小窗）+「看中文译文/收起译文」折叠（translation 数组逐段或字符串按 \n 拆）+ isLatest 时「今天的短文还没发布，这是最近一篇（date）。」等提示 +「换一篇」。
点词小窗 `openArticleWord`：当前页弹窗只显词（小写化标题）+音标+美/英发音钮+core 释义，自动发音美→英；不跳转、关窗文章滚动原样。查词 `lookupArticleWord`：lemmaCandidates 顺序逐个四库（当前库优先）→dict 精确，先命中先用；命中无音标再从其余候选补音标。词典未加载先弹「正在查词典…」懒加载后原地补；全查不到显「这个词不在四级 / 六级词库里，暂无释义，可以听发音。」
词形还原 `lemmaCandidates(word)`：小写、去 `'s`/尾 `'`；原词第一；不规则表 IRREGULAR_LEMMA（约 90 条：went→go、children→child、better→good、lives→life 等，须原样搬运）；规则依次生成候选（去重、长度≥2）：ying→ie、ies/ied/ier/iest/ily→y、ing（+e/去双写辅音/词干）、ed（去 d/去双写/去 ed）、ves→f/fe、es 去尾、s 去尾（非 ss）、est/er（去双写/词干/+e）、ly 去尾、iness→y、ness 去尾。只生成候选，命中由词库/词典决定。

---

## 8. 设置

设置页（我的子页）：按键震动开关、跳过开屏开关、主题颜色六卡、LEGAL 五入口行。深浅色不在设置页，靠顶栏/背词页 ☀/☾ 钮切换（§1.5 cet-theme，toggle 在有效主题上取反并落盘，从此不再跟随系统）。

### 8.1 主题 PALETTES 六项

`stops` 为 7 色渐变（主题卡预览 120deg 线性渐变 + 液体流光配色源；完整主题色变量在 style.css，原生须另抽）：

| id | name | desc | stops |
|---|---|---|---|
| liuguang | 流光溢彩 | 红金紫蓝液体流光 | #ff4054 #ff7a3d #ffb020 #d94fd0 #7b5cff #00bfff #6495ed |
| qingzhu | 青竹金雷 | 翠竹绿配金色雷光 | #0a7a52 #17b26a #7ac74f #d9b23a #c9971c #0e9f8a #2fbf71 |
| jiaofu | 教父酒红 | 深酒红配旧金 | #4a0e1c #7f1d2d #a41623 #c9a227 #8e2a3c #5e1224 #9b2226 |
| luori | 落日熔金 | 晚霞橙金玫瑰 | #ff4e50 #fc913a #ffb347 #ff6b9d #c94f7c #7b2d5b #ff7a45 |
| yinghua | 樱雪粉紫 | 樱粉配薰衣草紫 | #d6336c #f06595 #f9a8c9 #b388eb #9775fa #748ffc #e599f7 |
| wujie | 无界玻璃 | 视频同款 · 白磨砂玻璃 | #ffffff #dbeafe #bae6fd #e0e7ff #fae8ff #ccfbf1 #eff6ff |

默认 liuguang；选择即存 cet-palette 并应用（data-palette）。

### 8.2 震动

默认开（cet-haptics）。按下任何 button/[role=button]（含动态渲染、禁用不震）一记轻震：Capacitor Haptics LIGHT 优先，回退 `navigator.vibrate(15)`；关→开时立即震一记确认。滚轮过档、滑选落定同步轻震同受开关门控。原生：HapticFeedbackConstants/VibrationEffect 等价轻震。

### 8.3 跳过开屏与开屏句

开屏句（index.html）：「人生苦短终归尘土有些路终究要一个人走」纵向四列（人生苦短/终归尘土/有些路/终究要一个人走）错落逐字显现+火星。时长：正常 3400ms 自动淡出（淡出动画 760ms 后移除），prefers-reduced-motion 时 900ms；轻触/点击立即跳过。cet-skip-splash='on' 时首帧即藏、直接进今日页。

### 8.4 每日目标滚轮与 planText

档位：新词 5,10,…,100（TARGET_MIN=5/MAX=100/STEP=5，共 20 档），复习=新词×3 自动（REVIEW_RATIO=3），不可单独设。`snapNewWords(n)`：四舍五入到 5 的倍数并钳 [5,100]，非法→35。滚轮：档高 40px、滚动吸附、过档震动、点击档位/方向键可选；滚动实时更新「每天复习 **X** 个 · 随新词自动（新词 × 3）」与 planText；保存才写 targets（newWords=滚轮值，review=×3）并 save，取消不写。
`normalizeTargets` 迁移：newWords 非法→35/105；>100→100/300；是 5 倍数且≥5→review=×3 对齐；非档位旧值（如 33）原样保留（review 非法时补 round(n×3)），滚轮打开时吸附最近档显示、保存才落档。
`planText(n, remaining)`（remaining=当前库 total-learned）：≤0→「「{short}」已全部学完，继续复习巩固吧。」；否则 `days=ceil(remaining/per)`，文案「{short}还剩 {remaining} 词未学 · 按每天 {per} 个新词，约 {days} 天背完，预计 {Y} 年 {M} 月 {D} 日完成」（预计日=今天+days）。`planForNew(n)` 同口径返回结构化值。

### 8.5 LEGAL_PAGES 五项（标题+正文要点）

设置页入口序：关于本应用 / 权限说明 / 隐私政策 / 用户协议 / 开源许可声明，各自单独成页（返回回设置页）。正文关键句摘录（原生须逐字或等义搬运，版本号动态 APP_VERSION、词典词数动态 DICT_WORD_COUNT）：
- **about 关于本应用**：「我的四六级 · 版本 {APP_VERSION}」「一款大学英语四级 / 六级背单词与刷题应用：四个词库（四级精选、六级精选、四级完整、六级完整）可切换背诵，另有英汉词典可查词，带生疏词与艾宾浩斯复习、刷题、每日短文与打卡统计。学习进度保存在本机，联网时自动更新词库与拉取每日短文，没网照常用本地词库。」
- **permissions 权限说明**：只申请联网（更新词库、上报新词生成并拉取短文、发音、近义/短语/联想/反义；无网用本地缓存核心功能不受影响）与震动（设置可关）；「除此之外，本应用不申请通讯录、位置、相机、麦克风、相册、文件等任何其他权限。」
- **privacy 隐私政策**：「不注册账号，不收集姓名、手机号等个人身份信息，不接入广告、统计分析或第三方追踪服务。」进度/打卡/设置存本机，卸载或清数据即删；唯一例外：背完后把当天新词列表（仅单词与日期）上报 ntfy 中转频道生成短文，每天一次。联网仅：GitHub 查词库更新、上报新词并从 GitHub Pages 拉短文与扩展数据、有道发音与扩展、Datamuse 反义；只含所查单词；服务方可能按其政策记常规访问日志。
- **agreement 用户协议**：个人学习使用；词库/释义/例句/发音来自开源来源与在线词典，仅供学习参考，可能错漏，不保证与考试一致或考试结果；勿用于违法用途；功能内容可能随版本调整，继续使用即接受更新后说明。
- **licenses 开源许可声明**：四级精选 2607 词 TypeWords GPL-3.0；六级精选 2345 词 qwerty-learner MIT；四级完整 4025/六级完整 5278 按《全国大学英语四、六级考试大纲（2016 年修订版）》附录词表、转录 exam-data/CETVocabulary、释义主要 ECDICT；英汉词典 {DICT_WORD_COUNT} 词 ECDICT MIT，俚语/口语/网络释义本应用整理、核对 Wiktionary 按 CC BY-SA 4.0；考频 exam-data/CETVocabulary 约 200 套试卷词级统计 CC BY-NC-SA 4.0，义项级不拆分；发音与近义/短语/联想有道、反义 Datamuse（WordNet）、形近本地计算；Capacitor MIT（原生版此条须改）。

### 8.6 火苗 20 级表

`flameLevelFor(days)`：level=满足 days≥门槛的最大级（0=尚未点燃），含 next 与 remain。streak 口径见 §9.1。等级页（我的标题旁入口）：当前火苗+「已连续 n 天 · 距 Lv.{x}「{name}」还差 {remain} 天」（满级「百日永燃，火苗已达最高等级」）+ 20 行（当前/已达成/连续 n 天徽标）。火苗图形参数：三层焰+光晕+火星，lv 1–20，scale=0.42+(lv-1)/19*1.18，glow=0.22+t*0.68，bright=0.82+t*0.5，焰心色 lv≥15 #ffffff / ≥10 #fff3c4 / 否则 #ffd27a，火星数 min(3+lv,16)。

| Lv | 天数 | 名 | Lv | 天数 | 名 |
|---|---|---|---|---|---|
| 1 | 1 | 星火乍现 | 11 | 31 | 焰火熊熊 |
| 2 | 2 | 微光初现 | 12 | 37 | 炽焰升腾 |
| 3 | 3 | 小小火苗 | 13 | 43 | 火光冲天 |
| 4 | 5 | 火苗渐旺 | 14 | 49 | 烈焰当空 |
| 5 | 7 | 稳稳燃起 | 15 | 56 | 焰心炽白 |
| 6 | 10 | 焰光初盛 | 16 | 64 | 白焰无双 |
| 7 | 13 | 火光摇曳 | 17 | 72 | 焰吞长夜 |
| 8 | 17 | 烈焰初成 | 18 | 81 | 火海无边 |
| 9 | 21 | 火势渐盛 | 19 | 90 | 永焰长明 |
| 10 | 25 | 火势正旺 | 20 | 100 | 百日永燃 |

---

## 9. 今日 / 我的 / 词库页信息构成与计数口径

### 9.1 共用计数

- `bankCounts()` 当前库单遍：total=词表长；learned=seen 数；mastered=seen 且 stage≥6；unfamiliar=unfamiliar 数（不要求 seen）；due=seen 且 stage<6 且 next≤今天。`learnedCount/masteredCount/unfamiliarCount/dueCount` 同口径（masteredCount 不要求 seen，与 bankCounts 微差：stage≥6 必 seen，实际等价）。
- `hasActivity(date)`：days[date] 顶层 newDone+reviewDone+quizTotal>0（跨库合计；只刷题也算打卡）。
- `streak()`：今天有活动从今天起、否则从昨天起，连续有活动天数（今天没学不断 streak 显示，昨天也没有则 0）。
- `last7()`：近 7 天（含今天）逐日 `{date,label:MM-DD,total:顶层newDone+reviewDone,quiz:quizTotal}`；柱状图高=round(total/max(七日total,1)*56)px，柱顶显 total（0 不显）。**total 不含刷题**。
- 百分比 `pct(a,b)=b>0?min(100,round(a/b*100)):0`。
- 顶栏：连续打卡胶囊「连续打卡 {streak} 天」各页可见；四级/六级胶囊；查词钮；深浅钮。Dock：左圆钮查单词、中央四栏（今日/刷题/词库/我的）、右圆钮上下文（今日/词库=设置，刷题=生疏复习（无生疏 toast「还没有生疏词，先背一组新词吧」），我的页收起）。

### 9.2 今日页（renderToday）

自上而下：标题「今日」→ 查词入口卡（点开全屏搜索）→ 三联统计（今日单词 newDone/targets.newWords、今日复习 reviewDone/targets.review、已学单词 learned/total，各带进度条；均为当前库口径）→ 主按钮（§3.8 文案/禁用）+「去刷题」→ 联网状态行（「联网：在线/离线（· 词库已更新（四级、六级）/词库已是最新/词库更新失败）（· 短文已拉到/短文用的缓存/短文用的最近一篇/短文未拉到）（· HH:MM）」+「重新同步」钮=force 查上游+探短文）→ chips（待复习 due 词、生疏 uc 词、今日刷题 quizTotal 题·对 quizCorrect——当前库分账，刷题 chip 仅 quizTotal>0）→ 生疏词卡（uc>0 才显：「生疏词 · uc 个」+「复习生疏词」钮+说明文案）→ 最近 7 天柱状图卡 → 今日短文区（§7.4）。渲染末尾 loadArticle(false)+maybeReportTodayArticle(false)。

### 9.3 我的页（renderMe）与词库页（renderBank）

我的页：标题行「我的」+火苗入口（Lv+名，点开等级页）→ 副标题「正在备考{short} · 词库共 total 词」→ 学习总览六格：连续打卡 streak 天 / 已学单词 learned/total / 已掌握 mastered 词 / 生疏 unfamiliar 词（注「复习答对 2 次后移出」为旧文案，与现逻辑不符 §10）/ 最近 7 天 weekTotal 次（last7 total 之和，注「新词 + 复习 + 刷题」但实际不含刷题 §10）/ 今日刷题 quizCorrect/quizTotal（当前库分账，无则「还没刷」）→ 最近 7 天柱状图 → 每日目标卡（§8.4，折叠态显「每天新学 n 个 · 复习 r 个」+调整+planText+说明）→ 设置入口卡（当前主题名 · 震动开/关）。
词库页分类层：标题+副标题（切换说明+「英汉词典可查 36976 词」）→ 四分类卡（名、词数、desc、正在背徽标、已学 n 词（learnedInCategory：该库 progKey 下 seen 且词在该分类词集内）、「背这个词库/正在背这个词库」钮；点卡进列表、点钮只切换不进列表）→ 英汉词典卡（36976 词+「查单词」，进全屏搜索）。
词库列表层：返回全部词库→分类名+「共 n 词 · desc」→「设为正在背的词库/正在背这个词库（禁用）」→ 搜索框+筛选 chips（全部/未学/学习中/已掌握/生疏）+「n 个词」→ 词行（词+状态徽标+六级新增徽标+考频徽标、音标、core 短释义 26 字）分页每批 200「显示更多（已显示 x / n）」。状态 `statusOf` 优先级：unfamiliar→生疏；!seen→未学；stage≥6→已掌握；否则学习中 · stage/6。筛选按 tone 等值（生疏词即使已掌握也只在生疏筛选出现）。类内搜索：`word.toLowerCase()+'\n'+meaning` 索引包含 query小写 或 rawQuery（中文）任一命中。点行开 full 详情（progKey=该分类）。切底栏进词库重置分类/筛选/查询/分页。

### 9.4 返回键层级（handleBack）

优先级：火苗弹窗关→详情叠页 pop→短文小窗关→退出确认关→背词（learn/learn-detail/learn-summary）弹退出确认→刷题中弹退出确认→legal 回设置→设置/火苗等级回我的→词库列表回分类→搜索回来源→完成页（learn-done/learn-empty/quiz-result）回今日→quiz-empty 回刷题设置→非今日页回今日→今日页退出应用。原生 BackHandler 须复刻此序。

---

## 10. 存疑 / 注释与实现不一致（原生须决策，勿盲抄）

1. **生疏移出口径三处不一**：背词 known 仅 kind≠new 时移出（到期/专项认识）；刷题答对不要求到期即移出；文案多处写「复习答对 2 次移出」（我的页格注、旧注释）与实现（1 次）不符；removeProg 字段已无作用。SPEC 按实现记录，文案是否改待定。
2. **刷题范围不足不补词**：设置页文案称会从词库补充，实现 `count=min(size,pool)` 少出题；「再来一轮」题量重置 10 而非原选。
3. **最近 7 天 weekTotal** 不含刷题，但我的页格注写「新词 + 复习 + 刷题」；last7 的 quiz 字段无展示处。
4. **太简单词进短文词表**：easy 新词不占 newDone 却记 newWordList，短文可能含未真正背的词；且 studyComplete 按 newDone 判定，补抽词背完才达标。另刷题学到的新词永不进词表、firstSeen=今天时回退路径又会捞到它（表非空时不回退）。
5. **extras 分块按 level 精选库下标**：背完整库且词不在精选库时无分块、走有道直连（原生无 CORS 可能真通，与 WebView 403 降级行为不同）；上游更新精选库词序变化后分块错位（块内按 word 键取词，错位只导致查不到、不会串词）。
6. **上报过滤大小写**：`/^[a-z].../` 使大写开头词条（如 Christian）被滤掉不上报；allWords≥3 用过滤前数、words 非空用过滤后数，极端时报 1–2 词。
7. **「换一篇」不换篇**：仅强制重拉今天篇（§7.3），与按钮名语义不符，是否做真换篇待定。
8. **火苗触发**：注释「背完一组弹」，实现仅会话完成页弹（小结不弹）；生疏专项完成也弹。
9. **state.theme 残留**：默认状态含 theme:'auto' 且旧值永驻 JSON；cet-theme 落盘后不再跟随系统、无「跟随系统」选项。
10. **词库更新日检**：拉取全失败也写 lastBankCheck，当天不再自动重试；hash 基于转换后 JSON，fnv1a 32 位。
11. **详情模块数**：任务单称六模块，代码七段（释义/例句/联想/短语/近义/形近/反义）。
12. **无 lastSeen 字段**（§1.2）；mastered 字段从不更新。
13. **主题完整色值不在 app.js**：PALETTES 只有 stops；各主题背景/玻璃/文字色在 style.css `[data-palette]` 段，本 SPEC 未抽，原生视觉阶段须另读 style.css（5231 行外）。
14. **ntfy 频道名占位符**：源码 `__NTFY_TOPIC__`，真实值只在正式包注入，SPEC 不含真实频道名；原生打包流程须复刻注入且不入库。
15. 搜索只查 dict 不查四库（§6）；词库类内搜索与全屏搜索两套算法并存。
