package com.miiuuu.miuse.slot

import android.content.Context
import android.view.View
import android.webkit.WebView

/**
 * Prevents Chromium's AwContents from transitioning WebContents to Hidden state when the
 * host Activity moves to the background (e.g. while user is in MiuseTalkActivity).
 * Combined with setRendererPriorityPolicy(RENDERER_PRIORITY_IMPORTANT, false) and
 * ALWAYS_VISIBLE_JS, the WebView keeps running SSE/WebSockets, React updates, and DOM renders
 * at full speed in the background without ever needing to reopen the tab!
 */
class AlwaysActiveWebView(context: Context) : WebView(context) {

    @Volatile
    var allowHide: Boolean = false

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (allowHide) {
            super.onWindowVisibilityChanged(visibility)
        } else {
            super.onWindowVisibilityChanged(View.VISIBLE)
        }
    }

    override fun dispatchWindowVisibilityChanged(visibility: Int) {
        if (allowHide) {
            super.dispatchWindowVisibilityChanged(visibility)
        } else {
            super.dispatchWindowVisibilityChanged(View.VISIBLE)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (!allowHide && changedView === this && visibility != View.VISIBLE) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }
}
