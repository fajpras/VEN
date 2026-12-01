package com.ven.app.data.preference

import com.ven.app.ui.screens.ai.ChatConversation
import com.ven.app.ui.screens.ai.ChatMessage
import com.ven.app.ui.screens.ai.ChatSender
import org.junit.Assert.assertEquals
import org.junit.Test

class AiChatHistoryPruningTest {

    @Test
    fun `pruneHistory caps conversations to 30 and messages per conversation to 50`() {
        val longMessages = (1..65).map { idx ->
            ChatMessage(
                id = "m-$idx",
                sender = if (idx % 2 == 0) ChatSender.Ai else ChatSender.User,
                text = "Pesan #$idx",
                timestamp = idx.toLong(),
            )
        }
        val manyConversations = (1..40).map { cIdx ->
            ChatConversation(
                id = "c-$cIdx",
                title = "Obrolan $cIdx",
                lastUpdated = cIdx.toLong(),
                messages = longMessages,
            )
        }

        val pruned = AiChatHistoryPreferences.pruneHistory(manyConversations)

        assertEquals(AiChatHistoryPreferences.MAX_CONVERSATIONS, pruned.size)
        assertEquals("c-1", pruned.first().id)
        assertEquals("c-30", pruned.last().id)
        assertEquals(AiChatHistoryPreferences.MAX_MESSAGES_PER_CONVERSATION, pruned.first().messages.size)
        assertEquals("m-16", pruned.first().messages.first().id)
        assertEquals("m-65", pruned.first().messages.last().id)
    }
}
