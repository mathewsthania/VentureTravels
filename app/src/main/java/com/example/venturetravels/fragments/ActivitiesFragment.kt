package com.example.venturetravels.fragments

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ActivitiesFragment : Fragment() {

    companion object {
        const val ARG_CITY_NAME = "cityName"
        private const val PAGE_SIZE = 12
        private const val STATE_CITY = "state_city"

        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_FAVORITES = "favorites"
    }

    private var cityName: String = "Paris"

    // Header / controls
    private var btnBack: View? = null
    private var tvCity: TextView? = null
    private var btnSort: LinearLayout? = null
    private var btnFilter: LinearLayout? = null

    // List + state
    private lateinit var rvActivities: RecyclerView
    private lateinit var activitiesAdapter: ActivitiesAdapter
    private var tvSeeAll: View? = null
    private var progress: ProgressBar? = null
    private var empty: View? = null

    // Data
    private lateinit var placesRepo: PlacesRepository
    private var loadJob: Job? = null

    // Favorites (same pattern as Home)
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val favIds = mutableSetOf<String>() // document ids = favKey(place)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cityName = savedInstanceState?.getString(STATE_CITY)
            ?: arguments?.getString(ARG_CITY_NAME)?.takeIf { !it.isNullOrBlank() }
                    ?: cityName
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_CITY, cityName)
        super.onSaveInstanceState(outState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_activities, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        placesRepo = PlacesRepository(requireContext().applicationContext)

        // Bind header / controls
        btnBack   = view.findViewById(R.id.btnBack)
        tvCity    = view.findViewById(R.id.txtCity)
        btnSort   = view.findViewById(R.id.btnSort)
        btnFilter = view.findViewById(R.id.btnFilter)

        tvCity?.text = cityName
        btnBack?.setOnClickListener { findNavController().popBackStack() }
        btnSort?.setOnClickListener { toast("Sort coming soon") }
        btnFilter?.setOnClickListener { toast("Filter coming soon") }

        // Bind list + states
        rvActivities = view.findViewById(R.id.rvActivities)
        progress     = view.findViewById(R.id.progressActivities)
        empty        = view.findViewById(R.id.emptyActivities)
        tvSeeAll     = view.findViewById(R.id.tvSeeAllActivities)

        activitiesAdapter = ActivitiesAdapter(
            onItemClick = { item -> openInMaps(item) },
            isFavorite = { p -> favIds.contains(favKey(p)) },
            onHeartClick = { p -> toggleFavorite(p) }
        )
        rvActivities.apply {
            layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
            adapter = activitiesAdapter
        }

        tvSeeAll?.setOnClickListener {
            Toast.makeText(requireContext(), "Show full Activities list (coming soon)", Toast.LENGTH_SHORT).show()
        }
        empty?.setOnClickListener { loadActivities() } // quick retry

        // listen to favorites for THIS city
        attachFavoritesListener()

        loadActivities()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        loadJob?.cancel()
        rvActivities.adapter = null // avoid leaking the view
    }

    // ---------- Data ----------

    private fun loadActivities() {
        setLoading(true)
        showEmpty(false)
        activitiesAdapter.submit(emptyList())

        loadJob?.cancel()
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val results = withContext(Dispatchers.IO) {
                    placesRepo.searchExplore("things to do in $cityName", pageSize = PAGE_SIZE)
                }
                activitiesAdapter.submit(reorderWithFavorites(results))
                showEmpty(results.isEmpty())
                if (results.isNotEmpty()) rvActivities.scrollToPosition(0)
            } catch (e: Exception) {
                e.printStackTrace()
                toast(e.localizedMessage ?: "Failed to load activities")
                showEmpty(activitiesAdapter.itemCount == 0)
            } finally {
                setLoading(false)
            }
        }
    }

    private fun reorderWithFavorites(items: List<UiPlace>): List<UiPlace> {
        return items.sortedWith(
            compareByDescending<UiPlace> { favIds.contains(favKey(it)) }
                .thenBy { it.title?.lowercase(Locale.getDefault()) ?: "" }
        )
    }

    // ---------- Favorites (Firestore) ----------

    private fun attachFavoritesListener() {
        val uid = auth.currentUser?.uid ?: return
        db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES)
            .whereEqualTo("area", cityName)
            .addSnapshotListener { snap, _ ->
                val docs = snap?.documents.orEmpty()
                favIds.clear()
                favIds.addAll(docs.map { it.id })

                // Refresh order + heart states
                val current = activitiesAdapter.itemsSnapshot()
                if (current.isNotEmpty()) {
                    activitiesAdapter.submit(reorderWithFavorites(current))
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
                "source" to "activities"
            )
            favRef.set(payload).addOnFailureListener { toast("Couldn't save favorite") }
            favIds.add(key) // optimistic
        }
        // Reorder immediately; listener will sync
        activitiesAdapter.submit(reorderWithFavorites(activitiesAdapter.itemsSnapshot()))
    }

    private fun favKey(p: UiPlace): String {
        p.id?.let { if (it.isNotBlank()) return it }
        val raw = (p.title + "|" + (p.address ?: "")).lowercase(Locale.getDefault())
        return raw.hashCode().toString()
    }

    // ---------- UI helpers ----------

    private fun setLoading(loading: Boolean) {
        progress?.isVisible = loading
        rvActivities.alpha = if (loading) 0.6f else 1f
    }

    private fun showEmpty(isEmpty: Boolean) {
        empty?.isVisible = isEmpty
        rvActivities.isVisible = !isEmpty
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    /** Open an activity item in Google Maps (prefers lat/lng; falls back to text query). */
    private fun openInMaps(item: UiPlace) {
        val label = Uri.encode(item.title)
        val addr  = Uri.encode(item.address ?: "")
        val q = if (!addr.isNullOrEmpty()) "$label $addr" else "$label $cityName"

        val uri = if (item.lat != null && item.lng != null) {
            Uri.parse("geo:${item.lat},${item.lng}?q=$q")
        } else {
            Uri.parse("geo:0,0?q=$q")
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }

    // ---------- Adapter ----------

    private class ActivitiesAdapter(
        private val onItemClick: (UiPlace) -> Unit,
        private val isFavorite: (UiPlace) -> Boolean,
        private val onHeartClick: (UiPlace) -> Unit
    ) : RecyclerView.Adapter<ActivitiesAdapter.ActivityVH>() {

        private var items: List<UiPlace> = emptyList()

        init { setHasStableIds(true) }

        class ActivityVH(v: View) : RecyclerView.ViewHolder(v) {
            val image: ImageView = v.findViewById(R.id.ivPlaceImage)
            val title: TextView  = v.findViewById(R.id.tvPlaceTitle)
            // Optional heart in item_place_card (if present):
            val heart: ImageView? = v.findViewById(R.id.ivFav)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_place_card, parent, false)
            return ActivityVH(v)
        }

        override fun onBindViewHolder(h: ActivityVH, position: Int) {
            val item = items[position]
            h.title.text = item.title

            val src = item.photoUrl
            if (src.isNullOrBlank()) {
                h.image.setImageResource(R.drawable.placeholder_image)
            } else {
                Glide.with(h.image.context)
                    .load(src)
                    .placeholder(R.drawable.placeholder_image)
                    .centerCrop()
                    .into(h.image)
            }

            // Heart behavior (if the view exists in this card layout)
            h.heart?.let { heart ->
                heart.isSelected = isFavorite(item) // selector (filled when selected)
                heart.setOnClickListener {
                    // little bounce
                    heart.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90).withEndAction {
                        heart.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                    }.start()
                    onHeartClick(item)
                }
            }

            h.itemView.setOnClickListener { onItemClick(item) }
        }

        override fun getItemCount(): Int = items.size

        override fun getItemId(position: Int): Long {
            val id = items[position].id
            return (id?.hashCode() ?: items[position].title.hashCode()).toLong()
        }

        fun submit(newItems: List<UiPlace>) {
            val oldItems = items
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = oldItems.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(oldPos: Int, newPos: Int) =
                    oldItems[oldPos].id == newItems[newPos].id
                override fun areContentsTheSame(oldPos: Int, newPos: Int) =
                    oldItems[oldPos] == newItems[newPos]
            })
            items = newItems
            diff.dispatchUpdatesTo(this)
        }

        fun itemsSnapshot(): List<UiPlace> = items.toList()
    }
}
