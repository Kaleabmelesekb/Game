package tiyake.app

import android.content.Context
import tiyake.core.Mode
import tiyake.core.Summary
import java.util.TimeZone

/** What the phone remembers: best score, daily streak and which questions you have already met. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("tiyake", Context.MODE_PRIVATE)

    var best: Int
        get() = prefs.getInt("best", 0)
        private set(v) = prefs.edit().putInt("best", v).apply()
    var played: Int
        get() = prefs.getInt("played", 0)
        private set(v) = prefs.edit().putInt("played", v).apply()
    var totalRight: Int
        get() = prefs.getInt("right", 0)
        private set(v) = prefs.edit().putInt("right", v).apply()
    var dailyDay: Long
        get() = prefs.getLong("dailyDay", -1L)
        private set(v) = prefs.edit().putLong("dailyDay", v).apply()
    var dailyScore: Int
        get() = prefs.getInt("dailyScore", 0)
        private set(v) = prefs.edit().putInt("dailyScore", v).apply()
    var dailyRight: Int
        get() = prefs.getInt("dailyRight", 0)
        private set(v) = prefs.edit().putInt("dailyRight", v).apply()
    var streak: Int
        get() = prefs.getInt("streak", 0)
        private set(v) = prefs.edit().putInt("streak", v).apply()

    /** Questions already shown in survival runs, oldest first. */
    val seen: MutableSet<Int> = LinkedHashSet<Int>().also { set ->
        prefs.getString("seen", "")!!.split(",").forEach { s -> s.toIntOrNull()?.let { set.add(it) } }
    }

    fun today(): Long {
        val now = System.currentTimeMillis()
        return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L
    }

    /** True if the daily run for today has already been played. */
    fun dailyDone() = dailyDay == today()

    /** Streak to show: it only counts if you played today or yesterday. */
    fun liveStreak(): Int = if (dailyDay == today() || dailyDay == today() - 1) streak else 0

    /** Saves a finished run. Returns true when it beat the old best score (survival only). */
    fun record(s: Summary): Boolean {
        played += 1
        totalRight += s.correct
        val trimmed = seen.toList().takeLast(4000).joinToString(",")
        prefs.edit().putString("seen", trimmed).apply()
        if (s.mode == Mode.DAILY) {
            if (!dailyDone()) {
                streak = if (dailyDay == today() - 1) streak + 1 else 1
                dailyDay = today()
                dailyScore = s.score
                dailyRight = s.correct
            }
            return false
        }
        if (s.score > best) {
            best = s.score
            return s.score > 0
        }
        return false
    }
}
