package com.dominotactico.app

import com.dominotactico.app.game.BoardLayout
import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.game.LayoutBranch
import com.dominotactico.app.game.PositionedNode
import com.dominotactico.app.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

class DominoSimulationTest {

    private fun verifyBoardGeometryAndConnectivity(
        state: GameRoundState,
        portrait: Boolean,
        tileShort: Float = 20f
    ) {
        if (state.board.isEmpty()) return
        val layout = BoardLayout.compute(state.board, portrait, tileShort, BoardLayout.DEFAULT_GAP)
        assertNotNull("Layout no debe ser null con fichas en mesa", layout)
        val nodes = layout!!.nodes
        assertEquals("Cantidad de nodos debe igualar mesa", state.board.size, nodes.size)

        // Zero overlaps check
        for (i in nodes.indices) {
            val a = nodes[i]
            val aL = a.x - a.w / 2f
            val aR = a.x + a.w / 2f
            val aT = a.y - a.h / 2f
            val aB = a.y + a.h / 2f
            for (j in i + 1 until nodes.size) {
                val b = nodes[j]
                val sep = max(
                    max(b.x - b.w / 2f - aR, aL - (b.x + b.w / 2f)),
                    max(b.y - b.h / 2f - aB, aT - (b.y + b.h / 2f))
                )
                assertTrue(
                    "Solapamiento seed=${state.seed} portrait=$portrait entre #${a.placed.moveIndex} y #${b.placed.moveIndex}: $sep",
                    sep >= BoardLayout.DEFAULT_GAP - 1e-4f
                )
            }
        }

        // Double orientation & pip connectivity check
        nodes.forEach { n ->
            val expectedHorizontal = when (n.branch) {
                LayoutBranch.CENTER -> !n.placed.tile.isDouble
                LayoutBranch.LEFT, LayoutBranch.RIGHT ->
                    if (n.placed.tile.isDouble) n.dir.dy != 0 else n.dir.dx != 0
            }
            assertEquals(
                "Orientación incorrecta seed=${state.seed} portrait=$portrait branch=${n.branch} step=${n.branchStepIndex} isDouble=${n.placed.tile.isDouble} dir=${n.dir}",
                expectedHorizontal,
                n.isHorizontal
            )
        }

        val center = nodes.first { it.branch == LayoutBranch.CENTER }
        for (branch in listOf(LayoutBranch.LEFT, LayoutBranch.RIGHT)) {
            val bNodes = nodes.filter { it.branch == branch }.sortedBy { it.branchStepIndex }
            var prevNode: PositionedNode = center
            var prevPip = if (branch == LayoutBranch.LEFT) center.placed.leftPip else center.placed.rightPip
            for (node in bNodes) {
                val inwardPip = if (branch == LayoutBranch.LEFT) node.placed.rightPip else node.placed.leftPip
                val outwardPip = if (branch == LayoutBranch.LEFT) node.placed.leftPip else node.placed.rightPip
                assertEquals("Pinta rota seed=${state.seed}", prevPip, inwardPip)

                if (node.placed.tile.isDouble) {
                    assertEquals(node.firstPip, node.secondPip)
                    assertEquals(inwardPip, node.firstPip)
                    assertEquals(node.x, node.inwardHalfX, 1e-3f)
                    assertEquals(node.y, node.inwardHalfY, 1e-3f)
                }

                if (node.dir.dx != 0 && (prevNode.branch == LayoutBranch.CENTER || prevNode.dir == node.dir)) {
                    assertEquals("Fila desalineada seed=${state.seed}", prevNode.y, node.y, 1e-3f)
                    val edgeGap = abs(node.x - prevNode.x) - (prevNode.w + node.w) / 2f
                    assertEquals("Separación exacta seed=${state.seed}", BoardLayout.DEFAULT_GAP, edgeGap, 1e-3f)
                }

                prevNode = node
                prevPip = outwardPip
            }
        }
    }

