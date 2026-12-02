package com.caprinelogic.talebound.model

import kotlin.math.abs

private const val CHECKERBOARD = 0x55AA55AA55AA55AAL

internal enum class Piece(internal val bitmap: Int) {
    T(0x27), O(0x33), L(0x311), J(0x322), S(0x36), Z(0x63), I(0x1111);

    internal val inventoryShift = 4 * ordinal

    internal fun rotations(): Set<List<Pair<Int, Int>>> {
        var shape = (0..15).filter { bitmap and (1 shl it) != 0 }.map { it / 4 to it % 4 }
        val result = mutableSetOf<List<Pair<Int, Int>>>()
        repeat(4) {
            val top = shape.minOf { it.first }
            val left = shape.minOf { it.second }
            result += shape.map { (r, c) -> r - top to c - left }.sortedBy { (r, c) -> 4 * r + c }
            shape = shape.map { (r, c) -> c to -r }
        }

        return result
    }
}

internal data class Placement(internal val piece: Piece, internal val mask: Long) {
    internal val inventoryUnit = 1 shl piece.inventoryShift
    internal val inventoryMask = 15 * inventoryUnit
}

private data class TilingState(val occupied: Long, val inventory: Int)

internal enum class TetrisBoard(internal val title: String, internal val grid: Grid) {
    RECTANGLE("Rectangle · 4 × 8", Grid(4, 8)),
    PLUS("Plus · 8 × 8", Grid(8, 8));

    internal val mask: Long = grid.cells.filter { grid.rows == 4 || it / 8 in 2..5 || it % 8 in 2..5 }.fold(0L) { result, cell -> result or bit(cell) }
    internal val count: Int = mask.countOneBits() / 4

    // The first uncovered cell must be the first square of the next placement.
    private val placements = Array(grid.size) { mutableListOf<Placement>() }.also { table ->
        for (piece in Piece.entries) {
            for (shape in piece.rotations()) {
                val lastRow = grid.rows - 1 - shape.maxOf { it.first }
                val lastColumn = grid.columns - 1 - shape.maxOf { it.second }
                for (row in 0..lastRow) {
                    for (column in 0..lastColumn) {
                        val cells = shape.fold(0L) { placed, (dy, dx) ->
                            placed or bit((row + dy) * grid.columns + column + dx)
                        }
                        if (cells and mask == cells) {
                            table[cells.countTrailingZeroBits()] += Placement(piece, cells)
                        }
                    }
                }
            }
        }
    }

    internal fun solve(inventory: IntArray, search: Search): List<Placement>? {
        require(
            inventory.size == Piece.entries.size &&
                    inventory.all { it in 0..count } &&
                    inventory.sum() == count
        ) {
            "Choose exactly $count pieces for this board."
        }

        search.check()

        // Only T pieces cover unequal numbers of black and white squares.
        if (inventory[Piece.T.ordinal] % 2 != 0) {
            return null
        }

        val path = mutableListOf<Placement>()
        val visited = HashSet<TilingState>()
        val packed = inventory.foldIndexed(0) { index, acc, number -> acc or (number shl (4 * index)) }
        var visits = 0

        fun visit(occupied: Long, remaining: Int): Boolean {
            if (++visits % 128 == 0) {
                search.check()
            }

            if (occupied == mask) {
                return true
            }

            if (!visited.add(TilingState(occupied, remaining))) {
                return false
            }

            val empty = mask xor occupied
            val remainingTs = (remaining ushr Piece.T.inventoryShift) and 15
            val blackCells = (empty and CHECKERBOARD).countOneBits()
            if (abs(2 * blackCells - empty.countOneBits()) > 2 * remainingTs) {
                return false
            }

            val firstEmpty = empty.countTrailingZeroBits()
            for (placement in placements[firstEmpty]) {
                if (remaining and placement.inventoryMask == 0 || occupied and placement.mask != 0L) {
                    continue
                }

                path += placement
                if (visit(occupied or placement.mask, remaining - placement.inventoryUnit)) {
                    return true
                }

                path.removeAt(path.lastIndex)
            }

            return false
        }

        return if (visit(0, packed)) path.toList() else null
    }
}
