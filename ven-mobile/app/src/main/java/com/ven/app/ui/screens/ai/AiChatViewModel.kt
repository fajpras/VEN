package com.ven.app.ui.screens.ai

import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ven.app.R
import com.ven.app.VenApplication
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.AiChatHistoryEntry
import com.ven.app.data.api.ApiAiChat
import com.ven.app.data.api.SessionManager
import com.ven.app.data.preference.AiChatHistoryPreferences
import com.ven.app.data.preference.AiChatHistoryStore
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AiChatViewModel(
    private val historyPrefs: AiChatHistoryStore? = try {
        AiChatHistoryPreferences.getInstance(VenApplication.instance)
    } catch (_: Exception) {
        null
    },
) : ViewModel() {

    private var chatJob: Job? = null
    private var activeUserOverride: String? = null

    private val currentUserId: String
        get() = activeUserOverride ?: try {
            SessionManager.getInstance(VenApplication.instance).getUser()?.idPengguna ?: "guest"
        } catch (_: Exception) {
            "guest"
        }

    /**
     * Menginisialisasi sesi chat AI untuk `userId` tertentu dengan membatalkan job
     * yang sedang berjalan dan memuat riwayat percakapan lokal milik pengguna tersebut.
     */
    fun onSessionReady(userId: String) {
        if (userId.isBlank()) return
        if (activeUserOverride == userId) return
        activeUserOverride = userId
        chatJob?.cancel()
        val loaded = historyPrefs?.loadHistory(userId) ?: emptyList()
        _uiState.value = AiChatUiState(chatHistory = loaded)
    }

    /**
     * Mereset sesi chat AI dengan menghapus override pengguna aktif, membatalkan
     * permintaan AI yang berjalan, dan mengosongkan state UI.
     */
    fun resetSession() {
        activeUserOverride = null
        chatJob?.cancel()
        _uiState.value = AiChatUiState()
    }

    private val _uiState = MutableStateFlow(
        AiChatUiState(
            chatHistory = historyPrefs?.loadHistory(
                try {
                    SessionManager.getInstance(VenApplication.instance).getUser()?.idPengguna ?: "guest"
                } catch (_: Exception) {
                    "guest"
                }
            ) ?: emptyList(),
        )
    )
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    /**
     * Mengirim pertanyaan pengguna ke `ApiAiChat.tanyaDenganRekomendasi` beserta maks.
     * 6 pesan terakhir sebagai konteks, lalu menyimpan balasan (atau fallback) ke riwayat lokal.
     */
    fun onSendMessage() {
        val currentInput = _uiState.value.inputText.trim()
        if (currentInput.isBlank() || _uiState.value.isAiTyping) return

        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            sender = ChatSender.User,
            text = currentInput,
            timestamp = System.currentTimeMillis(),
            status = MessageStatus.Sent,
        )

        val previousHistory = _uiState.value.messages
            .takeLast(6)
            .map { msg ->
                AiChatHistoryEntry(
                    peran = if (msg.sender == ChatSender.User) "user" else "model",
                    teks = msg.text,
                )
            }

        val updatedMessages = _uiState.value.messages + userMessage
        val activeChatId = _uiState.value.currentChatId ?: UUID.randomUUID().toString()

        _uiState.update { current ->
            current.copy(
                currentChatId = activeChatId,
                messages = updatedMessages,
                inputText = "",
                isAiTyping = true,
                errorMessage = null,
            )
        }

        chatJob = viewModelScope.launch {
            val activeLanguage = resolveActiveLanguage()
            val result = ApiAiChat.tanyaDenganRekomendasi(
                pertanyaan = currentInput,
                riwayat = previousHistory,
                bahasa = activeLanguage,
            )
            val reply = result.getOrNull()

            if (_uiState.value.currentChatId != activeChatId) return@launch

            val rawResponse = reply?.jawaban
            val isValidResponse = rawResponse != null && !rawResponse.contains("belum dikonfigurasi")
            val aiResponseText = if (isValidResponse) {
                rawResponse
            } else {
                getFallbackResponse(currentInput)
            }
            val recommendations = if (isValidResponse) {
                reply?.rekomendasi.orEmpty().map { rec ->
                    AiRecommendationLink(
                        tipe = rec.tipe,
                        id = rec.id,
                        judul = rec.judul,
                        subjudul = rec.subjudul,
                    )
                }
            } else {
                emptyList()
            }

            val aiMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = ChatSender.Ai,
                text = aiResponseText,
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.Sent,
                recommendations = recommendations,
            )

            _uiState.update { current ->
                val finalMessages = current.messages + aiMessage
                val existingHistory = current.chatHistory.toMutableList()
                val index = existingHistory.indexOfFirst { it.id == activeChatId }

                val conversationTitle = if (currentInput.length > 28) {
                    currentInput.take(28) + "..."
                } else {
                    currentInput
                }

                if (index != -1) {
                    existingHistory[index] = existingHistory[index].copy(
                        lastUpdated = System.currentTimeMillis(),
                        messages = finalMessages,
                    )
                } else {
                    existingHistory.add(
                        0,
                        ChatConversation(
                            id = activeChatId,
                            title = conversationTitle,
                            lastUpdated = System.currentTimeMillis(),
                            messages = finalMessages,
                        )
                    )
                }

                historyPrefs?.saveHistory(currentUserId, existingHistory)

                current.copy(
                    messages = finalMessages,
                    isAiTyping = false,
                    chatHistory = existingHistory,
                )
            }
        }
    }

    /**
     * Menghapus percakapan dari state dan penyimpanan lokal; jika percakapan tersebut
     * sedang aktif, permintaan AI berjalan dibatalkan dan tampilan pesan dikosongkan.
     */
    fun onDeleteConversation(chatId: String) {
        val wasActive = _uiState.value.currentChatId == chatId
        if (wasActive) chatJob?.cancel()

        val remainingHistory = _uiState.value.chatHistory.filterNot { it.id == chatId }
        try {
            historyPrefs?.deleteConversation(currentUserId, chatId)
        } catch (_: Exception) {
        }

        _uiState.update { current ->
            current.copy(
                chatHistory = remainingHistory,
                currentChatId = if (wasActive) null else current.currentChatId,
                messages = if (wasActive) emptyList() else current.messages,
                inputText = if (wasActive) "" else current.inputText,
                isAiTyping = if (wasActive) false else current.isAiTyping,
                errorMessage = if (wasActive) null else current.errorMessage,
            )
        }
    }

    /**
     * Memulai sesi percakapan baru dengan mengosongkan `currentChatId`, daftar pesan,
     * teks input, dan menutup drawer riwayat.
     */
    fun onNewChat() {
        _uiState.update { current ->
            current.copy(
                currentChatId = null,
                messages = emptyList(),
                inputText = "",
                isAiTyping = false,
                isDrawerOpen = false,
                errorMessage = null,
            )
        }
    }

    /**
     * Memuat percakapan terpilih dari riwayat ke tampilan chat aktif serta menutup drawer.
     */
    fun onSelectConversation(conversation: ChatConversation) {
        _uiState.update { current ->
            current.copy(
                currentChatId = conversation.id,
                messages = conversation.messages,
                inputText = "",
                isAiTyping = false,
                isDrawerOpen = false,
                errorMessage = null,
            )
        }
    }

    fun onToggleDrawer(isOpen: Boolean) {
        _uiState.update { it.copy(isDrawerOpen = isOpen) }
    }

    fun onDismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /**
     * Menentukan kode bahasa aktif (`"en"` atau `"id"`) dari locale aplikasi,
     * dengan fallback ke locale bawaan perangkat.
     */
    private fun resolveActiveLanguage(): String {
        val lang = try {
            AppCompatDelegate.getApplicationLocales()[0]?.language
        } catch (_: Exception) {
            null
        } ?: Locale.getDefault().language
        return if (lang.lowercase(Locale.ROOT).startsWith("en")) "en" else "id"
    }

    /**
     * Menghasilkan respons fallback saat layanan AI tidak tersedia atau belum terkonfigurasi,
     * membedakan topik seputar VEN/seni/pameran dan topik di luar cakupan.
     */
    private fun getFallbackResponse(input: String): String {
        val lower = input.lowercase()
        val isAboutVen = lower.contains("karya") || lower.contains("pameran") ||
            lower.contains("seni") || lower.contains("art") || lower.contains("exhibit") ||
            lower.contains("expo") || lower.contains("kreator") || lower.contains("creator") ||
            lower.contains("3d") || lower.contains("virtual") || lower.contains("ven")

        return if (isAboutVen) {
            AppStrings.get(R.string.ai_chat_service_unavailable)
        } else {
            AppStrings.get(R.string.ai_chat_out_of_scope_rejection)
        }
    }
}
