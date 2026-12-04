package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.GemBoard
import com.caprinelogic.talebound.model.GemMove
import com.caprinelogic.talebound.ui.board.*
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.widgets.TabFolder

private class GemInput(val board: GemBoard) {
    var layout = board.example
    var target = board.targets
}

private fun gems(board: GemBoard, layout: Int, target: Int, nextMove: GemMove? = null): Scene = Scene(
    board.gridWithTargets,
    rows = board.rowNames + "Target",
    nextMove = nextMove,
) { cell ->
    val targetRow = cell >= board.grid.size
    square(if (targetRow) 0xE4EEEB else WHITE)
    val type = if (targetRow) GemBoard.gem(target, cell - board.grid.size) else GemBoard.gem(layout, cell)
    icon(Artwork.GEM, type, inset = size / 7)
}

internal fun gemPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Rubies Cube")
    val tools = page.tools
    val inputs = GemBoard.entries.map(::GemInput)
    var input = inputs.first()
    var brush = 0

    page.startingScene = { gems(input.board, input.layout, input.target) }

    tools.label("Board size")
    tools.choice(inputs.map { "${it.board.grid.rows} × ${it.board.columns}" }) {
        input = inputs[it]
        page.board.setGemBoard(input.board)
        page.reset()
    }
    page.board.setGemBoard(input.board)

    val active = tools.label("Gem   ·   ${GemBoard.names[brush]}").apply { layoutData = fill() }

    val brushes = GemBoard.names.mapIndexed { index, name -> Brush(name, index, index + 1) }
    val picker = BrushPicker(tools, Artwork.GEM, brushes, 4, 0) {
        brush = it
        active.text = "Gem   ·   ${GemBoard.names[it]}"
    }
    page.onBrushKey = picker::shortcut

    tools.button("Restore default targets") {
        input.target = input.board.targets
        page.reset()
    }
    page.hint("Pick a gem, then click the board to set a starting gem or the Target row to set a column’s goal. During replay, click the gold arrow to make the next shift.")

    page.onEdit = { cell, action ->
        if (action == Edit.PLACE) {
            if (cell < input.board.grid.size) {
                input.layout = GemBoard.set(input.layout, cell, brush)
            } else {
                input.target = GemBoard.set(input.target, cell - input.board.grid.size, brush)
            }

            page.reset()
        }
    }

    page.onSolve = {
        val board = input.board
        val start = input.layout
        val goal = input.target
        page.search("The gem counts do not match the targets.") { search ->
            board.solve(start, goal, search)?.let { moves ->
                val frames = moves.runningFold(start, board::apply)
                Replay(
                    steps = moves.size,
                    initial = 0,
                    caption = { step ->
                        if (step == moves.size) {
                            "All columns match."
                        } else {
                            "Next move: ${moves[step].title.lowercase()}."
                        }
                    },
                    scene = { step -> gems(board, frames[step], goal, moves.getOrNull(step)) },
                )
            }
        }
    }

    page.reset()
}
