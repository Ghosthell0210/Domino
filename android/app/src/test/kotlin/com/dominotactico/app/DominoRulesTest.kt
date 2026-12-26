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
}
