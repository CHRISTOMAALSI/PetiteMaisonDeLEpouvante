import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { SessionService } from '../../../core/auth/session.service';
import { CATEGORIES, echec, uneAnnonce } from '../../../../testing/donnees';
import { TrocApiService } from '../troc-api.service';
import { AnnonceDetail } from './annonce-detail';

describe('AnnonceDetail', () => {
  const api = { categories: vi.fn(), annonce: vi.fn(), retirer: vi.fn(), urlPhoto: (id: string) => `/photos/${id}` };
  const estModerateur = signal(false);

  beforeEach(() => {
    vi.clearAllMocks();
    estModerateur.set(false);
    api.categories.mockReturnValue(of(CATEGORIES));
    api.annonce.mockReturnValue(of(uneAnnonce()));
    api.retirer.mockReturnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [AnnonceDetail],
      providers: [provideRouter([]), { provide: TrocApiService, useValue: api }, { provide: SessionService, useValue: { estModerateur } }],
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
});
