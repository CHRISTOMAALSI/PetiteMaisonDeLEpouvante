import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { traduireErreur } from '../../shared/erreurs';
import { Annonce, Categorie, TAILLE_PHOTO_MAX, TypeAnnonce } from '../../shared/modeles';
import { TrocApiService } from '../annonces/troc-api.service';

const TYPES_PHOTO = ['image/jpeg', 'image/png', 'image/webp'];

/**
 * US2 : publier une annonce. Les règles reprennent celles du serveur, pour prévenir
 * l'utilisateur au plus tôt ; le serveur reste seul juge (il refuse aussi les coordonnées).
 * US13 : photo facultative, envoyée juste après la création de l'annonce.
 */
@Component({
  selector: 'app-publier',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './publier.html',
})
export class Publier implements OnInit {
  private readonly api = inject(TrocApiService);
  private readonly router = inject(Router);

  protected readonly categories = signal<Categorie[]>([]);
  protected readonly erreurGenerale = signal<string | null>(null);
  protected readonly erreursServeur = signal<Record<string, string>>({});
  protected readonly envoiEnCours = signal(false);

  /** Photo choisie (facultative), et refus éventuel, local ou du serveur */
  protected readonly photo = signal<File | null>(null);
  protected readonly erreurPhoto = signal<string | null>(null);
  /** Annonce publiée dont la photo a été refusée par le serveur : elle existe, sans photo */
  protected readonly publieeSansPhoto = signal<Annonce | null>(null);

  protected readonly formulaire = new FormGroup({
    titre: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(5), Validators.maxLength(100)],
    }),
    description: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(10), Validators.maxLength(2000)],
    }),
    categorie: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    type: new FormControl<TypeAnnonce>('ECHANGE', { nonNullable: true }),
    recherche: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(200)] }),
  });

  /** Le champ « recherché en échange » n'a de sens que pour un échange */
  private readonly type = toSignal(this.formulaire.controls.type.valueChanges, {
    initialValue: this.formulaire.controls.type.value,
  });
  protected readonly estEchange = computed(() => this.type() === 'ECHANGE');

  ngOnInit(): void {
    this.api.categories().subscribe({
      next: (c) => this.categories.set(c),
      error: (e) => this.erreurGenerale.set(traduireErreur(e).message),
    });
  }

  /** Message d'erreur d'un champ : celui du serveur en priorité, sinon la règle locale non respectée */
  protected erreur(champ: keyof typeof this.formulaire.controls): string | null {
    const serveur = this.erreursServeur()[champ];
    if (serveur) {
      return serveur;
    }
    const controle = this.formulaire.controls[champ];
    if (!controle.touched || controle.valid) {
      return null;
    }
    const limites: Record<string, string> = {
      titre: 'Le titre doit faire entre 5 et 100 caractères.',
      description: 'La description doit faire entre 10 et 2000 caractères.',
      categorie: 'Choisissez une catégorie.',
      recherche: 'Ce champ est limité à 200 caractères.',
    };
    return limites[champ] ?? 'Valeur invalide.';
  }

  protected choisirPhoto(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0] ?? null;
    this.erreurPhoto.set(null);
    if (fichier && !TYPES_PHOTO.includes(fichier.type)) {
      this.erreurPhoto.set('Choisissez une image JPEG, PNG ou WebP.');
    } else if (fichier && fichier.size > TAILLE_PHOTO_MAX) {
      this.erreurPhoto.set('La photo dépasse 5 Mo.');
    } else {
      this.photo.set(fichier);
      return;
    }
    this.photo.set(null);
    champ.value = '';
  }

  protected publier(): void {
    this.formulaire.markAllAsTouched();
    this.erreursServeur.set({});
    if (this.formulaire.invalid || this.envoiEnCours()) {
      this.erreurGenerale.set(this.formulaire.invalid ? 'Certaines informations sont à corriger.' : null);
      return;
    }
    const valeur = this.formulaire.getRawValue();
    this.envoiEnCours.set(true);
    this.erreurGenerale.set(null);
    this.api
      .publier({
        titre: valeur.titre.trim(),
        description: valeur.description.trim(),
        categorie: valeur.categorie,
        type: valeur.type,
        recherche: valeur.type === 'ECHANGE' && valeur.recherche.trim() ? valeur.recherche.trim() : null,
      })
      .subscribe({
        next: (annonce) => this.ajouterPhoto(annonce),
        error: (e) => {
          const erreur = traduireErreur(e);
          this.erreurGenerale.set(erreur.message);
          this.erreursServeur.set(erreur.champs);
          this.envoiEnCours.set(false);
        },
      });
  }

  /** Sans photo, ou une fois la photo enregistrée : direction l'annonce publiée */
  private ajouterPhoto(annonce: Annonce): void {
    const photo = this.photo();
    if (!photo) {
      this.router.navigate(['/annonces', annonce.id]);
      return;
    }
    this.api.changerPhoto(annonce.id, photo).subscribe({
      next: () => this.router.navigate(['/annonces', annonce.id]),
      error: (e) => {
        // 400 et 413 : le serveur explique pourquoi la photo est refusée (format, taille, dimensions)
        const corps = (e as { error?: { detail?: string } }).error;
        this.erreurPhoto.set(corps?.detail ?? traduireErreur(e).message);
        this.publieeSansPhoto.set(annonce);
        this.envoiEnCours.set(false);
      },
    });
  }
}
