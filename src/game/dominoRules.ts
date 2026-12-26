export type Pip = 0 | 1 | 2 | 3 | 4 | 5 | 6;

export type Seat = 'south' | 'east' | 'north' | 'west';

export type PlaySide = 'left' | 'right' | 'initial';

export type GameMode = 'solo-4hands' | 'bots';

export type StartingRule = 'double-six' | 'free-start';

export type ScenarioPreset =
  | 'standard'
  | 'tranca-drill'
  | 'cuadre-drill'
  | 'double-load'
  | 'capicua-drill';

export interface TraditionalRulesConfig {
  /** +25 pts when going out ("Dominó") with a non-double tile that matches both open ends or leaves equal ends */
  capicuaBonus: boolean;
  /** +25 pts when a played tile forces all 3 subsequent players in a row to pass */
  pasoCorridoBonus: boolean;
  /** +10 pts when a played tile forces the immediate right-hand opponent to pass */
  primerPaseBonus: boolean;
  /** +20 pts when going out ("Dominó") with the Double Blank [0|0] ("Chuchazo / Cochina") */
  chuchazoBonus: boolean;
  /** Match target points (100, 150, or 200 tantos) */
  targetScore: 100 | 150 | 200;
}

export const DEFAULT_TRADITIONAL_RULES: TraditionalRulesConfig = {
  capicuaBonus: true,
  pasoCorridoBonus: true,
  primerPaseBonus: true,
  chuchazoBonus: true,
  targetScore: 100,
};

export interface BonusEvent {
  id: string;
  moveIndex: number;
  seat: Seat;
  team: 'NS' | 'EW';
  type: 'capicua' | 'paso-corrido' | 'pase-derecha' | 'chuchazo';
  points: number;
  title: string;
  detail: string;
}

export interface TableCalloutBanner {
  id: string;
  title: string;
  subtitle: string;
  tone: 'gold' | 'emerald' | 'sky';
}

export interface DominoTile {
  id: string; // e.g., "6-6", "0-4" (always min-max)
  a: Pip; // smaller or equal pip
  b: Pip; // larger or equal pip
  isDouble: boolean;
  pips: number;
}

export interface PlacedTile {
  tile: DominoTile;
  playedBy: Seat;
  side: PlaySide;
  /** Which pip faces outward toward the left side of this tile on the chain */
  leftPip: Pip;
  /** Which pip faces outward toward the right side of this tile on the chain */
  rightPip: Pip;
  moveIndex: number;
}

export interface MoveRecord {
  moveIndex: number;
  seat: Seat;
  type: 'play' | 'pass';
  tile?: DominoTile;
  side?: PlaySide;
  boardLeftBefore: Pip | null;
  boardRightBefore: Pip | null;
  boardLeftAfter: Pip | null;
  boardRightAfter: Pip | null;
  passedOnEnds?: [Pip, Pip];
  bonusTriggered?: BonusEvent;
}

export interface RoundOutcome {
  reason: 'domino' | 'tranca';
  winnerSeat: Seat;
  winningTeam: 'NS' | 'EW';
  pipsBySeat: Record<Seat, number>;
  teamPips: { NS: number; EW: number };
  basePoints: number;
  bonusPoints: number;
  pointsAwarded: number;
  isCapicua: boolean;
  isChuchazo: boolean;
  summaryText: string;
}

export interface GameRoundState {
  seed: number;
  scenarioName: string;
  mode: GameMode;
  startingRule: StartingRule;
  rules: TraditionalRulesConfig;
  hands: Record<Seat, DominoTile[]>;
  board: PlacedTile[];
  leftEnd: Pip | null;
  rightEnd: Pip | null;
  currentTurn: Seat;
  consecutivePasses: number;
  history: MoveRecord[];
  bonuses: BonusEvent[];
  lastCallout: TableCalloutBanner | null;
  outcome: RoundOutcome | null;
}

export interface LegalTileOption {
  tile: DominoTile;
  canPlayLeft: boolean;
  canPlayRight: boolean;
  isInitial: boolean;
  validSides: PlaySide[];
}

export interface SuitStat {
  pip: Pip;
  playedCount: number;
  remainingCount: number;
  isDead: boolean; // all 7 tiles with this pip are on the board
  passedSeats: Seat[]; // seats that failed/passed when this pip was open on the board
}

export interface TacticalHint {
  tile: DominoTile;
  side: PlaySide;
  score: number;
  headline: string;
  reasons: string[];
  resultingLeft: Pip;
  resultingRight: Pip;
}

