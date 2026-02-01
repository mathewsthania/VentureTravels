package com.example.venturetravels.fragments.Weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.model.DayForecast

class DayForecastAdapter(
    private var items: List<DayForecast>
) : RecyclerView.Adapter<DayForecastAdapter.VH>() {

    fun submit(list: List<DayForecast>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_day_forecast, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.tvDay.text = item.dayName
        holder.tvMax.text = item.maxC.toString()
        holder.tvMin.text = item.minC.toString()
        Glide.with(holder.img.context).load(item.iconUrl).into(holder.img)
    }

    override fun getItemCount() = items.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvDay: TextView = v.findViewById(R.id.tvDay)
        val img: ImageView = v.findViewById(R.id.imgIcon)
        val tvMax: TextView = v.findViewById(R.id.tvMax)
        val tvMin: TextView = v.findViewById(R.id.tvMin)
    }
}