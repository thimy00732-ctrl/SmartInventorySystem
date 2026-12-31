package com.smartinventory.rag.llm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GeminiPart(
    val text: String? = null,
    val thought: Boolean? = null
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

@Serializable
data class EmbedContentRequest(
    val model: String,
    val content: GeminiContent,
    @SerialName("taskType")
    val taskType: String? = null,
    @SerialName("outputDimensionality")
    val outputDimensionality: Int? = null
)

@Serializable
data class EmbeddingValues(
    val values: List<Float> = emptyList()
)

@Serializable
data class EmbedContentResponse(
    val embedding: EmbeddingValues? = null
)

@Serializable
data class GenerationConfig(
    val temperature: Double = 0.2,
    @SerialName("maxOutputTokens")
    val maxOutputTokens: Int = 1024
)

@Serializable
data class GenerateContentRequest(
    val contents: List<GeminiContent>,
    @SerialName("systemInstruction")
    val systemInstruction: GeminiContent? = null,
    @SerialName("generationConfig")
    val generationConfig: GenerationConfig? = null
)

@Serializable
data class CandidateContent(
    val parts: List<GeminiPart> = emptyList()
)

@Serializable
data class GenerateCandidate(
    val content: CandidateContent? = null,
    val finishReason: String? = null
)

@Serializable
data class GenerateContentResponse(
    val candidates: List<GenerateCandidate> = emptyList()
)