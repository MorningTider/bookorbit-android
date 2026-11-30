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
internal fun OrbitBackdrop(
    finish: com.bookorbit.core.settings.AppFinish = com.bookorbit.core.settings.AppFinish.ORBIT
) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        if (finish.isReferenceFinish) {
            val center = Offset(size.width * 1.04f, size.height * .18f)
            drawCircle(
                accent.copy(alpha = .045f),
                size.width * .68f,
                center,
                style = Stroke(.6.dp.toPx()),
            )
            drawCircle(
                accent.copy(alpha = .025f),
                size.width * .9f,
                center,
                style = Stroke(.6.dp.toPx()),
            )
            drawRect(
                Brush.radialGradient(
                    listOf(
                        accent.copy(alpha = .025f),
                        androidx.compose.ui.graphics.Color.Transparent,
                    ),
                    center,
                    size.width,
                )
            )
            return@Canvas
        }
        when (finish) {
            com.bookorbit.core.settings.AppFinish.PAPER -> {
                val line = accent.copy(alpha = .045f)
                var y = 32.dp.toPx()
                while (y < size.height) {
                    drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    y += 32.dp.toPx()
                }
                return@Canvas
            }
            com.bookorbit.core.settings.AppFinish.FOREST -> {
                drawCircle(
                    accent.copy(alpha = .055f),
                    size.width * .8f,
                    Offset(size.width * 1.1f, size.height * .85f),
                )
                drawCircle(
                    accent.copy(alpha = .03f),
                    size.width * .7f,
                    Offset(-size.width * .35f, size.height * .15f),
                )
                return@Canvas
            }
            com.bookorbit.core.settings.AppFinish.MIDNIGHT -> {
                repeat(32) { i ->
                    drawCircle(
                        accent.copy(alpha = .14f),
                        if (i % 4 == 0) 1.5.dp.toPx() else .75.dp.toPx(),
                        Offset(
                            size.width * ((i * 37 % 101) / 101f),
                            size.height * ((i * 23 % 97) / 97f),
                        ),
                    )
                }
                return@Canvas
            }
            else -> Unit
        }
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
