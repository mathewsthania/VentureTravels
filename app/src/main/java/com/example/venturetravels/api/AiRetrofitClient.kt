package com.example.venturetravels.api

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object AiRetrofitClient {
    private const val BASE_URL = "https://api.openai.com/v1/"

    // Replace with your OpenAI API key
    private const val API_KEY = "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"

    private val client = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            val newRequest: Request = chain.request().newBuilder()
                .addHeader("Authorization", "Bearer $API_KEY")
                .addHeader("Content-Type", "application/json")
                .build()
            chain.proceed(newRequest)
        })
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val instance: AiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .client(client)
            .build()

        retrofit.create(AiService::class.java)
    }
}
