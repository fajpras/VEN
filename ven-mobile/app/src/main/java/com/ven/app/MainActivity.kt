package com.ven.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ven.app.data.api.SessionManager
import com.ven.app.data.preference.AppLanguage
import com.ven.app.data.preference.ThemePreferences
import com.ven.app.ui.navigation.AppNavHost
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexTheme
import com.ven.app.util.FcmTokenManager
import com.ven.app.util.NotificationPollJobService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var pendingNavigateTo by mutableStateOf<String?>(null)
    private var sessionExpiredTick by mutableIntStateOf(0)
    private var hasAskedNotificationPermission = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Ditangani secara diam-diam; notifikasi lokal berjalan bila izin diberikan */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(AppLanguage.English.tag),
            )
        }

        val sessionManager = SessionManager.getInstance(applicationContext)
        val themePreferences = ThemePreferences.getInstance(applicationContext)

        pendingNavigateTo = extractNavigateTarget(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    sessionManager.sessionExpiredEvents.collect { message ->
                        Toast.makeText(
                            this@MainActivity,
                            message.ifBlank { getString(R.string.session_kicked_other_device) },
                            Toast.LENGTH_LONG,
                        ).show()
                        sessionExpiredTick += 1
                    }
                }

                launch {
                    sessionManager.isLoggedInFlow.collect { loggedIn ->
                        if (loggedIn) {
                            requestNotificationPermissionIfNeeded()
                            FcmTokenManager.refreshAndSyncToken(applicationContext)
                            NotificationPollJobService.schedule(applicationContext)
                        } else {
                            NotificationPollJobService.cancel(applicationContext)
                        }
                    }
                }

                launch(Dispatchers.IO) {
                    while (isActive) {
                        if (sessionManager.isLoggedIn()) {
                            sessionManager.refreshActiveSessionIfNeeded()
                            FcmTokenManager.pollAndNotify(applicationContext)
                        }
                        delay(FOREGROUND_POLL_INTERVAL_MS)
                    }
                }
            }
        }

        enableEdgeToEdge()
        setContent {
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
                ThemeMode.System -> systemDark
            }

            // Sinkronkan warna ikon status bar (jam, baterai, sinyal) & navigation bar dengan tema aplikasi
            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
                onDispose {}
            }

            VexTheme(mode = themeMode) {
                AppNavHost(
                    showExplore = BuildConfig.DEBUG &&
                        intent.getBooleanExtra("ven.showExplore", false),
                    navigateTo = pendingNavigateTo,
                    onNavigateToConsumed = { pendingNavigateTo = null },
                    sessionExpiredTick = sessionExpiredTick,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNavigateTarget(intent)?.let { target ->
            pendingNavigateTo = target
        }
    }

    private fun extractNavigateTarget(targetIntent: Intent?): String? {
        return targetIntent?.getStringExtra(FcmTokenManager.EXTRA_NAVIGATE_TO)
            ?.takeIf { it.isNotBlank() }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (hasAskedNotificationPermission) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            hasAskedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        private const val FOREGROUND_POLL_INTERVAL_MS = 45_000L
    }
}
