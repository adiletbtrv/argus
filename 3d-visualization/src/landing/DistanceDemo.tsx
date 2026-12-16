import { useEffect, useRef, useState, type CSSProperties } from 'react';
import { Play, Square, Vibrate, Volume2 } from 'lucide-react';
import { sonarPauseMs } from '../sim/telemetry';
import type { Copy } from './content';
import { EchoScene, near, far } from './EchoScene';
import './sonar.css';

const stops = [70, 55, 45];
export function DistanceDemo({ t, cm, set, motion, toggle }: { motion: boolean; toggle: () => void; t: Copy; cm: number; set: (cm: number) => void }) {
  const [step, setStep] = useState<number | null>(null);
  const panel = useRef<HTMLDivElement>(null);
  const pause = sonarPauseMs(cm);
  const warning = cm < 60;
  const playing = step !== null;

  useEffect(() => {
    const node = panel.current!;
    const stop = () => setStep(null);
    const observer = new IntersectionObserver(([entry]) => {
      node.classList.toggle('in-view', entry.isIntersecting);
      if (!entry.isIntersecting) stop();
    });
    const stopOnViewer = (event: FocusEvent) => {
      if (event.target instanceof Element && event.target.closest('dialog')) stop();
    };
    observer.observe(node);
    document.addEventListener('focusin', stopOnViewer);
    document.addEventListener('visibilitychange', stop);
    window.addEventListener('hashchange', stop);
    return () => {
      observer.disconnect();
      document.removeEventListener('focusin', stopOnViewer);
      document.removeEventListener('visibilitychange', stop);
      window.removeEventListener('hashchange', stop);
    };
  }, []);

  // Start the first outgoing pulse with the demo, regardless of the idle loop phase.
  useEffect(() => {
    if (!playing) return;
    panel.current?.querySelectorAll('.front, .reflection, .returning, .catch').forEach(node => {
      node.getAnimations().forEach(animation => { animation.currentTime = 0; });
    });
  }, [playing]);

  useEffect(() => {
    if (step === null) return;
    const timer = window.setTimeout(() => {
      const next = step + 1;
      if (next < stops.length) set(stops[next]);
      setStep(next < stops.length ? next : null);
    }, 1750);
    return () => window.clearTimeout(timer);
  }, [step, set]);

  function select(distance: number) {
    setStep(null);
    set(distance);
  }

  const ratio = (cm - near) / (far - near);
  return <div className="test-panel" ref={panel} data-playing={playing} data-warning={warning} data-buzz={pause > 0}>
    <div className="wrap studio">
      <EchoScene cm={cm} select={select}/>
      <div className="readout">
        <h2>{t.title}</h2>
        <div className="measurement" aria-hidden="true">
          <strong>{cm}</strong> {t.unit}
        </div>
        <div className="channels" aria-live="polite" aria-atomic="true">
          <p><Volume2/>{t.audio}<b key={t.audio+warning}>{warning ? t.warn : t.route}</b></p>
          <p><Vibrate style={{ animationDuration: Math.max(350, pause + 120) + 'ms' }}/>{t.motor}<b key={t.motor+(pause>0)}>{pause > 0 ? t.on : t.off}</b></p>
        </div>
      </div>
      <div className="transport">
        <button className="demo-play" onClick={() => {
          if (!playing) set(stops[0]);
          setStep(playing ? null : 0);
        }}>{playing ? <Square/> : <Play/>}{playing ? t.stop : t.play}</button>
        <div className="scrub" style={{'--position':ratio * 100+'%'} as CSSProperties}>
          <label htmlFor="distance">{t.range}</label>
          <input type="range" min={near} max={far} id="distance" value={cm} aria-valuetext={cm+' '+t.unit}
            onChange={e => select(e.target.valueAsNumber)}/>
        </div>
        <div className="presets">{stops.map(d => <button key={d} aria-pressed={cm === d}
          onClick={() => select(d)}>{d} {t.unit}</button>)}</div>
      </div>
      <div className="studio-note">
        <small>{t.demo}. {t.note}</small>
        <button className="motion-control" role="switch" aria-checked={motion} onClick={toggle}>
          {t.motion}<span/>
        </button>
      </div>
    </div>
  </div>;
}
