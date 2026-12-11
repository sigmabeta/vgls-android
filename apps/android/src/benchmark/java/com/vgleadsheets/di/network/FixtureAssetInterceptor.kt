package com.vgleadsheets.di.network

import android.content.res.AssetManager
import com.vgleadsheets.fixture.FixtureRequestResolver
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.buffer
import okio.source
import java.io.IOException

/**
 * The only source of bytes in the benchmark build: answers sheet downloads and image fetches with the
 * Fixture files bundled in the APK, as a server would (200, a content type, a long cache lifetime so
 * Coil's disk cache behaves as it does against the real server). Any other request, or one the Fixture
 * has no file for, fails with an [IOException] naming the URL rather than reaching a socket.
 */
class FixtureAssetInterceptor(
    private val assets: AssetManager,
    pdfBaseUrl: String?,
) : Interceptor {
    private val resolver by lazy {
        FixtureRequestResolver.parse(assets.open("$FILES_DIRECTORY/index.json").use { it.readBytes().decodeToString() })
    }

    // Path segments of the sheet root, e.g. [assets, sheets] for ".../assets/sheets/".
    private val pdfRoot = pdfBaseUrl?.toHttpUrlOrNull()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val assetPath = sheetPath(request.url) ?: resolver.image(url.toString())
            ?: throw IOException("The benchmark build makes no network requests, and the Fixture has no file for $url")

        val stream = try {
            assets.open("$FILES_DIRECTORY/$assetPath")
        } catch (ex: IOException) {
            throw IOException("The Fixture file $assetPath for $url is missing from the APK", ex)
        }
        val contentType = if (assetPath.endsWith(".pdf")) "application/pdf" else "image/jpeg"
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(HTTP_OK)
            .message("OK")
            .header("Cache-Control", "public, max-age=$ONE_YEAR_SECONDS")
            .body(stream.source().buffer().asResponseBody(contentType.toMediaType(), -1L))
            .build()
    }

    private fun sheetPath(url: HttpUrl): String? {
        val root = pdfRoot ?: return null
        val rootSegments = root.pathSegments.filter { it.isNotEmpty() }
        val segments = url.pathSegments
        val matches = url.host == root.host &&
            segments.size == rootSegments.size + 2 &&
            segments.take(rootSegments.size) == rootSegments
        return if (matches) {
            resolver.sheet(partApiId = segments[rootSegments.size], fileName = segments.last())
        } else {
            null
        }
    }

    private companion object {
        const val FILES_DIRECTORY = "fixture/files"
        const val HTTP_OK = 200
        const val ONE_YEAR_SECONDS = 31_536_000
    }
}
