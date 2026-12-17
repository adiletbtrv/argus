import { useRef, useState, type CSSProperties, type PointerEvent } from 'react';
import probe from './probe.webp';

const source = 343;
const start = 485;
const travel = 353;
const radius = 68;
export const near = 5;
export const far = 120;

const cylinder = 'M0 73h136v505c0 24-136 24-136 0Z';

function Bollard() {
  return <g className="bollard">
    <defs>
      <linearGradient id="graphite">
        <stop stopColor="#96bddd"/><stop offset=".03" stopColor="#465b76"/>
        <stop offset=".17" stopColor="#2e4258"/><stop offset=".42" stopColor="#16283b"/>
        <stop offset=".8" stopColor="#081526"/><stop offset=".965" stopColor="#15283e"/><stop offset="1" stopColor="#456784"/>
      </linearGradient>
      <linearGradient id="cap" x2=".4" y2="1">
        <stop stopColor="#88a3be"/><stop offset="1" stopColor="#23354c"/>
      </linearGradient>
      <linearGradient id="reflector">
        <stop stopColor="#f4fbff"/><stop offset=".14" stopColor="#c1d7e9"/>
        <stop offset=".68" stopColor="#50667e"/><stop offset="1" stopColor="#223948"/>
      </linearGradient>
      <pattern id="flutes" width="5" height="8" patternUnits="userSpaceOnUse">
        <path stroke="#030e1a" strokeWidth="2" d="M1 0v8"/><path stroke="#fff" strokeOpacity=".15" d="M3 0v8"/>
      </pattern>
      {/* The light falls to zero before the rim, centered at the sensor's height. */}
      <radialGradient id="bounce" gradientUnits="userSpaceOnUse" cx="0" cy="0" r="1"
        gradientTransform="translate(0 244) scale(106 168)">
        <stop stopColor="currentColor"/><stop offset=".48" stopColor="currentColor" stopOpacity=".52"/>
        <stop offset="1" stopColor="currentColor" stopOpacity="0"/>
      </radialGradient>
    </defs>
    <ellipse cx="77" cy="589" rx="132" ry="21" fill="url(#footprint)"/>
    <path fill="url(#graphite)" d={cylinder}/>
    <path fill="url(#flutes)" opacity=".46" d="M1 168c0 21 134 21 134 0v389c0 21-134 21-134 0Z"/>
    <path d="M0 558c0 22 136 22 136 0M0 166c0 22 136 22 136 0M0 92c0 22 136 22 136 0" fill="none" stroke="#050f1d" strokeWidth="3"/>
    <path fill="url(#reflector)" d="M0 110c0 21 136 21 136 0v34c0 21-136 21-136 0Z"/>
    <ellipse cx="68" cy="73" rx="68" ry="15" fill="url(#cap)" stroke="#8499ae" strokeWidth="1.5"/>
    <ellipse cx="68" cy="73" rx="60" ry="11" fill="none" stroke="#26384b"/>
    <path fill="url(#bounce)" opacity=".32" d={cylinder}/>
  </g>;
}

// Coordinates follow the projected transducers in the studio render of the Twin.
export function EchoScene({ cm, select }: { cm: number; select: (cm: number) => void }) {
  const x = start + travel * (cm - near) / (far - near);
  const [dragging, drag] = useState(false);
  const offset = useRef(radius);
  function move(event: PointerEvent<HTMLDivElement>) {
    if (!event.currentTarget.hasPointerCapture(event.pointerId)) return;
    const rect = event.currentTarget.getBoundingClientRect();
    const position = 1000 * (event.clientX - rect.left) / rect.width;
    if (event.type === 'pointerdown') {
      offset.current = position >= x && position <= x + 2 * radius ? position - x : radius;
    }
    const ratio = Math.max(0, Math.min(1, (position - start - offset.current) / travel));
    select(Math.round(near + ratio * (far - near)));
  }
  return <div className="echo-scene" aria-hidden="true"
    data-drag={dragging} style={{
      '--flight': (x - source) + 'px',
      '--pulse-offset': (x - source - 30) / 48 * 100 + '%',
      '--impact': x / 10 + '%',
    } as CSSProperties}
    onPointerDown={event => {
      if (!event.isPrimary || event.button !== 0) return;
      event.currentTarget.setPointerCapture(event.pointerId);
      drag(true);
      move(event);
    }} onPointerMove={move} onLostPointerCapture={() => drag(false)}>
    <svg viewBox="0 0 1000 655">
      <defs>
        <radialGradient id="footprint">
          <stop stopColor="#000912"/><stop offset="1" stopColor="#000912" stopOpacity="0"/>
        </radialGradient>
        <linearGradient id="crest" x2="0" y2="1">
          <stop stopColor="#ebf8ff"/><stop offset=".4" stopColor="#48c4ff"/>
          <stop offset=".82" stopColor="#3597ff"/><stop offset="1" stopColor="#d1f6ff"/>
        </linearGradient>
        <radialGradient id="light">
          <stop stopColor="#149eff" stopOpacity=".32"/><stop offset="1" stopColor="#149eff" stopOpacity="0"/>
        </radialGradient>
      </defs>
      <ellipse cx="419" cy="591" rx="129" ry="18" fill="url(#footprint)"/>
      <image href={probe} x="-55" y="-5" width="620" height="620"/>
      <g transform="translate(343 244)">
        <ellipse cx="34" rx="114" ry="83" fill="url(#light)"/>
        <g fill="none" stroke="url(#crest)">
          <g className="guide">{[.13,.32,.56,.86].map((p,i) =>
            <ellipse key={p} rx={13+i*7} ry={42+i*27} opacity={.88-i*.105}
              strokeWidth={3.3-i*.32} style={{transform:'translateX(calc(var(--flight) * '+p+'))'}}/>)}</g>
        </g>
        <g transform="translate(0 -244)"><Bollard/></g>
      </g>
    </svg>
    {/* Independent layers keep moving rings from repainting the entire SVG. */}
    <div className="pulses">
      <i className="front"/><i className="front"/><i className="front"/>
      <i className="returning"/>
      <span className="reflection"/><span className="catch"/>
    </div>
  </div>;
}
