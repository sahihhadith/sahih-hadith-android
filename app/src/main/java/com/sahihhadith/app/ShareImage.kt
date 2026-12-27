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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream

object ShareImage {

    private const val WIDTH = 1080
    private const val PAD = 64

    fun build(ctx: Context, h: Hadith): File {
        val amiri = Fonts.amiri(ctx) ?: Typeface.SERIF
        val amiriBold = Fonts.amiriBold(ctx) ?: Typeface.DEFAULT_BOLD
        val ui = Fonts.ui(ctx) ?: Typeface.DEFAULT
        val uiMedium = Fonts.uiMedium(ctx) ?: Typeface.DEFAULT_BOLD

        val innerWidth = WIDTH - PAD * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = amiriBold
            textSize = 46f
            color = Color.parseColor("#E9DFC0")
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = uiMedium
            textSize = 30f
            color = Color.parseColor("#A9BE8F")
            textAlign = Paint.Align.CENTER
        }
        val matnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = amiri
            textSize = 40f
            color = Color.parseColor("#F6F3E7")
            textAlign = Paint.Align.RIGHT
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = uiMedium
            textSize = 28f
            color = Color.parseColor("#C9A961")
            textAlign = Paint.Align.RIGHT
        }
        val meaningPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ui
            textSize = 32f
            color = Color.parseColor("#DCE5CB")
            textAlign = Paint.Align.RIGHT
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ui
            textSize = 24f
            color = Color.parseColor("#8E9C80")
            textAlign = Paint.Align.CENTER
        }

        var matn = h.matn.trim()
        if (matn.length > 1600) matn = matn.take(1600) + " …"
        var meaning = h.meaning.trim()
        if (meaning.length > 700) meaning = meaning.take(700) + " …"

        fun layout(text: String, paint: TextPaint): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, innerWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.5f)
                .setIncludePad(false)
                .build()

        val matnLayout = layout(matn, matnPaint)
        val meaningLayout = layout(meaning, meaningPaint)
        val labelLayout = layout("المعنى المبسط", labelPaint)
        val refLayout = layout(h.referenceLine, footerPaint)

        val headerH = 250
        val gap = 44
        val height = minOf(
            headerH + matnLayout.height + gap + labelLayout.height + 12 +
                meaningLayout.height + gap + refLayout.height + 170,
            4200
        )

        val bitmap = Bitmap.createBitmap(WIDTH, maxOf(height, 1200), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#1E2A1B"))

        val card = RectF(PAD.toFloat() / 2, PAD.toFloat() / 2, WIDTH - PAD / 2f, bitmap.height - PAD / 2f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#27351F")
        }
        canvas.drawRoundRect(card, 36f, 36f, cardPaint)

        canvas.save()
        canvas.translate(WIDTH / 2f, 74f)
        canvas.drawText("صَحِيحُ الْحَدِيثِ", 0f, 0f, titlePaint)
        canvas.restore()

        canvas.save()
        canvas.translate(WIDTH / 2f, 122f)
        canvas.drawText("${Arabic.digits(h.serial)} • ${h.book}", 0f, 0f, metaPaint)
        canvas.restore()

        val dividerPaint = Paint().apply { color = Color.parseColor("#3C4C33"); strokeWidth = 2f }
        canvas.drawLine(PAD.toFloat(), 152f, (WIDTH - PAD).toFloat(), 152f, dividerPaint)

        canvas.save()
        canvas.translate((WIDTH - PAD).toFloat(), headerH.toFloat())
        matnLayout.draw(canvas)
        canvas.restore()

        var y = headerH + matnLayout.height + gap
        canvas.save()
        canvas.translate((WIDTH - PAD).toFloat(), y.toFloat())
        labelLayout.draw(canvas)
        canvas.restore()
        y += labelLayout.height + 12
        canvas.save()
        canvas.translate((WIDTH - PAD).toFloat(), y.toFloat())
        meaningLayout.draw(canvas)
        canvas.restore()
        y += meaningLayout.height + gap
        canvas.save()
        canvas.translate(WIDTH / 2f, y.toFloat())
        refLayout.draw(canvas)
        canvas.restore()

        canvas.save()
        canvas.translate(WIDTH / 2f, bitmap.height - 56f)
        canvas.drawText("معنى مبسط بالعامية، مش شرح عالم", 0f, 0f, footerPaint)
        canvas.restore()

        val dir = File(ctx.cacheDir, "share")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "hadith-${h.serial}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return file
    }
}
