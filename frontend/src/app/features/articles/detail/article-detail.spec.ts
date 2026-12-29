import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';

import { ArticleDetail } from './article-detail';

registerLocaleData(localeFr);

describe('ArticleDetail (US14)', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ArticleDetail],
      providers: [provideRouter([]), { provide: LOCALE_ID, useValue: 'fr-FR' }],
    });
  });

  async function afficher(slug: string): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(ArticleDetail);
    fixture.componentRef.setInput('slug', slug);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('affiche l’article complet, avec ses intertitres, et le nomme dans le titre de l’onglet', async () => {
    const page = await afficher('notre-histoire');

    expect(page.querySelector('h1')?.textContent).toContain('Presque dix ans de frissons');
    expect(page.querySelector('.meta')?.textContent).toContain('Par Les fondateurs');
    expect(page.querySelector('.meta')?.textContent).toContain('6 mars 2026');
    expect([...page.querySelectorAll('.corps h2')].map((h) => h.textContent)).toContain(
      'Au début était le fanzine',
    );
    expect(page.querySelector('.corps')?.textContent).toContain('The Little House of Thrill');
    expect(TestBed.inject(Title).getTitle()).toBe(
      "Presque dix ans de frissons : notre histoire | La Petite Maison de l'Épouvante",
    );
  });

  it('propose trois autres articles à lire, sans celui en cours', async () => {
    const liens = [...(await afficher('notre-histoire')).querySelectorAll('.a-lire a')].map((a) =>
      a.getAttribute('href'),
    );

    expect(liens).toHaveLength(3);
    expect(liens).not.toContain('/articles/notre-histoire');
  });

  it('signale un article introuvable et renvoie vers la liste', async () => {
    const page = await afficher('inconnu');

    expect(page.querySelector('h1')?.textContent).toBe('Article introuvable');
    expect(page.querySelector('a.bouton')?.getAttribute('href')).toBe('/articles');
    expect(TestBed.inject(Title).getTitle()).toBe(
      "Article introuvable | La Petite Maison de l'Épouvante",
    );
  });
});
