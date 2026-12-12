package com.ven.app.ui.screens.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ven.app.data.api.SessionManager

/**
 * Penghubung antara [LoginViewModel] dan [LoginScreen] (stateless).
 */
@Composable
fun LoginRoute(
    onNavigateToHome: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onBackClick: (() -> Unit)? = null,
    viewModel: LoginViewModel = viewModel(),
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager.getInstance(context) }
    val pendingIdentifier by sessionManager.pendingLoginIdentifier.collectAsStateWithLifecycle()

    LaunchedEffect(pendingIdentifier) {
        if (!pendingIdentifier.isNullOrBlank()) {
            viewModel.prefillIdentifierIfEmpty(sessionManager.consumePendingLoginIdentifier())
        }
    }

    val onAuthenticated: (Boolean) -> Unit = { needsOnboarding ->
        if (needsOnboarding) {
            onNavigateToOnboarding()
        } else {
            onNavigateToHome()
        }
    }

    LoginScreen(
        state = viewModel.state,
        onIdentifierChange = viewModel::onIdentifierChange,
        onPasswordChange = viewModel::onPasswordChange,
        onLoginClick = { viewModel.login(context, onAuthenticated) },
        onForgotPasswordClick = onForgotPassword,
        onGoogleClick = { viewModel.loginWithGoogle(context, onAuthenticated) },
        onRegisterClick = onNavigateToRegister,
        onDismissSuspension = viewModel::dismissSuspension,
        onBackClick = onBackClick,
    )
}
