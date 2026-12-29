import { Component, input } from '@angular/core';

export type Motif = 'maison' | 'lune' | 'pellicule' | 'epee' | 'figurine' | 'echange';

let compteur = 0;

/**
 * Illustration décorative dessinée en SVG : un paysage nocturne et un motif au premier plan.
 * Aucune image externe (pas de droits d'auteur en jeu, rien à télécharger) ; masquée aux lecteurs d'écran.
 */
@Component({
  selector: 'app-illustration',
  templateUrl: './illustration.html',
  styleUrl: './illustration.scss',
  host: { 'aria-hidden': 'true' },
})
export class Illustration {
  readonly motif = input.required<Motif>();

  /** Identifiants propres à chaque illustration : plusieurs peuvent cohabiter dans la page */
  protected readonly id = `illustration-${++compteur}`;
}
