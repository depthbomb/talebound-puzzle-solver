package com.caprinelogic.talebound.model

internal enum class MushroomBoard(internal val title: String, pattern: List<String>) {
    STANDARD("1 · Full board", List(6) { "xxxxxx" }),
    SMALL("2 · Cut corners", listOf(".xxx.", "xxxxx", ".xxx.")),
    MIDDLE("3 · Middle gaps", listOf("xxxxx", "x.x.x", "xxxxx")),
    ENDS("4 · Top and bottom gaps", listOf("xx.xx", "xxxxx", "xx.xx")),
    CENTER("5 · Open center", listOf(".xxx.", "xx.xx", ".xxx."));

    internal val grid = Grid(pattern.size, pattern.first().length)
    internal val cells = grid.cells.filter { pattern[it / grid.columns][it % grid.columns] == 'x' }
    internal val active = cells.fold(0L) { mask, cell -> mask or bit(cell) }
    internal val clicks = LongArray(grid.size) { cell ->
        grid.neighbors(cell).fold(bit(cell)) { mask, neighbor -> mask or bit(neighbor) } and active
    }

    private val system = ClickSystem(cells, clicks)

    internal fun solve(state: Long): List<Int>? {
        require(state and active == state)

        val solution = system.minimumClicks(state) ?: return null
        return cells.filter { solution and bit(it) != 0L }
    }

    internal companion object {
        internal val example = listOf(4, 7, 11, 15, 20, 22, 25, 29, 32, 34).sumOf(::bit)
    }
}

// The board fixes the coefficients of the click equations. Reduce them once and keep
// the row operations so each new pattern only needs parity checks and a minimum search.
private class ClickSystem(cells: List<Int>, clicks: LongArray) {
    private val pivots = mutableListOf<Int>()
    private val rowMasks = LongArray(cells.size) { bit(cells[it]) }
    private val alternatives: LongArray

    init {
        val equations = LongArray(cells.size) { clicks[cells[it]] }
        val free = mutableListOf<Int>()

        for (cell in cells) {
            val row = pivots.size
            val pivot = (row until equations.size).firstOrNull { equations[it] and bit(cell) != 0L }
            if (pivot == null) {
                free += cell
                continue
            }

            equations.swap(row, pivot)
            rowMasks.swap(row, pivot)

            for (other in equations.indices) {
                if (other != row && equations[other] and bit(cell) != 0L) {
                    equations[other] = equations[other] xor equations[row]
                    rowMasks[other] = rowMasks[other] xor rowMasks[row]
                }
            }

            pivots += cell
        }

        // Flipping a free click and its affected pivots leaves every mushroom unchanged.
        val basis = free.map { cell ->
            pivots.foldIndexed(bit(cell)) { row, mask, pivot ->
                if (equations[row] and bit(cell) != 0L) mask or bit(pivot) else mask
            }
        }
        alternatives = LongArray(1 shl free.size)
        for (choice in 1 until alternatives.size) {
            val previous = choice and (choice - 1)
            alternatives[choice] = alternatives[previous] xor basis[choice.countTrailingZeroBits()]
        }
    }

    fun minimumClicks(state: Long): Long? {
        for (row in pivots.size until rowMasks.size) {
            if (oddParity(rowMasks[row] and state)) {
                return null
            }
        }

        var particular = 0L
        for ((row, cell) in pivots.withIndex()) {
            if (oddParity(rowMasks[row] and state)) {
                particular = particular or bit(cell)
            }
        }

        var best = particular
        for (alternative in alternatives) {
            val candidate = particular xor alternative
            if (candidate.countOneBits() < best.countOneBits()) {
                best = candidate
            }
        }

        return best
    }

    private fun oddParity(mask: Long): Boolean = mask.countOneBits() % 2 != 0

    private fun LongArray.swap(first: Int, second: Int) {
        val value = this[first]
        this[first] = this[second]
        this[second] = value
    }
}
