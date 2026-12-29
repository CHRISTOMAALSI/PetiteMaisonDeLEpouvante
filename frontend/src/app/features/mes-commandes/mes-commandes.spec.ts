import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { echec, uneCommande, unePage } from '../../../testing/donnees';
import { CommandesApiService } from './commandes-api.service';
import { ESSAIS_SUIVI_MAX, INTERVALLE_SUIVI_MS, MesCommandes } from './mes-commandes';

describe('MesCommandes', () => {
  const api = { mesCommandes: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    history.replaceState({}, '');
    api.mesCommandes.mockReturnValue(of(unePage([uneCommande()])));
    TestBed.configureTestingModule({
      imports: [MesCommandes],
      providers: [provideRouter([]), { provide: CommandesApiService, useValue: api }],
    });
  });

  afterEach(() => vi.useRealTimers());

  async function afficher() {
    const fixture = TestBed.createComponent(MesCommandes);
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  /** Avec une horloge simulée : rendu synchrone (whenStable attendrait un minuteur qui n'avance pas) */
  function afficherAvecHorlogeSimulee() {
    vi.useFakeTimers();
    const fixture = TestBed.createComponent(MesCommandes);
    fixture.detectChanges();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  it('affiche une commande confirmée avec son prix unitaire et son montant', async () => {
    const { page } = await afficher();
    const commande = page.querySelector('.commande') as HTMLElement;

    expect(api.mesCommandes).toHaveBeenCalledWith(0);
    expect(commande.textContent).toContain('Figurine exclusive Chucky');
    expect(commande.querySelector('.statut')?.textContent).toContain('Confirmée');
    expect(commande.querySelector('.explication')?.textContent).toContain('votre achat est validé');
    expect(commande.textContent?.replace(/\s/g, ' ')).toContain('299,80 €');
    expect(commande.querySelector('a')?.getAttribute('href')).toBe('/boutique/p1');
  });

  it('explique le motif d’une commande refusée', async () => {
    api.mesCommandes.mockReturnValue(of(unePage([
      uneCommande({ id: 'c1', statut: 'REFUSEE', motifRefus: 'RUPTURE', nomProduit: null, prixUnitaireCentimes: null, montantCentimes: null }),
      uneCommande({ id: 'c2', statut: 'REFUSEE', motifRefus: 'LIMITE_PAR_CLIENT', nomProduit: null, prixUnitaireCentimes: null, montantCentimes: null }),
      uneCommande({ id: 'c3', statut: 'REFUSEE', motifRefus: 'PRODUIT_INCONNU', nomProduit: null, prixUnitaireCentimes: null, montantCentimes: null }),
    ])));
    const { page } = await afficher();
    const refus = Array.from(page.querySelectorAll('.refus')).map((r) => r.textContent);

    expect(page.querySelector('.commande strong')?.textContent).toContain('Produit non réservé');

    expect(refus[0]).toContain('rupture de stock');
    expect(refus[1]).toContain('quantité maximale');
    expect(refus[2]).toContain("n'est plus proposé");
    expect(refus[0]).toContain('Rien ne vous est débité');
    expect(page.querySelector('.explication')).toBeNull();
  });

  it('se met à jour tant qu’une commande est en cours de confirmation', () => {
    api.mesCommandes
      .mockReturnValueOnce(of(unePage([uneCommande({ statut: 'EN_ATTENTE', nomProduit: null, prixUnitaireCentimes: null, montantCentimes: null })])))
      .mockReturnValue(of(unePage([uneCommande()])));
    const { fixture, page } = afficherAvecHorlogeSimulee();
    expect(page.querySelector('.statut')?.textContent).toContain('En cours de confirmation');
    expect(page.querySelector('.commande strong')?.textContent).toContain('Produit en cours de vérification');
    expect(page.querySelector('.explication')?.textContent).toContain('Nous vérifions le stock');

    vi.advanceTimersByTime(INTERVALLE_SUIVI_MS);
    fixture.detectChanges();
    expect(page.querySelector('.statut')?.textContent).toContain('Confirmée');

    // Plus rien en attente : le suivi s'arrête
    vi.advanceTimersByTime(INTERVALLE_SUIVI_MS * 5);
    expect(api.mesCommandes).toHaveBeenCalledTimes(2);
  });

  it('arrête le suivi après un nombre limité d’essais', () => {
    api.mesCommandes.mockReturnValue(of(unePage([uneCommande({ statut: 'EN_ATTENTE' })])));
    afficherAvecHorlogeSimulee();

    vi.advanceTimersByTime(INTERVALLE_SUIVI_MS * (ESSAIS_SUIVI_MAX + 5));

    expect(api.mesCommandes).toHaveBeenCalledTimes(ESSAIS_SUIVI_MAX + 1);
  });

  it('affiche le message transmis après une commande, ou une invitation si aucune commande', async () => {
    history.replaceState({ message: 'Commande enregistrée : elle est en cours de confirmation.' }, '');
    api.mesCommandes.mockReturnValue(of(unePage([])));
    const { page } = await afficher();

    expect(page.querySelector('[role="status"]')?.textContent).toContain('Commande enregistrée');
    expect(page.textContent).toContain('aucune commande');
    expect(page.querySelector('a')?.getAttribute('href')).toBe('/boutique');
  });

  it('affiche un message compréhensible si le service est indisponible', async () => {
    api.mesCommandes.mockReturnValue(echec(503));

    expect((await afficher()).page.querySelector('[role="alert"]')?.textContent).toContain('Réessayez plus tard');
  });
});
