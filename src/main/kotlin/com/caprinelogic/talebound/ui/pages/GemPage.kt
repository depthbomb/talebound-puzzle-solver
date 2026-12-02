package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.GemBoard
import com.caprinelogic.talebound.model.GemMove
import com.caprinelogic.talebound.ui.board.*
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.accessibility.AccessibleAdapter
import org.eclipse.swt.accessibility.AccessibleEvent
import org.eclipse.swt.widgets.Button
import org.eclipse.swt.widgets.TabFolder

private class GemInput(val board: GemBoard) {
    var startingGems = board.example
    var layout = startingGems
    var target = board.targets
}

private fun gems(board: GemBoard, layout: Int, target: Int): Scene = Scene(
    board.gridWithTargets,
    rows = board.rowNames + "Target",
) { cell ->
    val fixed = cell >= board.grid.size
    square(if (fixed) 0xE4EEEB else WHITE)
    val type = if (fixed) GemBoard.gem(target, cell - board.grid.size) else GemBoard.gem(layout, cell)
    icon(Artwork.GEM, type, inset = size / 7)
}

internal fun gemPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Gems")
    val tools = page.tools
    val inputs = GemBoard.entries.map(::GemInput)
    var input = inputs.first()
    var brush = 0

    page.startingScene = { gems(input.board, input.layout, input.target) }

    fun moveButton(caption: String, move: GemMove): Button {
        return page.board.control.button(caption) {
            input.layout = input.board.apply(input.layout, move)
            page.reset(move.title + ".")
        }.apply {
            toolTipText = move.title
            accessible.addAccessibleListener(object : AccessibleAdapter() {
                override fun getName(event: AccessibleEvent) {
                    event.result = move.title
                }
            })
        }
    }

    fun updateMoveButtons() {
        val board = input.board
        page.board.moveButtons?.dispose()
        page.board.moveButtons = BoardMoveButtons(
            rowShifts = board.rowShifts.map { (right, left) -> moveButton("▶", right) to moveButton("◀", left) },
            columnMoves = board.columnShifts.map { moveButton("▲", it) },
        )
    }

    tools.label("Board size")
    tools.choice(inputs.map { "${it.board.grid.rows} × ${it.board.columns}" }) {
        input = inputs[it]
        updateMoveButtons()
        page.reset()
    }
    updateMoveButtons()

    val active = tools.label("Gem   ·   ${GemBoard.names[brush]}").apply { layoutData = fill() }

    val brushes = GemBoard.names.mapIndexed { index, name -> Brush(name, index, index + 1) }
    val picker = BrushPicker(tools, Artwork.GEM, brushes, 4, 0) {
        brush = it
        active.text = "Gem   ·   ${GemBoard.names[it]}"
    }
    page.onBrushKey = picker::shortcut

    tools.button("Restore starting gems") {
        input.layout = input.startingGems
        page.reset()
    }
    page.hint("Match every gem in a column to its target. Pick a gem and click any cell to replace it.")

    page.onEdit = { cell, action ->
        if (action == Edit.PLACE) {
            if (cell < input.board.grid.size) {
                input.layout = GemBoard.set(input.layout, cell, brush)
                input.startingGems = input.layout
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
                    scene = { step -> gems(board, frames[step], goal) },
                )
            }
        }
    }

    page.reset()
}
