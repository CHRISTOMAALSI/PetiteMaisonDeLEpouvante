import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { configTest } from '../../../testing/config-test';
import { Profil, SessionService } from '../../core/auth/session.service';
import { MonCompte } from './mon-compte';

describe('MonCompte (US11)', () => {
  const PROFIL: Profil = {
    pseudo: 'lucie',
    email: 'lucie@exemple.fr',
    emailVerifie: true,
    prenom: 'Lucie',
    nom: null,
  };
  const profil = signal<Profil>(PROFIL);
  const session = {
    profil,
    roles: signal(['default-roles-petitemaison', 'MEMBRE', 'MODERATEUR']),
    agirSurLeCompte: vi.fn(),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    profil.set(PROFIL);
    TestBed.configureTestingModule({
      imports: [MonCompte],
      providers: [configTest, { provide: SessionService, useValue: session }],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(MonCompte);
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  const bouton = (page: HTMLElement, texte: string) =>
    [...page.querySelectorAll('button')].find((b) => b.textContent?.includes(texte))!;

  it('affiche le profil du membre et ses rôles, sans les rôles techniques', async () => {
    const { page } = await afficher();
    const profilAffiche = page.querySelector('.profil')!.textContent!;

    expect(profilAffiche).toContain('lucie');
    expect(profilAffiche).toContain('lucie@exemple.fr');
    expect(profilAffiche).toContain('vérifiée');
    expect(profilAffiche).toContain('Lucie');
    expect(profilAffiche).toContain('Non renseigné');
    expect(profilAffiche).toContain('Membre');
    expect(profilAffiche).toContain('Modérateur');
    expect(profilAffiche).not.toContain('default-roles');
  });

  it('signale une adresse non vérifiée', async () => {
    profil.set({
      pseudo: 'lucie',
      email: 'l@exemple.fr',
      emailVerifie: false,
      prenom: null,
      nom: null,
    });

    expect((await afficher()).page.querySelector('.profil .etiquette')?.textContent).toBe(
      'non vérifiée',
    );
  });

  it('signale une adresse absente', async () => {
    profil.set({ pseudo: 'lucie', email: null, emailVerifie: false, prenom: null, nom: null });
    const { page } = await afficher();

    expect(page.querySelector('.profil')?.textContent).toContain('Non renseignée');
    expect(page.querySelector('.profil .etiquette')?.textContent).not.toContain('vérifiée');
  });

  it('modifie le profil et le mot de passe dans les formulaires de Keycloak', async () => {
    const { page } = await afficher();

    bouton(page, 'Modifier mon profil').click();
    bouton(page, 'Changer mon mot de passe').click();

    expect(session.agirSurLeCompte).toHaveBeenNthCalledWith(1, 'UPDATE_PROFILE');
    expect(session.agirSurLeCompte).toHaveBeenNthCalledWith(2, 'UPDATE_PASSWORD');
  });

  it('propose la liste des sessions ouvertes, avec un retour vers Mon compte', async () => {
    const { page } = await afficher();
    const lien = page.querySelector('a.lien-sessions')?.getAttribute('href');

    expect(lien).toMatch(
      /^http:\/\/idp\/account\/account-security\/device-activity\?referrer=front&referrer_uri=/,
    );
    expect(lien).toContain(encodeURIComponent('/mon-compte'));
  });

  it('demande une confirmation avant de supprimer le compte', async () => {
    const { fixture, page } = await afficher();

    bouton(page, 'Supprimer mon compte').click();
    await fixture.whenStable();
    expect(session.agirSurLeCompte).not.toHaveBeenCalled();

    bouton(page, 'Annuler').click();
    await fixture.whenStable();
    expect(page.textContent).not.toContain('Oui, supprimer');

    bouton(page, 'Supprimer mon compte').click();
    await fixture.whenStable();
    bouton(page, 'Oui, supprimer mon compte').click();
    expect(session.agirSurLeCompte).toHaveBeenCalledWith('delete_account');
  });
});
