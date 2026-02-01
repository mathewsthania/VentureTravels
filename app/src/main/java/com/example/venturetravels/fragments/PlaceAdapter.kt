package com.example.venturetravels.fragments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.model.ai.PlaceSuggestion

class PlaceAdapter(
    private var items: List<PlaceSuggestion>,
    private val onItemClick: ((PlaceSuggestion) -> Unit)? = null,
    private val onFavoriteToggle: ((PlaceSuggestion) -> Unit)? = null,
    private val isFavorite: ((PlaceSuggestion) -> Boolean)? = null
) : RecyclerView.Adapter<PlaceAdapter.PlaceViewHolder>() {

    init {
        setHasStableIds(true)
    }

    class PlaceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivPlace: ImageView = view.findViewById(R.id.ivPlaceImage)
        val tvTitle: TextView  = view.findViewById(R.id.tvPlaceTitle)
        val ivFav : ImageView? = view.findViewById(R.id.ivFav) // present in updated item_place_card
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaceViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_place_card, parent, false)
        return PlaceViewHolder(v)
    }

    override fun onBindViewHolder(holder: PlaceViewHolder, position: Int) {
        val item = items[position]
        holder.tvTitle.text = item.title

        // Load image (Unsplash fallback based on query/title)
        val context = holder.ivPlace.context
        val query = (item.google_maps_query ?: item.title ?: "").trim().ifEmpty { "travel" }
        val url = "https://source.unsplash.com/400x300/?$query"
        Glide.with(context)
            .load(url)
            .placeholder(R.drawable.placeholder_image)
            .centerCrop()
            .into(holder.ivPlace)

        // Card tap (optional)
        holder.itemView.setOnClickListener { onItemClick?.invoke(item) }

        // Heart overlay + toggle (only if callbacks provided)
        holder.ivFav?.let { fav ->
            if (onFavoriteToggle != null && isFavorite != null) {
                fav.visibility = View.VISIBLE
                val selected = isFavorite.invoke(item) == true
                fav.isSelected = selected
                // If not using selector drawable, you can manually swap icon:
                // fav.setImageResource(if (selected) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
                fav.setOnClickListener { onFavoriteToggle.invoke(item) }
            } else {
                fav.visibility = View.GONE
            }
        }
    }

    override fun getItemCount() = items.size

    override fun getItemId(position: Int): Long = keyFor(items[position]).hashCode().toLong()

    /** Efficient updates with diffing. */
    fun updateData(newItems: List<PlaceSuggestion>) {
        val old = items
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = old.size
            override fun getNewListSize() = newItems.size
            override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean =
                keyFor(old[oldPos]) == keyFor(newItems[newPos])
            override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean {
                val a = old[oldPos]
                val b = newItems[newPos]
                return a == b // if data class; else compare fields:
                // return a.title == b.title && a.google_maps_query == b.google_maps_query
            }
        })
        items = newItems
        diff.dispatchUpdatesTo(this)
    }

    private fun keyFor(item: PlaceSuggestion): String {
        // Prefer a stable id if your model has one; else derive from title+query
        val id = try {
            // If you later add an 'id' field to PlaceSuggestion, use it here
            val field = item.javaClass.kotlin.members.firstOrNull { it.name == "id" }
            (field?.call(item) as? String)?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) { null }
        if (!id.isNullOrBlank()) return id
        return ((item.title ?: "") + "|" + (item.google_maps_query ?: "")).lowercase()
    }
}
