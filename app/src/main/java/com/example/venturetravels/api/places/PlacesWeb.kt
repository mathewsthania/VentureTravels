package com.example.venturetravels.api.places

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

private const val BASE_URL = "https://places.googleapis.com/v1/"

// Field mask (no spaces)
const val TEXT_SEARCH_FIELD_MASK =
    "places.id,places.displayName,places.formattedAddress,places.rating,places.userRatingCount,places.photos,places.location"

interface PlacesWebService {
    // NOTE: the "./" is important so Retrofit doesn't treat "places:" as a scheme
    @POST("./places:searchText")
    suspend fun searchText(
        @Body body: TextSearchRequest,
        @Header("X-Goog-FieldMask") fieldMask: String = TEXT_SEARCH_FIELD_MASK
    ): TextSearchResponse
}

object PlacesWeb {
    fun create(context: Context): PlacesWebService {
        val webKey = readKey(context, "com.example.venturetravels.WEB_PLACES_KEY")

        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        val authHeader = Interceptor { chain ->
            val req = chain.request().newBuilder()
                .addHeader("X-Goog-Api-Key", webKey)
                .addHeader("Accept", "application/json")
                .build()
            chain.proceed(req)
        }

        val http = OkHttpClient.Builder()
            .addInterceptor(authHeader)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PlacesWebService::class.java)
    }
}

private fun readKey(context: Context, metaName: String): String {
    val pm = context.packageManager
    val appInfo: ApplicationInfo = if (Build.VERSION.SDK_INT >= 33) {
        pm.getApplicationInfo(context.packageName,
            PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
    } else {
        @Suppress("DEPRECATION")
        pm.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
    }
    val key = appInfo.metaData?.getString(metaName).orEmpty()
    require(key.isNotBlank()) { "Meta-data '$metaName' missing in AndroidManifest.xml" }
    return key
}

// --- DTOs ---
data class TextSearchRequest(
    val textQuery: String,
    val regionCode: String? = "ZA",
    val pageSize: Int? = 20
)
data class TextSearchResponse(
    val places: List<PlaceResult> = emptyList(),
    val nextPageToken: String? = null
)
data class PlaceResult(
    val id: String? = null,
    val displayName: DisplayName? = null,
    val formattedAddress: String? = null,
    val rating: Double? = null,
    val userRatingCount: Int? = null,
    val photos: List<PlacePhotoRef>? = null,
    val location: LatLngLiteral? = null
)
data class DisplayName(val text: String? = null)
data class PlacePhotoRef(val name: String? = null, val widthPx: Int? = null, val heightPx: Int? = null)
data class LatLngLiteral(val latitude: Double? = null, val longitude: Double? = null)
