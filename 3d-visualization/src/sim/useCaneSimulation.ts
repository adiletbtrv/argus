import { useCallback, useEffect, useRef, useState } from 'react';
import { CaneSimulator, DEFAULT_SENSOR_INPUTS, type SensorInputs } from './telemetry';

export function useCaneSimulation(initialDistance = DEFAULT_SENSOR_INPUTS.distanceCm) {
  const model = useRef<CaneSimulator | null>(null);
  const [snapshot, setSnapshot] = useState(() => new CaneSimulator().snapshot());
  const lastSnapshot = useRef(snapshot);
  const [controls, setControls] = useState({
    distance: initialDistance,
    noEcho: false,
    charging: false,
  });

  const publish = useCallback(() => {
    const next = model.current?.advance(performance.now());
    if (next && (Object.keys(next) as (keyof typeof next)[]).some(
      (field) => next[field] !== lastSnapshot.current[field],
    )) {
      lastSnapshot.current = next;
      setSnapshot(next);
    }
  }, []);

  useEffect(() => {
    model.current = new CaneSimulator(performance.now());
    const timer = window.setInterval(publish, 10);
    return () => window.clearInterval(timer);
  }, [publish]);

  const updateInputs = useCallback((inputs: Partial<SensorInputs>) => {
    setControls((previous) => ({
      distance: inputs.distanceCm === undefined || inputs.distanceCm < 0
        ? previous.distance : inputs.distanceCm,
      noEcho: inputs.distanceCm === undefined ? previous.noEcho : inputs.distanceCm < 0,
      charging: inputs.chargingAdc === undefined ? previous.charging : inputs.chargingAdc > 512,
    }));
    model.current?.updateInputs(inputs, performance.now());
    publish();
  }, [publish]);

  return [snapshot, updateInputs, controls] as const;
}
