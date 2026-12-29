import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, Subject } from 'rxjs';

import { SessionService } from '../../../core/auth/session.service';
import { Commande } from '../../../shared/modeles';
import { CATEGORIES, echec, unProduit, uneCommande } from '../../../../testing/donnees';
import { CommandesApiService } from '../../mes-commandes/commandes-api.service';
import { CatalogueApiService } from '../catalogue-api.service';
import { DUREE_PAIEMENT_SIMULE_MS, ProduitDetail } from './produit-detail';

describe('ProduitDetail', () => {
  const api = { categories: vi.fn(), produit: vi.fn(), urlImage: (id: string) => `http://gateway/api/catalogue/images/${id}` };
  const commandes = { commander: vi.fn() };
  const session = { connecte: signal(true), seConnecter: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    session.connecte.set(true);
    api.categories.mockReturnValue(of(CATEGORIES));
    api.produit.mockReturnValue(of(unProduit()));
    commandes.commander.mockReturnValue(of(uneCommande({ statut: 'EN_ATTENTE' })));
    TestBed.configureTestingModule({
      imports: [ProduitDetail],
      providers: [
        provideRouter([]),
        { provide: CatalogueApiService, useValue: api },
        { provide: CommandesApiService, useValue: commandes },
        { provide: SessionService, useValue: session },
        { provide: DUREE_PAIEMENT_SIMULE_MS, useValue: 0 },
      ],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(ProduitDetail);
    fixture.componentRef.setInput('id', 'p1');
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  /** La durée minimale du paiement simulé (0 ms en test) passe par un minuteur : on le laisse s'écouler */
  async function finDuPaiement(fixture: Awaited<ReturnType<typeof afficher>>['fixture']) {
    await new Promise((fin) => setTimeout(fin, 0));
    await fixture.whenStable();
  }

  it('affiche le détail du produit, sa photo, son prix et la limite par client', async () => {
    const { page } = await afficher();

    expect(api.produit).toHaveBeenCalledWith('p1');
    expect(page.querySelector('h1')?.textContent).toContain('Figurine exclusive Chucky');
    expect(page.querySelector('img')?.getAttribute('alt')).toBe('Photo : Figurine exclusive Chucky');
    expect(page.textContent?.replace(/\s/g, ' ')).toContain('149,90 €');
    expect(page.textContent).toContain('2 au maximum par client');
  });

  it('propose une quantité jusqu’à la limite par client, sans dépasser le stock', async () => {
    const options = (await afficher()).page.querySelectorAll('#quantite option');
    expect(Array.from(options).map((o) => o.textContent?.trim())).toEqual(['1', '2']);

    api.produit.mockReturnValue(of(unProduit({ stock: 1, limiteParClient: 5 })));
    expect((await afficher()).page.querySelectorAll('#quantite option')).toHaveLength(1);
  });

  it('commande la quantité choisie puis ouvre « Mes commandes » avec un message', async () => {
    const { fixture, page } = await afficher();
    const naviguer = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const choix = page.querySelector('#quantite') as HTMLSelectElement;

    choix.value = choix.options[1].value;
    choix.dispatchEvent(new Event('change'));
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await finDuPaiement(fixture);

    expect(commandes.commander).toHaveBeenCalledWith('p1', 2);
    expect(naviguer).toHaveBeenCalledWith(['/mes-commandes'], {
      state: { message: 'Commande enregistrée : elle est en cours de confirmation.' },
    });
  });

  it('affiche l’erreur du serveur si la commande est refusée à l’envoi', async () => {
    commandes.commander.mockReturnValue(echec(400, { erreurs: { quantite: 'La quantité doit être comprise entre 1 et 10' } }));
    const { fixture, page } = await afficher();

    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(page.querySelector('#erreur-commande')?.textContent).toContain('entre 1 et 10');
    expect((page.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(false);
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

    expect((await afficher()).page.querySelector('h1')?.textContent).toContain('Produit indisponible');
  });

  describe('paiement en cours', () => {
    it('bloque le bouton et affiche la fenêtre de paiement, avec le montant, jusqu’à la réponse', async () => {
      const reponse = new Subject<Commande>();
      commandes.commander.mockReturnValue(reponse);
      const naviguer = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      api.produit.mockReturnValue(of(unProduit({ prixCentimes: 14990 })));
      const { fixture, page } = await afficher();

      (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
      await fixture.whenStable();

      const fenetre = page.querySelector('[role="dialog"]') as HTMLElement;
      expect(fenetre.getAttribute('aria-modal')).toBe('true');
      expect(fenetre.textContent).toContain('Paiement en cours');
      expect(fenetre.textContent?.replace(/\s/g, ' ')).toContain('149,90 €');
      expect(document.activeElement).toBe(fenetre);
      expect((page.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(true);

      reponse.next(uneCommande({ statut: 'EN_ATTENTE' }));
      reponse.complete();
      await finDuPaiement(fixture);
      expect(naviguer).toHaveBeenCalled();
    });

    it('un double clic ne crée qu’une seule commande', async () => {
      commandes.commander.mockReturnValue(new Subject<Commande>());
      const { fixture, page } = await afficher();
      const formulaire = page.querySelector('form') as HTMLFormElement;

      formulaire.dispatchEvent(new Event('submit'));
      formulaire.dispatchEvent(new Event('submit'));
      await fixture.whenStable();

      expect(commandes.commander).toHaveBeenCalledTimes(1);
    });

    it('ferme la fenêtre et réactive le bouton si la commande est refusée', async () => {
      commandes.commander.mockReturnValue(echec(503));
      const { fixture, page } = await afficher();

      (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
      await fixture.whenStable();

      expect(page.querySelector('[role="dialog"]')).toBeNull();
      expect((page.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(false);
    });
  });
});
