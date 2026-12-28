# -*- coding: utf-8 -*-
"""Seed tema tambahan. Palet light/dark diturunkan otomatis (dan dicek kontrasnya) oleh generate.py.

Field: id, name, tagline, category, accent, tint, mesh(3 hex terang), radius, motif, opsional:
  aliases, fruits, suggested_alpha, dark={bg,surface,variant,...} override, light={...} override
Motif = id bg: galaxy petals hearts bubbles clouds waves scales batik embers fruit mesh
"""

def T(id, name, tagline, category, accent, tint, mesh, radius, motif, **kw):
    d = dict(id=id, name=name, tagline=tagline, category=category, accent=accent, tint=tint,
             mesh=mesh, radius=radius, motif=motif)
    d.update(kw)
    return d

EXTRA_THEMES = [
    # ---------- Galaxy / Kosmik ----------
    T("kosmik", "Kosmik", "Ungu angkasa dalam", "galaxy", "6D28D9", "7C5CFF",
      ["DDD6FE", "BFDBFE", "F5D0FE"], 28, "galaxy", aliases=["cosmic", "kosmos", "cosmos", "angkasa"]),
    T("nebula", "Nebula", "Kabut magenta-cyan", "galaxy", "A21CAF", "C084FC",
      ["F0ABFC", "67E8F9", "A5B4FC"], 30, "galaxy", aliases=["kabut"]),
    T("andromeda", "Andromeda", "Indigo galaksi spiral", "galaxy", "4338CA", "6366F1",
      ["C7D2FE", "93C5FD", "DDD6FE"], 28, "galaxy"),
    T("supernova", "Supernova", "Ledakan jingga-merah bintang", "galaxy", "C2410C", "F97316",
      ["FDBA74", "FCA5A5", "FDE68A"], 26, "embers", aliases=["ledakan"]),
    T("bimasakti", "Bima Sakti", "Pita susu bintang malam", "galaxy", "1D4ED8", "3B5BDB",
      ["BFDBFE", "FDE68A", "C4B5FD"], 28, "galaxy", aliases=["milkyway", "milky-way", "bima-sakti"]),
    T("eclipse", "Eklips", "Hitam pekat, korona emas", "galaxy", "92400E", "78716C",
      ["FDE68A", "FCD34D", "E7E5E4"], 26, "galaxy", aliases=["eclipse", "gerhana"],
      dark=dict(bg="000000", surface="0C0A09", variant="1C1917")),
    T("stardust", "Stardust", "Debu bintang berkilau", "galaxy", "7E22CE", "A855F7",
      ["E9D5FF", "FBCFE8", "BAE6FD"], 30, "galaxy", aliases=["debu-bintang"]),
    T("pulsar", "Pulsar", "Cyan neon berdenyut", "galaxy", "0E7490", "06B6D4",
      ["A5F3FC", "67E8F9", "818CF8"], 26, "galaxy"),
    # ---------- Cute ----------
    T("cute", "Cute", "Pink pastel manis", "cute", "BE185D", "F9A8D4",
      ["FECDD3", "FBCFE8", "E9D5FF"], 36, "hearts", aliases=["imut", "kawaii", "lucu"]),
    T("cuty", "Cuty Candy", "Permen bubblegum riang", "cute", "7E22CE", "F0ABFC",
      ["FED7AA", "BAE6FD", "FBCFE8"], 40, "bubbles", aliases=["cuty-candy", "candy", "permen"]),
    T("boba", "Boba", "Susu teh dan mutiara", "cute", "92400E", "D6B38A",
      ["FDE6C8", "E7D3B8", "FBD5D5"], 32, "bubbles", aliases=["bubble-tea", "milk-tea"]),
    T("marshmallow", "Marshmallow", "Putih empuk berawan", "cute", "3B63D9", "BFD7FF",
      ["DBEAFE", "FBCFE8", "FEF3C7"], 36, "clouds", aliases=["awan-empuk"]),
    # ---------- Nusantara ----------
    T("rorokidul", "Nyi Roro Kidul", "Samudra selatan zamrud dan emas", "nusantara", "047857", "10B981",
      ["A7F3D0", "99F6E4", "FDE68A"], 30, "waves",
      aliases=["roro-kidul", "nyi-roro-kidul", "nyi-roro", "ratu-kidul", "laut-selatan", "kidul"],
      dark=dict(bg="02130E", surface="072019", variant="0D2E24", mesh1="0B6B50", mesh2="115E59", mesh3="7A5A12")),
    T("blorong", "Nyi Blorong", "Sisik ular emas dan marun", "nusantara", "9F1239", "7F1D1D",
      ["FCD34D", "6EE7B7", "FDA4AF"], 26, "scales", aliases=["nyi-blorong", "ular-emas", "sisik"],
      dark=dict(bg="12060A", surface="1F0C12", variant="2E1219", mesh1="7A5A12", mesh2="0F5B45", mesh3="7F1D3A")),
    T("batiksogan", "Batik Sogan", "Cokelat soga dan emas keraton", "nusantara", "7C4A1E", "A16207",
      ["E7D3B0", "F3E3C3", "D6B88A"], 22, "batik", aliases=["batik", "sogan", "keraton"]),
    T("wayang", "Wayang Malam", "Siluet gelap, lampu blencong", "nusantara", "9A3412", "78350F",
      ["FDBA74", "FDE047", "D6D3D1"], 24, "embers", aliases=["wayang-kulit", "blencong"],
      dark=dict(bg="0E0805", surface="1A100A", variant="271810")),
    # ---------- Buah ----------
    T("strawberry", "Stroberi", "Merah manis segar", "fruit", "BE123C", "FB7185",
      ["FECDD3", "FCA5A5", "FBCFE8"], 32, "fruit", aliases=["stroberi", "strawberi"], fruits=["\U0001F353", "\U0001F338", "\U0001F352"]),
    T("mango", "Mangga", "Kuning-jingga tropis", "fruit", "B45309", "FBBF24",
      ["FDE68A", "FDBA74", "BEF264"], 32, "fruit", aliases=["mangga"], fruits=["\U0001F96D", "\U0001F34B", "\U0001F34A"]),
    T("watermelon", "Semangka", "Merah-hijau segar", "fruit", "BE1D4E", "FB7185",
      ["FCA5A5", "BBF7D0", "FBCFE8"], 32, "fruit", aliases=["semangka"], fruits=["\U0001F349", "\U0001F34F", "\U0001F353"]),
    T("lemon", "Lemon", "Kuning asam cerah", "fruit", "8A5A00", "FACC15",
      ["FEF08A", "BEF264", "FDE68A"], 30, "fruit", fruits=["\U0001F34B", "\U0001F33C", "\U0001F34F"]),
    T("blueberry", "Blueberry", "Biru keunguan pekat", "fruit", "3730A3", "6366F1",
      ["C7D2FE", "DDD6FE", "BFDBFE"], 30, "fruit", fruits=["\U0001FAD0", "\U0001F347", "\u2744\uFE0F"]),
    T("grape", "Anggur", "Ungu manis berembun", "fruit", "7E22CE", "A855F7",
      ["E9D5FF", "DDD6FE", "FBCFE8"], 30, "fruit", aliases=["anggur"], fruits=["\U0001F347", "\U0001FAD0", "\U0001F338"]),
    T("orange", "Jeruk", "Jingga segar", "fruit", "C2410C", "FB923C",
      ["FED7AA", "FDE68A", "FECACA"], 30, "fruit", aliases=["jeruk"], fruits=["\U0001F34A", "\U0001F34B", "\U0001F33C"]),
    T("avocado", "Alpukat", "Hijau lembut berlemak", "fruit", "3F6212", "84CC16",
      ["D9F99D", "BBF7D0", "FEF08A"], 30, "fruit", aliases=["alpukat", "avokad"], fruits=["\U0001F951", "\U0001F96C", "\U0001F34B"]),
    T("dragonfruit", "Buah Naga", "Magenta cerah, biji hitam", "fruit", "A21CAF", "E879F9",
      ["FBCFE8", "F5D0FE", "D9F99D"], 32, "fruit", aliases=["buah-naga", "pitaya"], fruits=["\U0001F95D", "\U0001F338", "\U0001F353"]),
    # ---------- Transparan ----------
    T("clearglass", "Transparan", "Kaca bening, foto tetap terlihat", "transparent", "1D4ED8", "94A3B8",
      ["FFFFFF", "DBEAFE", "E0E7FF"], 28, "mesh", aliases=["bening", "clear", "transparent"], suggested_alpha=0.18),
    T("frosted", "Frosted", "Kaca buram putih susu", "transparent", "0369A1", "CBD5E1",
      ["F8FAFC", "E0F2FE", "EDE9FE"], 28, "mesh", aliases=["buram", "frost"], suggested_alpha=0.42),
    # ---------- Lain ----------
    T("cyberpunk", "Cyberpunk", "Neon pink-cyan di malam kota", "other", "BE185D", "0EA5E9",
      ["F9A8D4", "67E8F9", "FDE047"], 20, "galaxy", aliases=["cyber", "neon"],
      dark=dict(bg="070712", surface="0E0E22", variant="171734", mesh1="9D174D", mesh2="0E7490", mesh3="4C1D95")),
    T("matcha", "Matcha", "Hijau teh lembut", "other", "4D7C0F", "84A98C",
      ["D9F99D", "FEF3C7", "BBF7D0"], 28, "petals", aliases=["teh-hijau", "green-tea"]),
    T("samudra", "Samudra", "Biru laut dalam", "other", "0369A1", "38BDF8",
      ["BAE6FD", "A5F3FC", "C7D2FE"], 28, "bubbles", aliases=["ocean", "laut", "biru-laut"]),
]

