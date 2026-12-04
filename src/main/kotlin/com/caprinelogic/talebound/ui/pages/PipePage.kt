package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.Grid
import com.caprinelogic.talebound.model.PipeBoard
import com.caprinelogic.talebound.ui.board.Artwork
import com.caprinelogic.talebound.ui.board.Edit
import com.caprinelogic.talebound.ui.board.Scene
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.widgets.TabFolder

private fun pipes(
    board: PipeBoard,
    solution: IntArray? = null,
    applied: (Int) -> Boolean = { false },
): Scene = Scene(board.grid, ports = true) { cell ->
    val turn = solution?.get(cell)
    val tile = if (turn != null && applied(cell)) {
        PipeBoard.rotate(board.tiles[cell], turn)
    } else {
        board.tiles[cell]
    }
    val connected = turn != null && turn >= 0
    square(if (connected) 0xE6F1EA else 0xF6F3EF)
    if (tile != 0) {
        icon(Artwork.PIPE, tile, opacity = if (turn == -1) 84 else 255)
    }
    if (connected) {
        cornerLabel(turn.toString(), 0xCADED1, 0x1E4E3D)
    }
}

internal fun pipePage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Leaky Pipes")
    val tools = page.tools
    var variant = 0
    var custom = PipeBoard(Grid(5, 5), IntArray(25))
    val customIndex = PipeBoard.variants.size

    fun board(): PipeBoard = PipeBoard.variants.getOrNull(variant) ?: custom

    page.startingScene = { pipes(board()) }
    var brush = 5

    tools.label("Layout")
    val editor = tools.line(1)
    val selector = tools.choice(listOf("1 · 5 × 5", "2 · 7 × 5", "3 · 9 × 7", "Custom")) {
        variant = it
        editor.showOptions(it == customIndex)
        page.reset()
    }
    selector.moveAbove(editor)

    val dims = editor.line(2)
    dims.label("Rows")
    dims.number(5, 1, 31) {
        val grid = Grid(it, custom.grid.columns)
        custom = PipeBoard(grid, custom.grid.resize(custom.tiles, grid))
        page.reset()
    }
    dims.label("Columns")
    dims.choice((1..31 step 2).map(Int::toString), 2) {
        val grid = Grid(custom.grid.rows, it * 2 + 1)
        custom = PipeBoard(grid, custom.grid.resize(custom.tiles, grid))
        page.reset()
    }

    val active = editor.label("Piece   ·   Straight").apply { layoutData = fill() }

    val brushes = listOf(
        Brush("Straight", 5, 1),
        Brush("Elbow", 9, 2),
        Brush("Tee", 11, 3),
        Brush("Cross", 15, 4),
        Brush("Erase", null, 0),
    )
    val picker = BrushPicker(editor, Artwork.PIPE, brushes, 5, 0) {
        brush = brushes[it].icon ?: 0
        active.text = "Piece   ·   ${brushes[it].name}"
    }
    page.onBrushKey = { key -> variant == customIndex && picker.shortcut(key) }
    editor.button("Clear custom board") {
        custom.tiles.fill(0)
        page.reset()
    }
    editor.showOptions(false)

    page.searchLimit()
    page.hint("Numbers show clockwise quarter-turns. Leave faded pipes in place.")
    editor.label("Click to place. Right-click to rotate.")

    page.onEdit = { cell, action ->
        if (variant == customIndex) {
            custom.tiles[cell] = when (action) {
                Edit.PLACE -> brush
                Edit.RIGHT_CLICK, Edit.ROTATE -> PipeBoard.rotate(custom.tiles[cell], 1)
                Edit.ERASE -> 0
            }

            page.reset()
        }
    }

    page.onSolve = {
        val input = board().let { PipeBoard(it.grid, it.tiles.copyOf()) }
        page.search("No rotation connects these ports.") { search ->
            input.solve(search)?.let { turns ->
                val changes = turns.indices.filter { turns[it] > 0 }
                val stepForCell = IntArray(input.grid.size) { Int.MAX_VALUE }
                changes.forEachIndexed { index, cell -> stepForCell[cell] = index + 1 }

                Replay(
                    steps = changes.size,
                    initial = changes.size,
                    caption = { step ->
                        when (step) {
                            changes.size -> "Connected. Numbers show clockwise quarter-turns."
                            0 -> "Starting orientations."
                            else -> {
                                val cell = changes[step - 1]
                                "Rotate ${input.grid.name(cell)} clockwise ${turns[cell] * 90}°."
                            }
                        }
                    },
                    scene = { step -> pipes(input, turns) { cell -> stepForCell[cell] <= step } },
                )
            }
        }
    }

    page.reset()
}
