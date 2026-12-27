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

data class Hadith(
    val serial: Int,
    val book: String,
    val chapter: String,
    val grade: String,
    val matn: String,
    val isnad: String,
    val meaning: String,
    val referenceLine: String,
    val readAt: Long = 0L,
    val favourite: Boolean = false
) {
    val hasChain: Boolean get() = isnad.isNotBlank()
}
