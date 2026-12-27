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

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

class HadithAdapter(
    private val mode: Int,
    private val onClick: (Hadith) -> Unit,
    private val onTick: (Hadith, Int) -> Unit,
    private val onFav: (Hadith, Int) -> Unit
) : RecyclerView.Adapter<HadithAdapter.VH>() {

    companion object {
        const val MODE_BROWSE = 0
        const val MODE_READ = 1
        const val MODE_FAV = 2
        const val MODE_SEARCH = 3
    }

    private val items = ArrayList<Hadith>()

    fun addAll(list: List<Hadith>) {
        if (list.isEmpty()) return
        val start = items.size
        items.addAll(list)
        notifyItemRangeInserted(start, list.size)
    }

    fun replaceAll(list: List<Hadith>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun clear() {
        val n = items.size
        if (n == 0) return
        items.clear()
        notifyItemRangeRemoved(0, n)
    }

    fun removeAt(position: Int) {
        if (position < 0 || position >= items.size) return
        items.removeAt(position)
        notifyItemRemoved(position)
    }

    fun setFavourite(position: Int, fav: Boolean) {
        if (position < 0 || position >= items.size) return
        items[position] = items[position].copy(favourite = fav)
        notifyItemChanged(position)
    }

    fun refreshSizes() = notifyDataSetChanged()

    fun size(): Int = items.size

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_hadith, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val h = items[position]
        val ctx = holder.itemView.context
        holder.badge.text = Arabic.digits(h.serial)
        holder.book.text = h.book
        holder.grade.text = h.grade
        holder.matn.text = h.matn
        holder.matn.textSize = Fonts.matnSizeSp(ctx)
        holder.matn.typeface = Fonts.amiri(ctx)
        holder.book.typeface = Fonts.uiSemi(ctx)
        holder.grade.typeface = Fonts.ui(ctx)
        holder.metaLine.typeface = Fonts.ui(ctx)
        holder.badge.typeface = Fonts.uiMedium(ctx)
        holder.card.setOnClickListener { onClick(h) }
        holder.btnFav.setImageResource(if (h.favourite) R.drawable.ic_star_filled else R.drawable.ic_star)
        holder.btnFav.setOnClickListener { onFav(h, holder.bindingAdapterPosition) }

        when (mode) {
            MODE_READ -> {
                holder.btnTick.text = ctx.getString(R.string.undo)
                holder.btnTick.setIconResource(R.drawable.ic_undo)
                if (h.readAt > LegacyImport.LEGACY_READ_AT) {
                    holder.metaLine.visibility = View.VISIBLE
                    holder.metaLine.text = Arabic.readLabel(h.readAt)
                } else {
                    holder.metaLine.visibility = View.GONE
                }
            }
            MODE_SEARCH -> {
                holder.btnTick.text = ctx.getString(R.string.done_tick)
                holder.btnTick.setIconResource(R.drawable.ic_check)
                if (h.readAt > 0L) {
                    holder.metaLine.visibility = View.VISIBLE
                    holder.metaLine.text = ctx.getString(R.string.done_label)
                } else {
                    holder.metaLine.visibility = View.GONE
                }
            }
            else -> {
                holder.btnTick.text = ctx.getString(R.string.done_tick)
                holder.btnTick.setIconResource(R.drawable.ic_check)
                holder.metaLine.visibility = View.GONE
            }
        }
        holder.btnTick.setOnClickListener { onTick(h, holder.bindingAdapterPosition) }
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val card: MaterialCardView = view.findViewById(R.id.card)
        val badge: TextView = view.findViewById(R.id.badge)
        val book: TextView = view.findViewById(R.id.book)
        val grade: TextView = view.findViewById(R.id.grade)
        val matn: TextView = view.findViewById(R.id.matn)
        val metaLine: TextView = view.findViewById(R.id.meta_line)
        val btnFav: ImageButton = view.findViewById(R.id.btn_fav)
        val btnTick: MaterialButton = view.findViewById(R.id.btn_tick)
    }
}
