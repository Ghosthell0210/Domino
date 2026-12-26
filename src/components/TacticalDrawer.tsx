import React from 'react';
import {
  GameRoundState,
  PlaySide,
  SEAT_META,
  SuitStat,
  TacticalHint,
} from '../game/dominoRules';

interface TacticalDrawerProps {
  state: GameRoundState;
  hints: TacticalHint[];
  suitStats: SuitStat[];
  activeTab: 'coach' | 'counts' | 'history';
  onTabChange: (tab: 'coach' | 'counts' | 'history') => void;
  onExecuteHint: (tileId: string, side: PlaySide) => void;
  onJumpToHistoryStep: (stepCount: number) => void;
  onClose: () => void;
}

export const TacticalDrawer: React.FC<TacticalDrawerProps> = ({
  state,
  hints,
  suitStats,
  activeTab,
  onTabChange,
  onExecuteHint,
  onJumpToHistoryStep,
  onClose,
}) => {
  const currentSeatMeta = SEAT_META[state.currentTurn];

  return (
    <aside
      aria-label="Laboratorio Táctico"
      className="animate-drawer-in fixed top-14 right-4 bottom-4 w-84 max-w-[calc(100vw-2rem)] z-40 rounded-2xl bg-[#160D08]/95 border-2 border-[#5C3820] shadow-[0_20px_50px_rgba(0,0,0,0.85)] flex flex-col select-none overflow-hidden"
    >
      {/* Header & Segmented Control Tabs */}
      <div className="p-3.5 bg-[#24150D] border-b border-[#4A2C18]">
        <div className="flex items-center justify-between mb-2.5">
          <div>
            <h2 className="font-display text-sm font-bold text-amber-200 tracking-tight">
              Laboratorio de Estrategia
            </h2>
            <span className="text-[11px] font-mono-tabular text-amber-100/70">
              Turno analizado: {currentSeatMeta.shortName}
            </span>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar panel táctico"
            className="w-7 h-7 rounded-lg bg-[#382113] hover:bg-[#4D2E1B] text-amber-200 flex items-center justify-center text-xs font-bold cursor-pointer"
          >
            ✕
          </button>
        </div>

        <div
          className="grid grid-cols-3 gap-1 p-1 bg-[#120A06] rounded-lg border border-[#3D2414]"
          role="tablist"
        >
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'coach'}
            onClick={() => onTabChange('coach')}
            className={`px-2 py-1.5 text-xs font-semibold rounded-md transition-colors whitespace-nowrap cursor-pointer ${
              activeTab === 'coach'
                ? 'bg-amber-500 text-stone-950 shadow-xs'
                : 'text-amber-100/70 hover:text-amber-100'
            }`}
          >
            Jugadas ({hints.length})
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'counts'}
            onClick={() => onTabChange('counts')}
            className={`px-2 py-1.5 text-xs font-semibold rounded-md transition-colors whitespace-nowrap cursor-pointer ${
              activeTab === 'counts'
                ? 'bg-amber-500 text-stone-950 shadow-xs'
                : 'text-amber-100/70 hover:text-amber-100'
            }`}
          >
            Pintas 0–6
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'history'}
            onClick={() => onTabChange('history')}
            className={`px-2 py-1.5 text-xs font-semibold rounded-md transition-colors whitespace-nowrap cursor-pointer ${
              activeTab === 'history'
                ? 'bg-amber-500 text-stone-950 shadow-xs'
                : 'text-amber-100/70 hover:text-amber-100'
            }`}
          >
            Historial ({state.history.length})
          </button>
        </div>
      </div>

      {/* Tab Body */}
      <div className="flex-1 overflow-y-auto p-3.5 space-y-2.5">
        {activeTab === 'coach' && (
          <>
            <div className="text-xs text-amber-100/75 leading-relaxed pb-1.5 border-b border-[#382113]">
              Mejores jugadas para{' '}
              <strong className="text-amber-300 font-semibold">
                {currentSeatMeta.name}
              </strong>{' '}
              según descarga, cuadre y fallos:
            </div>

            {state.outcome ? (
              <div className="p-3 rounded-xl bg-[#24150D] border border-[#4A2C18] text-xs text-amber-100">
                Mano terminada. Usa <strong>Deshacer</strong> o la pestaña{' '}
                <strong>Historial</strong> para probar otra variante.
              </div>
            ) : hints.length === 0 ? (
              <div className="p-3 rounded-xl bg-amber-950/50 border border-amber-500/40 text-xs text-amber-100 space-y-1">
                <p className="font-semibold text-amber-300">
                  Sin jugada legal (Paso forzado)
                </p>
                <p className="text-amber-200/80">
                  {currentSeatMeta.shortName} no lleva {state.leftEnd} ni{' '}
                  {state.rightEnd}.
                </p>
              </div>
            ) : (
              hints.map((hint, idx) => (
                <div
                  key={`${hint.tile.id}-${hint.side}`}
                  className={`p-3 rounded-xl border transition-colors ${
                    idx === 0
                      ? 'bg-[#2B190E] border-amber-400/70'
                      : 'bg-[#1F120A] border-[#3D2414]'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2 mb-1">
                    <span className="text-xs font-bold text-amber-100">
                      {idx === 0 ? '★ ' : `${idx + 1}. `}
                      {hint.headline}
                    </span>
                    <span className="font-mono-tabular text-xs font-bold text-amber-400">
                      Índ. {hint.score}
                    </span>
                  </div>

                  <ul className="space-y-1 text-[11px] text-amber-100/80 mb-2.5">
                    {hint.reasons.map((r, rIdx) => (
                      <li key={rIdx} className="leading-snug">
                        • {r}
                      </li>
                    ))}
                  </ul>

                  <div className="flex items-center justify-between pt-1.5 border-t border-[#382113] text-[11px]">
                    <span className="text-amber-200/70 font-mono-tabular">
                      Puntas: {hint.resultingLeft} y {hint.resultingRight}
                    </span>
                    <button
                      type="button"
                      onClick={() => onExecuteHint(hint.tile.id, hint.side)}
                      className="px-2.5 py-1 rounded-md bg-amber-400 hover:bg-amber-300 text-stone-950 font-bold text-[11px] transition-colors cursor-pointer whitespace-nowrap"
                    >
                      Jugar esta
                    </button>
                  </div>
                </div>
              ))
            )}
          </>
        )}

        {activeTab === 'counts' && (
          <div className="space-y-2">
            <p className="text-xs text-amber-100/75 leading-relaxed pb-1.5 border-b border-[#382113]">
              Cada número (0 al 6) tiene <strong>7 fichas</strong>. Revisa
              cuántas quedan por salir y quién ha pasado:
            </p>

            {suitStats.map((stat) => {
              const progressPct = Math.round((stat.playedCount / 7) * 100);
              return (
                <div
                  key={stat.pip}
                  className="p-2.5 rounded-xl bg-[#1F120A] border border-[#3D2414]"
                >
                  <div className="flex items-center justify-between text-xs mb-1.5">
                    <span className="font-bold text-amber-100">
                      Palo del {stat.pip}
                    </span>
                    <span className="font-mono-tabular text-amber-200/90">
                      {stat.playedCount}/7 en mesa ·{' '}
                      <strong
                        className={
                          stat.remainingCount === 0
                            ? 'text-rose-400'
                            : 'text-emerald-300'
                        }
                      >
                        {stat.remainingCount === 0
                          ? 'Muerto'
                          : `${stat.remainingCount} en manos`}
                      </strong>
                    </span>
                  </div>

                  <div className="w-full h-1.5 bg-[#100905] rounded-full overflow-hidden mb-1.5">
                    <div
                      className="h-full bg-amber-400 transition-transform duration-150 origin-left"
                      style={{
                        transform: `scaleX(${progressPct / 100})`,
                      }}
                    />
                  </div>

                  <div className="text-[11px] text-amber-200/75">
                    {stat.passedSeats.length > 0 ? (
                      <span>
                        Fallaron:{' '}
                        <strong className="text-amber-300">
                          {stat.passedSeats
                            .map((s) => SEAT_META[s].shortName)
                            .join(', ')}
                        </strong>
                      </span>
                    ) : (
                      <span className="text-amber-100/40">
                        Nadie ha pasado a este palo
                      </span>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}

        {activeTab === 'history' && (
          <div className="space-y-2">
            <div className="flex items-center justify-between pb-1.5 border-b border-[#382113]">
              <span className="text-xs text-amber-100/75">
                Toca cualquier jugada para volver a ese turno:
              </span>
              {state.history.length > 0 && (
                <button
                  type="button"
                  onClick={() => onJumpToHistoryStep(0)}
                  className="text-[11px] font-bold text-amber-400 hover:underline whitespace-nowrap cursor-pointer"
                >
                  Inicio (0)
                </button>
              )}
            </div>

            {state.history.length === 0 ? (
              <p className="text-xs text-amber-100/50 py-4 text-center">
                Sin jugadas registradas todavía.
              </p>
            ) : (
              state.history.map((rec, idx) => (
                <div
                  key={rec.moveIndex}
                  className="flex items-center justify-between p-2 rounded-xl bg-[#1F120A] border border-[#3D2414] text-xs"
                >
                  <div>
                    <span className="font-mono-tabular text-amber-400 mr-1.5">
                      #{rec.moveIndex}
                    </span>
                    <strong className="text-amber-100">
                      {SEAT_META[rec.seat].shortName}
                    </strong>
                    <span className="mx-1.5 text-amber-600">·</span>
                    {rec.type === 'play' && rec.tile ? (
                      <span className="font-mono-tabular text-amber-100">
                        [{rec.tile.a}|{rec.tile.b}]{' '}
                        <span className="text-amber-200/70">
                          (
                          {rec.side === 'initial'
                            ? 'Salida'
                            : rec.side === 'left'
                              ? 'Izq'
                              : 'Der'}
                          )
                        </span>
                      </span>
                    ) : (
                      <span className="text-rose-300 font-medium">
                        Pasó ({rec.passedOnEnds?.[0]} / {rec.passedOnEnds?.[1]})
                      </span>
                    )}
                  </div>

                  <button
                    type="button"
                    onClick={() => onJumpToHistoryStep(idx + 1)}
                    className="px-2 py-0.5 rounded bg-[#382113] hover:bg-[#4D2E1B] text-amber-200 text-[11px] font-semibold transition-colors cursor-pointer whitespace-nowrap"
                  >
                    Ir a #{rec.moveIndex}
                  </button>
                </div>
              ))
            )}
          </div>
        )}
      </div>
    </aside>
  );
};
