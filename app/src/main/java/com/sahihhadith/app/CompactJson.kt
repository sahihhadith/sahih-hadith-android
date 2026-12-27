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

import java.security.MessageDigest

/**
 * Minimal JSON tree that keeps key order and the exact number text, so the API's checksum
 * (taken over compact JSON in id order) can be reproduced byte for byte. Re-serialising from
 * a typed model cannot be trusted for that: any field the model does not know is lost.
 */
sealed class JNode

class JObj(val fields: List<Pair<String, JNode>>) : JNode() {
    fun get(name: String): JNode? {
        for (field in fields) if (field.first == name) return field.second
        return null
    }
}

class JArr(val items: List<JNode>) : JNode()
class JStr(val value: String) : JNode()
class JNum(val raw: String) : JNode()
class JBool(val value: Boolean) : JNode()
object JNull : JNode()

object CompactJson {

    fun parse(text: String): JNode? {
        val parser = Parser(text)
        return try {
            parser.skipWhitespace()
            val node = parser.value()
            parser.skipWhitespace()
            node
        } catch (t: Throwable) {
            null
        }
    }

    fun compact(node: JNode): String {
        val sb = StringBuilder(256)
        write(node, sb)
        return sb.toString()
    }

    private fun write(node: JNode, sb: StringBuilder) {
        when (node) {
            is JObj -> {
                sb.append('{')
                node.fields.forEachIndexed { index, field ->
                    if (index > 0) sb.append(',')
                    quote(field.first, sb)
                    sb.append(':')
                    write(field.second, sb)
                }
                sb.append('}')
            }
            is JArr -> {
                sb.append('[')
                node.items.forEachIndexed { index, item ->
                    if (index > 0) sb.append(',')
                    write(item, sb)
                }
                sb.append(']')
            }
            is JStr -> quote(node.value, sb)
            is JNum -> sb.append(node.raw)
            is JBool -> sb.append(if (node.value) "true" else "false")
            JNull -> sb.append("null")
        }
    }

    private val HEX = "0123456789abcdef".toCharArray()

    private fun quote(value: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (ch < ' ') {
                    val v = ch.code
                    sb.append("\\u")
                    sb.append(HEX[(v ushr 12) and 0xF]).append(HEX[(v ushr 8) and 0xF])
                        .append(HEX[(v ushr 4) and 0xF]).append(HEX[v and 0xF])
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val text: String) {
        private var index = 0

        fun skipWhitespace() {
            while (index < text.length) {
                val c = text[index]
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') index++ else return
            }
        }

        fun value(): JNode {
            skipWhitespace()
            if (index >= text.length) throw IllegalStateException("unexpected end")
            return when (val c = text[index]) {
                '{' -> obj()
                '[' -> array()
                '"' -> JStr(string())
                't' -> { expect("true"); JBool(true) }
                'f' -> { expect("false"); JBool(false) }
                'n' -> { expect("null"); JNull }
                else -> if (c == '-' || c in '0'..'9') number() else throw IllegalStateException("bad char $c")
            }
        }

        private fun expect(word: String) {
            if (!text.startsWith(word, index)) throw IllegalStateException("expected $word")
            index += word.length
        }

        private fun obj(): JObj {
            index++ // {
            val fields = ArrayList<Pair<String, JNode>>()
            skipWhitespace()
            if (index < text.length && text[index] == '}') { index++; return JObj(fields) }
            while (true) {
                skipWhitespace()
                val key = string()
                skipWhitespace()
                if (text[index] != ':') throw IllegalStateException("expected :")
                index++
                fields.add(Pair(key, value()))
                skipWhitespace()
                when (text[index]) {
                    ',' -> index++
                    '}' -> { index++; return JObj(fields) }
                    else -> throw IllegalStateException("expected , or }")
                }
            }
        }

        private fun array(): JArr {
            index++ // [
            val items = ArrayList<JNode>()
            skipWhitespace()
            if (index < text.length && text[index] == ']') { index++; return JArr(items) }
            while (true) {
                items.add(value())
                skipWhitespace()
                when (text[index]) {
                    ',' -> index++
                    ']' -> { index++; return JArr(items) }
                    else -> throw IllegalStateException("expected , or ]")
                }
            }
        }

        private fun string(): String {
            if (text[index] != '"') throw IllegalStateException("expected string")
            index++
            val sb = StringBuilder(32)
            while (true) {
                val c = text[index]
                index++
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val esc = text[index]
                        index++
                        when (esc) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val code = text.substring(index, index + 4).toInt(16)
                                index += 4
                                sb.append(code.toChar())
                            }
                            else -> throw IllegalStateException("bad escape")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun number(): JNum {
            val start = index
            if (text[index] == '-') index++
            while (index < text.length) {
                val c = text[index]
                if (c in '0'..'9' || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') index++ else break
            }
            return JNum(text.substring(start, index))
        }
    }

    fun sha256Hex(digest: MessageDigest): String {
        val bytes = digest.digest()
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return sb.toString()
    }

    /** Hash of a page's items, for tests: the same form the manifest checksum uses. */
    fun hashOfPageItems(pageText: String): String? {
        val root = parse(pageText) as? JObj ?: return null
        val items = (root.get("items") as? JArr)?.items ?: return null
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update('['.code.toByte())
        items.forEachIndexed { index, item ->
            if (index > 0) digest.update(','.code.toByte())
            digest.update(compact(item).toByteArray(Charsets.UTF_8))
        }
        digest.update(']'.code.toByte())
        return sha256Hex(digest)
    }
}
