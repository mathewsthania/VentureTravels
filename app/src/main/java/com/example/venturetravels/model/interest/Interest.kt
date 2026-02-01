package com.example.venturetravels.model.interest

data class Interest(
    val name: String,
    val iconResId: Int, // drawable for the icon
    var isSelected: Boolean = false
)