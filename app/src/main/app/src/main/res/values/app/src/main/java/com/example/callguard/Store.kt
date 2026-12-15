package com.example.callguard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Entry(val name: String, val phone: String, val time: Long = 0, val reason: String = "")

/** تخزين محلي فقط على الموبايل (SharedPreferences). */
class Store(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("guard", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = p.getBoolean("enabled", true)
        set(v) { p.edit().putBoolean("enabled", v).apply() }

    /** favorites | blacklist */
    var mode: String
        get() = p.getString("mode", "favorites") ?: "favorites"
        set(v) { p.edit().putString("mode", v).apply() }

    /** silence | reject */
    var action: String
        get() = p.getString("action", "silence") ?: "silence"
        set(v) { p.edit().putString("action", v).apply() }

    fun blacklist(): List<Entry> = read("bl")
    fun log(): List<Entry> = read("log")

    fun addBlack(e: Entry) {
        if (blacklist().any { sameNumber(it.phone, e.phone) }) return
        write("bl", blacklist() + e)
    }
    fun removeBlack(phone: String) = write("bl", blacklist().filterNot { it.phone == phone })
    fun addLog(e: Entry) = write("log", (listOf(e) + log()).take(200))
    fun clearLog() = write("log", emptyList())

    private fun read(k: String): List<Entry> {
        val a = JSONArray(p.getString(k, "[]"))
        return List(a.length()) {
            val o = a.getJSONObject(it)
            Entry(o.optString("n"), o.optString("p"), o.optLong("t"), o.optString("r"))
        }
    }

    private fun write(k: String, l: List<Entry>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("n", it.name).put("p", it.phone).put("t", it.time).put("r", it.reason)) }
        p.edit().putString(k, a.toString()).apply()
    }

    companion object {
        /** مطابقة الأرقام بآخر 9 أرقام عشان 010.. و +2010.. يكونوا نفس الرقم */
        fun sameNumber(a: String, b: String): Boolean {
            val x = a.filter { it.isDigit() }.takeLast(9)
            val y = b.filter { it.isDigit() }.takeLast(9)
            return x.length >= 5 && x == y
        }
    }
}
