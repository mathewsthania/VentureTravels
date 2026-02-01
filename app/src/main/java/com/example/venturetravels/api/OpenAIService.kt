package com.example.venturetravels.api

import com.example.venturetravels.model.AIRequest
import com.example.venturetravels.model.AIResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface OpenAIService {
    @Headers("Content-Type: application/json")
    @POST("chat/completions")
    fun getItinerary(@Body request: AIRequest): Call<AIResponse>
}
