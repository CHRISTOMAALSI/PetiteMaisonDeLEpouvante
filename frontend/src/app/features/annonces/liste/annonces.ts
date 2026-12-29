import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { Annonce, Categorie, Page } from '../../../shared/modeles';
import { traduireErreur } from '../../../shared/erreurs';
import { Illustration, motifCategorie } from '../../../shared/illustration/illustration';
import { TrocApiService } from '../troc-api.service';

/** US1 : annonces publiées, les plus récentes d'abord, filtrables par catégorie. */
@Component({
  selector: 'app-annonces',
  imports: [RouterLink, DatePipe, Illustration],
  templateUrl: './annonces.html',
  styleUrl: './annonces.scss',
})
export class Annonces implements OnInit {
  /** Illustration de la catégorie, pour une annonce ou un produit sans photo */
  protected readonly motif = motifCategorie;

  protected readonly api = inject(TrocApiService);

  protected readonly categories = signal<Categorie[]>([]);
  protected readonly categorie = signal<string | null>(null);
  protected readonly resultat = signal<Page<Annonce> | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  /** Message transmis par la page précédente (ex. après le retrait d'une annonce) */
  protected readonly information = signal<string | null>(
    (globalThis.history?.state as { message?: string } | undefined)?.message ?? null,
  );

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
    this.api.annonces(this.categorie(), page).subscribe({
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
