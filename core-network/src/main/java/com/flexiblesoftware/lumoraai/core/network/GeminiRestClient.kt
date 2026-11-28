package com.flexiblesoftware.lumoraai.core.network

import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.common.ErrorCode
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val tools: List<GeminiToolDeclaration>? = null,
    val generationConfig: GeminiGenerationConfig? = null,
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>,
)

@Serializable
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null,
    val functionCall: GeminiFunctionCall? = null,
    val functionResponse: GeminiFunctionResponse? = null,
)

@Serializable
data class GeminiInlineData(
    val mimeType: String,
    val data: String, // Base64
)

@Serializable
data class GeminiFunctionCall(
    val name: String,
    val args: JsonObject? = null,
)

@Serializable
data class GeminiFunctionResponse(
    val name: String,
    val response: JsonObject,
)

@Serializable
data class GeminiToolDeclaration(
    val functionDeclarations: List<GeminiFunctionDeclaration>,
)

@Serializable
data class GeminiFunctionDeclaration(
    val name: String,
    val description: String,
    val parameters: JsonObject,
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Float? = null,
    val responseModalities: List<String>? = null,
)

@Serializable
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val usageMetadata: GeminiUsageMetadata? = null,
    val error: GeminiApiError? = null,
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null,
)

@Serializable
data class GeminiUsageMetadata(
    val promptTokenCount: Int = 0,
    val candidatesTokenCount: Int = 0,
    val totalTokenCount: Int = 0,
)

@Serializable
data class GeminiApiError(
    val code: Int = 0,
    val message: String = "",
    val status: String = "",
)

@Serializable
data class GeminiModelListResponse(
    val models: List<GeminiModelInfo> = emptyList(),
)

@Serializable
data class GeminiModelInfo(
    val name: String,
    val displayName: String? = null,
    @SerialName("supportedGenerationMethods")
    val supportedGenerationMethods: List<String> = emptyList(),
)

@Singleton
class GeminiRestClient @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) {
    private val baseUrl = "https://generativelanguage.googleapis.com/v1beta"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateContent(
        apiKey: String,
        modelId: String,
        request: GeminiGenerateRequest,
    ): AppResult<GeminiGenerateResponse> = withContext(dispatchers.io) {
        if (apiKey.isBlank()) {
            return@withContext AppResult.Error(
                message = "Gemini API key is not configured. Add your key in Settings -> AI Settings.",
                code = ErrorCode.UNAUTHORIZED,
            )
        }
        val cleanModel = modelId.removePrefix("models/").trim()
        val url = "$baseUrl/models/$cleanModel:generateContent"
        val bodyStr = json.encodeToString(request)
        val httpRequest = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(bodyStr.toRequestBody(jsonMediaType))
            .build()

        executeCall(httpRequest) { raw ->
            json.decodeFromString<GeminiGenerateResponse>(raw)
        }
    }

    suspend fun listModels(apiKey: String): AppResult<GeminiModelListResponse> =
        withContext(dispatchers.io) {
            if (apiKey.isBlank()) {
                return@withContext AppResult.Error("API key is empty.", code = ErrorCode.UNAUTHORIZED)
            }
            val httpRequest = Request.Builder()
                .url("$baseUrl/models")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()
            executeCall(httpRequest) { raw ->
                json.decodeFromString<GeminiModelListResponse>(raw)
            }
        }

    private fun <T> executeCall(request: Request, parse: (String) -> T): AppResult<T> {
        return try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    AppResult.Success(parse(raw))
                } else {
                    val apiErr = runCatching {
                        json.decodeFromString<GeminiGenerateResponse>(raw).error
                    }.getOrNull()
                    val code = when (response.code) {
                        401, 403 -> ErrorCode.UNAUTHORIZED
                        404 -> ErrorCode.MODEL_UNAVAILABLE
                        429 -> ErrorCode.RATE_LIMITED
                        else -> ErrorCode.UNKNOWN
                    }
                    val detail = apiErr?.message?.takeIf { it.isNotBlank() }
                        ?: "Gemini API error (HTTP ${response.code})"
                    AppResult.Error(message = detail, code = code)
                }
            }
        } catch (e: IOException) {
            AppResult.Error(
                message = "Network error communicating with Gemini API: ${e.message}",
                cause = e,
                code = ErrorCode.NETWORK_UNAVAILABLE,
            )
        } catch (e: Exception) {
            AppResult.Error(
                message = "Unexpected Gemini API failure: ${e.message}",
                cause = e,
                code = ErrorCode.UNKNOWN,
            )
        }
    }
}
