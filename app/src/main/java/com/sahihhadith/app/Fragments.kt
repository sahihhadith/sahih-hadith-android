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
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar

private const val PAGE = 40

class BrowseFragment : Fragment(R.layout.fragment_browse), Refreshable {

    private var adapter: HadithAdapter? = null
    private var emptyView: TextView? = null
    private var emptyBlock: View? = null
    private var fetchButton: com.google.android.material.button.MaterialButton? = null
    private var progressText: TextView? = null
    private var progressBar: LinearProgressIndicator? = null
    private var chipGroup: ChipGroup? = null
    private var book: String? = null
    private var loading = false
    private var endReached = false
    private var chipsBuilt = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        try {
            Fonts.applyUi(view)
        } catch (t: Throwable) {
        }
        val a = HadithAdapter(HadithAdapter.MODE_BROWSE, ::open, ::onTick, ::onFav)
        adapter = a
        emptyView = view.findViewById(R.id.empty)
        emptyBlock = view.findViewById(R.id.empty_block)
        fetchButton = view.findViewById(R.id.btn_fetch)
        fetchButton?.setOnClickListener { fetchNow() }
        progressText = view.findViewById(R.id.progress_text)
        progressBar = view.findViewById(R.id.progress_bar)
        chipGroup = view.findViewById(R.id.chips)
        val rv = view.findViewById<RecyclerView>(R.id.list)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = a
        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val lm = rv.layoutManager as? LinearLayoutManager ?: return
                if (!loading && !endReached && lm.findLastVisibleItemPosition() >= a.itemCount - 6) {
                    loadPage(false)
                }
            }
        })
        if (!chipsBuilt) buildChips()
        loadPage(true)
    }

    private fun buildChips() {
        val ctx = context ?: return
        val group = chipGroup ?: return
        Thread {
            val books = Db.get(ctx).books()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                group.removeAllViews()
                val all = chipFor(getString(R.string.all_books))
                all.tag = null
                all.isChecked = true
                group.addView(all)
                for (name in books) {
                    val chip = chipFor(name)
                    chip.tag = name
                    group.addView(chip)
                }
                chipsBuilt = true
            }
        }.start()
    }

    private fun chipFor(label: String): Chip {
        val chip = layoutInflater.inflate(R.layout.item_chip, chipGroup, false) as Chip
        chip.text = label
        chip.setOnClickListener {
            book = chip.tag as String?
            loadPage(true)
        }
        return chip
    }

    private fun loadPage(reset: Boolean) {
        val a = adapter ?: return
        val ctx = context ?: return
        if (loading) return
        loading = true
        if (reset) endReached = false
        val offset = if (reset) 0 else a.size()
        val filter = book
        Thread {
            val db = Db.get(ctx)
            val page = db.unreadPage(filter, offset, PAGE)
            val total = db.totalCount()
            val read = db.readCount()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                if (reset) a.clear()
                a.addAll(page)
                endReached = page.size < PAGE
                loading = false
                renderHeader(read, total, a.itemCount)
            }
        }.start()
    }

    private fun renderHeader(read: Int, total: Int, shown: Int) {
        // with no data yet, a "0 of 0" progress line reads as broken - hide it until there is something
        progressText?.visibility = if (total == 0) View.GONE else View.VISIBLE
        progressBar?.visibility = if (total == 0) View.GONE else View.VISIBLE
        progressText?.text = getString(R.string.read_of_total, Arabic.digits(read), Arabic.digits(total))
        progressBar?.max = total
        progressBar?.setProgressCompat(read, true)
        emptyView?.setText(if (total == 0) R.string.empty_no_data else R.string.empty_browse)
        emptyBlock?.visibility = if (shown == 0) View.VISIBLE else View.GONE
        fetchButton?.visibility = if (total == 0) View.VISIBLE else View.GONE
    }

    /** Fresh install with no bundled data: let the user pull the dataset on demand. */
    private fun fetchNow() {
        val ctx = context ?: return
        val button = fetchButton ?: return
        button.isEnabled = false
        button.setText(R.string.fetching)
        try {
            ApiUpdater.check(ctx, true) { result ->
                if (!isAdded) return@check
                button.isEnabled = true
                button.setText(R.string.fetch_now)
                if (result.status == "applied") {
                    loadPage(true)
                } else {
                    try {
                        Snackbar.make(requireView(), R.string.fetch_failed, Snackbar.LENGTH_LONG).show()
                    } catch (t: Throwable) {
                    }
                }
            }
        } catch (t: Throwable) {
            button.isEnabled = true
            button.setText(R.string.fetch_now)
        }
    }

    override fun onShown() {
        val a = adapter ?: return
        val ctx = context ?: return
        if (a.itemCount == 0) {
            loadPage(true)
            return
        }
        val limit = maxOf(a.size(), PAGE)
        val filter = book
        Thread {
            val db = Db.get(ctx)
            val items = db.unreadPage(filter, 0, limit)
            val total = db.totalCount()
            val read = db.readCount()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                a.replaceAll(items)
                renderHeader(read, total, a.itemCount)
            }
        }.start()
    }

    private fun open(h: Hadith) {
        startActivity(DetailActivity.intent(requireContext(), h.serial))
    }

    private fun onTick(h: Hadith, position: Int) {
        val ctx = context ?: return
        val a = adapter ?: return
        if (position < 0) return
        Db.get(ctx).markRead(h.serial)
        a.removeAt(position)
        Thread {
            val db = Db.get(ctx)
            val total = db.totalCount()
            val read = db.readCount()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                renderHeader(read, total, a.itemCount)
            }
        }.start()
        Snackbar.make(requireView(), R.string.marked_read, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) {
                Db.get(ctx).unmarkRead(h.serial)
                loadPage(true)
                (activity as? MainActivity)?.onDataChanged()
            }.show()
    }

    private fun onFav(h: Hadith, position: Int) {
        val ctx = context ?: return
        val a = adapter ?: return
        if (position < 0) return
        val fav = Db.get(ctx).toggleFavourite(h.serial)
        a.setFavourite(position, fav)
    }
}

