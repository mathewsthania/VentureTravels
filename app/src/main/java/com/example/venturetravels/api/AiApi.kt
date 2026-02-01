package com.example.venturetravels.api

import com.example.venturetravels.model.ItineraryRequest
import com.example.venturetravels.model.ItineraryResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST

interface AiApi {
    @POST("generate-itinerary")
    fun generateItinerary(
        @Body request: ItineraryRequest
    ): Call<ItineraryResponse>
}