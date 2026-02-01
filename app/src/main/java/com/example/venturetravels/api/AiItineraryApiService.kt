package com.example.venturetravels.api

import com.example.venturetravels.model.AIRequest
import com.example.venturetravels.model.AIResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST


interface AiItineraryApiService {

    @Headers(
        "Content-Type: application/json",
        "Authorization: Bearer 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"
    )
    @POST("chat/completions")
    fun generateItinerary(@Body request: AIRequest): Call<AIResponse>
}