class ReadFragment : Fragment(R.layout.fragment_list), Refreshable {

    private var adapter: HadithAdapter? = null
    private var emptyView: TextView? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        try {
            Fonts.applyUi(view)
        } catch (t: Throwable) {
        }
        val a = HadithAdapter(HadithAdapter.MODE_READ, ::open, ::onTick, ::onFav)
        adapter = a
        emptyView = view.findViewById(R.id.empty)
        emptyView?.setText(R.string.empty_read)
        val rv = view.findViewById<RecyclerView>(R.id.list)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = a
        load()
    }

    override fun onShown() = load()

    private fun load() {
        val a = adapter ?: return
        val ctx = context ?: return
        Thread {
            val items = Db.get(ctx).readList()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                a.replaceAll(items)
                emptyView?.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }.start()
    }

    private fun open(h: Hadith) {
        startActivity(DetailActivity.intent(requireContext(), h.serial))
    }

    private fun onTick(h: Hadith, position: Int) {
        val ctx = context ?: return
        val a = adapter ?: return
        if (position < 0) return
        Db.get(ctx).unmarkRead(h.serial)
        a.removeAt(position)
        emptyView?.visibility = if (a.itemCount == 0) View.VISIBLE else View.GONE
        (activity as? MainActivity)?.onDataChanged()
    }

    private fun onFav(h: Hadith, position: Int) {
        val ctx = context ?: return
        val a = adapter ?: return
        if (position < 0) return
        a.setFavourite(position, Db.get(ctx).toggleFavourite(h.serial))
    }
}

class FavoritesFragment : Fragment(R.layout.fragment_list), Refreshable {

