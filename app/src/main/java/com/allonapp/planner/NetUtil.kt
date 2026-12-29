package com.allonapp.planner

import java.net.HttpURLConnection
import java.net.URL

fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.setRequestProperty("User-Agent", "AllOnApp/1.0 (Android)")
    c.connectTimeout = 8000
    c.readTimeout = 8000
    return try {
        c.inputStream.bufferedReader().readText()
    } finally {
        c.disconnect()
    }
}
