package com.nexoracloud.app.ui.theme

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.material3.Typography
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.nexoracloud.app.ui.presets.FontStyleId

/**
 * Font kustom (Inter, Plus Jakarta Sans, Outfit) TIDAK ikut dibundel (butuh berkas font + lisensi sendiri).
 * Daftarkan sekali saat start bila dipakai:
 *   NxFonts.register(FontStyleId.DISPLAY, FontFamily(Font(R.font.outfit_regular), Font(R.font.outfit_bold, FontWeight.Bold)))
 * Tanpa pendaftaran, gaya tersebut jatuh ke font sistem.
 */
object NxFonts {
    private val custom = mutableMapOf<FontStyleId, FontFamily>()
    fun register(id: FontStyleId, family: FontFamily) { custom[id] = family }

    fun familyFor(id: FontStyleId): FontFamily = custom[id] ?: when (id) {
        FontStyleId.SERIF -> FontFamily.Serif
        FontStyleId.MONO -> FontFamily.Monospace
        FontStyleId.HANDWRITING -> FontFamily.Cursive
        else -> FontFamily.Default
    }
}

private fun TextStyle.fam(f: FontFamily) = copy(fontFamily = f)

fun nxTypography(font: FontStyleId): Typography {
    val d = Typography()
    if (font == FontStyleId.SYSTEM) return d
    val f = NxFonts.familyFor(font)
    return d.copy(
        displayLarge = d.displayLarge.fam(f), displayMedium = d.displayMedium.fam(f), displaySmall = d.displaySmall.fam(f),
        headlineLarge = d.headlineLarge.fam(f), headlineMedium = d.headlineMedium.fam(f), headlineSmall = d.headlineSmall.fam(f),
        titleLarge = d.titleLarge.fam(f), titleMedium = d.titleMedium.fam(f), titleSmall = d.titleSmall.fam(f),
        bodyLarge = d.bodyLarge.fam(f), bodyMedium = d.bodyMedium.fam(f), bodySmall = d.bodySmall.fam(f),
        labelLarge = d.labelLarge.fam(f), labelMedium = d.labelMedium.fam(f), labelSmall = d.labelSmall.fam(f),
    )
}

/** Merekam posisi jari tanpa mengonsumsi event (pass Initial), dipakai efek partikel latar. */
fun Modifier.trackNxTouch(state: MutableState<Offset?>): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        while (true) {
            val event = awaitPointerEventInitial()
            state.value = event.changes.firstOrNull { it.pressed }?.position
            if (event.changes.none { it.pressed }) break
        }
        state.value = null
    }
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.awaitPointerEventInitial() =
    awaitPointerEvent(PointerEventPass.Initial)
