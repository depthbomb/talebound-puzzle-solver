package com.caprinelogic.talebound.model

internal data class Grid(internal val rows: Int, internal val columns: Int) {
    init {
        require(rows > 0 && columns > 0 && rows <= Int.MAX_VALUE / columns)
    }

    internal val size: Int = rows * columns
    internal val cells: IntRange = 0 until size
    internal fun name(cell: Int): String = "row ${cell / columns + 1}, column ${cell % columns + 1}"

    internal fun neighbors(cell: Int): IntArray = buildList {
        if (cell >= columns) {
            add(cell - columns)
        }

        if (cell % columns > 0) {
            add(cell - 1)
        }

        if (cell % columns + 1 < columns) {
            add(cell + 1)
        }

        if (cell / columns + 1 < rows) {
            add(cell + columns)
        }
    }.toIntArray()

    internal fun resize(values: IntArray, next: Grid): IntArray {
        require(values.size == size)

        val result = IntArray(next.size)
        val width = minOf(columns, next.columns)
        for (row in 0 until minOf(rows, next.rows)) {
            values.copyInto(result, row * next.columns, row * columns, row * columns + width)
        }

        return result
    }
}

internal fun bit(cell: Int): Long = 1L shl cell
