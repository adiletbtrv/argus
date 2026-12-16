import { useEffect, useState } from 'react';
import { ArrowDown, ArrowUpRight, Box, ChevronDown, Globe2, Mail, Menu, Plus, Send, Trophy, Vibrate, Volume2, X } from 'lucide-react';
import { languages, type Language } from '../language';
import { sonarPauseMs } from '../sim/telemetry';
import { content, type Copy } from './content';
import logo from './mark.webp';
import cane from './cane.webp';
import smallCane from './cane-small.webp';
import './landing.css';

const portraits = import.meta.glob('./{adilet,alibek,aziret,iskak,zhanel}.webp', { eager: true, import: 'default' });
const people = [
  ['adilet', 'Adilet Batyrov', 'Адилет Батыров'],
  ['zhanel', 'Zhanel Usonkulova', 'Жанель Усонкулова'],
  ['iskak', 'Iskak Arabaev', 'Искак Арабаев'],
  ['alibek', 'Alibek Bolotbekov', 'Алибек Болотбеков'],
  ['aziret', 'Aziret Mondoshev', 'Азирет Мондошев'],
];
const sections = ['how', 'impact', 'team'];
const dates = ['11.2026', '01.12.2026', '02.12.2026', '12.2026', '2027', '2028-29'];
const email = 'zhanelusonkulova@gmail.com';

function Header({ lang, t }: { lang: Language; t: Copy }) {
  const [menu, setMenu] = useState(false);
  return <header className="wrap mast">
    <a href="#home" className="wordmark"><img width="48" height="48" alt="" src={logo} />ARGUS</a>
    <nav id="site-links" className={menu ? 'expanded' : ''} onClick={() => setMenu(false)}>
      {sections.map((key,i) => <a key={key} href={'#'+key}>{t.nav[i]}</a>)}
      <a href="#contact" className="mobile-contact">{t.contact}</a>
    </nav>
    <div className="tools">
      <label className="locale"><Globe2 size={18}/>{lang.toUpperCase()}<ChevronDown size={14}/>
        <select aria-label={languages[lang]} value={lang} onChange={e => {
          const url = new URL(location.href);
          url.searchParams.set('lang', e.target.value);
          location.assign(url.href);
        }}>{Object.entries(languages).map(([code,name]) => <option value={code} lang={code} key={code}>{name}</option>)}</select>
      </label>
      <a className="cta dark" href="#contact">{t.contact}<ArrowUpRight size={18}/></a>
      <button className="hamburger" aria-label={t.menu} aria-expanded={menu} aria-controls="site-links" onClick={() => setMenu(!menu)}>{menu ? <X/> : <Menu/>}</button>
    </div>
  </header>;
}

function Product({ t }: { t: Copy }) {
  const [detail, show] = useState(-1);
  return <figure className="product">
    <div className="sonar" aria-hidden="true"><i/><i/><i/><i/></div>
    <picture>
      <source media="(max-width: 720px)" srcSet={smallCane} />
      <img className="cane" src={cane} alt={t.concept} width="1254" height="1254" fetchPriority="high"/>
    </picture>
    {[t.grip,t.module].map((label,i) => <div className={'point point-'+i} key={label}>
      <button aria-label={label} aria-expanded={detail === i} onClick={() => show(detail === i ? -1 : i)}>
        <Plus size={19}/><span>{label}</span>
      </button>
      {detail === i && <p>{t.tip[i]}</p>}
    </div>)}
    <figcaption>{t.concept}</figcaption>
  </figure>;
}

function DistanceDemo({ t }: { t: Copy }) {
  const [cm, set] = useState(45);
  const buzz = sonarPauseMs(cm) > 0;
  return <div className="test-panel">
    <div className="panel-top"><span>{t.demo}</span><b>{cm} {t.unit}</b></div>
    <label htmlFor="distance">{t.range}</label>
    <input type="range" min="5" max="120" id="distance" value={cm} aria-valuetext={cm+' '+t.unit}
      onChange={e => set(e.target.valueAsNumber)} />
    <div className="presets">{[45,55,70].map(d => <button key={d} aria-pressed={cm === d} onClick={() => set(d)}>{d} {t.unit}</button>)}</div>
    <div aria-live="polite" aria-atomic="true">
      <p><Vibrate/>{t.motor}<b>{buzz ? t.on : t.off}</b></p>
      <p><Volume2/>{t.audio}<b>{cm < 60 ? t.warn : t.route}</b></p>
    </div>
    <small>{t.note}</small>
  </div>;
}

