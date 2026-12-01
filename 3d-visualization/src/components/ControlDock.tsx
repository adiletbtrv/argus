import { Layers, RotateCcw, SlidersHorizontal } from 'lucide-react';
import {
  computeSonarState,
  formatTelemetryPacket,
  MAX_DISTANCE_CM,
  MIN_DISTANCE_CM,
  type TiltDirection,
  type ViewMode,
} from '../sim/telemetry';

export interface ControlDockProps {
  viewMode: ViewMode;
  onChangeViewMode: (mode: ViewMode) => void;
  simulatorOpen: boolean;
  onToggleSimulator: () => void;
  distanceCm: number;
  onChangeDistance: (val: number) => void;
  tiltDirection: TiltDirection;
  onChangeTilt: (dir: TiltDirection) => void;
  hasSelection: boolean;
  onResetCamera: () => void;
  onOpenMobileNodes: () => void;
}

const VIEW_MODES: Array<{ id: ViewMode; label: string }> = [
  { id: 'assembled', label: 'Сборка' },
  { id: 'xray', label: 'X-Ray' },
  { id: 'exploded', label: 'Разборка' },
];

const TILT_OPTIONS: Array<{ id: TiltDirection; label: string }> = [
  { id: 'left', label: 'Влево' },
  { id: 'center', label: 'Прямо' },
  { id: 'right', label: 'Вправо' },
];

