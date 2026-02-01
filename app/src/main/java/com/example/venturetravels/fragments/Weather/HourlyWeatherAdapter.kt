package com.example.venturetravels.fragments.Weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.model.HourlyWeather

class HourlyWeatherAdapter(private val items: List<HourlyWeather>) :
    RecyclerView.Adapter<HourlyWeatherAdapter.HourlyViewHolder>() {

    inner class HourlyViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val timeText: TextView = view.findViewById(R.id.tv_hour)
        val tempText: TextView = view.findViewById(R.id.tv_temp)
        val descText: TextView = view.findViewById(R.id.tv_description)
        val iconImage: ImageView = view.findViewById(R.id.img_weather_icon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HourlyViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_hourly_weather, parent, false)
        return HourlyViewHolder(view)
    }

    override fun onBindViewHolder(holder: HourlyViewHolder, position: Int) {
        val item = items[position]
        holder.timeText.text = item.time
        holder.tempText.text = item.temp
        holder.descText.text = item.description
        Glide.with(holder.iconImage.context)
            .load(item.iconUrl)
            .into(holder.iconImage)
    }

    override fun getItemCount(): Int = items.size
}