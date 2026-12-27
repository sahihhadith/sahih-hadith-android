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
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ApiTest {
    @org.junit.Before
    fun freshDatabase() {
        Db.resetForTests(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        Assume.assumeTrue(
            "this build carries no bundled dataset",
            TestSupport.hasBundledData(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        )
    }



    private fun pageItems(): List<ApiHadith> {
        val stream = javaClass.classLoader!!.getResourceAsStream("api-page-0001.json")
            ?: error("fixture missing")
        val text = stream.bufferedReader().use { it.readText() }
        val page = JSONObject(text)
        val array = page.getJSONArray("items")
        val items = ArrayList<ApiHadith>()
        for (i in 0 until array.length()) items.add(ApiHadith.parse(array.getJSONObject(i)))
        return items
    }

    /** Pins the exact byte form the API checksums, using a real published page. */
    @Test
    fun canonicalHashMatchesPublishedFormat() {
        val stream = javaClass.classLoader!!.getResourceAsStream("api-page-0001.json") ?: error("fixture missing")
        val text = stream.bufferedReader().use { it.readText() }
        assertEquals(100, pageItems().size)
        assertEquals(
            "97ff8c184a55ed3e1f9a9cd31077ae76bcf91c424a73e941cfa1ee771f375310",
            CompactJson.hashOfPageItems(text)
        )
    }

    @Test
    fun replacingContentKeepsProgressAndFavourites() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Db.get(ctx)
        assertEquals(8377, db.totalCount())
        db.markRead(7, System.currentTimeMillis())
        db.addFavourite(9)
        db.addLegacyDay("2026-12-26", 5)
        val before = db.bySerial(7)!!.meaning

        val diff = db.replaceWithApi(pageItems(), 4)

        assertEquals(100, diff.total)
        assertEquals(100, db.totalCount())
        assertEquals(4, db.datasetVersion())
        assertEquals(1, db.readCount())
        assertEquals(1, db.favouriteCount())
        assertEquals(before, db.bySerial(7)!!.meaning)
        val days = db.legacyDays()
        assertEquals(1, days.size)
        assertEquals(5, days[0].second)
    }
}
