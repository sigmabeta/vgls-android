package com.vgleadsheets.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import net.sigmabeta.sage.ui.typography.sageTypography

private val TitleLargeLineHeight = 20.sp

/*
* Build a Material3 [Typography] from SAGE's shared type scale with the caller-supplied brand
* [FontFamily]. Display/Headline/TitleLarge use the brand face (MuseJazz); the rest use the
* platform sans-serif. The brand face is a Compose Multiplatform resource loaded in a composable
* (see :vgls:android:ui:fonts:real + AppTheme), so it is passed in.
*
* Only titleLarge differs from the shared scale: VGLS sets it with a 20sp line height, not 28sp.
*/
fun vglsTypography(brand: FontFamily): Typography {
    val shared = sageTypography(brand = brand, plain = FontFamily.SansSerif)
    return shared.copy(titleLarge = shared.titleLarge.copy(lineHeight = TitleLargeLineHeight))
}
