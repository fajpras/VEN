package com.ven.app.data.api.models

import com.google.gson.annotations.SerializedName

data class UndanganItemModel(
    @SerializedName("id_undangan")
    val idUndangan: Int,

    @SerializedName("id_pengguna")
    val idPengguna: String,

    @SerializedName("id_ruangan")
    val idRuangan: Int,

    @SerializedName("status")
    val status: String,

    @SerializedName("waktu")
    val waktu: String,

    @SerializedName("durasi_menit")
    val durasiMenit: Int = 30,

    @SerializedName("jendela_mulai")
    val jendelaMulai: String? = null,

    @SerializedName("jendela_berakhir")
    val jendelaBerakhir: String? = null,

    @SerializedName("bisa_masuk")
    val bisaMasuk: Boolean = false,

    @SerializedName("kadaluarsa_pada")
    val kadaluarsaPada: String? = null,

    @SerializedName("catatan")
    val catatan: String? = null,

    @SerializedName("alasan")
    val alasan: String? = null,

    @SerializedName("tautan")
    val tautan: String? = null,

    @SerializedName("ruangan")
    val ruangan: RuanganModel? = null,

    @SerializedName("pengguna")
    val pengguna: PenggunaRingkasModel? = null,
) {
    val deepLink: String?
        get() = tautan?.takeIf { it.isNotBlank() }?.let { "ven://diskusi/$it" }
}

data class RuanganModel(
    @SerializedName("id_ruangan")
    val idRuangan: Int,

    @SerializedName("id_pameran")
    val idPameran: String? = null,

    @SerializedName("jenis")
    val jenis: String? = null,

    @SerializedName("pameran")
    val pameran: PameranRingkasModel? = null,
)

data class PameranRingkasModel(
    @SerializedName("id_pameran")
    val idPameran: String,

    @SerializedName("judul")
    val judul: String,

    @SerializedName("id_pengguna")
    val idPengguna: String? = null,

    @SerializedName("banner")
    val banner: String? = null,
)

data class PenggunaRingkasModel(
    @SerializedName("id_pengguna")
    val idPengguna: String,

    @SerializedName("nama")
    val nama: String,

    @SerializedName("nama_panggilan")
    val namaPanggilan: String? = null,

    @SerializedName("foto_profil")
    val fotoProfil: String? = null,
)

data class CreateUndanganRequest(
    @SerializedName("id_ruangan")
    val idRuangan: Int? = null,

    @SerializedName("id_pameran")
    val idPameran: String? = null,

    @SerializedName("id_karya")
    val idKarya: String? = null,

    @SerializedName("waktu")
    val waktu: String,

    @SerializedName("durasi_menit")
    val durasiMenit: Int = 30,

    @SerializedName("catatan")
    val catatan: String? = null,
)

data class TanggapiUndanganRequest(
    @SerializedName("status")
    val status: String,

    @SerializedName("catatan")
    val catatan: String? = null,

    @SerializedName("alasan")
    val alasan: String? = null,
)

data class BatalUndanganRequest(
    @SerializedName("alasan")
    val alasan: String? = null,
)

data class SesiAktifModel(
    @SerializedName("id_undangan")
    val idUndangan: Int,

    @SerializedName("id_ruangan")
    val idRuangan: Int,

    @SerializedName("id_pameran")
    val idPameran: String,

    @SerializedName("judul_pameran")
    val judulPameran: String,

    @SerializedName("banner_pameran")
    val bannerPameran: String? = null,

    @SerializedName("waktu")
    val waktu: String? = null,

    @SerializedName("waktu_wib")
    val waktuWib: String? = null,

    @SerializedName("durasi_menit")
    val durasiMenit: Int = 30,

    @SerializedName("jendela_mulai")
    val jendelaMulai: String? = null,

    @SerializedName("jendela_berakhir")
    val jendelaBerakhir: String? = null,

    @SerializedName("bisa_masuk")
    val bisaMasuk: Boolean = false,

    @SerializedName("peran")
    val peran: String = "visitor",

    @SerializedName("status")
    val status: String = "disetujui",

    @SerializedName("catatan")
    val catatan: String? = null,
)

data class MasukRuangPrivatModel(
    @SerializedName("session_token")
    val sessionToken: String,

    @SerializedName("expires_at")
    val expiresAt: String? = null,

    @SerializedName("id_undangan")
    val idUndangan: Int,

    @SerializedName("room_id")
    val roomId: String,

    @SerializedName("exhibition_id")
    val exhibitionId: String,

    @SerializedName("exhibition_title")
    val exhibitionTitle: String = "",

    @SerializedName("user_id")
    val userId: String = "",

    @SerializedName("display_name")
    val displayName: String = "",

    @SerializedName("role")
    val role: String = "visitor",

    @SerializedName("mode")
    val mode: String = "private",

    @SerializedName("can_voice")
    val canVoice: Boolean = true,
)

data class VoiceTokenModel(
    @SerializedName("url")
    val url: String? = null,

    @SerializedName("room")
    val room: String,

    @SerializedName("token")
    val token: String,
)

data class AksesTautanModel(
    @SerializedName("status_akses")
    val statusAkses: String,

    @SerializedName("id_undangan")
    val idUndangan: Int,

    @SerializedName("id_ruangan")
    val idRuangan: Int,

    @SerializedName("id_pameran")
    val idPameran: String? = null,

    @SerializedName("judul_pameran")
    val judulPameran: String? = null,

    @SerializedName("waktu")
    val waktu: String? = null,

    @SerializedName("durasi_menit")
    val durasiMenit: Int? = 30,

    @SerializedName("bisa_masuk")
    val bisaMasuk: Boolean = false,

    @SerializedName("kadaluarsa_pada")
    val kadaluarsaPada: String? = null,
)

data class RiwayatPihakLainModel(
    @SerializedName("id_pengguna")
    val idPengguna: String? = null,

    @SerializedName("nama")
    val nama: String = "Pengguna",

    @SerializedName("foto_profil")
    val fotoProfil: String? = null,
)

data class RiwayatPengajuanItemModel(
    @SerializedName("id_undangan")
    val idUndangan: Int,

    @SerializedName("id_ruangan")
    val idRuangan: Int? = null,

    @SerializedName("id_pameran")
    val idPameran: String? = null,

    @SerializedName("judul_pameran")
    val judulPameran: String = "Pameran VEN",

    @SerializedName("banner_pameran")
    val bannerPameran: String? = null,

    @SerializedName("peran_saya")
    val peranSaya: String = "pengunjung",

    @SerializedName("pihak_lain")
    val pihakLain: RiwayatPihakLainModel? = null,

    @SerializedName("status")
    val status: String = "diproses",

    @SerializedName("waktu")
    val waktu: String? = null,

    @SerializedName("waktu_wib")
    val waktuWib: String? = null,

    @SerializedName("durasi_menit")
    val durasiMenit: Int = 30,

    @SerializedName("catatan")
    val catatan: String? = null,

    @SerializedName("alasan")
    val alasan: String? = null,

    @SerializedName("bisa_masuk")
    val bisaMasuk: Boolean = false,
)

data class RiwayatPengajuanPageModel(
    @SerializedName("data")
    val data: List<RiwayatPengajuanItemModel> = emptyList(),

    @SerializedName("current_page")
    val currentPage: Int = 1,

    @SerializedName("last_page")
    val lastPage: Int = 1,

    @SerializedName("total")
    val total: Int = 0,
)
