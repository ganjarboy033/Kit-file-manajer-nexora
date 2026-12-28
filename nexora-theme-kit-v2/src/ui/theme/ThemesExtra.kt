// GENERATED oleh tools/generate.py - jangan edit manual.
package com.nexoracloud.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.nexoracloud.app.ui.presets.BgKind

private fun xc(rgb: Long) = Color(0xFF000000L or rgb)
private fun xpal(bg: Long, surface: Long, variant: Long, text: Long, muted: Long, m1: Long, m2: Long, m3: Long) =
    Palette(xc(bg), xc(surface), xc(variant), xc(text), xc(muted), xc(m1), xc(m2), xc(m3))

/** Metadata tema: kategori, motif latar bawaan, saran transparansi kartu, daftar emoji buah. */
data class ThemeMeta(
    val category: String,
    val motif: BgKind,
    val suggestedAlpha: Float?,
    val fruits: List<String>,
    /** Aksen mode gelap eksplisit (mis. Mori). null = aksen terang 28% ke putih seperti tema asli. */
    val accentDark: Long? = null,
)

/** Tema tambahan. Palet light/dark diturunkan dari seed dan sudah diuji kontrasnya oleh generator. */
val ExtraThemePacks: List<ThemePack> = listOf(
    ThemePack(
        UiThemeId.KOSMIK, "Kosmik", "Ungu angkasa dalam", xc(0x6D28D9), 28,
        light = xpal(0xEDE8FF, 0xF8F7FF, 0xE0D8FF, 0x0C0919, 0x625E70, 0xDDD6FE, 0xBFDBFE, 0xF5D0FE),
        dark = xpal(0x0C0919, 0x15102B, 0x201842, 0xF6F4FF, 0x8A8895, 0x2E2362, 0x223F62, 0x562362),
    ),
    ThemePack(
        UiThemeId.NEBULA, "Nebula", "Kabut magenta-cyan", xc(0xA21CAF), 30,
        light = xpal(0xF6EEFF, 0xFCF9FF, 0xF0E1FE, 0x130D19, 0x696370, 0xF0ABFC, 0x67E8F9, 0xA5B4FC),
        dark = xpal(0x130D19, 0x21162B, 0x322242, 0xFBF6FF, 0x908B95, 0x582361, 0x245A61, 0x232E61),
    ),
    ThemePack(
        UiThemeId.ANDROMEDA, "Andromeda", "Indigo galaksi spiral", xc(0x4338CA), 28,
        light = xpal(0xE9EAFD, 0xF7F7FE, 0xDADAFC, 0x0A0A18, 0x5F5F6F, 0xC7D2FE, 0x93C5FD, 0xDDD6FE),
        dark = xpal(0x0A0A18, 0x111129, 0x1A1B3F, 0xF4F4FE, 0x888894, 0x222F62, 0x224062, 0x2E2362),
    ),
    ThemePack(
        UiThemeId.SUPERNOVA, "Supernova", "Ledakan jingga-merah bintang", xc(0xC2410C), 26,
        light = xpal(0xFEEBDE, 0xFFF8F3, 0xFEDDC7, 0x190B02, 0x706056, 0xFDBA74, 0xFCA5A5, 0xFDE68A),
        dark = xpal(0x190B02, 0x2A1404, 0x411E06, 0xFFF5EF, 0x958982, 0x634322, 0x612323, 0x625622),
    ),
    ThemePack(
        UiThemeId.BIMASAKTI, "Bima Sakti", "Pita susu bintang malam", xc(0x1D4ED8), 28,
        light = xpal(0xE4E8FA, 0xF5F7FD, 0xD0D8F6, 0x060916, 0x636776, 0xBFDBFE, 0xFDE68A, 0xC4B5FD),
        dark = xpal(0x060916, 0x0A0F25, 0x0F1839, 0xF1F4FC, 0x858892, 0x223F62, 0x625622, 0x302362),
    ),
    ThemePack(
        UiThemeId.ECLIPSE, "Eklips", "Hitam pekat, korona emas", xc(0x92400E), 26,
        light = xpal(0xECEBEA, 0xF8F8F8, 0xDFDDDC, 0x0C0B0B, 0x616060, 0xFDE68A, 0xFCD34D, 0xE7E5E4),
        dark = xpal(0x000000, 0x0C0A09, 0x1C1917, 0xF6F5F5, 0x858484, 0x625622, 0x625322, 0x5B3A29),
    ),
    ThemePack(
        UiThemeId.STARDUST, "Stardust", "Debu bintang berkilau", xc(0x7E22CE), 30,
        light = xpal(0xF3E7FE, 0xFBF6FF, 0xEAD6FD, 0x110819, 0x675D70, 0xE9D5FF, 0xFBCFE8, 0xBAE6FD),
        dark = xpal(0x110819, 0x1D0E2A, 0x2C1640, 0xF9F3FE, 0x8E8795, 0x412163, 0x5E2646, 0x234C62),
    ),
    ThemePack(
        UiThemeId.PULSAR, "Pulsar", "Cyan neon berdenyut", xc(0x0E7490), 26,
        light = xpal(0xDCF5F9, 0xF3FBFD, 0xC3EDF5, 0x011215, 0x54686C, 0xA5F3FC, 0x67E8F9, 0x818CF8),
        dark = xpal(0x011215, 0x011F24, 0x022F37, 0xEEFAFC, 0x818F92, 0x235B61, 0x245A61, 0x252A60),
    ),
    ThemePack(
        UiThemeId.CUTE, "Cute", "Pink pastel manis", xc(0xBE185D), 36,
        light = xpal(0xFEF3F9, 0xFFFBFD, 0xFEEAF5, 0x191115, 0x70676C, 0xFECDD3, 0xFBCFE8, 0xE9D5FF),
        dark = xpal(0x191115, 0x2A1D24, 0x412C37, 0xFFF9FC, 0x958E92, 0x62222A, 0x5E2646, 0x412163),
    ),
    ThemePack(
        UiThemeId.CUTY, "Cuty Candy", "Permen bubblegum riang", xc(0x7E22CE), 40,
        light = xpal(0xFDF3FF, 0xFEFBFF, 0xFBEBFE, 0x181119, 0x6F6770, 0xFED7AA, 0xBAE6FD, 0xFBCFE8),
        dark = xpal(0x181119, 0x291D2B, 0x3E2C42, 0xFEF9FF, 0x948E95, 0x634522, 0x234C62, 0x5E2646),
    ),
    ThemePack(
        UiThemeId.BOBA, "Boba", "Susu teh dan mutiara", xc(0x92400E), 32,
        light = xpal(0xF9F4EF, 0xFDFBF9, 0xF5EDE3, 0x15120E, 0x6C6864, 0xFDE6C8, 0xE7D3B8, 0xFBD5D5),
        dark = xpal(0x15120E, 0x241E17, 0x382F24, 0xFCFAF7, 0x928F8C, 0x614623, 0x5B4629, 0x5E2727),
    ),
    ThemePack(
        UiThemeId.MARSHMALLOW, "Marshmallow", "Putih empuk berawan", xc(0x3B63D9), 36,
        light = xpal(0xF6F9FF, 0xFCFDFF, 0xF0F5FF, 0x131519, 0x696C70, 0xDBEAFE, 0xFBCFE8, 0xFEF3C7),
        dark = xpal(0x131519, 0x20252B, 0x323842, 0xFBFCFF, 0x909295, 0x233E62, 0x5E2646, 0x625522),
    ),
    ThemePack(
        UiThemeId.ROROKIDUL, "Nyi Roro Kidul", "Samudra selatan zamrud dan emas", xc(0x047857), 30,
        light = xpal(0xDEF5ED, 0xF3FCF9, 0xC6EEE1, 0x02120D, 0x566862, 0xA7F3D0, 0x99F6E4, 0xFDE68A),
        dark = xpal(0x02130E, 0x072019, 0x0D2E24, 0xEEFAF6, 0x81908B, 0x0B6B50, 0x115E59, 0x7A5A12),
    ),
    ThemePack(
        UiThemeId.BLORONG, "Nyi Blorong", "Sisik ular emas dan marun", xc(0x9F1239), 26,
        light = xpal(0xEDDFDF, 0xF9F4F4, 0xE0C9C9, 0x0D0303, 0x6B5F5F, 0xFCD34D, 0x6EE7B7, 0xFDA4AF),
        dark = xpal(0x12060A, 0x1F0C12, 0x2E1219, 0xF6EFEF, 0x8D8486, 0x7A5A12, 0x0F5B45, 0x7F1D3A),
    ),
    ThemePack(
        UiThemeId.BATIKSOGAN, "Batik Sogan", "Cokelat soga dan emas keraton", xc(0x7C4A1E), 22,
        light = xpal(0xF2E9DC, 0xFAF7F3, 0xE8D9C3, 0x100A01, 0x665F54, 0xE7D3B0, 0xF3E3C3, 0xD6B88A),
        dark = xpal(0x100A01, 0x1B1101, 0x2A1902, 0xF8F4EE, 0x8D8881, 0x5B4929, 0x5B4B29, 0x5B4829),
    ),
    ThemePack(
        UiThemeId.WAYANG, "Wayang Malam", "Siluet gelap, lampu blencong", xc(0x9A3412), 24,
        light = xpal(0xECE3DD, 0xF8F5F3, 0xDFCFC5, 0x0C0501, 0x6A625D, 0xFDBA74, 0xFDE047, 0xD6D3D1),
        dark = xpal(0x0E0805, 0x1A100A, 0x271810, 0xF6F1EE, 0x8B8683, 0x634322, 0x635822, 0x5B3D29),
    ),
    ThemePack(
        UiThemeId.STRAWBERRY, "Stroberi", "Merah manis segar", xc(0xBE123C), 32,
        light = xpal(0xFEEBEE, 0xFFF8F9, 0xFEDDE2, 0x190B0D, 0x706063, 0xFECDD3, 0xFCA5A5, 0xFBCFE8),
        dark = xpal(0x190B0D, 0x2B1317, 0x411D23, 0xFFF5F6, 0x95898B, 0x62222A, 0x612323, 0x5E2646),
    ),
    ThemePack(
        UiThemeId.MANGO, "Mangga", "Kuning-jingga tropis", xc(0xB45309), 32,
        light = xpal(0xFEF6E0, 0xFFFCF4, 0xFEF0CA, 0x191304, 0x706958, 0xFDE68A, 0xFDBA74, 0xBEF264),
        dark = xpal(0x191304, 0x2B2006, 0x413209, 0xFFFBF0, 0x959083, 0x625622, 0x634322, 0x4A5E26),
    ),
    ThemePack(
        UiThemeId.WATERMELON, "Semangka", "Merah-hijau segar", xc(0xBE1D4E), 32,
        light = xpal(0xFEEBEE, 0xFFF8F9, 0xFEDDE2, 0x190B0D, 0x706063, 0xFCA5A5, 0xBBF7D0, 0xFBCFE8),
        dark = xpal(0x190B0D, 0x2B1317, 0x411D23, 0xFFF5F6, 0x95898B, 0x612323, 0x285C3A, 0x5E2646),
    ),
    ThemePack(
        UiThemeId.LEMON, "Lemon", "Kuning asam cerah", xc(0x8A5A00), 30,
        light = xpal(0xFEF8DE, 0xFFFCF3, 0xFEF3C7, 0x191402, 0x706B56, 0xFEF08A, 0xBEF264, 0xFDE68A),
        dark = xpal(0x191402, 0x2B2304, 0x413505, 0xFFFBEF, 0x959182, 0x635B22, 0x4A5E26, 0x625622),
    ),
    ThemePack(
        UiThemeId.BLUEBERRY, "Blueberry", "Biru keunguan pekat", xc(0x3730A3), 30,
        light = xpal(0xE9EAFD, 0xF7F7FE, 0xDADAFC, 0x0A0A18, 0x5F5F6F, 0xC7D2FE, 0xDDD6FE, 0xBFDBFE),
        dark = xpal(0x0A0A18, 0x111129, 0x1A1B3F, 0xF4F4FE, 0x888894, 0x222F62, 0x2E2362, 0x223F62),
    ),
    ThemePack(
        UiThemeId.GRAPE, "Anggur", "Ungu manis berembun", xc(0x7E22CE), 30,
        light = xpal(0xF3E7FE, 0xFBF6FF, 0xEAD6FD, 0x110819, 0x675D70, 0xE9D5FF, 0xDDD6FE, 0xFBCFE8),
        dark = xpal(0x110819, 0x1D0E2A, 0x2C1640, 0xF9F3FE, 0x8E8795, 0x412163, 0x2E2362, 0x5E2646),
    ),
    ThemePack(
        UiThemeId.ORANGE, "Jeruk", "Jingga segar", xc(0xC2410C), 30,
        light = xpal(0xFEF0E4, 0xFFFAF5, 0xFEE5D0, 0x190F06, 0x70655A, 0xFED7AA, 0xFDE68A, 0xFECACA),
        dark = xpal(0x190F06, 0x2B190A, 0x412610, 0xFFF7F1, 0x958C85, 0x634522, 0x625622, 0x622222),
    ),
    ThemePack(
        UiThemeId.AVOCADO, "Alpukat", "Hijau lembut berlemak", xc(0x3F6212), 30,
        light = xpal(0xEEF8DE, 0xF9FCF3, 0xE1F3C7, 0x0D1402, 0x636B56, 0xD9F99D, 0xBBF7D0, 0xFEF08A),
        dark = xpal(0x0D1402, 0x162304, 0x223506, 0xF6FBEF, 0x8B9182, 0x4B6025, 0x285C3A, 0x635B22),
    ),
    ThemePack(
        UiThemeId.DRAGONFRUIT, "Buah Naga", "Magenta cerah, biji hitam", xc(0xA21CAF), 32,
        light = xpal(0xFCECFE, 0xFEF8FF, 0xF9DFFE, 0x170C19, 0x6E6170, 0xFBCFE8, 0xF5D0FE, 0xD9F99D),
        dark = xpal(0x170C19, 0x27152A, 0x3C1F41, 0xFDF6FF, 0x938A95, 0x5E2646, 0x562362, 0x4B6025),
    ),
    ThemePack(
        UiThemeId.CLEARGLASS, "Transparan", "Kaca bening, foto tetap terlihat", xc(0x1D4ED8), 28,
        light = xpal(0xF0F2F5, 0xFAFAFB, 0xE5E9EE, 0x0F1012, 0x656668, 0xFFFFFF, 0xDBEAFE, 0xE0E7FF),
        dark = xpal(0x0F1012, 0x191C1F, 0x262A30, 0xF8F9FA, 0x8D8E8F, 0x5B2929, 0x233E62, 0x213063),
    ),
    ThemePack(
        UiThemeId.FROSTED, "Frosted", "Kaca buram putih susu", xc(0x0369A1), 28,
        light = xpal(0xF8F9FB, 0xFCFDFE, 0xF3F5F8, 0x141516, 0x6B6C6D, 0xF8FAFC, 0xE0F2FE, 0xEDE9FE),
        dark = xpal(0x141516, 0x232426, 0x35373A, 0xFBFCFD, 0x919293, 0x29425B, 0x234961, 0x302461),
    ),
    ThemePack(
        UiThemeId.CYBERPUNK, "Cyberpunk", "Neon pink-cyan di malam kota", xc(0xBE185D), 20,
        light = xpal(0xDDF2FC, 0xF3FAFE, 0xC5E9FA, 0x011017, 0x55666E, 0xF9A8D4, 0x67E8F9, 0xFDE047),
        dark = xpal(0x070712, 0x0E0E22, 0x171734, 0xEEF9FD, 0x848A91, 0x9D174D, 0x0E7490, 0x4C1D95),
    ),
    ThemePack(
        UiThemeId.MATCHA, "Matcha", "Hijau teh lembut", xc(0x4D7C0F), 28,
        light = xpal(0xEEF3EF, 0xF9FBF9, 0xE1EAE3, 0x0D110E, 0x636764, 0xD9F99D, 0xFEF3C7, 0xBBF7D0),
        dark = xpal(0x0D110E, 0x161D18, 0x222C24, 0xF6F9F7, 0x8B8E8C, 0x4B6025, 0x625522, 0x285C3A),
    ),
    ThemePack(
        UiThemeId.SAMUDRA, "Samudra", "Biru laut dalam", xc(0x0369A1), 28,
        light = xpal(0xE3F6FE, 0xF5FCFF, 0xCFEFFD, 0x061319, 0x5A6970, 0xBAE6FD, 0xA5F3FC, 0xC7D2FE),
        dark = xpal(0x061319, 0x0A202A, 0x0F3140, 0xF1FAFF, 0x859095, 0x234C62, 0x235B61, 0x222F62),
    ),
    ThemePack(
        UiThemeId.MORI, "Mori Ink", "Kertas krem & tinta hitam, sudut tajam", xc(0x1A1917), 4,
        light = xpal(0xFFFBF2, 0xF7F3E9, 0xE9E3D3, 0x1A1917, 0x6E6A64, 0xF3EDDC, 0xEAE3D0, 0xF7F1E2),
        dark = xpal(0x141416, 0x1E1E22, 0x26262B, 0xF8F8FA, 0x94949E, 0x22222A, 0x1B1B20, 0x2A2A32),
    ),
)

