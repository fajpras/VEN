package com.ven.app.data.api

import com.google.gson.annotations.SerializedName
import com.ven.app.data.api.models.ApiResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class NotifikasiItemModel(
    @SerializedName("id") val id: String = "",
    @SerializedName("event") val event: String = "umum",
    @SerializedName("judul") val judul: String = "",
    @SerializedName("pesan") val pesan: String = "",
    @SerializedName("id_undangan") val idUndangan: Int? = null,
    @SerializedName("judul_pameran") val judulPameran: String? = null,
    @SerializedName("waktu_iso") val waktuIso: String? = null,
    @SerializedName("dibaca") val dibaca: Boolean = false,
    @SerializedName("dibaca_pada") val dibacaPada: String? = null,
    @SerializedName("dibuat_pada") val dibuatPada: String? = null,
)

data class NotifikasiListData(
    @SerializedName("unread_count") val unreadCount: Int = 0,
    @SerializedName("data") val data: List<NotifikasiItemModel> = emptyList(),
    @SerializedName("current_page") val currentPage: Int = 1,
    @SerializedName("last_page") val lastPage: Int = 1,
    @SerializedName("total") val total: Int = 0,
)

data class TandaiBacaData(
    @SerializedName("id") val id: String? = null,
    @SerializedName("dibaca") val dibaca: Boolean = true,
    @SerializedName("unread_count") val unreadCount: Int = 0,
)

data class FcmTokenRequest(
    @SerializedName("token") val token: String,
    @SerializedName("platform") val platform: String = "android",
)

interface ApiNotifikasiService {

    @GET("notifikasi")
    suspend fun getNotifikasi(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): Response<ApiResponse<NotifikasiListData>>

    @POST("notifikasi/{id}/baca")
    suspend fun tandaiTerbaca(
        @Path("id") id: String,
    ): Response<ApiResponse<TandaiBacaData>>

    @POST("notifikasi/baca-semua")
    suspend fun tandaiSemuaTerbaca(): Response<ApiResponse<TandaiBacaData>>

    @POST("fcm-token")
    suspend fun simpanTokenFcm(
        @Body request: FcmTokenRequest,
    ): Response<ApiResponse<Unit>>

    @DELETE("fcm-token")
    suspend fun hapusTokenFcm(
        @Query("token") token: String? = null,
    ): Response<ApiResponse<Map<String, Any>>>
}

object ApiNotifikasi {
    private val service: ApiNotifikasiService by lazy {
        ApiClient.createService(ApiNotifikasiService::class.java)
    }

    /**
     * Mengambil daftar notifikasi pengguna secara terpaginasi beserta jumlah notifikasi belum terbaca,
     * dengan pemetaan pesan error HTTP 401/403/404.
     */
    suspend fun getNotifikasi(page: Int = 1, perPage: Int = 20): Result<NotifikasiListData> {
        return try {
            val res = service.getNotifikasi(page = page, perPage = perPage)
            val body = res.body()
            if (res.isSuccessful && body?.data != null) {
                Result.success(body.data)
            } else {
                val msg = when (res.code()) {
                    401 -> "Sesi Anda telah berakhir. Silakan masuk kembali."
                    403 -> "Anda tidak memiliki izin mengakses notifikasi."
                    404 -> "Layanan notifikasi tidak ditemukan."
                    else -> body?.message ?: "Gagal memuat notifikasi (${res.code()})."
                }
                Result.failure(ApiHttpException(res.code(), msg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Tidak dapat terhubung ke server. Periksa koneksi internet Anda.", e))
        }
    }

    /**
     * Menandai satu notifikasi sebagai sudah terbaca dan mengembalikan jumlah sisa belum terbaca terbaru.
     */
    suspend fun tandaiTerbaca(id: String): Result<TandaiBacaData> {
        return try {
            val res = service.tandaiTerbaca(id)
            val body = res.body()
            if (res.isSuccessful && body?.data != null) {
                Result.success(body.data)
            } else {
                Result.failure(ApiHttpException(res.code(), body?.message ?: "Gagal menandai notifikasi terbaca."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Menandai seluruh notifikasi pengguna sebagai sudah terbaca.
     */
    suspend fun tandaiSemuaTerbaca(): Result<Int> {
        return try {
            val res = service.tandaiSemuaTerbaca()
            if (res.isSuccessful) {
                Result.success(res.body()?.data?.unreadCount ?: 0)
            } else {
                Result.failure(ApiHttpException(res.code(), res.body()?.message ?: "Gagal menandai semua notifikasi."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mendaftarkan atau memperbarui token FCM perangkat Android ke backend agar dapat menerima notifikasi push.
     */
    suspend fun simpanTokenFcm(token: String): Result<Unit> {
        return try {
            val res = service.simpanTokenFcm(FcmTokenRequest(token = token, platform = "android"))
            if (res.isSuccessful) Result.success(Unit)
            else Result.failure(ApiHttpException(res.code(), "Gagal menyimpan token FCM (${res.code()})."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Menghapus token FCM perangkat dari backend (misalnya saat pengguna logout).
     */
    suspend fun hapusTokenFcm(token: String? = null): Result<Unit> {
        return try {
            val res = service.hapusTokenFcm(token)
            if (res.isSuccessful) Result.success(Unit)
            else Result.failure(ApiHttpException(res.code(), "Gagal menghapus token FCM (${res.code()})."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
