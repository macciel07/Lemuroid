package com.swordfish.lemuroid.app.shared.covers

import android.content.Context
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import timber.log.Timber
import java.io.IOException

class LibretroThumbnailInterceptor(
    context: Context,
) : Interceptor {
    private val assets = context.applicationContext.assets
    private val converter = ThumbnailConverter()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val request = original.newBuilder().url(currentUrl(original.url)).build()
        val fallbackUrls = libretroMirrors(request.url) ?: return chain.proceed(request)

        for (url in listOf(request.url) + fallbackUrls.dropLast(1)) {
            val response = try {
                chain.proceed(request.newBuilder().url(url).build())
            } catch (error: IOException) {
                if (chain.call().isCanceled()) throw error
                continue
            }
            if (response.isSuccessful) return toJpeg(response)
            response.close()
        }
        return toJpeg(chain.proceed(request.newBuilder().url(fallbackUrls.last()).build()))
    }

    /** Covers renamed since the game database was made, from the table that tools/moved-covers.py builds. */
    private val movedCovers: Map<Pair<String, String>, String> by lazy {
        runCatching {
            assets.open("moved-covers.tsv").bufferedReader().useLines { lines ->
                lines
                    .map { it.split('\t') }
                    .filter { it.size == 3 }
                    .associate { (system, old, new) -> (system to "$old.png") to "$new.png" }
            }
        }.getOrElse {
            Timber.e(it, "Could not read the renamed covers")
            emptyMap()
        }
    }

    private fun currentUrl(url: HttpUrl): HttpUrl {
        if (url.host != "thumbnails.libretro.com" || url.pathSegments.size != 3) return url
        val (system, _, filename) = url.pathSegments
        val moved = movedCovers[system to filename] ?: return url
        return url.newBuilder().setPathSegment(2, moved).build()
    }

    private fun toJpeg(response: Response): Response {
        val body = response.body
        if (!response.isSuccessful || body?.contentType()?.subtype != "png") return response
        val jpeg = response.use { converter.toJpeg(body.bytes()) }
        return response
            .newBuilder()
            .header("Content-Type", "image/jpeg")
            .header("Content-Length", jpeg.size.toString())
            .removeHeader("Content-Encoding")
            .body(jpeg.toResponseBody("image/jpeg".toMediaType()))
            .build()
    }

    private fun libretroMirrors(url: HttpUrl): List<HttpUrl>? {
        if (url.host != "thumbnails.libretro.com" || url.pathSegments.size != 3) return null
        val (system, category, filename) = url.pathSegments
        if (system.isEmpty() || category != "Named_Boxarts" || filename.isEmpty()) return null

        val repository = system.replace(' ', '_')
        val cdn = HttpUrl
            .Builder()
            .scheme("https")
            .host("cdn.jsdelivr.net")
            .addPathSegment("gh")
            .addPathSegment("libretro-thumbnails")
            .addPathSegment("$repository@master")
            .addPathSegment(category)
            .addPathSegment(filename)
            .build()
        val github = HttpUrl
            .Builder()
            .scheme("https")
            .host("raw.githubusercontent.com")
            .addPathSegment("libretro-thumbnails")
            .addPathSegment(repository)
            .addPathSegment("master")
            .addPathSegment(category)
            .addPathSegment(filename)
            .build()
        return listOf(cdn, github)
    }
}
