package com.vgleadsheets.di.network

import okhttp3.OkHttpClient

/** Debug and release put no restriction on their HTTP clients; the benchmark build's twin refuses every request. */
@Suppress("unused")
fun OkHttpClient.Builder.applyVariantNetworkPolicy(): OkHttpClient.Builder = this
