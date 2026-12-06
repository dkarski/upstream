package dev.dkarski.upstream.game

/** Board side in cells. The level database uses 6x6 boards. */
const val SIZE = 6

/** Row of the target piece and of the exit (right edge). */
const val EXIT_ROW = 2

/**
 * One piece on the board. [id] is the letter from the level database ('A' = the piece to free, 'x' = fixed wall).
 * [row]/[col] is the top-left cell.
 */
data class Piece(val id: Char, val row: Int, val col: Int, val length: Int, val horizontal: Boolean) {
    val isTarget: Boolean get() = id == TARGET
    val isWall: Boolean get() = id == WALL

    fun cells(): List<Int> = List(length) { k -> if (horizontal) row * SIZE + col + k else (row + k) * SIZE + col }

    /** Same piece shifted by [delta] cells along its axis. */
    fun shifted(delta: Int): Piece = if (horizontal) copy(col = col + delta) else copy(row = row + delta)

    companion object {
        const val TARGET = 'A'
        const val WALL = 'x'
    }
}

/** Immutable board position. Pieces keep the order they were parsed in, so indexes are stable across moves. */
data class Board(val pieces: List<Piece>) {

    private val occupied: BooleanArray by lazy {
        BooleanArray(SIZE * SIZE).also { occ -> pieces.forEach { p -> p.cells().forEach { occ[it] = true } } }
    }

    val targetIndex: Int get() = pieces.indexOfFirst { it.isTarget }

    /** True when the target piece touches the right edge, i.e. it leaves through the exit. */
    val isSolved: Boolean get() = pieces[targetIndex].let { it.col + it.length == SIZE }

    fun isOccupied(row: Int, col: Int): Boolean = occupied[row * SIZE + col]

    fun pieceAt(row: Int, col: Int): Int = pieces.indexOfFirst { p -> (row * SIZE + col) in p.cells() }

    /** Allowed shifts of piece [index]: from the most negative (up/left) to the most positive (down/right). */
    fun moveRange(index: Int): IntRange {
        val p = pieces[index]
        if (p.isWall) return 0..0
        var back = 0
        while (true) {
            val r = if (p.horizontal) p.row else p.row - back - 1
            val c = if (p.horizontal) p.col - back - 1 else p.col
            if (r < 0 || c < 0 || isOccupied(r, c)) break
            back++
        }
        var fwd = 0
        while (true) {
            val r = if (p.horizontal) p.row else p.row + p.length + fwd
            val c = if (p.horizontal) p.col + p.length + fwd else p.col
            if (r >= SIZE || c >= SIZE || isOccupied(r, c)) break
            fwd++
        }
        return -back..fwd
    }

    /** Returns the board after moving piece [index] by [delta]; throws if the move is not allowed. */
    fun move(index: Int, delta: Int): Board {
        require(delta in moveRange(index)) { "Move $delta of piece ${pieces[index].id} is blocked" }
        if (delta == 0) return this
        return Board(pieces.mapIndexed { i, p -> if (i == index) p.shifted(delta) else p })
    }

    /** Cells reachable by piece [index] in one move, as (row, col) pairs, with the shift each needs. */
    fun reachableCells(index: Int): List<Triple<Int, Int, Int>> {
        val p = pieces[index]
        return moveRange(index).filter { it != 0 }.map { d ->
            // The cell the piece's leading end enters for this shift.
            val lead = if (d < 0) 0 else p.length - 1
            val q = p.shifted(d)
            if (p.horizontal) Triple(q.row, q.col + lead, d) else Triple(q.row + lead, q.col, d)
        }
    }

    /** 36-character database encoding ('o' empty), used for saving and as the solver key. */
    fun encode(): String {
        val chars = CharArray(SIZE * SIZE) { 'o' }
        pieces.forEach { p -> p.cells().forEach { chars[it] = p.id } }
        return String(chars)
    }

    companion object {
        /** Parses a 36-character board from the level database: 'o' or '.' empty, 'x' wall, letters pieces. */
        fun parse(code: String): Board {
            require(code.length == SIZE * SIZE) { "Board needs ${SIZE * SIZE} cells, got ${code.length}" }
            val cells = linkedMapOf<Char, MutableList<Int>>()
            val pieces = mutableListOf<Piece>()
            code.forEachIndexed { i, ch ->
                when (ch) {
                    'o', '.' -> Unit
                    Piece.WALL -> pieces += Piece(Piece.WALL, i / SIZE, i % SIZE, 1, true)
                    else -> cells.getOrPut(ch) { mutableListOf() } += i
                }
            }
            cells.forEach { (id, list) ->
                val horizontal = list[1] - list[0] == 1
                require(list.size in 2..3) { "Piece $id has ${list.size} cells" }
                pieces += Piece(id, list[0] / SIZE, list[0] % SIZE, list.size, horizontal)
            }
            val board = Board(pieces.sortedBy { it.id })
            val target = board.pieces.getOrNull(board.targetIndex)
            require(target != null && target.horizontal && target.row == EXIT_ROW) { "Target piece must be horizontal in row ${EXIT_ROW + 1}" }
            return board
        }
    }
}
