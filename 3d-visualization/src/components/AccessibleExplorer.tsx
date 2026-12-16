import { CANE_COMPONENTS } from '../data/components';
import {
  MAX_DISTANCE_CM,
  MIN_DISTANCE_CM,
  type CaneSimulation,
  type SensorInputs,
} from '../sim/telemetry';

const DIRECTION_LABELS = { left: 'влево', center: 'прямо', right: 'вправо' };

interface AccessibleExplorerProps {
  simulation: CaneSimulation;
  onChangeSensors: (inputs: Partial<SensorInputs>) => void;
  distance: number;
  noEcho: boolean;
  charging: boolean;
}

export function AccessibleExplorer({
  simulation,
  onChangeSensors,
  distance,
  noEcho,
  charging,
}: AccessibleExplorerProps) {
  const direction = DIRECTION_LABELS[simulation.direction];
  const turnSignal = simulation.direction === 'left' ? 'D2'
    : simulation.direction === 'right' ? 'D3' : 'выключен';

  const phoneStatus = simulation.phoneP1 ? 'Стоп, препятствие' : 'Предупреждение неактивно';
  const motorStatus = simulation.chargingPulse ? 'Двойной импульс зарядки'
    : simulation.sonarPauseMs > 0 ? 'Импульсы препятствия' : 'Выключен';
  const chargingStatus = simulation.charging ? 'Подтвержден' : 'Неактивен';
  const echoStatus = simulation.packet === null ? 'Ожидание измерения'
    : simulation.distanceCm < 0 ? 'Нет эха' : 'Эхо получено';

  return (
    <div className="mx-auto w-full max-w-3xl space-y-8 px-4 pb-12 sm:px-8">
      <nav aria-label="Разделы доступного режима" className="flex flex-wrap gap-x-6 gap-y-2">
        <a className="inline-flex min-h-11 items-center font-semibold text-brand underline underline-offset-4" href="#argus-nodes">Узлы трости</a>
        <a className="inline-flex min-h-11 items-center font-semibold text-brand underline underline-offset-4" href="#argus-simulation">Симулятор</a>
      </nav>

      <section aria-labelledby="argus-nodes">
        <h2 id="argus-nodes" tabIndex={-1} className="mb-3 text-2xl font-bold">Узлы трости</h2>
        <p className="mb-4 text-slate-800">
          В рукояти находятся питание, зарядка и вибромотор. Коробка на трубе содержит контроллер,
          датчик крена, Bluetooth и поворотники. Сонар находится на угловом кронштейне около наконечника.
          Телефон с Eyes-Free используют отдельно от трости.
        </p>
        <div className="argus-surface divide-y divide-slate-300 rounded-2xl px-4">
          {CANE_COMPONENTS.map((component) => (
            <details key={component.id}>
              <summary className="min-h-12 cursor-pointer py-3 font-semibold">{component.name}</summary>
              <div className="space-y-3 pb-5 text-slate-800">
                <p>{component.purpose}</p>
                <dl className="space-y-3">
                  <div><dt className="font-bold">Расположение</dt><dd>{component.locationLabel}</dd></div>
                  <div><dt className="font-bold">Питание и характеристики</dt><dd>{component.powerAndSpec}</dd></div>
                  <div><dt className="font-bold">Роль в системе</dt><dd>{component.systemRole}</dd></div>
                </dl>
                <h3 className="font-bold">Подключение</h3>
                <ul className="list-disc space-y-1 pl-6">
                  {component.pinout.map(({ pin, signal }) => <li key={pin + signal}>{pin} - {signal}</li>)}
                </ul>
              </div>
            </details>
          ))}
        </div>
      </section>

      <section aria-labelledby="argus-simulation">
        <h2 id="argus-simulation" tabIndex={-1} className="mb-3 text-2xl font-bold">Симулятор датчиков</h2>
        <p className="mb-4 text-slate-800">
          Камера телефона и сонар направлены по ходу движения. Когда сонар видит препятствие
          до 50 см включительно, трость вибрирует. На расстоянии до 59 см телефон предупреждает об остановке.
        </p>
        <fieldset className="space-y-3 rounded-xl border border-slate-400 bg-white p-4">
          <legend className="px-1 font-bold">Входные данные</legend>
          <label className="block font-semibold" htmlFor="accessible-distance">Расстояние до препятствия</label>
          <input
            id="accessible-distance"
            className="block min-h-11 w-full accent-slate-900"
            type="range"
            min={MIN_DISTANCE_CM}
            max={MAX_DISTANCE_CM}
            value={distance}
            aria-valuetext={`${distance} см`}
            disabled={noEcho}
            onChange={(event) => {
              onChangeSensors({ distanceCm: Number(event.target.value) });
            }}
          />
          <label className="flex min-h-11 items-center gap-3">
            <input className="h-5 w-5 accent-slate-900" type="checkbox" checked={noEcho} onChange={(event) => {
              onChangeSensors({ distanceCm: event.target.checked ? -1 : distance });
            }} />
            Сонар не получил эхо
          </label>
          <label htmlFor="accessible-tilt" className="block font-semibold">Примеры крена трости</label>
          <select id="accessible-tilt" className="min-h-11 w-full rounded-md border border-slate-500 bg-white px-3 sm:w-auto"
            value={simulation.angleDeg} onChange={(event) => onChangeSensors({ angleDeg: Number(event.target.value) })}>
            <option value={-25}>25° влево</option>
            <option value={0}>Без крена</option>
            <option value={25}>25° вправо</option>
            {![-25, 0, 25].includes(simulation.angleDeg) && (
              <option value={simulation.angleDeg}>{simulation.angleDeg}°</option>
            )}
          </select>
          <label className="block font-semibold" htmlFor="accessible-angle">Точный угол крена</label>
          <input id="accessible-angle" className="block min-h-11 w-full accent-slate-900"
            type="range" min={-45} max={45} value={simulation.angleDeg}
            aria-valuetext={`${simulation.angleDeg}°`}
            onChange={(event) => onChangeSensors({ angleDeg: Number(event.target.value) })} />
          <label className="flex min-h-11 items-center gap-3">
            <input className="h-5 w-5 accent-slate-900" type="checkbox" checked={charging}
              onChange={(event) => onChangeSensors({ chargingAdc: event.target.checked ? 1023 : 0 })} />
            Имитировать зарядку A1 (на стенде отключена)
          </label>
        </fieldset>
        <fieldset className="mt-4">
          <legend className="mb-2 font-bold">Примеры расстояния</legend>
          <div className="flex flex-wrap gap-2">
            {[70, 55, 45, 50, 105].map((value) => (
              <button key={value} type="button" aria-pressed={!noEcho && distance === value}
                className="min-h-11 rounded-md border border-slate-500 bg-white px-3 font-semibold aria-pressed:bg-slate-900 aria-pressed:text-white"
                onClick={() => onChangeSensors({ distanceCm: value, chargingAdc: 0 })}>
                {value} см
              </button>
            ))}
          </div>
        </fieldset>

        <h3 className="mb-2 mt-5 text-lg font-bold">Показания системы</h3>
        <dl className="space-y-2 break-words text-slate-800">
          <div><dt className="inline font-bold">Сонар: </dt><dd className="inline">
            {simulation.packet === null ? 'Ожидание первого измерения' : simulation.distanceCm < 0
              ? 'Нет эха' : `${simulation.distanceCm} см`}
          </dd></div>
          <div><dt className="inline font-bold">Телефон: </dt><dd className="inline">{phoneStatus}</dd></div>
          <div><dt className="inline font-bold">Вибромотор: </dt><dd className="inline">{motorStatus}</dd></div>
          <div><dt className="inline font-bold">Направление: </dt><dd className="inline">
            {direction}, поворотник {turnSignal}
          </dd></div>
          <div><dt className="inline font-bold">Вход зарядки: </dt><dd className="inline">{chargingStatus}</dd></div>
          <div><dt className="inline font-bold">Пакет Bluetooth: </dt><dd className="inline">
            <code>{simulation.packet ?? 'Ожидание пакета'}</code>
          </dd></div>
        </dl>
        <p role="status" className="sr-only">
          Сонар: {echoStatus}. Телефон: {phoneStatus}. Вибромотор: {motorStatus}. Направление:
          {' '}{direction}, поворотник {turnSignal}. Вход зарядки: {chargingStatus}.
        </p>
      </section>
    </div>
  );
}
