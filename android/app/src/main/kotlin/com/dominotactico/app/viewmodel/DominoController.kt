package com.dominotactico.app.viewmodel

import com.dominotactico.app.audio.DominoAudio
import com.dominotactico.app.audio.DominoHaptics
import com.dominotactico.app.data.GameStorage
import com.dominotactico.app.data.SavedSession
import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DominoController(
    private val storage: GameStorage,
    private val audio: DominoAudio,
    private val haptics: DominoHaptics
) {
    private val _uiState: MutableStateFlow<DominoUiState>
    val uiState: StateFlow<DominoUiState>

    init {
        val prefs = storage.loadPreferences()
        audio.enabled = prefs.soundEnabled
        haptics.enabled = prefs.hapticsEnabled
        _uiState = MutableStateFlow(
            DominoUiState(
                screen = ShellScreen.HOME,
                preferences = prefs,
                hasSavedGame = storage.hasSavedSession()
            )
        )
        uiState = _uiState.asStateFlow()
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        var modifiedActiveTimeline = false
        _uiState.update { current ->
            val updated = transform(current.preferences)
            audio.enabled = updated.soundEnabled
            haptics.enabled = updated.hapticsEnabled
            storage.savePreferences(updated)
            val updatedTimeline = if (current.screen == ShellScreen.PLAYING) {
                modifiedActiveTimeline = true
                current.timeline.map {
                    if (it.outcome == null) it.copy(rules = updated.rules, mode = updated.mode) else it
                }
            } else {
                current.timeline
            }
            current.copy(preferences = updated, timeline = updatedTimeline)
        }
        if (modifiedActiveTimeline) {
            persistActiveSession()
        }
    }

    fun startNewRound(
        advanceSeed: Boolean = false,
        resetSessionScore: Boolean = false,
        navigateToTable: Boolean = true
    ) {
        _uiState.update { current ->
            val nextSeed = if (advanceSeed) current.seedCounter + 1 else current.seedCounter
            val round = DominoRules.dealRound(
                seed = nextSeed,
                mode = current.preferences.mode,
                startingRule = current.preferences.startingRule,
                scenarioPreset = current.preferences.scenarioPreset,
                rules = current.preferences.rules
            )
            val nextBaseScore = if (resetSessionScore) SessionScore() else current.sessionScore
            current.copy(
                screen = if (navigateToTable) ShellScreen.PLAYING else current.screen,
                seedCounter = nextSeed,
                timeline = listOf(round),
                timelineIndex = 0,
                baseScore = nextBaseScore,
                sessionScore = nextBaseScore,
                hasSavedGame = true,
                selectedTileId = null,
                drawerOpen = false,
                swapMode = false,
                swapPick = null,
                paused = false,
                outcomeDismissed = false
            )
        }
        haptics.tick()
        persistActiveSession()
    }

    fun continueSavedGame() {
        val saved = storage.loadSession() ?: run {
            startNewRound(resetSessionScore = false, navigateToTable = true)
            return
        }
        _uiState.update { current ->
            val effectiveScore = computeEffectiveScore(
                saved.baseScore,
                saved.timeline.getOrNull(saved.timelineIndex)?.outcome
            )
            current.copy(
                screen = ShellScreen.PLAYING,
                timeline = saved.timeline,
                timelineIndex = saved.timelineIndex,
                baseScore = saved.baseScore,
                sessionScore = effectiveScore,
                seedCounter = saved.seedCounter,
                hasSavedGame = true,
                selectedTileId = null,
                drawerOpen = false,
                swapMode = false,
                swapPick = null,
                paused = false,
                outcomeDismissed = false
            )
        }
        haptics.tick()
    }

    fun onTileTapped(seat: Seat, tile: DominoTile) {
        val snap = _uiState.value
        val state = snap.currentState ?: return
        if (snap.paused || state.outcome != null) return

        // Laboratory swap mode: exchange any two tiles from different seats
        if (snap.swapMode) {
            val first = snap.swapPick
            if (first == null) {
                haptics.tick()
                audio.playTileSelect()
                _uiState.update { it.copy(swapPick = SwapPick(seat, tile.id)) }
                return
            }
            if (first.seat == seat && first.tileId == tile.id) {
                _uiState.update { it.copy(swapPick = null) }
                return
            }
            if (first.seat == seat) {
                haptics.tick()
                audio.playTileSelect()
                _uiState.update { it.copy(swapPick = SwapPick(seat, tile.id)) }
                return
            }
            val swapped = DominoRules.swapTilesBetweenHands(
                state,
                first.seat,
                first.tileId,
                seat,
                tile.id
            )
            pushNextState(swapped)
            audio.playTilePlace(false)
            haptics.placeTile(false)
            _uiState.update { it.copy(swapPick = null, selectedTileId = null) }
            return
        }

        // Standard play mode
        if (seat != state.currentTurn) return
        if (state.mode == GameMode.BOTS && seat != Seat.SOUTH) return

        val legal = DominoRules.getLegalMoveOption(
            tile = tile,
            leftEnd = state.leftEnd,
            rightEnd = state.rightEnd,
            startingRule = state.startingRule
        )
        if (legal.validSides.isEmpty()) return

        if (legal.validSides.size == 1) {
            playTile(tile.id, legal.validSides.first())
        } else {
            audio.playTileSelect()
            haptics.tick()
            _uiState.update { current ->
                current.copy(
                    selectedTileId = if (current.selectedTileId == tile.id) null else tile.id
                )
            }
        }
    }

    fun playTile(tileId: String, requestedSide: PlaySide? = null) {
        val snap = _uiState.value
        val state = snap.currentState ?: return
        if (snap.paused || state.outcome != null) return

        val prevBonusCount = state.bonuses.size
        val next = DominoRules.applyPlayTile(state, tileId, requestedSide)
        if (next === state) return

        val playedTile = next.history.lastOrNull()?.tile
        val hasNewBonus = next.bonuses.size > prevBonusCount

        pushNextState(next)
        audio.playTilePlace(playedTile?.isDouble == true)
        haptics.placeTile(playedTile?.isDouble == true)

        if (hasNewBonus) {
            audio.playBonusFanfare()
        }
        if (next.outcome != null) {
            audio.playRoundEnd(next.outcome.reason)
            haptics.roundEnd()
        }
    }

    fun passTurn() {
        val snap = _uiState.value
        val state = snap.currentState ?: return
        if (snap.paused || state.outcome != null) return

        val prevBonusCount = state.bonuses.size
        val next = DominoRules.applyPassTurn(state)
        if (next === state) return

        pushNextState(next)
        audio.playPassKnock()
        haptics.passKnock()
        if (next.bonuses.size > prevBonusCount) {
            audio.playBonusFanfare()
        }
        if (next.outcome != null) {
            audio.playRoundEnd(next.outcome.reason)
            haptics.roundEnd()
        }
    }

    fun runBotTurnIfNeeded() {
        val snap = _uiState.value
        val state = snap.currentState ?: return
        if (snap.screen != ShellScreen.PLAYING || snap.paused || snap.swapMode) return
        if (state.mode != GameMode.BOTS || state.outcome != null) return
        if (state.currentTurn == Seat.SOUTH) return

        val move = DominoRules.pickBotMove(state, snap.preferences.botDifficulty)
        if (move != null) {
            playTile(move.first, move.second)
        } else {
            passTurn()
        }
    }

    fun undo() {
        _uiState.update { current ->
            if (!current.canUndo) current
            else {
                val nextIdx = current.timelineIndex - 1
                current.copy(
                    timelineIndex = nextIdx,
                    sessionScore = computeEffectiveScore(
                        current.baseScore,
                        current.timeline.getOrNull(nextIdx)?.outcome
                    ),
                    selectedTileId = null,
                    swapPick = null,
                    outcomeDismissed = false
                )
            }
        }
        haptics.tick()
        persistActiveSession()
    }

    fun redo() {
        _uiState.update { current ->
            if (!current.canRedo) current
            else {
                val nextIdx = current.timelineIndex + 1
                current.copy(
                    timelineIndex = nextIdx,
                    sessionScore = computeEffectiveScore(
                        current.baseScore,
                        current.timeline.getOrNull(nextIdx)?.outcome
                    ),
                    selectedTileId = null,
                    swapPick = null,
                    outcomeDismissed = false
                )
            }
        }
        haptics.tick()
        persistActiveSession()
    }

    fun jumpToHistoryStep(targetMoveCount: Int) {
        _uiState.update { current ->
            if (current.timeline.isEmpty()) current
            else {
                val matchedIndex = if (targetMoveCount <= 0) {
                    0
                } else {
                    current.timeline.indexOfLast { it.history.size == targetMoveCount }
                        .takeIf { it >= 0 }
                        ?: targetMoveCount.coerceIn(0, current.timeline.lastIndex)
                }
                current.copy(
                    timelineIndex = matchedIndex,
                    sessionScore = computeEffectiveScore(
                        current.baseScore,
                        current.timeline.getOrNull(matchedIndex)?.outcome
                    ),
                    selectedTileId = null,
                    swapPick = null,
                    outcomeDismissed = false
                )
            }
        }
        haptics.tick()
        persistActiveSession()
    }

    fun toggleSwapMode() {
        haptics.tick()
        _uiState.update { current ->
            current.copy(
                swapMode = !current.swapMode,
                swapPick = null,
                selectedTileId = null
            )
        }
    }

    fun cycleTileScale() {
        val all = TileScaleMode.entries
        updatePreferences { prefs ->
            val next = all[(prefs.tileScaleMode.ordinal + 1) % all.size]
            prefs.copy(tileScaleMode = next)
        }
        haptics.tick()
    }

    fun toggleDrawer(open: Boolean? = null, tab: TacticalTab? = null) {
        _uiState.update { current ->
            val nextOpen = open ?: !current.drawerOpen
            current.copy(
                drawerOpen = nextOpen,
                drawerTab = tab ?: current.drawerTab,
                paused = if (nextOpen) false else current.paused
            )
        }
    }

    fun setDrawerTab(tab: TacticalTab) {
        _uiState.update { it.copy(drawerTab = tab) }
    }

    fun setPaused(paused: Boolean) {
        _uiState.update {
            it.copy(
                paused = paused,
                drawerOpen = if (paused) false else it.drawerOpen
            )
        }
    }

    fun dismissOutcomeModal() {
        _uiState.update { it.copy(outcomeDismissed = true) }
    }

    fun goHome() {
        persistActiveSession()
        _uiState.update { current ->
            current.copy(
                screen = ShellScreen.HOME,
                paused = false,
                drawerOpen = false,
                selectedTileId = null,
                swapMode = false,
                swapPick = null,
                hasSavedGame = storage.hasSavedSession()
            )
        }
    }

    /**
     * Native Android BackHandler behavior:
     * returns true if Back was consumed internally, false if Activity may finish.
     */
    fun handleBackPressed(): Boolean {
        val s = _uiState.value
        if (s.screen == ShellScreen.HOME) return false
        return when {
            s.paused -> {
                setPaused(false)
                true
            }

            s.drawerOpen -> {
                toggleDrawer(open = false)
                true
            }

            s.swapMode -> {
                toggleSwapMode()
                true
            }

            s.selectedTileId != null -> {
                _uiState.update { it.copy(selectedTileId = null) }
                true
            }

            s.currentState?.outcome != null && !s.outcomeDismissed -> {
                dismissOutcomeModal()
                true
            }

            else -> {
                setPaused(true)
                true
            }
        }
    }

    private fun pushNextState(nextState: GameRoundState) {
        _uiState.update { current ->
            val trimmed = current.timeline.take(current.timelineIndex + 1) + nextState
            current.copy(
                timeline = trimmed,
                timelineIndex = trimmed.lastIndex,
                sessionScore = computeEffectiveScore(current.baseScore, nextState.outcome),
                selectedTileId = null,
                outcomeDismissed = false,
                hasSavedGame = true
            )
        }
        persistActiveSession()
    }

    private fun computeEffectiveScore(
        baseScore: SessionScore,
        outcome: RoundOutcome?
    ): SessionScore {
        if (outcome == null) return baseScore
        return SessionScore(
            ns = baseScore.ns + if (outcome.winningTeam == Team.NS) outcome.pointsAwarded else 0,
            ew = baseScore.ew + if (outcome.winningTeam == Team.EW) outcome.pointsAwarded else 0,
            handsPlayed = baseScore.handsPlayed + 1
        )
    }

    private fun persistActiveSession() {
        val snap = _uiState.value
        if (snap.timeline.isEmpty()) return
        storage.saveSession(
            SavedSession(
                timeline = snap.timeline,
                timelineIndex = snap.timelineIndex,
                baseScore = snap.baseScore,
                sessionScore = snap.sessionScore,
                seedCounter = snap.seedCounter
            )
        )
    }

    fun release() {
        audio.release()
    }
}
