import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { APP_CONFIG } from '../../core/config/app-config';
import {
  Annonce,
  Categorie,
  Conversation,
  ConversationDetail,
  MessageConversation,
  MonAnnonce,
  NouvelleAnnonce,
  Page,
} from '../../shared/modeles';

/** Appels au service troc, via la gateway. Le jeton est ajouté par l'intercepteur. */
@Injectable({ providedIn: 'root' })
export class TrocApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(APP_CONFIG).apiUrl}/troc`;

  categories(): Observable<Categorie[]> {
    return this.http.get<Categorie[]>(`${this.url}/categories`);
  }

  annonces(categorie: string | null, page: number): Observable<Page<Annonce>> {
    let params = new HttpParams().set('page', page);
    if (categorie) {
      params = params.set('categorie', categorie);
    }
    return this.http.get<Page<Annonce>>(`${this.url}/annonces`, { params });
  }

  annonce(id: string): Observable<Annonce> {
    return this.http.get<Annonce>(`${this.url}/annonces/${encodeURIComponent(id)}`);
  }

  publier(annonce: NouvelleAnnonce): Observable<Annonce> {
    return this.http.post<Annonce>(`${this.url}/annonces`, annonce);
  }

  /** US13 : photo de l'annonce, envoyée par son auteur (formulaire multipart, champ « photo ») */
  changerPhoto(id: string, fichier: File): Observable<Annonce> {
    const formulaire = new FormData();
    formulaire.append('photo', fichier);
    return this.http.put<Annonce>(`${this.url}/annonces/${encodeURIComponent(id)}/photo`, formulaire);
  }

  /** Adresse de la photo d'une annonce publiée */
  urlPhoto(imageId: string): string {
    return `${this.url}/images/${encodeURIComponent(imageId)}`;
  }

  mesAnnonces(page: number): Observable<Page<MonAnnonce>> {
    return this.http.get<Page<MonAnnonce>>(`${this.url}/mes-annonces`, { params: new HttpParams().set('page', page) });
  }

  cloturer(id: string): Observable<void> {
    return this.http.post<void>(`${this.url}/annonces/${encodeURIComponent(id)}/cloture`, null);
  }

  retirer(id: string, motif: string): Observable<void> {
    return this.http.post<void>(`${this.url}/annonces/${encodeURIComponent(id)}/retrait`, { motif });
  }

  /** US15 : contacter l'auteur (crée la conversation, ou y ajoute le message si elle existe) */
  contacter(annonceId: string, texte: string): Observable<Conversation> {
    return this.http.post<Conversation>(
      `${this.url}/annonces/${encodeURIComponent(annonceId)}/conversations`,
      { texte },
    );
  }

  conversations(): Observable<Conversation[]> {
    return this.http.get<Conversation[]>(`${this.url}/conversations`);
  }

  /** Le fil d'une conversation ; l'ouvrir le marque comme lu */
  conversation(id: string): Observable<ConversationDetail> {
    return this.http.get<ConversationDetail>(
      `${this.url}/conversations/${encodeURIComponent(id)}/messages`,
    );
  }

  repondre(id: string, texte: string): Observable<MessageConversation> {
    return this.http.post<MessageConversation>(
      `${this.url}/conversations/${encodeURIComponent(id)}/messages`,
      { texte },
    );
  }

  messagesNonLus(): Observable<number> {
    return this.http
      .get<{ nonLus: number }>(`${this.url}/conversations/non-lus`)
      .pipe(map((r) => r.nonLus));
  }
}
