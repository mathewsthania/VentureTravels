package com.example.venturetravels.fragments.Weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.model.WeatherDay

class WeatherAdapter(
    private val items: List<WeatherDay>,
    private val onItemClick: (WeatherDay) -> Unit
) : RecyclerView.Adapter<WeatherAdapter.WeatherViewHolder>() {

    inner class WeatherViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val dayText: TextView = view.findViewById(R.id.tv_day)
        val tempText: TextView = view.findViewById(R.id.tv_temp)
        val descriptionText: TextView = view.findViewById(R.id.tv_description)
        val iconImage: ImageView = view.findViewById(R.id.img_weather_icon)

        init {
            view.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(items[position])
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WeatherViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_weather, parent, false)
        return WeatherViewHolder(view)
    }

    override fun onBindViewHolder(holder: WeatherViewHolder, position: Int) {
        val item = items[position]

        holder.dayText.text = item.day

        if (item.hourly.isNotEmpty()) {
            val summary = item.hourly[0] // Using first hourly data as summary
            holder.tempText.text = summary.temp ?: "--"
            holder.descriptionText.text = summary.description ?: "No description"
            Glide.with(holder.iconImage.context)
                .load(summary.iconUrl)
                .placeholder(R.drawable.ic_weather_placeholder) // optional placeholder
                .error(R.drawable.ic_weather_placeholder) // optional error fallback
                .into(holder.iconImage)
        } else {
            holder.tempText.text = "--"
            holder.descriptionText.text = "No data"
            holder.iconImage.setImageResource(R.drawable.ic_weather_placeholder) // fallback icon
        }
    }

    override fun getItemCount(): Int = items.size
}