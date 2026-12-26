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
 * - Doubles are placed perpendicular ("atravesados") to the chain direction:
 *   center double is vertical, doubles on horizontal runs (E/W) are vertical,
 *   and doubles on vertical turns (N/S) are horizontal.
 * - Left branch snakes strictly North (y <= 0).
 * - Right branch snakes strictly South (y >= 0).
 * Row bands expand dynamically to contain perpendicular doubles, mathematically
 * guaranteeing zero overlaps even when all 28 dominoes play on a single branch.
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
        val firstRowLen = if (isPortraitFlow) 1 else 2
        val rowLen = if (isPortraitFlow) 3 else 5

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

        // Traditional domino rule: center double stands vertical so branches attach to its sides;
        // a non-double opening tile (FREE_START) lies horizontal.
        val centerIsDouble = centerTile.tile.isDouble
        val centerIsHorizontal = !centerIsDouble
        val centerW = if (centerIsHorizontal) l else s
        val centerH = if (centerIsHorizontal) s else l

        nodes.add(
            PositionedNode(
                placed = centerTile,
                x = 0f,
                y = 0f,
                w = centerW,
                h = centerH,
                isHorizontal = centerIsHorizontal,
                firstPip = centerTile.leftPip,
                secondPip = centerTile.rightPip,
                inwardHalfX = if (centerIsDouble) 0f else -s / 2f,
                inwardHalfY = 0f,
                outwardHalfX = if (centerIsDouble) 0f else s / 2f,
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

        // Shared row-0 half-height prevents cross-branch collisions when row 1 of one branch
        // wraps over a perpendicular double sitting in row 0 of the center or opposite branch.
        fun maxRowHalfHeight(items: List<PlacedTile>, from: Int, toExclusive: Int): Float {
            var halfH = s / 2f
            for (i in from until min(items.size, toExclusive)) {
                if (items[i].tile.isDouble) {
                    halfH = s
                    break
                }
            }
            return halfH
        }

        val row0HalfH = max(
            centerH / 2f,
            max(
                maxRowHalfHeight(leftBranch, 0, firstRowLen),
                maxRowHalfHeight(rightBranch, 0, firstRowLen)
            )
        )

        fun placeBranch(items: List<PlacedTile>, branch: LayoutBranch) {
            if (items.isEmpty()) return

            val dyTurn = if (branch == LayoutBranch.LEFT) -1 else 1
            val initDx = if (branch == LayoutBranch.LEFT) -1 else 1

            var prevEdgeX = initDx * (centerW / 2f)
            var rowY = 0f
            var prevRowHalfH = row0HalfH
            var prevDx = initDx

            fun addTileNode(
                idx: Int,
                item: PlacedTile,
                dir: LayoutDir,
                x: Float,
                y: Float,
                w: Float,
                h: Float,
                isHorizontal: Boolean
            ) {
                val isDouble = item.tile.isDouble
                val halfOff = s / 2f
                val inX = if (isDouble) x else x - dir.dx * halfOff
                val inY = if (isDouble) y else y - dir.dy * halfOff
                val outX = if (isDouble) x else x + dir.dx * halfOff
                val outY = if (isDouble) y else y + dir.dy * halfOff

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
            }

            // Row 0 starting from the center tile edge
            var idx = 0
            while (idx < items.size && idx < firstRowLen) {
                val item = items[idx]
                val dir = getSerpentineStepDir(idx, branch, isPortraitFlow)
                val isHorizontal = !item.tile.isDouble
                val w = if (isHorizontal) l else s
                val h = if (isHorizontal) s else l
                val x = prevEdgeX + dir.dx * (gap + w / 2f)

                addTileNode(idx, item, dir, x, rowY, w, h, isHorizontal)
                prevEdgeX = x + dir.dx * (w / 2f)
                prevDx = dir.dx
                idx++
            }

            // Subsequent cycles: one vertical turn connector followed by a reversed horizontal row
            while (idx < items.size) {
                val turnItem = items[idx]
                val turnDir = getSerpentineStepDir(idx, branch, isPortraitFlow)
                val turnIsHorizontal = turnItem.tile.isDouble
                val cw = if (turnIsHorizontal) l else s
                val ch = if (turnIsHorizontal) s else l

                val cx = prevEdgeX - prevDx * (cw / 2f)
                val prevRowOuterY = rowY + dyTurn * prevRowHalfH
                val cy = prevRowOuterY + dyTurn * (gap + ch / 2f)

                addTileNode(idx, turnItem, turnDir, cx, cy, cw, ch, turnIsHorizontal)
                idx++
                if (idx >= items.size) break

                val rowEnd = min(items.size, idx + rowLen)
                val nextDx = getSerpentineStepDir(idx, branch, isPortraitFlow).dx
                val nextRowHalfH = maxRowHalfHeight(items, idx, rowEnd)

                // Align flush with connector's outer square when safe, or push outward just enough
                // so perpendicular doubles in the new row still clear the previous row by `gap`.
                val flushY = cy + dyTurn * (ch / 2f - s / 2f)
                val minSafeY = prevRowOuterY + dyTurn * (gap + nextRowHalfH)
                rowY = if (dyTurn < 0) min(flushY, minSafeY) else max(flushY, minSafeY)

                prevEdgeX = cx + nextDx * (cw / 2f)
                while (idx < rowEnd) {
                    val item = items[idx]
                    val dir = getSerpentineStepDir(idx, branch, isPortraitFlow)
                    val isHorizontal = !item.tile.isDouble
                    val w = if (isHorizontal) l else s
                    val h = if (isHorizontal) s else l
                    val x = prevEdgeX + dir.dx * (gap + w / 2f)

                    addTileNode(idx, item, dir, x, rowY, w, h, isHorizontal)
                    prevEdgeX = x + dir.dx * (w / 2f)
                    idx++
                }

                prevDx = nextDx
                prevRowHalfH = nextRowHalfH
            }
        }

        placeBranch(leftBranch, LayoutBranch.LEFT)
        placeBranch(rightBranch, LayoutBranch.RIGHT)

        var minX = -centerW / 2f
        var maxX = centerW / 2f
        var minY = -centerH / 2f
        var maxY = centerH / 2f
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
