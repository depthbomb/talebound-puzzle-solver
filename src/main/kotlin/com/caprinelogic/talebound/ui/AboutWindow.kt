package com.caprinelogic.talebound.ui

import com.caprinelogic.talebound.ui.controls.label
import com.caprinelogic.talebound.ui.controls.line
import org.eclipse.swt.SWT
import org.eclipse.swt.graphics.Font
import org.eclipse.swt.layout.GridData
import org.eclipse.swt.layout.GridLayout
import org.eclipse.swt.widgets.*
import java.io.InputStream
import java.util.*

private const val DEVELOPER = "depthbomb"
private const val PROFILE_URL = "https://github.com/$DEVELOPER"
private const val SOURCE_URL = "$PROFILE_URL/talebound-puzzle-solver"

private object BuildInfo {
    private val properties = Properties().apply {
        BuildInfo::class.java.getResourceAsStream("/talebound-build.properties")?.use(::load)
    }

    val version: String? = properties.getProperty("version")
    val commit: String? = properties.getProperty("commit")?.takeIf { it.isNotBlank() }
}

private fun Composite.heading(caption: String, scale: Float = 1f) {
    Label(this, SWT.NONE).apply {
        text = caption
        val headingFont = Font(display, font.fontData.onEach {
            it.height *= scale
            it.style = it.style or SWT.BOLD
        })
        font = headingFont

        addDisposeListener { headingFont.dispose() }
    }
}

private fun Link.openLinksWith(openUrl: (String) -> Boolean) {
    addListener(SWT.Selection) { event ->
        if (!openUrl(event.text)) {
            MessageBox(shell, SWT.OK or SWT.ICON_INFORMATION).apply {
                text = "Open link"
                message = "Open this address in a browser:\n${event.text}"
            }.open()
        }
    }
}

private fun Composite.addBuildDetails(appName: String, openUrl: (String) -> Boolean) {
    val details = line(1)
    details.heading(appName, scale = 1.5f)
    Link(details, SWT.NONE).apply {
        text = buildString {
            append(BuildInfo.version?.let { "Version $it" } ?: "Development build")
            BuildInfo.commit?.let { sha ->
                append(" (<a href=\"$SOURCE_URL/commit/$sha\">${sha.take(7)}</a>)")
            }

            append("  •  <a href=\"$SOURCE_URL\">Source</a>")
        }

        openLinksWith(openUrl)
    }
}

private fun Composite.addDeveloperCredit(openUrl: (String) -> Boolean, avatarSource: () -> InputStream) {
    val avatar = Label(this, SWT.NONE).apply {
        layoutData = GridData(SWT.CENTER, SWT.CENTER, false, false)
    }

    DeveloperAvatar.loadInto(avatar, avatarSource)

    val details = line(1)
    (details.layout as GridLayout).verticalSpacing = 2
    details.heading(DEVELOPER)
    details.label("Developer")
    Link(details, SWT.NONE).apply {
        text = "<a href=\"$PROFILE_URL\">GitHub profile</a>"
        openLinksWith(openUrl)
    }
}

internal fun openAbout(
    parent: Shell,
    openUrl: (String) -> Boolean,
    avatarSource: () -> InputStream = DeveloperAvatar::openStream,
) {
    val dialog = Shell(parent, SWT.DIALOG_TRIM or SWT.PRIMARY_MODAL)
    dialog.text = "About"
    dialog.images = parent.images
    dialog.layout = GridLayout(2, false).apply {
        marginWidth = 18
        marginHeight = 18
        horizontalSpacing = 12
        verticalSpacing = 16
    }

    val appIcon = parent.images.first { it.bounds.width == 112 }

    Label(dialog, SWT.NONE).apply {
        image = appIcon
        layoutData = GridData(SWT.BEGINNING, SWT.TOP, false, false)
    }

    dialog.addBuildDetails(parent.text, openUrl)

    Label(dialog, SWT.SEPARATOR or SWT.HORIZONTAL).apply {
        layoutData = GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1)
    }

    dialog.addDeveloperCredit(openUrl, avatarSource)

    val preferred = dialog.computeSize(SWT.DEFAULT, SWT.DEFAULT)

    dialog.setSize(maxOf(400, preferred.x), preferred.y)

    val bounds = parent.bounds
    val area = parent.monitor.clientArea
    val width = dialog.size.x
    val height = dialog.size.y
    val x = bounds.x + (bounds.width - width) / 2
    val y = bounds.y + (bounds.height - height) / 2

    dialog.setLocation(
        x.coerceIn(area.x, maxOf(area.x, area.x + area.width - width)),
        y.coerceIn(area.y, maxOf(area.y, area.y + area.height - height)),
    )

    dialog.open()
}