    private fun verifyConservationInvariants(state: GameRoundState) {
        val handTiles = Seat.ORDER.flatMap { state.hands[it].orEmpty() }
        val boardTiles = state.board.map { it.tile }
        val allIds = (handTiles + boardTiles).map { it.id }
        assertEquals("Total de fichas siempre 28 (seed=${state.seed})", 28, allIds.size)
        assertEquals("Todas las fichas deben ser únicas (seed=${state.seed})", 28, allIds.toSet().size)
        assertEquals("Suma de pintas siempre 168 (seed=${state.seed})", 168, (handTiles + boardTiles).sumOf { it.pips })

        if (state.board.isNotEmpty()) {
            assertEquals("Extremo izquierdo coincide", state.board.first().leftPip, state.leftEnd)
            assertEquals("Extremo derecho coincide", state.board.last().rightPip, state.rightEnd)
        }

        // Suit stats conservation law
        val stats = DominoRules.computeSuitStats(state)
        assertEquals(7, stats.size)
        stats.forEach { st ->
            assertEquals(7, st.playedCount + st.remainingCount)
            assertEquals(st.playedCount >= 7, st.isDead)
        }
        val expectedSum = 2 * state.board.size - state.board.count { it.tile.isDouble }
        assertEquals(expectedSum, stats.sumOf { it.playedCount })
    }

    private fun runCompleteSimulation(
        seed: Int,
        preset: ScenarioPreset = ScenarioPreset.STANDARD,
        startingRule: StartingRule = StartingRule.DOUBLE_SIX,
        difficulty: BotDifficulty = BotDifficulty.EXPERT,
        rules: TraditionalRulesConfig = TraditionalRulesConfig(),
        verifyEveryStepLayout: Boolean = false
    ): GameRoundState {
        var state = DominoRules.dealRound(
            seed = seed,
            mode = GameMode.BOTS,
            startingRule = startingRule,
            scenarioPreset = preset,
            rules = rules
        )
        val rng = Random(seed)
        var steps = 0
        val maxSteps = 60

        while (state.outcome == null && steps < maxSteps) {
            verifyConservationInvariants(state)
            if (verifyEveryStepLayout) {
                verifyBoardGeometryAndConnectivity(state, portrait = true)
                verifyBoardGeometryAndConnectivity(state, portrait = false)
            }
            val move = DominoRules.pickBotMove(state, difficulty, rng)
            state = if (move != null) {
                val next = DominoRules.applyPlayTile(state, move.first, move.second)
                assertTrue("Movimiento elegido por bot debe avanzar el estado", next !== state)
                next
            } else {
                val next = DominoRules.applyPassTurn(state)
                assertTrue("Pase forzado debe avanzar el estado", next !== state)
                next
            }
            steps++
        }

        assertNotNull("Partida seed=$seed debe terminar en <=$maxSteps pasos", state.outcome)
        verifyConservationInvariants(state)
        verifyBoardGeometryAndConnectivity(state, portrait = true)
        verifyBoardGeometryAndConnectivity(state, portrait = false)

        val outcome = state.outcome!!
        assertEquals(outcome.winningTeam, outcome.winnerSeat.team)
        assertTrue("Puntos otorgados no negativos", outcome.pointsAwarded >= 0)
        assertEquals(outcome.basePoints + outcome.bonusPoints, outcome.pointsAwarded)
        assertEquals(outcome.nsPips + outcome.ewPips, Seat.ORDER.sumOf { DominoRules.countHandPips(state.hands[it].orEmpty()) })
        return state
    }

    @Test fun simScenarioStandardSeed1042() { runCompleteSimulation(1042, ScenarioPreset.STANDARD) }
    @Test fun simScenarioCapicuaDrill() { runCompleteSimulation(1043, ScenarioPreset.CAPICUA_DRILL) }
    @Test fun simScenarioCuadreDrill() { runCompleteSimulation(1044, ScenarioPreset.CUADRE_DRILL) }
    @Test fun simScenarioTrancaDrill() { runCompleteSimulation(1045, ScenarioPreset.TRANCA_DRILL) }
    @Test fun simScenarioDoubleLoad() { runCompleteSimulation(1046, ScenarioPreset.DOUBLE_LOAD) }