export const SEAT_ORDER: Seat[] = ['south', 'east', 'north', 'west'];

export const SEAT_META: Record<
  Seat,
  {
    name: string;
    shortName: string;
    team: 'NS' | 'EW';
    teamLabel: string;
    partner: Seat;
  }
> = {
  south: {
    name: 'Sur (Jugador 1)',
    shortName: 'Sur',
    team: 'NS',
    teamLabel: 'Pareja Sur / Norte',
    partner: 'north',
  },
  east: {
    name: 'Este (Jugador 2)',
    shortName: 'Este',
    team: 'EW',
    teamLabel: 'Pareja Este / Oeste',
    partner: 'west',
  },
  north: {
    name: 'Norte (Compañero 3)',
    shortName: 'Norte',
    team: 'NS',
    teamLabel: 'Pareja Sur / Norte',
    partner: 'south',
  },
  west: {
    name: 'Oeste (Jugador 4)',
    shortName: 'Oeste',
    team: 'EW',
    teamLabel: 'Pareja Este / Oeste',
    partner: 'east',
  },
};

export function getNextSeat(seat: Seat): Seat {
  const idx = SEAT_ORDER.indexOf(seat);
  return SEAT_ORDER[(idx + 1) % 4];
}

export function createDeck(): DominoTile[] {
  const deck: DominoTile[] = [];
  for (let a = 0 as Pip; a <= 6; a = (a + 1) as Pip) {
    for (let b = a as Pip; b <= 6; b = (b + 1) as Pip) {
      deck.push({
        id: `${a}-${b}`,
        a,
        b,
        isDouble: a === b,
        pips: a + b,
      });
    }
  }
  return deck;
}

/** Deterministic PRNG (Mulberry32) so training seeds are 100% reproducible */
export function createRng(seed: number): () => number {
  let t = seed >>> 0;
  return () => {
    t += 0x6d2b79f5;
    let r = Math.imul(t ^ (t >>> 15), 1 | t);
    r ^= r + Math.imul(r ^ (r >>> 7), 61 | r);
    return ((r ^ (r >>> 14)) >>> 0) / 4294967296;
  };
}

export function sortHand(tiles: DominoTile[]): DominoTile[] {
  return [...tiles].sort((x, y) => {
    if (y.pips !== x.pips) return y.pips - x.pips;
    if (y.b !== x.b) return y.b - x.b;
    return y.a - x.a;
  });
}

export function findDoubleSixHolder(hands: Record<Seat, DominoTile[]>): Seat {
  for (const seat of SEAT_ORDER) {
    if (hands[seat].some((t) => t.id === '6-6')) {
      return seat;
    }
  }
  return 'south';
}

