import { Component, input } from '@angular/core';

export type Motif = 'maison' | 'lune' | 'pellicule' | 'epee' | 'figurine' | 'echange';

/** Illustration qui remplace la photo absente d'un produit ou d'une annonce, selon sa catégorie */
const MOTIFS_PAR_CATEGORIE: Record<string, Motif> = {
  FIGURINES: 'figurine',
  FILMS: 'pellicule',
  BANDES_DESSINEES: 'epee',
  JEUX_DE_SOCIETE: 'maison',
  GOODIES: 'echange',
  FANZINES: 'lune',
};

export function motifCategorie(categorie: string): Motif {
  return MOTIFS_PAR_CATEGORIE[categorie] ?? 'maison';
}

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