function Impact({ t }: { t: Copy }) {
  return <section className="impact" id="impact"><div className="wrap block-space">
    <div className="columns">
      <div><span className="kicker">{t.why}</span><h2>{t.impact}</h2><p>{t.problem}</p><p>{t.repair}</p></div>
      <div>
        <div className="numbers">{['$69', '15×', '$22', '68%'].map((num,i) =>
          <div key={num}><b>{num}</b>{[t.price,t.cheaper,t.cost,t.margin][i]}</div>)}</div>
        <dl>{[t.basic,'Argus','WeWALK','OrCam'].map((name,i) => <div key={name}><dt>{name}</dt><dd>{['$15','$69','$1,070','$3,500+'][i]}</dd></div>)}</dl>
        <small>{t.estimate}</small>
      </div>
    </div>
    <div className="folds">{[
      <><p>{t.reach}</p><p>{t.markets}</p><p>{t.forecast}</p>
        <dl>{['170 / 110','450 / 300','800 / 550'].map((value,i) =>
          <div key={value}><dt>{2027+i}</dt><dd>{value}</dd></div>)}</dl></>, <><p>{t.scale}</p><p>{t.compare}</p></>,
      <><p>{t.sales}</p><p>{t.economics}</p></>,
      <ol>{t.history.map((item,j) => <li key={item}><b>{dates[j]}</b>{item}</li>)}</ol>,
    ].map((body,i) => <details key={i}><summary>{t.details[i]}<Plus/></summary>{body}</details>)}</div>
  </div></section>;
}

export function Landing({ lang, open }: { lang: Language; open: () => void }) {
  const t = content[lang];
  useEffect(() => {
    const elements = document.querySelectorAll('.reveal');
    if (!window.IntersectionObserver || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const observer = new IntersectionObserver(entries => {
      for (const entry of entries) if (entry.isIntersecting) {
        entry.target.classList.add('arrive');
        observer.unobserve(entry.target);
      }
    });
    elements.forEach(el => observer.observe(el));
    return () => observer.disconnect();
  }, []);
  return <div className="landing" id="home">
    <a className="skip" href="#main">{t.skip}</a>
    <Header lang={lang} t={t}/>
    <main id="main">
      <section className="wrap hero">
        <div className="pitch">
          <h1 lang="en">Argus<span>Smart Cane</span></h1>
          <p>{t.intro}</p>
          <div className="actions">
            <button className="cta" onClick={open}><Box size={22}/>{t.open}</button>
            <a href="#how">{t.learn}<ArrowDown size={18}/></a>
          </div>
        </div>
        <Product t={t}/>
      </section>
      <div className="awards"><div className="wrap">
        {[0,3].map(i => <div className="award" key={i}><Trophy aria-hidden="true"/><b>{t.award[i]}</b><div>{t.award[i+1]}<small>{t.award[i+2]} · 2026</small></div></div>)}
      </div></div>
      <section className="wrap block-space" id="how">
        <span className="kicker">{t.nav[0]}</span><h2 className="reveal">{t.title}</h2>
        <div className="columns">
          <div><h3>{t.touch}</h3><p>{t.hardware}</p><h3>{t.voice}</h3><p>{t.software}</p></div>
          <DistanceDemo t={t}/>
        </div>
        <div className="explore reveal"><div><h3>Digital Twin</h3><p>{t.demoText}</p></div><button className="cta" onClick={open}><Box/>{t.more}</button></div>
      </section>
      <Impact t={t}/>
      <section className="wrap block-space" id="team"><h2>{t.team}</h2>
        <div className="people reveal">{people.map(([id,en,ru],i) => <figure key={id}>
          <img width="240" height="240" loading="lazy" src={portraits['./'+id+'.webp'] as string} alt=""/>
          <figcaption><b>{lang === 'en' ? en : ru}</b>{t.roles[i]}</figcaption></figure>)}</div>
      </section>
    </main>
    <footer id="contact"><div className="wrap block-space">
      <h2>{t.ask}</h2><p>{t.partners}</p>
      <div className="actions"><a className="cta" href={'mailto:'+email}><Mail/>{t.mail}</a>
        <a href="tel:+996999001911">+996 999 001 911</a><a href="https://t.me/utoopiai"><Send size={18}/>@utoopiai</a></div>
      <div className="documents"><b>ARGUS · BISHKEK 2026</b>
        <a href="./Argus-Flyer.pdf">{t.flyer}<ArrowUpRight size={17}/></a>
        <a href="./Argus-Pitch.pdf">{t.deck}<ArrowUpRight size={17}/></a>
      </div>
    </div></footer>
  </div>;
}
