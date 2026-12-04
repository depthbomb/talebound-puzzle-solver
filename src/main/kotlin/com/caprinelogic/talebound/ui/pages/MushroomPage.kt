package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.MushroomBoard
import com.caprinelogic.talebound.model.bit
import com.caprinelogic.talebound.ui.board.*
import com.caprinelogic.talebound.ui.controls.button
import com.caprinelogic.talebound.ui.controls.choice
import com.caprinelogic.talebound.ui.controls.label
import com.caprinelogic.talebound.ui.controls.line
import org.eclipse.swt.widgets.TabFolder

private fun mushrooms(board: MushroomBoard, state: Long, moves: List<Int> = emptyList(), step: Int = 0): Scene {
    val nextCell = moves.getOrNull(step)
    return Scene(board.grid, nextCell = nextCell) { cell ->
        if (board.active and bit(cell) != 0L) {
            val next = nextCell == cell
            square(if (next) GOLD else WHITE)
            icon(Artwork.MUSHROOM, if (state and bit(cell) != 0L) 1 else 0, inset = size / 10)
            val index = moves.indexOf(cell)
            if (index >= step) {
                cornerLabel((index + 1).toString(), if (next) 0xFFEDC2 else 0xE2EBE5, INK)
            }
        }
    }
}

internal fun mushroomPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Vines Out")
    val tools = page.tools
    var board = MushroomBoard.STANDARD
    val states = LongArray(MushroomBoard.entries.size).apply { this[0] = MushroomBoard.example }

    page.startingScene = { mushrooms(board, states[board.ordinal]) }

    tools.label("Board layout")
    val layouts = tools.choice(MushroomBoard.entries.map { it.title }) {
        board = MushroomBoard.entries[it]
        page.reset()
    }

    val actions = tools.line(2)
    actions.button("All on") {
        states[board.ordinal] = board.active
        page.reset()
    }
    actions.button("All off") {
        states[board.ordinal] = 0L
        page.reset()
    }
    tools.button("Load example") {
        board = MushroomBoard.STANDARD
        layouts.select(MushroomBoard.STANDARD.ordinal)
        states[MushroomBoard.STANDARD.ordinal] = MushroomBoard.example
        page.reset()
    }
    page.hint("Click to toggle thorns. Right-click to clear them. During replay, the numbers show the press order. Click the gold mushroom to advance.")

    page.onEdit = { cell, action ->
        if (board.active and bit(cell) != 0L && action != Edit.ROTATE) {
            states[board.ordinal] = when (action) {
                Edit.PLACE -> states[board.ordinal] xor bit(cell)
                else -> states[board.ordinal] and bit(cell).inv()
            }

            page.reset()
        }
    }

    page.onSolve = {
        val shape = board
        val start = states[board.ordinal]
        page.search("This mushroom pattern cannot be cleared.") {
            shape.solve(start)?.let { moves ->
                val frames = moves.runningFold(start) { state, move -> state xor shape.clicks[move] }
                Replay(
                    steps = moves.size,
                    initial = 0,
                    caption = { step ->
                        if (step == moves.size) {
                            "All mushrooms are off."
                        } else {
                            "Press ${shape.grid.name(moves[step])} next."
                        }
                    },
                    scene = { step -> mushrooms(shape, frames[step], moves, step) },
                )
            }
        }
    }

    page.reset()
}
