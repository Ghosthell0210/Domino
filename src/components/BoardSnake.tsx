import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  DominoTile,
  Pip,
  PlacedTile,
  PlaySide,
} from '../game/dominoRules';
import {
  BOARD_TILE_GAP,
  computeBoardLayout,
} from '../game/boardLayout';
import { DominoTileView } from './DominoTileView';

interface BoardSnakeProps {
  board: PlacedTile[];
  leftEnd: Pip | null;
  rightEnd: Pip | null;
  selectedTile: DominoTile | null;
  selectedTileValidSides: PlaySide[];
  coloredPips: boolean;
  tileScaleMultiplier?: number;
  onPlayOnSide: (side: PlaySide) => void;
}

export const BoardSnake: React.FC<BoardSnakeProps> = ({
  board,
  leftEnd,
  rightEnd,
  selectedTile,
  selectedTileValidSides,
  coloredPips,
  tileScaleMultiplier = 1,
  onPlayOnSide,
}) => {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const [bounds, setBounds] = useState<{ width: number; height: number }>({
    width: 320,
    height: 420,
  });

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const update = () => {
      const rect = el.getBoundingClientRect();
      if (rect.width > 20 && rect.height > 20) {
        setBounds({
          width: Math.round(rect.width),
          height: Math.round(rect.height),
        });
      }
    };
    update();
    const ro = new ResizeObserver(update);
    ro.observe(el);
    window.addEventListener('resize', update);
    return () => {
      ro.disconnect();
      window.removeEventListener('resize', update);
    };
  }, []);

  const isPortraitFlow = bounds.height > bounds.width * 1.05;

  // Dynamic base tile size relative to the actual central table arena dimensions
  const minArenaDim = Math.min(bounds.width, bounds.height);
  const rawBaseShort = Math.round(
    Math.max(18, Math.min(26, minArenaDim * 0.072)) * tileScaleMultiplier
  );
  const tileShort = Math.max(16, Math.min(30, rawBaseShort));

  const canDropLeft =
    selectedTile !== null && selectedTileValidSides.includes('left');
  const canDropRight =
    selectedTile !== null && selectedTileValidSides.includes('right');
  const canDropInitial =
    selectedTile !== null && selectedTileValidSides.includes('initial');

  const layout = useMemo(
    () =>
      computeBoardLayout(board, {
        isPortraitFlow,
        tileShort,
        gap: BOARD_TILE_GAP,
      }),
    [board, isPortraitFlow, tileShort]
  );

  // Strict inner arena bounds so the chain never touches the arena border or any player rack
  const availW = Math.max(100, bounds.width - 20);
  const availH = Math.max(100, bounds.height - 44);
  const scale = layout
    ? Math.min(1, Math.min(availW / layout.totalW, availH / layout.totalH))
    : 1;

  return (
    <div
      ref={containerRef}
      className="relative w-full h-full rounded-xl sm:rounded-2xl bg-[radial-gradient(ellipse_at_center,#12633C_0%,#0A4328_72%,#062A18_100%)] border border-emerald-300/12 shadow-[inset_0_3px_16px_rgba(0,0,0,0.45)] flex flex-col items-center justify-center overflow-hidden select-none"
    >
      {board.length === 0 ? (
        <div className="flex flex-col items-center justify-center p-2 text-center">
          {canDropInitial && selectedTile ? (
            <button
              type="button"
              onClick={() => onPlayOnSide('initial')}
              className="px-4 py-2.5 rounded-xl border-2 border-dashed border-amber-300 bg-[#073620]/90 hover:bg-[#0B4A2C] text-amber-100 shadow-xl transition-transform hover:scale-105 cursor-pointer flex flex-col items-center gap-0.5"
            >
              <span className="text-[9px] font-mono-tabular uppercase tracking-widest text-amber-300">
                Salida Lista
              </span>
              <span className="text-xs font-bold">
                Colocar [{selectedTile.a}|{selectedTile.b}] en mesa
              </span>
            </button>
          ) : (
            <div className="pointer-events-none flex flex-col items-center gap-1 opacity-80">
              <div className="w-9 h-14 rounded-lg border border-dashed border-emerald-300/40 flex items-center justify-center bg-[#062E1B]/40">
                <span className="font-mono-tabular text-[10px] font-bold text-emerald-200/70">
                  6|6
                </span>
              </div>
              <span className="text-[10px] sm:text-[11px] font-medium text-emerald-100/80 max-w-[180px] leading-tight">
                Toca una ficha con borde verde del jugador en turno
              </span>
            </div>
          )}
        </div>
      ) : (
        <>
          {/* Top Open-Ends Readout Pill inside isolated board arena */}
          <div className="absolute top-1 left-1/2 -translate-x-1/2 z-20 flex items-center gap-1.5 px-2 py-0.5 rounded-full bg-[#041D11]/90 border border-emerald-400/30 text-[9px] sm:text-[10px] shadow whitespace-nowrap">
            <div className="flex items-center gap-1">
              <span className="text-emerald-300/80">Puntas:</span>
              <span
                data-testid="board-left-end"
                className="font-mono-tabular font-bold text-amber-300"
              >
                {leftEnd}
              </span>
              {canDropLeft && selectedTile && (
                <button
                  type="button"
                  onClick={() => onPlayOnSide('left')}
                  className="px-1.5 py-0.2 rounded-full bg-amber-400 hover:bg-amber-300 text-stone-950 font-bold text-[9px] transition-colors cursor-pointer"
                >
                  ←Jugar en {leftEnd}
                </button>
              )}
            </div>

            <span className="text-emerald-500" aria-hidden="true">
              /
            </span>

            <div className="flex items-center gap-1">
              <span
                data-testid="board-right-end"
                className="font-mono-tabular font-bold text-emerald-300"
              >
                {rightEnd}
              </span>
              {canDropRight && selectedTile && (
                <button
                  type="button"
                  onClick={() => onPlayOnSide('right')}
                  className="px-1.5 py-0.2 rounded-full bg-emerald-400 hover:bg-emerald-300 text-stone-950 font-bold text-[9px] transition-colors cursor-pointer"
                >
                  Jugar en {rightEnd}→
                </button>
              )}
            </div>

            <span className="text-emerald-600" aria-hidden="true">
              ·
            </span>

            <span className="font-mono-tabular text-emerald-200/80">
              {board.length}/28
            </span>
          </div>

          {/* Centered & Auto-Scaled 2D Domino Snake Stage */}
          {layout && (
            <div
              data-testid="board-chain"
              className="relative mt-3.5 transition-transform duration-300 ease-out"
              style={{
                width: `${layout.totalW}px`,
                height: `${layout.totalH}px`,
                transform: `scale(${scale})`,
                transformOrigin: 'center center',
              }}
            >
              {layout.nodes.map((node) => {
                const leftPx =
                  layout.totalW / 2 + (node.x - layout.midX) - node.w / 2;
                const topPx =
                  layout.totalH / 2 + (node.y - layout.midY) - node.h / 2;

                const isInteractiveLeftEnd = node.isLeftEnd && canDropLeft;
                const isInteractiveRightEnd = node.isRightEnd && canDropRight;
                const handleEndClick = isInteractiveLeftEnd
                  ? () => onPlayOnSide('left')
                  : isInteractiveRightEnd
                    ? () => onPlayOnSide('right')
                    : undefined;

                return (
                  <div
                    key={`${node.placed.tile.id}-${node.placed.moveIndex}`}
                    data-testid={`board-tile-${node.placed.moveIndex}`}
                    data-branch={node.branch}
                    data-step={node.branchStepIndex}
                    className="absolute"
                    style={{
                      left: `${leftPx}px`,
                      top: `${topPx}px`,
                      width: `${node.w}px`,
                      height: `${node.h}px`,
                    }}
                  >
                    <DominoTileView
                      tile={node.placed.tile}
                      firstPip={node.firstPip}
                      secondPip={node.secondPip}
                      orientation={node.orientation}
                      customShortPx={tileShort}
                      coloredPips={coloredPips}
                      isLatestPlayed={node.isLatest}
                      onClick={handleEndClick}
                      highlightFirst={
                        (node.placed.tile.isDouble &&
                          (node.isLeftEnd || node.isRightEnd)) ||
                        (node.isLeftEnd &&
                          (node.dir === 'W' ||
                            node.dir === 'N' ||
                            node.branch === 'center')) ||
                        (node.isRightEnd &&
                          (node.dir === 'W' || node.dir === 'N'))
                      }
                      highlightSecond={
                        (node.placed.tile.isDouble &&
                          (node.isLeftEnd || node.isRightEnd)) ||
                        (node.isRightEnd &&
                          (node.dir === 'E' ||
                            node.dir === 'S' ||
                            node.branch === 'center')) ||
                        (node.isLeftEnd &&
                          (node.dir === 'E' || node.dir === 'S'))
                      }
                    />

                    {/* Subtle chronological play-order micro-badge (1..N) */}
                    <span
                      aria-hidden="true"
                      className={`pointer-events-none absolute -top-1 -left-1 z-20 px-[2px] rounded-[2px] font-mono-tabular text-[6.5px] leading-[8px] font-bold shadow-xs ${
                        node.branch === 'center'
                          ? 'bg-amber-400 text-stone-950 ring-1 ring-stone-900/50'
                          : node.isLatest
                            ? 'bg-emerald-400 text-stone-950 ring-1 ring-stone-900/50'
                            : 'bg-stone-950/80 text-stone-200/90 border border-white/15'
                      }`}
                    >
                      {node.playOrder}
                    </span>
                  </div>
                );
              })}
            </div>
          )}
        </>
      )}
    </div>
  );
};
