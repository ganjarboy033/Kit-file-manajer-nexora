// GENERATED oleh tools/generate.py - jangan edit manual.
package com.nexoracloud.app.ui.theme

/** Semua ID tema (8 asli + tambahan). Disimpan lewat nama enum. */
enum class UiThemeId(val slug: String) {
    LIQUID("liquid"),
    PHOTOS("photos"),
    MATERIAL3("material3"),
    AURORA("aurora"),
    SAKURA("sakura"),
    MIDNIGHT("midnight"),
    FOREST("forest"),
    SUNSET("sunset"),
    KOSMIK("kosmik"),
    NEBULA("nebula"),
    ANDROMEDA("andromeda"),
    SUPERNOVA("supernova"),
    BIMASAKTI("bimasakti"),
    ECLIPSE("eclipse"),
    STARDUST("stardust"),
    PULSAR("pulsar"),
    CUTE("cute"),
    CUTY("cuty"),
    BOBA("boba"),
    MARSHMALLOW("marshmallow"),
    ROROKIDUL("rorokidul"),
    BLORONG("blorong"),
    BATIKSOGAN("batiksogan"),
    WAYANG("wayang"),
    STRAWBERRY("strawberry"),
    MANGO("mango"),
    WATERMELON("watermelon"),
    LEMON("lemon"),
    BLUEBERRY("blueberry"),
    GRAPE("grape"),
    ORANGE("orange"),
    AVOCADO("avocado"),
    DRAGONFRUIT("dragonfruit"),
    CLEARGLASS("clearglass"),
    FROSTED("frosted"),
    CYBERPUNK("cyberpunk"),
    MATCHA("matcha"),
    SAMUDRA("samudra"),
    MORI("mori");

    companion object {
        fun fromSlug(s: String?): UiThemeId? = UiThemeId.entries.firstOrNull { it.slug == s }
    }
}
