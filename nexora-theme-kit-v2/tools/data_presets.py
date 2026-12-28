# -*- coding: utf-8 -*-
"""Sumber kebenaran preset universal Nexora. Edit di sini lalu jalankan: python3 tools/generate.py"""

# (id, label, deskripsi, alias)
SURFACES = [
    ("glass", "Liquid Glass", "Kaca translusen + kilau diagonal (gaya asli Nexora)", ["kaca", "liquid", "ios", "frosted-glass"]),
    ("material-you", "Material You", "Tonal lembut, tanpa border", ["material", "m3", "you", "materialyou", "tonal"]),
    ("flat", "Flat", "Datar dan bersih", ["datar", "minimal", "plain"]),
    ("neumorph", "Neumorph", "Timbul-lembut dua bayangan", ["neumorphism", "soft-ui", "soft"]),
    ("3d", "3D Key", "Tebal bertingkat, tenggelam saat ditekan", ["three-d", "threed", "3-d", "timbul", "tombol-3d"]),
    ("outline", "Outline", "Hanya garis tepi", ["garis", "border", "wire"]),
    ("clay", "Clay", "Empuk seperti tanah liat, highlight dalam", ["claymorphism", "empuk", "plastisin"]),
    ("transparent", "Transparan", "Nyaris bening di atas foto", ["bening", "clear", "transparan"]),
    ("solid", "Solid", "Warna penuh tanpa tembus pandang", ["opaque", "padat"]),
    ("neon", "Neon", "Tepi menyala", ["glow", "cyber", "menyala"]),
]

TABS = [
    ("glass-float", "Glass Float", "Kapsul kaca melayang dengan indikator bergeser (asli Nexora)", ["glass", "float", "floating", "ios", "kapsul"]),
    ("material-you", "Material You", "Bar tonal, indikator pil di belakang ikon", ["material", "m3", "you", "materialyou"]),
    ("3d", "3D Keys", "Tombol timbul yang tenggelam saat aktif", ["three-d", "threed", "key", "keys"]),
    ("neumorph", "Neumorph", "Timbul dan tenggelam lembut", ["soft", "neumorphism"]),
    ("underline", "Underline", "Garis bawah yang bergeser", ["garis", "line", "bottom-line"]),
    ("top-line", "Top Line", "Garis atas yang bergeser", ["topline", "garis-atas"]),
    ("dock", "Dock", "Ikon membesar ala dock", ["macos", "magnify", "zoom"]),
    ("island", "Island", "Pil gelap, label melebar di tab aktif", ["dynamic-island", "pill", "pil"]),
    ("segmented", "Segmented", "Kontrol segmen ala iOS", ["segment", "ios-segmented", "switch"]),
    ("neon", "Neon", "Glow menyala di tab aktif", ["glow", "cyber"]),
    ("ink", "Ink Bar", "Bar datar bergaris atas, label kapital kecil, ikon aktif naik (gaya Mori)", ["mori", "mori-bar", "kertas", "paper"]),
    ("classic", "Classic", "Bar klasik, label hanya di tab aktif", ["m2", "material2", "standar", "default"]),
]

CORNERS = [
    ("round", "Round", "Radius dari tema", ["bulat", "default", "rounded"]),
    ("squircle", "Squircle", "Sudut superelips, lebih besar", ["super", "ios-corner"]),
    ("modern", "Modern", "Sudut 10px (preset Mori)", ["10px", "moderen"]),
    ("soft", "Soft", "Sudut 20px (preset Mori 'round')", ["20px", "lembut"]),
    ("pill", "Pill", "Kapsul penuh", ["kapsul", "capsule"]),
    ("cut", "Cut", "Sudut terpotong", ["potong", "bevel", "chamfer"]),
    ("sharp", "Sharp", "Hampir siku", ["siku", "kotak", "square"]),
]

