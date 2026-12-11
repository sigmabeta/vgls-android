package com.vgleadsheets.fixture.real

import com.vgleadsheets.fixture.FixtureCatalog
import com.vgleadsheets.fixture.FixtureFile
import com.vgleadsheets.fixture.files
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

/**
 * Writes the Fixture's PDF and JPEG pool and `index.json` (the request-to-file mapping) under a
 * directory. PDFs are written byte for byte; images are encoded from the logical pixels, so the JPEG
 * bytes may differ between JDKs while the Fixture hash, which covers the pixels, does not.
 */
@Suppress("MagicNumber")
object FixtureFileWriter {
    const val INDEX_NAME = "index.json"
    private const val JPEG_QUALITY = 0.85f

    fun write(catalog: FixtureCatalog, directory: File) {
        directory.deleteRecursively()
        directory.mkdirs()
        catalog.files.files.forEach { file ->
            val target = File(directory, file.path).also { it.parentFile.mkdirs() }
            when (file.kind) {
                FixtureFile.Kind.PDF -> target.writeBytes(file.logicalBytes())
                FixtureFile.Kind.IMAGE -> writeJpeg(file, target)
            }
        }
        File(directory, INDEX_NAME).writeText(catalog.files.indexJson())
    }

    private fun writeJpeg(file: FixtureFile, target: File) {
        val rgb = file.logicalBytes()
        val image = BufferedImage(file.width, file.height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until file.height) {
            for (x in 0 until file.width) {
                val offset = (y * file.width + x) * 3
                val pixel = ((rgb[offset].toInt() and 0xFF) shl 16) or
                    ((rgb[offset + 1].toInt() and 0xFF) shl 8) or
                    (rgb[offset + 2].toInt() and 0xFF)
                image.setRGB(x, y, pixel)
            }
        }
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val params = writer.defaultWriteParam.apply {
            compressionMode = ImageWriteParam.MODE_EXPLICIT
            compressionQuality = JPEG_QUALITY
        }
        try {
            ImageIO.createImageOutputStream(target).use { output ->
                writer.output = output
                writer.write(null, IIOImage(image, null, null), params)
            }
        } finally {
            writer.dispose()
        }
    }
}
