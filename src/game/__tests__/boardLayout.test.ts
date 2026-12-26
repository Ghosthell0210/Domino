import test from 'node:test';
import assert from 'node:assert/strict';
import {
  BOARD_TILE_GAP,
  computeBoardLayout,
  PositionedNode,
} from '../boardLayout';
import {
  createDeck,
  DominoTile,
  Pip,
  PlacedTile,
} from '../dominoRules';

function makeSyntheticChain(
  leftCount: number,
  rightCount: number
): PlacedTile[] {
  const deck = createDeck();
  let deckIdx = 0;
  const nextTile = (): DominoTile => {
    const t = deck[deckIdx % deck.length];
    deckIdx++;
    return t;
  };

  const initialTile = nextTile();
  let currentLeft: Pip = initialTile.a;
  let currentRight: Pip = initialTile.b;
  let moveIndex = 1;

  let board: PlacedTile[] = [
    {
      tile: initialTile,
      playedBy: 'south',
      side: 'initial',
      leftPip: currentLeft,
      rightPip: currentRight,
      moveIndex: moveIndex++,
    },
  ];

  for (let i = 0; i < leftCount; i++) {
    const t = nextTile();
    const outwardPip = (((currentLeft + 1) % 7) as Pip);
    const placed: PlacedTile = {
      tile: {
        ...t,
        a: Math.min(outwardPip, currentLeft) as Pip,
        b: Math.max(outwardPip, currentLeft) as Pip,
        isDouble: outwardPip === currentLeft,
      },
      playedBy: 'east',
      side: 'left',
      leftPip: outwardPip,
      rightPip: currentLeft,
      moveIndex: moveIndex++,
    };
    currentLeft = outwardPip;
    board = [placed, ...board];
  }

  for (let i = 0; i < rightCount; i++) {
    const t = nextTile();
    const outwardPip = (((currentRight + 2) % 7) as Pip);
    const placed: PlacedTile = {
      tile: {
        ...t,
        a: Math.min(outwardPip, currentRight) as Pip,
        b: Math.max(outwardPip, currentRight) as Pip,
        isDouble: outwardPip === currentRight,
      },
      playedBy: 'north',
      side: 'right',
      leftPip: currentRight,
      rightPip: outwardPip,
      moveIndex: moveIndex++,
    };
    currentRight = outwardPip;
    board = [...board, placed];
  }

  return board;
}

function assertNoOverlaps(nodes: PositionedNode[], minClearance = 1) {
  for (let i = 0; i < nodes.length; i++) {
    const a = nodes[i];
    const aLeft = a.x - a.w / 2;
    const aRight = a.x + a.w / 2;
    const aTop = a.y - a.h / 2;
    const aBottom = a.y + a.h / 2;

    for (let j = i + 1; j < nodes.length; j++) {
      const b = nodes[j];
      const bLeft = b.x - b.w / 2;
      const bRight = b.x + b.w / 2;
      const bTop = b.y - b.h / 2;
      const bBottom = b.y + b.h / 2;

      const horizGap = Math.max(bLeft - aRight, aLeft - bRight);
      const vertGap = Math.max(bTop - aBottom, aTop - bBottom);
      const separation = Math.max(horizGap, vertGap);

      assert.ok(
        separation >= minClearance - 1e-6,
        `Collision detected between move #${a.placed.moveIndex} (${a.branch} step ${a.branchStepIndex}) at (${a.x},${a.y}) [${a.w}x${a.h}] and move #${b.placed.moveIndex} (${b.branch} step ${b.branchStepIndex}) at (${b.x},${b.y}) [${b.w}x${b.h}]: separation=${separation}`
      );
    }
  }
}


function assertDoubleOrientations(nodes: PositionedNode[]) {
  for (const n of nodes) {
    const expected: 'vertical' | 'horizontal' =
      n.branch === 'center'
        ? n.placed.tile.isDouble
          ? 'vertical'
          : 'horizontal'
        : n.placed.tile.isDouble
          ? n.dir === 'N' || n.dir === 'S'
            ? 'horizontal'
            : 'vertical'
          : n.dir === 'E' || n.dir === 'W'
            ? 'horizontal'
            : 'vertical';
    assert.equal(
      n.orientation,
      expected,
      `Wrong orientation on ${n.branch} step ${n.branchStepIndex} (isDouble=${n.placed.tile.isDouble}, dir=${n.dir})`
    );
  }
}

