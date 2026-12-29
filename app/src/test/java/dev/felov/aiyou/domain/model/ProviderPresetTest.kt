package dev.felov.aiyou.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderPresetTest {
    @Test
    fun `detects built-in providers by host`() {
        assertEquals(
            ProviderPreset.DeepSeek,
            ProviderPreset.detect("https://api.deepseek.com/v1"),
        )
        assertEquals(
            ProviderPreset.OpenAI,
            ProviderPreset.detect("https://api.openai.com/v1"),
        )
        assertEquals(
            ProviderPreset.OpenRouter,
            ProviderPreset.detect("https://openrouter.ai/api/v1"),
        )
    }

    @Test
    fun `manual hosts and invalid values become custom`() {
        assertEquals(
            ProviderPreset.Custom,
            ProviderPreset.detect("http://localhost:11434/v1"),
        )
        assertEquals(ProviderPreset.Custom, ProviderPreset.detect(""))
        assertEquals(ProviderPreset.Custom, ProviderPreset.detect("not a url"))
    }

    @Test
    fun `all presets have unique ids and custom is last`() {
        val ids = ProviderPreset.all.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(ProviderPreset.Custom, ProviderPreset.all.last())
        assertEquals(ProviderPreset.Custom, ProviderPreset.byId("missing"))
    }
}

