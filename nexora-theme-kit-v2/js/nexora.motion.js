/*! Nexora v2 - nexora.motion.js : pemutar NxMotion v1 (tiruan Lottie SEDERHANA, bukan pemutar Lottie asli).
 *  Format: lottie/*.json (lihat docs/NXMOTION_FORMAT.md). Menggambar bentuk vektor + keyframe di <canvas>.
 *  Pakai:  NX.motion.play(canvasEl, 'heart-pop')   |  NX.motion.play(canvasEl, jsonObjek, {loop:true, speed:1})
 *  Butuh nexora.lottie-pack.js (window.NX_LOTTIE) untuk 12 animasi bawaan berdasarkan nama. */
(function (root) {
  'use strict';
  var NX = root.NX || (root.NX = {});

  var EASE = {
    linear: function (u) { return u; },
    in: function (u) { return u * u * u; },
    out: function (u) { return 1 - Math.pow(1 - u, 3); },
    inOut: function (u) { return u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2; },
    outBack: function (u) { var c1 = 1.70158, c3 = c1 + 1; return 1 + c3 * Math.pow(u - 1, 3) + c1 * Math.pow(u - 1, 2); },
    outBounce: function (u) {
      var n = 7.5625, d = 2.75;
      if (u < 1 / d) return n * u * u;
      if (u < 2 / d) return n * (u -= 1.5 / d) * u + 0.75;
      if (u < 2.5 / d) return n * (u -= 2.25 / d) * u + 0.9375;
      return n * (u -= 2.625 / d) * u + 0.984375;
    }
  };

  function sample(prop, t, ease, fallback) {
    if (prop == null) return fallback;
    if (!Array.isArray(prop)) return prop;
    if (!prop.length) return fallback;
    if (t <= prop[0][0]) return prop[0][1];
    var last = prop[prop.length - 1];
    if (t >= last[0]) return last[1];
    for (var i = 0; i < prop.length - 1; i++) {
      var a = prop[i], b = prop[i + 1];
      if (t >= a[0] && t <= b[0]) {
        var u = (t - a[0]) / Math.max(1, b[0] - a[0]);
        return a[1] + (b[1] - a[1]) * (EASE[ease] || EASE.out)(u);
      }
    }
    return last[1];
  }

  function color(c, el) {
    if (!c) return '#888';
    if (c.charAt(0) === '#') return c;
    var cs = root.getComputedStyle(el);
    var map = { accent: '--nx-accent', text: '--nx-text', muted: '--nx-muted', c1: '--nx-mesh1', c2: '--nx-mesh2', c3: '--nx-mesh3' };
    var v = map[c] && cs.getPropertyValue(map[c]).trim();
    return v || '#888';
  }

  /* ---- bentuk (koordinat satuan -0.5..0.5, dikali size) ---- */
  function poly(ctx, pts) { ctx.beginPath(); pts.forEach(function (p, i) { if (i) ctx.lineTo(p[0], p[1]); else ctx.moveTo(p[0], p[1]); }); }
  function starPath(ctx, n, ro, ri) {
    ctx.beginPath();
    for (var i = 0; i < n * 2; i++) {
      var r = i % 2 ? ri : ro, a = -Math.PI / 2 + i * Math.PI / n;
      if (i) ctx.lineTo(Math.cos(a) * r, Math.sin(a) * r); else ctx.moveTo(Math.cos(a) * r, Math.sin(a) * r);
    }
    ctx.closePath();
  }
  function trimmed(ctx, pts, trim) {
    var len = 0, segs = [], i;
    for (i = 0; i < pts.length - 1; i++) { var d = Math.hypot(pts[i + 1][0] - pts[i][0], pts[i + 1][1] - pts[i][1]); segs.push(d); len += d; }
    var rem = len * Math.max(0, Math.min(1, trim));
    ctx.beginPath(); ctx.moveTo(pts[0][0], pts[0][1]);
    for (i = 0; i < segs.length && rem > 0; i++) {
      var k = Math.min(1, rem / segs[i]);
      ctx.lineTo(pts[i][0] + (pts[i + 1][0] - pts[i][0]) * k, pts[i][1] + (pts[i + 1][1] - pts[i][1]) * k);
      rem -= segs[i];
    }
  }
  var LINES = {
    check: [[[-0.3, 0.02], [-0.08, 0.24], [0.32, -0.2]]],
    cross: [[[-0.28, -0.28], [0.28, 0.28]], [[0.28, -0.28], [-0.28, 0.28]]],
    arrow: [[[0, 0.4], [0, -0.4]], [[-0.25, -0.15], [0, -0.4], [0.25, -0.15]]]
  };

  function drawLayer(ctx, L, t, def, el, S) {
    var lt = t - (L.delay || 0);
    if (lt < 0) return;
    var ease = L.ease || def.ease || 'out';
    var x = sample(L.x, lt, ease, 50), y = sample(L.y, lt, ease, 50);
    var sc = sample(L.scale, lt, ease, 1), rot = sample(L.rotate, lt, ease, 0), op = sample(L.opacity, lt, ease, 1);
    var trim = sample(L.trim, lt, ease, 1);
    if (op <= 0 || sc === 0) return;
    var size = (L.size || 20) * S;
    ctx.save();
    ctx.translate(x * S, y * S); ctx.rotate(rot * Math.PI / 180); ctx.scale(sc, sc); ctx.globalAlpha = Math.max(0, Math.min(1, op));
    var fill = color(L.fill, el), stroke = color(L.stroke_color || L.fill, el);
    ctx.fillStyle = fill; ctx.strokeStyle = stroke;
    ctx.lineWidth = (L.stroke || 2) * S; ctx.lineCap = 'round'; ctx.lineJoin = 'round';
    var sh = L.shape, r = size / 2;
    if (sh === 'circle') { ctx.beginPath(); ctx.arc(0, 0, r, 0, 6.2832); ctx.fill(); }
    else if (sh === 'ring') { ctx.beginPath(); ctx.arc(0, 0, r, 0, 6.2832); ctx.stroke(); }
    else if (sh === 'rect' || sh === 'round') {
      var hh = size * (L.aspect || (sh === 'rect' ? 0.6 : 1)), rr = (L.radius || 0) * S;
      ctx.beginPath();
      if (ctx.roundRect) ctx.roundRect(-r, -hh / 2, size, hh, rr); else ctx.rect(-r, -hh / 2, size, hh);
      ctx.fill();
    }
    else if (sh === 'star') { ctx.scale(size, size); starPath(ctx, L.points || 5, 0.5, 0.22); ctx.fill(); }
    else if (sh === 'sparkle') { ctx.scale(size, size); starPath(ctx, 4, 0.5, 0.12); ctx.fill(); }
    else if (sh === 'heart') {
      ctx.scale(size, size); ctx.beginPath(); ctx.moveTo(0, -0.18);
      ctx.bezierCurveTo(0, -0.5, 0.5, -0.5, 0.5, -0.15); ctx.bezierCurveTo(0.5, 0.15, 0.2, 0.3, 0, 0.5);
      ctx.bezierCurveTo(-0.2, 0.3, -0.5, 0.15, -0.5, -0.15); ctx.bezierCurveTo(-0.5, -0.5, 0, -0.5, 0, -0.18); ctx.closePath(); ctx.fill();
    }
    else if (sh === 'drop') {
      ctx.scale(size, size); ctx.beginPath(); ctx.moveTo(0, -0.5);
      ctx.bezierCurveTo(0.1, -0.3, 0.4, 0, 0.4, 0.2); ctx.bezierCurveTo(0.4, 0.42, 0.2, 0.5, 0, 0.5);
      ctx.bezierCurveTo(-0.2, 0.5, -0.4, 0.42, -0.4, 0.2); ctx.bezierCurveTo(-0.4, 0, -0.1, -0.3, 0, -0.5); ctx.closePath(); ctx.fill();
    }
    else if (sh === 'petal') {
      ctx.scale(size, size); ctx.beginPath(); ctx.moveTo(0, -0.5);
      ctx.bezierCurveTo(0.4, -0.3, 0.4, 0.3, 0, 0.5); ctx.bezierCurveTo(-0.4, 0.3, -0.4, -0.3, 0, -0.5); ctx.closePath(); ctx.fill();
    }
    else if (sh === 'triangle') { ctx.scale(size, size); poly(ctx, [[0, -0.5], [0.5, 0.4], [-0.5, 0.4]]); ctx.closePath(); ctx.fill(); }
    else if (LINES[sh]) {
      var lines = LINES[sh], total = 0, lens = lines.map(function (ln) { var d = 0; for (var i = 0; i < ln.length - 1; i++) d += Math.hypot(ln[i + 1][0] - ln[i][0], ln[i + 1][1] - ln[i][1]); total += d; return d; });
      var rem = total * Math.max(0, Math.min(1, trim));
      lines.forEach(function (ln, idx) {
        if (rem <= 0) return;
        var frac = Math.min(1, rem / lens[idx]); rem -= lens[idx];
        var pts = ln.map(function (p) { return [p[0] * size, p[1] * size]; });
        trimmed(ctx, pts, frac); ctx.stroke();
      });
    }
    ctx.restore();
  }

  function play(canvas, src, opts) {
    opts = opts || {};
    var data = typeof src === 'string' ? (root.NX_LOTTIE && root.NX_LOTTIE[src]) : src;
    if (!data) throw new Error('Animasi NxMotion tidak ditemukan: ' + src);
    var ctx = canvas.getContext('2d'), dpr = Math.min(2, root.devicePixelRatio || 1);
    var cw = canvas.clientWidth || canvas.width / dpr || 120, ch = canvas.clientHeight || canvas.height / dpr || 120;
    canvas.width = cw * dpr; canvas.height = ch * dpr;
    var S = (cw * dpr) / (data.w || 100);
    var loop = opts.loop != null ? opts.loop : !!data.loop, speed = opts.speed || 1, start = 0, raf = 0, stopped = false;
    var reduce = root.matchMedia && root.matchMedia('(prefers-reduced-motion: reduce)').matches;

    function frame(now) {
      if (stopped) return;
      if (!start) start = now;
      var el = (now - start) * speed, t = loop ? el % data.dur : Math.min(el, data.dur);
      if (reduce) t = loop ? data.dur * 0.5 : data.dur;
      ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.clearRect(0, 0, canvas.width, canvas.height);
      data.layers.forEach(function (L) { drawLayer(ctx, L, t, data, canvas, S); });
      if (reduce) return;
      if (loop || el < data.dur) raf = root.requestAnimationFrame(frame);
      else if (opts.onend) opts.onend();
    }
    raf = root.requestAnimationFrame(frame);
    return {
      stop: function () { stopped = true; root.cancelAnimationFrame(raf); },
      restart: function () { stopped = false; start = 0; root.cancelAnimationFrame(raf); raf = root.requestAnimationFrame(frame); }
    };
  }

  NX.motion = { play: play, list: function () { return Object.keys(root.NX_LOTTIE || {}); }, ease: EASE, sample: sample };
  if (typeof module !== 'undefined' && module.exports) module.exports = NX.motion;
})(typeof window !== 'undefined' ? window : globalThis);
