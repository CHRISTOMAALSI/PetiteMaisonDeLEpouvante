import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API, configTest } from '../../../testing/config-test';
import { NotificationsApiService } from './notifications-api.service';

describe('NotificationsApiService', () => {
  let service: NotificationsApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), configTest] });
    service = TestBed.inject(NotificationsApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit les centres d’intérêt du membre', () => {
    let resultat: string[] = [];
    service.centresInteret().subscribe((c) => (resultat = c));
    http.expectOne(`${API}/notifications/centres-interet`).flush({ categories: ['FILMS'] });

    expect(resultat).toEqual(['FILMS']);
  });

  it('remplace les centres d’intérêt du membre', () => {
    let resultat: string[] = [];
    service.enregistrerCentresInteret(['FILMS', 'JEUX']).subscribe((c) => (resultat = c));
    const requete = http.expectOne(`${API}/notifications/centres-interet`);

    expect(requete.request.method).toBe('PUT');
    expect(requete.request.body).toEqual({ categories: ['FILMS', 'JEUX'] });
    requete.flush({ categories: ['FILMS', 'JEUX'] });
    expect(resultat).toEqual(['FILMS', 'JEUX']);
  });

  it('liste les notifications page par page', () => {
    service.mesNotifications(1).subscribe();
    const requete = http.expectOne((r) => r.url === `${API}/notifications/mes-notifications`);

    expect(requete.request.params.get('page')).toBe('1');
  });

  it('marque une notification comme lue', () => {
    service.marquerLue('n1').subscribe();

    expect(http.expectOne(`${API}/notifications/mes-notifications/n1/lue`).request.method).toBe('POST');
  });
});
