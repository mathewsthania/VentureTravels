package com.example.venturetravels.api

import com.example.venturetravels.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object OpenAIClient {
    private const val BASE_URL = "https://api.openai.com/v1/"

    /** Authorization header with your OpenAI API key */
    private val authInterceptor = Interceptor { chain ->
        val newReq: Request = chain.request().newBuilder()
            .addHeader("Authorization", "Bearer ${BuildConfig.OPENAI_API_KEY}")
            .build()
        chain.proceed(newReq)
    }

    /** Retry once if we hit a socket timeout */
    private val retryOnTimeoutInterceptor = Interceptor { chain ->
        try {
            chain.proceed(chain.request())
        } catch (e: IOException) {
            if (e.message?.contains("timeout", ignoreCase = true) == true) {
                chain.proceed(chain.request()) // retry once
            } else {
                throw e
            }
        }
    }

    /** Basic logging (request line + response status/timings) */
    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    /** OkHttp client with generous timeouts to handle large responses */
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)   // time to establish TCP/TLS
        .readTimeout(60, TimeUnit.SECONDS)      // time waiting for response
        .writeTimeout(60, TimeUnit.SECONDS)     // time to send request body
        .callTimeout(70, TimeUnit.SECONDS)      // overall cap per call
        .addInterceptor(authInterceptor)
        .addInterceptor(retryOnTimeoutInterceptor)
        .addInterceptor(logging)
        .build()

    /** Retrofit with Gson converter */
    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    /** Lazily created OpenAIApi service */
    val service: OpenAIApi by lazy { retrofit.create(OpenAIApi::class.java) }
}
