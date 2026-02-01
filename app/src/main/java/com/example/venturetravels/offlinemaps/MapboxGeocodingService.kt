package com.example.venturetravels.offlinemaps

import com.example.venturetravels.model.GeocodingResponse
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface MapboxGeocodingService {
    @GET("geocoding/v5/mapbox.places/{query}.json")
    fun geocode(
        @Path("query") query: String,
        @Query("access_token") token: String
    ): Call<GeocodingResponse>
}
