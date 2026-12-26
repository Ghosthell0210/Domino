package com.dominotactico.app

import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DominoRulesTest {

    @Test
    fun deckHas28UniqueTiles() {
        val deck = DominoRules.createDeck()
        assertEquals(28, deck.size)
        assertEquals(28, deck.map { it.id }.toSet().size)
        assertEquals(7, deck.count { it.isDouble })
    }

    @Test
    fun standardDealGivesSevenTilesPerPlayerAndDoubleSixStarts() {
        val state = DominoRules.dealRound(
            seed = 1042,
            mode = GameMode.SOLO_4HANDS,
            startingRule = StartingRule.DOUBLE_SIX,
            scenarioPreset = ScenarioPreset.STANDARD
        )
        Seat.ORDER.forEach { seat ->
            assertEquals(7, state.hands[seat]?.size)
        }
        val starter = state.currentTurn
        assertTrue(state.hands[starter]!!.any { it.id == "6-6" })
        val legal = DominoRules.getLegalMovesForCurrentTurn(state)
        assertEquals(1, legal.size)
        assertEquals("6-6", legal.first().tile.id)
    }

    @Test
    fun playAndPassRespectPrimerPaseAndBotMoves() {
        var state = DominoRules.dealRound(
            seed = 1042,
            mode = GameMode.BOTS,
            startingRule = StartingRule.DOUBLE_SIX,
            scenarioPreset = ScenarioPreset.CAPICUA_DRILL
        )
        // South holds 6-6 in CAPICUA_DRILL
        assertEquals(Seat.SOUTH, state.currentTurn)
        state = DominoRules.applyPlayTile(state, "6-6", PlaySide.INITIAL)
        assertEquals(1, state.board.size)
        assertEquals(6, state.leftEnd)
        assertEquals(6, state.rightEnd)
        assertEquals(Seat.EAST, state.currentTurn)

        // East has no 6 -> must pass -> triggers Pase Forzado (+10)
        assertTrue(DominoRules.getLegalMovesForCurrentTurn(state).isEmpty())
        state = DominoRules.applyPassTurn(state)
        assertEquals(1, state.bonuses.size)
        assertEquals(BonusType.PASE_DERECHA, state.bonuses.first().type)
        assertEquals(10, state.bonuses.first().points)

        // North has 0-6 -> bot picks a legal move
        val botMove = DominoRules.pickBotMove(state, BotDifficulty.EXPERT)
        assertNotNull(botMove)
        state = DominoRules.applyPlayTile(state, botMove!!.first, botMove.second)
        assertEquals(2, state.board.size)
    }

    @Test
    fun swapTilesBetweenDifferentHandsUpdatesTurnWhenSixSixMoves() {
        val state = DominoRules.dealRound(
            seed = 1042,
            startingRule = StartingRule.DOUBLE_SIX,
            scenarioPreset = ScenarioPreset.TRANCA_DRILL
        )
        // South has 6-6, West has 0-0
        assertEquals(Seat.SOUTH, state.currentTurn)
        val swapped = DominoRules.swapTilesBetweenHands(state, Seat.SOUTH, "6-6", Seat.WEST, "0-0")
        assertEquals(Seat.WEST, swapped.currentTurn)
        assertTrue(swapped.hands[Seat.WEST]!!.any { it.id == "6-6" })
        assertTrue(swapped.hands[Seat.SOUTH]!!.any { it.id == "0-0" })
    }

    @Test
    fun trancaWinnerSeatAlwaysBelongsToWinningTeam() {
        val hands = mapOf(
            Seat.SOUTH to listOf(DominoTile("0-1", 0, 1)),   // 1 pip (NS total = 41)
            Seat.NORTH to listOf(DominoTile("6-6", 6, 6), DominoTile("5-6", 5, 6), DominoTile("4-6", 4, 6), DominoTile("3-4", 3, 4)), // 40 pips
            Seat.EAST to listOf(DominoTile("2-3", 2, 3)),    // 5 pips (EW total = 15)
            Seat.WEST to listOf(DominoTile("4-6", 4, 6))     // 10 pips
        )
        val outcome = DominoRules.computeRoundOutcome(
            reason = EndReason.TRANCA,
            lastActor = Seat.NORTH,
            hands = hands
        )
        assertEquals(Team.EW, outcome.winningTeam)
        assertEquals(Seat.EAST, outcome.winnerSeat)
        assertEquals(Team.EW, outcome.winnerSeat.team)
    }

    @Test
    fun capicuaRequiresMatchingDistinctOpenEnds() {
        // Squared board 3-3: finishing with [3|5] leaves 5-3 -> NOT Capicúa
        val squaredState = GameRoundState(
            seed = 1,
            scenarioName = "Test Squared",
            mode = GameMode.SOLO_4HANDS,
            startingRule = StartingRule.FREE_START,
            rules = TraditionalRulesConfig(),
            hands = mapOf(
                Seat.SOUTH to listOf(DominoTile("3-5", 3, 5)),
                Seat.EAST to listOf(DominoTile("0-1", 0, 1)),
                Seat.NORTH to listOf(DominoTile("0-2", 0, 2)),
                Seat.WEST to listOf(DominoTile("0-4", 0, 4))
            ),
            board = listOf(
                PlacedTile(DominoTile("3-3", 3, 3), Seat.NORTH, PlaySide.INITIAL, 3, 3, 1)
            ),
            leftEnd = 3,
            rightEnd = 3,
            currentTurn = Seat.SOUTH,
            consecutivePasses = 0,
            history = emptyList(),
            bonuses = emptyList(),
            lastCallout = null,
            outcome = null
        )
        val afterSquared = DominoRules.applyPlayTile(squaredState, "3-5", PlaySide.LEFT)
        assertNotNull(afterSquared.outcome)
        assertEquals(false, afterSquared.outcome!!.isCapicua)
        assertEquals(0, afterSquared.outcome!!.bonusPoints)

        // Distinct ends 3-5: finishing with [3|5] -> TRUE Capicúa (+25)
        val capicuaState = squaredState.copy(
            scenarioName = "Test Capicua",
            leftEnd = 3,
            rightEnd = 5
        )
        val afterCapicua = DominoRules.applyPlayTile(capicuaState, "3-5", PlaySide.LEFT)
        assertNotNull(afterCapicua.outcome)
        assertEquals(true, afterCapicua.outcome!!.isCapicua)
        assertEquals(25, afterCapicua.outcome!!.bonusPoints)
    }

    @Test
    fun tacticalHintsRankCapicuaFinishAheadOfRegularFinish() {
        val state = GameRoundState(
            seed = 2,
            scenarioName = "Test Rank",
            mode = GameMode.BOTS,
            startingRule = StartingRule.FREE_START,
            rules = TraditionalRulesConfig(),
            hands = mapOf(
                Seat.SOUTH to listOf(DominoTile("3-5", 3, 5)),
                Seat.EAST to listOf(DominoTile("1-2", 1, 2)),
                Seat.NORTH to listOf(DominoTile("0-4", 0, 4)),
                Seat.WEST to listOf(DominoTile("2-6", 2, 6))
            ),
            board = listOf(
                PlacedTile(DominoTile("3-4", 3, 4), Seat.WEST, PlaySide.LEFT, 3, 4, 2),
                PlacedTile(DominoTile("4-5", 4, 5), Seat.NORTH, PlaySide.INITIAL, 4, 5, 1)
            ),
            leftEnd = 3,
            rightEnd = 5,
            currentTurn = Seat.SOUTH,
            consecutivePasses = 0,
            history = emptyList(),
            bonuses = emptyList(),
            lastCallout = null,
            outcome = null
        )
        val hints = DominoRules.evaluateTacticalMoves(state)
        assertTrue(hints.isNotEmpty())
        assertTrue(hints.first().reasons.any { it.contains("CAPICÚA") })
    }

    @Test
    fun prngIsDeterministicForSameSeedAndVariesAcrossSeeds() {
        val r1 = DominoRules.createSeededFloats(1234)
        val r2 = DominoRules.createSeededFloats(1234)
        val r3 = DominoRules.createSeededFloats(5678)
        val s1 = List(10) { r1() }
        val s2 = List(10) { r2() }
        val s3 = List(10) { r3() }
        assertEquals(s1, s2)
        assertTrue(s1 != s3)
        assertTrue(s1.all { it >= 0.0 && it < 1.0 })
    }

    @Test
    fun sortHandOrdersDescendingByPipsThenBThenA() {
        val unsorted = listOf(
            DominoTile("0-0", 0, 0),
            DominoTile("2-6", 2, 6),
            DominoTile("3-5", 3, 5),
            DominoTile("4-4", 4, 4),
            DominoTile("6-6", 6, 6)
        )
        val sorted = DominoRules.sortHand(unsorted)
        assertEquals(listOf("6-6", "2-6", "3-5", "4-4", "0-0"), sorted.map { it.id })
    }

    @Test
    fun findDoubleSixHolderFindsEverySeatOrFallsBackToSouth() {
        val sixSix = DominoTile("6-6", 6, 6)
        val filler = DominoTile("0-0", 0, 0)
        Seat.ORDER.forEach { target ->
            val hands = Seat.ORDER.associateWith { if (it == target) listOf(sixSix) else listOf(filler) }
            assertEquals(target, DominoRules.findDoubleSixHolder(hands))
        }
        val missing = Seat.ORDER.associateWith { listOf(filler) }
        assertEquals(Seat.SOUTH, DominoRules.findDoubleSixHolder(missing))
    }

    @Test fun scenarioStandardDeals28UniqueTiles() { assertValidPresetDeal(ScenarioPreset.STANDARD) }
    @Test fun scenarioCapicuaDeals28UniqueTiles() { assertValidPresetDeal(ScenarioPreset.CAPICUA_DRILL) }
    @Test fun scenarioCuadreDeals28UniqueTiles() { assertValidPresetDeal(ScenarioPreset.CUADRE_DRILL) }
    @Test fun scenarioTrancaDeals28UniqueTiles() { assertValidPresetDeal(ScenarioPreset.TRANCA_DRILL) }
    @Test fun scenarioDoubleLoadDeals28UniqueTiles() { assertValidPresetDeal(ScenarioPreset.DOUBLE_LOAD) }

    private fun assertValidPresetDeal(preset: ScenarioPreset) {
        val state = DominoRules.dealRound(seed = 999, scenarioPreset = preset)
        val all = Seat.ORDER.flatMap { state.hands[it].orEmpty() }
        assertEquals(28, all.size)
        assertEquals(28, all.map { it.id }.toSet().size)
        Seat.ORDER.forEach { assertEquals(7, state.hands[it]?.size) }
        assertTrue(state.board.isEmpty())
        assertTrue(state.history.isEmpty())
        assertEquals(0, state.consecutivePasses)
    }

    @Test
    fun freeStartAlwaysStartsWithSouthAndAllowsAllSevenTiles() {
        val state = DominoRules.dealRound(
            seed = 77,
            startingRule = StartingRule.FREE_START,
            scenarioPreset = ScenarioPreset.STANDARD
        )
        assertEquals(Seat.SOUTH, state.currentTurn)
        val legal = DominoRules.getLegalMovesForCurrentTurn(state)
        assertEquals(7, legal.size)
        assertTrue(legal.all { it.isInitial && it.validSides == listOf(PlaySide.INITIAL) })
    }

    @Test
    fun tileMatchesPipChecksBothEnds() {
        val tile = DominoTile("2-5", 2, 5)
        assertTrue(DominoRules.tileMatchesPip(tile, 2))
        assertTrue(DominoRules.tileMatchesPip(tile, 5))
        assertTrue(!DominoRules.tileMatchesPip(tile, 6))
        assertTrue(DominoRules.tileMatchesPip(DominoTile("4-4", 4, 4), 4))
        assertTrue(!DominoRules.tileMatchesPip(DominoTile("4-4", 4, 4), 3))
    }

    @Test
    fun legalMoveOptionEmptyBoardRespectsStartingRule() {
        val nonSix = DominoTile("1-2", 1, 2)
        val sixSix = DominoTile("6-6", 6, 6)
        assertTrue(DominoRules.getLegalMoveOption(nonSix, null, null, StartingRule.DOUBLE_SIX).validSides.isEmpty())
        assertEquals(listOf(PlaySide.INITIAL), DominoRules.getLegalMoveOption(sixSix, null, null, StartingRule.DOUBLE_SIX).validSides)
        assertEquals(listOf(PlaySide.INITIAL), DominoRules.getLegalMoveOption(nonSix, null, null, StartingRule.FREE_START).validSides)
    }

    @Test
    fun legalMoveOptionMatchesLeftOnly() {
        val opt = DominoRules.getLegalMoveOption(DominoTile("2-4", 2, 4), 2, 5, StartingRule.DOUBLE_SIX)
        assertTrue(opt.canPlayLeft)
        assertTrue(!opt.canPlayRight)
        assertEquals(listOf(PlaySide.LEFT), opt.validSides)
    }

    @Test
    fun legalMoveOptionMatchesRightOnly() {
        val opt = DominoRules.getLegalMoveOption(DominoTile("4-5", 4, 5), 2, 5, StartingRule.DOUBLE_SIX)
        assertTrue(!opt.canPlayLeft)
        assertTrue(opt.canPlayRight)
        assertEquals(listOf(PlaySide.RIGHT), opt.validSides)
    }

    @Test
    fun legalMoveOptionMatchesBothDistinctEnds() {
        val opt = DominoRules.getLegalMoveOption(DominoTile("2-5", 2, 5), 2, 5, StartingRule.DOUBLE_SIX)
        assertTrue(opt.canPlayLeft && opt.canPlayRight)
        assertEquals(listOf(PlaySide.LEFT, PlaySide.RIGHT), opt.validSides)
    }

    @Test
    fun legalMoveOptionCollapsesDuplicateSideWhenEndsAreEqual() {
        val opt = DominoRules.getLegalMoveOption(DominoTile("3-5", 3, 5), 3, 3, StartingRule.DOUBLE_SIX)
        assertTrue(opt.canPlayLeft && opt.canPlayRight)
        assertEquals(listOf(PlaySide.LEFT), opt.validSides)
    }

    @Test
    fun legalMoveOptionNoMatchReturnsEmptySides() {
        val opt = DominoRules.getLegalMoveOption(DominoTile("1-4", 1, 4), 2, 6, StartingRule.DOUBLE_SIX)
        assertTrue(opt.validSides.isEmpty())
    }

    @Test
    fun getLegalMovesForCurrentTurnReturnsEmptyWhenOutcomePresent() {
        val base = DominoRules.dealRound(seed = 1, startingRule = StartingRule.FREE_START)
        val finished = base.copy(
            outcome = DominoRules.computeRoundOutcome(EndReason.DOMINO, Seat.SOUTH, base.hands)
        )
        assertTrue(DominoRules.getLegalMovesForCurrentTurn(finished).isEmpty())
    }

    @Test
    fun countHandPipsHandlesEmptySingleAndFullDeck() {
        assertEquals(0, DominoRules.countHandPips(emptyList()))
        assertEquals(12, DominoRules.countHandPips(listOf(DominoTile("6-6", 6, 6))))
        assertEquals(168, DominoRules.countHandPips(DominoRules.createDeck()))
    }

    @Test
    fun isBoardLockedReturnsFalseOnEmptyOrPlayableAndTrueWhenBlocked() {
        val hands = mapOf(
            Seat.SOUTH to listOf(DominoTile("1-2", 1, 2)),
            Seat.EAST to listOf(DominoTile("2-3", 2, 3)),
            Seat.NORTH to listOf(DominoTile("3-4", 3, 4)),
            Seat.WEST to listOf(DominoTile("4-5", 4, 5))
        )
        assertTrue(!DominoRules.isBoardLocked(hands, null, null))
        assertTrue(!DominoRules.isBoardLocked(hands, 0, 5))
        assertTrue(DominoRules.isBoardLocked(hands, 0, 6))
    }

    @Test
    fun applyPlayTileIgnoresMissingTileIllegalTileAndFinishedState() {
        val state = DominoRules.dealRound(seed = 10, startingRule = StartingRule.DOUBLE_SIX, scenarioPreset = ScenarioPreset.TRANCA_DRILL)
        assertTrue(DominoRules.applyPlayTile(state, "0-0", PlaySide.INITIAL) === state)
        assertTrue(DominoRules.applyPlayTile(state, "nope", PlaySide.INITIAL) === state)
        val finished = state.copy(outcome = DominoRules.computeRoundOutcome(EndReason.DOMINO, Seat.SOUTH, state.hands))
        assertTrue(DominoRules.applyPlayTile(finished, "6-6", PlaySide.INITIAL) === finished)
    }

    @Test
    fun applyPlayTileLeftOrientsTileAndPrependsBoard() {
        val s0 = customState(
            leftEnd = 4, rightEnd = 6,
            southHand = listOf(DominoTile("1-4", 1, 4), DominoTile("2-2", 2, 2))
        )
        val s1 = DominoRules.applyPlayTile(s0, "1-4", PlaySide.LEFT)
        assertEquals(1, s1.leftEnd)
        assertEquals(6, s1.rightEnd)
        assertEquals(1, s1.board.first().leftPip)
        assertEquals(4, s1.board.first().rightPip)
        assertEquals(2, s1.board.size)
        assertEquals(0, s1.consecutivePasses)
        assertEquals(Seat.EAST, s1.currentTurn)
    }

    @Test
    fun applyPlayTileRightOrientsTileAndAppendsBoard() {
        val s0 = customState(
            leftEnd = 4, rightEnd = 6,
            southHand = listOf(DominoTile("2-6", 2, 6), DominoTile("3-3", 3, 3))
        )
        val s1 = DominoRules.applyPlayTile(s0, "2-6", PlaySide.RIGHT)
        assertEquals(4, s1.leftEnd)
        assertEquals(2, s1.rightEnd)
        assertEquals(6, s1.board.last().leftPip)
        assertEquals(2, s1.board.last().rightPip)
        assertEquals(2, s1.board.size)
    }

    @Test
    fun applyPlayTileResetsConsecutivePassesAfterPlay() {
        val s0 = customState(
            leftEnd = 4, rightEnd = 6,
            southHand = listOf(DominoTile("4-5", 4, 5), DominoTile("1-1", 1, 1)),
            consecutivePasses = 2
        )
        val s1 = DominoRules.applyPlayTile(s0, "4-5", PlaySide.LEFT)
        assertEquals(0, s1.consecutivePasses)
    }

    @Test
    fun applyPlayTileTriggersCuadreCalloutOnNonDoubleMatchingEnds() {
        val s0 = customState(
            leftEnd = 4, rightEnd = 6,
            southHand = listOf(DominoTile("4-6", 4, 6), DominoTile("1-1", 1, 1)),
            eastHand = listOf(DominoTile("5-6", 5, 6))
        )
        val s1 = DominoRules.applyPlayTile(s0, "4-6", PlaySide.LEFT)
        assertEquals(6, s1.leftEnd)
        assertEquals(6, s1.rightEnd)
        assertTrue(s1.outcome == null)
        assertTrue(s1.lastCallout?.title?.contains("CUADRE") == true)
    }

    @Test
    fun applyPlayTileDoesNotTriggerCuadreForDouble() {
        val s0 = customState(
            leftEnd = 6, rightEnd = 6,
            southHand = listOf(DominoTile("6-6", 6, 6), DominoTile("1-1", 1, 1)),
            eastHand = listOf(DominoTile("5-6", 5, 6))
        )
        val s1 = DominoRules.applyPlayTile(s0, "6-6", PlaySide.LEFT)
        assertTrue(s1.outcome == null)
        assertTrue(s1.lastCallout == null)
    }

    @Test
    fun applyPlayTileWithDoubleBlankAwardsChuchazoWhenEnabled() {
        val s0 = customState(
            leftEnd = 0, rightEnd = 4,
            southHand = listOf(DominoTile("0-0", 0, 0)),
            rules = TraditionalRulesConfig(chuchazoBonus = true)
        )
        val s1 = DominoRules.applyPlayTile(s0, "0-0", PlaySide.LEFT)
        assertTrue(s1.outcome!!.isChuchazo)
        assertTrue(!s1.outcome!!.isCapicua)
        assertEquals(20, s1.outcome!!.bonusPoints)
        assertEquals(BonusType.CHUCHAZO, s1.bonuses.single().type)
    }

    @Test
    fun applyPlayTileWithDoubleBlankSkipsChuchazoWhenDisabled() {
        val s0 = customState(
            leftEnd = 0, rightEnd = 4,
            southHand = listOf(DominoTile("0-0", 0, 0)),
            rules = TraditionalRulesConfig(chuchazoBonus = false)
        )
        val s1 = DominoRules.applyPlayTile(s0, "0-0", PlaySide.LEFT)
        assertTrue(!s1.outcome!!.isChuchazo)
        assertEquals(0, s1.outcome!!.bonusPoints)
        assertTrue(s1.bonuses.isEmpty())
    }

    @Test
    fun applyPlayTileSkipsCapicuaWhenRuleDisabled() {
        val s0 = customState(
            leftEnd = 3, rightEnd = 5,
            southHand = listOf(DominoTile("3-5", 3, 5)),
            rules = TraditionalRulesConfig(capicuaBonus = false)
        )
        val s1 = DominoRules.applyPlayTile(s0, "3-5", PlaySide.LEFT)
        assertTrue(!s1.outcome!!.isCapicua)
        assertEquals(0, s1.outcome!!.bonusPoints)
    }

    @Test
    fun applyPlayTileDoubleFinishIsNeverCapicua() {
        val s0 = customState(
            leftEnd = 3, rightEnd = 3,
            southHand = listOf(DominoTile("3-3", 3, 3)),
            rules = TraditionalRulesConfig(capicuaBonus = true)
        )
        val s1 = DominoRules.applyPlayTile(s0, "3-3", PlaySide.LEFT)
        assertTrue(!s1.outcome!!.isCapicua)
        assertEquals(0, s1.outcome!!.bonusPoints)
    }

    @Test
    fun applyPlayTileTriggersTrancaImmediatelyWhenBoardLocks() {
        val s0 = GameRoundState(
            seed = 1, scenarioName = "LockTest", mode = GameMode.SOLO_4HANDS,
            startingRule = StartingRule.FREE_START, rules = TraditionalRulesConfig(),
            hands = mapOf(
                Seat.SOUTH to listOf(DominoTile("4-0", 0, 4), DominoTile("1-1", 1, 1)),
                Seat.EAST to listOf(DominoTile("2-2", 2, 2)),
                Seat.NORTH to listOf(DominoTile("3-3", 3, 3)),
                Seat.WEST to listOf(DominoTile("5-5", 5, 5))
            ),
            board = listOf(PlacedTile(DominoTile("4-6", 4, 6), Seat.WEST, PlaySide.INITIAL, 4, 6, 1)),
            leftEnd = 4, rightEnd = 6, currentTurn = Seat.SOUTH, consecutivePasses = 0,
            history = emptyList(), bonuses = emptyList(), lastCallout = null, outcome = null
        )
        val s1 = DominoRules.applyPlayTile(s0, "4-0", PlaySide.LEFT)
        assertEquals(EndReason.TRANCA, s1.outcome?.reason)
        assertEquals(Team.NS, s1.outcome?.winningTeam)
    }

    @Test
    fun dominoOutcomeAwardsExactLosingTeamPipsPlusBonuses() {
        val s0 = GameRoundState(
            seed = 1, scenarioName = "ScoreTest", mode = GameMode.SOLO_4HANDS,
            startingRule = StartingRule.FREE_START, rules = TraditionalRulesConfig(capicuaBonus = true),
            hands = mapOf(
                Seat.SOUTH to listOf(DominoTile("3-5", 3, 5)),
                Seat.NORTH to listOf(DominoTile("6-6", 6, 6)),
                Seat.EAST to listOf(DominoTile("2-4", 2, 4)),
                Seat.WEST to listOf(DominoTile("5-6", 5, 6))
            ),
            board = listOf(PlacedTile(DominoTile("3-5", 3, 5), Seat.WEST, PlaySide.INITIAL, 3, 5, 1)),
            leftEnd = 3, rightEnd = 5, currentTurn = Seat.SOUTH, consecutivePasses = 0,
            history = emptyList(), bonuses = emptyList(), lastCallout = null, outcome = null
        )
        val s1 = DominoRules.applyPlayTile(s0, "3-5", PlaySide.LEFT)
        assertEquals(17, s1.outcome!!.basePoints)
        assertEquals(25, s1.outcome!!.bonusPoints)
        assertEquals(42, s1.outcome!!.pointsAwarded)
    }

    @Test
    fun trancaTieFavorsNsTeam() {
        val hands = mapOf(
            Seat.SOUTH to listOf(DominoTile("0-5", 0, 5)),
            Seat.NORTH to listOf(DominoTile("2-3", 2, 3)),
            Seat.EAST to listOf(DominoTile("1-4", 1, 4)),
            Seat.WEST to listOf(DominoTile("2-3", 2, 3))
        )
        val outcome = DominoRules.computeRoundOutcome(EndReason.TRANCA, Seat.WEST, hands)
        assertEquals(10, outcome.nsPips)
        assertEquals(10, outcome.ewPips)
        assertEquals(Team.NS, outcome.winningTeam)
        assertEquals(Team.NS, outcome.winnerSeat.team)
    }

    @Test
    fun dominoOutcomeSetsWinnerSeatToLastActor() {
        val hands = mapOf(
            Seat.SOUTH to listOf(DominoTile("6-6", 6, 6)),
            Seat.NORTH to listOf(DominoTile("5-5", 5, 5)),
            Seat.EAST to emptyList(),
            Seat.WEST to listOf(DominoTile("1-1", 1, 1))
        )
        val out = DominoRules.computeRoundOutcome(EndReason.DOMINO, Seat.EAST, hands)
        assertEquals(Seat.EAST, out.winnerSeat)
        assertEquals(Team.EW, out.winningTeam)
        assertEquals(22, out.basePoints)
    }

    @Test
    fun applyPassTurnIgnoredWhenPlayerHasLegalMoveOrOutcomeExists() {
        val state = DominoRules.dealRound(seed = 5, startingRule = StartingRule.FREE_START)
        assertTrue(DominoRules.applyPassTurn(state) === state)
        val done = state.copy(outcome = DominoRules.computeRoundOutcome(EndReason.DOMINO, Seat.SOUTH, state.hands))
        assertTrue(DominoRules.applyPassTurn(done) === done)
    }

    @Test
    fun applyPassTurnFirstPassRespectsPrimerPaseToggle() {
        val base = passScenarioState(consecutivePasses = 0, lastActor = Seat.SOUTH, currentTurn = Seat.EAST, primerPase = true)
        val passedOn = DominoRules.applyPassTurn(base)
        assertEquals(BonusType.PASE_DERECHA, passedOn.bonuses.single().type)
        assertEquals(10, passedOn.bonuses.single().points)
        assertEquals(listOf(4, 6), listOf(passedOn.history.last().passedOnLeft, passedOn.history.last().passedOnRight))

        val off = DominoRules.applyPassTurn(passScenarioState(0, Seat.SOUTH, Seat.EAST, primerPase = false))
        assertTrue(off.bonuses.isEmpty())
    }

    @Test
    fun applyPassTurnThirdPassAwardsPasoCorridoWhenEnabled() {
        val on = DominoRules.applyPassTurn(passScenarioState(2, Seat.SOUTH, Seat.WEST, pasoCorrido = true))
        assertEquals(BonusType.PASO_CORRIDO, on.bonuses.single().type)
        assertEquals(25, on.bonuses.single().points)
        assertEquals(3, on.consecutivePasses)

        val off = DominoRules.applyPassTurn(passScenarioState(2, Seat.SOUTH, Seat.WEST, pasoCorrido = false))
        assertTrue(off.bonuses.isEmpty())
    }

    @Test
    fun applyPassTurnFourthConsecutivePassTriggersTranca() {
        val s = DominoRules.applyPassTurn(passScenarioState(3, Seat.SOUTH, Seat.SOUTH))
        assertEquals(EndReason.TRANCA, s.outcome?.reason)
        assertEquals(4, s.consecutivePasses)
    }

    @Test
    fun swapTilesIgnoresSameSeatOrMissingId() {
        val s = DominoRules.dealRound(seed = 10, scenarioPreset = ScenarioPreset.TRANCA_DRILL)
        assertTrue(DominoRules.swapTilesBetweenHands(s, Seat.SOUTH, "6-6", Seat.SOUTH, "0-6") === s)
        assertTrue(DominoRules.swapTilesBetweenHands(s, Seat.SOUTH, "9-9", Seat.WEST, "0-0") === s)
    }

    @Test
    fun swapTilesMidGamePreservesTurnAndSortedHands() {
        var s = DominoRules.dealRound(seed = 10, scenarioPreset = ScenarioPreset.TRANCA_DRILL)
        s = DominoRules.applyPlayTile(s, "6-6", PlaySide.INITIAL)
        val turnBefore = s.currentTurn
        val swapped = DominoRules.swapTilesBetweenHands(s, Seat.SOUTH, "0-6", Seat.WEST, "0-0")
        assertEquals(turnBefore, swapped.currentTurn)
        assertEquals(DominoRules.sortHand(swapped.hands[Seat.SOUTH]!!), swapped.hands[Seat.SOUTH])
        assertEquals(DominoRules.sortHand(swapped.hands[Seat.WEST]!!), swapped.hands[Seat.WEST])
    }

    @Test
    fun computeSuitStatsStartsZeroAndMarksDeadAtSeven() {
        val empty = DominoRules.dealRound(seed = 1)
        val stats0 = DominoRules.computeSuitStats(empty)
        assertEquals(7, stats0.size)
        stats0.forEach {
            assertEquals(0, it.playedCount)
            assertEquals(7, it.remainingCount)
            assertTrue(!it.isDead)
            assertTrue(it.passedSeats.isEmpty())
        }

        val allSixes = (0..6).mapIndexed { i, b ->
            PlacedTile(DominoTile("$b-6", b, 6), Seat.SOUTH, if (i == 0) PlaySide.INITIAL else PlaySide.RIGHT, b, 6, i + 1)
        }
        val deadState = empty.copy(board = allSixes, leftEnd = 0, rightEnd = 6)
        val sixStat = DominoRules.computeSuitStats(deadState)[6]
        assertEquals(7, sixStat.playedCount)
        assertEquals(0, sixStat.remainingCount)
        assertTrue(sixStat.isDead)
    }

    @Test
    fun computeSuitStatsDeduplicatesRepeatedPassesOnSamePip() {
        val s = DominoRules.dealRound(seed = 1).copy(
            history = listOf(
                MoveRecord(1, Seat.EAST, false, passedOnLeft = 3, passedOnRight = 5),
                MoveRecord(2, Seat.EAST, false, passedOnLeft = 3, passedOnRight = 2)
            )
        )
        val stats = DominoRules.computeSuitStats(s)
        assertEquals(listOf(Seat.EAST), stats[3].passedSeats)
        assertEquals(listOf(Seat.EAST), stats[5].passedSeats)
        assertEquals(listOf(Seat.EAST), stats[2].passedSeats)
        assertTrue(stats[4].passedSeats.isEmpty())
    }

    @Test
    fun evaluateTacticalMovesReturnsSortedClampedScores() {
        val s = DominoRules.dealRound(seed = 42, startingRule = StartingRule.FREE_START)
        val hints = DominoRules.evaluateTacticalMoves(s)
        assertTrue(hints.isNotEmpty())
        assertTrue(hints.all { it.score in 10..99 })
        for (i in 0 until hints.lastIndex) {
            assertTrue(hints[i].score >= hints[i + 1].score)
        }
    }

    @Test
    fun evaluateTacticalMovesEmptyWhenNoMovesOrFinished() {
        val forcedPass = passScenarioState(0, Seat.SOUTH, Seat.EAST)
        assertTrue(DominoRules.evaluateTacticalMoves(forcedPass).isEmpty())
        val done = forcedPass.copy(outcome = DominoRules.computeRoundOutcome(EndReason.TRANCA, Seat.SOUTH, forcedPass.hands))
        assertTrue(DominoRules.evaluateTacticalMoves(done).isEmpty())
    }

    @Test
    fun pickBotMoveReturnsExpertTopHintAndNullOnPass() {
        val s = DominoRules.dealRound(seed = 42, startingRule = StartingRule.FREE_START)
        val top = DominoRules.evaluateTacticalMoves(s).first()
        val expert = DominoRules.pickBotMove(s, BotDifficulty.EXPERT)
        assertEquals(top.tile.id to top.side, expert)

        val forcedPass = passScenarioState(0, Seat.SOUTH, Seat.EAST)
        assertTrue(DominoRules.pickBotMove(forcedPass, BotDifficulty.EXPERT) == null)
        assertTrue(DominoRules.pickBotMove(forcedPass, BotDifficulty.MEDIUM) == null)
        assertTrue(DominoRules.pickBotMove(forcedPass, BotDifficulty.EASY) == null)
    }

    @Test
    fun pickBotMoveEasyAndMediumAlwaysPickLegalMoves() {
        val s = DominoRules.dealRound(seed = 55, startingRule = StartingRule.FREE_START)
        val legalIds = DominoRules.getLegalMovesForCurrentTurn(s).map { it.tile.id }.toSet()
        repeat(20) { i ->
            val easy = DominoRules.pickBotMove(s, BotDifficulty.EASY, kotlin.random.Random(i))!!
            val med = DominoRules.pickBotMove(s, BotDifficulty.MEDIUM, kotlin.random.Random(i))!!
            assertTrue(legalIds.contains(easy.first))
            assertTrue(legalIds.contains(med.first))
        }
    }

    private fun customState(
        leftEnd: Int,
        rightEnd: Int,
        southHand: List<DominoTile>,
        consecutivePasses: Int = 0,
        rules: TraditionalRulesConfig = TraditionalRulesConfig(),
        eastHand: List<DominoTile> = listOf(DominoTile("0-1", 0, 1))
    ): GameRoundState = GameRoundState(
        seed = 1,
        scenarioName = "Custom",
        mode = GameMode.SOLO_4HANDS,
        startingRule = StartingRule.FREE_START,
        rules = rules,
        hands = mapOf(
            Seat.SOUTH to southHand,
            Seat.EAST to eastHand,
            Seat.NORTH to listOf(DominoTile("0-2", 0, 2)),
            Seat.WEST to listOf(DominoTile("0-3", 0, 3))
        ),
        board = listOf(PlacedTile(DominoTile("$leftEnd-$rightEnd", minOf(leftEnd, rightEnd), maxOf(leftEnd, rightEnd)), Seat.WEST, PlaySide.INITIAL, leftEnd, rightEnd, 1)),
        leftEnd = leftEnd,
        rightEnd = rightEnd,
        currentTurn = Seat.SOUTH,
        consecutivePasses = consecutivePasses,
        history = emptyList(),
        bonuses = emptyList(),
        lastCallout = null,
        outcome = null
    )

    private fun passScenarioState(
        consecutivePasses: Int,
        lastActor: Seat,
        currentTurn: Seat,
        primerPase: Boolean = true,
        pasoCorrido: Boolean = true
    ): GameRoundState = GameRoundState(
        seed = 1,
        scenarioName = "PassTest",
        mode = GameMode.SOLO_4HANDS,
        startingRule = StartingRule.FREE_START,
        rules = TraditionalRulesConfig(primerPaseBonus = primerPase, pasoCorridoBonus = pasoCorrido),
        hands = mapOf(
            Seat.SOUTH to listOf(DominoTile("0-1", 0, 1)),
            Seat.EAST to listOf(DominoTile("0-2", 0, 2)),
            Seat.NORTH to listOf(DominoTile("0-3", 0, 3)),
            Seat.WEST to listOf(DominoTile("1-2", 1, 2))
        ),
        board = listOf(PlacedTile(DominoTile("4-6", 4, 6), lastActor, PlaySide.INITIAL, 4, 6, 1)),
        leftEnd = 4,
        rightEnd = 6,
        currentTurn = currentTurn,
        consecutivePasses = consecutivePasses,
        history = listOf(MoveRecord(1, lastActor, true, DominoTile("4-6", 4, 6), PlaySide.INITIAL, null, null, 4, 6)),
        bonuses = emptyList(),
        lastCallout = null,
        outcome = null
    )
}
