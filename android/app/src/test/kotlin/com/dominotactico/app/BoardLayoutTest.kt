package com.dominotactico.app

import com.dominotactico.app.game.BoardLayout
import com.dominotactico.app.game.DominoRules
import com.dominotactico.app.game.LayoutBranch
import com.dominotactico.app.game.PositionedNode
import com.dominotactico.app.model.DominoTile
import com.dominotactico.app.model.PlacedTile
import com.dominotactico.app.model.PlaySide
import com.dominotactico.app.model.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class BoardLayoutTest {

    private fun makeSyntheticChain(leftCount: Int, rightCount: Int): List<PlacedTile> {
        val deck = DominoRules.createDeck()
        var idx = 0
        fun nextTile(): DominoTile = deck[idx++ % deck.size]

        val initial = nextTile()
        var currentLeft = initial.a
        var currentRight = initial.b
        var moveIndex = 1

        val board = mutableListOf(
            PlacedTile(
                tile = initial,
                playedBy = Seat.SOUTH,
                side = PlaySide.INITIAL,
                leftPip = currentLeft,
                rightPip = currentRight,
                moveIndex = moveIndex++
            )
        )

        repeat(leftCount) {
            val t = nextTile()
            val outward = (currentLeft + 1) % 7
            val placed = PlacedTile(
                tile = t.copy(a = min(outward, currentLeft), b = max(outward, currentLeft)),
                playedBy = Seat.EAST,
                side = PlaySide.LEFT,
                leftPip = outward,
                rightPip = currentLeft,
                moveIndex = moveIndex++
            )
            currentLeft = outward
            board.add(0, placed)
        }

        repeat(rightCount) {
            val t = nextTile()
            val outward = (currentRight + 2) % 7
            val placed = PlacedTile(
                tile = t.copy(a = min(outward, currentRight), b = max(outward, currentRight)),
                playedBy = Seat.NORTH,
                side = PlaySide.RIGHT,
                leftPip = currentRight,
                rightPip = outward,
                moveIndex = moveIndex++
            )
            currentRight = outward
            board.add(placed)
        }

        return board
    }

    private fun assertNoOverlaps(nodes: List<PositionedNode>, minClearance: Float) {
        for (i in nodes.indices) {
            val a = nodes[i]
            val aL = a.x - a.w / 2f
            val aR = a.x + a.w / 2f
            val aT = a.y - a.h / 2f
            val aB = a.y + a.h / 2f

            for (j in i + 1 until nodes.size) {
                val b = nodes[j]
                val bL = b.x - b.w / 2f
                val bR = b.x + b.w / 2f
                val bT = b.y - b.h / 2f
                val bB = b.y + b.h / 2f

                val hGap = max(bL - aR, aL - bR)
                val vGap = max(bT - aB, aT - bB)
                val separation = max(hGap, vGap)

                assertTrue(
                    "Colisión entre jugada #${a.placed.moveIndex} y #${b.placed.moveIndex}: separación=$separation",
                    separation >= minClearance - 1e-4f
                )
            }
        }
    }

    private data class HalfAnchor(val x: Float, val y: Float, val pip: Int)

    private fun halvesOf(node: PositionedNode, tileShort: Float): Pair<HalfAnchor, HalfAnchor> {
        val off = tileShort / 2f
        return if (node.isHorizontal) {
            HalfAnchor(node.x - off, node.y, node.firstPip) to
                HalfAnchor(node.x + off, node.y, node.secondPip)
        } else {
            HalfAnchor(node.x, node.y - off, node.firstPip) to
                HalfAnchor(node.x, node.y + off, node.secondPip)
        }
    }

    private fun assertChainConnectivity(nodes: List<PositionedNode>, tileShort: Float, gap: Float) {
        val center = nodes.find { it.branch == LayoutBranch.CENTER }
        assertNotNull("Debe existir la ficha central de salida", center)
        val (centerFirst, centerSecond) = halvesOf(center!!, tileShort)

        for (branch in listOf(LayoutBranch.LEFT, LayoutBranch.RIGHT)) {
            val branchNodes = nodes
                .filter { it.branch == branch }
                .sortedBy { it.branchStepIndex }
            var prev = if (branch == LayoutBranch.LEFT) centerFirst else centerSecond
            val expectedDist = tileShort + gap

            for (node in branchNodes) {
                val (h1, h2) = halvesOf(node, tileShort)
                val d1 = abs(h1.x - prev.x) + abs(h1.y - prev.y)
                val d2 = abs(h2.x - prev.x) + abs(h2.y - prev.y)

                when {
                    abs(d1 - expectedDist) < 1e-3f -> {
                        assertEquals("Pinta desalineada en $branch #${node.branchStepIndex}", prev.pip, h1.pip)
                        prev = h2
                    }

                    abs(d2 - expectedDist) < 1e-3f -> {
                        assertEquals("Pinta desalineada en $branch #${node.branchStepIndex}", prev.pip, h2.pip)
                        prev = h1
                    }

                    else -> fail("Cadena rota en $branch #${node.branchStepIndex}: d1=$d1 d2=$d2 esperado=$expectedDist")
                }
            }
        }
    }

    @Test
    fun balanced28TilesZeroOverlapsAndExactConnectivity() {
        val board = makeSyntheticChain(13, 14)
        assertEquals(28, board.size)
        for (portrait in listOf(true, false)) {
            val layout = BoardLayout.compute(board, portrait, tileShort = 22f, gap = BoardLayout.DEFAULT_GAP)
            assertNotNull(layout)
            assertEquals(28, layout!!.nodes.size)
            assertNoOverlaps(layout.nodes, BoardLayout.DEFAULT_GAP)
            assertChainConnectivity(layout.nodes, 22f, BoardLayout.DEFAULT_GAP)
        }
    }

    @Test
    fun all27TilesOnLeftBranchZeroOverlaps() {
        val board = makeSyntheticChain(27, 0)
        for (portrait in listOf(true, false)) {
            val layout = BoardLayout.compute(board, portrait, tileShort = 20f, gap = BoardLayout.DEFAULT_GAP)
            assertNotNull(layout)
            assertNoOverlaps(layout!!.nodes, BoardLayout.DEFAULT_GAP)
            assertChainConnectivity(layout.nodes, 20f, BoardLayout.DEFAULT_GAP)
        }
    }

    @Test
    fun all27TilesOnRightBranchZeroOverlaps() {
        val board = makeSyntheticChain(0, 27)
        for (portrait in listOf(true, false)) {
            val layout = BoardLayout.compute(board, portrait, tileShort = 20f, gap = BoardLayout.DEFAULT_GAP)
            assertNotNull(layout)
            assertNoOverlaps(layout!!.nodes, BoardLayout.DEFAULT_GAP)
            assertChainConnectivity(layout.nodes, 20f, BoardLayout.DEFAULT_GAP)
        }
    }
}
