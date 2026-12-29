import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { CATEGORIES, echec, uneAnnonce } from '../../../testing/donnees';
import { TAILLE_PHOTO_MAX } from '../../shared/modeles';
import { TrocApiService } from '../annonces/troc-api.service';
import { Publier } from './publier';

describe('Publier', () => {
  const api = { categories: vi.fn(), publier: vi.fn(), changerPhoto: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    api.categories.mockReturnValue(of(CATEGORIES));
    api.publier.mockReturnValue(of(uneAnnonce({ id: 'nouvelle' })));
    api.changerPhoto.mockReturnValue(of(uneAnnonce({ id: 'nouvelle', imageId: 'i1' })));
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
    const choisirPhoto = async (fichier: File) => {
      const champ = page.querySelector('#photo') as HTMLInputElement;
      Object.defineProperty(champ, 'files', { value: [fichier], configurable: true });
      champ.dispatchEvent(new Event('change'));
      await fixture.whenStable();
    };
    return { fixture, page, saisir, choisirDon, envoyer, remplir, choisirPhoto };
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

  describe('photo facultative (US13)', () => {
    const photo = () => new File(['octets'], 'figurine.webp', { type: 'image/webp' });

    it('envoie la photo juste après la création, puis affiche l’annonce', async () => {
      const navigation = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      const ecran = await afficher();
      ecran.remplir();
      const fichier = photo();
      await ecran.choisirPhoto(fichier);

      await ecran.envoyer();

      expect(api.changerPhoto).toHaveBeenCalledWith('nouvelle', fichier);
      expect(navigation).toHaveBeenCalledWith(['/annonces', 'nouvelle']);
    });

    it('sans photo, n’envoie rien de plus', async () => {
      vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      const ecran = await afficher();
      ecran.remplir();

      await ecran.envoyer();

      expect(api.publier).toHaveBeenCalled();
      expect(api.changerPhoto).not.toHaveBeenCalled();
    });

    it('refuse localement un autre type de fichier ou une photo de plus de 5 Mo', async () => {
      const ecran = await afficher();

      await ecran.choisirPhoto(new File(['<svg/>'], 'dessin.svg', { type: 'image/svg+xml' }));
      expect(ecran.page.querySelector('#erreur-photo')?.textContent).toContain('JPEG, PNG ou WebP');

      const grosse = photo();
      Object.defineProperty(grosse, 'size', { value: TAILLE_PHOTO_MAX + 1 });
      await ecran.choisirPhoto(grosse);
      expect(ecran.page.querySelector('#erreur-photo')?.textContent).toContain('5 Mo');

      ecran.remplir();
      vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      await ecran.envoyer();
      expect(api.changerPhoto).not.toHaveBeenCalled();
    });

    it('photo refusée par le serveur : l’annonce est publiée sans photo, avec l’explication et un lien', async () => {
      const navigation = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      api.changerPhoto.mockReturnValue(echec(400, { detail: 'Image illisible ou corrompue' }));
      const ecran = await afficher();
      ecran.remplir();
      await ecran.choisirPhoto(photo());

      await ecran.envoyer();

      expect(navigation).not.toHaveBeenCalled();
      expect(ecran.page.querySelector('#erreur-photo')?.textContent).toContain('Image illisible ou corrompue');
      const alerte = ecran.page.querySelector('[role="alert"].message');
      expect(alerte?.textContent).toContain('publiée, mais sans photo');
      expect(alerte?.querySelector('a')?.getAttribute('href')).toBe('/annonces/nouvelle');
      expect(ecran.page.querySelector('button[type="submit"]')).toBeNull();
    });
  });
});
