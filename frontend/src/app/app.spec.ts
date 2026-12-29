import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { configTest } from '../testing/config-test';
import { App } from './app';
import { SessionService } from './core/auth/session.service';
import { CompteurNotificationsService } from './core/notifications/compteur-notifications.service';

describe('App', () => {
  const reprendreApresActionDeCompte = vi.fn();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        configTest,
        {
          provide: SessionService,
          useValue: {
            connecte: signal(false),
            pseudo: signal(''),
            estModerateur: signal(false),
            reprendreApresActionDeCompte,
          },
        },
        { provide: CompteurNotificationsService, useValue: { nonLues: signal(0) } },
      ],
    });
  });

  it('propose un lien d’évitement vers le contenu principal', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('a.lien-evitement')?.getAttribute('href')).toBe('#contenu');
    expect(page.querySelector('main#contenu')).not.toBeNull();
  });

  it('reprend, au démarrage, une action de compte revenue de Keycloak', () => {
    TestBed.createComponent(App);

    expect(reprendreApresActionDeCompte).toHaveBeenCalled();
  });
});
