export const languages = { en: 'English', ru: 'Русский', ky: 'Кыргызча' } as const;
export type Language = keyof typeof languages;
export type LanguageControls = {
  language: Language;
  onLanguageChange: (language: Language) => void;
};

export function isLanguage(value: string | null): value is Language {
  return value === 'en' || value === 'ru' || value === 'ky';
}

export function getLanguage(search: string, documentLanguage: string): Language {
  const selected = new URLSearchParams(search).get('lang');
  return isLanguage(selected) ? selected : isLanguage(documentLanguage) ? documentLanguage : 'en';
}
