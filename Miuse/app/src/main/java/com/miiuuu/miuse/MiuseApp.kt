package com.miiuuu.miuse

import android.app.Application
import android.os.Build
import android.webkit.WebView

class MiuseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val processName = getProcessName() ?: packageName
            val suffix = processName.substringAfter(":", "")
            if (suffix.isNotEmpty()) {
                try {
                    WebView.setDataDirectorySuffix(suffix)
                } catch (_: Throwable) {}
            }
        }
    }
}
