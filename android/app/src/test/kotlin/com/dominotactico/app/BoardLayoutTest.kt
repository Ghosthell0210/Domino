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

    @Test
    fun emptyBoardReturnsNull() {
        assertTrue(BoardLayout.compute(emptyList(), true, 20f) == null)
        assertTrue(BoardLayout.compute(emptyList(), false, 20f) == null)
    }

    @Test
    fun singleCenterTileFlagsAndPlayOrder() {
        val board = makeSyntheticChain(0, 0)
        val layout = BoardLayout.compute(board, true, 22f)!!
        assertEquals(1, layout.nodes.size)
        val n = layout.nodes.first()
        assertEquals(LayoutBranch.CENTER, n.branch)
        assertEquals(1, n.playOrder)
        assertTrue(n.isLeftEnd)
        assertTrue(n.isRightEnd)
        assertTrue(n.isLatest)
        assertTrue(n.isHorizontal)
        assertEquals(44f, n.w, 1e-4f)
        assertEquals(22f, n.h, 1e-4f)
    }

    @Test
    fun twoTilesLeftOnlyFlagsAndConnectivity() {
        val board = makeSyntheticChain(1, 0)
        val layout = BoardLayout.compute(board, true, 20f)!!
        assertEquals(2, layout.nodes.size)
        assertNoOverlaps(layout.nodes, BoardLayout.DEFAULT_GAP)
        assertChainConnectivity(layout.nodes, 20f, BoardLayout.DEFAULT_GAP)
        assertEquals(1, layout.nodes.count { it.isLeftEnd })
        assertEquals(1, layout.nodes.count { it.isRightEnd })
        assertEquals(1, layout.nodes.count { it.isLatest })
    }

    @Test
    fun twoTilesRightOnlyFlagsAndConnectivity() {
        val board = makeSyntheticChain(0, 1)
        val layout = BoardLayout.compute(board, false, 20f)!!
        assertEquals(2, layout.nodes.size)
        assertNoOverlaps(layout.nodes, BoardLayout.DEFAULT_GAP)
        assertChainConnectivity(layout.nodes, 20f, BoardLayout.DEFAULT_GAP)
        assertEquals(1, layout.nodes.count { it.isLeftEnd })
        assertEquals(1, layout.nodes.count { it.isRightEnd })
        assertEquals(1, layout.nodes.count { it.isLatest })
    }

    @Test fun incrementalSize5ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(2, 2)) }
    @Test fun incrementalSize10ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(4, 5)) }
    @Test fun incrementalSize15ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(7, 7)) }
    @Test fun incrementalSize20ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(10, 9)) }
    @Test fun incrementalSize25ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(12, 12)) }
    @Test fun asymmetricSplit20And7ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(20, 7)) }
    @Test fun asymmetricSplit7And20ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(7, 20)) }
    @Test fun asymmetricSplit24And3ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(24, 3)) }
    @Test fun asymmetricSplit3And24ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(3, 24)) }
    @Test fun asymmetricSplit1And26ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(1, 26)) }
    @Test fun asymmetricSplit26And1ZeroOverlaps() { verifyBothOrientations(makeSyntheticChain(26, 1)) }

    private fun verifyBothOrientations(board: List<PlacedTile>, tileShort: Float = 20f, gap: Float = BoardLayout.DEFAULT_GAP) {
        for (portrait in listOf(true, false)) {
            val layout = BoardLayout.compute(board, portrait, tileShort, gap)!!
            assertEquals(board.size, layout.nodes.size)
            assertNoOverlaps(layout.nodes, gap)
            assertChainConnectivity(layout.nodes, tileShort, gap)
        }
    }

    @Test
    fun playOrderIsConsecutiveEvenWithGappedMoveIndicesFromPasses() {
        val raw = makeSyntheticChain(5, 5)
        val gapped = raw.map { it.copy(moveIndex = it.moveIndex * 3 + 1) }
        val layout = BoardLayout.compute(gapped, true, 20f)!!
        val orders = layout.nodes.map { it.playOrder }.sorted()
        assertEquals((1..gapped.size).toList(), orders)
        val latest = layout.nodes.filter { it.isLatest }
        assertEquals(1, latest.size)
        assertEquals(gapped.size, latest.first().playOrder)
    }

    @Test
    fun boundingBoxEnclosesAllNodesWithPadding() {
        val board = makeSyntheticChain(13, 14)
        for (portrait in listOf(true, false)) {
            val layout = BoardLayout.compute(board, portrait, 22f)!!
            val leftBound = layout.midX - layout.totalW / 2f
            val rightBound = layout.midX + layout.totalW / 2f
            val topBound = layout.midY - layout.totalH / 2f
            val bottomBound = layout.midY + layout.totalH / 2f
            layout.nodes.forEach { n ->
                assertTrue(n.x - n.w / 2f >= leftBound - 1e-3f)
                assertTrue(n.x + n.w / 2f <= rightBound + 1e-3f)
                assertTrue(n.y - n.h / 2f >= topBound - 1e-3f)
                assertTrue(n.y + n.h / 2f <= bottomBound + 1e-3f)
            }
        }
    }

    @Test
    fun customGapsZeroSixAndTwelveMaintainClearanceAndConnectivity() {
        val board = makeSyntheticChain(10, 10)
        for (gap in listOf(0f, 6f, 12f)) {
            verifyBothOrientations(board, tileShort = 20f, gap = gap)
        }
    }

    @Test
    fun minAndMaxTileShortDimensionsZeroOverlaps() {
        val board = makeSyntheticChain(13, 14)
        verifyBothOrientations(board, tileShort = 17f)
        verifyBothOrientations(board, tileShort = 28f)
    }

    @Test
    fun branchesStayStrictlySeparatedVerticallyFromCenter() {
        val board = makeSyntheticChain(13, 14)
        for (portrait in listOf(true, false)) {
            val layout = BoardLayout.compute(board, portrait, 20f)!!
            layout.nodes.filter { it.branch == LayoutBranch.LEFT }.forEach {
                assertTrue("Rama izquierda debe ir hacia Norte (y<=0), got ${it.y}", it.y <= 0.001f)
            }
            layout.nodes.filter { it.branch == LayoutBranch.RIGHT }.forEach {
                assertTrue("Rama derecha debe ir hacia Sur (y>=0), got ${it.y}", it.y >= -0.001f)
            }
        }
    }

    @Test
    fun serpentineNeverImmediatelyReversesDirection() {
        for (branch in listOf(LayoutBranch.LEFT, LayoutBranch.RIGHT)) {
            for (portrait in listOf(true, false)) {
                var prev = BoardLayout.getSerpentineStepDir(0, branch, portrait)
                for (step in 1..27) {
                    val cur = BoardLayout.getSerpentineStepDir(step, branch, portrait)
                    val isReversal = (prev.dx == -cur.dx && prev.dx != 0) || (prev.dy == -cur.dy && prev.dy != 0)
                    assertTrue("Reversión inmediata en $branch portrait=$portrait paso=$step", !isReversal)
                    prev = cur
                }
            }
        }
    }

    @Test
    fun nodeDimensionsMatchOrientationFlag() {
        val board = makeSyntheticChain(12, 12)
        val s = 21f
        val layout = BoardLayout.compute(board, true, s)!!
        layout.nodes.forEach { n ->
            if (n.isHorizontal) {
                assertEquals(s * 2f, n.w, 1e-4f)
                assertEquals(s, n.h, 1e-4f)
            } else {
                assertEquals(s, n.w, 1e-4f)
                assertEquals(s * 2f, n.h, 1e-4f)
            }
        }
    }

    @Test
    fun fallbackWhenNoInitialMarkerStillPlacesAllNodesCleanly() {
        val board = makeSyntheticChain(6, 6).map {
            if (it.side == PlaySide.INITIAL) it.copy(side = PlaySide.RIGHT) else it
        }
        val layout = BoardLayout.compute(board, true, 20f)!!
        assertEquals(board.size, layout.nodes.size)
        assertNoOverlaps(layout.nodes, BoardLayout.DEFAULT_GAP)
        assertEquals(1, layout.nodes.count { it.branch == LayoutBranch.CENTER })
    }
}
