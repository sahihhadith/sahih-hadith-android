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

import android.os.Bundle
import android.view.View
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        try {
            Fonts.applyUi(findViewById(android.R.id.content))
        } catch (t: Throwable) {
        }

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }

        val group = findViewById<RadioGroup>(R.id.night_group)
        when (Prefs.nightMode(this)) {
            Prefs.NIGHT_LIGHT -> group.check(R.id.night_light)
            Prefs.NIGHT_DARK -> group.check(R.id.night_dark)
            else -> group.check(R.id.night_auto)
        }
        group.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.night_light -> Prefs.NIGHT_LIGHT
                R.id.night_dark -> Prefs.NIGHT_DARK
                else -> Prefs.NIGHT_AUTO
            }
            Prefs.setNightMode(this, mode)
            Prefs.applyNightMode(this)
        }

        val seek = findViewById<SeekBar>(R.id.font_seek)
        val preview = findViewById<TextView>(R.id.font_preview)
        seek.max = 10
        seek.progress = Prefs.fontStep(this)
        preview.textSize = Fonts.matnSizeSp(this) + 2f
        Fonts.amiriOn(preview)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                Prefs.setFontStep(this@SettingsActivity, progress)
                preview.textSize = Fonts.matnSizeSp(this@SettingsActivity) + 2f
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })

        val status = findViewById<TextView>(R.id.update_status)
        val aboutText = findViewById<TextView>(R.id.about_text)
        val versionLine = findViewById<TextView>(R.id.version_line)

        Thread {
            val db = Db.get(applicationContext)
            val total = db.totalCount()
            val version = db.datasetVersion()
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                aboutText.text = getString(R.string.about_text, Arabic.digits(total))
                versionLine.text = getString(
                    R.string.version_line,
                    BuildConfig.VERSION_NAME,
                    Arabic.digits(version)
                )
            }
        }.start()

        findViewById<MaterialButton>(R.id.btn_update_data).setOnClickListener {
            status.setText(R.string.checking)
            ApiUpdater.check(this, true) { result ->
                status.text = ApiUpdater.summary(result)
                if (result.status == "applied") {
                    Thread {
                        val db = Db.get(applicationContext)
                        val total = db.totalCount()
                        val version = db.datasetVersion()
                        runOnUiThread {
                            if (isFinishing) return@runOnUiThread
                            aboutText.text = getString(R.string.about_text, Arabic.digits(total))
                            versionLine.text = getString(
                                R.string.version_line,
                                BuildConfig.VERSION_NAME,
                                Arabic.digits(version)
                            )
                        }
                    }.start()
                }
            }
        }

        findViewById<MaterialButton>(R.id.btn_update_app).setOnClickListener {
            status.setText(R.string.checking)
            Updater.checkApk(this, true) { version ->
                status.setText(getString(R.string.update_found) + " " + version)
                Updater.downloadAndInstall(this)
            }
        }
    }
}
