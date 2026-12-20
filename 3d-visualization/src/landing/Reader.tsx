import { useEffect, useRef, useState } from 'react';
import { Play, Square, Volume2, X } from 'lucide-react';
import type { Language } from '../language';

const labels = {
  en: ['Reading mode', 'Section', 'Read from here', 'Stop', 'Close', 'Voice unavailable for this language. Read the text below with your screen reader.'],
  ru: ['Режим чтения', 'Раздел', 'Читать отсюда', 'Остановить', 'Закрыть', 'Озвучка на этом языке недоступна. Текст ниже можно прочитать экранным диктором.'],
  ky: ['Окуу режими', 'Бөлүм', 'Ушул жерден окуу', 'Токтотуу', 'Жабуу', 'Бул тилде үн жеткиликсиз. Төмөнкү текстти экран окугуч менен окусаңыз болот.'],
};

export function Reader({ lang, chapters }: { lang: Language; chapters: string[][] }) {
  const [title, section, read, stopLabel, close, fallback] = labels[lang];
  const dialog = useRef<HTMLDialogElement>(null);
  const current = useRef<SpeechSynthesisUtterance | null>(null);
  const [index, select] = useState(0);
  const [active, setActive] = useState(false);
  const [error, setError] = useState(false);

  function cancel() {
    if (!current.current) return;
    current.current = null;
    window.speechSynthesis.cancel();
  }
  useEffect(() => {
    const leave = () => { cancel(); setActive(false); };
    window.addEventListener('pagehide', leave);
    return () => { window.removeEventListener('pagehide', leave); cancel(); };
  }, []);

  function stop() {
    cancel();
    setActive(false);
  }

  function play() {
    const engine = window.speechSynthesis;
    if (!engine || !window.SpeechSynthesisUtterance) return setError(true);
    const voices = engine.getVoices();
    const voice = voices.find(v => v.lang.toLowerCase().split(/[-_]/)[0] === lang);
    if (voices.length && !voice) return setError(true);
    setError(false);
    setActive(true);
    const queue = chapters.slice(index).flatMap((chapter, i) =>
      chapter.flatMap(text => (text.split(/(?<=[.!?])\s+/) || [text])
        .map(sentence => ({ sentence, chapter: index + i }))));
    function next() {
      const item = queue.shift();
      if (!item) { current.current = null; setActive(false); return; }
      select(item.chapter);
      const utterance = new SpeechSynthesisUtterance(item.sentence);
      current.current = utterance;
      utterance.lang = voice?.lang ?? { en: 'en-US', ru: 'ru-RU', ky: 'ky-KG' }[lang];
      if (voice) utterance.voice = voice;
      utterance.onend = () => { if (current.current === utterance) next(); };
      utterance.onerror = () => {
        if (current.current !== utterance) return;
        current.current = null;
        setActive(false);
        setError(true);
      };
      engine.speak(utterance);
    }
    next();
  }

  return <>
    <button onClick={() => dialog.current?.showModal()} aria-haspopup="dialog"><Volume2 aria-hidden="true" size={19}/>{title}</button>
    <dialog ref={dialog} className="reader" aria-labelledby="reader-title" onClose={stop}>
      <div className="reader-bar">
        <div><h2 id="reader-title">{title}</h2>
          <button aria-label={close} onClick={() => dialog.current?.close()}><X/></button>
        </div>
        <label>{section}
          <select value={index} onChange={e => { stop(); select(Number(e.target.value)); }}>
            {chapters.map(([heading], i) => <option key={heading} value={i}>{heading}</option>)}
          </select>
        </label>
        <button className="cta" onClick={active ? stop : play}>{active ? <Square/> : <Play/>}{active ? stopLabel : read}</button>
        <p role="status">{error && fallback}</p>
      </div>
      <article key={index}><h3>{chapters[index][0]}</h3>
        {chapters[index].slice(1).map((text,i) => <p key={i}>{text}</p>)}
      </article>
    </dialog>
  </>;
}

