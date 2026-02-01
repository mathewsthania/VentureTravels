package com.example.venturetravels.model.ai

// ---- request ----
data class ChatRequest(
    val model: String = "gpt-4o-mini",
    val messages: List<Message>,
    val temperature: Double = 0.2,
    // Ask the model to produce valid JSON we can parse
    val response_format: ResponseFormat = ResponseFormat("json_object")
)

data class Message(val role: String, val content: String)
data class ResponseFormat(val type: String)

// ---- response (minimal) ----
data class ChatResponse(val choices: List<Choice>)
data class Choice(val message: MessageOut)
data class MessageOut(val role: String, val content: String)

// ---- domain you'd like back from AI ----
data class PlaceSuggestion(
    val title: String,
    val short_description: String? = null,
    val area_or_neighborhood: String? = null,
    val cuisine_or_tags: List<String>? = null,
    val price_level: String? = null, // "$", "$$", etc.
    val must_try: String? = null,
    val google_maps_query: String? = null // build a maps query string
)

data class PlacesPayload(
    val place_type: String,          // e.g., "restaurants"
    val city_or_region: String,      // e.g., "Paris"
    val suggestions: List<PlaceSuggestion>
)
