package com.allonapp.planner

object Projects {
    private val TAG = Regex("(?:^|\\s)#([\\p{L}\\p{N}_-]{1,20})")

    fun parse(raw: String): Pair<String, String> {
        val m = TAG.find(raw) ?: return raw.trim() to ""
        val title = raw.replace(m.value, " ").replace(Regex("\\s+"), " ").trim()
        return title to m.groupValues[1].lowercase()
    }
}
