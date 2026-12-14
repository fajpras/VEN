package com.ven.app.data.api

import com.ven.app.data.api.models.ApiResponse
import com.ven.app.data.api.models.KaryaItemModel
import com.ven.app.data.api.models.PaginatedData
import com.ven.app.data.api.models.PameranItemModel
import com.ven.app.data.api.models.SearchSummaryModel
import com.ven.app.data.api.models.UserModel
import com.ven.app.data.api.models.UserProfileDetailModel
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiPencarian {

    /**
     * Mencari ringkasan gabungan karya, pameran, dan pengguna berdasarkan kata kunci dan filter kategori.
     */
    @GET("pencarian")
    suspend fun searchSemua(
        @Query("q") query: String? = null,
        @Query("tipe") tipe: String = "semua",
        @Query("kategori[]") kategori: List<String>? = null,
    ): Response<ApiResponse<SearchSummaryModel>>

    /**
     * Mencari karya secara terpaginasi dengan opsi kata kunci, filter kategori, pengecualian ID, dan refresh.
     */
    @GET("pencarian")
    suspend fun searchKarya(
        @Query("q") query: String? = null,
        @Query("tipe") tipe: String = "karya",
        @Query("page") page: Int = 1,
        @Query("exclude") exclude: String? = null,
        @Query("refresh") refresh: Boolean? = null,
        @Query("kategori[]") kategori: List<String>? = null,
    ): Response<ApiResponse<PaginatedData<KaryaItemModel>>>

    /**
     * Mencari pameran secara terpaginasi berdasarkan kata kunci dan filter kategori.
     */
    @GET("pencarian")
    suspend fun searchPameran(
        @Query("q") query: String? = null,
        @Query("tipe") tipe: String = "pameran",
        @Query("page") page: Int = 1,
        @Query("refresh") refresh: Boolean? = null,
        @Query("kategori[]") kategori: List<String>? = null,
    ): Response<ApiResponse<PaginatedData<PameranItemModel>>>

    /**
     * Mencari akun pengguna secara terpaginasi berdasarkan kata kunci.
     */
    @GET("pencarian")
    suspend fun searchPengguna(
        @Query("q") query: String? = null,
        @Query("tipe") tipe: String = "pengguna",
        @Query("page") page: Int = 1,
    ): Response<ApiResponse<PaginatedData<UserModel>>>

    /**
     * Mengambil profil publik pengguna beserta daftar karya dan pamerannya berdasarkan ID pengguna.
     */
    @GET("pengguna/{id}")
    suspend fun getDetailPengguna(
        @Path("id") idPengguna: String,
    ): Response<ApiResponse<UserProfileDetailModel>>
}
