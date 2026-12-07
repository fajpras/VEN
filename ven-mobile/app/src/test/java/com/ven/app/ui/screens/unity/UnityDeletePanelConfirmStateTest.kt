package com.ven.app.ui.screens.unity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnityDeletePanelConfirmStateTest {

    @Test
    fun fromJson_validPayload_parsesAllFields() {
        val json = """
            {
              "receiverObject": "GridPlacerRoot",
              "artworkTitle": "  Lukisan Senja  ",
              "artworkDescription": "  Karya cat minyak di kanvas  ",
              "hasMedia": true,
              "isVideo": false
            }
        """.trimIndent()

        val state = UnityDeletePanelConfirmState.fromJson(json)

        assertEquals("GridPlacerRoot", state.receiverObject)
        assertEquals("Lukisan Senja", state.artworkTitle)
        assertEquals("Karya cat minyak di kanvas", state.artworkDescription)
        assertTrue(state.hasMedia)
        assertFalse(state.isVideo)
    }

    @Test
    fun fromJson_blankReceiver_fallsBackToGridPlacer() {
        val json = """{"receiverObject":"   ","artworkTitle":"Video Demo","hasMedia":true,"isVideo":true}"""

        val state = UnityDeletePanelConfirmState.fromJson(json)

        assertEquals("GridPlacer", state.receiverObject)
        assertEquals("Video Demo", state.artworkTitle)
        assertTrue(state.hasMedia)
        assertTrue(state.isVideo)
    }

    @Test
    fun fromJson_blankOrMalformedJson_returnsDefaultState() {
        val fromBlank = UnityDeletePanelConfirmState.fromJson("   ")
        val fromMalformed = UnityDeletePanelConfirmState.fromJson("{invalid-json")

        assertEquals(UnityDeletePanelConfirmState(), fromBlank)
        assertEquals(UnityDeletePanelConfirmState(), fromMalformed)
    }
}