export function dealRound(options?: {
  seed?: number;
  mode?: GameMode;
  startingRule?: StartingRule;
  scenarioPreset?: ScenarioPreset;
  rules?: Partial<TraditionalRulesConfig>;
}): GameRoundState {
  const seed = options?.seed ?? 1042;
  const mode = options?.mode ?? 'solo-4hands';
  const startingRule = options?.startingRule ?? 'double-six';
  const preset = options?.scenarioPreset ?? 'standard';
  const rules: TraditionalRulesConfig = {
    ...DEFAULT_TRADITIONAL_RULES,
    ...(options?.rules ?? {}),
  };

  const deck = createDeck();
  const byId = new Map(deck.map((t) => [t.id, t]));
  const pick = (ids: string[]) => sortHand(ids.map((id) => byId.get(id)!));

  let hands: Record<Seat, DominoTile[]>;
  let scenarioName = `Mesa #${seed}`;

  if (preset === 'tranca-drill') {
    scenarioName = 'Laboratorio: Cierre Táctico (Tranca)';
    hands = {
      south: pick(['6-6', '5-6', '4-6', '3-6', '2-6', '1-6', '0-6']),
      east: pick(['5-5', '4-5', '3-5', '2-5', '1-5', '0-5', '4-4']),
      north: pick(['3-4', '2-4', '1-4', '0-4', '3-3', '2-3', '1-3']),
      west: pick(['0-3', '2-2', '1-2', '0-2', '1-1', '0-1', '0-0']),
    };
  } else if (preset === 'cuadre-drill') {
    scenarioName = 'Laboratorio: Cuadre con Compañero';
    hands = {
      south: pick(['6-6', '4-6', '2-6', '4-4', '2-4', '0-4', '1-2']),
      east: pick(['5-6', '3-6', '5-5', '3-5', '1-5', '3-3', '0-3']),
      north: pick(['1-6', '0-6', '4-5', '3-4', '1-4', '2-2', '0-2']),
      west: pick(['2-5', '0-5', '2-3', '1-3', '1-1', '0-1', '0-0']),
    };
  } else if (preset === 'double-load') {
    scenarioName = 'Laboratorio: Descarga de 4 Dobles';
    hands = {
      south: pick(['6-6', '5-5', '4-4', '3-3', '4-6', '3-5', '2-4']),
      east: pick(['2-2', '1-1', '5-6', '2-6', '1-5', '0-4', '1-3']),
      north: pick(['0-0', '3-6', '1-6', '2-5', '0-5', '3-4', '2-3']),
      west: pick(['0-6', '4-5', '1-4', '0-3', '1-2', '0-2', '0-1']),
    };
  } else if (preset === 'capicua-drill') {
    scenarioName = 'Laboratorio: Paso Corrido y Capicúa';
    hands = {
      south: pick(['6-6', '5-6', '4-6', '3-6', '2-6', '1-6', '0-0']),
      east: pick(['5-5', '4-4', '3-3', '2-2', '1-1', '4-5', '3-5']),
      north: pick(['0-6', '2-5', '1-5', '0-5', '3-4', '2-4', '1-4']),
      west: pick(['0-4', '2-3', '1-3', '0-3', '1-2', '0-2', '0-1']),
    };
  } else {
    const rng = createRng(seed);
    const shuffled = [...deck];
    for (let i = shuffled.length - 1; i > 0; i--) {
      const j = Math.floor(rng() * (i + 1));
      const tmp = shuffled[i];
      shuffled[i] = shuffled[j];
      shuffled[j] = tmp;
    }
    hands = {
      south: sortHand(shuffled.slice(0, 7)),
      east: sortHand(shuffled.slice(7, 14)),
      north: sortHand(shuffled.slice(14, 21)),
      west: sortHand(shuffled.slice(21, 28)),
    };
  }

  const starter =
    startingRule === 'double-six' ? findDoubleSixHolder(hands) : 'south';

  return {
    seed,
    scenarioName,
    mode,
    startingRule,
    rules,
    hands,
    board: [],
    leftEnd: null,
    rightEnd: null,
    currentTurn: starter,
    consecutivePasses: 0,
    history: [],
    bonuses: [],
    lastCallout: null,
    outcome: null,
  };
}

export function tileMatchesPip(tile: DominoTile, pip: Pip): boolean {
  return tile.a === pip || tile.b === pip;
}

export function getLegalMoveOption(
  tile: DominoTile,
  leftEnd: Pip | null,
  rightEnd: Pip | null,
  startingRule: StartingRule
): LegalTileOption {
  if (leftEnd === null || rightEnd === null) {
    const allowedInitial =
      startingRule === 'double-six' ? tile.id === '6-6' : true;
    return {
      tile,
      canPlayLeft: false,
      canPlayRight: false,
      isInitial: allowedInitial,
      validSides: allowedInitial ? ['initial'] : [],
    };
  }

  const canPlayLeft = tileMatchesPip(tile, leftEnd);
  const canPlayRight = tileMatchesPip(tile, rightEnd);
  const validSides: PlaySide[] = [];

  if (canPlayLeft) validSides.push('left');
  if (canPlayRight && (!canPlayLeft || leftEnd !== rightEnd)) {
    validSides.push('right');
  }

  return {
    tile,
    canPlayLeft,
    canPlayRight,
    isInitial: false,
    validSides,
  };
}

export function getLegalMovesForCurrentTurn(
  state: GameRoundState
): LegalTileOption[] {
  if (state.outcome) return [];
  const hand = state.hands[state.currentTurn];
  return hand
    .map((tile) =>
      getLegalMoveOption(tile, state.leftEnd, state.rightEnd, state.startingRule)
    )
    .filter((opt) => opt.validSides.length > 0);
}

export function countHandPips(tiles: DominoTile[]): number {
  return tiles.reduce((sum, t) => sum + t.pips, 0);
}

export function isBoardLocked(
  hands: Record<Seat, DominoTile[]>,
  leftEnd: Pip | null,
  rightEnd: Pip | null
): boolean {
  if (leftEnd === null || rightEnd === null) return false;
  for (const seat of SEAT_ORDER) {
    for (const tile of hands[seat]) {
      if (tileMatchesPip(tile, leftEnd) || tileMatchesPip(tile, rightEnd)) {
        return false;
      }
    }
  }
  return true;
}

