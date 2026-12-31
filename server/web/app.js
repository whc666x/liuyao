(function () {
  'use strict';

  const METHODS = ['电脑排盘', '在线摇卦', '卦名起卦', '手工指定', '编码起卦'];
  const HISTORY_KEY = 'liuyao_web_history_v1';
  const DEFAULT_FLAGS = {
    fu: true, kong: true, po: true, day: true, tomb: true, notes: true,
    tombMonth: true, shenSha: false, riYueHai: false, fuFanYin: true, sanHe: true,
    chartOnly: false
  };

  const state = {
    method: 0,
    values: null,
    yongPos: 0,
    name: '',
    gender: '男',
    question: '',
    comment: '',
    flags: Object.assign({}, DEFAULT_FLAGS),
    chart: null,
    hexagrams: [],
    onlineValues: [],
    onlineCoins: [],
    history: [],
    currentHistoryId: null
  };

  const $ = function (id) { return document.getElementById(id); };
  function esc(s) {
    return String(s == null ? '' : s)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }
  function pad(n) { return (n < 10 ? '0' : '') + n; }
  function nowInputValue() {
    const d = new Date();
    return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate())
      + 'T' + pad(d.getHours()) + ':' + pad(d.getMinutes());
  }
  function inputToTime(v) { return (v || '').replace('T', ' '); }
  function timeToInput(t) { return (t || '').replace(' ', 'T'); }

  function toast(msg) {
    const el = $('toast');
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(toast._t);
    toast._t = setTimeout(function () { el.classList.add('hidden'); }, 2400);
  }

  async function postJson(url, payload) {
    const res = await fetch(url, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    return res.json();
  }

  // ------------------------------------------------------------ 模态框
  function openModal(title, html) {
    $('modalTitle').textContent = title;
    $('modalBody').innerHTML = html;
    $('modalWrap').classList.remove('hidden');
  }
  function closeModal() {
    $('modalWrap').classList.add('hidden');
    $('modalBody').innerHTML = '';
  }
  $('modalClose').addEventListener('click', closeModal);
  $('modalWrap').addEventListener('click', function (e) {
    if (e.target === $('modalWrap')) closeModal();
  });
  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape') closeModal();
  });

  // ------------------------------------------------------------ 本地历史
  function loadHistory() {
    try {
      const raw = localStorage.getItem(HISTORY_KEY);
      state.history = raw ? JSON.parse(raw) : [];
      if (!Array.isArray(state.history)) state.history = [];
    } catch (e) { state.history = []; }
  }
  function persistHistory() {
    try { localStorage.setItem(HISTORY_KEY, JSON.stringify(state.history)); } catch (e) { }
  }
  function saveHistoryEntry() {
    if (!state.chart) return;
    const d = state.chart;
    const entry = {
      time: state.time || inputToTime($('timeInput').value) || d.time,
      values: state.values.join(','),
      yongPos: state.yongPos || 0,
      name: state.name || '',
      gender: state.gender || '',
      question: state.question || '',
      comment: state.comment || '',
      code: d.code4,
      gua: d.ben.name,
      bian: d.bian.name,
      moving: d.movingText,
      daiZhan: false, category: '', guaShi: '', fee: '', contact: '', extra: '', verified: '未知'
    };
    state.currentHistoryId = Date.now() + '_' + Math.random().toString(36).slice(2, 8);
    entry.id = state.currentHistoryId;
    state.history.unshift(entry);
    if (state.history.length > 200) state.history.length = 200;
    persistHistory();
  }
  function updateCurrentHistory() {
    if (!state.currentHistoryId) return;
    const e = state.history.find(function (x) { return x.id === state.currentHistoryId; });
    if (!e) return;
    e.yongPos = state.yongPos || 0;
    e.comment = state.comment || '';
    e.name = state.name || '';
    e.gender = state.gender || '';
    e.question = state.question || '';
    e.time = state.time || e.time;
    e.values = state.values ? state.values.join(',') : e.values;
    if (state.chart) {
      e.code = state.chart.code4;
      e.gua = state.chart.ben.name;
      e.bian = state.chart.bian.name;
      e.moving = state.chart.movingText;
    }
    persistHistory();
  }

  // ------------------------------------------------------------ 起卦界面
  function showEntryView() {
    $('chartView').classList.add('hidden');
    $('entryView').classList.remove('hidden');
    window.scrollTo(0, 0);
  }
  function showChartView() {
    $('entryView').classList.add('hidden');
    $('chartView').classList.remove('hidden');
    window.scrollTo(0, 0);
  }

  function updateEntryPlaceholders() {
    const co = state.flags.chartOnly;
    $('nameInput').placeholder = co ? '仅排盘：姓名可留空' : '完整姓名（2–5 个汉字）';
    $('questionInput').placeholder = co ? '仅排盘：问题可留空' : '占问之事（必填）';
    $('btnSettings').classList.toggle('active', false);
  }

  function renderTabs() {
    const wrap = $('methodTabs');
    wrap.innerHTML = '';
    METHODS.forEach(function (name, i) {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'methodTab' + (state.method === i ? ' active' : '');
      b.textContent = name;
      b.addEventListener('click', function () {
        state.method = i;
        state.onlineValues = [];
        state.onlineCoins = [];
        $('entryError').textContent = '';
        renderTabs();
        renderMethodBody();
        updateCastLabel();
      });
      wrap.appendChild(b);
    });
  }

  function hexOptions(selected, withSame) {
    let html = withSame ? '<option value="-1">不变（同本卦）</option>' : '';
    html += '<option value="__none__">请选择卦名</option>';
    state.hexagrams.forEach(function (h) {
      html += '<option value="' + h.bits + '"' + (h.bits === selected ? ' selected' : '') + '>'
        + esc(h.name) + '</option>';
    });
    return html;
  }

  function renderMethodBody() {
    const box = $('methodBody');
    let html = '';
    if (state.method === 0) {
      html = '<p>电脑排盘：自动模拟三枚铜钱摇六次，随机生成本卦与动爻。</p>';
    } else if (state.method === 1) {
      html = '<p class="muted">点击下方「开始起卦」逐爻摇铜钱，三枚铜钱得 6/7/8/9，共摇 6 爻。</p>';
      html += '<div id="coinLines">';
      state.onlineValues.forEach(function (v, i) {
        const coins = state.onlineCoins[i] || [];
        html += '<div class="coinLine"><span>第' + (i + 1) + '爻</span>';
        coins.forEach(function (c) { html += '<span class="coin' + (c ? '' : ' back') + '">' + (c ? '正' : '背') + '</span>'; });
        html += '<span>→ ' + valueText(v) + '</span></div>';
      });
      html += '</div>';
      if (state.onlineValues.length > 0) {
        html += '<button type="button" id="clearCoinBtn" class="small ghost">清空重摇</button>';
      }
    } else if (state.method === 2) {
      html = '<div class="methodGrid">'
        + '<div><label>本卦</label><select id="benSel">' + hexOptions(state.benBits, false) + '</select></div>'
        + '<div><label>变卦</label><select id="bianSel">' + hexOptions(state.bianBits, true) + '</select></div>'
        + '</div><p class="muted small">选好本卦与变卦，逐爻不同则为动爻；变卦不选则视为静卦。</p>';
    } else if (state.method === 3) {
      html = '<div class="methodGrid">';
      const labels = ['初爻', '二爻', '三爻', '四爻', '五爻', '上爻'];
      const order = [6, 7, 8, 9];
      const names = { 6: '老阴 6', 7: '少阳 7', 8: '少阴 8', 9: '老阳 9' };
      for (let i = 0; i < 6; i++) {
        const cur = state.manualValues ? state.manualValues[i] : 7;
        html += '<div><label>' + labels[i] + '</label><select class="manualSel" data-i="' + i + '">';
        order.forEach(function (v) {
          html += '<option value="' + v + '"' + (v === cur ? ' selected' : '') + '>' + names[v] + '</option>';
        });
        html += '</select></div>';
      }
      html += '</div><p class="muted small">老阳 9、老阴 6 为动爻；少阳 7、少阴 8 为静爻。</p>';
    } else if (state.method === 4) {
      html = '<div class="formRow"><label class="formLabel">卦象编码</label>'
        + '<input id="codeInput" placeholder="例如 6172，或用神码 6172c" maxlength="5"></div>'
        + '<p class="muted small">4 位数字：本卦码+变卦码；可再加一位用神码 a–f。</p>';
    }
    box.innerHTML = html;

    if (state.method === 2) {
      const ben = $('benSel'), bian = $('bianSel');
      if (ben) ben.addEventListener('change', function () { state.benBits = parseInt(ben.value, 10); });
      if (bian) bian.addEventListener('change', function () { state.bianBits = parseInt(bian.value, 10); });
    }
    if (state.method === 3) {
      const sels = box.querySelectorAll('.manualSel');
      state.manualValues = state.manualValues || [7, 7, 7, 7, 7, 7];
      sels.forEach(function (s) {
        s.value = String(state.manualValues[parseInt(s.dataset.i, 10)] || 7);
        s.addEventListener('change', function () {
          state.manualValues[parseInt(s.dataset.i, 10)] = parseInt(s.value, 10);
        });
      });
    }
    if (state.method === 4) {
      if (state.codeInputValue) $('codeInput').value = state.codeInputValue;
      $('codeInput').addEventListener('input', function (e) { state.codeInputValue = e.target.value; });
    }
    if ($('clearCoinBtn')) {
      $('clearCoinBtn').addEventListener('click', function () {
        state.onlineValues = []; state.onlineCoins = [];
        renderMethodBody(); updateCastLabel();
      });
    }
  }

  function valueText(v) {
    return v === 6 ? '老阴 (6)' : v === 7 ? '少阳 (7)' : v === 8 ? '少阴 (8)' : '老阳 (9)';
  }
  function updateCastLabel() {
    const btn = $('castBtn');
    if (state.method === 1) {
      btn.textContent = state.onlineValues.length >= 6 ? '开始起卦' : ('摇第 ' + (state.onlineValues.length + 1) + ' 爻');
    } else {
      btn.textContent = '开始起卦';
    }
  }

  function validateAndSync() {
    state.name = $('nameInput').value.trim();
    state.question = $('questionInput').value.trim();
    state.time = inputToTime($('timeInput').value) || nowInputValue().replace('T', ' ');
    if (!state.flags.chartOnly) {
      if (!state.question) return '请填写占卜问题（必填）';
      if (!state.name) return '请填写卦主姓名（必填）';
      if (!/^[\u4e00-\u9fa5]{2,5}$/.test(state.name)) return '卦主姓名须为 2–5 个汉字（完整姓名）';
    }
    return '';
  }

  function chartPayload() {
    state.name = $('nameInput') ? ($('nameInput').value || state.name || '').trim() : (state.name || '');
    state.question = $('questionInput') ? ($('questionInput').value || state.question || '').trim() : (state.question || '');
    state.time = state.time || (($('timeInput') && $('timeInput').value) ? inputToTime($('timeInput').value) : nowInputValue().replace('T', ' '));
    return {
      time: state.time,
      values: state.values.join(','),
      yongPos: String(state.yongPos || 0),
      name: state.name || '',
      gender: state.gender || '',
      question: state.question || '',
      comment: state.comment || '',
      riYueHai: state.flags.riYueHai ? '1' : '0',
      fuFanYin: state.flags.fuFanYin ? '1' : '0',
      tombMonth: state.flags.tombMonth ? '1' : '0',
      sanHe: state.flags.sanHe ? '1' : '0'
    };
  }

  async function requestChart(recordHistory) {
    const data = await postJson('/api/chart', chartPayload());
    if (!data.ok) { toast(data.error || '排盘失败'); return false; }
    state.chart = data;
    if (recordHistory) {
      state.comment = '';
      const ci = $('commentInput');
      if (ci) ci.value = '';
      saveHistoryEntry();
    } else {
      updateCurrentHistory();
    }
    renderChart();
    showChartView();
    return true;
  }

  async function submitCast(values, yongPos) {
    state.values = values;
    state.yongPos = yongPos || 0;
    const err = validateAndSync();
    if (err) {
      $('entryError').textContent = err;
      showEntryView();
      return;
    }
    $('entryError').textContent = '';
    state.onlineValues = [];
    state.onlineCoins = [];
    const ok = await requestChart(true);
    if (!ok) { showEntryView(); }
  }

  async function handleCast() {
    $('entryError').textContent = '';
    state.name = $('nameInput').value.trim();
    state.question = $('questionInput').value.trim();
    state.gender = state.gender;
    if ($('timeInput').value) state.time = inputToTime($('timeInput').value);
    const err = validateAndSync();
    if (err) { $('entryError').textContent = err; return; }

    if (state.method === 0) {
      const vals = [];
      for (let i = 0; i < 6; i++) {
        let heads = 0;
        for (let k = 0; k < 3; k++) if (Math.random() < 0.5) heads++;
        vals.push(6 + heads);
      }
      state.manualValues = vals.slice();
      await submitCast(vals, 0);
    } else if (state.method === 1) {
      if (state.onlineValues.length >= 6) { state.onlineValues = []; state.onlineCoins = []; }
      let heads = 0;
      const coins = [];
      for (let k = 0; k < 3; k++) { const f = Math.random() < 0.5; coins.push(f); if (f) heads++; }
      const v = 6 + heads;
      state.onlineCoins.push(coins);
      state.onlineValues.push(v);
      if (state.onlineValues.length >= 6) {
        const vals = state.onlineValues.slice();
        state.onlineValues = []; state.onlineCoins = [];
        await submitCast(vals, 0);
        renderMethodBody(); updateCastLabel();
      } else {
        renderMethodBody(); updateCastLabel();
        $('entryError').textContent = '第 ' + state.onlineValues.length + ' 爻：' + valueText(v) + '，继续摇下一爻。';
      }
    } else if (state.method === 2) {
      const benSel = $('benSel'), bianSel = $('bianSel');
      const benVal = benSel ? benSel.value : '__none__';
      if (!benVal || benVal === '__none__') { $('entryError').textContent = '请先选择本卦'; return; }
      const benBits = parseInt(benVal, 10);
      const bv = bianSel ? bianSel.value : '-1';
      const bianBits = (bv === '__none__' || !bv) ? -1 : parseInt(bv, 10);
      const target = bianBits >= 0 ? bianBits : benBits;
      const vals = [];
      for (let i = 0; i < 6; i++) {
        const b1 = ((benBits >> i) & 1) === 1;
        const b2 = ((target >> i) & 1) === 1;
        if (b1 !== b2) vals.push(b1 ? 9 : 6); else vals.push(b1 ? 7 : 8);
      }
      await submitCast(vals, 0);
    } else if (state.method === 3) {
      const sels = document.querySelectorAll('.manualSel');
      const vals = [];
      sels.forEach(function (s) { vals.push(parseInt(s.value, 10)); });
      if (vals.length !== 6) { $('entryError').textContent = '请选择六爻'; return; }
      await submitCast(vals, 0);
    } else if (state.method === 4) {
      const code = ($('codeInput') && $('codeInput').value || '').trim();
      if (!code) { $('entryError').textContent = '请输入卦象编码'; return; }
      const r = await postJson('/api/resolve-code', { code: code });
      if (!r.ok) { $('entryError').textContent = r.error || '编码不正确'; return; }
      await submitCast(r.values, r.yongPos || 0);
    }
  }

  // ------------------------------------------------------------ 盘面渲染
  function noteClass(k) { return 'noteItem k' + k; }
  function pillLabel(n) {
    return ['初爻', '二爻', '三爻', '四爻', '五爻', '上爻'][n - 1];
  }
  function yaoHtml(yang, moving, cls) {
    return '<span class="yaoWrap ' + (moving ? 'moving ' : '') + (cls || '') + '">'
      + '<span class="yaoLine ' + (yang ? 'yang' : 'yin') + '"></span>'
      + (moving ? '<span class="yaoMark">' + (yang ? '○' : '×') + '</span>' : '')
      + '</span>';
  }
  function rowTags(r) {
    const f = state.flags;
    let tags = '';
    if (r.relTag) tags += '<span class="badge yong">' + esc(r.relTag) + '</span>';
    if (f.kong && r.kong) tags += '<span class="badge">空</span>';
    if (f.po && r.monthBroken) tags += '<span class="badge bad">月破</span>';
    if (f.day) {
      if (r.dayBroken) tags += '<span class="badge bad">日破</span>';
      else if (r.anDong) tags += '<span class="badge">暗动</span>';
      else if (r.dayClash) tags += '<span class="badge">日冲</span>';
    }
    if (f.tomb && (r.tombDay || (f.tombMonth && r.tombMonth))) tags += '<span class="badge">入墓</span>';
    if (f.shenSha && r.shenSha && r.shenSha.length) {
      r.shenSha.forEach(function (s) { tags += '<span class="badge">' + esc(s) + '</span>'; });
    }
    return tags;
  }
  function rowNotes(r) {
    if (!state.flags.notes) return '';
    let html = '';
    (r.line || []).forEach(function (n) {
      if (n.k === 4 && !state.flags.fu) return;
      html += '<span class="' + noteClass(n.k) + '">' + esc(n.t) + '</span>';
    });
    return html;
  }

  function renderChart() {
    const d = state.chart;
    if (!d) return;
    const f = state.flags;
    const titleParts = [];
    titleParts.push('<span>' + esc(d.time) + ' ' + esc(d.weekday) + '</span>');
    if (state.name) titleParts.push('<span>卦主：' + esc(state.name) + (state.gender ? ' · ' + esc(state.gender) : '') + '</span>');
    if (state.question) titleParts.push('<span>占问：' + esc(state.question) + '</span>');
    $('chartTitleBar').innerHTML = titleParts.join('');

    let html = '';
    html += '<div class="chartCard">';
    html += '<div class="chartMeta"><span>编码：<b>' + esc(d.code4 + (d.yongCode || '')) + '</b></span>'
      + '<span>旬空：<b>' + esc(d.xunKong) + '</b></span>'
      + '<span>动爻：<b>' + esc(d.movingText) + '</b></span>'
      + '<span>分页/共 6 爻</span></div>';

    html += '<div class="pillars">';
    const ps = [['年柱', d.pillars.year, ''], ['月柱', d.pillars.month, 'month'], ['日柱', d.pillars.day, 'day'], ['时柱', d.pillars.hour, '']];
    ps.forEach(function (p) {
      html += '<div class="pillarCard ' + p[2] + '"><div class="pillarLabel">' + p[0]
        + (p[2] === 'month' ? ' · 月建' : p[2] === 'day' ? ' · 日辰' : '') + '</div>'
        + '<div class="pillarText">' + esc(p[1].text) + '<span class="pillarEl">' + esc(p[1].el) + '</span></div></div>';
    });
    html += '<div class="xunKongCard"><div class="pillarLabel">旬空</div><div class="pillarText" style="font-size:22px">'
      + esc(d.xunKong) + '</div></div></div>';

    html += '<div class="hexHead"><div class="hexBlock"><span class="hexChip ben">本卦</span>'
      + '<div class="hexName">' + esc(d.ben.name) + '</div>'
      + '<div class="hexMeta">' + esc(d.ben.palace) + '宫 · ' + esc(d.ben.el) + ' · ' + esc(d.ben.seq) + '卦 · 世'
      + pillLabel(d.ben.shi) + ' · 应' + pillLabel(d.ben.ying) + '</div></div>';
    if (d.hasMoving) {
      html += '<div class="hexArrow">→</div><div class="hexBlock"><span class="hexChip bian">变卦</span>'
        + '<div class="hexName">' + esc(d.bian.name) + '</div>'
        + '<div class="hexMeta">之卦 · ' + esc(d.bian.palace) + '宫 · ' + esc(d.bian.el) + ' · 六亲仍以本宫论</div></div>';
    }
    html += '</div>';

    html += '<div class="summaryLine"><span>卦体：<b>' + esc(d.guaTi || '—') + '</b></span>'
      + '<span>世应：<b>' + esc(d.shiYing || '—') + '</b></span>'
      + '<span>用神：<b>' + esc(d.yongText || '未定') + '</b></span></div>';
    html += '</div>';

    html += '<div class="chartCard">';
    html += '<div class="tableWrap"><table class="chartTable"><thead><tr>'
      + '<th>六神</th>' + (f.fu ? '<th>伏神</th>' : '') + '<th>六亲</th><th>纳甲</th><th>爻象</th><th>显示</th><th>世应</th><th>变卦</th><th>变爻</th>'
      + '</tr></thead><tbody>';
    const rows = d.rows.slice().sort(function (a, b) { return b.pos - a.pos; });
    rows.forEach(function (r) {
      const isYong = state.yongPos === r.pos;
      let cls = '';
      if (isYong) cls += 'yongRow ';
      html += '<tr data-pos="' + r.pos + '" class="' + cls + '">';
      html += '<td class="shenCell">' + esc(r.shen) + '</td>';
      if (f.fu) {
        let fuHtml = '';
        (r.fu || []).forEach(function (fu) {
          fuHtml += '<div class="badge">伏' + esc(fu.rel) + ' ' + esc(fu.naJia) + esc(fu.el) + '</div>';
        });
        html += '<td>' + fuHtml + '</td>';
      }
      html += '<td class="relCell" style="color:var(--cinnabar)">' + esc(r.rel) + '</td>';
      html += '<td class="naJiaCell">' + esc(r.naJia) + '<span class="muted">' + esc(r.el) + '</span></td>';
      html += '<td>' + yaoHtml(r.yang, r.moving) + '</td>';
      html += '<td class="notesCell">' + rowTags(r) + '<div>' + rowNotes(r) + '</div></td>';
      html += '<td>' + (r.pos === d.ben.shi ? '<span class="badge shi">世</span>' : '')
        + (r.pos === d.ben.ying ? '<span class="badge ying">应</span>' : '') + '</td>';
      html += '<td>' + (r.moving ? '<span class="relCell" style="color:var(--gold)">' + esc(r.bRel) + '</span> '
        + '<span class="naJiaCell">' + esc(r.bNaJia) + '<span class="muted">' + esc(r.bEl) + '</span></span>' : '') + '</td>';
      html += '<td>' + (r.moving ? '<span class="yaoWrap bianYao"><span class="yaoLine ' + (r.bYang ? 'yang' : 'yin') + '"></span></span> <span class="badge">变</span>' : '') + '</td>';
      html += '</tr>';
    });
    html += '</tbody></table></div>';
    if (f.notes && d.chartNotes && d.chartNotes.length) {
      html += '<div class="notesList"><b>卦级提示</b><br>';
      d.chartNotes.forEach(function (n) { html += '· ' + esc(n) + '<br>'; });
      html += '</div>';
    }
    if (!f.notes) {
      html += '<div class="notesList">断卦注解已关闭（可在设置开启）</div>';
    }
    html += '</div>';

    $('chartContent').innerHTML = html;
    $('commentInput').value = state.comment || '';
    $('commentTip').textContent = '';
  }

  function findRow(pos) {
    if (!state.chart) return null;
    return state.chart.rows.find(function (r) { return r.pos === pos; });
  }

  function showDetail(pos) {
    const r = findRow(pos);
    if (!r) return;
    const d = state.chart;
    let lines = (r.detail || []).slice();
    if (state.flags.shenSha && r.shenSha && r.shenSha.length) {
      lines.push('神煞：' + r.shenSha.join('、'));
    }
    const isYong = state.yongPos === pos;
    let html = '<div class="detailHead">' + esc(d.ben.name) + ' · ' + esc(r.shen) + ' · ' + esc(r.rel)
      + ' · ' + esc(r.naJia) + esc(r.el) + ' · ' + (r.yang ? '阳' : '阴') + (r.moving ? ' · 动' : ' · 静') + '</div>';
    html += '<ul class="detailList">';
    lines.forEach(function (line) { html += '<li>' + esc(line) + '</li>'; });
    html += '</ul>';
    html += '<div class="detailActions">'
      + (isYong ? '<button id="unsetYongBtn" class="ghost">取消用神</button>'
        : '<button id="setYongBtn" class="primary">设为用神</button>')
      + '<button id="detailCloseBtn" class="ghost">关闭</button></div>';
    openModal('第 ' + pillLabel(pos) + ' 详解', html);
    const closeBtn = $('detailCloseBtn');
    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    const setBtn = $('setYongBtn');
    if (setBtn) setBtn.addEventListener('click', function () { setYong(pos); });
    const unsetBtn = $('unsetYongBtn');
    if (unsetBtn) unsetBtn.addEventListener('click', function () { setYong(0); });
  }

  async function setYong(pos) {
    state.yongPos = pos;
    closeModal();
    const ok = await requestChart(false);
    if (ok) {
      renderChart();
      toast(pos ? ('已定用神：' + pillLabel(pos)) : '已取消用神');
    }
  }

  // ------------------------------------------------------------ 设置
  const SETTINGS = [
    ['fu', '显示伏神'], ['kong', '标注旬空'], ['po', '标注月破'], ['day', '标注日冲'],
    ['tomb', '标注入墓'], ['notes', '断卦注解'], ['tombMonth', '月墓成立'],
    ['shenSha', '显示神煞'], ['riYueHai', '日月害'], ['fuFanYin', '伏反吟（卦变）'],
    ['sanHe', '三合局'], ['chartOnly', '仅排盘（不强制姓名 / 问题）']
  ];
  function openSettings() {
    let html = '';
    SETTINGS.forEach(function (s) {
      const key = s[0], label = s[1];
      html += '<label class="settingRow"><span>' + label + '</span><input type="checkbox" data-flag="' + key + '"'
        + (state.flags[key] ? ' checked' : '') + '></label>';
    });
    html += '<div class="fileHint">提示：仅排盘不影响已起的盘；「日月害 / 伏反吟 / 月墓成立 / 三合局」会重新计算详解与卦级提示。</div>';
    openModal('设置', html);
    $('modalBody').querySelectorAll('input[data-flag]').forEach(function (cb) {
      cb.addEventListener('change', async function () {
        state.flags[cb.dataset.flag] = cb.checked;
        updateEntryPlaceholders();
        if (state.chart) {
          await requestChart(false);
        }
      });
    });
  }

  // ------------------------------------------------------------ 历史
  function renderHistoryModal() {
    let html = '';
    if (!state.history.length) {
      html = '<div class="empty">暂无本地历史记录 · 起卦后会自动保存在浏览器里</div>';
    } else {
      state.history.forEach(function (h, idx) {
        const nm = (h.name || '某某') + (h.gender || '') + ' 问 ' + (h.question || '未知');
        html += '<div class="historyItem" data-idx="' + idx + '">'
          + '<div><div class="historyName">' + esc(nm) + '</div>'
          + '<div class="historyMeta">' + esc(h.time) + '　' + esc(h.gua || '')
          + (h.bian && h.bian !== h.gua ? ' → ' + esc(h.bian) : '') + '　动：' + esc(h.moving || '无') + '</div></div>'
          + '<button class="historyDel" data-del="' + idx + '">删除</button></div>';
      });
      html += '<div class="fileHint" style="margin-top:12px">点击某条记录可重新载入排盘；数据仅保存在本浏览器（localStorage）。</div>';
    }
    openModal('历史记录（本地）', html);
    $('modalBody').querySelectorAll('.historyItem').forEach(function (el) {
      el.addEventListener('click', function (e) {
        if (e.target.closest('.historyDel')) return;
        const idx = parseInt(el.dataset.idx, 10);
        loadHistoryEntry(state.history[idx]);
      });
    });
    $('modalBody').querySelectorAll('.historyDel').forEach(function (btn) {
      btn.addEventListener('click', function (e) {
        e.stopPropagation();
        const idx = parseInt(btn.dataset.del, 10);
        state.history.splice(idx, 1);
        persistHistory();
        renderHistoryModal();
      });
    });
  }
  function openHistory() { renderHistoryModal(); }
  async function loadHistoryEntry(h) {
    if (!h) return;
    state.values = String(h.values || '').split(',').map(function (x) { return parseInt(x.trim(), 10); });
    state.yongPos = h.yongPos || 0;
    state.name = h.name || '';
    state.gender = h.gender || '男';
    state.question = h.question || '';
    state.comment = h.comment || '';
    state.time = h.time || '';
    state.currentHistoryId = h.id || null;
    $('timeInput').value = timeToInput(state.time);
    $('nameInput').value = state.name;
    $('questionInput').value = state.question;
    $('genderSeg').querySelectorAll('.segBtn').forEach(function (b) {
      b.classList.toggle('active', b.dataset.g === state.gender);
    });
    closeModal();
    const ok = await requestChart(false);
    if (ok) { renderChart(); toast('已载入历史记录'); }
  }

  // ------------------------------------------------------------ 导出 / 导入 / AI
  function downloadText(filename, content) {
    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(function () { URL.revokeObjectURL(a.href); }, 2000);
  }
  function b64ToBlob(b64, mime) {
    const bin = atob(b64);
    const arr = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
    return new Blob([arr], { type: mime });
  }
  function downloadBlob(filename, blob) {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(function () { URL.revokeObjectURL(a.href); }, 2000);
  }
  function openExport() {
    const html = '<div class="exportBtns">'
      + '<button id="expMd" class="ghost">导出 Markdown (.md)</button>'
      + '<button id="expHtml" class="ghost">导出 HTML (.html)</button>'
      + '<button id="expTxt" class="ghost">导出纯文本 (.txt)</button>'
      + '<button id="expCode" class="ghost">导出编码 (.txt)</button>'
      + '<button id="expXlsx" class="ghost">导出简道云表格 (.xlsx)</button>'
      + '<button id="aiPrompt" class="primary">复制 AI 提示词</button>'
      + '<button id="aiJson" class="ghost">下载 AI JSON (.json)</button>'
      + '<button id="impFile" class="ghost">导入文件…</button>'
      + '</div>'
      + '<div class="fileHint">支持导出：Markdown / HTML / 文本 / 编码 / 简道云 xlsx（导出本地历史）。<br>'
      + '支持导入：本应用导出的 .md / .txt / .html（记录块或编码行）与 .xlsx（简道云表格）。<br>'
      + '分享卡 PNG、训练 JSONL、多页打印等将在下一阶段补齐。</div>';
    openModal('导出 / AI', html);
    function requireChart() {
      if (!state.chart) { toast('请先起卦'); return false; }
      return true;
    }
    async function doExport(format) {
      if (!requireChart()) return;
      const r = await postJson('/api/export', Object.assign(chartPayload(), { format: format }));
      if (!r.ok) { toast(r.error || '导出失败'); return; }
      downloadText(r.filename, r.content);
      toast('已导出 ' + r.filename);
    }
    $('expMd').addEventListener('click', function () { doExport('md'); });
    $('expHtml').addEventListener('click', function () { doExport('html'); });
    $('expTxt').addEventListener('click', function () { doExport('txt'); });
    $('expCode').addEventListener('click', function () { doExport('code'); });
    $('expXlsx').addEventListener('click', async function () {
      if (!state.history.length) { toast('本地历史为空，起卦后会自动记录'); return; }
      const rows = state.history.map(function (h) {
        return [h.time, h.values, h.yongPos || 0, h.name || '', h.gender || '', h.question || '', h.comment || '',
          h.daiZhan ? '1' : '0', h.guaShi || '', h.category || '', h.fee || '', h.contact || '', h.extra || '',
          h.verified || '未知'].map(function (x) { return String(x).replace(/[\t\r\n]/g, ' '); }).join('\t');
      }).join('\n');
      const r = await postJson('/api/xlsx-export', { rows: rows });
      if (!r.ok) { toast(r.error || '导出失败'); return; }
      downloadBlob(r.filename, b64ToBlob(r.xlsx, 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'));
      toast('已导出 ' + r.filename);
    });
    $('aiPrompt').addEventListener('click', async function () {
      if (!requireChart()) return;
      const r = await postJson('/api/ai', chartPayload());
      if (!r.ok) { toast(r.error || '生成失败'); return; }
      try {
        await navigator.clipboard.writeText(r.prompt);
        toast('AI 提示词已复制到剪贴板');
      } catch (e) {
        openModal('AI 提示词（请手动复制）', '<textarea rows="18" style="width:100%">' + esc(r.prompt) + '</textarea>');
      }
    });
    $('aiJson').addEventListener('click', async function () {
      if (!requireChart()) return;
      const r = await postJson('/api/ai', chartPayload());
      if (!r.ok) { toast(r.error || '生成失败'); return; }
      downloadText(r.filename, r.json);
      toast('已下载 AI JSON');
    });
    $('impFile').addEventListener('click', function () {
      closeModal();
      $('fileInput').value = '';
      $('fileInput').click();
    });
  }

  function readFileAsBase64(file) {
    return new Promise(function (resolve, reject) {
      const fr = new FileReader();
      fr.onload = function () {
        const s = String(fr.result || '');
        resolve(s.substring(s.indexOf(',') + 1));
      };
      fr.onerror = reject;
      fr.readAsDataURL(file);
    });
  }
  async function handleImportFile(file) {
    if (!file) return;
    try {
      let payload = { name: file.name };
      if (/\.xlsx$/i.test(file.name)) {
        payload.xlsx = await readFileAsBase64(file);
      } else {
        payload.content = await file.text();
      }
      const r = await postJson('/api/import', payload);
      if (!r.ok) { toast(r.error || '导入失败'); return; }
      const entries = r.entries || [];
      let firstId = null;
      entries.forEach(function (en, i) {
        const id = addImportedToHistory(en);
        if (i === 0) firstId = id;
      });
      if (!entries.length) { toast('没有可导入的记录'); return; }
      const first = entries[0];
      state.values = first.values.slice();
      state.yongPos = first.yongPos || 0;
      state.name = first.name || '';
      state.gender = first.gender || '男';
      state.question = first.question || '';
      state.comment = first.comment || '';
      state.time = first.time || state.time;
      state.currentHistoryId = firstId;
      $('timeInput').value = timeToInput(state.time);
      $('nameInput').value = state.name;
      $('questionInput').value = state.question;
      $('genderSeg').querySelectorAll('.segBtn').forEach(function (b) {
        b.classList.toggle('active', b.dataset.g === state.gender);
      });
      await requestChart(false);
      toast(entries.length > 1 ? ('已导入 ' + entries.length + ' 条到本地历史，已载入第一条') : '已导入并载入');
    } catch (e) {
      toast('导入失败：' + (e.message || e));
    }
  }
  function addImportedToHistory(en) {
    const id = 'imp_' + Date.now() + '_' + Math.random().toString(36).slice(2, 7);
    state.history.unshift({
      id: id, time: en.time, values: en.values.join(','), yongPos: en.yongPos || 0,
      name: en.name || '', gender: en.gender || '', question: en.question || '', comment: en.comment || '',
      code: en.code || '', gua: '', bian: '', moving: '',
      daiZhan: !!en.daiZhan, category: en.category || '', guaShi: en.guaShi || '', fee: en.fee || '',
      contact: en.contact || '', extra: en.extra || '', verified: en.verified || '未知'
    });
    if (state.history.length > 200) state.history.length = 200;
    persistHistory();
    return id;
  }

  // ------------------------------------------------------------ 事件绑定
  $('btnEntry').addEventListener('click', showEntryView);
  $('backEntryBtn').addEventListener('click', showEntryView);
  $('btnSettings').addEventListener('click', openSettings);
  $('btnHistory').addEventListener('click', openHistory);
  $('btnExport').addEventListener('click', function () { if (!state.chart) { toast('请先起卦'); return; } openExport(); });
  $('btnImport').addEventListener('click', function () { $('fileInput').value = ''; $('fileInput').click(); });
  $('fileInput').addEventListener('change', function (e) { handleImportFile(e.target.files[0]); });

  $('castBtn').addEventListener('click', handleCast);
  $('timeNowBtn').addEventListener('click', function () { $('timeInput').value = nowInputValue(); state.time = inputToTime($('timeInput').value); });
  $('timeInput').addEventListener('change', function () { state.time = inputToTime(this.value); });
  $('nameInput').addEventListener('input', function () { state.name = this.value.trim(); });
  $('questionInput').addEventListener('input', function () { state.question = this.value.trim(); });
  $('genderSeg').querySelectorAll('.segBtn').forEach(function (b) {
    b.addEventListener('click', function () {
      state.gender = b.dataset.g;
      $('genderSeg').querySelectorAll('.segBtn').forEach(function (x) { x.classList.toggle('active', x === b); });
    });
  });
  $('saveCommentBtn').addEventListener('click', function () {
    state.comment = $('commentInput').value.trim();
    updateCurrentHistory();
    $('commentTip').textContent = '已保存解评（本地）';
    toast('解评已保存');
  });
  $('chartContent').addEventListener('click', function (e) {
    const tr = e.target.closest('tr[data-pos]');
    if (tr) showDetail(parseInt(tr.dataset.pos, 10));
  });

  // ------------------------------------------------------------ 初始化
  async function init() {
    loadHistory();
    $('timeInput').value = nowInputValue();
    state.time = inputToTime($('timeInput').value);
    updateEntryPlaceholders();
    renderTabs();
    renderMethodBody();
    updateCastLabel();
    try {
      const res = await fetch('/api/hexagrams');
      const data = await res.json();
      if (data.ok) {
        state.hexagrams = data.items || [];
        if (state.method === 2) renderMethodBody();
      }
    } catch (e) { }
  }
  init();
})();