    @Test fun simStandardSeed1001Expert() { runCompleteSimulation(1001, difficulty = BotDifficulty.EXPERT) }
    @Test fun simStandardSeed1002Expert() { runCompleteSimulation(1002, difficulty = BotDifficulty.EXPERT) }
    @Test fun simStandardSeed1003Expert() { runCompleteSimulation(1003, difficulty = BotDifficulty.EXPERT) }
    @Test fun simStandardSeed1004Expert() { runCompleteSimulation(1004, difficulty = BotDifficulty.EXPERT) }
    @Test fun simStandardSeed1005Expert() { runCompleteSimulation(1005, difficulty = BotDifficulty.EXPERT) }

    @Test fun simStandardSeed2001Medium() { runCompleteSimulation(2001, difficulty = BotDifficulty.MEDIUM) }
    @Test fun simStandardSeed2002Medium() { runCompleteSimulation(2002, difficulty = BotDifficulty.MEDIUM) }
    @Test fun simStandardSeed2003Medium() { runCompleteSimulation(2003, difficulty = BotDifficulty.MEDIUM) }
    @Test fun simStandardSeed2004Medium() { runCompleteSimulation(2004, difficulty = BotDifficulty.MEDIUM) }
    @Test fun simStandardSeed2005Medium() { runCompleteSimulation(2005, difficulty = BotDifficulty.MEDIUM) }

    @Test fun simStandardSeed3001Easy() { runCompleteSimulation(3001, difficulty = BotDifficulty.EASY) }
    @Test fun simStandardSeed3002Easy() { runCompleteSimulation(3002, difficulty = BotDifficulty.EASY) }
    @Test fun simStandardSeed3003Easy() { runCompleteSimulation(3003, difficulty = BotDifficulty.EASY) }
    @Test fun simStandardSeed3004FreeStart() { runCompleteSimulation(3004, startingRule = StartingRule.FREE_START, difficulty = BotDifficulty.EASY) }
    @Test fun simStandardSeed3005FreeStartExpert() { runCompleteSimulation(3005, startingRule = StartingRule.FREE_START, difficulty = BotDifficulty.EXPERT) }

    @Test
    fun simAllBonusesDisabledProducesZeroBonusPoints() {
        val noBonusRules = TraditionalRulesConfig(
            capicuaBonus = false,
            pasoCorridoBonus = false,
            primerPaseBonus = false,
            chuchazoBonus = false
        )
        for (seed in 4001..4005) {
            val end = runCompleteSimulation(seed, rules = noBonusRules)
            assertTrue("No debe haber bonos con reglas desactivadas", end.bonuses.isEmpty())
            assertEquals(0, end.outcome!!.bonusPoints)
        }
    }

    @Test
    fun simEveryMoveLayoutCheckPortraitAndLandscape() {
        runCompleteSimulation(seed = 5001, verifyEveryStepLayout = true)
    }

    @Test
    fun simBatchTwentySeedsZeroRegressions() {
        for (seed in 6000 until 6020) {
            val diff = BotDifficulty.entries[seed % BotDifficulty.entries.size]
            val start = if (seed % 2 == 0) StartingRule.DOUBLE_SIX else StartingRule.FREE_START
            runCompleteSimulation(seed = seed, startingRule = start, difficulty = diff)
        }
    }

    @Test
    fun simNegativeAndLargeSeedsWorkDeterministically() {
        val a = runCompleteSimulation(seed = -777)
        val b = runCompleteSimulation(seed = -777)
        assertEquals(a.outcome!!.winnerSeat, b.outcome!!.winnerSeat)
        assertEquals(a.outcome!!.pointsAwarded, b.outcome!!.pointsAwarded)
        assertEquals(a.history.size, b.history.size)
        runCompleteSimulation(seed = Int.MAX_VALUE - 17)
    }

    @Test
    fun simTargetScoreRaceAccumulatesCleanlyAcrossHands() {
        var nsScore = 0
        var ewScore = 0
        var hands = 0
        var seed = 7000
        while (nsScore < 100 && ewScore < 100 && hands < 25) {
            val end = runCompleteSimulation(seed++)
            val out = end.outcome!!
            if (out.winningTeam == Team.NS) nsScore += out.pointsAwarded else ewScore += out.pointsAwarded
            hands++
        }
        assertTrue("Una pareja debe alcanzar la meta de 100 tantos", nsScore >= 100 || ewScore >= 100)
        assertTrue(hands >= 1)
    }
}
