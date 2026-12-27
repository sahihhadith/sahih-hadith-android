package com.sahihhadith.app

import android.content.Context

/** The published repo carries no dataset; the app is expected to work with and without it. */
object TestSupport {
    fun hasBundledData(ctx: Context): Boolean = try {
        ctx.assets.open(Db.BUNDLED_ASSET).close()
        true
    } catch (t: Throwable) {
        false
    }
}
