package com.ven.app.ui.screens.create.post

import com.ven.app.ui.components.ui.CreateContentType
import com.ven.app.ui.screens.create.exhibit.CreateExhibitEvent
import com.ven.app.ui.screens.create.exhibit.CreateExhibitViewModel
import com.ven.app.ui.screens.create.exhibit.defaultExhibitTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateContentSwitchViewModelTest {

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
    fun `exhibit viewModel tetap menyorot Exhibit saat user menekan tab Post`() = runTest {
        val viewModel = CreateExhibitViewModel()

        viewModel.onContentTypeSelected(CreateContentType.Post)
        advanceUntilIdle()

        assertEquals(CreateContentType.Exhibit, viewModel.uiState.value.selectedContentType)
        assertEquals(CreateExhibitEvent.SwitchToPost, viewModel.events.first())
    }

    @Test
    fun `post viewModel tetap menyorot Post saat user menekan tab Exhibit`() = runTest {
        val viewModel = CreatePostViewModel(
            muatKategoriApi = { Result.success(emptyList()) },
            muatPameranApi = { Result.success(emptyList()) },
        )
        advanceUntilIdle()

        viewModel.onContentTypeSelected(CreateContentType.Exhibit)
        advanceUntilIdle()

        assertEquals(CreateContentType.Post, viewModel.uiState.value.selectedContentType)
        assertEquals(CreatePostEvent.SwitchToExhibit, viewModel.events.first())
    }

    @Test
    fun `clearTemporaryData mereset input exhibit dan menjaga tab aktif Exhibit`() {
        val viewModel = CreateExhibitViewModel()
        viewModel.onTemplateSelected(defaultExhibitTemplates.first())
        viewModel.onTitleChange("Pameran Sementara")
        viewModel.onDescriptionChange("Deskripsi sementara")

        viewModel.clearTemporaryData()

        val state = viewModel.uiState.value
        assertEquals(CreateContentType.Exhibit, state.selectedContentType)
        assertNull(state.selectedTemplate)
        assertEquals("", state.title)
        assertEquals("", state.description)
    }
}
