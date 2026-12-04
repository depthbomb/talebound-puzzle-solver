package com.caprinelogic.talebound.ui.board

import com.caprinelogic.talebound.model.GemBoard
import com.caprinelogic.talebound.model.GemMove
import org.eclipse.swt.SWT
import org.eclipse.swt.accessibility.AccessibleAdapter
import org.eclipse.swt.accessibility.AccessibleEvent
import org.eclipse.swt.graphics.Color
import org.eclipse.swt.graphics.Rectangle
import org.eclipse.swt.widgets.Button
import org.eclipse.swt.widgets.Composite

internal class BoardMoveButtons(
    parent: Composite,
    private val board: GemBoard,
    private val highlightColor: Color,
    advanceReplay: () -> Unit,
) {
    private val buttons = board.moves.associateWith { move ->
        Button(parent, SWT.PUSH).apply {
            text = when (move) {
                is GemMove.RowShift -> if (move.right) "▶" else "◀"
                is GemMove.ColumnShift -> "▲"
            }
            toolTipText = move.title
            isEnabled = false
            accessible.addAccessibleListener(object : AccessibleAdapter() {
                override fun getName(event: AccessibleEvent) {
                    event.result = move.title
                }
            })
            addListener(SWT.Selection) {
                if (isEnabled) {
                    advanceReplay()
                }
            }
        }
    }
    private val gap = 6
    private val shiftSize = buttons.getValue(board.rowShifts.first().first).computeSize(SWT.DEFAULT, SWT.DEFAULT)
    private val columnSize = buttons.getValue(board.columnShifts.first()).computeSize(SWT.DEFAULT, SWT.DEFAULT)
    internal val sideMargin: Int = shiftSize.x + gap
    internal val bottomMargin: Int = columnSize.y + gap

    internal fun highlight(next: GemMove?) {
        for ((move, button) in buttons) {
            button.isEnabled = move == next
            button.background = if (move == next) highlightColor else null
        }
    }

    internal fun layout(grid: Rectangle, columns: Int) {
        val cell = grid.width / columns
        val shiftHeight = minOf(shiftSize.y, cell)
        board.rowShifts.forEachIndexed { row, (shiftRight, shiftLeft) ->
            val y = grid.y + row * cell + (cell - shiftHeight) / 2
            buttons.getValue(shiftRight).setBounds(grid.x - sideMargin, y, shiftSize.x, shiftHeight)
            buttons.getValue(shiftLeft).setBounds(grid.x + grid.width + gap, y, shiftSize.x, shiftHeight)
        }

        val columnWidth = minOf(columnSize.x, cell)
        board.columnShifts.forEachIndexed { column, move ->
            val x = grid.x + column * cell + (cell - columnWidth) / 2
            buttons.getValue(move).setBounds(x, grid.y + grid.height + gap, columnWidth, columnSize.y)
        }
    }

    internal fun dispose() {
        buttons.values.forEach(Button::dispose)
    }
}
