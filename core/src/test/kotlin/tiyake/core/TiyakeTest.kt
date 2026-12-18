package tiyake.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random

class TiyakeTest {
    private val root = System.getProperty("repo.root") ?: "."
    private val bank: Bank by lazy {
        Bank.parse(File(root, "app/src/main/assets/questions.txt").readText(Charsets.UTF_8))
    }

    private fun check(q: Question, where: String) {
        assertEquals("$where: 4 options", 4, q.options.size)
        assertEquals("$where: distinct options in '${q.text}'", 4, q.options.map { it.trim().lowercase() }.toSet().size)
        assertTrue("$where: answer index", q.answer in 0..3)
        assertTrue("$where: text", q.text.isNotBlank() && q.options.none { it.isBlank() })
        assertTrue("$where: difficulty", q.difficulty in 1..3)
    }

    @Test fun questionFileParsesAndEveryQuestionIsWellFormed() {
        assertTrue("has plenty of questions", bank.rows.size >= 340)
        val seen = HashSet<String>()
        val rnd = Random(1)
        for (r in bank.rows) {
            assertTrue("duplicate question: ${r.text}", seen.add(r.text.lowercase()))
            check(r.toQuestion(rnd), r.text)
            assertTrue("too long: ${r.text}", r.text.length <= 130)
            assertFalse("wrong equals right: ${r.text}", r.wrong.any { it.equals(r.right, true) })
        }
    }

    @Test fun everyWrittenTopicHasEnoughQuestions() {
        for (c in listOf(Category.ETH, Category.AFR, Category.WLD, Category.HIS, Category.SCI, Category.NAT, Category.SPO, Category.CUL, Category.TEC)) {
            assertTrue("$c has ${bank.count(c)}", bank.count(c) >= 25)
            for (d in 1..3) assertTrue("$c difficulty $d", bank.rows(c).any { it.difficulty == d })
        }
    }

    @Test fun shufflingMovesTheRightAnswerAround() {
        val rnd = Random(3)
        val row = bank.rows.first()
        val spots = (0 until 200).map { row.toQuestion(rnd).answer }.toSet()
        assertEquals(4, spots.size)
    }

    @Test fun generatorsMakeValidQuestionsForEveryTopic() {
        val rnd = Random(9)
        for (c in Category.entries.filter { Generators.supports(it) }) {
            for (d in 1..3) repeat(1500) {
                val q = Generators.make(c, d, rnd)
                check(q, "$c")
                assertEquals(c, q.category)
            }
        }
    }

    @Test fun countryTablesAreSane() {
        val names = HashSet<String>()
        val isos = HashSet<String>()
        for (c in Data.countries) {
            assertTrue(c.name, names.add(c.name))
            assertTrue(c.iso, isos.add(c.iso))
            assertEquals(2, c.iso.length)
            assertTrue(c.iso.all { it in 'A'..'Z' })
            assertEquals(4, c.flag.codePointCount(0, c.flag.length) * 2)
        }
        assertEquals("\uD83C\uDDEA\uD83C\uDDF9", Data.countries.first { it.name == "Ethiopia" }.flag)
        assertEquals("Addis Ababa", Data.countries.first { it.name == "Ethiopia" }.capital)
        assertEquals("Dodoma", Data.countries.first { it.name == "Tanzania" }.capital)
        assertTrue(Data.countries.size >= 100)
    }

    @Test fun capitalQuestionsNeverOfferTheRightAnswerTwice() {
        val rnd = Random(4)
        repeat(4000) {
            val q = Generators.make(Category.AFR, 1 + it % 3, rnd)
            if (q.text.startsWith("What is the capital of ")) {
                val country = q.text.removePrefix("What is the capital of ").removeSuffix("?")
                val capital = Data.countries.first { c -> c.name == country }.capital
                assertEquals(capital, q.correctText)
            }
        }
    }

