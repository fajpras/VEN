package com.ven.app.data.api

import com.google.gson.annotations.SerializedName
import com.ven.app.data.api.models.ApiResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Satu entri riwayat percakapan multi-turn untuk dikirim ke POST /api/ai/tanya.
 * peran: "user" atau "model".
 */
data class AiChatHistoryEntry(
    @SerializedName("peran")
    val peran: String,
    @SerializedName("teks")
    val teks: String,
)

/**
 * Model data request dan response untuk API AI Assistant (DESIGN.md §8.12.6).
 * Endpoint Laravel: POST /api/ai/tanya (throttled 10/min, Sanctum auth).
 */
data class AiChatRequest(
    @SerializedName("pertanyaan")
    val pertanyaan: String,
    @SerializedName("riwayat")
    val riwayat: List<AiChatHistoryEntry> = emptyList(),
)

data class AiChatResponse(
    @SerializedName("jawaban")
    val jawaban: String? = null,
)

interface ApiAiChatService {
    @POST("ai/tanya")
    suspend fun tanyaAi(
        @Body request: AiChatRequest,
    ): Response<ApiResponse<AiChatResponse>>
}

object ApiAiChat {
    private val service: ApiAiChatService by lazy {
        ApiClient.createService(ApiAiChatService::class.java)
    }

    suspend fun tanya(
        pertanyaan: String,
        riwayat: List<AiChatHistoryEntry> = emptyList(),
    ): Result<String> {
        return try {
            val safeHistory = riwayat
                .takeLast(6)
                .mapNotNull { entry ->
                    val cleaned = entry.teks.trim().take(1000)
                    if (cleaned.isEmpty()) null else entry.copy(teks = cleaned)
                }

            val response = service.tanyaAi(
                AiChatRequest(
                    pertanyaan = pertanyaan.trim().take(1000),
                    riwayat = safeHistory,
                ),
            )
            val jawaban = response.body()?.data?.jawaban
            if (response.isSuccessful && jawaban != null) {
                Result.success(jawaban)
            } else if (response.code() == 429) {
                Result.failure(Exception("Batas permintaan tercapai. Silakan coba beberapa saat lagi."))
            } else {
                val errorMsg = ApiClient.parseError(response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Tidak dapat terhubung ke asisten AI"))
        }
    }
}
