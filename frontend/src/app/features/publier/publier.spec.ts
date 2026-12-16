import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { CATEGORIES, echec, uneAnnonce } from '../../../testing/donnees';
import { TrocApiService } from '../annonces/troc-api.service';
import { Publier } from './publier';

describe('Publier', () => {
  const api = { categories: vi.fn(), publier: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    api.categories.mockReturnValue(of(CATEGORIES));
    api.publier.mockReturnValue(of(uneAnnonce({ id: 'nouvelle' })));
    TestBed.configureTestingModule({
      imports: [Publier],
      providers: [provideRouter([]), { provide: TrocApiService, useValue: api }],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(Publier);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    const saisir = (selecteur: string, valeur: string) => {
      const champ = page.querySelector(selecteur) as HTMLInputElement | HTMLSelectElement;
      champ.value = valeur;
      champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    };
    const choisirDon = () => (page.querySelector('input[value="DON"]') as HTMLInputElement).click();
    const envoyer = async () => {
      (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    const remplir = () => {
      saisir('#titre', '  Figurine de Nosferatu ');
      saisir('#description', 'Figurine en résine, état neuf');
      saisir('#categorie', 'FIGURINES');
    };
    return { fixture, page, saisir, choisirDon, envoyer, remplir };
  }

  it('publie un échange et affiche l’annonce créée', async () => {
    const navigation = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const ecran = await afficher();
    ecran.remplir();
    ecran.saisir('#recherche', 'Un poster de Suspiria');

    await ecran.envoyer();

    expect(api.publier).toHaveBeenCalledWith({
      titre: 'Figurine de Nosferatu',
      description: 'Figurine en résine, état neuf',
      categorie: 'FIGURINES',
      type: 'ECHANGE',
      recherche: 'Un poster de Suspiria',
    });
    expect(navigation).toHaveBeenCalledWith(['/annonces', 'nouvelle']);
  });

  it('masque le champ « recherché » pour un don et n’envoie pas sa valeur', async () => {
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const ecran = await afficher();
    ecran.remplir();
    ecran.saisir('#recherche', 'Valeur saisie avant de changer de type');
    ecran.choisirDon();
    await ecran.fixture.whenStable();

    expect(ecran.page.querySelector('#recherche')).toBeNull();
    await ecran.envoyer();
    expect(api.publier).toHaveBeenCalledWith(expect.objectContaining({ type: 'DON', recherche: null }));
  });

  it('signale les champs à corriger sans appeler le serveur', async () => {
    const ecran = await afficher();
    ecran.saisir('#titre', 'Nos');

    await ecran.envoyer();

    expect(api.publier).not.toHaveBeenCalled();
    expect(ecran.page.querySelector('[role="alert"]')?.textContent).toContain('à corriger');
    expect(ecran.page.querySelector('#erreur-titre')?.textContent).toContain('entre 5 et 100');
    expect(ecran.page.querySelector('#erreur-categorie')?.textContent).toContain('Choisissez');
    expect(ecran.page.querySelector('#titre')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('affiche sous chaque champ le refus du serveur (coordonnées détectées)', async () => {
    api.publier.mockReturnValue(echec(400, { erreurs: { description: 'ne doit pas contenir de coordonnées' } }));
    const ecran = await afficher();
    ecran.remplir();

    await ecran.envoyer();

    expect(ecran.page.querySelector('#erreur-description')?.textContent).toContain('coordonnées');
    expect((ecran.page.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(false);
  });

  it('prévient en cas de limitation de débit', async () => {
    api.publier.mockReturnValue(echec(429));
    const ecran = await afficher();
    ecran.remplir();

    await ecran.envoyer();

    expect(ecran.page.querySelector('[role="alert"]')?.textContent).toContain('patientez');
  });
});
