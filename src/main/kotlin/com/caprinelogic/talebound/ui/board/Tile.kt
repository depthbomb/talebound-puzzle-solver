package com.caprinelogic.talebound.ui.board

import org.eclipse.swt.graphics.GC

internal class Tile(
    private val gc: GC,
    private val palette: Palette,
    internal val x: Int,
    internal val y: Int,
    internal val size: Int,
) {
    internal val cx: Int = x + size / 2
    internal val cy: Int = y + size / 2

    internal fun square(fill: Int = WHITE) {
        gc.background = palette[fill]
        gc.fillRectangle(x, y, size, size)
        gc.foreground = palette[LINE]
        gc.lineWidth = 1
        gc.drawRectangle(x, y, size, size)
    }

    internal fun label(text: String, color: Int = INK) {
        val extent = gc.textExtent(text)
        if (extent.x <= size && extent.y <= size + 2) {
            gc.foreground = palette[color]
            gc.drawText(text, cx - extent.x / 2, cy - extent.y / 2, true)
        }
    }

    internal fun icon(kind: Artwork, index: Int, inset: Int = 0, opacity: Int = 255) {
        val previous = gc.alpha

        gc.alpha = opacity

        try {
            palette.artwork.draw(gc, kind, index, x + inset, y + inset, size - 2 * inset)
        } finally {
            gc.alpha = previous
        }
    }

    internal fun cornerLabel(text: String, background: Int, foreground: Int) {
        val extent = gc.textExtent(text)
        if (size < extent.y + 6 || extent.x + 4 > size) {
            disc(background, (size - 2).coerceAtLeast(1))
            label(text, foreground)
            return
        }

        val left = x + size - extent.x - 6

        gc.background = palette[background]
        gc.fillRoundRectangle(left, y + 2, extent.x + 4, extent.y, 4, 4)
        gc.foreground = palette[foreground]
        gc.drawText(text, left + 2, y + 2, true)
    }

    internal fun disc(fill: Int, diameter: Int) {
        gc.background = palette[fill]
        gc.foreground = palette[fill]
        gc.lineWidth = 1
        gc.fillOval(cx - diameter / 2, cy - diameter / 2, diameter, diameter)
        gc.drawOval(cx - diameter / 2, cy - diameter / 2, diameter, diameter)
    }

    internal fun stroke(x1: Int, y1: Int, x2: Int, y2: Int, color: Int, width: Int) {
        gc.foreground = palette[color]
        gc.lineWidth = width.coerceAtLeast(1)
        gc.drawLine(x1, y1, x2, y2)
        gc.lineWidth = 1
    }
}
