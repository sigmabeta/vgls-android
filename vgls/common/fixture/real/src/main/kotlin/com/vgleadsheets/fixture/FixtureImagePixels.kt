package com.vgleadsheets.fixture

import kotlin.random.Random

/**
 * Raw RGB pixels (3 bytes each, row-major) for a Fixture image: a gradient with overlapping shapes and
 * a little grain, so a JPEG decoder has real blocks to chew on. Written with integer arithmetic only,
 * with no Graphics2D, so the pixels are identical on every JDK. The Fixture hash covers these pixels
 * rather than the encoded file, because JPEG encoders are free to differ between JDKs.
 */
@Suppress("MagicNumber")
object FixtureImagePixels {
    private const val CHANNELS = 3
    private const val SHAPES = 28
    private const val GRAIN = 7
    private const val MAX_CHANNEL = 255
    private const val MIN_RADIUS = 20

    fun render(width: Int, height: Int, seed: Long): ByteArray {
        val random = Random(seed)
        val pixels = ByteArray(width * height * CHANNELS)
        val base = IntArray(CHANNELS) { random.nextInt(40, 200) }
        val slope = IntArray(CHANNELS) { random.nextInt(-90, 90) }
        for (y in 0 until height) {
            for (x in 0 until width) {
                val offset = (y * width + x) * CHANNELS
                for (channel in 0 until CHANNELS) {
                    val gradient = slope[channel] * (x + y) / (width + height)
                    pixels[offset + channel] = (base[channel] + gradient).clampToChannel().toByte()
                }
            }
        }
        repeat(SHAPES) { shape(pixels, width, height, random) }
        // Grain comes last, from its own stream, so changing the shape count never reshuffles it.
        val grain = Random(seed xor GRAIN_SALT)
        for (index in pixels.indices) {
            val value = (pixels[index].toInt() and MAX_CHANNEL) + grain.nextInt(-GRAIN, GRAIN + 1)
            pixels[index] = value.clampToChannel().toByte()
        }
        return pixels
    }

    private fun shape(pixels: ByteArray, width: Int, height: Int, random: Random) {
        val colour = IntArray(CHANNELS) { random.nextInt(0, MAX_CHANNEL + 1) }
        val centreX = random.nextInt(0, width)
        val centreY = random.nextInt(0, height)
        val radius = random.nextInt(MIN_RADIUS, minOf(width, height) / 2)
        val round = random.nextBoolean()
        for (y in maxOf(0, centreY - radius)..minOf(height - 1, centreY + radius)) {
            for (x in maxOf(0, centreX - radius)..minOf(width - 1, centreX + radius)) {
                val dx = x - centreX
                val dy = y - centreY
                if (round && dx * dx + dy * dy > radius * radius) continue
                val offset = (y * width + x) * CHANNELS
                for (channel in 0 until CHANNELS) pixels[offset + channel] = colour[channel].toByte()
            }
        }
    }

    private fun Int.clampToChannel() = coerceIn(0, MAX_CHANNEL)

    private const val GRAIN_SALT = 0x5DEECE66DL
}
