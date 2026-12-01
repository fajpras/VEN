package com.ven.app.ui.screens.profile

import com.ven.app.ui.navigation.isOwnUserId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileUiStateTest {

    @Test
    fun formattedUsername_addsAtPrefixOnlyWhenNonBlankAndMissing() {
        val base = Profile(
            username = "gra._.aph",
            fullName = "Terra",
            postCount = 1,
            exhibitCount = 0,
            skills = emptyList(),
            bio = "",
        )
        assertEquals("@gra._.aph", base.formattedUsername)
        assertEquals("@gra._.aph", base.copy(username = "@gra._.aph").formattedUsername)
        assertEquals("", base.copy(username = "").formattedUsername)
    }

    @Test
    fun visibleSkillsAndExtraSkillCount_capAtFourSkills() {
        val sixSkills = listOf("3D", "2D", "Animation", "Game Dev", "UI/UX", "Software").map(::Skill)
        val state = ProfileUiState(
            profile = Profile(
                username = "gra._.aph",
                fullName = "Terra",
                postCount = 2,
                exhibitCount = 1,
                skills = sixSkills,
                bio = "Bio",
            ),
        )

        assertEquals(listOf("3D", "2D", "Animation", "Game Dev"), state.visibleSkills.map { it.label })
        assertEquals(2, state.extraSkillCount)
        assertEquals(6, state.allSkills.size)

        val threeSkillsState = state.copy(
            profile = state.profile?.copy(skills = sixSkills.take(3)),
        )
        assertEquals(3, threeSkillsState.visibleSkills.size)
        assertEquals(0, threeSkillsState.extraSkillCount)
    }

    @Test
    fun normalisasiUrl_rewritesLoopbackHostToActiveBaseUrl() {
        val rewritten = ProfileViewModel.normalisasiUrl(
            url = "http://127.0.0.1:8000/storage/foto-profil/avatar.jpg",
            baseUrl = "http://10.0.2.2:8000/api/",
        )
        assertEquals("http://10.0.2.2:8000/storage/foto-profil/avatar.jpg", rewritten)

        val external = "https://cdn.ven.app/storage/foto-profil/avatar.jpg"
        assertEquals(external, ProfileViewModel.normalisasiUrl(external, "http://10.0.2.2:8000/api/"))
    }

    @Test
    fun isOwnUserId_matchesMeSentinelAndCurrentSessionUser() {
        assertTrue(isOwnUserId("me", "user-123"))
        assertTrue(isOwnUserId("me", null))
        assertTrue(isOwnUserId("user-123", "user-123"))
        assertFalse(isOwnUserId("user-999", "user-123"))
        assertFalse(isOwnUserId("user-123", null))
        assertFalse(isOwnUserId("", "user-123"))
    }
}
