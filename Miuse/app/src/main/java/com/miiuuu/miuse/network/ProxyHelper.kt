package com.miiuuu.miuse.network

import android.content.Context
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.miiuuu.miuse.data.AppStore
import java.util.concurrent.Executors

object ProxyHelper {
    private val executor = Executors.newSingleThreadExecutor()

    fun applyForSlot(context: Context, slotId: Int, onDone: () -> Unit = {}) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            onDone()
            return
        }
        val settings = AppStore.getSettings(context)
        val slot = AppStore.getSlot(context, slotId)

        val host: String
        val port: Int
        if (slot != null && slot.proxyHost.isNotBlank() && slot.proxyPort > 0) {
            host = slot.proxyHost.trim()
            port = slot.proxyPort
        } else if (settings.globalProxyEnabled && settings.globalProxyHost.isNotBlank() && settings.globalProxyPort > 0) {
            host = settings.globalProxyHost.trim()
            port = settings.globalProxyPort
        } else {
            try {
                ProxyController.getInstance().clearProxyOverride(executor) { onDone() }
            } catch (_: Throwable) {
                onDone()
            }
            return
        }

        val schemeHost = if (host.startsWith("http://") || host.startsWith("https://") || host.startsWith("socks")) {
            "$host:$port"
        } else {
            "http://$host:$port"
        }

        try {
            val config = ProxyConfig.Builder()
                .addProxyRule(schemeHost)
                .addBypassRule("localhost")
                .addBypassRule("127.0.0.1")
                .build()
            ProxyController.getInstance().setProxyOverride(config, executor) { onDone() }
        } catch (_: Throwable) {
            onDone()
        }
    }
}
