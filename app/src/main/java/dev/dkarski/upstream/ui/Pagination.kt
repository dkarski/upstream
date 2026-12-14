package dev.dkarski.upstream.ui

/**
 * Cuts running text after sentences and paragraphs. The pieces put together give the text back exactly; a screen shows
 * some of them joined and trimmed. An abbreviation may cut early, which only moves a possible page break.
 */
internal fun sentences(text: String): List<String> = text.split(Regex("(?<=[.!?…]\\s)|(?<=[。！？])")).filter { it.isNotEmpty() }

/**
 * Splits [units] into as few screens as hold them, in order. [fits] says whether these units fit screen number
 * [screen] together. A unit too tall on its own still gets a screen (which then scrolls); the first screen may stay
 * empty when its own content, such as a picture, leaves no room for even one unit.
 */
internal fun <T> paginate(units: List<T>, fits: (screen: Int, units: List<T>) -> Boolean): List<List<T>> {
    val screens = mutableListOf<List<T>>()
    var current = emptyList<T>()
    for (unit in units) {
        if (current.isNotEmpty() && !fits(screens.size, current + unit)) {
            screens += current
            current = emptyList()
        }
        if (current.isEmpty() && screens.isEmpty() && !fits(0, listOf(unit)) && fits(1, listOf(unit))) screens += emptyList<T>()
        current = current + unit
    }
    if (current.isNotEmpty() || screens.isEmpty()) screens += current
    return screens
}
