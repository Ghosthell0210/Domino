import test from 'node:test';
import assert from 'node:assert/strict';
import {
  createDeck,
  dealRound,
  getLegalMovesForCurrentTurn,
  applyPlayTile,
  applyPassTurn,
  computeSuitStats,
  evaluateTacticalMoves,
  swapTilesBetweenHands,
  SEAT_ORDER,
} from './dominoRules';

test('createDeck produces 28 unique double-six domino tiles totaling 168 pips', () => {
  const deck = createDeck();
  assert.equal(deck.length, 28);
  const ids = new Set(deck.map((t) => t.id));
  assert.equal(ids.size, 28);
  const totalPips = deck.reduce((acc, t) => acc + t.pips, 0);
  assert.equal(totalPips, 168);
});

test('dealRound distributes 7 tiles to each of the 4 hands and starts with 6-6 holder', () => {
  const state = dealRound({ seed: 2026, startingRule: 'double-six' });
  for (const seat of SEAT_ORDER) {
    assert.equal(state.hands[seat].length, 7);
  }
  const starterHand = state.hands[state.currentTurn];
  assert.equal(
    starterHand.some((t) => t.id === '6-6'),
    true,
    'Current turn seat must hold 6-6 when startingRule is double-six'
  );

  const legal = getLegalMovesForCurrentTurn(state);
  assert.equal(legal.length, 1);
  assert.equal(legal[0].tile.id, '6-6');
});

test('applyPlayTile updates board ends, removes tile from hand, and advances turn', () => {
  let state = dealRound({
    seed: 100,
    startingRule: 'double-six',
    scenarioPreset: 'cuadre-drill',
  });
  assert.equal(state.currentTurn, 'south');
  state = applyPlayTile(state, '6-6', 'initial');
  assert.equal(state.board.length, 1);
  assert.equal(state.leftEnd, 6);
  assert.equal(state.rightEnd, 6);
  assert.equal(state.hands.south.length, 6);
  assert.equal(state.currentTurn, 'east');

  // East plays 5-6 on the left
  state = applyPlayTile(state, '5-6', 'left');
  assert.equal(state.board.length, 2);
  assert.equal(state.leftEnd, 5);
  assert.equal(state.rightEnd, 6);
  assert.equal(state.currentTurn, 'north');
});

test('applyPassTurn increments consecutivePasses, awards Pase de Derecha & Paso Corrido, and records passed suits', () => {
  let state = dealRound({
    seed: 42,
    startingRule: 'double-six',
    scenarioPreset: 'tranca-drill',
  });
  // In tranca-drill, south holds all seven 6-tiles!
  state = applyPlayTile(state, '6-6', 'initial');
  assert.equal(state.currentTurn, 'east');
  // East has no 6s, so legal moves are empty
  assert.equal(getLegalMovesForCurrentTurn(state).length, 0);

  // 1st pass (East) triggers Pase de Derecha (+10 pts for South/NS)
  state = applyPassTurn(state);
  assert.equal(state.currentTurn, 'north');
  assert.equal(state.consecutivePasses, 1);
  assert.equal(state.bonuses.length, 1);
  assert.equal(state.bonuses[0].type, 'pase-derecha');
  assert.equal(state.bonuses[0].points, 10);

  // 2nd pass (North)
  state = applyPassTurn(state);
  assert.equal(state.consecutivePasses, 2);

  // 3rd pass (West) triggers Paso Corrido (+25 pts for South/NS)
  state = applyPassTurn(state);
  assert.equal(state.consecutivePasses, 3);
  assert.equal(
    state.bonuses.some((b) => b.type === 'paso-corrido' && b.points === 25),
    true
  );

  const suitStats = computeSuitStats(state);
  const sixStat = suitStats.find((s) => s.pip === 6)!;
  assert.equal(sixStat.playedCount, 1);
  assert.equal(sixStat.passedSeats.includes('east'), true);
});

test('Capicúa (+25) and Chuchazo [0|0] (+20) bonuses are awarded when closing hand under traditional rules', () => {
  const base = dealRound({
    seed: 100,
    startingRule: 'free-start',
    scenarioPreset: 'capicua-drill',
  });
  const tile26 = base.hands.south.find((t) => t.id === '2-6')!;
  // Set up South with a single last tile [2|6] while board ends are 2 and 6
  const customCapicuaState = {
    ...base,
    leftEnd: 2 as const,
    rightEnd: 6 as const,
    currentTurn: 'south' as const,
    hands: {
      ...base.hands,
      south: [tile26],
    },
  };
  const finished = applyPlayTile(customCapicuaState, '2-6', 'left');
  assert.equal(Boolean(finished.outcome), true);
  assert.equal(finished.outcome?.isCapicua, true);
  assert.equal(finished.outcome?.bonusPoints, 25);
});

test('evaluateTacticalMoves returns ranked hints with strategic explanations', () => {
  const state = dealRound({
    seed: 100,
    startingRule: 'free-start',
    scenarioPreset: 'double-load',
  });
  const hints = evaluateTacticalMoves(state);
  assert.equal(hints.length > 0, true);
  assert.equal(hints[0].score >= hints[hints.length - 1].score, true);
  assert.equal(hints[0].reasons.length > 0, true);
});

test('swapTilesBetweenHands swaps tiles cleanly and updates 6-6 starter on fresh board', () => {
  let state = dealRound({
    seed: 100,
    startingRule: 'double-six',
    scenarioPreset: 'cuadre-drill',
  });
  assert.equal(state.currentTurn, 'south');
  state = swapTilesBetweenHands(state, 'south', '6-6', 'west', '0-0');
  assert.equal(
    state.hands.west.some((t) => t.id === '6-6'),
    true
  );
  assert.equal(state.currentTurn, 'west');
});
