package com.dominotactico.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dominotactico.app.model.DominoTile
import com.dominotactico.app.model.PlaySide
import com.dominotactico.app.ui.theme.DominoColors

private fun pipOffsets(pip: Int): List<Pair<Float, Float>> = when (pip) {
    1 -> listOf(0.50f to 0.50f)
    2 -> listOf(0.26f to 0.26f, 0.74f to 0.74f)
    3 -> listOf(0.24f to 0.24f, 0.50f to 0.50f, 0.76f to 0.76f)
    4 -> listOf(0.26f to 0.26f, 0.74f to 0.26f, 0.26f to 0.74f, 0.74f to 0.74f)
    5 -> listOf(
        0.24f to 0.24f,
        0.76f to 0.24f,
        0.50f to 0.50f,
        0.24f to 0.76f,
        0.76f to 0.76f
    )
    6 -> listOf(
        0.28f to 0.22f,
        0.72f to 0.22f,
        0.28f to 0.50f,
        0.72f to 0.50f,
        0.28f to 0.78f,
        0.72f to 0.78f
    )
    else -> emptyList()
}

@Composable
fun DominoTileCanvas(
    tile: DominoTile,
    shortEdge: Dp,
    isHorizontal: Boolean = false,
    firstPip: Int = tile.a,
    secondPip: Int = tile.b,
    faceDown: Boolean = false,
    coloredPips: Boolean = true,
    isPlayable: Boolean = false,
    isSelected: Boolean = false,
    isSwapPicked: Boolean = false,
    isBestHint: Boolean = false,
    isLatestPlayed: Boolean = false,
    highlightFirst: Boolean = false,
    highlightSecond: Boolean = false,
    showDualSidePicker: Boolean = false,
    onPlaySide: ((PlaySide) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val width = if (isHorizontal) shortEdge * 2 else shortEdge
    val height = if (isHorizontal) shortEdge else shortEdge * 2

    val scale by animateFloatAsState(
        targetValue = when {
            isSelected || isSwapPicked -> 1.07f
            isLatestPlayed -> 1.03f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 140),
        label = "tileScale"
    )

    val borderColor = when {
        isSwapPicked -> DominoColors.SkyRival
        isSelected -> DominoColors.AmberAccent
        isLatestPlayed -> DominoColors.AmberSoft
        isPlayable -> DominoColors.EmeraldPlayable
        else -> Color(0xFFB5A383)
    }

    val borderWidth = if (isSelected || isSwapPicked || isPlayable || isLatestPlayed) 1.8.dp else 0.9.dp
    val cornerRadiusDp = (shortEdge.value * 0.20f).coerceIn(3.5f, 7f).dp
    val shape = RoundedCornerShape(cornerRadiusDp)
    val a11yDesc = if (faceDown) {
        "Ficha oculta"
    } else {
        buildString {
            append("Ficha $firstPip-$secondPip")
            if (isPlayable) append(", jugable")
            if (isBestHint) append(", recomendada")
        }
    }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (isSelected || isPlayable) 10f else 4f
                this.shape = shape
                clip = false
            }
            .semantics { contentDescription = a11yDesc }
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (isSelected) 6.dp else 2.dp,
                    shape = shape,
                    clip = false
                )
                .clip(shape)
                .border(borderWidth, borderColor, shape)
        ) {
            val cr = CornerRadius(size.minDimension * 0.20f, size.minDimension * 0.20f)

            if (faceDown) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(DominoColors.IvoryBackTop, DominoColors.IvoryBackBottom)
                    ),
                    cornerRadius = cr
                )
                val pad = size.minDimension * 0.14f
                drawRoundRect(
                    color = Color(0x558B7350),
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2f, size.height - pad * 2f),
                    cornerRadius = CornerRadius(cr.x * 0.65f, cr.y * 0.65f),
                    style = Stroke(width = 1.2f)
                )
                drawCircle(
                    color = Color(0x66A16207),
                    radius = size.minDimension * 0.10f,
                    center = Offset(size.width / 2f, size.height / 2f)
                )
                return@Canvas
            }

            // Ivory surface gradient
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        if (isSelected || isLatestPlayed) Color(0xFFFFFFFF) else DominoColors.IvoryTop,
                        if (isPlayable) Color(0xFFF6EEDB) else DominoColors.IvoryBottom
                    )
                ),
                cornerRadius = cr
            )

            // Bottom/side bevel tint for tactile depth
            val rimH = (size.minDimension * 0.08f).coerceAtLeast(1.5f)
            drawRoundRect(
                color = Color(0x337D694D),
                topLeft = Offset(0f, size.height - rimH),
                size = Size(size.width, rimH),
                cornerRadius = cr
            )

            // Open-end highlight tint on matching half
            val halfW = if (isHorizontal) size.width / 2f else size.width
            val halfH = if (isHorizontal) size.height else size.height / 2f
            if (highlightFirst) {
                drawRect(
                    color = Color(0x52F59E0B),
                    topLeft = Offset.Zero,
                    size = Size(halfW, halfH)
                )
            }
            if (highlightSecond) {
                drawRect(
                    color = Color(0x52F59E0B),
                    topLeft = if (isHorizontal) Offset(halfW, 0f) else Offset(0f, halfH),
                    size = Size(halfW, halfH)
                )
            }

            // Center divider line
            val divPad = size.minDimension * 0.12f
            if (isHorizontal) {
                drawLine(
                    color = DominoColors.TileDivider,
                    start = Offset(size.width / 2f, divPad),
                    end = Offset(size.width / 2f, size.height - divPad),
                    strokeWidth = (size.minDimension * 0.055f).coerceAtLeast(1.2f)
                )
            } else {
                drawLine(
                    color = DominoColors.TileDivider,
                    start = Offset(divPad, size.height / 2f),
                    end = Offset(size.width - divPad, size.height / 2f),
                    strokeWidth = (size.minDimension * 0.055f).coerceAtLeast(1.2f)
                )
            }

            // Metallic brass spinner pin
            val pinR = (size.minDimension * 0.068f).coerceIn(1.2f, 3.2f)
            drawCircle(
                color = DominoColors.BrassPin,
                radius = pinR,
                center = Offset(size.width / 2f, size.height / 2f)
            )
            drawCircle(
                color = Color(0xCCFEF3C7),
                radius = pinR * 0.38f,
                center = Offset(size.width / 2f - pinR * 0.28f, size.height / 2f - pinR * 0.28f)
            )

            // Draw pips in both halves
            val pipR = (minOf(halfW, halfH) * 0.095f).coerceAtLeast(1.2f)
            fun drawHalfPips(pip: Int, originX: Float, originY: Float) {
                val color = DominoColors.pipColor(pip, coloredPips)
                val raw = pipOffsets(pip)
                for ((rx, ry) in raw) {
                    val px = originX + (if (isHorizontal) ry * halfW else rx * halfW)
                    val py = originY + (if (isHorizontal) (1f - rx) * halfH else ry * halfH)
                    drawCircle(
                        color = Color(0x28000000),
                        radius = pipR * 1.08f,
                        center = Offset(px, py + pipR * 0.2f)
                    )
                    drawCircle(
                        color = color,
                        radius = pipR,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = Color(0x55FFFFFF),
                        radius = pipR * 0.26f,
                        center = Offset(px - pipR * 0.25f, py - pipR * 0.25f)
                    )
                }
            }

            drawHalfPips(firstPip, 0f, 0f)
            if (isHorizontal) {
                drawHalfPips(secondPip, halfW, 0f)
            } else {
                drawHalfPips(secondPip, 0f, halfH)
            }
        }

        // Subtle gold star dot for best tactical move
        if (isBestHint && !showDualSidePicker && !faceDown) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(DominoColors.AmberAccent)
                    .border(0.8.dp, DominoColors.WoodDeep, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "★",
                    color = DominoColors.TextDark,
                    fontSize = 7.sp,
                    lineHeight = 7.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Compact inline side chooser when tile matches both open ends
        if (showDualSidePicker && onPlaySide != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(1.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xEE18100A))
                    .border(1.dp, DominoColors.AmberAccent, RoundedCornerShape(4.dp))
                    .padding(1.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(DominoColors.AmberAccent)
                        .clickable { onPlaySide(PlaySide.LEFT) }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "←Izq",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.TextDark
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(DominoColors.EmeraldPlayable)
                        .clickable { onPlaySide(PlaySide.RIGHT) }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Der→",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.TextDark
                    )
                }
            }
        }
    }
}
