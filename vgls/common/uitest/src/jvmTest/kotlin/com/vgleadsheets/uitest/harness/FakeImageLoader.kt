package com.vgleadsheets.uitest.harness

import coil3.ColorImage
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult

/**
 * An [ImageLoader] that answers every request, cover art and sheet pages alike, with a flat colour,
 * so the specs never reach the network or render a PDF. It takes the place of the apps' fake builder
 * functions, which are Android-only.
 */
fun fakeImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
    .components { add(FlatColourInterceptor) }
    .build()

private object FlatColourInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult = SuccessResult(
        image = ColorImage(FAKE_IMAGE_COLOUR),
        request = chain.request,
        dataSource = DataSource.MEMORY,
    )
}

private const val FAKE_IMAGE_COLOUR = 0xFF7F7F7F.toInt()
