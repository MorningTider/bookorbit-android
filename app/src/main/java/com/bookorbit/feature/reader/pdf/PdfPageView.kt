package com.bookorbit.feature.reader.pdf

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity

/**
 * Renders a single PDF page [index] at the width chosen by [settings], drawing search highlights
 * and forwarding taps on links / long-press to copy. Bitmaps are produced off the main thread by
 * [PdfRenderCore]; a white aspect-ratio placeholder shows until the bitmap arrives.
 */
@Composable
fun PdfPageView(
    core: PdfRenderCore,
    index: Int,
    baseWidthPx: Int,
    containerHeightPx: Int,
    settings: PdfReaderSettings,
    highlights: List<RectF>,
    activeHighlight: RectF?,
    onLink: (PdfLink) -> Unit,
    onLongPress: (Int) -> Unit,
    onToggleZoom: () -> Unit,
    modifier: Modifier = Modifier,
    annotations: List<com.bookorbit.core.model.BookAnnotation> = emptyList(),
    annotationMode: Boolean = false,
    onAnnotate: (Int, RectF) -> Unit = { _, _ -> },
) {
    val density = LocalDensity.current
    var start by remember { mutableStateOf<Offset?>(null) }
    var end by remember { mutableStateOf<Offset?>(null) }

    val pageSize by
        produceState(PdfRenderCore.PageSize(1, 1), core, index) { value = core.pageSize(index) }
    val renderWidth =
        PdfLayout.renderWidthPx(
            pageSize.width,
            pageSize.height,
            baseWidthPx,
            containerHeightPx,
            settings,
        )
    val rotation = settings.rotation

    val bitmap by
        produceState<Bitmap?>(null, core, index, renderWidth, rotation) {
            value = null
            value = core.renderPage(index, renderWidth, rotation)
        }

    val links by
        produceState<List<PdfLink>>(emptyList(), core, index, settings.hasTextLayer()) {
            value = if (settings.hasTextLayer()) core.pageLinks(index) else emptyList()
        }

    val (dispWpx, dispHpx) =
        PdfLayout.displayedSize(pageSize.width, pageSize.height, renderWidth, rotation)
    val widthDp = with(density) { dispWpx.toDp() }
    val heightDp = with(density) { dispHpx.toDp() }

    Box(
        modifier =
            modifier
                .size(widthDp, heightDp)
                .background(Color.White)
                .pointerInput(annotationMode, dispWpx, dispHpx, rotation) {
                    if (annotationMode)
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            start = down.position
                            end = down.position
                            down.consume()
                            try {
                                var pressed = true
                                while (pressed) {
                                    val change =
                                        awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                            ?: break
                                    end = change.position
                                    pressed = change.pressed
                                    change.consume()
                                }
                                val a = start
                                val b = end
                                if (a != null && b != null && pageSize.width > 1) {
                                    val rect =
                                        RectF(
                                            minOf(a.x, b.x),
                                            minOf(a.y, b.y),
                                            maxOf(a.x, b.x),
                                            maxOf(a.y, b.y),
                                        )
                                    val inverse = android.graphics.Matrix()
                                    if (
                                        PdfRenderCore.displayMatrix(
                                                pageSize.width,
                                                pageSize.height,
                                                renderWidth,
                                                rotation,
                                            )
                                            .invert(inverse)
                                    ) {
                                        inverse.mapRect(rect)
                                        if (
                                            rect.intersect(
                                                0f,
                                                0f,
                                                pageSize.width.toFloat(),
                                                pageSize.height.toFloat(),
                                            ) && rect.width() > 1 && rect.height() > 1
                                        )
                                            onAnnotate(index, rect)
                                    }
                                }
                            } finally {
                                start = null
                                end = null
                            }
                        }
                }
                .pointerInput(links, dispWpx, dispHpx, annotationMode) {
                    if (!annotationMode)
                        detectTapGestures(
                            onLongPress = { onLongPress(index) },
                            onDoubleTap = { onToggleZoom() },
                            onTap = { offset ->
                                hitLink(links, offset, pageSize, renderWidth, rotation)?.let(onLink)
                            },
                        )
                }
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (
            highlights.isNotEmpty() ||
                activeHighlight != null ||
                annotations.isNotEmpty() ||
                start != null
        ) {
            // The bitmap fills the box width 1:1, so bitmap px == this DrawScope's px (device px).
            Canvas(modifier = Modifier.size(widthDp, heightDp)) {
                annotations.forEach { annotation ->
                    val color =
                        when (annotation.color.lowercase()) {
                            "green",
                            "#4ade80" -> Color(0x554ADE80)
                            "blue",
                            "#38bdf8" -> Color(0x5538BDF8)
                            "pink",
                            "#f472b6" -> Color(0x55F472B6)
                            "orange",
                            "#fb923c" -> Color(0x55FB923C)
                            else -> Color(0x55FACC15)
                        }
                    annotation.pdf?.rects?.forEach { r ->
                        drawHighlight(
                            RectF(
                                r.x.toFloat(),
                                r.y.toFloat(),
                                (r.x + r.width).toFloat(),
                                (r.y + r.height).toFloat(),
                            ),
                            pageSize,
                            renderWidth,
                            rotation,
                            color,
                        )
                    }
                }
                val a = start
                val b = end
                if (a != null && b != null)
                    drawRect(
                        Color(0x6638BDF8),
                        Offset(minOf(a.x, b.x), minOf(a.y, b.y)),
                        Size(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y)),
                    )
                highlights.forEach { r ->
                    drawHighlight(r, pageSize, renderWidth, rotation, Color(0x55FFEB3B))
                }
                activeHighlight?.let { r ->
                    drawHighlight(r, pageSize, renderWidth, rotation, Color(0x88FF9800))
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHighlight(
    pageRect: RectF,
    pageSize: PdfRenderCore.PageSize,
    renderWidth: Int,
    rotation: Int,
    color: Color,
) {
    val px =
        PdfRenderCore.mapPageRect(pageRect, pageSize.width, pageSize.height, renderWidth, rotation)
    drawRect(color = color, topLeft = Offset(px.left, px.top), size = Size(px.width(), px.height()))
}

private fun hitLink(
    links: List<PdfLink>,
    tap: Offset,
    pageSize: PdfRenderCore.PageSize,
    renderWidth: Int,
    rotation: Int,
): PdfLink? {
    // tap is in composable px (device px); link page-rects map into the same 1:1 px space.
    return links.firstOrNull { link ->
        link.rects.any { r ->
            val px =
                PdfRenderCore.mapPageRect(r, pageSize.width, pageSize.height, renderWidth, rotation)
            tap.x >= px.left && tap.x <= px.right && tap.y >= px.top && tap.y <= px.bottom
        }
    }
}

private fun PdfReaderSettings.hasTextLayer(): Boolean = android.os.Build.VERSION.SDK_INT >= 35
