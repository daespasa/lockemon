package dev.lockemon.ui.sala

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.share.inviteText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class InviteWindowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun shareSendsInviteText() {
        var shared: String? = null
        var copied = 0
        compose.setContent { InviteWindow("PILOTO", "ZX987Q", { shared = it }, { copied++ }, {}) }
        compose.onNodeWithTag("invite-qr").assertExists()
        compose.onNodeWithText("ZX987Q").assertExists()
        compose.onNodeWithTag("menu-share").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(inviteText("PILOTO", "ZX987Q"), shared)
        compose.onNodeWithTag("menu-copy").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, copied)
        compose.onNodeWithText("COPIADO").assertExists()
    }
}
