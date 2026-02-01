package com.example.venturetravels.api

import com.example.venturetravels.model.ai.ChatRequest
import com.example.venturetravels.model.ai.ChatResponse
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface OpenAIApi {
    @Headers("Content-Type: application/json")
    @POST("chat/completions")
    suspend fun chat(@Body request: ChatRequest): ChatResponse
}
