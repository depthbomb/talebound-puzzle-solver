package com.caprinelogic.talebound.ui.controls

import org.eclipse.swt.SWT
import org.eclipse.swt.custom.ScrolledComposite
import org.eclipse.swt.layout.GridData
import org.eclipse.swt.layout.GridLayout
import org.eclipse.swt.widgets.*

internal fun fill(vertical: Boolean = false): GridData =
    GridData(SWT.FILL, if (vertical) SWT.FILL else SWT.CENTER, true, vertical)

internal fun Composite.line(columns: Int): Composite = Composite(this, SWT.NONE).also {
    it.layoutData = fill()
    it.layout = GridLayout(columns, false).apply {
        marginWidth = 0
        marginHeight = 0
    }
}

internal fun Composite.label(caption: String): Label = Label(this, SWT.NONE).apply { text = caption }

internal fun Composite.setInputsEnabled(enabled: Boolean) {
    for (child in children) {
        when (child) {
            is Button, is Combo, is Spinner -> child.isEnabled = enabled
            is Composite -> child.setInputsEnabled(enabled)
        }
    }
}

internal fun Composite.showOptions(show: Boolean) {
    (layoutData as GridData).exclude = !show
    isVisible = show
    parent.layout(true, true)
    (parent.parent as? ScrolledComposite)?.updateContentHeight(parent)
}

internal fun ScrolledComposite.updateContentHeight(content: Composite) {
    val width = clientArea.width.coerceAtLeast(150)
    setMinSize(0, content.computeSize(width, SWT.DEFAULT).y)
}

internal fun Composite.button(caption: String, onClick: () -> Unit): Button = Button(this, SWT.PUSH).apply {
    text = caption
    addListener(SWT.Selection) { onClick() }
}

internal fun Composite.choice(items: List<String>, index: Int = 0, changed: (Int) -> Unit): Combo =
    Combo(this, SWT.DROP_DOWN or SWT.READ_ONLY).apply {
        setItems(*items.toTypedArray())
        select(index)
        layoutData = fill()
        addListener(SWT.Selection) { changed(selectionIndex) }
    }

internal fun Composite.number(initial: Int, min: Int, max: Int, changed: (Int) -> Unit): Spinner =
    Spinner(this, SWT.BORDER).apply {
        setValues(initial, min, max, 0, 1, 5)
        addModifyListener { changed(selection) }
    }