# motif untuk 8 tema asli (tidak mengubah paletnya)
CORE_META = {
    "liquid": dict(category="core", motif="mesh"),
    "photos": dict(category="core", motif="mesh"),
    "material3": dict(category="core", motif="mesh"),
    "aurora": dict(category="core", motif="galaxy", aliases=["aurora-borealis", "langit-utara"]),
    "sakura": dict(category="core", motif="petals", aliases=["pink-lembut"]),
    "midnight": dict(category="core", motif="galaxy", aliases=["oled", "midnight-oled"]),
    "forest": dict(category="core", motif="petals", aliases=["hutan", "zamrud"]),
    "sunset": dict(category="core", motif="mesh", aliases=["senja"]),
}


# ---- Mori (diekstrak dari Mori-main/public/css/variables.css). bg/surface/text/muted/aksen = nilai asli Mori;
# variant & mesh1-3 TIDAK ada di Mori, diturunkan di sini (ditandai derived).
EXTRA_THEMES.append(T("mori", "Mori Ink", "Kertas krem & tinta hitam, sudut tajam", "mori", "1A1917", "1A1917",
    ["F3EDDC", "EAE3D0", "F7F1E2"], 4, "galaxy", aliases=["mori", "mori-ink", "tinta", "kertas-krem"],
    explicit=dict(
        light=dict(bg="FFFBF2", surface="F7F3E9", variant="E9E3D3", text="1A1917", muted="6E6A64",
                   mesh1="F3EDDC", mesh2="EAE3D0", mesh3="F7F1E2"),
        dark=dict(bg="141416", surface="1E1E22", variant="26262B", text="F8F8FA", muted="94949E",
                  mesh1="22222A", mesh2="1B1B20", mesh3="2A2A32")),
    accent_dark="F8F8FA", on_accent=dict(light="FFFBF2", dark="141416")))
