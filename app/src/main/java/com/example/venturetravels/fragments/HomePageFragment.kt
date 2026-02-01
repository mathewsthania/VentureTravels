package com.example.venturetravels.fragments

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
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
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class HomePageFragment : Fragment() {

    private lateinit var tvUserName: TextView

    // Search (supports SearchView or EditText with the same id)
    private var searchViewCompat: androidx.appcompat.widget.SearchView? = null
    private var searchEdit: EditText? = null

    // Tiles
    private var tileWeather: LinearLayout? = null
    private var tileConverter: LinearLayout? = null
    private var tileChecklist: LinearLayout? = null
    private var tileItinerary: LinearLayout? = null
    private var tileOffline: LinearLayout? = null

    // Favorites row (re-using "saved trips" strip)
    private var rvSaved: RecyclerView? = null
    private var savedProgress: View? = null
    private var emptySaved: View? = null
    private lateinit var favoritesAdapter: FavoritesAdapter

    // AI suggestions
    private var tvAiHeader: TextView? = null
    private var rvAi: RecyclerView? = null
    private var progress: View? = null
    private var emptyState: View? = null
    private lateinit var aiAdapter: HomePlaceAdapter
    private lateinit var placesRepo: PlacesRepository
    private var suggestionsJob: Job? = null
    private var currentArea: String = ""   // no default city

    // Location
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    // Firebase
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    // Favorites cache for hearts on the home suggestions row
    private val favIds = mutableSetOf<String>()

    // Permission launcher for location
    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchCityAndLoadSuggestions()
        } else {
            // No fallback – just inform the user
            toast("Location permission denied – enable it in Settings to see nearby picks.")
            tvAiHeader?.text = "AI picks near you"
            emptyState?.isVisible = true
            aiAdapter.submit(emptyList())
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home_page, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        placesRepo = PlacesRepository(requireContext().applicationContext)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())

        tvUserName = view.findViewById(R.id.textView5)

        // ---- Bind search input safely (SearchView or EditText) ----
        val rawSearch = view.findViewById<View>(R.id.searchView)
        when (rawSearch) {
            is androidx.appcompat.widget.SearchView -> {
                searchViewCompat = rawSearch
                rawSearch.queryHint =
                    "Search places, e.g. 'Paris' or 'pizza in Rome'"
                rawSearch.setOnQueryTextListener(object :
                    androidx.appcompat.widget.SearchView.OnQueryTextListener {
                    override fun onQueryTextSubmit(query: String?): Boolean {
                        handleQuerySubmit(query?.trim().orEmpty())
                        rawSearch.clearFocus()
                        return true
                    }

                    override fun onQueryTextChange(newText: String?) = false
                })
            }

            is EditText -> {
                searchEdit = rawSearch
                rawSearch.hint = "Search places, e.g. 'Paris' or 'pizza in Rome'"
                rawSearch.setOnEditorActionListener { v, actionId, event ->
                    val pressedEnter =
                        event?.keyCode == KeyEvent.KEYCODE_ENTER &&
                                event.action == KeyEvent.ACTION_DOWN
                    val isImeSubmit =
                        actionId == EditorInfo.IME_ACTION_SEARCH ||
                                EditorInfo.IME_ACTION_DONE == actionId
                    if (pressedEnter || isImeSubmit) {
                        handleQuerySubmit(v.text.toString().trim())
                        true
                    } else false
                }
            }
        }

        // Tiles
        tileWeather = view.findViewById(R.id.tileWeather)
        tileConverter = view.findViewById(R.id.tileConverter)
        tileChecklist = view.findViewById(R.id.tileChecklist)
        tileItinerary = view.findViewById(R.id.tileItinerary)
        tileOffline = view.findViewById(R.id.tileOffline)

        tileWeather?.setOnClickListener { findNavController().navigate(R.id.weatherForecastFragment) }
        tileConverter?.setOnClickListener { findNavController().navigate(R.id.currencyConverterFragment) }
        tileChecklist?.setOnClickListener { findNavController().navigate(R.id.PackingChecklistFragment) }

        tileItinerary?.setOnClickListener {
            findNavController().navigate(R.id.nav_travel)
        }

        tileOffline?.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Offline Maps is coming soon. You’ll be able to download areas and navigate without internet.",
                Toast.LENGTH_LONG
            ).show()
        }

        // ---------- Favorites row (under Saved Trips section) ----------
        rvSaved = view.findViewById(R.id.rvSavedTrips)
        savedProgress = view.findViewById(R.id.progressSaved)
        emptySaved = view.findViewById(R.id.emptySaved)

        rvSaved?.let {
            favoritesAdapter = FavoritesAdapter(
                onClick = { fav -> openFavoriteInMaps(fav) },
                onRemove = { fav -> removeFavorite(fav) }
            )
            it.layoutManager =
                LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
            it.adapter = favoritesAdapter
            loadFavoritesForRow()
        }

        // AI suggestions binds
        rvAi = view.findViewById(R.id.rvHomeSuggestions)
        tvAiHeader = view.findViewById(R.id.tvAiHeader)
        progress = view.findViewById(R.id.progressHome)
        emptyState = view.findViewById(R.id.emptyHome)

        // neutral default header instead of a fixed city
        tvAiHeader?.text = "AI picks near you"

        // Greeting
        val user = auth.currentUser
        val niceName = when {
            !user?.displayName.isNullOrBlank() -> user!!.displayName!!
            !user?.email.isNullOrBlank() -> user!!.email!!.substringBefore('@')
            else -> "traveler"
        }.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        tvUserName.text = "$niceName!"

        // Home suggestions: adapter + favorites hearts
        if (rvAi != null) {
            aiAdapter = HomePlaceAdapter(
                onItemClick = { item ->
                    findNavController().navigate(
                        R.id.action_nav_home_to_exploreFragment,
                        bundleOf("q" to item.title, "city" to currentArea)
                    )
                },
                isFavorite = { place -> favIds.contains(favKey(place)) },
                onHeartClick = { place -> toggleFavorite(place) }
            )
            rvAi!!.layoutManager =
                LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
            rvAi!!.adapter = aiAdapter

            // Listen for favorites (keeps hearts in sync) and also refresh the row
            attachFavoritesListener(refreshRow = { loadFavoritesForRow() })

            startLocationBasedSuggestions()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        suggestionsJob?.cancel()
        rvSaved?.adapter = null
        rvAi?.adapter = null
    }

    // -------------------- Location-based suggestions --------------------------

    private fun startLocationBasedSuggestions() {
        val ctx = context ?: return
        val permission = Manifest.permission.ACCESS_COARSE_LOCATION

        if (ContextCompat.checkSelfPermission(ctx, permission) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            fetchCityAndLoadSuggestions()
        } else {
            locationPermissionLauncher.launch(permission)
        }
    }

    private fun fetchCityAndLoadSuggestions() {
        val ctx = context ?: return

        // Extra safety to avoid SecurityException
        val hasPermission = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            toast("Location permission not granted – enable it to see nearby AI picks.")
            tvAiHeader?.text = "AI picks near you"
            emptyState?.isVisible = true
            aiAdapter.submit(emptyList())
            return
        }

        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location == null) {
                        toast("Could not get your location – please try again.")
                        tvAiHeader?.text = "AI picks near you"
                        emptyState?.isVisible = true
                        aiAdapter.submit(emptyList())
                        return@addOnSuccessListener
                    }

                    // Reverse geocode on background thread
                    viewLifecycleOwner.lifecycleScope.launch {
                        val areaName = withContext(Dispatchers.IO) {
                            try {
                                val geocoder = Geocoder(requireContext(), Locale.getDefault())
                                @Suppress("DEPRECATION")
                                val list = geocoder.getFromLocation(
                                    location.latitude,
                                    location.longitude,
                                    1
                                )
                                val addr = list?.firstOrNull() ?: return@withContext null

                                // Fine-grained pieces
                                val suburbOrTown = addr.subLocality       // e.g. "Athlone"
                                val city = addr.locality                  // e.g. "Cape Town"
                                val feature = addr.featureName            // street / POI, sometimes village name
                                val district = addr.subAdminArea          // e.g. "eThekwini"
                                val province = addr.adminArea             // e.g. "Western Cape"
                                val country = addr.countryName

                                // Prefer: subLocality + locality (e.g. "Athlone, Cape Town")
                                val smallArea = when {
                                    !suburbOrTown.isNullOrBlank() && !city.isNullOrBlank() ->
                                        "$suburbOrTown, $city"
                                    !suburbOrTown.isNullOrBlank() ->
                                        suburbOrTown
                                    !city.isNullOrBlank() && !feature.isNullOrBlank()
                                            && !feature.equals(city, ignoreCase = true) ->
                                        // e.g. "Hout Bay, Cape Town"
                                        "$feature, $city"
                                    !city.isNullOrBlank() ->
                                        city
                                    !feature.isNullOrBlank() ->
                                        feature
                                    else -> null
                                }

                                // If we *still* don't have something nice, fall back to larger area
                                val largerArea = listOfNotNull(
                                    district,
                                    province,
                                    country
                                ).firstOrNull()

                                smallArea ?: largerArea
                            } catch (e: Exception) {
                                null
                            }
                        }

                        if (areaName.isNullOrBlank()) {
                            currentArea = ""
                            toast("Couldn't detect your town – please search manually.")
                            tvAiHeader?.text = "AI picks near you"
                            emptyState?.isVisible = true
                            aiAdapter.submit(emptyList())
                        } else {
                            currentArea = areaName
                            toast("Showing picks near $currentArea")
                            runAiSuggestions(currentArea)
                        }
                    }
                }
                .addOnFailureListener {
                    toast("Location error – please try again.")
                    tvAiHeader?.text = "AI picks near you"
                    emptyState?.isVisible = true
                    aiAdapter.submit(emptyList())
                }
        } catch (se: SecurityException) {
            // Permission might have been revoked between checks
            toast("Location permission missing – enable it to see nearby AI picks.")
            tvAiHeader?.text = "AI picks near you"
            emptyState?.isVisible = true
            aiAdapter.submit(emptyList())
        }
    }

    // -------------------- Query handling (shared) ------------------------------
    private fun handleQuerySubmit(q: String) {
        if (q.isEmpty()) {
            toast("Type something to search")
            return
        }
        val cityGuess = extractCityGuess(q)
        val args = if (cityGuess != null) bundleOf("q" to q, "city" to cityGuess)
        else bundleOf("q" to q)

        cityGuess?.let {
            currentArea = it
            runAiSuggestions(currentArea)
        }

        findNavController().navigate(R.id.action_nav_home_to_exploreFragment, args)
    }

    // -------------------- Favorites row data -----------------------------------
    private fun loadFavoritesForRow() {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            showFavorites(emptyList())
            return
        }
        setSavedLoading(true)

        db.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_FAVORITES)
            .orderBy("title", Query.Direction.ASCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { snap ->
                val items = snap.documents.map { d ->
                    UiFavorite(
                        id = d.id,
                        title = d.getString("title").orEmpty(),
                        address = d.getString("address").orEmpty(),
                        photoUrl = d.getString("photoUrl").orEmpty(),
                        lat = d.getDouble("lat"),
                        lng = d.getDouble("lng"),
                        area = d.getString("area").orEmpty()
                    )
                }
                showFavorites(items)
            }
            .addOnFailureListener { e ->
                e.printStackTrace()
                toast(e.localizedMessage ?: "Failed to load favorites")
                showFavorites(emptyList())
            }
    }

    private fun showFavorites(items: List<UiFavorite>) {
        favoritesAdapter.submit(items)
        emptySaved?.isVisible = items.isEmpty()
        rvSaved?.isVisible = items.isNotEmpty()
        setSavedLoading(false)
    }

    private fun setSavedLoading(loading: Boolean) {
        savedProgress?.isVisible = loading
        rvSaved?.alpha = if (loading) 0.6f else 1f
    }

    // -------------------- Favorites (for Home suggestions hearts) -------------
    private fun attachFavoritesListener(refreshRow: (() -> Unit)? = null) {
        val uid = auth.currentUser?.uid ?: return
        db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES)
            .addSnapshotListener { snap, _ ->
                val docs = snap?.documents.orEmpty()
                favIds.clear()
                favIds.addAll(docs.map { it.id })
                if (::aiAdapter.isInitialized) {
                    aiAdapter.notifyDataSetChanged() // refresh heart states
                }
                // keep the favorites row in sync too
                refreshRow?.invoke()
            }
    }

    /** Toggle favorite from AI picks (uses computed key). */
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
            // Remove favorite
            favRef.delete().addOnFailureListener { toast("Couldn't remove favorite") }
        } else {
            // Add favorite
            val payload = mapOf(
                "title" to place.title,
                "address" to (place.address ?: ""),
                "photoUrl" to (place.photoUrl ?: ""),
                "lat" to (place.lat ?: 0.0),
                "lng" to (place.lng ?: 0.0),
                "area" to currentArea,
                "source" to "home"
            )
            favRef.set(payload).addOnFailureListener { toast("Couldn't save favorite") }
        }
    }

    /** Remove a favorite directly from the favorites row (doc id already known). */
    private fun removeFavorite(fav: UiFavorite) {
        val uid = auth.currentUser?.uid ?: run {
            toast("Sign in to manage favorites")
            return
        }
        // Optimistic UI remove
        favoritesAdapter.removeById(fav.id)
        toggleEmptyFavoritesVisibility()

        db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES).document(fav.id)
            .delete()
            .addOnFailureListener {
                // Roll back on failure
                favoritesAdapter.insertAt(0, fav)
                toggleEmptyFavoritesVisibility()
                toast("Couldn't remove favorite")
            }
    }

    private fun toggleEmptyFavoritesVisibility() {
        val isEmpty = favoritesAdapter.itemCount == 0
        emptySaved?.isVisible = isEmpty
        rvSaved?.isVisible = !isEmpty
    }

    private fun favKey(p: UiPlace): String {
        p.id?.let { if (it.isNotBlank()) return it }
        val raw = (p.title + "|" + (p.address ?: "")).lowercase(Locale.getDefault())
        return raw.hashCode().toString()
    }

    // -------------------- AI suggestions -------------------------------------
    private fun runAiSuggestions(area: String) {
        if (area.isBlank()) {
            // No city/town, so don't call the API
            tvAiHeader?.text = "AI picks near you"
            emptyState?.isVisible = true
            aiAdapter.submit(emptyList())
            return
        }

        setLoading(true)
        aiAdapter.submit(emptyList())
        emptyState?.isVisible = false

        suggestionsJob?.cancel()
        suggestionsJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val query = "best places to visit and eat in $area"
                val results = withContext(Dispatchers.IO) {
                    placesRepo.searchExplore(query, pageSize = MAX_RESULTS_HOME)
                }
                aiAdapter.submit(results)
                emptyState?.isVisible = results.isEmpty()
                tvAiHeader?.text = "AI picks for $area"
            } catch (e: Exception) {
                e.printStackTrace()
                toast(e.localizedMessage ?: "Could not load suggestions")
                emptyState?.isVisible = aiAdapter.itemCount == 0
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        progress?.isVisible = loading
        rvAi?.alpha = if (loading) 0.6f else 1f
    }

    // -------------------- Helpers --------------------------------------------
    private fun extractCityGuess(q: String): String? {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.getDefault())

        val inIdx = lower.lastIndexOf(" in ")
        if (inIdx >= 0 && inIdx + 4 < lower.length) {
            val afterIn = trimmed.substring(inIdx + 4).trim()
            return afterIn.substringBefore(',').trim().takeIf { it.isNotBlank() }?.title()
        }
        if (trimmed.contains(",")) {
            return trimmed.substringBefore(',').trim().takeIf { it.isNotBlank() }?.title()
        }
        val tokens = trimmed.split(' ').filter { it.isNotBlank() }
        if (tokens.size <= 3) return trimmed.title()
        return null
    }

    private fun String.title(): String =
        replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

    private fun toast(msg: String) {
        val ctx = context ?: return
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    // Open a favorite in Google Maps
    private fun openFavoriteInMaps(item: UiFavorite) {
        val label = Uri.encode(item.title.ifBlank { "Pinned place" })
        val encodedAddr = Uri.encode(item.address ?: "")
        val q = when {
            encodedAddr.isNotEmpty() -> "$label $encodedAddr"
            item.area.isNotBlank() -> "$label ${item.area}"
            else -> label
        }

        val uri = if (item.lat != null && item.lng != null &&
            item.lat != 0.0 && item.lng != 0.0
        ) {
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

    // -------------------- Adapters & models -----------------------------------
    data class UiFavorite(
        val id: String,
        val title: String,
        val address: String?,
        val photoUrl: String?,
        val lat: Double?,
        val lng: Double?,
        val area: String = ""
    )

    private class FavoritesAdapter(
        private val onClick: (UiFavorite) -> Unit,
        private val onRemove: (UiFavorite) -> Unit
    ) : RecyclerView.Adapter<FavoritesAdapter.VH>() {

        private var items: MutableList<UiFavorite> = mutableListOf()

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            // Re-uses the shared place card view IDs (item_place_card)
            val iv: ImageView = v.findViewById(R.id.ivPlaceImage)
            val tv: TextView = v.findViewById(R.id.tvPlaceTitle)
            val fav: ImageView? = v.findViewById(R.id.ivFav) // heart overlay (if present)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_place_card, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tv.text = item.title.ifBlank { "Saved place" }

            val src = item.photoUrl
            if (src.isNullOrBlank()) {
                holder.iv.setImageResource(R.drawable.placeholder_image)
            } else {
                Glide.with(holder.iv.context)
                    .load(src)
                    .placeholder(R.drawable.placeholder_image)
                    .centerCrop()
                    .into(holder.iv)
            }
            holder.itemView.setOnClickListener { onClick(item) }

            // Ensure the heart is shown as FILLED for favorites and can remove on tap
            holder.fav?.let { heart ->
                heart.visibility = View.VISIBLE
                heart.isSelected = true // selector_heart.xml should show filled icon when selected
                heart.setOnClickListener {
                    // tiny tap animation
                    heart.animate().scaleX(1.15f).scaleY(1.15f).setDuration(100)
                        .withEndAction {
                            heart.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                        }.start()
                    onRemove(item)
                }
            }
        }

        override fun getItemCount() = items.size

        fun submit(newItems: List<UiFavorite>) {
            val old = items.toList()
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(o: Int, n: Int) = old[o].id == newItems[n].id
                override fun areContentsTheSame(o: Int, n: Int) = old[o] == newItems[n]
            })
            items = newItems.toMutableList()
            diff.dispatchUpdatesTo(this)
        }

        fun removeById(id: String) {
            val index = items.indexOfFirst { it.id == id }
            if (index >= 0) {
                items.removeAt(index)
                notifyItemRemoved(index)
            }
        }

        fun insertAt(position: Int, fav: UiFavorite) {
            val pos = position.coerceIn(0, items.size)
            items.add(pos, fav)
            notifyItemInserted(pos)
        }
    }

    private class HomePlaceAdapter(
        private val onItemClick: (UiPlace) -> Unit,
        private val isFavorite: (UiPlace) -> Boolean,
        private val onHeartClick: (UiPlace) -> Unit
    ) : RecyclerView.Adapter<HomePlaceAdapter.VH>() {

        private var items: List<UiPlace> = emptyList()

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivPlaceImage)
            val tv: TextView = v.findViewById(R.id.tvPlaceTitle)
            val fav: ImageView? = v.findViewById(R.id.ivFav) // optional in layout
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_place_card, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tv.text = item.title

            val src = item.photoUrl
            if (src.isNullOrBlank()) {
                holder.iv.setImageResource(R.drawable.placeholder_image)
            } else {
                Glide.with(holder.iv.context)
                    .load(src)
                    .placeholder(R.drawable.placeholder_image)
                    .centerCrop()
                    .into(holder.iv)
            }

            holder.itemView.setOnClickListener { onItemClick(item) }

            // Heart (selector uses state_selected)
            holder.fav?.let { heart ->
                heart.isSelected = isFavorite(item)
                heart.setOnClickListener {
                    heart.animate().scaleX(1.15f).scaleY(1.15f).setDuration(100)
                        .withEndAction {
                            heart.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                        }.start()

                    heart.isSelected = !heart.isSelected // optimistic UI
                    onHeartClick(item)                   // persist
                }
            }
        }

        override fun getItemCount() = items.size

        fun submit(newItems: List<UiPlace>) {
            val old = items
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(o: Int, n: Int) = old[o].id == newItems[n].id
                override fun areContentsTheSame(o: Int, n: Int) = old[o] == newItems[n]
            })
            items = newItems
            diff.dispatchUpdatesTo(this)
        }
    }

    companion object {
        private const val MAX_RESULTS_HOME = 12
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_ITINERARIES = "itineraries"
        private const val COLLECTION_FAVORITES = "favorites"
    }
}
