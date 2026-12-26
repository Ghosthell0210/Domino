package com.dominotactico.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dominotactico.app.audio.DominoAudio
import com.dominotactico.app.audio.DominoHaptics
import com.dominotactico.app.data.GameStorage
import com.dominotactico.app.model.GameMode
import com.dominotactico.app.model.Seat
import com.dominotactico.app.model.ShellScreen
import com.dominotactico.app.ui.screens.GameScreen
import com.dominotactico.app.ui.screens.HomeScreen
import com.dominotactico.app.ui.theme.DominoTacticoTheme
import com.dominotactico.app.viewmodel.DominoController
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private lateinit var controller: DominoController

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val storage = GameStorage(applicationContext)
        val audio = DominoAudio()
        val haptics = DominoHaptics(applicationContext)
        controller = DominoController(storage, audio, haptics)

        setContent {
            DominoTacticoTheme {
                val uiState by controller.uiState.collectAsStateWithLifecycle()

                // Native Android back button flow
                BackHandler(enabled = uiState.screen == ShellScreen.PLAYING) {
                    controller.handleBackPressed()
                }

                // Lifecycle-safe bot turn scheduler
                val activeState = uiState.currentState
                LaunchedEffect(
                    uiState.screen,
                    uiState.paused,
                    uiState.swapMode,
                    uiState.timelineIndex,
                    activeState?.currentTurn,
                    activeState?.mode,
                    activeState?.outcome,
                    uiState.preferences.botSpeed,
                    uiState.preferences.botDifficulty
                ) {
                    if (
                        uiState.screen == ShellScreen.PLAYING &&
                        !uiState.paused &&
                        !uiState.swapMode &&
                        activeState != null &&
                        activeState.mode == GameMode.BOTS &&
                        activeState.outcome == null &&
                        activeState.currentTurn != Seat.SOUTH
                    ) {
                        delay(uiState.preferences.botSpeed.delayMs)
                        controller.runBotTurnIfNeeded()
                    }
                }

                when (uiState.screen) {
                    ShellScreen.HOME -> HomeScreen(
                        preferences = uiState.preferences,
                        hasSavedGame = uiState.hasSavedGame,
                        onUpdatePreferences = controller::updatePreferences,
                        onStartNewMatch = {
                            controller.startNewRound(
                                advanceSeed = false,
                                resetSessionScore = true,
                                navigateToTable = true
                            )
                        },
                        onContinueSavedGame = controller::continueSavedGame
                    )

                    ShellScreen.PLAYING -> GameScreen(
                        uiState = uiState,
                        onUpdatePreferences = controller::updatePreferences,
                        onTileTapped = controller::onTileTapped,
                        onPlayTile = { tileId, side -> controller.playTile(tileId, side) },
                        onPlayOnSide = { side ->
                            val selectedId = uiState.selectedTileId ?: return@GameScreen
                            controller.playTile(selectedId, side)
                        },
                        onPassTurn = controller::passTurn,
                        onUndo = controller::undo,
                        onRedo = controller::redo,
                        onToggleSwapMode = controller::toggleSwapMode,
                        onCycleTileScale = controller::cycleTileScale,
                        onToggleDrawer = controller::toggleDrawer,
                        onSetDrawerTab = controller::setDrawerTab,
                        onJumpToHistory = controller::jumpToHistoryStep,
                        onSetPaused = controller::setPaused,
                        onDismissOutcome = controller::dismissOutcomeModal,
                        onNextRound = { resetScore ->
                            controller.startNewRound(
                                advanceSeed = true,
                                resetSessionScore = resetScore,
                                navigateToTable = true
                            )
                        },
                        onGoHome = controller::goHome
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) {
            controller.release()
        }
        super.onDestroy()
    }
}
