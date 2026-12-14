package com.ven.app.data.api

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.ven.app.data.api.models.AuthData
import com.ven.app.data.api.models.UserModel
import com.ven.app.util.DateFormatter
import com.ven.app.util.FcmTokenManager
import com.ven.app.util.SecurePrefs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SavedAccount(
    val idPengguna: String,
    val nama: String = "",
    val namaPanggilan: String = "",
    val email: String = "",
    val fotoProfil: String? = null,
    val role: String? = null,
    val onboardingSelesai: Boolean? = null,
    val token: String? = null,
    val tokenExpiresAt: String? = null,
    val savedAt: Long = System.currentTimeMillis(),
) {
    val displayHandle: String
        get() = when {
            namaPanggilan.isNotBlank() && namaPanggilan.startsWith("@") -> namaPanggilan
            namaPanggilan.isNotBlank() -> "@$namaPanggilan"
            email.isNotBlank() -> email
            else -> nama
        }

    val loginIdentifier: String
        get() = email.ifBlank { namaPanggilan }
}

internal interface SessionStorage {
    fun getActive(key: String): String?
    fun putActive(key: String, value: String?)
    fun clearActive()
    fun getAccountsRaw(): String?
    fun putAccountsRaw(value: String?)
    fun clearAccounts()
}

private class AndroidSessionStorage(context: Context) : SessionStorage {
    private val appContext = context.applicationContext
    private val activePrefs: SharedPreferences =
        appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val accountsPrefs: SharedPreferences =
        appContext.getSharedPreferences(PREF_ACCOUNTS_NAME, Context.MODE_PRIVATE)

    /**
     * Membaca nilai sesi terenkripsi dari SharedPreferences; jika masih berupa plaintext legacy,
     * nilainya dimigrasi otomatis ke format terenkripsi.
     */
    override fun getActive(key: String): String? {
        val stored = activePrefs.getString(key, null) ?: return null
        val decrypted = SecurePrefs.decrypt(stored)
        if (decrypted != null) return decrypted

        // Migrasi diam-diam dari nilai legacy plaintext ke terenkripsi
        val migrated = SecurePrefs.encrypt(stored)
        if (migrated != null) {
            activePrefs.edit().putString(key, migrated).apply()
            return stored
        }
        return null
    }

    /**
     * Mengenkripsi nilai sesi lalu menyimpannya ke SharedPreferences aktif,
     * atau menghapus key jika nilainya kosong.
     */
    override fun putActive(key: String, value: String?) {
        val encrypted = if (value.isNullOrBlank()) null else SecurePrefs.encrypt(value)
        activePrefs.edit().apply {
            if (encrypted == null) remove(key) else putString(key, encrypted)
        }.apply()
    }

    override fun clearActive() {
        activePrefs.edit().clear().apply()
    }

    /**
     * Membaca daftar akun tersimpan dalam bentuk JSON dengan mendekripsi payload,
     * atau mengembalikan nilai mentah sebagai fallback legacy.
     */
    override fun getAccountsRaw(): String? {
        val stored = accountsPrefs.getString(KEY_SAVED_ACCOUNTS, null) ?: return null
        return SecurePrefs.decrypt(stored) ?: stored
    }

    /**
     * Mengenkripsi JSON daftar akun tersimpan sebelum ditulis ke SharedPreferences.
     */
    override fun putAccountsRaw(value: String?) {
        val encrypted = if (value.isNullOrBlank()) null else SecurePrefs.encrypt(value)
        accountsPrefs.edit().apply {
            if (encrypted == null) remove(KEY_SAVED_ACCOUNTS) else putString(KEY_SAVED_ACCOUNTS, encrypted)
        }.apply()
    }

    override fun clearAccounts() {
        accountsPrefs.edit().clear().apply()
    }

    companion object {
        private const val PREF_NAME = "ven_auth_pref"
        private const val PREF_ACCOUNTS_NAME = "ven_saved_accounts_pref"
        private const val KEY_SAVED_ACCOUNTS = "saved_accounts_json"
    }
}

