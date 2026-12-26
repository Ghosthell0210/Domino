import React, { useState, useEffect } from 'react';
import { usePWAInstall } from '../utils/usePWAInstall';

export const PWAInstallButton: React.FC = () => {
  const { isInstallable, isInstalled, isIOS, isOnline, promptInstall } =
    usePWAInstall();
  const [showIOSPrompt, setShowIOSPrompt] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(false);

  useEffect(() => {
    const onFsChange = () => {
      setIsFullscreen(Boolean(document.fullscreenElement));
    };
    document.addEventListener('fullscreenchange', onFsChange);
    return () => document.removeEventListener('fullscreenchange', onFsChange);
  }, []);

  const toggleFullscreen = async () => {
    try {
      if (!document.fullscreenElement) {
        await document.documentElement.requestFullscreen();
      } else {
        await document.exitFullscreen();
      }
    } catch {
      // Ignore fullscreen restriction inside some embedded WebViews
    }
  };

  return (
    <div className="flex flex-wrap items-center gap-2">
      {/* Offline / WebIntoApp Ready Status */}
      <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#072013] border border-emerald-500/35 text-[11px] font-medium text-emerald-200 whitespace-nowrap">
        <span
          className={`w-2 h-2 rounded-full ${
            isOnline ? 'bg-emerald-400' : 'bg-amber-400'
          }`}
        />
        {isOnline
          ? 'Listo para WebIntoApp (< 0.5 MB · Sin .zip anidados)'
          : 'Modo Sin Conexión Activo'}
      </span>

      {/* Fullscreen button for mobile & desktop */}
      <button
        type="button"
        onClick={toggleFullscreen}
        className="px-3 py-1.5 rounded-lg bg-[#113823] hover:bg-[#16492E] border border-emerald-400/30 text-[11px] font-semibold text-amber-100 transition-colors cursor-pointer whitespace-nowrap"
      >
        {isFullscreen ? 'Salir Pantalla Completa' : '⛶ Pantalla Completa'}
      </button>

      {/* Native Android / Desktop PWA Install Trigger */}
      {!isInstalled && isInstallable && (
        <button
          type="button"
          onClick={promptInstall}
          className="px-3.5 py-1.5 rounded-lg bg-amber-500 hover:bg-amber-400 text-stone-950 font-bold text-[11px] shadow transition-colors cursor-pointer whitespace-nowrap"
        >
          📲 Instalar App Offline
        </button>
      )}

      {/* iOS Safari Install Instructions Trigger */}
      {!isInstalled && !isInstallable && isIOS && (
        <button
          type="button"
          onClick={() => setShowIOSPrompt(true)}
          className="px-3.5 py-1.5 rounded-lg bg-amber-500 hover:bg-amber-400 text-stone-950 font-bold text-[11px] shadow transition-colors cursor-pointer whitespace-nowrap"
        >
          📲 Instalar en iPhone/iPad
        </button>
      )}

      {showIOSPrompt && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Instrucciones de instalación iOS"
          className="fixed inset-0 z-50 bg-black/75 flex items-end sm:items-center justify-center p-4"
          onClick={() => setShowIOSPrompt(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl bg-[#1F1209] border-2 border-amber-400 p-5 space-y-3 text-amber-100 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display font-bold text-base text-amber-200">
                Instalar Dominó Táctico
              </h3>
              <button
                type="button"
                onClick={() => setShowIOSPrompt(false)}
                className="px-2 py-0.5 rounded bg-[#341E10] text-xs font-bold text-amber-200 cursor-pointer"
              >
                ✕
              </button>
            </div>
            <p className="text-xs text-amber-100/85 leading-relaxed">
              Para jugar a pantalla completa y sin conexión a internet:
            </p>
            <ol className="text-xs space-y-1.5 text-emerald-200 list-decimal list-inside">
              <li>
                Toca el botón <strong>Compartir</strong> en la barra del
                navegador.
              </li>
              <li>
                Selecciona <strong>Añadir a pantalla de inicio</strong>.
              </li>
            </ol>
          </div>
        </div>
      )}
    </div>
  );
};
