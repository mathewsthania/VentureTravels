package com.example.venturetravels.repo

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.venturetravels.api.places.PlaceResult
import com.example.venturetravels.api.places.PlacesWeb
import com.example.venturetravels.api.places.TextSearchRequest
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class PlacesRepository(private val context: Context) {

    companion object {
        private const val META_WEB_KEY = "com.example.venturetravels.WEB_PLACES_KEY"
    }

    private val api = PlacesWeb.create(context)

    // Direct calls need the web service key (NOT the Android SDK key)
    private val apiKey by lazy { readKeyFromManifest(context, META_WEB_KEY) }
    private val http by lazy { OkHttpClient() }
    private val gson by lazy { Gson() }

    /**
     * Text Search -> enrich with Details to get editorial summary (description), address, rating, photo.
     * Note: We keep UiPlace minimal to avoid breaking existing UI. Rich details can be fetched
     * on-demand via [fetchPlaceDetails].
     */
    suspend fun searchExplore(
        query: String,
        pageSize: Int = 20,
        regionCode: String = "ZA"
    ): List<UiPlace> = withContext(Dispatchers.IO) {
        val res = api.searchText(
            TextSearchRequest(
                textQuery = query,
                regionCode = regionCode,
                pageSize = pageSize
            )
        )

        coroutineScope {
            res.places.take(pageSize).map { basic: PlaceResult ->
                async {
                    val details: DetailsPlace? = basic.id?.let { fetchPlaceDetails(it) }

                    val photoName =
                        details?.photos?.firstOrNull()?.name
                            ?: basic.photos?.firstOrNull()?.name
                    val photoUrl = buildPhotoMediaUrl(photoName, apiKey, 900)

                    UiPlace(
                        id = details?.id
                            ?: basic.id
                            ?: basic.displayName?.text.orEmpty(),
                        title = details?.displayName?.text
                            ?: basic.displayName?.text.orEmpty(),
                        address = details?.formattedAddress ?: basic.formattedAddress,
                        rating = (details?.rating ?: basic.rating)?.toDouble(),
                        // Keep UiPlace minimal — details like reviewCount/phone/hours are fetched on-demand
                        lat = details?.location?.latitude ?: basic.location?.latitude,
                        lng = details?.location?.longitude ?: basic.location?.longitude,
                        photoUrl = photoUrl,
                        description = details?.editorialSummary?.overview?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    )
                }
            }.awaitAll()
        }
    }

    /** Public so fragments can build media URLs for carousel images. */
    fun buildPhotoMediaUrl(photoName: String?, key: String = apiKey, maxWidthPx: Int = 900): String? {
        if (photoName.isNullOrBlank()) return null
        val safe = photoName.trim('/') // e.g. places/PLACE_ID/photos/PHOTO_ID
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("places.googleapis.com")
            .addPathSegment("v1")
            .addPathSegments(safe)
            .addPathSegment("media")
            .addQueryParameter("maxWidthPx", maxWidthPx.toString())
            .addQueryParameter("key", key)
            .build()
        return url.toString()
    }

    /** Expose the web Places key for callers that need to build URLs themselves. */
    fun getWebPlacesKey(): String = apiKey

    // -------- Places Details call (OkHttp + Gson) --------

    /**
     * Fetch a single Place (v1) by resource id, e.g. "places/XXXX".
     * Includes phone + opening hours + photos for richer detail screens.
     */
    suspend fun fetchPlaceDetails(resourceId: String): DetailsPlace? = withContext(Dispatchers.IO) {
        val safeId = resourceId.trim('/') // "places/XXXXX"
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("places.googleapis.com")
            .addPathSegment("v1")
            .addPathSegments(safeId) // /v1/places/XXXXX
            .addQueryParameter(
                "fields",
                // Include phone + hours in addition to the basics
                "id,displayName,formattedAddress,editorialSummary,rating,userRatingCount," +
                        "photos,location,internationalPhoneNumber,regularOpeningHours"
            )
            .addQueryParameter("key", apiKey)
            .build()
        val req = Request.Builder().url(url).get().build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body?.string() ?: return@withContext null
            // For v1 Details, the response is the Place object itself.
            gson.fromJson(body, DetailsPlace::class.java)
        }
    }

    private fun readKeyFromManifest(ctx: Context, metaName: String): String {
        val pm = ctx.packageManager
        val appInfo: ApplicationInfo = if (Build.VERSION.SDK_INT >= 33) {
            pm.getApplicationInfo(
                ctx.packageName,
                PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(ctx.packageName, PackageManager.GET_META_DATA)
        }
        return appInfo.metaData?.getString(metaName).orEmpty()
            .also {
                require(it.isNotBlank()) { "Meta-data '$metaName' missing in AndroidManifest.xml" }
            }
    }
}


/* ---------- Details models (subset of Places v1) ---------- */

data class DetailsPlace(
    val id: String?,
    val displayName: DetailsDisplayName?,
    val formattedAddress: String?,
    val editorialSummary: DetailsEditorialSummary?,
    val rating: Float?,
    val userRatingCount: Int?,
    val photos: List<DetailsPhoto>?,
    val location: DetailsLocation?,
    val internationalPhoneNumber: String?,      // NEW
    val regularOpeningHours: DetailsOpeningHours? // NEW
)

data class DetailsDisplayName(val text: String?)
data class DetailsEditorialSummary(val overview: String?)
data class DetailsPhoto(val name: String?)
data class DetailsLocation(
    @SerializedName("latitude") val latitude: Double?,
    @SerializedName("longitude") val longitude: Double?
)

data class DetailsOpeningHours(
    val weekdayDescriptions: List<String>? // e.g., ["Mon: 9 – 18", "Tue: 9 – 18", ...]
)
