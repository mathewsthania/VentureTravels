package com.example.venturetravels.fragments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.example.venturetravels.model.ItineraryItem

class ItineraryAdapter(
    private val items: MutableList<ItineraryItem>
) : RecyclerView.Adapter<ItineraryAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val tvDescription: TextView = view.findViewById(R.id.tvDescription)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.itinerary_entry_item, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.tvTime.text = item.time
        holder.tvDescription.text = item.description
    }

    override fun getItemCount(): Int = items.size

    fun addItem(item: ItineraryItem) {
        items.add(item)
        notifyItemInserted(items.size - 1)
    }
}
