import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API, configTest } from '../../../testing/config-test';
import { TrocApiService } from './troc-api.service';

describe('TrocApiService', () => {
  let service: TrocApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), configTest] });
    service = TestBed.inject(TrocApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('récupère les catégories', () => {
    service.categories().subscribe();

    expect(http.expectOne(`${API}/troc/categories`).request.method).toBe('GET');
  });

  it('liste les annonces d’une catégorie, page par page', () => {
    service.annonces('FIGURINES', 2).subscribe();
    const requete = http.expectOne((r) => r.url === `${API}/troc/annonces`);

    expect(requete.request.params.get('categorie')).toBe('FIGURINES');
    expect(requete.request.params.get('page')).toBe('2');
  });

  it('liste toutes les annonces sans filtre de catégorie', () => {
    service.annonces(null, 0).subscribe();
    const requete = http.expectOne((r) => r.url === `${API}/troc/annonces`);

    expect(requete.request.params.has('categorie')).toBe(false);
  });

  it('consulte une annonce en protégeant l’identifiant dans l’adresse', () => {
    service.annonce('a/b').subscribe();

    expect(http.expectOne(`${API}/troc/annonces/a%2Fb`).request.method).toBe('GET');
  });

  it('publie une annonce', () => {
    const annonce = { titre: 'Figurine', description: 'Une figurine rare', categorie: 'FIGURINES', type: 'DON' as const, recherche: null };
    service.publier(annonce).subscribe();
    const requete = http.expectOne(`${API}/troc/annonces`);

    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual(annonce);
  });

  it('retire une annonce avec un motif', () => {
    service.retirer('42', 'Contenu interdit').subscribe();
    const requete = http.expectOne(`${API}/troc/annonces/42/retrait`);

    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ motif: 'Contenu interdit' });
  });

  it('liste les annonces du membre connecté', () => {
    service.mesAnnonces(1).subscribe();
    const requete = http.expectOne(`${API}/troc/mes-annonces?page=1`);

    expect(requete.request.method).toBe('GET');
  });

  it('clôture une annonce', () => {
    service.cloturer('42').subscribe();
    const requete = http.expectOne(`${API}/troc/annonces/42/cloture`);

    expect(requete.request.method).toBe('POST');
  });

  it('envoie la photo d’une annonce dans un formulaire multipart, champ « photo » (US13)', () => {
    const fichier = new File(['octets'], 'photo.jpg', { type: 'image/jpeg' });
    service.changerPhoto('a/1', fichier).subscribe();
    const requete = http.expectOne(`${API}/troc/annonces/a%2F1/photo`);

    expect(requete.request.method).toBe('PUT');
    expect((requete.request.body as FormData).get('photo')).toBe(fichier);
    expect(service.urlPhoto('i/1')).toBe(`${API}/troc/images/i%2F1`);
  });

  it('contacte l’auteur d’une annonce avec un premier message (US15)', () => {
    service.contacter('a1', 'Toujours disponible ?').subscribe();
    const requete = http.expectOne(`${API}/troc/annonces/a1/conversations`);

    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ texte: 'Toujours disponible ?' });
  });

  it('liste les conversations, lit un fil et y répond', () => {
    service.conversations().subscribe();
    expect(http.expectOne(`${API}/troc/conversations`).request.method).toBe('GET');

    service.conversation('c/1').subscribe();
    expect(http.expectOne(`${API}/troc/conversations/c%2F1/messages`).request.method).toBe('GET');

    service.repondre('c1', 'Samedi ?').subscribe();
    const reponse = http.expectOne(`${API}/troc/conversations/c1/messages`);
    expect(reponse.request.method).toBe('POST');
    expect(reponse.request.body).toEqual({ texte: 'Samedi ?' });
  });

  it('donne le nombre de messages non lus', () => {
    let nonLus = -1;
    service.messagesNonLus().subscribe((n) => (nonLus = n));
    http.expectOne(`${API}/troc/conversations/non-lus`).flush({ nonLus: 4 });

    expect(nonLus).toBe(4);
  });
});
