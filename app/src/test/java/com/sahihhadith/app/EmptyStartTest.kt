package com.sahihhadith.app

import android.content.Context
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * The configuration the published repo builds: no bundled dataset. A fresh install must open,
 * say plainly that the data is being fetched, and offer a button - not crash and not sit blank.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EmptyStartTest {

    @Test
    fun freshInstallWithoutDataShowsFetchPrompt() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Db.resetForTests(ctx)
        Assume.assumeFalse("this build bundles a dataset", TestSupport.hasBundledData(ctx))

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        // stay under the 4s automatic check so the test never touches the network
        repeat(12) {
            Thread.sleep(100)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        assertEquals(0, Db.get(ctx).totalCount())
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.empty_block).visibility)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_fetch).visibility)
    }
}
