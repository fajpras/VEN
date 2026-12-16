package com.ven.app.ui.screens.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ven.app.ui.components.layout.AppScaffold
import com.ven.app.ui.navigation.BottomNavTab
import com.ven.app.ui.screens.ai.components.AiChatEmptyState
import com.ven.app.ui.screens.ai.components.AiChatInput
import com.ven.app.ui.screens.ai.components.AiChatTopBar
import com.ven.app.ui.screens.ai.components.AiTypingIndicator
import com.ven.app.ui.screens.ai.components.ChatBubbleUser
import com.ven.app.ui.screens.ai.components.ChatHistoryDrawer
import com.ven.app.ui.screens.ai.components.ChatMessageAi
import com.ven.app.ui.theme.ThemeMode
import com.ven.app.ui.theme.VexSpace
import com.ven.app.ui.theme.VexTheme
import kotlinx.coroutines.launch

@Composable
fun AiChatScreen(
    onTabSelected: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
    onOpenExhibition: (String) -> Unit = {},
    onOpenArtwork: (String) -> Unit = {},
    viewModel: AiChatViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    AiChatScreenContent(
        uiState = uiState,
        onTabSelected = onTabSelected,
        onInputChange = viewModel::onInputChange,
        onSendMessage = viewModel::onSendMessage,
        onNewChat = viewModel::onNewChat,
        onSelectConversation = viewModel::onSelectConversation,
        onDeleteConversation = viewModel::onDeleteConversation,
        onOpenExhibition = onOpenExhibition,
        onOpenArtwork = onOpenArtwork,
        modifier = modifier,
    )
}

@Composable
fun AiChatScreenContent(
    uiState: AiChatUiState,
    onTabSelected: (BottomNavTab) -> Unit,
    onInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (ChatConversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenExhibition: (String) -> Unit = {},
    onOpenArtwork: (String) -> Unit = {},
) {
    val colors = VexTheme.colors
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(uiState.messages.size, uiState.isAiTyping, isImeVisible) {
        if (uiState.messages.isNotEmpty()) {
            val targetIndex = if (uiState.isAiTyping) uiState.messages.size else uiState.messages.size - 1
            if (targetIndex >= 0) {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        scrimColor = colors.scrim,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent,
                drawerShape = RoundedCornerShape(0.dp),
            ) {
                ChatHistoryDrawer(
                    chatHistory = uiState.chatHistory,
                    selectedChatId = uiState.currentChatId,
                    onNewChatClick = {
                        onNewChat()
                        coroutineScope.launch { drawerState.close() }
                    },
                    onSelectChat = { conversation ->
                        onSelectConversation(conversation)
                        coroutineScope.launch { drawerState.close() }
                    },
                    onDeleteChat = { conversation ->
                        onDeleteConversation(conversation.id)
                    },
                )
            }
        },
        modifier = modifier,
    ) {
        AppScaffold(
            currentTab = BottomNavTab.Ai,
            onTabSelected = onTabSelected,
            showBottomNav = !isImeVisible,
            topBar = {
                AiChatTopBar(
                    onMenuClick = {
                        coroutineScope.launch { drawerState.open() }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg)
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = if (isImeVisible) 0.dp else innerPadding.calculateBottomPadding(),
                    )
                    .imePadding(),
            ) {
                when (uiState.screenState) {
                    AiScreenState.Empty -> {
                        AiChatEmptyState(
                            inputText = uiState.inputText,
                            onInputChange = onInputChange,
                            onSend = onSendMessage,
                            isImeVisible = isImeVisible,
                        )
                    }

                    AiScreenState.Conversation -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(top = 16.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                items(
                                    items = uiState.messages,
                                    key = { it.id },
                                ) { message ->
                                    when (message.sender) {
                                        ChatSender.User -> {
                                            ChatBubbleUser(text = message.text)
                                        }

                                        ChatSender.Ai -> {
                                            ChatMessageAi(
                                                text = message.text,
                                                recommendations = message.recommendations,
                                                onOpenExhibition = onOpenExhibition,
                                                onOpenArtwork = onOpenArtwork,
                                            )
                                        }
                                    }
                                }

                                if (uiState.isAiTyping) {
                                    item(key = "typing_indicator") {
                                        AiTypingIndicator()
                                    }
                                }
                            }

                            AiChatInput(
                                value = uiState.inputText,
                                onValueChange = onInputChange,
                                onSend = onSendMessage,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.bg)
                                    .padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = if (isImeVisible) 8.dp else 12.dp,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------
// Previews untuk Mode Dark dan Light
// ---------------------------------------------------------

@Preview(name = "AiChatScreen - Empty State - Dark")
@Composable
private fun AiChatScreenEmptyDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        AiChatScreenContent(
            uiState = AiChatUiState(),
            onTabSelected = {},
            onInputChange = {},
            onSendMessage = {},
            onNewChat = {},
            onSelectConversation = {},
            onDeleteConversation = {},
        )
    }
}

@Preview(name = "AiChatScreen - Conversation State - Dark")
@Composable
private fun AiChatScreenConversationDarkPreview() {
    VexTheme(mode = ThemeMode.Dark) {
        AiChatScreenContent(
            uiState = AiChatUiState(
                currentChatId = "preview_1",
                messages = listOf(
                    ChatMessage(id = "1", sender = ChatSender.User, text = "Apa itu VEN?"),
                    ChatMessage(id = "2", sender = ChatSender.Ai, text = "VEN adalah platform pameran seni virtual 3D."),
                ),
            ),
            onTabSelected = {},
            onInputChange = {},
            onSendMessage = {},
            onNewChat = {},
            onSelectConversation = {},
            onDeleteConversation = {},
        )
    }
}

@Preview(name = "AiChatScreen - Conversation State - Light")
@Composable
private fun AiChatScreenConversationLightPreview() {
    VexTheme(mode = ThemeMode.Light) {
        AiChatScreenContent(
            uiState = AiChatUiState(
                currentChatId = "preview_1",
                messages = listOf(
                    ChatMessage(id = "1", sender = ChatSender.User, text = "Apa itu VEN?"),
                    ChatMessage(id = "2", sender = ChatSender.Ai, text = "VEN adalah platform pameran seni virtual 3D."),
                ),
            ),
            onTabSelected = {},
            onInputChange = {},
            onSendMessage = {},
            onNewChat = {},
            onSelectConversation = {},
            onDeleteConversation = {},
        )
    }
}
