import type { Language } from '../language';
import { content } from './content';

export const people = [
  ['adilet', 'Adilet Batyrov', 'Адилет Батыров'],
  ['zhanel', 'Zhanel Usonkulova', 'Жанель Усонкулова'],
  ['iskak', 'Iskak Arabaev', 'Искак Арабаев'],
  ['alibek', 'Alibek Bolotbekov', 'Алибек Болотбеков'],
  ['aziret', 'Aziret Mondoshev', 'Азирет Мондошев'],
];
export const dates = ['11.2026', '01.12.2026', '02.12.2026', '06.12.2026', '17.12.2026', '2027', '2028-29'];
export const email = 'zhanelusonkulova@gmail.com';

export function chaptersFor(lang: Language) {
  const t = content[lang];
  return [
    ['Argus Smart Cane', t.intro, ...t.tip],
    [t.results, ...t.awards.map(([rank,event,field]) => [event, '2026', rank, field].join(', '))],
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
}
