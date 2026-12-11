package com.vgleadsheets.di.network

import android.content.Context
import okhttp3.OkHttpClient

/**
 * Every OkHttp client in the app (Ktor's engine, Coil, the connectivity probe) is built through this, so a
 * request can't leave the device from the benchmark build: it is answered from the bundled Fixture files
 * ([FixtureAssetInterceptor]) or fails here, loudly, before any socket opens. Everything above the client
 * (Ktor, the downloader, Coil's fetchers, decoders and caches) is the shipping code.
 * The benchmark manifest also drops the INTERNET permission, which stops anything built some other way.
 */
fun OkHttpClient.Builder.applyVariantNetworkPolicy(context: Context, pdfBaseUrl: String?): OkHttpClient.Builder =
    addInterceptor(FixtureAssetInterceptor(context.applicationContext.assets, pdfBaseUrl))