# bg "auto" = ikut motif tema
BGS = [
    ("auto", "Otomatis", "Ikut motif tema", ["tema", "default"]),
    ("mesh", "Mesh", "Gumpalan warna liquid", ["liquid", "blob"]),
    ("galaxy", "Galaxy", "Bintang berkelip + bintang jatuh", ["bintang", "stars", "kosmik", "space", "angkasa", "constellation"]),
    ("petals", "Kelopak", "Kelopak/daun berjatuhan", ["sakura", "daun", "leaves", "petal"]),
    ("rain", "Hujan", "Hujan turun deras", ["hujan", "gerimis", "drizzle"]),
    ("snow", "Salju", "Salju turun pelan", ["salju", "es", "winter"]),
    ("fireflies", "Kunang-kunang", "Titik cahaya melayang acak", ["kunang", "kunang-kunang", "firefly"]),
    ("orbs", "Orbs", "Bola cahaya lembut mengambang", ["particles", "partikel", "ambient", "bola"]),
    ("hearts", "Hati", "Hati melayang naik", ["love", "heart", "cinta"]),
    ("bubbles", "Gelembung", "Gelembung naik", ["bubble", "boba", "busa"]),
    ("clouds", "Awan", "Awan berarak", ["cloud", "marshmallow"]),
    ("waves", "Ombak", "Gelombang laut berlapis", ["laut", "ocean", "samudra", "wave"]),
    ("scales", "Sisik", "Pola sisik berkilau", ["sisik-ular", "scale", "naga"]),
    ("batik", "Batik", "Pola batik bergeser pelan", ["kawung", "parang"]),
    ("embers", "Bara", "Percikan api naik", ["api", "fire", "sparks", "percikan"]),
    ("fruit", "Buah", "Buah-buahan melayang", ["buah", "fruits", "emoji"]),
    ("gradient", "Gradien", "Gradien statis", ["gradasi", "linear"]),
    ("solid", "Polos", "Warna latar polos", ["polos", "oled", "hitam"]),
    ("photo", "Foto", "Foto buatan sendiri sebagai latar", ["gambar", "image", "upload", "wallpaper", "foto-kustom"]),
]

LOADERS = [
    ("google-dots", "Google Dots", "4 titik warna melompat", ["gdots", "dots", "titik", "google"]),
    ("google-spinner", "Google Spinner", "Busur 4 warna berputar", ["gspinner", "material-spinner", "circular"]),
    ("ig-ring", "IG Ring", "Cincin gradien senja berputar", ["instagram", "ig", "story", "cincin"]),
    ("fb-skeleton", "FB Skeleton", "Kerangka shimmer avatar + baris teks", ["facebook", "fb", "skeleton", "shimmer"]),
    ("yt-bar", "YT Bar", "Bilah progres merah di atas", ["youtube", "yt", "bar", "progress"]),
    ("wa-typing", "WA Typing", "Tiga titik mengetik dalam gelembung", ["whatsapp", "wa", "typing", "ngetik"]),
    ("tg-arc", "TG Arc", "Satu busur biru berputar", ["telegram", "tg", "arc", "busur"]),
    ("spotify-eq", "Spotify EQ", "Equalizer 4 batang", ["spotify", "eq", "equalizer", "musik"]),
    ("tiktok-dots", "TikTok Dots", "Dua titik cyan/merah bertukar", ["tiktok", "tt", "duo"]),
    ("ios-ticks", "iOS Ticks", "12 garis memudar berputar", ["ios", "ticks", "apple", "garis"]),
    ("pulse-ring", "Pulse Ring", "Cincin berdenyut keluar", ["pulse", "denyut", "ripple-ring"]),
    ("orbit", "Orbit", "Planet mengorbit titik pusat", ["planet", "mengorbit"]),
    ("galaxy-swirl", "Galaxy Swirl", "Pusaran galaksi berputar", ["galaxy", "spiral", "pusaran", "kosmik"]),
    ("heartbeat", "Heartbeat", "Hati berdetak", ["heart", "hati", "detak"]),
    ("fruit-bounce", "Fruit Bounce", "Tiga buah memantul", ["fruit", "buah", "bounce"]),
    ("wave-dots", "Wave Dots", "Lima titik bergelombang", ["wave", "gelombang", "titik-gelombang"]),
]

