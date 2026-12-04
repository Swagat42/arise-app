package com.swagat.arise.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val Bg = Color(0xFF03060D)
    val Ink = Color(0xFFE3F4FF)
    val Dim = Color(0xFF8AA6C4)
    val Glow = Color(0xFF58C8FF)
    val Blue = Color(0xFF2A7DFF)
    val DeepBlue = Color(0xFF0B3FB0)
    val Red = Color(0xFFFF3D52)
    val RedSoft = Color(0xFFFF8A97)
    val Ok = Color(0xFF5DFFC8)
    val Panel = Color(0xFF0A1A36)
    val Field = Color(0xFF040C1C)
    val Skin = Color(0xFF7FF0D0)
    val Skill = Color(0xFFB9A4FF)

    fun rank(r: String) = when (r) {
        "E" -> Color(0xFF8FB4D9)
        "D" -> Color(0xFF5DFFC8)
        "C" -> Color(0xFF58C8FF)
        "B" -> Color(0xFF4D7DFF)
        "A" -> Color(0xFFC08BFF)
        else -> Color.White
    }

    fun area(a: String) = when (a) {
        "BODY" -> Glow
        "SKIN" -> Skin
        "SKILLS" -> Skill
        "MIND" -> Color(0xFFFFD27F)
        "MONEY" -> Color(0xFF9BE89B)
        else -> Dim
    }
}

@Composable
fun AriseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Glow,
            onPrimary = C.Bg,
            secondary = C.Blue,
            background = C.Bg,
            surface = C.Panel,
            onSurface = C.Ink,
            onBackground = C.Ink,
            error = C.Red,
        ),
        content = content,
    )
}
