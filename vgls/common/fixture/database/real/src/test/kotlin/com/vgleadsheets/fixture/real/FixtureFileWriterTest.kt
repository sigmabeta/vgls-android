package com.vgleadsheets.fixture.real

import com.vgleadsheets.fixture.FixtureFile
import com.vgleadsheets.fixture.FixtureGenerator
import com.vgleadsheets.fixture.files
import com.vgleadsheets.fixture.hash
import org.apache.pdfbox.Loader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

class FixtureFileWriterTest {
    @Test
    fun everyPoolFileIsWrittenAndTheIndexNamesThem() {
        catalog.files.files.forEach { assertTrue(it.path, File(outputDir, it.path).length() > 0) }
        assertTrue(File(outputDir, "index.json").readText().contains(catalog.hash))
    }

    @Test
    fun writtenPdfsOpenWithTheCatalogsPageCounts() {
        val song = catalog.songs.maxBy { it.pageCount }
        val file = catalog.files.sheet(song.filename, "C", false)!!
        Loader.loadPDF(File(outputDir, file.path)).use { assertEquals(song.pageCount, it.numberOfPages) }
    }

    @Test
    fun writtenImagesDecodeAtTheRealSizes() {
        catalog.files.files.filter { it.kind == FixtureFile.Kind.IMAGE }.forEach { file ->
            val image = ImageIO.read(File(outputDir, file.path))
            assertNotNull(file.path, image)
            assertEquals(file.width, image.width)
            assertEquals(file.height, image.height)
        }
    }

    @Test
    fun theTotalSizeKeepsTheApkSane() {
        val bytes = outputDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        assertTrue("total $bytes", bytes < 40L * 1024 * 1024)
    }

    @Test
    fun writingAgainReplacesTheDirectory() {
        File(outputDir, "stale.txt").writeText("x")
        FixtureFileWriter.write(catalog, outputDir)
        assertTrue(!File(outputDir, "stale.txt").exists())
    }

    companion object {
        private val catalog = FixtureGenerator.generate()
        private lateinit var outputDir: File

        @JvmStatic
        @BeforeClass
        fun generate() {
            System.setProperty("java.awt.headless", "true")
            outputDir = Files.createTempDirectory("fixture-files").toFile()
            FixtureFileWriter.write(catalog, outputDir)
        }
    }
}
