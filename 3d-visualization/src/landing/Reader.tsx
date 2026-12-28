import { useEffect, useRef, useState } from 'react';
import { Pause, Play, SkipBack, SkipForward, Volume2, X } from 'lucide-react';
import type { Language } from '../language';
import { chaptersFor, email } from './chapters';
import { content } from './content';
import en from './audio/en.mp3';
import ru from './audio/ru.mp3';
import ky from './audio/ky.mp3';
import timing from './audio/timing.json';

const tracks = { en, ru, ky };
const labels = {
  en: {
    section: 'Section', speed: 'Speed', play: 'Play', pause: 'Pause', resume: 'Resume', close: 'Close',
    previous: 'Previous section', next: 'Next section', position: 'Position', min: 'min', sec: 'sec',
    retry: 'Try again', error: 'Audio could not load. Check your connection or read the text below.',
    loading: 'Loading audio...', ended: 'End of recording', replay: 'Replay', model: 'Explore the cane in text',
  },
  ru: {
    section: 'Раздел', speed: 'Скорость', play: 'Слушать', pause: 'Пауза', resume: 'Продолжить', close: 'Закрыть',
    previous: 'Предыдущий раздел', next: 'Следующий раздел', position: 'Позиция записи', min: 'мин', sec: 'сек',
    retry: 'Повторить', error: 'Не удалось загрузить звук. Проверьте связь или прочитайте текст ниже.',
    loading: 'Загружаем запись...', ended: 'Запись закончилась', replay: 'Сначала', model: 'Открыть описание деталей трости',
  },
  ky: {
    section: 'Бөлүм', speed: 'Ылдамдык', play: 'Угуу', pause: 'Тыныгуу', resume: 'Улантуу', close: 'Жабуу',
    previous: 'Мурунку бөлүм', next: 'Кийинки бөлүм', position: 'Жазуудагы убакыт', min: 'мүнөт', sec: 'секунд',
    retry: 'Кайра аракет кылуу', error: 'Үн жүктөлгөн жок. Интернетти текшериңиз же төмөнкү текстти окуңуз.',
    loading: 'Үн жүктөлүүдө...', ended: 'Жазуу аяктады', replay: 'Кайра угуу', model: 'Таяктын бөлүктөрү тууралуу окуу',
  },
};

function clock(time: number) {
  return Math.floor(time / 60) + ':' + String(Math.floor(time % 60)).padStart(2, '0');
}

