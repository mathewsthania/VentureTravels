package com.example.venturetravels.repo

import com.example.venturetravels.api.OpenAIClient
import com.example.venturetravels.model.ItineraryRequest
import com.example.venturetravels.model.ai.ChatRequest
import com.example.venturetravels.model.ai.Message
import com.example.venturetravels.model.ai.PlacesPayload
import com.example.venturetravels.model.ai.ResponseFormat
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

class OpenAIRepository(
    private val gson: Gson = Gson()
) {
    /**
     * Ask the model for curated suggestions for a city/category/search.
     * @param city "Paris"
     * @param category "restaurants" / "attractions" / "activities"
     * @param query optional free-text (e.g., "best croissants", "romantic")
     */
    suspend fun suggestPlaces(
        city: String,
        category: String,
        query: String? = null,
        count: Int = 8
    ): PlacesPayload = withContext(Dispatchers.IO) {
        val systemMsg = """
            You are a travel planning assistant. Output ONLY valid JSON per schema.
            Prefer popular, well-reviewed places across different neighborhoods and price levels.
            Never invent exact addresses.
        """.trimIndent()

        val userMsg = buildString {
            appendLine("City: $city")
            appendLine("Category: $category")
            if (!query.isNullOrBlank()) appendLine("User intent: $query")
            appendLine("Return exactly $count items.")
            appendLine(
                """
                Schema:
                {
                  "place_type": "restaurants|attractions|activities",
                  "city_or_region": "string",
                  "suggestions": [
                    {
                      "title": "string",
                      "short_description": "string",
                      "area_or_neighborhood": "string",
                      "cuisine_or_tags": ["string"],
                      "price_level": "$|$$|$$$|$$$$",
                      "must_try": "string",
                      "google_maps_query": "string"
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val request = ChatRequest(
            messages = listOf(
                Message(role = "system", content = systemMsg),
                Message(role = "user", content = userMsg)
            ),
            response_format = ResponseFormat("json_object"),
            temperature = 0.3
        )

        val response = OpenAIClient.service.chat(request)

        val json = response.choices.firstOrNull()?.message?.content
            ?: """{"place_type":"$category","city_or_region":"$city","suggestions":[]}"""

        gson.fromJson(json, PlacesPayload::class.java)
    }

    /**
     * Build a concise daily itinerary based on the user's inputs from PlanTripFragment.
     * Returns a Result<String> with a readable plan (not JSON).
     */
    suspend fun planTrip(req: ItineraryRequest): Result<String> = withContext(Dispatchers.IO) {
        val systemMsg = """
            You are an expert travel planner.
            Produce a friendly, concise itinerary in plain text (no JSON, no markdown code fences).
            Assume the user wants a balanced plan with realistic costs in their currency.
        """.trimIndent()

        val userMsg = buildString {
            appendLine("Destination: ${req.destination}")
            appendLine("Holiday type: ${req.holidayType}")
            if (req.startDate != null && req.endDate != null) {
                appendLine("Dates: ${req.startDate} to ${req.endDate}")
            } else {
                appendLine("Dates: not provided; assume 4 days total.")
            }
            appendLine("Currency: ${req.currency}")
            appendLine("Budget (total): ${req.budget ?: 0}")
            appendLine()
            appendLine("Please return:")
            appendLine("1) A 2–3 sentence summary of the trip vibe.")
            appendLine("2) A day-by-day plan (Morning / Afternoon / Evening) for the full duration.")
            appendLine("3) 3–6 suggested places to eat/visit with one-line reasons.")
            appendLine("4) Transport tips, estimated daily cost ranges in ${req.currency}, and 2 practical safety notes.")
            appendLine("Keep the total plan under ~350 words.")
        }

        val request = ChatRequest(
            messages = listOf(
                Message(role = "system", content = systemMsg),
                Message(role = "user", content = userMsg)
            ),
            // We want plain text back, not JSON:
            response_format = ResponseFormat("text"),
            temperature = 0.2
        )

        runCatching {
            val response = OpenAIClient.service.chat(request)
            val text = response.choices.firstOrNull()?.message?.content?.trim()
            require(!text.isNullOrEmpty()) { "Empty AI response" }
            text
        }
    }

    /**
     * NEW: Generate a **structured, per-day plan** for the Day Planner RecyclerView.
     * Use this from PlanItineraryFragment to render each "day_planner_item".
     */
    suspend fun generateDayPlans(
        req: ItineraryRequest,
        requestedDays: Int
    ): Result<DayPlansPayload> = withContext(Dispatchers.IO) {
        // Resolve how many days to ask the model for.
        val days = resolveDays(req.startDate, req.endDate, requestedDays)

        val systemMsg = """
            You are an expert travel planner. Output ONLY valid JSON that matches the schema.
            The itinerary must be feasible, varied, and aligned with the holiday type.
            Use 24-hour times. Include 2–5 items per day, mixing food, sights, and experiences.
            If dates are provided, set the "date" field in ISO yyyy-MM-dd and correct weekday.
            Avoid exact addresses; titles should be recognizable.
        """.trimIndent()

        val userMsg = buildString {
            appendLine("Destination: ${req.destination}")
            appendLine("Holiday type: ${req.holidayType}")
            appendLine("Currency: ${req.currency}")
            appendLine("Budget (total): ${req.budget ?: 0}")
            appendLine("Start date (optional): ${req.startDate ?: "null"}")
            appendLine("End date (optional): ${req.endDate ?: "null"}")
            appendLine("Days to return: $days (must be exactly this many)")
            appendLine()
            appendLine("Schema:")
            appendLine(
                """
                {
                  "destination": "string",
                  "days_total": $days,
                  "days": [
                    {
                      "index": 1,
                      "date": "yyyy-MM-dd or null",
                      "weekday": "e.g. SUNDAY or null",
                      "items": [
                        { "time": "HH:mm", "title": "string", "details": "string (optional)" }
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val request = ChatRequest(
            messages = listOf(
                Message(role = "system", content = systemMsg),
                Message(role = "user", content = userMsg)
            ),
            response_format = ResponseFormat("json_object"),
            temperature = 0.25
        )

        runCatching {
            val response = OpenAIClient.service.chat(request)
            val json = response.choices.firstOrNull()?.message?.content
                ?: throw IllegalStateException("Empty AI response")

            val parsed = gson.fromJson(json, DayPlansPayload::class.java)
            require(parsed.days_total == days && parsed.days.size == days) {
                "AI returned ${parsed.days.size}/${parsed.days_total} days, expected $days"
            }
            parsed
        }
    }

    /**
     * NEW: Summarize a venue into Overview + bullet Highlights for the details screen.
     * Returns a small structured object so the UI can bind directly.
     */
    suspend fun generatePlaceOverviewAndHighlights(
        title: String,
        address: String,
        snippet: String
    ): PlaceAiSummary = withContext(Dispatchers.IO) {
        val systemMsg = """
            You are a concise travel copywriter. Output ONLY valid JSON.
            Keep it factual, visitor-friendly, and avoid hype. Max 70 words in overview.
            Highlights must be a short bullet list, each bullet starting with "• ".
        """.trimIndent()

        val userMsg = buildString {
            appendLine("Title: $title")
            if (address.isNotBlank()) appendLine("Address: $address")
            if (snippet.isNotBlank()) {
                appendLine("Context:")
                appendLine(snippet)
            }
            appendLine(
                """
                Output schema:
                {
                  "overview": "string (<= ~70 words)",
                  "highlights": "string with multiple lines, each starting with '• '"
                }
                """.trimIndent()
            )
        }

        val request = ChatRequest(
            messages = listOf(
                Message(role = "system", content = systemMsg),
                Message(role = "user", content = userMsg)
            ),
            response_format = ResponseFormat("json_object"),
            temperature = 0.2
        )

        val response = OpenAIClient.service.chat(request)
        val json = response.choices.firstOrNull()?.message?.content
            ?: """{"overview":"","highlights":""}"""

        // Be defensive: default to empty strings if parsing fails or keys are missing
        runCatching { gson.fromJson(json, PlaceAiSummary::class.java) }
            .getOrElse { PlaceAiSummary() }
    }

    /**
     * NEW: Suggest packing items (deduped against items the user already has).
     * Returns a list of (name, reason) pairs.
     */
    suspend fun suggestPackingItems(
        existingItems: List<String>,
        destination: String? = null, // e.g., "Phuket, Thailand"
        tripType: String? = null,    // e.g., "Beach", "City Break"
        count: Int = 10
    ): List<PackingSuggestion> = withContext(Dispatchers.IO) {
        val systemMsg = """
            You are a concise packing assistant.
            Output STRICT JSON only with shape:
            {"items":[{"name":"...", "reason":"..."}]}
            Keep names ≤ 4 words and reasons ≤ 80 chars.
        """.trimIndent()

        val userMsg = buildString {
            appendLine("Suggest travel packing essentials.")
            destination?.takeIf { it.isNotBlank() }?.let { appendLine("Destination: $it") }
            tripType?.takeIf { it.isNotBlank() }?.let { appendLine("Trip type: $it") }
            if (existingItems.isNotEmpty()) appendLine("Already packed: ${existingItems.joinToString()}")
            appendLine("Return up to $count new essentials NOT already packed.")
        }

        val request = ChatRequest(
            messages = listOf(
                Message(role = "system", content = systemMsg),
                Message(role = "user", content = userMsg)
            ),
            response_format = ResponseFormat("json_object"),
            temperature = 0.4
        )

        runCatching {
            val response = OpenAIClient.service.chat(request)
            val json = response.choices.firstOrNull()?.message?.content.orEmpty()
            val wrapper = gson.fromJson(json.ifBlank { """{"items":[]}""" }, PackingSuggestionsWrapper::class.java)
            wrapper.items.orEmpty().filter { it.name.isNotBlank() }
        }.getOrElse { emptyList() }
    }

    // --- helpers -------------------------------------------------------------

    private fun resolveDays(start: String?, end: String?, fallback: Int): Int {
        if (fallback > 0) return fallback
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
            runCatching {
                val s = fmt.parse(start)!!.time
                val e = fmt.parse(end)!!.time
                val diff = max(0, TimeUnit.MILLISECONDS.toDays(e - s).toInt()) + 1
                max(1, diff)
            }.getOrDefault(4)
        } else 4
        // default 4-day plan if we can't infer
    }
}

/* ------------------------- MODELS FOR DAY PLANNER ------------------------- */

data class DayPlansPayload(
    val destination: String = "",
    val days_total: Int = 0,
    val days: List<DayPlan> = emptyList()
)

data class DayPlan(
    val index: Int = 0,
    val date: String? = null,     // yyyy-MM-dd or null
    val weekday: String? = null,  // e.g. MONDAY
    val items: List<DayItem> = emptyList()
)

data class DayItem(
    val time: String = "",        // "09:00"
    val title: String = "",       // "Breakfast at Cafe Roma"
    val details: String? = null   // optional note
)

/* ------------------------- MODEL FOR PLACE SUMMARY ------------------------ */

data class PlaceAiSummary(
    val overview: String = "",
    val highlights: String = ""   // multi-line string starting with "• " bullets
)

/* ------------------------- MODELS FOR PACKING SUGGESTIONS ----------------- */

data class PackingSuggestionsWrapper(
    val items: List<PackingSuggestion>? = emptyList()
)

data class PackingSuggestion(
    val name: String = "",
    val reason: String = ""
)
