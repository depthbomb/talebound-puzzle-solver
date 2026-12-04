package com.caprinelogic.talebound.ui

import org.eclipse.swt.SWT
import org.eclipse.swt.SWTException
import org.eclipse.swt.graphics.*
import org.eclipse.swt.widgets.Label
import java.io.InputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.*

internal object DeveloperAvatar {
    private const val SIZE = 64

    internal fun openStream(url: String): InputStream = URI.create(url).toURL().openConnection().apply {
        connectTimeout = 5_000
        readTimeout = 5_000
    }.getInputStream()

    private fun thumbnail(stream: InputStream): ImageData = ImageData(stream).scaledTo(SIZE, SIZE)

    private fun loadThumbnail(url: String, source: (String) -> InputStream): ImageData {
        val temp = System.getenv("TEMP") ?: System.getProperty("java.io.tmpdir")
        val key = UUID.nameUUIDFromBytes(url.toByteArray())
        val cache = Path.of(temp, "$key.png")
        try {
            return Files.newInputStream(cache).use(::thumbnail)
        } catch (_: Exception) {
            // A missing or unreadable image can be replaced by a fresh download.
        }

        val image = source(url).use(::thumbnail)
        try {
            Files.createDirectories(cache.parent)
            val staging = Files.createTempFile(cache.parent, "avatar-", ".tmp")
            try {
                val loader = ImageLoader().apply { data = arrayOf(image) }
                Files.newOutputStream(staging).use { loader.save(it, SWT.IMAGE_PNG) }
                Files.move(staging, cache, ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(staging)
            }
        } catch (_: Exception) {
            // The downloaded image is still usable if the cache cannot be written.
        }

        return image
    }

    internal fun loadInto(label: Label, url: String, source: (String) -> InputStream) {
        val display = label.display
        val placeholder = checkNotNull(javaClass.getResourceAsStream("/icons/developer.png"))
        label.image = placeholder.use { Image(display, thumbnail(it)) }

        val download = Thread.startVirtualThread {
            val thumbnail = try {
                loadThumbnail(url, source)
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