export function computeRoundOutcome(
  reason: 'domino' | 'tranca',
  lastActor: Seat,
  hands: Record<Seat, DominoTile[]>,
  extraOpts?: {
    isCapicua?: boolean;
    isChuchazo?: boolean;
    endBonusPoints?: number;
  }
): RoundOutcome {
  const pipsBySeat: Record<Seat, number> = {
    south: countHandPips(hands.south),
    east: countHandPips(hands.east),
    north: countHandPips(hands.north),
    west: countHandPips(hands.west),
  };

  const teamPips = {
    NS: pipsBySeat.south + pipsBySeat.north,
    EW: pipsBySeat.east + pipsBySeat.west,
  };

  let winnerSeat: Seat = lastActor;
  let winningTeam: 'NS' | 'EW' = SEAT_META[lastActor].team;

  if (reason === 'tranca') {
    let minSeat: Seat = 'south';
    for (const s of SEAT_ORDER) {
      if (pipsBySeat[s] < pipsBySeat[minSeat]) {
        minSeat = s;
      }
    }
    winnerSeat = minSeat;
    winningTeam = teamPips.NS <= teamPips.EW ? 'NS' : 'EW';
  }

  const losingTeamPips = winningTeam === 'NS' ? teamPips.EW : teamPips.NS;
  const totalRemainingPips = teamPips.NS + teamPips.EW;
  const basePoints =
    reason === 'domino'
      ? losingTeamPips
      : Math.max(losingTeamPips, Math.floor(totalRemainingPips / 2));

  const isCapicua = Boolean(extraOpts?.isCapicua);
  const isChuchazo = Boolean(extraOpts?.isChuchazo);
  const bonusPoints = extraOpts?.endBonusPoints ?? 0;
  const pointsAwarded = basePoints + bonusPoints;

  const bonusTags: string[] = [];
  if (isCapicua) bonusTags.push('Capicúa +25');
  if (isChuchazo) bonusTags.push('Chuchazo [0|0] +20');
  const bonusSuffix =
    bonusTags.length > 0 ? ` (${bonusTags.join(' · ')})` : '';

  const summaryText =
    reason === 'domino'
      ? `¡Dominó de ${SEAT_META[winnerSeat].shortName}${bonusSuffix}! La ${SEAT_META[winnerSeat].teamLabel} suma ${pointsAwarded} tantos.`
      : `¡Juego Trancado! Gana ${SEAT_META[winnerSeat].shortName} (${SEAT_META[winnerSeat].teamLabel}) por menor conteo (${teamPips[winningTeam]} vs ${losingTeamPips} pintas).`;

  return {
    reason,
    winnerSeat,
    winningTeam,
    pipsBySeat,
    teamPips,
    basePoints,
    bonusPoints,
    pointsAwarded,
    isCapicua,
    isChuchazo,
    summaryText,
  };
}

