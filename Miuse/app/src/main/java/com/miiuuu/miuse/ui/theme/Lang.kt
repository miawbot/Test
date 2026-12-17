package com.miiuuu.miuse.ui.theme

import android.content.Context
import com.miiuuu.miuse.data.AppStore

object Lang {
    fun isEn(context: Context): Boolean = AppStore.getSettings(context).language == "en"
    fun t(context: Context, idText: String, enText: String): String = if (isEn(context)) enText else idText
}
