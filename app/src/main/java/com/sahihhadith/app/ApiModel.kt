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

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class ApiSource(val book: String, val numbers: List<Int>, val count: Int)

data class ApiHadith(
    val id: Int,
    val book: String,
    val chapterIndex: Int,
    val chapter: String,
    val grade: String,
    val matn: String,
    val isnad: String,
    val meaning: String,
    val explanation: String?,
    val sources: List<ApiSource>
) {
    /** The display line for التخريج, built the same way the bundled export wrote it. */
    fun referenceLine(): String {
        if (sources.isEmpty()) return ""
        val parts = ArrayList<String>()
        for (source in sources) {
            val shown = source.numbers.take(3).joinToString(" و ")
            val rest = source.count - minOf(3, source.numbers.size)
            parts.add(
                if (rest > 0) source.book + " " + shown + " و" + rest + " غيرها"
                else source.book + " " + shown
            )
        }
        return parts.joinToString("، ")
    }

    companion object {
        fun parse(o: JSONObject): ApiHadith {
            val sources = ArrayList<ApiSource>()
            val array = o.optJSONArray("sources")
            if (array != null) {
                for (i in 0 until array.length()) {
                    val s = array.optJSONObject(i) ?: continue
                    val numbers = ArrayList<Int>()
                    val nums = s.optJSONArray("numbers")
                    if (nums != null) for (j in 0 until nums.length()) numbers.add(nums.optInt(j))
                    sources.add(ApiSource(s.optString("book"), numbers, s.optInt("count", numbers.size)))
                }
            }
            val explanation = if (o.isNull("explanation")) null else o.optString("explanation").takeIf { it.isNotBlank() }
            return ApiHadith(
                id = o.optInt("id"),
                book = o.optString("book"),
                chapterIndex = o.optInt("chapter_index"),
                chapter = o.optString("chapter"),
                grade = o.optString("grade"),
                matn = o.optString("matn"),
                isnad = o.optString("isnad"),
                meaning = o.optString("meaning"),
                explanation = explanation,
                sources = sources
            )
        }
    }
}

