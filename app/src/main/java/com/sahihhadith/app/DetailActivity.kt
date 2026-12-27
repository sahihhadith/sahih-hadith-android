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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.google.android.material.button.MaterialButton

class DetailActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_SERIAL = "serial"

        fun intent(context: Context, serial: Int): Intent =
            Intent(context, DetailActivity::class.java).putExtra(EXTRA_SERIAL, serial)
    }

    private var hadith: Hadith? = null
    private lateinit var tickButton: MaterialButton
    private lateinit var favButton: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)
        try {
            Fonts.applyUi(findViewById(android.R.id.content))
        } catch (t: Throwable) {
        }

        tickButton = findViewById(R.id.btn_tick)
        favButton = findViewById(R.id.btn_fav)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<View>(R.id.chain_header).setOnClickListener { toggleChain() }
        findViewById<View>(R.id.btn_copy).setOnClickListener { copyHadith() }
        findViewById<View>(R.id.btn_share).setOnClickListener { shareImage() }
        tickButton.setOnClickListener { toggleRead() }
        favButton.setOnClickListener { toggleFavourite() }

        val serial = intent.getIntExtra(EXTRA_SERIAL, 0)
        Thread {
            val h = Db.get(applicationContext).bySerial(serial)
            runOnUiThread { if (!isFinishing) h?.let { bind(it) } }
        }.start()
    }

    private fun bind(h: Hadith) {
        hadith = h
        findViewById<TextView>(R.id.badge).text = Arabic.digits(h.serial)
        findViewById<TextView>(R.id.book).text = h.book
        findViewById<TextView>(R.id.grade).text = h.grade
        findViewById<TextView>(R.id.header_title).text = getString(R.string.hadith_number, Arabic.digits(h.serial))
        val matnView = findViewById<TextView>(R.id.matn)
        matnView.text = h.matn
        matnView.textSize = Fonts.matnSizeSp(this) + 2f
        Fonts.amiriOn(matnView, findViewById(R.id.isnad))
        Fonts.uiSemiOn(findViewById(R.id.book), findViewById(R.id.header_title))
        findViewById<TextView>(R.id.meaning).text = h.meaning
        findViewById<TextView>(R.id.reference).text =
            if (h.referenceLine.isBlank()) h.chapter else h.referenceLine
        findViewById<View>(R.id.chain_block).visibility = if (h.hasChain) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.isnad).text = h.isnad
        renderRead()
        renderFavourite()
    }

    private fun renderRead() {
        val h = hadith ?: return
        if (h.readAt > 0L) {
            tickButton.setText(R.string.done_label)
            tickButton.setIconResource(R.drawable.ic_check)
        } else {
            tickButton.setText(R.string.done_tick)
            tickButton.setIconResource(R.drawable.ic_check)
        }
    }

    private fun renderFavourite() {
        val h = hadith ?: return
        favButton.setImageResource(if (h.favourite) R.drawable.ic_star_filled else R.drawable.ic_star)
    }

    private fun toggleRead() {
        val h = hadith ?: return
        val db = Db.get(applicationContext)
        if (h.readAt > 0L) {
            db.unmarkRead(h.serial)
            hadith = h.copy(readAt = 0L)
            Toast.makeText(this, R.string.unmarked_read, Toast.LENGTH_SHORT).show()
        } else {
            val now = System.currentTimeMillis()
            db.markRead(h.serial, now)
            hadith = h.copy(readAt = now)
            Toast.makeText(this, R.string.marked_read, Toast.LENGTH_SHORT).show()
        }
        renderRead()
    }

    private fun toggleFavourite() {
        val h = hadith ?: return
        val fav = Db.get(applicationContext).toggleFavourite(h.serial)
        hadith = h.copy(favourite = fav)
        renderFavourite()
    }

    private fun toggleChain() {
        val body = findViewById<TextView>(R.id.isnad)
        val arrow = findViewById<ImageView>(R.id.chain_arrow)
        val show = body.visibility != View.VISIBLE
        body.visibility = if (show) View.VISIBLE else View.GONE
        arrow.animate().rotation(if (show) 180f else 0f).setDuration(160).start()
    }

    private fun copyHadith() {
        val h = hadith ?: return
        val text = buildString {
            append(h.matn.trim()).append("\n\n")
            append(getString(R.string.meaning_title)).append(": ").append(h.meaning.trim()).append("\n\n")
            if (h.referenceLine.isNotBlank()) append(h.referenceLine).append("\n")
            append("— ").append(getString(R.string.app_name))
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    private fun shareImage() {
        val h = hadith ?: return
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val file = ShareImage.build(applicationContext, h)
                runOnUiThread {
                    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(send, getString(R.string.share_image)))
                }
            } catch (t: Throwable) {
                runOnUiThread { Toast.makeText(this, R.string.share_failed, Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }
}
