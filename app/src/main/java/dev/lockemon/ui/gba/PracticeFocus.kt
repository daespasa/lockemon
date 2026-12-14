package dev.lockemon.ui.gba

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp

/** A second outline stays visible when touch input hides the keyboard focus. */
@Composable
internal fun Modifier.practiceFocus(active: Boolean, outline: Boolean = true, followInput: Boolean = true): Modifier {
    if (!active) return this
    val target = remember { FocusRequester() }
    // Returning from touch scrolling to a controller can focus the first item instead.
    val input = if (followInput) LocalInputModeManager.current.inputMode else null
    LaunchedEffect(target, input) { target.requestFocus() }
    if (!outline) return focusRequester(target)
    return border(2.dp, Color.Black).padding(2.dp)
        .border(3.dp, Color(0xFFFFDA42)).padding(3.dp)
        .focusRequester(target)
}
