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
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object Updater {

    /** Fixed hosted location. One JSON document drives both update paths. */
    const val MANIFEST_URL = "https://files.instinct.com/hadith/manifest.json"

    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    fun checkData(context: Context, force: Boolean, done: (String) -> Unit) {
        val ctx = context.applicationContext
        Thread {
            try {
                if (!force && System.currentTimeMillis() - Prefs.lastCheck(ctx) < CHECK_INTERVAL_MS) {
                    done("skip")
                    return@Thread
                }
                val manifest = fetchManifest() ?: run { done("fail"); return@Thread }
                Prefs.setLastCheck(ctx, System.currentTimeMillis())
                val version = manifest.optInt("dataset_version", 0)
                val db = Db.get(ctx)
                if (version <= db.datasetVersion()) {
                    done("none")
                    return@Thread
                }
                val url = manifest.optString("dataset_url")
                if (url.isBlank()) { done("fail"); return@Thread }
                val tmp = File(ctx.cacheDir, "dataset-update.json")
                download(url, tmp)
                val count = db.importFromFile(tmp)
                tmp.delete()
                if (count > 100) {
                    db.setDatasetVersion(version)
                    done("ok")
                } else {
                    done("fail")
                }
            } catch (t: Throwable) {
                done("fail")
            }
        }.start()
    }

    fun checkApk(context: Context, force: Boolean, found: (String) -> Unit) {
        val ctx = context.applicationContext
        Thread {
            try {
                val manifest = fetchManifest() ?: return@Thread
                val code = manifest.optInt("apk_version_code", 0)
                if (code > BuildConfig.VERSION_CODE) {
                    val name = manifest.optString("apk_version_name", code.toString())
                    android.os.Handler(android.os.Looper.getMainLooper()).post { found(name) }
                }
            } catch (t: Throwable) {
                // silent: the app keeps working without the check
            }
        }.start()
    }

    fun downloadAndInstall(context: Context) {
        val ctx = context.applicationContext
        Thread {
            try {
                val manifest = fetchManifest() ?: return@Thread
                val url = manifest.optString("apk_url")
                if (url.isBlank()) return@Thread
                val dir = File(ctx.cacheDir, "apk")
                if (!dir.exists()) dir.mkdirs()
                val apk = File(dir, "update.apk")
                download(url, apk)
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !ctx.packageManager.canRequestPackageInstalls()
                ) {
                    val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(settings)
                    return@Thread
                }
                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(install)
            } catch (t: Throwable) {
                // silent failure; the user can retry from settings
            }
        }.start()
    }

    private fun fetchManifest(): JSONObject? {
        return try {
            val text = read(MANIFEST_URL)
            JSONObject(text)
        } catch (t: Throwable) {
            null
        }
    }

    private fun read(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 15000
        conn.requestMethod = "GET"
        try {
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun download(url: String, dest: File) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 30000
        try {
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out, 64 * 1024) }
            }
        } finally {
            conn.disconnect()
        }
    }
}
