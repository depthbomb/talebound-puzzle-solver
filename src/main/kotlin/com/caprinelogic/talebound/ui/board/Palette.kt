package com.caprinelogic.talebound.ui.board

import org.eclipse.swt.graphics.Color
import org.eclipse.swt.widgets.Composite

internal const val INK = 0x233C46
internal const val PAPER = 0xF5F7F5
internal const val LINE = 0xCFDAD8
internal const val TEAL = 0x157C75
internal const val WHITE = 0xFFFFFF
internal const val GOLD = 0xFADEA2

internal class Palette(parent: Composite) {
    private val display = parent.display
    internal val artwork = PuzzleArtwork.forDisplay(display)
    private val colors = mutableMapOf<Int, Color>()

    init {
        parent.addDisposeListener { colors.values.forEach(Color::dispose) }
    }

    internal operator fun get(rgb: Int): Color = colors.getOrPut(rgb) {
        Color(display, rgb ushr 16, rgb ushr 8 and 255, rgb and 255)
    }
}
