import { Box, Layers, ListTree, RotateCcw, ScanLine, SlidersHorizontal, type LucideIcon } from 'lucide-react';
import {
  type CaneSimulation,
  type SensorInputs,
  DEFAULT_SENSOR_INPUTS,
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
  simulation: CaneSimulation;
  distance: number;
  noEcho: boolean;
  charging: boolean;
  workingGrip: boolean;
  onChangeWorkingGrip: (active: boolean) => void;
  onChangeSensors: (inputs: Partial<SensorInputs>) => void;
  onResetCamera: () => void;
  mobileNodesOpen: boolean;
  onOpenMobileNodes: () => void;
}

const VIEW_MODES: Array<{ id: ViewMode; label: string; icon: LucideIcon }> = [
  { id: 'assembled', icon: Box, label: 'Сборка' },
  { id: 'xray', icon: ScanLine, label: 'X-Ray' },
  { id: 'exploded', icon: Layers, label: 'Разборка' },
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
  simulation,
  distance,
  noEcho,
  charging,
  workingGrip,
  onChangeWorkingGrip,
  onChangeSensors,
  onResetCamera,
  mobileNodesOpen,
  onOpenMobileNodes,
}: ControlDockProps) {

  const warning = simulation.phoneP1;
  const motor = simulation.chargingPulse ? 'Сигнал зарядки'
    : simulation.sonarPauseMs > 0 ? 'Вибрация в рукояти' : 'Без вибрации';
  const pin = simulation.activeLed === 'left' ? 'D2' : simulation.activeLed === 'right' ? 'D3' : '-';

  return (
    <div className="argus-dock pointer-events-none fixed inset-x-0 z-20 flex flex-col items-center">
      {simulatorOpen && (
        <section
          aria-label="Симулятор датчиков Argus"
          id="argus-simulator"
          className="argus-simulator argus-surface pointer-events-auto w-full max-w-[460px] overflow-y-auto overscroll-contain rounded-2xl px-4 py-3.5 md:self-end"
        >
          <div className="mb-3 flex items-baseline justify-between gap-2">
            <h2 className="text-sm font-semibold text-slate-900">Симулятор датчиков</h2>
            <button type="button" className="min-h-9 text-xs font-semibold text-[#145da0]"
              onClick={() => onChangeSensors(DEFAULT_SENSOR_INPUTS)}>
              Сбросить
            </button>
          </div>
          <div className="argus-reading" data-warning={warning}>
            <strong>{simulation.distanceCm < 0 ? 'Нет эха' : <>{simulation.distanceCm} <small>см</small></>}</strong>
            <div>
              <b>{warning ? 'Стоп, препятствие' : 'Без предупреждения'}</b>
              <span>{motor}</span>
            </div>
          </div>
          <div className="argus-inputs grid grid-cols-1 gap-3.5 sm:grid-cols-2 sm:items-center">
            <div className="flex gap-2 sm:col-span-2" role="group" aria-label="Примеры расстояний">
              {[45, 55, 70].map(cm => (
                <button key={cm} type="button" aria-pressed={!noEcho && distance === cm}
                  className="min-h-11 flex-1 rounded-lg bg-slate-100 text-sm font-semibold text-slate-900 hover:bg-slate-200 aria-pressed:bg-[#145da0] aria-pressed:text-white"
                  onClick={() => onChangeSensors({ distanceCm: cm, chargingAdc: 0 })}>
                  {cm} см
                </button>
              ))}
            </div>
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
                    simulation.phoneP1 ? 'text-red-600' : 'text-slate-900'
                  }`}
                >
                  {simulation.distanceCm < 0 ? 'Нет эха' : `${simulation.distanceCm} см`}
                </span>
              </div>
              <input
                id="argus-distance-slider"
                type="range"
                min={MIN_DISTANCE_CM}
                max={MAX_DISTANCE_CM}
                step={1}
                value={distance}
                disabled={noEcho}
                onChange={(e) => {
                  const next = Number(e.target.value);
                  onChangeSensors({ distanceCm: next });
                }}
                className="argus-slider mt-2 w-full"
              />
              <div className="mt-1 flex flex-wrap items-center justify-between gap-x-1 text-[11px] text-slate-500">
                <span className={simulation.phoneP1 ? 'font-medium text-red-600' : ''}>
                  {simulation.phoneP1 ? 'P1 - препятствие' : 'Нет сигнала P1'}
                </span>
                <span className="font-mono tabular-nums">
                  D9: {simulation.d9 ? '255' : '0'}
                  {simulation.chargingPulse ? ' · зарядка' : simulation.sonarPauseMs > 0 ? ' · импульсы' : ''}
                </span>
              </div>
              <label className="mt-2 flex items-center gap-2 text-xs text-slate-700">
                <input type="checkbox" checked={noEcho} onChange={(event) => {
                  const checked = event.target.checked;
                  onChangeSensors({ distanceCm: checked ? -1 : distance });
                }} />
                Нет эха
              </label>
            </div>
            <div>
              <div className="flex items-baseline justify-between">
                <span className="text-xs font-medium text-slate-700">
                  Наклон MPU6050
                </span>
                <span className="font-mono text-[11px] tabular-nums text-slate-500">
                  {simulation.angleDeg}° · {pin}
                </span>
              </div>
              <div
                role="group"
                aria-label="Наклон трости"
                className="mt-2 grid grid-cols-3 gap-1 rounded-lg bg-slate-100 p-1"
              >
                {TILT_OPTIONS.map((opt) => {
                  const angle = opt.id === 'left' ? -25 : opt.id === 'right' ? 25 : 0;
                  const active = simulation.angleDeg === angle;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => onChangeSensors({ angleDeg: angle })}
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
              <input aria-label="Крен MPU6050 в градусах" type="range" min={-45} max={45}
                value={simulation.angleDeg} className="argus-slider mt-2 w-full"
                onChange={(event) => onChangeSensors({ angleDeg: Number(event.target.value) })} />
              <p className="text-[11px] text-slate-500">0° после калибровки в вертикальном положении</p>
            </div>
            <label className="flex items-center gap-2 text-xs text-slate-700">
              <input type="checkbox" checked={charging} onChange={(event) => {
                const checked = event.target.checked;
                onChangeSensors({ chargingAdc: checked ? 1023 : 0 });
              }} />
              Имитация зарядки (A1)
            </label>
            <div className="text-[11px] text-slate-500">
              <div>Расчетный пакет Bluetooth</div>
              <span className="break-all font-mono tabular-nums text-slate-700">{simulation.packet ?? 'Ожидание пакета'}</span>
            </div>
            <label className="flex items-center gap-2 text-xs text-slate-700 sm:col-span-2">
              <input type="checkbox" checked={workingGrip} onChange={(event) => onChangeWorkingGrip(event.target.checked)} />
              Рабочий хват (проектный наклон ≈45°)
            </label>
          </div>
        </section>
      )}

      <div className="argus-toolbar pointer-events-auto">
        <div
          role="group"
          aria-label="Режим отображения модели"
          className="argus-segment argus-segment-dock"
        >
          {VIEW_MODES.map((m) => {
            const active = viewMode === m.id;
            return (
              <button
                key={m.id}
                type="button"
                onClick={() => onChangeViewMode(m.id)}
                aria-pressed={active}
              >
                <m.icon size={18} aria-hidden="true" />{m.label}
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
          aria-controls={simulatorOpen ? 'argus-simulator' : undefined}
          aria-label="Симулятор датчиков"
          title="Симулятор датчиков"
          className="argus-dock-action argus-dock-simulator"
        >
          <SlidersHorizontal className="h-[18px] w-[18px] shrink-0" />
          <span className="hidden md:inline">Симулятор</span>
          <span className="md:hidden">Тест</span>
        </button>

        {/* Mobile component list */}
        <button
          type="button"
          onClick={onOpenMobileNodes}
          aria-label="Список узлов"
          title="Список узлов"
          aria-expanded={mobileNodesOpen}
          className="argus-dock-action argus-mobile-nodes"
        >
          <ListTree className="h-[18px] w-[18px] shrink-0" />
          <span>Узлы</span>
        </button>

        <button type="button" onClick={onResetCamera}
          aria-label="Сбросить камеру на всю трость" title="Сбросить камеру"
          className="argus-dock-action">
          <RotateCcw className="h-[18px] w-[18px]" /><span className="md:hidden">Сброс</span>
        </button>
      </div>
    </div>
  );
}
