package com.dominotactico.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dominotactico.app.game.BoardLayout
import com.dominotactico.app.game.LayoutBranch
import com.dominotactico.app.game.LayoutDir
import com.dominotactico.app.model.*
import com.dominotactico.app.ui.theme.DominoColors
import kotlin.math.min

@Composable
fun BoardSnakeView(
    state: GameRoundState,
    selectedTile: DominoTile?,
    selectedTileValidSides: List<PlaySide>,
    coloredPips: Boolean,
    tileScaleMultiplier: Float,
    isSwapMode: Boolean,
    mustPassManually: Boolean,
    onPlayOnSide: (PlaySide) -> Unit,
    onPassTurn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val arenaShape = RoundedCornerShape(14.dp)
    val density = LocalDensity.current

    var userZoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    // Reset zoom when a brand-new round begins
    LaunchedEffect(state.seed, state.scenarioName, state.board.isEmpty()) {
        if (state.board.isEmpty()) {
            userZoom = 1f
            panX = 0f
            panY = 0f
        }
    }

    val canDropLeft = selectedTile != null && selectedTileValidSides.contains(PlaySide.LEFT)
    val canDropRight = selectedTile != null && selectedTileValidSides.contains(PlaySide.RIGHT)
    val canDropInitial = selectedTile != null && selectedTileValidSides.contains(PlaySide.INITIAL)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(arenaShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        DominoColors.FeltCenter,
                        DominoColors.FeltMid,
                        DominoColors.FeltDeep
                    )
                )
            )
            .border(1.5.dp, Color(0x4434D399), arenaShape)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        userZoom = 1f
                        panX = 0f
                        panY = 0f
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextZoom = (userZoom * zoom).coerceIn(1f, 3.2f)
                    if (nextZoom <= 1.02f) {
                        userZoom = 1f
                        panX = 0f
                        panY = 0f
                    } else {
                        val maxPanX = size.width * 0.55f * (nextZoom - 1f)
                        val maxPanY = size.height * 0.55f * (nextZoom - 1f)
                        userZoom = nextZoom
                        panX = (panX + pan.x).coerceIn(-maxPanX, maxPanX)
                        panY = (panY + pan.y).coerceIn(-maxPanY, maxPanY)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val arenaW = maxWidth
        val arenaH = maxHeight
        val isPortraitFlow = arenaH > arenaW * 1.05f

        LaunchedEffect(isPortraitFlow) {
            panX = 0f
            panY = 0f
        }

        val minDimDp = min(arenaW.value, arenaH.value)
        val tileShortDp: Dp = (minDimDp * 0.082f * tileScaleMultiplier)
            .coerceIn(17f, 28f).dp
        val tileShortPx = with(density) { tileShortDp.toPx() }
        val gapPx = with(density) { 3.dp.toPx() }

        val layout = remember(state.board, isPortraitFlow, tileShortPx) {
            BoardLayout.compute(
                board = state.board,
                isPortraitFlow = isPortraitFlow,
                tileShort = tileShortPx,
                gap = gapPx
            )
        }

        if (state.board.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                if (canDropInitial && selectedTile != null) {
                    Button(
                        onClick = { onPlayOnSide(PlaySide.INITIAL) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DominoColors.AmberAccent,
                            contentColor = DominoColors.TextDark
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Colocar [${selectedTile.a}|${selectedTile.b}]",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 46.dp, height = 74.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x44062A18))
                            .border(1.5.dp, Color(0x664ADE80), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.startingRule == StartingRule.DOUBLE_SIX) "6|6" else "?",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = DominoColors.AmberSoft
                        )
                    }
                    Text(
                        text = "Toca una ficha resaltada de ${state.currentTurn.shortName}",
                        fontSize = 12.sp,
                        color = DominoColors.TextPrimary.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (layout != null) {
            val availWPx = with(density) { (arenaW - 18.dp).coerceAtLeast(80.dp).toPx() }
            val availHPx = with(density) { (arenaH - 58.dp).coerceAtLeast(80.dp).toPx() }
            val baseFitScale = min(1f, min(availWPx / layout.totalW, availHPx / layout.totalH))
            val finalScale = baseFitScale * userZoom

            val stageW = with(density) { layout.totalW.toDp() }
            val stageH = with(density) { layout.totalH.toDp() }

            Box(
                modifier = Modifier
                    .padding(top = 24.dp, bottom = 8.dp)
                    .size(stageW, stageH)
                    .graphicsLayer {
                        scaleX = finalScale
                        scaleY = finalScale
                        translationX = panX
                        translationY = panY
                    }
            ) {
                layout.nodes.forEach { node ->
                    val leftPx = layout.totalW / 2f + (node.x - layout.midX) - node.w / 2f
                    val topPx = layout.totalH / 2f + (node.y - layout.midY) - node.h / 2f
                    val leftDp = with(density) { leftPx.toDp() }
                    val topDp = with(density) { topPx.toDp() }

                    val endAction: (() -> Unit)? = when {
                        node.isLeftEnd && canDropLeft -> ({ onPlayOnSide(PlaySide.LEFT) })
                        node.isRightEnd && canDropRight -> ({ onPlayOnSide(PlaySide.RIGHT) })
                        else -> null
                    }

                    val isEndDouble = node.placed.tile.isDouble && (node.isLeftEnd || node.isRightEnd)
                    val highlightFirst = isEndDouble ||
                        (node.isLeftEnd && (node.dir == LayoutDir.W || node.dir == LayoutDir.N || node.branch == LayoutBranch.CENTER)) ||
                        (node.isRightEnd && (node.dir == LayoutDir.W || node.dir == LayoutDir.N))
                    val highlightSecond = isEndDouble ||
                        (node.isRightEnd && (node.dir == LayoutDir.E || node.dir == LayoutDir.S || node.branch == LayoutBranch.CENTER)) ||
                        (node.isLeftEnd && (node.dir == LayoutDir.E || node.dir == LayoutDir.S))

                    Box(
                        modifier = Modifier.offset(x = leftDp, y = topDp)
                    ) {
                        DominoTileCanvas(
                            tile = node.placed.tile,
                            shortEdge = tileShortDp,
                            isHorizontal = node.isHorizontal,
                            firstPip = node.firstPip,
                            secondPip = node.secondPip,
                            coloredPips = coloredPips,
                            isLatestPlayed = node.isLatest,
                            highlightFirst = highlightFirst,
                            highlightSecond = highlightSecond,
                            onClick = endAction
                        )

                        // Micro play-order badge (1..28)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = (-3).dp, y = (-3).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        node.branch == LayoutBranch.CENTER -> DominoColors.AmberAccent
                                        node.isLatest -> DominoColors.EmeraldPlayable
                                        else -> Color(0xCC0D0A07)
                                    }
                                )
                                .border(
                                    0.6.dp,
                                    Color(0x44FFFFFF),
                                    RoundedCornerShape(3.dp)
                                )
                                .padding(horizontal = 2.5.dp, vertical = 0.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = node.playOrder.toString(),
                                fontSize = 7.sp,
                                lineHeight = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (node.branch == LayoutBranch.CENTER || node.isLatest) {
                                    DominoColors.TextDark
                                } else {
                                    DominoColors.TextPrimary
                                }
                            )
                        }
                    }
                }
            }

            // Compact top bar inside felt: open ends + progress + optional reset zoom
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xD9041B10))
                    .border(1.dp, Color(0x444ADE80), RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Puntas: ${state.leftEnd} / ${state.rightEnd} · ${state.board.size}/28",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DominoColors.TextPrimary
                )

                if (canDropLeft) {
                    Text(
                        text = "←${state.leftEnd}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.TextDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DominoColors.AmberAccent)
                            .clickable { onPlayOnSide(PlaySide.LEFT) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                if (canDropRight) {
                    Text(
                        text = "${state.rightEnd}→",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.TextDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DominoColors.EmeraldPlayable)
                            .clickable { onPlayOnSide(PlaySide.RIGHT) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                if (userZoom > 1.05f) {
                    Text(
                        text = "1x",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.AmberSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x55FFFFFF))
                            .clickable {
                                userZoom = 1f
                                panX = 0f
                                panY = 0f
                            }
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // Swap laboratory indicator
        if (isSwapMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xEB0C4A6E))
                    .border(1.dp, DominoColors.SkyRival, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Modo Intercambio: toca 2 fichas de manos distintas",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DominoColors.TextPrimary
                )
            }
        } else if (canDropLeft && canDropRight && selectedTile != null) {
            // Spacious thumb-friendly side picker when a tile fits both open ends
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xEE18100A))
                    .border(1.2.dp, DominoColors.AmberAccent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Elegir punta para [${selectedTile.a}|${selectedTile.b}]",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DominoColors.AmberSoft
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onPlayOnSide(PlaySide.LEFT) },
                        modifier = Modifier.heightIn(min = 40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DominoColors.AmberAccent,
                            contentColor = DominoColors.TextDark
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "← Izq (${state.leftEnd})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = { onPlayOnSide(PlaySide.RIGHT) },
                        modifier = Modifier.heightIn(min = 40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DominoColors.EmeraldPlayable,
                            contentColor = DominoColors.TextDark
                        ),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Der (${state.rightEnd}) →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else if (mustPassManually) {
            // Mandatory manual pass button in thumb reach inside bottom of arena
            Button(
                onClick = onPassTurn,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DominoColors.SkyRival,
                    contentColor = DominoColors.TextDark
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Pasar Turno (${state.currentTurn.shortName})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (state.lastCallout != null) {
            val c = state.lastCallout
            val toneColor = when (c.tone) {
                CalloutTone.GOLD -> DominoColors.AmberAccent
                CalloutTone.EMERALD -> DominoColors.EmeraldPlayable
                CalloutTone.SKY -> DominoColors.SkyRival
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xD9120B07))
                    .border(1.dp, toneColor, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = c.title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = toneColor
                )
                Text(
                    text = c.subtitle,
                    fontSize = 10.sp,
                    color = DominoColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
