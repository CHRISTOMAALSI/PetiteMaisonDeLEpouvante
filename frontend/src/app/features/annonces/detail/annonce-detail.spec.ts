import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '../../../core/auth/session.service';
import { CATEGORIES, echec, uneAnnonce } from '../../../../testing/donnees';
import { TrocApiService } from '../troc-api.service';
import { AnnonceDetail } from './annonce-detail';

describe('AnnonceDetail', () => {
  const api = {
    categories: vi.fn(),
    annonce: vi.fn(),
    retirer: vi.fn(),
    contacter: vi.fn(),
    urlPhoto: (id: string) => `/photos/${id}`,
  };
  const estModerateur = signal(false);
  const session = { estModerateur, connecte: signal(false), pseudo: signal('victor'), seConnecter: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    estModerateur.set(false);
    session.connecte.set(false);
    session.pseudo.set('victor');
    api.categories.mockReturnValue(of(CATEGORIES));
    api.annonce.mockReturnValue(of(uneAnnonce()));
    api.retirer.mockReturnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [AnnonceDetail],
      providers: [provideRouter([]), { provide: TrocApiService, useValue: api }, { provide: SessionService, useValue: session }],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(AnnonceDetail);
    fixture.componentRef.setInput('id', 'a1');
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  async function saisirMotif(fixture: Awaited<ReturnType<typeof afficher>>['fixture'], motif: string) {
    const page = fixture.nativeElement as HTMLElement;
    const champ = page.querySelector('textarea') as HTMLTextAreaElement;
    champ.value = motif;
    champ.dispatchEvent(new Event('input'));
    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  it('affiche le détail de l’annonce, dont ce qui est recherché en échange', async () => {
    const { page } = await afficher();

    expect(api.annonce).toHaveBeenCalledWith('a1');
    expect(page.querySelector('h1')?.textContent).toContain('Figurine de Nosferatu');
    expect(page.textContent).toContain('Figurine en résine');
    expect(page.textContent).toContain('Un poster de Suspiria');
    expect(page.textContent).toContain('lucie');
  });

  it('n’affiche pas la rubrique « recherché » pour un don', async () => {
    api.annonce.mockReturnValue(of(uneAnnonce({ type: 'DON', recherche: null })));

    expect((await afficher()).page.textContent).not.toContain('Recherché en échange');
  });

  it('indique qu’une annonce retirée ou inconnue est indisponible', async () => {
    api.annonce.mockReturnValue(echec(404));
    const { page } = await afficher();

    expect(page.querySelector('h1')?.textContent).toContain('indisponible');
    expect(page.querySelector('[role="alert"]')?.textContent).toContain("n'existe pas");
  });

  it('ne propose pas la modération à un membre', async () => {
    expect((await afficher()).page.querySelector('.moderation')).toBeNull();
  });

  it('permet à un modérateur de retirer l’annonce avec un motif', async () => {
    estModerateur.set(true);
    const navigation = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const { fixture } = await afficher();

    await saisirMotif(fixture, '  Coordonnées dans la description  ');

    expect(api.retirer).toHaveBeenCalledWith('a1', 'Coordonnées dans la description');
    expect(navigation).toHaveBeenCalledWith(['/annonces'], expect.objectContaining({ state: expect.anything() }));
  });

  it('refuse un motif trop court sans appeler le serveur', async () => {
    estModerateur.set(true);
    const { fixture, page } = await afficher();

    await saisirMotif(fixture, 'court');

    expect(api.retirer).not.toHaveBeenCalled();
    expect(page.querySelector('#erreur-motif')?.textContent).toContain('10 à 500');
    expect(page.querySelector('textarea')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('affiche l’erreur du serveur si le retrait échoue', async () => {
    estModerateur.set(true);
    api.retirer.mockReturnValue(echec(403));
    const { fixture, page } = await afficher();

    await saisirMotif(fixture, 'Contenu contraire à la charte');

    expect(page.querySelector('#erreur-motif')?.textContent).toContain('droits');
    expect((page.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(false);
  });

  it('affiche la photo de l’annonce, avec un texte alternatif (US13)', async () => {
    api.annonce.mockReturnValue(of(uneAnnonce({ imageId: 'i1' })));
    const { page } = await afficher();

    const photo = page.querySelector('img.photo');
    expect(photo?.getAttribute('src')).toBe('/photos/i1');
    expect(photo?.getAttribute('alt')).toBe('Photo : Figurine de Nosferatu');
  });

  it('n’affiche aucune image pour une annonce sans photo', async () => {
    const { page } = await afficher();

    expect(page.querySelector('img')).toBeNull();
    expect(page.querySelector('app-illustration')).not.toBeNull();
  });

  describe('contacter l’auteur (US15)', () => {
    async function ecrire(fixture: Awaited<ReturnType<typeof afficher>>['fixture'], texte: string) {
      const page = fixture.nativeElement as HTMLElement;
      const champ = page.querySelector('#message-contact') as HTMLTextAreaElement;
      champ.value = texte;
      champ.dispatchEvent(new Event('input'));
      (champ.closest('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    }

    it('propose à un visiteur de se connecter, pour revenir ensuite sur l’annonce', async () => {
      const { page } = await afficher();

      expect(page.querySelector('#titre-contact')?.textContent).toContain('Contacter lucie');
      expect(page.querySelector('#message-contact')).toBeNull();
      const bouton = Array.from(page.querySelectorAll('button')).find((b) =>
        b.textContent?.includes('Se connecter pour contacter'),
      );
      bouton?.click();
      expect(session.seConnecter).toHaveBeenCalledWith('/annonces/a1');
    });

    it('envoie le premier message puis ouvre la conversation', async () => {
      session.connecte.set(true);
      api.contacter.mockReturnValue(of({ id: 'c1' }));
      const { fixture } = await afficher();
      const navigation = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

      await ecrire(fixture, '  Toujours disponible ?  ');

      expect(api.contacter).toHaveBeenCalledWith('a1', 'Toujours disponible ?');
      expect(navigation).toHaveBeenCalledWith(['/messages'], { queryParams: { conversation: 'c1' } });
    });

    it('n’envoie pas un message vide et affiche le refus du serveur (coordonnées)', async () => {
      session.connecte.set(true);
      const { fixture, page } = await afficher();

      await ecrire(fixture, '   ');
      expect(api.contacter).not.toHaveBeenCalled();

      api.contacter.mockReturnValue(
        echec(400, { erreurs: { texte: 'les coordonnées (email, téléphone, lien) sont interdites dans un message' } }),
      );
      await ecrire(fixture, 'Mon numéro : 06 12 34 56 78');
      expect(page.querySelector('#erreur-contact')?.textContent).toContain('coordonnées');
    });

    it('renvoie l’auteur vers ses messages au lieu de lui proposer de se contacter', async () => {
      session.connecte.set(true);
      session.pseudo.set('lucie');
      const { page } = await afficher();

      expect(page.querySelector('#message-contact')).toBeNull();
      expect(page.querySelector('.contact a[href="/messages"]')).not.toBeNull();
    });
  });
});
