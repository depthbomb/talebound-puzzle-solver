package com.caprinelogic.talebound.ui.controls

import com.caprinelogic.talebound.ui.board.Artwork
import com.caprinelogic.talebound.ui.board.PuzzleArtwork
import org.eclipse.swt.SWT
import org.eclipse.swt.accessibility.AccessibleAdapter
import org.eclipse.swt.accessibility.AccessibleEvent
import org.eclipse.swt.widgets.Button
import org.eclipse.swt.widgets.Composite

internal data class Brush(internal val name: String, internal val icon: Int?, internal val key: Int)

internal class BrushPicker(
    parent: Composite,
    kind: Artwork,
    private val brushes: List<Brush>,
    columns: Int,
    initial: Int,
    private val changed: (Int) -> Unit
) {
    private val buttons: List<Button>

    init {
        val row = parent.line(columns)
        val art = PuzzleArtwork.forDisplay(row.display)
        buttons = brushes.mapIndexed { i, brush ->
            Button(row, SWT.TOGGLE).apply {
                if (brush.icon == null) {
                    text = brush.name
                } else {
                    image = art.button(kind, brush.icon)
                }

                toolTipText = "${brush.name} (${brush.key})"
                accessible.addAccessibleListener(object : AccessibleAdapter() {
                    override fun getName(event: AccessibleEvent) {
                        event.result = brush.name
                    }
                })
                layoutData = fill().apply { heightHint = 34 }
                selection = i == initial

                addListener(SWT.Selection) { select(i) }
            }
        }
    }

    private fun select(index: Int) {
        buttons.forEachIndexed { i, button -> button.selection = i == index }
        changed(index)
    }

    internal fun shortcut(key: Int): Boolean {
        val index = brushes.indexOfFirst { it.key == key }
        if (index < 0) {
            return false
        }

        select(index)

        return true
    }
}
