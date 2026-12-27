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

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    private fun settle(activity: Activity, ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            Thread.sleep(100)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        activity.runOnUiThread { }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun shot(activity: Activity, name: String) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val view: View = activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(822, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1782, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val width = if (view.width > 0) view.width else 822
        val height = if (view.height > 0) view.height else 1782
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        val dir = File("/workspace/shots")
        dir.mkdirs()
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun captureScreens() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        settle(activity, 6000)
        shot(activity, "01-browse")

        val nav = activity.findViewById<BottomNavigationView>(R.id.bottom_nav)
        activity.runOnUiThread { nav.selectedItemId = R.id.nav_progress }
        settle(activity, 1500)
        shot(activity, "02-progress")

        activity.runOnUiThread { nav.selectedItemId = R.id.nav_read }
        settle(activity, 1500)
        shot(activity, "03-read-empty")

        val db = Db.get(ctx)
        val first = db.unreadPage(null, 0, 1).firstOrNull()
        if (first != null) {
            val detail = Robolectric.buildActivity(
                DetailActivity::class.java,
                DetailActivity.intent(ctx, first.serial)
            ).setup()
            settle(detail.get(), 2500)
            shot(detail.get(), "04-detail")
        }

        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        settle(settings.get(), 1500)
        shot(settings.get(), "05-settings")

        val search = Robolectric.buildActivity(SearchActivity::class.java).setup()
        settle(search.get(), 1200)
        shot(search.get(), "06-search")
    }
}
