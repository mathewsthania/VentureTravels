package com.example.venturetravels.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.repo.PlacesRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class ItineraryFragment : Fragment() {

    private lateinit var rv: RecyclerView
    private lateinit var progress: View
    private lateinit var empty: View
    private lateinit var btnBack: LinearLayout
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var adapter: TripsAdapter

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var placesRepo: PlacesRepository

    private val apiFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val prettyFmt = SimpleDateFormat("dd MMMM", Locale.getDefault())

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_itinerary, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        placesRepo = PlacesRepository(requireContext().applicationContext)

        rv       = view.findViewById(R.id.rvItineraries)
        progress = view.findViewById(R.id.progress)
        empty    = view.findViewById(R.id.empty)
        btnBack  = view.findViewById(R.id.btnBack)
        fabAdd   = view.findViewById(R.id.fabAdd)

        adapter = TripsAdapter(
            onClick = { trip ->
                findNavController().navigate(
                    R.id.dayPlannerFragment,
                    bundleOf(
                        "tripId" to trip.id,
                        "tripTitle" to trip.destination
                    )
                )
            }
        )
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        attachSwipeToDelete()

        btnBack.setOnClickListener { activity?.onBackPressedDispatcher?.onBackPressed() }
        fabAdd.setOnClickListener { findNavController().navigate(R.id.planTripFragment) }

        loadTrips()
    }

    private fun loadTrips() {
        val uid = auth.currentUser?.uid ?: run {
            showTrips(emptyList()); return
        }

        setLoading(true)
        db.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_ITINERARIES)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { snap ->
                val items = snap.documents.map { d ->
                    UiTrip(
                        id = d.id,
                        destination = d.getString("destination").orEmpty(),
                        startDate = d.getString("startDate"),
                        endDate = d.getString("endDate"),
                        coverUrl = d.getString("coverUrl")
                    )
                }
                showTrips(items)
                enrichMissingCovers(items)
            }
            .addOnFailureListener { showTrips(emptyList()) }
    }

    private fun showTrips(items: List<UiTrip>) {
        adapter.submit(items)
        toggleEmpty()
        setLoading(false)
    }

    private fun toggleEmpty() {
        empty.isVisible = adapter.itemCount == 0
        rv.isVisible = adapter.itemCount > 0
    }

    private fun setLoading(isLoading: Boolean) {
        progress.isVisible = isLoading
        rv.alpha = if (isLoading) 0.6f else 1f
    }

    /** Fill missing cover images using same Places/AI pipeline and persist. */
    private fun enrichMissingCovers(items: List<UiTrip>) {
        val uid = auth.currentUser?.uid ?: return
        val missing = items.filter { it.coverUrl.isNullOrBlank() }
        if (missing.isEmpty()) return

        viewLifecycleOwner.lifecycleScope.launch {
            for (t in missing) {
                val url = withContext(Dispatchers.IO) {
                    runCatching {
                        val results = placesRepo.searchExplore(t.destination, pageSize = 1)
                        results.firstOrNull()?.photoUrl?.takeIf { it.isNotBlank() }
                    }.getOrNull()
                } ?: continue

                adapter.replaceCover(t.id, url)

                db.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_ITINERARIES)
                    .document(t.id)
                    .update(mapOf("coverUrl" to url))
            }
        }
    }

    // ------------------------ Swipe to Delete (+ confirmation) ------------------------

    private fun attachSwipeToDelete() {
        val helper = ItemTouchHelper(object :
            ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                // Safely resolve position (bindingAdapterPosition can be NO_POSITION here)
                val pos = listOf(
                    viewHolder.bindingAdapterPosition,
                    viewHolder.absoluteAdapterPosition,
                    viewHolder.layoutPosition
                ).firstOrNull { it != RecyclerView.NO_POSITION } ?: return

                val trip = adapter.getItemAt(pos) ?: return

                // Do not reset the row yet—show confirm dialog first
                showDeleteConfirmDialog(trip, pos)
            }
        })
        helper.attachToRecyclerView(rv)
    }

    private fun showDeleteConfirmDialog(trip: UiTrip, position: Int) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete trip?")
            .setMessage(
                "This will permanently delete “${trip.destination.ifBlank { "Trip" }}” " +
                        "and all of its days."
            )
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                // Snap row back since we didn't delete
                adapter.notifyItemChanged(position)
            }
            .setPositiveButton("Delete") { dialog, _ ->
                dialog.dismiss()
                performDelete(trip, position)
            }
            .show()
    }

    private fun performDelete(trip: UiTrip, position: Int) {
        // Optimistic remove from UI
        adapter.removeAt(position)
        toggleEmpty()

        val uid = auth.currentUser?.uid
        if (uid == null) {
            toast("Not signed in")
            adapter.insertAt(position, trip)
            toggleEmpty()
            return
        }

        deleteTripFromFirestore(uid, trip.id) { ok ->
            if (!ok && isAdded) {
                toast("Failed to delete trip. Please try again.")
                adapter.insertAt(position, trip) // roll back UI
                toggleEmpty()
            }
        }
    }

    /**
     * Cascade delete:
     * - Delete all docs in users/{uid}/itineraries/{tripId}/days (batch)
     * - Then delete the trip doc itself
     */
    private fun deleteTripFromFirestore(uid: String, tripId: String, onDone: (Boolean) -> Unit) {
        val tripRef = db.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_ITINERARIES)
            .document(tripId)

        tripRef.collection("days").get()
            .addOnSuccessListener { qs ->
                val batch = db.batch()
                qs.documents.forEach { batch.delete(it.reference) }
                batch.commit()
                    .addOnSuccessListener {
                        tripRef.delete()
                            .addOnSuccessListener { onDone(true) }
                            .addOnFailureListener { onDone(false) }
                    }
                    .addOnFailureListener { onDone(false) }
            }
            .addOnFailureListener { onDone(false) }
    }

    // ------------ Models & Adapter ------------

    data class UiTrip(
        val id: String,
        val destination: String,
        val startDate: String?,
        val endDate: String?,
        val coverUrl: String?
    )

    private inner class TripsAdapter(
        private val onClick: (UiTrip) -> Unit
    ) : RecyclerView.Adapter<TripsAdapter.VH>() {

        private var items: MutableList<UiTrip> = mutableListOf()

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivCover)
            val tvTitle: TextView = v.findViewById(R.id.tvTitle)
            val tvDates: TextView = v.findViewById(R.id.tvDates)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_itinerary_card, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tvTitle.text = item.destination.ifBlank { "Trip" }
            holder.tvDates.text = formatDateRange(item.startDate, item.endDate)

            val src = item.coverUrl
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
        }

        override fun getItemCount() = items.size

        fun submit(newItems: List<UiTrip>) {
            val old = items.toList()
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = newItems.size
                override fun areItemsTheSame(oldPos: Int, newPos: Int) =
                    old[oldPos].id == newItems[newPos].id
                override fun areContentsTheSame(oldPos: Int, newPos: Int) =
                    old[oldPos] == newItems[newPos]
            })
            items = newItems.toMutableList()
            diff.dispatchUpdatesTo(this)
        }

        fun replaceCover(id: String, url: String) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) {
                items[idx] = items[idx].copy(coverUrl = url)
                notifyItemChanged(idx)
            }
        }

        fun getItemAt(position: Int): UiTrip? =
            if (position in 0 until items.size) items[position] else null

        fun removeAt(position: Int) {
            if (position in 0 until items.size) {
                items.removeAt(position)
                notifyItemRemoved(position)
            }
        }

        fun insertAt(position: Int, item: UiTrip) {
            val pos = position.coerceIn(0, items.size)
            items.add(pos, item)
            notifyItemInserted(pos)
        }
    }

    private fun formatDateRange(start: String?, end: String?): String {
        if (start.isNullOrBlank() || end.isNullOrBlank()) return ""
        return runCatching {
            val s = apiFmt.parse(start)!!
            val e = apiFmt.parse(end)!!
            "${prettyFmt.format(s)} - ${prettyFmt.format(e)}"
        }.getOrDefault("$start - $end")
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_ITINERARIES = "itineraries"
    }
}
