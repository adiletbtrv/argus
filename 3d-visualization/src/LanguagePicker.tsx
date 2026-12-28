import { ChevronDown, Globe2 } from 'lucide-react';
import { isLanguage, languages, type LanguageControls } from './language';

const labels = { en: 'Language', ru: 'Язык', ky: 'Тил' } as const;

export function LanguagePicker({ language, onLanguageChange }: LanguageControls) {
  return <label className="argus-language">
    <Globe2 size={17} aria-hidden="true" />
    <span aria-hidden="true">{language.toUpperCase()}</span>
    <ChevronDown size={14} aria-hidden="true" />
    <select aria-label={labels[language]} value={language} onChange={event => {
      const value = event.target.value;
      if (isLanguage(value)) onLanguageChange(value);
    }}>
      {Object.entries(languages).map(([code, name]) =>
        <option value={code} lang={code} key={code}>{name}</option>)}
    </select>
  </label>;
}
