package com.opaquer_app.opaquer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.opaquer_app.opaquer.model.*
import com.opaquer_app.opaquer.ui.workspace.ArchiveFileList
import com.opaquer_app.opaquer.ui.workspace.EntryDecisionDialog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class EntryDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun applyToAllReturnsChosenAction() {
        val prompt = EntryPrompt("/test.txt", replace = true, batch = true)
        compose.setContent { EntryDecisionDialog(prompt) }
        compose.onNodeWithText("Replace").assertExists()
        compose.onNodeWithText("Skip").assertExists()
        compose.onNodeWithText("Apply to all").performClick()
        compose.onNodeWithText("Keep both").performClick()
        assertEquals(Answer(Decision.KeepBoth, true), runBlocking { prompt.result.await() })
    }

    @Test fun menuMovesFolderWithoutOpeningIt() {
        var submitted: Pair<EntryEdit, String>? = null
        compose.setContent {
            ArchiveFileList(FolderState(folders = listOf(ArchiveFolder("Photos"))),
                { error("Opened folder") }, {}) { entry, input ->
                submitted = entry to input
                null
            }
        }
        compose.onNodeWithContentDescription("More options for Photos").performClick()
        compose.onNodeWithText("Rename").assertExists()
        compose.onNodeWithText("Move").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("/Trip")
        compose.onNodeWithText("Move").performClick()
        compose.runOnIdle {
            assertEquals(EntryEdit("/", "Photos", true, EntryAction.Move) to "/Trip", submitted)
        }
    }
}
