package com.ded4minside.songlinker.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.ded4minside.songlinker.App

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Song Linker"
    ) {
        App()
    }
}
