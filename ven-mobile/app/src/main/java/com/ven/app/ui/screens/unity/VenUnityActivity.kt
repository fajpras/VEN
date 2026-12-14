package com.ven.app.ui.screens.unity

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.unity3d.player.UnityPlayer
import com.unity3d.player.UnityPlayerGameActivity
import com.ven.app.core.config.AppConfig
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.SessionManager
import com.ven.app.ui.screens.requestmeeting.RequestMeetingEvent
import com.ven.app.ui.screens.requestmeeting.RequestMeetingScreen
import com.ven.app.ui.screens.requestmeeting.RequestMeetingViewModel
import com.ven.app.ui.screens.voice.VoiceChatService
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexTheme
import com.yourapp.exhibition.UnityBridge
import java.io.DataOutputStream
import java.io.File
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import org.json.JSONObject

/**
 * Activity Unity khusus VEN yang membungkus [UnityPlayerGameActivity] dengan:
 * 1. SATU loading screen minimalis sejak frame 0 (tanpa blank screen & tanpa loading ganda).
 * 2. Bottom Sheet Compose (slide-up dari bawah) untuk form karya di EditorScene.
 * 3. Pop-up Detail Karya Compose di PlayScene (sinkron tema & bahasa aplikasi, isi karya asli).
 */
class VenUnityActivity : UnityPlayerGameActivity() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var loadingOverlay: FrameLayout? = null
    private var rootOverlayContainer: FrameLayout? = null
    private var composeOverlayView: ComposeView? = null
    private var progressFillView: View? = null
    private var progressAnimator: ValueAnimator? = null
    private var isDismissed = false

    private var isDarkMode by mutableStateOf(false)
    private var isIndonesian by mutableStateOf(true)
    @Volatile
    private var unityAuthToken: String = ""

    private val voiceStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != VoiceChatService.ACTION_VOICE_STATE) return
            val micOn = intent.getBooleanExtra(VoiceChatService.EXTRA_MIC_ON, false)
            val connected = intent.getBooleanExtra(VoiceChatService.EXTRA_CONNECTED, false)
            val inputLevel = intent.getFloatExtra(VoiceChatService.EXTRA_INPUT_LEVEL, 0f)
            val payload = JSONObject().apply {
                put("version", 1)
                put("type", "voice_state")
                put("micOn", micOn)
                put("mic_on", micOn)
                put("connected", connected)
                put("inputLevel", inputLevel.toDouble())
                put("input_level", inputLevel.toDouble())
            }.toString()
            UnityBridge.enqueueBridgeMessage(payload)
        }
    }

    // State Compose untuk Form EditorScene (slide-up) & Pop-up Detail Karya PlayScene
    private var isArtworkFormVisible by mutableStateOf(false)
    private var artworkFormState by mutableStateOf(UnityArtworkFormState())

    private var isArtworkDetailVisible by mutableStateOf(false)
    private var artworkDetailState by mutableStateOf(UnityArtworkDetailState())

    private var isPrivateMeetingSheetVisible by mutableStateOf(false)
    private var privateMeetingExhibitionId by mutableStateOf("")

    private var isCatalogSheetVisible by mutableStateOf(false)
    private var catalogState by mutableStateOf(ExhibitionCatalogState())

    private var isExhibitDetailsSheetVisible by mutableStateOf(false)
    private var exhibitDetailsState by mutableStateOf(UnityExhibitDetailsState())

    private var isDeletePanelConfirmVisible by mutableStateOf(false)
    private var deletePanelConfirmState by mutableStateOf(UnityDeletePanelConfirmState())

    private lateinit var mediaPickerLauncher: ActivityResultLauncher<PickVisualMediaRequest>
    private lateinit var exhibitBannerPickerLauncher: ActivityResultLauncher<PickVisualMediaRequest>

    private val fallbackDismissRunnable = Runnable {
        dismissOverlayInternal()
    }

    private val hideComposeOverlayRunnable = Runnable {
        if (!isArtworkFormVisible && !isArtworkDetailVisible && !isPrivateMeetingSheetVisible && !isCatalogSheetVisible && !isExhibitDetailsSheetVisible && !isDeletePanelConfirmVisible) {
            composeOverlayView?.visibility = View.GONE
        }
    }

    /**
     * Menginisialisasi klien API dan sesi privat dari `intent`, mendaftarkan launcher pemilih
     * media/banner serta `voiceStateReceiver`, dan menonaktifkan animasi transisi agar SurfaceView Unity tidak berkedip.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        configureUnityApiClient(intent)
        syncPrivateSessionFromIntent(intent)
        mediaPickerLauncher = registerForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                handlePickedArtworkMedia(uri)
            }
        }
        exhibitBannerPickerLauncher = registerForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                handlePickedExhibitBanner(uri)
            }
        }
        syncThemeAndLanguageFromIntent(intent)
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Pada Android 14+, overrideActivityTransition harus dipanggil di onCreate agar WindowManagerShell
            // tidak menjalankan animasi slide default yang menyebabkan stutter/shutter pada SurfaceView Unity.
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        applySystemBarTheme()
        configureVoiceAudioForViewer(intent)
        ContextCompat.registerReceiver(
            this,
            voiceStateReceiver,
            IntentFilter(VoiceChatService.ACTION_VOICE_STATE),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /**
     * Mengonfigurasi `ApiClient` pada proses `:unity` menggunakan base URL dan token dari `intent`,
     * serta menangani status unauthorized tanpa menghapus daftar akun milik proses `:main`.
     */
    private fun configureUnityApiClient(targetIntent: Intent?) {
        val baseUrl = targetIntent?.getStringExtra("apiBaseUrl")?.takeIf { it.isNotBlank() }
            ?: targetIntent?.getStringExtra("api_base_url")?.takeIf { it.isNotBlank() }
        if (!baseUrl.isNullOrBlank()) {
            runCatching { ApiClient.setBaseUrl(baseUrl) }
        }
        val intentToken = targetIntent?.getStringExtra("authToken")?.takeIf { it.isNotBlank() }
            ?: targetIntent?.getStringExtra("token")?.takeIf { it.isNotBlank() }
            ?: ""
        if (intentToken.isNotBlank()) {
            unityAuthToken = intentToken
        }
        ApiClient.init(
            tokenCallback = {
                unityAuthToken.ifBlank { SessionManager.getInstance(applicationContext).getToken() }
            },
            onUnauthorized = {
                // Di proses :unity, jangan menghapus daftar akun tersimpan milik :main
                unityAuthToken = ""
                runOnUiThread {
                    val msg = if (isIndonesian) {
                        "Sesi autentikasi pameran tidak valid. Silakan masuk ulang dari aplikasi."
                    } else {
                        "Exhibition auth session is invalid. Please sign in again from the app."
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    /**
     * Menyinkronkan `sessionToken` dan JSON inisialisasi sesi ruang privat dari `intent` ke [UnityBridge].
     */
    private fun syncPrivateSessionFromIntent(targetIntent: Intent?) {
        val sessionToken = targetIntent?.getStringExtra("sessionToken")?.takeIf { it.isNotBlank() }
        if (!sessionToken.isNullOrBlank()) {
            UnityBridge.currentSessionToken = sessionToken
        }
        val sessionInitJson = targetIntent?.getStringExtra("session_init_json")?.takeIf { it.isNotBlank() }
        if (!sessionInitJson.isNullOrBlank()) {
            UnityBridge.enqueueBridgeMessage(sessionInitJson)
        }
    }

    /**
     * Mengatur `AudioManager` ke `MODE_IN_COMMUNICATION` dengan speaker aktif saat mode `viewer`,
     * tanpa meminta izin mikrofon di awal agar indikator mic tidak menyala bagi pengunjung publik.
     */
    private fun configureVoiceAudioForViewer(targetIntent: Intent?) {
        if (!targetIntent?.getStringExtra("mode").equals("viewer", ignoreCase = true)) return
        // Pastikan audio voice chat keluar melalui speaker HP & volume dikontrol via media/voice
        try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = true
            }
            volumeControlStream = AudioManager.STREAM_VOICE_CALL
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengatur AudioManager untuk voice chat: ${e.message}")
        }

        // Jangan paksa minta izin RECORD_AUDIO saat baru masuk viewer,
        // karena pengunjung ruang publik hanya mendengarkan (agar indikator mic hijau Android tidak menyala).
        // Izin mic diminta oleh PlayScreenUI saat pemilik/peserta ruang privat benar-benar menekan tombol Mic.
    }

    /**
     * Memperbarui konfigurasi API, sesi privat, tema, dan bahasa saat menerima `Intent` baru,
     * serta memicu peralihan ke mode viewer di Unity jika diminta.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureUnityApiClient(intent)
        syncPrivateSessionFromIntent(intent)
        syncThemeAndLanguageFromIntent(intent)
        applySystemBarTheme()
        if (intent.getStringExtra("mode").equals("viewer", ignoreCase = true)) {
            runCatching {
                UnityPlayer.UnitySendMessage("ExhibitionEditorUI", "SwitchToViewerFromNative", "")
            }
        }
    }

    /**
     * Menangani tombol Back untuk menutup sheet atau dialog Compose overlay yang aktif
     * (selama tidak sedang mengunggah media/banner) sebelum diteruskan ke Unity.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            if (isArtworkFormVisible) {
                if (!artworkFormState.isUploading) cancelArtworkForm()
                return true
            }
            if (isArtworkDetailVisible) {
                dismissArtworkDetail()
                return true
            }
            if (isPrivateMeetingSheetVisible) {
                dismissPrivateMeetingSheet()
                return true
            }
            if (isCatalogSheetVisible) {
                dismissCatalogSheet()
                return true
            }
            if (isExhibitDetailsSheetVisible) {
                if (!exhibitDetailsState.isUploadingBanner) dismissExhibitDetailsSheet()
                return true
            }
            if (isDeletePanelConfirmVisible) {
                cancelDeletePanelConfirm()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun syncThemeAndLanguageFromIntent(targetIntent: Intent?) {
        isDarkMode = targetIntent?.getStringExtra("themeMode")?.equals("dark", ignoreCase = true) == true
        val lang = targetIntent?.getStringExtra("language") ?: "id"
        isIndonesian = lang.equals("id", ignoreCase = true) || lang.equals("in", ignoreCase = true)
    }

    /**
     * Menyimpan `activeInstance`, menyinkronkan tema/bahasa, dan memasang loading overlay
     * minimalis sambil menunda inisialisasi `ComposeView` hingga benar-benar diperlukan.
     */
    override fun onCreateSurfaceView() {
        super.onCreateSurfaceView()
        activeInstance = WeakReference(this)
        syncThemeAndLanguageFromIntent(intent)

        val rootLayout = findViewById<FrameLayout>(contentViewId)
        if (rootLayout != null) {
            rootOverlayContainer = rootLayout
            // Tunda inisialisasi ComposeView sampai overlay benar-benar dibutuhkan
            // agar tidak memblokir main thread (Choreographer skipped frames) saat transisi masuk Unity 3D.
            attachMinimalLoadingOverlay(rootLayout)
        }
    }

    override fun finish() {
        super.finish()
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    /**
     * Melepas `voiceStateReceiver`, mengirim sinyal keluar voice untuk tipe `"ruangan"`,
     * membatalkan callback/animator, mereset mode audio, dan membersihkan state [UnityBridge].
     */
    override fun onDestroy() {
        runCatching { unregisterReceiver(voiceStateReceiver) }
        if (intent?.getStringExtra("roomType").equals("ruangan", ignoreCase = true)) {
            VoiceChatService.sendLeave(this)
        }
        mainHandler.removeCallbacks(fallbackDismissRunnable)
        mainHandler.removeCallbacks(hideComposeOverlayRunnable)
        progressAnimator?.cancel()
        try {
            val audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
                audioManager.mode = AudioManager.MODE_NORMAL
            }
        } catch (_: Exception) {
        }
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        UnityBridge.resetSessionState()
        super.onDestroy()
    }

    /**
     * Menginisialisasi `ComposeView` secara malas (lazy) jika belum terpasang, menampilkannya,
     * lalu menjalankan `action` setelah view berada pada status `View.VISIBLE`.
     */
    private fun showComposeOverlayAndRun(action: () -> Unit) {
        mainHandler.removeCallbacks(hideComposeOverlayRunnable)
        if (composeOverlayView == null) {
            val root = rootOverlayContainer ?: findViewById<FrameLayout>(contentViewId)
            if (root != null) {
                attachComposeOverlay(root)
            }
        }
        val view = composeOverlayView
        if (view != null && view.visibility != View.VISIBLE) {
            view.visibility = View.VISIBLE
            view.post { action() }
        } else {
            action()
        }
    }

    /**
     * Menjadwalkan penyembunyian `composeOverlayView` setelah jeda 280 ms apabila tidak ada
     * sheet atau dialog overlay yang sedang terbuka.
     */
    private fun scheduleHideComposeOverlayIfIdle() {
        mainHandler.removeCallbacks(hideComposeOverlayRunnable)
        if (!isArtworkFormVisible && !isArtworkDetailVisible && !isPrivateMeetingSheetVisible && !isCatalogSheetVisible && !isExhibitDetailsSheetVisible && !isDeletePanelConfirmVisible) {
            mainHandler.postDelayed(hideComposeOverlayRunnable, 280L)
        }
    }

    /**
     * Menyesuaikan warna status bar, navigation bar, dan tampilan ikon sistem sesuai `themeMode`.
     */
    private fun applySystemBarTheme() {
        isDarkMode = intent?.getStringExtra("themeMode")?.equals("dark", ignoreCase = true) == true
        val bgColor = if (isDarkMode) Color.parseColor("#1F1F1F") else Color.parseColor("#FFFFFF")
        window.statusBarColor = bgColor
        window.navigationBarColor = bgColor
        WindowCompat.getInsetsController(window, window.decorView)?.apply {
            isAppearanceLightStatusBars = !isDarkMode
            isAppearanceLightNavigationBars = !isDarkMode
        }
    }

    /**
     * Membuat dan memasang `ComposeView` overlay bertema [VexTheme] untuk menampung seluruh
     * bottom sheet dan dialog interaktif di atas layar Unity.
     */
    private fun attachComposeOverlay(rootLayout: FrameLayout) {
        val composeView = ComposeView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            elevation = dp(16).toFloat()
            visibility = View.GONE
            setViewTreeLifecycleOwner(this@VenUnityActivity)
            setViewTreeViewModelStoreOwner(this@VenUnityActivity)
            setViewTreeSavedStateRegistryOwner(this@VenUnityActivity)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val mode = if (isDarkMode) ThemeMode.Dark else ThemeMode.Light
                VexTheme(mode = mode) {
                    UnityArtworkFormSheet(
                        visible = isArtworkFormVisible,
                        state = artworkFormState,
                        isIndonesian = isIndonesian,
                        onTitleChange = {
                            artworkFormState = artworkFormState.copy(title = it, errorMessage = null)
                        },
                        onCategoryChange = {
                            artworkFormState = artworkFormState.copy(categoryId = it, errorMessage = null)
                        },
                        onDescriptionChange = {
                            artworkFormState = artworkFormState.copy(description = it, errorMessage = null)
                        },
                        onPickMediaClick = {
                            val pickerType = if (artworkFormState.isVideo) {
                                ActivityResultContracts.PickVisualMedia.VideoOnly
                            } else {
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            }
                            mediaPickerLauncher.launch(PickVisualMediaRequest(pickerType))
                        },
                        onSaveClick = { submitArtworkFormToUnity() },
                        onDismiss = { cancelArtworkForm() },
                    )

                    UnityExhibitDetailsSheet(
                        visible = isExhibitDetailsSheetVisible,
                        state = exhibitDetailsState,
                        isIndonesian = isIndonesian,
                        onTitleChange = {
                            exhibitDetailsState = exhibitDetailsState.copy(title = it, errorMessage = null)
                        },
                        onDescriptionChange = {
                            exhibitDetailsState = exhibitDetailsState.copy(description = it, errorMessage = null)
                        },
                        onPickBannerClick = {
                            exhibitBannerPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onSaveClick = { submitExhibitDetailsToUnity() },
                        onDismiss = { dismissExhibitDetailsSheet() },
                    )

                    UnityArtworkDetailDialog(
                        visible = isArtworkDetailVisible,
                        detail = artworkDetailState,
                        isIndonesian = isIndonesian,
                        onDismiss = { dismissArtworkDetail() },
                    )

                    UnityDeletePanelConfirmDialog(
                        visible = isDeletePanelConfirmVisible,
                        state = deletePanelConfirmState,
                        isIndonesian = isIndonesian,
                        onConfirm = { confirmDeletePanel() },
                        onCancel = { cancelDeletePanelConfirm() },
                    )

                    AnimatedVisibility(
                        visible = isPrivateMeetingSheetVisible,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 }),
                    ) {
                        val requestViewModel: RequestMeetingViewModel = viewModel()
                        val requestState by requestViewModel.uiState.collectAsState()

                        LaunchedEffect(privateMeetingExhibitionId, isPrivateMeetingSheetVisible) {
                            if (isPrivateMeetingSheetVisible && privateMeetingExhibitionId.isNotBlank()) {
                                requestViewModel.setTargetId(privateMeetingExhibitionId)
                            }
                        }

                        LaunchedEffect(requestViewModel) {
                            requestViewModel.events.collect { event ->
                                when (event) {
                                    RequestMeetingEvent.RequestSuccess -> {
                                        android.widget.Toast.makeText(
                                            this@VenUnityActivity,
                                            if (isIndonesian) {
                                                "Permintaan private meeting berhasil dikirim!"
                                            } else {
                                                "Private meeting request sent!"
                                            },
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                        dismissPrivateMeetingSheet()
                                    }
                                }
                            }
                        }

                        RequestMeetingScreen(
                            state = requestState,
                            onBackClick = { dismissPrivateMeetingSheet() },
                            onDaySelected = requestViewModel::onDaySelected,
                            onPrevMonth = requestViewModel::onPrevMonth,
                            onNextMonth = requestViewModel::onNextMonth,
                            onHourChange = requestViewModel::onHourChange,
                            onMinuteChange = requestViewModel::onMinuteChange,
                            onDurationSelected = requestViewModel::onDurationSelected,
                            onMessageChange = requestViewModel::onMessageChange,
                            onSendRequestClick = requestViewModel::sendRequest,
                            compactInUnity = true,
                        )
                    }

                    ExhibitionCatalogSheet(
                        visible = isCatalogSheetVisible,
                        state = catalogState,
                        isIndonesian = isIndonesian,
                        onTeleportToArtwork = { item -> teleportToArtwork(item) },
                        onInspectArtwork = { item ->
                            dismissCatalogSheet()
                            showArtworkDetailInternal(
                                title = item.title,
                                description = item.description,
                                contentType = if (item.jenis.equals("video", ignoreCase = true)) "video" else "image",
                                contentUrl = item.fileUrl.orEmpty(),
                            )
                        },
                        onRetry = { loadExhibitionCatalog(catalogState.exhibitionId, catalogState.exhibitionTitle) },
                        onDismiss = { dismissCatalogSheet() },
                    )
                }
            }
        }
        composeOverlayView = composeView
        rootLayout.addView(composeView)
    }

    /**
     * Menambahkan overlay loading minimalis di atas SurfaceView lengkap dengan animasi
     * progress bar dan timer fallback penutupan otomatis.
     */
    private fun attachMinimalLoadingOverlay(rootLayout: FrameLayout) {
        isDismissed = false
        val isEditor = !intent?.getStringExtra("mode").equals("viewer", ignoreCase = true)

        val bgColor = if (isDarkMode) Color.parseColor("#1F1F1F") else Color.parseColor("#FFFFFF")
        val primaryColor = Color.parseColor("#BC18F6")
        val trackColor = if (isDarkMode) Color.parseColor("#35353D") else Color.parseColor("#E6E6EC")
        val mutedColor = if (isDarkMode) Color.parseColor("#9E9EA8") else Color.parseColor("#6E6E78")

        val overlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(bgColor)
            elevation = dp(24).toFloat()
            isClickable = true
            isFocusable = true
        }

        val centerCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ).apply {
                marginStart = dp(32)
                marginEnd = dp(32)
            }
        }

        // Brand VEN minimalis
        val brandText = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(12)
            }
            text = "VEN"
            setTextColor(primaryColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
        }
        centerCol.addView(brandText)

        // 1 baris status singkat sesuai bahasa aplikasi
        val statusText = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(20)
            }
            text = when {
                isEditor && isIndonesian -> "Membuka Ruang 3D…"
                isEditor -> "Opening 3D Editor…"
                isIndonesian -> "Memuat Pameran 3D…"
                else -> "Opening 3D Exhibition…"
            }
            setTextColor(mutedColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
        }
        centerCol.addView(statusText)

        // Progress bar tipis (3dp)
        val trackWidthPx = (resources.displayMetrics.widthPixels * 0.55f).toInt().coerceAtLeast(dp(160))
        val trackHeightPx = dp(3)
        val progressTrack = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(trackWidthPx, trackHeightPx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = trackHeightPx / 2f
                setColor(trackColor)
            }
        }

        val fill = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(12), ViewGroup.LayoutParams.MATCH_PARENT)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = trackHeightPx / 2f
                setColor(primaryColor)
            }
        }
        progressFillView = fill
        progressTrack.addView(fill)
        centerCol.addView(progressTrack)

        overlay.addView(centerCol)
        rootLayout.addView(overlay)
        loadingOverlay = overlay

        progressAnimator = ValueAnimator.ofFloat(0.08f, 0.92f).apply {
            duration = if (isEditor) 2200L else 2800L
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { anim ->
                updateProgressBar(anim.animatedValue as Float, trackWidthPx)
            }
            start()
        }

        val fallbackDelayMs = if (isEditor) 2700L else 3400L
        mainHandler.postDelayed(fallbackDismissRunnable, fallbackDelayMs)
    }

    private fun updateProgressBar(fraction: Float, trackWidthPx: Int) {
        val fill = progressFillView ?: return
        val clamped = fraction.coerceIn(0.05f, 1f)
        val lp = fill.layoutParams
        lp.width = (trackWidthPx * clamped).toInt().coerceAtLeast(dp(10))
        fill.layoutParams = lp
    }

    /**
     * Menutup `loadingOverlay` secara idempoten dengan animasi fade-out lalu menghapusnya dari induk.
     */
    private fun dismissOverlayInternal() {
        if (isDismissed) return
        isDismissed = true
        mainHandler.removeCallbacks(fallbackDismissRunnable)
        progressAnimator?.cancel()

        val overlay = loadingOverlay ?: return
        val trackWidthPx = (resources.displayMetrics.widthPixels * 0.55f).toInt().coerceAtLeast(dp(160))
        updateProgressBar(1f, trackWidthPx)

        overlay.animate()
            .alpha(0f)
            .setDuration(260L)
            .withEndAction {
                (overlay.parent as? ViewGroup)?.removeView(overlay)
                loadingOverlay = null
                progressFillView = null
            }
            .start()
    }

    // ---------- EditorScene Artwork Form (Kotlin Compose Bottom Sheet) ----------

    /**
     * Mem-parsing payload JSON dari Unity ke `artworkFormState` dan menampilkan sheet form karya.
     */
    private fun openArtworkFormInternal(jsonPayload: String) {
        try {
            val obj = if (jsonPayload.isNotBlank()) JSONObject(jsonPayload) else JSONObject()
            artworkFormState = UnityArtworkFormState(
                title = obj.optString("title", ""),
                description = obj.optString("description", ""),
                categoryId = obj.optInt("categoryId", 1).coerceIn(1, UNITY_ARTWORK_CATEGORIES.size),
                contentUrl = obj.optString("contentUrl", ""),
                isVideo = obj.optBoolean("isVideo", false),
                isUploading = false,
                localPreview = null,
                errorMessage = null,
            )
            showComposeOverlayAndRun {
                isArtworkFormVisible = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse openArtworkForm payload: ${e.message}")
        }
    }

    /**
     * Memvalidasi MIME media terpilih sesuai jenis panel (video atau gambar), menyalin ke
     * file sementara, membuat thumbnail lokal bila gambar, dan mengunggahnya ke server.
     */
    private fun handlePickedArtworkMedia(uri: Uri) {
        val expectsVideo = artworkFormState.isVideo
        val rawMime = (contentResolver.getType(uri) ?: "").lowercase()
        val mime = rawMime.ifBlank { if (expectsVideo) "video/mp4" else "image/jpeg" }

        // Validasi ketat MIME agar panel video hanya menerima video/* dan panel poster hanya menerima image/*
        if (expectsVideo && !mime.startsWith("video/")) {
            artworkFormState = artworkFormState.copy(
                isUploading = false,
                errorMessage = if (isIndonesian) {
                    "Panel video hanya menerima berkas video (MP4, WebM, MOV)."
                } else {
                    "Video panels only accept video files (MP4, WebM, MOV)."
                },
            )
            return
        }
        if (!expectsVideo && !mime.startsWith("image/")) {
            artworkFormState = artworkFormState.copy(
                isUploading = false,
                errorMessage = if (isIndonesian) {
                    "Panel poster hanya menerima berkas gambar (JPG, PNG, WebP)."
                } else {
                    "Poster panels only accept image files (JPG, PNG, WebP)."
                },
            )
            return
        }

        artworkFormState = artworkFormState.copy(
            isUploading = true,
            isVideo = expectsVideo,
            errorMessage = null,
        )

        Thread {
            try {
                val ext = when (mime) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/jpeg", "image/jpg" -> "jpg"
                    "video/mp4" -> "mp4"
                    "video/webm" -> "webm"
                    "video/quicktime" -> "mov"
                    "video/x-matroska" -> "mkv"
                    else -> if (expectsVideo) "mp4" else "jpg"
                }
                val tempFile = File(cacheDir, "unity_panel_${System.currentTimeMillis()}.$ext")
                contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }

                val localThumb = if (!expectsVideo) {
                    runCatching { BitmapFactory.decodeFile(tempFile.absolutePath)?.asImageBitmap() }.getOrNull()
                } else {
                    null
                }

                val uploadedUrl = uploadMediaToServer(tempFile, mime) ?: tempFile.absolutePath

                runOnUiThread {
                    artworkFormState = artworkFormState.copy(
                        contentUrl = uploadedUrl,
                        isVideo = expectsVideo,
                        localPreview = localThumb,
                        isUploading = false,
                        errorMessage = null,
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to handle picked media: ${e.message}")
                runOnUiThread {
                    artworkFormState = artworkFormState.copy(
                        isUploading = false,
                        errorMessage = if (isIndonesian) "Gagal memproses media." else "Failed to process media.",
                    )
                }
            }
        }.start()
    }

    /**
     * Mengunggah file media karya secara multipart/form-data ke `/karya/upload-media` dan
     * mengembalikan URL publik dari respons server, atau `null` jika gagal.
     */
    private fun uploadMediaToServer(file: File, mimeType: String): String? {
        return try {
            val baseUrl = intent?.getStringExtra("apiBaseUrl")?.takeIf { it.isNotBlank() }
                ?: AppConfig.baseUrl
            val token = intent?.getStringExtra("authToken").orEmpty()
            val endpoint = baseUrl.trimEnd('/') + "/karya/upload-media"
            val boundary = "----VenBoundary${UUID.randomUUID()}"

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }

            DataOutputStream(conn.outputStream).use { out ->
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${file.name}\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                file.inputStream().use { it.copyTo(out) }
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val data = json.optJSONObject("data")
                val url = data?.optString("url")?.takeIf { it.isNotBlank() }
                    ?: data?.optString("file_url")?.takeIf { it.isNotBlank() }
                    ?: json.optString("url").takeIf { it.isNotBlank() }
                url
            } else {
                Log.w(TAG, "upload-media returned HTTP ${conn.responseCode}")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "upload-media failed: ${e.message}")
            null
        }
    }

    /**
     * Memvalidasi judul dan URL konten form karya, menutup sheet overlay, lalu mengirim
     * payload JSON ke objek `ArtworkDialog` di Unity.
     */
    private fun submitArtworkFormToUnity() {
        val state = artworkFormState
        if (state.isUploading) return
        if (state.title.isBlank()) {
            artworkFormState = state.copy(
                errorMessage = if (isIndonesian) "Judul karya wajib diisi." else "Title is required.",
            )
            return
        }
        if (state.contentUrl.isBlank()) {
            artworkFormState = state.copy(
                errorMessage = when {
                    state.isVideo && isIndonesian -> "Pilih berkas video terlebih dahulu."
                    state.isVideo -> "Please choose a video file first."
                    isIndonesian -> "Pilih berkas gambar poster terlebih dahulu."
                    else -> "Please choose a poster image first."
                },
            )
            return
        }

        val resultJson = JSONObject().apply {
            put("title", state.title.trim())
            put("description", state.description.trim())
            put("categoryId", state.categoryId)
            put("contentUrl", state.contentUrl.trim())
            put("isVideo", state.isVideo)
        }.toString()

        isArtworkFormVisible = false
        scheduleHideComposeOverlayIfIdle()
        UnityPlayer.UnitySendMessage("ArtworkDialog", "OnNativeArtworkFormSaved", resultJson)
    }

    /**
     * Menutup sheet form karya dan memberi tahu `ArtworkDialog` di Unity bahwa form dibatalkan.
     */
    private fun cancelArtworkForm() {
        isArtworkFormVisible = false
        scheduleHideComposeOverlayIfIdle()
        UnityPlayer.UnitySendMessage("ArtworkDialog", "OnNativeArtworkFormCancelled", "")
    }

    // ---------- PlayScene Artwork Detail Pop-up ----------

    /**
     * Mengisi `artworkDetailState` dan menampilkan dialog detail karya di Compose overlay.
     */
    private fun showArtworkDetailInternal(
        title: String,
        description: String,
        contentType: String,
        contentUrl: String,
    ) {
        artworkDetailState = UnityArtworkDetailState(
            title = title,
            description = description,
            contentType = contentType,
            contentUrl = contentUrl,
        )
        showComposeOverlayAndRun {
            isArtworkDetailVisible = true
        }
    }

    private fun dismissArtworkDetail() {
        isArtworkDetailVisible = false
        scheduleHideComposeOverlayIfIdle()
    }

    // ---------- PlayScene Public Room Private Meeting Request (Reuses RequestMeetingScreen) ----------

    /**
     * Menyelesaikan ID pameran target (fallback ke `roomId` dari `intent`) dan membuka sheet
     * permintaan private meeting.
     */
    private fun openPrivateMeetingRequestSheetInternal(exhibitionId: String, @Suppress("UNUSED_PARAMETER") exhibitionTitle: String) {
        val resolvedId = exhibitionId.trim().ifBlank {
            intent?.getStringExtra("roomId")?.trim().orEmpty()
        }
        privateMeetingExhibitionId = resolvedId
        showComposeOverlayAndRun {
            isPrivateMeetingSheetVisible = true
        }
    }

    private fun dismissPrivateMeetingSheet() {
        isPrivateMeetingSheetVisible = false
        scheduleHideComposeOverlayIfIdle()
    }

    // ---------- PlayScene Exhibition Artwork Catalog + 3D Teleport ----------

    /**
     * Membuka sheet katalog karya pameran dan langsung memuat daftar karyanya dari server.
     */
    private fun openCatalogSheetInternal(exhibitionId: String, exhibitionTitle: String) {
        val resolvedId = exhibitionId.trim().ifBlank {
            intent?.getStringExtra("exhibitionId")?.trim().orEmpty()
        }.ifBlank {
            intent?.getStringExtra("roomId")?.trim().orEmpty()
        }
        val resolvedTitle = exhibitionTitle.trim().ifBlank {
            intent?.getStringExtra("title")?.trim().orEmpty()
        }
        catalogState = ExhibitionCatalogState(
            exhibitionId = resolvedId,
            exhibitionTitle = resolvedTitle,
            isLoading = true,
        )
        showComposeOverlayAndRun {
            isCatalogSheetVisible = true
        }
        loadExhibitionCatalog(resolvedId, resolvedTitle)
    }

    private fun dismissCatalogSheet() {
        isCatalogSheetVisible = false
        scheduleHideComposeOverlayIfIdle()
    }

    /**
     * Menutup sheet katalog dan mengirim pesan `OnTeleportToArtwork` ke `PlayBridge` di Unity.
     */
    private fun teleportToArtwork(item: CatalogArtworkItem) {
        dismissCatalogSheet()
        val payload = JSONObject().apply {
            put("karya_id", item.idKarya)
            put("title", item.title)
        }.toString()
        runCatching {
            UnityPlayer.UnitySendMessage("PlayBridge", "OnTeleportToArtwork", payload)
        }
    }

    /**
     * Mengambil daftar karya pameran dari `/pameran/{id}/karya` di background thread dan
     * memperbarui `catalogState`.
     */
    private fun loadExhibitionCatalog(exhibitionId: String, fallbackTitle: String) {
        if (exhibitionId.isBlank()) {
            catalogState = catalogState.copy(
                isLoading = false,
                errorMessage = if (isIndonesian) "Pameran tidak ditemukan." else "Exhibition not found.",
            )
            return
        }
        catalogState = catalogState.copy(isLoading = true, errorMessage = null)
        Thread {
            try {
                val baseUrl = intent?.getStringExtra("apiBaseUrl")?.takeIf { it.isNotBlank() }
                    ?: AppConfig.baseUrl
                val token = intent?.getStringExtra("authToken").orEmpty()
                val endpoint = baseUrl.trimEnd('/') + "/pameran/$exhibitionId/karya?per_page=50"

                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/json")
                    if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
                }

                val code = conn.responseCode
                val body = runCatching {
                    (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")

                if (code in 200..299) {
                    val data = JSONObject(body).optJSONObject("data") ?: JSONObject()
                    val title = data.optJSONObject("pameran")?.optString("judul")?.takeIf { it.isNotBlank() }
                        ?: fallbackTitle
                    val arr = data.optJSONArray("data")
                    val list = mutableListOf<CatalogArtworkItem>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val kat = o.optJSONObject("kategori")?.optString("nama")?.takeIf { it.isNotBlank() }
                            val creatorObj = o.optJSONObject("kreator")
                            val creator = creatorObj?.optString("nama_panggilan")?.takeIf { it.isNotBlank() }
                                ?: creatorObj?.optString("nama")?.takeIf { it.isNotBlank() }
                            list.add(
                                CatalogArtworkItem(
                                    idKarya = o.optString("id_karya"),
                                    title = o.optString("judul", "Karya"),
                                    jenis = o.optString("jenis", "poster"),
                                    description = o.optString("deskripsi", ""),
                                    fileUrl = o.optString("file_url").takeIf { it.isNotBlank() && it != "null" },
                                    categoryName = kat,
                                    creatorName = creator,
                                )
                            )
                        }
                    }
                    runOnUiThread {
                        catalogState = catalogState.copy(
                            exhibitionTitle = title,
                            isLoading = false,
                            errorMessage = null,
                            items = list,
                        )
                    }
                } else {
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: if (isIndonesian) "Gagal memuat katalog karya ($code)." else "Failed to load catalog ($code)."
                    runOnUiThread {
                        catalogState = catalogState.copy(isLoading = false, errorMessage = msg)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "loadExhibitionCatalog failed: ${e.message}")
                runOnUiThread {
                    catalogState = catalogState.copy(
                        isLoading = false,
                        errorMessage = if (isIndonesian) "Koneksi gagal saat memuat katalog." else "Network error loading catalog.",
                    )
                }
            }
        }.start()
    }

    /**
     * Mengisi `exhibitDetailsState` dengan fallback metadata `intent` serta resolusi URL banner,
     * lalu menampilkan sheet ubah detail pameran.
     */
    private fun openExhibitDetailsInternal(title: String, description: String, bannerUrl: String) {
        val initialTitle = title.ifBlank { intent?.getStringExtra("title").orEmpty() }
        val initialDesc = description.ifBlank { intent?.getStringExtra("description").orEmpty() }
        val rawBanner = bannerUrl.ifBlank {
            intent?.getStringExtra("bannerUrl")
                ?: intent?.getStringExtra("banner")
                ?: ""
        }
        val resolvedBanner = resolveMediaUrlForDisplay(rawBanner)
        exhibitDetailsState = UnityExhibitDetailsState(
            title = initialTitle,
            description = initialDesc,
            bannerUrl = resolvedBanner,
        )
        showComposeOverlayAndRun {
            isExhibitDetailsSheetVisible = true
        }
    }

    /**
     * Mengubah path media relatif menjadi URL penuh berdasarkan `apiBaseUrl` (atau `/storage/`).
     */
    private fun resolveMediaUrlForDisplay(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val base = (intent?.getStringExtra("apiBaseUrl") ?: AppConfig.baseUrl)
            .replace(Regex("/api/?$"), "")
            .trimEnd('/')
        return if (trimmed.startsWith("/")) "$base$trimmed" else "$base/storage/$trimmed"
    }

    private fun dismissExhibitDetailsSheet() {
        isExhibitDetailsSheetVisible = false
        scheduleHideComposeOverlayIfIdle()
    }

    /**
     * Memvalidasi judul pameran, memperbarui extra pada `intent`, mengirim detail ke
     * `ExhibitionEditorUI` di Unity, lalu menutup sheet.
     */
    private fun submitExhibitDetailsToUnity() {
        val trimmedTitle = exhibitDetailsState.title.trim()
        if (trimmedTitle.isEmpty()) {
            exhibitDetailsState = exhibitDetailsState.copy(
                errorMessage = if (isIndonesian) "Judul pameran wajib diisi." else "Exhibition title is required.",
            )
            return
        }
        val payload = JSONObject().apply {
            put("title", trimmedTitle)
            put("description", exhibitDetailsState.description.trim())
            put("bannerUrl", exhibitDetailsState.bannerUrl)
        }
        intent?.putExtra("title", trimmedTitle)
        intent?.putExtra("description", exhibitDetailsState.description.trim())
        if (exhibitDetailsState.bannerUrl.isNotBlank()) {
            intent?.putExtra("bannerUrl", exhibitDetailsState.bannerUrl)
        }
        runCatching {
            UnityPlayer.UnitySendMessage("ExhibitionEditorUI", "OnNativeExhibitDetailsSaved", payload.toString())
        }
        dismissExhibitDetailsSheet()
    }

    /**
     * Membaca pratinjau bitmap banner terpilih dan mengunggahnya secara multipart ke `/pameran/banner`,
     * lalu memperbarui `bannerUrl` di `exhibitDetailsState`.
     */
    private fun handlePickedExhibitBanner(uri: Uri) {
        val preview = runCatching {
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()

        exhibitDetailsState = exhibitDetailsState.copy(
            localPreviewBitmap = preview,
            isUploadingBanner = true,
            errorMessage = null,
        )

        Thread {
            try {
                val baseApi = (intent?.getStringExtra("apiBaseUrl") ?: AppConfig.baseUrl).trimEnd('/')
                val token = unityAuthToken.ifBlank { intent?.getStringExtra("authToken").orEmpty() }
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Cannot read image")
                val boundary = "VenBannerBoundary${UUID.randomUUID()}"
                val conn = (URL("$baseApi/pameran/banner").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 20000
                    readTimeout = 30000
                    setRequestProperty("Accept", "application/json")
                    if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                }
                DataOutputStream(conn.outputStream).use { out ->
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"banner\"; filename=\"banner.jpg\"\r\n")
                    out.writeBytes("Content-Type: image/jpeg\r\n\r\n")
                    out.write(bytes)
                    out.writeBytes("\r\n--$boundary--\r\n")
                    out.flush()
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    val data = JSONObject(body).optJSONObject("data")
                    val uploadedUrl = data?.optString("banner_url")
                        ?.takeIf { it.isNotBlank() }
                        ?: data?.optString("banner").orEmpty()
                    runOnUiThread {
                        exhibitDetailsState = exhibitDetailsState.copy(
                            bannerUrl = uploadedUrl.ifBlank { exhibitDetailsState.bannerUrl },
                            isUploadingBanner = false,
                        )
                    }
                } else {
                    runOnUiThread {
                        exhibitDetailsState = exhibitDetailsState.copy(
                            isUploadingBanner = false,
                            errorMessage = if (isIndonesian) "Gagal mengunggah banner ($code)." else "Failed to upload banner ($code).",
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "handlePickedExhibitBanner failed: ${e.message}")
                runOnUiThread {
                    exhibitDetailsState = exhibitDetailsState.copy(
                        isUploadingBanner = false,
                        errorMessage = if (isIndonesian) "Gagal mengunggah banner." else "Failed to upload banner.",
                    )
                }
            }
        }.start()
    }

    /**
     * Mem-parsing payload JSON dari Unity dan menampilkan dialog konfirmasi hapus panel.
     */
    private fun openDeletePanelConfirmInternal(jsonPayload: String) {
        deletePanelConfirmState = UnityDeletePanelConfirmState.fromJson(jsonPayload)
        showComposeOverlayAndRun {
            isDeletePanelConfirmVisible = true
        }
    }

    /**
     * Menutup dialog konfirmasi dan mengirim sinyal persetujuan hapus panel ke objek Unity target.
     */
    private fun confirmDeletePanel() {
        val receiver = deletePanelConfirmState.receiverObject.ifBlank { "GridPlacer" }
        isDeletePanelConfirmVisible = false
        scheduleHideComposeOverlayIfIdle()
        runCatching {
            UnityPlayer.UnitySendMessage(receiver, "OnNativeDeletePanelConfirmed", "")
        }
    }

    /**
     * Menutup dialog konfirmasi dan mengirim sinyal pembatalan hapus panel ke objek Unity target.
     */
    private fun cancelDeletePanelConfirm() {
        val receiver = deletePanelConfirmState.receiverObject.ifBlank { "GridPlacer" }
        isDeletePanelConfirmVisible = false
        scheduleHideComposeOverlayIfIdle()
        runCatching {
            UnityPlayer.UnitySendMessage(receiver, "OnNativeDeletePanelCancelled", "")
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()

    companion object {
        private const val TAG = "VenUnityActivity"

        @Volatile
        private var activeInstance: WeakReference<VenUnityActivity>? = null

        /** Dipanggil dari Unity untuk menutup loading overlay di UI thread. */
        @JvmStatic
        fun dismissLoadingOverlay() {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.dismissOverlayInternal()
            }
        }

        /** Dipanggil dari Unity untuk membuka sheet form karya dengan payload JSON awal. */
        @JvmStatic
        fun openArtworkForm(jsonPayload: String) {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.openArtworkFormInternal(jsonPayload)
            }
        }

        /** Dipanggil dari Unity untuk menampilkan dialog detail karya di UI thread. */
        @JvmStatic
        fun showArtworkDetail(
            title: String,
            description: String,
            contentType: String,
            contentUrl: String,
        ) {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.showArtworkDetailInternal(title, description, contentType, contentUrl)
            }
        }

        /** Dipanggil dari Unity untuk membuka sheet permintaan private meeting. */
        @JvmStatic
        fun openPrivateMeetingRequestSheet(exhibitionId: String, exhibitionTitle: String) {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.openPrivateMeetingRequestSheetInternal(exhibitionId, exhibitionTitle)
            }
        }

        /** Dipanggil dari Unity untuk membuka sheet katalog karya pameran. */
        @JvmStatic
        fun openCatalogSheet(exhibitionId: String, exhibitionTitle: String) {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.openCatalogSheetInternal(exhibitionId, exhibitionTitle)
            }
        }

        /** Dipanggil dari Unity untuk membuka sheet edit detail pameran. */
        @JvmStatic
        fun openExhibitDetailsFromUnity(title: String, description: String, bannerUrl: String) {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.openExhibitDetailsInternal(title, description, bannerUrl)
            }
        }

        /** Dipanggil dari Unity untuk membuka dialog konfirmasi hapus panel. */
        @JvmStatic
        fun openDeletePanelConfirm(jsonPayload: String) {
            val activity = activeInstance?.get() ?: return
            activity.runOnUiThread {
                activity.openDeletePanelConfirmInternal(jsonPayload)
            }
        }
    }
}
