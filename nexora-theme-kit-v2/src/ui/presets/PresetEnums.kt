// GENERATED oleh tools/generate.py - jangan edit manual.
package com.nexoracloud.app.ui.presets


/** Gaya permukaan kartu. */
enum class SurfaceStyle(val slug: String, val label: String) {
    GLASS("glass", "Liquid Glass"),
    MATERIAL_YOU("material-you", "Material You"),
    FLAT("flat", "Flat"),
    NEUMORPH("neumorph", "Neumorph"),
    THREE_D("3d", "3D Key"),
    OUTLINE("outline", "Outline"),
    CLAY("clay", "Clay"),
    TRANSPARENT("transparent", "Transparan"),
    SOLID("solid", "Solid"),
    NEON("neon", "Neon");

    companion object {
        fun fromSlug(s: String?): SurfaceStyle? = SurfaceStyle.entries.firstOrNull { it.slug == s }
    }
}

/** Gaya bar tab / navigasi bawah. */
enum class TabStyle(val slug: String, val label: String) {
    GLASS_FLOAT("glass-float", "Glass Float"),
    MATERIAL_YOU("material-you", "Material You"),
    THREE_D("3d", "3D Keys"),
    NEUMORPH("neumorph", "Neumorph"),
    UNDERLINE("underline", "Underline"),
    TOP_LINE("top-line", "Top Line"),
    DOCK("dock", "Dock"),
    ISLAND("island", "Island"),
    SEGMENTED("segmented", "Segmented"),
    NEON("neon", "Neon"),
    INK("ink", "Ink Bar"),
    CLASSIC("classic", "Classic");

    companion object {
        fun fromSlug(s: String?): TabStyle? = TabStyle.entries.firstOrNull { it.slug == s }
    }
}

/** Gaya sudut. */
enum class CornerStyle(val slug: String, val label: String) {
    ROUND("round", "Round"),
    SQUIRCLE("squircle", "Squircle"),
    MODERN("modern", "Modern"),
    SOFT("soft", "Soft"),
    PILL("pill", "Pill"),
    CUT("cut", "Cut"),
    SHARP("sharp", "Sharp");

    companion object {
        fun fromSlug(s: String?): CornerStyle? = CornerStyle.entries.firstOrNull { it.slug == s }
    }
}

/** Jenis latar. AUTO = ikut motif tema. */
enum class BgKind(val slug: String, val label: String) {
    AUTO("auto", "Otomatis"),
    MESH("mesh", "Mesh"),
    GALAXY("galaxy", "Galaxy"),
    PETALS("petals", "Kelopak"),
    RAIN("rain", "Hujan"),
    SNOW("snow", "Salju"),
    FIREFLIES("fireflies", "Kunang-kunang"),
    ORBS("orbs", "Orbs"),
    HEARTS("hearts", "Hati"),
    BUBBLES("bubbles", "Gelembung"),
    CLOUDS("clouds", "Awan"),
    WAVES("waves", "Ombak"),
    SCALES("scales", "Sisik"),
    BATIK("batik", "Batik"),
    EMBERS("embers", "Bara"),
    FRUIT("fruit", "Buah"),
    GRADIENT("gradient", "Gradien"),
    SOLID("solid", "Polos"),
    PHOTO("photo", "Foto");

    companion object {
        fun fromSlug(s: String?): BgKind? = BgKind.entries.firstOrNull { it.slug == s }
    }
}

/** Animasi loading. */
enum class LoaderKind(val slug: String, val label: String) {
    GOOGLE_DOTS("google-dots", "Google Dots"),
    GOOGLE_SPINNER("google-spinner", "Google Spinner"),
    IG_RING("ig-ring", "IG Ring"),
    FB_SKELETON("fb-skeleton", "FB Skeleton"),
    YT_BAR("yt-bar", "YT Bar"),
    WA_TYPING("wa-typing", "WA Typing"),
    TG_ARC("tg-arc", "TG Arc"),
    SPOTIFY_EQ("spotify-eq", "Spotify EQ"),
    TIKTOK_DOTS("tiktok-dots", "TikTok Dots"),
    IOS_TICKS("ios-ticks", "iOS Ticks"),
    PULSE_RING("pulse-ring", "Pulse Ring"),
    ORBIT("orbit", "Orbit"),
    GALAXY_SWIRL("galaxy-swirl", "Galaxy Swirl"),
    HEARTBEAT("heartbeat", "Heartbeat"),
    FRUIT_BOUNCE("fruit-bounce", "Fruit Bounce"),
    WAVE_DOTS("wave-dots", "Wave Dots");

    companion object {
        fun fromSlug(s: String?): LoaderKind? = LoaderKind.entries.firstOrNull { it.slug == s }
    }
}

/** Animasi NxMotion (tiruan Lottie) bawaan di folder lottie/. */
enum class MotionClip(val slug: String, val label: String) {
    HEART_POP("heart-pop", "Heart Pop"),
    CHECK_SUCCESS("check-success", "Check Success"),
    ERROR_SHAKE("error-shake", "Error Shake"),
    STAR_BURST("star-burst", "Star Burst"),
    CONFETTI("confetti", "Confetti"),
    SPARKLE_TWINKLE("sparkle-twinkle", "Sparkle Twinkle"),
    LOADING_ORBIT("loading-orbit", "Loading Orbit"),
    BUBBLE_RISE("bubble-rise", "Bubble Rise"),
    UPLOAD_ARROW("upload-arrow", "Upload Arrow"),
    PETAL_FALL("petal-fall", "Petal Fall"),
    RIPPLE("ripple", "Ripple"),
    HEARTBEAT("heartbeat", "Heartbeat");

    companion object {
        fun fromSlug(s: String?): MotionClip? = MotionClip.entries.firstOrNull { it.slug == s }
    }
}

/** Level kaca (preset Mori): off | subtle | deep. */
enum class GlassLevel(val slug: String, val label: String) {
    OFF("off", "Off"),
    SUBTLE("subtle", "Subtle"),
    DEEP("deep", "Deep");

    companion object {
        fun fromSlug(s: String?): GlassLevel? = GlassLevel.entries.firstOrNull { it.slug == s }
    }
}

enum class DensityStyle(val slug: String, val label: String) {
    COMPACT("compact", "Compact"),
    COMFORTABLE("comfortable", "Comfortable"),
    SPACIOUS("spacious", "Spacious");

    companion object {
        fun fromSlug(s: String?): DensityStyle? = DensityStyle.entries.firstOrNull { it.slug == s }
    }
}

enum class FontStyleId(val slug: String, val label: String) {
    SYSTEM("system", "Sistem"),
    INTER("inter", "Inter"),
    JAKARTA("jakarta", "Plus Jakarta Sans"),
    DISPLAY("display", "Outfit Display"),
    SERIF("serif", "Serif"),
    MONO("mono", "Mono"),
    ROUNDED("rounded", "Rounded"),
    HANDWRITING("handwriting", "Tulisan tangan");

    companion object {
        fun fromSlug(s: String?): FontStyleId? = FontStyleId.entries.firstOrNull { it.slug == s }
    }
}

enum class BuildTarget(val slug: String) {
    NATIVE("native"), CSS("css"), CSS_FIRST("css-first"), SEMI("semi");

    companion object {
        fun fromSlug(s: String?): BuildTarget? = BuildTarget.entries.firstOrNull { it.slug == s }
    }
}
