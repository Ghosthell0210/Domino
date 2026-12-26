package com.dominotactico.app.model

enum class Team(val label: String, val shortLabel: String) {
    NS("Pareja Sur / Norte", "S/N"),
    EW("Pareja Este / Oeste", "E/O")
}

enum class Seat(
    val displayName: String,
    val shortName: String,
    val compactCode: String,
    val team: Team
) {
    SOUTH("Sur (Jugador 1)", "Sur", "S", Team.NS),
    EAST("Este (Jugador 2)", "Este", "E", Team.EW),
    NORTH("Norte (Compañero 3)", "Norte", "N", Team.NS),
    WEST("Oeste (Jugador 4)", "Oeste", "O", Team.EW);

    val partner: Seat
        get() = when (this) {
            SOUTH -> NORTH
            NORTH -> SOUTH
            EAST -> WEST
            WEST -> EAST
        }

    fun next(): Seat {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    fun previous(): Seat {
        val all = entries
        return all[(ordinal + 3) % all.size]
    }

    companion object {
        val ORDER: List<Seat> = listOf(SOUTH, EAST, NORTH, WEST)
    }
}

enum class PlaySide {
    LEFT,
    RIGHT,
    INITIAL
}

enum class GameMode(val title: String, val subtitle: String) {
    SOLO_4HANDS("4 Manos", "Todos los atriles a la vista"),
    BOTS("Bots IA", "Tú (Sur) y Norte vs Este/Oeste")
}

enum class StartingRule(val label: String) {
    DOUBLE_SIX("Salida con [6|6]"),
    FREE_START("Salida libre (Sur)")
}

enum class ScenarioPreset(val label: String) {
    STANDARD("Reparto estándar"),
    CAPICUA_DRILL("Lab: Paso Corrido y Capicúa"),
    CUADRE_DRILL("Lab: Cuadre con compañero"),
    TRANCA_DRILL("Lab: Cierre táctico (Tranca)"),
    DOUBLE_LOAD("Lab: Descarga de 4 dobles")
}

enum class BotDifficulty(val label: String) {
    EASY("Fácil"),
    MEDIUM("Medio"),
    EXPERT("Experto")
}

enum class BotSpeed(val label: String, val delayMs: Long) {
    FAST("Rápido", 380L),
    NORMAL("Normal", 720L),
    SLOW("Lento", 1150L)
}

enum class TileScaleMode(val label: String, val multiplier: Float) {
    AUTO("Auto", 1.0f),
    COMPACT("Compacta", 0.86f),
    MINI("Mini", 0.74f)
}

enum class ShellScreen {
    HOME,
    PLAYING
}

enum class TacticalTab(val label: String) {
    COACH("Jugadas"),
    COUNTS("Pintas 0–6"),
    HISTORY("Historial")
}

enum class BonusType {
    CAPICUA,
    PASO_CORRIDO,
    PASE_DERECHA,
    CHUCHAZO
}

enum class CalloutTone {
    GOLD,
    EMERALD,
    SKY
}

enum class EndReason {
    DOMINO,
    TRANCA
}

data class TraditionalRulesConfig(
    val capicuaBonus: Boolean = true,
    val pasoCorridoBonus: Boolean = true,
    val primerPaseBonus: Boolean = true,
    val chuchazoBonus: Boolean = true,
    val targetScore: Int = 100
)

data class DominoTile(
    val id: String,
    val a: Int,
    val b: Int
) {
    val isDouble: Boolean get() = a == b
    val pips: Int get() = a + b
}

data class PlacedTile(
    val tile: DominoTile,
    val playedBy: Seat,
    val side: PlaySide,
    val leftPip: Int,
    val rightPip: Int,
    val moveIndex: Int
)

data class BonusEvent(
    val id: String,
    val moveIndex: Int,
    val seat: Seat,
    val team: Team,
    val type: BonusType,
    val points: Int,
    val title: String,
    val detail: String
)

data class TableCalloutBanner(
    val id: String,
    val title: String,
    val subtitle: String,
    val tone: CalloutTone
)

data class MoveRecord(
    val moveIndex: Int,
    val seat: Seat,
    val isPlay: Boolean,
    val tile: DominoTile? = null,
    val side: PlaySide? = null,
    val boardLeftBefore: Int? = null,
    val boardRightBefore: Int? = null,
    val boardLeftAfter: Int? = null,
    val boardRightAfter: Int? = null,
    val passedOnLeft: Int? = null,
    val passedOnRight: Int? = null,
    val bonusTriggered: BonusEvent? = null
)

data class RoundOutcome(
    val reason: EndReason,
    val winnerSeat: Seat,
    val winningTeam: Team,
    val pipsBySeat: Map<Seat, Int>,
    val nsPips: Int,
    val ewPips: Int,
    val basePoints: Int,
    val bonusPoints: Int,
    val pointsAwarded: Int,
    val isCapicua: Boolean,
    val isChuchazo: Boolean,
    val summaryText: String
)

data class GameRoundState(
    val seed: Int,
    val scenarioName: String,
    val mode: GameMode,
    val startingRule: StartingRule,
    val rules: TraditionalRulesConfig,
    val hands: Map<Seat, List<DominoTile>>,
    val board: List<PlacedTile>,
    val leftEnd: Int?,
    val rightEnd: Int?,
    val currentTurn: Seat,
    val consecutivePasses: Int,
    val history: List<MoveRecord>,
    val bonuses: List<BonusEvent>,
    val lastCallout: TableCalloutBanner?,
    val outcome: RoundOutcome?
)

data class LegalTileOption(
    val tile: DominoTile,
    val canPlayLeft: Boolean,
    val canPlayRight: Boolean,
    val isInitial: Boolean,
    val validSides: List<PlaySide>
)

data class SuitStat(
    val pip: Int,
    val playedCount: Int,
    val remainingCount: Int,
    val isDead: Boolean,
    val passedSeats: List<Seat>
)

data class TacticalHint(
    val tile: DominoTile,
    val side: PlaySide,
    val score: Int,
    val headline: String,
    val reasons: List<String>,
    val resultingLeft: Int,
    val resultingRight: Int
)

data class SessionScore(
    val ns: Int = 0,
    val ew: Int = 0,
    val handsPlayed: Int = 0
)

data class AppPreferences(
    val mode: GameMode = GameMode.SOLO_4HANDS,
    val startingRule: StartingRule = StartingRule.DOUBLE_SIX,
    val scenarioPreset: ScenarioPreset = ScenarioPreset.STANDARD,
    val rules: TraditionalRulesConfig = TraditionalRulesConfig(),
    val coloredPips: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val revealBotHands: Boolean = false,
    val tileScaleMode: TileScaleMode = TileScaleMode.AUTO,
    val botDifficulty: BotDifficulty = BotDifficulty.EXPERT,
    val botSpeed: BotSpeed = BotSpeed.NORMAL
)

data class SwapPick(
    val seat: Seat,
    val tileId: String
)

data class DominoUiState(
    val screen: ShellScreen = ShellScreen.HOME,
    val preferences: AppPreferences = AppPreferences(),
    val seedCounter: Int = 1042,
    val timeline: List<GameRoundState> = emptyList(),
    val timelineIndex: Int = 0,
    val baseScore: SessionScore = SessionScore(),
    val sessionScore: SessionScore = SessionScore(),
    val hasSavedGame: Boolean = false,
    val selectedTileId: String? = null,
    val drawerOpen: Boolean = false,
    val drawerTab: TacticalTab = TacticalTab.COACH,
    val swapMode: Boolean = false,
    val swapPick: SwapPick? = null,
    val paused: Boolean = false,
    val outcomeDismissed: Boolean = false
) {
    val currentState: GameRoundState?
        get() = timeline.getOrNull(timelineIndex)

    val canUndo: Boolean
        get() = timelineIndex > 0

    val canRedo: Boolean
        get() = timelineIndex < timeline.lastIndex
}
