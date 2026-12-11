package com.vgleadsheets.di.images

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.util.Logger
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.images.coil.HatchetCoilLogger
import net.sigmabeta.sage.logging.Hatchet

@BindingContainer
@ContributesTo(AppScope::class)
object ImagesModule {
    @Provides
    fun provideCoilLogger(hatchet: Hatchet, analytics: Analytics): HatchetCoilLogger =
        HatchetCoilLogger(hatchet, analytics, minLevel = Logger.Level.Verbose)

    @Provides
    @JvmSuppressWildcards
    fun provideImageLoader(
        context: Context,
        coilLogger: HatchetCoilLogger,
        @Named("PdfImageLoaderBuilder") pdfBuilder: CoilBuilderFunction,
        @Named("OtherImageLoaderBuilder") otherBuilder: CoilBuilderFunction,
    ): ImageLoader {
        val builder = ImageLoader.Builder(context)

        return with(builder) {
            logger(coilLogger)

            components {
                pdfBuilder.function(this)
                otherBuilder.function(this)
            }

            build()
        }.also { loader -> SingletonImageLoader.setSafe { loader } }
    }
}
