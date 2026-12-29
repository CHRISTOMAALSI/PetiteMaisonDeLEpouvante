import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { SessionService } from '../../core/auth/session.service';
import { ApparitionDirective } from '../../shared/apparition.directive';
import { EurosPipe } from '../../shared/euros.pipe';
import { Illustration, motifCategorie } from '../../shared/illustration/illustration';
import { Annonce, Produit } from '../../shared/modeles';
import { TrocApiService } from '../annonces/troc-api.service';
import { ARTICLES } from '../articles/articles';
import { DecorAccueil } from './decor/decor-accueil';
import { CatalogueApiService } from '../boutique/catalogue-api.service';

/** Nombre de produits, d'annonces et d'articles mis en avant */
const A_LA_UNE = 3;

/** Contenu chargé depuis l'API : null tant qu'il n'est pas arrivé, 'erreur' si le service ne répond pas */
type Chargement<T> = T[] | null | 'erreur';

/**
 * Page d'accueil : présente la maison et son univers, puis met en avant les nouveautés de la boutique,
 * les dernières annonces de troc et les derniers articles (US14). Accessible à tout internaute.
 */
@Component({
  selector: 'app-accueil',
  imports: [DecorAccueil, DatePipe, RouterLink, EurosPipe, Illustration, ApparitionDirective],
  templateUrl: './accueil.html',
  styleUrl: './accueil.scss',
})
export class Accueil implements OnInit {
  protected readonly session = inject(SessionService);
  protected readonly catalogue = inject(CatalogueApiService);
  protected readonly troc = inject(TrocApiService);

  protected readonly produits = signal<Chargement<Produit>>(null);
  protected readonly annonces = signal<Chargement<Annonce>>(null);
  protected readonly articles = ARTICLES.slice(0, A_LA_UNE);
  /** Illustration de la catégorie, pour un produit ou une annonce sans photo */
  protected readonly motif = motifCategorie;

  ngOnInit(): void {
    // Les deux listes sont triées des plus récentes aux plus anciennes par les services
    this.catalogue.produits(null, 0).subscribe({
      next: (page) => this.produits.set(page.contenu.slice(0, A_LA_UNE)),
      error: () => this.produits.set('erreur'),
    });
    this.troc.annonces(null, 0).subscribe({
      next: (page) => this.annonces.set(page.contenu.slice(0, A_LA_UNE)),
      error: () => this.annonces.set('erreur'),
    });
  }

  /** Aide pour le gabarit : la liste si elle est chargée, sinon null */
  protected liste<T>(valeur: Chargement<T>): T[] | null {
    return Array.isArray(valeur) ? valeur : null;
  }
}
