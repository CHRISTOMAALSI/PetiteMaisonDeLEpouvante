import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { TrocApiService } from '../../features/annonces/troc-api.service';
import { NotificationsApiService } from '../../features/mon-espace/notifications-api.service';
import { SessionService } from '../auth/session.service';
import { CompteurNotificationsService, INTERVALLE_COMPTEUR_MS } from './compteur-notifications.service';

describe('CompteurNotificationsService', () => {
  const connecte = signal(false);
  const api = { mesNotifications: vi.fn() };
  const troc = { messagesNonLus: vi.fn() };

  beforeEach(() => {
    vi.useFakeTimers();
    connecte.set(false);
    api.mesNotifications.mockReset().mockReturnValue(of({ nonLues: 3 }));
    troc.messagesNonLus.mockReset().mockReturnValue(of(2));
    TestBed.configureTestingModule({
      providers: [
        { provide: SessionService, useValue: { connecte } },
        { provide: NotificationsApiService, useValue: api },
        { provide: TrocApiService, useValue: troc },
      ],
    });
  });

  afterEach(() => vi.useRealTimers());

  it('n’interroge pas le serveur pour un visiteur', () => {
    const compteur = TestBed.inject(CompteurNotificationsService);
    TestBed.tick();

    expect(api.mesNotifications).not.toHaveBeenCalled();
    expect(troc.messagesNonLus).not.toHaveBeenCalled();
    expect(compteur.total()).toBe(0);
  });

  it('charge le nombre de non lues à la connexion puis le rafraîchit régulièrement', () => {
    const compteur = TestBed.inject(CompteurNotificationsService);
    connecte.set(true);
    TestBed.tick();

    expect(compteur.nonLues()).toBe(3);
    expect(compteur.messagesNonLus()).toBe(2);
    expect(compteur.total()).toBe(5);

    api.mesNotifications.mockReturnValue(of({ nonLues: 5 }));
    vi.advanceTimersByTime(INTERVALLE_COMPTEUR_MS);

    expect(compteur.nonLues()).toBe(5);
    expect(api.mesNotifications).toHaveBeenCalledTimes(2);
  });

  it('remet le compteur à zéro et arrête le rafraîchissement à la déconnexion', () => {
    const compteur = TestBed.inject(CompteurNotificationsService);
    connecte.set(true);
    TestBed.tick();
    connecte.set(false);
    TestBed.tick();
    vi.advanceTimersByTime(INTERVALLE_COMPTEUR_MS * 3);

    expect(compteur.nonLues()).toBe(0);
    expect(compteur.messagesNonLus()).toBe(0);
    expect(api.mesNotifications).toHaveBeenCalledTimes(1);
  });

  it('garde la dernière valeur connue si le service est momentanément indisponible', () => {
    const compteur = TestBed.inject(CompteurNotificationsService);
    connecte.set(true);
    TestBed.tick();
    api.mesNotifications.mockReturnValue(throwError(() => new Error('indisponible')));
    troc.messagesNonLus.mockReturnValue(throwError(() => new Error('indisponible')));

    compteur.rafraichir();

    expect(compteur.nonLues()).toBe(3);
    expect(compteur.messagesNonLus()).toBe(2);
  });
});
