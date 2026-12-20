package com.opaquer_app.opaquer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.opaquer_app.opaquer.ui.entry.ColdKeyPromptScreen
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ColdKeyPromptTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cancelPreservesInputAndGenerationRequiresExplicitSave() {
        var saved: ByteArray? = null
        compose.setContent { ColdKeyPromptScreen({}) { _, key -> saved = key } }
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Test key")
        fields[1].performTextInput("ABCD")
        compose.onNodeWithText("Generate").performClick()
        compose.onNodeWithText("OK").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        fields[1].assertTextContains("ABCD")
        compose.onNodeWithText("Generate").performClick()
        compose.onNodeWithContentDescription("Touch area for key generation").performTouchInput {
            swipe(centerLeft, centerRight, 1200)
        }
        compose.onNodeWithText("OK").assertIsEnabled().performClick()
        val hex = fields[1].fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
        check(hex.matches(Regex("[0-9A-F]{64}")))
        assertNull(saved)
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.runOnIdle { assertArrayEquals(ColdKeySecurity.normalizeColdKey(hex.hexToByteArray()), saved) }
    }
}
