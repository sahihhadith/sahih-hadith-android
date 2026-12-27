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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Proves the reviewed dataset is what actually reaches the database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ContentTest {
    @org.junit.Before
    fun freshDatabase() {
        Db.resetForTests(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        Assume.assumeTrue(
            "this build carries no bundled dataset",
            TestSupport.hasBundledData(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        )
    }



    @Test
    fun correctedMeaningIsSeeded() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Db.get(ctx)
        assertEquals(8377, db.totalCount())
        assertEquals(3, db.datasetVersion())
        val hadith = db.bySerial(224)
        assertTrue("serial 224 missing", hadith != null)
        assertTrue(
            "corrected meaning not seeded: " + hadith!!.meaning.take(120),
            hadith.meaning.contains("ما تسبقونيش بركوع")
        )
    }

    @Test
    fun everyEntryHasMatnAndMeaning() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Db.get(ctx)
        var serial = 1
        var checked = 0
        while (serial <= 8377) {
            val page = db.unreadPage(null, checked, 500)
            if (page.isEmpty()) break
            for (h in page) {
                assertTrue("empty matn at " + h.serial, h.matn.isNotBlank())
                assertTrue("empty meaning at " + h.serial, h.meaning.isNotBlank())
            }
            checked += page.size
        }
        assertEquals(8377, checked)
    }
}
