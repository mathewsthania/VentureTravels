package com.example.venturetravels.fragments

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ExploreFragment : Fragment() {

    // Header
    private lateinit var tvExplore: TextView
    private lateinit var tvTarget: TextView

    // Search
    private lateinit var searchInput: EditText
    private lateinit var searchIcon: ImageView

    // Category tiles
    private var tileRestaurants: LinearLayout? = null
    private var tileAttractions: LinearLayout? = null
    private var tileActivities: LinearLayout? = null
    private var tileMap: LinearLayout? = null

    // "See all"
    private var seeAllEat: View? = null
    private var seeAllVisit: View? = null

    // Lists
    private lateinit var rvGoEat: RecyclerView
    private lateinit var rvPlacesToVisit: RecyclerView
    private lateinit var goEatAdapter: PlaceAdapter
    private lateinit var placesAdapter: PlaceAdapter

    // Optional state views
    private var progress: View? = null
    private var emptyState: View? = null

    // Args
    private var argCity: String? = null
    private var argQ: String? = null

    // State
    private var currentArea: String = "Paris"
    private var searchJob: Job? = null

    // Repo
    private lateinit var placesRepo: PlacesRepository

    // Favorites
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val favoriteIds = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let { b ->
            argCity = b.getString("city")
            argQ = b.getString("q") ?: b.getString("query")
        }
        savedInstanceState?.let {
            currentArea = it.getString(STATE_AREA, currentArea)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_AREA, currentArea)
        super.onSaveInstanceState(outState)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_explore, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        placesRepo = PlacesRepository(requireContext().applicationContext)

        // Bind views
        tvExplore = view.findViewById(R.id.textView25)
        tvTarget = view.findViewById(R.id.textView26)
        searchInput = view.findViewById(R.id.searchView)
        searchIcon = view.findViewById(R.id.searchIcon)

        tileRestaurants = view.findViewById(R.id.tileRestaurants)
        tileAttractions = view.findViewById(R.id.tileAttractions)
        tileActivities = view.findViewById(R.id.tileActivities)
        tileMap = view.findViewById(R.id.tileMap)

        seeAllEat = view.findViewById(R.id.tvSeeAllGoEat)
        seeAllVisit = view.findViewById(R.id.tvSeeAllSeePlaces)

        rvGoEat = view.findViewById(R.id.rvGoEat)
        rvPlacesToVisit = view.findViewById(R.id.rvPlacesToVisit)

        rvGoEat.layoutManager =
            LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        rvPlacesToVisit.layoutManager =
            LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)

        goEatAdapter = PlaceAdapter(
            onItemClick = { item -> openInMaps(item) },
            onFavoriteToggle = { item -> toggleFavorite(item) },
            isFavorite = { item -> favoriteIds.contains(favKey(item)) }
        )
        placesAdapter = PlaceAdapter(
            onItemClick = { item -> openInMaps(item) },
            onFavoriteToggle = { item -> toggleFavorite(item) },
            isFavorite = { item -> favoriteIds.contains(favKey(item)) }
        )

        rvGoEat.adapter = goEatAdapter
        rvPlacesToVisit.adapter = placesAdapter

        currentArea = listOfNotNull(argCity, argQ).firstOrNull()?.ifBlank { null }?.title()
            ?: currentArea
        updateHeaderArea()

        loadFavorites()
        runAutoPopulate(currentArea)

        val ivBack = view.findViewById<ImageView>(R.id.ivBack)
        ivBack.setOnClickListener {
            // Navigate back to HomeFragment
            findNavController().navigate(R.id.action_exploreFragment_to_nav_home)
        }

        // --- Custom EditText search logic ---
        searchInput.hint = "Search in $currentArea"

        // Click on icon
        searchIcon.setOnClickListener {
            performSearch()
        }

        // Press enter / done on keyboard
        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearch()
                true
            } else false
        }

        // Tile navigation
        tileRestaurants?.setOnClickListener { navigateToGoEat() }
        seeAllEat?.setOnClickListener { navigateToGoEat() }
        tileAttractions?.setOnClickListener { navigateToPlacesToVisit() }
        seeAllVisit?.setOnClickListener { navigateToPlacesToVisit() }
        tileActivities?.setOnClickListener { navigateToActivities() }
        tileMap?.setOnClickListener { toast("Map coming soon for $currentArea") }
    }

    private fun performSearch() {
        val area = searchInput.text.toString().trim()
        if (area.isNotEmpty()) {
            currentArea = area.title()
            updateHeaderArea()
            runAutoPopulate(currentArea)
            hideKeyboard()
            searchInput.clearFocus()
        } else {
            toast("Enter a place to search")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        searchJob?.cancel()
        rvGoEat.adapter = null
        rvPlacesToVisit.adapter = null
    }

    private fun runAutoPopulate(area: String) {
        setLoading(true)
        showEmpty(false)
        goEatAdapter.submit(emptyList())
        placesAdapter.submit(emptyList())

        searchJob?.cancel()
        searchJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val eatDeferred = async(Dispatchers.IO) {
                    placesRepo.searchExplore("restaurants in $area", pageSize = MAX_RESULTS_EAT)
                }
                val visitDeferred = async(Dispatchers.IO) {
                    placesRepo.searchExplore("tourist attractions in $area", pageSize = MAX_RESULTS_VISIT)
                }
                val eat = eatDeferred.await()
                val visit = visitDeferred.await()

                goEatAdapter.submit(eat)
                placesAdapter.submit(visit)
                showEmpty(eat.isEmpty() && visit.isEmpty())
            } catch (ce: CancellationException) {
                // ignore
            } catch (e: Exception) {
                e.printStackTrace()
                toast(e.localizedMessage ?: "Something went wrong.")
                showEmpty(true)
            } finally {
                setLoading(false)
            }
        }
    }

    private fun navigateToGoEat() {
        findNavController().navigate(
            R.id.action_exploreFragment_to_goEatFragment,
            bundleOf("arg_area" to currentArea)
        )
    }

    private fun navigateToPlacesToVisit() {
        findNavController().navigate(
            R.id.action_exploreFragment_to_placesToVisitFragment,
            bundleOf("cityName" to currentArea)
        )
    }

    private fun navigateToActivities() {
        findNavController().navigate(
            R.id.action_exploreFragment_to_activitiesFragment,
            bundleOf("cityName" to currentArea)
        )
    }

    private fun loadFavorites() {
        val uid = auth.currentUser?.uid ?: return
        db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES)
            .get()
            .addOnSuccessListener { snap ->
                favoriteIds.clear()
                snap.documents.forEach { favoriteIds.add(it.id) }
                goEatAdapter.notifyDataSetChanged()
                placesAdapter.notifyDataSetChanged()
            }
    }

    private fun toggleFavorite(place: UiPlace) {
        val key = favKey(place)
        val uid = auth.currentUser?.uid

        val nowFav = if (favoriteIds.contains(key)) {
            favoriteIds.remove(key); false
        } else {
            favoriteIds.add(key); true
        }
        goEatAdapter.notifyDataSetChanged()
        placesAdapter.notifyDataSetChanged()

        if (uid == null) {
            toast("Sign in to save favorites")
            if (nowFav) favoriteIds.remove(key) else favoriteIds.add(key)
            goEatAdapter.notifyDataSetChanged()
            placesAdapter.notifyDataSetChanged()
            return
        }

        val favRef = db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES).document(key)

        if (nowFav) {
            val payload = mapOf(
                "title" to place.title,
                "address" to (place.address ?: ""),
                "photoUrl" to (place.photoUrl ?: ""),
                "lat" to (place.lat ?: 0.0),
                "lng" to (place.lng ?: 0.0),
                "area" to currentArea,
                "source" to "explore"
            )
            favRef.set(payload).addOnFailureListener {
                favoriteIds.remove(key)
                goEatAdapter.notifyDataSetChanged()
                placesAdapter.notifyDataSetChanged()
                toast("Couldn't save favorite")
            }
        } else {
            favRef.delete().addOnFailureListener {
                favoriteIds.add(key)
                goEatAdapter.notifyDataSetChanged()
                placesAdapter.notifyDataSetChanged()
                toast("Couldn't remove favorite")
            }
        }
    }

    private fun favKey(p: UiPlace): String {
        p.id?.let { if (it.isNotBlank()) return it }
        val raw = (p.title + "|" + (p.address ?: "")).lowercase(Locale.getDefault())
        return raw.hashCode().toString()
    }

    private fun setLoading(isLoading: Boolean) {
        progress?.isVisible = isLoading
        rvGoEat.alpha = if (isLoading) 0.6f else 1f
        rvPlacesToVisit.alpha = if (isLoading) 0.6f else 1f
    }

    private fun showEmpty(show: Boolean) {
        emptyState?.isVisible = show
    }

    private fun updateHeaderArea() {
        tvTarget.text = currentArea
        if (this::searchInput.isInitialized) {
            searchInput.hint = "Search in $currentArea"
        }
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchInput.windowToken, 0)
    }

    private fun String.title(): String =
        replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    private fun openInMaps(item: UiPlace) {
        val label = Uri.encode(item.title)
        val addr = Uri.encode(item.address ?: "")
        val q = if (!addr.isNullOrEmpty()) "$label $addr" else "$label $currentArea"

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

    // --- Adapter ---
    private class PlaceAdapter(
        private val onItemClick: (UiPlace) -> Unit,
        private val onFavoriteToggle: (UiPlace) -> Unit,
        private val isFavorite: (UiPlace) -> Boolean
    ) : RecyclerView.Adapter<PlaceAdapter.PlaceVH>() {

        private var items: List<UiPlace> = emptyList()

        class PlaceVH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivPlaceImage)
            val tv: TextView = v.findViewById(R.id.tvPlaceTitle)
            val ivFav: ImageView? = v.findViewById(R.id.ivFav)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaceVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_place_card, parent, false)
            return PlaceVH(v)
        }

        override fun onBindViewHolder(holder: PlaceVH, position: Int) {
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

            holder.ivFav?.let { fav ->
                val selected = isFavorite(item)
                fav.isSelected = selected
                fav.setOnClickListener { onFavoriteToggle(item) }
            }

            holder.itemView.setOnClickListener { onItemClick(item) }
        }

        override fun getItemCount(): Int = items.size

        fun submit(newItems: List<UiPlace>) {
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = items.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean {
                    return items[oldPos].id == newItems[newPos].id
                }

                override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean {
                    return items[oldPos] == newItems[newPos]
                }
            })
            items = newItems
            diff.dispatchUpdatesTo(this)
        }
    }

    companion object {
        private const val STATE_AREA = "state_area"
        private const val MAX_RESULTS_EAT = 12
        private const val MAX_RESULTS_VISIT = 12
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_FAVORITES = "favorites"
    }
}