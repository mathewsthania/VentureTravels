package com.example.venturetravels.fragments

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.repo.UiPlace
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

class SavedTripsFragment : Fragment() {

    // Views
    private var backBtn: View? = null           // id: imageView8
    private var titleTv: TextView? = null       // id: textView14 ("Favourites")
    private var rv: RecyclerView? = null        // id: rvFavorites
    private var progress: ProgressBar? = null   // id: progressFavorites
    private var emptyState: View? = null        // id: emptyFavorites

    // Firebase
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var favListener: ListenerRegistration? = null

    // Adapter + favorite id cache
    private lateinit var adapter: FavoritesAdapter
    private val favoriteIds = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        adapter = FavoritesAdapter(
            isFavorite = { p -> favoriteIds.contains(favKey(p)) },
            onItemClick = { openInMaps(it) },
            onHeartClick = { toggleFavorite(it) } // remove on heart tap
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_saved_trips, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind
        backBtn = view.findViewById(R.id.imageView8)
        titleTv = view.findViewById(R.id.textView14)
        rv = view.findViewById(R.id.rvFavorites)
        progress = view.findViewById(R.id.progressFavorites)
        emptyState = view.findViewById(R.id.emptyFavorites)

        // Recycler
        rv?.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SavedTripsFragment.adapter
        }

        // Back
        backBtn?.setOnClickListener { findNavController().navigateUp() }

        // Load data
        attachFavoritesListener()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        favListener?.remove()
        rv?.adapter = null
    }

    private fun attachFavoritesListener() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            showToast("Please sign in to view favorites.")
            setLoading(false)
            showEmpty(true)
            return
        }

        setLoading(true)
        showEmpty(false)

        favListener = db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    setLoading(false)
                    showToast(error.localizedMessage ?: "Failed to load favorites.")
                    // keep whatever is currently displayed; set empty if none
                    showEmpty(adapter.itemCount == 0)
                    return@addSnapshotListener
                }

                val docs = snapshot?.documents.orEmpty()
                val newList = docs.map { doc ->
                    UiPlace(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        address = doc.getString("address"),
                        photoUrl = doc.getString("photoUrl"),
                        lat = (doc.getDouble("lat") ?: 0.0).takeIf { it != 0.0 },
                        lng = (doc.getDouble("lng") ?: 0.0).takeIf { it != 0.0 }
                    )
                }

                // Track ids for heart state
                favoriteIds.clear()
                favoriteIds.addAll(docs.map { it.id })

                setLoading(false)
                adapter.submit(newList)
                showEmpty(newList.isEmpty())
            }
    }

    private fun toggleFavorite(place: UiPlace) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            showToast("Sign in to manage favorites")
            return
        }
        val key = favKey(place)
        val favRef = db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_FAVORITES).document(key)

        // Remove favorite; real-time listener will refresh UI
        favRef.delete().addOnFailureListener {
            showToast("Couldn't remove favorite")
        }
    }

    private fun setLoading(loading: Boolean) {
        progress?.isVisible = loading
        rv?.alpha = if (loading) 0.6f else 1f
    }

    private fun showEmpty(show: Boolean) {
        emptyState?.isVisible = show
        rv?.isVisible = !show
    }

    private fun showToast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    /** Stable favorite key: prefer API id; else title+address hash. */
    private fun favKey(p: UiPlace): String {
        p.id?.let { if (it.isNotBlank()) return it }
        val raw = (p.title + "|" + (p.address ?: "")).lowercase(Locale.getDefault())
        return raw.hashCode().toString()
    }

    private fun openInMaps(item: UiPlace) {
        val label = Uri.encode(item.title)
        val addr = Uri.encode(item.address ?: "")
        val q = if (!addr.isNullOrEmpty()) "$label $addr" else label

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

    // ---------------- Adapter ----------------

    private class FavoritesAdapter(
        private val isFavorite: (UiPlace) -> Boolean,
        private val onItemClick: (UiPlace) -> Unit,
        private val onHeartClick: (UiPlace) -> Unit
    ) : RecyclerView.Adapter<FavoritesAdapter.FavVH>() {

        private var items: List<UiPlace> = emptyList()

        class FavVH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivPlaceImage)
            val tv: TextView = v.findViewById(R.id.tvPlaceTitle)
            val ivFav: ImageView? = v.findViewById(R.id.ivFav)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_place_card, parent, false)
            return FavVH(v)
        }

        override fun onBindViewHolder(holder: FavVH, position: Int) {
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

            holder.ivFav?.let { fav ->
                // Use selector bound to state_selected
                fav.isSelected = isFavorite(item)
                fav.setOnClickListener {
                    // optimistic flip for snappy UI; Firestore listener will confirm later
                    fav.isSelected = !fav.isSelected
                    onHeartClick(item)
                }
            }
        }

        override fun getItemCount(): Int = items.size

        fun submit(newItems: List<UiPlace>) {
            val old = items
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean =
                    old[oldPos].id == newItems[newPos].id
                override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean =
                    old[oldPos] == newItems[newPos]
            })
            items = newItems
            diff.dispatchUpdatesTo(this)
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_FAVORITES = "favorites"
    }
}
