package com.caprinelogic.talebound

import com.caprinelogic.talebound.ui.openAbout
import com.caprinelogic.talebound.ui.pages.*
import org.eclipse.swt.SWT
import org.eclipse.swt.graphics.Image
import org.eclipse.swt.graphics.ImageLoader
import org.eclipse.swt.layout.FillLayout
import org.eclipse.swt.layout.GridData
import org.eclipse.swt.layout.GridLayout
import org.eclipse.swt.program.Program
import org.eclipse.swt.widgets.*

private const val APP_NAME = "Talebound Puzzle Solver"

@JvmOverloads
internal fun window(display: Display, openUrl: (String) -> Boolean = Program::launch): Shell = Shell(display).apply {
    text = APP_NAME

    val icon = checkNotNull(PuzzlePage::class.java.getResourceAsStream("/icons/app/icon.ico"))
    val frames = icon.use { ImageLoader().load(it) }
    val windowIcons = frames.map { Image(display, it) }.toTypedArray()

    images = windowIcons

    addDisposeListener { windowIcons.forEach(Image::dispose) }

    layout = FillLayout()

    val content = Composite(this, SWT.NONE)
    content.layout = GridLayout().apply {
        marginWidth = 0
        marginHeight = 0
        verticalSpacing = 0
    }

    val folder = TabFolder(content, SWT.TOP)
    folder.layoutData = GridData(SWT.FILL, SWT.FILL, true, true)

    tetrisPage(folder)
    mirrorPage(folder)
    flowerPage(folder)
    mushroomPage(folder)
    pipePage(folder)
    gemPage(folder)

    val footer = Composite(content, SWT.NONE)
    footer.layoutData = GridData(SWT.FILL, SWT.CENTER, true, false)
    footer.layout = GridLayout().apply {
        marginWidth = 9
        marginHeight = 3
    }
    Link(footer, SWT.NONE).apply {
        text = "<a>About</a>"
        layoutData = GridData(SWT.END, SWT.CENTER, true, false)
        addListener(SWT.Selection) { openAbout(shell, openUrl) }
    }

    val area = display.primaryMonitor.clientArea

    setMinimumSize(minOf(740, area.width), minOf(510, area.height))
    setSize(minOf(1040, area.width), minOf(740, area.height))
    setLocation(area.x + (area.width - size.x) / 2, area.y + (area.height - size.y) / 2)
}

fun main() {
    Display.setAppName(APP_NAME)

    val display = Display()
    try {
        val shell = window(display)
        shell.open()
        while (!shell.isDisposed) {
            if (!display.readAndDispatch()) {
                display.sleep()
            }
        }
    } finally {
        display.dispose()
    }
}
