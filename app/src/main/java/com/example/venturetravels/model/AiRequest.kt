package com.example.venturetravels.model

data class AiChoice(
    val message: Map<String, String>
)

/**
 * Request body for the itinerary OpenAI call.
 *
 * It supports:
 *  - `model` + `messages`  → what the API actually needs
 *  - Optional trip fields  → convenient for UI / repository logic
 *
 * Existing code that only passes (model, messages) still works,
 * because those parameters stay first and everything else has defaults.
 */
data class ItineraryRequest(
    val model: String = "gpt-4o-mini",
    val messages: List<Message> = emptyList(),

    // Extra metadata used by the app (all optional so old calls still compile)
    val destination: String? = null,
    val holidayType: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val currency: String? = null,
    val budget: Long? = null
) {
    data class Message(
        val role: String,
        val content: String
    )
}

data class ItineraryResponse(
    val choices: List<Choice>
) {
    data class Choice(
        val message: Message
    ) {
        data class Message(
            val role: String,
            val content: String
        )
    }

    val itinerary: String
        get() = choices.firstOrNull()?.message?.content ?: "No itinerary generated."
}
