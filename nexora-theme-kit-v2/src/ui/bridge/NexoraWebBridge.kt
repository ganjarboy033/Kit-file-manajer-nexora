package com.nexoracloud.app.ui.bridge

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.nexoracloud.app.ui.theme.NxThemeStore

/**
 * Mode "semi" (hybrid): aplikasi native, halaman web memakai css/nexora.css. Jembatan ini menyalin pilihan tema Compose
 * ke atribut data-nx-* halaman. Hanya menyuntik slug enum dan angka (tanpa teks bebas), jadi aman dari injeksi.
 * Keamanan: muat HANYA aset lokal (WebViewAssetLoader); jangan aktifkan akses file:// dan jangan pasang addJavascriptInterface
 * untuk URL yang tidak tepercaya.
 *
 *   NexoraWebBridgeEffect(webView, store)           // di dalam Composable yang memegang WebView
 *   webView.webViewClient = NexoraWebBridge.client(store)   // atau panggil NexoraWebBridge.push(view, store) di onPageFinished
 */
object NexoraWebBridge {
    fun push(view: WebView, store: NxThemeStore) {
        view.evaluateJavascript(store.webAttributes(), null)
    }

    fun client(store: NxThemeStore, delegate: WebViewClient = WebViewClient()): WebViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            delegate.onPageFinished(view, url)
            push(view, store)
        }
    }
}

@Composable
fun NexoraWebBridgeEffect(webView: WebView?, store: NxThemeStore) {
    LaunchedEffect(webView) {
        val v = webView ?: return@LaunchedEffect
        snapshotFlow { store.webAttributes() }.collect { js -> v.evaluateJavascript(js, null) }
    }
}
