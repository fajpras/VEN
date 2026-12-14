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
 * Tautan rekomendasi pameran/karya terverifikasi dari backend untuk dibuka langsung dari chat AI.
 */
data class AiRecommendationModel(
    @SerializedName("tipe")
    val tipe: String = "pameran",
    @SerializedName("id")
    val id: String = "",
    @SerializedName("judul")
    val judul: String = "",
    @SerializedName("subjudul")
    val subjudul: String = "",
)

/**
 * Model data request dan response untuk API AI Assistant (DESIGN.md §8.12.6).
 * Endpoint Laravel: POST /api/ai/tanya (throttled 10/min, Sanctum auth).
 */
data class AiChatRequest(
    @SerializedName("pertanyaan")
    val pertanyaan: String,
    @SerializedName("bahasa")
    val bahasa: String = "id",
    @SerializedName("riwayat")
    val riwayat: List<AiChatHistoryEntry> = emptyList(),
)

data class AiChatResponse(
    @SerializedName("jawaban")
    val jawaban: String? = null,
    @SerializedName("rekomendasi")
    val rekomendasi: List<AiRecommendationModel>? = null,
)

data class AiChatReply(
    val jawaban: String,
    val rekomendasi: List<AiRecommendationModel> = emptyList(),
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

    /**
     * Mengirim pertanyaan dan maksimal 6 riwayat percakapan terakhir ke asisten AI (`/ai/tanya`),
     * termasuk penanganan batas permintaan (429) dan penyaringan tautan rekomendasi yang valid.
     */
    suspend fun tanyaDenganRekomendasi(
        pertanyaan: String,
        riwayat: List<AiChatHistoryEntry> = emptyList(),
        bahasa: String = "id",
    ): Result<AiChatReply> {
        return try {
            val safeHistory = riwayat
                .takeLast(6)
                .mapNotNull { entry ->
                    val cleaned = entry.teks.trim().take(1000)
                    if (cleaned.isEmpty()) null else entry.copy(teks = cleaned)
                }
            val safeLang = if (bahasa.lowercase().startsWith("en")) "en" else "id"

            val response = service.tanyaAi(
                AiChatRequest(
                    pertanyaan = pertanyaan.trim().take(1000),
                    bahasa = safeLang,
                    riwayat = safeHistory,
                ),
            )
            val data = response.body()?.data
            val jawaban = data?.jawaban
            if (response.isSuccessful && jawaban != null) {
                Result.success(
                    AiChatReply(
                        jawaban = jawaban,
                        rekomendasi = data.rekomendasi.orEmpty().filter { it.id.isNotBlank() && it.judul.isNotBlank() },
                    ),
                )
            } else if (response.code() == 429) {
                val msg = if (safeLang == "en") {
                    "Request limit reached. Please try again shortly."
                } else {
                    "Batas permintaan tercapai. Silakan coba beberapa saat lagi."
                }
                Result.failure(Exception(msg))
            } else {
                val errorMsg = ApiClient.parseError(response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Tidak dapat terhubung ke asisten AI"))
        }
    }

    /**
     * Mengirim pertanyaan ke asisten AI dan hanya mengembalikan teks jawabannya tanpa daftar rekomendasi.
     */
    suspend fun tanya(
        pertanyaan: String,
        riwayat: List<AiChatHistoryEntry> = emptyList(),
        bahasa: String = "id",
    ): Result<String> = tanyaDenganRekomendasi(pertanyaan, riwayat, bahasa).map { it.jawaban }
}
