package com.vgleadsheets.di.network

import okhttp3.OkHttpClient
import java.io.IOException

/**
 * Every OkHttp client in the app (Ktor's engine, Coil, the connectivity probe) is built through this, so a
 * request can't leave the device from the benchmark build: it fails here, loudly, before any socket opens.
 * The benchmark manifest also drops the INTERNET permission, which stops anything built some other way.
 */
fun OkHttpClient.Builder.applyVariantNetworkPolicy(): OkHttpClient.Builder = addInterceptor { chain ->
    throw IOException("The benchmark build makes no network requests: ${chain.request().url}")
}
