import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { traduireErreur } from '../../../shared/erreurs';
import { Illustration, motifCategorie } from '../../../shared/illustration/illustration';
import { EurosPipe } from '../../../shared/euros.pipe';
import { Categorie, Page, Produit } from '../../../shared/modeles';
import { CatalogueApiService } from '../catalogue-api.service';

/** US6 : produits de la boutique, filtrables par catégorie. */
@Component({
  selector: 'app-boutique',
  imports: [EurosPipe, RouterLink, Illustration],
  templateUrl: './boutique.html',
  styleUrl: './boutique.scss',
})
export class Boutique implements OnInit {
  /** Illustration de la catégorie, pour une annonce ou un produit sans photo */
  protected readonly motif = motifCategorie;

  protected readonly api = inject(CatalogueApiService);

  protected readonly categories = signal<Categorie[]>([]);
  protected readonly categorie = signal<string | null>(null);
  protected readonly resultat = signal<Page<Produit> | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);

  ngOnInit(): void {
    this.api.categories().subscribe({ next: (c) => this.categories.set(c), error: () => undefined });
    this.charger(0);
  }

  protected filtrer(code: string): void {
    this.categorie.set(code || null);
    this.charger(0);
  }

  protected charger(page: number): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.api.produits(this.categorie(), page).subscribe({
      next: (r) => {
        this.resultat.set(r);
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreur.set(traduireErreur(e).message);
        this.chargement.set(false);
      },
    });
  }

  protected libelle(code: string): string {
    return this.categories().find((c) => c.code === code)?.libelle ?? code;
  }
}