    @Test fun mathAnswersAreRight() {
        val rnd = Random(11)
        repeat(6000) {
            val q = Generators.make(Category.NUM, 1 + it % 3, rnd)
            val t = q.text
            val expected: Long? = when {
                Regex("""^(\d+) \+ (\d+) = \?$""").matches(t) -> Regex("""^(\d+) \+ (\d+)""").find(t)!!.destructured.let { (a, b) -> a.toLong() + b.toLong() }
                Regex("""^(\d+) − (\d+) = \?$""").matches(t) -> Regex("""^(\d+) − (\d+)""").find(t)!!.destructured.let { (a, b) -> a.toLong() - b.toLong() }
                Regex("""^(\d+) × (\d+) = \?$""").matches(t) -> Regex("""^(\d+) × (\d+)""").find(t)!!.destructured.let { (a, b) -> a.toLong() * b.toLong() }
                Regex("""^(\d+) ÷ (\d+) = \?$""").matches(t) -> Regex("""^(\d+) ÷ (\d+)""").find(t)!!.destructured.let { (a, b) -> a.toLong() / b.toLong() }
                Regex("""^(\d+)² = \?$""").matches(t) -> Regex("""^(\d+)²""").find(t)!!.destructured.let { (a) -> a.toLong() * a.toLong() }
                Regex("""^(\d+) × (\d+) \+ (\d+) = \?$""").matches(t) -> Regex("""^(\d+) × (\d+) \+ (\d+)""").find(t)!!.destructured.let { (a, b, c) -> a.toLong() * b.toLong() + c.toLong() }
                Regex("""^What is (\d+)% of (\d+)\?$""").matches(t) -> Regex("""(\d+)% of (\d+)""").find(t)!!.destructured.let { (p, b) ->
                    assertEquals("whole number only: $t", 0L, p.toLong() * b.toLong() % 100)
                    p.toLong() * b.toLong() / 100
                }
                t.startsWith("What comes next?") -> {
                    val nums = Regex("""\d+""").findAll(t.substringAfter("?")).map { m -> m.value.toLong() }.toList()
                    assertEquals(4, nums.size)
                    val step = nums[1] - nums[0]
                    assertTrue(nums.zipWithNext().all { (x, y) -> y - x == step })
                    nums.last() + step
                }
                else -> null
            }
            assertTrue("unknown maths text: $t", expected != null)
            assertEquals(t, expected.toString(), q.correctText)
        }
    }

    @Test fun elementFactsAreRight() {
        val rnd = Random(2)
        repeat(3000) {
            val q = Generators.make(Category.SCI, 2, rnd)
            val e = Data.elements
            when {
                q.text.startsWith("What is the chemical symbol for ") -> {
                    val name = q.text.removePrefix("What is the chemical symbol for ").removeSuffix("?")
                    assertEquals(e.first { x -> x.name.lowercase() == name }.symbol, q.correctText)
                }
                q.text.startsWith("Which element has the chemical symbol ") -> {
                    val sym = q.text.removePrefix("Which element has the chemical symbol ").removeSuffix("?")
                    assertEquals(e.first { x -> x.symbol == sym }.name, q.correctText)
                }
                q.text.startsWith("What is the atomic number of ") -> {
                    val name = q.text.removePrefix("What is the atomic number of ").removeSuffix("?")
                    assertEquals(e.first { x -> x.name.lowercase() == name }.number.toString(), q.correctText)
                }
            }
        }
    }

    @Test fun survivalLosesLivesAndEnds() {
        val s = Session(Mode.SURVIVAL, null, bank, 5)
        var n = 0
        while (!s.isOver) {
            val q = s.next()
            s.answer((q.answer + 1) % 4, 5f)
            n++
            assertTrue(n < 10)
        }
        assertEquals(3, n)
        assertEquals(0, s.score)
        assertEquals(0, s.correct)
    }

    @Test fun scoringRewardsSpeedAndStreaks() {
        val s = Session(Mode.SURVIVAL, Category.ETH, bank, 7)
        val q1 = s.next()
        val fast = s.answer(q1.answer, s.timeLimit())
        assertTrue(fast.correct)
        val first = fast.points
        val q2 = s.next()
        val slow = s.answer(q2.answer, 0f)
        assertTrue(slow.correct)
        // The second answer has a x1.1 streak bonus but no speed bonus.
        assertTrue(first >= 100 + 50)
        assertEquals(((100 + 50 * (q2.difficulty - 1)) * 1.1f).toInt(), slow.points)
        assertEquals(2, s.streak)
        s.next()
        s.answer(-1, 0f)
        assertEquals(0, s.streak)
        assertEquals(2, s.lives)
        assertEquals(2, s.bestStreak)
    }

