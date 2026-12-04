package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.Piece
import com.caprinelogic.talebound.model.Placement
import com.caprinelogic.talebound.model.TetrisBoard
import com.caprinelogic.talebound.model.bit
import com.caprinelogic.talebound.ui.board.INK
import com.caprinelogic.talebound.ui.board.Palette
import com.caprinelogic.talebound.ui.board.Scene
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.SWT
import org.eclipse.swt.layout.GridData
import org.eclipse.swt.widgets.Canvas
import org.eclipse.swt.widgets.TabFolder

private val pieceColors = intArrayOf(0xA6DACA, 0xF2C8A4, 0xB8CDEE, 0xD6BAE6, 0xECD19B, 0xEDB6BB, 0xB6DDE5)

private fun tiling(board: TetrisBoard, path: List<Placement>, shown: Int): Scene = Scene(board.grid) { cell ->
    if (board.mask and bit(cell) != 0L) {
        val id = (0 until shown).firstOrNull { path[it].mask and bit(cell) != 0L }
        if (id == null) {
            square()
        } else {
            val piece = path[id]

            square(pieceColors[piece.piece.ordinal])

            val width = maxOf(2, size / 22)

            if (cell < 8 || piece.mask and bit(cell - 8) == 0L) {
                stroke(x, y, x + size, y, INK, width)
            }
            if (cell >= 56 || piece.mask and bit(cell + 8) == 0L) {
                stroke(x, y + size, x + size, y + size, INK, width)
            }
            if (cell % 8 == 0 || piece.mask and bit(cell - 1) == 0L) {
                stroke(x, y, x, y + size, INK, width)
            }
            if (cell % 8 == 7 || piece.mask and bit(cell + 1) == 0L) {
                stroke(x + size, y, x + size, y + size, INK, width)
            }

            label("${piece.piece.name}${id + 1}")
        }
    }
}

internal fun tetrisPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Blood Crate")
    var board = TetrisBoard.RECTANGLE
    val counts = intArrayOf(2, 1, 1, 1, 1, 2, 0)
    val tools = page.tools

    page.startingScene = { tiling(board, emptyList(), 0) }

    fun refresh() {
        page.reset("${counts.sum()} of ${board.count} pieces selected.")
    }

    tools.label("Board shape")
    tools.choice(TetrisBoard.entries.map { it.title }) {
        board = TetrisBoard.entries[it]
        refresh()
    }

    tools.label("Piece inventory")

    val names = listOf("T", "O · Square", "L", "J · Mirrored L", "S", "Z · Mirrored S", "I · Line")
    val inventory = tools.line(3)
    val palette = Palette(inventory)
    val quantities = names.mapIndexed { index, name ->
        val icon = Canvas(inventory, SWT.DOUBLE_BUFFERED)
        icon.layoutData = GridData(42, 29)
        icon.addPaintListener { event ->
            val shape = Piece.entries[index].bitmap
            event.gc.background = palette[pieceColors[index]]
            event.gc.foreground = palette[INK]
            for (cell in 0..15) {
                if (shape and (1 shl cell) != 0) {
                    val x = 6 + cell % 4 * 7
                    val y = cell / 4 * 7
                    event.gc.fillRectangle(x, y, 7, 7)
                    event.gc.drawRectangle(x, y, 7, 7)
                }
            }
        }

        inventory.label(name).layoutData = fill()
        inventory.number(counts[index], 0, 12) {
            counts[index] = it
            refresh()
        }
    }
    tools.button("Clear inventory") {
        quantities.forEach { it.selection = 0 }
    }

    page.searchLimit()

    page.onSolve = {
        val shape = board
        val input = counts.copyOf()
        page.search("These pieces cannot fill the board.") { search ->
            shape.solve(input, search)?.let { path ->
                Replay(
                    steps = path.size,
                    initial = path.size,
                    caption = { step ->
                        when (step) {
                            0 -> "Starting board."
                            path.size -> "Complete tiling."
                            else -> "Place ${path[step - 1].piece.name}$step."
                        }
                    },
                    scene = { step -> tiling(shape, path, step) },
                )
            }
        }
    }

    refresh()
}
