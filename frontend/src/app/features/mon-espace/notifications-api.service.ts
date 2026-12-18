import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { APP_CONFIG } from '../../core/config/app-config';
import { MesNotifications } from '../../shared/modeles';

/** Appels au service notifications, via la gateway. Le membre est identifié par son jeton. */
@Injectable({ providedIn: 'root' })
export class NotificationsApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(APP_CONFIG).apiUrl}/notifications`;

  centresInteret(): Observable<string[]> {
    return this.http
      .get<{ categories: string[] }>(`${this.url}/centres-interet`)
      .pipe(map((r) => r.categories));
  }

  enregistrerCentresInteret(categories: string[]): Observable<string[]> {
    return this.http
      .put<{ categories: string[] }>(`${this.url}/centres-interet`, { categories })
      .pipe(map((r) => r.categories));
  }

  mesNotifications(page = 0): Observable<MesNotifications> {
    return this.http.get<MesNotifications>(`${this.url}/mes-notifications`, {
      params: new HttpParams().set('page', page),
    });
  }

  marquerLue(id: string): Observable<void> {
    return this.http.post<void>(`${this.url}/mes-notifications/${encodeURIComponent(id)}/lue`, null);
  }
}
