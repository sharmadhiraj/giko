package com.sharmadhiraj.giko.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

/** For a field that appears because the person asked to type. */
@Composable
fun Modifier.opensKeyboard(isWanted: Boolean): Modifier {
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isWanted) field.requestFocus() }
    return focusRequester(field)
}
