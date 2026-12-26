import React from 'react';
import { DominoTile, Pip, PlaySide } from '../game/dominoRules';

const PIP_POSITIONS: Record<Pip, Array<[number, number]>> = {
  0: [],
  1: [[50, 50]],
  2: [
    [27, 27],
    [73, 73],
  ],
  3: [
    [25, 25],
    [50, 50],
    [75, 75],
  ],
  4: [
    [27, 27],
    [73, 27],
    [27, 73],
    [73, 73],
  ],
  5: [
    [25, 25],
    [75, 25],
    [50, 50],
    [25, 75],
    [75, 75],
  ],
  6: [
    [28, 22],
    [72, 22],
    [28, 50],
    [72, 50],
    [28, 78],
    [72, 78],
  ],
};

const PIP_COLOR_BY_VALUE: Record<Pip, string> = {
  0: '#1C1917',
  1: '#0284C7', // Sky blue
  2: '#16A34A', // Green
  3: '#DC2626', // Red
  4: '#D97706', // Amber / Orange
  5: '#7C3AED', // Royal purple
  6: '#111827', // Deep Ebony
};

interface HalfFaceProps {
  pip: Pip;
  orientation: 'vertical' | 'horizontal';
  coloredPips?: boolean;
  highlightMatch?: boolean;
}

function HalfFace({
  pip,
  orientation,
  coloredPips = true,
  highlightMatch = false,
}: HalfFaceProps) {
  const rawDots = PIP_POSITIONS[pip];
  const dots =
    orientation === 'horizontal'
      ? rawDots.map(([x, y]) => [y, 100 - x] as [number, number])
      : rawDots;
  const dotColor = coloredPips ? PIP_COLOR_BY_VALUE[pip] : '#18181B';

  return (
    <svg
      viewBox="0 0 100 100"
      className={`w-full h-full select-none transition-colors duration-200 ${
        highlightMatch ? 'bg-amber-300/35' : ''
      }`}
      aria-hidden="true"
    >
      {dots.map(([cx, cy], idx) => (
        <g key={idx}>
          <circle cx={cx} cy={cy + 1.8} r={9.6} fill="rgba(0,0,0,0.16)" />
          <circle cx={cx} cy={cy} r={9.0} fill={dotColor} />
          <circle
            cx={cx - 2.2}
            cy={cy - 2.2}
            r={2.2}
            fill="rgba(255,255,255,0.35)"
          />
        </g>
      ))}
    </svg>
  );
}

export interface DominoTileViewProps {
  tile: DominoTile;
  firstPip?: Pip;
  secondPip?: Pip;
  orientation?: 'vertical' | 'horizontal';
  size?: 'xxs' | 'xs' | 'sm' | 'md' | 'lg' | 'rack-ns' | 'rack-ew';
  /** Exact short-edge pixel dimension computed from screen resolution */
  customShortPx?: number;
  faceDown?: boolean;
  isPlayable?: boolean;
  isBestHint?: boolean;
  isSelected?: boolean;
  isLatestPlayed?: boolean;
  validSides?: PlaySide[];
  coloredPips?: boolean;
  highlightFirst?: boolean;
  highlightSecond?: boolean;
  dealIndex?: number;
  onClick?: () => void;
  onPlaySide?: (side: PlaySide) => void;
  ariaLabel?: string;
}

const SIZE_DIMENSIONS: Record<
  NonNullable<DominoTileViewProps['size']>,
  { vertical: string; horizontal: string }
> = {
  xxs: {
    vertical: 'w-[20px] h-[40px]',
    horizontal: 'w-[40px] h-[20px]',
  },
  xs: {
    vertical: 'w-[24px] h-[48px]',
    horizontal: 'w-[48px] h-[24px]',
  },
  sm: {
    vertical: 'w-[28px] h-[56px]',
    horizontal: 'w-[56px] h-[28px]',
  },
  md: {
    vertical: 'w-[34px] h-[68px]',
    horizontal: 'w-[68px] h-[34px]',
  },
  lg: {
    vertical: 'w-[42px] h-[84px]',
    horizontal: 'w-[84px] h-[42px]',
  },
  'rack-ns': {
    vertical:
      'w-[21px] h-[42px] sm:w-[26px] sm:h-[52px] md:w-[30px] md:h-[60px]',
    horizontal:
      'w-[42px] h-[21px] sm:w-[52px] sm:h-[26px] md:w-[60px] md:h-[30px]',
  },
  'rack-ew': {
    vertical:
      'w-[17px] h-[34px] sm:w-[21px] sm:h-[42px] md:w-[25px] md:h-[50px]',
    horizontal:
      'w-[34px] h-[17px] sm:w-[42px] sm:h-[21px] md:w-[50px] md:h-[25px]',
  },
};

