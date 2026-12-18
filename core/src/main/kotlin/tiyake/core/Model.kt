package tiyake.core

enum class Category(val code: String, val title: String, val blurb: String) {
    ETH("ETH", "Ethiopia", "Land of origins"),
    AFR("AFR", "Africa", "54 countries, one continent"),
    WLD("WLD", "World", "Capitals, seas, borders"),
    HIS("HIS", "History", "Who, when, why"),
    SCI("SCI", "Science", "Atoms to galaxies"),
    NAT("NAT", "Nature", "Animals and plants"),
    SPO("SPO", "Sports", "Pitch, track and court"),
    CUL("CUL", "Culture", "Art, music, words, food"),
    TEC("TEC", "Tech", "Bits, apps and inventors"),
    NUM("NUM", "Numbers", "Fresh sums every time"),
    FLG("FLG", "Flags", "Know the flag, name the country");

    companion object {
        fun fromCode(code: String): Category? = entries.firstOrNull { it.code == code }
    }
}

/** One question with its four options already in the order they will be shown. */
class Question(
    val category: Category,
    val difficulty: Int,
    val text: String,
    val options: List<String>,
    val answer: Int,
    val note: String = "",
) {
    val id: Int = (category.code + "|" + text).hashCode()
    val correctText get() = options[answer]
}
