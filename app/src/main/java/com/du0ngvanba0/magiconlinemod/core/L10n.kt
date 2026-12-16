package com.du0ngvanba0.magiconlinemod.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object L10n {
    private const val PREF_NAME = "magic_mod_prefs"
    private const val KEY_LANG = "lang"

    // Compose state: flipping the language recomposes every screen automatically.
    var isEnglish: Boolean by mutableStateOf(false)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        isEnglish = prefs.getString(KEY_LANG, "vi") == "en"
    }

    fun setEnglish(context: Context, english: Boolean) {
        isEnglish = english
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, if (english) "en" else "vi")
            .apply()
    }

    fun t(vi: String, en: String): String = if (isEnglish) en else vi
}
