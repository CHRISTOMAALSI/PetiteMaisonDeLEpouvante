import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { CATEGORIES, echec, uneAnnonce, unePage } from '../../../../testing/donnees';
import { TrocApiService } from '../troc-api.service';
import { Annonces } from './annonces';

describe('Annonces', () => {
  const api = { categories: vi.fn(), annonces: vi.fn(), urlPhoto: (id: string) => `/photos/${id}` };

  beforeEach(() => {
    vi.clearAllMocks();
    history.replaceState({}, '');
    api.categories.mockReturnValue(of(CATEGORIES));
    api.annonces.mockReturnValue(of(unePage([uneAnnonce()])));
    TestBed.configureTestingModule({
      imports: [Annonces],
      providers: [provideRouter([]), { provide: TrocApiService, useValue: api }],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(Annonces);
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  it('affiche les annonces avec leur catégorie, leur type et leur auteur', async () => {
    const { page } = await afficher();

    expect(api.annonces).toHaveBeenCalledWith(null, 0);
    const carte = page.querySelector('.carte');
    expect(carte?.textContent).toContain('Figurine de Nosferatu');
    expect(carte?.textContent).toContain('Figurines');
    expect(carte?.textContent).toContain('Échange');
    expect(carte?.textContent).toContain('lucie');
    expect(carte?.querySelector('a')?.getAttribute('href')).toBe('/annonces/a1');
  });

  it('filtre par catégorie et revient à la première page', async () => {
    const { fixture, page } = await afficher();
    const filtre = page.querySelector('select') as HTMLSelectElement;

    filtre.value = 'FILMS';
    filtre.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(api.annonces).toHaveBeenLastCalledWith('FILMS', 0);
  });

  it('indique qu’il n’y a aucune annonce', async () => {
    api.annonces.mockReturnValue(of(unePage([])));

    expect((await afficher()).page.textContent).toContain('Aucune annonce');
  });

  it('navigue entre les pages', async () => {
    api.annonces.mockReturnValue(of(unePage([uneAnnonce()], { totalPages: 3, totalElements: 50 })));
    const { fixture, page } = await afficher();
    const [precedente, suivante] = Array.from(page.querySelectorAll<HTMLButtonElement>('.pagination button'));

    expect(precedente.disabled).toBe(true);
    expect(page.textContent).toContain('Page 1 sur 3');
    suivante.click();
    await fixture.whenStable();
    expect(api.annonces).toHaveBeenLastCalledWith(null, 1);
  });

  it('affiche un message compréhensible si le service est indisponible', async () => {
    api.annonces.mockReturnValue(echec(503));

    expect((await afficher()).page.querySelector('[role="alert"]')?.textContent).toContain('Réessayez plus tard');
  });

  it('affiche le message transmis par la page précédente', async () => {
    history.replaceState({ message: "L'annonce a été retirée." }, '');

    expect((await afficher()).page.querySelector('[role="status"]')?.textContent).toContain('retirée');
  });

  it('affiche la photo d’une annonce qui en a une, et rien pour une annonce sans photo (US13)', async () => {
    api.annonces.mockReturnValue(of(unePage([uneAnnonce({ id: 'a1', imageId: 'i1' }), uneAnnonce({ id: 'a2' })])));
    const { page } = await afficher();

    const cartes = page.querySelectorAll('.carte');
    expect(cartes[0].querySelector('img')?.getAttribute('src')).toBe('/photos/i1');
    expect(cartes[1].querySelector('img')).toBeNull();
    expect(cartes[1].querySelector('app-illustration')).not.toBeNull();
  });
});
