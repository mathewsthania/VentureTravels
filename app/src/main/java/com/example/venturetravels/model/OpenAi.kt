package com.example.venturetravels.model

data class AIRequest(
    val model: String,
    val messages: List<Map<String, String>>,
    val max_tokens: Int = 200
)

data class AIResponse(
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
}