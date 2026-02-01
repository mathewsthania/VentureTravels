package com.example.venturetravels.fragments

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.repo.PlacesRepository
import com.example.venturetravels.repo.UiPlace
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

class PlacesToVisitFragment : Fragment() {

    private var cityName: String = "Paris"

    // Views
    private var txtCity: TextView? = null
    private var btnBack: LinearLayout? = null
    private var btnSort: View? = null
    private var btnFilter: View? = null
    private var rv: RecyclerView? = null
    private var progress: ProgressBar? = null
    private var emptyState: View? = null

    private lateinit var repo: PlacesRepository
    private lateinit var adapter: VisitAdapter

    // Firebase (same pattern as Home)
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val favIds = mutableSetOf<String>() // favorites doc ids (favKey)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = arguments
        cityName = b?.getString("cityName")
            ?: b?.getString("arg_area")
                    ?: "Paris"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_places_to_visit, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind
        txtCity    = view.findViewById(R.id.txtCity)
        btnBack    = view.findViewById(R.id.btnBack)
        btnSort    = view.findViewById(R.id.btnSort)
        btnFilter  = view.findViewById(R.id.btnFilter)
        rv         = view.findViewById(R.id.rvPlacesVisit)
        progress   = view.findViewById(R.id.progressVisit)
        emptyState = view.findViewById(R.id.emptyVisit)

        txtCity?.text = cityName

        btnBack?.setOnClickListener { requireActivity().onBackPressedDispatcher.onBackPressed() }
        btnSort?.setOnClickListener { toast("Sort coming soon") }
        btnFilter?.setOnClickListener { toast("Filter coming soon") }

        // Repo + list
        repo = PlacesRepository(requireContext().applicationContext)
        adapter = VisitAdapter(
            onItemClick = { openInGoogleMaps(it) },
            isFavorite = { place -> favIds.contains(favKey(place)) },
            onHeartClick = { place -> toggleFavorite(place) }
        )

        rv?.layoutManager = LinearLayoutManager(requireContext())
        rv?.adapter = adapter

        // Favorites listener (only current city)
        attachFavoritesListener()

