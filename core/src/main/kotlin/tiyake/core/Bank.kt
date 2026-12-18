package tiyake.core

import java.util.Random

/** One line of the question file: category|difficulty|question|right|wrong|wrong|wrong|note. */
class Row(
    val category: Category,
    val difficulty: Int,
    val text: String,
    val right: String,
    val wrong: List<String>,
    val note: String,
) {
    fun toQuestion(rnd: Random): Question {
        val all = ArrayList<String>(4)
        all.add(right)
        all.addAll(wrong)
        all.shuffle(rnd)
        return Question(category, difficulty, text, all, all.indexOf(right), note)
    }
}

class Bank(val rows: List<Row>) {
    private val byCategory = rows.groupBy { it.category }

    fun rows(category: Category): List<Row> = byCategory[category] ?: emptyList()
    fun count(category: Category) = rows(category).size

    companion object {
        fun parse(text: String): Bank {
            val rows = ArrayList<Row>()
            for ((i, raw) in text.lines().withIndex()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val p = line.split("|")
                require(p.size == 7 || p.size == 8) { "line ${i + 1}: expected 7 or 8 fields, got ${p.size}" }
                val cat = requireNotNull(Category.fromCode(p[0])) { "line ${i + 1}: unknown category ${p[0]}" }
                val diff = requireNotNull(p[1].toIntOrNull()) { "line ${i + 1}: bad difficulty" }
                rows.add(Row(cat, diff, p[2], p[3], listOf(p[4], p[5], p[6]), if (p.size == 8) p[7] else ""))
            }
            return Bank(rows)
        }
    }
}
