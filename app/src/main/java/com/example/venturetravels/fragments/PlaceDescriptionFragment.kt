package com.example.venturetravels.fragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.text.util.LinkifyCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.repo.PlacesRepository
import com.example.venturetravels.repo.OpenAIRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlaceDescriptionFragment : Fragment() {

    private lateinit var repo: PlacesRepository

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_place_description, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = PlacesRepository(requireContext().applicationContext)

        // ---- Views from your layout ----
        val tvTitle       = view.findViewById<TextView>(R.id.textView14)
        val tvRatingStars = view.findViewById<TextView>(R.id.tvRatingStars)
        val tvOverview    = view.findViewById<TextView>(R.id.textView21)
        val tvHighlights  = view.findViewById<TextView>(R.id.textView23)
        val tvHours       = view.findViewById<TextView>(R.id.textView29)
        val tvAddress     = view.findViewById<TextView>(R.id.textView88)
        val tvPhone       = view.findViewById<TextView>(R.id.textView80)
        val tvReviews     = view.findViewById<TextView>(R.id.textView45)

        val ivCarousel1   = view.findViewById<ImageView?>(R.id.ivCarousel1)
        val ivCarousel2   = view.findViewById<ImageView?>(R.id.ivCarousel2)
        val ivCarousel3   = view.findViewById<ImageView?>(R.id.ivCarousel3)

        val ivBack        = view.findViewById<ImageView>(R.id.imageView8)
        ivBack.setOnClickListener { findNavController().navigateUp() }

        // ---- Args (from list click) ----
        val args = requireArguments()
        val placeId     = args.getString("arg_place_id") // e.g. "places/XXXX"
        val title       = args.getString("arg_title") ?: "Unknown place"
        val description = args.getString("arg_desc")
        val address     = args.getString("arg_address")
        val phone       = args.getString("arg_phone")
        val hours       = args.getString("arg_hours")
        val rating      = args.getDouble("arg_rating", 0.0)
        val reviewCount = args.getInt("arg_review_count", 0)
        val photo1      = args.getString("arg_photo1")
        val photo2      = args.getString("arg_photo2")
        val photo3      = args.getString("arg_photo3")

        // ---- Initial bind (fast) ----
        tvTitle.text = title
        tvRatingStars.text = buildStars(rating)
        tvReviews.text = if (reviewCount > 0) "${format1dp(rating)} Stars ($reviewCount reviews)" else "No reviews yet"
        tvAddress.text = address ?: "Not available"
        tvPhone.text = phone ?: "Not available"
        tvHours.text = hours ?: "Not available"
        tvOverview.text = description ?: "Loading…"
        tvHighlights.text = if (description.isNullOrBlank()) "Loading…" else description

        loadInto(ivCarousel1, photo1)
        loadInto(ivCarousel2, photo2)
        loadInto(ivCarousel3, photo3)

        // ---- Enrich missing bits from Places + AI ----
        if (!placeId.isNullOrBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                val details = withContext(Dispatchers.IO) { repo.fetchPlaceDetails(placeId) }
                if (details != null) {
                    val addr = details.formattedAddress ?: address
                    val phoneStr = details.internationalPhoneNumber ?: phone
                    val ratingF = details.rating?.toDouble() ?: rating
                    val count = details.userRatingCount ?: reviewCount
                    val hrs = details.regularOpeningHours?.weekdayDescriptions?.joinToString("\n")
                        ?: hours

                    tvAddress.text = addr ?: "Not available"
                    tvPhone.text = phoneStr ?: "Not available"
                    tvHours.text = if (!hrs.isNullOrBlank()) hrs else "Not available"
                    tvRatingStars.text = buildStars(ratingF)
                    tvReviews.text = if (count > 0) "${format1dp(ratingF)} Stars ($count reviews)" else "No reviews yet"

                    // Carousel images from Places (fallback to passed photos)
                    val key = repo.getWebPlacesKey()
                    val urls = details.photos.orEmpty().take(3).map { p ->
                        repo.buildPhotoMediaUrl(p.name, key, 900)
                    }
                    loadInto(ivCarousel1, urls.getOrNull(0) ?: photo1)
                    loadInto(ivCarousel2, urls.getOrNull(1) ?: photo2)
                    loadInto(ivCarousel3, urls.getOrNull(2) ?: photo3)

                    // Overview: prefer editorial summary; otherwise ask AI
                    val editorial = details.editorialSummary?.overview?.trim()
                    if (!editorial.isNullOrBlank()) {
                        tvOverview.text = editorial
                    }

                    if (tvOverview.text.isNullOrBlank() || tvHighlights.text == "Loading…") {
                        enrichWithAI(
                            title = tvTitle.text.toString(),
                            address = tvAddress.text.toString(),
                            snippet = editorial ?: description.orEmpty(),
                            onOverview = { tvOverview.text = it },
                            onHighlights = { tvHighlights.text = it }
                        )
                    }
                } else {
                    // No details: still try AI using what we already have
                    enrichWithAI(
                        title = tvTitle.text.toString(),
                        address = tvAddress.text.toString(),
                        snippet = description.orEmpty(),
                        onOverview = { tvOverview.text = it },
                        onHighlights = { tvHighlights.text = it }
                    )
                }
            }
        } else {
            // No placeId available: only AI enrichment from the snippet we have
            enrichWithAI(
                title = tvTitle.text.toString(),
                address = tvAddress.text.toString(),
                snippet = description.orEmpty(),
                onOverview = { tvOverview.text = it },
                onHighlights = { tvHighlights.text = it }
            )
        }

        // Phone tap to dial
        tvPhone.setOnClickListener {
            val num = tvPhone.text?.toString()?.trim().orEmpty()
            if (num.isNotBlank() && num != "Not available") {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")))
            }
        }
        LinkifyCompat.addLinks(tvPhone, android.text.util.Linkify.PHONE_NUMBERS)
    }

    // --- Helpers ---

    private fun loadInto(iv: ImageView?, url: String?) {
        if (iv == null || url.isNullOrBlank()) return
        Glide.with(iv.context)
            .load(url)
            .centerCrop()
            .placeholder(R.drawable.placeholder_image)
            .into(iv)
    }

    private fun buildStars(r: Double): String {
        val clamped = r.coerceIn(0.0, 5.0)
        val full = clamped.toInt()
        val half = if (clamped - full >= 0.5) 1 else 0
        val empty = 5 - full - half
        return "★".repeat(full) + (if (half == 1) "⯪" else "") + "☆".repeat(empty)
    }

    private fun format1dp(v: Double) = String.format("%.1f", v)

    private fun enrichWithAI(
        title: String,
        address: String,
        snippet: String,
        onOverview: (String) -> Unit,
        onHighlights: (String) -> Unit
    ) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val ai = OpenAIRepository()
                val result = withContext(Dispatchers.IO) {
                    ai.generatePlaceOverviewAndHighlights(
                        title = title,
                        address = address,
                        snippet = snippet
                    )
                }
                onOverview(result.overview.ifBlank { "Overview not available." })
                onHighlights(
                    result.highlights.ifBlank { "• Must-see: —\n• Tip: —" }
                )
            } catch (_: Exception) {
                onOverview("Overview not available.")
                onHighlights("• Highlights not available.")
            }
        }
    }
}
