package com.caprinelogic.talebound.ui

import com.caprinelogic.talebound.ui.controls.label
import com.caprinelogic.talebound.ui.controls.line
import kotlinx.collections.immutable.persistentMapOf
import org.eclipse.swt.SWT
import org.eclipse.swt.graphics.Font
import org.eclipse.swt.layout.GridData
import org.eclipse.swt.layout.GridLayout
import org.eclipse.swt.widgets.*
import java.io.InputStream
import java.util.*

private data class DeveloperCredit(val avatarUrl: String, val role: String)

private val developers = persistentMapOf(
    "depthbomb" to DeveloperCredit(
        avatarUrl = "https://avatars.githubusercontent.com/u/6052766?s=64",
        role = "Developer"
    ),
)
private const val SOURCE_URL = "https://github.com/depthbomb/talebound-puzzle-solver"

private object BuildInfo {
    private val properties = Properties().apply {
        BuildInfo::class.java.getResourceAsStream("/talebound-build.properties")?.use(::load)
    }

    val version: String? = properties.getProperty("version")
    val commit: String? = properties.getProperty("commit")?.takeIf { it.isNotBlank() }
    val buildDate: String? = properties.getProperty("buildDate")
    val jdk: String? = properties.getProperty("jdk")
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
    BuildInfo.buildDate?.let { details.label("Built on $it") }
    BuildInfo.jdk?.let { details.label("Running on $it") }
}

private fun Composite.addDeveloperCredit(
    username: String,
    credit: DeveloperCredit,
    openUrl: (String) -> Boolean,
    avatarSource: (String) -> InputStream,
) {
    val row = line(2).apply {
        (layoutData as GridData).horizontalSpan = 2
        (layout as GridLayout).horizontalSpacing = 6
    }
    val avatar = Label(row, SWT.NONE)
    DeveloperAvatar.loadInto(avatar, credit.avatarUrl, avatarSource)

    val details = row.line(1)
    (details.layout as GridLayout).verticalSpacing = 1
    details.heading(username, scale = 1.25f)
    details.label(credit.role)
    Link(details, SWT.NONE).apply {
        text = "<a href=\"https://github.com/$username\">GitHub</a>"
        openLinksWith(openUrl)
    }
}

internal fun openAbout(
    parent: Shell,
    openUrl: (String) -> Boolean,
    avatarSource: (String) -> InputStream = DeveloperAvatar::openStream,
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

    for ([username, credit] in developers) {
        dialog.addDeveloperCredit(username, credit, openUrl, avatarSource)
    }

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