class SessionManager internal constructor(
    private val appContext: Context?,
    private val storage: SessionStorage,
    private val onSwitchAccountCleanup: (() -> Unit)? = null,
    private val onLogoutFcmCleanup: (() -> Unit)? = null,
) {

    constructor(context: Context) : this(
        appContext = context.applicationContext,
        storage = AndroidSessionStorage(context.applicationContext),
        onSwitchAccountCleanup = {
            FcmTokenManager.clearSeenNotifications(context.applicationContext)
            FcmTokenManager.syncIfLoggedIn(context.applicationContext)
        },
        onLogoutFcmCleanup = {
            FcmTokenManager.clearOnLogout(context.applicationContext)
        },
    )

    private val gson = Gson()
    private val accountsListType = object : TypeToken<List<SavedAccount>>() {}.type
    private val refreshMutex = Mutex()

    private val _activeUser = MutableStateFlow(readUserFromStorage())
    val activeUser: StateFlow<UserModel?> = _activeUser.asStateFlow()

    private val _isLoggedInFlow = MutableStateFlow(!getToken().isNullOrBlank())
    val isLoggedInFlow: StateFlow<Boolean> = _isLoggedInFlow.asStateFlow()

    private val _savedAccounts = MutableStateFlow(readSavedAccountsFromStorage())
    val savedAccounts: StateFlow<List<SavedAccount>> = _savedAccounts.asStateFlow()

    private val _pendingLoginIdentifier = MutableStateFlow<String?>(null)
    val pendingLoginIdentifier: StateFlow<String?> = _pendingLoginIdentifier.asStateFlow()

    private val _sessionExpiredEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val sessionExpiredEvents: SharedFlow<String> = _sessionExpiredEvents.asSharedFlow()

    @Volatile
    private var lastRefreshCheckMs: Long = 0L

    /**
     * Menyimpan token, waktu kedaluwarsa, dan data pengguna hasil autentikasi ke sesi aktif
     * serta daftar akun tersimpan, lalu memperbarui state reaktif.
     */
    fun saveAuthSession(authData: AuthData) {
        val token = authData.token
        val expiresAt = authData.expiresAt
        val user = authData.pengguna
        if (!token.isNullOrBlank()) {
            storage.putActive(KEY_TOKEN, token)
        }
        if (!expiresAt.isNullOrBlank()) {
            storage.putActive(KEY_TOKEN_EXPIRES_AT, expiresAt)
        }
        if (user != null) {
            storage.putActive(KEY_USER, gson.toJson(user))
            upsertSavedAccount(user = user, token = token ?: getToken(), tokenExpiresAt = expiresAt ?: getTokenExpiresAt())
        }
        lastRefreshCheckMs = System.currentTimeMillis()
        _pendingLoginIdentifier.value = null
        syncReactiveState()
    }

    /**
     * Memperbarui token akses dan waktu kedaluwarsanya pada sesi aktif serta entri akun terkait
     * di daftar akun tersimpan.
     */
    fun saveToken(token: String?, expiresAt: String? = null) {
        storage.putActive(KEY_TOKEN, token)
        if (expiresAt != null) {
            storage.putActive(KEY_TOKEN_EXPIRES_AT, expiresAt)
        }
        val currentUser = getUser()
        if (!token.isNullOrBlank() && currentUser != null) {
            upsertSavedAccount(currentUser, token, expiresAt ?: getTokenExpiresAt())
        }
        syncReactiveState()
    }

    fun getToken(): String? = storage.getActive(KEY_TOKEN)

    fun getTokenExpiresAt(): String? = storage.getActive(KEY_TOKEN_EXPIRES_AT)

    /**
     * Menyimpan profil pengguna aktif ke penyimpanan sesi dan menyinkronkannya ke daftar akun tersimpan
     * bila token masih tersedia.
     */
    fun saveUser(user: UserModel?) {
        val userJson = if (user != null) gson.toJson(user) else null
        storage.putActive(KEY_USER, userJson)
        val currentToken = getToken()
        if (user != null && !currentToken.isNullOrBlank()) {
            upsertSavedAccount(user, currentToken, getTokenExpiresAt())
        }
        syncReactiveState()
    }

    /**
     * Menyimpan data pengguna terbaru tanpa menghilangkan field yang tidak
     * dikirim oleh endpoint profil (mis. role dan status onboarding).
     */
    fun updateUser(user: UserModel?) {
        if (user == null) return

        val lama = getUser()
        val merged = user.copy(
            role = user.role ?: lama?.role,
            onboardingSelesai = user.onboardingSelesai ?: lama?.onboardingSelesai,
        )
        saveUser(merged)
    }

    fun getUser(): UserModel? = _activeUser.value ?: readUserFromStorage()

    private fun readUserFromStorage(): UserModel? {
        val userJson = storage.getActive(KEY_USER) ?: return null
        return try {
            gson.fromJson(userJson, UserModel::class.java)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Menghapus sesi aktif saja tanpa menghapus daftar akun tersimpan.
     */
    fun clearActiveSession(notifyFcmLogout: Boolean = false) {
        if (notifyFcmLogout) {
            onLogoutFcmCleanup?.invoke()
        }
        storage.clearActive()
        lastRefreshCheckMs = 0L
        syncReactiveState()
    }

    /**
     * Dipanggil saat pengguna logout eksplisit: menghapus token milik akun aktif saja
     * dan membersihkan sesi aktif sambil mempertahankan akun tersimpan lainnya.
     */
    fun clearSession() {
        val activeId = getUser()?.idPengguna
        if (!activeId.isNullOrBlank()) {
            clearTokenForAccount(activeId)
        }
        clearActiveSession(notifyFcmLogout = true)
    }

    /**
     * Menghapus token akun yang kedaluwarsa/dicabut (401) saja tanpa menyentuh token akun lain,
     * lalu menyimpan identifier akun tersebut agar layar Login terisi otomatis.
     */
    fun dropActiveAccountToken(prefillLogin: Boolean = true, reason: String? = null) {
        val currentUser = getUser()
        val activeId = currentUser?.idPengguna
        if (!activeId.isNullOrBlank()) {
            clearTokenForAccount(activeId)
        }
        if (prefillLogin && currentUser != null) {
            val identifier = currentUser.email?.takeIf { it.isNotBlank() }
                ?: currentUser.namaPanggilan?.takeIf { it.isNotBlank() }
            if (!identifier.isNullOrBlank()) {
                _pendingLoginIdentifier.value = identifier
            }
        }
        clearActiveSession(notifyFcmLogout = false)
        reason?.takeIf { it.isNotBlank() }?.let { _sessionExpiredEvents.tryEmit(it) }
    }

    /**
     * Mengambil sekaligus menghapus identifier akun yang ditunda untuk pengisian otomatis pada layar login.
     */
    fun consumePendingLoginIdentifier(): String? {
        val id = _pendingLoginIdentifier.value
        _pendingLoginIdentifier.value = null
        return id
    }

    /**
     * Berpindah ke akun tersimpan tanpa memanggil `/auth/logout` pada akun lain.
     * Mengembalikan `true` jika akun memiliki token valid, atau `false` jika token kosong
     * (caller mengarahkan ke Login dengan identifier akun tersebut terisi otomatis).
     */
    fun switchAccount(accountId: String): Boolean {
        val account = _savedAccounts.value.firstOrNull { it.idPengguna == accountId } ?: return false
        val accountToken = account.token?.takeIf { it.isNotBlank() }
        if (accountToken == null) {
            _pendingLoginIdentifier.value = account.loginIdentifier.takeIf { it.isNotBlank() }
            clearActiveSession(notifyFcmLogout = false)
            return false
        }

        val userModel = UserModel(
            idPengguna = account.idPengguna,
            nama = account.nama,
            namaPanggilan = account.namaPanggilan,
            email = account.email,
            fotoProfil = account.fotoProfil,
            role = account.role,
            onboardingSelesai = account.onboardingSelesai,
        )
        storage.putActive(KEY_TOKEN, accountToken)
        storage.putActive(KEY_TOKEN_EXPIRES_AT, account.tokenExpiresAt)
        storage.putActive(KEY_USER, gson.toJson(userModel))
        lastRefreshCheckMs = 0L
        _pendingLoginIdentifier.value = null
        upsertSavedAccount(userModel, accountToken, account.tokenExpiresAt)
        syncReactiveState()
        onSwitchAccountCleanup?.invoke()
        return true
    }

    /**
     * Menghapus akun tertentu dari daftar akun tersimpan dan membersihkan sesi aktif
     * bila akun tersebut sedang digunakan.
     */
    fun removeSavedAccount(accountId: String) {
        val currentActiveId = getUser()?.idPengguna
        val updated = _savedAccounts.value.filterNot { it.idPengguna == accountId }
        writeSavedAccountsToStorage(updated)
        if (currentActiveId == accountId) {
            clearActiveSession(notifyFcmLogout = true)
        } else {
            syncReactiveState()
        }
    }

    /**
     * Menghapus seluruh sesi aktif dan daftar akun tersimpan dari perangkat serta memicu pembersihan token FCM.
     */
    fun removeAllAccounts() {
        onLogoutFcmCleanup?.invoke()
        storage.clearActive()
        storage.clearAccounts()
        lastRefreshCheckMs = 0L
        _pendingLoginIdentifier.value = null
        syncReactiveState()
    }

    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank()

    /**
     * Memperbarui token sesi secara thread-safe menggunakan [refreshMutex] apabila masa berlaku mendekati batas
     * atau interval pengecekan terlampaui; otomatis mencabut token aktif jika server mengembalikan 401.
     */
    suspend fun refreshActiveSessionIfNeeded(
        force: Boolean = false,
        refreshCall: suspend () -> Result<AuthData> = { ApiLogin.refresh() },
    ): Boolean {
        if (!isLoggedIn()) return false
        return refreshMutex.withLock {
            if (!isLoggedIn()) return@withLock false
            val nowMs = System.currentTimeMillis()
            val expiresMs = DateFormatter.parseIsoToMillis(getTokenExpiresAt())
            val needsRefresh = force ||
                expiresMs == null ||
                (expiresMs - nowMs) < REFRESH_WINDOW_MS ||
                (nowMs - lastRefreshCheckMs) > REFRESH_INTERVAL_MS

            if (!needsRefresh) return@withLock true

            val result = refreshCall()
            val authData = result.getOrNull()
            if (result.isSuccess && authData != null) {
                val effectiveToken = authData.token?.takeIf { it.isNotBlank() } ?: getToken()
                val existingUser = getUser()
                val mergedUser = authData.pengguna?.let { incoming ->
                    incoming.copy(
                        role = incoming.role ?: existingUser?.role,
                        onboardingSelesai = incoming.onboardingSelesai ?: existingUser?.onboardingSelesai,
                    )
                } ?: existingUser

                if (!effectiveToken.isNullOrBlank()) {
                    storage.putActive(KEY_TOKEN, effectiveToken)
                }
                if (!authData.expiresAt.isNullOrBlank()) {
                    storage.putActive(KEY_TOKEN_EXPIRES_AT, authData.expiresAt)
                }
                if (mergedUser != null) {
                    storage.putActive(KEY_USER, gson.toJson(mergedUser))
                    upsertSavedAccount(
                        user = mergedUser,
                        token = effectiveToken,
                        tokenExpiresAt = authData.expiresAt ?: getTokenExpiresAt(),
                    )
                }
                lastRefreshCheckMs = System.currentTimeMillis()
                syncReactiveState()
                true
            } else {
                val err = result.exceptionOrNull()
                if (err is ApiHttpException && err.statusCode == 401) {
                    dropActiveAccountToken(prefillLogin = true, reason = err.message)
                }
                false
            }
        }
    }

    /**
     * Mengosongkan token dan waktu kedaluwarsa untuk akun tertentu pada daftar akun tersimpan
     * tanpa menghapus profilnya.
     */
    private fun clearTokenForAccount(accountId: String) {
        val current = readSavedAccountsFromStorage()
        if (current.none { it.idPengguna == accountId }) return
        val updated = current.map { account ->
            if (account.idPengguna == accountId) {
                account.copy(token = null, tokenExpiresAt = null)
            } else {
                account
            }
        }
        writeSavedAccountsToStorage(updated)
    }

    /**
     * Menambahkan atau memperbarui entri akun di daftar akun tersimpan dengan mempertahankan metadata
     * yang ada serta membatasi jumlah maksimal akun.
     */
    private fun upsertSavedAccount(
        user: UserModel,
        token: String?,
        tokenExpiresAt: String?,
    ) {
        val id = user.idPengguna?.takeIf { it.isNotBlank() }
            ?: user.email?.takeIf { it.isNotBlank() }
            ?: user.namaPanggilan?.takeIf { it.isNotBlank() }
            ?: return

        val current = readSavedAccountsFromStorage()
        val existing = current.firstOrNull {
            it.idPengguna == id ||
                (!user.email.isNullOrBlank() && it.email.equals(user.email, ignoreCase = true))
        }
        val entry = SavedAccount(
            idPengguna = user.idPengguna?.takeIf { it.isNotBlank() } ?: existing?.idPengguna ?: id,
            nama = user.nama?.takeIf { it.isNotBlank() } ?: existing?.nama.orEmpty(),
            namaPanggilan = user.namaPanggilan?.takeIf { it.isNotBlank() } ?: existing?.namaPanggilan.orEmpty(),
            email = user.email?.takeIf { it.isNotBlank() } ?: existing?.email.orEmpty(),
            fotoProfil = user.fotoProfil ?: existing?.fotoProfil,
            role = user.role ?: existing?.role,
            onboardingSelesai = user.onboardingSelesai ?: existing?.onboardingSelesai,
            token = token?.takeIf { it.isNotBlank() } ?: existing?.token,
            tokenExpiresAt = tokenExpiresAt?.takeIf { it.isNotBlank() } ?: existing?.tokenExpiresAt,
            savedAt = System.currentTimeMillis(),
        )
        val filtered = current.filterNot {
            it.idPengguna == entry.idPengguna ||
                (entry.email.isNotBlank() && it.email.equals(entry.email, ignoreCase = true))
        }
        val updated = (listOf(entry) + filtered).take(MAX_SAVED_ACCOUNTS)
        writeSavedAccountsToStorage(updated)
    }

    /**
     * Memuat daftar akun tersimpan dari penyimpanan terenkripsi dengan fallback list kosong jika gagal deserialisasi.
     */
    private fun readSavedAccountsFromStorage(): List<SavedAccount> {
        val raw = storage.getAccountsRaw() ?: return emptyList()
        return try {
            gson.fromJson<List<SavedAccount>>(raw, accountsListType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeSavedAccountsToStorage(accounts: List<SavedAccount>) {
        try {
            if (accounts.isEmpty()) {
                storage.putAccountsRaw(null)
            } else {
                storage.putAccountsRaw(gson.toJson(accounts, accountsListType))
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Menyinkronkan seluruh StateFlow sesi (`activeUser`, `isLoggedInFlow`, dan `savedAccounts`)
     * dari data penyimpanan terkini.
     */
    private fun syncReactiveState() {
        _activeUser.value = readUserFromStorage()
        _isLoggedInFlow.value = !getToken().isNullOrBlank()
        _savedAccounts.value = readSavedAccountsFromStorage()
    }

    companion object {
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_USER = "auth_user"
        private const val KEY_TOKEN_EXPIRES_AT = "auth_token_expires_at"
        private const val MAX_SAVED_ACCOUNTS = 8
        private const val REFRESH_WINDOW_MS = 14L * 24L * 60L * 60L * 1000L
        private const val REFRESH_INTERVAL_MS = 12L * 60L * 60L * 1000L

        @Volatile
        private var INSTANCE: SessionManager? = null

        /**
         * Mengembalikan instance singleton [SessionManager] yang aman terhadap akses multi-thread.
         */
        fun getInstance(context: Context): SessionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SessionManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
