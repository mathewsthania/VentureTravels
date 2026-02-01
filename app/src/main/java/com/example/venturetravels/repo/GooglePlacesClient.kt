// GooglePlacesClient.kt
package com.example.venturetravels.repo

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

object GooglePlacesClient {
    private val http = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }).build()

    val api: GooglePlacesService = Retrofit.Builder()
        .baseUrl("https://maps.googleapis.com/maps/api/place/")
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GooglePlacesService::class.java)
}

interface GooglePlacesService {
    @GET("textsearch/json")
    suspend fun textSearch(
        @Query("query") query: String,
        @Query("key") key: String,
        @Query("language") language: String? = null,
        @Query("region") region: String? = null
    ): TextSearchResponse

    @GET("details/json")
    suspend fun details(
        @Query("place_id") placeId: String,
        @Query("key") key: String,
        @Query("fields") fields: String
    ): DetailsResponse
}

// --- responses (trimmed to what we use) ---
data class TextSearchResponse(val results: List<TextResult> = emptyList())
data class TextResult(
    val place_id: String,
    val name: String?,
    val rating: Float?,
    val formatted_address: String?,
    val vicinity: String?,
    val types: List<String>?,
    val photos: List<PhotoRef>?
)
data class PhotoRef(val photo_reference: String?)

data class DetailsResponse(val result: DetailsPlace?)
data class EditorialSummary(val overview: String?)
