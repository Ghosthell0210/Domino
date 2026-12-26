import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  applyPassTurn,
  applyPlayTile,
  computeSuitStats,
  countHandPips,
  dealRound,
  DEFAULT_TRADITIONAL_RULES,
  DominoTile,
  evaluateTacticalMoves,
  GameMode,
  GameRoundState,
  getLegalMovesForCurrentTurn,
  PlaySide,
  ScenarioPreset,
  Seat,
  SEAT_META,
  SEAT_ORDER,
  StartingRule,
  swapTilesBetweenHands,
  TraditionalRulesConfig,
} from './game/dominoRules';
import { DominoTileView } from './components/DominoTileView';
import { BoardSnake } from './components/BoardSnake';
import { TacticalDrawer } from './components/TacticalDrawer';
import { PWAInstallButton } from './components/PWAInstallButton';
import { soundEngine } from './utils/sound';

type ShellState = 'title' | 'playing' | 'paused' | 'gameover';

const SEAT_AVATAR_COLOR: Record<Seat, string> = {
  south: 'from-amber-500 to-amber-700',
  north: 'from-amber-400 to-amber-600',
  west: 'from-sky-500 to-blue-700',
  east: 'from-sky-500 to-blue-700',
};

export default function App() {
  const initialAutostart = useMemo(() => {
    if (typeof window === 'undefined') return false;
    const params = new URLSearchParams(window.location.search);
    return params.get('autostart') === '1';
  }, []);

  const [shellState, setShellState] = useState<ShellState>(
    initialAutostart ? 'playing' : 'title'
  );
  const [mode, setMode] = useState<GameMode>('solo-4hands');
  const [startingRule, setStartingRule] = useState<StartingRule>('double-six');
  const [scenarioPreset, setScenarioPreset] =
    useState<ScenarioPreset>('standard');
  const [seedCounter, setSeedCounter] = useState<number>(1042);
  const [rules, setRules] = useState<TraditionalRulesConfig>(
    DEFAULT_TRADITIONAL_RULES
  );

  // History timeline of GameRoundState snapshots for unlimited Undo / Redo / Branching
  const [timeline, setTimeline] = useState<GameRoundState[]>(() => [
    dealRound({
      seed: 1042,
      mode: 'solo-4hands',
      startingRule: 'double-six',
      scenarioPreset: 'standard',
      rules: DEFAULT_TRADITIONAL_RULES,
    }),
  ]);
  const [timelineIdx, setTimelineIdx] = useState<number>(0);

  const currentState = timeline[timelineIdx];

  // UI state during play
  const [selectedTileId, setSelectedTileId] = useState<string | null>(null);
  const [drawerOpen, setDrawerOpen] = useState<boolean>(false);
  const [drawerTab, setDrawerTab] = useState<'coach' | 'counts' | 'history'>(
    'coach'
  );
  const [revealBotHands, setRevealBotHands] = useState<boolean>(false);
  const [coloredPips, setColoredPips] = useState<boolean>(true);
  const [muted, setMuted] = useState<boolean>(false);

  // Tile swap training mode ("Editar Manos")
  const [swapMode, setSwapMode] = useState<boolean>(false);
  const [swapPick, setSwapPick] = useState<{
    seat: Seat;
    tileId: string;
  } | null>(null);

  // Cumulative session scoreboard across hands
  const [sessionScore, setSessionScore] = useState<{
    NS: number;
    EW: number;
    handsPlayed: number;
  }>({
    NS: 0,
    EW: 0,
    handsPlayed: 0,
  });

  const [showcaseFlip, setShowcaseFlip] = useState<number>(0);

  // Automatic screen resolution detection (adapts automatically to any phone/tablet/desktop screen)
  const [screenRes, setScreenRes] = useState<{
    width: number;
    height: number;
    dpr: number;
  }>(() => ({
    width: typeof window !== 'undefined' ? window.innerWidth : 390,
    height: typeof window !== 'undefined' ? window.innerHeight : 844,
    dpr:
      typeof window !== 'undefined'
        ? Math.round((window.devicePixelRatio || 1) * 10) / 10
        : 2,
  }));

  const [tileScaleMode, setTileScaleMode] = useState<
    'auto' | 'compact' | 'mini'
  >('auto');

  useEffect(() => {
    const updateScreenRes = () => {
      const vv = window.visualViewport;
      const w = Math.round(vv ? vv.width : window.innerWidth);
      const h = Math.round(vv ? vv.height : window.innerHeight);
      const dpr = Math.round((window.devicePixelRatio || 1) * 10) / 10;
      setScreenRes((prev) =>
        prev.width === w && prev.height === h && prev.dpr === dpr
          ? prev
          : { width: w, height: h, dpr }
      );
    };
    updateScreenRes();
    window.addEventListener('resize', updateScreenRes);
    window.addEventListener('orientationchange', updateScreenRes);
    window.visualViewport?.addEventListener('resize', updateScreenRes);
    return () => {
      window.removeEventListener('resize', updateScreenRes);
      window.removeEventListener('orientationchange', updateScreenRes);
      window.visualViewport?.removeEventListener('resize', updateScreenRes);
    };
  }, []);

  const tileScaleMultiplier =
    tileScaleMode === 'mini'
      ? 0.74
      : tileScaleMode === 'compact'
        ? 0.86
        : 1.0;

  // Exact pixel tile sizes for the 4 hands derived from the phone's screen resolution
  const nsRackShortPx = useMemo(() => {
    const raw = Math.min(screenRes.width / 19.5, screenRes.height / 21.5);
    return Math.round(Math.max(15, Math.min(27, raw * tileScaleMultiplier)));
  }, [screenRes.height, screenRes.width, tileScaleMultiplier]);

  const ewRackShortPx = useMemo(() => {
    const raw = Math.min(screenRes.width / 23.5, screenRes.height / 23.5);
    return Math.round(Math.max(13, Math.min(22, raw * tileScaleMultiplier)));
  }, [screenRes.height, screenRes.width, tileScaleMultiplier]);

  const safePushState = useCallback((stateName: ShellState) => {
    try {
      if (window.location.protocol !== 'file:') {
        window.history.pushState({ dominoShell: stateName }, '');
      }
    } catch {
      // Ignore SecurityError on file:///android_asset/ inside WebIntoApp WebView
    }
  }, []);

  // Mirror shellState to document.body.dataset.state and push history state for WebIntoApp Android Back button
  useEffect(() => {
    document.body.dataset.state = shellState;
    if (shellState !== 'title') {
      safePushState(shellState);
    }
  }, [safePushState, shellState]);

  // Intercept Android hardware back button inside WebIntoApp / mobile WebView
  useEffect(() => {
    const onPopState = () => {
      if (drawerOpen) {
        setDrawerOpen(false);
        safePushState(shellState);
        return;
      }
      if (swapMode) {
        setSwapMode(false);
        setSwapPick(null);
        safePushState(shellState);
        return;
      }
      if (shellState === 'playing') {
        setShellState('paused');
        safePushState('paused');
      } else if (shellState === 'paused' || shellState === 'gameover') {
        setShellState('title');
      }
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, [drawerOpen, safePushState, shellState, swapMode]);

  const legalMoves = useMemo(
    () => getLegalMovesForCurrentTurn(currentState),
    [currentState]
  );

  const legalByTileId = useMemo(() => {
    const map = new Map<string, PlaySide[]>();
    for (const opt of legalMoves) {
      map.set(opt.tile.id, opt.validSides);
    }
    return map;
  }, [legalMoves]);

  const tacticalHints = useMemo(
    () => evaluateTacticalMoves(currentState),
    [currentState]
  );

  const bestHintTileId = tacticalHints[0]?.tile.id ?? null;

  const suitStats = useMemo(
    () => computeSuitStats(currentState),
    [currentState]
  );

  const selectedTileObj: DominoTile | null = useMemo(() => {
    if (!selectedTileId) return null;
    const hand = currentState.hands[currentState.currentTurn];
    return hand.find((t) => t.id === selectedTileId) ?? null;
  }, [currentState, selectedTileId]);

  const selectedTileValidSides: PlaySide[] = useMemo(() => {
    if (!selectedTileId) return [];
    return legalByTileId.get(selectedTileId) ?? [];
  }, [legalByTileId, selectedTileId]);

  const pushNextState = useCallback(
    (next: GameRoundState) => {
      setTimeline((prev) => [...prev.slice(0, timelineIdx + 1), next]);
      setTimelineIdx((prevIdx) => prevIdx + 1);
      setSelectedTileId(null);

      // Check if an in-play bonus (Pase de Derecha +10 or Paso Corrido +25) was triggered
      const lastMove = next.history[next.history.length - 1];
      const inPlayBonus =
        lastMove?.bonusTriggered &&
        (lastMove.bonusTriggered.type === 'pase-derecha' ||
          lastMove.bonusTriggered.type === 'paso-corrido')
          ? lastMove.bonusTriggered
          : undefined;

      if (lastMove?.bonusTriggered) {
        soundEngine.playBonusFanfare();
      }

      if (next.outcome) {
        soundEngine.playRoundEnd(next.outcome.reason);
        setSessionScore((prev) => ({
          NS:
            prev.NS +
            (inPlayBonus?.team === 'NS' ? inPlayBonus.points : 0) +
            (next.outcome?.winningTeam === 'NS'
              ? next.outcome.pointsAwarded
              : 0),
          EW:
            prev.EW +
            (inPlayBonus?.team === 'EW' ? inPlayBonus.points : 0) +
            (next.outcome?.winningTeam === 'EW'
              ? next.outcome.pointsAwarded
              : 0),
          handsPlayed: prev.handsPlayed + 1,
        }));
        setShellState('gameover');
      } else if (inPlayBonus) {
        setSessionScore((prev) => ({
          ...prev,
          NS: prev.NS + (inPlayBonus.team === 'NS' ? inPlayBonus.points : 0),
          EW: prev.EW + (inPlayBonus.team === 'EW' ? inPlayBonus.points : 0),
        }));
      }
    },
    [timelineIdx]
  );

  const startNewRound = useCallback(
    (overrideOpts?: {
      seed?: number;
      mode?: GameMode;
      startingRule?: StartingRule;
      scenarioPreset?: ScenarioPreset;
      rules?: TraditionalRulesConfig;
    }) => {
      const nextSeed = overrideOpts?.seed ?? seedCounter;
      const nextMode = overrideOpts?.mode ?? mode;
      const nextRule = overrideOpts?.startingRule ?? startingRule;
      const nextPreset = overrideOpts?.scenarioPreset ?? scenarioPreset;
      const nextTradRules = overrideOpts?.rules ?? rules;

      const initial = dealRound({
        seed: nextSeed,
        mode: nextMode,
        startingRule: nextRule,
        scenarioPreset: nextPreset,
        rules: nextTradRules,
      });

      setTimeline([initial]);
      setTimelineIdx(0);
      setSelectedTileId(null);
      setSwapMode(false);
      setSwapPick(null);
      setShellState('playing');
      if (document.activeElement instanceof HTMLElement) {
        document.activeElement.blur();
      }
    },
    [mode, rules, scenarioPreset, seedCounter, startingRule]
  );

  const handlePlayTile = useCallback(
    (tileId: string, explicitSide?: PlaySide) => {
      if (currentState.outcome) return;
      const validSides = legalByTileId.get(tileId);
      if (!validSides || validSides.length === 0) return;

      if (validSides.length > 1 && !explicitSide) {
        soundEngine.playTileSelect();
        setSelectedTileId((prev) => (prev === tileId ? null : tileId));
        return;
      }

      const sideToUse = explicitSide ?? validSides[0];
      const tile = currentState.hands[currentState.currentTurn].find(
        (t) => t.id === tileId
      );
      soundEngine.playTilePlace(tile?.isDouble ?? false);
      const nextState = applyPlayTile(currentState, tileId, sideToUse);
      pushNextState(nextState);
    },
    [currentState, legalByTileId, pushNextState]
  );

  const handlePassTurn = useCallback(() => {
    if (currentState.outcome || legalMoves.length > 0) return;
    soundEngine.playPassKnock();
    const nextState = applyPassTurn(currentState);
    pushNextState(nextState);
  }, [currentState, legalMoves.length, pushNextState]);

  const handleUndo = useCallback(() => {
    if (timelineIdx <= 0) return;
    setTimelineIdx((i) => i - 1);
    setSelectedTileId(null);
    if (shellState === 'gameover') {
      setShellState('playing');
    }
  }, [shellState, timelineIdx]);

  const handleRedo = useCallback(() => {
    if (timelineIdx >= timeline.length - 1) return;
    setTimelineIdx((i) => i + 1);
    setSelectedTileId(null);
  }, [timeline.length, timelineIdx]);

  const handleJumpToStep = useCallback(
    (stepCount: number) => {
      const targetIdx = Math.max(0, Math.min(timeline.length - 1, stepCount));
      setTimelineIdx(targetIdx);
      setSelectedTileId(null);
      if (shellState === 'gameover' && !timeline[targetIdx].outcome) {
        setShellState('playing');
      }
    },
    [shellState, timeline]
  );

  const handleTileClickInSeat = useCallback(
    (seat: Seat, tile: DominoTile) => {
      if (swapMode) {
        soundEngine.playTileSelect();
        if (!swapPick) {
          setSwapPick({ seat, tileId: tile.id });
        } else if (swapPick.seat === seat && swapPick.tileId === tile.id) {
          setSwapPick(null);
        } else if (swapPick.seat === seat) {
          setSwapPick({ seat, tileId: tile.id });
        } else {
          const swapped = swapTilesBetweenHands(
            currentState,
            swapPick.seat,
            swapPick.tileId,
            seat,
            tile.id
          );
          setTimeline((prev) => [...prev.slice(0, timelineIdx + 1), swapped]);
          setTimelineIdx((i) => i + 1);
          setSwapPick(null);
        }
        return;
      }

      if (seat !== currentState.currentTurn) return;
      if (currentState.mode === 'bots' && seat !== 'south') return;

      handlePlayTile(tile.id);
    },
    [currentState, handlePlayTile, swapMode, swapPick, timelineIdx]
  );

  // Automatic Bot Turn execution when mode === 'bots' and currentTurn !== 'south'
  const botTimerRef = useRef<number | null>(null);
  useEffect(() => {
    if (botTimerRef.current) {
      window.clearTimeout(botTimerRef.current);
      botTimerRef.current = null;
    }

    if (
      shellState !== 'playing' ||
      currentState.mode !== 'bots' ||
      currentState.outcome ||
      swapMode ||
      currentState.currentTurn === 'south'
    ) {
      return;
    }

    botTimerRef.current = window.setTimeout(() => {
      const hints = evaluateTacticalMoves(currentState);
      if (hints.length > 0) {
        const chosen = hints[0];
        soundEngine.playTilePlace(chosen.tile.isDouble);
        const nextState = applyPlayTile(
          currentState,
          chosen.tile.id,
          chosen.side
        );
        pushNextState(nextState);
      } else {
        soundEngine.playPassKnock();
        const nextState = applyPassTurn(currentState);
        pushNextState(nextState);
      }
    }, 480);

    return () => {
      if (botTimerRef.current) {
        window.clearTimeout(botTimerRef.current);
      }
    };
  }, [currentState, pushNextState, shellState, swapMode]);

  // Global keyboard shortcuts
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (
        e.target instanceof HTMLInputElement ||
        e.target instanceof HTMLSelectElement ||
        e.target instanceof HTMLTextAreaElement
      ) {
        return;
      }

      if (shellState === 'title') {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          startNewRound();
        }
        return;
      }

      if (e.key === 'Escape' || e.key.toLowerCase() === 'p') {
        e.preventDefault();
        setShellState((prev) =>
          prev === 'playing'
            ? 'paused'
            : prev === 'paused'
              ? 'playing'
              : prev
        );
        return;
      }

      if (e.key.toLowerCase() === 'm') {
        e.preventDefault();
        setMuted((prev) => {
          const next = !prev;
          soundEngine.muted = next;
          return next;
        });
        return;
      }

      if (shellState !== 'playing') return;

      if (e.key.toLowerCase() === 'z') {
        e.preventDefault();
        handleUndo();
      } else if (e.key.toLowerCase() === 'y') {
        e.preventDefault();
        handleRedo();
      } else if (e.key.toLowerCase() === 'r') {
        e.preventDefault();
        const nextSeed = seedCounter + 1;
        setSeedCounter(nextSeed);
        startNewRound({ seed: nextSeed });
      } else if (e.key === ' ') {
        e.preventDefault();
        if (legalMoves.length === 0) {
          handlePassTurn();
        } else if (tacticalHints.length > 0) {
          handlePlayTile(tacticalHints[0].tile.id, tacticalHints[0].side);
        }
      }
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [
    handlePassTurn,
    handlePlayTile,
    handleRedo,
    handleUndo,
    legalMoves.length,
    seedCounter,
    shellState,
    startNewRound,
    tacticalHints,
  ]);

  const toggleMute = (e: React.MouseEvent<HTMLButtonElement>) => {
    e.currentTarget.blur();
    setMuted((prev) => {
      const next = !prev;
      soundEngine.muted = next;
      return next;
    });
  };

  /**
   * Renders one of the 4 table seats (Norte at Top, Sur at Bottom, Oeste on Left, Este on Right)
   * with a classic wooden rack ("atril de madera") and player medallion.
   * - Top & Bottom seats: single horizontal row of vertical domino tiles.
   * - Left & Right seats: single vertical column of horizontal domino tiles facing the center!
   */
  const renderTablePlayerSeat = (
    seat: Seat,
    side: 'top' | 'bottom' | 'left' | 'right'
  ) => {
    const tiles = currentState.hands[seat];
    const isCurrentTurn =
      !currentState.outcome && currentState.currentTurn === seat;
    const meta = SEAT_META[seat];
    const pips = countHandPips(tiles);
    const hideFaces =
      currentState.mode === 'bots' && seat !== 'south' && !revealBotHands;

    const isSideSeat = side === 'left' || side === 'right';
    const tileOrientation = isSideSeat ? 'horizontal' : 'vertical';
    const tileSize = isSideSeat ? 'rack-ew' : 'rack-ns';
    const rackCustomShortPx = isSideSeat ? ewRackShortPx : nsRackShortPx;

    const inlineSeatBadge = (
      <div
        className={`flex ${
          isSideSeat
            ? 'flex-col items-center px-1.5 py-1 border-b border-amber-500/20 mb-0.5'
            : 'flex-col items-center justify-center px-2 py-0.5 border-r border-amber-500/20 mr-0.5'
        } gap-0.5 rounded-lg transition-colors shrink-0 whitespace-nowrap ${
          isCurrentTurn
            ? 'bg-gradient-to-b from-[#4E2D14] to-[#2C180A] text-amber-200'
            : 'bg-[#1A0E07]/85 text-amber-100/90'
        }`}
      >
        <div className="flex items-center gap-1">
          <div
            className={`w-3.5 h-3.5 rounded-full bg-gradient-to-br ${SEAT_AVATAR_COLOR[seat]} border ${
              isCurrentTurn ? 'border-amber-200' : 'border-amber-700/60'
            } flex items-center justify-center font-display font-bold text-[8px] text-white shrink-0`}
          >
            {meta.shortName.slice(0, 1)}
          </div>

          <span
            className={`font-display text-[10px] font-bold leading-none ${
              isCurrentTurn ? 'text-amber-300' : 'text-amber-100'
            }`}
          >
            {isSideSeat ? meta.shortName.slice(0, 3) : meta.shortName}
          </span>
        </div>

        <div
          className={`flex ${
            isSideSeat ? 'flex-col items-center gap-0.5' : 'items-center gap-1'
          }`}
        >
          <span className="text-[9px] font-mono-tabular text-emerald-300 font-semibold leading-none">
            {hideFaces ? `${tiles.length}f` : `${pips}p`}
          </span>

          {isCurrentTurn && (
            <span className="px-1 py-0.5 rounded bg-amber-400 text-stone-950 font-mono-tabular text-[7px] font-extrabold leading-none">
              TURNO
            </span>
          )}
        </div>

        {isCurrentTurn &&
          legalMoves.length === 0 &&
          (currentState.mode === 'solo-4hands' || seat === 'south') && (
            <button
              type="button"
              onClick={handlePassTurn}
              className="mt-0.5 px-1.5 py-0.5 rounded bg-emerald-400 hover:bg-emerald-300 text-stone-950 font-bold text-[8px] shadow cursor-pointer whitespace-nowrap"
            >
              Pasar
            </button>
          )}
      </div>
    );

    return (
      <section
        aria-label={`Mano de ${meta.name}`}
        data-testid={`hand-${seat}`}
        className="flex items-center justify-center z-20 shrink-0"
      >
        <div
          className={`relative rounded-xl bg-gradient-to-b from-[#4A2B16] via-[#341D0E] to-[#231208] border ${
            isCurrentTurn
              ? 'border-amber-400 shadow-[0_0_14px_rgba(251,191,36,0.28),inset_0_1px_4px_rgba(0,0,0,0.7)]'
              : 'border-[#5C371E] shadow-[0_4px_10px_rgba(0,0,0,0.55),inset_0_1px_4px_rgba(0,0,0,0.7)]'
          } ${
            isSideSeat
              ? 'px-1.5 py-1.5 flex flex-col items-center justify-center gap-1 sm:gap-1.5'
              : 'px-2 py-1 flex items-center justify-center gap-1 sm:gap-1.5'
          }`}
        >
          {/* Inner wood groove ledge */}
          <div
            className={`pointer-events-none absolute ${
              isSideSeat
                ? 'inset-y-1.5 left-0.5 w-0.5 rounded-full bg-black/35'
                : 'inset-x-2 bottom-0.5 h-0.5 rounded-full bg-black/35'
            }`}
          />

          {inlineSeatBadge}

          {tiles.length === 0 ? (
            <span className="text-[10px] font-mono-tabular text-amber-200/60 px-2 py-0.5">
              ¡Dominó!
            </span>
          ) : (
            tiles.map((tile, tileIdx) => {
              const validSides = isCurrentTurn
                ? legalByTileId.get(tile.id) ?? []
                : [];
              const isPlayable =
                !swapMode &&
                isCurrentTurn &&
                (currentState.mode === 'solo-4hands' || seat === 'south') &&
                validSides.length > 0;
              const isSelected =
                (isCurrentTurn && selectedTileId === tile.id) ||
                (swapMode &&
                  swapPick?.seat === seat &&
                  swapPick?.tileId === tile.id);
              const isBestHint =
                !swapMode &&
                isCurrentTurn &&
                bestHintTileId === tile.id &&
                (currentState.mode === 'solo-4hands' || seat === 'south');

              return (
                <DominoTileView
                  key={tile.id}
                  tile={tile}
                  orientation={tileOrientation}
                  size={tileSize}
                  customShortPx={rackCustomShortPx}
                  faceDown={hideFaces}
                  isPlayable={isPlayable}
                  isBestHint={isBestHint}
                  isSelected={isSelected}
                  validSides={validSides}
                  coloredPips={coloredPips}
                  dealIndex={
                    currentState.history.length === 0 ? tileIdx : undefined
                  }
                  onClick={
                    swapMode || isPlayable
                      ? () => handleTileClickInSeat(seat, tile)
                      : undefined
                  }
                  onPlaySide={(sideChoice) =>
                    handlePlayTile(tile.id, sideChoice)
                  }
                  ariaLabel={
                    hideFaces
                      ? `Ficha oculta de ${meta.shortName}`
                      : `Mano ${meta.shortName}: Ficha ${tile.a}-${tile.b}${
                          isPlayable ? ' (Jugable)' : ''
                        }`
                  }
                />
              );
            })
          )}
        </div>
      </section>
    );
  };

  return (
    <div className="app-viewport relative overflow-hidden bg-[radial-gradient(circle_at_center,#2B170C_0%,#140A05_100%)] text-[#F5F2EB] flex flex-col select-none">
      {/* ==================== TITLE SCREEN OVERLAY ==================== */}
      {shellState === 'title' && (
        <main
          aria-label="Pantalla de título Dominó Táctico"
          className="fixed inset-0 z-50 bg-[radial-gradient(circle_at_68%_45%,#124E31_0%,#082617_60%,#04140C_100%)] flex flex-col justify-between p-6 md:p-14 overflow-y-auto"
        >
          <div className="pointer-events-none fixed inset-3 rounded-2xl border-2 border-amber-500/20" />

          <div className="flex-1 max-w-6xl w-full mx-auto grid grid-cols-1 lg:grid-cols-12 gap-8 items-center">
            {/* Left Third: Bespoke Inline SVG Title Lockup & Configuration */}
            <div className="lg:col-span-6 space-y-5 z-10">
              <div className="space-y-3">
                <svg
                  viewBox="0 0 420 96"
                  className="w-full max-w-[380px] h-auto"
                  role="img"
                  aria-label="Dominó Táctico — Laboratorio de 4 Manos"
                >
                  <rect
                    x="2"
                    y="10"
                    width="56"
                    height="76"
                    rx="8"
                    fill="#FAF6EC"
                    stroke="#D97706"
                    strokeWidth="2.5"
                  />
                  <line
                    x1="8"
                    y1="48"
                    x2="52"
                    y2="48"
                    stroke="#3F362C"
                    strokeWidth="2"
                  />
                  <circle cx="30" cy="48" r="3" fill="#D97706" />
                  {[16, 30, 44].map((x) =>
                    [22, 36, 60, 74].map((y) => (
                      <circle
                        key={`${x}-${y}`}
                        cx={x}
                        cy={y}
                        r="3.8"
                        fill="#111827"
                      />
                    ))
                  )}
                  <text
                    x="74"
                    y="46"
                    fill="#FEF3C7"
                    fontFamily="Fraunces, Georgia, serif"
                    fontWeight="700"
                    fontSize="34"
                    letterSpacing="-0.5"
                  >
                    DOMINÓ TÁCTICO
                  </text>
                  <text
                    x="76"
                    y="74"
                    fill="#6EE7B7"
                    fontFamily="JetBrains Mono, monospace"
                    fontWeight="600"
                    fontSize="13"
                    letterSpacing="2.5"
                  >
                    MESA ABIERTA · 4 MANOS · ANÁLISIS
                  </text>
                </svg>

                <p className="text-sm md:text-base text-emerald-100/85 max-w-xl leading-relaxed">
                  Entrena en solitario en una mesa real de dominó con los{' '}
                  <strong className="text-amber-200 font-semibold">
                    cuatro atriles descubiertos
                  </strong>{' '}
                  (Sur, Este, Norte y Oeste, cada jugador en su lado de la mesa)
                  para dominar cuadres, trancas y conteo de pintas.
                </p>
              </div>

              <div className="space-y-4 bg-[#072013]/90 border border-[#1B4E34] rounded-xl p-4 max-w-xl shadow-xl">
                <div>
                  <label className="block text-xs font-semibold text-amber-200 mb-2">
                    Modalidad de Mesa
                  </label>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    <button
                      type="button"
                      onClick={() => setMode('solo-4hands')}
                      className={`p-3 rounded-lg border text-left transition-colors cursor-pointer ${
                        mode === 'solo-4hands'
                          ? 'bg-[#12462B] border-amber-400 text-amber-100'
                          : 'bg-[#092618] border-[#1A4B31] text-emerald-200/75 hover:text-emerald-100'
                      }`}
                    >
                      <div className="text-xs font-bold">
                        Entrenamiento Solo (4 Manos)
                      </div>
                      <div className="text-[11px] text-emerald-200/80 mt-0.5">
                        Los 4 atriles boca arriba · Tú juegas por todos
                      </div>
                    </button>

                    <button
                      type="button"
                      onClick={() => setMode('bots')}
                      className={`p-3 rounded-lg border text-left transition-colors cursor-pointer ${
                        mode === 'bots'
                          ? 'bg-[#12462B] border-amber-400 text-amber-100'
                          : 'bg-[#092618] border-[#1A4B31] text-emerald-200/75 hover:text-emerald-100'
                      }`}
                    >
                      <div className="text-xs font-bold">
                        Partida con Bots IA (1 vs 3)
                      </div>
                      <div className="text-[11px] text-emerald-200/80 mt-0.5">
                        Juegas Sur con compañero Norte vs Este/Oeste
                      </div>
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                  <div>
                    <label
                      htmlFor="scenario-select"
                      className="block text-xs font-medium text-emerald-200/90 mb-1"
                    >
                      Escenario de Reparto
                    </label>
                    <select
                      id="scenario-select"
                      value={scenarioPreset}
                      onChange={(e) =>
                        setScenarioPreset(e.target.value as ScenarioPreset)
                      }
                      className="w-full px-2.5 py-2 rounded-lg bg-[#05180E] border border-[#1E563B] text-xs text-amber-100 focus:outline-none focus:border-amber-400"
                    >
                      <option value="standard">
                        Reparto Estándar (28 fichas)
                      </option>
                      <option value="capicua-drill">
                        Lab: Paso Corrido y Capicúa
                      </option>
                      <option value="cuadre-drill">
                        Lab: Cuadre con Compañero
                      </option>
                      <option value="tranca-drill">
                        Lab: Cierre Táctico (Tranca)
                      </option>
                      <option value="double-load">
                        Lab: Descarga de 4 Dobles
                      </option>
                    </select>
                  </div>

                  <div>
                    <label
                      htmlFor="rule-select"
                      className="block text-xs font-medium text-emerald-200/90 mb-1"
                    >
                      Regla de Salida
                    </label>
                    <select
                      id="rule-select"
                      value={startingRule}
                      onChange={(e) =>
                        setStartingRule(e.target.value as StartingRule)
                      }
                      className="w-full px-2.5 py-2 rounded-lg bg-[#05180E] border border-[#1E563B] text-xs text-amber-100 focus:outline-none focus:border-amber-400"
                    >
                      <option value="double-six">
                        Salida con Doble Seis [6|6]
                      </option>
                      <option value="free-start">
                        Salida Libre (Comienza Sur)
                      </option>
                    </select>
                  </div>

                  <div>
                    <label
                      htmlFor="target-select"
                      className="block text-xs font-medium text-emerald-200/90 mb-1"
                    >
                      Meta Tradicional
                    </label>
                    <select
                      id="target-select"
                      value={rules.targetScore}
                      onChange={(e) =>
                        setRules((prev) => ({
                          ...prev,
                          targetScore: Number(e.target.value) as 100 | 150 | 200,
                        }))
                      }
                      className="w-full px-2.5 py-2 rounded-lg bg-[#05180E] border border-[#1E563B] text-xs text-amber-100 focus:outline-none focus:border-amber-400"
                    >
                      <option value={100}>Partida a 100 Tantos</option>
                      <option value={150}>Partida a 150 Tantos</option>
                      <option value={200}>Partida a 200 Tantos</option>
                    </select>
                  </div>
                </div>

                {/* Traditional Rules Toggles (Capicúa, Paso Corrido, Pase, Chuchazo) */}
                <div className="pt-1 border-t border-emerald-500/20">
                  <div className="text-[11px] font-semibold text-amber-200 mb-1.5">
                    Reglas Tradicionales Activas (Toca para activar/desactivar):
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() =>
                        setRules((r) => ({ ...r, capicuaBonus: !r.capicuaBonus }))
                      }
                      className={`px-2.5 py-1 rounded-md text-[11px] font-semibold border transition-colors cursor-pointer ${
                        rules.capicuaBonus
                          ? 'bg-amber-500/20 border-amber-400 text-amber-200'
                          : 'bg-[#05180E] border-[#1A4B31] text-emerald-200/50'
                      }`}
                    >
                      {rules.capicuaBonus ? '✓ ' : ''}Capicúa (+25)
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        setRules((r) => ({
                          ...r,
                          pasoCorridoBonus: !r.pasoCorridoBonus,
                        }))
                      }
                      className={`px-2.5 py-1 rounded-md text-[11px] font-semibold border transition-colors cursor-pointer ${
                        rules.pasoCorridoBonus
                          ? 'bg-amber-500/20 border-amber-400 text-amber-200'
                          : 'bg-[#05180E] border-[#1A4B31] text-emerald-200/50'
                      }`}
                    >
                      {rules.pasoCorridoBonus ? '✓ ' : ''}Paso Corrido (+25)
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        setRules((r) => ({
                          ...r,
                          primerPaseBonus: !r.primerPaseBonus,
                        }))
                      }
                      className={`px-2.5 py-1 rounded-md text-[11px] font-semibold border transition-colors cursor-pointer ${
                        rules.primerPaseBonus
                          ? 'bg-amber-500/20 border-amber-400 text-amber-200'
                          : 'bg-[#05180E] border-[#1A4B31] text-emerald-200/50'
                      }`}
                    >
                      {rules.primerPaseBonus ? '✓ ' : ''}Pase Forzado (+10)
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        setRules((r) => ({
                          ...r,
                          chuchazoBonus: !r.chuchazoBonus,
                        }))
                      }
                      className={`px-2.5 py-1 rounded-md text-[11px] font-semibold border transition-colors cursor-pointer ${
                        rules.chuchazoBonus
                          ? 'bg-amber-500/20 border-amber-400 text-amber-200'
                          : 'bg-[#05180E] border-[#1A4B31] text-emerald-200/50'
                      }`}
                    >
                      {rules.chuchazoBonus ? '✓ ' : ''}Chuchazo [0|0] (+20)
                    </button>
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-3 pt-1">
                <button
                  type="button"
                  data-start="true"
                  onClick={() => startNewRound()}
                  className="px-7 py-3.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-stone-950 font-bold text-sm tracking-wide shadow-[0_4px_0_#B45309,0_10px_24px_rgba(0,0,0,0.45)] transition-transform active:translate-y-0.5 cursor-pointer whitespace-nowrap"
                >
                  Entrar a la Mesa de Dominó
                </button>
              </div>

              <PWAInstallButton />
            </div>

            {/* Right Interactive Centerpiece Showcase */}
            <div className="lg:col-span-6 flex flex-col items-center justify-center">
              <div
                onClick={() => {
                  soundEngine.playTileSelect();
                  setShowcaseFlip((n) => (n + 1) % 3);
                }}
                role="button"
                tabIndex={0}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') setShowcaseFlip((n) => (n + 1) % 3);
                }}
                aria-label="Vista previa interactiva de fichas de dominó"
                className="w-full max-w-lg rounded-3xl bg-[#0D4A2C] border-8 border-[#4A2B16] shadow-[0_25px_60px_rgba(0,0,0,0.75)] p-6 cursor-pointer transition-transform hover:scale-[1.01]"
              >
                <div className="flex flex-wrap items-center justify-between gap-1 text-xs text-amber-200 mb-4">
                  <span className="font-bold">
                    Mesa Clásica · 4 Atriles de Madera
                  </span>
                  <span className="font-mono-tabular text-emerald-200">
                    {showcaseFlip === 0
                      ? 'Salida [6|6] · Lectura de Palos'
                      : showcaseFlip === 1
                        ? 'Cuadre a 4-4 · Apoyo al Compañero'
                        : 'Cierre (Tranca) · Conteo de Pintas'}
                  </span>
                </div>

                <div className="py-6 px-3 rounded-2xl bg-[#08351F] border border-emerald-400/20 flex flex-col items-center gap-4 shadow-inner">
                  <div className="flex items-center gap-2">
                    <DominoTileView
                      tile={{
                        id: '4-6',
                        a: 4,
                        b: 6,
                        isDouble: false,
                        pips: 10,
                      }}
                      orientation="horizontal"
                      size="sm"
                      coloredPips={coloredPips}
                    />
                    <DominoTileView
                      tile={{
                        id: '6-6',
                        a: 6,
                        b: 6,
                        isDouble: true,
                        pips: 12,
                      }}
                      orientation="vertical"
                      size="sm"
                      isPlayable
                      isBestHint
                      coloredPips={coloredPips}
                    />
                    <DominoTileView
                      tile={{
                        id: '5-6',
                        a: 6,
                        b: 5,
                        isDouble: false,
                        pips: 11,
                      }}
                      firstPip={6}
                      secondPip={5}
                      orientation="horizontal"
                      size="sm"
                      coloredPips={coloredPips}
                    />
                  </div>

                  <div className="text-center space-y-1">
                    <p className="text-xs font-semibold text-amber-200">
                      Cada jugador en su lado de la mesa con sus 7 fichas a la vista
                    </p>
                    <p className="text-[11px] text-emerald-100/80">
                      Juega por cualquiera de las 4 manos, deshaz jugadas al
                      instante y consulta el contador de pintas cuando quieras.
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div className="text-center text-xs text-emerald-300/75 font-mono-tabular tracking-wide">
            Clic en Ficha Jugar · Z Deshacer · Y Rehacer · Espacio Pasar o
            Sugerencia · R Nueva Mano · Esc Pausa
          </div>
        </main>
      )}

      {/* ==================== COMPACT WOODEN TOP BAR HUD ==================== */}
      <div className="h-11 shrink-0 bg-gradient-to-b from-[#2A170B] to-[#1A0E06] border-b-2 border-[#4E2E18] px-2 sm:px-4 flex items-center justify-between gap-1.5 sm:gap-2 z-30 shadow-lg">
        {/* Left: Brand & Mode Switcher */}
        <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
          <span className="hidden sm:inline font-display font-bold text-sm md:text-base text-amber-200 whitespace-nowrap">
            Dominó Táctico
          </span>

          <div
            className="flex items-center gap-0.5 p-0.5 bg-[#120A05] rounded-lg border border-[#3E2412]"
            role="group"
            aria-label="Modo de juego"
          >
            <button
              type="button"
              onClick={() => {
                setMode('solo-4hands');
                startNewRound({ mode: 'solo-4hands' });
              }}
              className={`px-2 py-1 text-[11px] sm:text-xs font-semibold rounded-md transition-colors whitespace-nowrap cursor-pointer ${
                currentState.mode === 'solo-4hands'
                  ? 'bg-amber-500 text-stone-950'
                  : 'text-amber-100/70 hover:text-amber-100'
              }`}
            >
              <span className="hidden sm:inline">Solo </span>4 Manos
            </button>
            <button
              type="button"
              onClick={() => {
                setMode('bots');
                startNewRound({ mode: 'bots' });
              }}
              className={`px-2 py-1 text-[11px] sm:text-xs font-semibold rounded-md transition-colors whitespace-nowrap cursor-pointer ${
                currentState.mode === 'bots'
                  ? 'bg-amber-500 text-stone-950'
                  : 'text-amber-100/70 hover:text-amber-100'
              }`}
            >
              <span className="hidden sm:inline">Contra </span>Bots
            </button>
          </div>

          <select
            aria-label="Cambiar escenario de entrenamiento"
            value={scenarioPreset}
            onChange={(e) => {
              const preset = e.target.value as ScenarioPreset;
              setScenarioPreset(preset);
              startNewRound({ scenarioPreset: preset });
            }}
            className="hidden xl:block px-2 py-1 rounded-lg bg-[#120A05] border border-[#3E2412] text-xs text-amber-100 focus:outline-none focus:border-amber-400 whitespace-nowrap shrink-0"
          >
            <option value="standard">Mesa #{currentState.seed}</option>
            <option value="capicua-drill">Lab: Capicúa / Paso</option>
            <option value="cuadre-drill">Lab: Cuadre</option>
            <option value="tranca-drill">Lab: Tranca</option>
            <option value="double-load">Lab: 4 Dobles</option>
          </select>
        </div>

        {/* Center: Scoreboard Pill */}
        <div className="hidden lg:flex items-center gap-3.5 px-3.5 py-0.5 rounded-full bg-[#120A05] border border-[#422714] whitespace-nowrap shrink-0">
          <div className="flex items-baseline gap-1">
            <span className="text-[10px] font-mono-tabular uppercase text-amber-300/80">
              NS
            </span>
            <span
              data-testid="score-ns"
              className="font-mono-tabular text-sm font-bold text-amber-300"
            >
              {sessionScore.NS}/{currentState.rules.targetScore}
            </span>
          </div>

          <span className="text-amber-700" aria-hidden="true">
            ·
          </span>

          <div className="flex items-baseline gap-1">
            <span className="text-[10px] font-mono-tabular uppercase text-sky-300/80">
              EO
            </span>
            <span
              data-testid="score-ew"
              className="font-mono-tabular text-sm font-bold text-sky-300"
            >
              {sessionScore.EW}/{currentState.rules.targetScore}
            </span>
          </div>

          <span className="text-amber-700" aria-hidden="true">
            ·
          </span>

          <div className="flex items-baseline gap-1">
            <span className="text-[10px] font-mono-tabular uppercase text-emerald-300/80">
              TURNO
            </span>
            <span
              data-testid="active-turn-seat"
              className="font-mono-tabular text-xs font-bold text-emerald-300"
            >
              {SEAT_META[currentState.currentTurn].shortName}
            </span>
          </div>
        </div>

        {/* Right: Training Actions & Utility Buttons */}
        <div className="flex items-center gap-1 sm:gap-1.5 shrink-0">
          <button
            type="button"
            disabled={timelineIdx <= 0}
            onClick={handleUndo}
            className="px-2 py-1 rounded-lg bg-[#28160B] hover:bg-[#3A2111] disabled:opacity-40 text-[11px] sm:text-xs font-semibold text-amber-100 border border-[#52311A] transition-colors cursor-pointer whitespace-nowrap"
          >
            ↶ <span className="hidden md:inline">Deshacer</span>
          </button>

          <button
            type="button"
            disabled={timelineIdx >= timeline.length - 1}
            onClick={handleRedo}
            className="px-2 py-1 rounded-lg bg-[#28160B] hover:bg-[#3A2111] disabled:opacity-40 text-[11px] sm:text-xs font-semibold text-amber-100 border border-[#52311A] transition-colors cursor-pointer whitespace-nowrap"
          >
            ↷ <span className="hidden md:inline">Rehacer</span>
          </button>

          {currentState.mode === 'solo-4hands' ? (
            <button
              type="button"
              onClick={() => {
                setSwapMode((prev) => !prev);
                setSwapPick(null);
              }}
              className={`px-2 py-1 rounded-lg text-[11px] sm:text-xs font-semibold border transition-colors cursor-pointer whitespace-nowrap ${
                swapMode
                  ? 'bg-amber-400 text-stone-950 border-amber-300'
                  : 'bg-[#28160B] hover:bg-[#3A2111] text-amber-100 border-[#52311A]'
              }`}
            >
              ⇄ <span className="hidden md:inline">{swapMode ? 'Editando' : 'Intercambiar'}</span>
            </button>
          ) : (
            <button
              type="button"
              onClick={() => setRevealBotHands((prev) => !prev)}
              className={`px-2 py-1 rounded-lg text-[11px] sm:text-xs font-semibold border transition-colors cursor-pointer whitespace-nowrap ${
                revealBotHands
                  ? 'bg-amber-400 text-stone-950 border-amber-300'
                  : 'bg-[#28160B] hover:bg-[#3A2111] text-amber-100 border-[#52311A]'
              }`}
            >
              {revealBotHands ? 'Ocultar' : 'Ver 4 Manos'}
            </button>
          )}

          <button
            type="button"
            onClick={() =>
              setTileScaleMode((prev) =>
                prev === 'auto'
                  ? 'compact'
                  : prev === 'compact'
                    ? 'mini'
                    : 'auto'
              )
            }
            title={`Escala de fichas según pantalla (${screenRes.width}×${screenRes.height}px)`}
            className="px-2 py-1 rounded-lg bg-[#28160B] hover:bg-[#3A2111] text-[10px] sm:text-xs font-mono-tabular font-semibold text-emerald-300 border border-[#52311A] transition-colors cursor-pointer whitespace-nowrap"
          >
            🔍{' '}
            {tileScaleMode === 'auto'
              ? 'Auto'
              : tileScaleMode === 'compact'
                ? 'Compacta'
                : 'Mini'}
          </button>

          <button
            type="button"
            onClick={() => setDrawerOpen((prev) => !prev)}
            className={`px-2 py-1 rounded-lg text-[11px] sm:text-xs font-bold border transition-colors cursor-pointer whitespace-nowrap ${
              drawerOpen
                ? 'bg-amber-400 text-stone-950 border-amber-300'
                : 'bg-[#382010] hover:bg-[#4A2B16] text-amber-200 border-amber-500/50'
            }`}
          >
            💡 <span className="hidden sm:inline">Análisis</span> ({tacticalHints.length})
          </button>

          <button
            type="button"
            tabIndex={-1}
            onClick={toggleMute}
            aria-label={muted ? 'Activar sonido [M]' : 'Silenciar sonido [M]'}
            title={muted ? 'Activar sonido [M]' : 'Silenciar sonido [M]'}
            className="w-7 h-7 rounded-lg bg-[#24140A] hover:bg-[#382010] border border-[#4E2E18] flex items-center justify-center text-amber-200 cursor-pointer"
          >
            <svg viewBox="0 0 24 24" className="w-3.5 h-3.5 fill-current">
              {muted ? (
                <path d="M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z" />
              ) : (
                <path d="M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z" />
              )}
            </svg>
          </button>

          <button
            type="button"
            tabIndex={-1}
            onClick={(e) => {
              e.currentTarget.blur();
              const nextSeed = seedCounter + 1;
              setSeedCounter(nextSeed);
              startNewRound({ seed: nextSeed });
            }}
            aria-label="Repartir nueva mano [R]"
            title="Repartir nueva mano [R]"
            className="w-7 h-7 rounded-lg bg-[#24140A] hover:bg-[#382010] border border-[#4E2E18] flex items-center justify-center text-amber-200 cursor-pointer"
          >
            <svg viewBox="0 0 24 24" className="w-3.5 h-3.5 fill-current">
              <path d="M17.65 6.35A7.958 7.958 0 0012 4c-7.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08A5.99 5.99 0 0112 18c-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z" />
            </svg>
          </button>

          <button
            type="button"
            tabIndex={-1}
            onClick={(e) => {
              e.currentTarget.blur();
              setShellState((prev) =>
                prev === 'paused' ? 'playing' : 'paused'
              );
            }}
            aria-label="Pausar mesa [P]"
            title="Pausar mesa [P]"
            className="w-7 h-7 rounded-lg bg-[#24140A] hover:bg-[#382010] border border-[#4E2E18] flex items-center justify-center text-amber-200 cursor-pointer"
          >
            <svg viewBox="0 0 24 24" className="w-3.5 h-3.5 fill-current">
              <path d="M6 19h4V5H6v14zm8-14v14h4V5h-4z" />
            </svg>
          </button>
        </div>
      </div>

      {/* ==================== FULL-SCREEN 4-SIDE DOMINO TABLE ==================== */}
      <main
        aria-label="Mesa de Dominó a 4 Manos"
        className="flex-1 w-full h-full p-1 sm:p-2 flex items-center justify-center min-h-0 overflow-hidden"
      >
        {/* Outer Carved Mahogany Domino Table Rim */}
        <div className="relative w-full h-full max-w-[1420px] rounded-[22px] sm:rounded-[34px] p-1.5 sm:p-2.5 bg-gradient-to-b from-[#543018] via-[#3B200E] to-[#261307] border-2 sm:border-4 border-[#6B3E20] shadow-[0_24px_60px_rgba(0,0,0,0.85),inset_0_2px_6px_rgba(255,255,255,0.15)] flex flex-col justify-between overflow-hidden">
          {/* Corner Brass Rivets on Wooden Frame */}
          <span className="pointer-events-none absolute top-2 left-2 w-2 h-2 rounded-full bg-gradient-to-br from-amber-200 to-amber-700 shadow" />
          <span className="pointer-events-none absolute top-2 right-2 w-2 h-2 rounded-full bg-gradient-to-br from-amber-200 to-amber-700 shadow" />
          <span className="pointer-events-none absolute bottom-2 left-2 w-2 h-2 rounded-full bg-gradient-to-br from-amber-200 to-amber-700 shadow" />
          <span className="pointer-events-none absolute bottom-2 right-2 w-2 h-2 rounded-full bg-gradient-to-br from-amber-200 to-amber-700 shadow" />

          {/* Inner Lush Casino / Club Green Felt Cloth Surface */}
          <div className="relative flex-1 w-full h-full rounded-[18px] sm:rounded-[26px] bg-[radial-gradient(ellipse_at_center,#146B42_0%,#0B472B_62%,#062918_100%)] border border-amber-500/35 shadow-[inset_0_10px_40px_rgba(0,0,0,0.75)] flex flex-col justify-between px-1.5 sm:px-3 py-1 sm:py-2 gap-1 sm:gap-1.5 overflow-hidden">
            {/* Swap Mode Banner if active */}
            {swapMode && (
              <div className="animate-callout-pop absolute top-14 left-1/2 z-40 px-3 py-1 rounded-full bg-[#1C1008]/95 border border-amber-400 text-amber-200 text-[11px] flex items-center gap-2 shadow-xl whitespace-nowrap">
                <span>
                  {swapPick
                    ? `[${swapPick.tileId}] (${SEAT_META[swapPick.seat].shortName}) → toca otra mano`
                    : 'Modo Intercambio: toca 2 fichas de distintas manos'}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setSwapMode(false);
                    setSwapPick(null);
                  }}
                  className="px-2 py-0.5 rounded-full bg-amber-400 text-stone-950 font-bold text-[10px] cursor-pointer"
                >
                  Listo
                </button>
              </div>
            )}

            {/* TOP PLAYER SEAT: NORTE (Compañero 3) */}
            <div className="shrink-0 flex justify-center z-20">
              {renderTablePlayerSeat('north', 'top')}
            </div>

            {/* MIDDLE TABLE AREA: OESTE (Left Rail) + CENTRAL DOMINO SNAKE + ESTE (Right Rail) */}
            <div className="flex-1 flex items-stretch justify-between gap-1 sm:gap-2 min-h-0 w-full overflow-hidden">
              {/* LEFT PLAYER SEAT: OESTE (Jugador 4) */}
              <div className="shrink-0 flex items-center z-20">
                {renderTablePlayerSeat('west', 'left')}
              </div>

              {/* CENTRAL FELT PLAYFIELD (Strictly separated from the 4 perimeter hands) */}
              <div className="flex-1 min-w-0 min-h-0 flex items-center justify-center relative z-10 overflow-hidden">
                {/* Live Animated Traditional Bonus / Pass Callout Banner at bottom of central arena */}
                {!swapMode && currentState.lastCallout && (
                  <div
                    key={currentState.lastCallout.id}
                    className={`animate-callout-pop pointer-events-none absolute bottom-1.5 left-1/2 z-30 px-2.5 py-0.5 rounded-full border shadow-lg flex items-center gap-1.5 whitespace-nowrap ${
                      currentState.lastCallout.tone === 'gold'
                        ? 'bg-gradient-to-r from-[#3D220A]/95 to-[#241305]/95 border-amber-400 text-amber-200'
                        : currentState.lastCallout.tone === 'emerald'
                          ? 'bg-[#072B19]/95 border-emerald-400 text-emerald-200'
                          : 'bg-[#0B1E33]/95 border-sky-400 text-sky-200'
                    }`}
                  >
                    <span className="font-display font-bold text-[10px] sm:text-xs tracking-wide">
                      {currentState.lastCallout.title}
                    </span>
                    <span className="hidden md:inline text-[10px] opacity-85">
                      · {currentState.lastCallout.subtitle}
                    </span>
                  </div>
                )}

                <BoardSnake
                  board={currentState.board}
                  leftEnd={currentState.leftEnd}
                  rightEnd={currentState.rightEnd}
                  selectedTile={selectedTileObj}
                  selectedTileValidSides={selectedTileValidSides}
                  coloredPips={coloredPips}
                  tileScaleMultiplier={tileScaleMultiplier}
                  onPlayOnSide={(sideChoice) => {
                    if (selectedTileObj) {
                      handlePlayTile(selectedTileObj.id, sideChoice);
                    }
                  }}
                />
              </div>

              {/* RIGHT PLAYER SEAT: ESTE (Jugador 2) */}
              <div className="shrink-0 flex items-center z-20">
                {renderTablePlayerSeat('east', 'right')}
              </div>
            </div>

            {/* BOTTOM PLAYER SEAT: SUR (Jugador 1) */}
            <div className="shrink-0 flex justify-center z-20">
              {renderTablePlayerSeat('south', 'bottom')}
            </div>
          </div>
        </div>

        {/* Floating Tactical Drawer Overlay (when opened via "💡 Análisis y Pintas") */}
        {drawerOpen && (
          <TacticalDrawer
            state={currentState}
            hints={tacticalHints}
            suitStats={suitStats}
            activeTab={drawerTab}
            onTabChange={setDrawerTab}
            onExecuteHint={(tileId, sideChoice) =>
              handlePlayTile(tileId, sideChoice)
            }
            onJumpToHistoryStep={handleJumpToStep}
            onClose={() => setDrawerOpen(false)}
          />
        )}
      </main>

      {/* ==================== PAUSE MODAL ('paused') ==================== */}
      {shellState === 'paused' && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="pause-modal-title"
          className="fixed inset-0 z-50 bg-black/75 flex items-center justify-center p-4"
        >
          <div className="animate-modal-pop w-full max-w-md rounded-2xl bg-[#1F1209] border-2 border-[#5C3820] shadow-2xl p-6 space-y-4 max-h-[92vh] overflow-y-auto">
            <div className="space-y-1">
              <h2
                id="pause-modal-title"
                className="font-display text-2xl font-bold text-amber-100"
              >
                Mesa en Pausa
              </h2>
              <p className="text-xs text-amber-200/75">
                {currentState.scenarioName} · Meta {currentState.rules.targetScore} pts
              </p>
            </div>

            <div className="grid grid-cols-3 gap-2.5 text-center">
              <div className="p-2.5 rounded-xl bg-[#140B06] border border-[#3E2412]">
                <div className="text-[10px] font-mono-tabular text-amber-400">
                  SUR/NORTE
                </div>
                <div className="font-mono-tabular text-lg font-bold text-amber-200 mt-0.5">
                  {sessionScore.NS}/{currentState.rules.targetScore}
                </div>
              </div>
              <div className="p-2.5 rounded-xl bg-[#140B06] border border-[#3E2412]">
                <div className="text-[10px] font-mono-tabular text-sky-400">
                  ESTE/OESTE
                </div>
                <div className="font-mono-tabular text-lg font-bold text-sky-200 mt-0.5">
                  {sessionScore.EW}/{currentState.rules.targetScore}
                </div>
              </div>
              <div className="p-2.5 rounded-xl bg-[#140B06] border border-[#3E2412]">
                <div className="text-[10px] font-mono-tabular text-emerald-400">
                  EN MESA
                </div>
                <div className="font-mono-tabular text-lg font-bold text-emerald-200 mt-0.5">
                  {currentState.board.length}/28
                </div>
              </div>
            </div>

            <div className="p-3 rounded-xl bg-[#140B06] border border-[#3E2412] space-y-2 text-xs">
              <div className="flex items-center justify-between">
                <span className="text-amber-200/90 font-semibold">
                  Resolución Celular Detectada
                </span>
                <span className="font-mono-tabular text-emerald-300 font-bold">
                  {screenRes.width}×{screenRes.height}px ({screenRes.dpr}x)
                </span>
              </div>
              <div className="flex items-center justify-between gap-1.5 pt-1">
                <span className="text-amber-100/80">Tamaño de Fichas:</span>
                <div className="flex items-center gap-1">
                  {(['auto', 'compact', 'mini'] as const).map((scaleOpt) => (
                    <button
                      key={scaleOpt}
                      type="button"
                      onClick={() => setTileScaleMode(scaleOpt)}
                      className={`px-2.5 py-1 rounded font-bold cursor-pointer ${
                        tileScaleMode === scaleOpt
                          ? 'bg-amber-400 text-stone-950'
                          : 'bg-[#28160B] text-amber-200 border border-[#52311A]'
                      }`}
                    >
                      {scaleOpt === 'auto'
                        ? 'Auto'
                        : scaleOpt === 'compact'
                          ? 'Compacta'
                          : 'Mini'}
                    </button>
                  ))}
                </div>
              </div>
            </div>

            <div className="flex items-center justify-between p-3 rounded-xl bg-[#140B06] border border-[#3E2412] text-xs">
              <span>Pintas coloreadas por número</span>
              <button
                type="button"
                onClick={() => setColoredPips((prev) => !prev)}
                className="px-3 py-1 rounded bg-amber-500 text-stone-950 font-bold cursor-pointer"
              >
                {coloredPips ? 'Activado' : 'Clásico Negro'}
              </button>
            </div>

            <div className="pt-0.5">
              <PWAInstallButton />
            </div>

            <div className="flex flex-col gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShellState('playing')}
                className="w-full py-2.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-stone-950 font-bold text-xs cursor-pointer"
              >
                Continuar Partida
              </button>
              <button
                type="button"
                onClick={() => startNewRound()}
                className="w-full py-2.5 rounded-xl bg-[#341E10] hover:bg-[#472A17] text-amber-100 font-semibold text-xs border border-[#5C3820] cursor-pointer"
              >
                Reiniciar Esta Misma Mano
              </button>
              <button
                type="button"
                onClick={() => setShellState('title')}
                className="w-full py-2.5 rounded-xl bg-[#140B06] hover:bg-[#24140B] text-amber-200/80 font-medium text-xs border border-[#3E2412] cursor-pointer"
              >
                Volver al Menú Principal
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ==================== GAME OVER / ROUND SUMMARY MODAL ('gameover') ==================== */}
      {shellState === 'gameover' && currentState.outcome && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="gameover-modal-title"
          className="fixed inset-0 z-50 bg-black/75 flex items-center justify-center p-4"
        >
          <div className="animate-modal-pop w-full max-w-lg rounded-2xl bg-[#1F1209] border-2 border-amber-400 shadow-2xl p-6 space-y-4 max-h-[92vh] overflow-y-auto">
            <div className="space-y-1.5">
              <div className="text-xs font-mono-tabular uppercase tracking-wider text-amber-400">
                {currentState.outcome.isCapicua
                  ? '¡DOMINÓ EN CAPICÚA (+25 TANTOS)!'
                  : currentState.outcome.isChuchazo
                    ? '¡DOMINÓ CON CHUCHAZO [0|0] (+20 TANTOS)!'
                    : currentState.outcome.reason === 'domino'
                      ? '¡Dominó · Mano Cerrada Limpia!'
                      : '¡Juego Trancado · Conteo de Pintas!'}
              </div>
              <h2
                id="gameover-modal-title"
                className="font-display text-2xl font-bold text-amber-100"
              >
                {currentState.outcome.summaryText}
              </h2>
            </div>

            <div className="grid grid-cols-3 gap-2.5 text-center">
              <div className="p-3 rounded-xl bg-[#140B06] border border-[#3E2412]">
                <div className="text-[10px] font-mono-tabular text-amber-400">
                  TOTAL MANO
                </div>
                <div className="font-mono-tabular text-xl font-bold text-amber-300 mt-0.5">
                  +{currentState.outcome.pointsAwarded}
                </div>
                {currentState.outcome.bonusPoints > 0 && (
                  <div className="text-[10px] text-emerald-300 font-mono-tabular">
                    ({currentState.outcome.basePoints}p + {currentState.outcome.bonusPoints} bono)
                  </div>
                )}
              </div>
              <div className="p-3 rounded-xl bg-[#140B06] border border-[#3E2412]">
                <div className="text-[10px] font-mono-tabular text-amber-400">
                  PINTAS SUR/NORTE
                </div>
                <div className="font-mono-tabular text-xl font-bold text-amber-100 mt-0.5">
                  {currentState.outcome.teamPips.NS}
                </div>
              </div>
              <div className="p-3 rounded-xl bg-[#140B06] border border-[#3E2412]">
                <div className="text-[10px] font-mono-tabular text-amber-400">
                  PINTAS ESTE/OESTE
                </div>
                <div className="font-mono-tabular text-xl font-bold text-amber-100 mt-0.5">
                  {currentState.outcome.teamPips.EW}
                </div>
              </div>
            </div>

            {currentState.bonuses.length > 0 && (
              <div className="p-3 rounded-xl bg-[#14291D] border border-emerald-500/40 space-y-1">
                <div className="text-xs font-bold text-emerald-300">
                  Bonos Tradicionales Logrados en la Mano:
                </div>
                {currentState.bonuses.map((b) => (
                  <div
                    key={b.id}
                    className="flex items-center justify-between text-xs text-amber-100"
                  >
                    <span>{b.detail}</span>
                    <span className="font-mono-tabular font-bold text-amber-300">
                      +{b.points} pts ({b.team})
                    </span>
                  </div>
                ))}
              </div>
            )}

            <div className="p-3 rounded-xl bg-[#140B06] border border-[#3E2412] space-y-1.5">
              <div className="text-xs font-semibold text-amber-200 mb-1">
                Pintas restantes en cada atril:
              </div>
              <div className="grid grid-cols-4 gap-2 text-center text-xs font-mono-tabular">
                {SEAT_ORDER.map((s) => (
                  <div
                    key={s}
                    className="p-2 rounded bg-[#24140B] border border-[#3E2412]"
                  >
                    <div className="text-amber-300/80">
                      {SEAT_META[s].shortName}
                    </div>
                    <div className="text-sm font-bold text-amber-100">
                      {currentState.outcome?.pipsBySeat[s]} pts
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="flex flex-col sm:flex-row gap-2.5 pt-1">
              <button
                type="button"
                data-start="true"
                onClick={() => {
                  const nextSeed = seedCounter + 1;
                  setSeedCounter(nextSeed);
                  startNewRound({ seed: nextSeed });
                }}
                className="flex-1 py-3 px-4 rounded-xl bg-amber-400 hover:bg-amber-300 text-stone-950 font-bold text-xs cursor-pointer whitespace-nowrap"
              >
                Repartir Nueva Mano
              </button>

              <button
                type="button"
                onClick={handleUndo}
                className="flex-1 py-3 px-4 rounded-xl bg-[#341E10] hover:bg-[#472A17] text-amber-100 font-semibold text-xs border border-[#5C3820] cursor-pointer whitespace-nowrap"
              >
                ↶ Deshacer Última Jugada (Analizar)
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
