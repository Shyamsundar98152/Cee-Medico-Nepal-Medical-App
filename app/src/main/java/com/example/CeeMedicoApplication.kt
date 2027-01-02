package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.core.common.NotificationsHelper
import com.example.core.network.SyncWorker
import com.example.data.di.AppContainer
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class CeeMedicoApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationsHelper.createChannels(this)
        SyncWorker.schedulePeriodicSync(this)
    }

    override fun newImageLoader(): ImageLoader {
        val cookieStore = java.util.concurrent.ConcurrentHashMap<String, List<okhttp3.Cookie>>()
        val inMemoryCookieJar = object : okhttp3.CookieJar {
            override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                if (cookies.isNotEmpty()) {
                    val existing = cookieStore[url.host].orEmpty()
                        .associateBy { it.name }
                        .toMutableMap()
                    cookies.forEach { existing[it.name] = it }
                    cookieStore[url.host] = existing.values.toList()
                }
            }

            override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
                return cookieStore[url.host].orEmpty().filter { it.expiresAt >= System.currentTimeMillis() }
            }
        }

        val okHttpClient = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .cookieJar(inMemoryCookieJar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val host = original.url.host.lowercase()
                val userAgent = if (host.contains("wikimedia.org") || host.contains("wikipedia.org")) {
                    WIKIMEDIA_USER_AGENT
                } else {
                    BROWSER_USER_AGENT
                }
                val builder = original.newBuilder()
                    .header("User-Agent", userAgent)
                    .header("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.9,*/*;q=0.5")
                    .header("Accept-Language", "en-US,en;q=0.9")
                if (host.contains("ceemediconepal.xyz")) {
                    builder.header("Referer", "https://ceemediconepal.xyz/")
                } else {
                    builder.removeHeader("Referer")
                }
                chain.proceed(builder.build())
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(200L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    private companion object {
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        const val WIKIMEDIA_USER_AGENT =
            "CEEMedicoNepal/1.0 (https://ceemediconepal.xyz; avik96045@gmail.com) Android"
    }
}
