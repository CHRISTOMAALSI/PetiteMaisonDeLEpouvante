import { DatePipe, DOCUMENT } from '@angular/common';
import {
  afterNextRender,
  Component,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  Injector,
  input,
  OnInit,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { CompteurNotificationsService } from '../../core/notifications/compteur-notifications.service';
import { traduireErreur } from '../../shared/erreurs';
import { Illustration, motifCategorie } from '../../shared/illustration/illustration';
import { Conversation, ConversationDetail } from '../../shared/modeles';
import { TrocApiService } from '../annonces/troc-api.service';

/** Les nouveaux messages arrivent par interrogation du serveur (ADR 004), tant que la page est visible */
export const INTERVALLE_MESSAGES_MS = 5_000;

/** US15 : conversations du membre et fil de la conversation choisie. */
@Component({
  selector: 'app-messages',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, Illustration],
  templateUrl: './messages.html',
  styleUrl: './messages.scss',
})
export class Messages implements OnInit {
  protected readonly motifIllustration = motifCategorie;

  protected readonly api = inject(TrocApiService);
  private readonly compteur = inject(CompteurNotificationsService);
  private readonly document = inject(DOCUMENT);
  private readonly injector = inject(Injector);

  /** Conversation choisie, lue dans l'adresse (/messages?conversation=…) */
  readonly conversation = input<string>();

  protected readonly conversations = signal<Conversation[] | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly detail = signal<ConversationDetail | null>(null);
  protected readonly erreurFil = signal<string | null>(null);

  protected readonly texte = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(1000)],
  });
  protected readonly formulaire = new FormGroup({ texte: this.texte });
  protected readonly erreurEnvoi = signal<string | null>(null);
  protected readonly envoiEnCours = signal(false);

  private readonly fil = viewChild<ElementRef<HTMLElement>>('fil');

  constructor() {
    // Changement de conversation : on charge son fil
    effect(() => {
      const id = this.conversation();
      untracked(() => {
        this.detail.set(null);
        this.erreurFil.set(null);
        this.erreurEnvoi.set(null);
        this.texte.reset();
        if (id) {
          this.chargerFil(id);
        }
      });
    });

    const minuterie = setInterval(() => {
      if (this.document.visibilityState === 'visible') {
        this.rafraichir();
      }
    }, INTERVALLE_MESSAGES_MS);
    // De retour sur l'onglet : mise à jour immédiate
    const auRetour = () => {
      if (this.document.visibilityState === 'visible') {
        this.rafraichir();
      }
    };
    this.document.addEventListener('visibilitychange', auRetour);
    inject(DestroyRef).onDestroy(() => {
      clearInterval(minuterie);
      this.document.removeEventListener('visibilitychange', auRetour);
    });
  }

  ngOnInit(): void {
    this.chargerListe();
  }

  /** Entrée : envoyer ; Maj + Entrée : aller à la ligne */
  protected touche(evenement: KeyboardEvent): void {
    if (evenement.key === 'Enter' && !evenement.shiftKey) {
      evenement.preventDefault();
      this.envoyer();
    }
  }

  protected envoyer(): void {
    const id = this.conversation();
    this.texte.markAsTouched();
    if (!id || this.texte.invalid || !this.texte.value.trim() || this.envoiEnCours()) {
      return;
    }
    this.envoiEnCours.set(true);
    this.erreurEnvoi.set(null);
    this.api.repondre(id, this.texte.value.trim()).subscribe({
      next: (message) => {
        this.detail.update((d) => (d ? { ...d, messages: [...d.messages, message] } : d));
        this.texte.reset();
        this.envoiEnCours.set(false);
        this.defilerEnBas();
        this.chargerListe();
      },
      error: (e) => {
        this.envoiEnCours.set(false);
        if (e instanceof HttpErrorResponse && e.status === 409) {
          this.erreurEnvoi.set("L'annonce n'est plus disponible : la conversation est fermée.");
          this.chargerFil(id);
          return;
        }
        const erreur = traduireErreur(e);
        this.erreurEnvoi.set(erreur.champs['texte'] ?? erreur.message);
      },
    });
  }

  private rafraichir(): void {
    this.chargerListe();
    const id = this.conversation();
    if (id) {
      this.chargerFil(id);
    }
  }

  private chargerListe(): void {
    this.api.conversations().subscribe({
      next: (liste) => {
        this.conversations.set(liste);
        this.erreur.set(null);
      },
      error: (e) => this.erreur.set(traduireErreur(e).message),
    });
  }

  private chargerFil(id: string): void {
    this.api.conversation(id).subscribe({
      next: (d) => {
        if (id !== this.conversation()) {
          return; // réponse d'une conversation quittée entre-temps
        }
        const avant = this.detail()?.messages.length ?? 0;
        this.detail.set(d);
        this.erreurFil.set(null);
        // La conversation est lue : sa pastille et celle de l'en-tête tombent
        this.conversations.update(
          (liste) => liste?.map((c) => (c.id === id ? { ...c, nonLus: 0 } : c)) ?? liste,
        );
        this.compteur.rafraichirMessages();
        if (d.messages.length > avant) {
          this.defilerEnBas();
        }
      },
      error: (e) => {
        if (id === this.conversation()) {
          this.erreurFil.set(traduireErreur(e).message);
        }
      },
    });
  }

  private defilerEnBas(): void {
    afterNextRender(
      () => {
        const fil = this.fil()?.nativeElement;
        if (fil) {
          fil.scrollTop = fil.scrollHeight;
        }
      },
      { injector: this.injector },
    );
  }
}