export function applyPlayTile(
  state: GameRoundState,
  tileId: string,
  requestedSide?: PlaySide
): GameRoundState {
  if (state.outcome) return state;

  const seat = state.currentTurn;
  const hand = state.hands[seat];
  const tile = hand.find((t) => t.id === tileId);
  if (!tile) return state;

  const legal = getLegalMoveOption(
    tile,
    state.leftEnd,
    state.rightEnd,
    state.startingRule
  );
  if (legal.validSides.length === 0) return state;

  let side: PlaySide = requestedSide ?? legal.validSides[0];
  if (!legal.validSides.includes(side)) {
    side = legal.validSides[0];
  }

  let newLeftEnd: Pip;
  let newRightEnd: Pip;
  let placed: PlacedTile;
  const moveIndex = state.history.length + 1;

  if (side === 'initial' || state.leftEnd === null || state.rightEnd === null) {
    newLeftEnd = tile.a;
    newRightEnd = tile.b;
    placed = {
      tile,
      playedBy: seat,
      side: 'initial',
      leftPip: tile.a,
      rightPip: tile.b,
      moveIndex,
    };
  } else if (side === 'left') {
    const currentLeft = state.leftEnd;
    const outwardLeft = tile.b === currentLeft ? tile.a : tile.b;
    newLeftEnd = outwardLeft;
    newRightEnd = state.rightEnd;
    placed = {
      tile,
      playedBy: seat,
      side: 'left',
      leftPip: outwardLeft,
      rightPip: currentLeft,
      moveIndex,
    };
  } else {
    const currentRight = state.rightEnd;
    const outwardRight = tile.a === currentRight ? tile.b : tile.a;
    newLeftEnd = state.leftEnd;
    newRightEnd = outwardRight;
    placed = {
      tile,
      playedBy: seat,
      side: 'right',
      leftPip: currentRight,
      rightPip: outwardRight,
      moveIndex,
    };
  }

  const nextHand = hand.filter((t) => t.id !== tile.id);
  const nextHands: Record<Seat, DominoTile[]> = {
    ...state.hands,
    [seat]: nextHand,
  };

  const nextBoard =
    placed.side === 'left'
      ? [placed, ...state.board]
      : [...state.board, placed];

  const newBonuses: BonusEvent[] = [...state.bonuses];
  let triggeredBonus: BonusEvent | undefined;
  let callout: TableCalloutBanner | null = null;

  let isCapicua = false;
  let isChuchazo = false;
  let endBonusPoints = 0;

  if (nextHand.length === 0) {
    // Check Capicúa: closing hand with a non-double tile that fits both open ends OR leaves both open ends equal
    const matchedBothEnds =
      !tile.isDouble &&
      state.leftEnd !== null &&
      state.rightEnd !== null &&
      ((tileMatchesPip(tile, state.leftEnd) &&
        tileMatchesPip(tile, state.rightEnd)) ||
        newLeftEnd === newRightEnd);

    if (state.rules.capicuaBonus && matchedBothEnds) {
      isCapicua = true;
      endBonusPoints += 25;
      triggeredBonus = {
        id: `capicua-${moveIndex}`,
        moveIndex,
        seat,
        team: SEAT_META[seat].team,
        type: 'capicua',
        points: 25,
        title: '¡CAPICÚA! +25 PTS',
        detail: `${SEAT_META[seat].shortName} remató con [${tile.a}|${tile.b}] cuadrando ambas puntas.`,
      };
      newBonuses.push(triggeredBonus);
      callout = {
        id: triggeredBonus.id,
        title: '¡CAPICÚA! +25 TANTOS',
        subtitle: `Remate maestro de ${SEAT_META[seat].shortName} con [${tile.a}|${tile.b}]`,
        tone: 'gold',
      };
    }

    if (state.rules.chuchazoBonus && tile.id === '0-0') {
      isChuchazo = true;
      endBonusPoints += 20;
      const chuchazoBonus: BonusEvent = {
        id: `chuchazo-${moveIndex}`,
        moveIndex,
        seat,
        team: SEAT_META[seat].team,
        type: 'chuchazo',
        points: 20,
        title: '¡CHUCHAZO [0|0]! +20 PTS',
        detail: `${SEAT_META[seat].shortName} cerró la mano con la Cochina [0|0].`,
      };
      triggeredBonus = chuchazoBonus;
      newBonuses.push(chuchazoBonus);
      callout = {
        id: chuchazoBonus.id,
        title: '¡CHUCHAZO [0|0]! +20 TANTOS',
        subtitle: `${SEAT_META[seat].shortName} cerró con el Doble Blanco`,
        tone: 'gold',
      };
    }
  } else if (
    newLeftEnd === newRightEnd &&
    placed.side !== 'initial' &&
    !tile.isDouble
  ) {
    callout = {
      id: `cuadre-${moveIndex}`,
      title: `¡CUADRE A ${newLeftEnd}-${newRightEnd}!`,
      subtitle: `${SEAT_META[seat].shortName} cuadró ambas puntas al ${newLeftEnd}`,
      tone: 'emerald',
    };
  }

  const record: MoveRecord = {
    moveIndex,
    seat,
    type: 'play',
    tile,
    side: placed.side,
    boardLeftBefore: state.leftEnd,
    boardRightBefore: state.rightEnd,
    boardLeftAfter: newLeftEnd,
    boardRightAfter: newRightEnd,
    bonusTriggered: triggeredBonus,
  };

  let outcome: RoundOutcome | null = null;
  if (nextHand.length === 0) {
    outcome = computeRoundOutcome('domino', seat, nextHands, {
      isCapicua,
      isChuchazo,
      endBonusPoints,
    });
  } else if (isBoardLocked(nextHands, newLeftEnd, newRightEnd)) {
    outcome = computeRoundOutcome('tranca', seat, nextHands);
    callout = {
      id: `tranca-${moveIndex}`,
      title: '¡JUEGO TRANCADO!',
      subtitle: `Mesa cerrada en ${newLeftEnd} y ${newRightEnd} · Conteo de pintas`,
      tone: 'gold',
    };
  }

  return {
    ...state,
    hands: nextHands,
    board: nextBoard,
    leftEnd: newLeftEnd,
    rightEnd: newRightEnd,
    currentTurn: outcome ? seat : getNextSeat(seat),
    consecutivePasses: 0,
    history: [...state.history, record],
    bonuses: newBonuses,
    lastCallout: callout,
    outcome,
  };
}

