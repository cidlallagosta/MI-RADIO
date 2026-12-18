package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class RadioBrowserClient {

    private val mirrors = listOf(
        "https://de1.api.radio-browser.info/",
        "https://fr1.api.radio-browser.info/",
        "https://nl1.api.radio-browser.info/",
        "https://all.api.radio-browser.info/",
    )

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "OndaLibreRadio/1.0 (Android)")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val apis: List<RadioBrowserApi> by lazy {
        mirrors.map { baseUrl ->
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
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
        for (api in apis) {
            try {
                val results = api.searchStations(
                    name = name?.takeIf { it.isNotBlank() },
                    countryCode = countryCode?.takeIf { it.isNotBlank() },
                    state = state?.takeIf { it.isNotBlank() },
                    tag = tag?.takeIf { it.isNotBlank() },
                    limit = limit,
                )
                if (results.isNotEmpty()) return results
            } catch (t: Throwable) {
                lastError = t
            }
        }
        if (lastError != null) throw lastError
        return emptyList()
    }
}
