import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API, configTest } from '../../../testing/config-test';
import { CommandesApiService } from './commandes-api.service';

describe('CommandesApiService', () => {
  let service: CommandesApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), configTest] });
    service = TestBed.inject(CommandesApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('passe une commande avec le produit et la quantité, sans prix ni client', () => {
    service.commander('p1', 2).subscribe();
    const requete = http.expectOne(`${API}/commandes`);

    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ produitId: 'p1', quantite: 2 });
  });

  it('liste les commandes du membre, page par page', () => {
    service.mesCommandes(3).subscribe();
    const requete = http.expectOne((r) => r.url === `${API}/commandes/mes-commandes`);

    expect(requete.request.params.get('page')).toBe('3');
  });
});
