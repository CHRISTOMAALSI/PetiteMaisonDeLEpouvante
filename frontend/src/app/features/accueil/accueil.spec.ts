import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { LOCALE_ID, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { echec, uneAnnonce, unePage, unProduit } from '../../../testing/donnees';
import { SessionService } from '../../core/auth/session.service';
import { TrocApiService } from '../annonces/troc-api.service';
import { ARTICLES } from '../articles/articles';
import { CatalogueApiService } from '../boutique/catalogue-api.service';
import { Accueil } from './accueil';

registerLocaleData(localeFr);

describe('Accueil', () => {
  const catalogue = {
    produits: vi.fn(),
    urlImage: (id: string) => `http://gateway/api/catalogue/images/${id}`,
  };
  const troc = {
    annonces: vi.fn(),
    urlPhoto: (id: string) => `http://gateway/api/troc/images/${id}`,
  };
  const session = { connecte: signal(false), seConnecter: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    session.connecte.set(false);
    catalogue.produits.mockReturnValue(
      of(unePage([1, 2, 3, 4].map((i) => unProduit({ id: `p${i}`, nom: `Produit ${i}` })))),
    );
    troc.annonces.mockReturnValue(
      of(unePage([uneAnnonce({ imageId: 'ph1' }), uneAnnonce({ id: 'a2', type: 'DON' })])),
    );
    TestBed.configureTestingModule({
      imports: [Accueil],
      providers: [
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'fr-FR' },
        { provide: CatalogueApiService, useValue: catalogue },
        { provide: TrocApiService, useValue: troc },
        { provide: SessionService, useValue: session },
      ],
    });
  });

  async function afficher(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(Accueil);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const section = (page: HTMLElement, id: string) =>
    page.querySelector(`section[aria-labelledby="${id}"]`) as HTMLElement;

  it('présente la maison, son histoire et les accès à la boutique et aux annonces', async () => {
    const page = await afficher();

    expect(page.querySelector('h1')?.textContent).toContain("La Petite Maison de l'Épouvante");
    expect(page.querySelector('.devise')?.textContent).toContain('Le lieu de rêve pour frissonner');
    expect([...page.querySelectorAll('.heros a')].map((a) => a.getAttribute('href'))).toEqual([
      '/boutique',
      '/annonces',
    ]);
    const histoire = section(page, 'titre-histoire');
    expect(histoire.textContent).toContain('Angoulême');
    expect(histoire.querySelector('[lang="en"]')?.textContent).toBe('The Little House of Thrill');
    expect(histoire.querySelector('a')?.getAttribute('href')).toBe('/articles/notre-histoire');
  });

  it('met en avant les trois produits les plus récents de la boutique', async () => {
    const nouveautes = section(await afficher(), 'titre-nouveautes');

    expect(catalogue.produits).toHaveBeenCalledWith(null, 0);
    const cartes = nouveautes.querySelectorAll('.carte');
    expect(cartes).toHaveLength(3);
    expect(cartes[0].querySelector('a')?.getAttribute('href')).toBe('/boutique/p1');
    expect(cartes[0].textContent?.replace(/\s/g, ' ')).toContain('149,90 €');
    expect(cartes[0].textContent).toContain('Exclusif');
    expect(cartes[0].querySelector('img')?.getAttribute('src')).toBe(
      'http://gateway/api/catalogue/images/i1',
    );
  });

  it('met en avant les dernières annonces de troc, avec leur type et leur photo éventuelle', async () => {
    const annonces = section(await afficher(), 'titre-annonces');
    const cartes = annonces.querySelectorAll('.carte');

    expect(troc.annonces).toHaveBeenCalledWith(null, 0);
    expect(cartes).toHaveLength(2);
    expect(cartes[0].textContent).toContain('Échange');
    expect(cartes[0].textContent).toContain('Par lucie');
    expect(cartes[0].querySelector('img')?.getAttribute('src')).toBe(
      'http://gateway/api/troc/images/ph1',
    );
    expect(cartes[1].textContent).toContain('Don');
    expect(cartes[1].querySelector('img')).toBeNull();
  });

  it('présente les trois derniers articles du journal', async () => {
    const journal = section(await afficher(), 'titre-journal');
    const liens = [...journal.querySelectorAll('h3 a')].map((a) => a.getAttribute('href'));

    expect(liens).toEqual(ARTICLES.slice(0, 3).map((a) => `/articles/${a.slug}`));
    expect(journal.textContent).toContain('15 décembre 2026');
  });

  it('reste lisible si la boutique ou le troc ne répondent pas', async () => {
    catalogue.produits.mockReturnValue(echec(503));
    troc.annonces.mockReturnValue(echec(503));
    const page = await afficher();

    expect(section(page, 'titre-nouveautes').textContent).toContain('momentanément indisponible');
    expect(section(page, 'titre-annonces').textContent).toContain('momentanément indisponibles');
    expect(section(page, 'titre-journal').querySelectorAll('h3')).toHaveLength(3);
  });

  it('indique quand il n’y a encore ni produit ni annonce', async () => {
    catalogue.produits.mockReturnValue(of(unePage([])));
    troc.annonces.mockReturnValue(of(unePage([])));
    const page = await afficher();

    expect(section(page, 'titre-nouveautes').textContent).toContain(
      'Les premiers produits arrivent bientôt',
    );
    expect(section(page, 'titre-annonces').textContent).toContain('publiez la première');
  });

  it('invite un visiteur à se connecter ou à créer un compte, mais pas un membre connecté', async () => {
    const page = await afficher();
    section(page, 'titre-invitation').querySelector('button')?.click();

    expect(session.seConnecter).toHaveBeenCalled();

    session.connecte.set(true);
    expect(section(await afficher(), 'titre-invitation')).toBeNull();
  });
});
