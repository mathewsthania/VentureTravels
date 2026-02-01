package com.example.venturetravels.api

import com.example.venturetravels.model.ai.PlacesPayload
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class PlacesRequest(
    val city: String,
    val category: String,
    val query: String?
)

interface AiService {
    @POST("/ai/places")
    suspend fun suggestPlaces(
        @Header("Authorization") authHeader: String,
        @Body body: PlacesRequest
    ): Response<PlacesPayload>
}
