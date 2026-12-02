package com.ven.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ven.app.data.api.ApiPencarian
import com.ven.app.data.api.ApiUndangan
import com.ven.app.data.api.SessionManager
import com.ven.app.data.api.SessionStorage
import com.ven.app.data.api.models.ApiResponse
import com.ven.app.data.api.models.AuthData
import com.ven.app.data.api.models.KaryaItemModel
import com.ven.app.data.api.models.KategoriModel
import com.ven.app.data.api.models.MasukRuangPrivatModel
import com.ven.app.data.api.models.PaginatedData
import com.ven.app.data.api.models.PameranItemModel
import com.ven.app.data.api.models.SearchSummaryModel
import com.ven.app.data.api.models.SesiAktifModel
import com.ven.app.data.api.models.UndanganItemModel
import com.ven.app.data.api.models.UserModel
import com.ven.app.data.api.models.UserProfileDetailModel
import com.ven.app.data.preference.ExploreHistoryStore
import com.ven.app.ui.screens.explore.ExploreUiState
import com.ven.app.ui.screens.explore.ExploreViewModel
import com.ven.app.ui.screens.profile.ProfileDataSource
import com.ven.app.ui.screens.profile.ProfileUiState
import com.ven.app.ui.screens.profile.ProfileViewModel
import com.ven.app.ui.screens.requestmeeting.RequestMeetingUiState
import com.ven.app.ui.screens.requestmeeting.RequestMeetingValidationError
import com.ven.app.ui.screens.requestmeeting.RequestMeetingViewModel
import com.ven.app.ui.screens.schedule.ScheduleEventItem
import com.ven.app.ui.screens.schedule.ScheduleRequestItem
import com.ven.app.ui.screens.schedule.ScheduleUiState
import com.ven.app.ui.screens.schedule.ScheduleViewModel
import com.ven.app.ui.theme.DarkVexColors
import com.ven.app.util.DateFormatter
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class StabilizationAcceptanceTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ── R1: SessionManager multi-account persistence ─────────────────────────────────────────────

    @Test
    fun r1_sessionManager_multiAccountSwitchClearActiveAndRevokeOnlyExpiredAccount() {
        val storage = InMemorySessionStorage()
        val manager = SessionManager(appContext = null, storage = storage)

        val alice = UserModel(
            idPengguna = "acc-u1",
            nama = "Alice",
            namaPanggilan = "alice_acc",
            email = "alice@ven.test",
            role = "pengguna",
            onboardingSelesai = true,
        )
        val bob = UserModel(
            idPengguna = "acc-u2",
            nama = "Bob",
            namaPanggilan = "bob_acc",
            email = "bob@ven.test",
            role = "pengguna",
            onboardingSelesai = true,
        )

        manager.saveAuthSession(AuthData(pengguna = alice, token = "tok-alice", expiresAt = "2027-01-01T00:00:00Z"))
        manager.saveAuthSession(AuthData(pengguna = bob, token = "tok-bob", expiresAt = "2027-01-01T00:00:00Z"))

        assertEquals(2, manager.savedAccounts.value.size)
        assertEquals("acc-u2", manager.getUser()?.idPengguna)

        // Switch to Alice without revoking Bob
        assertTrue(manager.switchAccount("acc-u1"))
        assertEquals("acc-u1", manager.getUser()?.idPengguna)
        assertEquals("tok-alice", manager.getToken())
        assertEquals("tok-bob", manager.savedAccounts.value.first { it.idPengguna == "acc-u2" }.token)

        // clearActiveSession preserves all saved accounts
        manager.clearActiveSession()
        assertFalse(manager.isLoggedIn())
        assertEquals(2, manager.savedAccounts.value.size)
        assertTrue(manager.switchAccount("acc-u2"))
        assertEquals("tok-bob", manager.getToken())

        // Revoking/expiring active account removes only Bob's token while preserving Alice's valid token
        manager.dropActiveAccountToken(prefillLogin = true, reason = "Expired")
        assertFalse(manager.isLoggedIn())
        assertEquals("bob@ven.test", manager.consumePendingLoginIdentifier())
        assertNull(manager.savedAccounts.value.first { it.idPengguna == "acc-u2" }.token)
        assertEquals("tok-alice", manager.savedAccounts.value.first { it.idPengguna == "acc-u1" }.token)

        // Switching back to Alice works immediately
        assertTrue(manager.switchAccount("acc-u1"))
        assertTrue(manager.isLoggedIn())
        assertEquals("tok-alice", manager.getToken())
    }

    // ── R2: Initial loading flags, error suppression, discovery cache restoration & partial minat ──

    @Test
    fun r2_exploreAndProfileUiStates_defaultToLoadingWithNoError() {
        val exploreDefault = ExploreUiState()
        assertTrue(exploreDefault.isLoadingDiscovery)
        assertFalse(exploreDefault.hasDiscoveryError)
        assertFalse(exploreDefault.hasSearchError)

        val profileDefault = ProfileUiState()
        assertTrue(profileDefault.isLoading)
        assertNull(profileDefault.errorMessage)
    }

    @Test
    fun r2_exploreViewModel_restoresDiscoveryCacheInstantlyWhenSearchQueryCleared() = runTest(dispatcher) {
        val api = StubApiPencarian(
            discoveryItems = listOf(KaryaItemModel(idKarya = "disc-100", judul = "Sculpture")),
            searchItems = listOf(KaryaItemModel(idKarya = "search-1", judul = "Robot")),
        )
        val vm = ExploreViewModel(
            apiPencarian = api,
            historyStore = StubHistoryStore(),
            dispatcher = dispatcher,
            loadCategories = { emptyList() },
            autoLoad = false,
        )

        vm.muatDiscoveryMedia()
        advanceUntilIdle()
        assertEquals(listOf("disc-100"), vm.uiState.value.discoveryMedia.map { it.id })

        vm.onQueryChange("Robot")
        vm.onSearchSubmit()
        advanceUntilIdle()
        assertEquals(listOf("search-1"), vm.uiState.value.resultPosts.map { it.id })

        // Clearing search query restores cached discovery immediately with zero extra discovery reload
        val discoveryCallsBeforeClear = api.karyaCallsCount
        vm.onQueryChange("")
        val afterClear = vm.uiState.value
        assertEquals("", afterClear.searchQuery)
        assertTrue(afterClear.resultPosts.isEmpty())
        assertFalse(afterClear.hasSearchError)
        assertEquals(listOf("disc-100"), afterClear.discoveryMedia.map { it.id })
        assertEquals(discoveryCallsBeforeClear, api.karyaCallsCount)
    }

    @Test
    fun r2_profileViewModel_survivesPartialMinatFailure() = runTest(dispatcher) {
        val ds = object : ProfileDataSource {
            override suspend fun profil() = Result.success(
                UserModel(
                    idPengguna = "u1",
                    nama = "Kreator",
                    namaPanggilan = "kreator_acc",
                    email = "kreator@ven.test",
                ),
            )
            override suspend fun minat(): Result<List<KategoriModel>> =
                Result.failure(IllegalStateException("Minat endpoint timeout"))
            override suspend fun jumlahKarya() = Result.success(1)
            override suspend fun jumlahPameran() = Result.success(1)
            override suspend fun listKaryaMilikku() = Result.success(
                listOf(KaryaItemModel(idKarya = "k-acc", judul = "Artwork", createdAt = "2026-12-01T10:00:00Z")),
            )
            override suspend fun listPameranMilikku() = Result.success(
                listOf(PameranItemModel(idPameran = "p-acc", judul = "Exhibition", tipe = "kecil")),
            )
            override suspend fun deletePameran(exhibitId: String) = Result.success(Unit)
        }

        val vm = ProfileViewModel(dataSource = ds, dispatcher = dispatcher)
        vm.muat()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNotNull(state.profile)
        assertTrue(state.profile?.skills?.isEmpty() == true)
        assertEquals(listOf("k-acc"), state.posts.map { it.id })
        assertEquals(listOf("p-acc"), state.exhibits.map { it.id })
    }

    // ── R3: 24-hour local timezone parsing/formatting, no isAm, no tautan/deep_link ──────────────

    @Test
    fun r3_dateFormatter_parsesUtcAndOffsetInto24HourLocalFormatWithoutAmPmOrWib() {
        val utcIso = "2026-12-05T07:30:00Z"
        val offsetIso = "2026-12-05T14:30:00+07:00"

        val utcMillis = DateFormatter.parseIsoToMillis(utcIso)
        val offsetMillis = DateFormatter.parseIsoToMillis(offsetIso)
        assertNotNull(utcMillis)
        assertEquals(utcMillis, offsetMillis)

        val zones = listOf(ZoneId.of("Asia/Jakarta"), ZoneId.of("Asia/Makassar"), ZoneId.of("UTC"))
        val expectedHours = listOf("14:30", "15:30", "07:30")
        zones.zip(expectedHours).forEach { (zone, expectedTime) ->
            val time = DateFormatter.formatScheduleTime(utcIso, zoneId = zone, locale = Locale.ENGLISH)
            val dateTime = DateFormatter.formatScheduleDateTime(offsetIso, zoneId = zone, locale = Locale.ENGLISH)
            val full = DateFormatter.formatScheduleFull(utcIso, zoneId = zone, locale = Locale.ENGLISH)

            assertEquals(expectedTime, time)
            assertTrue(dateTime.contains(expectedTime))
            assertTrue(full.contains(expectedTime))

            listOf(time, dateTime, full).forEach { rendered ->
                assertFalse(rendered.contains("AM"))
                assertFalse(rendered.contains("PM"))
                assertFalse(rendered.contains("WIB"))
            }
        }
    }

    @Test
    fun r3_requestMeetingViewModel_uses24HourValidationWithoutIsAmAndIsoOffsetFormatting() {
        // RequestMeetingUiState has no isAm property
        val uiStateProps = RequestMeetingUiState::class.java.declaredFields.map { it.name }
        assertFalse(uiStateProps.any { it.equals("isAm", ignoreCase = true) })

        val futureDate = LocalDate.now().plusDays(3)
        val vm = RequestMeetingViewModel(today = futureDate)

        // Rejects hour >= 24
        vm.onHourChange("24")
        vm.onMinuteChange("00")
        vm.onMessageChange("Diskusi karya instalasi 3D")
        vm.sendRequest()
        assertEquals(RequestMeetingValidationError.InvalidSchedule, vm.uiState.value.validationError)

        // Accepts 24-hour boundary values (00:15 and 23:45)
        vm.onMessageChange("Hi")
        vm.onHourChange("00")
        vm.onMinuteChange("15")
        vm.sendRequest()
        assertEquals(RequestMeetingValidationError.MessageRequired, vm.uiState.value.validationError)

        vm.onHourChange("23")
        vm.onMinuteChange("45")
        vm.sendRequest()
        assertEquals(RequestMeetingValidationError.MessageRequired, vm.uiState.value.validationError)

        // Local OffsetDateTime formatted with ISO_OFFSET_DATE_TIME preserves explicit timezone offset
        val zoned = futureDate.atTime(23, 45).atZone(ZoneId.systemDefault()).toOffsetDateTime()
        val formatted = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(zoned)
        assertTrue(formatted.contains("T23:45:00"))
        assertTrue(formatted.endsWith("Z") || formatted.contains("+") || formatted.lastIndexOf('-') > 10)
    }

    @Test
    fun r3_undanganModelsAndScheduleModels_haveNoTautanOrDeepLinkReliance() {
        val inspectedClasses = listOf(
            UndanganItemModel::class.java,
            SesiAktifModel::class.java,
            MasukRuangPrivatModel::class.java,
            ScheduleEventItem::class.java,
            ScheduleRequestItem::class.java,
            ScheduleUiState::class.java,
        )

        inspectedClasses.forEach { clazz ->
            val fieldNames = clazz.declaredFields.map { it.name.lowercase() }
            assertFalse("${clazz.simpleName} must not declare tautan", fieldNames.any { it.contains("tautan") })
            assertFalse("${clazz.simpleName} must not declare deep_link", fieldNames.any { it.contains("deeplink") || it.contains("deep_link") })
        }

        val apiMethods = ApiUndangan::class.java.declaredMethods.map { it.name.lowercase() }
        assertFalse(apiMethods.any { it.contains("tautan") })
        assertNotNull(ScheduleViewModel(autoLoad = false))
    }

    // ── R4: DarkVexColors.fieldPill contrast fix ────────────────────────────────────────────────

    @Test
    fun r4_darkVexColors_fieldPillIsDarkAndNotWhite() {
        assertNotEquals(Color.White, DarkVexColors.fieldPill)
        assertTrue(
            "DarkVexColors.fieldPill should have dark luminance (< 0.2f)",
            DarkVexColors.fieldPill.luminance() < 0.2f,
        )
    }

    // ── Test doubles ────────────────────────────────────────────────────────────────────────────

    private class InMemorySessionStorage : SessionStorage {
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

    private class StubHistoryStore : ExploreHistoryStore {
        private var queries: List<String> = emptyList()
        override fun load(): List<String> = queries
        override fun save(queries: List<String>) {
            this.queries = queries
        }
    }

    private class StubApiPencarian(
        private val discoveryItems: List<KaryaItemModel>,
        private val searchItems: List<KaryaItemModel>,
    ) : ApiPencarian {
        var karyaCallsCount: Int = 0

        override suspend fun searchSemua(
            query: String?,
            tipe: String,
            kategori: List<String>?,
        ): Response<ApiResponse<SearchSummaryModel>> {
            return Response.success(ApiResponse(SearchSummaryModel(karya = searchItems)))
        }

        override suspend fun searchKarya(
            query: String?,
            tipe: String,
            page: Int,
            exclude: String?,
            refresh: Boolean?,
            kategori: List<String>?,
        ): Response<ApiResponse<PaginatedData<KaryaItemModel>>> {
            karyaCallsCount++
            return Response.success(
                ApiResponse(
                    PaginatedData(
                        currentPage = page,
                        data = if (query.isNullOrBlank()) discoveryItems else searchItems,
                        lastPage = 1,
                    ),
                ),
            )
        }

        override suspend fun searchPameran(
            query: String?,
            tipe: String,
            page: Int,
            refresh: Boolean?,
            kategori: List<String>?,
        ): Response<ApiResponse<PaginatedData<PameranItemModel>>> {
            return Response.success(ApiResponse(PaginatedData()))
        }

        override suspend fun searchPengguna(
            query: String?,
            tipe: String,
            page: Int,
        ): Response<ApiResponse<PaginatedData<UserModel>>> {
            return Response.success(ApiResponse(PaginatedData()))
        }

        override suspend fun getDetailPengguna(
            idPengguna: String,
        ): Response<ApiResponse<UserProfileDetailModel>> {
            return Response.success(ApiResponse(UserProfileDetailModel()))
        }
    }
}
