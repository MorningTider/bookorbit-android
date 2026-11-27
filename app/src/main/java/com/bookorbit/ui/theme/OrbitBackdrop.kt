package com.bookorbit.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
internal fun OrbitBackdrop() {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val radius = size.width * .76f
        val center = Offset(size.width * 1.13f, size.height * .2f)
        drawCircle(accent.copy(alpha = .035f), radius * 1.35f, center)
        drawCircle(accent.copy(alpha = .09f), radius, center, style = Stroke(1.dp.toPx()))
        val angle = 2.04f
        drawCircle(
            accent.copy(alpha = .24f),
            3.dp.toPx(),
            Offset(
                center.x + kotlin.math.cos(angle) * radius,
                center.y + kotlin.math.sin(angle) * radius,
            ),
        )
        drawRect(
            Brush.verticalGradient(
                listOf(accent.copy(alpha = .025f), androidx.compose.ui.graphics.Color.Transparent)
            )
        )
    }
}
