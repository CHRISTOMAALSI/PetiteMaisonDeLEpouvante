import { ComponentFixture, TestBed } from '@angular/core/testing';

import {
  DecorAccueil,
  DUREE_ENVOL_MS,
  DUREE_FILANTE_MS,
  DUREE_RETOUR_MS,
  INTERVALLE_MAX_MS,
  PREMIER_EVENEMENT_MS,
} from './decor-accueil';

describe('DecorAccueil', () => {
  let fixture: ComponentFixture<DecorAccueil>;

  /** Valeurs successives renvoyées par Math.random, pour choisir la scène */
  function tirages(...valeurs: number[]) {
    let i = 0;
    vi.spyOn(Math, 'random').mockImplementation(() => valeurs[i++] ?? 0.99);
  }

  function creer(reduireAnimations = false) {
    vi.stubGlobal('matchMedia', () => ({ matches: reduireAnimations }));
    fixture = TestBed.createComponent(DecorAccueil);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function avancer(ms: number) {
    vi.advanceTimersByTime(ms);
    fixture.detectChanges();
  }

  const classe = (page: HTMLElement, selecteur: string) =>
    page.querySelector(selecteur)?.getAttribute('class') ?? '';

  beforeEach(() => vi.useFakeTimers());

  afterEach(() => {
    fixture?.destroy();
    vi.useRealTimers();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('est décoratif : masqué aux lecteurs d’écran, avec la maison et les oiseaux sur l’arbre', () => {
    const page = creer();

    expect(page.getAttribute('aria-hidden')).toBe('true');
    expect(page.querySelectorAll('.fenetre')).toHaveLength(2);
    expect(page.querySelectorAll('.oiseau')).toHaveLength(5);
    expect(classe(page, '.etoile-filante')).toBe('etoile-filante');
  });

  it('fait traverser la lune par une comète qui effraie les oiseaux, puis tout revient', () => {
    tirages(0.2, 0.3);
    const page = creer();

    avancer(PREMIER_EVENEMENT_MS);
    expect(classe(page, '.etoile-filante')).toContain('descendante');
    expect(classe(page, '.oiseaux')).toBe('oiseaux');

    avancer(DUREE_FILANTE_MS * 0.6);
    expect(classe(page, '.oiseaux')).toContain('envol');

    avancer(DUREE_FILANTE_MS * 0.4);
    expect(classe(page, '.etoile-filante')).toBe('etoile-filante');

    avancer(DUREE_ENVOL_MS - DUREE_FILANTE_MS * 0.4);
    expect(classe(page, '.oiseaux')).toContain('retour');

    avancer(DUREE_RETOUR_MS);
    expect(classe(page, '.oiseaux')).toBe('oiseaux');
  });

  it('fait parfois passer la comète sans effrayer les oiseaux', () => {
    tirages(0.5, 0.8);
    const page = creer();

    avancer(PREMIER_EVENEMENT_MS);
    expect(classe(page, '.etoile-filante')).toContain('montante');

    avancer(DUREE_FILANTE_MS * 0.8);
    expect(classe(page, '.oiseaux')).toBe('oiseaux');
  });

  it('fait parfois fuir les oiseaux seuls, puis recommence à un intervalle variable', () => {
    tirages(0.8);
    const page = creer();

    avancer(PREMIER_EVENEMENT_MS);
    expect(classe(page, '.oiseaux')).toContain('envol');
    expect(classe(page, '.etoile-filante')).toBe('etoile-filante');

    // Scène suivante : une comète, au plus tard après l'intervalle maximal
    tirages(0.2, 0.3);
    avancer(INTERVALLE_MAX_MS);
    expect(classe(page, '.etoile-filante')).toContain('descendante');
  });

  it('ne joue aucune scène quand l’onglet est caché', () => {
    tirages(0.2, 0.3);
    vi.spyOn(document, 'hidden', 'get').mockReturnValue(true);
    const page = creer();

    avancer(PREMIER_EVENEMENT_MS);
    expect(classe(page, '.etoile-filante')).toBe('etoile-filante');
  });

  it('ne joue aucune scène si le système demande de réduire les animations', () => {
    tirages(0.2, 0.3);
    const page = creer(true);

    avancer(PREMIER_EVENEMENT_MS + INTERVALLE_MAX_MS * 3);
    expect(classe(page, '.etoile-filante')).toBe('etoile-filante');
    expect(classe(page, '.oiseaux')).toBe('oiseaux');
  });
});