        loadAttractions()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        rv?.adapter = null
    }

    private fun loadAttractions() {
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val results = withContext(Dispatchers.IO) {
                    repo.searchExplore("tourist attractions in $cityName", pageSize = 25)
                }
                adapter.submit(reorderWithFavorites(results, favIds))
                emptyState?.isVisible = results.isEmpty()
            } catch (e: Exception) {
                e.printStackTrace()
                toast(e.localizedMessage ?: "Failed to load attractions")
                emptyState?.isVisible = true
            } finally {
                setLoading(false)
            }
        }
    }

    private fun reorderWithFavorites(items: List<UiPlace>, favorites: Set<String>): List<UiPlace> {
        return items.sortedWith(
            compareByDescending<UiPlace> { favorites.contains(favKey(it)) }
                .thenBy { it.title?.lowercase(Locale.getDefault()) ?: "" }
        )
    }

    // -------------------- Favorites (Firestore, like Home) --------------------

    private fun attachFavoritesListener() {
        val uid = auth.currentUser?.uid ?: return
        db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES)
            .whereEqualTo("area", cityName)
            .addSnapshotListener { snap, _ ->
                val docs = snap?.documents.orEmpty()
                favIds.clear()
                favIds.addAll(docs.map { it.id })

                // Reorder list using the new fav set
                val current = adapter.itemsSnapshot()
                if (current.isNotEmpty()) {
                    adapter.submit(reorderWithFavorites(current, favIds))
                } else {
                    // no items yet; loadAttractions() will handle it
                }
            }
    }

    private fun toggleFavorite(place: UiPlace) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            toast("Sign in to save favorites")
            return
        }
        val key = favKey(place)
        val favRef = db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES).document(key)

        if (favIds.contains(key)) {
            favRef.delete().addOnFailureListener { toast("Couldn't remove favorite") }
            favIds.remove(key) // optimistic
        } else {
            val payload = mapOf(
                "title" to place.title,
                "address" to (place.address ?: ""),
                "photoUrl" to (place.photoUrl ?: ""),
                "lat" to (place.lat ?: 0.0),
                "lng" to (place.lng ?: 0.0),
                "area" to cityName,
                "source" to "places_to_visit"
            )
            favRef.set(payload).addOnFailureListener { toast("Couldn't save favorite") }
            favIds.add(key) // optimistic
        }

        // Optimistic re-order
        adapter.submit(reorderWithFavorites(adapter.itemsSnapshot(), favIds))
    }

    private fun favKey(p: UiPlace): String {
        p.id?.let { if (it.isNotBlank()) return it }
        val raw = (p.title + "|" + (p.address ?: "")).lowercase(Locale.getDefault())
        return raw.hashCode().toString()
    }

    // -------------------- Maps open ------------------------------------------

    private fun openInGoogleMaps(item: UiPlace) {
        val label = item.title?.takeIf { it.isNotBlank() } ?: item.address ?: cityName
        val encodedLabel = URLEncoder.encode(label, StandardCharsets.UTF_8.name())

        val gmmUri: Uri = when {
            item.lat != null && item.lng != null -> {
                val lat = item.lat
                val lng = item.lng
                Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
            }
            else -> {
                val query = when {
                    !item.address.isNullOrBlank() -> item.address
                    !item.title.isNullOrBlank() -> "${item.title} $cityName"
                    else -> cityName
                }
                val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
                Uri.parse("geo:0,0?q=$encodedQuery")
            }
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW, gmmUri).apply {
                setPackage("com.google.android.apps.maps")
            }
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) { }

        try {
            startActivity(Intent(Intent.ACTION_VIEW, gmmUri))
            return
        } catch (_: ActivityNotFoundException) { }

        val browserUri = if (item.lat != null && item.lng != null) {
            Uri.parse("https://www.google.com/maps/search/?api=1&query=${item.lat},${item.lng}")
        } else {
            Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedLabel")
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, browserUri))
        } catch (e: Exception) {
            toast("No app found to open Maps.")
        }
    }

    private fun setLoading(isLoading: Boolean) {
        progress?.isVisible = isLoading
        rv?.alpha = if (isLoading) 0.6f else 1f
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    // -------------------- Adapter --------------------------------------------

    private class VisitAdapter(
        private val onItemClick: (UiPlace) -> Unit,
        private val isFavorite: (UiPlace) -> Boolean,
        private val onHeartClick: (UiPlace) -> Unit
    ) : RecyclerView.Adapter<VisitAdapter.VH>() {

        private var items: List<UiPlace> = emptyList()

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv = v.findViewById<android.widget.ImageView>(R.id.ivPlaceImage)
            val tvTitle = v.findViewById<TextView>(R.id.tvPlaceTitle)
            val tvStars = v.findViewById<TextView>(R.id.tvStars)
            val tvDesc  = v.findViewById<TextView>(R.id.tvPlaceDesc)
            val tvAddr  = v.findViewById<TextView>(R.id.tvPlaceAddress)
            val ivHeart = v.findViewById<android.widget.ImageView>(R.id.ivHeart)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_place_visit_card, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val item = items[position]

            h.tvTitle.text = item.title
            val desc = item.description?.takeIf { it.isNotBlank() } ?: ""
            h.tvDesc.text  = if (desc.isBlank()) " " else desc
            h.tvAddr.text  = item.address ?: ""

            val rating = (item.rating ?: 0.0).coerceIn(0.0, 5.0)
            h.tvStars.text = buildStars(rating)

            val src = item.photoUrl
            if (src.isNullOrBlank()) {
                h.iv.setImageResource(R.drawable.placeholder_image)
            } else {
                Glide.with(h.iv.context)
                    .load(src)
                    .placeholder(R.drawable.placeholder_image)
                    .centerCrop()
                    .into(h.iv)
            }

            // Heart uses state_selected selector (like Home)
            val fav = isFavorite(item)
            h.ivHeart.isSelected = fav
            h.ivHeart.contentDescription = if (fav) "Favorite" else "Add to favorites"

            // Interactions
            h.itemView.setOnClickListener { onItemClick(item) }
            h.iv.setOnClickListener { onItemClick(item) }
            h.ivHeart.setOnClickListener {
                h.ivHeart.animate().scaleX(1.12f).scaleY(1.12f).setDuration(100).withEndAction {
                    h.ivHeart.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                }.start()
                onHeartClick(item)
            }
        }

        override fun getItemCount(): Int = items.size

        fun submit(newItems: List<UiPlace>) {
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = items.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(o: Int, n: Int) =
                    items[o].id == newItems[n].id
                override fun areContentsTheSame(o: Int, n: Int) =
                    items[o] == newItems[n]
            })
            items = newItems
            diff.dispatchUpdatesTo(this)
        }

        fun itemsSnapshot(): List<UiPlace> = items.toList()

        private fun buildStars(r: Double): String {
            val full = r.toInt().coerceIn(0, 5)
            val empty = 5 - full
            return "★".repeat(full) + "☆".repeat(empty)
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_FAVORITES = "favorites"
    }
}
