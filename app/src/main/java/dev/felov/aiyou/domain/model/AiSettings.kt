package dev.felov.aiyou.domain.model

data class AiSettings(
    val apiKey: String = "",
    val baseUrl: String = ProviderPreset.DeepSeek.baseUrl,
    val model: String = ProviderPreset.DeepSeek.defaultModel,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val temperature: Float = DEFAULT_TEMPERATURE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
) {
    val preset: ProviderPreset get() = ProviderPreset.detect(baseUrl)

    val isEndpointValid: Boolean get() = isHttpEndpoint(baseUrl)

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deepseek.com/v1"
        const val DEFAULT_MODEL = "deepseek-chat"
        const val DEFAULT_TEMPERATURE = 0.7f
        const val MIN_TEMPERATURE = 0f
        const val MAX_TEMPERATURE = 2f

        const val DEFAULT_SYSTEM_PROMPT =
            "Ты — aiYou, полезный и дружелюбный ИИ-ассистент. Отвечай точно, " +
                "структурированно и на языке пользователя. Используй Markdown, когда это уместно."

        private fun isHttpEndpoint(value: String): Boolean {
            val lower = value.trim().lowercase()
            return (lower.startsWith("https://") || lower.startsWith("http://")) &&
                lower.length > "https://".length
        }
    }
}

