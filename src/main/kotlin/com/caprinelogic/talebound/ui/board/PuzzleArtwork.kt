package com.caprinelogic.talebound.ui.board

import org.eclipse.swt.SWT
import org.eclipse.swt.graphics.GC
import org.eclipse.swt.graphics.Image
import org.eclipse.swt.graphics.ImageData
import org.eclipse.swt.graphics.ImageDataProvider
import org.eclipse.swt.graphics.PaletteData
import org.eclipse.swt.widgets.Display

internal enum class Artwork(private val fileName: String, internal val columns: Int) {
    PIPE("pipes", 4), FLOWER("flowers", 7), MUSHROOM("mushrooms", 2), GEM("gems", 4);

    internal fun load(): ImageData {
        val stream = checkNotNull(javaClass.getResourceAsStream("/icons/$fileName.png"))
        return stream.use { ImageData(it) }
    }
}

// Each sheet uses square cells. Pipe indices use the solver's N/E/S/W opening mask.
internal class PuzzleArtwork private constructor(private val display: Display) {
    private val originals = mutableMapOf<Artwork, ImageData>()
    private val sheets = mutableMapOf<Artwork, Image>()
    private val buttons = mutableMapOf<Pair<Artwork, Int>, Image>()

    init {
        display.disposeExec {
            buttons.values.forEach(Image::dispose)
            sheets.values.forEach(Image::dispose)
        }
    }

    internal fun draw(gc: GC, kind: Artwork, index: Int, x: Int, y: Int, extent: Int) {
        val sheet = sheets.getOrPut(kind) { Image(display, original(kind)) }
        val side = sheet.bounds.width / kind.columns
        val sourceX = index % kind.columns * side
        val sourceY = index / kind.columns * side

        gc.interpolation = SWT.HIGH
        gc.drawImage(sheet, sourceX, sourceY, side, side, x, y, extent, extent)
    }

    internal fun button(kind: Artwork, index: Int): Image = buttons.getOrPut(kind to index) {
        val sheet = original(kind)
        val side = sheet.width / kind.columns
        val x = index % kind.columns * side
        val y = index / kind.columns * side

        Image(display, ImageDataProvider { zoom ->
            val extent = (26 * zoom + 50) / 100
            thumbnail(sheet, x, y, side, extent)
        })
    }

    // Average covered pixels with their alpha so fine outlines survive on small transparent toolbar icons.
    private fun thumbnail(sheet: ImageData, x: Int, y: Int, side: Int, extent: Int): ImageData {
        val image = ImageData(extent, extent, 24, PaletteData(0xFF0000, 0x00FF00, 0x0000FF))
        for (row in 0 until extent) {
            val top = y + row * side / extent
            val bottom = maxOf(top + 1, y + (row + 1) * side / extent)
            for (column in 0 until extent) {
                val left = x + column * side / extent
                val right = maxOf(left + 1, x + (column + 1) * side / extent)
                var alpha = 0
                var red = 0
                var green = 0
                var blue = 0
                for (sy in top until bottom) {
                    for (sx in left until right) {
                        val weight = sheet.getAlpha(sx, sy)
                        val rgb = sheet.palette.getRGB(sheet.getPixel(sx, sy))
                        alpha += weight
                        red += rgb.red * weight
                        green += rgb.green * weight
                        blue += rgb.blue * weight
                    }
                }

                if (alpha > 0) {
                    image.setPixel(column, row, (red / alpha shl 16) or (green / alpha shl 8) or (blue / alpha))
                }

                image.setAlpha(column, row, alpha / ((right - left) * (bottom - top)))
            }
        }

        return image
    }

    private fun original(kind: Artwork): ImageData = originals.getOrPut(kind, kind::load)

    internal companion object {
        private const val KEY = "com.caprinelogic.talebound.artwork"
        internal fun forDisplay(display: Display): PuzzleArtwork =
            display.getData(KEY) as? PuzzleArtwork ?: PuzzleArtwork(display).also { display.setData(KEY, it) }
    }
}
