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

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Content updates from the published API. The bundled dataset stays the fallback: if the
 * network, the download or the checksum fails, nothing is touched.
 */
object ApiUpdater {

    const val BASE = "https://cdn.jsdelivr.net/gh/sahihhadith/sahih-hadith-api@main/api/v1"
    private const val TAG = "SahihHadith"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    data class Result(
        val status: String,
        val version: Int = 0,
        val entries: Int = 0,
        val changedMeanings: Int = 0,
        val added: Int = 0,
        val removed: Int = 0
    )

    fun check(context: Context, force: Boolean, done: (Result) -> Unit) {
        val app = context.applicationContext
        Thread {
            var result = Result("failed")
            try {
                result = run(app, force)
            } catch (t: Throwable) {
                Log.e(TAG, "content update failed", t)
            }
            Handler(Looper.getMainLooper()).post {
                try {
                    done(result)
                } catch (t: Throwable) {
                    Log.e(TAG, "content update callback", t)
                }
            }
        }.start()
    }

    private fun run(ctx: Context, force: Boolean): Result {
        val db0 = Db.get(ctx)
        val empty = db0.totalCount() == 0
        // with no data at all there is nothing to lose: never let the throttle delay the first fetch
        if (!force && !empty && System.currentTimeMillis() - Prefs.lastCheck(ctx) < CHECK_INTERVAL_MS) {
            return Result("none")
        }
        val manifest = JSONObject(read(BASE + "/manifest.json"))
        Prefs.setLastCheck(ctx, System.currentTimeMillis())
        val version = manifest.optInt("dataset_version", 0)
        val db = Db.get(ctx)
        // an empty database always fetches, whatever version it claims
        if (db.totalCount() > 0 && version <= db.datasetVersion()) return Result("none", version)

        val pageCount = manifest.optInt("page_count", 0)
        val expectedEntries = manifest.optInt("entries", -1)
        val checksum = manifest.optJSONObject("checksum")?.optString("value").orEmpty()
        if (pageCount <= 0 || expectedEntries <= 0 || checksum.isBlank()) return Result("failed")

        val digest = MessageDigest.getInstance("SHA-256")
        digest.update('['.code.toByte())
        val hadiths = ArrayList<ApiHadith>(expectedEntries)
        var count = 0
        for (page in 1..pageCount) {
            val name = String.format(Locale.US, "%04d", page)
            val text = read(BASE + "/pages/" + name + ".json")
            val pageJson = JSONObject(text)
            if (pageJson.optInt("dataset_version", -1) != version) return Result("failed")
            val array = pageJson.optJSONArray("items") ?: return Result("failed")
            val nodes = (CompactJson.parse(text) as? JObj)
                ?.let { it.get("items") as? JArr }
                ?.items ?: return Result("failed")
            if (nodes.size != array.length()) return Result("failed")
            for (i in 0 until array.length()) {
                if (count > 0) digest.update(','.code.toByte())
                digest.update(CompactJson.compact(nodes[i]).toByteArray(Charsets.UTF_8))
                hadiths.add(ApiHadith.parse(array.getJSONObject(i)))
                count++
            }
        }
        digest.update(']'.code.toByte())
        if (count != expectedEntries) return Result("failed")
        if (CompactJson.sha256Hex(digest) != checksum) {
            Log.e(TAG, "checksum mismatch, keeping bundled data")
            return Result("failed")
        }
        val diff = db.replaceWithApi(hadiths, version)
        return Result("applied", version, diff.total, diff.changedMeanings, diff.added, diff.removed)
    }

    private fun read(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10000
        connection.readTimeout = 30000
        connection.requestMethod = "GET"
        try {
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /** Plain summary for the user, Arabic digits, one line plus a detail line. */
    fun summary(result: Result): String {
        return when (result.status) {
            "applied" -> {
                val head = "تم تحديث البيانات للنسخة " + Arabic.digits(result.version) +
                    " — " + Arabic.digits(result.entries) + " حديث"
                val parts = ArrayList<String>()
                if (result.changedMeanings > 0) parts.add(Arabic.digits(result.changedMeanings) + " معنى اتغير")
                if (result.added > 0) parts.add(Arabic.digits(result.added) + " حديث جديد")
                if (result.removed > 0) parts.add(Arabic.digits(result.removed) + " اتشال")
                if (parts.isEmpty()) head else head + "\n" + parts.joinToString("، ")
            }
            "none" -> "مفيش تحديث، إنت على آخر نسخة"
            else -> "مش قادر يوصل للتحديث، البيانات القديمة شغالة زي ما هي"
        }
    }
}
