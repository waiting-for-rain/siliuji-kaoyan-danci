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
   题库加错词筛选）、新增「我的」页（学习总览 + 每日目标设置） */
(function () {
  'use strict';

  var WORDS = window.CET_WORDS || window.WORDS || { cet4: [], cet6: [] };
  var STORE_KEY = 'cetwords-v1';
  var INTERVALS = [1, 3, 7]; // 认识后：1 天、3 天、7 天后复习（跨日复习安排）
  var QUIZ_SIZE = 10;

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
      theme: 'auto', // auto | light | dark
      targets: { newWords: 35, review: 105 },
      progress: { cet4: {}, cet6: {} },
      days: {}
    };
  }
  var state = defaultState();
  try {
    var raw = lsGet();
    if (raw) {
      var parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object') {
        state = parsed;
        state.targets = state.targets || { newWords: 35, review: 105 };
        state.progress = state.progress || { cet4: {}, cet6: {} };
        state.progress.cet4 = state.progress.cet4 || {};
        state.progress.cet6 = state.progress.cet6 || {};
        state.days = state.days || {};
        state.level = state.level === 'cet6' ? 'cet6' : 'cet4';
      }
    }
  } catch (e) { state = defaultState(); }
  function save() { lsSet(JSON.stringify(state)); }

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
      t.style.cssText = 'position:fixed;left:50%;bottom:76px;transform:translateX(-50%);background:#16283a;color:#fff;padding:10px 16px;border-radius:999px;font-size:14px;z-index:99;box-shadow:0 2px 10px rgba(0,0,0,.25);max-width:88vw;text-align:center;';
      document.body.appendChild(t);
    }
    t.textContent = msg;
    t.style.display = 'block';
    clearTimeout(t._timer);
    t._timer = setTimeout(function () { t.style.display = 'none'; }, 3500);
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
        else if (currentView === 'bank') renderBank('');
      }
    }).catch(function () { /* 没缓存或 IndexedDB 不可用：静默用内嵌词库 */ });
  }

  function fetchWithTimeout(url, ms) {
    return new Promise(function (resolve, reject) {
      var ctrl = null, timer = null;
      try { ctrl = new AbortController(); } catch (e) {}
      if (ctrl) timer = setTimeout(function () { try { ctrl.abort(); } catch (e) {} }, ms || 20000);
      fetch(url, ctrl ? { signal: ctrl.signal } : {})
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
            else if (currentView === 'bank') renderBank('');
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

  /* 今日页“重新同步”用的短文探测：只拉取并记录结果、缓存，不切换页面 */
  function probeArticle() {
    var t = todayStr();
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      netInfo.article = '短文未拉到（离线）';
      netInfo.checkedAt = netTime();
      refreshNetLine();
      return;
    }
    fetchWithTimeout(articleUrl(t, true), 10000)
      .then(function (res) { if (!res.ok) throw new Error('http ' + res.status); return res.json(); })
      .then(function (a) {
        if (!a || !a.paragraphs || !a.paragraphs.length) throw new Error('bad article');
        return idbPut('articles', { date: t, article: a, fetchedAt: Date.now() }).then(function () {
          netInfo.article = '短文已拉到';
          netInfo.checkedAt = netTime();
          refreshNetLine();
        });
      })
      .catch(function () {
        netInfo.article = '短文未拉到';
        netInfo.checkedAt = netTime();
        refreshNetLine();
      });
  }

  /* ---------- 今日短文 ---------- */
  var articleState = { mode: 'article', article: null, date: '', fromCache: false };
  function articleUrl(dateStr, bust) {
    return ARTICLE_BASE + dateStr + '.json' + (bust ? '?t=' + Date.now() : '');
  }
  function todayStudiedWords() {
    var t = todayStr();
    var out = [], seen = {};
    ['cet4', 'cet6'].forEach(function (level) {
      var p = state.progress[level] || {};
      (WORDS[level] || []).forEach(function (w) {
        var pr = p[w.word];
        if (pr && pr.seen && pr.lastDone === t && !seen[w.word]) { seen[w.word] = 1; out.push(w); }
      });
    });
    return out;
  }
  function highlightWords(text, words) {
    var sorted = (words || []).slice().sort(function (a, b) { return b.length - a.length; });
    var out = esc(text);
    sorted.forEach(function (w) {
      if (!w) return;
      var safe = w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      var re = new RegExp('\\b' + safe + '\\b', 'gi');
      out = out.replace(re, function (m) { return '<b class="hl">' + m + '</b>'; });
    });
    return out;
  }
  function loadArticle(force) {
    var t = todayStr();
    var online = !(typeof navigator !== 'undefined' && navigator.onLine === false);
    function showCachedOrReview() {
      return idbGet('articles', t).then(function (row) {
        if (row && row.article && row.article.paragraphs && row.article.paragraphs.length) {
          articleState = { mode: 'article', article: row.article, date: t, fromCache: true };
          netInfo.article = '短文用的缓存';
        } else {
          articleState = { mode: 'review', article: null, date: t, fromCache: false };
          netInfo.article = '短文未拉到';
        }
        netInfo.checkedAt = netTime();
        renderArticleView();
      }).catch(function () {
        articleState = { mode: 'review', article: null, date: t, fromCache: false };
        netInfo.article = '短文未拉到';
        netInfo.checkedAt = netTime();
        renderArticleView();
      });
    }
    if (online) {
      fetchWithTimeout(articleUrl(t, force), 10000)
        .then(function (res) { if (!res.ok) throw new Error('http ' + res.status); return res.json(); })
        .then(function (a) {
          if (!a || !a.paragraphs || !a.paragraphs.length) throw new Error('bad article');
          return idbPut('articles', { date: t, article: a, fetchedAt: Date.now() }).then(function () {
            articleState = { mode: 'article', article: a, date: t, fromCache: false };
            netInfo.article = '短文已拉到';
            netInfo.checkedAt = netTime();
            renderArticleView();
          });
        })
        .catch(function () { showCachedOrReview(); });
    } else {
      showCachedOrReview();
    }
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
      var chips = words.map(function (w) { return '<span class="chip">' + esc(w) + '</span>'; }).join('');
      var trans = a.translation || '';
      html += '<div class="card article-body">' +
        '<h3 style="margin-top:0">今日短文 · ' + esc(t) + '</h3>' +
        (a.title ? '<p><b>' + esc(a.title) + '</b></p>' : '') +
        paras +
        (chips ? '<div class="tag-row">' + chips + '</div>' : '') +
        (trans ? '<button class="btn secondary block" id="btn-trans">看中文译文</button><div id="article-trans" style="display:none"><p>' + esc(trans).split('\n').join('</p><p>') + '</p></div>' : '') +
        '</div>' +
        (articleState.fromCache ? '<p class="muted">这是离线缓存的文章（今天还没拉到新文章）。</p>' : '') +
        '<button class="btn block" id="btn-new-article">换一篇</button>';
    } else {
      var studied = todayStudiedWords();
      if (studied.length) {
        var rows = studied.map(function (w) {
          return '<div class="word-row"><div class="row-top"><span class="w">' + esc(w.word) + '</span><span class="ph">' + esc(w.phonetic) + '</span></div><div class="m">' + esc(w.pos) + ' ' + esc(w.meaning) + '</div>' + (w.example ? '<div class="detail"><div class="ex">' + esc(w.example) + '</div><div class="ex-cn">' + esc(w.example_cn) + '</div></div>' : '') + '</div>';
        }).join('');
        html += '<div class="card"><h3 style="margin-top:0">今日短文 · ' + esc(t) + '</h3><h3>今日复习卡（今天背过的 ' + studied.length + ' 个词）</h3><p class="muted">今天的短文还没拉到，先复习一下今天背过的词。</p></div>' + rows +
          '<button class="btn block" id="btn-new-article">换一篇</button>';
      } else {
        html += '<div class="card"><h3 style="margin-top:0">今日短文 · ' + esc(t) + '</h3><div class="empty">今天的短文还没生成，今天也还没有背词。先去背几个词，短文每天 21:30 生成。</div></div>' +
          '<button class="btn secondary block" id="btn-go-learn">去背词</button>';
      }
    }
    sec.innerHTML = html;
    refreshNetLine();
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
      else if (articleState.mode === 'article') { articleState.mode = 'review'; renderArticleView(); }
      else { loadArticle(false); }
    });
    var gb = document.getElementById('btn-go-learn');
    if (gb) gb.addEventListener('click', function () { startLearn('new'); });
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
    var list = bank();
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

  /* ---------- 发音：美式 / 英式（有道 dictvoice 真人录音，<audio> 直播 + 每次出现自动播放） ---------- */
  var audioCur = null;
  function stopAudio() {
    try {
      if (audioCur) { audioCur.pause(); audioCur.removeAttribute('src'); audioCur.load(); }
    } catch (e) {}
    audioCur = null;
  }
  function audioUrl(word, type) {
    return YOUDAO_DICTVOICE + encodeURIComponent(word) + '&type=' + type;
  }
  /* 发音：<audio> 元素直接播 dictvoice 地址（媒体播放不受 CORS 限制）；
     dictvoice 不返回 Access-Control-Allow-Origin，所以不能再用 fetch 下载成 blob；
     播不出来时回退设备语音，不编造内容 */
  function playAccent(word, type) {
    return new Promise(function (resolve) {
      var done = false;
      function fin(ok) { if (done) return; done = true; resolve(ok); }
      function fallback() {
        if (done) return;
        speakFallback(word, type === 1 ? 'en-GB' : 'en-US').then(fin);
      }
      var a;
      try { a = new Audio(); } catch (e) { fallback(); return; }
      stopAudio();
      audioCur = a;
      var timer = setTimeout(function () { try { a.pause(); } catch (e) {} fin(false); }, 12000);
      a.onended = function () { clearTimeout(timer); if (audioCur === a) audioCur = null; fin(true); };
      a.onerror = function () { clearTimeout(timer); if (audioCur === a) audioCur = null; fallback(); };
      try { a.src = audioUrl(word, type); } catch (e) { clearTimeout(timer); fallback(); return; }
      var pr = null;
      try { pr = a.play(); } catch (e) { clearTimeout(timer); fallback(); return; }
      if (pr && pr.catch) pr.catch(function () { clearTimeout(timer); fallback(); });
    });
  }
  /* 设备语音兜底：录音拉不到且无缓存时才用，不编造内容 */
  function speakFallback(word, lang) {
    return new Promise(function (resolve) {
      try {
        if (!('speechSynthesis' in window) || !window.speechSynthesis) { resolve(false); return; }
        var u = new SpeechSynthesisUtterance(word);
        u.lang = lang;
        var done = false;
        var timer = setTimeout(function () { if (!done) { done = true; resolve(false); } }, 6000);
        u.onend = function () { if (!done) { done = true; clearTimeout(timer); resolve(true); } };
        u.onerror = function () { if (!done) { done = true; clearTimeout(timer); resolve(false); } };
        window.speechSynthesis.speak(u);
      } catch (e) { resolve(false); }
    });
  }
  /* 每次出现自动播放：先美式，后英式 */
  function playWordAudio(word) {
    return playAccent(word, 2).then(function () { return playAccent(word, 1); }).catch(function () {});
  }
  function playSingleAccent(word, type) {
    playAccent(word, type).catch(function () {});
  }

  /* ---------- 词库与进度 ---------- */
  function bank() { return WORDS[state.level] || []; }
  function bankOf(level) { return WORDS[level] || []; }
  function peek(word) { return state.progress[state.level][word] || null; }
  function prog(word) {
    var p = state.progress[state.level];
    if (!p[word]) p[word] = { stage: 0, next: '', wrong: 0, mastered: false, seen: false, lastDone: '' };
    return p[word];
  }
  function dayRec(date) {
    if (!state.days[date]) state.days[date] = { newDone: 0, reviewDone: 0, quizTotal: 0, quizCorrect: 0 };
    return state.days[date];
  }

  // 今日新词：还没学过的，按词库顺序取目标数
  function newWordsToday() {
    return bank().filter(function (w) { var p = peek(w.word); return !p || !p.seen; })
      .slice(0, state.targets.newWords);
  }
  // 到期复习：已学、未掌握、复习日 <= 今天
  function dueWords() {
    var t = todayStr();
    return bank().filter(function (w) {
      var p = peek(w.word);
      return p && p.seen && !p.mastered && p.next && p.next <= t;
    });
  }
  function wrongWords() {
    return bank().filter(function (w) { var p = peek(w.word); return p && p.wrong > 0; });
  }
  function learnedCount() {
    return bank().filter(function (w) { var p = peek(w.word); return p && p.seen; }).length;
  }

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
    return bank().filter(function (w) { var p = peek(w.word); return p && p.mastered; }).length;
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

  /* ---------- 视图切换 ---------- */
  var currentView = 'today';
  var app = document.getElementById('app');
  function showView(name) {
    currentView = name;
    syncStreakPill();
    $all('.nav-btn').forEach(function (b) { b.classList.toggle('active', b.getAttribute('data-view') === name); });
    if (name === 'today') renderToday();
    else if (name === 'quiz') renderQuizSetup();
    else if (name === 'bank') renderBank('');
    else if (name === 'me') renderMe();
    window.scrollTo(0, 0);
  }

  function levelName() { return state.level === 'cet4' ? '四级' : '六级'; }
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
    state.level = level;
    save();
    syncLevelButtons();
    showView(currentView);
  }
  function applyTheme() {
    var root = document.documentElement;
    if (state.theme === 'auto') root.removeAttribute('data-theme');
    else root.setAttribute('data-theme', state.theme);
    document.getElementById('btn-theme').textContent =
      state.theme === 'dark' ? '☾' : state.theme === 'light' ? '☀' : '◐';
  }

  /* ---------- 今日页 ---------- */
  function renderToday() {
    var t = todayStr();
    var rec = dayRec(t);
    var nw = newWordsToday();
    var dw = dueWords();
    function pct(a, b) { return b > 0 ? Math.min(100, Math.round(a / b * 100)) : 0; }
    var lc = learnedCount(), total = bank().length;
    app.innerHTML =
      '<h2>' + esc(t) + ' · ' + levelName() + ' · 今日</h2>' +
      '<div class="card stat-trio"><div class="trio">' +
        '<div class="trio-item"><div class="num">' + rec.newDone + ' / ' + state.targets.newWords + '</div><div class="label">今日单词</div><div class="bar-track"><div class="bar-fill" style="width:' + pct(rec.newDone, state.targets.newWords) + '%"></div></div></div>' +
        '<div class="trio-item"><div class="num">' + rec.reviewDone + ' / ' + state.targets.review + '</div><div class="label">今日复习</div><div class="bar-track"><div class="bar-fill" style="width:' + pct(rec.reviewDone, state.targets.review) + '%"></div></div></div>' +
        '<div class="trio-item"><div class="num">' + lc + ' / ' + total + '</div><div class="label">已学单词</div><div class="bar-track"><div class="bar-fill" style="width:' + pct(lc, total) + '%"></div></div></div>' +
      '</div></div>' +
      '<div class="net-line"><span id="net-line">' + esc(netStatusLine()) + '</span>' +
      '<button class="net-resync" id="btn-resync" type="button">重新同步</button></div>' +
      '<div class="card"><h3 style="margin-top:0">最近 7 天（新词 + 复习）</h3><div class="bars">' + weekBarsHtml() + '</div></div>' +
      '<div class="card">' +
        '<button class="btn block" id="btn-start-new">开始背新词（' + nw.length + ' 个）</button>' +
        '<button class="btn secondary block" id="btn-start-review">开始复习（' + dw.length + ' 个到期）</button>' +
        '<button class="btn ghost block" id="btn-goto-quiz">去刷题</button>' +
      '</div>' +
      '<div id="article-sec"><div class="card"><p class="muted">正在加载今日短文…</p></div></div>';
    document.getElementById('btn-start-new').addEventListener('click', function () { startLearn('new'); });
    document.getElementById('btn-start-review').addEventListener('click', function () { startLearn('review'); });
    document.getElementById('btn-goto-quiz').addEventListener('click', function () { showView('quiz'); });
    document.getElementById('btn-resync').addEventListener('click', function () {
      netInfo.bank = '正在同步…';
      netInfo.article = '';
      refreshNetLine();
      checkUpstreamUpdates(true);
      probeArticle();
    });
    loadArticle(false);
  }

  /* ---------- 「我的」页：学习总览 + 每日目标设置 ---------- */
  function renderMe() {
    var t = todayStr();
    var rec = dayRec(t);
    var lc = learnedCount(), mc = masteredCount(), ww = wrongWords().length, total = bank().length;
    app.innerHTML =
      '<h2>我的 · ' + levelName() + '</h2>' +
      '<div class="card"><h3 style="margin-top:0">学习总览</h3>' +
      '<div class="stat-grid">' +
        '<div class="stat"><div class="num">' + streak() + ' 天</div><div class="label">连续打卡</div></div>' +
        '<div class="stat"><div class="num">' + lc + ' / ' + total + '</div><div class="label">已学单词</div></div>' +
        '<div class="stat"><div class="num">' + mc + '</div><div class="label">已掌握</div></div>' +
        '<div class="stat"><div class="num">' + ww + '</div><div class="label">错词</div></div>' +
      '</div>' +
      '<h3>最近 7 天（新词 + 复习）</h3><div class="bars">' + weekBarsHtml() + '</div>' +
      '<h3>今日刷题</h3><p>答对 ' + rec.quizCorrect + ' / ' + rec.quizTotal + ' 题</p>' +
      '</div>' +
      '<div class="card"><h3 style="margin-top:0">每日目标</h3>' +
        '<label class="field" for="in-new">每天新词（个）</label>' +
        '<input type="number" id="in-new" min="1" max="200" value="' + state.targets.newWords + '">' +
        '<label class="field" for="in-review">每天复习（个）</label>' +
        '<input type="number" id="in-review" min="1" max="500" value="' + state.targets.review + '">' +
        '<div class="btn-row"><button class="btn" id="btn-save-targets">保存目标</button></div>' +
        '<p class="muted">目标只影响今日新词与复习的取词数量，已学进度不受影响。</p>' +
      '</div>';
    document.getElementById('btn-save-targets').addEventListener('click', function () {
      var n = parseInt(document.getElementById('in-new').value, 10);
      var r = parseInt(document.getElementById('in-review').value, 10);
      if (n > 0) state.targets.newWords = n;
      if (r > 0) state.targets.review = r;
      save();
      renderMe();
    });
  }

  /* ---------- 背词：7 词分组学习引擎 ----------
     规则：
     - 开始背词时单词随机出现；每 7 个词一组轮换。
     - 点「认识」：该词之后再出现 4 次才达标；点「不认识」：之后再出现 7 次（N = n + 3，n = 4），
       中途再点不认识就重新计 7 次。重复次数从点击之后算，不含第一次出现。
     - 一组里有 2 个词达标后，下一组随机 2 个词并入本组并固定在组里；本组词全部达标后进入下一组。 */
  var KNOW_REPEAT = 4;
  var UNKNOWN_REPEAT = 7; // N = n + 3
  var GROUP_SIZE = 7;
  var PULL_AFTER_DONE = 2;
  var PULL_COUNT = 2;
  var session = null; // { mode, list, groups, groupIdx, active, pulled, map, current, prevWord, doneNew, doneReview, total }

  function sessionState(word) {
    if (!session.map[word]) session.map[word] = { appear: 0, target: null, marked: null, done: false, stageDone: false, wrongCounted: false };
    return session.map[word];
  }
  function isWordDone(word) {
    var s = session.map[word];
    return !!(s && s.target != null && s.appear >= s.target);
  }
  function pullFromNextGroups(n) {
    var out = [];
    for (var gi = session.groupIdx + 1; gi < session.groups.length && out.length < n; gi++) {
      var g = session.groups[gi];
      while (g.length && out.length < n) {
        var idx = Math.floor(Math.random() * g.length);
        out.push(g.splice(idx, 1)[0]);
      }
    }
    return out;
  }

  function startLearn(mode, customList) {
    var list = customList || (mode === 'new' ? newWordsToday() : dueWords());
    if (!list.length) {
      app.innerHTML = '<h2>背词 · ' + levelName() + '</h2><div class="card empty">' +
        (mode === 'new' ? '今日新词已学完，明天再来，或者去复习 / 刷题。' : '今天没有到期要复习的词。') +
        '</div><button class="btn secondary block" id="btn-back-today">回今日页</button>';
      document.getElementById('btn-back-today').addEventListener('click', function () { showView('today'); });
      return;
    }
    var shuffled = shuffle(list);
    var groups = [];
    for (var i = 0; i < shuffled.length; i += GROUP_SIZE) groups.push(shuffled.slice(i, i + GROUP_SIZE));
    session = {
      mode: mode, list: shuffled, groups: groups, groupIdx: 0,
      active: groups[0].slice(), pulled: false, map: {},
      current: null, prevWord: null, doneNew: 0, doneReview: 0, total: shuffled.length
    };
    nextLearnCard();
  }

  function nextLearnCard() {
    if (!session) return;
    // 本组全部达标（或本组已空）→ 进入下一组（剩余未被抽走的词），没有下一组就结束
    while (true) {
      var groupFinished = session.active.length === 0 ||
        session.active.every(function (w) { return isWordDone(w.word); });
      if (!groupFinished) break;
      session.groupIdx += 1;
      if (session.groupIdx >= session.groups.length) { renderLearnDone(); return; }
      var prevActive = session.active;
      session.active = session.groups[session.groupIdx].filter(function (w) {
        return !prevActive.some(function (a) { return a.word === w.word; });
      });
      session.pulled = false;
    }
    if (!session.active.length) { renderLearnDone(); return; }
    // 组内 2 个词达标后，从下一组随机抽 2 个词并入本组（固定在本组）
    var doneCount = session.active.filter(function (w) { return isWordDone(w.word); }).length;
    if (doneCount >= PULL_AFTER_DONE && !session.pulled) {
      session.pulled = true;
      var pulled = pullFromNextGroups(PULL_COUNT);
      pulled.forEach(function (w) { session.active.push(w); });
    }
    // 在未达标的词里随机挑一个（尽量不和上一个相同）
    var pool = session.active.filter(function (w) { return !isWordDone(w.word); });
    if (!pool.length) { renderLearnDone(); return; }
    var candidates = pool.length > 1 ? pool.filter(function (w) { return w.word !== session.prevWord; }) : pool;
    var w = candidates[Math.floor(Math.random() * candidates.length)];
    session.current = w;
    session.prevWord = w.word;
    sessionState(w.word).appear += 1;
    renderLearnCard();
  }

  function renderLearnCard() {
    var w = session.current;
    if (!w) { renderLearnDone(); return; }
    var s = sessionState(w.word);
    var title = session.mode === 'new' ? '背新词' : session.mode === 'wrong' ? '复习错词' : '复习';
    var doneInGroup = session.active.filter(function (x) { return isWordDone(x.word); }).length;
    var remain = (s.target == null) ? null : Math.max(0, s.target - s.appear);
    var remainText = remain == null ? '首次出现' : (remain === 0 ? '答完这次就达标' : '还需出现 ' + remain + ' 次才达标');
    app.innerHTML =
      '<h2>' + title + ' · ' + levelName() + '</h2>' +
      '<div class="progress-line">第 ' + (session.groupIdx + 1) + ' 组 · 本组已达标 ' + doneInGroup + ' / ' + session.active.length +
      ' · 共 ' + session.total + ' 个词</div>' +
      '<div class="flashcard" id="card">' +
        '<div class="front">' +
          '<div class="word">' + esc(w.word) + '</div>' +
          '<div class="phonetic">' + esc(w.phonetic) + '</div>' +
          '<div class="audio-row">' +
            '<button class="audio-btn" id="btn-audio-us" type="button">▶ 美式</button>' +
            '<button class="audio-btn" id="btn-audio-uk" type="button">▶ 英式</button>' +
          '</div>' +
          '<div class="hint">点卡片看释义</div>' +
          '<div><span class="remain-tag">' + remainText + '</span></div>' +
        '</div>' +
        '<div class="back" style="display:none">' +
          '<div><span class="pos">' + esc(w.pos) + '</span></div>' +
          '<div class="meaning">' + esc(w.meaning) + '</div>' +
          (w.example ? '<div class="example">' + esc(w.example) + '</div>' +
          '<div class="example-cn">' + esc(w.example_cn) + '</div>' : '') +
        '</div>' +
      '</div>' +
      '<div class="btn-row">' +
        '<button class="btn secondary" id="btn-unknown">不认识</button>' +
        '<button class="btn" id="btn-known">认识</button>' +
      '</div>' +
      '<button class="btn ghost block" id="btn-quit-learn">退出本组</button>';
    var card = document.getElementById('card');
    card.addEventListener('click', function () {
      var flipped = $('.back', card).style.display !== 'none';
      $('.front', card).style.display = flipped ? '' : 'none';
      $('.back', card).style.display = flipped ? 'none' : '';
    });
    document.getElementById('btn-audio-us').addEventListener('click', function (ev) {
      ev.stopPropagation();
      playSingleAccent(w.word, 2);
    });
    document.getElementById('btn-audio-uk').addEventListener('click', function (ev) {
      ev.stopPropagation();
      playSingleAccent(w.word, 1);
    });
    document.getElementById('btn-known').addEventListener('click', function () { answerLearn(true); });
    document.getElementById('btn-unknown').addEventListener('click', function () { answerLearn(false); });
    document.getElementById('btn-quit-learn').addEventListener('click', function () { renderLearnDone(); });
    // 每次出现自动播放发音：先美式，后英式
    playWordAudio(w.word);
  }

  function answerLearn(known) {
    var w = session.current;
    if (!w) return;
    var s = sessionState(w.word);
    var p = prog(w.word);
    var t = todayStr();
    var isNew = !p.seen;
    if (isNew) p.seen = true;
    if (known) {
      // 跨日进阶（1/3/7 天）：每轮每个词只进一阶
      if (!s.stageDone) {
        if (p.stage < 2) {
          p.stage += 1;
          p.next = addDays(t, INTERVALS[p.stage - 1]);
        } else if (p.stage === 2) {
          p.stage = 3;
          p.next = addDays(t, INTERVALS[2]);
        } else {
          p.mastered = true;
          p.next = '';
        }
        s.stageDone = true;
      }
      // 认识：之后再出现 4 次；不延长已定的达标线
      var t4 = s.appear + KNOW_REPEAT;
      if (s.target == null || s.target > t4) s.target = t4;
      s.marked = 'known';
    } else {
      if (!s.wrongCounted) { p.wrong += 1; s.wrongCounted = true; }
      p.stage = 0;
      p.next = t;
      // 不认识：之后再出现 7 次；中途再点不认识就重新计 7 次
      s.target = s.appear + UNKNOWN_REPEAT;
      s.marked = 'unknown';
    }
    // 当日计数：每个词每天只计一次
    if (p.lastDone !== t) {
      p.lastDone = t;
      var rec = dayRec(t);
      if (isNew) { rec.newDone += 1; session.doneNew += 1; }
      else { rec.reviewDone += 1; session.doneReview += 1; }
    }
    save();
    if (s.appear >= s.target) s.done = true;
    if (known) {
      nextLearnCard();
    } else {
      renderWordDetail(w, true);
    }
  }

  function renderLearnDone() {
    var total = session ? session.total : 0;
    var done = 0;
    if (session) {
      done = session.list.filter(function (w) {
        var s = session.map[w.word];
        return s && s.done;
      }).length;
    }
    app.innerHTML =
      '<h2>背词完成</h2>' +
      '<div class="card"><p class="result-big">' + done + ' / ' + total + '</p>' +
      '<p class="muted" style="text-align:center">本组完成 ' + done + ' 个' +
      (session ? '（新学 ' + session.doneNew + '，复习 ' + session.doneReview + '）' : '') + '</p>' +
      '<button class="btn block" id="btn-again">再背一组</button>' +
      '<button class="btn secondary block" id="btn-to-quiz">去刷题</button>' +
      '<button class="btn ghost block" id="btn-to-today">回今日页</button></div>';
    session = null;
    syncStreakPill();
    document.getElementById('btn-again').addEventListener('click', function () { showView('today'); });
    document.getElementById('btn-to-quiz').addEventListener('click', function () { showView('quiz'); });
    document.getElementById('btn-to-today').addEventListener('click', function () { showView('today'); });
  }

  /* ---------- 单词详情页（点「不认识」后进入，点「下一个」才继续） ---------- */
  function renderWordDetail(w, fromLearn) {
    var html =
      '<h2>单词详情</h2>' +
      '<div class="card">' +
        '<div class="detail-word">' + esc(w.word) + '</div>' +
        '<div class="detail-ph">' + esc(w.phonetic) + '</div>' +
        '<div class="audio-row">' +
          '<button class="audio-btn" id="btn-d-audio-us" type="button">▶ 美式</button>' +
          '<button class="audio-btn" id="btn-d-audio-uk" type="button">▶ 英式</button>' +
        '</div>' +
        '<div class="detail-sec"><h3>释义</h3>' +
          '<div><span class="pos">' + esc(w.pos) + '</span> <b>' + esc(w.meaning) + '</b></div></div>' +
        '<div class="detail-sec"><h3>例句</h3>' +
          (w.example
            ? '<div class="ex">' + esc(w.example) + '</div><div class="ex-cn">' + esc(w.example_cn) + '</div>'
            : '<p class="muted">暂无例句。</p>') +
        '</div>' +
        '<div class="detail-sec" id="sec-assoc"><h3>单词联想</h3><p class="muted">正在联网获取…</p></div>' +
        '<div class="detail-sec" id="sec-syno"><h3>近义词</h3><p class="muted">正在联网获取…</p></div>' +
        '<div class="detail-sec" id="sec-phrase"><h3>相关短语</h3><p class="muted">正在联网获取…</p></div>' +
      '</div>' +
      (fromLearn
        ? '<button class="btn block detail-next" id="btn-detail-next">下一个</button>'
        : '<button class="btn secondary block" id="btn-detail-back">返回</button>');
    app.innerHTML = html;
    document.getElementById('btn-d-audio-us').addEventListener('click', function () { playSingleAccent(w.word, 2); });
    document.getElementById('btn-d-audio-uk').addEventListener('click', function () { playSingleAccent(w.word, 1); });
    if (fromLearn) {
      document.getElementById('btn-detail-next').addEventListener('click', function () { nextLearnCard(); });
    } else {
      document.getElementById('btn-detail-back').addEventListener('click', function () { showView('bank'); });
    }
    // 详情页每次打开自动播放发音：先美式，后英式
    playWordAudio(w.word);
    // 联网获取近义词 / 短语 / 联想（有缓存用缓存，没网或拉不到就留空，绝不编造）
    fetchWordExtras(w.word).then(function (ex) {
      var assocEl = document.getElementById('sec-assoc');
      var synoEl = document.getElementById('sec-syno');
      var phraseEl = document.getElementById('sec-phrase');
      if (!assocEl || !synoEl || !phraseEl) return; // 用户已离开详情页
      if (!ex) {
        assocEl.innerHTML = '<h3>单词联想</h3><p class="muted">暂无（离线且无缓存）。</p>';
        synoEl.innerHTML = '<h3>近义词</h3><p class="muted">暂无（离线且无缓存）。</p>';
        phraseEl.innerHTML = '<h3>相关短语</h3><p class="muted">暂无（离线且无缓存）。</p>';
        return;
      }
      if (ex.assoc && ex.assoc.story) {
        var segs = (ex.assoc.segments || []).map(function (seg) {
          return '<span class="seg-chip">' + esc(seg.letters) + ' · ' + esc(seg.association) + '</span>';
        }).join('');
        assocEl.innerHTML = '<h3>单词联想</h3><div class="assoc-box"><p style="margin:0">' + esc(ex.assoc.story) + '</p>' +
          (segs ? '<div style="margin-top:8px">' + segs + '</div>' : '') + '</div>';
      } else {
        assocEl.innerHTML = '<h3>单词联想</h3><p class="muted">暂无。</p>';
      }
      var syns = sortSynonymsByPos(ex.synonyms || [], w.pos);
      if (syns.length) {
        synoEl.innerHTML = '<h3>近义词</h3>' + syns.map(function (g) {
          var words = g.words.map(function (x) { return '<span class="syno-word">' + esc(x) + '</span>'; }).join('');
          return '<div class="syno-group"><span class="syno-pos">' + esc(g.pos) + '</span>' +
            (g.tran ? '<span class="muted">' + esc(g.tran) + '</span>' : '') + '<div>' + words + '</div></div>';
        }).join('');
      } else {
        synoEl.innerHTML = '<h3>近义词</h3><p class="muted">暂无。</p>';
      }
      if ((ex.phrases || []).length) {
        phraseEl.innerHTML = '<h3>相关短语</h3>' + ex.phrases.map(function (p) {
          return '<div class="phrase-row"><span>' + esc(p.phrase) + '</span><span class="ph-tr">' + esc(p.trans) + '</span></div>';
        }).join('');
      } else {
        phraseEl.innerHTML = '<h3>相关短语</h3><p class="muted">暂无。</p>';
      }
    }).catch(function () { /* 静默：保留“正在联网获取…”或留空，不编造 */ });
  }

  /* ---------- 刷题 ---------- */
  var quiz = null; // { questions, idx, correct, wrongList, scope, type }
  function renderQuizSetup() {
    var ww = wrongWords().length;
    app.innerHTML =
      '<h2>刷题 · ' + levelName() + '</h2>' +
      '<div class="card"><h3 style="margin-top:0">范围</h3>' +
      '<div class="tag-row" id="scope-row">' +
        '<button class="chip active" data-scope="today" type="button">今天的词</button>' +
        '<button class="chip" data-scope="wrong" type="button">只练错词（' + ww + '）</button>' +
        '<button class="chip" data-scope="all" type="button">整个词库</button>' +
      '</div>' +
      '<h3>题型</h3>' +
      '<div class="tag-row" id="type-row">' +
        '<button class="chip active" data-type="mixed" type="button">混合</button>' +
        '<button class="chip" data-type="en2cn" type="button">看英选中</button>' +
        '<button class="chip" data-type="cn2en" type="button">看中选英</button>' +
      '</div>' +
      '<p class="muted">每轮 10 题，答错自动标为错词；范围词不足 10 个时，会从词库里补充。看英选中的题出现时会自动读发音。</p>' +
      '<button class="btn block" id="btn-start-quiz">开始刷题</button>' +
      (ww ? '<button class="btn secondary block" id="btn-w-quiz">错词测验（' + ww + ' 个）</button>' : '') +
      '</div>';
    var scope = 'today', type = 'mixed';
    $all('#scope-row .chip').forEach(function (c) {
      c.addEventListener('click', function () {
        $all('#scope-row .chip').forEach(function (x) { x.classList.remove('active'); });
        c.classList.add('active');
        scope = c.getAttribute('data-scope');
      });
    });
    $all('#type-row .chip').forEach(function (c) {
      c.addEventListener('click', function () {
        $all('#type-row .chip').forEach(function (x) { x.classList.remove('active'); });
        c.classList.add('active');
        type = c.getAttribute('data-type');
      });
    });
    document.getElementById('btn-start-quiz').addEventListener('click', function () { startQuiz(scope, type); });
    var wq = document.getElementById('btn-w-quiz');
    if (wq) wq.addEventListener('click', function () { startQuiz('wrong', 'mixed'); });
  }

  function startQuiz(scope, type) {
    var pool;
    if (scope === 'wrong') {
      pool = wrongWords();
      if (!pool.length) {
        app.innerHTML = '<h2>刷题</h2><div class="card empty">没有错词，先去背词吧。</div>' +
          '<button class="btn secondary block" id="btn-q-back">返回</button>';
        document.getElementById('btn-q-back').addEventListener('click', renderQuizSetup);
        return;
      }
    } else if (scope === 'today') {
      var seen = {};
      pool = newWordsToday().concat(dueWords()).filter(function (w) {
        if (seen[w.word]) return false;
        seen[w.word] = true;
        return true;
      });
    } else {
      pool = bank();
    }
    // 补足 10 题
    var all = bank();
    var extra = shuffle(all.filter(function (w) {
      return pool.indexOf(w) === -1;
    }));
    while (pool.length < QUIZ_SIZE && extra.length) pool.push(extra.pop());
    var picked = shuffle(pool).slice(0, Math.min(QUIZ_SIZE, pool.length));
    var questions = picked.map(function (w) {
      var t = type === 'mixed' ? (Math.random() < 0.5 ? 'en2cn' : 'cn2en') : type;
      var stem, answer, key;
      if (t === 'en2cn') { stem = w.word; answer = w.meaning; key = 'meaning'; }
      else { stem = w.meaning; answer = w.word; key = 'word'; }
      var distract = shuffle(all.filter(function (x) { return x.word !== w.word; }))
        .slice(0, 3).map(function (x) { return x[key]; });
      var options = shuffle([answer].concat(distract));
      return { word: w, type: t, stem: stem, answer: answer, options: options, picked: null };
    });
    quiz = { questions: questions, idx: 0, correct: 0, wrongList: [], scope: scope, type: type };
    renderQuestion();
  }

  function renderQuestion() {
    var q = quiz.questions[quiz.idx];
    var typeLabel = q.type === 'en2cn' ? '看英文，选中文释义' : '看中文，选英文单词';
    var opts = q.options.map(function (o, i) {
      return '<button class="opt" type="button" data-i="' + i + '">' + esc(o) + '</button>';
    }).join('');
    app.innerHTML =
      '<h2>刷题 · ' + levelName() + '</h2>' +
      '<div class="progress-line">第 ' + (quiz.idx + 1) + ' / ' + quiz.questions.length + ' 题 · 答对 ' + quiz.correct + '</div>' +
      '<div class="card"><div class="q-type">' + typeLabel + '</div>' +
      '<div class="q-stem">' + esc(q.stem) + '</div>' +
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
    if (q.type === 'en2cn') {
      document.getElementById('btn-q-audio-us').addEventListener('click', function () { playSingleAccent(q.word.word, 2); });
      document.getElementById('btn-q-audio-uk').addEventListener('click', function () { playSingleAccent(q.word.word, 1); });
      // 看英选中的题每次出现自动播放发音：先美式，后英式（看中选英不播，避免泄露答案）
      playWordAudio(q.word.word);
    }
  }

  function answerQuiz(btn) {
    var q = quiz.questions[quiz.idx];
    if (q.picked !== null) return;
    var chosen = q.options[+btn.getAttribute('data-i')];
    q.picked = chosen;
    var ok = chosen === q.answer;
    var t = todayStr();
    var rec = dayRec(t);
    rec.quizTotal += 1;
    if (ok) {
      quiz.correct += 1;
      rec.quizCorrect += 1;
    } else {
      var p = prog(q.word.word);
      p.wrong += 1;
      if (!p.seen) { p.seen = true; p.next = t; }
      quiz.wrongList.push(q.word);
    }
    save();
    $all('#opts .opt').forEach(function (b) {
      b.disabled = true;
      if (b.textContent === q.answer) b.classList.add('correct');
      else if (b === btn) b.classList.add('wrong');
    });
    var fb = document.getElementById('q-feedback');
    fb.style.display = '';
    fb.innerHTML = ok ? '答对了。' :
      '答错了。正确答案：<b>' + esc(q.answer) + '</b>（' + esc(q.word.word) + ' ' + esc(q.word.phonetic) + ' ' + esc(q.word.meaning) + '）';
    var nextBtn = document.getElementById('btn-next-q');
    nextBtn.style.display = '';
    nextBtn.textContent = quiz.idx + 1 >= quiz.questions.length ? '看结果' : '下一题';
  }

  function renderQuizResult() {
    var total = quiz.questions.length;
    var wrong = total - quiz.correct;
    var listHtml = quiz.wrongList.length
      ? quiz.wrongList.map(function (w) {
          return '<div class="word-row"><div class="row-top"><span class="w">' + esc(w.word) + '</span>' +
            '<span class="ph">' + esc(w.phonetic) + '</span></div><div class="m">' + esc(w.pos) + ' ' + esc(w.meaning) + '</div></div>';
        }).join('')
      : '<p class="muted">全部答对，没有错词。</p>';
    app.innerHTML =
      '<h2>刷题结果</h2>' +
      '<div class="card"><p class="result-big">' + quiz.correct + ' / ' + total + '</p>' +
      '<p class="muted" style="text-align:center">答对 ' + quiz.correct + ' 题，答错 ' + wrong + ' 题，答错的已标为错词。</p>' +
      '<button class="btn block" id="btn-quiz-again">再来一轮</button>' +
      (quiz.wrongList.length ? '<button class="btn secondary block" id="btn-quiz-wrong">错词测验</button>' : '') +
      '<button class="btn ghost block" id="btn-quiz-today">回今日页</button></div>' +
      '<h3>本次错词</h3>' + listHtml;
    document.getElementById('btn-quiz-again').addEventListener('click', function () { startQuiz(quiz.scope, quiz.type); });
    var qw = document.getElementById('btn-quiz-wrong');
    if (qw) qw.addEventListener('click', function () { startQuiz('wrong', 'mixed'); });
    document.getElementById('btn-quiz-today').addEventListener('click', function () { showView('today'); });
  }

  /* ---------- 词库 ---------- */
  var bankFilter = 'all'; // all | wrong（错词筛选）
  function renderBank(q) {
    q = (q || '').trim().toLowerCase();
    var list = bank();
    var ww = wrongWords().length;
    if (bankFilter === 'wrong') {
      list = list.filter(function (w) { var p = peek(w.word); return p && p.wrong > 0; });
    }
    if (q) {
      list = list.filter(function (w) {
        return w.word.toLowerCase().indexOf(q) !== -1 || w.meaning.indexOf(q) !== -1;
      });
    }
    var rows = list.map(function (w) {
      var p = peek(w.word);
      var wrongTag = (p && p.wrong > 0) ? ' <span class="badge">错 × ' + p.wrong + '</span>' : '';
      var toggleLabel = (p && p.wrong > 0) ? '移出错题本' : '标为错词';
      return '<div class="word-row" data-word="' + esc(w.word) + '">' +
        '<div class="row-top"><span class="w">' + esc(w.word) + wrongTag + '</span>' +
        '<span class="ph">' + esc(w.phonetic) + '</span></div>' +
        '<div class="m">' + esc(w.pos) + ' ' + esc(w.meaning) + '</div>' +
        '<div class="detail" style="display:none">' + (w.example ? '<div class="ex">' + esc(w.example) + '</div>' +
        '<div class="ex-cn">' + esc(w.example_cn) + '</div>' : '') +
        '<div class="btn-row"><button class="btn ghost toggle-wrong" type="button" data-word="' + esc(w.word) + '">' + toggleLabel + '</button></div></div>' +
        '</div>';
    }).join('');
    app.innerHTML =
      '<h2>题库 · ' + levelName() + '（' + bank().length + ' 词）</h2>' +
      '<div class="card"><div class="tag-row">' +
        '<button class="chip' + (bankFilter === 'all' ? ' active' : '') + '" data-f="all" type="button">全部</button>' +
        '<button class="chip' + (bankFilter === 'wrong' ? ' active' : '') + '" data-f="wrong" type="button">错词（' + ww + '）</button>' +
      '</div>' +
      '<input type="search" id="bank-search" placeholder="搜英文或中文释义…" value="' + esc(q) + '" autocomplete="off"></div>' +
      (list.length ? rows : '<div class="card empty">没有找到相关单词。</div>');
    $all('.chip[data-f]').forEach(function (c) {
      c.addEventListener('click', function () {
        bankFilter = c.getAttribute('data-f');
        renderBank(document.getElementById('bank-search').value);
      });
    });
    var input = document.getElementById('bank-search');
    input.addEventListener('input', function () { renderBank(input.value); });
    // 搜索后保持焦点与光标
    if (q) { input.focus(); input.setSelectionRange(input.value.length, input.value.length); }
    $all('.word-row').forEach(function (row) {
      row.addEventListener('click', function () {
        var d = $('.detail', row);
        d.style.display = d.style.display === 'none' ? '' : 'none';
      });
    });
    $all('.toggle-wrong').forEach(function (b) {
      b.addEventListener('click', function (ev) {
        ev.stopPropagation();
        var p = prog(b.getAttribute('data-word'));
        p.wrong = p.wrong > 0 ? 0 : 1;
        save();
        renderBank(document.getElementById('bank-search').value);
      });
    });
  }

  /* ---------- 启动 ---------- */
  document.getElementById('btn-cet4').addEventListener('click', function () { setLevel('cet4'); });
  document.getElementById('btn-cet6').addEventListener('click', function () { setLevel('cet6'); });
  document.getElementById('btn-theme').addEventListener('click', function () {
    state.theme = state.theme === 'auto' ? 'light' : state.theme === 'light' ? 'dark' : 'auto';
    save();
    applyTheme();
  });
  $all('.nav-btn').forEach(function (b) {
    b.addEventListener('click', function () { showView(b.getAttribute('data-view')); });
  });
  applyTheme();
  syncLevelButtons();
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
      WORDS: WORDS
    };
  } catch (e) {}
})();
