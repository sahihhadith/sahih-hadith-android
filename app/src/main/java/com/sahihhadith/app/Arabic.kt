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

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Arabic {
    private val AR: Locale = Locale.forLanguageTag("ar-EG")
    private val KEY_FMT = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun digits(n: Int): String = digits(n.toString())

    fun digits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            sb.append(if (c in '0'..'9') ('\u0660' + (c - '0')) else c)
        }
        return sb.toString()
    }

    fun normalize(text: String): String {
        val sb = StringBuilder(text.length)
        var lastSpace = false
        for (ch in text) {
            val c = ch.code
            if (c in 0x0610..0x061A || c in 0x064B..0x065F || c == 0x0670 ||
                c in 0x06D6..0x06ED || c == 0x0640
            ) continue
            val m = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> ch
            }
            if (m == ' ' || m == '\n' || m == '\t' || m == '\u00A0') {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(m)
                lastSpace = false
            }
        }
        return sb.toString().trim().lowercase()
    }

    fun weekdayDate(millis: Long): String {
        val f = SimpleDateFormat("EEEE d MMMM", AR)
        return digits(f.format(Date(millis)))
    }

    fun shortDate(millis: Long): String {
        val f = SimpleDateFormat("d MMMM", AR)
        return digits(f.format(Date(millis)))
    }

    fun dayKey(millis: Long): String = KEY_FMT.format(Date(millis))

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun isToday(millis: Long): Boolean = startOfDay(millis) == startOfDay(System.currentTimeMillis())

    fun readLabel(millis: Long): String =
        if (isToday(millis)) "النهارده " + shortDate(millis) else weekdayDate(millis)
}
