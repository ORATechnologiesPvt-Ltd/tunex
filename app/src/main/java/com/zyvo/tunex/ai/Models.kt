package com.zyvo.tunex.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One structured action. The model can only choose from these — never arbitrary code. */
@Serializable
data class AgentAction(
    val type: String = "inspect",
    val text: String = "",
    val x: Int = 500,
    val y: Int = 500,
    val direction: String = "down",
    @SerialName("package") val packageName: String = "",
    val url: String = "",
    val key: String = "back",
    val ms: Long = 600
)

@Serializable
data class AiDecision(
    val thought: String = "",
    val action: AgentAction = AgentAction(),
    @SerialName("requires_approval") val requiresApproval: Boolean = false,
    val done: Boolean = false,
    @SerialName("user_message") val userMessage: String = ""
)

data class ProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val exampleModel: String,
    val note: String,
    val vision: Boolean
)

object ProviderCatalog {
    /** Endpoints from official docs; model IDs are examples the user MUST confirm in Settings. */
    val presets = listOf(
        ProviderPreset(
            "openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o",
            "Chat Completions + image_url + json_object. Verify the model in your account.", true
        ),
        ProviderPreset(
            "openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o",
            "OpenAI-compatible gateway. Vision depends on the chosen model.", true
        ),
        ProviderPreset(
            "deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat",
            "Text-only: the agent falls back to accessibility snapshot. No vision.", false
        ),
        ProviderPreset(
            "qwen", "Qwen (DashScope compatible)", "https://dashscope.aliyuncs.com/compatible-mode/v1",
            "qwen-plus", "OpenAI-compatible mode. Check vision model availability.", false
        ),
        ProviderPreset(
            "custom", "Custom OpenAI-compatible", "", "",
            "Any endpoint that implements POST /chat/completions.", false
        )
    )

    fun byId(id: String): ProviderPreset = presets.firstOrNull { it.id == id } ?: presets.last()
}
