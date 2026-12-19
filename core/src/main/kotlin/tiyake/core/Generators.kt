package tiyake.core

import java.util.Random
import kotlin.math.abs

/** Makes fresh questions from tables and sums, so the game never runs dry. */
object Generators {
    fun supports(c: Category) = c == Category.ETH || c == Category.AFR || c == Category.WLD ||
        c == Category.SCI || c == Category.NUM || c == Category.FLG

    /** How often a topic uses a generated question instead of a written one. */
    fun share(c: Category): Float = when (c) {
        Category.NUM, Category.FLG -> 1f
        Category.AFR, Category.WLD -> 0.5f
        Category.SCI -> 0.2f
        Category.ETH -> 0.12f
        else -> 0f
    }

    fun make(c: Category, difficulty: Int, rnd: Random): Question = when (c) {
        Category.NUM -> math(difficulty, rnd)
        Category.FLG -> flag(difficulty, rnd)
        Category.SCI -> element(difficulty, rnd)
        Category.ETH -> ethRegion(rnd)
        Category.AFR -> geography(Category.AFR, difficulty, rnd) { it.region == "Africa" }
        Category.WLD -> geography(Category.WLD, difficulty, rnd) { it.region != "Africa" }
        else -> error("no generator for $c")
    }

    private fun build(c: Category, diff: Int, text: String, right: String, wrong: List<String>, rnd: Random, note: String = ""): Question {
        val all = ArrayList<String>(4)
        all.add(right)
        all.addAll(wrong)
        all.shuffle(rnd)
        return Question(c, diff, text, all, all.indexOf(right), note)
    }

    private fun <T> pick(list: List<T>, rnd: Random) = list[rnd.nextInt(list.size)]

    /** Wrong answers from [pool]; if the pool is too small, topped up from [fallback]. */
    private fun distractors(right: String, pool: List<String>, rnd: Random, n: Int = 3, fallback: List<String> = emptyList()): List<String> {
        val out = ArrayList(pool.distinct().filter { it != right }.shuffled(rnd).take(n))
        if (out.size < n) {
            for (x in fallback.distinct().filter { it != right && it !in out }.shuffled(rnd)) {
                out.add(x)
                if (out.size == n) break
            }
        }
        return out
    }

    // ---------------------------------------------------------------- geography

    private fun geography(cat: Category, diff: Int, rnd: Random, filter: (Country) -> Boolean): Question {
        val pool = Data.countries.filter(filter)
        val kind = rnd.nextInt(5)
        if (kind == 3) return notInRegion(cat, diff, rnd)
        if (kind == 4) return landlocked(cat, diff, rnd)
        if (kind == 0) {
            val withCap = pool.filter { it.capital != null }
            val c = pick(withCap, rnd)
            val near = withCap.filter { it.region == c.region || diff == 1 }
            val wrong = distractors(c.capital!!, (if (diff >= 2) near else withCap).map { it.capital!! }, rnd, 3, withCap.map { it.capital!! })
            return build(cat, diff, "What is the capital of ${c.name}?", c.capital, wrong, rnd)
        }
        if (kind == 1) {
            val withCap = pool.filter { it.capital != null && it.name != it.capital }
            val c = pick(withCap, rnd)
            val wrong = distractors(c.name, withCap.map { it.name }, rnd)
            return build(cat, diff, "${c.capital} is the capital of which country?", c.name, wrong, rnd)
        }
        val withCur = pool.filter { it.currency != null }
        val c = pick(withCur, rnd)
        val all = Data.countries.mapNotNull { it.currency }
        val wrong = distractors(c.currency!!, if (diff >= 2) withCur.map { it.currency!! } else all, rnd, 3, all)
        return build(cat, diff, "Which currency is used in ${c.name}?", c.currency, wrong, rnd)
    }

    // ------------------------------------------------------------ trick questions

    /** Countries whose borders make the continent ambiguous: left out of "NOT in" questions. */
    private val ambiguous = setOf("Turkey", "Russia", "Kazakhstan", "Egypt")

    private val landlockedNames = setOf(
        "Botswana", "Chad", "Ethiopia", "Malawi", "Mali", "Niger", "Rwanda", "South Sudan", "Uganda", "Zambia", "Zimbabwe",
        "Austria", "Czechia", "Hungary", "Switzerland", "Afghanistan", "Mongolia", "Nepal", "Paraguay",
    )

    private fun notInRegion(cat: Category, diff: Int, rnd: Random): Question {
        val region = if (cat == Category.AFR) "Africa" else listOf("Europe", "Asia", "Americas")[rnd.nextInt(3)]
        val inside = Data.countries.filter { it.region == region && it.name !in ambiguous }.shuffled(rnd).take(3)
        val outside = Data.countries.filter { it.region != region && it.name !in ambiguous }
        val odd = pick(outside, rnd)
        val label = if (region == "Americas") "the Americas" else region
        return build(cat, maxOf(diff, 2), "Which of these countries is NOT in $label?", odd.name, inside.map { it.name }, rnd)
    }

    private fun landlocked(cat: Category, diff: Int, rnd: Random): Question {
        val africa = cat == Category.AFR
        val pool = Data.countries.filter { (it.region == "Africa") == africa && it.name != "Kazakhstan" }
        val locked = pool.filter { it.name in landlockedNames }
        val coastal = pool.filter { it.name !in landlockedNames }
        val right = pick(locked, rnd)
        val wrong = coastal.shuffled(rnd).take(3).map { it.name }
        return build(cat, maxOf(diff, 2), "Which of these countries is landlocked?", right.name, wrong, rnd)
    }

    // -------------------------------------------------------------------- flags

