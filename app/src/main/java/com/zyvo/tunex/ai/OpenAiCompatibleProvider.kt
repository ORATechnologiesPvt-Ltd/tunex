package com.zyvo.tunex.ai

import com.zyvo.tunex.core.Outcome

interface AiProvider {
    val label: String
    suspend fun decide(system: String, user: String, imageBase64: String?): Outcome<AiDecision>
}

/**
 * Genuine OpenAI-compatible Chat Completions adapter.
 * Verified against official docs: POST {baseUrl}/chat/completions,
 * image_url accepts base64 data URLs, response_format json_object forces JSON.
 * Works for OpenAI, OpenRouter, DeepSeek, Qwen-compatible and custom endpoints.
 */
class OpenAiCompatibleProvider(
    private val baseUrl: String,
    private val model: String,
    private val apiKey: String,
    private val useVision: Boolean,
    override val label: String = "OpenAI-compatible"
) : AiProvider {

    private val json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = io.ktor.client.HttpClient(io.ktor.client.engine.cio.CIO) {
        install(io.ktor.client.plugins.HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 60_000
            socketTimeoutMillis = 60_000
        }
    }

    override suspend fun decide(system: String, user: String, imageBase64: String?): Outcome<AiDecision> {
        if (baseUrl.isBlank()) return Outcome.Failure("API base URL is empty — set it in Settings")
        if (model.isBlank()) return Outcome.Failure("Model is empty — set it in Settings")
        if (apiKey.isBlank()) return Outcome.Failure("API key is empty — add it in Settings")

        return try {
            val userContent = kotlinx.serialization.json.buildJsonArray {
                add(kotlinx.serialization.json.buildJsonObject {
                    put("type", kotlinx.serialization.json.JsonPrimitive("text"))
                    put("text", kotlinx.serialization.json.JsonPrimitive(user))
                })
                if (useVision && !imageBase64.isNullOrBlank()) {
                    add(kotlinx.serialization.json.buildJsonObject {
                        put("type", kotlinx.serialization.json.JsonPrimitive("image_url"))
                        put("image_url", kotlinx.serialization.json.buildJsonObject {
                            put("url", kotlinx.serialization.json.JsonPrimitive("data:image/jpeg;base64,$imageBase64"))
                            put("detail", kotlinx.serialization.json.JsonPrimitive("high"))
                        })
                    })
                }
            }

            val body = kotlinx.serialization.json.buildJsonObject {
                put("model", kotlinx.serialization.json.JsonPrimitive(model))
                put("temperature", kotlinx.serialization.json.JsonPrimitive(0.2))
                put("max_tokens", kotlinx.serialization.json.JsonPrimitive(1200))
                put("response_format", kotlinx.serialization.json.buildJsonObject {
                    put("type", kotlinx.serialization.json.JsonPrimitive("json_object"))
                })
                put("messages", kotlinx.serialization.json.buildJsonArray {
                    add(kotlinx.serialization.json.buildJsonObject {
                        put("role", kotlinx.serialization.json.JsonPrimitive("system"))
                        put("content", kotlinx.serialization.json.JsonPrimitive(system))
                    })
                    add(kotlinx.serialization.json.buildJsonObject {
                        put("role", kotlinx.serialization.json.JsonPrimitive("user"))
                        put("content", userContent)
                    })
                })
            }

            val endpoint = baseUrl.trimEnd('/') + "/chat/completions"
            val response = client.post(endpoint) {
                io.ktor.http.headers.append("Authorization", "Bearer $apiKey")
                io.ktor.http.contentType(io.ktor.http.ContentType.Application.Json)
                setBody(body.toString())
            }
            val raw = response.bodyAsText()
            if (response.status.value !in 200..299) {
                throw IllegalStateException("HTTP ${response.status.value}: ${raw.take(240)}")
            }
            val root = json.parseToJsonElement(raw).jsonObject
            val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject?.get("content")?.takeUnless { it is kotlinx.serialization.json.JsonNull }
                ?.jsonPrimitive?.content
                ?: throw IllegalStateException("Empty model response: ${raw.take(240)}")

            val cleaned = content.trim()
                .removePrefix("```json").removePrefix("```")
                .removeSuffix("```").trim()
            Outcome.Success(json.decodeFromString<AiDecision>(cleaned))
        } catch (t: Throwable) {
            Outcome.Failure(t.message ?: t::class.java.simpleName, t)
        }
    }

    fun close() = client.close()
}
