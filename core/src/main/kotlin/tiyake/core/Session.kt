package tiyake.core

import java.util.Random

enum class Mode { SURVIVAL, DAILY }

class Outcome(val correct: Boolean, val points: Int, val bonusLife: Boolean)

class Summary(
    val mode: Mode,
    val category: Category?,
    val score: Int,
    val asked: Int,
    val correct: Int,
    val bestStreak: Int,
    val history: List<Boolean>,
)

/**
 * One run of the game. Survival never ends until you lose three lives; the daily run is ten
 * questions that are the same for everyone on the same date.
 */
class Session(
    val mode: Mode,
    val category: Category?,
    private val bank: Bank,
    seed: Long,
    private val seen: MutableSet<Int> = HashSet(),
) {
    private val rnd = Random(seed)

    // Lifelines use their own dice so they never change which questions come next.
    private val lifeRnd = Random(seed xor 0x5DEECE66DL)

    var lives = if (mode == Mode.SURVIVAL) 3 else 0
        private set
    var score = 0
        private set
    var streak = 0
        private set
    var bestStreak = 0
        private set
    var asked = 0
        private set
    var correct = 0
        private set
    var fifty = 2
        private set
    var skips = if (mode == Mode.SURVIVAL) 1 else 0
        private set
    val history = ArrayList<Boolean>()

    var current: Question? = null
        private set
    private var answered = true
    private val recent = ArrayDeque<Int>()

    val total get() = if (mode == Mode.DAILY) DAILY_COUNT else Int.MAX_VALUE

    val isOver: Boolean
        get() = if (mode == Mode.SURVIVAL) lives <= 0 else asked >= DAILY_COUNT && answered

    /** Seconds allowed for the question being asked. Later questions are faster. */
    fun timeLimit(): Float = if (mode == Mode.DAILY) 20f else (18f - asked * 0.3f).coerceAtLeast(10f)

    /** Points for the next right answer if it came right now, used to show the multiplier. */
    fun multiplier(): Float = 1f + 0.1f * minOf(streak, 10)

    fun next(): Question {
        check(!isOver) { "session is over" }
        val level = levelFor(asked)
        val cat = category ?: randomCategory()
        val q = draw(cat, level)
        current = q
        answered = false
        return q
    }

    private fun levelFor(n: Int): Int {
        if (mode == Mode.DAILY) return if (n < 1) 1 else if (n < 5) 2 else 3
        val r = rnd.nextFloat()
        val w = when {
            n < 3 -> floatArrayOf(0.4f, 0.45f, 0.15f)
            n < 8 -> floatArrayOf(0.15f, 0.45f, 0.4f)
            n < 15 -> floatArrayOf(0.05f, 0.35f, 0.6f)
            else -> floatArrayOf(0.02f, 0.23f, 0.75f)
        }
        return if (r < w[0]) 1 else if (r < w[0] + w[1]) 2 else 3
    }

    private fun randomCategory(): Category {
        val pool = listOf(
            Category.TRK, Category.TRK, Category.TRK, Category.WLD, Category.WLD, Category.HIS, Category.HIS,
            Category.SCI, Category.SCI, Category.NAT, Category.SPO, Category.MOV, Category.MUS, Category.LIT,
            Category.FOD, Category.CUL, Category.TEC, Category.AFR, Category.ETH, Category.NUM, Category.FLG,
        )
        return pool[rnd.nextInt(pool.size)]
    }

    private fun draw(cat: Category, level: Int): Question {
        val useGen = Generators.supports(cat) && (bank.count(cat) == 0 || rnd.nextFloat() < Generators.share(cat))
        if (useGen) {
            for (i in 0 until 12) {
                val q = Generators.make(cat, level, rnd)
                if (q.id !in recent) return remember(q, false)
            }
            return remember(Generators.make(cat, level, rnd), false)
        }
        val rows = bank.rows(cat)
        fun key(r: Row) = (cat.code + "|" + r.text).hashCode()
        fun used(r: Row) = key(r) in seen || key(r) in recent
        var fresh = rows.filter { it.difficulty == level && !used(it) }
        if (fresh.isEmpty()) fresh = rows.filter { !used(it) }
        if (fresh.isEmpty()) {
            // Everything in this topic has been seen: start the topic over.
            for (r in rows) seen.remove(key(r))
            fresh = rows.filter { key(it) !in recent }.ifEmpty { rows }
        }
        val row = fresh[rnd.nextInt(fresh.size)]
        return remember(row.toQuestion(rnd), true)
    }

    private fun remember(q: Question, persist: Boolean): Question {
        recent.addLast(q.id)
        if (recent.size > 40) recent.removeFirst()
        if (persist && mode == Mode.SURVIVAL) seen.add(q.id)
        return q
    }

    /** Pass the chosen option, or -1 when time ran out. */
    fun answer(choice: Int, secondsLeft: Float): Outcome {
        val q = checkNotNull(current) { "no question" }
        check(!answered) { "already answered" }
        answered = true
        asked++
        val right = choice == q.answer
        history.add(right)
        if (!right) {
            streak = 0
            if (mode == Mode.SURVIVAL) lives--
            return Outcome(false, 0, false)
        }
        correct++
        val base = 100 + 50 * (q.difficulty - 1)
        val speed = (50f * (secondsLeft / timeLimit()).coerceIn(0f, 1f)).toInt()
        val points = ((base + speed) * multiplier()).toInt()
        score += points
        streak++
        if (streak > bestStreak) bestStreak = streak
        var bonus = false
        if (mode == Mode.SURVIVAL && streak % 10 == 0 && lives < 5) {
            lives++
            bonus = true
        }
        return Outcome(true, points, bonus)
    }

    /** Removes two wrong options. Returns their positions, or an empty set if no 50:50 is left. */
    fun useFifty(): Set<Int> {
        val q = current ?: return emptySet()
        if (fifty <= 0 || answered) return emptySet()
        fifty--
        val wrong = q.options.indices.filter { it != q.answer }.shuffled(lifeRnd)
        return wrong.take(2).toSet()
    }

    /** Swaps the question without penalty. Does not count as asked. */
    fun skip(): Boolean {
        if (skips <= 0 || answered) return false
        skips--
        answered = true
        return true
    }

    fun summary() = Summary(mode, category, score, asked, correct, bestStreak, history.toList())

    companion object {
        const val DAILY_COUNT = 10
    }
}
