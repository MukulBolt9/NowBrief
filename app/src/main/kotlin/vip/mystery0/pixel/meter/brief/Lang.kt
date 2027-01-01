package com.kakao.taxi.brief

import android.content.Context

/** App language for the Now brief screens, widgets and capsule. Thai unless switched. */
object Lang {
    @Volatile var english = false
        private set

    private fun prefs(c: Context) = c.getSharedPreferences("lang", Context.MODE_PRIVATE)

    fun load(context: Context) { english = prefs(context).getBoolean("english", false) }

    fun set(context: Context, value: Boolean) {
        english = value
        prefs(context).edit().putBoolean("english", value).apply()
    }
}

fun tr(th: String, en: String): String = if (Lang.english) en else th
