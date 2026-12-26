package com.dominotactico.app.game

import com.dominotactico.app.model.PlaySide
import com.dominotactico.app.model.PlacedTile
import kotlin.math.max
import kotlin.math.min

enum class LayoutDir(val dx: Int, val dy: Int) {
    E(1, 0),
    W(-1, 0),
    N(0, -1),
    S(0, 1)
}

enum class LayoutBranch {
    CENTER,
    LEFT,
    RIGHT
}

data class PositionedNode(
    val placed: PlacedTile,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val isHorizontal: Boolean,
    val firstPip: Int,
    val secondPip: Int,
    val inwardHalfX: Float,
    val inwardHalfY: Float,
    val outwardHalfX: Float,
    val outwardHalfY: Float,
    val dir: LayoutDir,
    val branch: LayoutBranch,
    val branchStepIndex: Int,
    val playOrder: Int,
    val isLeftEnd: Boolean,
    val isRightEnd: Boolean,
    val isLatest: Boolean
)

data class BoardLayoutResult(
    val nodes: List<PositionedNode>,
    val totalW: Float,
    val totalH: Float,
    val midX: Float,
    val midY: Float
)

/**
 * Pure non-self-intersecting Boustrophedon (serpentine S-curve) layout engine.
 * - Left branch snakes strictly North (y < 0).
 * - Right branch snakes strictly South (y > 0).
 * Mathematically guaranteed zero overlaps even when all 28 dominoes play on a single branch.
 */
object BoardLayout {

    const val DEFAULT_GAP: Float = 3f

    fun getSerpentineStepDir(
        stepIdx: Int,
        branch: LayoutBranch,
        isPortraitFlow: Boolean
    ): LayoutDir {
        val firstRowLen = if (isPortraitFlow) 1 else 2
        val rowLen = if (isPortraitFlow) 3 else 5
        val turnDir = if (branch == LayoutBranch.LEFT) LayoutDir.N else LayoutDir.S
        val initialHorizDir = if (branch == LayoutBranch.LEFT) LayoutDir.W else LayoutDir.E
        val oppositeHorizDir = if (branch == LayoutBranch.LEFT) LayoutDir.E else LayoutDir.W

        if (stepIdx < firstRowLen) return initialHorizDir

        val rem = stepIdx - firstRowLen
        val cyclePeriod = 1 + rowLen
        val cycleIdx = rem / cyclePeriod
        val posInCycle = rem % cyclePeriod

        if (posInCycle == 0) return turnDir
        return if (cycleIdx % 2 == 0) oppositeHorizDir else initialHorizDir
    }

    fun compute(
        board: List<PlacedTile>,
        isPortraitFlow: Boolean,
        tileShort: Float,
        gap: Float = DEFAULT_GAP
    ): BoardLayoutResult? {
        if (board.isEmpty()) return null

        val s = tileShort
        val l = tileShort * 2f

        var initialIdx = board.indexOfFirst { it.side == PlaySide.INITIAL }
        if (initialIdx == -1) initialIdx = board.size / 2

        val centerTile = board[initialIdx]
        val leftBranch = board.subList(0, initialIdx).reversed()
        val rightBranch = board.subList(initialIdx + 1, board.size)

        val maxMoveIndex = board.maxOfOrNull { it.moveIndex } ?: 0
        val playOrderByMove = board
            .sortedBy { it.moveIndex }
            .mapIndexed { idx, item -> item.moveIndex to (idx + 1) }
            .toMap()

        val nodes = ArrayList<PositionedNode>(board.size)

        nodes.add(
            PositionedNode(
                placed = centerTile,
                x = 0f,
                y = 0f,
                w = l,
                h = s,
                isHorizontal = true,
                firstPip = centerTile.leftPip,
                secondPip = centerTile.rightPip,
                inwardHalfX = -s / 2f,
                inwardHalfY = 0f,
                outwardHalfX = s / 2f,
                outwardHalfY = 0f,
                dir = LayoutDir.E,
                branch = LayoutBranch.CENTER,
                branchStepIndex = 0,
                playOrder = playOrderByMove[centerTile.moveIndex] ?: 1,
                isLeftEnd = leftBranch.isEmpty(),
                isRightEnd = rightBranch.isEmpty(),
                isLatest = centerTile.moveIndex == maxMoveIndex
            )
        )

        fun placeBranch(items: List<PlacedTile>, branch: LayoutBranch) {
            var prevOutX = if (branch == LayoutBranch.LEFT) -s / 2f else s / 2f
            var prevOutY = 0f

            items.forEachIndexed { idx, item ->
                val dir = getSerpentineStepDir(idx, branch, isPortraitFlow)
                val inX = prevOutX + dir.dx * (s + gap)
                val inY = prevOutY + dir.dy * (s + gap)
                val outX = inX + dir.dx * s
                val outY = inY + dir.dy * s

                val x = (inX + outX) / 2f
                val y = (inY + outY) / 2f
                val isHorizontal = dir.dx != 0
                val w = if (isHorizontal) l else s
                val h = if (isHorizontal) s else l

                val inwardPip = if (branch == LayoutBranch.LEFT) item.rightPip else item.leftPip
                val outwardPip = if (branch == LayoutBranch.LEFT) item.leftPip else item.rightPip

                val firstPip: Int
                val secondPip: Int
                if (dir == LayoutDir.E || dir == LayoutDir.S) {
                    firstPip = inwardPip
                    secondPip = outwardPip
                } else {
                    firstPip = outwardPip
                    secondPip = inwardPip
                }

                nodes.add(
                    PositionedNode(
                        placed = item,
                        x = x,
                        y = y,
                        w = w,
                        h = h,
                        isHorizontal = isHorizontal,
                        firstPip = firstPip,
                        secondPip = secondPip,
                        inwardHalfX = inX,
                        inwardHalfY = inY,
                        outwardHalfX = outX,
                        outwardHalfY = outY,
                        dir = dir,
                        branch = branch,
                        branchStepIndex = idx + 1,
                        playOrder = playOrderByMove[item.moveIndex] ?: (idx + 2),
                        isLeftEnd = branch == LayoutBranch.LEFT && idx == items.lastIndex,
                        isRightEnd = branch == LayoutBranch.RIGHT && idx == items.lastIndex,
                        isLatest = item.moveIndex == maxMoveIndex
                    )
                )

                prevOutX = outX
                prevOutY = outY
            }
        }

        placeBranch(leftBranch, LayoutBranch.LEFT)
        placeBranch(rightBranch, LayoutBranch.RIGHT)

        var minX = -l / 2f
        var maxX = l / 2f
        var minY = -s / 2f
        var maxY = s / 2f
        val pad = 12f

        for (n in nodes) {
            minX = min(minX, n.x - n.w / 2f - pad)
            maxX = max(maxX, n.x + n.w / 2f + pad)
            minY = min(minY, n.y - n.h / 2f - pad)
            maxY = max(maxY, n.y + n.h / 2f + pad)
        }

        return BoardLayoutResult(
            nodes = nodes,
            totalW = max(92f, maxX - minX),
            totalH = max(92f, maxY - minY),
            midX = (minX + maxX) / 2f,
            midY = (minY + maxY) / 2f
        )
    }
}
