package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object AppMoshi {
    val instance: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
}

class RadioBrowserClient {

    private val mirrors = listOf(
        "https://de1.api.radio-browser.info/",
        "https://fr1.api.radio-browser.info/",
        "https://nl1.api.radio-browser.info/",
        "https://all.api.radio-browser.info/",
    )

    // Remembers the index of the last healthy mirror so subsequent calls succeed immediately.
    private val preferredMirrorIndex = AtomicInteger(0)

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(6, 2, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "MiRADIO/1.0 (Android)")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private val apis: List<RadioBrowserApi> by lazy {
        mirrors.map { baseUrl ->
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(AppMoshi.instance))
                .build()
                .create(RadioBrowserApi::class.java)
        }
    }

    suspend fun searchWithFallback(
        name: String? = null,
        countryCode: String? = "ES",
        state: String? = null,
        tag: String? = null,
        limit: Int = 60,
    ): List<RadioBrowserDto> {
        var lastError: Throwable? = null
        val start = preferredMirrorIndex.get().coerceIn(0, apis.lastIndex)
        for (offset in apis.indices) {
            val idx = (start + offset) % apis.size
            try {
                val results = apis[idx].searchStations(
                    name = name?.takeIf { it.isNotBlank() },
                    countryCode = countryCode?.takeIf { it.isNotBlank() },
                    state = state?.takeIf { it.isNotBlank() },
                    tag = tag?.takeIf { it.isNotBlank() },
                    limit = limit,
                )
                if (results.isNotEmpty()) {
                    preferredMirrorIndex.set(idx)
                    return results
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        if (lastError != null) throw lastError
        return emptyList()
    }
}
