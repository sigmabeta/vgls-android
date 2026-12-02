package com.vgleadsheets.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pins every slot of the app's type scale so that swapping the builder cannot shift a pixel. */
class TypographyTest {
    private val brand = FontFamily.Serif
    private val plain = FontFamily.SansSerif

    private data class Slot(
        val name: String,
        val size: TextUnit,
        val lineHeight: TextUnit,
        val tracking: TextUnit,
        val weight: FontWeight,
        val brand: Boolean,
    )

    @Suppress("MagicNumber")
    private val expected = listOf(
        Slot("displayLarge", 57.sp, 64.sp, (-0.2).sp, FontWeight.Normal, true),
        Slot("displayMedium", 45.sp, 52.sp, 0.0.sp, FontWeight.Normal, true),
        Slot("displaySmall", 36.sp, 44.sp, 0.0.sp, FontWeight.Normal, true),
        Slot("headlineLarge", 32.sp, 40.sp, 0.0.sp, FontWeight.Normal, true),
        Slot("headlineMedium", 28.sp, 36.sp, 0.0.sp, FontWeight.Normal, true),
        Slot("headlineSmall", 24.sp, 32.sp, 0.0.sp, FontWeight.Normal, true),
        // The app has always set titleLarge with a 20sp line height (the shared scale uses 28sp).
        Slot("titleLarge", 22.sp, 20.sp, 0.0.sp, FontWeight.Normal, true),
        Slot("titleMedium", 16.sp, 24.sp, 0.2.sp, FontWeight.Medium, false),
        Slot("titleSmall", 14.sp, 20.sp, 0.1.sp, FontWeight.Medium, false),
        Slot("bodyLarge", 16.sp, 24.sp, 0.5.sp, FontWeight.Normal, false),
        Slot("bodyMedium", 14.sp, 20.sp, 0.2.sp, FontWeight.Normal, false),
        Slot("bodySmall", 12.sp, 16.sp, 0.4.sp, FontWeight.Normal, false),
        Slot("labelLarge", 14.sp, 20.sp, 0.1.sp, FontWeight.Medium, false),
        Slot("labelMedium", 12.sp, 16.sp, 0.5.sp, FontWeight.Medium, false),
        Slot("labelSmall", 11.sp, 16.sp, 0.5.sp, FontWeight.Medium, false),
    )

    private fun Typography.slots(): Map<String, TextStyle> = mapOf(
        "displayLarge" to displayLarge,
        "displayMedium" to displayMedium,
        "displaySmall" to displaySmall,
        "headlineLarge" to headlineLarge,
        "headlineMedium" to headlineMedium,
        "headlineSmall" to headlineSmall,
        "titleLarge" to titleLarge,
        "titleMedium" to titleMedium,
        "titleSmall" to titleSmall,
        "bodyLarge" to bodyLarge,
        "bodyMedium" to bodyMedium,
        "bodySmall" to bodySmall,
        "labelLarge" to labelLarge,
        "labelMedium" to labelMedium,
        "labelSmall" to labelSmall,
    )

    @Test
    fun everySlotKeepsItsSizeWeightLineHeightTrackingAndFamily() {
        val actual = vglsTypography(brand).slots()

        assertEquals(expected.map { it.name }, actual.keys.toList())
        expected.forEach { slot ->
            val style = actual.getValue(slot.name)
            assertEquals(slot.size, style.fontSize, "${slot.name} size")
            assertEquals(slot.lineHeight, style.lineHeight, "${slot.name} line height")
            assertEquals(slot.tracking, style.letterSpacing, "${slot.name} tracking")
            assertEquals(slot.weight, style.fontWeight, "${slot.name} weight")
            assertEquals(if (slot.brand) brand else plain, style.fontFamily, "${slot.name} family")
        }
    }
}