export function ControlDock({
  viewMode,
  onChangeViewMode,
  simulatorOpen,
  onToggleSimulator,
  distanceCm,
  onChangeDistance,
  tiltDirection,
  onChangeTilt,
  hasSelection,
  onResetCamera,
  onOpenMobileNodes,
}: ControlDockProps) {
  const sonar = computeSonarState(distanceCm);
  const packet = formatTelemetryPacket(distanceCm, tiltDirection);

  return (
    <div className="pointer-events-none fixed inset-x-0 bottom-4 z-20 flex flex-col items-center gap-2.5 px-3 md:bottom-5">
      {simulatorOpen && (
        <section
          aria-label="Симулятор датчиков Argus"
          className="pointer-events-auto w-full max-w-[460px] rounded-2xl border border-slate-200/90 bg-white/95 px-4 py-3.5 shadow-[0_8px_28px_rgba(15,23,42,0.08)]"
        >
          <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2 sm:items-center">
            <div>
              <div className="flex items-baseline justify-between gap-2">
                <label
                  htmlFor="argus-distance-slider"
                  className="text-xs font-medium text-slate-700"
                >
                  Препятствие
                </label>
                <span
                  className={`font-mono text-xs font-semibold tabular-nums ${
                    sonar.isObstacleAlert ? 'text-red-600' : 'text-slate-900'
                  }`}
                >
                  {sonar.distanceCm} см
                </span>
              </div>
              <input
                id="argus-distance-slider"
                type="range"
                min={MIN_DISTANCE_CM}
                max={MAX_DISTANCE_CM}
                step={1}
                value={sonar.distanceCm}
                onChange={(e) => onChangeDistance(Number(e.target.value))}
                className="argus-slider mt-2 w-full"
              />
              <div className="mt-1 flex items-center justify-between text-[11px] text-slate-500">
                <span className={sonar.isObstacleAlert ? 'font-medium text-red-600' : ''}>
                  {sonar.priorityLabel}
                </span>
                <span className="font-mono tabular-nums">
                  {sonar.isVibrationActive ? `D9 ${sonar.vibrationPulseHz} Гц` : 'Вибро выкл'}
                </span>
              </div>
            </div>

            {/* Tilt buttons (Left -25 / Straight 0 / Right +25) */}
            <div>
              <div className="flex items-baseline justify-between">
                <span className="text-xs font-medium text-slate-700">
                  Наклон MPU6050
                </span>
                <span className="font-mono text-[11px] tabular-nums text-slate-500">
                  {tiltDirection === 'left'
                    ? '-25° · D2'
                    : tiltDirection === 'right'
                      ? '+25° · D3'
                      : '0°'}
                </span>
              </div>
              <div
                role="group"
                aria-label="Наклон трости"
                className="mt-2 grid grid-cols-3 gap-1 rounded-lg bg-slate-100 p-1"
              >
                {TILT_OPTIONS.map((opt) => {
                  const active = tiltDirection === opt.id;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => onChangeTilt(opt.id)}
                      aria-pressed={active}
                      className={`rounded-md px-2 py-1.5 text-xs font-medium transition-colors whitespace-nowrap focus-visible:outline-2 focus-visible:outline-slate-900 ${
                        active
                          ? 'bg-slate-900 text-white shadow-xs'
                          : 'text-slate-600 hover:text-slate-900'
                      }`}
                    >
                      {opt.label}
                    </button>
                  );
                })}
              </div>
              <div className="mt-1.5 flex items-center justify-between text-[11px] text-slate-500">
                <span>HC-05 TX</span>
                <span className="font-mono tabular-nums text-slate-700">{packet}</span>
              </div>
            </div>
          </div>
        </section>
      )}

      <div className="pointer-events-auto flex max-w-full items-center gap-1 rounded-2xl border border-slate-200/90 bg-white/95 p-1 shadow-[0_8px_28px_rgba(15,23,42,0.08)] sm:gap-1.5 sm:p-1.5">
        <div
          role="group"
          aria-label="Режим отображения модели"
          className="flex items-center gap-0.5 rounded-xl bg-slate-100 p-0.5"
        >
          {VIEW_MODES.map((m) => {
            const active = viewMode === m.id;
            return (
              <button
                key={m.id}
                type="button"
                onClick={() => onChangeViewMode(m.id)}
                aria-pressed={active}
                className={`rounded-lg px-2 py-2 text-[11px] font-medium transition-colors whitespace-nowrap shrink-0 focus-visible:outline-2 focus-visible:outline-slate-900 sm:px-3 sm:text-xs ${
                  active
                    ? 'bg-white text-slate-900 shadow-xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                {m.label}
              </button>
            );
          })}
        </div>

        <div className="h-5 w-px bg-slate-200 shrink-0" aria-hidden="true" />

        {/* Sensor Simulator Toggle */}
        <button
          type="button"
          onClick={onToggleSimulator}
          aria-expanded={simulatorOpen}
          className={`inline-flex items-center gap-1 rounded-xl px-2 py-2 text-[11px] font-medium transition-colors whitespace-nowrap shrink-0 focus-visible:outline-2 focus-visible:outline-slate-900 sm:gap-1.5 sm:px-3 sm:text-xs ${
            simulatorOpen
              ? 'bg-slate-900 text-white'
              : 'text-slate-700 hover:bg-slate-100 hover:text-slate-900'
          }`}
        >
          <SlidersHorizontal className="h-3.5 w-3.5 shrink-0" />
          <span className="hidden sm:inline">Тест датчиков</span>
          <span className="sm:hidden">Тест</span>
        </button>

        {/* Mobile 8-Nodes Sheet Trigger */}
        <button
          type="button"
          onClick={onOpenMobileNodes}
          aria-label="Открыть список 8 узлов"
          className="inline-flex items-center gap-1 rounded-xl px-2 py-2 text-[11px] font-medium text-slate-700 transition-colors hover:bg-slate-100 hover:text-slate-900 whitespace-nowrap shrink-0 md:hidden focus-visible:outline-2 focus-visible:outline-slate-900"
        >
          <Layers className="h-3.5 w-3.5 shrink-0" />
          <span>Узлы</span>
        </button>

        {/* Reset Camera Button (shown when focused on a component) */}
        {hasSelection && (
          <button
            type="button"
            onClick={onResetCamera}
            aria-label="Сбросить камеру на всю трость"
            title="Сбросить камеру"
            className="flex h-8 w-8 items-center justify-center rounded-xl text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900 shrink-0 focus-visible:outline-2 focus-visible:outline-slate-900"
          >
            <RotateCcw className="h-3.5 w-3.5" />
          </button>
        )}
      </div>
    </div>
  );
}
