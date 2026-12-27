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
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.TextInputEditText

class SearchActivity : AppCompatActivity() {

    private var adapter: HadithAdapter? = null
    private var emptyView: TextView? = null
    private var countView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var lastQuery = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        try {
            Fonts.applyUi(findViewById(android.R.id.content))
        } catch (t: Throwable) {
        }

        val a = HadithAdapter(HadithAdapter.MODE_SEARCH, ::open, ::onTick, ::onFav)
        adapter = a
        emptyView = findViewById(R.id.empty)
        countView = findViewById(R.id.results_count)
        val rv = findViewById<RecyclerView>(R.id.list)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = a

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }

        val input = findViewById<TextInputEditText>(R.id.input)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                pending?.let { handler.removeCallbacks(it) }
                val query = s?.toString().orEmpty()
                val run = Runnable { search(query) }
                pending = run
                handler.postDelayed(run, 220)
            }
        })
        input.requestFocus()
    }

    private fun search(query: String) {
        val a = adapter ?: return
        if (query.trim() == lastQuery) return
        lastQuery = query.trim()
        if (lastQuery.isEmpty()) {
            a.replaceAll(emptyList())
            countView?.text = ""
            emptyView?.visibility = View.GONE
            return
        }
        Thread {
            val items = Db.get(applicationContext).search(lastQuery)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                a.replaceAll(items)
                countView?.text = if (items.isEmpty()) "" else getString(R.string.results, Arabic.digits(items.size))
                emptyView?.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }.start()
    }

    private fun open(h: Hadith) {
        startActivity(DetailActivity.intent(this, h.serial))
    }

    private fun onTick(h: Hadith, position: Int) {
        if (position < 0) return
        Db.get(applicationContext).markRead(h.serial)
        adapter?.notifyItemChanged(position)
    }

    private fun onFav(h: Hadith, position: Int) {
        if (position < 0) return
        adapter?.setFavourite(position, Db.get(applicationContext).toggleFavourite(h.serial))
    }
}
