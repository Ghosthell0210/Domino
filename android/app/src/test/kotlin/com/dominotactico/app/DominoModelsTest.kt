package com.dominotactico.app

import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DominoModelsTest {

    @Test
    fun teamLabelsAndShortLabelsArePopulated() {
        assertEquals("S/N", Team.NS.shortLabel)
        assertEquals("E/O", Team.EW.shortLabel)
        assertTrue(Team.NS.label.isNotBlank())
        assertTrue(Team.EW.label.isNotBlank())
    }

    @Test
    fun seatOrderContainsFourSeatsClockwise() {
        assertEquals(listOf(Seat.SOUTH, Seat.EAST, Seat.NORTH, Seat.WEST), Seat.ORDER)
        assertEquals(4, Seat.entries.size)
    }

    @Test
    fun seatPartnerIsInvolutiveAndSameTeam() {
        Seat.ORDER.forEach { seat ->
            assertEquals(seat, seat.partner.partner)
            assertEquals(seat.team, seat.partner.team)
            assertTrue(seat != seat.partner)
        }
    }

    @Test
    fun seatNextCyclesThroughAllFourSeats() {
        var current = Seat.SOUTH
        val visited = mutableListOf<Seat>()
        repeat(4) {
            visited.add(current)
            current = current.next()
        }
        assertEquals(Seat.ORDER, visited)
        assertEquals(Seat.SOUTH, current)
    }

    @Test
    fun seatPreviousIsExactInverseOfNext() {
        Seat.ORDER.forEach { seat ->
            assertEquals(seat, seat.next().previous())
            assertEquals(seat, seat.previous().next())
        }
    }

    @Test
    fun seatTeamsAlternateAroundTheTable() {
        assertEquals(Team.NS, Seat.SOUTH.team)
        assertEquals(Team.EW, Seat.EAST.team)
        assertEquals(Team.NS, Seat.NORTH.team)
        assertEquals(Team.EW, Seat.WEST.team)
    }

    @Test
    fun tileIsDoubleMatchesEqualEndsAcrossDeck() {
        val deck = DominoRules.createDeck()
        deck.forEach { tile ->
            assertEquals(tile.a == tile.b, tile.isDouble)
        }
    }

    @Test
    fun deckTotalPipsEqual168() {
        val deck = DominoRules.createDeck()
        assertEquals(168, deck.sumOf { it.pips })
        assertEquals(12, DominoTile("6-6", 6, 6).pips)
        assertEquals(0, DominoTile("0-0", 0, 0).pips)
    }

    @Test
    fun traditionalRulesConfigDefaultsMatchSpecification() {
        val cfg = TraditionalRulesConfig()
        assertTrue(cfg.capicuaBonus)
        assertTrue(cfg.pasoCorridoBonus)
        assertTrue(cfg.primerPaseBonus)
        assertTrue(cfg.chuchazoBonus)
        assertEquals(100, cfg.targetScore)
    }

    @Test
    fun tileScaleMultipliersStrictlyDecrease() {
        assertTrue(TileScaleMode.AUTO.multiplier > TileScaleMode.COMPACT.multiplier)
        assertTrue(TileScaleMode.COMPACT.multiplier > TileScaleMode.MINI.multiplier)
        assertEquals(1.0f, TileScaleMode.AUTO.multiplier, 1e-5f)
    }

    @Test
    fun botSpeedDelaysStrictlyIncrease() {
        assertTrue(BotSpeed.FAST.delayMs < BotSpeed.NORMAL.delayMs)
        assertTrue(BotSpeed.NORMAL.delayMs < BotSpeed.SLOW.delayMs)
    }

    @Test
    fun uiStateUndoRedoAndCurrentStateReflectTimelineIndex() {
        val empty = DominoUiState()
        assertNull(empty.currentState)
        assertFalse(empty.canUndo)
        assertFalse(empty.canRedo)

        val r0 = DominoRules.dealRound(seed = 100)
        val r1 = DominoRules.applyPlayTile(r0, "6-6", PlaySide.INITIAL)
        val sStart = DominoUiState(timeline = listOf(r0, r1), timelineIndex = 0)
        assertFalse(sStart.canUndo)
        assertTrue(sStart.canRedo)
        assertEquals(r0, sStart.currentState)

        val sEnd = sStart.copy(timelineIndex = 1)
        assertTrue(sEnd.canUndo)
        assertFalse(sEnd.canRedo)
        assertEquals(r1, sEnd.currentState)
    }

    @Test
    fun appPreferencesDefaultsAreSane() {
        val prefs = AppPreferences()
        assertEquals(GameMode.SOLO_4HANDS, prefs.mode)
        assertEquals(StartingRule.DOUBLE_SIX, prefs.startingRule)
        assertEquals(ScenarioPreset.STANDARD, prefs.scenarioPreset)
        assertTrue(prefs.coloredPips)
        assertTrue(prefs.soundEnabled)
        assertTrue(prefs.hapticsEnabled)
        assertFalse(prefs.revealBotHands)
        assertEquals(TileScaleMode.AUTO, prefs.tileScaleMode)
        assertEquals(BotDifficulty.EXPERT, prefs.botDifficulty)
        assertEquals(BotSpeed.NORMAL, prefs.botSpeed)
    }

    @Test
    fun sessionScoreDefaultsToZero() {
        val score = SessionScore()
        assertEquals(0, score.ns)
        assertEquals(0, score.ew)
        assertEquals(0, score.handsPlayed)
    }

    @Test
    fun enumEntryCountsMatchAppContract() {
        assertEquals(2, GameMode.entries.size)
        assertEquals(2, StartingRule.entries.size)
        assertEquals(5, ScenarioPreset.entries.size)
        assertEquals(3, BotDifficulty.entries.size)
        assertEquals(3, BotSpeed.entries.size)
        assertEquals(3, TileScaleMode.entries.size)
        assertEquals(3, TacticalTab.entries.size)
        assertEquals(4, BonusType.entries.size)
        assertEquals(2, EndReason.entries.size)
        assertEquals(3, CalloutTone.entries.size)
    }
}
