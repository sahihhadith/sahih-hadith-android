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
import androidx.appcompat.app.AppCompatDelegate

object Prefs {
    private const val FILE = "sahih_prefs"
    const val NIGHT_AUTO = 0
    const val NIGHT_LIGHT = 1
    const val NIGHT_DARK = 2

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun nightMode(ctx: Context): Int = sp(ctx).getInt("night", NIGHT_AUTO)

    fun setNightMode(ctx: Context, value: Int) {
        sp(ctx).edit().putInt("night", value).apply()
    }

    fun applyNightMode(ctx: Context) {
        val mode = when (nightMode(ctx)) {
            NIGHT_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            NIGHT_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun fontStep(ctx: Context): Int = sp(ctx).getInt("font_step", 0)

    fun setFontStep(ctx: Context, step: Int) {
        sp(ctx).edit().putInt("font_step", step.coerceIn(0, 10)).apply()
    }

    fun fontScale(ctx: Context): Float = 0.85f + fontStep(ctx) * 0.085f

    fun lastCheck(ctx: Context): Long = sp(ctx).getLong("last_check", 0L)

    fun setLastCheck(ctx: Context, value: Long) {
        sp(ctx).edit().putLong("last_check", value).apply()
    }
}
