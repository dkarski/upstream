package dev.dkarski.upstream.game

/** Which illustration each kind of piece has in a place: fish lie horizontally, plants stand vertically. */
data class Species(val fish2: String, val fish3: String, val plant2: String, val plant3: String) {
    /** The picture for a piece of [length] cells; the target piece is always [HERO]. */
    fun forPiece(length: Int, horizontal: Boolean): String = when {
        horizontal && length == 2 -> fish2
        horizontal -> fish3
        length == 2 -> plant2
        else -> plant3
    }

    companion object {
        const val ASSET = "species.txt"
        const val HERO = "certa"

        fun parse(text: String): Map<String, Species> = text.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .associate { line ->
                val p = line.split(Regex("\\s+"))
                require(p.size == 5) { "Bad species line: $line" }
                p[0] to Species(p[1], p[2], p[3], p[4])
            }
    }
}
