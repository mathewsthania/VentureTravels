package com.example.venturetravels.fragments.Tools

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R

data class AiItemSuggestion(
    val name: String,
    val reason: String
)

class AiPackingSuggestionAdapter(
    private val onAddClick: (AiItemSuggestion) -> Unit
) : RecyclerView.Adapter<AiPackingSuggestionAdapter.VH>() {

    private val data = mutableListOf<AiItemSuggestion>()

    fun submit(items: List<AiItemSuggestion>) {
        data.clear()
        data.addAll(items)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_ai_packing_suggestion, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val row = data[position]
        holder.title.text = row.name
        holder.reason.text = row.reason
        holder.btnAdd.setOnClickListener { onAddClick(row) }
    }

    override fun getItemCount(): Int = data.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.tvTitle)
        val reason: TextView = v.findViewById(R.id.tvReason)
        val btnAdd: ImageView = v.findViewById(R.id.btnAdd)
    }
}