LOTTIES = [
    ("heart-pop", "Heart Pop", "Hati meletup + percikan", ["love-pop", "like", "suka"]),
    ("check-success", "Check Success", "Centang sukses menggambar diri", ["success", "centang", "berhasil", "ok"]),
    ("error-shake", "Error Shake", "Silang merah bergetar", ["error", "gagal", "silang"]),
    ("star-burst", "Star Burst", "Bintang meledak radial", ["burst", "bintang", "ledakan"]),
    ("confetti", "Confetti", "Konfeti jatuh berwarna", ["konfeti", "perayaan", "party"]),
    ("sparkle-twinkle", "Sparkle Twinkle", "Kilau berkelip bergantian", ["sparkle", "kilau", "twinkle"]),
    ("loading-orbit", "Loading Orbit", "Tiga titik mengorbit", ["orbit-loader", "memuat"]),
    ("bubble-rise", "Bubble Rise", "Gelembung naik", ["bubble", "gelembung"]),
    ("upload-arrow", "Upload Arrow", "Panah unggah memantul", ["upload", "unggah", "panah"]),
    ("petal-fall", "Petal Fall", "Kelopak jatuh meliuk", ["petal", "kelopak", "sakura"]),
    ("ripple", "Ripple", "Tiga riak berurutan", ["riak", "air", "water"]),
    ("heartbeat", "Heartbeat", "Hati berdenyut loop", ["detak", "pulse-heart"]),
]

GLASS = [("off", "Off", "Tanpa blur, kartu solid", ["mati", "none", "solid"]),
         ("subtle", "Subtle", "Alpha .92 + blur 8px (web)", ["halus", "tipis"]),
         ("deep", "Deep", "Alpha .84 + blur 14px (web)", ["dalam", "tebal"])]

MOTIONS = [("premium", "Premium", "Semua animasi aktif", ["penuh", "full"]),
           ("calm", "Calm", "Animasi dikurangi", ["tenang", "lite", "hemat"]),
           ("off", "Off", "Tanpa animasi", ["mati", "none", "nonaktif", "reduced"])]
MODES = [("system", "Sistem", "Ikuti sistem", ["auto", "otomatis"]),
         ("light", "Terang", "Mode terang", ["siang", "putih"]),
         ("dark", "Gelap", "Mode gelap", ["malam", "hitam"])]
TARGETS = [("native", "Native (Compose)", "APK Kotlin + Jetpack Compose murni", ["apk", "kotlin", "compose", "android"]),
           ("css", "CSS murni", "Hanya CSS + atribut data-*, tanpa JS", ["pure-css", "stylesheet"]),
           ("css-first", "CSS-first", "CSS sebagai sumber token, JS opsional", ["cssfirst", "web", "pwa"]),
           ("semi", "Semi (Hybrid)", "Shell Compose + WebView CSS lewat bridge", ["hybrid", "webview", "capacitor"])]
DENSITIES = [("compact", "Compact", "Rapat", ["rapat", "padat"]),
             ("comfortable", "Comfortable", "Standar", ["normal", "default"]),
             ("spacious", "Spacious", "Lega", ["lega", "longgar"])]
FONTS = [("system", "Sistem", "Font bawaan perangkat", ["default", "sans"]),
         ("inter", "Inter", "Inter (perlu dimuat sendiri)", ["inter-font"]),
         ("jakarta", "Plus Jakarta Sans", "Plus Jakarta Sans (perlu dimuat sendiri)", ["plus-jakarta", "plusjakarta"]),
         ("display", "Outfit Display", "Outfit - font tampilan Mori (perlu dimuat sendiri)", ["outfit", "judul"]),
         ("serif", "Serif", "Berkait", ["klasik", "berkait"]),
         ("mono", "Mono", "Monospace / Space Mono", ["monospace", "kode", "code", "space-mono"]),
         ("rounded", "Rounded", "Sans membulat", ["bulat", "ui-rounded"]),
         ("handwriting", "Tulisan tangan", "Cursive", ["cursive", "tulisan", "handwrite"])]