export function applyPassTurn(state: GameRoundState): GameRoundState {
  if (state.outcome) return state;
  const legal = getLegalMovesForCurrentTurn(state);
  if (legal.length > 0) {
    return state;
  }

  const seat = state.currentTurn;
  const nextPasses = state.consecutivePasses + 1;
  const moveIndex = state.history.length + 1;

  // Find who played the last tile on the board
  const lastPlayRecord = [...state.history]
    .reverse()
    .find((r) => r.type === 'play');

  const newBonuses: BonusEvent[] = [...state.bonuses];
  let triggeredBonus: BonusEvent | undefined;
  let callout: TableCalloutBanner = {
    id: `pass-${moveIndex}`,
    title: `¡PASÓ ${SEAT_META[seat].shortName.toUpperCase()}!`,
    subtitle: `Fallo a las puntas ${state.leftEnd} y ${state.rightEnd}`,
    tone: 'sky',
  };

  if (lastPlayRecord) {
    const actor = lastPlayRecord.seat;
    const actorTeam = SEAT_META[actor].team;
    const passerTeam = SEAT_META[seat].team;

    if (
      nextPasses === 1 &&
      state.rules.primerPaseBonus &&
      actorTeam !== passerTeam
    ) {
      triggeredBonus = {
        id: `pase-derecha-${moveIndex}`,
        moveIndex,
        seat: actor,
        team: actorTeam,
        type: 'pase-derecha',
        points: 10,
        title: '¡PASE DE DERECHA! +10 PTS',
        detail: `${SEAT_META[actor].shortName} hizo pasar a ${SEAT_META[seat].shortName}.`,
      };
      newBonuses.push(triggeredBonus);
      callout = {
        id: triggeredBonus.id,
        title: '¡PASE FORZADO! +10 TANTOS',
        subtitle: `${SEAT_META[actor].shortName} hizo pasar a ${SEAT_META[seat].shortName}`,
        tone: 'emerald',
      };
    } else if (nextPasses === 3 && state.rules.pasoCorridoBonus) {
      triggeredBonus = {
        id: `paso-corrido-${moveIndex}`,
        moveIndex,
        seat: actor,
        team: actorTeam,
        type: 'paso-corrido',
        points: 25,
        title: '¡PASO CORRIDO! +25 PTS',
        detail: `${SEAT_META[actor].shortName} dio paso corrido a los 3 jugadores en la mesa.`,
      };
      newBonuses.push(triggeredBonus);
      callout = {
        id: triggeredBonus.id,
        title: '¡PASO CORRIDO! +25 TANTOS',
        subtitle: `Los 3 jugadores pasaron tras la ficha de ${SEAT_META[actor].shortName}`,
        tone: 'gold',
      };
    }
  }

  const record: MoveRecord = {
    moveIndex,
    seat,
    type: 'pass',
    boardLeftBefore: state.leftEnd,
    boardRightBefore: state.rightEnd,
    boardLeftAfter: state.leftEnd,
    boardRightAfter: state.rightEnd,
    passedOnEnds:
      state.leftEnd !== null && state.rightEnd !== null
        ? [state.leftEnd, state.rightEnd]
        : undefined,
    bonusTriggered: triggeredBonus,
  };

  const outcome =
    nextPasses >= 4
      ? computeRoundOutcome('tranca', seat, state.hands)
      : null;

  return {
    ...state,
    currentTurn: outcome ? seat : getNextSeat(seat),
    consecutivePasses: nextPasses,
    history: [...state.history, record],
    bonuses: newBonuses,
    lastCallout: callout,
    outcome,
  };
}

