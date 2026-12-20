// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.pernambucopirate.enclosed.data

import io.github.pernambucopirate.enclosed.core.ALL_DAYS
import io.github.pernambucopirate.enclosed.core.FocusSession
import io.github.pernambucopirate.enclosed.core.Lockdown
import io.github.pernambucopirate.enclosed.core.Purpose
import io.github.pernambucopirate.enclosed.core.Rule
import io.github.pernambucopirate.enclosed.core.TimeWindow
import org.json.JSONArray
import org.json.JSONObject

/** Serialização simples em JSON (org.json já vem no Android). */
object Codec {

    fun rulesTo(rules: List<Rule>): String {
        val arr = JSONArray()
        rules.forEach { arr.put(ruleTo(it)) }
        return arr.toString()
    }

    private fun ruleTo(r: Rule): JSONObject {
        val o = JSONObject()
        o.put("id", r.id)
        o.put("name", r.name)
        val pk = JSONArray()
        r.packages.forEach { pk.put(it) }
        o.put("packages", pk)
        o.put("enabled", r.enabled)
        o.put("limit", r.dailyLimitMin)
        o.put("perApp", r.limitPerApp)
        o.put("limitDays", r.limitDays)
        val ws = JSONArray()
        r.windows.forEach { w ->
            val x = JSONObject()
            x.put("s", w.start)
            x.put("e", w.end)
            x.put("d", w.days)
            ws.put(x)
        }
        o.put("windows", ws)
        o.put("blockSites", r.blockSites)
        val ex = JSONArray()
        r.extraSites.forEach { ex.put(it) }
        o.put("extraSites", ex)
        o.put("pause", r.pauseSeconds)
        o.put("maxOpens", r.maxOpens)
        return o
    }

    fun rulesFrom(s: String?): List<Rule> {
        if (s.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(s)
            val out = ArrayList<Rule>()
            for (i in 0 until a.length()) out.add(ruleFrom(a.getJSONObject(i)))
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun ruleFrom(o: JSONObject): Rule {
        val pk = HashSet<String>()
        val p = o.optJSONArray("packages")
        if (p != null) for (i in 0 until p.length()) pk.add(p.getString(i))
        val ws = ArrayList<TimeWindow>()
        val w = o.optJSONArray("windows")
        if (w != null) {
            for (i in 0 until w.length()) {
                val x = w.getJSONObject(i)
                ws.add(TimeWindow(x.getInt("s"), x.getInt("e"), x.optInt("d", ALL_DAYS)))
            }
        }
        val extra = ArrayList<String>()
        val ex = o.optJSONArray("extraSites")
        if (ex != null) for (i in 0 until ex.length()) extra.add(ex.getString(i))
        return Rule(
            id = o.getString("id"),
            name = o.optString("name", "Regra"),
            packages = pk,
            enabled = o.optBoolean("enabled", true),
            dailyLimitMin = o.optInt("limit", 0),
            limitPerApp = o.optBoolean("perApp", false),
            limitDays = o.optInt("limitDays", ALL_DAYS),
            windows = ws,
            blockSites = o.optBoolean("blockSites", true),
            extraSites = extra,
            pauseSeconds = o.optInt("pause", 0),
            maxOpens = o.optInt("maxOpens", 0),
        )
    }

    fun focusTo(f: FocusSession?): String? {
        if (f == null) return null
        val o = JSONObject()
        val pk = JSONArray()
        f.packages.forEach { pk.put(it) }
        o.put("packages", pk)
        o.put("until", f.until)
        return o.toString()
    }

    fun focusFrom(s: String?): FocusSession? {
        if (s.isNullOrBlank()) return null
        return try {
            val o = JSONObject(s)
            val pk = HashSet<String>()
            val p = o.optJSONArray("packages")
            if (p != null) for (i in 0 until p.length()) pk.add(p.getString(i))
            FocusSession(pk, o.getLong("until"))
        } catch (e: Exception) {
            null
        }
    }

    fun countsTo(m: Map<String, Int>): String {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, v) }
        return o.toString()
    }

    fun countsFrom(s: String?): Map<String, Int> {
        if (s.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(s)
            val out = HashMap<String, Int>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = o.optInt(k, 0)
            }
            out
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun longsTo(m: Map<String, Long>): String {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, v) }
        return o.toString()
    }

    fun longsFrom(s: String?): Map<String, Long> {
        if (s.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(s)
            val out = HashMap<String, Long>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = o.optLong(k, 0L)
            }
            out
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun setTo(s: Set<String>): String {
        val a = JSONArray()
        s.forEach { a.put(it) }
        return a.toString()
    }

    fun setFrom(s: String?): Set<String> {
        if (s.isNullOrBlank()) return emptySet()
        return try {
            val a = JSONArray(s)
            val out = LinkedHashSet<String>()
            for (i in 0 until a.length()) out.add(a.getString(i))
            out
        } catch (e: Exception) {
            emptySet()
        }
    }

    fun purposesTo(list: List<Purpose>): String {
        val a = JSONArray()
        list.forEach { p ->
            val o = JSONObject()
            o.put("id", p.id)
            o.put("e", p.emoji)
            o.put("l", p.label)
            o.put("k", p.kind)
            a.put(o)
        }
        return a.toString()
    }

    fun purposesFrom(s: String?): List<Purpose>? {
        if (s.isNullOrBlank()) return null
        return try {
            val a = JSONArray(s)
            val out = ArrayList<Purpose>()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(Purpose(o.getString("id"), o.optString("e", "•"), o.optString("l", "Objetivo"), o.optInt("k", 1)))
            }
            out
        } catch (e: Exception) {
            null
        }
    }

    fun stringsTo(m: Map<String, String>): String {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, v) }
        return o.toString()
    }

    fun stringsFrom(s: String?): Map<String, String> {
        if (s.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(s)
            val out = LinkedHashMap<String, String>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = o.optString(k, "")
            }
            out.filterValues { it.isNotEmpty() }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun lockdownTo(l: Lockdown?): String? {
        if (l == null) return null
        val o = JSONObject()
        o.put("chosen", setTo(l.chosen))
        o.put("essentials", setTo(l.essentials))
        o.put("until", l.until)
        o.put("locked", l.locked)
        o.put("startedAt", l.startedAt)
        return o.toString()
    }

    fun lockdownFrom(s: String?): Lockdown? {
        if (s.isNullOrBlank()) return null
        return try {
            val o = JSONObject(s)
            Lockdown(
                setFrom(o.optString("chosen")),
                setFrom(o.optString("essentials")),
                o.getLong("until"),
                o.optBoolean("locked", true),
                o.optLong("startedAt", 0L)
            )
        } catch (e: Exception) {
            null
        }
    }
}
