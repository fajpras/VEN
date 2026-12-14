package com.ven.app.data.api

import com.ven.app.data.api.models.ApiResponse
import com.ven.app.data.api.models.BatalUndanganRequest
import com.ven.app.data.api.models.CreateUndanganRequest
import com.ven.app.data.api.models.MasukRuangPrivatModel
import com.ven.app.data.api.models.PaginatedData
import com.ven.app.data.api.models.RiwayatPengajuanPageModel
import com.ven.app.data.api.models.SesiAktifModel
import com.ven.app.data.api.models.TanggapiUndanganRequest
import com.ven.app.data.api.models.UndanganItemModel
import com.ven.app.data.api.models.VoiceTokenModel
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

class ApiHttpException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

interface ApiUndanganService {

    @GET("undangan")
    suspend fun getUndangan(
        @Query("sebagai") sebagai: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int? = 1,
    ): Response<ApiResponse<PaginatedData<UndanganItemModel>>>

    @GET("undangan/sesi-aktif")
    suspend fun getSesiAktif(): Response<ApiResponse<List<SesiAktifModel>>>

    @GET("undangan/riwayat")
    suspend fun getRiwayat(
        @Query("status") status: String? = null,
        @Query("peran") peran: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): Response<ApiResponse<RiwayatPengajuanPageModel>>

    @POST("undangan")
    suspend fun createUndangan(
        @Body request: CreateUndanganRequest,
    ): Response<ApiResponse<UndanganItemModel>>

    @GET("undangan/{id}")
    suspend fun getUndanganDetail(
        @Path("id") id: String,
    ): Response<ApiResponse<UndanganItemModel>>

    @PATCH("undangan/{id}")
    suspend fun tanggapiUndangan(
        @Path("id") id: String,
        @Body request: TanggapiUndanganRequest,
    ): Response<ApiResponse<UndanganItemModel>>

    @POST("undangan/{id}/batal")
    suspend fun batalUndangan(
        @Path("id") id: String,
        @Body request: BatalUndanganRequest,
    ): Response<ApiResponse<UndanganItemModel>>

    @POST("undangan/{id}/masuk")
    suspend fun masukRuangPrivat(
        @Path("id") id: Int,
    ): Response<ApiResponse<MasukRuangPrivatModel>>

    @GET("ruangan/{id}/voice")
    suspend fun getVoiceToken(
        @Path("id") id: Int,
        @Query("undangan") undangan: Int? = null,
    ): Response<ApiResponse<VoiceTokenModel>>
}

object ApiUndangan {

    private val service: ApiUndanganService by lazy {
        ApiClient.createService(ApiUndanganService::class.java)
    }

    /**
     * Mengambil daftar undangan ruang privat secara terpaginasi dengan filter peran (`sebagai`)
     * dan status opsional.
     */
    suspend fun getUndangan(
        sebagai: String? = null,
        status: String? = null,
        page: Int? = 1,
    ): Result<PaginatedData<UndanganItemModel>> {
        return try {
            val response = service.getUndangan(sebagai, status, page)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mengambil daftar sesi ruang privat yang sedang aktif dan dapat dimasuki oleh pengguna.
     */
    suspend fun getSesiAktif(): Result<List<SesiAktifModel>> {
        return try {
            val response = service.getSesiAktif()
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Membuat pengajuan undangan ruang privat baru ke pemilik pameran/ruangan.
     */
    suspend fun createUndangan(request: CreateUndanganRequest): Result<UndanganItemModel> {
        return try {
            val response = service.createUndangan(request)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mengambil detail satu undangan ruang privat berdasarkan ID undangan.
     */
    suspend fun getUndanganDetail(id: String): Result<UndanganItemModel> {
        return try {
            val response = service.getUndanganDetail(id)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mengirim tanggapan (setuju/tolak) terhadap pengajuan undangan ruang privat
     * beserta catatan atau alasan opsional.
     */
    suspend fun tanggapiUndangan(id: String, request: TanggapiUndanganRequest): Result<UndanganItemModel> {
        return try {
            val response = service.tanggapiUndangan(id, request)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Membatalkan pengajuan undangan ruang privat dengan alasan opsional.
     */
    suspend fun batalUndangan(id: String, alasan: String? = null): Result<UndanganItemModel> {
        return try {
            val response = service.batalUndangan(id, BatalUndanganRequest(alasan))
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Memvalidasi hak akses masuk ruang privat ke server dan menghasilkan token sesi
     * serta konfigurasi masuk Unity.
     */
    suspend fun masukRuangPrivat(idUndangan: Int): Result<MasukRuangPrivatModel> {
        return try {
            val response = service.masukRuangPrivat(idUndangan)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mengambil riwayat pengajuan undangan terpaginasi berdasarkan filter status dan peran pengguna.
     */
    suspend fun getRiwayat(
        status: String? = null,
        peran: String? = null,
        page: Int = 1,
    ): Result<RiwayatPengajuanPageModel> {
        return try {
            val response = service.getRiwayat(status = status, peran = peran, page = page)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Tidak dapat terhubung ke server. Periksa koneksi internet Anda.", e))
        }
    }

    /**
     * Mengambil URL dan token LiveKit untuk bergabung ke kanal suara di ruangan tertentu.
     */
    suspend fun voiceToken(idRuangan: Int, idUndangan: Int? = null): Result<VoiceTokenModel> {
        return try {
            val response = service.getVoiceToken(idRuangan, idUndangan)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                Result.failure(ApiHttpException(response.code(), ApiClient.parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
