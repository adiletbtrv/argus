import { Component, lazy, Suspense, useEffect, useRef, useState, type ReactNode } from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';
import { getLanguage } from './language';
import { Landing } from './landing/Landing';
import { content } from './landing/content';

const Twin = lazy(() => import('./App'));
const lang = getLanguage();
const t = content[lang];
document.documentElement.lang = lang;
document.title = 'Argus Smart Cane - ' + t.title;
document.querySelector('meta[name="description"]')?.setAttribute('content', t.intro);

const query = new URLSearchParams(location.search);
const standalone = document.documentElement.hasAttribute('data-twin') ||
  ['demo', 'mode', 'prototype', 'twin', 'view', 'perf'].some(key => query.has(key));

document.documentElement.classList.toggle('site', !standalone);

class ViewerBoundary extends Component<{ children: ReactNode; close?: () => void }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    if (!this.state.failed) return this.props.children;
    return <div className="viewer-status" role="alert">{t.fail}
      {this.props.close && <button onClick={this.props.close}>{t.back}</button>}
    </div>;
  }
}

function Viewer({ close, distance }: { close?: () => void; distance?: number }) {
  return <ViewerBoundary close={close}>
    <Suspense fallback={<div className="viewer-status" role="status">{t.loading}...</div>}>
      <Twin onClose={close} initialDistance={distance} />
    </Suspense>
  </ViewerBoundary>;
}

function Site() {
  const [active, setActive] = useState(location.hash === '#twin');
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const sync = () => setActive(location.hash === '#twin');
    window.addEventListener('hashchange', sync);
    if (!active && location.hash) document.getElementById(location.hash.slice(1))?.scrollIntoView({ behavior: 'instant' });
    return () => window.removeEventListener('hashchange', sync);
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
    <Landing lang={lang} open={distance => {
      history.pushState({ fromLanding: true, distance }, '', '#twin');
      setActive(true);
    }} />
    <dialog ref={dialog} aria-label="Argus Digital Twin" className="viewer" onCancel={e => {
      e.preventDefault();
      close();
    }}>{active && <Viewer close={close} distance={history.state?.distance} />}</dialog>
  </>;
}

createRoot(document.getElementById('root')!).render(standalone ? <Viewer /> : <Site />);
