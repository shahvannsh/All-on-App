package com.allonapp.planner

import android.content.Context
import java.util.Locale

/** Tiny localisation layer: L.t("English text") returns Hindi/Marathi when selected, else the English text. */
object L {
    private var choice = "system"   // system | en | hi | mr

    fun init(context: Context) {
        choice = context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).getString("pf_lang", "system") ?: "system"
    }

    fun choice(): String = choice

    fun set(context: Context, code: String) {
        choice = code
        context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).edit().putString("pf_lang", code).apply()
    }

    private fun code(): String = if (choice == "system") Locale.getDefault().language else choice

    fun t(en: String): String = when (code()) {
        "hi" -> Tr.hi[en] ?: en
        "mr" -> Tr.mr[en] ?: en
        else -> en
    }
}