    private var adapter: HadithAdapter? = null
    private var emptyView: TextView? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        try {
            Fonts.applyUi(view)
        } catch (t: Throwable) {
        }
        val a = HadithAdapter(HadithAdapter.MODE_FAV, ::open, ::onTick, ::onFav)
        adapter = a
        emptyView = view.findViewById(R.id.empty)
        emptyView?.setText(R.string.empty_fav)
        val rv = view.findViewById<RecyclerView>(R.id.list)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = a
        load()
    }

    override fun onShown() = load()

    private fun load() {
        val a = adapter ?: return
        val ctx = context ?: return
        Thread {
            val items = Db.get(ctx).favouriteList()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                a.replaceAll(items)
                emptyView?.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }.start()
    }

    private fun open(h: Hadith) {
        startActivity(DetailActivity.intent(requireContext(), h.serial))
    }

    private fun onTick(h: Hadith, position: Int) {
        val ctx = context ?: return
        val a = adapter ?: return
        if (position < 0) return
        Db.get(ctx).markRead(h.serial)
        a.notifyItemChanged(position)
        Snackbar.make(requireView(), R.string.marked_read, Snackbar.LENGTH_SHORT).show()
        (activity as? MainActivity)?.onDataChanged()
    }

    private fun onFav(h: Hadith, position: Int) {
        val ctx = context ?: return
        val a = adapter ?: return
        if (position < 0) return
        val fav = Db.get(ctx).toggleFavourite(h.serial)
        if (!fav) {
            a.removeAt(position)
            emptyView?.visibility = if (a.itemCount == 0) View.VISIBLE else View.GONE
        } else {
            a.setFavourite(position, true)
        }
    }
}

class ProgressFragment : Fragment(R.layout.fragment_progress), Refreshable {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) = render()

    override fun onShown() = render()

    private fun render() {
        val ctx = context ?: return
        Thread {
            val db = Db.get(ctx)
            val total = db.totalCount()
            val read = db.readCount()
            val today = db.todayCount()
            val stamps = db.readTimestamps()
            val legacyDays = db.legacyDays()
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                bind(total, read, today, stamps, legacyDays)
            }
        }.start()
    }

    private fun parseDay(day: String): Long? = try {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(day)?.time
    } catch (t: Throwable) {
        null
    }

    private fun bind(total: Int, read: Int, today: Int, stamps: List<Long>, legacyDays: List<Pair<String, Int>>) {
        val root = view ?: return
        val todayView = root.findViewById<TextView>(R.id.today_count)
        todayView.text = getString(R.string.today_count, Arabic.digits(today))
        Fonts.amiriOn(todayView)
        root.findViewById<TextView>(R.id.today_date).text =
            Arabic.weekdayDate(System.currentTimeMillis())

        root.findViewById<TextView>(R.id.overall_text).text =
            getString(R.string.read_of_total, Arabic.digits(read), Arabic.digits(total))
        val bar = root.findViewById<LinearProgressIndicator>(R.id.overall_bar)
        bar.max = maxOf(total, 1)
        bar.setProgressCompat(read, true)
        root.findViewById<TextView>(R.id.overall_left).text =
            getString(R.string.remaining, Arabic.digits(maxOf(total - read, 0)))

        val container = root.findViewById<LinearLayout>(R.id.days_container)
        container.removeAllViews()
        val counts = HashMap<String, Int>()
        for (stamp in stamps) {
            if (stamp <= LegacyImport.LEGACY_READ_AT) continue
            val key = Arabic.dayKey(Arabic.startOfDay(stamp))
            counts[key] = (counts[key] ?: 0) + 1
        }
        for (entry in legacyDays) {
            counts[entry.first] = (counts[entry.first] ?: 0) + entry.second
        }
        val days = ArrayList<Pair<Long, Int>>()
        for (key in counts.keys.sortedDescending()) {
            val millis = parseDay(key) ?: continue
            days.add(Pair(millis, counts[key] ?: 0))
            if (days.size >= 30) break
        }
        root.findViewById<View>(R.id.days_empty).visibility =
            if (days.isEmpty()) View.VISIBLE else View.GONE
        val maxCount = days.maxOfOrNull { it.second } ?: 1
        for ((dayStart, count) in days) {
            val row = layoutInflater.inflate(R.layout.item_day, container, false)
            row.findViewById<TextView>(R.id.day_label).text = Arabic.readLabel(dayStart)
            row.findViewById<TextView>(R.id.day_count).text = Arabic.digits(count)
            val dayBar = row.findViewById<View>(R.id.day_bar)
            row.post {
                val width = row.width
                if (width > 0) {
                    val params = dayBar.layoutParams
                    params.width = maxOf((width.toFloat() * count / maxCount).toInt(), 6)
                    dayBar.layoutParams = params
                }
            }
            container.addView(row)
        }
    }
}
