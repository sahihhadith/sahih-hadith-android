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
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Plain framework views only: no Material, no custom fonts, nothing that can fail
 * the way the thing being reported failed.
 */
object ErrorScreen {

    fun build(
        ctx: Context,
        title: String,
        details: String,
        onRetry: (() -> Unit)?,
        onSkipImport: (() -> Unit)?
    ): View {
        val pad = dp(ctx, 20)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.parseColor("#ECEFE1"))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val heading = TextView(ctx).apply {
            text = title
            textSize = 20f
            setTextColor(Color.parseColor("#1D2517"))
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.START
        }
        root.addView(heading)

        val body = TextView(ctx).apply {
            text = details
            textSize = 12f
            setTextColor(Color.parseColor("#3A4234"))
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            val p = dp(ctx, 12)
            setPadding(p, p, p, p)
            setBackgroundColor(Color.parseColor("#F7F8EF"))
        }
        val scroll = ScrollView(ctx).apply {
            addView(body)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(scroll)

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, pad, 0, 0)
        }

        row.addView(button(ctx, "ابعت التفاصيل") {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "صحيح الحديث - تقرير خطأ")
                putExtra(Intent.EXTRA_TEXT, title + "\n\n" + details)
            }
            ctx.startActivity(Intent.createChooser(send, "ابعت التفاصيل"))
        })

        if (onRetry != null) {
            row.addView(button(ctx, "جرّب تاني") { onRetry() })
        }
        if (onSkipImport != null) {
            row.addView(button(ctx, "افتح التطبيق من غير نقل البيانات القديمة") { onSkipImport() })
        }
        root.addView(row)
        return root
    }

    private fun button(ctx: Context, label: String, action: () -> Unit): Button {
        return Button(ctx).apply {
            text = label
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 8) }
            setOnClickListener { action() }
        }
    }

    private fun dp(ctx: Context, value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), ctx.resources.displayMetrics).toInt()
}