# paket kombinasi: /pack <id> atau cukup /<id>
PACKS = [
    ("galaxy-night", "Galaxy Night", ["galaksi", "galaxy-pack", "malam-bintang"],
     dict(theme="kosmik", mode="dark", surface="glass", tab="glass-float", bg="galaxy", loader="galaxy-swirl", corner="round")),
    ("cute-pop", "Cute Pop", ["cute-pack", "imut", "kawaii"],
     dict(theme="cute", mode="light", surface="clay", tab="island", bg="hearts", loader="heartbeat", corner="pill")),
    ("candy", "Candy", ["permen", "cuty-pack"],
     dict(theme="cuty", mode="light", surface="clay", tab="3d", bg="bubbles", loader="tiktok-dots", corner="squircle")),
    ("laut-selatan", "Laut Selatan", ["roro-kidul-pack", "samudra-selatan", "kidul"],
     dict(theme="rorokidul", mode="dark", surface="glass", tab="dock", bg="waves", loader="orbit", corner="round")),
    ("sisik-emas", "Sisik Emas", ["blorong-pack", "sisik"],
     dict(theme="blorong", mode="dark", surface="outline", tab="underline", bg="scales", loader="pulse-ring", corner="cut")),
    ("fruit-market", "Fruit Market", ["buah-pack", "pasar-buah", "fruit-salad"],
     dict(theme="strawberry", mode="light", surface="clay", tab="segmented", bg="fruit", loader="fruit-bounce", corner="squircle")),
    ("material-you", "Material You", ["material", "m3", "you", "materialyou"],
     dict(theme="material3", mode="system", surface="material-you", tab="material-you", bg="gradient", loader="google-spinner", corner="round")),
    ("3d-toy", "3D Toy", ["3d", "three-d", "toy", "mainan"],
     dict(theme="photos", mode="light", surface="3d", tab="3d", bg="solid", loader="google-dots", corner="squircle")),
    ("clear-photo", "Clear Photo", ["transparan-foto", "foto-bening", "wallpaper-pack"],
     dict(theme="clearglass", mode="dark", surface="transparent", tab="island", bg="photo", loader="ios-ticks", corner="pill", alpha="0.18")),
    ("cyber-neon", "Cyber Neon", ["neon-pack", "cyber"],
     dict(theme="cyberpunk", mode="dark", surface="neon", tab="neon", bg="galaxy", loader="spotify-eq", corner="cut")),
    ("minimal-oled", "Minimal OLED", ["oled", "hemat", "minimal-pack"],
     dict(theme="midnight", mode="dark", surface="flat", tab="underline", bg="solid", loader="yt-bar", corner="sharp", motion="calm")),
    ("mori", "Mori Ink", ["mori-ink", "mori-theme", "tinta"],
     dict(theme="mori", mode="system", surface="glass", glass="subtle", tab="ink", corner="sharp", bg="galaxy", font="display",
          bgBright="150", bgSpeed="100", textSize="small")),
    ("social-feel", "Social Feel", ["sosmed", "feed"],
     dict(theme="photos", mode="light", surface="glass", tab="classic", bg="mesh", loader="ig-ring", corner="round")),
]

