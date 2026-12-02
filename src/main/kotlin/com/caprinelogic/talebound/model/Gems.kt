package com.caprinelogic.talebound.model

internal enum class GemMove(internal val title: String) {
    TOP_RIGHT("Shift top row right"),
    TOP_LEFT("Shift top row left"),
    LOWER_RIGHT("Shift lower row right"),
    LOWER_LEFT("Shift lower row left"),
    SWAP_1("Swap column 1"),
    SWAP_2("Swap column 2"),
    SWAP_3("Swap column 3"),
    SWAP_4("Swap column 4");

    internal val inverse: GemMove
        get() = when (this) {
            TOP_RIGHT -> TOP_LEFT
            TOP_LEFT -> TOP_RIGHT
            LOWER_RIGHT -> LOWER_LEFT
            LOWER_LEFT -> LOWER_RIGHT
            else -> this
        }

    internal fun apply(state: Int): Int = when (this) {
        TOP_RIGHT -> rotateRow(state, 0, 2)
        TOP_LEFT -> rotateRow(state, 0, 6)
        LOWER_RIGHT -> rotateRow(state, 8, 2)
        LOWER_LEFT -> rotateRow(state, 8, 6)
        else -> {
            val shift = 2 * (ordinal - SWAP_1.ordinal)
            val difference = ((state xor (state ushr 8)) ushr shift) and 3
            state xor (difference shl shift) xor (difference shl (shift + 8))
        }
    }

    private fun rotateRow(state: Int, shift: Int, distance: Int): Int {
        val row = (state ushr shift) and 0xff
        val rotated = ((row shl distance) or (row ushr (8 - distance))) and 0xff
        return (state and (0xff shl shift).inv()) or (rotated shl shift)
    }
}

internal object Gems {
    internal val names = listOf("Red diamond", "Blue heart", "White rectangle", "Green circle")
    internal val example = pack(0, 1, 1, 3, 0, 3, 2, 2)
    internal val targets = pack(3, 2, 0, 1)

    internal fun pack(vararg cells: Int): Int = cells.foldIndexed(0) { index, state, gem -> state or (gem shl (2 * index)) }

    internal fun gem(state: Int, cell: Int): Int = state ushr (2 * cell) and 3

    internal fun set(state: Int, cell: Int, gem: Int): Int = (state and (3 shl (2 * cell)).inv()) or (gem shl (2 * cell))

    private fun counts(state: Int): Int {
        // Each color has at most eight gems, so its count fits in four bits.
        var counts = 0
        for (cell in 0 until 8) {
            counts += 1 shl (4 * gem(state, cell))
        }

        return counts
    }

    internal fun solve(start: Int, targets: Int, search: Search): List<GemMove>? {
        require(start in 0..0xffff && targets in 0..0xff)
        search.check()

        val goal = targets or (targets shl 8)
        if (start == goal) {
            return emptyList()
        }

        if (counts(start) != counts(goal)) {
            return null
        }

        val forward = GemFrontier(start)
        val backward = GemFrontier(goal)
        while (forward.size > 0 && backward.size > 0) {
            search.check()
            val meeting = if (forward.size <= backward.size) {
                forward.expandToward(backward)
            } else {
                backward.expandToward(forward)
            }

            if (meeting != null) {
                val prefix = forward.movesToRoot(meeting).asReversed().map { it.inverse }
                return prefix + backward.movesToRoot(meeting)
            }
        }

        return null
    }
}

// Each expansion visits a whole BFS layer. The first intersection joins the two paths at minimum total distance.
private class GemFrontier(private val root: Int) {
    private val queue = ArrayDeque<Int>().apply { add(root) }
    private val parentMove = ByteArray(1 shl 16).apply { this[root] = -1 }

    val size: Int get() = queue.size

    fun expandToward(other: GemFrontier): Int? {
        repeat(queue.size) {
            val state = queue.removeFirst()
            for (move in GemMove.entries) {
                val next = move.apply(state)
                if (parentMove[next] != 0.toByte()) {
                    continue
                }

                parentMove[next] = (move.inverse.ordinal + 1).toByte()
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
            val move = GemMove.entries[parentMove[state] - 1]
            add(move)
            state = move.apply(state)
        }
    }
}
