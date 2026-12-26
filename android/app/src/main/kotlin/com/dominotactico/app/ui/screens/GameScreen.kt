package com.dominotactico.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.model.*
import com.dominotactico.app.ui.components.BoardSnakeView
import com.dominotactico.app.ui.components.HorizontalPlayerRack
import com.dominotactico.app.ui.components.TacticalPanelContent
import com.dominotactico.app.ui.components.VerticalPlayerRack
import com.dominotactico.app.ui.theme.DominoColors
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    uiState: DominoUiState,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onTileTapped: (Seat, DominoTile) -> Unit,
    onPlayTile: (String, PlaySide) -> Unit,
    onPlayOnSide: (PlaySide) -> Unit,
    onPassTurn: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSwapMode: () -> Unit,
    onCycleTileScale: () -> Unit,
    onToggleDrawer: (Boolean?, TacticalTab?) -> Unit,
    onSetDrawerTab: (TacticalTab) -> Unit,
    onJumpToHistory: (Int) -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onDismissOutcome: () -> Unit,
    onNextRound: (Boolean) -> Unit,
    onGoHome: () -> Unit
) {
    val state = uiState.currentState ?: return
    val prefs = uiState.preferences

    val legalMoves = remember(state) { DominoRules.getLegalMovesForCurrentTurn(state) }
    val legalById = remember(legalMoves) { legalMoves.associateBy { it.tile.id } }
    val hints = remember(state) { DominoRules.evaluateTacticalMoves(state) }
    val suitStats = remember(state) { DominoRules.computeSuitStats(state) }
    val bestHintTileId = hints.firstOrNull()?.tile?.id

    val selectedTile = remember(uiState.selectedTileId, state) {
        if (uiState.selectedTileId == null) null
        else state.hands[state.currentTurn]?.find { it.id == uiState.selectedTileId }
    }
    val selectedSides = remember(selectedTile, legalById) {
        selectedTile?.let { legalById[it.id]?.validSides }.orEmpty()
    }

    val humanControlsTurn = state.mode == GameMode.SOLO_4HANDS || state.currentTurn == Seat.SOUTH
    val mustPassManually = !uiState.swapMode &&
        state.outcome == null &&
        humanControlsTurn &&
        legalMoves.isEmpty()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DominoColors.WoodDeep)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isLandscape = maxWidth > maxHeight
        val scaleMult = prefs.tileScaleMode.multiplier
        val nsShortDp = (min(maxWidth.value / 17.5f, maxHeight.value / 20f) * scaleMult)
            .coerceIn(16f, 29f).dp
        val ewShortDp = (min(maxWidth.value / 23f, maxHeight.value / 21f) * scaleMult)
            .coerceIn(14f, 24f).dp

        val isBotHandHidden: (Seat) -> Boolean = { seat ->
            state.mode == GameMode.BOTS &&
                seat != Seat.SOUTH &&
                !prefs.revealBotHands &&
                !uiState.swapMode &&
                state.outcome == null
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Top Action Bar (ONLY active controls + score)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DominoColors.WoodDark)
                    .border(0.5.dp, DominoColors.WoodBorder)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Live Scoreboard NS vs EW
                Column(modifier = Modifier.padding(end = 4.dp)) {
                    Text(
                        text = "S/N ${uiState.sessionScore.ns} - ${uiState.sessionScore.ew} E/O",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.AmberSoft,
                        maxLines = 1
                    )
                    Text(
                        text = "${state.mode.title} · Meta ${state.rules.targetScore}",
                        fontSize = 9.sp,
                        color = DominoColors.TextMuted,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                ToolbarIconButton(
                    label = "↶",
                    enabled = uiState.canUndo,
                    active = false,
                    onClick = onUndo
                )
                ToolbarIconButton(
                    label = "↷",
                    enabled = uiState.canRedo,
                    active = false,
                    onClick = onRedo
                )
                ToolbarIconButton(
                    label = "⇄",
                    enabled = true,
                    active = uiState.swapMode,
                    onClick = onToggleSwapMode
                )
                ToolbarIconButton(
                    label = prefs.tileScaleMode.label.take(4),
                    enabled = true,
                    active = prefs.tileScaleMode != TileScaleMode.AUTO,
                    onClick = onCycleTileScale
                )
                ToolbarIconButton(
                    label = "Táctico",
                    enabled = true,
                    active = uiState.drawerOpen,
                    onClick = { onToggleDrawer(null, null) }
                )
                ToolbarIconButton(
                    label = "☰",
                    enabled = true,
                    active = uiState.paused,
                    onClick = { onSetPaused(true) }
                )
            }

            // Main Table Area + optional docked landscape tactical panel
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // NORTH Rack
                    HorizontalPlayerRack(
                        seat = Seat.NORTH,
                        tiles = state.hands[Seat.NORTH].orEmpty(),
                        isActiveTurn = state.currentTurn == Seat.NORTH && state.outcome == null,
                        isFaceDown = isBotHandHidden(Seat.NORTH),
                        isSwapMode = uiState.swapMode,
                        swapPick = uiState.swapPick,
                        selectedTileId = uiState.selectedTileId,
                        bestHintTileId = bestHintTileId,
                        legalOptionsById = legalById,
                        coloredPips = prefs.coloredPips,
                        tileShort = nsShortDp,
                        canInteract = state.mode == GameMode.SOLO_4HANDS,
                        onTileClick = onTileTapped,
                        onPlaySide = { side ->
                            selectedTile?.let { onPlayOnSide(side) }
                        }
                    )

                    // Middle row: WEST Rack | Central Felt Board | EAST Rack
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        VerticalPlayerRack(
                            seat = Seat.WEST,
                            tiles = state.hands[Seat.WEST].orEmpty(),
                            isActiveTurn = state.currentTurn == Seat.WEST && state.outcome == null,
                            isFaceDown = isBotHandHidden(Seat.WEST),
                            isSwapMode = uiState.swapMode,
                            swapPick = uiState.swapPick,
                            selectedTileId = uiState.selectedTileId,
                            bestHintTileId = bestHintTileId,
                            legalOptionsById = legalById,
                            coloredPips = prefs.coloredPips,
                            tileShort = ewShortDp,
                            canInteract = state.mode == GameMode.SOLO_4HANDS,
                            onTileClick = onTileTapped,
                            onPlaySide = { side ->
                                selectedTile?.let { onPlayOnSide(side) }
                            }
                        )

                        BoardSnakeView(
                            state = state,
                            selectedTile = selectedTile,
                            selectedTileValidSides = selectedSides,
                            coloredPips = prefs.coloredPips,
                            tileScaleMultiplier = scaleMult,
                            isSwapMode = uiState.swapMode,
                            mustPassManually = mustPassManually,
                            onPlayOnSide = onPlayOnSide,
                            onPassTurn = onPassTurn,
                            modifier = Modifier.weight(1f)
                        )

                        VerticalPlayerRack(
                            seat = Seat.EAST,
                            tiles = state.hands[Seat.EAST].orEmpty(),
                            isActiveTurn = state.currentTurn == Seat.EAST && state.outcome == null,
                            isFaceDown = isBotHandHidden(Seat.EAST),
                            isSwapMode = uiState.swapMode,
                            swapPick = uiState.swapPick,
                            selectedTileId = uiState.selectedTileId,
                            bestHintTileId = bestHintTileId,
                            legalOptionsById = legalById,
                            coloredPips = prefs.coloredPips,
                            tileShort = ewShortDp,
                            canInteract = state.mode == GameMode.SOLO_4HANDS,
                            onTileClick = onTileTapped,
                            onPlaySide = { side ->
                                selectedTile?.let { onPlayOnSide(side) }
                            }
                        )
                    }

                    // SOUTH Rack (primary user hand in thumb zone)
                    HorizontalPlayerRack(
                        seat = Seat.SOUTH,
                        tiles = state.hands[Seat.SOUTH].orEmpty(),
                        isActiveTurn = state.currentTurn == Seat.SOUTH && state.outcome == null,
                        isFaceDown = false,
                        isSwapMode = uiState.swapMode,
                        swapPick = uiState.swapPick,
                        selectedTileId = uiState.selectedTileId,
                        bestHintTileId = bestHintTileId,
                        legalOptionsById = legalById,
                        coloredPips = prefs.coloredPips,
                        tileShort = nsShortDp,
                        canInteract = true,
                        onTileClick = onTileTapped,
                        onPlaySide = { side ->
                            selectedTile?.let { onPlayOnSide(side) }
                        }
                    )
                }

                // In landscape, dock the tactical panel cleanly on the right side
                if (isLandscape && uiState.drawerOpen) {
                    Box(
                        modifier = Modifier
                            .width(300.dp)
                            .fillMaxHeight()
                            .border(1.dp, DominoColors.WoodBorder)
                    ) {
                        TacticalPanelContent(
                            state = state,
                            hints = hints,
                            suitStats = suitStats,
                            activeTab = uiState.drawerTab,
                            onTabChange = onSetDrawerTab,
                            onExecuteHint = { tileId, side ->
                                onPlayTile(tileId, side)
                            },
                            onJumpToHistory = onJumpToHistory,
                            onClose = { onToggleDrawer(false, null) }
                        )
                    }
                }
            }
        }

        // In portrait, show Tactical Panel as a smooth native ModalBottomSheet
        if (!isLandscape && uiState.drawerOpen) {
            ModalBottomSheet(
                onDismissRequest = { onToggleDrawer(false, null) },
                containerColor = DominoColors.WoodDark,
                contentColor = DominoColors.TextPrimary
            ) {
                Box(modifier = Modifier.heightIn(max = 520.dp)) {
                    TacticalPanelContent(
                        state = state,
                        hints = hints,
                        suitStats = suitStats,
                        activeTab = uiState.drawerTab,
                        onTabChange = onSetDrawerTab,
                        onExecuteHint = { tileId, side ->
                            onPlayTile(tileId, side)
                        },
                        onJumpToHistory = onJumpToHistory,
                        onClose = { onToggleDrawer(false, null) }
                    )
                }
            }
        }

        // Pause / Settings Dialog (only real active toggles)
        if (uiState.paused) {
            Dialog(onDismissRequest = { onSetPaused(false) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DominoColors.WoodDark)
                        .border(1.5.dp, DominoColors.WoodHighlight, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pausa y Ajustes",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.AmberSoft
                    )

                    SettingSwitchRow(
                        label = "Sonido",
                        checked = prefs.soundEnabled,
                        onToggle = { onUpdatePreferences { p -> p.copy(soundEnabled = !p.soundEnabled) } }
                    )
                    SettingSwitchRow(
                        label = "Vibración háptica",
                        checked = prefs.hapticsEnabled,
                        onToggle = { onUpdatePreferences { p -> p.copy(hapticsEnabled = !p.hapticsEnabled) } }
                    )
                    SettingSwitchRow(
                        label = "Pintas a color",
                        checked = prefs.coloredPips,
                        onToggle = { onUpdatePreferences { p -> p.copy(coloredPips = !p.coloredPips) } }
                    )
                    if (state.mode == GameMode.BOTS) {
                        SettingSwitchRow(
                            label = "Mostrar manos de bots",
                            checked = prefs.revealBotHands,
                            onToggle = { onUpdatePreferences { p -> p.copy(revealBotHands = !p.revealBotHands) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TileScaleMode.entries.forEach { sm ->
                            val active = prefs.tileScaleMode == sm
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) DominoColors.AmberAccent else DominoColors.WoodMid)
                                    .clickable { onUpdatePreferences { p -> p.copy(tileScaleMode = sm) } },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sm.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) DominoColors.TextDark else DominoColors.TextPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = DominoColors.WoodBorder)

                    Button(
                        onClick = { onSetPaused(false) },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DominoColors.EmeraldStrong,
                            contentColor = DominoColors.TextDark
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Continuar jugando", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onNextRound(false) },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DominoColors.AmberSoft)
                    ) {
                        Text("Repartir nueva mano")
                    }
                    OutlinedButton(
                        onClick = { onNextRound(true) },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DominoColors.TextPrimary)
                    ) {
                        Text("Reiniciar marcador a 0-0")
                    }
                    TextButton(
                        onClick = onGoHome,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Volver al Menú Principal", color = DominoColors.TextMuted)
                    }
                }
            }
        }

        // Round Outcome Modal
        val outcome = state.outcome
        if (outcome != null && !uiState.outcomeDismissed) {
            val matchWinner = when {
                uiState.sessionScore.ns >= state.rules.targetScore -> Team.NS
                uiState.sessionScore.ew >= state.rules.targetScore -> Team.EW
                else -> null
            }

            Dialog(onDismissRequest = onDismissOutcome) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DominoColors.WoodDark)
                        .border(1.8.dp, DominoColors.AmberAccent, RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (outcome.reason == EndReason.DOMINO) "¡DOMINÓ!" else "¡JUEGO TRANCADO!",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.AmberAccent
                    )
                    Text(
                        text = outcome.summaryText,
                        fontSize = 13.sp,
                        color = DominoColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DominoColors.WoodMid)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Tantos base: ${outcome.basePoints} · Bonos: +${outcome.bonusPoints}",
                            fontSize = 12.sp,
                            color = DominoColors.TextMuted
                        )
                        Text(
                            text = "Pintas en mano — S/N: ${outcome.nsPips} · E/O: ${outcome.ewPips}",
                            fontSize = 12.sp,
                            color = DominoColors.TextPrimary
                        )
                        Text(
                            text = "Marcador Global: S/N ${uiState.sessionScore.ns} - ${uiState.sessionScore.ew} E/O",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = DominoColors.AmberSoft
                        )
                    }

                    if (matchWinner != null) {
                        Text(
                            text = "Meta alcanzada: Gana la partida ${matchWinner.label}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = DominoColors.EmeraldPlayable,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismissOutcome,
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DominoColors.TextPrimary)
                        ) {
                            Text("Ver Mesa", fontSize = 13.sp)
                        }
                        Button(
                            onClick = { onNextRound(matchWinner != null) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DominoColors.AmberAccent,
                                contentColor = DominoColors.TextDark
                            )
                        ) {
                            Text(
                                text = if (matchWinner != null) "Nueva Partida" else "Siguiente Mano",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        active -> DominoColors.AmberAccent
        enabled -> DominoColors.WoodMid
        else -> Color(0x552D1A0E)
    }
    val fg = when {
        active -> DominoColors.TextDark
        enabled -> DominoColors.TextPrimary
        else -> DominoColors.TextMuted.copy(alpha = 0.4f)
    }
    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .widthIn(min = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                0.8.dp,
                if (active) DominoColors.AmberAccent else DominoColors.WoodBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = DominoColors.TextPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = DominoColors.TextDark,
                checkedTrackColor = DominoColors.EmeraldPlayable
            )
        )
    }
}
