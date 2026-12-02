package com.ven.app.data.api

import com.ven.app.data.api.models.AuthData
import com.ven.app.data.api.models.UserModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionManagerTest {

    private class FakeSessionStorage : SessionStorage {
        private val active = mutableMapOf<String, String>()
        private var accountsRaw: String? = null

        override fun getActive(key: String): String? = active[key]

        override fun putActive(key: String, value: String?) {
            if (value == null) active.remove(key) else active[key] = value
        }

        override fun clearActive() {
            active.clear()
        }

        override fun getAccountsRaw(): String? = accountsRaw

        override fun putAccountsRaw(value: String?) {
            accountsRaw = value
        }

        override fun clearAccounts() {
            accountsRaw = null
        }
    }

    private fun user(id: String, username: String, email: String) = UserModel(
        idPengguna = id,
        nama = "User $username",
        namaPanggilan = username,
        email = email,
        role = "pengguna",
        onboardingSelesai = true,
    )

    @Test
    fun multiAccountSaveAndSwitch_preservesTokensWithoutLoggingOutOtherAccounts() {
        val manager = SessionManager(appContext = null, storage = FakeSessionStorage())

        manager.saveAuthSession(
            AuthData(
                pengguna = user("u1", "alice", "alice@ven.test"),
                token = "token-alice",
                expiresAt = "2027-01-01T00:00:00Z",
            ),
        )
        manager.saveAuthSession(
            AuthData(
                pengguna = user("u2", "bob", "bob@ven.test"),
                token = "token-bob",
                expiresAt = "2027-01-01T00:00:00Z",
            ),
        )

        assertEquals("u2", manager.getUser()?.idPengguna)
        assertEquals("token-bob", manager.getToken())
        assertEquals(2, manager.savedAccounts.value.size)

        // Switch back to Alice in 1 tap
        assertTrue(manager.switchAccount("u1"))
        assertEquals("u1", manager.getUser()?.idPengguna)
        assertEquals("token-alice", manager.getToken())

        // Bob's token remains intact in savedAccounts
        val bobSaved = manager.savedAccounts.value.first { it.idPengguna == "u2" }
        assertEquals("token-bob", bobSaved.token)
    }

    @Test
    fun clearSession_and_dropActiveAccountToken_keepOtherSavedAccountsIntact() {
        val manager = SessionManager(appContext = null, storage = FakeSessionStorage())

        manager.saveAuthSession(
            AuthData(
                pengguna = user("u1", "alice", "alice@ven.test"),
                token = "token-alice",
            ),
        )
        manager.saveAuthSession(
            AuthData(
                pengguna = user("u2", "bob", "bob@ven.test"),
                token = "token-bob",
            ),
        )

        // Drop only Bob's token on 401
        manager.dropActiveAccountToken(prefillLogin = true, reason = "Unauthorized")

        assertFalse(manager.isLoggedIn())
        assertNull(manager.getToken())
        assertEquals("bob@ven.test", manager.consumePendingLoginIdentifier())

        val bobSaved = manager.savedAccounts.value.first { it.idPengguna == "u2" }
        val aliceSaved = manager.savedAccounts.value.first { it.idPengguna == "u1" }
        assertNull(bobSaved.token)
        assertEquals("token-alice", aliceSaved.token)

        // Switching to Bob (null token) returns false and pre-fills identifier
        assertFalse(manager.switchAccount("u2"))
        assertEquals("bob@ven.test", manager.consumePendingLoginIdentifier())

        // Switching to Alice still succeeds
        assertTrue(manager.switchAccount("u1"))
        assertTrue(manager.isLoggedIn())
        assertEquals("token-alice", manager.getToken())
    }

    @Test
    fun refreshActiveSessionIfNeeded_extendsExpiryOnSuccess_andDropsOnlyActiveTokenOn401() = runTest {
        val manager = SessionManager(appContext = null, storage = FakeSessionStorage())
        manager.saveAuthSession(
            AuthData(
                pengguna = user("u1", "alice", "alice@ven.test"),
                token = "token-alice",
                expiresAt = "2026-12-03T00:00:00Z",
            ),
        )

        val refreshed = manager.refreshActiveSessionIfNeeded(force = true) {
            Result.success(
                AuthData(
                    pengguna = user("u1", "alice_new", "alice@ven.test"),
                    token = "token-alice",
                    expiresAt = "2027-02-01T00:00:00Z",
                ),
            )
        }
        assertTrue(refreshed)
        assertEquals("2027-02-01T00:00:00Z", manager.getTokenExpiresAt())
        assertEquals("alice_new", manager.getUser()?.namaPanggilan)

        val failed401 = manager.refreshActiveSessionIfNeeded(force = true) {
            Result.failure(ApiHttpException(401, "Unauthenticated"))
        }
        assertFalse(failed401)
        assertFalse(manager.isLoggedIn())
        assertEquals("alice@ven.test", manager.consumePendingLoginIdentifier())
    }
}
