package dev.dkarski.upstream.game

/** One move: piece index and shift in cells. */
data class Move(val piece: Int, val delta: Int)

/**
 * Breadth-first search over board positions. One move slides one piece any distance, the same metric as the level
 * database, so [solve] returns the optimal number of moves. A 6x6 level has at most tens of thousands of positions,
 * which is fast enough for a hint on the device (run it off the main thread).
 */
object Solver {

    /** Optimal solution from [start], or null when the position cannot be solved. */
    fun solve(start: Board): List<Move>? {
        if (start.isSolved) return emptyList()
        val parent = HashMap<String, Pair<String, Move>>()
        val boards = HashMap<String, Board>()
        val startKey = start.encode()
        boards[startKey] = start
        val queue = ArrayDeque<String>().apply { add(startKey) }
        val seen = hashSetOf(startKey)
        while (queue.isNotEmpty()) {
            val key = queue.removeFirst()
            val board = boards.remove(key)!!
            for (i in board.pieces.indices) {
                for (d in board.moveRange(i)) {
                    if (d == 0) continue
                    val next = board.move(i, d)
                    val nextKey = next.encode()
                    if (!seen.add(nextKey)) continue
                    parent[nextKey] = key to Move(i, d)
                    if (next.isSolved) return path(parent, startKey, nextKey)
                    boards[nextKey] = next
                    queue.add(nextKey)
                }
            }
        }
        return null
    }

    private fun path(parent: Map<String, Pair<String, Move>>, start: String, end: String): List<Move> {
        val moves = ArrayList<Move>()
        var key = end
        while (key != start) {
            val (prev, move) = parent.getValue(key)
            moves += move
            key = prev
        }
        return moves.asReversed()
    }
}
