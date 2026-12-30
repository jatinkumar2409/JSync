package com.example.jsync.ui.theme

import androidx.compose.ui.graphics.Color

enum class TaskColor(
    val code: Int,
    val label: String,
    val color: Color,
) {
    BLUE(code = 0, label = "Blue", color = blue40),
    RED(code = 1, label = "Red", color = red40),
    YELLOW(code = 2, label = "Yellow", color = yellow40),
    GREEN(code = 3, label = "Green", color = green40),
    MAGENTA(code = 4, label = "Magenta", color = magenta40),
    INDIGO(code = 5, label = "Indigo", color = indigo40);

    companion object {
        const val DEFAULT_CODE = 0

        fun fromCode(code: Int): TaskColor =
            entries.firstOrNull { it.code == code } ?: BLUE

        fun colorFromCode(code: Int): Color = fromCode(code).color
    }
}
