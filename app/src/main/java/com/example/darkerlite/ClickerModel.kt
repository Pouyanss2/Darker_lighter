package com.example.darkerlite

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One action of the auto clicker. */
class Step(
    var type: Int = TAP,
    var x: Int = 0,
    var y: Int = 0,
    var x2: Int = 0,
    var y2: Int = 0,
    /** scroll direction of the CONTENT: 0 up, 1 down, 2 left, 3 right */
    var dir: Int = 1,
    /** 0 = default for this type, otherwise milliseconds */
    var hold: Int = 0,
    /** -1 = use the global speed, otherwise milliseconds to wait after this step */
    var wait: Int = -1,
    var repeat: Int = 1,
    var enabled: Boolean = true
) {
    companion object {
        const val TAP = 0
        const val HOLD = 1
        const val DOUBLE = 2
        const val SWIPE = 3
        const val SCROLL = 4
        const val WAIT = 5

        fun fromJson(o: JSONObject) = Step(
            o.optInt("t", TAP), o.optInt("x"), o.optInt("y"), o.optInt("x2"), o.optInt("y2"),
            o.optInt("d", 1), o.optInt("h"), o.optInt("w", -1), o.optInt("r", 1).coerceAtLeast(1),
            o.optBoolean("e", true)
        )
    }

    fun copy() = Step(type, x, y, x2, y2, dir, hold, wait, repeat, enabled)

    fun toJson(): JSONObject = JSONObject()
        .put("t", type).put("x", x).put("y", y).put("x2", x2).put("y2", y2)
        .put("d", dir).put("h", hold).put("w", wait).put("r", repeat).put("e", enabled)
}

object Steps {
    fun toJsonString(list: List<Step>): String {
        val arr = JSONArray()
        for (s in list) arr.put(s.toJson())
        return arr.toString()
    }

    fun fromJsonString(s: String?): MutableList<Step> {
        val out = ArrayList<Step>()
        if (s.isNullOrBlank()) return out
        try {
            val arr = JSONArray(s)
            for (i in 0 until arr.length()) out.add(Step.fromJson(arr.getJSONObject(i)))
        } catch (_: Exception) {
        }
        return out
    }

    fun load(c: Context): MutableList<Step> {
        val raw = Prefs.getString(c, Prefs.CL_STEPS)
        if (!raw.isNullOrBlank()) return fromJsonString(raw)
        // migrate the old "points" list (x,y;x,y) once
        val old = Prefs.getString(c, Prefs.CL_TARGETS)
        val out = ArrayList<Step>()
        if (!old.isNullOrBlank()) {
            for (part in old.split(';')) {
                val xy = part.split(',')
                if (xy.size != 2) continue
                val x = xy[0].toIntOrNull() ?: continue
                val y = xy[1].toIntOrNull() ?: continue
                out.add(Step(Step.TAP, x, y))
            }
        }
        return out
    }

    fun save(c: Context, list: List<Step>) {
        Prefs.putString(c, Prefs.CL_STEPS, toJsonString(list))
    }
}

/** How much "human-like" variation to add at each level (0 off, 1 light, 2 natural, 3 wide). */
object Natural {
    fun timingJitter(l: Int) = when (l) { 0 -> 0f; 1 -> 0.08f; 2 -> 0.20f; else -> 0.35f }
    fun posJitterDp(l: Int) = when (l) { 0 -> 0f; 1 -> 3f; 2 -> 6f; else -> 12f }
    fun holdJitter(l: Int) = when (l) { 0 -> 0f; 1 -> 0.10f; 2 -> 0.25f; else -> 0.40f }
    fun pauseChance(l: Int) = when (l) { 0 -> 0f; 1 -> 0f; 2 -> 0.05f; else -> 0.10f }
    fun curve(l: Int) = when (l) { 0 -> 0f; 1 -> 0.04f; 2 -> 0.08f; else -> 0.14f }
}

/** Speed slider (0..100) <-> delay in ms on a log scale: 3000 ms at 0, 40 ms (25 taps/s) at 100. */
object Speed {
    private const val SLOW = 3000.0
    private const val FAST = 40.0

    fun posToMs(pos: Int): Int =
        (SLOW * Math.pow(FAST / SLOW, pos.coerceIn(0, 100) / 100.0)).toInt()

    fun msToPos(ms: Int): Int {
        val v = ms.coerceIn(FAST.toInt(), SLOW.toInt()).toDouble()
        return (100.0 * Math.log(SLOW / v) / Math.log(SLOW / FAST)).toInt().coerceIn(0, 100)
    }
}
