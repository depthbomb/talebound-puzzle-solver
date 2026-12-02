package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.GemMove
import com.caprinelogic.talebound.model.Gems
import com.caprinelogic.talebound.model.Grid
import com.caprinelogic.talebound.ui.board.Artwork
import com.caprinelogic.talebound.ui.board.Edit
import com.caprinelogic.talebound.ui.board.Scene
import com.caprinelogic.talebound.ui.board.WHITE
import com.caprinelogic.talebound.ui.controls.*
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
    var custom = false
    var customStart = Gems.example
    var customTarget = Gems.targets
    var layout = Gems.example
    var brush = 0

    fun target(): Int = if (custom) customTarget else Gems.targets

    page.startingScene = { gems(layout, target()) }

    tools.label("Layout")

    val editor = tools.line(1)

    val active = editor.label("Gem   ·   ${Gems.names[brush]}").apply { layoutData = fill() }

    val brushes = Gems.names.mapIndexed { index, name -> Brush(name, index, index + 1) }
    val picker = BrushPicker(editor, Artwork.GEM, brushes, 4, 0) {
        brush = it
        active.text = "Gem   ·   ${Gems.names[it]}"
    }

    page.onBrushKey = { key -> custom && picker.shortcut(key) }
    editor.showOptions(false)
    val selector = tools.choice(listOf("1 · Floating gems", "Custom")) {
        custom = it == 1
        editor.showOptions(custom)
        layout = if (custom) customStart else Gems.example
        page.reset()
    }

    selector.moveAbove(editor)

    tools.label("Try a move")

    fun move(move: GemMove) {
        layout = move.apply(layout)
        page.reset(move.title + ".")
    }

    val rows = tools.line(3)
    rows.label("Top row").layoutData = fill()
    rows.button("◀") { move(GemMove.TOP_LEFT) }.toolTipText = "Shift top row left"
    rows.button("▶") { move(GemMove.TOP_RIGHT) }.toolTipText = "Shift top row right"
    rows.label("Lower row").layoutData = fill()
    rows.button("◀") { move(GemMove.LOWER_LEFT) }.toolTipText = "Shift lower row left"
    rows.button("▶") { move(GemMove.LOWER_RIGHT) }.toolTipText = "Shift lower row right"

    tools.label("Swap column")
    val swaps = tools.line(4)
    for (column in 0..3) {
        swaps.button((column + 1).toString()) { move(GemMove.entries[4 + column]) }.layoutData = fill()
    }
    tools.button("Restore starting gems") {
        layout = if (custom) customStart else Gems.example
        page.reset()
    }
    page.hint("Match both rows to the targets. In Custom, pick a gem and click any cell to replace it.")

    page.onEdit = { cell, action ->
        if (custom && action == Edit.PLACE) {
            if (cell < 8) {
                layout = Gems.set(layout, cell, brush)
                customStart = layout
            } else {
                customTarget = Gems.set(customTarget, cell - 8, brush)
            }

            page.reset()
        }
    }

    page.onSolve = {
        val start = layout
        val goal = target()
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
