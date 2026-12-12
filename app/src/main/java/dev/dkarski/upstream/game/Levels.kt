package dev.dkarski.upstream.game

/**
 * A puzzle from assets/levels.txt: "<chapter> <min moves> <board> <cluster size>".
 * [id] is the zero-based position in the file and never changes: saved games are keyed by it. [chapter] is a column of
 * the source data only; which place a puzzle belongs to is decided by assets/places.txt ([Catalog]), not by it.
 * The set is selected from Michael Fogleman's Rush Hour-style database (docs/levels/SOURCE.md).
 */
data class Level(val id: Int, val chapter: Int, val minMoves: Int, val board: String) {
    val start: Board get() = Board.parse(board)
}

object Levels {
    const val ASSET = "levels.txt"

    fun parse(text: String): List<Level> = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapIndexed { i, line ->
            val (chapter, moves, board) = line.split(' ')
            Level(i, chapter.toInt(), moves.toInt(), board)
        }
        .toList()
}
