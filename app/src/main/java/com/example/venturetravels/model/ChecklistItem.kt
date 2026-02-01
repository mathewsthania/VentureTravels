package com.example.venturetravels.models

import com.google.firebase.firestore.DocumentReference

data class ChecklistItem(
    val id: String,
    val name: String,
    val checked: Boolean,
    val categoryName: String?,
    val docRef: DocumentReference
)