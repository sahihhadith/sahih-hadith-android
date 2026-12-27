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
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.JsonReader
import android.util.JsonToken
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader

class Db private constructor(private val appContext: Context) :
    SQLiteOpenHelper(appContext, NAME, null, SCHEMA) {

    companion object {
        const val NAME = "hadith.db"
        const val SCHEMA = 2
        const val BUNDLED_VERSION = 3
        const val BUNDLED_ASSET = "hadith-dataset-v1.json"

        @Volatile
        private var instance: Db? = null

        /** Test-only: drop the cached handle and the database file. */
        fun resetForTests(context: Context) {
            synchronized(Db::class.java) {
                try {
                    instance?.close()
                } catch (t: Throwable) {
                }
                instance = null
                try {
                    context.deleteDatabase(NAME)
                } catch (t: Throwable) {
                }
            }
        }

        fun get(context: Context): Db {
            instance?.let { return it }
            synchronized(Db::class.java) {
                instance?.let { return it }
                val db = Db(context.applicationContext)
                db.ensureSeeded()
                instance = db
                return db
            }
        }
    }

    private val selectBase =
        "SELECT h.serial,h.book,h.chapter,h.grade,h.matn,h.isnad,h.meaning,h.reference_line," +
            "COALESCE(p.read_at,0) AS read_at,CASE WHEN f.serial IS NULL THEN 0 ELSE 1 END AS fav " +
            "FROM hadiths h LEFT JOIN progress p ON p.serial=h.serial LEFT JOIN favourites f ON f.serial=h.serial"

    override fun onCreate(db: SQLiteDatabase) = createSchema(db)

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("CREATE TABLE IF NOT EXISTS legacy_stats(day TEXT PRIMARY KEY, count INTEGER NOT NULL)")
    }

    private fun createSchema(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS hadiths(serial INTEGER PRIMARY KEY, book TEXT NOT NULL, " +
                "chapter TEXT, grade TEXT, matn TEXT NOT NULL, isnad TEXT, meaning TEXT, " +
                "reference_line TEXT, narrations INTEGER, matn_n TEXT, meaning_n TEXT)"
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS progress(serial INTEGER PRIMARY KEY, read_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS favourites(serial INTEGER PRIMARY KEY, added_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS meta(k TEXT PRIMARY KEY, v TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS legacy_stats(day TEXT PRIMARY KEY, count INTEGER NOT NULL)")
    }

    @Synchronized
    fun ensureSeeded() {
        val db = writableDatabase
        if (scalar(db, "SELECT COUNT(*) FROM hadiths") > 0) return
        db.beginTransaction()
        try {
            db.delete("hadiths", null, null)
            val inserted = try {
                appContext.assets.open(BUNDLED_ASSET).use { importStream(db, it) }
            } catch (t: java.io.FileNotFoundException) {
                // no bundled dataset in this build: the app fills itself from the API on first run
                0
            }
            setMeta(db, "dataset_version", if (inserted > 0) BUNDLED_VERSION.toString() else "0")
            setMeta(db, "entry_count", inserted.toString())
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private class Entry(
        val serial: Int,
        val book: String,
        val chapter: String,
        val grade: String,
        val matn: String,
        val isnad: String,
        val meaning: String,
        val reference: String,
        val narrations: Int
    )

    private fun importStream(db: SQLiteDatabase, input: InputStream): Int {
        val st = db.compileStatement(
            "INSERT OR REPLACE INTO hadiths(serial,book,chapter,grade,matn,isnad,meaning," +
                "reference_line,narrations,matn_n,meaning_n) VALUES(?,?,?,?,?,?,?,?,?,?,?)"
        )
        var count = 0
        val reader = JsonReader(InputStreamReader(input, Charsets.UTF_8))
        reader.use { r ->
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "entries" -> {
                        r.beginArray()
                        while (r.hasNext()) {
                            val e = readEntry(r)
                            if (e != null) {
                                st.clearBindings()
                                st.bindLong(1, e.serial.toLong())
                                st.bindString(2, e.book)
                                st.bindString(3, e.chapter)
                                st.bindString(4, e.grade)
                                st.bindString(5, e.matn)
                                st.bindString(6, e.isnad)
                                st.bindString(7, e.meaning)
                                st.bindString(8, e.reference)
                                st.bindLong(9, e.narrations.toLong())
                                st.bindString(10, Arabic.normalize(e.matn))
                                st.bindString(11, Arabic.normalize(e.meaning))
                                st.executeInsert()
                                count++
                            }
                        }
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
        }
        return count
    }

    private fun readEntry(r: JsonReader): Entry? {
        var serial = 0
        var book = ""
        var chapter = ""
        var grade = ""
        var matn = ""
        var isnad = ""
        var meaning = ""
        var reference = ""
        var narrations = 0
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "serial" -> serial = if (r.peek() == JsonToken.NULL) { r.nextNull(); 0 } else r.nextInt()
                "book" -> book = str(r)
                "chapter" -> chapter = str(r)
                "grade" -> grade = str(r)
                "matn" -> matn = str(r)
                "isnad" -> isnad = str(r)
                "meaning" -> meaning = str(r)
                "reference_line" -> reference = str(r)
                "narrations" -> narrations = if (r.peek() == JsonToken.NULL) { r.nextNull(); 0 } else r.nextInt()
                else -> r.skipValue()
            }
        }
        r.endObject()
        if (serial <= 0 || matn.isBlank()) return null
        return Entry(serial, book, chapter, grade, matn, isnad, meaning, reference, narrations)
    }

    private fun str(r: JsonReader): String {
        return if (r.peek() == JsonToken.NULL) {
            r.nextNull()
            ""
        } else r.nextString()
    }

    fun importFromFile(file: File): Int {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("hadiths", null, null)
            val n = file.inputStream().use { importStream(db, it) }
            setMeta(db, "entry_count", n.toString())
            db.setTransactionSuccessful()
            return n
        } finally {
            db.endTransaction()
        }
    }

    private fun scalar(db: SQLiteDatabase, sql: String): Int {
        db.rawQuery(sql, null).use { c -> return if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    private fun setMeta(db: SQLiteDatabase, key: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO meta(k,v) VALUES(?,?)", arrayOf<Any>(key, value))
    }

    fun metaValue(key: String, fallback: String): String {
        readableDatabase.rawQuery("SELECT v FROM meta WHERE k=?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else fallback
        }
    }

    fun datasetVersion(): Int = metaValue("dataset_version", BUNDLED_VERSION.toString()).toIntOrNull() ?: BUNDLED_VERSION

    fun setDatasetVersion(version: Int) {
        setMeta(writableDatabase, "dataset_version", version.toString())
    }

    fun totalCount(): Int = scalar(readableDatabase, "SELECT COUNT(*) FROM hadiths")

    fun readCount(): Int = scalar(readableDatabase, "SELECT COUNT(*) FROM progress")

    fun favouriteCount(): Int = scalar(readableDatabase, "SELECT COUNT(*) FROM favourites")

    fun addFavourite(serial: Int, at: Long = System.currentTimeMillis()) {
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO favourites(serial,added_at) VALUES(?,?)", arrayOf<Any>(serial, at)
        )
    }

    fun addLegacyDay(day: String, count: Int) {
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO legacy_stats(day,count) VALUES(?,?)", arrayOf<Any>(day, count)
        )
    }

    class Diff(val total: Int, val changedMeanings: Int, val added: Int, val removed: Int)

    /** Swaps the hadith rows only: progress, favourites and the day log are untouched. */
    fun replaceWithApi(items: List<ApiHadith>, version: Int): Diff {
        val db = writableDatabase
        val previous = HashMap<Int, String>()
        readableDatabase.rawQuery("SELECT serial, meaning FROM hadiths", null).use { c ->
            while (c.moveToNext()) previous[c.getInt(0)] = c.getString(1) ?: ""
        }
        var changed = 0
        var added = 0
        val incoming = HashSet<Int>()
        for (item in items) {
            incoming.add(item.id)
            val old = previous[item.id]
            if (old == null) added++ else if (old != item.meaning) changed++
        }
        var removed = 0
        for (key in previous.keys) if (!incoming.contains(key)) removed++

        db.beginTransaction()
        try {
            db.delete("hadiths", null, null)
            val st = db.compileStatement(
                "INSERT OR REPLACE INTO hadiths(serial,book,chapter,grade,matn,isnad,meaning," +
                    "reference_line,narrations,matn_n,meaning_n) VALUES(?,?,?,?,?,?,?,?,?,?,?)"
            )
            for (item in items) {
                st.clearBindings()
                st.bindLong(1, item.id.toLong())
                st.bindString(2, item.book)
                st.bindString(3, item.chapter)
                st.bindString(4, item.grade)
                st.bindString(5, item.matn)
                st.bindString(6, item.isnad)
                st.bindString(7, item.meaning)
                st.bindString(8, item.referenceLine())
                st.bindLong(9, 0L)
                st.bindString(10, Arabic.normalize(item.matn))
                st.bindString(11, Arabic.normalize(item.meaning))
                st.executeInsert()
            }
            setMeta(db, "dataset_version", version.toString())
            setMeta(db, "entry_count", items.size.toString())
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return Diff(items.size, changed, added, removed)
    }

    fun importLegacy(
        readSerials: IntArray,
        favSerials: IntArray,
        days: List<Pair<String, Int>>,
        readAt: Long
    ): Int {
        val db = writableDatabase
        var inserted = 0
        db.beginTransaction()
        try {
            for (serial in readSerials) {
                db.execSQL(
                    "INSERT OR IGNORE INTO progress(serial,read_at) VALUES(?,?)",
                    arrayOf<Any>(serial, readAt)
                )
                inserted++
            }
            for (serial in favSerials) {
                db.execSQL(
                    "INSERT OR IGNORE INTO favourites(serial,added_at) VALUES(?,?)",
                    arrayOf<Any>(serial, readAt)
                )
            }
            for (day in days) {
                db.execSQL(
                    "INSERT OR REPLACE INTO legacy_stats(day,count) VALUES(?,?)",
                    arrayOf<Any>(day.first, day.second)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    fun legacyDays(): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        readableDatabase.rawQuery("SELECT day,count FROM legacy_stats ORDER BY day DESC", null).use { c ->
            while (c.moveToNext()) out.add(Pair(c.getString(0), c.getInt(1)))
        }
        return out
    }

    fun todayCount(): Int {
        val start = Arabic.startOfDay(System.currentTimeMillis())
        readableDatabase.rawQuery("SELECT COUNT(*) FROM progress WHERE read_at >= ?", arrayOf(start.toString())).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun readTimestamps(): List<Long> {
        val out = ArrayList<Long>()
        readableDatabase.rawQuery("SELECT read_at FROM progress ORDER BY read_at DESC", null).use { c ->
            while (c.moveToNext()) out.add(c.getLong(0))
        }
        return out
    }

    fun books(): List<String> {
        val out = ArrayList<String>()
        readableDatabase.rawQuery(
            "SELECT book FROM hadiths GROUP BY book ORDER BY MIN(serial)", null
        ).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    fun unreadPage(book: String?, offset: Int, limit: Int): List<Hadith> {
        val args = ArrayList<String>()
        val sb = StringBuilder(selectBase).append(" WHERE p.serial IS NULL")
        if (book != null) {
            sb.append(" AND h.book=?")
            args.add(book)
        }
        sb.append(" ORDER BY h.serial LIMIT ").append(limit).append(" OFFSET ").append(offset)
        return query(sb.toString(), args.toTypedArray())
    }

    fun readList(limit: Int = 500): List<Hadith> =
        query("$selectBase WHERE p.serial IS NOT NULL ORDER BY p.read_at DESC LIMIT $limit", emptyArray())

    fun favouriteList(limit: Int = 500): List<Hadith> =
        query("$selectBase WHERE f.serial IS NOT NULL ORDER BY f.added_at DESC LIMIT $limit", emptyArray())

    fun bySerial(serial: Int): Hadith? {
        val list = query("$selectBase WHERE h.serial=?", arrayOf(serial.toString()))
        return list.firstOrNull()
    }

    fun search(text: String, limit: Int = 300): List<Hadith> {
        val q = Arabic.normalize(text)
        if (q.isBlank()) return emptyList()
        val like = "%$q%"
        return query(
            "$selectBase WHERE h.matn_n LIKE ? OR h.meaning_n LIKE ? ORDER BY h.serial LIMIT $limit",
            arrayOf(like, like)
        )
    }

    private fun query(sql: String, args: Array<String>): List<Hadith> {
        val out = ArrayList<Hadith>()
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out.add(map(c))
        }
        return out
    }

    private fun map(c: Cursor): Hadith = Hadith(
        serial = c.getInt(0),
        book = c.getString(1),
        chapter = c.getString(2) ?: "",
        grade = c.getString(3) ?: "",
        matn = c.getString(4) ?: "",
        isnad = c.getString(5) ?: "",
        meaning = c.getString(6) ?: "",
        referenceLine = c.getString(7) ?: "",
        readAt = c.getLong(8),
        favourite = c.getInt(9) == 1
    )

    fun markRead(serial: Int, at: Long = System.currentTimeMillis()) {
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO progress(serial,read_at) VALUES(?,?)", arrayOf<Any>(serial, at)
        )
    }

    fun unmarkRead(serial: Int) {
        writableDatabase.execSQL("DELETE FROM progress WHERE serial=?", arrayOf<Any>(serial))
    }

    fun isFavourite(serial: Int): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM favourites WHERE serial=?", arrayOf(serial.toString())).use { c ->
            return c.moveToFirst()
        }
    }

    fun toggleFavourite(serial: Int): Boolean {
        if (isFavourite(serial)) {
            writableDatabase.execSQL("DELETE FROM favourites WHERE serial=?", arrayOf<Any>(serial))
            return false
        }
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO favourites(serial,added_at) VALUES(?,?)",
            arrayOf<Any>(serial, System.currentTimeMillis())
        )
        return true
    }
}