export function Reader({ lang }: { lang: Language }) {
  const t = content[lang];
  const l = labels[lang];
  const chapters = chaptersFor(lang);
  const { starts, duration } = timing[lang];
  const dialog = useRef<HTMLDialogElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);
  const toggle = useRef<HTMLButtonElement>(null);
  const audio = useRef<HTMLAudioElement>(null);
  const pending = useRef<number | null>(null);
  const [time, setTime] = useState(0);
  const [speed, setSpeed] = useState(1);
  const [playing, setPlaying] = useState(false);
  const [status, setStatus] = useState<'loading' | 'error' | 'ended' | null>(null);
  const index = starts.reduce((current, start, i) => time >= start ? i : current, 0);
  const action = playing ? l.pause : status === 'error' ? l.retry : status === 'ended' ? l.replay : time > starts[index] + 0.1 ? l.resume : l.play;

  useEffect(() => {
    const player = audio.current!;
    const pause = () => player.pause();
    window.addEventListener('pagehide', pause);
    return () => {
      window.removeEventListener('pagehide', pause);
      pause();
    };
  }, []);

  function seek(seconds: number) {
    const player = audio.current!;
    setTime(seconds);
    if (status === 'ended') setStatus(null);
    // Selecting a chapter before pressing Play must not start a network request.
    if (!player.readyState || player.error) pending.current = seconds;
    else player.currentTime = seconds;
  }

  function playOrPause() {
    const player = audio.current!;
    if (!player.paused) return player.pause();
    if (status === 'ended') seek(0);
    if (!player.src || player.error) {
      pending.current = time;
      player.src = tracks[lang];
    }
    player.playbackRate = speed;
    setStatus('loading');
    player.play().catch((error: DOMException) => {
      if (error.name !== 'AbortError') {
        setPlaying(false);
        setStatus('error');
      }
    });
  }

  return <>
    <button id="listen" ref={trigger} onClick={() => {
      dialog.current!.showModal();
      toggle.current!.focus();
    }} aria-haspopup="dialog"><Volume2 aria-hidden="true" size={19}/>{t.listen}</button>
    <dialog ref={dialog} className="reader" aria-labelledby="reader-title" onClose={() => {
      audio.current!.pause();
      trigger.current!.focus({ preventScroll: true });
    }}>
      <audio ref={audio} preload="none" onLoadedMetadata={e => {
        const player = e.currentTarget;
        player.playbackRate = speed;
        if (pending.current !== null) {
          player.currentTime = pending.current;
          pending.current = null;
        }
      }} onTimeUpdate={e => {
        const player = e.currentTarget;
        if (pending.current === null && !player.error) setTime(player.currentTime);
      }} onPlay={() => setPlaying(true)} onPlaying={() => setStatus(null)}
        onWaiting={e => { if (!e.currentTarget.paused) setStatus('loading'); }}
        onPause={() => { setPlaying(false); setStatus(s => s === 'loading' ? null : s); }}
        onEnded={() => { setPlaying(false); setStatus('ended'); }}
        onError={() => { setPlaying(false); setStatus('error'); }}/>
      <div className="reader-bar">
        <div className="reader-head"><h2 id="reader-title">{t.listen}</h2>
          <button aria-label={l.close} onClick={() => dialog.current!.close()}><X aria-hidden="true"/></button>
        </div>
        <div className="reader-fields">
          <label>{l.section}
            <select value={index} onChange={e => seek(starts[Number(e.target.value)])}>
              {chapters.map(([heading], i) => <option key={heading} value={i}>{i+1}. {heading}</option>)}
            </select>
          </label>
          <label>{l.speed}
            <select value={speed} onChange={e => {
              const rate = Number(e.target.value);
              audio.current!.playbackRate = rate;
              setSpeed(rate);
            }}>
              {[0.75, 1, 1.25, 1.5, 1.75, 2].map(rate => <option key={rate} value={rate}>{rate}×</option>)}
            </select>
          </label>
        </div>
        <div className="reader-progress">
          <span aria-hidden="true">{clock(time)}</span>
          <input type="range" aria-label={l.position} min="0" max={Math.floor(duration)} value={Math.floor(time)}
            aria-valuetext={Math.floor(time/60)+' '+l.min+' '+Math.floor(time%60)+' '+l.sec}
            onChange={e => seek(e.target.valueAsNumber)}/>
          <span aria-hidden="true">{clock(duration)}</span>
        </div>
        <div className="reader-controls">
          <button aria-label={l.previous} disabled={index === 0} onClick={() => seek(starts[index-1])}><SkipBack aria-hidden="true"/></button>
          <button ref={toggle} className="cta" onClick={playOrPause}>
            {playing ? <Pause aria-hidden="true"/> : <Play aria-hidden="true"/>}{action}
          </button>
          <button aria-label={l.next} disabled={index === starts.length-1} onClick={() => seek(starts[index+1])}><SkipForward aria-hidden="true"/></button>
        </div>
        <p role="status">{status && l[status]}</p>
      </div>
      <article key={index}><h3>{chapters[index][0]}</h3>
        {index === chapters.length-1 ? <>
          <p>{t.ask}</p><p>{t.partners}</p>
          <a href={'mailto:'+email}>{email}</a>
          <a href="tel:+996999001911">+996 999 001 911</a>
          <a href="https://t.me/utoopiai">Telegram @utoopiai</a>
          <a href="./Argus-Flyer.pdf">{t.flyer}</a>
          <a href="./Argus-Pitch.pdf">{t.deck}</a>
        </> : chapters[index].slice(1).map((text,i) => <p key={i}>{text}</p>)}
        {index === 2 && <a href={`?view=accessible&lang=${lang}`}>{l.model}</a>}
      </article>
    </dialog>
  </>;
}
