package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.FlowerPath
import com.caprinelogic.talebound.model.Flowers
import com.caprinelogic.talebound.model.Grid
import com.caprinelogic.talebound.ui.board.*
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.widgets.TabFolder

private val flowerColors = intArrayOf(WHITE, 0xC63349, 0x3378BA, 0xF09648, 0xF09BC0, 0xA581DC, 0x783C93)

private fun flowers(grid: Grid, layout: IntArray, paths: List<FlowerPath> = emptyList()): Scene {
    val owners = IntArray(grid.size)
    val previous = IntArray(grid.size) { -1 }
    val next = IntArray(grid.size) { -1 }
    for ((val color, val route = cells) in paths) {
        var last = -1
        for (cell in route) {
            owners[cell] = color
            previous[cell] = last
            if (last >= 0) {
                next[last] = cell
            }
            last = cell
        }
    }

    return Scene(grid) { cell ->
        square(0xE6EBEA)

        if (owners[cell] > 0) {
            val color = flowerColors[owners[cell] - 1]
            drawLink(grid, cell, previous[cell], color)
            drawLink(grid, cell, next[cell], color)
            disc(color, maxOf(2, size / 5))
        }

        val endpoint = layout[cell]
        if (endpoint != 0) {
            icon(Artwork.FLOWER, endpoint - 1, inset = size / 24)
            if (size >= 42) {
                label(endpoint.toString(), 0x44351D)
            } else {
                cornerLabel(endpoint.toString(), 0xFFF4D3, INK)
            }
        }
    }
}

private fun Tile.drawLink(grid: Grid, cell: Int, neighbor: Int, color: Int) {
    if (neighbor < 0) {
        return
    }

    val reach = size / 2 + 1
    val endX = cx + (neighbor % grid.columns - cell % grid.columns) * reach
    val endY = cy + (neighbor / grid.columns - cell / grid.columns) * reach

    if (color == WHITE) {
        stroke(cx, cy, endX, endY, 0xADB9B1, size / 5 + 2)
    }

    stroke(cx, cy, endX, endY, color, size / 5)
}

internal fun flowerPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Garden Trails")
    val tools = page.tools
    var grid = Grid(5, 5)
    var endpoints = IntArray(grid.size).apply {
        this[0] = 1
        this[8] = 1
        this[5] = 2
        this[19] = 2
        this[10] = 3
        this[24] = 3
    }
    var brush = 1

    page.startingScene = { flowers(grid, endpoints) }

    val dimensions = tools.line(2)

    val active = tools.label("").apply { layoutData = fill() }

    fun updateBrush() {
        active.text = if (brush == 0) {
            "Eraser"
        } else {
            val count = endpoints.count { it == brush }
            "${Flowers.names[brush - 1]}   ·   $count of 2 placed"
        }
    }

    fun resize(rows: Int, cols: Int) {
        val next = Grid(rows, cols)

        endpoints = grid.resize(endpoints, next)
        grid = next

        updateBrush()

        page.reset()
    }

    dimensions.label("Rows")
    dimensions.number(grid.rows, 1, 30) { resize(it, grid.columns) }
    dimensions.label("Columns")
    dimensions.number(grid.columns, 1, 30) { resize(grid.rows, it) }

    val brushes = Flowers.names.mapIndexed { i, name -> Brush(name, i, i + 1) } + Brush("Erase", null, 0)
    val picker = BrushPicker(tools, Artwork.FLOWER, brushes, 4, 0) { index ->
        brush = brushes[index].key
        updateBrush()
    }

    page.onBrushKey = picker::shortcut
    tools.button("Clear board") {
        endpoints.fill(0)
        updateBrush()
        page.reset()
    }

    page.searchLimit()
    page.hint("Connect matching flowers and cover every cell. Keys 1–7 choose a color. Right-click to erase.")

    page.onEdit = { cell, action ->
        if (action != Edit.ROTATE) {
            endpoints[cell] = if (action == Edit.PLACE) brush else 0
            updateBrush()
            page.reset()
        }
    }

    page.onSolve = {
        val shape = grid
        val input = endpoints.copyOf()
        page.search("No solution connects every pair and covers the whole board.") { search ->
            Flowers(shape, input).solve(search)?.let { paths ->
                Replay(
                    steps = paths.size,
                    initial = paths.size,
                    caption = { step ->
                        when (step) {
                            0 -> "Starting flowers."
                            paths.size -> "All pairs connected. All ${shape.size} cells covered."
                            else -> "Connect the ${Flowers.names[paths[step - 1].color - 1].lowercase()} pair."
                        }
                    },
                    scene = { step -> flowers(shape, input, paths.take(step)) },
                )
            }
        }
    }

    updateBrush()
    page.reset()
}
