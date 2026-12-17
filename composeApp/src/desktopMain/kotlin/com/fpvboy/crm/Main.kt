package com.fpvboy.crm

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "CRM",
        state = rememberWindowState(width = 1040.dp, height = 860.dp),
    ) {
        App()
    }
}
