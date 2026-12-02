package com.caprinelogic.talebound.model.flower

import com.caprinelogic.talebound.model.FlowerPath
import com.caprinelogic.talebound.model.Grid
import com.caprinelogic.talebound.model.Search

internal class FlowerRouting(
    private val grid: Grid,
    endpoints: IntArray,
    private val pairs: Map<Int, List<Int>>,
    search: Search,
) {
    private data class Edge(val first: Int, val second: Int, val variable: Int) {
        fun other(cell: Int): Int = if (cell == first) second else first
    }

    private val incident = Array(grid.size) { mutableListOf<Edge>() }
    private val edges = buildList {
        for (cell in grid.cells) {
            for (neighbor in grid.neighbors(cell)) {
                if (neighbor > cell) {
                    val edge = Edge(cell, neighbor, size + 1)
                    add(edge)

                    incident[cell] += edge
                    incident[neighbor] += edge
                }
            }
        }
    }

    private val colors = pairs.keys.toList()
    private val constraints = FlowerConstraints(edges.size + colors.size * grid.size, search)

    init {
        for (cell in grid.cells) {
            search.check()
            constrainColor(cell, endpoints[cell])
            constrainDegree(cell, if (endpoints[cell] == 0) 2 else 1)
        }

        for ((first, second, selected) in edges) {
            for (color in colors.indices) {
                val a = colorVariable(first, color)
                val b = colorVariable(second, color)
                constraints.clause(-selected, -a, b)
                constraints.clause(-selected, a, -b)
            }
        }
    }

    private fun colorVariable(cell: Int, colorIndex: Int): Int = edges.size + cell * colors.size + colorIndex + 1

    private fun constrainColor(cell: Int, flower: Int) {
        val variables = IntArray(colors.size) { colorVariable(cell, it) }
        constraints.clause(*variables)

        for ((index, variable) in variables.withIndex()) {
            for (other in index + 1 until variables.size) {
                constraints.clause(-variable, -variables[other])
            }
        }

        if (flower != 0) {
            constraints.clause(variables[colors.indexOf(flower)])
        }
    }

    private fun constrainDegree(cell: Int, degree: Int) {
        val links = incident[cell]
        // Exclude each local opening pattern that has the wrong number of connections.
        // A grid cell has at most four links, so there are at most 16 patterns.
        for (pattern in 0 until (1 shl links.size)) {
            if (pattern.countOneBits() != degree) {
                val excluded = IntArray(links.size) { index ->
                    val edge = links[index].variable
                    if (pattern and (1 shl index) == 0) edge else -edge
                }

                constraints.clause(*excluded)
            }
        }
    }

    private fun trace(start: Int, visited: BooleanArray): List<Int> = buildList {
        var cell = start
        while (true) {
            add(cell)
            visited[cell] = true

            val next = incident[cell].firstOrNull { edge ->
                constraints.selected(edge.variable) && !visited[edge.other(cell)]
            } ?: break

            cell = next.other(cell)
        }
    }

    internal fun solve(): List<FlowerPath>? {
        while (constraints.solve()) {
            val visited = BooleanArray(grid.size)
            val paths = pairs.map { (color, ends) -> FlowerPath(color, trace(ends.first(), visited)) }
            if (visited.all { it }) {
                return paths
            }

            // Every leftover loop must connect to an endpoint outside it. Require a
            // crossing of its boundary, then search again with the new constraints.
            val cuts = mutableListOf<IntArray>()
            for (cell in grid.cells) {
                if (visited[cell]) {
                    continue
                }

                val loop = trace(cell, visited).toSet()
                val boundary = buildList {
                    for (from in loop) {
                        for (edge in incident[from]) {
                            if (edge.other(from) !in loop) {
                                add(edge.variable)
                            }
                        }
                    }
                }

                cuts += boundary.toIntArray()
            }

            constraints.requireConnections(cuts)
        }

        return null
    }
}
