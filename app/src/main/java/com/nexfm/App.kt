package com.nexfm

import android.app.Application
import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.filelite.debug.AppLog
import com.filelite.debug.CrashGuard
import com.nexfm.ui.presets.FontStyleId
import com.nexfm.ui.theme.NxFonts
import com.nexfm.ui.theme.NxThemeStore

class App : Application() {
    lateinit var store: NxThemeStore
        private set

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        val debugOn = getSharedPreferences("set", MODE_PRIVATE).getBoolean("feat_debug_logging", true)
        AppLog.setEnabled(debugOn)
        CrashGuard.install(this)
        store = NxThemeStore(this)
        NxFonts.register(FontStyleId.DISPLAY, FontFamily(Font(R.font.outfit)))
        NxFonts.register(FontStyleId.JAKARTA, FontFamily(Font(R.font.plus_jakarta_sans)))
        NxFonts.register(FontStyleId.MONO, FontFamily(Font(R.font.jetbrains_mono)))
    }

    companion object {
        fun theme(ctx: Context): NxThemeStore = (ctx.applicationContext as App).store
    }
}
