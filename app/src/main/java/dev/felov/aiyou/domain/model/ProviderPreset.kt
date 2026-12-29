package dev.felov.aiyou.domain.model

import dev.felov.aiyou.domain.util.EndpointUrl

data class ModelSuggestion(
    val id: String,
    val label: String,
)

data class ProviderPreset(
    val id: String,
    val displayName: String,
    val description: String,
    val baseUrl: String,
    val defaultModel: String,
    val models: List<ModelSuggestion>,
    val keyHint: String,
) {
    val isCustom: Boolean get() = id == CUSTOM_ID

    companion object {
        const val CUSTOM_ID = "custom"

        val DeepSeek = ProviderPreset(
            id = "deepseek",
            displayName = "DeepSeek",
            description = "Быстрый API DeepSeek с поддержкой рассуждающих моделей",
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            models = listOf(
                ModelSuggestion("deepseek-chat", "DeepSeek Chat"),
                ModelSuggestion("deepseek-reasoner", "DeepSeek Reasoner"),
            ),
            keyHint = "sk-…",
        )

        val OpenAI = ProviderPreset(
            id = "openai",
            displayName = "OpenAI",
            description = "Официальный OpenAI API",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o",
            models = listOf(
                ModelSuggestion("gpt-4o", "GPT-4o"),
                ModelSuggestion("gpt-4o-mini", "GPT-4o mini"),
                ModelSuggestion("gpt-4.1", "GPT-4.1"),
                ModelSuggestion("gpt-4.1-mini", "GPT-4.1 mini"),
            ),
            keyHint = "sk-…",
        )

        val OpenRouter = ProviderPreset(
            id = "openrouter",
            displayName = "OpenRouter",
            description = "Один ключ для моделей разных провайдеров",
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "deepseek/deepseek-chat",
            models = listOf(
                ModelSuggestion("deepseek/deepseek-chat", "DeepSeek Chat"),
                ModelSuggestion("openai/gpt-4o-mini", "GPT-4o mini"),
                ModelSuggestion("anthropic/claude-3.5-sonnet", "Claude 3.5 Sonnet"),
            ),
            keyHint = "sk-or-v1-…",
        )

        val Custom = ProviderPreset(
            id = CUSTOM_ID,
            displayName = "Свой сервер",
            description = "Любой OpenAI-совместимый эндпоинт: LM Studio, Ollama, vLLM и другие",
            baseUrl = "",
            defaultModel = "",
            models = emptyList(),
            keyHint = "Ключ сервера (может быть пустым)",
        )

        val all: List<ProviderPreset> = listOf(DeepSeek, OpenAI, OpenRouter, Custom)

        fun byId(id: String): ProviderPreset = all.firstOrNull { it.id == id } ?: Custom

        /**
         * Пресет определяется по хосту Base URL, поэтому ручное изменение адреса
         * сразу переключает интерфейс в режим «Свой сервер».
         */
        fun detect(baseUrl: String): ProviderPreset {
            val host = EndpointUrl.hostOf(baseUrl) ?: return Custom
            return all.firstOrNull { preset ->
                !preset.isCustom && EndpointUrl.hostOf(preset.baseUrl) == host
            } ?: Custom
        }
    }
}

