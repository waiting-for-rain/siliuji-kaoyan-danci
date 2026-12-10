/* 四六级考研单词 — 单页应用，无外部依赖，进度存在 localStorage */
(function () {
  'use strict';

  var WORDS = window.WORDS || { cet4: [], cet6: [] };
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
})();
