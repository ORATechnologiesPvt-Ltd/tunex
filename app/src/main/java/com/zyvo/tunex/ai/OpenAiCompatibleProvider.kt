package com.zyvo.tunex.ai

import com.zyvo.tunex.core.Outcome
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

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

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = HttpClient(CIO) {
        install(HttpTimeout) {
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
            val userContent = buildJsonArray {
                add(buildJsonObject {
                    put("type", JsonPrimitive("text"))
                    put("text", JsonPrimitive(user))
                })
                if (useVision && !imageBase64.isNullOrBlank()) {
                    add(buildJsonObject {
                        put("type", JsonPrimitive("image_url"))
                        put("image_url", buildJsonObject {
                            put("url", JsonPrimitive("data:image/jpeg;base64,$imageBase64"))
                            put("detail", JsonPrimitive("high"))
                        })
                    })
                }
            }

            val body = buildJsonObject {
                put("model", JsonPrimitive(model))
                put("temperature", JsonPrimitive(0.2))
                put("max_tokens", JsonPrimitive(1200))
                put("response_format", buildJsonObject {
                    put("type", JsonPrimitive("json_object"))
                })
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("system"))
                        put("content", JsonPrimitive(system))
                    })
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", userContent)
                    })
                })
            }

            val endpoint = baseUrl.trimEnd('/') + "/chat/completions"
            val response = client.post(endpoint) {
                headers.append("Authorization", "Bearer $apiKey")
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
            val raw = response.body<String>()
            if (response.status.value !in 200..299) {
                return Outcome.Failure("HTTP ${response.status.value}: ${raw.take(240)}")
            }
            val root = json.parseToJsonElement(raw).jsonObject
            val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject?.get("content")?.takeUnless { it is JsonNull }
                ?.jsonPrimitive?.content
                ?: return Outcome.Failure("Empty model response: ${raw.take(240)}")

            val cleaned = content.trim()
                .removePrefix("```json").removePrefix("```")
                .removeSuffix("```").trim()
            Outcome.Success(json.decodeFromString(cleaned))
        } catch (t: Throwable) {
            Outcome.Failure(t.message ?: t::class.java.simpleName, t)
        }
    }

    fun close() = client.close()
}
