package com.example.stonechat_ai.ui.chat

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.stonechat_ai.ui.theme.StonechatAITheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateConnectActionIsEmitted() {
        var connectClicked = false
        composeRule.setContent {
            StonechatAITheme {
                ChatScreen(
                    state = ChatUiState(),
                    onInput = {}, onAttachments = {}, onRemoveAttachment = {}, onSend = {}, onStop = {},
                    onSelectModel = {}, onAddCustomModel = {}, onRegenerate = { _ -> }, onEdit = { _, _ -> },
                    onOpenConversation = {}, onDeleteConversation = {}, onOpenSettings = {},
                    onOpenProviders = { connectClicked = true }, onErrorShown = {},
                )
            }
        }

        composeRule.onNodeWithText("How can I help?").assertExists()
        composeRule.onNodeWithText("Connect provider").performClick()
        composeRule.runOnIdle { assertTrue(connectClicked) }
    }
}
