import { TestBed } from '@angular/core/testing';

import { Illustration, Motif, motifCategorie } from './illustration';

describe('Illustration', () => {
  const motifs: Motif[] = ['maison', 'lune', 'pellicule', 'epee', 'figurine', 'echange'];

  it.each(motifs)('dessine le motif « %s », masqué aux lecteurs d’écran', async (motif) => {
    const fixture = TestBed.createComponent(Illustration);
    fixture.componentRef.setInput('motif', motif);
    await fixture.whenStable();
    const hote = fixture.nativeElement as HTMLElement;

    expect(hote.getAttribute('aria-hidden')).toBe('true');
    // Le ciel, commun à tous les motifs, plus au moins un élément propre au motif
    expect(hote.querySelectorAll('svg > *').length).toBeGreaterThan(4);
  });

  it('donne des identifiants différents à deux illustrations de la même page', async () => {
    const ids = await Promise.all(
      [1, 2].map(async () => {
        const fixture = TestBed.createComponent(Illustration);
        fixture.componentRef.setInput('motif', 'lune');
        await fixture.whenStable();
        return (fixture.nativeElement as HTMLElement).querySelector('linearGradient')?.id;
      }),
    );

    expect(ids[0]).not.toBe(ids[1]);
  });

  it('choisit un motif selon la catégorie, la maison par défaut', () => {
    expect(motifCategorie('FIGURINES')).toBe('figurine');
    expect(motifCategorie('FILMS')).toBe('pellicule');
    expect(motifCategorie('INCONNUE')).toBe('maison');
  });
});
