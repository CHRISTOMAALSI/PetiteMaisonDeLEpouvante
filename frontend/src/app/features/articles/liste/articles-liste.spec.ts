import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ARTICLES } from '../articles';
import { ArticlesListe } from './articles-liste';

registerLocaleData(localeFr);

describe('ArticlesListe (US14)', () => {
  it('présente tous les articles, du plus récent au plus ancien, avec rubrique, date et durée de lecture', async () => {
    TestBed.configureTestingModule({
      imports: [ArticlesListe],
      providers: [provideRouter([]), { provide: LOCALE_ID, useValue: 'fr-FR' }],
    });
    const fixture = TestBed.createComponent(ArticlesListe);
    await fixture.whenStable();
    const cartes = [...(fixture.nativeElement as HTMLElement).querySelectorAll('.carte')];

    expect(cartes).toHaveLength(ARTICLES.length);
    const premiere = cartes[0];
    expect(premiere.querySelector('a')?.getAttribute('href')).toBe(`/articles/${ARTICLES[0].slug}`);
    expect(premiere.textContent).toContain(ARTICLES[0].rubrique);
    expect(premiere.textContent).toContain('15 décembre 2026');
    expect(premiere.querySelector('time')?.getAttribute('datetime')).toBe('2026-12-15');
    expect(premiere.textContent).toMatch(/\d+ min de lecture/);
    // L'illustration est décorative
    expect(premiere.querySelector('app-illustration')?.getAttribute('aria-hidden')).toBe('true');
  });
});
