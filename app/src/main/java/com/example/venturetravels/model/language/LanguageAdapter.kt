package com.example.venturetravels.model.language

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R

class LanguageAdapter(
    private val languages: List<Language>,
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<LanguageAdapter.LanguageViewHolder>() {

    inner class LanguageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val flag: ImageView = itemView.findViewById(R.id.Flag)
        val name: TextView = itemView.findViewById(R.id.Language)
        val container: CardView = itemView.findViewById(R.id.cardLanguage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LanguageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_language, parent, false)
        return LanguageViewHolder(view)
    }

    override fun onBindViewHolder(holder: LanguageViewHolder, position: Int) {
        val language = languages[position]

        // Bind data
        holder.flag.setImageResource(language.flagResId)
        holder.name.text = language.name

        // Highlight selected
        holder.container.setCardBackgroundColor(
            if (language.isSelected) holder.itemView.context.getColor(R.color.light_blue)
            else holder.itemView.context.getColor(android.R.color.white)
        )

        holder.itemView.setOnClickListener {
            onItemClick(position)
        }
    }

    override fun getItemCount(): Int = languages.size
}