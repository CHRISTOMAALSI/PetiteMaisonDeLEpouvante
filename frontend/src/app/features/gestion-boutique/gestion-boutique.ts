import { Component, inject, OnInit, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { SessionService } from '../../core/auth/session.service';
import { traduireErreur } from '../../shared/erreurs';
import { EurosPipe } from '../../shared/euros.pipe';
import { Illustration, motifCategorie } from '../../shared/illustration/illustration';
import { Categorie, Page, Produit, TAILLE_PHOTO_MAX } from '../../shared/modeles';
import { CatalogueApiService } from '../boutique/catalogue-api.service';

/**
 * US7 : le gestionnaire crée les produits, envoie leur photo et règle leur stock.
 * L'écran n'est proposé qu'aux gestionnaires ; le service catalogue vérifie le rôle à chaque appel.
 */
@Component({
  selector: 'app-gestion-boutique',
  imports: [EurosPipe, ReactiveFormsModule, Illustration],
  templateUrl: './gestion-boutique.html',
  styleUrl: './gestion-boutique.scss',
})
export class GestionBoutique implements OnInit {
  /** Illustration de la catégorie, pour un produit sans photo */
  protected readonly motif = motifCategorie;

  protected readonly api = inject(CatalogueApiService);
  protected readonly session = inject(SessionService);

  protected readonly categories = signal<Categorie[]>([]);
  protected readonly produits = signal<Page<Produit> | null>(null);
  protected readonly erreurListe = signal<string | null>(null);

  protected readonly formulaire = new FormGroup({
    nom: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(3), Validators.maxLength(100)],
    }),
    description: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(10), Validators.maxLength(2000)],
    }),
    categorie: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    prix: new FormControl<number | null>(null, [Validators.required, Validators.min(0.01), Validators.max(10000)]),
    stock: new FormControl<number | null>(0, [Validators.required, Validators.min(0), Validators.max(1_000_000)]),
    exclusif: new FormControl(false, { nonNullable: true }),
    limiteParClient: new FormControl<number | null>(5, [Validators.required, Validators.min(1), Validators.max(10)]),
  });
  protected readonly erreurCreation = signal<string | null>(null);
  protected readonly erreursServeur = signal<Record<string, string>>({});
  protected readonly envoiEnCours = signal(false);

  /** Message affiché sous chaque produit (stock enregistré, photo refusée…) */
  protected readonly retours = signal<Record<string, { texte: string; erreur: boolean }>>({});

  ngOnInit(): void {
    this.api.categories().subscribe({ next: (c) => this.categories.set(c), error: () => undefined });
    this.charger(0);
  }

  protected charger(page: number): void {
    this.api.produits(null, page).subscribe({
      next: (r) => {
        this.produits.set(r);
        this.erreurListe.set(null);
      },
      error: (e) => this.erreurListe.set(traduireErreur(e).message),
    });
  }

  protected erreur(champ: keyof typeof this.formulaire.controls): string | null {
    const serveur = this.erreursServeur()[champ === 'prix' ? 'prixCentimes' : champ];
    if (serveur) {
      return serveur;
    }
    const controle = this.formulaire.controls[champ];
    if (!controle.touched || controle.valid) {
      return null;
    }
    const regles: Record<string, string> = {
      nom: 'Le nom doit faire entre 3 et 100 caractères.',
      description: 'La description doit faire entre 10 et 2000 caractères.',
      categorie: 'Choisissez une catégorie.',
      prix: 'Le prix doit être compris entre 0,01 € et 10 000 €.',
      stock: 'Le stock doit être compris entre 0 et 1 000 000.',
      limiteParClient: 'La limite par client doit être comprise entre 1 et 10.',
    };
    return regles[champ] ?? 'Valeur invalide.';
  }

  protected creer(): void {
    this.formulaire.markAllAsTouched();
    this.erreursServeur.set({});
    if (this.formulaire.invalid || this.envoiEnCours()) {
      this.erreurCreation.set(this.formulaire.invalid ? 'Certaines informations sont à corriger.' : null);
      return;
    }
    const v = this.formulaire.getRawValue();
    this.envoiEnCours.set(true);
    this.erreurCreation.set(null);
    this.api
      .creer({
        nom: v.nom.trim(),
        description: v.description.trim(),
        categorie: v.categorie,
        // Saisie en euros, envoi en centimes (arrondi : 19,99 € donne 1999)
        prixCentimes: Math.round(Number(v.prix) * 100),
        stock: Number(v.stock),
        exclusif: v.exclusif,
        limiteParClient: Number(v.limiteParClient),
      })
      .subscribe({
        next: (produit) => {
          this.envoiEnCours.set(false);
          this.formulaire.reset();
          this.signaler(produit.id, 'Produit créé : ajoutez maintenant sa photo.', false);
          this.charger(0);
        },
        error: (e) => {
          const erreur = traduireErreur(e);
          this.erreurCreation.set(erreur.message);
          this.erreursServeur.set(erreur.champs);
          this.envoiEnCours.set(false);
        },
      });
  }

  protected reglerStock(produit: Produit, valeur: string): void {
    const stock = Number(valeur);
    if (valeur.trim() === '' || !Number.isInteger(stock) || stock < 0 || stock > 1_000_000) {
      this.signaler(produit.id, 'Le stock doit être un nombre entier entre 0 et 1 000 000.', true);
      return;
    }
    this.api.reglerStock(produit.id, stock).subscribe({
      next: (p) => {
        this.remplacer(p);
        this.signaler(p.id, `Stock enregistré : ${p.stock}.`, false);
      },
      error: (e) => this.signaler(produit.id, traduireErreur(e).message, true),
    });
  }

  protected envoyerPhoto(produit: Produit, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    if (!fichier) {
      return;
    }
    if (fichier.size > TAILLE_PHOTO_MAX) {
      this.signaler(produit.id, 'La photo dépasse 5 Mo.', true);
      champ.value = '';
      return;
    }
    this.api.changerImage(produit.id, fichier).subscribe({
      next: (p) => {
        this.remplacer(p);
        this.signaler(p.id, 'Photo enregistrée.', false);
        champ.value = '';
      },
      error: (e) => {
        const erreur = traduireErreur(e);
        const corps = (e as { error?: { detail?: string } }).error;
        // 400 et 413 : le serveur explique pourquoi la photo est refusée (format, taille, dimensions)
        this.signaler(produit.id, corps?.detail ?? erreur.message, true);
        champ.value = '';
      },
    });
  }

  private remplacer(produit: Produit): void {
    const page = this.produits();
    if (page) {
      this.produits.set({ ...page, contenu: page.contenu.map((p) => (p.id === produit.id ? produit : p)) });
    }
  }

  private signaler(id: string, texte: string, erreur: boolean): void {
    this.retours.update((r) => ({ ...r, [id]: { texte, erreur } }));
  }

  protected libelle(code: string): string {
    return this.categories().find((c) => c.code === code)?.libelle ?? code;
  }
}
