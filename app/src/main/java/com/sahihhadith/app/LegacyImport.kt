/*
 * صحيح الحديث — native Android reader for authentic hadiths.
 * Copyright (C) 2026 Ziad Khaled
 *
 * This program is free software: you can redistribute it and/or modify it under the terms
 * of the GNU General Public License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details: https://www.gnu.org/licenses/gpl-3.0.txt
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.sahihhadith.app

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import org.json.JSONTokener
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reads the checkmarks, favourites and day log left behind by the wrapped web app.
 *
 * That build was a WebView on file:///android_asset/www/index.html with DOM storage on, so its
 * state is localStorage on the file:// origin in this app's own app_webview data dir. Same
 * package, so it survives an update install. We open a page at the same asset path so the origin
 * matches, read every key, translate raw row positions to serials, then never run again.
 *
 * Nothing here may throw into the caller, and nothing runs on the main thread except the WebView
 * itself: a failed import must leave the app working with whatever it already had.
 */
object LegacyImport {

    const val LEGACY_READ_AT = 1L
    private const val TAG = "SahihHadith"
    private const val PREFS = "sahih_prefs"
    private const val FLAG_DONE = "legacy_done"
    private const val FLAG_ATTEMPTS = "legacy_attempts"
    private const val PAGE = "file:///android_asset/www/index.html"

    private const val DUMP_JS =
        "(function(){try{var o={};for(var i=0;i<localStorage.length;i++){" +
            "var k=localStorage.key(i);o[k]=localStorage.getItem(k);}return JSON.stringify(o);" +
            "}catch(e){return '{}';}})()"

    fun run(activity: Activity, onDone: (Int) -> Unit) {
        try {
            val ctx = activity.applicationContext
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(FLAG_DONE, false)) return
            if (prefs.getInt(FLAG_ATTEMPTS, 0) >= 3) return

            val db = try {
                Db.get(ctx)
            } catch (t: Throwable) {
                Log.e(TAG, "import: db unavailable", t)
                return
            }
            // the raw-row map was built for the bundled dataset; a replaced dataset has different ids
            if (db.datasetVersion() != Db.BUNDLED_VERSION) {
                prefs.edit().putBoolean(FLAG_DONE, true).apply()
                return
            }
            if (db.readCount() > 0 || db.favouriteCount() > 0) {
                prefs.edit().putBoolean(FLAG_DONE, true).apply()
                return
            }
            prefs.edit().putInt(FLAG_ATTEMPTS, prefs.getInt(FLAG_ATTEMPTS, 0) + 1).apply()

            val web: WebView = try {
                WebView(activity)
            } catch (t: Throwable) {
                Log.e(TAG, "import: no webview", t)
                return
            }
            var finished = false
            val finish: (Int) -> Unit = { result ->
                if (!finished) {
                    finished = true
                    try {
                        web.destroy()
                    } catch (t: Throwable) {
                    }
                    if (result >= 0) prefs.edit().putBoolean(FLAG_DONE, true).apply()
                    if (result > 0) {
                        try {
                            onDone(result)
                        } catch (t: Throwable) {
                            Log.e(TAG, "import callback", t)
                        }
                    }
                }
            }

            web.settings.javaScriptEnabled = true
            web.settings.domStorageEnabled = true
            web.settings.allowFileAccess = true
            web.settings.allowContentAccess = true
            web.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    try {
                        view?.evaluateJavascript(DUMP_JS) { raw ->
                            val json = try {
                                decodeDump(raw)
                            } catch (t: Throwable) {
                                null
                            }
                            if (json == null) {
                                finish(-1)
                                return@evaluateJavascript
                            }
                            Thread {
                                val count = try {
                                    importAll(ctx, db, json)
                                } catch (t: Throwable) {
                                    Log.e(TAG, "import: apply failed", t)
                                    -1
                                }
                                Handler(Looper.getMainLooper()).post { finish(count) }
                            }.start()
                        }
                    } catch (t: Throwable) {
                        Log.e(TAG, "import: evaluate failed", t)
                        finish(-1)
                    }
                }
            }
            web.loadUrl(PAGE)
            Handler(Looper.getMainLooper()).postDelayed({ finish(-1) }, 15000)
        } catch (t: Throwable) {
            Log.e(TAG, "import: setup failed", t)
        }
    }

    private fun decodeDump(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val json = if (raw.trimStart().startsWith("\"")) {
            (JSONTokener(raw).nextValue() as? String) ?: return null
        } else raw
        if (json.isBlank() || json == "{}") return null
        return json
    }

    private fun importAll(ctx: Context, db: Db, json: String): Int {
        val all = JSONObject(json)
        if (all.length() == 0) return -1
        val serialByRaw = loadMap(ctx) ?: return -1

        val readSerials = ArrayList<Int>()
        readBits(all, "progress.g3")?.let { bits ->
            for (rawIndex in bits.indices) {
                if (bits[rawIndex].toInt() != 1) continue
                val serial = serialByRaw.getOrNull(rawIndex) ?: 0
                if (serial > 0) readSerials.add(serial)
            }
        }
        val favSerials = ArrayList<Int>()
        readBits(all, "fav.g1")?.let { bits ->
            for (rawIndex in bits.indices) {
                if (bits[rawIndex].toInt() != 1) continue
                val serial = serialByRaw.getOrNull(rawIndex) ?: 0
                if (serial > 0) favSerials.add(serial)
            }
        }
        val days = ArrayList<Pair<String, Int>>()
        all.optString("stats.g1").takeIf { it.isNotBlank() }?.let { value ->
            val map = JSONObject(value).optJSONObject("d")
            if (map != null) {
                val keys = map.keys()
                while (keys.hasNext()) {
                    val day = keys.next()
                    val count = map.optInt(day, 0)
                    if (count > 0) days.add(Pair(day, count))
                }
            }
        }
        try {
            all.optString("theme.g1").takeIf { it.isNotBlank() }?.let { value ->
                when (JSONObject(value).optString("m")) {
                    "dark" -> Prefs.setNightMode(ctx, Prefs.NIGHT_DARK)
                    "light" -> Prefs.setNightMode(ctx, Prefs.NIGHT_LIGHT)
                }
            }
            all.optString("size.g1").takeIf { it.isNotBlank() }?.let { value ->
                val px = JSONObject(value).optInt("px", 0)
                if (px in 14..40) Prefs.setFontStep(ctx, ((px - 20) / 2).coerceIn(0, 10))
            }
        } catch (t: Throwable) {
            Log.e(TAG, "import: settings", t)
        }

        return db.importLegacy(
            readSerials.toIntArray(),
            favSerials.toIntArray(),
            days,
            LEGACY_READ_AT
        )
    }

    private fun readBits(all: JSONObject, key: String): ByteArray? {
        val value = all.optString(key)
        if (value.isBlank()) return null
        val encoded = try {
            JSONObject(value).optString("c")
        } catch (t: Throwable) {
            return null
        }
        if (encoded.isBlank()) return null
        return try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (t: Throwable) {
            null
        }
    }

    private fun loadMap(ctx: Context): IntArray? {
        return try {
            val bytes = ctx.assets.open("legacy_map.bin").use { it.readBytes() }
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val count = buffer.int
            val oldCount = buffer.int
            val serialByRaw = IntArray(oldCount)
            for (i in 0 until count) {
                val rawIndex = buffer.int
                if (rawIndex in 0 until oldCount) serialByRaw[rawIndex] = i + 1
            }
            serialByRaw
        } catch (t: Throwable) {
            Log.e(TAG, "import: map", t)
            null
        }
    }
}
