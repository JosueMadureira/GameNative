package app.gamenative.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomAiProviderTest {

    @Test
    fun `all four providers are exposed in expected order`() {
        assertEquals(
            listOf("Google Gemini", "OpenAI", "DeepSeek", "Anthropic"),
            CustomAiProvider.entries.map { it.displayName },
        )
    }

    @Test
    fun `fromId resolves known providers and defaults to gemini`() {
        assertEquals(CustomAiProvider.GEMINI, CustomAiProvider.fromId("gemini"))
        assertEquals(CustomAiProvider.OPENAI, CustomAiProvider.fromId("OPENAI"))
        assertEquals(CustomAiProvider.DEEPSEEK, CustomAiProvider.fromId("deepseek"))
        assertEquals(CustomAiProvider.ANTHROPIC, CustomAiProvider.fromId("anthropic"))
        assertEquals(CustomAiProvider.GEMINI, CustomAiProvider.fromId("unknown"))
        assertEquals(CustomAiProvider.GEMINI, CustomAiProvider.fromId(null))
    }
}
