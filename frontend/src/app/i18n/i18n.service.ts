import { Injectable, signal } from '@angular/core';
import { Lang, SUPPORTED_LANGS, TRANSLATIONS } from './translations';

@Injectable({ providedIn: 'root' })
export class I18nService {
  readonly lang = signal<Lang>(this.detect());

  /** Looks a key up in the active dictionary; falls back to English, then to the key itself. */
  t(key: string): string {
    return TRANSLATIONS[this.lang()][key] ?? TRANSLATIONS.en[key] ?? key;
  }

  setLang(lang: Lang): void {
    this.lang.set(lang);
    localStorage.setItem('lang', lang);
    document.documentElement.lang = lang;
  }

  /** Saved choice first, then the browser language, then English. */
  private detect(): Lang {
    const saved = localStorage.getItem('lang');
    if (saved && (SUPPORTED_LANGS as readonly string[]).includes(saved)) return saved as Lang;
    return navigator.language.toLowerCase().startsWith('pl') ? 'pl' : 'en';
  }
}
