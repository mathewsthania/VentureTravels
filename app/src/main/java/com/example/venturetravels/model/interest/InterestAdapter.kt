package com.example.venturetravels.model.interest

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R

class InterestAdapter(
    private val interests: List<Interest>,
    private val onItemClick: (Int) -> Unit
) : RecyclerView.Adapter<InterestAdapter.InterestViewHolder>() {

    inner class InterestViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val container: CardView = itemView.findViewById(R.id.cardInterest)
        val icon: ImageView = itemView.findViewById(R.id.ivIcon)
        val name: TextView = itemView.findViewById(R.id.tvInterest)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InterestViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_interest, parent, false)
        return InterestViewHolder(view)
    }

    override fun onBindViewHolder(holder: InterestViewHolder, position: Int) {
        val interest = interests[position]

        holder.icon.setImageResource(interest.iconResId)
        holder.name.text = interest.name

        holder.container.setCardBackgroundColor(
            if (interest.isSelected) holder.itemView.context.getColor(R.color.light_blue)
            else holder.itemView.context.getColor(R.color.light_grey)
        )

        holder.itemView.setOnClickListener {
            onItemClick(position)
        }
    }

    override fun getItemCount(): Int = interests.size
}