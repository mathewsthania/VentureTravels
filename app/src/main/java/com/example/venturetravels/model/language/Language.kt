package com.example.venturetravels.model.language

data class Language(
    val name: String,
    val flagResId: Int, // drawable for the flag
    var isSelected: Boolean = false
)