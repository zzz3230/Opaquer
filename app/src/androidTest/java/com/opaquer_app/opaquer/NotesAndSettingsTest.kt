package com.opaquer_app.opaquer

import android.security.keystore.KeyProperties
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.opaquer_app.opaquer.model.*
import com.opaquer_app.opaquer.ui.workspace.*
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NotesAndSettingsTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val temp = TemporaryFolder()

    @Test fun listShowsNoteAndAllowsClearing() {
        val file = ArchiveFile("doc", null, "text/plain", 5, "First\nSecond")
        var saved: String? = null
        compose.setContent {
            ArchiveFileList(FolderState(files = listOf(file)), {}, {}) { edit, value ->
                assertEquals(EntryAction.Note, edit.action)
                saved = value
                null
            }
        }
        compose.onNodeWithText("First Second", substring = true).assertExists()
        compose.onNodeWithContentDescription("More options for doc").performClick()
        compose.onNodeWithText("Edit note").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("First\nSecond").performTextClearance()
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { assertEquals("", saved) }
    }

    @Test fun captionFollowsImageControls() {
        val image = ImageBitmap(20, 20)
        compose.setContent { ImageViewScreen(image, "image.jpg", {}, "Caption") }
        compose.onNodeWithText("Caption").assertIsDisplayed()
        compose.onNodeWithContentDescription("image.jpg").performTouchInput { click() }
        compose.waitUntil(5000) { compose.onAllNodesWithText("Caption").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun settingsConfirmsDiscard() {
        val vm = ArchiveViewModel({}, {}, temp.root)
        val archive = Archive.create(InMemoryBlobStore(), vm.crypto, ByteArray(32))
        archive.createFolder("/new")
        val stats = archive.getStats()
        var saved = false
        var discarded = false
        compose.setContent {
            SettingsScreenContent(stats, false, { saved = true }, { discarded = true },
                masterKeySecurityLevel = KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT)
        }
        compose.onNodeWithText("Cold key").assertExists()
        compose.onNodeWithText("Hardware (TEE)").assertExists()
        compose.onNodeWithText("Save archive").performClick()
        compose.onNodeWithText("Exit without saving").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertTrue(saved); assertFalse(discarded) }
        compose.onNodeWithText("Exit without saving").performClick()
        compose.onNodeWithText("Discard and exit").performClick()
        compose.runOnIdle { assertTrue(discarded) }
    }
}
