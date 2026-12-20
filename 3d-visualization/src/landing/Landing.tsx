import { useEffect, useRef, useState } from 'react';
import { ArrowDown, ArrowUpRight, Box, ChevronDown, Globe2, Mail, Menu, Plus, Send, Trophy, X } from 'lucide-react';
import { languages, type Language } from '../language';
import { DistanceDemo } from './DistanceDemo';
import { content, type Copy } from './content';
import { Reader } from './Reader';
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
const dates = ['11.2026', '01.12.2026', '02.12.2026', '06.12.2026', '17.12.2026', '2027', '2028-29'];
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
  return <figure className="product" data-part={detail} onKeyDown={e => {
    if (e.key === 'Escape') show(-1);
  }} onBlur={event => {
    if (!event.currentTarget.contains(event.relatedTarget)) show(-1);
  }}>
    <div className="sonar" aria-hidden="true"><i/><i/><i/><i/>{detail >= 0 && <em key={detail}/>}</div>
    <picture>
      <source media="(max-width: 720px)" srcSet={smallCane} />
      <img className="cane" src={cane} alt={t.concept} width="1254" height="1254" fetchPriority="high"/>
    </picture>
    {[t.grip,t.module].map((label,i) => <div className={'point point-'+i} key={label}>
      <button aria-label={label} aria-describedby={detail === i ? 'part-info-'+i : undefined} aria-expanded={detail === i} onClick={() => show(detail === i ? -1 : i)}>
        <Plus size={19}/><span>{label}</span>
      </button>
      <p id={'part-info-'+i} aria-hidden={detail !== i}>{t.tip[i]}</p>
    </div>)}
    <figcaption>{t.concept}</figcaption>
  </figure>;
}

function Impact({ t }: { t: Copy }) {
  return <section className="impact" id="impact"><div className="wrap block-space">
    <div className="columns">
      <div><h2>{t.impact}</h2><p>{t.problem}</p><p>{t.repair}</p></div>
      <div>
        <div className="numbers">{['$69', '15×', '$22', '68%'].map((num,i) =>
          <div key={num}><b><span>{num}</span></b>{[t.price,t.cheaper,t.cost,t.margin][i]}</div>)}</div>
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

export function Landing({ lang, open }: { lang: Language; open: (distance?: number) => void }) {
  const t = content[lang];
  const page = useRef<HTMLDivElement>(null);
  const [distance, setDistance] = useState(45);
  const [motion, setMotion] = useState(() => !matchMedia('(prefers-reduced-motion: reduce)').matches);
  useEffect(() => {
    const preference = matchMedia('(prefers-reduced-motion: reduce)');
    const sync = () => setMotion(!preference.matches);
    preference.addEventListener('change', sync);
    return () => preference.removeEventListener('change', sync);
  }, []);
  // Run each entrance once. Nothing is hidden while JS or the observer is pending.
  useEffect(() => {
    if (!motion || !('IntersectionObserver' in window)) return;
    const targets = page.current!.querySelectorAll('.numbers, .people figure, .how-copy .columns, footer .wrap, .explore');
    const observer = new IntersectionObserver(entries => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        entry.target.classList.add('present');
        observer.unobserve(entry.target);
      }
    }, { rootMargin: '0px 0px -6% 0px' });
    targets.forEach(node => observer.observe(node));
    return () => {
      observer.disconnect();
      targets.forEach(node => node.classList.remove('present'));
    };
  }, [motion]);
  const chapters = [
    ['Argus Smart Cane', t.intro, ...t.tip, ...t.awards.map(([rank,event,field]) => [event, '2026', rank, field].join(', '))],
    [t.nav[0], t.touch, t.hardware, t.voice, t.software, t.demo, t.note, t.demoText],
    [t.why, t.impact, t.problem, t.repair, t.estimate, '$69 - '+t.price, '15× - '+t.cheaper, '$22 - '+t.cost, '68% - '+t.margin,
      t.basic+' - $15', 'Argus - $69', 'WeWALK - $1,070', 'OrCam - $3,500+'],
    [t.details[0], t.reach, t.markets, t.forecast, '2027 - 170 / 110', '2028 - 450 / 300', '2029 - 800 / 550'],
    [t.details[1], t.scale, t.compare],
    [t.details[2], t.sales, t.economics],
    [t.details[3], ...t.history.map((item,i) => dates[i]+'. '+item)],
    [t.team, ...people.map(([,en,ru],i) => (lang === 'en' ? en : ru)+', '+t.roles[i])],
    [t.contact, t.ask, t.partners, email, '+996 999 001 911', 'Telegram, @utoopiai', t.flyer, t.deck],
  ];
  return <div ref={page} className="landing" id="home" data-motion={motion}>
    <a className="skip" href="#main">{t.skip}</a>
    <Header lang={lang} t={t}/>
    <div className="wrap reading-tools">
      <Reader lang={lang} chapters={chapters}/>
      <button className="motion-control" role="switch" aria-checked={motion} onClick={() => setMotion(!motion)}>
        {t.motion}<span/>
      </button>
    </div>
    <main id="main">
      <section className="wrap hero">
        <div className="pitch">
          <h1 lang="en">Argus<span>Smart Cane</span></h1>
          <p>{t.intro}</p>
          <div className="actions">
            <button className="cta" onClick={() => open()}><Box size={22}/>{t.open}</button>
            <a href="#how">{t.learn}<ArrowDown size={18}/></a>
          </div>
        </div>
        <Product t={t}/>
      </section>
      <div className="awards"><div className="wrap">
        {t.awards.map(([rank, event, field]) => <div className="award" key={event}><Trophy aria-hidden="true"/><b>{rank}</b><div>{event}<small>{field} · 2026</small></div></div>)}
      </div></div>
      <section id="how">
        <DistanceDemo t={t} cm={distance} set={setDistance}/>
        <div className="wrap how-copy">
          <div className="columns">
            <div><h3>{t.touch}</h3><p>{t.hardware}</p></div>
            <div><h3>{t.voice}</h3><p>{t.software}</p></div>
          </div>
          <div className="explore"><div><h3>Digital Twin</h3><p>{t.demoText}</p></div><button className="cta" onClick={() => open(distance)}><Box/>{t.more}</button></div>
        </div>
      </section>
      <Impact t={t}/>
      <section className="wrap block-space" id="team"><h2>{t.team}</h2>
        <div className="people">{people.map(([id,en,ru],i) => <figure key={id}>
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
