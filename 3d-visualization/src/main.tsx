import { Component, lazy, Suspense, useEffect, useRef, useState, type ReactNode } from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';
import { getLanguage, type Language, type LanguageControls } from './language';
import { Landing } from './landing/Landing';
import { content } from './landing/content';

const Twin = lazy(() => import('./App'));

const query = new URLSearchParams(location.search);
const standalone = document.documentElement.hasAttribute('data-twin') ||
  ['demo', 'mode', 'prototype', 'twin', 'view', 'perf'].some(key => query.has(key));

document.documentElement.classList.toggle('site', !standalone);

class ViewerBoundary extends Component<{ children: ReactNode; copy: typeof content[Language]; close?: () => void }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    if (!this.state.failed) return this.props.children;
    const { copy, close } = this.props;
    return <div className="viewer-status" role="alert">{copy.fail}
      {close && <button onClick={close}>{copy.back}</button>}
    </div>;
  }
}

function Viewer({ close, distance, language, onLanguageChange }: LanguageControls & { close?: () => void; distance?: number }) {
  const t = content[language];
  return <ViewerBoundary copy={t} close={close}>
    <Suspense fallback={<div className="viewer-status" role="status">{t.loading}...</div>}>
      <Twin onClose={close} initialDistance={distance} language={language} onLanguageChange={onLanguageChange} />
    </Suspense>
  </ViewerBoundary>;
}

function Site({ language, onLanguageChange }: LanguageControls) {
  const [active, setActive] = useState(location.hash === '#twin');
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const sync = () => setActive(location.hash === '#twin');
    window.addEventListener('hashchange', sync);
    window.addEventListener('popstate', sync);
    if (!active && location.hash) document.getElementById(location.hash.slice(1))?.scrollIntoView({ behavior: 'instant' });
    return () => {
      window.removeEventListener('hashchange', sync);
      window.removeEventListener('popstate', sync);
    };
  }, []);
  useEffect(() => {
    document.documentElement.classList.toggle('viewing', active);
    if (active) dialog.current?.showModal();
    else dialog.current?.close();
  }, [active]);

  function close() {
    if (history.state?.fromLanding) history.back();
    else {
      history.replaceState(null, '', location.href.split('#')[0]);
      setActive(false);
    }
  }

  return <>
    <Landing language={language} onLanguageChange={onLanguageChange} open={distance => {
      history.pushState({ fromLanding: true, distance }, '', '#twin');
      setActive(true);
    }} />
    <dialog ref={dialog} aria-label={content[language].twinTitle} className="viewer" onCancel={e => {
      e.preventDefault();
      close();
    }}>{active && <Viewer close={close} distance={history.state?.distance} language={language} onLanguageChange={onLanguageChange} />}</dialog>
  </>;
}

function Root() {
  const [language, setLanguage] = useState(() => getLanguage(location.search, document.documentElement.lang));
  const t = content[language];

  useEffect(() => {
    document.documentElement.lang = language;
    document.title = `Argus ${t.productName} - ${t.title}`;
    document.querySelector('meta[name="description"]')?.setAttribute('content', t.intro);
  }, [language, t]);

  function writeLanguage(next: Language) {
    const url = new URL(location.href);
    url.searchParams.set('lang', next);
    history.replaceState(history.state, '', url);
  }

  useEffect(() => {
    if (!new URLSearchParams(location.search).has('lang')) return;
    const preserveLanguage = () => writeLanguage(language);
    window.addEventListener('popstate', preserveLanguage);
    return () => window.removeEventListener('popstate', preserveLanguage);
  }, [language]);

  function selectLanguage(next: Language) {
    if (location.protocol !== 'file:') writeLanguage(next);
    setLanguage(next);
  }

  return standalone
    ? <Viewer language={language} onLanguageChange={selectLanguage} />
    : <Site language={language} onLanguageChange={selectLanguage} />;
}

createRoot(document.getElementById('root')!).render(<Root />);
