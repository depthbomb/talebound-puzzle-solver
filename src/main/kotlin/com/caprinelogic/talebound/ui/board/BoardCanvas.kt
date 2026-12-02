package com.caprinelogic.talebound.ui.board

import org.eclipse.swt.SWT
import org.eclipse.swt.accessibility.AccessibleAdapter
import org.eclipse.swt.accessibility.AccessibleEvent
import org.eclipse.swt.graphics.GC
import org.eclipse.swt.graphics.Rectangle
import org.eclipse.swt.widgets.Canvas
import org.eclipse.swt.widgets.Composite

internal class BoardCanvas(parent: Composite) {
    internal val control = Canvas(parent, SWT.DOUBLE_BUFFERED or SWT.BORDER)
    private val palette = Palette(control)
    internal var editable: Boolean = true
    internal var edit: (Int, Edit) -> Unit = { _, _ -> }
    internal var brushKey: (Int) -> Boolean = { false }
    internal var replayKey: (Int) -> Boolean = { false }
    internal var scene: Scene? = null
        set(value) {
            field = value
            selected = selected.coerceIn(0, (value?.grid?.size ?: 1) - 1)
            control.redraw()
        }

    private var selected = 0

    init {
        control.background = palette[PAPER]
        control.addPaintListener { paint(it.gc) }
        control.addListener(SWT.FocusIn) { control.redraw() }
        control.addListener(SWT.FocusOut) { control.redraw() }
        control.addListener(SWT.MouseDown) { event ->
            val board = scene ?: return@addListener
            val bounds = geometry(board)
            if (bounds.contains(event.x, event.y)) {
                control.setFocus()
                if (!editable) {
                    return@addListener
                }

                val side = bounds.width / board.grid.columns
                selected = (event.y - bounds.y) / side * board.grid.columns + (event.x - bounds.x) / side
                when (event.button) {
                    1 -> edit(selected, Edit.PLACE)
                    3 -> edit(selected, Edit.RIGHT_CLICK)
                }
                control.redraw()
            }
        }
        control.addListener(SWT.KeyDown) { event ->
            val grid = scene?.grid ?: return@addListener
            if (replayKey(event.keyCode)) {
                event.doit = false
                return@addListener
            }

            if (!editable) {
                return@addListener
            }

            val digit = event.character.digitToIntOrNull()
            if (digit != null && brushKey(digit)) {
                event.doit = false
                return@addListener
            }

            val col = selected % grid.columns
            when (event.keyCode) {
                SWT.ARROW_UP -> selected = (selected - grid.columns).takeIf { it >= 0 } ?: selected
                SWT.ARROW_DOWN -> selected = (selected + grid.columns).takeIf { it < grid.size } ?: selected
                SWT.ARROW_LEFT -> selected -= if (col > 0) 1 else 0
                SWT.ARROW_RIGHT -> selected += if (col + 1 < grid.columns) 1 else 0
                SWT.SPACE.code, SWT.CR.code -> edit(selected, Edit.PLACE)
                SWT.DEL.code -> edit(selected, Edit.ERASE)
                'r'.code -> edit(selected, Edit.ROTATE)
                else -> return@addListener
            }
            event.doit = false
            control.redraw()
        }
        control.accessible.addAccessibleListener(object : AccessibleAdapter() {
            override fun getName(event: AccessibleEvent) {
                event.result = "Puzzle board, ${scene?.grid?.name(selected).orEmpty()}"
            }
        })
    }

    private fun geometry(board: Scene): Rectangle {
        val area = control.clientArea
        val leftMargin = if (board.rows.isEmpty()) 40 else 68
        val vertical = if (board.ports) 90 else 50
        val side = minOf(
            78,
            (area.width - leftMargin - 20) / board.grid.columns,
            (area.height - vertical) / board.grid.rows
        ).coerceAtLeast(1)
        val width = side * board.grid.columns
        val height = side * board.grid.rows

        return Rectangle((area.width - width + leftMargin - 20) / 2, (area.height - height) / 2 + 6, width, height)
    }

    private fun paint(gc: GC) {
        val board = scene ?: return
        val grid = board.grid
        val bounds = geometry(board)
        val side = bounds.width / grid.columns

        gc.antialias = SWT.ON
        gc.foreground = palette[INK]

        for (column in 0 until grid.columns) {
            val number = (column + 1).toString()
            val extent = gc.textExtent(number)
            if (extent.x < side) {
                gc.drawText(number, bounds.x + column * side + (side - extent.x) / 2, bounds.y - extent.y - 5, true)
            }
        }

        for (row in 0 until grid.rows) {
            val text = board.rows.getOrNull(row) ?: (row + 1).toString()
            val extent = gc.textExtent(text)
            if (extent.y < side + 2) {
                gc.drawText(text, bounds.x - extent.x - 9, bounds.y + row * side + (side - extent.y) / 2, true)
            }
        }

        for (cell in grid.cells) {
            val x = bounds.x + cell % grid.columns * side
            val y = bounds.y + cell / grid.columns * side
            board.draw(Tile(gc, palette, x, y, side), cell)
        }

        if (board.ports) {
            val x = bounds.x + bounds.width / 2

            gc.foreground = palette[TEAL]

            for ((name, y) in listOf("IN" to bounds.y - 40, "OUT" to bounds.y + bounds.height + 5)) {
                gc.drawText(name, x - gc.textExtent(name).x / 2, y, true)
            }
        }

        if (control.isFocusControl && side > 3) {
            gc.foreground = palette[INK]
            if (editable) {
                gc.drawFocus(
                    bounds.x + selected % grid.columns * side + 2,
                    bounds.y + selected / grid.columns * side + 2,
                    side - 3,
                    side - 3
                )
            } else {
                gc.drawFocus(bounds.x, bounds.y, bounds.width, bounds.height)
            }
        }
    }
}
