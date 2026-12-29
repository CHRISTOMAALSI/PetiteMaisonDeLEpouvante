import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { SessionService } from '../../core/auth/session.service';
import { CATEGORIES, echec, unePage, unProduit } from '../../../testing/donnees';
import { CatalogueApiService } from '../boutique/catalogue-api.service';
import { TAILLE_PHOTO_MAX } from '../../shared/modeles';
import { GestionBoutique } from './gestion-boutique';

describe('GestionBoutique', () => {
  const api = {
    categories: vi.fn(),
    produits: vi.fn(),
    creer: vi.fn(),
    reglerStock: vi.fn(),
    changerImage: vi.fn(),
    urlImage: (id: string) => `http://gateway/api/catalogue/images/${id}`,
  };
  const session = { estGestionnaire: signal(true) };

  beforeEach(() => {
    vi.clearAllMocks();
    session.estGestionnaire.set(true);
    api.categories.mockReturnValue(of(CATEGORIES));
    api.produits.mockReturnValue(of(unePage([unProduit()])));
    api.creer.mockReturnValue(of(unProduit({ id: 'p2' })));
    api.reglerStock.mockImplementation((_id: string, stock: number) => of(unProduit({ stock })));
    api.changerImage.mockReturnValue(of(unProduit({ imageId: 'i2' })));
    TestBed.configureTestingModule({
      imports: [GestionBoutique],
      providers: [{ provide: CatalogueApiService, useValue: api }, { provide: SessionService, useValue: session }],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(GestionBoutique);
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  function saisir(page: HTMLElement, selecteur: string, valeur: string) {
    const champ = page.querySelector(selecteur) as HTMLInputElement | HTMLSelectElement;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  function choisirFichier(champ: HTMLInputElement, fichier: File) {
    Object.defineProperty(champ, 'files', { value: [fichier], configurable: true });
    champ.dispatchEvent(new Event('change'));
  }

  it('réserve l’écran aux gestionnaires', async () => {
    session.estGestionnaire.set(false);
    const { page } = await afficher();

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('réservé aux gestionnaires');
    expect(page.querySelector('form')).toBeNull();
  });

  it('crée un produit en convertissant le prix en centimes', async () => {
    const { fixture, page } = await afficher();
    saisir(page, '#nom', 'Figurine Evil Ed');
    saisir(page, '#description', 'Figurine en résine peinte à la main');
    saisir(page, '#categorie', 'FIGURINES');
    saisir(page, '#prix', '89.9');
    saisir(page, '#stock', '12');
    saisir(page, '#limite', '3');
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(api.creer).toHaveBeenCalledWith({
      nom: 'Figurine Evil Ed',
      description: 'Figurine en résine peinte à la main',
      categorie: 'FIGURINES',
      prixCentimes: 8990,
      stock: 12,
      exclusif: false,
      limiteParClient: 3,
    });
    expect(api.produits).toHaveBeenCalledTimes(2);
  });

  it('n’envoie pas un formulaire incomplet et explique quoi corriger', async () => {
    const { fixture, page } = await afficher();

    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(api.creer).not.toHaveBeenCalled();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('à corriger');
    expect(page.querySelector('#erreur-nom')?.textContent).toContain('entre 3 et 100');
    expect(page.querySelector('#erreur-prix')?.textContent).toContain('0,01 €');
  });

  it('affiche les erreurs renvoyées par le serveur sous les champs', async () => {
    api.creer.mockReturnValue(echec(400, { erreurs: { prixCentimes: 'Le prix ne peut pas dépasser 10 000 €' } }));
    const { fixture, page } = await afficher();
    saisir(page, '#nom', 'Figurine Evil Ed');
    saisir(page, '#description', 'Figurine en résine peinte à la main');
    saisir(page, '#categorie', 'FIGURINES');
    saisir(page, '#prix', '50');
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(page.querySelector('#erreur-prix')?.textContent).toContain('10 000 €');
  });

  it('règle le stock d’un produit et confirme l’enregistrement', async () => {
    const { fixture, page } = await afficher();
    saisir(page, '#stock-p1', '20');
    (page.querySelector('.actions button') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(api.reglerStock).toHaveBeenCalledWith('p1', 20);
    expect(page.querySelector('.produit .succes')?.textContent).toContain('Stock enregistré : 20');
  });

  it('refuse un stock négatif ou non entier sans appeler le serveur', async () => {
    const { fixture, page } = await afficher();
    saisir(page, '#stock-p1', '-1');
    (page.querySelector('.actions button') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(api.reglerStock).not.toHaveBeenCalled();
    expect(page.querySelector('.produit .erreur-champ')?.textContent).toContain('nombre entier');
  });

  it('envoie la photo choisie et affiche la nouvelle', async () => {
    const { fixture, page } = await afficher();
    const fichier = new File(['octets'], 'photo.jpg', { type: 'image/jpeg' });

    choisirFichier(page.querySelector('#photo-p1') as HTMLInputElement, fichier);
    await fixture.whenStable();

    expect(api.changerImage).toHaveBeenCalledWith('p1', fichier);
    expect(page.querySelector('.vignette')?.getAttribute('src')).toBe('http://gateway/api/catalogue/images/i2');
    expect(page.querySelector('.produit .succes')?.textContent).toContain('Photo enregistrée');
  });

  it('refuse une photo de plus de 5 Mo sans l’envoyer, et affiche le refus du serveur', async () => {
    const { fixture, page } = await afficher();
    const champ = page.querySelector('#photo-p1') as HTMLInputElement;
    const grosse = new File(['x'], 'grosse.jpg', { type: 'image/jpeg' });
    Object.defineProperty(grosse, 'size', { value: TAILLE_PHOTO_MAX + 1 });

    choisirFichier(champ, grosse);
    await fixture.whenStable();
    expect(api.changerImage).not.toHaveBeenCalled();
    expect(page.querySelector('.produit .erreur-champ')?.textContent).toContain('5 Mo');

    api.changerImage.mockReturnValue(echec(400, { detail: "Format d'image non pris en charge" }));
    choisirFichier(champ, new File(['texte'], 'faux.jpg', { type: 'image/jpeg' }));
    await fixture.whenStable();
    expect(page.querySelector('.produit .erreur-champ')?.textContent).toContain('Format');
  });

  it('affiche un message si la liste des produits est indisponible', async () => {
    api.produits.mockReturnValue(echec(503));

    expect((await afficher()).page.textContent).toContain('Réessayez plus tard');
  });
});
