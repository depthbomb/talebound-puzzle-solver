package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.GemMove
import com.caprinelogic.talebound.model.Gems
import com.caprinelogic.talebound.model.Grid
import com.caprinelogic.talebound.ui.board.Artwork
import com.caprinelogic.talebound.ui.board.BoardMoveButtons
import com.caprinelogic.talebound.ui.board.Edit
import com.caprinelogic.talebound.ui.board.Scene
import com.caprinelogic.talebound.ui.board.WHITE
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.accessibility.AccessibleAdapter
import org.eclipse.swt.accessibility.AccessibleEvent
import org.eclipse.swt.widgets.Button
import org.eclipse.swt.widgets.TabFolder

private fun gems(layout: Int, target: Int): Scene = Scene(Grid(3, 4), rows = listOf("Top", "Lower", "Target")) { cell ->
    val fixed = cell >= 8
    square(if (fixed) 0xE4EEEB else WHITE)
    val type = if (fixed) Gems.gem(target, cell - 8) else Gems.gem(layout, cell)
    icon(Artwork.GEM, type, inset = size / 7)
}

internal fun gemPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Gems")
    val tools = page.tools
    var startingGems = Gems.example
    var layout = startingGems
    var target = Gems.targets
    var brush = 0

    page.startingScene = { gems(layout, target) }

    val active = tools.label("Gem   ·   ${Gems.names[brush]}").apply { layoutData = fill() }

    val brushes = Gems.names.mapIndexed { index, name -> Brush(name, index, index + 1) }
    val picker = BrushPicker(tools, Artwork.GEM, brushes, 4, 0) {
        brush = it
        active.text = "Gem   ·   ${Gems.names[it]}"
    }

    page.onBrushKey = picker::shortcut

    fun moveButton(caption: String, move: GemMove): Button {
        return page.board.control.button(caption) {
            layout = move.apply(layout)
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

    page.board.moveButtons = BoardMoveButtons(
        rowShifts = listOf(
            moveButton("▶", GemMove.TOP_RIGHT) to moveButton("◀", GemMove.TOP_LEFT),
            moveButton("▶", GemMove.LOWER_RIGHT) to moveButton("◀", GemMove.LOWER_LEFT),
        ),
        columnSwaps = listOf(GemMove.SWAP_1, GemMove.SWAP_2, GemMove.SWAP_3, GemMove.SWAP_4).map { move ->
            moveButton("Swap", move)
        },
    )

    tools.button("Restore starting gems") {
        layout = startingGems
        page.reset()
    }
    page.hint("Match both rows to the targets. Pick a gem and click any cell to replace it.")

    page.onEdit = { cell, action ->
        if (action == Edit.PLACE) {
            if (cell < 8) {
                layout = Gems.set(layout, cell, brush)
                startingGems = layout
            } else {
                target = Gems.set(target, cell - 8, brush)
            }

            page.reset()
        }
    }

    page.onSolve = {
        val start = layout
        val goal = target
        page.search("The gem counts do not match the targets.") { search ->
            Gems.solve(start, goal, search)?.let { moves ->
                val frames = moves.runningFold(start) { state, move -> move.apply(state) }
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
                    scene = { step -> gems(frames[step], goal) },
                )
            }
        }
    }

    page.reset()
}
