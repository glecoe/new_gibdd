package com.gibdd.eyewitness.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.gibdd.eyewitness.ui.theme.Brand

/**
 * Стилизованная «карта» как в концепте — сетка с дорогами и синим маркером.
 * Реальная карта (OpenStreetMap) живёт в приложении инспектора; у очевидца
 * это лёгкая декорация без зависимостей.
 */
@Composable
fun MapArt(
    modifier: Modifier = Modifier,
    grid: Color = Color(0xFFE5EAF1),
    road: Color = Color(0xFFDCE3EC),
    bg: Color = Color(0xFFF4F6F9),
    showPin: Boolean = true,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(bg)
        val step = 26f
        var x = 0f
        while (x < size.width) {
            drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
            y += step
        }
        // диагональная «дорога»
        rotate(degrees = -13f, pivot = Offset(size.width / 2, size.height * 0.62f)) {
            drawRect(
                road,
                topLeft = Offset(-size.width * 0.1f, size.height * 0.6f),
                size = androidx.compose.ui.geometry.Size(size.width * 1.2f, 9f),
            )
        }
        // вертикальная «улица»
        drawRect(
            road,
            topLeft = Offset(size.width * 0.3f, 0f),
            size = androidx.compose.ui.geometry.Size(8f, size.height),
        )
        if (showPin) {
            val c = Offset(size.width / 2, size.height * 0.48f)
            drawCircle(Color.White, radius = 11f, center = c)
            drawCircle(Brand.Blue, radius = 7f, center = c)
        }
    }
}
