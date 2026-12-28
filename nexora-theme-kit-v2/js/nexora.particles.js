/*! Nexora v2 - nexora.particles.js (OPSIONAL)
 *  Latar canvas interaktif: sentuhan/kursor menolak partikel, kecerahan & kecepatan mengikuti /brightness dan /speed.
 *  Aktifkan dengan perintah: /engine canvas   (kembali ringan: /engine css)
 *  Jenis yang didukung: galaxy, waves, bubbles, orbs, petals, rain, snow, fireflies. Jenis lain tetap memakai CSS.
 *  Ditulis sendiri untuk kit ini; yang diambil dari Mori hanya daftar jenis latar dan karakter geraknya. */
(function (root) {
  'use strict';
  var NX = root.NX;
  if (!NX || !root.document) return;

  var SUPPORTED = { galaxy: 1, waves: 1, bubbles: 1, orbs: 1, petals: 1, rain: 1, snow: 1, fireflies: 1 };
  var canvas, ctx, raf = 0, w = 0, h = 0, dpr = 1, kind = null, items = [], ripples = [], tick = 0;
  var touch = { x: -9999, y: -9999, on: false };
  var cfg = { rgb: '40,36,30', acc: '79,107,237', bright: 1, speed: 1 };
  var rnd = Math.random;

  function effectiveKind(s) {
    var k = s.bg;
    if (k === 'auto') { var t = NX.registry.themes.filter(function (x) { return x.id === s.theme; })[0]; k = t ? t.motif : 'mesh'; }
    return SUPPORTED[k] ? k : null;
  }
  function reduced() { return root.matchMedia && root.matchMedia('(prefers-reduced-motion: reduce)').matches; }

  function readColors(s) {
    var cs = root.getComputedStyle(root.document.documentElement);
    cfg.rgb = (cs.getPropertyValue('--nx-text-rgb') || '40,36,30').trim();
    cfg.acc = (cs.getPropertyValue('--nx-accent-rgb') || '79,107,237').trim();
    cfg.bright = (s.bgBright || 100) / 100;
    cfg.speed = (s.bgSpeed || 100) / 100;
  }
  function rgba(rgb, a) { return 'rgba(' + rgb + ',' + Math.max(0, Math.min(1, a)).toFixed(3) + ')'; }

  function repel(p, r, f) {
    if (!touch.on) return;
    var dx = p.x - touch.x, dy = p.y - touch.y, d2 = dx * dx + dy * dy;
    if (d2 < r * r && d2 > 0.01) { var d = Math.sqrt(d2), k = (1 - d / r) * f; p.x += dx / d * k; p.y += dy / d * k; }
  }
  function wrap(p, m) {
    if (p.x < -m) p.x = w + m; if (p.x > w + m) p.x = -m;
    if (p.y < -m) p.y = h + m; if (p.y > h + m) p.y = -m;
  }

  /* ---------- pabrik partikel per jenis ---------- */
  var MAKE = {
    galaxy: function () { return { x: rnd() * w, y: rnd() * h, vx: (rnd() - 0.5) * 0.4, vy: (rnd() - 0.5) * 0.4, r: rnd() * 2 + 1, ph: rnd() * 6.28, sp: rnd() * 0.03 + 0.015 }; },
    bubbles: function (init) { return { x: rnd() * w, y: init ? rnd() * h : h + 30, r: rnd() * 14 + 6, vy: -(rnd() * 0.6 + 0.3), vx: 0, ph: rnd() * 6.28, a: rnd() * 0.3 + 0.25 }; },
    orbs: function () { return { x: rnd() * w, y: rnd() * h, r: rnd() * 90 + 70, vx: (rnd() - 0.5) * 0.35, vy: (rnd() - 0.5) * 0.35, a: rnd() * 0.12 + 0.08 }; },
    petals: function (init) { return { x: rnd() * w, y: init ? rnd() * h : -20, s: rnd() * 6 + 5, vy: rnd() * 0.7 + 0.4, ph: rnd() * 6.28, rot: rnd() * 6.28, vr: (rnd() - 0.5) * 0.04, a: rnd() * 0.3 + 0.35 }; },
    rain: function (init) { return { x: rnd() * w, y: init ? rnd() * h : -30, l: rnd() * 16 + 10, vy: rnd() * 6 + 8, a: rnd() * 0.25 + 0.2 }; },
    snow: function (init) { return { x: rnd() * w, y: init ? rnd() * h : -10, r: rnd() * 2.4 + 0.8, vy: rnd() * 0.6 + 0.25, ph: rnd() * 6.28, a: rnd() * 0.4 + 0.4 }; },
    fireflies: function () { return { x: rnd() * w, y: rnd() * h, ang: rnd() * 6.28, v: rnd() * 0.5 + 0.2, ph: rnd() * 6.28, sp: rnd() * 0.04 + 0.02, r: rnd() * 2 + 1.5 }; },
    waves: function () { return {}; }
  };

  function build() {
    items = []; ripples = [];
    var n = { galaxy: 70, bubbles: 22, orbs: 7, petals: 26, rain: 90, snow: 80, fireflies: 28, waves: 1 }[kind] || 30;
    n = Math.round(n * Math.min(1.4, Math.max(0.6, (w * h) / (390 * 800))));
    for (var i = 0; i < n; i++) items.push(MAKE[kind](true));
  }

  /* ---------- gambar per jenis ---------- */
  function step() {
    raf = root.requestAnimationFrame(step);
    var s = cfg.speed, b = cfg.bright, i, p;
    ctx.clearRect(0, 0, w, h);
    tick += s;
    if (kind === 'galaxy') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.x += p.vx * s; p.y += p.vy * s; p.ph += p.sp * s; repel(p, 90, 3); wrap(p, 20);
        for (var j = i + 1; j < items.length; j++) {
          var q = items[j], dx = p.x - q.x, dy = p.y - q.y, d = dx * dx + dy * dy;
          if (d < 12100) { ctx.strokeStyle = rgba(cfg.rgb, (1 - Math.sqrt(d) / 110) * 0.22 * b); ctx.lineWidth = 0.7; ctx.beginPath(); ctx.moveTo(p.x, p.y); ctx.lineTo(q.x, q.y); ctx.stroke(); }
        }
        var al = 0.45 + Math.sin(p.ph) * 0.25;
        ctx.fillStyle = rgba(cfg.rgb, al * 0.15 * b); ctx.beginPath(); ctx.arc(p.x, p.y, p.r * 2.5, 0, 6.283); ctx.fill();
        ctx.fillStyle = rgba(cfg.rgb, al * 0.9 * b); ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, 6.283); ctx.fill();
      }
    } else if (kind === 'waves') {
      for (var L = 0; L < 3; L++) {
        ctx.beginPath(); ctx.moveTo(0, h);
        for (var x = 0; x <= w; x += 8) ctx.lineTo(x, h * (0.72 + L * 0.07) + Math.sin(x * 0.012 + tick * 0.02 * (L % 2 ? -1 : 1) + L) * (14 + L * 6));
        ctx.lineTo(w, h); ctx.closePath();
        ctx.fillStyle = rgba(L === 2 ? cfg.acc : cfg.rgb, (0.07 + L * 0.03) * b); ctx.fill();
      }
    } else if (kind === 'orbs') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.x += p.vx * s; p.y += p.vy * s; repel(p, 140, 1.4);
        if (p.x < -p.r || p.x > w + p.r) p.vx *= -1; if (p.y < -p.r || p.y > h + p.r) p.vy *= -1;
        var g = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r);
        g.addColorStop(0, rgba(cfg.acc, p.a * b)); g.addColorStop(1, rgba(cfg.acc, 0));
        ctx.fillStyle = g; ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, 6.283); ctx.fill();
      }
    } else if (kind === 'bubbles') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.ph += 0.02 * s; p.y += p.vy * s; p.x += Math.sin(p.ph) * 0.35 * s; repel(p, 95, 2.8);
        if (p.y < -p.r * 2) items[i] = MAKE.bubbles(false);
        ctx.strokeStyle = rgba(cfg.rgb, p.a * 0.7 * b); ctx.lineWidth = 1.2; ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, 6.283); ctx.stroke();
        ctx.fillStyle = rgba(cfg.rgb, p.a * 0.45 * b); ctx.beginPath(); ctx.arc(p.x - p.r * 0.35, p.y - p.r * 0.35, p.r * 0.2, 0, 6.283); ctx.fill();
      }
    } else if (kind === 'petals') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.ph += 0.02 * s; p.rot += p.vr * s; p.y += p.vy * s; p.x += Math.sin(p.ph) * 0.8 * s; repel(p, 90, 2.4);
        if (p.y > h + 20) items[i] = MAKE.petals(false);
        ctx.save(); ctx.translate(p.x, p.y); ctx.rotate(p.rot);
        ctx.fillStyle = rgba(cfg.acc, p.a * b); ctx.beginPath(); ctx.ellipse(0, 0, p.s, p.s * 0.55, 0, 0, 6.283); ctx.fill(); ctx.restore();
      }
    } else if (kind === 'rain') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.y += p.vy * s; p.x -= p.vy * 0.1 * s;
        if (p.y > h) { ripples.push({ x: p.x, y: h - 4 - rnd() * 30, r: 1, a: 0.35 }); items[i] = MAKE.rain(false); }
        ctx.strokeStyle = rgba(cfg.rgb, p.a * b); ctx.lineWidth = 1.2; ctx.beginPath(); ctx.moveTo(p.x, p.y); ctx.lineTo(p.x + p.l * 0.1, p.y - p.l); ctx.stroke();
      }
      for (i = ripples.length - 1; i >= 0; i--) {
        var rp = ripples[i]; rp.r += 0.6 * s; rp.a -= 0.008 * s;
        if (rp.a <= 0) { ripples.splice(i, 1); continue; }
        ctx.strokeStyle = rgba(cfg.rgb, rp.a * b); ctx.lineWidth = 1; ctx.beginPath(); ctx.ellipse(rp.x, rp.y, rp.r * 2, rp.r * 0.7, 0, 0, 6.283); ctx.stroke();
      }
    } else if (kind === 'snow') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.ph += 0.015 * s; p.y += p.vy * s; p.x += Math.sin(p.ph) * 0.4 * s; repel(p, 80, 2);
        if (p.y > h + 10) items[i] = MAKE.snow(false);
        ctx.fillStyle = rgba(cfg.rgb, p.a * 0.8 * b); ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, 6.283); ctx.fill();
      }
    } else if (kind === 'fireflies') {
      for (i = 0; i < items.length; i++) {
        p = items[i]; p.ang += (rnd() - 0.5) * 0.25; p.ph += p.sp * s;
        p.x += Math.cos(p.ang) * p.v * s; p.y += Math.sin(p.ang) * p.v * s; repel(p, 100, 2.2); wrap(p, 20);
        var gl = (Math.sin(p.ph) + 1) / 2, gr = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r * 6);
        gr.addColorStop(0, 'rgba(236,247,140,' + (0.85 * gl * b).toFixed(3) + ')'); gr.addColorStop(1, 'rgba(236,247,140,0)');
        ctx.fillStyle = gr; ctx.beginPath(); ctx.arc(p.x, p.y, p.r * 6, 0, 6.283); ctx.fill();
      }
    }
  }

  /* ---------- siklus hidup ---------- */
  function resize() {
    if (!canvas) return;
    dpr = Math.min(2, root.devicePixelRatio || 1);
    w = root.innerWidth; h = root.innerHeight;
    canvas.width = w * dpr; canvas.height = h * dpr;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    if (kind) build();
  }
  function ensureCanvas() {
    if (canvas && canvas.isConnected) return;
    var bg = NX.bg.ensure();
    canvas = root.document.createElement('canvas'); canvas.className = 'nx-canvas'; canvas.setAttribute('aria-hidden', 'true');
    bg.appendChild(canvas); ctx = canvas.getContext('2d'); resize();
  }
  function stop() { if (raf) root.cancelAnimationFrame(raf); raf = 0; if (ctx) ctx.clearRect(0, 0, w, h); if (canvas) canvas.style.display = 'none'; }

  function sync() {
    var s = NX.state, k = effectiveKind(s);
    var on = s.engine === 'canvas' && k && s.animbg && s.motion !== 'off' && !reduced();
    if (!on) { kind = null; stop(); return; }
    ensureCanvas(); readColors(s);
    canvas.style.display = 'block';
    if (k !== kind) { kind = k; build(); }
    if (!raf) raf = root.requestAnimationFrame(step);
  }

  root.addEventListener('resize', resize);
  root.addEventListener('pointermove', function (e) { touch.x = e.clientX; touch.y = e.clientY; touch.on = true; }, { passive: true });
  root.addEventListener('pointerdown', function (e) {
    touch.x = e.clientX; touch.y = e.clientY; touch.on = true;
    if (kind === 'rain') ripples.push({ x: e.clientX, y: e.clientY, r: 1, a: 0.5 });
  }, { passive: true });
  ['pointerup', 'pointercancel', 'pointerleave'].forEach(function (ev) { root.addEventListener(ev, function () { touch.on = false; touch.x = touch.y = -9999; }, { passive: true }); });
  root.document.addEventListener('visibilitychange', function () { if (root.document.hidden) { if (raf) root.cancelAnimationFrame(raf); raf = 0; } else sync(); });
  NX.onChange(sync);
  if (root.document.readyState === 'loading') root.document.addEventListener('DOMContentLoaded', sync); else setTimeout(sync, 0);
  NX.particles = { sync: sync, supported: Object.keys(SUPPORTED) };
})(typeof window !== 'undefined' ? window : globalThis);
