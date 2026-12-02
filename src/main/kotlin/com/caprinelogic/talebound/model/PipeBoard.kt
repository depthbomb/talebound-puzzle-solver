package com.caprinelogic.talebound.model

private const val NORTH = 1
private const val EAST = 2
private const val SOUTH = 4
private const val WEST = 8

internal class PipeBoard(internal val grid: Grid, internal val tiles: IntArray) {
    init {
        require(grid.columns % 2 == 1 && tiles.size == grid.size && tiles.all { it in 0..15 })
    }

    private val inlet = grid.columns / 2
    private val outlet = grid.size - grid.columns + inlet

    // First find all usable tiles. At the end of the search, follow only connected openings.
    private fun reachable(openings: IntArray, followPipes: Boolean): BooleanArray {
        val seen = BooleanArray(grid.size)
        val stack = IntArray(grid.size)
        var count = 0

        fun enqueue(cell: Int) {
            if (!seen[cell] && openings[cell] != 0) {
                seen[cell] = true
                stack[count++] = cell
            }
        }

        enqueue(inlet)

        while (count > 0) {
            val cell = stack[--count]
            val directions = if (followPipes) openings[cell] else 15
            if (cell >= grid.columns && directions and NORTH != 0) {
                enqueue(cell - grid.columns)
            }

            if (cell % grid.columns < grid.columns - 1 && directions and EAST != 0) {
                enqueue(cell + 1)
            }

            if (cell < grid.size - grid.columns && directions and SOUTH != 0) {
                enqueue(cell + grid.columns)
            }

            if (cell % grid.columns > 0 && directions and WEST != 0) {
                enqueue(cell - 1)
            }
        }

        return seen
    }

    internal fun solve(search: Search): IntArray? {
        search.check()
        val usable = reachable(tiles, followPipes = false)
        if (!usable[outlet]) {
            return null
        }

        val path = IntArray(grid.size)
        val turns = IntArray(grid.size)
        val remaining = IntArray(grid.size)
        val fixedSides = IntArray(grid.size) { cell ->
            var sides = NORTH or WEST
            if (cell % grid.columns == grid.columns - 1 || !usable[cell + 1]) {
                sides = sides or EAST
            }

            if (cell >= grid.size - grid.columns || !usable[cell + grid.columns]) {
                sides = sides or SOUTH
            }

            sides
        }

        fun choices(cell: Int): Int {
            var required = if (cell == outlet) SOUTH else 0
            if (cell == inlet || (cell >= grid.columns && path[cell - grid.columns] and SOUTH != 0)) {
                required = required or NORTH
            }

            if (cell % grid.columns > 0 && path[cell - 1] and EAST != 0) {
                required = required or WEST
            }

            val tile = if (usable[cell]) tiles[cell] else 0
            return rotations[tile][fixedSides[cell]][required]
        }

        // Keep each cell's untried choices when descending, so even a 31 × 31 board
        // can backtrack without recursion. Bit zero skips the tile, bits 1..4 rotate it.
        var cell = 0

        remaining[cell] = choices(cell)

        while (cell >= 0) {
            search.check()
            val options = remaining[cell]
            if (options == 0) {
                cell--
                continue
            }

            remaining[cell] = options and (options - 1)

            val turn = options.countTrailingZeroBits() - 1

            turns[cell] = turn
            path[cell] = if (turn < 0) 0 else rotate(tiles[cell], turn)

            if (cell < grid.size - 1) {
                cell++
                remaining[cell] = choices(cell)
            } else {
                val seen = reachable(path, followPipes = true)
                if (grid.cells.all { path[it] == 0 || seen[it] }) {
                    return turns
                }
            }
        }

        return null
    }

    internal companion object {
        internal fun rotate(tile: Int, turns: Int): Int = ((tile shl turns) or (tile ushr (4 - turns))) and 15

        // Index by tile, sides already constrained, and required openings on those sides.
        private val rotations = Array(16) { tile ->
            val options = (-1..3).distinctBy { turn -> if (turn < 0) 0 else rotate(tile, turn) }
            Array(16) { fixed ->
                IntArray(16).also { matches ->
                    for (turn in options) {
                        val openings = if (turn < 0) 0 else rotate(tile, turn)
                        val required = openings and fixed
                        matches[required] = matches[required] or (1 shl (turn + 1))
                    }
                }
            }
        }

        private fun preset(vararg rows: String): PipeBoard {
            val pieces = mapOf('.' to 0, 'L' to 9, 'T' to 11, 'V' to 5, 'H' to 10)
            val grid = Grid(rows.size, rows.first().length)
            val tiles = rows.joinToString("").map(pieces::getValue).toIntArray()
            return PipeBoard(grid, tiles)
        }

        internal val variants = listOf(
            preset("LTTLL", "LLLLL", "V.V.V", "LTTLL", ".LTL."),
            preset("LTTVH", "HLL.L", "VLTL.", "LTTTL", ".H..V", "LLLVL", "LTTVV"),
            preset(
                "LVLTLVL", "VVTLTVV", "TTLLLTT",
                "LVHVHVL", "LLTHTLV", "VTLTLTV",
                "TLTVLLH", "VLTLTTV", "LVLTLVL",
            ),
        )
    }
}
