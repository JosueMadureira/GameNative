package app.gamenative.ai

enum class CustomAiProvider(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val baseUrl: String,
    val keyHint: String,
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        defaultModel = "gemini-2.5-flash",
        baseUrl = "https://generativelanguage.googleapis.com",
        keyHint = "AIza...",
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultModel = "gpt-4.1-mini",
        baseUrl = "https://api.openai.com/v1",
        keyHint = "sk-...",
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        defaultModel = "deepseek-chat",
        baseUrl = "https://api.deepseek.com/v1",
        keyHint = "sk-...",
    ),
    ANTHROPIC(
        id = "anthropic",
        displayName = "Anthropic",
        defaultModel = "claude-sonnet-4-20250514",
        baseUrl = "https://api.anthropic.com/v1",
        keyHint = "sk-ant-...",
    ),
    ;

    companion object {
        fun fromId(id: String?): CustomAiProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI
    }
}
