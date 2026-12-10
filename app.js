/* 四六级考研单词 — 单页应用，无外部依赖，进度存在 localStorage */
(function () {
  'use strict';

  var WORDS = window.CET_WORDS || window.WORDS || { cet4: [], cet6: [] };
  var STORE_KEY = 'cetwords-v1';
  var INTERVALS = [1, 3, 7]; // 认识后：1 天、3 天、7 天后复习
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
  var IDB_VER = 1;
  var bankHashes = {};

  function toast(msg) {
    var t = document.getElementById('app-toast');
    if (!t) {
      t = document.createElement('div');
      t.id = 'app-toast';
      t.style.cssText = 'position:fixed;left:50%;bottom:76px;transform:translateX(-50%);background:#241f31;color:#fff;padding:10px 16px;border-radius:999px;font-size:14px;z-index:99;box-shadow:0 2px 10px rgba(0,0,0,.25);max-width:88vw;text-align:center;';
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

  /* IndexedDB：词库缓存（banks）、文章缓存（articles）、元数据（meta） */
  function idbReq(store, mode, run) {
    return new Promise(function (resolve, reject) {
      if (!('indexedDB' in window)) { reject(new Error('no indexedDB')); return; }
      var openReq = window.indexedDB.open(IDB_NAME, IDB_VER);
      openReq.onupgradeneeded = function () {
        var db = openReq.result;
        if (!db.objectStoreNames.contains('banks')) db.createObjectStore('banks', { keyPath: 'level' });
        if (!db.objectStoreNames.contains('articles')) db.createObjectStore('articles', { keyPath: 'date' });
        if (!db.objectStoreNames.contains('meta')) db.createObjectStore('meta', { keyPath: 'key' });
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

  /* 启动时检查上游词库更新：有网才查，每天最多一次；失败静默用本地 */
  function checkUpstreamUpdates() {
    if (typeof navigator !== 'undefined' && navigator.onLine === false) return Promise.resolve();
    return idbGet('meta', 'lastBankCheck').then(function (row) {
      if (row && row.value === todayStr()) return;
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
        results.forEach(function (r) {
          if (r.text == null) return; // 拉取失败：用本地，不报错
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
          if (updated.length) {
            toast('词库已更新（' + updated.map(function (l) { return l === 'cet4' ? '四级' : '六级'; }).join('、') + '）');
            if (currentView === 'today') renderToday();
            else if (currentView === 'bank') renderBank('');
          }
        });
      });
    }).catch(function () { /* 静默失败：用本地词库 */ });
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
  function renderArticle() {
    var t = todayStr();
    app.innerHTML = '<h2>今日短文 · ' + esc(t) + '</h2><div class="card"><p class="muted">正在加载今日短文…</p></div>';
    loadArticle(false);
  }
  function loadArticle(force) {
    var t = todayStr();
    var online = !(typeof navigator !== 'undefined' && navigator.onLine === false);
    function showCachedOrReview() {
      return idbGet('articles', t).then(function (row) {
        if (row && row.article && row.article.paragraphs && row.article.paragraphs.length) {
          articleState = { mode: 'article', article: row.article, date: t, fromCache: true };
        } else {
          articleState = { mode: 'review', article: null, date: t, fromCache: false };
        }
        renderArticleView();
      }).catch(function () {
        articleState = { mode: 'review', article: null, date: t, fromCache: false };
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
            renderArticleView();
          });
        })
        .catch(function () { showCachedOrReview(); });
    } else {
      showCachedOrReview();
    }
  }
  function renderArticleView() {
    var t = articleState.date;
    var html = '<h2>今日短文 · ' + esc(t) + '</h2>';
    if (articleState.mode === 'article' && articleState.article) {
      var a = articleState.article;
      var words = a.words || [];
      var paras = a.paragraphs.map(function (p) { return '<p>' + highlightWords(p, words) + '</p>'; }).join('');
      var chips = words.map(function (w) { return '<span class="chip">' + esc(w) + '</span>'; }).join('');
      var trans = a.translation || '';
      html += '<div class="card article-body">' +
        (a.title ? '<h3 style="margin-top:0">' + esc(a.title) + '</h3>' : '') +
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
        html += '<div class="card"><h3 style="margin-top:0">今日复习卡（今天背过的 ' + studied.length + ' 个词）</h3><p class="muted">今天的短文还没拉到，先复习一下今天背过的词。</p></div>' + rows +
          '<button class="btn block" id="btn-new-article">换一篇</button>';
      } else {
        html += '<div class="card empty">今天的短文还没生成，今天也还没有背词。先去背几个词，短文每天 21:30 生成。</div>' +
          '<button class="btn secondary block" id="btn-go-learn">去背词</button>';
      }
    }
    app.innerHTML = html;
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
    if (gb) gb.addEventListener('click', function () { showView('learn'); });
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

  /* ---------- 视图切换 ---------- */
  var currentView = 'today';
  var app = document.getElementById('app');
  function showView(name) {
    currentView = name;
    $all('.nav-btn').forEach(function (b) { b.classList.toggle('active', b.getAttribute('data-view') === name); });
    if (name === 'today') renderToday();
    else if (name === 'learn') renderLearnHome();
    else if (name === 'quiz') renderQuizSetup();
    else if (name === 'wrong') renderWrong();
    else if (name === 'bank') renderBank('');
    else if (name === 'article') renderArticle();
    window.scrollTo(0, 0);
  }

  function levelName() { return state.level === 'cet4' ? '四级' : '六级'; }
  function syncLevelButtons() {
    document.getElementById('btn-cet4').classList.toggle('active', state.level === 'cet4');
    document.getElementById('btn-cet6').classList.toggle('active', state.level === 'cet6');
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
    var stats = last7();
    var max = Math.max.apply(null, stats.map(function (s) { return s.total; }).concat([1]));
    var bars = stats.map(function (s) {
      var h = Math.round((s.total / max) * 56);
      return '<div class="bar-wrap"><span class="bar-val">' + (s.total || '') + '</span>' +
        '<div class="bar" style="height:' + h + 'px"></div>' +
        '<span class="bar-lab">' + esc(s.label) + '</span></div>';
    }).join('');
    app.innerHTML =
      '<h2>' + esc(t) + ' · ' + levelName() + ' · 今日</h2>' +
      '<div class="stat-grid">' +
        '<div class="stat"><div class="num">' + rec.newDone + ' / ' + state.targets.newWords + '</div><div class="label">今日新词</div></div>' +
        '<div class="stat"><div class="num">' + rec.reviewDone + ' / ' + state.targets.review + '</div><div class="label">今日复习</div></div>' +
        '<div class="stat"><div class="num">' + streak() + ' 天</div><div class="label">连续打卡</div></div>' +
        '<div class="stat"><div class="num">' + learnedCount() + ' / ' + bank().length + '</div><div class="label">已学单词（本级）</div></div>' +
      '</div>' +
      '<div class="card"><h3 style="margin-top:0">最近 7 天（新词 + 复习）</h3><div class="bars">' + bars + '</div></div>' +
      '<div class="card">' +
        '<button class="btn block" id="btn-start-new">开始背新词（' + nw.length + ' 个）</button>' +
        '<button class="btn secondary block" id="btn-start-review">开始复习（' + dw.length + ' 个到期）</button>' +
        '<button class="btn ghost block" id="btn-goto-quiz">去刷题</button>' +
      '</div>' +
      '<div class="card"><h3 style="margin-top:0">每日目标</h3>' +
        '<label class="field" for="in-new">每天新词（个）</label>' +
        '<input type="number" id="in-new" min="1" max="200" value="' + state.targets.newWords + '">' +
        '<label class="field" for="in-review">每天复习（个）</label>' +
        '<input type="number" id="in-review" min="1" max="500" value="' + state.targets.review + '">' +
        '<div class="btn-row"><button class="btn" id="btn-save-targets">保存目标</button></div>' +
        '<p class="muted">目标只影响今日新词与复习的取词数量，已学进度不受影响。</p>' +
      '</div>';
    document.getElementById('btn-start-new').addEventListener('click', function () { startLearn('new'); });
    document.getElementById('btn-start-review').addEventListener('click', function () { startLearn('review'); });
    document.getElementById('btn-goto-quiz').addEventListener('click', function () { showView('quiz'); });
    document.getElementById('btn-save-targets').addEventListener('click', function () {
      var n = parseInt(document.getElementById('in-new').value, 10);
      var r = parseInt(document.getElementById('in-review').value, 10);
      if (n > 0) state.targets.newWords = n;
      if (r > 0) state.targets.review = r;
      save();
      renderToday();
    });
  }

  /* ---------- 背词 ---------- */
  var learn = null; // { mode, list, idx, flipped, doneNew, doneReview }
  function renderLearnHome() {
    var nw = newWordsToday();
    var dw = dueWords();
    app.innerHTML =
      '<h2>背词 · ' + levelName() + '</h2>' +
      '<div class="card"><p>新词按词库顺序每天取 ' + state.targets.newWords + ' 个；复习按 1 / 3 / 7 天间隔安排。</p>' +
      '<button class="btn block" id="btn-l-new">背新词（' + nw.length + ' 个）</button>' +
      '<button class="btn secondary block" id="btn-l-review">复习到期词（' + dw.length + ' 个）</button></div>' +
      '<div class="card"><h3 style="margin-top:0">怎么用</h3>' +
      '<p class="muted">点卡片翻面看释义；认识就点「认识」，不认识就点「不认识」，答错的词会自动进错题本。</p></div>';
    document.getElementById('btn-l-new').addEventListener('click', function () { startLearn('new'); });
    document.getElementById('btn-l-review').addEventListener('click', function () { startLearn('review'); });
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
    learn = { mode: mode, list: list, idx: 0, flipped: false, doneNew: 0, doneReview: 0 };
    renderLearnCard();
  }

  function renderLearnCard() {
    if (learn.idx >= learn.list.length) { renderLearnDone(); return; }
    var w = learn.list[learn.idx];
    var title = learn.mode === 'new' ? '背新词' : learn.mode === 'wrong' ? '复习错词' : '复习';
    app.innerHTML =
      '<h2>' + title + ' · ' + levelName() + '</h2>' +
      '<div class="progress-line">第 ' + (learn.idx + 1) + ' / ' + learn.list.length + ' 张</div>' +
      '<div class="flashcard" id="card">' +
        '<div class="front">' +
          '<div class="word">' + esc(w.word) + '</div>' +
          '<div class="phonetic">' + esc(w.phonetic) + '</div>' +
          '<div class="hint">点卡片看释义</div>' +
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
      learn.flipped = !learn.flipped;
      $('.front', card).style.display = learn.flipped ? 'none' : '';
      $('.back', card).style.display = learn.flipped ? '' : 'none';
      $('.hint', card).style.display = learn.flipped ? 'none' : '';
    });
    document.getElementById('btn-known').addEventListener('click', function () { answerLearn(true); });
    document.getElementById('btn-unknown').addEventListener('click', function () { answerLearn(false); });
    document.getElementById('btn-quit-learn').addEventListener('click', function () { renderLearnDone(); });
  }

  function answerLearn(known) {
    var w = learn.list[learn.idx];
    var p = prog(w.word);
    var t = todayStr();
    var isNew = !p.seen;
    if (isNew) p.seen = true;
    if (known) {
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
    } else {
      p.stage = 0;
      p.next = t;
      p.wrong += 1;
    }
    // 当日计数：每个词每天只计一次
    if (p.lastDone !== t) {
      p.lastDone = t;
      var rec = dayRec(t);
      if (isNew) { rec.newDone += 1; learn.doneNew += 1; }
      else { rec.reviewDone += 1; learn.doneReview += 1; }
    }
    save();
    learn.idx += 1;
    learn.flipped = false;
    renderLearnCard();
  }

  function renderLearnDone() {
    var total = learn ? learn.list.length : 0;
    var done = learn ? learn.idx : 0;
    app.innerHTML =
      '<h2>背词完成</h2>' +
      '<div class="card"><p class="result-big">' + done + ' / ' + total + '</p>' +
      '<p class="muted" style="text-align:center">本组完成 ' + done + ' 个' +
      (learn ? '（新学 ' + learn.doneNew + '，复习 ' + learn.doneReview + '）' : '') + '</p>' +
      '<button class="btn block" id="btn-again">再背一组</button>' +
      '<button class="btn secondary block" id="btn-to-quiz">去刷题</button>' +
      '<button class="btn ghost block" id="btn-to-today">回今日页</button></div>';
    document.getElementById('btn-again').addEventListener('click', function () { renderLearnHome(); });
    document.getElementById('btn-to-quiz').addEventListener('click', function () { showView('quiz'); });
    document.getElementById('btn-to-today').addEventListener('click', function () { showView('today'); });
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
      '<p class="muted">每轮 10 题，答错自动进错题本；范围词不足 10 个时，会从词库里补充。</p>' +
      '<button class="btn block" id="btn-start-quiz">开始刷题</button></div>';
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
  }

  function startQuiz(scope, type) {
    var pool;
    if (scope === 'wrong') {
      pool = wrongWords();
      if (!pool.length) {
        app.innerHTML = '<h2>刷题</h2><div class="card empty">错题本是空的，先去背词吧。</div>' +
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
      '<p class="muted" style="text-align:center">答对 ' + quiz.correct + ' 题，答错 ' + wrong + ' 题，答错的已进错题本。</p>' +
      '<button class="btn block" id="btn-quiz-again">再来一轮</button>' +
      '<button class="btn secondary block" id="btn-quiz-wrong">去错题本</button>' +
      '<button class="btn ghost block" id="btn-quiz-today">回今日页</button></div>' +
      '<h3>本次错词</h3>' + listHtml;
    document.getElementById('btn-quiz-again').addEventListener('click', function () { startQuiz(quiz.scope, quiz.type); });
    document.getElementById('btn-quiz-wrong').addEventListener('click', function () { showView('wrong'); });
    document.getElementById('btn-quiz-today').addEventListener('click', function () { showView('today'); });
  }

  /* ---------- 错题本 ---------- */
  function renderWrong() {
    var list = wrongWords().sort(function (a, b) { return prog(b.word).wrong - prog(a.word).wrong; });
    var rows = list.map(function (w) {
      var p = prog(w.word);
      return '<div class="word-row" data-word="' + esc(w.word) + '">' +
        '<div class="row-top"><span class="w">' + esc(w.word) + '</span>' +
        '<span class="ph">' + esc(w.phonetic) + '</span>' +
        '<span class="badge">错 × ' + p.wrong + '</span></div>' +
        '<div class="m">' + esc(w.pos) + ' ' + esc(w.meaning) + '</div>' +
        '<div class="detail" style="display:none">' + (w.example ? '<div class="ex">' + esc(w.example) + '</div>' +
        '<div class="ex-cn">' + esc(w.example_cn) + '</div>' : '') +
        '<div class="btn-row"><button class="btn ghost remove-wrong" type="button" data-word="' + esc(w.word) + '">移出错题本</button></div></div>' +
        '</div>';
    }).join('');
    app.innerHTML =
      '<h2>错题本 · ' + levelName() + '（' + list.length + ' 个）</h2>' +
      (list.length
        ? '<div class="card"><button class="btn block" id="btn-review-wrong">复习全部错词</button>' +
          '<button class="btn secondary block" id="btn-quiz-wrong2">错词测验</button></div>' + rows
        : '<div class="card empty">错题本是空的，继续保持。</div>');
    $all('.word-row').forEach(function (row) {
      row.addEventListener('click', function (ev) {
        if (ev.target.classList.contains('remove-wrong')) return;
        var d = $('.detail', row);
        d.style.display = d.style.display === 'none' ? '' : 'none';
      });
    });
    $all('.remove-wrong').forEach(function (b) {
      b.addEventListener('click', function (ev) {
        ev.stopPropagation();
        var p = prog(b.getAttribute('data-word'));
        p.wrong = 0;
        save();
        renderWrong();
      });
    });
    var rb = document.getElementById('btn-review-wrong');
    if (rb) rb.addEventListener('click', function () { startLearn('wrong', wrongWords()); });
    var qb = document.getElementById('btn-quiz-wrong2');
    if (qb) qb.addEventListener('click', function () { startQuiz('wrong', 'mixed'); });
  }

  /* ---------- 词库 ---------- */
  function renderBank(q) {
    q = (q || '').trim().toLowerCase();
    var list = bank();
    if (q) {
      list = list.filter(function (w) {
        return w.word.toLowerCase().indexOf(q) !== -1 || w.meaning.indexOf(q) !== -1;
      });
    }
    var rows = list.map(function (w) {
      return '<div class="word-row" data-word="' + esc(w.word) + '">' +
        '<div class="row-top"><span class="w">' + esc(w.word) + '</span>' +
        '<span class="ph">' + esc(w.phonetic) + '</span></div>' +
        '<div class="m">' + esc(w.pos) + ' ' + esc(w.meaning) + '</div>' +
        '<div class="detail" style="display:none">' + (w.example ? '<div class="ex">' + esc(w.example) + '</div>' +
        '<div class="ex-cn">' + esc(w.example_cn) + '</div>' : '') + '</div>' +
        '</div>';
    }).join('');
    app.innerHTML =
      '<h2>词库 · ' + levelName() + '（' + bank().length + ' 词）</h2>' +
      '<div class="card"><input type="search" id="bank-search" placeholder="搜英文或中文释义…" value="' + esc(q) + '" autocomplete="off"></div>' +
      (list.length ? rows : '<div class="card empty">没有找到相关单词。</div>');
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
  /* 联网初始化：先用内嵌词库渲染，再异步读缓存、检查上游更新（失败静默） */
  try {
    bankHashes.cet4 = fnv1a(JSON.stringify(WORDS.cet4 || []));
    bankHashes.cet6 = fnv1a(JSON.stringify(WORDS.cet6 || []));
  } catch (e) {}
  loadCachedBanks();
  checkUpstreamUpdates();
})();
