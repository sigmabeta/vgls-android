package com.vgleadsheets.ui.viewer

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.vgleadsheets.model.SheetColorMode
import com.vgleadsheets.ui.theme.paperColor
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.pdf.DocumentRegionDecoder
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Each tile comes back on the sheet's paper, with its ink in the sheet's colours. */
class PaperDecoderTest {
    /** A transparent tile with black ink in its left half. */
    private class InkDecoder : DocumentRegionDecoder {
        var closed = false
        override val pageCount = 2
        override val pageAspectRatio = 0.5f
        override val imageSize = IntSize(200, 200)

        override suspend fun decodeRegion(region: IntRect, sampleSize: Int): ImageBitmap {
            val bitmap = ImageBitmap(region.width / sampleSize, region.height / sampleSize)
            Canvas(bitmap).drawRect(
                Rect(0f, 0f, bitmap.width / 2f, bitmap.height.toFloat()),
                Paint().apply { color = Color.Black },
            )
            return bitmap
        }

        override fun close() {
            closed = true
        }
    }

    private suspend fun decode(mode: SheetColorMode): Pair<Color, Color> {
        val tile = PaperDecoder(InkDecoder(), mode).decodeRegion(IntRect(0, 0, 40, 20), sampleSize = 2)
        val pixels = tile.toPixelMap()
        return pixels[2, 5] to pixels[tile.width - 2, 5]
    }

    private fun assertClose(expected: Color, actual: Color) {
        val differences = listOf(
            expected.red - actual.red,
            expected.green - actual.green,
            expected.blue - actual.blue,
            expected.alpha - actual.alpha,
        )
        assertTrue(differences.all { abs(it) < TOLERANCE }, "expected $expected, was $actual")
    }

    private companion object {
        /** About five steps in 255: room for the colour matrix's rounding. */
        const val TOLERANCE = 0.02f
    }

    @Test
    fun `light sheets show black ink on white paper`() = runTest {
        val (ink, paper) = decode(SheetColorMode.LIGHT)

        assertClose(Color.Black, ink)
        assertClose(Color.White, paper)
    }

    @Test
    fun `dark sheets show white ink on black paper`() = runTest {
        val (ink, paper) = decode(SheetColorMode.DARK)

        assertClose(Color.White, ink)
        assertClose(Color.Black, paper)
    }

    @Test
    fun `gentle sheets show black ink on beige paper`() = runTest {
        val (ink, paper) = decode(SheetColorMode.GENTLE)

        assertClose(Color.Black, ink)
        assertClose(SheetColorMode.GENTLE.paperColor, paper)
    }

    @Test
    fun `the document's shape and closing pass through`() {
        val inner = InkDecoder()
        val decoder = PaperDecoder(inner, SheetColorMode.LIGHT)

        assertEquals(inner.pageCount, decoder.pageCount)
        assertEquals(inner.pageAspectRatio, decoder.pageAspectRatio)
        assertEquals(inner.imageSize, decoder.imageSize)
        decoder.close()
        assertTrue(inner.closed)
    }
}
