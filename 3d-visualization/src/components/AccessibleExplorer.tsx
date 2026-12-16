import type { MouseEvent } from 'react';
import { componentsFor } from '../data/components';
import type { Language } from '../language';
import { twinCopy } from './twinCopy';
import {
  MAX_DISTANCE_CM,
  MIN_DISTANCE_CM,
  type CaneSimulation,
  type SensorInputs,
} from '../sim/telemetry';

interface AccessibleExplorerProps {
  language: Language;
  simulation: CaneSimulation;
  onChangeSensors: (inputs: Partial<SensorInputs>) => void;
  distance: number;
  noEcho: boolean;
  charging: boolean;
}

// Keep the parent page's #twin history entry when navigating inside the modal.
function focusSection(event: MouseEvent<HTMLAnchorElement>) {
  if (!event.currentTarget.closest('dialog')) return;
  event.preventDefault();
  const section = document.getElementById(event.currentTarget.hash.slice(1));
  section?.focus({ preventScroll: true });
  section?.scrollIntoView();
}

export function AccessibleExplorer({
  language,
  simulation,
  onChangeSensors,
  distance,
  noEcho,
  charging,
}: AccessibleExplorerProps) {
  const t = twinCopy[language];
  const direction = t[simulation.direction].toLocaleLowerCase(language);
  const turnSignal = simulation.direction === 'left' ? 'D2'
    : simulation.direction === 'right' ? 'D3' : t.off;

  const phoneStatus = simulation.phoneP1 ? t.stopObstacle : t.warningInactive;
  const motorStatus = simulation.chargingPulse ? t.doubleChargingPulse
    : simulation.sonarPauseMs > 0 ? t.obstaclePulses : t.motorOff;
  const chargingStatus = simulation.charging ? t.confirmed : t.inactive;
  const echoStatus = simulation.packet === null ? t.waitingMeasurement
    : simulation.distanceCm < 0 ? t.noEcho : t.echoReceived;

  return (
    <div className="mx-auto w-full max-w-3xl space-y-8 px-4 pb-12 sm:px-8">
      <nav aria-label={t.accessibleSections} className="flex flex-wrap gap-x-6 gap-y-2">
        <a className="inline-flex min-h-11 items-center font-semibold text-brand underline underline-offset-4" onClick={focusSection} href="#argus-nodes">{t.caneComponents}</a>
        <a className="inline-flex min-h-11 items-center font-semibold text-brand underline underline-offset-4" onClick={focusSection} href="#argus-simulation">{t.simulator}</a>
      </nav>

      <section aria-labelledby="argus-nodes">
        <h2 id="argus-nodes" tabIndex={-1} className="mb-3 text-2xl font-bold">{t.caneComponents}</h2>
        <p className="mb-4 text-slate-800">
          {t.accessibleOverview}
        </p>
        <div className="argus-surface divide-y divide-slate-300 rounded-2xl px-4">
          {componentsFor(language).map((component) => (
            <details key={component.id}>
              <summary className="min-h-12 cursor-pointer py-3 font-semibold">{component.name}</summary>
              <div className="space-y-3 pb-5 text-slate-800">
                <p>{component.purpose}</p>
                <dl className="space-y-3">
                  <div><dt className="font-bold">{t.location}</dt><dd>{component.locationLabel}</dd></div>
                  <div><dt className="font-bold">{t.powerSpecs}</dt><dd>{component.powerAndSpec}</dd></div>
                  <div><dt className="font-bold">{t.systemRole}</dt><dd>{component.systemRole}</dd></div>
                </dl>
                <h3 className="font-bold">{t.connections}</h3>
                <ul className="list-disc space-y-1 pl-6">
                  {component.pinout.map(({ pin, signal }) => <li key={pin + signal}>{pin} - {signal}</li>)}
                </ul>
              </div>
            </details>
          ))}
        </div>
      </section>

      <section aria-labelledby="argus-simulation">
        <h2 id="argus-simulation" tabIndex={-1} className="mb-3 text-2xl font-bold">{t.sensorSimulator}</h2>
        <p className="mb-4 text-slate-800">
          {t.accessibleThresholds}
        </p>
        <fieldset className="space-y-3 rounded-xl border border-slate-400 bg-white p-4">
          <legend className="px-1 font-bold">{t.sensorInputs}</legend>
          <label className="block font-semibold" htmlFor="accessible-distance">{t.obstacleDistance}</label>
          <input
            id="accessible-distance"
            className="block min-h-11 w-full accent-slate-900"
            type="range"
            min={MIN_DISTANCE_CM}
            max={MAX_DISTANCE_CM}
            value={distance}
            aria-valuetext={`${distance} ${t.cm}`}
            disabled={noEcho}
            onChange={(event) => {
              onChangeSensors({ distanceCm: Number(event.target.value) });
            }}
          />
          <label className="flex min-h-11 items-center gap-3">
            <input className="h-5 w-5 accent-slate-900" type="checkbox" checked={noEcho} onChange={(event) => {
              onChangeSensors({ distanceCm: event.target.checked ? -1 : distance });
            }} />
            {t.sonarNoEcho}
          </label>
          <label htmlFor="accessible-tilt" className="block font-semibold">{t.tiltPresets}</label>
          <select id="accessible-tilt" className="min-h-11 w-full rounded-md border border-slate-500 bg-white px-3 sm:w-auto"
            value={simulation.angleDeg} onChange={(event) => onChangeSensors({ angleDeg: Number(event.target.value) })}>
            <option value={-25}>{t.tiltLeft}</option>
            <option value={0}>{t.tiltCenter}</option>
            <option value={25}>{t.tiltRight}</option>
            {![-25, 0, 25].includes(simulation.angleDeg) && (
              <option value={simulation.angleDeg}>{simulation.angleDeg}°</option>
            )}
          </select>
          <label className="block font-semibold" htmlFor="accessible-angle">{t.exactTilt}</label>
          <input id="accessible-angle" className="block min-h-11 w-full accent-slate-900"
            type="range" min={-45} max={45} value={simulation.angleDeg}
            aria-valuetext={`${simulation.angleDeg}°`}
            onChange={(event) => onChangeSensors({ angleDeg: Number(event.target.value) })} />
          <label className="flex min-h-11 items-center gap-3">
            <input className="h-5 w-5 accent-slate-900" type="checkbox" checked={charging}
              onChange={(event) => onChangeSensors({ chargingAdc: event.target.checked ? 1023 : 0 })} />
            {t.simulateBenchCharging}
          </label>
        </fieldset>
        <fieldset className="mt-4">
          <legend className="mb-2 font-bold">{t.distancePresets}</legend>
          <div className="flex flex-wrap gap-2">
            {[70, 55, 45, 50, 105].map((value) => (
              <button key={value} type="button" aria-pressed={!noEcho && distance === value}
                className="min-h-11 rounded-md border border-slate-500 bg-white px-3 font-semibold aria-pressed:bg-slate-900 aria-pressed:text-white"
                onClick={() => onChangeSensors({ distanceCm: value, chargingAdc: 0 })}>
                {value} {t.cm}
              </button>
            ))}
          </div>
        </fieldset>

        <h3 className="mb-2 mt-5 text-lg font-bold">{t.systemReadings}</h3>
        <dl className="space-y-2 break-words text-slate-800">
          <div><dt className="inline font-bold">{t.sonar}: </dt><dd className="inline">
            {simulation.packet === null ? t.waitingFirstMeasurement : simulation.distanceCm < 0
              ? t.noEcho : `${simulation.distanceCm} ${t.cm}`}
          </dd></div>
          <div><dt className="inline font-bold">{t.phone}: </dt><dd className="inline">{phoneStatus}</dd></div>
          <div><dt className="inline font-bold">{t.motor}: </dt><dd className="inline">{motorStatus}</dd></div>
          <div><dt className="inline font-bold">{t.direction}: </dt><dd className="inline">
            {direction}, {t.turnSignal} {turnSignal}
          </dd></div>
          <div><dt className="inline font-bold">{t.chargeInput}: </dt><dd className="inline">{chargingStatus}</dd></div>
          <div><dt className="inline font-bold">{t.bluetoothPacket}: </dt><dd className="inline">
            <code>{simulation.packet ?? t.awaitingPacket}</code>
          </dd></div>
        </dl>
        <p role="status" className="sr-only">
          {t.sonar}: {echoStatus}. {t.phone}: {phoneStatus}. {t.motor}: {motorStatus}. {t.direction}:{' '}
          {direction}, {t.turnSignal} {turnSignal}. {t.chargeInput}: {chargingStatus}.
        </p>
      </section>
    </div>
  );
}
