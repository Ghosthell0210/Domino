package com.dominotactico.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dominotactico.app.model.*
import com.dominotactico.app.ui.components.DominoTileCanvas
import com.dominotactico.app.ui.theme.DominoColors

@Composable
fun HomeScreen(
    preferences: AppPreferences,
    hasSavedGame: Boolean,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onStartNewMatch: () -> Unit,
    onContinueSavedGame: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        DominoColors.FeltCenter,
                        DominoColors.FeltMid,
                        DominoColors.FeltDeep
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 18.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero brand emblem with real Canvas double-six domino
                DominoTileCanvas(
                    tile = DominoTile("6-6", 6, 6),
                    shortEdge = 32.dp,
                    isHorizontal = false,
                    coloredPips = preferences.coloredPips
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Dominó Táctico",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = DominoColors.AmberSoft,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Mesa abierta de 4 manos · Bots IA · Reglas tradicionales",
                        fontSize = 12.sp,
                        color = DominoColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }

                // Game Mode Selector
                SectionCard(title = "Modalidad de Juego") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(DominoColors.WoodDeep)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GameMode.entries.forEach { m ->
                            val active = preferences.mode == m
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) DominoColors.AmberAccent else Color.Transparent)
                                    .semantics { selected = active }
                                    .clickable(role = Role.RadioButton) {
                                        onUpdatePreferences { it.copy(mode = m) }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = m.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) DominoColors.TextDark else DominoColors.TextPrimary
                                )
                                Text(
                                    text = m.subtitle,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    color = if (active) DominoColors.TextDark.copy(alpha = 0.8f) else DominoColors.TextMuted,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    if (preferences.mode == GameMode.BOTS) {
                        Spacer(modifier = Modifier.height(6.dp))
                        SegmentedOptionRow(
                            label = "Dificultad IA",
                            options = BotDifficulty.entries.map { it to it.label },
                            selected = preferences.botDifficulty,
                            onSelect = { diff ->
                                onUpdatePreferences { it.copy(botDifficulty = diff) }
                            }
                        )
                        SegmentedOptionRow(
                            label = "Velocidad IA",
                            options = BotSpeed.entries.map { it to it.label },
                            selected = preferences.botSpeed,
                            onSelect = { spd ->
                                onUpdatePreferences { it.copy(botSpeed = spd) }
                            }
                        )
                    }
                }

                // Scenarios, Starting Rule & Target Score
                SectionCard(title = "Configuración de Mesa") {
                    Text(
                        text = "Escenario de reparto",
                        fontSize = 11.sp,
                        color = DominoColors.TextMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScenarioPreset.entries.forEach { preset ->
                            val selected = preferences.scenarioPreset == preset
                            ChoiceChipButton(
                                text = preset.label,
                                selected = selected,
                                onClick = {
                                    onUpdatePreferences { it.copy(scenarioPreset = preset) }
                                }
                            )
                        }
                    }

                    SegmentedOptionRow(
                        label = "Regla de salida",
                        options = StartingRule.entries.map { it to it.label },
                        selected = preferences.startingRule,
                        onSelect = { rule ->
                            onUpdatePreferences { it.copy(startingRule = rule) }
                        }
                    )

                    SegmentedOptionRow(
                        label = "Meta de tantos",
                        options = listOf(100 to "100", 150 to "150", 200 to "200"),
                        selected = preferences.rules.targetScore,
                        onSelect = { target ->
                            onUpdatePreferences {
                                it.copy(rules = it.rules.copy(targetScore = target))
                            }
                        }
                    )
                }

                // Traditional Bonus Rules Toggles
                SectionCard(title = "Reglas Tradicionales") {
                    val rules = preferences.rules
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RuleToggleButton(
                                label = "Capicúa (+25)",
                                active = rules.capicuaBonus,
                                onClick = {
                                    onUpdatePreferences {
                                        it.copy(rules = it.rules.copy(capicuaBonus = !it.rules.capicuaBonus))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            RuleToggleButton(
                                label = "Paso Corrido (+25)",
                                active = rules.pasoCorridoBonus,
                                onClick = {
                                    onUpdatePreferences {
                                        it.copy(rules = it.rules.copy(pasoCorridoBonus = !it.rules.pasoCorridoBonus))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RuleToggleButton(
                                label = "Pase Forzado (+10)",
                                active = rules.primerPaseBonus,
                                onClick = {
                                    onUpdatePreferences {
                                        it.copy(rules = it.rules.copy(primerPaseBonus = !it.rules.primerPaseBonus))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            RuleToggleButton(
                                label = "Chuchazo [0|0] (+20)",
                                active = rules.chuchazoBonus,
                                onClick = {
                                    onUpdatePreferences {
                                        it.copy(rules = it.rules.copy(chuchazoBonus = !it.rules.chuchazoBonus))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Fixed Bottom Thumb-Zone Actions
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasSavedGame) {
                    OutlinedButton(
                        onClick = onContinueSavedGame,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = DominoColors.AmberSoft
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.5.dp,
                            DominoColors.AmberAccent
                        )
                    ) {
                        Text(
                            text = "Continuar Partida Guardada",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = onStartNewMatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DominoColors.AmberAccent,
                        contentColor = DominoColors.TextDark
                    )
                ) {
                    Text(
                        text = "Entrar a la Mesa",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
             .background(Color(0xE61A100A))
            .border(1.dp, DominoColors.WoodHighlight.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = DominoColors.AmberSoft
        )
        content()
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = DominoColors.TextMuted
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DominoColors.WoodDeep)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (value, text) ->
                val active = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) DominoColors.EmeraldStrong else Color.Transparent)
                        .semantics { selected = active }
                        .clickable(role = Role.RadioButton) { onSelect(value) }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) DominoColors.TextDark else DominoColors.TextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceChipButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .semantics { selected = selected }
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) DominoColors.AmberAccent else DominoColors.WoodDeep)
            .border(
                1.dp,
                if (selected) DominoColors.AmberAccent else DominoColors.WoodBorder,
                RoundedCornerShape(9.dp)
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) DominoColors.TextDark else DominoColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun RuleToggleButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .semantics { selected = active }
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) Color(0x3310B981) else DominoColors.WoodDeep)
            .border(
                1.dp,
                if (active) DominoColors.EmeraldStrong else DominoColors.WoodBorder,
                RoundedCornerShape(9.dp)
            )
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = (if (active) "✓ " else "") + label,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) DominoColors.EmeraldPlayable else DominoColors.TextMuted,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
