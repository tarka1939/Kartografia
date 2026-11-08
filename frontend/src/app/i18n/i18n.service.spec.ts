import { TestBed } from '@angular/core/testing';
import { I18nService } from './i18n.service';
import { TRANSLATIONS } from './translations';

describe('I18nService', () => {
  beforeEach(() => localStorage.clear());

  it('has identical keys in PL and EN', () => {
    expect(Object.keys(TRANSLATIONS.pl).sort()).toEqual(Object.keys(TRANSLATIONS.en).sort());
  });

  it('switches language and persists the choice', () => {
    const svc = TestBed.inject(I18nService);
    svc.setLang('pl');
    expect(svc.t('lang.label')).toBe('Język');
    svc.setLang('en');
    expect(svc.t('lang.label')).toBe('Language');
    expect(localStorage.getItem('lang')).toBe('en');
  });

  it('falls back to the key when it is unknown', () => {
    expect(TestBed.inject(I18nService).t('no.such.key')).toBe('no.such.key');
  });
});
