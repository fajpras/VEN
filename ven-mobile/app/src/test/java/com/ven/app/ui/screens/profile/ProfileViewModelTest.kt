package com.ven.app.ui.screens.profile

import com.ven.app.data.api.models.KaryaItemModel
import com.ven.app.data.api.models.KategoriModel
import com.ven.app.data.api.models.PameranItemModel
import com.ven.app.data.api.models.UserModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_startsWithIsLoadingTrueAndNoError() {
        val vm = ProfileViewModel(dataSource = FakeProfileDataSource(), dispatcher = dispatcher)
        assertTrue(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun muat_loadsProfileAndTreatsMinatFailureAsNonFatal() = runTest(dispatcher) {
        val dataSource = FakeProfileDataSource(
            minatResult = Result.failure(IllegalStateException("Minat unavailable")),
        )
        val vm = ProfileViewModel(dataSource = dataSource, dispatcher = dispatcher)

        vm.muat()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNotNull(state.profile)
        assertEquals("gra._.aph", state.profile?.username)
        assertTrue(state.profile?.skills?.isEmpty() == true)
        assertEquals(listOf("k1"), state.posts.map { it.id })
        assertEquals(listOf("p1"), state.exhibits.map { it.id })
    }

    @Test
    fun muat_setsErrorOnlyWhenProfilFailsAndNoCachedProfile() = runTest(dispatcher) {
        val dataSource = FakeProfileDataSource(
            profilResult = Result.failure(IllegalStateException("Network error")),
        )
        val vm = ProfileViewModel(dataSource = dataSource, dispatcher = dispatcher)

        vm.muat()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.profile)
        assertEquals("Network error", state.errorMessage)
    }

    private class FakeProfileDataSource(
        var profilResult: Result<UserModel> = Result.success(
            UserModel(
                idPengguna = "u1",
                nama = "Terra",
                namaPanggilan = "gra._.aph",
                email = "terra@ven.test",
            ),
        ),
        var minatResult: Result<List<KategoriModel>> = Result.success(
            listOf(KategoriModel(1, "3D")),
        ),
    ) : ProfileDataSource {
        override suspend fun profil() = profilResult
        override suspend fun minat() = minatResult
        override suspend fun jumlahKarya() = Result.success(1)
        override suspend fun jumlahPameran() = Result.success(1)
        override suspend fun listKaryaMilikku() = Result.success(
            listOf(KaryaItemModel(idKarya = "k1", judul = "Karya 1", createdAt = "2026-12-01T10:00:00Z")),
        )
        override suspend fun listPameranMilikku() = Result.success(
            listOf(PameranItemModel(idPameran = "p1", judul = "Pameran 1", tipe = "kecil")),
        )
        override suspend fun deletePameran(exhibitId: String) = Result.success(Unit)
    }
}
