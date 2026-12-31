import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '../../core/auth/session.service';
import { echec, unProduit, uneCommande } from '../../../testing/donnees';
import { CatalogueApiService } from '../boutique/catalogue-api.service';
import { CommandesApiService } from '../mes-commandes/commandes-api.service';
import { DUREE_TRAITEMENT_MS, Paiement } from './paiement';

describe('Paiement', () => {
  const DUREE = 30;
  const api = {
    produit: vi.fn(),
    urlImage: (id: string) => `http://gateway/api/catalogue/images/${id}`,
  };
  const commandes = { commander: vi.fn() };
  const session = { profil: signal({ email: 'lucie@petitemaison.test' }) };

  beforeEach(() => {
    vi.clearAllMocks();
    api.produit.mockReturnValue(of(unProduit({ prixCentimes: 14990, limiteParClient: 2 })));
    commandes.commander.mockReturnValue(of(uneCommande({ statut: 'EN_ATTENTE' })));
    TestBed.configureTestingModule({
      imports: [Paiement],
      providers: [
        provideRouter([]),
        { provide: CatalogueApiService, useValue: api },
        { provide: CommandesApiService, useValue: commandes },
        { provide: SessionService, useValue: session },
        { provide: DUREE_TRAITEMENT_MS, useValue: DUREE },
      ],
    });
  });

  async function afficher(quantite = '2') {
    const fixture = TestBed.createComponent(Paiement);
    fixture.componentRef.setInput('id', 'p1');
    fixture.componentRef.setInput('quantite', quantite);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    const stable = () => fixture.whenStable();
    return { fixture, page, stable };
  }

  const texte = (e: Element | null) => e?.textContent?.replace(/\s+/g, ' ') ?? '';

  function saisir(page: HTMLElement, selecteur: string, valeur: string) {
    const champ = page.querySelector(selecteur) as HTMLInputElement;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
  }

  /** Les boutons radio, dans l'ordre : carte, Apple Pay, Google Pay, PayPal */
  function choisir(page: HTMLElement, moyen: 'apple-pay' | 'google-pay' | 'paypal') {
    const ordre = ['carte', 'apple-pay', 'google-pay', 'paypal'];
    (page.querySelectorAll('.moyen input')[ordre.indexOf(moyen)] as HTMLInputElement).click();
  }

  function cocherCgv(page: HTMLElement) {
    (page.querySelector('input[type="checkbox"]') as HTMLInputElement).click();
  }

  function payer(page: HTMLElement) {
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
  }

  function remplirCarte(page: HTMLElement) {
    saisir(page, '#numero', '4970101234565678');
    saisir(page, '#titulaire', 'Lucie Membre');
    saisir(page, '#expiration', '1229');
    saisir(page, '#cryptogramme', '123');
  }

  const attendre = (ms: number) => new Promise((fin) => setTimeout(fin, ms));

  it('récapitule la commande et propose quatre moyens de paiement, la carte par défaut', async () => {
    const { page } = await afficher();

    expect(page.querySelector('h1')?.textContent).toContain('Paiement sécurisé');
    expect(texte(page.querySelector('.recapitulatif'))).toContain('Figurine exclusive Chucky');
    expect(texte(page.querySelector('.recapitulatif'))).toContain('Quantité : 2');
    expect(texte(page.querySelector('.montants'))).toContain('299,80 €');
    expect(Array.from(page.querySelectorAll('.moyen .libelle')).map((m) => m.textContent)).toEqual([
      'Carte bancaire',
      'Apple Pay',
      'Google Pay',
      'PayPal',
    ]);
    expect(page.querySelector('#numero')).not.toBeNull();
    expect(texte(page.querySelector('.payer'))).toContain('Payer 299,80 €');
  });

  it('ne dépasse jamais la limite par client, même si l’adresse demande plus', async () => {
    const { page } = await afficher('9');

    expect(texte(page.querySelector('.recapitulatif'))).toContain('Quantité : 2');
  });

  it('demande les informations de la carte et l’acceptation des conditions de vente', async () => {
    const { page, stable } = await afficher();

    payer(page);
    await stable();

    expect(page.textContent).toContain('Renseignez toutes les informations de la carte');
    expect(page.textContent).toContain('accepter les conditions générales de vente');
    expect(page.querySelector('[role="dialog"]')).toBeNull();
  });

  it('met en forme le numéro de carte et la date d’expiration pendant la saisie', async () => {
    const { page, stable } = await afficher();

    remplirCarte(page);
    await stable();

    expect((page.querySelector('#numero') as HTMLInputElement).value).toBe('4970 1012 3456 5678');
    expect((page.querySelector('#expiration') as HTMLInputElement).value).toBe('12/29');
  });

  it('par carte : vérification par la banque, traitement, puis commande et « Mes commandes »', async () => {
    const naviguer = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const { page, stable } = await afficher();

    remplirCarte(page);
    cocherCgv(page);
    payer(page);
    await stable();

    const banque = page.querySelector('[role="dialog"]') as HTMLElement;
    expect(texte(banque)).toContain('Confirmez votre paiement');
    expect(texte(banque)).toContain('•••• 5678');
    expect(texte(banque)).toContain('299,80 €');
    expect(document.activeElement).toBe(banque);

    // Sans code, la banque redemande
    banque.dispatchEvent(new Event('submit'));
    await stable();
    expect(page.textContent).toContain('Saisissez le code reçu par SMS');

    saisir(page, '#code', '123456');
    (page.querySelector('[role="dialog"]') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await stable();

    expect(texte(page.querySelector('[role="dialog"]'))).toContain('Paiement en cours');
    expect(texte(page.querySelector('[role="dialog"]'))).toContain(
      'Connexion sécurisée à votre banque',
    );
    // La commande ne part qu'à la fin du traitement
    expect(commandes.commander).not.toHaveBeenCalled();

    await attendre(DUREE + 10);
    await stable();
    expect(commandes.commander).toHaveBeenCalledWith('p1', 2);
    expect(naviguer).toHaveBeenCalledWith(['/mes-commandes']);
  });

  it('par Apple Pay : une feuille de paiement à confirmer avec Face ID, que l’on peut annuler', async () => {
    const { page, stable } = await afficher();

    choisir(page, 'apple-pay');
    await stable();
    expect(page.querySelector('#numero')).toBeNull();

    cocherCgv(page);
    payer(page);
    await stable();
    const feuille = page.querySelector('[role="dialog"]') as HTMLElement;
    expect(texte(feuille)).toContain('Apple Pay');
    expect(texte(feuille)).toContain('Confirmer avec Face ID');
    expect(texte(feuille)).toContain('299,80 €');

    (feuille.querySelector('.fermer') as HTMLButtonElement).click();
    await stable();
    expect(page.querySelector('[role="dialog"]')).toBeNull();
    expect(commandes.commander).not.toHaveBeenCalled();
  });

  it('par Google Pay puis PayPal : le compte du membre est affiché', async () => {
    const { page, stable } = await afficher();

    choisir(page, 'google-pay');
    cocherCgv(page);
    payer(page);
    await stable();
    expect(texte(page.querySelector('[role="dialog"]'))).toContain('lucie@petitemaison.test');
    expect(texte(page.querySelector('[role="dialog"]'))).toContain('Continuer');

    (page.querySelector('.fermer') as HTMLButtonElement).click();
    choisir(page, 'paypal');
    payer(page);
    await stable();
    const paypal = page.querySelector('[role="dialog"]') as HTMLElement;
    expect(texte(paypal)).toContain('Connecté en tant que lucie@petitemaison.test');

    (paypal.querySelector('.confirmer') as HTMLButtonElement).click();
    await stable();
    expect(texte(page.querySelector('[role="dialog"]'))).toContain('Paiement en cours');
  });

  it('revient au choix du paiement avec le message du serveur si la commande est refusée', async () => {
    commandes.commander.mockReturnValue(echec(503));
    const { page, stable } = await afficher();

    choisir(page, 'apple-pay');
    cocherCgv(page);
    payer(page);
    await stable();
    (page.querySelector('.confirmer') as HTMLButtonElement).click();
    await attendre(DUREE + 10);
    await stable();

    expect(page.querySelector('[role="dialog"]')).toBeNull();
    expect(page.querySelector('.message.erreur')).not.toBeNull();
  });

  it('indique qu’un produit inconnu ne peut pas être payé', async () => {
    api.produit.mockReturnValue(echec(404));

    expect((await afficher()).page.querySelector('h1')?.textContent).toContain(
      'Paiement impossible',
    );
  });
});
