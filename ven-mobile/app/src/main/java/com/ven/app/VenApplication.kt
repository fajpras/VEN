package com.ven.app

import android.app.Application
import com.ven.app.core.localization.AppStrings
import com.ven.app.data.api.ApiClient
import com.ven.app.data.api.SessionManager

class VenApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        AppStrings.init(this)

        val sessionManager = SessionManager.getInstance(this)
        ApiClient.init(
            tokenCallback = { sessionManager.getToken() },
            onUnauthorized = {
                if (!sessionManager.getToken().isNullOrBlank()) {
                    sessionManager.dropActiveAccountToken(
                        prefillLogin = true,
                        reason = getString(R.string.session_kicked_other_device),
                    )
                }
            },
        )
    }

    companion object {
        lateinit var instance: VenApplication
            private set
    }
}
