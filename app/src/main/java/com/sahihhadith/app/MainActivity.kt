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

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.snackbar.Snackbar

interface Refreshable {
    fun onShown()
}

class MainActivity : AppCompatActivity() {

    private lateinit var overlay: View
    private lateinit var bottomNav: BottomNavigationView
    private val fragments: List<Fragment> =
        listOf(BrowseFragment(), ReadFragment(), FavoritesFragment(), ProgressFragment())
    private var ready = false
    private var current = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crash = try {
            CrashLog.read(this)
        } catch (t: Throwable) {
            null
        }
        if (crash != null) {
            showCrashScreen(crash)
            return
        }
        try {
            startNormal()
        } catch (t: Throwable) {
            Log.e(TAG, "startup", t)
            showCrashScreen(Log.getStackTraceString(t))
        }
    }

    private fun startNormal() {
        setContentView(R.layout.activity_main)
        overlay = findViewById(R.id.loading)
        bottomNav = findViewById(R.id.bottom_nav)

        try {
            Fonts.applyUi(findViewById(android.R.id.content))
            Fonts.amiriOn(findViewById(R.id.app_title))
        } catch (t: Throwable) {
            Log.e(TAG, "fonts", t)
        }

        findViewById<View>(R.id.btn_search).setOnClickListener {
            startActivity(Intent(this, SearchActivity::class.java))
        }
        findViewById<View>(R.id.btn_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        supportFragmentManager.beginTransaction().apply {
            fragments.forEachIndexed { index, fragment ->
                add(R.id.container, fragment, "tab$index")
                hide(fragment)
            }
        }.commitNowAllowingStateLoss()

        bottomNav.setOnItemSelectedListener { item ->
            val index = when (item.itemId) {
                R.id.nav_browse -> 0
                R.id.nav_read -> 1
                R.id.nav_fav -> 2
                else -> 3
            }
            if (ready) showTab(index)
            true
        }

        loadDatabase()
        try {
            Updater.checkApk(this, false) { version -> promptUpdate(version) }
        } catch (t: Throwable) {
            Log.e(TAG, "update check", t)
        }
        Handler(Looper.getMainLooper()).postDelayed({ checkContent() }, 4000)
    }

    private fun loadDatabase() {
        Thread {
            var failure: String? = null
            try {
                Db.get(applicationContext)
            } catch (t: Throwable) {
                Log.e(TAG, "seeding", t)
                failure = Log.getStackTraceString(t)
            }
            val message = failure
            runOnUiThread {
                if (message != null) {
                    showSeedError(message)
                    return@runOnUiThread
                }
                ready = true
                overlay.visibility = View.GONE
                try {
                    showTab(current)
                } catch (t: Throwable) {
                    Log.e(TAG, "show tab", t)
                }
                // the old app's storage is read only after the first screen is up
                Handler(Looper.getMainLooper()).postDelayed({ startImport() }, 2500)
            }
        }.start()
    }

    private fun checkContent() {
        try {
            ApiUpdater.check(this, false) { result ->
                if (result.status == "applied") {
                    try {
                        onDataChanged()
                        Snackbar.make(
                            findViewById(R.id.container),
                            ApiUpdater.summary(result),
                            Snackbar.LENGTH_LONG
                        ).show()
                    } catch (t: Throwable) {
                        Log.e(TAG, "content update ui", t)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "content check", t)
        }
    }

    private fun startImport() {
        try {
            LegacyImport.run(this) { count ->
                if (count > 0) {
                    onDataChanged()
                    Snackbar.make(
                        findViewById(R.id.container),
                        "تم نقل " + Arabic.digits(count) + " حديث من النسخة القديمة",
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "legacy import", t)
        }
    }

    private fun showCrashScreen(details: String) {
        val view = ErrorScreen.build(
            this,
            "التطبيق قفل آخر مرة. ده التفاصيل:",
            details,
            onRetry = {
                CrashLog.clear(this)
                recreate()
            },
            onSkipImport = {
                CrashLog.clear(this)
                markImportSkipped()
                recreate()
            }
        )
        setContentView(view)
    }

    private fun showSeedError(details: String) {
        val view = ErrorScreen.build(
            this,
            "مش قادر يجهّز بيانات الأحاديث. جرّب تقفل التطبيق وتفتحه تاني، ولو حصل تاني ابعت التفاصيل دي:",
            details,
            onRetry = { recreate() },
            onSkipImport = null
        )
        setContentView(view)
    }

    private fun markImportSkipped() {
        try {
            getSharedPreferences("sahih_prefs", MODE_PRIVATE)
                .edit()
                .putBoolean("legacy_done", true)
                .apply()
        } catch (t: Throwable) {
            Log.e(TAG, "skip import", t)
        }
    }

    private fun showTab(index: Int) {
        current = index
        supportFragmentManager.beginTransaction().apply {
            fragments.forEachIndexed { i, fragment ->
                if (i == index) show(fragment) else hide(fragment)
            }
        }.commitAllowingStateLoss()
        (fragments[index] as? Refreshable)?.onShown()
    }

    fun onDataChanged() {
        fragments.forEach { (it as? Refreshable)?.onShown() }
    }

    fun promptUpdate(versionName: String) {
        try {
            Snackbar.make(
                findViewById(R.id.container),
                getString(R.string.update_banner, versionName),
                Snackbar.LENGTH_LONG
            ).setAction(R.string.download) { Updater.downloadAndInstall(this) }.show()
        } catch (t: Throwable) {
            Log.e(TAG, "update prompt", t)
        }
    }

    override fun onResume() {
        super.onResume()
        if (ready) {
            try {
                (fragments[current] as? Refreshable)?.onShown()
            } catch (t: Throwable) {
                Log.e(TAG, "resume refresh", t)
            }
        }
    }

    companion object {
        private const val TAG = "SahihHadith"
    }
}
