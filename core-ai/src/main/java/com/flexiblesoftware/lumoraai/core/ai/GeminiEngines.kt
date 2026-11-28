package com.flexiblesoftware.lumoraai.core.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.common.ErrorCode
import com.flexiblesoftware.lumoraai.core.database.AiHistoryDao
import com.flexiblesoftware.lumoraai.core.database.AiHistoryEntity
import com.flexiblesoftware.lumoraai.core.database.SecureApiKeyStore
import com.flexiblesoftware.lumoraai.core.database.SettingsRepository
import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.flexiblesoftware.lumoraai.core.network.GeminiContent
import com.flexiblesoftware.lumoraai.core.network.GeminiGenerateRequest
import com.flexiblesoftware.lumoraai.core.network.GeminiGenerationConfig
import com.flexiblesoftware.lumoraai.core.network.GeminiInlineData
import com.flexiblesoftware.lumoraai.core.network.GeminiPart
import com.flexiblesoftware.lumoraai.core.network.GeminiRestClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class AssistantReply(
    val text: String,
    val proposedToolCalls: List<ValidatedEditorToolCall> = emptyList(),
    val modelUsed: String,
    val totalTokens: Int = 0,
)

data class AiImageEditOutput(
    val editedBitmap: Bitmap,
    val commentary: String?,
    val modelUsed: String,
    val totalTokens: Int = 0,
)

@Singleton
class GeminiAssistantEngine @Inject constructor(
    private val restClient: GeminiRestClient,
    private val apiKeyStore: SecureApiKeyStore,
    private val settingsRepository: SettingsRepository,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun testConnection(): AppResult<String> {
        val key = apiKeyStore.getGeminiApiKey()
        return when (val res = restClient.listModels(key)) {
            is AppResult.Success -> {
                val count = res.data.models.size
                AppResult.Success("Connected to Gemini API ($count models accessible).")
            }
            is AppResult.Error -> res
        }
    }

    suspend fun askAssistant(
        userMessage: String,
        currentDocument: CanvasDocument?,
        attachedPreviewBitmap: Bitmap? = null,
    ): AppResult<AssistantReply> = withContext(dispatchers.io) {
        val settings = settingsRepository.settings.first()
        val modelId = if (attachedPreviewBitmap != null) {
            settings.imageUnderstandingModelId
        } else {
            settings.assistantModelId
        }
        val key = apiKeyStore.getGeminiApiKey()

        val projectContext = buildString {
            appendLine("You are the Lumora AI Studio Assistant inside an Android photo & graphic design editor.")
            appendLine("When the user asks for an action supported by your declared tools, invoke the appropriate tool rather than only describing manual steps.")
            appendLine("Never claim to execute arbitrary code or shell commands.")
            if (currentDocument != null) {
                appendLine("Current project: '${currentDocument.name}' (${currentDocument.width}x${currentDocument.height}), layers=${currentDocument.layers.size}, activeLayerId=${currentDocument.activeLayerId}.")
                currentDocument.layers.take(15).forEach { layer ->
                    appendLine("- Layer [${layer.id}]: ${layer.name} (visible=${layer.visible}, locked=${layer.locked}, opacity=${layer.opacity})")
                }
            }
        }

        val parts = buildList {
            if (attachedPreviewBitmap != null) {
                add(
                    GeminiPart(
                        inlineData = GeminiInlineData(
                            mimeType = "image/jpeg",
                            data = bitmapToBase64Jpeg(attachedPreviewBitmap, quality = 80),
                        )
                    )
                )
            }
            add(GeminiPart(text = userMessage))
        }

        val request = GeminiGenerateRequest(
            contents = listOf(GeminiContent(role = "user", parts = parts)),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = projectContext))),
            tools = AssistantToolRegistry.declarations(),
            generationConfig = GeminiGenerationConfig(temperature = 0.5f),
        )

        when (val result = restClient.generateContent(key, modelId, request)) {
            is AppResult.Success -> {
                val candidateParts = result.data.candidates.firstOrNull()?.content?.parts.orEmpty()
                val text = candidateParts.mapNotNull { it.text }.joinToString("\n").trim()
                val toolCalls = candidateParts.mapNotNull { part ->
                    part.functionCall?.let { fc ->
                        AssistantToolRegistry.validate(fc.name, fc.args).getOrNull()
                    }
                }
                AppResult.Success(
                    AssistantReply(
                        text = text.ifBlank {
                            if (toolCalls.isNotEmpty()) "I've prepared ${toolCalls.size} editor action(s) for your project."
                            else "No response text was returned by Gemini."
                        },
                        proposedToolCalls = toolCalls,
                        modelUsed = modelId,
                        totalTokens = result.data.usageMetadata?.totalTokenCount ?: 0,
                    )
                )
            }
            is AppResult.Error -> {
                if (result.code == ErrorCode.MODEL_UNAVAILABLE) {
                    AppResult.Error(
                        message = "Model '$modelId' is unavailable. Try switching to '${AiModelCatalog.fallbackAssistantModel()}' in Settings -> AI Settings.",
                        code = result.code,
                    )
                } else {
                    result
                }
            }
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap, quality: Int): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}

