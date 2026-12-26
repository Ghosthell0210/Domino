import { Pip, PlacedTile } from './dominoRules';

export type Dir = 'E' | 'W' | 'N' | 'S';

export interface PositionedNode {
  placed: PlacedTile;
  x: number;
  y: number;
  w: number;
  h: number;
  orientation: 'vertical' | 'horizontal';
  firstPip: Pip;
  secondPip: Pip;
  inwardHalfX: number;
  inwardHalfY: number;
  outwardHalfX: number;
  outwardHalfY: number;
  dir: Dir;
  branch: 'center' | 'left' | 'right';
  branchStepIndex: number;
  /** Consecutive 1-based tile order on the board (1..board.length), excluding passes */
  playOrder: number;
  isLeftEnd: boolean;
  isRightEnd: boolean;
  isLatest: boolean;
}

export interface BoardLayoutResult {
  nodes: PositionedNode[];
  totalW: number;
  totalH: number;
  midX: number;
  midY: number;
}

export const BOARD_TILE_GAP = 3;

function dirDelta(dir: Dir): { dx: number; dy: number } {
  switch (dir) {
    case 'E':
      return { dx: 1, dy: 0 };
    case 'W':
      return { dx: -1, dy: 0 };
    case 'S':
      return { dx: 0, dy: 1 };
    case 'N':
      return { dx: 0, dy: -1 };
  }
}

/**
 * Pure non-self-intersecting Boustrophedon (serpentine S-curve) step direction generator.
 * - The 'left' branch starts going West ('W') from the center tile's left half and snakes
 *   strictly North ('N') into the upper half-plane (y < 0).
 * - The 'right' branch starts going East ('E') from the center tile's right half and snakes
 *   strictly South ('S') into the lower half-plane (y > 0).
 * Because y changes monotonically on every U-turn ('N' for left, 'S' for right),
 * neither branch can ever self-intersect or cross into the other branch's half-plane,
 * even when all 28 dominoes are played on a single branch.
 */
export function getSerpentineStepDir(
  stepIdx: number,
  branch: 'left' | 'right',
  isPortraitFlow: boolean
): Dir {
  const firstRowLen = isPortraitFlow ? 1 : 2;
  const rowLen = isPortraitFlow ? 3 : 5;
  const turnDir: Dir = branch === 'left' ? 'N' : 'S';
  const initialHorizDir: Dir = branch === 'left' ? 'W' : 'E';
  const oppositeHorizDir: Dir = branch === 'left' ? 'E' : 'W';

  if (stepIdx < firstRowLen) {
    return initialHorizDir;
  }

  const rem = stepIdx - firstRowLen;
  const cyclePeriod = 1 + rowLen;
  const cycleIdx = Math.floor(rem / cyclePeriod);
  const posInCycle = rem % cyclePeriod;

  if (posInCycle === 0) {
    return turnDir;
  }

  return cycleIdx % 2 === 0 ? oppositeHorizDir : initialHorizDir;
}

/**
 * Computes a collision-free, pip-accurate 2D layout for the domino chain.
 * Every tile consists of two square halves of size `tileShort x tileShort`:
 * - `inwardHalf` (carries the pip matching the previous tile's outward half)
 * - `outwardHalf` (carries the new open pip where the next tile attaches)
 */
