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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StartupTest {
    @org.junit.Before
    fun freshDatabase() {
        Db.resetForTests(androidx.test.core.app.ApplicationProvider.getApplicationContext())
    }



    @Test
    fun mainActivityStartsWithoutCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertNotNull(activity.findViewById(R.id.container))
        assertNotNull(activity.findViewById(R.id.bottom_nav))
        assertNotNull(activity.findViewById(R.id.app_title))
    }

    @Test
    fun detailAndSettingsAndSearchStart() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Db.get(ctx).let { db ->
            val first = db.unreadPage(null, 0, 1).firstOrNull()
            if (first != null) {
                val detail = Robolectric.buildActivity(
                    DetailActivity::class.java,
                    DetailActivity.intent(ctx, first.serial)
                ).setup()
                assertNotNull(detail.get().findViewById(R.id.matn))
            }
        }
        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        assertNotNull(settings.get().findViewById(R.id.night_group))
        val search = Robolectric.buildActivity(SearchActivity::class.java).setup()
        assertNotNull(search.get().findViewById(R.id.input))
    }

    @Test
    fun seedsAndSearches() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Assume.assumeTrue("this build carries no bundled dataset", TestSupport.hasBundledData(ctx))
        val db = Db.get(ctx)
        assertEquals(8377, db.totalCount())
        assertEquals(5, db.unreadPage(null, 0, 5).size)
        assertTrue(db.search("الاعمال بالنيات").isNotEmpty())
        assertTrue(db.search("النيات").isNotEmpty())
        val first = db.unreadPage(null, 0, 1).first()
        db.markRead(first.serial)
        assertEquals(1, db.readCount())
        db.unmarkRead(first.serial)
        assertEquals(0, db.readCount())
    }
}
