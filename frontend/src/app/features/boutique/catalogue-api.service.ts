import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { APP_CONFIG } from '../../core/config/app-config';
import { Categorie, NouveauProduit, Page, Produit } from '../../shared/modeles';

/** Appels au service catalogue, via la gateway. Le jeton est ajouté par l'intercepteur. */
@Injectable({ providedIn: 'root' })
export class CatalogueApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(APP_CONFIG).apiUrl}/catalogue`;

  categories(): Observable<Categorie[]> {
    return this.http.get<Categorie[]>(`${this.url}/categories`);
  }

  produits(categorie: string | null, page: number): Observable<Page<Produit>> {
    let params = new HttpParams().set('page', page);
    if (categorie) {
      params = params.set('categorie', categorie);
    }
    return this.http.get<Page<Produit>>(`${this.url}/produits`, { params });
  }

  produit(id: string): Observable<Produit> {
    return this.http.get<Produit>(`${this.url}/produits/${encodeURIComponent(id)}`);
  }

  /** Adresse de la photo, servie par le catalogue (mise en cache : une nouvelle photo a un nouvel id) */
  urlImage(imageId: string): string {
    return `${this.url}/images/${encodeURIComponent(imageId)}`;
  }

  creer(produit: NouveauProduit): Observable<Produit> {
    return this.http.post<Produit>(`${this.url}/produits`, produit);
  }

  reglerStock(id: string, stock: number): Observable<Produit> {
    return this.http.put<Produit>(`${this.url}/produits/${encodeURIComponent(id)}/stock`, { stock });
  }

  changerImage(id: string, fichier: File): Observable<Produit> {
    const formulaire = new FormData();
    formulaire.append('image', fichier);
    return this.http.put<Produit>(`${this.url}/produits/${encodeURIComponent(id)}/image`, formulaire);
  }
}
