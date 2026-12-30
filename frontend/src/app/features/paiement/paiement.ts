import {
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  InjectionToken,
  input,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { switchMap, timer } from 'rxjs';

import { SessionService } from '../../core/auth/session.service';
import { traduireErreur } from '../../shared/erreurs';
import { EurosPipe } from '../../shared/euros.pipe';
import { Illustration, motifCategorie } from '../../shared/illustration/illustration';
import { Produit } from '../../shared/modeles';
import { CatalogueApiService } from '../boutique/catalogue-api.service';
import { CommandesApiService } from '../mes-commandes/commandes-api.service';

/** Durée du traitement du paiement, avant l'envoi de la commande */
export const DUREE_TRAITEMENT_MS = new InjectionToken<number>('DUREE_TRAITEMENT_MS', {
  factory: () => 4000,
});

export type MoyenPaiement = 'carte' | 'apple-pay' | 'google-pay' | 'paypal';

/** choix : formulaire ; confirmation : banque, Apple Pay, Google Pay ou PayPal ; traitement : paiement en cours */
type Etape = 'choix' | 'confirmation' | 'traitement';

export const MOYENS: { code: MoyenPaiement; libelle: string }[] = [
  { code: 'carte', libelle: 'Carte bancaire' },
  { code: 'apple-pay', libelle: 'Apple Pay' },
  { code: 'google-pay', libelle: 'Google Pay' },
  { code: 'paypal', libelle: 'PayPal' },
];

export const ETAPES_TRAITEMENT = [
  'Connexion sécurisée à votre banque…',
  'Autorisation du paiement…',
  'Validation de votre commande…',
];

/**
 * Page de paiement d'une commande (US8) : récapitulatif, choix du moyen de paiement, confirmation
 * propre à chaque moyen, puis traitement. Le paiement aboutit toujours ; la commande n'est envoyée
 * au serveur qu'à la fin du traitement. Les informations de paiement restent dans la page.
 */
@Component({
  selector: 'app-paiement',
  imports: [EurosPipe, ReactiveFormsModule, RouterLink, Illustration],
  templateUrl: './paiement.html',
  styleUrl: './paiement.scss',
})
export class Paiement implements OnInit {
  protected readonly motif = motifCategorie;
  protected readonly moyens = MOYENS;
  protected readonly etapesTraitement = ETAPES_TRAITEMENT;

  protected readonly api = inject(CatalogueApiService);
  private readonly commandes = inject(CommandesApiService);
  private readonly router = inject(Router);
  private readonly session = inject(SessionService);
  private readonly dureeTraitement = inject(DUREE_TRAITEMENT_MS);
  private readonly minuteries: ReturnType<typeof setTimeout>[] = [];

  /** Produit lu dans l'adresse (/paiement/:id?quantite=N) */
  readonly id = input.required<string>();
  readonly quantite = input<string | undefined>();

  protected readonly produit = signal<Produit | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly erreurPaiement = signal<string | null>(null);
  protected readonly etape = signal<Etape>('choix');
  protected readonly etapeTraitement = signal(0);

  protected readonly nombre = computed(() => {
    const p = this.produit();
    const q = Math.floor(Number(this.quantite() ?? 1)) || 1;
    return p ? Math.max(1, Math.min(q, p.limiteParClient, p.stock)) : 1;
  });
  protected readonly total = computed(() => (this.produit()?.prixCentimes ?? 0) * this.nombre());
  protected readonly email = computed(() => this.session.profil().email ?? '');

  protected readonly moyen = new FormControl<MoyenPaiement>('carte', { nonNullable: true });
  protected readonly carte = new FormGroup({
    numero: new FormControl('', { nonNullable: true, validators: Validators.required }),
    titulaire: new FormControl('', { nonNullable: true, validators: Validators.required }),
    expiration: new FormControl('', { nonNullable: true, validators: Validators.required }),
    cryptogramme: new FormControl('', { nonNullable: true, validators: Validators.required }),
  });
  protected readonly cgv = new FormControl(false, {
    nonNullable: true,
    validators: Validators.requiredTrue,
  });
  protected readonly formulaire = new FormGroup({
    moyen: this.moyen,
    carte: this.carte,
    cgv: this.cgv,
  });
  protected readonly code = new FormControl('', {
    nonNullable: true,
    validators: Validators.required,
  });
  protected readonly formulaireCode = new FormGroup({ code: this.code });
  protected readonly envoye = signal(false);

  /** Quatre derniers chiffres affichés par la banque et les portefeuilles */
  protected readonly finCarte = computed(
    () => this.numeroSaisi().replace(/\D/g, '').slice(-4) || '4242',
  );
  private readonly numeroSaisi = signal('');

  /** Chaque fenêtre de confirmation reçoit le focus : un lecteur d'écran l'annonce */
  private readonly fenetre = viewChild<ElementRef<HTMLElement>>('fenetre');

  constructor() {
    effect(() => this.fenetre()?.nativeElement.focus());
    inject(DestroyRef).onDestroy(() => this.minuteries.forEach((m) => clearTimeout(m)));
  }

  ngOnInit(): void {
    this.api.produit(this.id()).subscribe({
      next: (p) => this.produit.set(p),
      error: (e) => this.erreur.set(traduireErreur(e).message),
    });
  }

  /** Numéro groupé par 4 chiffres pendant la saisie */
  protected formaterNumero(): void {
    const chiffres = this.carte.controls.numero.value.replace(/\D/g, '').slice(0, 16);
    this.carte.controls.numero.setValue(chiffres.replace(/(\d{4})(?=\d)/g, '$1 '));
    this.numeroSaisi.set(chiffres);
  }

  /** Date d'expiration au format MM/AA pendant la saisie */
  protected formaterExpiration(): void {
    const chiffres = this.carte.controls.expiration.value.replace(/\D/g, '').slice(0, 4);
    this.carte.controls.expiration.setValue(
      chiffres.length > 2 ? `${chiffres.slice(0, 2)}/${chiffres.slice(2)}` : chiffres,
    );
  }

  protected payer(): void {
    this.envoye.set(true);
    const carteValide = this.moyen.value !== 'carte' || this.carte.valid;
    if (!carteValide || this.cgv.invalid || !this.produit()) {
      return;
    }
    this.erreurPaiement.set(null);
    this.code.reset();
    this.etape.set('confirmation');
  }

  protected annuler(): void {
    this.etape.set('choix');
  }

  protected confirmer(): void {
    if (this.moyen.value === 'carte' && this.code.invalid) {
      this.code.markAsTouched();
      return;
    }
    this.traiter();
  }

  private traiter(): void {
    this.etape.set('traitement');
    this.etapeTraitement.set(0);
    const pas = this.dureeTraitement / ETAPES_TRAITEMENT.length;
    for (let i = 1; i < ETAPES_TRAITEMENT.length; i++) {
      this.minuteries.push(setTimeout(() => this.etapeTraitement.set(i), pas * i));
    }
    timer(this.dureeTraitement)
      .pipe(switchMap(() => this.commandes.commander(this.id(), this.nombre())))
      .subscribe({
        next: () => this.router.navigate(['/mes-commandes']),
        error: (e) => {
          this.minuteries.forEach((m) => clearTimeout(m));
          this.erreurPaiement.set(traduireErreur(e).message);
          this.etape.set('choix');
        },
      });
  }
}
