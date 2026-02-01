package com.example.venturetravels.fragments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.example.venturetravels.model.DayPlan

class DayPlanAdapter(private val dayPlans: MutableList<DayPlan>) :
    RecyclerView.Adapter<DayPlanAdapter.DayPlanViewHolder>() {

    class DayPlanViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val dayHeader: TextView = itemView.findViewById(R.id.dayHeader)
        val itineraryContainer: LinearLayout = itemView.findViewById(R.id.itineraryContainer)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayPlanViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.day_planner_item, parent, false)
        return DayPlanViewHolder(view)
    }

    override fun onBindViewHolder(holder: DayPlanViewHolder, position: Int) {
        val dayPlan = dayPlans[position]
        holder.dayHeader.text = "Day ${dayPlan.dayNumber} --> ${dayPlan.date}"

        holder.itineraryContainer.removeAllViews()
        for (item in dayPlan.items) {
            val textView = TextView(holder.itemView.context)
            textView.text = "• ${item.time} | ${item.description}"
            textView.textSize = 15f
            //textView.setTextColor(ContextCompat.getColor(context, R.color.black))
            holder.itineraryContainer.addView(textView)
        }
    }

    override fun getItemCount() = dayPlans.size

    fun addDay(dayPlan: DayPlan) {
        dayPlans.add(dayPlan)
        notifyItemInserted(dayPlans.size - 1)
    }
}

