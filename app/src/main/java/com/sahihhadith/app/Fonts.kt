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
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat

/**
 * Typefaces are applied in code, never through a theme attribute. A font resource that
 * fails to load then costs a plain-looking screen instead of an inflation crash.
 */
object Fonts {

    private var amiri: Typeface? = null
    private var amiriBoldFace: Typeface? = null
    private var ui: Typeface? = null
    private var uiMediumFace: Typeface? = null
    private var uiSemiFace: Typeface? = null

    fun matnSizeSp(ctx: Context): Float = 20f * Prefs.fontScale(ctx)

    fun amiri(ctx: Context): Typeface? {
        amiri?.let { return it }
        return load(ctx, R.font.amiri_regular)?.also { amiri = it }
    }

    fun amiriBold(ctx: Context): Typeface? {
        amiriBoldFace?.let { return it }
        return load(ctx, R.font.amiri_bold)?.also { amiriBoldFace = it }
    }

    fun ui(ctx: Context): Typeface? {
        ui?.let { return it }
        return load(ctx, R.font.plex_regular)?.also { ui = it }
    }

    fun uiMedium(ctx: Context): Typeface? {
        uiMediumFace?.let { return it }
        return load(ctx, R.font.plex_medium)?.also { uiMediumFace = it }
    }

    fun uiSemi(ctx: Context): Typeface? {
        uiSemiFace?.let { return it }
        return load(ctx, R.font.plex_semibold)?.also { uiSemiFace = it }
    }

    private fun load(ctx: Context, id: Int): Typeface? = try {
        ResourcesCompat.getFont(ctx, id)
    } catch (t: Throwable) {
        null
    }

    fun applyUi(root: View) {
        val face = ui(root.context) ?: return
        walk(root) { view ->
            try {
                view.typeface = face
            } catch (t: Throwable) {
            }
        }
    }

    fun amiriOn(vararg views: TextView?) {
        for (view in views) {
            if (view == null) continue
            try {
                view.typeface = amiri(view.context)
            } catch (t: Throwable) {
            }
        }
    }

    fun uiSemiOn(vararg views: TextView?) {
        for (view in views) {
            if (view == null) continue
            try {
                view.typeface = uiSemi(view.context)
            } catch (t: Throwable) {
            }
        }
    }

    private fun walk(view: View, action: (TextView) -> Unit) {
        if (view is TextView) action(view)
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) walk(view.getChildAt(index), action)
        }
    }
}
