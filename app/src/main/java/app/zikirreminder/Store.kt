package app.zikirreminder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class Item(var name: String, var target: Int)

class Z(
    var name: String, var target: Int, var window: String = "any", var pinned: Boolean = false,
    var fri: Int = 0, var part: Int = 0, var items: MutableList<Item> = mutableListOf()
)

class Cfg(
    var popup: Int = 5, var morning: Int = 10, var evening: Int = 10, var repeat: Int = 30, var snooze: Int = 10,
    var show: Int = 3, var sound: Boolean = true, var repeatWhenDone: Boolean = true,
    var zikir: MutableList<Z> = Store.defaultList()
)

/** One line in the popup: a section heading, or a counter. */
class Entry(
    val heading: String?, val label: String, val key: String, val target: Int, val count: Int,
    val pinned: Boolean, val base: Int, val total: Int
)

class PopupModel(val minutes: Int, val entries: List<Entry>)
class StatsInfo(val percent: Int, val ticks: Int, val roundsToday: Int, val roundsTotal: Int, val streak: Int, val message: String)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("zikir", Context.MODE_PRIVATE)

    fun defaultList(): MutableList<Z> = mutableListOf(
        Z("Morning adhkar", 1, "morning", items = mutableListOf(
            Item("Ayatul Kursi", 1), Item("Surah Ikhlas", 3), Item("Surah Falaq", 3), Item("Surah Nas", 3))),
        Z("Evening adhkar", 1, "evening", items = mutableListOf(
            Item("Ayatul Kursi", 1), Item("Surah Ikhlas", 3), Item("Surah Falaq", 3), Item("Surah Nas", 3))),
        Z("Ayatul Kursi", 1), Z("SubhanAllah", 33), Z("Alhamdulillah", 33), Z("Allahu Akbar", 34),
        Z("Astaghfirullah", 100), Z("La ilaha illallah", 100), Z("Durood", 100)
    )

    // ---------- settings ----------
    fun load(c: Context): Cfg {
        val s = p(c).getString("config", null) ?: return Cfg()
        return try {
            val o = JSONObject(s)
            val list = mutableListOf<Z>()
            val arr = o.optJSONArray("zikir") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val z = arr.getJSONObject(i)
                val items = mutableListOf<Item>()
                val ia = z.optJSONArray("items")
                if (ia != null) {
                    for (j in 0 until ia.length()) {
                        val jo = ia.getJSONObject(j)
                        items.add(Item(jo.optString("name"), jo.optInt("target", 1)))
                    }
                }
                list.add(Z(z.optString("name"), z.optInt("target", 1), z.optString("window", "any"),
                    z.optBoolean("pinned"), z.optInt("fri"), z.optInt("part"), items))
            }
            Cfg(o.optInt("popup", 5), o.optInt("morning", 10), o.optInt("evening", 10), o.optInt("repeat", 30),
                o.optInt("snooze", 10), o.optInt("show", 3), o.optBoolean("sound", true),
                o.optBoolean("repeatWhenDone", true), list)
        } catch (e: Exception) {
            Cfg()
        }
    }

    fun save(c: Context, cfg: Cfg) {
        val o = JSONObject()
        o.put("popup", cfg.popup); o.put("morning", cfg.morning); o.put("evening", cfg.evening)
        o.put("repeat", cfg.repeat); o.put("snooze", cfg.snooze); o.put("show", cfg.show)
        o.put("sound", cfg.sound); o.put("repeatWhenDone", cfg.repeatWhenDone)
        val arr = JSONArray()
        for (z in cfg.zikir) {
            val zo = JSONObject()
            zo.put("name", z.name); zo.put("target", z.target); zo.put("window", z.window)
            zo.put("pinned", z.pinned); zo.put("fri", z.fri); zo.put("part", z.part)
            val ia = JSONArray()
            for (i in z.items) ia.put(JSONObject().put("name", i.name).put("target", i.target))
            zo.put("items", ia)
            arr.put(zo)
        }
        o.put("zikir", arr)
        p(c).edit().putString("config", o.toString()).apply()
    }

    // ---------- time helpers ----------
    private val fmt get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun today(): String = fmt.format(Date())
    private fun hour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    private fun isFriday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY

    // ---------- progress storage ----------
    private fun prog(c: Context): JSONObject =
        try { JSONObject(p(c).getString("progress", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }

    private fun saveProg(c: Context, o: JSONObject) { p(c).edit().putString("progress", o.toString()).apply() }

    private fun dayOf(root: JSONObject): JSONObject {
        val t = today()
        val d = root.optJSONObject(t)
        if (d != null) return d
        val n = JSONObject()
        root.put(t, n)
        return n
    }

    fun lastShown(c: Context): Long = p(c).getLong("last", 0L)
    fun markShown(c: Context) { p(c).edit().putLong("last", System.currentTimeMillis()).apply() }

    // ---------- rules ----------
    private fun windowOk(z: Z, h: Int): Boolean =
        !((z.window == "morning" && h !in 5..11) || (z.window == "evening" && h < 16))

    private fun hasPart(z: Z) = z.items.isEmpty() && z.part > 0
    private fun isExtra(z: Z) = z.pinned || hasPart(z)
    private fun effTarget(z: Z) = if (isFriday() && z.fri > 0) z.fri else z.target

    private fun isDone(z: Z, day: JSONObject): Boolean {
        if (z.items.isNotEmpty()) return z.items.all { day.optInt(z.name + "/" + it.name, 0) >= it.target }
        return day.optInt(z.name, 0) >= effTarget(z)
    }

    private fun pending(c: Context, cfg: Cfg): List<Z> {
        val day = dayOf(prog(c))
        return cfg.zikir.filter { windowOk(it, hour()) && !isExtra(it) && !isDone(it, day) }
            .sortedBy { if (it.window == "any") 1 else 0 }.take(cfg.show)
    }

    private fun pinnedList(c: Context, cfg: Cfg): List<Z> {
        val day = dayOf(prog(c))
        return cfg.zikir.filter { z ->
            windowOk(z, hour()) && (if (hasPart(z)) !isDone(z, day) else z.pinned)
        }
    }

    fun hasWork(c: Context, cfg: Cfg): Boolean =
        pinnedList(c, cfg).isNotEmpty() || pending(c, cfg).isNotEmpty() ||
            (cfg.repeatWhenDone && cfg.zikir.any { windowOk(it, hour()) && !isExtra(it) })

    fun pendingNames(c: Context, cfg: Cfg): List<String> =
        (pinnedList(c, cfg) + pending(c, cfg)).map { it.name }.take(4)

    private fun resetToday(c: Context, cfg: Cfg) {
        val root = prog(c)
        val t = today()
        val old = root.optJSONObject(t) ?: JSONObject()
        val keep = JSONObject()
        for (z in cfg.zikir) if (hasPart(z) && old.has(z.name)) keep.put(z.name, old.get(z.name))
        root.put(t, keep)
        root.optJSONObject("_stats")?.optJSONObject("counted")?.remove(t)   // a new round begins
        saveProg(c, root)
    }

    private fun clearProgress(c: Context, zs: List<Z>) {
        if (zs.isEmpty()) return
        val root = prog(c)
        val day = dayOf(root)
        for (z in zs) {
            day.remove(z.name)
            for (i in z.items) day.remove(z.name + "/" + i.name)
        }
        saveProg(c, root)
    }

    private fun updateStats(cfg: Cfg, root: JSONObject, key: String, on: Boolean, was: Boolean) {
        val t = today()
        val st = root.optJSONObject("_stats") ?: JSONObject().also { root.put("_stats", it) }
        val ticks = st.optJSONObject("ticks") ?: JSONObject().also { st.put("ticks", it) }
        val rounds = st.optJSONObject("rounds") ?: JSONObject().also { st.put("rounds", it) }
        val counted = st.optJSONObject("counted") ?: JSONObject().also { st.put("counted", it) }
        if (on && !was) {
            ticks.put(t, ticks.optInt(t, 0) + 1)
        } else if (!on && was) {
            ticks.put(t, maxOf(0, ticks.optInt(t, 0) - 1))
        }
        val base = key.substringBefore("/")
        if (cfg.zikir.any { it.name == base && isExtra(it) }) return   // extras do not count toward rounds
        val day = root.optJSONObject(t) ?: JSONObject()
        val elig = cfg.zikir.filter { windowOk(it, hour()) && !isExtra(it) }
        val pend = elig.filter { !isDone(it, day) }
        if (on && elig.isNotEmpty() && pend.isEmpty() && !counted.optBoolean(t, false)) {
            rounds.put(t, rounds.optInt(t, 0) + 1)
            counted.put(t, true)
        } else if (!on && pend.isNotEmpty() && counted.optBoolean(t, false)) {
            rounds.put(t, maxOf(0, rounds.optInt(t, 0) - 1))
            counted.put(t, false)
        }
    }

    /** Save progress, e.g. 5 of 10 done. The rest is shown again at the next popup. */
    fun setCount(c: Context, cfg: Cfg, key: String, target: Int, count: Int) {
        val root = prog(c)
        val day = dayOf(root)
        val was = day.optInt(key, 0) >= target
        if (count <= 0) day.remove(key) else day.put(key, minOf(count, target))
        val nowDone = count >= target
        if (nowDone != was) updateStats(cfg, root, key, nowDone, was)
        saveProg(c, root)
    }

    fun stats(c: Context, cfg: Cfg): StatsInfo {
        val root = prog(c)
        val t = today()
        val day = root.optJSONObject(t) ?: JSONObject()
        val st = root.optJSONObject("_stats") ?: JSONObject()
        val rounds = st.optJSONObject("rounds") ?: JSONObject()
        val ticks = st.optJSONObject("ticks") ?: JSONObject()
        var total = 0
        var done = 0
        for (z in cfg.zikir) {
            if (!windowOk(z, hour()) || isExtra(z)) continue
            if (z.items.isNotEmpty()) {
                for (i in z.items) {
                    total++
                    if (day.optInt(z.name + "/" + i.name, 0) >= i.target) done++
                }
            } else {
                total++
                if (day.optInt(z.name, 0) >= effTarget(z)) done++
            }
        }
        val pct = if (total > 0) 100 * done / total else 0
        val rToday = rounds.optInt(t, 0)
        val cal = Calendar.getInstance()
        if (rToday == 0) cal.add(Calendar.DAY_OF_YEAR, -1)
        var streak = 0
        while (rounds.optInt(fmt.format(cal.time), 0) > 0) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var sum = 0
        val keys = rounds.keys()
        while (keys.hasNext()) sum += rounds.optInt(keys.next(), 0)
        var msg = when {
            pct >= 100 -> "Alhamdulillah! Round complete. Well done!"
            rToday > 0 -> "Alhamdulillah! $rToday round(s) completed today. Keep going!"
            pct >= 50 -> "More than halfway there. You're doing great!"
            pct > 0 -> "Good start. One zikir at a time!"
            else -> "A fresh start. Begin with just one zikir!"
        }
        if (streak >= 2) msg += "  $streak-day streak!"
        return StatsInfo(pct, ticks.optInt(t, 0), rToday, sum, streak, msg)
    }

    /** Decide what to show in the next popup (same rules as the Windows app). Null = nothing to do. */
    fun buildPopup(c: Context, cfg: Cfg): PopupModel? {
        val pins = pinnedList(c, cfg)
        var items = pending(c, cfg)
        if (items.isEmpty() && cfg.repeatWhenDone) {
            resetToday(c, cfg)
            items = pending(c, cfg)
        }
        if (items.isEmpty() && pins.isEmpty()) return null
        clearProgress(c, pins.filter { !hasPart(it) })
        val day = dayOf(prog(c))
        val all = pins + items
        var mins = cfg.popup
        for (z in all) {
            if (z.window == "morning") mins = maxOf(mins, cfg.morning)
            else if (z.window == "evening") mins = maxOf(mins, cfg.evening)
        }
        val entries = mutableListOf<Entry>()
        for (z in all) {
            if (z.items.isNotEmpty()) {
                entries.add(Entry((if (z.pinned) "★ " else "") + z.name, "", "", 0, 0, false, 0, 0))
                for (i in z.items) {
                    val k = z.name + "/" + i.name
                    entries.add(Entry(null, i.name, k, i.target, day.optInt(k, 0), false, 0, i.target))
                }
            } else {
                val total = effTarget(z)
                val stored = day.optInt(z.name, 0)
                if (z.part > 0 && total > z.part) {
                    val chunk = minOf(z.part, total - stored)
                    if (chunk > 0) entries.add(Entry(null, z.name, z.name, chunk, 0, z.pinned, stored, total))
                } else {
                    entries.add(Entry(null, z.name, z.name, total, stored, z.pinned, 0, total))
                }
            }
        }
        return PopupModel(mins, entries)
    }
}
