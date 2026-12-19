package tiyake.core

enum class Category(val code: String, val title: String, val blurb: String) {
    TRK("TRK", "Gotchas", "Trick questions. Read twice."),
    WLD("WLD", "World", "Places, borders, oddities"),
    HIS("HIS", "History", "Who, when, and what really happened"),
    SCI("SCI", "Science", "Atoms to galaxies"),
    NAT("NAT", "Nature", "Animals, plants, planet"),
    SPO("SPO", "Sports", "Records, rules, rivalries"),
    MOV("MOV", "Film & TV", "Screens big and small"),
    MUS("MUS", "Music", "Songs, bands, instruments"),
    LIT("LIT", "Books & Words", "Authors and word origins"),
    FOD("FOD", "Food & Drink", "Kitchens around the world"),
    CUL("CUL", "Art & Culture", "Paintings, customs, ideas"),
    TEC("TEC", "Tech", "Bits, apps and inventors"),
    AFR("AFR", "Africa", "54 countries, one continent"),
    ETH("ETH", "Ethiopia", "Land of origins"),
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
