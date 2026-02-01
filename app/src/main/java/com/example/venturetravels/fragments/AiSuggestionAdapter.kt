package com.example.venturetravels.fragments

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.model.ai.PlaceSuggestion

class AiSuggestionAdapter(
    private val onReadMore: (PlaceSuggestion) -> Unit
) : ListAdapter<PlaceSuggestion, AiSuggestionAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<PlaceSuggestion>() {
        override fun areItemsTheSame(a: PlaceSuggestion, b: PlaceSuggestion) = a.title == b.title
        override fun areContentsTheSame(a: PlaceSuggestion, b: PlaceSuggestion) = a == b
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_ai_suggestion, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), onReadMore)
    }

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageCity: ImageView = itemView.findViewById(R.id.imageCity)
        private val textCityTitle: TextView = itemView.findViewById(R.id.textCityTitle)
        private val textCityDescription: TextView = itemView.findViewById(R.id.textCityDescription)
        private val textReadMore: TextView = itemView.findViewById(R.id.textReadMore)

        fun bind(item: PlaceSuggestion, onReadMore: (PlaceSuggestion) -> Unit) {
            textCityTitle.text = item.title
            textCityDescription.text = item.short_description ?: ""


            val query = item.google_maps_query?.ifBlank { item.title } ?: item.title
            val sig = if (bindingAdapterPosition != RecyclerView.NO_POSITION) bindingAdapterPosition else 0
            val imgUrl = "https://source.unsplash.com/600x400/?${Uri.encode(query)}&sig=$sig"

            Glide.with(imageCity)
                .load(imgUrl)
                .placeholder(R.drawable.newyork_item)
                .centerCrop()
                .into(imageCity)

            textReadMore.setOnClickListener { onReadMore(item) }
        }
    }

    fun submit(items: List<PlaceSuggestion>) {
        submitList(items)
    }
}
