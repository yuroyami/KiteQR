/*
 * Copyright 2026 yuroyami — Apache-2.0.
 */
package sample

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "KiteQR Sample") {
        App()
    }
}