/** Swap two tiles between any hands (before or during training) to set up custom drills */
export function swapTilesBetweenHands(
  state: GameRoundState,
  seatA: Seat,
  tileIdA: string,
  seatB: Seat,
  tileIdB: string
): GameRoundState {
  if (seatA === seatB) return state;
  const tileA = state.hands[seatA].find((t) => t.id === tileIdA);
  const tileB = state.hands[seatB].find((t) => t.id === tileIdB);
  if (!tileA || !tileB) return state;

  const nextHands: Record<Seat, DominoTile[]> = {
    ...state.hands,
    [seatA]: sortHand(
      state.hands[seatA].map((t) => (t.id === tileIdA ? tileB : t))
    ),
    [seatB]: sortHand(
      state.hands[seatB].map((t) => (t.id === tileIdB ? tileA : t))
    ),
  };

  const nextTurn =
    state.board.length === 0 && state.startingRule === 'double-six'
      ? findDoubleSixHolder(nextHands)
      : state.currentTurn;

  return {
    ...state,
    hands: nextHands,
    currentTurn: nextTurn,
  };
}

export function computeSuitStats(state: GameRoundState): SuitStat[] {
  const stats: SuitStat[] = [];
  for (let p = 0 as Pip; p <= 6; p = (p + 1) as Pip) {
    let playedCount = 0;
    for (const placed of state.board) {
      if (placed.tile.a === p || placed.tile.b === p) {
        playedCount++;
      }
    }

    const passedSet = new Set<Seat>();
    for (const rec of state.history) {
      if (rec.type === 'pass' && rec.passedOnEnds) {
        if (rec.passedOnEnds[0] === p || rec.passedOnEnds[1] === p) {
          passedSet.add(rec.seat);
        }
      }
    }

    stats.push({
      pip: p,
      playedCount,
      remainingCount: 7 - playedCount,
      isDead: playedCount >= 7,
      passedSeats: Array.from(passedSet),
    });
  }
  return stats;
}

/**
 * Evaluates all legal moves for the current active player using classical
 * Latin / Partnership Domino heuristics and returns sorted tactical recommendations.
 */
