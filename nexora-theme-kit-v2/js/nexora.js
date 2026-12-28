/*! Nexora Theme Kit v2 - nexora.js (tanpa dependensi)
 *  Muat berurutan: nexora.registry.js -> nexora.js -> (opsional) nexora.lottie-pack.js + nexora.motion.js
 *  Pemakaian:  NX.run('/theme kosmik /tab 3d /loader ig ring')  atau  NX.run('/galaxy-night')
 */
(function (root) {
  'use strict';
  var REG = root.NX_REGISTRY;
  if (!REG) throw new Error('Muat js/nexora.registry.js sebelum nexora.js');

  var LS_KEY = 'nexora.v2.state';
  var DEFAULTS = {
    theme: 'liquid', mode: 'system', surface: 'glass', tab: 'glass-float', corner: 'round', bg: 'auto',
    loader: 'google-dots', lottie: 'heart-pop', motion: 'premium', target: 'css-first', density: 'comfortable',
    font: 'system', accent: null, radius: null, alpha: 0.62, alphaUser: false, grid: 3, labels: true,
    dim: 0.25, blur: 0, animbg: true, photo: null,
    glass: null, bgBright: 100, bgSpeed: 100, textSize: null, engine: 'css'
  };
  var GLASS_LEVELS = { off: 1, subtle: 0.92, deep: 0.84 };
  var TEXT_SIZES = { small: '14px', medium: '16px', large: '18px' };
  var LIST_KEYS = ['theme', 'mode', 'surface', 'tab', 'corner', 'bg', 'loader', 'lottie', 'motion', 'target', 'density', 'font'];
  var NOISE = ['pake', 'pakai', 'gaya', 'style', 'ke', 'jadi', 'ganti', 'set', 'use', 'apply', 'ubah', 'tipe', 'type', 'dengan', 'yang', 'bottom', 'untuk', 'the', 'a'];
  var MODE_WORDS = { dark: 'dark', gelap: 'dark', malam: 'dark', light: 'light', terang: 'light', siang: 'light', system: 'system', sistem: 'system' };

  /* ---------------------------------------------------------- util teks */
  function norm(s) {
    return String(s == null ? '' : s).normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
  }
  function toks(s) { var n = norm(s); return n ? n.split(' ') : []; }
  function squash(s) { return norm(s).replace(/ /g, ''); }
  function clamp(v, a, b) { return Math.max(a, Math.min(b, v)); }
  function clone(o) { return JSON.parse(JSON.stringify(o)); }

  function itemsOf(domain) {
    if (domain === 'theme') return REG.themes.map(function (t) { return { id: t.id, label: t.name, aliases: t.aliases || [], desc: t.desc }; });
    return REG[domain] || [];
  }
  function findItem(domain, id) {
    var L = itemsOf(domain);
    for (var i = 0; i < L.length; i++) if (L[i].id === id) return L[i];
    return null;
  }
  function labelOf(domain, id) { var it = findItem(domain, id); return it ? it.label : id; }
  function themeById(id) { for (var i = 0; i < REG.themes.length; i++) if (REG.themes[i].id === id) return REG.themes[i]; return null; }

  /* ---------------------------------------------------------- pencocokan item */
  var cache = {};
  function indexOf(domain) {
    if (cache[domain]) return cache[domain];
    cache[domain] = itemsOf(domain).map(function (it) {
      var set = {}, keys = [];
      [it.id, it.label].concat(it.aliases || []).forEach(function (a) {
        keys.push(squash(a));
        toks(a).forEach(function (t) { set[t] = 1; });
      });
      return { it: it, set: set, keys: keys };
    });
    return cache[domain];
  }
  function score(entry, q) {
    var qs = q.join('');
    if (entry.keys.indexOf(qs) >= 0) return 100;
    if (q.every(function (t) { return entry.set[t]; })) return 70 + Math.min(20, q.length * 5);
    var names = Object.keys(entry.set);
    if (q.every(function (t) { return t.length >= 3 && names.some(function (k) { return k.indexOf(t) === 0; }); })) return 40;
    return 0;
  }
  /** return {item, score} | {ambiguous:[items]} | null */
  function resolve(domain, q) {
    if (!q.length) return null;
    var best = [], top = 0;
    indexOf(domain).forEach(function (e) {
      var s = score(e, q);
      if (s > top) { top = s; best = [e.it]; } else if (s === top && s > 0) best.push(e.it);
    });
    if (!top) return null;
    if (best.length > 1) return { ambiguous: best, score: top };
    return { item: best[0], score: top };
  }
  function cleanTokens(tk) { return tk.filter(function (t) { return NOISE.indexOf(t) < 0; }); }
  function domainOf(token) {
    var names = Object.keys(REG.domains);
    for (var i = 0; i < names.length; i++) {
      var d = names[i];
      if (d === token) return d;
      var al = REG.domains[d].aliases || [];
      for (var j = 0; j < al.length; j++) if (norm(al[j]) === token) return d;
    }
    return null;
  }
  function packBy(q) {
    var r = null, qs = q.join('');
    REG.packs.forEach(function (p) {
      if (r) return;
      var keys = [squash(p.id), squash(p.label)].concat((p.aliases || []).map(squash));
      if (keys.indexOf(qs) >= 0) r = p;
    });
    return r;
  }

  /* ---------------------------------------------------------- parser */
  function toHex(a) {
    if (!a) return null;
    var m = /^#?([0-9a-f]{3}|[0-9a-f]{6})$/i.exec(String(a).trim());
    if (m) {
      var h = m[1];
      if (h.length === 3) h = h.split('').map(function (c) { return c + c; }).join('');
      return '#' + h.toUpperCase();
    }
    var n = REG.namedColors[norm(a)];
    return n || null;
  }
  function num(a) { if (a == null) return NaN; return parseFloat(String(a).replace(',', '.')); }
  function bool(a) {
    var n = norm(a);
    if (['on', 'ya', 'yes', 'true', '1', 'nyala', 'aktif', 'tampil'].indexOf(n) >= 0) return true;
    if (['off', 'tidak', 'no', 'false', '0', 'mati', 'nonaktif', 'sembunyi'].indexOf(n) >= 0) return false;
    return null;
  }

  function valueCommandBy(token) {
    for (var i = 0; i < REG.valueCommands.length; i++) {
      var v = REG.valueCommands[i];
      if (v.name === token) return v;
      for (var j = 0; j < (v.aliases || []).length; j++) if (norm(v.aliases[j]) === token) return v;
    }
    return null;
  }

  function set(res, key, value) { res.actions.push({ type: 'set', key: key, value: value }); }
  function err(res, msg) { res.errors.push(msg); }

  function applyValue(name, args, res) {
    var a = args[0];
    switch (name) {
      case 'accent':
        if (a && ['off', 'reset', 'default', 'tema'].indexOf(norm(a)) >= 0) return set(res, 'accent', null);
        var hex = toHex(args.join(' ')) || toHex(a);
        if (!hex) return err(res, 'Warna tidak dikenali: "' + (a || '') + '". Contoh: /accent #ff4081 atau /accent ungu');
        return set(res, 'accent', hex);
      case 'radius':
        var r = num(a);
        if (isNaN(r)) return err(res, 'Radius butuh angka 0-48, contoh: /radius 28');
        return set(res, 'radius', Math.round(clamp(r, 0, 48)));
      case 'alpha':
        var al = num(a);
        if (isNaN(al)) return err(res, 'Alpha butuh angka, contoh: /alpha 0.4 atau /alpha 40%');
        if (/%\s*$/.test(String(a)) || al > 1) al = al / 100;
        return set(res, 'alpha', Math.round(clamp(al, 0.05, 0.96) * 100) / 100);
      case 'grid':
        var g = num(a);
        if (isNaN(g)) return err(res, 'Grid butuh angka 2-6, contoh: /grid 4');
        return set(res, 'grid', Math.round(clamp(g, 2, 6)));
      case 'labels':
        var b = bool(a);
        if (b === null) return err(res, 'Pakai on/off, contoh: /labels off');
        return set(res, 'labels', b);
      case 'animbg':
        var b2 = bool(a);
        if (b2 === null) return err(res, 'Pakai on/off, contoh: /animbg off');
        return set(res, 'animbg', b2);
      case 'dim':
        var d = num(a);
        if (isNaN(d)) return err(res, 'Dim butuh angka 0-0.9, contoh: /dim 0.35');
        if (d > 1) d = d / 100;
        return set(res, 'dim', Math.round(clamp(d, 0, 0.9) * 100) / 100);
      case 'speed':
        var sp = num(a);
        if (isNaN(sp)) return err(res, 'Speed butuh angka 30-200, contoh: /speed 100');
        return set(res, 'bgSpeed', Math.round(clamp(sp, 30, 200)));
      case 'brightness':
        var br = num(a);
        if (isNaN(br)) return err(res, 'Brightness butuh angka 20-200, contoh: /brightness 150');
        return set(res, 'bgBright', Math.round(clamp(br, 20, 200)));
      case 'textsize':
        var ts = { small: 'small', kecil: 'small', medium: 'medium', sedang: 'medium', large: 'large', besar: 'large', normal: null, default: null, reset: null }[norm(a)];
        if (ts === undefined) return err(res, 'Ukuran teks: small | medium | large (atau reset)');
        return set(res, 'textSize', ts);
      case 'engine':
        var en = { css: 'css', ringan: 'css', canvas: 'canvas', interaktif: 'canvas' }[norm(a)];
        if (!en) return err(res, 'Engine: css | canvas');
        return set(res, 'engine', en);
      case 'blur':
        var bl = num(a);
        if (isNaN(bl)) return err(res, 'Blur butuh angka 0-40, contoh: /blur 12');
        return set(res, 'blur', Math.round(clamp(bl, 0, 40)));
    }
  }

  function setDomain(domain, q, raw, res) {
    var key = domain;
    if (domain === 'bg') {
      var url = /(https?:\/\/\S+|data:image\/\S+)/i.exec(raw);
      if (url) { res.actions.push({ type: 'set', key: 'photoUrl', value: url[1] }); return true; }
    }
    var modeAct = null;
    if (domain === 'theme') {
      var rest = [];
      q.forEach(function (t) { if (MODE_WORDS[t]) modeAct = MODE_WORDS[t]; else rest.push(t); });
      q = rest;
      if (!q.length && modeAct) { set(res, 'mode', modeAct); return true; }
    }
    var r = resolve(domain, q);
    if (!r) return false;
    if (r.ambiguous) {
      err(res, 'Ambigu untuk ' + domain + ': ' + r.ambiguous.map(function (i) { return i.id; }).join(', ') + '. Tulis lebih spesifik.');
      return true;
    }
    set(res, key, r.item.id);
    if (modeAct) set(res, 'mode', modeAct);
    if (domain === 'bg' && r.item.id === 'photo') res.actions.push({ type: 'ui', name: 'pickPhoto', onlyIfMissing: true });
    return true;
  }

  function applyPack(p, res) {
    Object.keys(p.settings).forEach(function (k) {
      var v = p.settings[k];
      if (k === 'alpha' || k === 'bgBright' || k === 'bgSpeed') set(res, k, parseFloat(v));
      else set(res, k, v);
    });
    if (p.settings.bg === 'photo') res.actions.push({ type: 'ui', name: 'pickPhoto', onlyIfMissing: true });
    res.actions.push({ type: 'say', text: 'Paket "' + p.label + '" diterapkan.' });
  }

  function listText(domainTokens) {
    var d = domainTokens.length ? (domainOf(domainTokens[0]) || (REG[domainTokens[0]] ? domainTokens[0] : null)) : null;
    var out = [];
    function line(domain) {
      var L = itemsOf(domain);
      out.push('/' + domain + ' (' + L.length + '): ' + L.map(function (i) { return i.id; }).join(', '));
    }
    if (d) { line(d); return out.join('\n'); }
    if (domainTokens.length && norm(domainTokens[0]) === 'pack') {
      return 'Paket: ' + REG.packs.map(function (p) { return '/' + p.id; }).join('  ');
    }
    ['theme', 'surface', 'tab', 'corner', 'bg', 'loader', 'lottie', 'mode', 'motion', 'target', 'density', 'font'].forEach(line);
    out.push('Paket: ' + REG.packs.map(function (p) { return '/' + p.id; }).join('  '));
    return out.join('\n');
  }

  function helpText() {
    var L = ['Perintah Nexora (ketik di kolom perintah / minta AI menjalankan):'];
    L.push('/theme kosmik dark   /surface 3d   /tab material you   /corner pill   /bg galaxy   /loader ig ring   /lottie confetti');
    L.push('Bentuk bebas juga bisa: /material tab you  /3d tab  /kosmik  /galaxy-night  (beberapa perintah sekaligus: /theme cute /tab island)');
    REG.valueCommands.forEach(function (v) { L.push(v.example + '  - ' + v.desc); });
    REG.utilityCommands.forEach(function (u) { L.push(u.example + '  - ' + u.desc); });
    return L.join('\n');
  }

  function one(part, res) {
    var body = part.replace(/^\/+/, '').trim();
    var rawArgs = body.split(/\s+/).filter(Boolean);
    var tk = toks(body);
    if (!tk.length) { res.actions.push({ type: 'say', text: helpText() }); return; }
    var head = tk[0], rest = tk.slice(1);

    /* utilitas */
    if (['help', 'bantuan', 'tolong'].indexOf(head) >= 0) { res.actions.push({ type: 'say', text: helpText() }); return; }
    if (['list', 'daftar', 'ls'].indexOf(head) >= 0) { res.actions.push({ type: 'say', text: listText(rest) }); return; }
    if (head === 'reset') { res.actions.push({ type: 'reset' }); return; }
    if (['random', 'acak'].indexOf(head) >= 0) { res.actions.push({ type: 'random' }); return; }
    if (['export', 'ekspor'].indexOf(head) >= 0) { res.actions.push({ type: 'export', format: rest[0] || 'json' }); return; }
    if (['install', 'instal', 'pasang'].indexOf(head) >= 0) {
      var tr = resolve('target', cleanTokens(rest));
      if (!tr || tr.ambiguous) return err(res, 'Target instal: ' + REG.target.map(function (t) { return t.id; }).join(' | ') + '. Contoh: /install native');
      res.actions.push({ type: 'install', target: tr.item.id });
      return;
    }
    if (['pack', 'paket'].indexOf(head) >= 0) {
      var p = packBy(cleanTokens(rest));
      if (!p) return err(res, 'Paket tidak ketemu. /list pack');
      return applyPack(p, res);
    }
    /* nilai bebas */
    var vc = valueCommandBy(head);
    if (vc) return applyValue(vc.name, rawArgs.slice(1), res);

    /* domain di depan: /tab 3d */
    var d0 = domainOf(head), failed = null;
    if (d0) {
      var q0 = cleanTokens(rest);
      if (!q0.length) { res.actions.push({ type: 'say', text: listText([d0]) }); return; }
      if (setDomain(d0, q0, body, res)) return;
      failed = 'Tidak ketemu "' + rest.join(' ') + '" untuk ' + d0 + '. Coba /list ' + d0;
    }

    /* kata kunci domain di posisi mana pun: /material tab you */
    for (var i = 0; i < tk.length; i++) {
      var d = domainOf(tk[i]);
      if (!d) continue;
      var q = cleanTokens(tk.filter(function (_, idx) { return idx !== i; }));
      if (!q.length) continue;
      var probe = { actions: [], errors: [] };
      if (setDomain(d, q, body, probe) && !probe.errors.length) {
        res.actions = res.actions.concat(probe.actions);
        return;
      }
    }

    /* paket, lalu tema */
    var qa = cleanTokens(tk);
    var pk = packBy(qa);
    if (pk) return applyPack(pk, res);
    var th = { actions: [], errors: [] };
    if (setDomain('theme', qa, body, th) && !th.errors.length) { res.actions = res.actions.concat(th.actions); return; }

    /* pindai semua domain */
    var hits = [];
    Object.keys(REG.domains).forEach(function (dom) {
      if (dom === 'theme') return;
      var r = resolve(dom, qa);
      if (r && !r.ambiguous && r.score >= 70) hits.push({ dom: dom, item: r.item, score: r.score });
    });
    hits.sort(function (a, b) { return b.score - a.score; });
    if (hits.length === 1 || (hits.length && hits[0].score > hits[1].score)) { set(res, hits[0].dom, hits[0].item.id); return; }
    if (hits.length > 1) {
      return err(res, '"' + body + '" cocok di beberapa jenis: ' + hits.map(function (h) { return '/' + h.dom + ' ' + h.item.id; }).join(' , ') + '. Pilih salah satu.');
    }
    err(res, failed || ('Perintah tidak dikenali: /' + body + '. Ketik /help'));
  }

  function parse(input) {
    var raw = String(input == null ? '' : input).trim();
    var res = { ok: true, actions: [], errors: [] };
    if (!raw) { res.ok = false; res.errors.push('Perintah kosong. Ketik /help'); return res; }
    var parts = [];
    raw.split(/\n+/).forEach(function (line) {
      line = line.trim();
      if (line) line.split(/\s+(?=\/)/).forEach(function (p) { if (p.trim()) parts.push(p); });
    });
    parts.forEach(function (p) { one(p, res); });
    res.ok = res.errors.length === 0;
    return res;
  }

  /* ---------------------------------------------------------- state (murni) */
  function sanitize(s) {
    var o = Object.assign(clone(DEFAULTS), s || {});
    LIST_KEYS.forEach(function (k) { if (!findItem(k, o[k])) o[k] = DEFAULTS[k]; });
    if (o.glass && !findItem('glass', o.glass)) o.glass = null;
    if (o.textSize && !TEXT_SIZES[o.textSize]) o.textSize = null;
    if (o.engine !== 'canvas') o.engine = 'css';
    return o;
  }
  function pick(arr, rnd) { return arr[Math.floor(rnd() * arr.length)]; }

  function applyActions(state, actions, rnd) {
    rnd = rnd || Math.random;
    var s = sanitize(state), out = { state: s, messages: [], effects: [] };
    actions.forEach(function (a) {
      if (a.type === 'say') { out.messages.push(a.text); return; }
      if (a.type === 'ui' || a.type === 'export' || a.type === 'install') { out.effects.push(a); return; }
      if (a.type === 'reset') { out.state = s = clone(DEFAULTS); out.messages.push('Dikembalikan ke bawaan Nexora.'); return; }
      if (a.type === 'random') {
        var themes = REG.themes.filter(function (t) { return t.category !== 'transparent'; });
        s.theme = pick(themes, rnd).id;
        ['surface', 'tab', 'corner', 'loader'].forEach(function (k) { s[k] = pick(REG[k], rnd).id; });
        s.bg = pick(REG.bg.filter(function (b) { return b.id !== 'photo'; }), rnd).id;
        s.mode = pick(['light', 'dark'], rnd);
        s.alpha = DEFAULTS.alpha; s.alphaUser = false;
        out.messages.push('Acak: ' + labelOf('theme', s.theme) + ' / ' + labelOf('surface', s.surface) + ' / ' + labelOf('tab', s.tab));
        return;
      }
      if (a.type !== 'set') return;
      var k = a.key, v = a.value;
      if (LIST_KEYS.indexOf(k) >= 0) {
        if (!findItem(k, v)) { out.messages.push('Nilai tidak valid untuk ' + k + ': ' + v); return; }
        s[k] = v;
        if (k === 'theme') {
          var t = themeById(v);
          if (!s.alphaUser) s.alpha = t && t.suggestedAlpha ? t.suggestedAlpha : DEFAULTS.alpha;
        }
        out.messages.push(k + ' \u2192 ' + labelOf(k, v));
        return;
      }
      if (k === 'glass') {
        if (!findItem('glass', v)) { out.messages.push('Level kaca tidak valid: ' + v); return; }
        s.glass = v; s.alpha = GLASS_LEVELS[v]; s.alphaUser = true;
        out.messages.push('glass \u2192 ' + labelOf('glass', v) + ' (alpha ' + s.alpha + ')');
        return;
      }
      if (k === 'photoUrl') { s.photo = v; s.bg = 'photo'; out.messages.push('bg \u2192 foto dari URL'); return; }
      if (k === 'alpha') { s.alpha = v; s.alphaUser = true; out.messages.push('alpha \u2192 ' + v); return; }
      if (k in DEFAULTS) { s[k] = v; out.messages.push(k + ' \u2192 ' + (v === null ? 'bawaan tema' : v)); }
    });
    return out;
  }

  /* ---------------------------------------------------------- render ke DOM */
  var state = sanitize(null);
  var listeners = [];

  function isDarkNow(s) {
    if (s.mode === 'dark') return true;
    if (s.mode === 'light') return false;
    return !!(root.matchMedia && root.matchMedia('(prefers-color-scheme: dark)').matches);
  }
  function mixHex(a, b, t) {
    var A = [1, 3, 5].map(function (i) { return parseInt(a.substr(i, 2), 16); });
    var B = [1, 3, 5].map(function (i) { return parseInt(b.substr(i, 2), 16); });
    return A.map(function (v, i) { return Math.round(v * (1 - t) + B[i] * t); });
  }
  function lum(rgb) {
    var f = function (v) { v /= 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
    return 0.2126 * f(rgb[0]) + 0.7152 * f(rgb[1]) + 0.0722 * f(rgb[2]);
  }

  function ensureBg(doc) {
    doc = doc || root.document;
    if (!doc) return null;
    var bg = doc.querySelector('.nx-bg');
    if (!bg) { bg = doc.createElement('div'); bg.className = 'nx-bg'; bg.setAttribute('aria-hidden', 'true'); doc.body.insertBefore(bg, doc.body.firstChild); }
    while (bg.querySelectorAll(':scope > i').length < 18) bg.appendChild(doc.createElement('i'));
    return bg;
  }

  function st0(el, s) {
    var f = TEXT_SIZES[s.textSize];
    if (f) el.style.fontSize = f; else el.style.removeProperty('font-size');
    el.style.setProperty('--nx-bright', String(s.bgBright / 100));
    el.style.setProperty('--nx-bgspeed', String(s.bgSpeed / 100));
  }

  function render(s, el) {
    s = s || state;
    var doc = root.document;
    if (!doc) return;
    el = el || doc.documentElement;
    var at = function (k, v) { el.setAttribute(k, v); };
    at('data-nx-theme', s.theme); at('data-nx-mode', s.mode); at('data-nx-surface', s.surface); at('data-nx-tab', s.tab);
    at('data-nx-corner', s.corner); at('data-nx-bg', s.bg); at('data-nx-motion', s.motion); at('data-nx-density', s.density);
    at('data-nx-font', s.font); at('data-nx-engine', s.engine);
    if (s.glass) at('data-nx-glass', s.glass); else el.removeAttribute('data-nx-glass');
    st0(el, s); at('data-nx-labels', s.labels ? 'on' : 'off'); at('data-nx-animbg', s.animbg ? 'on' : 'off');
    var st = el.style;
    st.setProperty('--nx-alpha', String(s.alpha));
    st.setProperty('--nx-cols', String(s.grid));
    st.setProperty('--nx-dim', String(s.dim));
    st.setProperty('--nx-photo-blur', s.blur + 'px');
    if (s.radius == null) st.removeProperty('--nx-radius'); else st.setProperty('--nx-radius', s.radius + 'px');
    if (s.photo) st.setProperty('--nx-photo', 'url("' + s.photo.replace(/"/g, '%22') + '")'); else st.removeProperty('--nx-photo');
    if (s.accent) {
      var base = s.accent;
      var rgbv = isDarkNow(s) ? mixHex(base, '#FFFFFF', 0.28) : [1, 3, 5].map(function (i) { return parseInt(base.substr(i, 2), 16); });
      var hex = '#' + rgbv.map(function (v) { return ('0' + v.toString(16)).slice(-2); }).join('').toUpperCase();
      var onA = lum(rgbv) > 0.4 ? '#101018' : '#FFFFFF';
      st.setProperty('--nx-accent', hex); st.setProperty('--nx-accent-rgb', rgbv.join(','));
      st.setProperty('--nx-on-accent', onA);
    } else {
      ['--nx-accent', '--nx-accent-rgb', '--nx-on-accent'].forEach(function (p) { st.removeProperty(p); });
    }
    if (doc.body) { doc.body.classList.add('nx-root'); ensureBg(doc); }
    var meta = doc.querySelector('meta[name="theme-color"]');
    if (meta && root.getComputedStyle) meta.setAttribute('content', root.getComputedStyle(el).getPropertyValue('--nx-bg').trim() || '#000');
  }

  function save() {
    try {
      var copy = clone(state);
      root.localStorage.setItem(LS_KEY, JSON.stringify(copy));
    } catch (e) {
      try { var c2 = clone(state); c2.photo = null; root.localStorage.setItem(LS_KEY, JSON.stringify(c2)); } catch (e2) { /* penyimpanan penuh/dilarang */ }
    }
  }
  function load() {
    try {
      var raw = root.localStorage.getItem(LS_KEY);
      if (raw) state = sanitize(JSON.parse(raw));
    } catch (e) { /* abaikan */ }
    return state;
  }
  function emit(info) { listeners.forEach(function (fn) { try { fn(state, info); } catch (e) { /* listener error */ } }); }

  /* ---------------------------------------------------------- ekspor & instal */
  function kname(slug) { return slug === '3d' ? 'THREE_D' : slug.toUpperCase().replace(/-/g, '_'); }
  function exportState(format, s) {
    s = s || state;
    format = norm(format || 'json');
    if (format === 'css' || format === 'html') {
      var attrs = ['theme', 'mode', 'surface', 'tab', 'corner', 'bg', 'motion', 'density', 'font'].map(function (k) { return 'data-nx-' + k + '="' + s[k] + '"'; });
      if (s.glass) attrs.push('data-nx-glass="' + s.glass + '"');
      if (s.engine === 'canvas') attrs.push('data-nx-engine="canvas"');
      attrs.push('data-nx-labels="' + (s.labels ? 'on' : 'off') + '"', 'data-nx-animbg="' + (s.animbg ? 'on' : 'off') + '"');
      var css = ['--nx-alpha:' + s.alpha, '--nx-cols:' + s.grid];
      if (s.radius != null) css.push('--nx-radius:' + s.radius + 'px');
      if (s.accent) css.push('--nx-accent:' + s.accent);
      if (s.bg === 'photo') css.push('--nx-photo:url(foto.jpg)', '--nx-dim:' + s.dim, '--nx-photo-blur:' + s.blur + 'px');
      return '<html ' + attrs.join(' ') + '\n      style="' + css.join(';') + '">';
    }
    if (format === 'kotlin' || format === 'kt' || format === 'native') {
      var L = ['// Terapkan di aplikasi native (NxThemeStore):',
        '// tema: UiThemeId.' + kname(s.theme) + ' | surface: SurfaceStyle.' + kname(s.surface) + ' | tab: TabStyle.' + kname(s.tab),
        '// sudut: CornerStyle.' + kname(s.corner) + ' | latar: BgKind.' + kname(s.bg) + ' | loader: LoaderKind.' + kname(s.loader),
        '// (glass/aksen/radius/kecepatan lebih mudah lewat satu baris perintah:)',
        'store.run("' + commandLine(s) + '")'];
      return L.join('\n');
    }
    return JSON.stringify(s, function (k, v) { return k === 'photo' && v && v.length > 80 ? v.slice(0, 40) + '...(dipotong)' : v; }, 2);
  }
  function commandLine(s) {
    s = s || state;
    var parts = ['/theme ' + s.theme + ' ' + s.mode, '/surface ' + s.surface].concat(s.glass ? ['/glass ' + s.glass] : []).concat([ '/tab ' + s.tab, '/corner ' + s.corner,
      '/bg ' + s.bg, '/loader ' + s.loader, '/motion ' + s.motion, '/alpha ' + s.alpha, '/speed ' + s.bgSpeed, '/brightness ' + s.bgBright]);
    if (s.accent) parts.push('/accent ' + s.accent);
    if (s.radius != null) parts.push('/radius ' + s.radius);
    return parts.join(' ');
  }
  function installPlan(target) {
    var m = REG.manifest && REG.manifest[target];
    if (!m) return 'Manifest untuk target "' + target + '" tidak ada.';
    var L = ['Rencana instal: ' + m.title, m.summary, '', 'Salin berkas:'];
    m.files.forEach(function (f) { L.push('  - ' + f); });
    L.push('', 'Langkah:');
    m.steps.forEach(function (st, i) { L.push('  ' + (i + 1) + '. ' + st); });
    L.push('', 'Terapkan pilihan sekarang: ' + commandLine(state));
    return L.join('\n');
  }

  /* ---------------------------------------------------------- jalankan perintah */
  function run(input, opts) {
    opts = opts || {};
    var parsed = parse(input);
    var res = { ok: parsed.ok, lines: [], errors: parsed.errors.slice(), state: state, effects: [] };
    if (parsed.actions.length) {
      var out = applyActions(state, parsed.actions);
      state = out.state;
      res.lines = out.messages;
      res.effects = out.effects;
      out.effects.forEach(function (ef) {
        if (ef.type === 'export') res.lines.push(exportState(ef.format));
        if (ef.type === 'install') res.lines.push(installPlan(ef.target));
        if (ef.type === 'ui' && ef.name === 'pickPhoto' && (!ef.onlyIfMissing || !state.photo) && !opts.noUi) {
          if (root.document) pickPhoto(); else res.lines.push('(UI) pilih foto latar');
        }
      });
      render(state);
      if (!opts.noSave) save();
      emit({ command: input, result: res });
    }
    res.state = state;
    return res;
  }

  /* ---------------------------------------------------------- foto latar */
  function downscale(file, maxSide, cb) {
    var rd = new root.FileReader();
    rd.onerror = function () { cb(null, 'Gagal membaca file'); };
    rd.onload = function () {
      var img = new root.Image();
      img.onerror = function () { cb(null, 'Bukan gambar yang valid'); };
      img.onload = function () {
        var sc = Math.min(1, maxSide / Math.max(img.width, img.height));
        var c = root.document.createElement('canvas');
        c.width = Math.round(img.width * sc); c.height = Math.round(img.height * sc);
        c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
        cb(c.toDataURL('image/jpeg', 0.82));
      };
      img.src = rd.result;
    };
    rd.readAsDataURL(file);
  }
  function setPhotoFile(file, done) {
    if (!file || !/^image\//.test(file.type)) { if (done) done('File harus gambar'); return; }
    downscale(file, 1600, function (data, e) {
      if (e) { if (done) done(e); return; }
      state = sanitize(Object.assign({}, state, { photo: data, bg: 'photo' }));
      render(state); save(); emit({ command: 'photo' });
      if (done) done(null, data);
    });
  }
  function pickPhoto(done) {
    var doc = root.document;
    var inp = doc.createElement('input');
    inp.type = 'file'; inp.accept = 'image/*'; inp.style.display = 'none';
    inp.onchange = function () { setPhotoFile(inp.files && inp.files[0], done); doc.body.removeChild(inp); };
    doc.body.appendChild(inp);
    inp.click();
  }

  /* ---------------------------------------------------------- loader */
  function ticks() { var h = ''; for (var i = 0; i < 12; i++) h += '<i style="--i:' + i + '"></i>'; return h; }
  var LOADER_HTML = {
    'google-dots': '<i></i><i></i><i></i><i></i>',
    'google-spinner': '<svg viewBox="25 25 50 50" aria-hidden="true"><circle cx="50" cy="50" r="20"/></svg>',
    'ig-ring': '<i></i>',
    'fb-skeleton': '<i class="av"></i><span class="ls"><i class="ln"></i><i class="ln"></i></span>',
    'yt-bar': '<i></i>',
    'wa-typing': '<i></i><i></i><i></i>',
    'tg-arc': '<i></i>',
    'spotify-eq': '<i></i><i></i><i></i><i></i>',
    'tiktok-dots': '<i></i><i></i>',
    'ios-ticks': ticks(),
    'pulse-ring': '<i></i><i></i>',
    'orbit': '<i></i>',
    'galaxy-swirl': '<i></i><i></i>',
    'heartbeat': '<i></i>',
    'fruit-bounce': '<i></i><i></i><i></i>',
    'wave-dots': '<i></i><i></i><i></i><i></i><i></i>'
  };
  function loaderHTML(id) { return LOADER_HTML[id] || LOADER_HTML['google-dots']; }
  function mountLoader(el, id, label) {
    id = findItem('loader', id) ? id : state.loader;
    el.classList.add('nx-loader');
    el.setAttribute('data-loader', id);
    el.setAttribute('role', 'status');
    el.setAttribute('aria-label', label || 'Memuat');
    el.innerHTML = loaderHTML(id);
    return el;
  }

  /* ---------------------------------------------------------- tab */
  function bindTabs(nav, onChange) {
    var tabs = Array.prototype.slice.call(nav.querySelectorAll('.nx-tab'));
    nav.style.setProperty('--nx-n', String(tabs.length));
    function select(i) {
      tabs.forEach(function (t, k) { t.setAttribute('aria-selected', k === i ? 'true' : 'false'); t.tabIndex = k === i ? 0 : -1; });
      nav.style.setProperty('--nx-i', String(i));
      if (onChange) onChange(i, tabs[i]);
    }
    tabs.forEach(function (t, i) {
      t.addEventListener('click', function () { select(i); });
      t.addEventListener('keydown', function (e) {
        if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') {
          var n = (i + (e.key === 'ArrowRight' ? 1 : tabs.length - 1)) % tabs.length;
          select(n); tabs[n].focus();
        }
      });
    });
    var cur = tabs.findIndex(function (t) { return t.getAttribute('aria-selected') === 'true'; });
    select(cur < 0 ? 0 : cur);
    return { select: select };
  }

  /* ---------------------------------------------------------- konsol kecil */
  function mountConsole(host, opts) {
    opts = opts || {};
    var doc = root.document;
    host.innerHTML = '';
    var form = doc.createElement('form'); form.className = 'nx-console-form'; form.autocomplete = 'off';
    var inp = doc.createElement('input'); inp.type = 'text'; inp.placeholder = '/theme kosmik   /tab material you   /galaxy-night'; inp.setAttribute('aria-label', 'Perintah Nexora');
    var dl = doc.createElement('datalist'); dl.id = 'nx-cmd-list';
    var sug = ['/help', '/list', '/reset', '/random', '/export css', '/export kotlin', '/install native'];
    REG.packs.forEach(function (p) { sug.push('/' + p.id); });
    REG.themes.forEach(function (t) { sug.push('/theme ' + t.id); });
    ['surface', 'tab', 'corner', 'bg', 'loader', 'lottie'].forEach(function (k) { REG[k].forEach(function (i) { sug.push('/' + k + ' ' + i.id); }); });
    sug.forEach(function (v) { var o = doc.createElement('option'); o.value = v; dl.appendChild(o); });
    inp.setAttribute('list', 'nx-cmd-list');
    var log = doc.createElement('pre'); log.className = 'nx-console-log'; log.setAttribute('aria-live', 'polite');
    form.appendChild(inp); form.appendChild(dl); host.appendChild(form); host.appendChild(log);
    form.addEventListener('submit', function (e) {
      e.preventDefault();
      var v = inp.value.trim(); if (!v) return;
      var r = run(v.charAt(0) === '/' ? v : '/' + v);
      var lines = r.errors.map(function (x) { return '\u2717 ' + x; }).concat(r.lines.map(function (x) { return x.indexOf('\n') >= 0 ? x : '\u2713 ' + x; }));
      log.textContent = lines.join('\n') || '(tidak ada perubahan)';
      if (opts.onResult) opts.onResult(r);
      inp.select();
    });
    return { run: function (c) { inp.value = c; form.dispatchEvent(new root.Event('submit', { cancelable: true })); } };
  }

  /* ---------------------------------------------------------- API publik */
  var NX = {
    version: 2, registry: REG, defaults: DEFAULTS,
    parse: parse, applyActions: applyActions, run: run, render: render, load: load, save: save,
    get state() { return state; },
    set: function (partial) { state = sanitize(Object.assign({}, state, partial)); render(state); save(); emit({ command: 'set' }); return state; },
    reset: function () { return run('/reset'); },
    onChange: function (fn) { listeners.push(fn); },
    pickPhoto: pickPhoto, setPhotoFile: setPhotoFile,
    loaderHTML: loaderHTML, mountLoader: mountLoader,
    bg: { ensure: ensureBg }, tabs: { bind: bindTabs },
    mountConsole: mountConsole, exportState: exportState, commandLine: commandLine, installPlan: installPlan, helpText: helpText,
    init: function (initial) {
      load();
      if (initial) state = sanitize(Object.assign({}, state, initial));
      var go = function () { render(state); };
      if (root.document && root.document.readyState === 'loading') root.document.addEventListener('DOMContentLoaded', go); else go();
      if (root.matchMedia) {
        var mq = root.matchMedia('(prefers-color-scheme: dark)');
        var h = function () { if (state.mode === 'system' && state.accent) render(state); };
        if (mq.addEventListener) mq.addEventListener('change', h);
      }
      return state;
    },
    _internal: { norm: norm, resolve: resolve, sanitize: sanitize }
  };
  root.NX = NX;
  if (typeof module !== 'undefined' && module.exports) module.exports = NX;
})(typeof window !== 'undefined' ? window : globalThis);
