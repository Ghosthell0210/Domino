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

  let initialIdx = board.findIndex((t) => t.side === 'initial');
  if (initialIdx === -1) initialIdx = Math.floor(board.length / 2);

  const centerTile = board[initialIdx];
  // Ordered outward from the initial tile toward the open left end
  const leftBranch = board.slice(0, initialIdx).reverse();
  // Ordered outward from the initial tile toward the open right end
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

  // Place center (initial) tile horizontally at (0, 0):
  // Left half center is (-S/2, 0) with leftPip; Right half center is (+S/2, 0) with rightPip.
  nodes.push({
    placed: centerTile,
    x: 0,
    y: 0,
    w: L,
    h: S,
    orientation: 'horizontal',
    firstPip: centerTile.leftPip,
    secondPip: centerTile.rightPip,
    inwardHalfX: -S / 2,
    inwardHalfY: 0,
    outwardHalfX: S / 2,
    outwardHalfY: 0,
    dir: 'E',
    branch: 'center',
    branchStepIndex: 0,
    playOrder: playOrderByMove.get(centerTile.moveIndex) ?? 1,
    isLeftEnd: leftBranch.length === 0,
    isRightEnd: rightBranch.length === 0,
    isLatest: centerTile.moveIndex === maxMoveIndex,
  });

  const placeBranch = (items: PlacedTile[], branch: 'left' | 'right') => {
    // Anchor at the corresponding half of the center tile
    let prevOutX = branch === 'left' ? -S / 2 : S / 2;
    let prevOutY = 0;

    items.forEach((item, idx) => {
      const dir = getSerpentineStepDir(idx, branch, isPortraitFlow);
      const { dx, dy } = dirDelta(dir);

      // Inward half attaches directly to the side of (prevOutX, prevOutY) in direction `dir`
      const inX = prevOutX + dx * (S + gap);
      const inY = prevOutY + dy * (S + gap);

      // Outward half extends one square `S` further in direction `dir`
      const outX = inX + dx * S;
      const outY = inY + dy * S;

      const x = (inX + outX) / 2;
      const y = (inY + outY) / 2;
      const orientation: 'vertical' | 'horizontal' =
        dx !== 0 ? 'horizontal' : 'vertical';
      const w = orientation === 'horizontal' ? L : S;
      const h = orientation === 'horizontal' ? S : L;

      // In dominoRules.ts:
      // - For 'left' branch: item.rightPip is the inward pip (touching previous tile), item.leftPip is the outward pip.
      // - For 'right' branch: item.leftPip is the inward pip (touching previous tile), item.rightPip is the outward pip.
      const inwardPip: Pip = branch === 'left' ? item.rightPip : item.leftPip;
      const outwardPip: Pip = branch === 'left' ? item.leftPip : item.rightPip;

      // DominoTileView renders `firstPip` on the left (horizontal) or top (vertical),
      // and `secondPip` on the right (horizontal) or bottom (vertical).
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

      prevOutX = outX;
      prevOutY = outY;
    });
  };

  placeBranch(leftBranch, 'left');
  placeBranch(rightBranch, 'right');

  let minX = -L / 2;
  let maxX = L / 2;
  let minY = -S / 2;
  let maxY = S / 2;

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
