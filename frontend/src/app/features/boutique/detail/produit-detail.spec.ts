import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '../../../core/auth/session.service';
import { CATEGORIES, echec, unProduit } from '../../../../testing/donnees';
import { CatalogueApiService } from '../catalogue-api.service';
import { ProduitDetail } from './produit-detail';

describe('ProduitDetail', () => {
  const api = {
    categories: vi.fn(),
    produit: vi.fn(),
    urlImage: (id: string) => `http://gateway/api/catalogue/images/${id}`,
  };
  const session = { connecte: signal(true), seConnecter: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    session.connecte.set(true);
    api.categories.mockReturnValue(of(CATEGORIES));
    api.produit.mockReturnValue(of(unProduit()));
    TestBed.configureTestingModule({
      imports: [ProduitDetail],
      providers: [
        provideRouter([]),
        { provide: CatalogueApiService, useValue: api },
        { provide: SessionService, useValue: session },
      ],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(ProduitDetail);
    fixture.componentRef.setInput('id', 'p1');
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  it('affiche le détail du produit, sa photo, son prix et la limite par client', async () => {
    const { page } = await afficher();

    expect(api.produit).toHaveBeenCalledWith('p1');
    expect(page.querySelector('h1')?.textContent).toContain('Figurine exclusive Chucky');
    expect(page.querySelector('img')?.getAttribute('alt')).toBe(
      'Photo : Figurine exclusive Chucky',
    );
    expect(page.textContent?.replace(/\s/g, ' ')).toContain('149,90 €');
    expect(page.textContent).toContain('2 au maximum par client');
  });

  it('propose une quantité jusqu’à la limite par client, sans dépasser le stock', async () => {
    const options = (await afficher()).page.querySelectorAll('#quantite option');
    expect(Array.from(options).map((o) => o.textContent?.trim())).toEqual(['1', '2']);

    api.produit.mockReturnValue(of(unProduit({ stock: 1, limiteParClient: 5 })));
    expect((await afficher()).page.querySelectorAll('#quantite option')).toHaveLength(1);
  });

  it('passe au paiement avec la quantité choisie', async () => {
    const { page } = await afficher();
    const naviguer = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const choix = page.querySelector('#quantite') as HTMLSelectElement;

    choix.value = choix.options[1].value;
    choix.dispatchEvent(new Event('change'));
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    expect(naviguer).toHaveBeenCalledWith(['/paiement', 'p1'], { queryParams: { quantite: 2 } });
  });

  it('invite un visiteur à se connecter pour commander', async () => {
    session.connecte.set(false);
    const { page } = await afficher();

    expect(page.querySelector('form')).toBeNull();
    expect(page.textContent).toContain('Connectez-vous pour commander');
    (page.querySelector('.commande button') as HTMLButtonElement).click();
    expect(session.seConnecter).toHaveBeenCalled();
  });

  it('ne propose pas de commander un produit en rupture', async () => {
    api.produit.mockReturnValue(of(unProduit({ stock: 0 })));
    const { page } = await afficher();

    expect(page.querySelector('form')).toBeNull();
    expect(page.textContent).toContain('en rupture de stock');
  });

  it('indique qu’un produit inconnu est indisponible', async () => {
    api.produit.mockReturnValue(echec(404));

    expect((await afficher()).page.querySelector('h1')?.textContent).toContain(
      'Produit indisponible',
    );
  });
});
