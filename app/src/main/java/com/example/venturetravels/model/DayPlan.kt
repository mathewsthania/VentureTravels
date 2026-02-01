package com.example.venturetravels.model

data class DayPlan(
    val dayNumber: Int,
    val date: String,
    val items: MutableList<ItineraryItem> = mutableListOf()
)
