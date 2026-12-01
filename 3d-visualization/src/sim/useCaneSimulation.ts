import { useCallback, useEffect, useRef, useState } from 'react';
import { CaneSimulator, type SensorInputs } from './telemetry';

export function useCaneSimulation() {
  const model = useRef<CaneSimulator | null>(null);
  const [snapshot, setSnapshot] = useState(() => new CaneSimulator().snapshot());
  const lastSnapshot = useRef(snapshot);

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
    model.current?.updateInputs(inputs, performance.now());
    publish();
  }, [publish]);

  return [snapshot, updateInputs] as const;
}
