package com.caprinelogic.talebound.model

import com.caprinelogic.talebound.model.flower.FlowerRouting

internal data class FlowerPath(internal val color: Int, internal val cells: List<Int>)

internal class Flowers(private val grid: Grid, endpoints: IntArray) {
    private val endpoints = endpoints.copyOf()

    init {
        require(endpoints.size == grid.size) { "The flower layout must match the board dimensions." }
        require(endpoints.all { it in 0..names.size }) { "Unknown flower color." }
    }

    private fun cornerPath(start: Int, goal: Int): List<Int>? {
        val row = start / grid.columns
        val col = start % grid.columns
        if ((row != 0 && row != grid.rows - 1) || (col != 0 && col != grid.columns - 1)) {
            return null
        }

        for (acrossRows in listOf(true, false)) {
            val width = if (acrossRows) grid.columns else grid.rows
            fun cell(index: Int): Int {
                val strip = index / width
                val offset = if (strip % 2 == 0) index % width else width - 1 - index % width
                val rowOffset = if (acrossRows) strip else offset
                val columnOffset = if (acrossRows) offset else strip
                val targetRow = if (row == 0) rowOffset else row - rowOffset
                val targetColumn = if (col == 0) columnOffset else col - columnOffset
                return targetRow * grid.columns + targetColumn
            }
            if (cell(grid.size - 1) == goal) {
                return grid.cells.map(::cell)
            }
        }

        return null
    }

    internal fun solve(search: Search): List<FlowerPath>? {
        val pairs = grid.cells.filter { endpoints[it] != 0 }.groupBy { endpoints[it] }.toSortedMap()

        require(pairs.isNotEmpty()) { "Place at least one pair of flowers." }

        for ((color, ends) in pairs) {
            require(ends.size == 2) { "${names[color - 1]} needs two flowers. The board has ${ends.size}." }
        }

        search.check()

        // Paths alternate checkerboard colors. Their endpoints determine the total imbalance.
        fun shade(cell: Int): Int = if ((cell / grid.columns + cell % grid.columns) % 2 == 0) 1 else -1
        if (pairs.values.sumOf { (a, b) -> shade(a) + shade(b) } != 2 * (grid.size % 2)) {
            return null
        }

        if (pairs.size == 1) {
            val (color, ends) = pairs.entries.single()
            cornerPath(ends.first(), ends.last())?.let { return listOf(FlowerPath(color, it)) }
        }

        return FlowerRouting(grid, endpoints, pairs, search).solve()
    }

    internal companion object {
        internal val names = listOf("White", "Red", "Blue", "Orange", "Pink", "Violet", "Purple")
    }
}
