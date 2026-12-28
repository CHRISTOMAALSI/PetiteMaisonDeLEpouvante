import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API, configTest } from '../../../testing/config-test';
import { CatalogueApiService } from './catalogue-api.service';

describe('CatalogueApiService', () => {
  let service: CatalogueApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), configTest] });
    service = TestBed.inject(CatalogueApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('récupère les catégories', () => {
    service.categories().subscribe();

    expect(http.expectOne(`${API}/catalogue/categories`).request.method).toBe('GET');
  });

  it('liste les produits d’une catégorie, page par page, ou sans filtre', () => {
    service.produits('FIGURINES', 1).subscribe();
    const filtree = http.expectOne((r) => r.url === `${API}/catalogue/produits` && r.params.has('categorie'));
    expect(filtree.request.params.get('categorie')).toBe('FIGURINES');
    expect(filtree.request.params.get('page')).toBe('1');

    service.produits(null, 0).subscribe();
    expect(http.expectOne((r) => r.url === `${API}/catalogue/produits`).request.params.has('categorie')).toBe(false);
  });

  it('consulte un produit et construit l’adresse de sa photo en protégeant les identifiants', () => {
    service.produit('a/b').subscribe();

    expect(http.expectOne(`${API}/catalogue/produits/a%2Fb`).request.method).toBe('GET');
    expect(service.urlImage('i/1')).toBe(`${API}/catalogue/images/i%2F1`);
  });

  it('crée un produit et règle son stock', () => {
    const produit = { nom: 'Figurine', description: 'Une figurine rare', categorie: 'FIGURINES', prixCentimes: 1999,
      stock: 3, exclusif: false, limiteParClient: 5 };
    service.creer(produit).subscribe();
    const creation = http.expectOne(`${API}/catalogue/produits`);
    expect(creation.request.method).toBe('POST');
    expect(creation.request.body).toEqual(produit);

    service.reglerStock('p1', 12).subscribe();
    const stock = http.expectOne(`${API}/catalogue/produits/p1/stock`);
    expect(stock.request.method).toBe('PUT');
    expect(stock.request.body).toEqual({ stock: 12 });
  });

  it('envoie la photo dans un formulaire multipart, champ « image »', () => {
    const fichier = new File(['octets'], 'photo.jpg', { type: 'image/jpeg' });
    service.changerImage('p1', fichier).subscribe();
    const requete = http.expectOne(`${API}/catalogue/produits/p1/image`);

    expect(requete.request.method).toBe('PUT');
    expect((requete.request.body as FormData).get('image')).toBe(fichier);
  });
});