function assertChainConnectivity(
  nodes: PositionedNode[],
  tileShort: number,
  gap: number
) {
  assertDoubleOrientations(nodes);

  const centerNode = nodes.find((n) => n.branch === 'center');
  assert.ok(centerNode, 'Center initial node must exist');

  for (const branch of ['left', 'right'] as const) {
    const branchNodes = nodes
      .filter((n) => n.branch === branch)
      .sort((a, b) => a.branchStepIndex - b.branchStepIndex);

    let prevNode: PositionedNode = centerNode;
    let prevPip: Pip =
      branch === 'left' ? centerNode.placed.leftPip : centerNode.placed.rightPip;

    for (const node of branchNodes) {
      const inwardPip: Pip =
        branch === 'left' ? node.placed.rightPip : node.placed.leftPip;
      const outwardPip: Pip =
        branch === 'left' ? node.placed.leftPip : node.placed.rightPip;

      assert.equal(
        inwardPip,
        prevPip,
        `Pip mismatch on ${branch} step ${node.branchStepIndex}`
      );

      if (node.placed.tile.isDouble) {
        assert.equal(node.firstPip, node.secondPip);
        assert.equal(node.inwardHalfX, node.x);
        assert.equal(node.inwardHalfY, node.y);
      } else {
        const span =
          Math.abs(node.outwardHalfX - node.inwardHalfX) +
          Math.abs(node.outwardHalfY - node.inwardHalfY);
        assert.ok(Math.abs(span - tileShort) < 1e-6);
      }

      if (
        (node.dir === 'E' || node.dir === 'W') &&
        (prevNode.branch === 'center' || prevNode.dir === node.dir)
      ) {
        assert.ok(Math.abs(prevNode.y - node.y) < 1e-6);
        const edgeGap =
          Math.abs(node.x - prevNode.x) - (prevNode.w + node.w) / 2;
        assert.ok(Math.abs(edgeGap - gap) < 1e-6);
      }

      prevNode = node;
      prevPip = outwardPip;
    }
  }
}

test('computeBoardLayout guarantees zero collisions and exact pip connectivity for balanced 28-tile board (Portrait & Landscape)', () => {
  const board = makeSyntheticChain(13, 14);
  assert.equal(board.length, 28);

  for (const isPortraitFlow of [true, false]) {
    const layout = computeBoardLayout(board, {
      isPortraitFlow,
      tileShort: 22,
      gap: BOARD_TILE_GAP,
    });
    assert.ok(layout);
    assert.equal(layout.nodes.length, 28);
    assertNoOverlaps(layout.nodes, BOARD_TILE_GAP);
    assertChainConnectivity(layout.nodes, 22, BOARD_TILE_GAP);
  }
});

test('computeBoardLayout guarantees zero collisions when all 27 tiles are played on the LEFT branch', () => {
  const board = makeSyntheticChain(27, 0);
  assert.equal(board.length, 28);

  for (const isPortraitFlow of [true, false]) {
    const layout = computeBoardLayout(board, {
      isPortraitFlow,
      tileShort: 20,
      gap: BOARD_TILE_GAP,
    });
    assert.ok(layout);
    assert.equal(layout.nodes.length, 28);
    assertNoOverlaps(layout.nodes, BOARD_TILE_GAP);
    assertChainConnectivity(layout.nodes, 20, BOARD_TILE_GAP);
  }
});

test('computeBoardLayout guarantees zero collisions when all 27 tiles are played on the RIGHT branch', () => {
  const board = makeSyntheticChain(0, 27);
  assert.equal(board.length, 28);

  for (const isPortraitFlow of [true, false]) {
    const layout = computeBoardLayout(board, {
      isPortraitFlow,
      tileShort: 20,
      gap: BOARD_TILE_GAP,
    });
    assert.ok(layout);
    assert.equal(layout.nodes.length, 28);
    assertNoOverlaps(layout.nodes, BOARD_TILE_GAP);
    assertChainConnectivity(layout.nodes, 20, BOARD_TILE_GAP);
  }
});
test('computeBoardLayout places center double vertically and branch doubles perpendicularly with zero collisions', () => {
  const mkChain = (
    center: DominoTile,
    leftCount: number,
    rightCount: number,
    leftDbl: Set<number>,
    rightDbl: Set<number>
  ): PlacedTile[] => {
    let curL: Pip = center.a;
    let curR: Pip = center.b;
    let moveIndex = 1;
    const board: PlacedTile[] = [
      {
        tile: center,
        playedBy: 'south',
        side: 'initial',
        leftPip: curL,
        rightPip: curR,
        moveIndex: moveIndex++,
      },
    ];
    for (let i = 0; i < leftCount; i++) {
      const isDbl = leftDbl.has(i);
      const out = (isDbl ? curL : (curL + 1) % 7) as Pip;
      const a = Math.min(out, curL) as Pip;
      const b = Math.max(out, curL) as Pip;
      board.unshift({
        tile: { id: `L-${i}`, a, b, pips: a + b, isDouble: isDbl },
        playedBy: 'east',
        side: 'left',
        leftPip: out,
        rightPip: curL,
        moveIndex: moveIndex++,
      });
      curL = out;
    }
    for (let i = 0; i < rightCount; i++) {
      const isDbl = rightDbl.has(i);
      const out = (isDbl ? curR : (curR + 2) % 7) as Pip;
      const a = Math.min(out, curR) as Pip;
      const b = Math.max(out, curR) as Pip;
      board.push({
        tile: { id: `R-${i}`, a, b, pips: a + b, isDouble: isDbl },
        playedBy: 'north',
        side: 'right',
        leftPip: curR,
        rightPip: out,
        moveIndex: moveIndex++,
      });
      curR = out;
    }
    return board;
  };

  for (const isPortraitFlow of [true, false]) {
    const board = mkChain(
      { id: '6-6', a: 6, b: 6, pips: 12, isDouble: true },
      8,
      8,
      new Set([0, 1, 3, 5, 7]),
      new Set([0, 1, 2, 5, 6])
    );
    const layout = computeBoardLayout(board, {
      isPortraitFlow,
      tileShort: 20,
      gap: BOARD_TILE_GAP,
    });
    assert.ok(layout);
    assertNoOverlaps(layout.nodes, BOARD_TILE_GAP);
    assertChainConnectivity(layout.nodes, 20, BOARD_TILE_GAP);
  }
});