export function evaluateTacticalMoves(state: GameRoundState): TacticalHint[] {
  const legalOptions = getLegalMovesForCurrentTurn(state);
  if (legalOptions.length === 0) return [];

  const seat = state.currentTurn;
  const hand = state.hands[seat];
  const partner = SEAT_META[seat].partner;
  const nextSeat = getNextSeat(seat); // Right-hand opponent
  const prevSeat = SEAT_ORDER[(SEAT_ORDER.indexOf(seat) + 3) % 4]; // Left-hand opponent
  const suitStats = computeSuitStats(state);

  // Track which suits partner played recently
  const partnerPlayedSuits = new Set<Pip>();
  for (const rec of state.history) {
    if (rec.seat === partner && rec.type === 'play' && rec.tile) {
      if (rec.side === 'left' && rec.boardLeftAfter !== null) {
        partnerPlayedSuits.add(rec.boardLeftAfter);
      } else if (rec.side === 'right' && rec.boardRightAfter !== null) {
        partnerPlayedSuits.add(rec.boardRightAfter);
      }
    }
  }

  const hints: TacticalHint[] = [];

  for (const opt of legalOptions) {
    for (const side of opt.validSides) {
      const tile = opt.tile;
      let resultingLeft: Pip;
      let resultingRight: Pip;

      if (
        side === 'initial' ||
        state.leftEnd === null ||
        state.rightEnd === null
      ) {
        resultingLeft = tile.a;
        resultingRight = tile.b;
      } else if (side === 'left') {
        resultingLeft = tile.b === state.leftEnd ? tile.a : tile.b;
        resultingRight = state.rightEnd;
      } else {
        resultingLeft = state.leftEnd;
        resultingRight = tile.a === state.rightEnd ? tile.b : tile.a;
      }

      const remainingHand = hand.filter((t) => t.id !== tile.id);
      let score = 50;
      const reasons: string[] = [];

      // 1. Immediate win check + Traditional Capicúa / Chuchazo check
      if (remainingHand.length === 0) {
        score += 100;
        const isCapicuaFinish =
          state.rules.capicuaBonus &&
          !tile.isDouble &&
          state.leftEnd !== null &&
          state.rightEnd !== null &&
          ((tileMatchesPip(tile, state.leftEnd) &&
            tileMatchesPip(tile, state.rightEnd)) ||
            resultingLeft === resultingRight);

        if (isCapicuaFinish) {
          score += 25;
          reasons.push(
            '¡Remate en CAPICÚA (+25 tantos extra)! Domina cerrando por ambas puntas.'
          );
        } else if (state.rules.chuchazoBonus && tile.id === '0-0') {
          score += 20;
          reasons.push(
            '¡Remate con CHUCHAZO [0|0] (+20 tantos extra)! Cierra la mano con el Doble Blanco.'
          );
        } else {
          reasons.push('Domina la mano de inmediato cerrando sin fichas.');
        }
      }

      // 2. Unloading doubles ("salir de dobles")
      if (tile.isDouble) {
        const companionCount = remainingHand.filter(
          (t) => t.a === tile.a || t.b === tile.a
        ).length;
        score += 18 + tile.pips;
        if (companionCount >= 1) {
          score += 8;
          reasons.push(
            `Descarga el doble ${tile.id} manteniendo ${companionCount} ficha(s) de respaldo del palo ${tile.a}.`
          );
        } else {
          reasons.push(
            `Se libera del doble ${tile.id} (${tile.pips} pts) antes de que cierren el palo ${tile.a}.`
          );
        }
      }

      // 3. High pip weight unload
      if (tile.pips >= 8 && !tile.isDouble) {
        score += Math.round(tile.pips * 1.4);
        reasons.push(
          `Descarga ficha pesada (${tile.pips} pintas) reduciendo riesgo en tranca.`
        );
      } else if (tile.pips > 0) {
        score += tile.pips;
      }

      // 4. Suit control & diversity in remaining hand
      const outwardPip =
        side === 'left'
          ? resultingLeft
          : side === 'right'
            ? resultingRight
            : tile.b;
      const supportForOutward = remainingHand.filter(
        (t) => t.a === outwardPip || t.b === outwardPip
      ).length;

      if (supportForOutward >= 2) {
        score += 12;
        reasons.push(
          `Deja abierto el ${outwardPip}, palo donde conservas mayoría (${supportForOutward} más en mano).`
        );
      } else if (
        supportForOutward === 0 &&
        remainingHand.length > 0 &&
        !tile.isDouble
      ) {
        score -= 7;
        reasons.push(
          `Atención: te quedas fallo al ${outwardPip} tras abrir esa punta.`
        );
      }

      // 5. Punishing opponents' known passes ("castigar fallo contrario")
      const leftPassedByOpp =
        suitStats[resultingLeft].passedSeats.includes(nextSeat) ||
        suitStats[resultingLeft].passedSeats.includes(prevSeat);
      const rightPassedByOpp =
        suitStats[resultingRight].passedSeats.includes(nextSeat) ||
        suitStats[resultingRight].passedSeats.includes(prevSeat);

      if (leftPassedByOpp || rightPassedByOpp) {
        score += 16;
        const targetPip = leftPassedByOpp ? resultingLeft : resultingRight;
        reasons.push(
          `Castiga fallo conocido de los rivales dejando punta en ${targetPip}.`
        );
      }

      // 6. Avoid forcing partner to pass
      if (
        suitStats[resultingLeft].passedSeats.includes(partner) &&
        suitStats[resultingRight].passedSeats.includes(partner)
      ) {
        score -= 14;
        reasons.push(
          `Riesgo: ambas puntas (${resultingLeft} y ${resultingRight}) incomodan al compañero.`
        );
      } else if (
        partnerPlayedSuits.has(resultingLeft) ||
        partnerPlayedSuits.has(resultingRight)
      ) {
        score += 9;
        reasons.push('Apoya el palo iniciado por el compañero.');
      }

      // 7. Squaring the board ("Cuadrar" a un mismo número)
      if (resultingLeft === resultingRight && side !== 'initial') {
        const copiesInHand = remainingHand.filter(
          (t) => t.a === resultingLeft || t.b === resultingLeft
        ).length;
        if (
          copiesInHand >= 1 ||
          suitStats[resultingLeft].passedSeats.includes(nextSeat)
        ) {
          score += 14;
          reasons.push(
            `Cuadra la mesa a ${resultingLeft}-${resultingLeft} con control del palo.`
          );
        } else {
          score -= 8;
          reasons.push(
            `Cuadra a ${resultingLeft}-${resultingLeft} sin respaldo propio en mano.`
          );
        }
      }

      if (reasons.length === 0) {
        reasons.push(
          `Mantiene flexibilidad en mano dejando puntas ${resultingLeft} y ${resultingRight}.`
        );
      }

      const sideLabel =
        side === 'initial'
          ? 'Salida'
          : side === 'left'
            ? `Izquierda (sobre ${state.leftEnd})`
            : `Derecha (sobre ${state.rightEnd})`;

      hints.push({
        tile,
        side,
        score: Math.min(99, Math.max(10, Math.round(score))),
        headline: `Jugar [${tile.a}|${tile.b}] · ${sideLabel}`,
        reasons,
        resultingLeft,
        resultingRight,
      });
    }
  }

  return hints.sort((a, b) => b.score - a.score);
}
