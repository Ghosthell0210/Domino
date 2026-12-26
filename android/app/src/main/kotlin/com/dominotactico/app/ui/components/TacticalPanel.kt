package com.dominotactico.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dominotactico.app.model.*
import com.dominotactico.app.ui.theme.DominoColors

@Composable
fun TacticalPanelContent(
    state: GameRoundState,
    hints: List<TacticalHint>,
    suitStats: List<SuitStat>,
    activeTab: TacticalTab,
    onTabChange: (TacticalTab) -> Unit,
    onExecuteHint: (String, PlaySide) -> Unit,
    onJumpToHistory: (Int) -> Unit,
    onClose: () -> Unit,
    autoCloseOnHint: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DominoColors.WoodDark)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Panel Táctico",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DominoColors.AmberSoft
                )
                Text(
                    text = "Turno analizado: ${state.currentTurn.shortName}",
                    fontSize = 11.sp,
                    color = DominoColors.TextMuted
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DominoColors.WoodMid)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✕",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DominoColors.AmberSoft
                )
            }
        }

        // Segmented Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DominoColors.WoodDeep)
                .border(1.dp, DominoColors.WoodBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TacticalTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val label = when (tab) {
                    TacticalTab.COACH -> "Jugadas (${hints.size})"
                    TacticalTab.COUNTS -> "Pintas 0–6"
                    TacticalTab.HISTORY -> "Historial (${state.history.size})"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) DominoColors.AmberAccent else Color.Transparent)
                        .clickable { onTabChange(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) DominoColors.TextDark else DominoColors.TextMuted,
                        maxLines = 1
                    )
                }
            }
        }

        // Tab content
        when (activeTab) {
            TacticalTab.COACH -> {
                if (state.outcome != null) {
                    Text(
                        text = "Mano terminada. Usa Deshacer o Historial para probar otra variante.",
                        fontSize = 12.sp,
                        color = DominoColors.TextMuted,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                } else if (hints.isEmpty()) {
                    Text(
                        text = "${state.currentTurn.shortName} no tiene jugada legal: debe Pasar.",
                        fontSize = 12.sp,
                        color = DominoColors.SkyRival,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(hints, key = { "${it.tile.id}-${it.side.name}" }) { hint ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DominoColors.WoodMid)
                                    .border(
                                        1.dp,
                                        if (hint == hints.first()) DominoColors.AmberAccent else DominoColors.WoodBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = hint.headline,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DominoColors.TextPrimary
                                    )
                                    Text(
                                        text = "${hint.score} pts",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DominoColors.AmberAccent
                                    )
                                }
                                hint.reasons.forEach { reason ->
                                    Text(
                                        text = "• $reason",
                                        fontSize = 11.sp,
                                        color = DominoColors.TextMuted,
                                        lineHeight = 14.sp
                                    )
                                }
                                if (state.mode == GameMode.SOLO_4HANDS || state.currentTurn == Seat.SOUTH) {
                                    Button(
                                        onClick = {
                                            onExecuteHint(hint.tile.id, hint.side)
                                            if (autoCloseOnHint) onClose()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DominoColors.EmeraldStrong,
                                            contentColor = DominoColors.TextDark
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Aplicar jugada",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TacticalTab.COUNTS -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suitStats, key = { it.pip }) { stat ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DominoColors.WoodMid)
                                .border(1.dp, DominoColors.WoodBorder, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val titleColor = when {
                                    stat.isDead -> DominoColors.CrimsonPip
                                    stat.pip == 6 -> DominoColors.TextPrimary
                                    else -> DominoColors.pipColor(stat.pip, true)
                                }
                                Text(
                                    text = "Palo ${stat.pip}" + if (stat.isDead) " · MUERTO" else "",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor
                                )
                                Text(
                                    text = "${stat.playedCount}/7 en mesa · ${stat.remainingCount} rest.",
                                    fontSize = 11.sp,
                                    color = DominoColors.TextMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(DominoColors.WoodDeep)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((stat.playedCount / 7f).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (stat.isDead) DominoColors.CrimsonPip else DominoColors.AmberAccent)
                                )
                            }
                            if (stat.passedSeats.isNotEmpty()) {
                                Text(
                                    text = "Fallaron: ${stat.passedSeats.joinToString(", ") { it.shortName }}",
                                    fontSize = 11.sp,
                                    color = DominoColors.SkyRival
                                )
                            }
                        }
                    }
                }
            }

            TacticalTab.HISTORY -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(DominoColors.WoodMid)
                                .clickable { onJumpToHistory(0) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Inicio de mano (${state.scenarioName})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DominoColors.AmberSoft
                            )
                            Text(
                                text = "Ir",
                                fontSize = 11.sp,
                                color = DominoColors.EmeraldPlayable
                            )
                        }
                    }
                    itemsIndexed(state.history) { idx, rec ->
                        val isLatestMove = idx == state.history.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isLatestMove) Color(0xFF3A2414) else DominoColors.WoodMid)
                                .border(
                                    if (isLatestMove) 1.3.dp else 1.dp,
                                    if (isLatestMove) DominoColors.AmberAccent else DominoColors.WoodBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onJumpToHistory(idx + 1) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val text = if (rec.isPlay && rec.tile != null) {
                                    "#${rec.moveIndex} ${rec.seat.shortName}: [${rec.tile.a}|${rec.tile.b}]"
                                } else {
                                    "#${rec.moveIndex} ${rec.seat.shortName}: PASÓ"
                                }
                                Text(
                                    text = text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (rec.isPlay) DominoColors.TextPrimary else DominoColors.SkyRival
                                )
                                if (rec.bonusTriggered != null) {
                                    Text(
                                        text = rec.bonusTriggered.title,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DominoColors.AmberAccent
                                    )
                                }
                            }
                            Text(
                                text = "${rec.boardLeftAfter}/${rec.boardRightAfter}",
                                fontSize = 11.sp,
                                color = DominoColors.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
