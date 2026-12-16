export const languages = { en: 'English', ru: 'Русский', ky: 'Кыргызча' } as const;
export type Language = keyof typeof languages;

export function getLanguage(): Language {
  const lang = new URLSearchParams(location.search).get('lang');
  if (lang === 'ky' || lang === 'ru' || lang === 'en') return lang;
  return document.documentElement.lang === 'ru' ? 'ru' : 'en';
}
