package com.caprinelogic.talebound.model

import com.caprinelogic.talebound.model.BeamDirection.*

internal enum class BeamDirection(internal val dx: Int, internal val dy: Int) {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

    internal val bit: Int get() = 1 shl ordinal
    internal val opposite: BeamDirection get() = entries[(ordinal + 2) % 4]
}

internal data class MirrorStep(
    internal val cell: Int,
    internal val incoming: BeamDirection,
    internal val outgoing: BeamDirection,
) {
    internal val surface: Char get() = when {
        incoming == outgoing -> if (outgoing.dx == 0) '|' else '-'
        outgoing.dx == -incoming.dy && outgoing.dy == -incoming.dx -> '/'
        else -> '\\'
    }
}

internal class MirrorBeam(internal val edges: IntArray, internal val steps: List<MirrorStep>)

internal class MirrorBoard private constructor(
    internal val title: String,
    rows: List<String>,
    startingDirections: List<BeamDirection>,
    solutionDirections: List<BeamDirection>,
) {
    internal val grid = Grid(rows.size, rows.first().length)
    internal val tiles = rows.joinToString("")

    init {
        require(rows.all { it.length == grid.columns && it.all { tile -> tile in "#.IO|-/\\" } })
        require(tiles.count { it == 'I' } == 1 && tiles.count { it == 'O' } == 1)
    }

    internal val startingBeam = trace(startingDirections, '#')
    internal val solution = trace(solutionDirections, 'O')

    // Directions are the observed or required exits at successive mirrors, independent of the game models' angles.
    private fun trace(directions: List<BeamDirection>, destination: Char): MirrorBeam {
        val edges = IntArray(grid.size)
        val steps = mutableListOf<MirrorStep>()
        var cell = tiles.indexOf('I')
        var direction = NORTH
        while (true) {
            edges[cell] = edges[cell] or direction.bit
            val row = cell / grid.columns + direction.dy
            val column = cell % grid.columns + direction.dx
            require(row in 0 until grid.rows && column in 0 until grid.columns) { "Beam leaves $title." }
            cell = row * grid.columns + column

            val tile = tiles[cell]
            if (tile != '#') {
                edges[cell] = edges[cell] or direction.opposite.bit
            }
            when (tile) {
                '#', 'I', 'O' -> {
                    require(tile == destination && steps.size == directions.size) { "Unexpected beam endpoint in $title." }
                    return MirrorBeam(edges, steps)
                }
                '.' -> continue
                else -> {
                    val outgoing = requireNotNull(directions.getOrNull(steps.size)) { "Missing direction at ${grid.name(cell)}." }
                    steps.add(MirrorStep(cell, direction, outgoing))
                    direction = outgoing
                }
            }
        }
    }

    internal companion object {
        internal val variants = listOf(
            MirrorBoard(
                title = "Variant 1",
                rows = listOf(
                    "######O##",
                    "#|./#.//#",
                    "#-...../#",
                    "##./#.###",
                    "#/..-../#",
                    "#/....#.#",
                    "#..-.|/.#",
                    "#//..|./#",
                    "##I######",
                ),
                startingDirections = listOf(EAST, EAST, NORTH, EAST),
                solutionDirections = listOf(EAST, NORTH, WEST, NORTH, NORTH, WEST, SOUTH, EAST, NORTH, WEST, NORTH),
            ),
            MirrorBoard(
                title = "Variant 2",
                rows = listOf(
                    "#######O#",
                    "#|//#|.|#",
                    "#.../..-#",
                    "#.-.../.#",
                    "#...#..##",
                    "#|#-...|#",
                    "#..../.|#",
                    "#//./...#",
                    "#I#######",
                ),
                startingDirections = listOf(EAST, NORTH),
                solutionDirections = listOf(NORTH, NORTH, EAST, EAST, SOUTH, EAST, SOUTH, WEST, NORTH, EAST, NORTH),
            ),
        )
    }
}