val ThemeMetas: Map<UiThemeId, ThemeMeta> = mapOf(
    UiThemeId.LIQUID to ThemeMeta("core", BgKind.MESH, null, emptyList(), null),
    UiThemeId.PHOTOS to ThemeMeta("core", BgKind.MESH, null, emptyList(), null),
    UiThemeId.MATERIAL3 to ThemeMeta("core", BgKind.MESH, null, emptyList(), null),
    UiThemeId.AURORA to ThemeMeta("core", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.SAKURA to ThemeMeta("core", BgKind.PETALS, null, emptyList(), null),
    UiThemeId.MIDNIGHT to ThemeMeta("core", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.FOREST to ThemeMeta("core", BgKind.PETALS, null, emptyList(), null),
    UiThemeId.SUNSET to ThemeMeta("core", BgKind.MESH, null, emptyList(), null),
    UiThemeId.KOSMIK to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.NEBULA to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.ANDROMEDA to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.SUPERNOVA to ThemeMeta("galaxy", BgKind.EMBERS, null, emptyList(), null),
    UiThemeId.BIMASAKTI to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.ECLIPSE to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.STARDUST to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.PULSAR to ThemeMeta("galaxy", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.CUTE to ThemeMeta("cute", BgKind.HEARTS, null, emptyList(), null),
    UiThemeId.CUTY to ThemeMeta("cute", BgKind.BUBBLES, null, emptyList(), null),
    UiThemeId.BOBA to ThemeMeta("cute", BgKind.BUBBLES, null, emptyList(), null),
    UiThemeId.MARSHMALLOW to ThemeMeta("cute", BgKind.CLOUDS, null, emptyList(), null),
    UiThemeId.ROROKIDUL to ThemeMeta("nusantara", BgKind.WAVES, null, emptyList(), null),
    UiThemeId.BLORONG to ThemeMeta("nusantara", BgKind.SCALES, null, emptyList(), null),
    UiThemeId.BATIKSOGAN to ThemeMeta("nusantara", BgKind.BATIK, null, emptyList(), null),
    UiThemeId.WAYANG to ThemeMeta("nusantara", BgKind.EMBERS, null, emptyList(), null),
    UiThemeId.STRAWBERRY to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🍓", "🌸", "🍒"), null),
    UiThemeId.MANGO to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🥭", "🍋", "🍊"), null),
    UiThemeId.WATERMELON to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🍉", "🍏", "🍓"), null),
    UiThemeId.LEMON to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🍋", "🌼", "🍏"), null),
    UiThemeId.BLUEBERRY to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🫐", "🍇", "❄️"), null),
    UiThemeId.GRAPE to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🍇", "🫐", "🌸"), null),
    UiThemeId.ORANGE to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🍊", "🍋", "🌼"), null),
    UiThemeId.AVOCADO to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🥑", "🥬", "🍋"), null),
    UiThemeId.DRAGONFRUIT to ThemeMeta("fruit", BgKind.FRUIT, null, listOf("🥝", "🌸", "🍓"), null),
    UiThemeId.CLEARGLASS to ThemeMeta("transparent", BgKind.MESH, 0.18f, emptyList(), null),
    UiThemeId.FROSTED to ThemeMeta("transparent", BgKind.MESH, 0.42f, emptyList(), null),
    UiThemeId.CYBERPUNK to ThemeMeta("other", BgKind.GALAXY, null, emptyList(), null),
    UiThemeId.MATCHA to ThemeMeta("other", BgKind.PETALS, null, emptyList(), null),
    UiThemeId.SAMUDRA to ThemeMeta("other", BgKind.BUBBLES, null, emptyList(), null),
    UiThemeId.MORI to ThemeMeta("mori", BgKind.GALAXY, null, emptyList(), 0xF8F8FA),
)

fun metaFor(id: UiThemeId): ThemeMeta = ThemeMetas[id] ?: ThemeMeta("core", BgKind.MESH, null, emptyList(), null)
