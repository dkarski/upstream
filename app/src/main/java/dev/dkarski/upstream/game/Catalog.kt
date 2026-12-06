package dev.dkarski.upstream.game

/** A place in the catalog: a key (its name is the string `place_<key>`) and its puzzles in the order shown. */
data class Place(val key: String, val levelIds: List<Int>)

/**
 * Which puzzles belong to which place, and in what order they are played. The assignment lives in assets/places.txt and
 * can be changed without touching level ids or saved games. A puzzle's number is its position within its place.
 */
class Catalog(val places: List<Place>) {
    private val order: List<Int> = places.flatMap { it.levelIds }
    private val placeIndexById: Map<Int, Int> = places.flatMapIndexed { i, p -> p.levelIds.map { it to i } }.toMap()

    val size: Int get() = order.size

    fun placeIndexOf(levelId: Int): Int = placeIndexById.getValue(levelId)

    /** 1-based number of the puzzle within its place. */
    fun numberOf(levelId: Int): Int = places[placeIndexOf(levelId)].levelIds.indexOf(levelId) + 1

    /** The puzzle after [levelId] across places, or null after the last one (no wrap-around). */
    fun next(levelId: Int): Int? = order.getOrNull(order.indexOf(levelId) + 1)

    val first: Int get() = order.first()
    val last: Int get() = order.last()

    /** Paging of places is circular: after the last comes the first, before the first comes the last. */
    fun placeAfter(index: Int): Int = (index + 1) % places.size
    fun placeBefore(index: Int): Int = (index + places.size - 1) % places.size

    companion object {
        const val ASSET = "places.txt"

        /**
         * Lines: `<key> <ids>` where ids are comma-separated numbers or ranges (`0-23`, `24-30,40`); `#` starts a comment.
         * Every level id in 0 until [levelCount] must appear exactly once.
         */
        fun parse(text: String, levelCount: Int): Catalog {
            val places = text.lineSequence()
                .map { it.substringBefore('#').trim() }
                .filter { it.isNotEmpty() }
                .map { line ->
                    val (key, spec) = line.split(Regex("\\s+"), limit = 2).also { require(it.size == 2) { "Bad places line: $line" } }
                    Place(key, spec.split(',').flatMap { part ->
                        val p = part.trim()
                        if ('-' in p) p.substringBefore('-').trim().toInt()..p.substringAfter('-').trim().toInt() else listOf(p.toInt())
                    }.toList())
                }
                .toList()
            require(places.isNotEmpty()) { "No places" }
            val ids = places.flatMap { it.levelIds }
            require(ids.sorted() == (0 until levelCount).toList()) { "Places must list every level id exactly once" }
            require(places.all { it.levelIds.isNotEmpty() }) { "A place has no puzzles" }
            return Catalog(places)
        }
    }
}
