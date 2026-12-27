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
import android.util.Log
import java.io.File

/** Keeps the last crash so the app can show it instead of dying silently. */
object CrashLog {
    private const val FILE = "last_crash.txt"
    private const val TAG = "SahihHadith"

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                save(app, Log.getStackTraceString(error))
            } catch (t: Throwable) {
                Log.e(TAG, "could not save crash", t)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun save(ctx: Context, text: String) {
        val body = if (text.length > 20000) text.take(20000) else text
        File(ctx.filesDir, FILE).writeText(body)
    }

    fun read(ctx: Context): String? {
        return try {
            val file = File(ctx.filesDir, FILE)
            if (file.exists()) file.readText().takeIf { it.isNotBlank() } else null
        } catch (t: Throwable) {
            null
        }
    }

    fun clear(ctx: Context) {
        try {
            File(ctx.filesDir, FILE).delete()
        } catch (t: Throwable) {
        }
    }
}