    private fun flag(diff: Int, rnd: Random): Question {
        val c = pick(Data.countries, rnd)
        val near = Data.countries.filter { it.region == c.region }
        val pool = if (diff >= 2) near else Data.countries
        return if (rnd.nextBoolean()) {
            val wrong = distractors(c.name, pool.map { it.name }, rnd, 3, Data.countries.map { it.name })
            build(Category.FLG, diff, "Which country has this flag?  ${c.flag}", c.name, wrong, rnd)
        } else {
            val wrong = distractors(c.flag, pool.map { it.flag }, rnd, 3, Data.countries.map { it.flag })
            build(Category.FLG, diff, "Which of these is the flag of ${c.name}?", c.flag, wrong, rnd)
        }
    }

    // ----------------------------------------------------------------- elements

    private fun element(diff: Int, rnd: Random): Question {
        val e = pick(Data.elements, rnd)
        return when (rnd.nextInt(3)) {
            0 -> build(
                Category.SCI, diff, "What is the chemical symbol for ${e.name.lowercase()}?", e.symbol,
                distractors(e.symbol, Data.elements.map { it.symbol }, rnd), rnd,
            )
            1 -> build(
                Category.SCI, diff, "Which element has the chemical symbol ${e.symbol}?", e.name,
                distractors(e.name, Data.elements.map { it.name }, rnd), rnd,
            )
            else -> build(
                Category.SCI, maxOf(diff, 2), "What is the atomic number of ${e.name.lowercase()}?", e.number.toString(),
                distractors(e.number.toString(), Data.elements.map { it.number.toString() }, rnd), rnd,
            )
        }
    }

    // ------------------------------------------------------------ ethiopian regions

    private fun ethRegion(rnd: Random): Question {
        val r = pick(Data.ethRegions, rnd)
        val pool = Data.ethRegions.map { it.capital } + Data.ethCities
        return build(Category.ETH, 3, "What is the capital of the ${r.name} Region of Ethiopia?", r.capital, distractors(r.capital, pool, rnd), rnd)
    }

    // ------------------------------------------------------------------- numbers

    private fun numeric(c: Long, rnd: Random): Pair<List<String>, Int> {
        val deltas = listOf(1L, 2L, 3L, 4L, 5L, 10L, 11L, 20L, 9L, 6L, 7L, 100L).shuffled(rnd)
        val set = LinkedHashSet<Long>()
        for (d in deltas) {
            val v = if (rnd.nextBoolean()) c + d else c - d
            if (v != c && (c < 0 || v >= 0)) set.add(v)
            if (set.size == 3) break
        }
        var extra = 1L
        while (set.size < 3) {
            set.add(c + extra)
            extra++
        }
        val all = ArrayList<Long>(set)
        all.add(c)
        all.shuffle(rnd)
        return Pair(all.map { fmt(it) }, all.indexOf(c))
    }

    private fun fmt(v: Long): String = v.toString()

    private fun math(diff: Int, rnd: Random): Question {
        val text: String
        val answer: Long
        val level = diff.coerceIn(1, 3)
        when (level) {
            1 -> when (rnd.nextInt(3)) {
                0 -> {
                    val a = 10 + rnd.nextInt(90)
                    val b = 10 + rnd.nextInt(90)
                    text = "$a + $b = ?"
                    answer = (a + b).toLong()
                }
                1 -> {
                    val a = 30 + rnd.nextInt(70)
                    val b = 5 + rnd.nextInt(a - 10)
                    text = "$a − $b = ?"
                    answer = (a - b).toLong()
                }
                else -> {
                    val a = 2 + rnd.nextInt(10)
                    val b = 2 + rnd.nextInt(10)
                    text = "$a × $b = ?"
                    answer = (a * b).toLong()
                }
            }
            2 -> when (rnd.nextInt(4)) {
                0 -> {
                    val a = 11 + rnd.nextInt(15)
                    val b = 3 + rnd.nextInt(10)
                    text = "$a × $b = ?"
                    answer = (a * b).toLong()
                }
                1 -> {
                    val a = 100 + rnd.nextInt(900)
                    val b = 100 + rnd.nextInt(900)
                    text = "$a + $b = ?"
                    answer = (a + b).toLong()
                }
                2 -> {
                    val pct = listOf(10, 20, 25, 50)[rnd.nextInt(4)]
                    val base = (2 + rnd.nextInt(48)) * 20
                    text = "What is $pct% of $base?"
                    answer = (base * pct / 100).toLong()
                }
                else -> {
                    val b = 3 + rnd.nextInt(10)
                    val q = 4 + rnd.nextInt(20)
                    text = "${b * q} ÷ $b = ?"
                    answer = q.toLong()
                }
            }
            else -> when (rnd.nextInt(4)) {
                0 -> {
                    val a = 12 + rnd.nextInt(19)
                    text = "$a² = ?"
                    answer = (a * a).toLong()
                }
                1 -> {
                    val a = 12 + rnd.nextInt(30)
                    val b = 6 + rnd.nextInt(9)
                    val c = 5 + rnd.nextInt(60)
                    text = "$a × $b + $c = ?"
                    answer = (a * b + c).toLong()
                }
                2 -> {
                    val start = 2 + rnd.nextInt(8)
                    val step = 3 + rnd.nextInt(8)
                    val seq = (0 until 4).map { start + it * step }
                    text = "What comes next?  ${seq.joinToString(", ")}, …"
                    answer = (start + 4 * step).toLong()
                }
                else -> {
                    val pct = listOf(15, 30, 35, 45, 60, 75)[rnd.nextInt(6)]
                    val base = (2 + rnd.nextInt(30)) * 20
                    text = "What is $pct% of $base?"
                    answer = (base * pct / 100).toLong()
                }
            }
        }
        val (opts, idx) = numeric(answer, rnd)
        return Question(Category.NUM, level, text, opts, idx)
    }
}