    @Test fun tenInARowGivesAnExtraLife() {
        val s = Session(Mode.SURVIVAL, Category.NUM, bank, 1)
        var bonus = false
        repeat(10) {
            val q = s.next()
            bonus = s.answer(q.answer, 8f).bonusLife
        }
        assertTrue(bonus)
        assertEquals(4, s.lives)
    }

    @Test fun fiftyFiftyKeepsTheRightAnswerAndOnlyWorksTwice() {
        val s = Session(Mode.SURVIVAL, null, bank, 3)
        val q = s.next()
        val gone = s.useFifty()
        assertEquals(2, gone.size)
        assertFalse(q.answer in gone)
        assertEquals(1, s.fifty)
        s.useFifty()
        assertEquals(0, s.fifty)
        assertTrue(s.useFifty().isEmpty())
    }

    @Test fun skipIsFreeButLimited() {
        val s = Session(Mode.SURVIVAL, null, bank, 3)
        s.next()
        assertTrue(s.skip())
        assertEquals(0, s.asked)
        assertEquals(3, s.lives)
        s.next()
        assertFalse(s.skip())
    }

    @Test fun dailyIsTenQuestionsAndTheSameForEveryone() {
        fun run(useLifelines: Boolean): List<String> {
            val s = Session(Mode.DAILY, null, bank, 20450L * 7919)
            val out = ArrayList<String>()
            while (!s.isOver) {
                val q = s.next()
                out.add(q.text + "|" + q.options.joinToString("/"))
                if (useLifelines) s.useFifty()
                s.answer(q.answer, 10f)
            }
            return out
        }
        val a = run(false)
        assertEquals(10, a.size)
        assertEquals(a, run(true))
        assertEquals(a.toSet().size, a.size)
        val other = Session(Mode.DAILY, null, bank, 20451L * 7919)
        assertNotEquals(a[0], other.next().text + "|" + other.current!!.options.joinToString("/"))
    }

    @Test fun dailyHasNoLivesAndWrongAnswersJustScoreZero() {
        val s = Session(Mode.DAILY, null, bank, 1)
        repeat(10) {
            val q = s.next()
            s.answer((q.answer + 1) % 4, 5f)
        }
        assertTrue(s.isOver)
        assertEquals(0, s.score)
        assertEquals(10, s.history.size)
    }

    @Test fun neverRepeatsAWrittenQuestionUntilTheTopicIsUsedUp() {
        val seen = HashSet<Int>()
        val texts = HashSet<String>()
        val s = Session(Mode.SURVIVAL, Category.TEC, bank, 8, seen)
        val written = bank.count(Category.TEC)
        repeat(written) {
            val q = s.next()
            assertTrue("repeat: ${q.text}", texts.add(q.text))
            s.answer(q.answer, 8f)
        }
        // After the topic is used up it starts over instead of crashing.
        repeat(5) {
            val q = s.next()
            s.answer(q.answer, 8f)
        }
    }

    @Test fun veryLongRunsNeverCrashOrRunOut() {
        for (cat in listOf(null) + Category.entries) {
            val s = Session(Mode.SURVIVAL, cat, bank, 99, HashSet())
            val rnd = Random(1)
            repeat(1200) {
                if (s.isOver) return@repeat
                val q = s.next()
                check(q, "run $cat")
                s.answer(if (rnd.nextInt(10) == 0) (q.answer + 1) % 4 else q.answer, 8f)
                if (s.lives <= 1) repeat(3) { /* keep going */ }
            }
        }
    }

    @Test fun enoughVarietyThatARunSeesManyDifferentQuestions() {
        val s = Session(Mode.SURVIVAL, null, bank, 12, HashSet())
        val texts = HashSet<String>()
        repeat(400) {
            if (s.isOver) return@repeat
            val q = s.next()
            texts.add(q.text)
            s.answer(q.answer, 8f)
        }
        assertTrue("distinct questions: ${texts.size}", texts.size > 300)
    }
}