# domain perintah -> (kunci state, daftar item). Alias domain agar /material tab you bisa dipahami.
DOMAINS = {
    "theme": dict(key="theme", aliases=["tema", "skin", "warna-tema"]),
    "mode": dict(key="mode", aliases=["gelap-terang", "dark-mode"]),
    "surface": dict(key="surface", aliases=["kartu", "card", "cards", "permukaan"]),
    "tab": dict(key="tab", aliases=["tabs", "nav", "navbar", "navigasi", "bottom-nav", "bar"]),
    "corner": dict(key="corner", aliases=["sudut", "corners", "shape", "bentuk"]),
    "bg": dict(key="bg", aliases=["background", "latar", "wallpaper", "backdrop"]),
    "loader": dict(key="loader", aliases=["loading", "memuat", "spinner", "progress"]),
    "lottie": dict(key="lottie", aliases=["animasi", "anim", "animation", "motion-json"]),
    "motion": dict(key="motion", aliases=["gerak", "animasi-level"]),
    "target": dict(key="target", aliases=["output", "platform", "build"]),
    "glass": dict(key="glass", aliases=["level-kaca", "glassmorphism", "kaca-level"]),
    "density": dict(key="density", aliases=["kepadatan", "spacing"]),
    "font": dict(key="font", aliases=["huruf", "typeface", "tipografi"]),
}

# perintah bernilai bebas
VALUE_COMMANDS = [
    ("accent", ["aksen", "color", "warna"], "/accent #ff4081", "Ganti warna aksen (hex atau nama: merah, biru, hijau, ungu, pink, emas...)"),
    ("radius", ["r", "bulatan"], "/radius 28", "Radius sudut dalam dp/px (0-48)"),
    ("alpha", ["opacity", "transparansi", "tembus"], "/alpha 0.4", "Transparansi kartu 0.05-0.96 (atau 40%)"),
    ("grid", ["kolom", "columns"], "/grid 4", "Jumlah kolom grid 2-6"),
    ("labels", ["label", "navlabels"], "/labels off", "Tampilkan label tab on/off"),
    ("dim", ["gelapkan", "overlay"], "/dim 0.35", "Peredupan foto latar 0-0.9"),
    ("blur", ["buram"], "/blur 12", "Blur foto latar 0-40 (hanya foto)"),
    ("animbg", ["animated-bg", "bg-anim"], "/animbg on", "Animasi latar on/off"),
    ("speed", ["kecepatan", "bgspeed"], "/speed 100", "Kecepatan partikel latar 30-200 (%)"),
    ("brightness", ["bright", "kecerahan"], "/brightness 150", "Kecerahan partikel latar 20-200 (%)"),
    ("textsize", ["ukuran-teks", "fontsize", "teks"], "/textsize medium", "Ukuran teks: small | medium | large"),
    ("engine", ["mesin"], "/engine canvas", "Mesin partikel web: css (ringan) | canvas (interaktif, sentuhan menolak partikel)"),
]

UTILITY_COMMANDS = [
    ("pack", "/pack galaxy-night", "Terapkan paket kombinasi (atau cukup /galaxy-night)"),
    ("list", "/list tab", "Daftar item. Tanpa argumen = ringkasan semua domain"),
    ("random", "/random", "Acak tema + preset"),
    ("reset", "/reset", "Kembali ke bawaan Nexora"),
    ("export", "/export json", "Ekspor state (json | css | kotlin)"),
    ("install", "/install native", "Buat rencana instal untuk AI (native | css | css-first | semi)"),
    ("help", "/help", "Tampilkan bantuan"),
]

NAMED_COLORS = {
    "merah": "#DC2626", "red": "#DC2626", "biru": "#2563EB", "blue": "#2563EB", "hijau": "#16A34A", "green": "#16A34A",
    "ungu": "#7C3AED", "purple": "#7C3AED", "pink": "#DB2777", "emas": "#B45309", "gold": "#B45309", "oranye": "#EA580C",
    "orange": "#EA580C", "kuning": "#A16207", "yellow": "#A16207", "cyan": "#0E7490", "tosca": "#0F766E", "teal": "#0F766E",
    "coklat": "#92400E", "brown": "#92400E", "hitam": "#111827", "abu": "#475569", "gray": "#475569",
}