export const DominoTileView: React.FC<DominoTileViewProps> = ({
  tile,
  firstPip,
  secondPip,
  orientation = 'vertical',
  size = 'sm',
  customShortPx,
  faceDown = false,
  isPlayable = false,
  isBestHint = false,
  isSelected = false,
  isLatestPlayed = false,
  validSides = [],
  coloredPips = true,
  highlightFirst = false,
  highlightSecond = false,
  dealIndex,
  onClick,
  onPlaySide,
  ariaLabel,
}) => {
  const pip1 = firstPip ?? tile.a;
  const pip2 = secondPip ?? tile.b;
  const dimClass = customShortPx ? '' : SIZE_DIMENSIONS[size][orientation];

  const exactSizeStyle: React.CSSProperties | undefined = customShortPx
    ? {
        width: `${
          orientation === 'vertical' ? customShortPx : customShortPx * 2
        }px`,
        height: `${
          orientation === 'vertical' ? customShortPx * 2 : customShortPx
        }px`,
      }
    : undefined;

  const wrapperAnimStyle: React.CSSProperties | undefined =
    dealIndex !== undefined
      ? { animationDelay: `${Math.min(dealIndex * 32, 220)}ms` }
      : undefined;

  if (faceDown) {
    return (
      <div
        style={{ ...exactSizeStyle, ...wrapperAnimStyle }}
        className={`${dimClass} ${
          dealIndex !== undefined ? 'animate-tile-deal' : ''
        } relative rounded-[4px] bg-gradient-to-br from-[#F5EBD6] via-[#E5D5B5] to-[#C8B288] border border-[#9E865E] shadow-[0_2px_0_#786340,0_3px_6px_rgba(0,0,0,0.45)] flex items-center justify-center select-none shrink-0`}
        aria-label="Ficha boca abajo"
      >
        <div className="w-[74%] h-[78%] rounded-[2px] border border-[#B59E74]/60 bg-gradient-to-b from-[#EFE3C8] to-[#DECBA6] flex items-center justify-center">
          <div className="w-1 h-1 rounded-full bg-amber-700/35" />
        </div>
      </div>
    );
  }

  const interactive = Boolean(onClick);
  const canChooseBothSides =
    isSelected &&
    validSides.includes('left') &&
    validSides.includes('right') &&
    Boolean(onPlaySide);

  return (
    <div
      style={wrapperAnimStyle}
      className={`relative inline-flex items-center justify-center group shrink-0 ${
        isLatestPlayed
          ? 'animate-tile-place'
          : dealIndex !== undefined
            ? 'animate-tile-deal'
            : ''
      }`}
    >
      {/* Golden shockwave ring on the latest placed tile */}
      {isLatestPlayed && (
        <span
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 rounded-[5px] ring-2 ring-amber-300 animate-ring-shockwave"
        />
      )}

      <button
        type="button"
        style={exactSizeStyle}
        disabled={!interactive && !isPlayable}
        onClick={(e) => {
          e.stopPropagation();
          onClick?.();
        }}
        aria-label={
          ariaLabel ??
          `Ficha ${pip1}-${pip2}${isPlayable ? ' (Jugable)' : ''}${
            isBestHint ? ' (Sugerida)' : ''
          }`
        }
        className={`${dimClass} relative rounded-[4px] sm:rounded-[5px] transition-all duration-150 ease-out select-none flex ${
          orientation === 'vertical' ? 'flex-col' : 'flex-row'
        } overflow-hidden ${
          isSelected
            ? 'bg-gradient-to-b from-[#FFFFFF] to-[#F6EEDB] ring-2 ring-amber-400 scale-105 shadow-[0_4px_0_#9A7B4F,0_8px_14px_rgba(0,0,0,0.65)] z-30'
            : isPlayable
              ? 'bg-gradient-to-b from-[#FFFDF9] to-[#F2E8CF] hover:from-[#FFFFFF] hover:to-[#F9F2E2] ring-[1.5px] ring-[#4ADE80] hover:ring-amber-300 hover:scale-104 active:scale-95 shadow-[0_2px_0_#9E8F75,0_4px_8px_rgba(0,0,0,0.45)] cursor-pointer'
              : isLatestPlayed
                ? 'bg-gradient-to-b from-[#FFFFFF] to-[#F5ECD5] ring-[1.5px] ring-amber-300 shadow-[0_2px_0_#8C7F67,0_4px_10px_rgba(0,0,0,0.55)] cursor-default'
                : interactive
                  ? 'bg-gradient-to-b from-[#FAF5E8] to-[#E8DEC5] ring-1 ring-[#B5A88E] hover:scale-103 active:scale-95 shadow-[0_2px_0_#8C7F67,0_3px_6px_rgba(0,0,0,0.4)] cursor-pointer'
                  : 'bg-gradient-to-b from-[#F7F1E1] to-[#E3D7BA] ring-1 ring-[#AEA084] shadow-[0_2px_0_#7D715B,0_3px_6px_rgba(0,0,0,0.4)] cursor-default'
        }`}
      >
        {/* First Half */}
        <div className="flex-1 w-full h-full flex items-center justify-center p-[1.5px]">
          <HalfFace
            pip={pip1}
            orientation={orientation}
            coloredPips={coloredPips}
            highlightMatch={highlightFirst}
          />
        </div>

        {/* Center Dividing Line + Brass Spinner Pin */}
        <div
          className={`relative bg-[#2E261D] shrink-0 flex items-center justify-center ${
            orientation === 'vertical'
              ? 'w-[84%] h-[1px] mx-auto'
              : 'h-[84%] w-[1px] my-auto'
          }`}
        >
          <span className="w-[3px] h-[3px] rounded-full bg-gradient-to-br from-amber-200 via-amber-400 to-amber-700" />
        </div>

        {/* Second Half */}
        <div className="flex-1 w-full h-full flex items-center justify-center p-[1.5px]">
          <HalfFace
            pip={pip2}
            orientation={orientation}
            coloredPips={coloredPips}
            highlightMatch={highlightSecond}
          />
        </div>
      </button>

      {/* Subtle gold star badge on best tactical move */}
      {isBestHint && !canChooseBothSides && (
        <span className="pointer-events-none absolute -top-1 -right-1 w-3 h-3 rounded-full bg-amber-400 text-[#1A1208] font-mono-tabular text-[8px] font-bold flex items-center justify-center shadow ring-1 ring-stone-900 z-20">
          ★
        </span>
      )}

      {/* Compact inline dual-end selector when a playable tile fits both Left and Right ends */}
      {canChooseBothSides && (
        <div
          className="animate-modal-pop absolute inset-x-0 top-1/2 -translate-y-1/2 z-40 flex flex-col items-center justify-center gap-0.5 bg-[#1B110B]/95 border border-amber-400 rounded p-0.5 shadow-xl"
          role="group"
          aria-label={`Elegir extremo para ficha ${tile.a}-${tile.b}`}
        >
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              onPlaySide?.('left');
            }}
            className="w-full py-0.5 text-[8px] font-bold bg-amber-400 text-stone-950 rounded-xs hover:bg-amber-300 transition-colors whitespace-nowrap cursor-pointer leading-none"
          >
            ←Izq
          </button>
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              onPlaySide?.('right');
            }}
            className="w-full py-0.5 text-[8px] font-bold bg-emerald-400 text-stone-950 rounded-xs hover:bg-emerald-300 transition-colors whitespace-nowrap cursor-pointer leading-none"
          >
            Der→
          </button>
        </div>
      )}
    </div>
  );
};
