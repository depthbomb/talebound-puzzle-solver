package com.caprinelogic.talebound.ui

import org.eclipse.swt.SWT
import org.eclipse.swt.SWTException
import org.eclipse.swt.graphics.Image
import org.eclipse.swt.graphics.ImageData
import org.eclipse.swt.widgets.Label
import java.io.InputStream
import java.net.URI
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal object DeveloperAvatar {
    private const val SIZE = 64
    private const val URL = "https://avatars.githubusercontent.com/u/6052766"

    @OptIn(ExperimentalUuidApi::class)
    internal fun openStream(): InputStream {
        val cacheBuster = Uuid.generateV7().toHexDashString()
        val url = URI.create("$URL?s=$SIZE&v=$cacheBuster").toURL()
        return url.openConnection().apply {
            connectTimeout = 5_000
            readTimeout = 5_000
        }.getInputStream()
    }

    internal fun loadInto(label: Label, source: () -> InputStream) {
        val display = label.display
        val placeholder = checkNotNull(javaClass.getResourceAsStream("/icons/developer.png"))
        label.image = placeholder.use { Image(display, ImageData(it).scaledTo(SIZE, SIZE)) }

        val download = Thread.startVirtualThread {
            val thumbnail = try {
                source().use { ImageData(it).scaledTo(SIZE, SIZE) }
            } catch (_: Exception) {
                // Keep the bundled avatar if the download or image decoding fails.
                return@startVirtualThread
            }

            try {
                display.asyncExec {
                    if (!label.isDisposed) {
                        val previous = label.image
                        label.image = Image(display, thumbnail)
                        previous.dispose()
                    }
                }
            } catch (error: SWTException) {
                if (error.code != SWT.ERROR_DEVICE_DISPOSED) {
                    throw error
                }
            }
        }

        label.addDisposeListener {
            download.interrupt()
            label.image.dispose()
        }
    }
}
