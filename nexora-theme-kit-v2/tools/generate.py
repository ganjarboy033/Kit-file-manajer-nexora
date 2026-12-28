# -*- coding: utf-8 -*-
"""Nexora Theme Kit v2 - generator.

Pakai:  python3 tools/generate.py
Membaca : src/ui/theme/Themes.kt (8 tema asli, nilai persis), tools/data_*.py, css/src/*.css
Menulis : registry/*.json, js/nexora.registry.js, css/modules/*.css, css/nexora.css,
          src/ui/theme/{ThemeIds,ThemesExtra}.kt, src/ui/presets/PresetEnums.kt,
          src/ui/command/NxRegistry.kt, lottie/*.json, docs/CATALOG.md
"""
import json, os, re, random, sys
sys.path.insert(0, os.path.dirname(__file__))
from data_presets import *
from data_themes import EXTRA_THEMES, CORE_META
from data_lottie import build as build_lottie
from data_manifest import MANIFEST

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
PKG = "com.nexoracloud.app.ui"


def P(*parts):
    p = os.path.join(ROOT, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def write(path, text):
    with open(path, "w", encoding="utf-8") as f:
        f.write(text)


# ------------------------------------------------------------------ warna
def h2t(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def t2h(t):
    return "%02X%02X%02X" % tuple(max(0, min(255, round(v))) for v in t)


def mix(a, b, t):
    A, B = h2t(a), h2t(b)
    return t2h(tuple(A[i] * (1 - t) + B[i] * t for i in range(3)))


def lum(h):
    def f(v):
        v /= 255
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    r, g, b = (f(v) for v in h2t(h))
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(a, b):
    la, lb = lum(a), lum(b)
    if la < lb:
        la, lb = lb, la
    return (la + 0.05) / (lb + 0.05)


def deep(hexcolor, l=0.26, smin=0.55):
    """Versi gelap & tetap jenuh dari warna mesh pastel (hue dipertahankan)."""
    import colorsys
    r, g, b = (v / 255 for v in h2t(hexcolor))
    h, li, sa = colorsys.rgb_to_hls(r, g, b)
    r2, g2, b2 = colorsys.hls_to_rgb(h, l, min(0.55, max(sa * 0.5, 0.38)))
    return t2h((r2 * 255, g2 * 255, b2 * 255))


def fit_muted(text, bg, target=4.6):
    t = 0.46
    while t > 0:
        m = mix(text, bg, t)
        if contrast(m, bg) >= target:
            return m
        t -= 0.04
    return text


REPORT = []


def derive(seed):
    if seed.get("explicit"):
        ex = seed["explicit"]
        for mode in ("light", "dark"):
            c1, c2 = contrast(ex[mode]["text"], ex[mode]["bg"]), contrast(ex[mode]["muted"], ex[mode]["bg"])
            if c1 < 7 or c2 < 4.5:
                REPORT.append("PERINGATAN kontras %s/%s text=%.1f muted=%.1f" % (seed["id"], mode, c1, c2))
        return seed["accent"], dict(ex["light"]), dict(ex["dark"])
    tint, mesh = seed["tint"], seed["mesh"]
    accent = seed["accent"]
    # aksen terang harus terbaca dengan teks putih (>= 4.5)
    n = 0
    while contrast("FFFFFF", accent) < 4.5 and n < 30:
        accent = mix(accent, "000000", 0.06)
        n += 1
    if accent != seed["accent"]:
        REPORT.append("aksen %s digelapkan %s -> %s (kontras teks putih)" % (seed["id"], seed["accent"], accent))
    lt = dict(bg=mix(tint, "FFFFFF", 0.86), surface=mix(tint, "FFFFFF", 0.95), variant=mix(tint, "FFFFFF", 0.76),
              text=mix(tint, "000000", 0.90))
    lt["muted"] = fit_muted(lt["text"], lt["bg"])
    lt["mesh1"], lt["mesh2"], lt["mesh3"] = mesh
    dk = dict(bg=mix(tint, "000000", 0.90), surface=mix(tint, "000000", 0.83), variant=mix(tint, "000000", 0.74),
              text=mix(tint, "FFFFFF", 0.93))
    dk["muted"] = fit_muted(dk["text"], dk["bg"])
    dk["mesh1"], dk["mesh2"], dk["mesh3"] = (deep(m) for m in mesh)
    lt.update({k: v for k, v in seed.get("light", {}).items()})
    dk.update({k: v for k, v in seed.get("dark", {}).items()})
    if "dark" in seed and "muted" not in seed["dark"]:
        dk["muted"] = fit_muted(dk["text"], dk["bg"])
    for mode, pal in (("light", lt), ("dark", dk)):
        c1 = contrast(pal["text"], pal["bg"])
        c2 = contrast(pal["muted"], pal["bg"])
        if c1 < 7 or c2 < 4.5:
            REPORT.append("PERINGATAN kontras %s/%s text=%.1f muted=%.1f" % (seed["id"], mode, c1, c2))
    return accent, lt, dk


KEYS = ["bg", "surface", "variant", "text", "muted", "mesh1", "mesh2", "mesh3"]

# ------------------------------------------------------------------ baca tema asli
def read_core():
    src = open(P("src", "ui", "theme", "Themes.kt"), encoding="utf-8").read()
    pat = re.compile(r'ThemePack\(\s*UiThemeId\.(\w+),\s*"([^"]+)",\s*"([^"]+)",\s*c\(0x([0-9A-Fa-f]{6})\),\s*(\d+),\s*'
                     r'light = pal\(([^)]*)\),\s*dark = pal\(([^)]*)\),', re.S)
    out = []
    for m in pat.finditer(src):
        enum, name, tag, accent, radius, lt, dk = m.groups()
        def pv(s):
            vals = [v.strip()[2:].upper() for v in s.split(",") if v.strip()]
            return dict(zip(KEYS, vals))
        sid = enum.lower()
        meta = CORE_META.get(sid, dict(category="core", motif="mesh"))
        out.append(dict(id=sid, enum=enum, name=name, tagline=tag, category=meta["category"], accent=accent.upper(),
                        radius=int(radius), motif=meta["motif"], light=pv(lt), dark=pv(dk), aliases=meta.get("aliases", []),
                        fruits=[], suggested_alpha=None, accent_dark=None, on_accent=None, origin="core"))
    if len(out) != 8:
        sys.exit("gagal membaca 8 tema asli dari Themes.kt (dapat %d). Pastikan Themes.kt belum diubah format ThemePack-nya." % len(out))
    return out


def build_themes():
    themes = read_core()
    for s in EXTRA_THEMES:
        accent, lt, dk = derive(s)
        themes.append(dict(id=s["id"], enum=s["id"].upper(), name=s["name"], tagline=s["tagline"], category=s["category"],
                           accent=accent, radius=s["radius"], motif=s["motif"], light=lt, dark=dk,
                           aliases=s.get("aliases", []), fruits=s.get("fruits", []),
                           suggested_alpha=s.get("suggested_alpha"), accent_dark=s.get("accent_dark"),
                           on_accent=s.get("on_accent"), origin="extra"))
    return themes


def lerp_accent_dark(a):
    return mix(a, "FFFFFF", 0.28)


def on_accent(a):
    return "FFFFFF" if contrast("FFFFFF", a) >= contrast("101018", a) else "101018"


def rgb(h):
    r, g, b = h2t(h)
    return "%d,%d,%d" % (r, g, b)


# ------------------------------------------------------------------ CSS tema
def css_vars(t, mode):
    pal = t[mode]
    acc = t["accent"] if mode == "light" else (t.get("accent_dark") or lerp_accent_dark(t["accent"]))
    onacc = (t.get("on_accent") or {}).get(mode) or on_accent(acc)
    d = ["--nx-bg:#%s" % pal["bg"], "--nx-surface:#%s" % pal["surface"], "--nx-variant:#%s" % pal["variant"],
         "--nx-text:#%s" % pal["text"], "--nx-muted:#%s" % pal["muted"], "--nx-mesh1:#%s" % pal["mesh1"],
         "--nx-mesh2:#%s" % pal["mesh2"], "--nx-mesh3:#%s" % pal["mesh3"], "--nx-accent:#%s" % acc,
         "--nx-on-accent:#%s" % onacc, "--nx-bg-rgb:%s" % rgb(pal["bg"]), "--nx-surface-rgb:%s" % rgb(pal["surface"]),
         "--nx-variant-rgb:%s" % rgb(pal["variant"]), "--nx-text-rgb:%s" % rgb(pal["text"]), "--nx-accent-rgb:%s" % rgb(acc),
         "--nx-mesh1-rgb:%s" % rgb(pal["mesh1"]), "--nx-mesh2-rgb:%s" % rgb(pal["mesh2"]), "--nx-mesh3-rgb:%s" % rgb(pal["mesh3"])]
    return ";".join(d) + ";"


def themes_css(themes):
    out = ["/* GENERATED oleh tools/generate.py - jangan edit manual. Sumber: Themes.kt + tools/data_themes.py */",
           ":root{--nx-theme-count:%d}" % len(themes)]
    for t in themes:
        sel = '[data-nx-theme="%s"]' % t["id"]
        base = "--nx-radius:%dpx;" % t["radius"]
        if t["fruits"]:
            base += "".join('--nx-g%d:"%s";' % (i + 1, g) for i, g in enumerate(t["fruits"]))
        out.append("/* %s - %s */" % (t["name"], t["tagline"]))
        out.append("%s{%s%s}" % (sel, base, css_vars(t, "light")))
        out.append('%s[data-nx-mode="dark"]{%s}' % (sel, css_vars(t, "dark")))
        out.append("@media (prefers-color-scheme:dark){%s:not([data-nx-mode=\"light\"]){%s}}" % (sel, css_vars(t, "dark")))
    return "\n".join(out) + "\n"


# ------------------------------------------------------------------ CSS templates
def motif_selectors(themes):
    m = {}
    for t in themes:
        m.setdefault(t["motif"], []).append(t["id"])
    sels = {}
    for kind in [b[0] for b in BGS]:
        s = ['[data-nx-bg="%s"]' % kind]
        for tid in m.get(kind, []):
            s.append('[data-nx-theme="%s"]:is([data-nx-bg="auto"],:not([data-nx-bg]))' % tid)
        sels[kind] = s
    return sels


def expand_css(text, sels):
    def rep(m):
        kind, suffix = m.group(1), m.group(2).strip()
        if kind not in sels:
            sys.exit("motif tidak dikenal di template CSS: " + kind)
        parts = [(s + (" " + suffix if suffix else "")) for s in sels[kind]]
        return ",\n".join(parts) + " {"
    return re.sub(r"@@(\w+)@@([^{,@]*)\{", rep, text)


def particle_vars():
    rnd = random.Random(42)
    out = ["/* partikel latar: 18 elemen <i> di dalam .nx-bg (GENERATED) */"]
    for i in range(1, 19):
        out.append(".nx-bg>i:nth-child(%d){--x:%d%%;--y:%d%%;--s:%.1fpx;--d:%.1fs;--dl:-%.1fs;--sw:%dpx;--k:%.2f}" % (
            i, rnd.randint(2, 96), rnd.randint(2, 94), rnd.uniform(3, 10), rnd.uniform(10, 26), rnd.uniform(0, 20),
            rnd.randint(-40, 40), rnd.uniform(0.5, 1)))
    return "\n".join(out) + "\n"


def build_css(themes):
    mod = os.path.join(ROOT, "css", "modules")
    src = os.path.join(ROOT, "css", "src")
    os.makedirs(mod, exist_ok=True)
    write(os.path.join(mod, "00-themes.css"), themes_css(themes))
    sels = motif_selectors(themes)
    order = ["10-core.css", "20-surfaces.css", "30-tabs.css", "40-corners.css", "50-bg.css", "60-loaders.css", "70-motion.css"]
    bundle = [open(os.path.join(mod, "00-themes.css"), encoding="utf-8").read()]
    for fn in order:
        p = os.path.join(src, fn)
        if not os.path.exists(p):
            sys.exit("template CSS hilang: css/src/" + fn)
        txt = expand_css(open(p, encoding="utf-8").read(), sels)
        if fn == "50-bg.css":
            txt += "\n" + particle_vars()
        write(os.path.join(mod, fn), txt)
        bundle.append(txt)
    header = "@charset \"UTF-8\";\n/*! Nexora Theme Kit v2 - bundel CSS (GENERATED). Modul terpisah ada di css/modules/ */\n"
    write(os.path.join(ROOT, "css", "nexora.css"), header + "\n".join(bundle))


# ------------------------------------------------------------------ Kotlin
def kname(slug):
    return {"3d": "THREE_D"}.get(slug, slug.upper().replace("-", "_"))


def kstr(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def kot_enum(name, items, extra=""):
    lines = ["enum class %s(val slug: String, val label: String) {" % name]
    for i, it in enumerate(items):
        lines.append("    %s(%s, %s)%s" % (kname(it[0]), kstr(it[0]), kstr(it[1]), "," if i < len(items) - 1 else ";"))
    lines.append("")
    lines.append("    companion object {")
    lines.append("        fun fromSlug(s: String?): %s? = %s.entries.firstOrNull { it.slug == s }" % (name, name))
    lines.append("    }")
    lines.append("}")
    return "\n".join(lines)


def build_kotlin(themes):
    hdr = "// GENERATED oleh tools/generate.py - jangan edit manual.\n"
    # --- ThemeIds
    ids = ",\n".join('    %s(%s)' % (t["enum"], kstr(t["id"])) for t in themes)
    write(P("src", "ui", "theme", "ThemeIds.kt"),
          hdr + "package %s.theme\n\n/** Semua ID tema (8 asli + tambahan). Disimpan lewat nama enum. */\n"
          "enum class UiThemeId(val slug: String) {\n%s;\n\n    companion object {\n"
          "        fun fromSlug(s: String?): UiThemeId? = UiThemeId.entries.firstOrNull { it.slug == s }\n    }\n}\n" % (PKG, ids))
    # --- PresetEnums
    parts = [hdr + "package %s.presets\n" % PKG]
    parts.append("/** Gaya permukaan kartu. */\n" + kot_enum("SurfaceStyle", SURFACES))
    parts.append("/** Gaya bar tab / navigasi bawah. */\n" + kot_enum("TabStyle", TABS))
    parts.append("/** Gaya sudut. */\n" + kot_enum("CornerStyle", CORNERS))
    parts.append("/** Jenis latar. AUTO = ikut motif tema. */\n" + kot_enum("BgKind", BGS))
    parts.append("/** Animasi loading. */\n" + kot_enum("LoaderKind", LOADERS))
    parts.append("/** Animasi NxMotion (tiruan Lottie) bawaan di folder lottie/. */\n" + kot_enum("MotionClip", LOTTIES))
    parts.append("/** Level kaca (preset Mori): off | subtle | deep. */\n" + kot_enum("GlassLevel", GLASS))
    parts.append(kot_enum("DensityStyle", DENSITIES))
    parts.append(kot_enum("FontStyleId", FONTS))
    parts.append("enum class BuildTarget(val slug: String) {\n    NATIVE(\"native\"), CSS(\"css\"), CSS_FIRST(\"css-first\"), SEMI(\"semi\");\n\n"
                 "    companion object {\n        fun fromSlug(s: String?): BuildTarget? = BuildTarget.entries.firstOrNull { it.slug == s }\n    }\n}\n")
    write(P("src", "ui", "presets", "PresetEnums.kt"), "\n\n".join(parts))
    # --- ThemesExtra
    def pal(p):
        return "xpal(%s)" % ", ".join("0x" + p[k] for k in KEYS)
    rows = []
    for t in themes:
        if t["origin"] == "core":
            continue
        rows.append('    ThemePack(\n        UiThemeId.%s, %s, %s, xc(0x%s), %d,\n        light = %s,\n        dark = %s,\n    ),' % (
            t["enum"], kstr(t["name"]), kstr(t["tagline"]), t["accent"], t["radius"], pal(t["light"]), pal(t["dark"])))
    metas = []
    for t in themes:
        sa = ("%sf" % t["suggested_alpha"]) if t["suggested_alpha"] else "null"
        fr = "listOf(%s)" % ", ".join(kstr(f) for f in t["fruits"]) if t["fruits"] else "emptyList()"
        ad = ("0x" + t["accent_dark"]) if t.get("accent_dark") else "null"
        metas.append("    UiThemeId.%s to ThemeMeta(%s, BgKind.%s, %s, %s, %s)," % (t["enum"], kstr(t["category"]), kname(t["motif"]), sa, fr, ad))
    write(P("src", "ui", "theme", "ThemesExtra.kt"), hdr + """package %s.theme

import androidx.compose.ui.graphics.Color
import %s.presets.BgKind

private fun xc(rgb: Long) = Color(0xFF000000L or rgb)
private fun xpal(bg: Long, surface: Long, variant: Long, text: Long, muted: Long, m1: Long, m2: Long, m3: Long) =
    Palette(xc(bg), xc(surface), xc(variant), xc(text), xc(muted), xc(m1), xc(m2), xc(m3))

/** Metadata tema: kategori, motif latar bawaan, saran transparansi kartu, daftar emoji buah. */
data class ThemeMeta(
    val category: String,
    val motif: BgKind,
    val suggestedAlpha: Float?,
    val fruits: List<String>,
    /** Aksen mode gelap eksplisit (mis. Mori). null = aksen terang 28%% ke putih seperti tema asli. */
    val accentDark: Long? = null,
)

/** Tema tambahan. Palet light/dark diturunkan dari seed dan sudah diuji kontrasnya oleh generator. */
val ExtraThemePacks: List<ThemePack> = listOf(
%s
)

val ThemeMetas: Map<UiThemeId, ThemeMeta> = mapOf(
%s
)

fun metaFor(id: UiThemeId): ThemeMeta = ThemeMetas[id] ?: ThemeMeta("core", BgKind.MESH, null, emptyList(), null)
""" % (PKG, PKG, "\n".join(rows), "\n".join(metas)))
    # --- NxRegistry
    def items(lst):
        return "listOf(\n" + ",\n".join("        NxItem(%s, %s, listOf(%s))" % (
            kstr(i[0]), kstr(i[1]), ", ".join(kstr(a) for a in (i[3] if len(i) > 3 else []))) for i in lst) + ",\n    )"
    th = [(t["id"], t["name"], t["tagline"], [t["name"].lower()] + t["aliases"]) for t in themes]
    dom = "mapOf(\n" + ",\n".join("        %s to NxDomain(%s, listOf(%s))" % (
        kstr(k), kstr(v["key"]), ", ".join(kstr(a) for a in v["aliases"])) for k, v in DOMAINS.items()) + ",\n    )"
    packs = "listOf(\n" + ",\n".join("        NxPack(%s, %s, listOf(%s), mapOf(%s))" % (
        kstr(p[0]), kstr(p[1]), ", ".join(kstr(a) for a in p[2]),
        ", ".join("%s to %s" % (kstr(k), kstr(v)) for k, v in p[3].items())) for p in PACKS) + ",\n    )"
    colors = "mapOf(" + ", ".join("%s to %s" % (kstr(k), kstr(v)) for k, v in NAMED_COLORS.items()) + ")"
    write(P("src", "ui", "command", "NxRegistry.kt"), hdr + """package %s.command

data class NxItem(val id: String, val label: String, val aliases: List<String>)
data class NxDomain(val key: String, val aliases: List<String>)
data class NxPack(val id: String, val label: String, val aliases: List<String>, val settings: Map<String, String>)

/** Registry untuk parser perintah slash. Samakan dengan registry/*.json (keduanya dihasilkan generator). */
object NxRegistry {
    val domains: Map<String, NxDomain> = %s

    val items: Map<String, List<NxItem>> = mapOf(
        "theme" to %s,
        "mode" to %s,
        "glass" to %s,
        "surface" to %s,
        "tab" to %s,
        "corner" to %s,
        "bg" to %s,
        "loader" to %s,
        "lottie" to %s,
        "motion" to %s,
        "target" to %s,
        "density" to %s,
        "font" to %s,
    )

    val packs: List<NxPack> = %s

    val namedColors: Map<String, String> = %s

    val valueCommands: Map<String, List<String>> = mapOf(
%s
    )
}
""" % (PKG, dom, items(th), items(MODES), items(GLASS), items(SURFACES), items(TABS), items(CORNERS), items(BGS), items(LOADERS),
       items(LOTTIES), items(MOTIONS), items(TARGETS), items(DENSITIES), items(FONTS), packs, colors,
       ",\n".join("        %s to listOf(%s)" % (kstr(v[0]), ", ".join(kstr(a) for a in v[1])) for v in VALUE_COMMANDS)))


# ------------------------------------------------------------------ registry JSON + JS
def build_registry(themes):
    def lst(L):
        return [dict(id=i[0], label=i[1], desc=i[2], aliases=i[3]) for i in L]
    reg = dict(
        version=2,
        themes=[dict(id=t["id"], name=t["name"], desc=t["tagline"], category=t["category"], accent=t["accent"], radius=t["radius"],
                     motif=t["motif"], aliases=[t["name"].lower()] + t["aliases"], fruits=t["fruits"],
                     suggestedAlpha=t["suggested_alpha"], accentDark=t.get("accent_dark"), origin=t["origin"], light=t["light"], dark=t["dark"]) for t in themes],
        mode=lst(MODES), glass=lst(GLASS), surface=lst(SURFACES), tab=lst(TABS), corner=lst(CORNERS), bg=lst(BGS), loader=lst(LOADERS),
        lottie=lst(LOTTIES), motion=lst(MOTIONS), target=lst(TARGETS), density=lst(DENSITIES), font=lst(FONTS),
        packs=[dict(id=p[0], label=p[1], aliases=p[2], settings=p[3]) for p in PACKS],
        domains={k: v for k, v in DOMAINS.items()},
        valueCommands=[dict(name=v[0], aliases=v[1], example=v[2], desc=v[3]) for v in VALUE_COMMANDS],
        utilityCommands=[dict(name=u[0], example=u[1], desc=u[2]) for u in UTILITY_COMMANDS],
        namedColors=NAMED_COLORS,
        manifest=MANIFEST,
    )
    write(P("registry", "registry.json"), json.dumps(reg, ensure_ascii=False, indent=1))
    write(P("registry", "manifest.json"), json.dumps(MANIFEST, ensure_ascii=False, indent=1))
    for k in ("themes", "surface", "tab", "corner", "bg", "loader", "lottie", "packs"):
        write(P("registry", k + ".json"), json.dumps(reg[k], ensure_ascii=False, indent=1))
    slim = json.loads(json.dumps(reg))
    write(P("js", "nexora.registry.js"), "/* GENERATED oleh tools/generate.py */\nwindow.NX_REGISTRY = " + json.dumps(slim, ensure_ascii=False) + ";\n")
    return reg


def build_lottie_files():
    anims = build_lottie()
    ids = {l[0] for l in LOTTIES}
    assert set(anims) == ids, "daftar lottie tidak sinkron: %s" % (set(anims) ^ ids)
    for name, d in anims.items():
        write(P("lottie", name + ".json"), json.dumps(d, separators=(",", ":")))
    # satu berkas gabungan untuk web
    write(P("js", "nexora.lottie-pack.js"), "/* GENERATED */\nwindow.NX_LOTTIE = " + json.dumps(anims, separators=(",", ":")) + ";\n")
    return anims


def build_catalog(reg):
    L = ["# Katalog Nexora Theme Kit v2 (otomatis)\n"]
    L.append("Total tema: **%d** | surface: %d | tab: %d | bg: %d | loader: %d | lottie: %d | paket: %d\n" % (
        len(reg["themes"]), len(reg["surface"]), len(reg["tab"]), len(reg["bg"]), len(reg["loader"]), len(reg["lottie"]), len(reg["packs"])))
    cats = {}
    for t in reg["themes"]:
        cats.setdefault(t["category"], []).append(t)
    L.append("## Tema\n")
    for c, ts in cats.items():
        L.append("**%s**\n" % c)
        for t in ts:
            L.append("- `/theme %s` - %s: %s (aksen #%s, motif %s)" % (t["id"], t["name"], t["desc"], t["accent"], t["motif"]))
        L.append("")
    for key, title in (("surface", "Surface (kartu)"), ("glass", "Level kaca"), ("tab", "Gaya tab"), ("corner", "Sudut"), ("bg", "Latar"),
                       ("loader", "Loader"), ("lottie", "Animasi NxMotion")):
        L.append("## %s\n" % title)
        for i in reg[key]:
            L.append("- `/%s %s` - %s" % ("lottie" if key == "lottie" else key, i["id"], i["desc"]))
        L.append("")
    L.append("## Paket (satu perintah)\n")
    for p in reg["packs"]:
        L.append("- `/%s` - %s: %s" % (p["id"], p["label"], ", ".join("%s=%s" % kv for kv in p["settings"].items())))
    write(P("docs", "CATALOG.md"), "\n".join(L) + "\n")


def main():
    themes = build_themes()
    reg = build_registry(themes)
    build_css(themes)
    build_kotlin(themes)
    build_lottie_files()
    build_catalog(reg)
    print("OK: %d tema, %d surface, %d tab, %d bg, %d loader, %d lottie, %d paket" % (
        len(themes), len(SURFACES), len(TABS), len(BGS), len(LOADERS), len(LOTTIES), len(PACKS)))
    for r in REPORT:
        print(" -", r)


if __name__ == "__main__":
    main()
