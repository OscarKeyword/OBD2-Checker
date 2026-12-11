package com.obdinspector.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Barra de desplazamiento fina integrada en el diseño: sin carril, solo un indicador
 * redondeado y semitransparente en el borde derecho. Solo aparece si hay contenido que desplazar.
 *
 * Uso: colócala ANTES de verticalScroll en la cadena de modificadores, para que se dibuje
 * sobre la zona visible y no se desplace con el contenido:
 *   Modifier.fillMaxSize().verticalScrollbar(scroll).verticalScroll(scroll)
 */
fun Modifier.verticalScrollbar(
    state: ScrollState,
    color: Color = Color.White.copy(alpha = 0.22f),
    width: Dp = 3.dp,
    endPadding: Dp = 3.dp,
): Modifier = drawWithContent {
    drawContent()
    val max = state.maxValue
    if (max <= 0 || max == Int.MAX_VALUE) return@drawWithContent

    val viewport = size.height
    val margin = 6.dp.toPx()
    val track = viewport - 2 * margin
    val thumb = (track * viewport / (viewport + max)).coerceAtLeast(28.dp.toPx())
    val y = margin + (track - thumb) * state.value / max
    val w = width.toPx()

    drawRoundRect(
        color = color,
        topLeft = Offset(size.width - w - endPadding.toPx(), y),
        size = Size(w, thumb),
        cornerRadius = CornerRadius(w / 2, w / 2),
    )
}
