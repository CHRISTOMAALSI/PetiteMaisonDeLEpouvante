import { DOCUMENT } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';

/** Trajectoire de la comète devant la lune */
export type Filante = 'descendante' | 'montante';

/** Premier événement peu après l'arrivée sur la page, puis à intervalle variable */
export const PREMIER_EVENEMENT_MS = 4_000;
export const INTERVALLE_MIN_MS = 12_000;
export const INTERVALLE_MAX_MS = 30_000;

/** Durées des scènes, alignées sur les animations CSS */
export const DUREE_FILANTE_MS = 1_000;
export const DUREE_ENVOL_MS = 4_800;
export const DUREE_RETOUR_MS = 3_000;

/** Oiseaux perchés sur les branches de l'arbre mort, et la direction de leur fuite */
interface Oiseau {
  x: number;
  y: number;
  dx: number;
  dy: number;
  delai: number;
}

const OISEAUX: Oiseau[] = [
  { x: 60, y: 144, dx: 200, dy: -230, delai: 0 },
  { x: 47, y: 147, dx: 20, dy: -220, delai: 0.15 },
  { x: 53, y: 152, dx: 380, dy: -170, delai: 0.08 },
  { x: 70, y: 159, dx: 380, dy: -90, delai: 0.25 },
  { x: 83, y: 145, dx: 110, dy: -240, delai: 0.05 },
];

/**
 * Décor animé de l'accueil (purement décoratif, masqué aux lecteurs d'écran) : la petite maison aux
 * fenêtres qui grésillent et, à intervalle variable, une comète noire qui traverse la lune ou les
 * oiseaux de l'arbre mort qui s'enfuient en panique. Rien ne bouge si le système demande de réduire
 * les animations.
 */
@Component({
  selector: 'app-decor-accueil',
  templateUrl: './decor-accueil.html',
  styleUrl: './decor-accueil.scss',
  host: { 'aria-hidden': 'true' },
})
export class DecorAccueil {
  protected readonly oiseaux = OISEAUX;

  protected readonly filante = signal<Filante | null>(null);
  protected readonly envol = signal(false);
  protected readonly retour = signal(false);

  private readonly document = inject(DOCUMENT);
  private readonly minuteries = new Set<ReturnType<typeof setTimeout>>();

  constructor() {
    const reduire = this.document.defaultView?.matchMedia?.(
      '(prefers-reduced-motion: reduce)',
    ).matches;
    if (!reduire) {
      this.planifier(PREMIER_EVENEMENT_MS);
    }
    inject(DestroyRef).onDestroy(() => this.minuteries.forEach((m) => clearTimeout(m)));
  }

  /** Tire la prochaine scène. Parfois, la comète fait fuir les oiseaux. */
  protected evenement(): void {
    if (this.document.hidden || this.filante() || this.envol() || this.retour()) {
      return;
    }
    const tirage = Math.random();
    if (tirage < 0.7) {
      this.filante.set(Math.random() < 0.5 ? 'descendante' : 'montante');
      if (tirage < 0.3) {
        this.apres(DUREE_FILANTE_MS * 0.6, () => this.effrayerLesOiseaux());
      }
      this.apres(DUREE_FILANTE_MS, () => this.filante.set(null));
    } else {
      this.effrayerLesOiseaux();
    }
  }

  private effrayerLesOiseaux(): void {
    this.envol.set(true);
    this.apres(DUREE_ENVOL_MS, () => {
      this.envol.set(false);
      this.retour.set(true);
      this.apres(DUREE_RETOUR_MS, () => this.retour.set(false));
    });
  }

  private planifier(delai: number): void {
    this.apres(delai, () => {
      this.evenement();
      this.planifier(INTERVALLE_MIN_MS + Math.random() * (INTERVALLE_MAX_MS - INTERVALLE_MIN_MS));
    });
  }

  private apres(delai: number, action: () => void): void {
    const minuterie = setTimeout(() => {
      this.minuteries.delete(minuterie);
      action();
    }, delai);
    this.minuteries.add(minuterie);
  }
}
