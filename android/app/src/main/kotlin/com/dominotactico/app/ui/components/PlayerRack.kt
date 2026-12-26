package com.dominotactico.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.model.*
import com.dominotactico.app.ui.theme.DominoColors

@Composable
fun HorizontalPlayerRack(
    seat: Seat,
    tiles: List<DominoTile>,
    isActiveTurn: Boolean,
    isFaceDown: Boolean,
    isSwapMode: Boolean,
    swapPick: SwapPick?,
    selectedTileId: String?,
    bestHintTileId: String?,
    legalOptionsById: Map<String, LegalTileOption>,
    coloredPips: Boolean,
    tileShort: Dp,
    canInteract: Boolean,
    onTileClick: (Seat, DominoTile) -> Unit,
    onPlaySide: (PlaySide) -> Unit,
    modifier: Modifier = Modifier
) {
    val teamColor = if (seat.team == Team.NS) DominoColors.AmberAccent else DominoColors.SkyRival
    val pipsTotal = DominoRules.countHandPips(tiles)
    val rackShape = RoundedCornerShape(12.dp)
    val borderColor = when {
        isActiveTurn -> DominoColors.EmeraldPlayable
        isSwapMode -> DominoColors.SkyRival.copy(alpha = 0.7f)
        else -> DominoColors.WoodBorder
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rackShape)
            .background(if (isActiveTurn) Color(0xE8241911) else Color(0xCC191009))
            .border(if (isActiveTurn) 1.5.dp else 1.dp, borderColor, rackShape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Seat metadata column (compact, no pill clutter)
        Column(
            modifier = Modifier.width(56.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(teamColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = seat.compactCode,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.TextDark
                    )
                }
                Text(
                    text = seat.shortName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DominoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = buildString {
                    if (!isFaceDown) append("${pipsTotal}p")
                    else append("${tiles.size}f")
                    if (isActiveTurn) append(" · TURNO")
                },
                fontSize = 9.sp,
                fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.Normal,
                color = if (isActiveTurn) DominoColors.EmeraldPlayable else DominoColors.TextMuted,
                maxLines = 1
            )
        }

        // Scrollable single row of tiles (never clips on narrow screens)
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tiles.isEmpty()) {
                Text(
                    text = "Sin fichas",
                    fontSize = 10.sp,
                    color = DominoColors.TextMuted
                )
            } else {
                tiles.forEach { tile ->
                    val legal = legalOptionsById[tile.id]
                    val isPlayable = !isSwapMode && isActiveTurn && canInteract && legal != null
                    val isSelected = !isSwapMode && isActiveTurn && selectedTileId == tile.id
                    val isSwapPicked = isSwapMode && swapPick?.seat == seat && swapPick.tileId == tile.id
                    val isBest = isPlayable && bestHintTileId == tile.id
                    val showDual = isSelected && legal != null && legal.validSides.size == 2

                    DominoTileCanvas(
                        tile = tile,
                        shortEdge = tileShort,
                        isHorizontal = false,
                        faceDown = isFaceDown,
                        coloredPips = coloredPips,
                        isPlayable = isPlayable,
                        isSelected = isSelected,
                        isSwapPicked = isSwapPicked,
                        isBestHint = isBest,
                        showDualSidePicker = showDual,
                        onPlaySide = { side -> onPlaySide(side) },
                        onClick = if (isSwapMode || isPlayable) {
                            { onTileClick(seat, tile) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun VerticalPlayerRack(
    seat: Seat,
    tiles: List<DominoTile>,
    isActiveTurn: Boolean,
    isFaceDown: Boolean,
    isSwapMode: Boolean,
    swapPick: SwapPick?,
    selectedTileId: String?,
    bestHintTileId: String?,
    legalOptionsById: Map<String, LegalTileOption>,
    coloredPips: Boolean,
    tileShort: Dp,
    canInteract: Boolean,
    onTileClick: (Seat, DominoTile) -> Unit,
    onPlaySide: (PlaySide) -> Unit,
    modifier: Modifier = Modifier
) {
    val teamColor = if (seat.team == Team.NS) DominoColors.AmberAccent else DominoColors.SkyRival
    val pipsTotal = DominoRules.countHandPips(tiles)
    val rackShape = RoundedCornerShape(10.dp)
    val borderColor = when {
        isActiveTurn -> DominoColors.EmeraldPlayable
        isSwapMode -> DominoColors.SkyRival.copy(alpha = 0.7f)
        else -> DominoColors.WoodBorder
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(tileShort * 2 + 12.dp)
            .clip(rackShape)
            .background(if (isActiveTurn) Color(0xE8241911) else Color(0xCC191009))
            .border(if (isActiveTurn) 1.5.dp else 1.dp, borderColor, rackShape)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(teamColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = seat.compactCode,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = DominoColors.TextDark
                )
            }
            Text(
                text = if (isFaceDown) "${tiles.size}f" else "${pipsTotal}p",
                fontSize = 9.sp,
                color = if (isActiveTurn) DominoColors.EmeraldPlayable else DominoColors.TextMuted,
                fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
            if (isActiveTurn) {
                Text(
                    text = "TURNO",
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    color = DominoColors.EmeraldPlayable,
                    maxLines = 1
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (tiles.isEmpty()) {
                Text(
                    text = "—",
                    fontSize = 10.sp,
                    color = DominoColors.TextMuted
                )
            } else {
                tiles.forEach { tile ->
                    val legal = legalOptionsById[tile.id]
                    val isPlayable = !isSwapMode && isActiveTurn && canInteract && legal != null
                    val isSelected = !isSwapMode && isActiveTurn && selectedTileId == tile.id
                    val isSwapPicked = isSwapMode && swapPick?.seat == seat && swapPick.tileId == tile.id
                    val isBest = isPlayable && bestHintTileId == tile.id
                    val showDual = isSelected && legal != null && legal.validSides.size == 2

                    DominoTileCanvas(
                        tile = tile,
                        shortEdge = tileShort,
                        isHorizontal = true,
                        faceDown = isFaceDown,
                        coloredPips = coloredPips,
                        isPlayable = isPlayable,
                        isSelected = isSelected,
                        isSwapPicked = isSwapPicked,
                        isBestHint = isBest,
                        showDualSidePicker = showDual,
                        onPlaySide = { side -> onPlaySide(side) },
                        onClick = if (isSwapMode || isPlayable) {
                            { onTileClick(seat, tile) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}
