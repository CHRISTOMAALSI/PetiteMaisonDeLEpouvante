import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { APP_CONFIG } from '../../core/config/app-config';
import { Commande, Page } from '../../shared/modeles';

/** Appels au service commandes, via la gateway. Le jeton est ajouté par l'intercepteur. */
@Injectable({ providedIn: 'root' })
export class CommandesApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(APP_CONFIG).apiUrl}/commandes`;

  /** La commande est acceptée « en attente » : le catalogue la confirme quelques secondes après */
  commander(produitId: string, quantite: number): Observable<Commande> {
    return this.http.post<Commande>(this.url, { produitId, quantite });
  }

  mesCommandes(page: number): Observable<Page<Commande>> {
    return this.http.get<Page<Commande>>(`${this.url}/mes-commandes`, { params: new HttpParams().set('page', page) });
  }
}