export function computeBoardLayout(
  board: PlacedTile[],
  options: {
    isPortraitFlow: boolean;
    tileShort: number;
    gap?: number;
  }
): BoardLayoutResult | null {
  if (board.length === 0) return null;

  const { isPortraitFlow, tileShort } = options;
  const gap = options.gap ?? BOARD_TILE_GAP;
  const S = tileShort;
  const L = tileShort * 2;
  const firstRowLen = isPortraitFlow ? 1 : 2;
  const rowLen = isPortraitFlow ? 3 : 5;

  let initialIdx = board.findIndex((t) => t.side === 'initial');
  if (initialIdx === -1) initialIdx = Math.floor(board.length / 2);

  const centerTile = board[initialIdx];
  const leftBranch = board.slice(0, initialIdx).reverse();
  const rightBranch = board.slice(initialIdx + 1);

  const maxMoveIndex = board.reduce(
    (max, item) => Math.max(max, item.moveIndex),
    0
  );

  const sortedByMove = [...board].sort((a, b) => a.moveIndex - b.moveIndex);
  const playOrderByMove = new Map<number, number>();
  sortedByMove.forEach((item, idx) => {
    playOrderByMove.set(item.moveIndex, idx + 1);
  });

  const nodes: PositionedNode[] = [];

  // Center double stands vertical; non-double opening tile lies horizontal.
  const centerIsDouble = centerTile.tile.isDouble;
  const centerOrientation: 'vertical' | 'horizontal' = centerIsDouble
    ? 'vertical'
    : 'horizontal';
  const centerW = centerOrientation === 'horizontal' ? L : S;
  const centerH = centerOrientation === 'horizontal' ? S : L;

  nodes.push({
    placed: centerTile,
    x: 0,
    y: 0,
    w: centerW,
    h: centerH,
    orientation: centerOrientation,
    firstPip: centerTile.leftPip,
    secondPip: centerTile.rightPip,
    inwardHalfX: centerIsDouble ? 0 : -S / 2,
    inwardHalfY: 0,
    outwardHalfX: centerIsDouble ? 0 : S / 2,
    outwardHalfY: 0,
    dir: 'E',
    branch: 'center',
    branchStepIndex: 0,
    playOrder: playOrderByMove.get(centerTile.moveIndex) ?? 1,
    isLeftEnd: leftBranch.length === 0,
    isRightEnd: rightBranch.length === 0,
    isLatest: centerTile.moveIndex === maxMoveIndex,
  });

  const maxRowHalfHeight = (
    items: PlacedTile[],
    from: number,
    toExclusive: number
  ): number => {
    const limit = Math.min(items.length, toExclusive);
    for (let i = from; i < limit; i++) {
      if (items[i].tile.isDouble) return S;
    }
    return S / 2;
  };

  const row0HalfH = Math.max(
    centerH / 2,
    maxRowHalfHeight(leftBranch, 0, firstRowLen),
    maxRowHalfHeight(rightBranch, 0, firstRowLen)
  );

  const placeBranch = (items: PlacedTile[], branch: 'left' | 'right') => {
    if (items.length === 0) return;

    const dyTurn = branch === 'left' ? -1 : 1;
    const initDx = branch === 'left' ? -1 : 1;

    let prevEdgeX = initDx * (centerW / 2);
    let rowY = 0;
    let prevRowHalfH = row0HalfH;
    let prevDx = initDx;

    const addTileNode = (
      idx: number,
      item: PlacedTile,
      dir: Dir,
      x: number,
      y: number,
      w: number,
      h: number,
      orientation: 'vertical' | 'horizontal'
    ) => {
      const { dx, dy } = dirDelta(dir);
      const isDouble = item.tile.isDouble;
      const halfOff = S / 2;
      const inX = isDouble ? x : x - dx * halfOff;
      const inY = isDouble ? y : y - dy * halfOff;
      const outX = isDouble ? x : x + dx * halfOff;
      const outY = isDouble ? y : y + dy * halfOff;

      const inwardPip: Pip = branch === 'left' ? item.rightPip : item.leftPip;
      const outwardPip: Pip = branch === 'left' ? item.leftPip : item.rightPip;

      let firstPip: Pip;
      let secondPip: Pip;
      if (dir === 'E' || dir === 'S') {
        firstPip = inwardPip;
        secondPip = outwardPip;
      } else {
        firstPip = outwardPip;
        secondPip = inwardPip;
      }

      nodes.push({
        placed: item,
        x,
        y,
        w,
        h,
        orientation,
        firstPip,
        secondPip,
        inwardHalfX: inX,
        inwardHalfY: inY,
        outwardHalfX: outX,
        outwardHalfY: outY,
        dir,
        branch,
        branchStepIndex: idx + 1,
        playOrder: playOrderByMove.get(item.moveIndex) ?? idx + 2,
        isLeftEnd: branch === 'left' && idx === items.length - 1,
        isRightEnd: branch === 'right' && idx === items.length - 1,
        isLatest: item.moveIndex === maxMoveIndex,
      });
    };

    let idx = 0;
    while (idx < items.length && idx < firstRowLen) {
      const item = items[idx];
      const dir = getSerpentineStepDir(idx, branch, isPortraitFlow);
      const { dx } = dirDelta(dir);
      const orientation: 'vertical' | 'horizontal' = item.tile.isDouble
        ? 'vertical'
        : 'horizontal';
      const w = orientation === 'horizontal' ? L : S;
      const h = orientation === 'horizontal' ? S : L;
      const x = prevEdgeX + dx * (gap + w / 2);

      addTileNode(idx, item, dir, x, rowY, w, h, orientation);
      prevEdgeX = x + dx * (w / 2);
      prevDx = dx;
      idx++;
    }

    while (idx < items.length) {
      const turnItem = items[idx];
      const turnDir = getSerpentineStepDir(idx, branch, isPortraitFlow);
      const turnOrientation: 'vertical' | 'horizontal' = turnItem.tile
        .isDouble
        ? 'horizontal'
        : 'vertical';
      const cw = turnOrientation === 'horizontal' ? L : S;
      const ch = turnOrientation === 'horizontal' ? S : L;

      const cx = prevEdgeX - prevDx * (cw / 2);
      const prevRowOuterY = rowY + dyTurn * prevRowHalfH;
      const cy = prevRowOuterY + dyTurn * (gap + ch / 2);

      addTileNode(idx, turnItem, turnDir, cx, cy, cw, ch, turnOrientation);
      idx++;
      if (idx >= items.length) break;

      const rowEnd = Math.min(items.length, idx + rowLen);
      const nextDx = dirDelta(
        getSerpentineStepDir(idx, branch, isPortraitFlow)
      ).dx;
      const nextRowHalfH = maxRowHalfHeight(items, idx, rowEnd);

      const flushY = cy + dyTurn * (ch / 2 - S / 2);
      const minSafeY = prevRowOuterY + dyTurn * (gap + nextRowHalfH);
      rowY = dyTurn < 0 ? Math.min(flushY, minSafeY) : Math.max(flushY, minSafeY);

      prevEdgeX = cx + nextDx * (cw / 2);
      while (idx < rowEnd) {
        const item = items[idx];
        const dir = getSerpentineStepDir(idx, branch, isPortraitFlow);
        const { dx } = dirDelta(dir);
        const orientation: 'vertical' | 'horizontal' = item.tile.isDouble
          ? 'vertical'
          : 'horizontal';
        const w = orientation === 'horizontal' ? L : S;
        const h = orientation === 'horizontal' ? S : L;
        const x = prevEdgeX + dx * (gap + w / 2);

        addTileNode(idx, item, dir, x, rowY, w, h, orientation);
        prevEdgeX = x + dx * (w / 2);
        idx++;
      }

      prevDx = nextDx;
      prevRowHalfH = nextRowHalfH;
    }
  };

  placeBranch(leftBranch, 'left');
  placeBranch(rightBranch, 'right');

  let minX = -centerW / 2;
  let maxX = centerW / 2;
  let minY = -centerH / 2;
  let maxY = centerH / 2;

  const pad = 10;
  for (const n of nodes) {
    minX = Math.min(minX, n.x - n.w / 2 - pad);
    maxX = Math.max(maxX, n.x + n.w / 2 + pad);
    minY = Math.min(minY, n.y - n.h / 2 - pad);
    maxY = Math.max(maxY, n.y + n.h / 2 + pad);
  }

  const totalW = Math.max(88, maxX - minX);
  const totalH = Math.max(88, maxY - minY);
  const midX = (minX + maxX) / 2;
  const midY = (minY + maxY) / 2;

  return {
    nodes,
    totalW,
    totalH,
    midX,
    midY,
  };
}
