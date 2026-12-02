package com.caprinelogic.talebound.ui.board

import org.eclipse.swt.SWT
import org.eclipse.swt.graphics.Rectangle
import org.eclipse.swt.widgets.Button

internal class BoardMoveButtons(
    private val rowShifts: List<Pair<Button, Button>>,
    private val columnSwaps: List<Button>,
) {
    private val gap = 6
    private val shiftSize = rowShifts.first().first.computeSize(SWT.DEFAULT, SWT.DEFAULT)
    private val swapSize = columnSwaps.first().computeSize(SWT.DEFAULT, SWT.DEFAULT)
    internal val sideMargin: Int = shiftSize.x + gap
    internal val bottomMargin: Int = swapSize.y + gap

    internal fun layout(grid: Rectangle, cell: Int) {
        val shiftHeight = minOf(shiftSize.y, cell)
        rowShifts.forEachIndexed { row, (left, right) ->
            val y = grid.y + row * cell + (cell - shiftHeight) / 2
            left.setBounds(grid.x - sideMargin, y, shiftSize.x, shiftHeight)
            right.setBounds(grid.x + grid.width + gap, y, shiftSize.x, shiftHeight)
        }

        val swapWidth = minOf(swapSize.x, cell)
        columnSwaps.forEachIndexed { column, button ->
            val x = grid.x + column * cell + (cell - swapWidth) / 2
            button.setBounds(x, grid.y + grid.height + gap, swapWidth, swapSize.y)
        }
    }
}
