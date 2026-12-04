package com.caprinelogic.talebound.model

internal sealed class GemMove(internal val title: String) {
    internal class RowShift(internal val row: Int, internal val right: Boolean, name: String) :
        GemMove("Shift ${name.lowercase()} row ${if (right) "right" else "left"}")

    internal class ColumnShift(internal val column: Int, rows: Int) :
        GemMove(if (rows == 2) "Swap column ${column + 1}" else "Shift column ${column + 1} up")
}

@MustUseReturnValues
internal enum class GemBoard(
    rows: Int,
    internal val columns: Int,
    internal val example: Int,
    internal val targets: Int
) {
    STANDARD(2, 4, pack(0, 1, 1, 3, 0, 3, 2, 2), pack(3, 2, 0, 1)),
    COMPACT(3, 3, pack(2, 2, 0, 1, 0, 1, 1, 2, 0), pack(0, 1, 2));

    internal val grid = Grid(rows, columns)
    internal val gridWithTargets = Grid(grid.rows + 1, columns)
    internal val stateCount = 1 shl (2 * grid.size)
    internal val rowNames = if (rows == 2) listOf("Top", "Lower") else listOf("Top", "Middle", "Bottom")
    internal val rowShifts = rowNames.mapIndexed { row, name ->
        GemMove.RowShift(row, true, name) to GemMove.RowShift(row, false, name)
    }
    internal val columnShifts = List(columns) { GemMove.ColumnShift(it, rows) }
    internal val moves = buildList<GemMove> {
        for ([right, left] in rowShifts) {
            add(right)
            add(left)
        }
        addAll(columnShifts)
    }
    private val rowBits = 2 * columns
    private val rowMask = (1 shl rowBits) - 1

    internal fun apply(state: Int, move: GemMove, reverse: Boolean = false): Int = when (move) {
        is GemMove.RowShift -> rotateRow(state, move.row * rowBits, if (move.right != reverse) 2 else rowBits - 2)
        is GemMove.ColumnShift -> rotateColumn(state, move.column, reverse)
    }

    private fun rotateRow(state: Int, shift: Int, distance: Int): Int {
        val row = (state ushr shift) and rowMask
        val rotated = ((row shl distance) or (row ushr (rowBits - distance))) and rowMask
        return (state and (rowMask shl shift).inv()) or (rotated shl shift)
    }

    private fun rotateColumn(state: Int, column: Int, reverse: Boolean): Int {
        var next = state
        val offset = if (reverse) grid.rows - 1 else 1
        for (row in 0 until grid.rows) {
            val sourceRow = (row + offset) % grid.rows
            next = set(next, row * columns + column, gem(state, sourceRow * columns + column))
        }

        return next
    }

    private fun counts(state: Int): Int {
        // Each color has at most nine gems, so its count fits in four bits.
        var counts = 0
        for (cell in grid.cells) {
            counts += 1 shl (4 * gem(state, cell))
        }

        return counts
    }

    internal fun solve(start: Int, targets: Int, search: Search): List<GemMove>? {
        require(start in 0 until stateCount && targets in 0..rowMask)
        search.check()

        var goal = 0
        repeat(grid.rows) { goal = (goal shl rowBits) or targets }
        if (start == goal) {
            return emptyList()
        }

        if (counts(start) != counts(goal)) {
            return null
        }

        val forward = GemFrontier(this, start, backward = false)
        val backward = GemFrontier(this, goal, backward = true)
        while (forward.size > 0 && backward.size > 0) {
            search.check()

            val meeting = if (forward.size <= backward.size) {
                forward.expandToward(backward)
            } else {
                backward.expandToward(forward)
            }

            if (meeting != null) {
                val prefix = forward.movesToRoot(meeting).asReversed()
                return prefix + backward.movesToRoot(meeting)
            }
        }

        return null
    }

    internal companion object {
        internal val names = listOf("Red diamond", "Blue heart", "White rectangle", "Green circle")

        internal fun gem(state: Int, cell: Int): Int = state ushr (2 * cell) and 3

        internal fun set(state: Int, cell: Int, gem: Int): Int =
            (state and (3 shl (2 * cell)).inv()) or (gem shl (2 * cell))
    }
}

// Each expansion visits a whole BFS layer. The first intersection joins the two paths at minimum total distance.
private class GemFrontier(private val board: GemBoard, private val root: Int, private val backward: Boolean) {
    private val queue = ArrayDeque<Int>().apply { add(root) }
    private val parentMove = ByteArray(board.stateCount).apply { this[root] = -1 }

    val size: Int get() = queue.size

    fun expandToward(other: GemFrontier): Int? {
        repeat(queue.size) {
            val state = queue.removeFirst()
            for ([index, move] in board.moves.withIndex()) {
                val next = board.apply(state, move, reverse = backward)
                if (parentMove[next] != 0.toByte()) {
                    continue
                }

                // Store the playable move even when searching backward from the goal.
                parentMove[next] = (index + 1).toByte()
                if (other.parentMove[next] != 0.toByte()) {
                    return next
                }

                queue.addLast(next)
            }
        }

        return null
    }

    fun movesToRoot(start: Int): List<GemMove> = buildList {
        var state = start
        while (state != root) {
            val move = board.moves[parentMove[state] - 1]
            add(move)

            state = board.apply(state, move, reverse = !backward)
        }
    }
}

private fun pack(vararg cells: Int): Int = cells.foldIndexed(0) { index, state, gem -> state or (gem shl (2 * index)) }
