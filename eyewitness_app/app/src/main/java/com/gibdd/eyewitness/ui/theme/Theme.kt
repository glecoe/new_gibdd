package com.gibdd.eyewitness.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/**
 * Палитра и стиль из концепта «Очевидец — канал связи с ГИБДД».
 */
object Brand {
    val Blue = Color(0xFF1B4DB1)
    val BlueDeep = Color(0xFF12389A)
    val OnBlue = Color(0xFFFFFFFF)
    val BlueTint = Color(0xFFEEF3FC)
    val BlueHint = Color(0xFFC4D2EE)

    val Canvas = Color(0xFFE7E5DF)
    val ChatBg = Color(0xFFEEF1F6)
    val Surface = Color(0xFFFFFFFF)
    val Divider = Color(0xFFE2E6EC)

    val Ink = Color(0xFF12181F)
    val InkSoft = Color(0xFF5B6470)
    val InkMuted = Color(0xFF8A8F97)

    val Green = Color(0xFF1F9E5A)
    val Danger = Color(0xFFD23B3B)
    val DangerBg = Color(0xFFFDECEC)
    val DangerBorder = Color(0xFFF4C9C9)

    val InfoBubble = Color(0xFFE3E9F4)
    val InfoText = Color(0xFF46505F)

    /** Моноширинный шрифт для анонимных ID — как PT Mono в концепте. */
    val IdFont = FontFamily.Monospace
}

private val LightColors = lightColorScheme(
    primary = Brand.Blue,
    onPrimary = Brand.OnBlue,
    secondary = Brand.BlueDeep,
    background = Brand.ChatBg,
    surface = Brand.Surface,
    onSurface = Brand.Ink,
    error = Brand.Danger,
)

@Composable
fun GibddEyewitnessTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}
