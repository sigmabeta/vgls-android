package com.vgleadsheets.di.network

import android.content.Context
import okhttp3.OkHttpClient

/** Debug and release put no restriction on their HTTP clients; the benchmark build's twin answers from local files. */
@Suppress("unused", "UnusedParameter")
fun OkHttpClient.Builder.applyVariantNetworkPolicy(context: Context, pdfBaseUrl: String?): OkHttpClient.Builder = this
