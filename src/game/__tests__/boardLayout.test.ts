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

function getRenderedHalfPips(
  node: PositionedNode,
  tileShort: number
): {
  firstHalfCenter: { x: number; y: number; pip: Pip };
  secondHalfCenter: { x: number; y: number; pip: Pip };
} {
  const halfOffset = tileShort / 2;
  if (node.orientation === 'horizontal') {
    return {
      firstHalfCenter: {
        x: node.x - halfOffset,
        y: node.y,
        pip: node.firstPip,
      },
      secondHalfCenter: {
        x: node.x + halfOffset,
        y: node.y,
        pip: node.secondPip,
      },
    };
  } else {
    return {
      firstHalfCenter: {
        x: node.x,
        y: node.y - halfOffset,
        pip: node.firstPip,
      },
      secondHalfCenter: {
        x: node.x,
        y: node.y + halfOffset,
        pip: node.secondPip,
      },
    };
  }
}

function assertChainConnectivity(
  nodes: PositionedNode[],
  tileShort: number,
  gap: number
) {
  const centerNode = nodes.find((n) => n.branch === 'center');
  assert.ok(centerNode, 'Center initial node must exist');

  const centerHalves = getRenderedHalfPips(centerNode, tileShort);

  for (const branch of ['left', 'right'] as const) {
    const branchNodes = nodes
      .filter((n) => n.branch === branch)
      .sort((a, b) => a.branchStepIndex - b.branchStepIndex);

    let prevAnchor =
      branch === 'left'
        ? centerHalves.firstHalfCenter
        : centerHalves.secondHalfCenter;

    for (const node of branchNodes) {
      const halves = getRenderedHalfPips(node, tileShort);
      const distFirst =
        Math.abs(halves.firstHalfCenter.x - prevAnchor.x) +
        Math.abs(halves.firstHalfCenter.y - prevAnchor.y);
      const distSecond =
        Math.abs(halves.secondHalfCenter.x - prevAnchor.x) +
        Math.abs(halves.secondHalfCenter.y - prevAnchor.y);

      const expectedDist = tileShort + gap;
      if (Math.abs(distFirst - expectedDist) < 1e-6) {
        assert.equal(
          halves.firstHalfCenter.pip,
          prevAnchor.pip,
          `Pip mismatch on ${branch} step ${node.branchStepIndex}: inward firstPip=${halves.firstHalfCenter.pip} != prevOutwardPip=${prevAnchor.pip}`
        );
        prevAnchor = halves.secondHalfCenter;
      } else if (Math.abs(distSecond - expectedDist) < 1e-6) {
        assert.equal(
          halves.secondHalfCenter.pip,
          prevAnchor.pip,
          `Pip mismatch on ${branch} step ${node.branchStepIndex}: inward secondPip=${halves.secondHalfCenter.pip} != prevOutwardPip=${prevAnchor.pip}`
        );
        prevAnchor = halves.firstHalfCenter;
      } else {
        assert.fail(
          `Broken chain adjacency on ${branch} step ${node.branchStepIndex}: distFirst=${distFirst}, distSecond=${distSecond}, expected=${expectedDist}`
        );
      }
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