@Singleton
class GeminiImageEditEngine @Inject constructor(
    private val restClient: GeminiRestClient,
    private val apiKeyStore: SecureApiKeyStore,
    private val settingsRepository: SettingsRepository,
    private val aiHistoryDao: AiHistoryDao,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun editImage(
        sourceBitmap: Bitmap,
        prompt: String,
        operationType: String,
        projectId: String? = null,
        maskBitmap: Bitmap? = null,
    ): AppResult<AiImageEditOutput> = withContext(dispatchers.io) {
        val settings = settingsRepository.settings.first()
        val modelId = settings.imageEditingModelId
        if (!AiModelCatalog.isKnownImageModel(modelId)) {
            return@withContext AppResult.Error(
                message = "Configured model '$modelId' does not appear to support native image editing. Select an image model such as '${AiModelCatalog.fallbackImageModel()}' or 'gemini-nano-banana-2.1' in Settings -> AI Settings.",
                code = ErrorCode.CAPABILITY_UNSUPPORTED,
            )
        }

        val key = apiKeyStore.getGeminiApiKey()
        val parts = buildList {
            add(
                GeminiPart(
                    inlineData = GeminiInlineData(
                        mimeType = "image/png",
                        data = bitmapToBase64Png(sourceBitmap),
                    )
                )
            )
            if (maskBitmap != null) {
                add(
                    GeminiPart(
                        inlineData = GeminiInlineData(
                            mimeType = "image/png",
                            data = bitmapToBase64Png(maskBitmap),
                        )
                    )
                )
            }
            val instruction = if (maskBitmap != null) {
                "Using the second image as a white-on-black selection mask over the first image, perform the following edit accurately while preserving unmasked areas: $prompt"
            } else {
                "Edit the provided image according to this instruction while preserving natural realism and composition: $prompt"
            }
            add(GeminiPart(text = instruction))
        }

        val request = GeminiGenerateRequest(
            contents = listOf(GeminiContent(role = "user", parts = parts)),
            generationConfig = GeminiGenerationConfig(
                responseModalities = listOf("TEXT", "IMAGE"),
            ),
        )

        val response = restClient.generateContent(key, modelId, request)
        when (response) {
            is AppResult.Success -> {
                val resParts = response.data.candidates.firstOrNull()?.content?.parts.orEmpty()
                val imagePart = resParts.firstOrNull { it.inlineData != null }?.inlineData
                val textPart = resParts.mapNotNull { it.text }.joinToString("\n").takeIf { it.isNotBlank() }

                if (imagePart == null) {
                    recordHistory(projectId, prompt, modelId, operationType, "NO_IMAGE_RETURNED")
                    return@withContext AppResult.Error(
                        message = textPart ?: "Model '$modelId' did not return an edited image. Check model capabilities or adjust your prompt.",
                        code = ErrorCode.CAPABILITY_UNSUPPORTED,
                    )
                }

                val bytes = Base64.decode(imagePart.data, Base64.DEFAULT)
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@withContext AppResult.Error("Failed to decode image returned by Gemini.")

                recordHistory(projectId, prompt, modelId, operationType, "SUCCESS")
                AppResult.Success(
                    AiImageEditOutput(
                        editedBitmap = decoded,
                        commentary = textPart,
                        modelUsed = modelId,
                        totalTokens = response.data.usageMetadata?.totalTokenCount ?: 0,
                    )
                )
            }
            is AppResult.Error -> {
                recordHistory(projectId, prompt, modelId, operationType, "ERROR:${response.code}")
                if (response.code == ErrorCode.MODEL_UNAVAILABLE) {
                    AppResult.Error(
                        message = "Image model '$modelId' is unavailable. Try '${AiModelCatalog.fallbackImageModel()}' in Settings -> AI Settings.",
                        code = response.code,
                    )
                } else {
                    response
                }
            }
        }
    }

    private suspend fun recordHistory(
        projectId: String?,
        prompt: String,
        modelId: String,
        operationType: String,
        status: String,
    ) {
        aiHistoryDao.insert(
            AiHistoryEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                prompt = prompt,
                modelId = modelId,
                operationType = operationType,
                inputImagePath = null,
                outputImagePath = null,
                status = status,
                createdAtEpochMs = System.currentTimeMillis(),
            )
        )
    }

    private fun bitmapToBase64Png(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
