import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { CATEGORIES, echec, unePage, unProduit } from '../../../../testing/donnees';
import { CatalogueApiService } from '../catalogue-api.service';
import { Boutique } from './boutique';

describe('Boutique', () => {
  const api = { categories: vi.fn(), produits: vi.fn(), urlImage: (id: string) => `http://gateway/api/catalogue/images/${id}` };

  beforeEach(() => {
    vi.clearAllMocks();
    api.categories.mockReturnValue(of(CATEGORIES));
    api.produits.mockReturnValue(of(unePage([unProduit()])));
    TestBed.configureTestingModule({
      imports: [Boutique],
      providers: [provideRouter([]), { provide: CatalogueApiService, useValue: api }],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(Boutique);
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  it('affiche les produits avec leur photo, leur prix en euros et leur stock', async () => {
    const { page } = await afficher();

    expect(api.produits).toHaveBeenCalledWith(null, 0);
    const carte = page.querySelector('.carte') as HTMLElement;
    expect(carte.textContent).toContain('Figurine exclusive Chucky');
    expect(carte.textContent).toContain('Figurines');
    expect(carte.textContent).toContain('Exclusif');
    expect(carte.textContent?.replace(/\s/g, ' ')).toContain('149,90 €');
    expect(carte.textContent).toContain('8 en stock');
    expect(carte.querySelector('img')?.getAttribute('src')).toBe('http://gateway/api/catalogue/images/i1');
    expect(carte.querySelector('a')?.getAttribute('href')).toBe('/boutique/p1');
  });

  it('signale une rupture de stock et un produit sans photo', async () => {
    api.produits.mockReturnValue(of(unePage([unProduit({ stock: 0, imageId: null })])));
    const { page } = await afficher();

    expect(page.textContent).toContain('Rupture de stock');
    expect(page.querySelector('img')).toBeNull();
    // Sans photo : l'illustration de la catégorie, décorative
    expect(page.querySelector('app-illustration')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('filtre par catégorie et revient à la première page', async () => {
    const { fixture, page } = await afficher();
    const filtre = page.querySelector('select') as HTMLSelectElement;

    filtre.value = 'FILMS';
    filtre.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(api.produits).toHaveBeenLastCalledWith('FILMS', 0);
  });

  it('navigue entre les pages', async () => {
    api.produits.mockReturnValue(of(unePage([unProduit()], { totalPages: 2, totalElements: 30 })));
    const { fixture, page } = await afficher();

    page.querySelectorAll<HTMLButtonElement>('.pagination button')[1].click();
    await fixture.whenStable();

    expect(api.produits).toHaveBeenLastCalledWith(null, 1);
  });

  it('indique qu’il n’y a aucun produit, ou que le service est indisponible', async () => {
    api.produits.mockReturnValue(of(unePage([])));
    expect((await afficher()).page.textContent).toContain('Aucun produit');

    api.produits.mockReturnValue(echec(503));
    expect((await afficher()).page.querySelector('[role="alert"]')?.textContent).toContain('Réessayez plus tard');
  });
});
