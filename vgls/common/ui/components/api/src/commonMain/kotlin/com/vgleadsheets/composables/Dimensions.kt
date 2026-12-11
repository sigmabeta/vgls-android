package com.vgleadsheets.composables

import androidx.compose.ui.unit.dp

/**
 * Hoisted layout dimensions, replacing the Android `R.dimen.*` values (dimens.xml) so the shared UI
 * has no `dimensionResource` dependency. First cut: the default (compact) value. The width-class-
 * responsive variant that dimens.xml carried (margin_side grows on w600dp/w800dp) is a follow-up —
 * key it off LocalDisplayWidthClass.
 */
object Dimensions {
    val marginSide = 16.dp
}
