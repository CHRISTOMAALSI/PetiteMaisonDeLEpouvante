import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { SessionService } from '../../../core/auth/session.service';
import { traduireErreur } from '../../../shared/erreurs';
import { Illustration, motifCategorie } from '../../../shared/illustration/illustration';
import { Annonce, Categorie } from '../../../shared/modeles';
import { TrocApiService } from '../troc-api.service';

/** Détail d'une annonce (US1), contact de l'auteur (US15) et retrait par un modérateur (US3). */
@Component({
  selector: 'app-annonce-detail',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, Illustration],
  templateUrl: './annonce-detail.html',
  styleUrl: './annonce-detail.scss',
})
export class AnnonceDetail implements OnInit {
  /** Illustration de la catégorie, pour une annonce sans photo */
  protected readonly motifIllustration = motifCategorie;

  protected readonly api = inject(TrocApiService);
  private readonly router = inject(Router);
  protected readonly session = inject(SessionService);

  /** Identifiant lu dans l'adresse (/annonces/:id) */
  readonly id = input.required<string>();

  protected readonly annonce = signal<Annonce | null>(null);
  protected readonly categories = signal<Categorie[]>([]);
  protected readonly erreur = signal<string | null>(null);

  protected readonly motif = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.minLength(10), Validators.maxLength(500)],
  });
  protected readonly formulaireRetrait = new FormGroup({ motif: this.motif });
  protected readonly erreurRetrait = signal<string | null>(null);
  protected readonly envoiEnCours = signal(false);

  /** Affichage seulement : le service troc refuse de toute façon qu'un auteur se contacte */
  protected readonly estAuteur = computed(
    () => this.session.connecte() && this.annonce()?.auteur === this.session.pseudo(),
  );
  protected readonly messageContact = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(1000)],
  });
  protected readonly formulaireContact = new FormGroup({ texte: this.messageContact });
  protected readonly erreurContact = signal<string | null>(null);
  protected readonly contactEnCours = signal(false);

  ngOnInit(): void {
    this.api.categories().subscribe({ next: (c) => this.categories.set(c), error: () => undefined });
    this.api.annonce(this.id()).subscribe({
      next: (a) => this.annonce.set(a),
      error: (e) => this.erreur.set(traduireErreur(e).message),
    });
  }

  protected libelle(code: string): string {
    return this.categories().find((c) => c.code === code)?.libelle ?? code;
  }

  /** US15 : premier message à l'auteur, puis suite de la conversation dans « Mes messages » */
  protected contacter(): void {
    this.messageContact.markAsTouched();
    if (this.messageContact.invalid || !this.messageContact.value.trim() || this.contactEnCours()) {
      return;
    }
    this.contactEnCours.set(true);
    this.erreurContact.set(null);
    this.api.contacter(this.id(), this.messageContact.value.trim()).subscribe({
      next: (c) => this.router.navigate(['/messages'], { queryParams: { conversation: c.id } }),
      error: (e) => {
        const erreur = traduireErreur(e);
        this.erreurContact.set(erreur.champs['texte'] ?? erreur.message);
        this.contactEnCours.set(false);
      },
    });
  }

  protected retirer(): void {
    this.motif.markAsTouched();
    if (this.motif.invalid || this.envoiEnCours()) {
      return;
    }
    this.envoiEnCours.set(true);
    this.erreurRetrait.set(null);
    this.api.retirer(this.id(), this.motif.value.trim()).subscribe({
      next: () => this.router.navigate(['/annonces'], { state: { message: "L'annonce a été retirée." } }),
      error: (e) => {
        const erreur = traduireErreur(e);
        this.erreurRetrait.set(erreur.champs['motif'] ?? erreur.message);
        this.envoiEnCours.set(false);
      },
    });
  }
}
