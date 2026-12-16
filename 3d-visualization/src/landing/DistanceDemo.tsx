import { useEffect, useRef, useState, type CSSProperties, type PointerEvent } from 'react';
import { Play, Square, Vibrate, Volume2 } from 'lucide-react';
import { sonarPauseMs } from '../sim/telemetry';
import type { Copy } from './content';
import './sonar.css';

const stops = [70, 55, 45];
const near = 5;
const far = 120;
const sensorX = 108;
const start = 158;
const travel = 276;
const width = 500;

function EchoScene({ cm, select }: { cm: number; select: (cm: number) => void }) {
  const x = start + travel * (cm - near) / (far - near);
  const [dragging, drag] = useState(false);

  function move(event: PointerEvent<SVGSVGElement>) {
    if (!event.currentTarget.hasPointerCapture(event.pointerId)) return;
    const rect = event.currentTarget.getBoundingClientRect();
    const position = width * (event.clientX - rect.left) / rect.width;
    const ratio = Math.max(0, Math.min(1, (position - start - 19) / travel));
    select(Math.round(near + ratio * (far - near)));
  }

  // The range control below offers the same adjustment with a keyboard.
  return <svg viewBox="0 0 500 175" className="echo-scene" aria-hidden="true"
    data-drag={dragging} style={{ '--echo-distance': x - sensorX } as CSSProperties}
    onPointerDown={event => {
      if (!event.isPrimary || event.button !== 0) return;
      event.currentTarget.setPointerCapture(event.pointerId);
      drag(true);
      move(event);
    }}
    onPointerMove={move} onLostPointerCapture={() => drag(false)}>
    <defs>
      <linearGradient id="shaft" x1="0" x2="0" y1="0" y2="1">
        <stop stopColor="#90b2cf"/><stop offset=".26" stopColor="#fff"/>
        <stop offset=".57" stopColor="#e6f2ff"/><stop offset="1" stopColor="#7295b4"/>
      </linearGradient>
      <linearGradient id="housing" x1="0" x2=".2" y1="0" y2="1">
        <stop stopColor="#31567a"/><stop offset="1" stopColor="#061c34"/>
      </linearGradient>
      <pattern id="scale" width="25" height="12" patternUnits="userSpaceOnUse">
        <path d="M0 0V10 M12.5 0V5" stroke="#7a9bb7" strokeWidth="1.5"/>
      </pattern>
    </defs>
    <path d="M0 148H500" stroke="#94b8d6"/>
    <path d="M0 149H500V166H0Z" fill="url(#scale)" transform="translate(0 -1)"/>
    <ellipse cx="118" cy="147" rx="44" ry="3" fill="#16436c" opacity=".13"/>
    <g transform="translate(119 141) rotate(49)">
      <rect x="-210" y="-7" width="206" height="14" fill="url(#shaft)" stroke="#87a9ce"/>
      <path d="M-34-7H-3Q8-7 8 0T-3 7H-34Z" fill="url(#housing)"/>
      <rect x="-32" y="-7" width="4" height="14" fill="#2576bd"/>
      <rect x="-105" y="-10" width="54" height="20" rx="4" fill="url(#housing)"/>
      <path d="M-97-10V10M-58-10V10" stroke="#477396" strokeWidth="2"/>
    </g>
    <rect x="62" y="68" width="41" height="34" rx="8" fill="url(#housing)"/>
    <rect x="98" y="73" width="10" height="24" rx="3" fill="#5c83a7"/>
    <rect x="104" y="75" width="5" height="20" rx="2" fill="#0c315a"/>
    <circle cx="86" cy="85" r="4" fill="#68c7ff"/>
    <g transform="translate(108 85)">
      <path className="echo-field" d="M0 -5L1 -40V40L0 5Z" style={{ transform: "scaleX(var(--echo-distance))" }} fill="currentColor" opacity=".11"/>
      <line x2="1" style={{ transform: "scaleX(var(--echo-distance))" }} vectorEffect="non-scaling-stroke" stroke="currentColor" strokeDasharray="4 5" opacity=".55"/>
      <g className="signal" stroke="currentColor" strokeLinecap="round" fill="none">
        {[0.24,0.5,0.76].map((fraction, i) => <path key={i} strokeWidth="2.6" opacity={1-i*.23}
          style={{ transform: `translateX(calc(var(--flight) * ${fraction})) scale(${.55+i*.3})` }} d="M-5-19Q6 0-5 19"/>)}
        <path key={cm} className="pulse" d="M-5-19Q6 0-5 19" strokeWidth="4"/>
      </g>
      <g className="barrier">
        <ellipse cy="62" cx="15" rx="32" ry="3" fill="#143a63" opacity=".15"/>
        <path d="M0-57L12-65H38L26-57Z" fill="#75afe0"/>
        <path d="M26-57L38-65V55L26 63Z" fill="#0b3764"/>
        <path d="M0-57H26V63H0Z" fill="currentColor"/>
        <path d="M10-6V12M16-6V12" stroke="white" strokeWidth="2.5" strokeLinecap="round"/>
        <path d="M-10 4H-28L-22-2M-28 4L-22 10M45 4H62L56-2M62 4L56 10" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinejoin="round" transform="translate(0 -40)"/>
      </g>
    </g>
  </svg>;
}

export function DistanceDemo({ t, cm, set }: { t: Copy; cm: number; set: (cm: number) => void }) {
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

  return <div className="test-panel" ref={panel} data-warning={warning} data-buzz={pause > 0}>
    <div className="panel-top">
      <button className="demo-play" onClick={() => {
        if (!playing) set(stops[0]);
        setStep(playing ? null : 0);
      }}>{playing ? <Square/> : <Play/>}{playing ? t.stop : t.play}</button>
      <b>{cm} {t.unit}</b>
    </div>
    <EchoScene cm={cm} select={select}/>
    <label htmlFor="distance">{t.range}</label>
    <input type="range" min={near} max={far} id="distance" value={cm} aria-valuetext={cm+' '+t.unit}
      onChange={e => select(e.target.valueAsNumber)}/>
    <div className="presets">{stops.map(d => <button key={d} aria-pressed={cm === d}
      onClick={() => select(d)}>{d} {t.unit}</button>)}</div>
    <div aria-live="polite" aria-atomic="true">
      <p><Vibrate key={cm} style={{ animationDuration: Math.max(350, pause + 120) + 'ms' }}/>{t.motor}<b>{pause > 0 ? t.on : t.off}</b></p>
      <p><Volume2/>{t.audio}<b>{warning ? t.warn : t.route}</b></p>
    </div>
    <small>{t.note}</small>
  </div>;
}
