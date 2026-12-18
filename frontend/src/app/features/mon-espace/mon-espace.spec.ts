import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { CompteurNotificationsService } from '../../core/notifications/compteur-notifications.service';
import { MesNotifications, Notification } from '../../shared/modeles';
import { CATEGORIES, echec } from '../../../testing/donnees';
import { TrocApiService } from '../annonces/troc-api.service';
import { MonEspace } from './mon-espace';
import { NotificationsApiService } from './notifications-api.service';

function uneNotification(modif: Partial<Notification> = {}): Notification {
  return {
    id: 'n1',
    annonceId: 'a1',
    titre: 'Figurine de Nosferatu',
    categorie: 'FIGURINES',
    lien: '/annonces/a1',
    lue: false,
    date: '2026-10-31T20:00:00Z',
    ...modif,
  };
}

function mesNotifications(contenu: Notification[], modif: Partial<MesNotifications> = {}): MesNotifications {
  return {
    contenu,
    page: 0,
    taille: 20,
    totalElements: contenu.length,
    totalPages: 1,
    nonLues: contenu.filter((n) => !n.lue).length,
    ...modif,
  };
}

describe('MonEspace', () => {
  const troc = { categories: vi.fn() };
  const api = { centresInteret: vi.fn(), enregistrerCentresInteret: vi.fn(), mesNotifications: vi.fn(), marquerLue: vi.fn() };
  const compteur = { rafraichir: vi.fn() };

  beforeEach(() => {
    vi.clearAllMocks();
    troc.categories.mockReturnValue(of(CATEGORIES));
    api.centresInteret.mockReturnValue(of(['FILMS']));
    api.enregistrerCentresInteret.mockImplementation((c: string[]) => of(c));
    api.mesNotifications.mockReturnValue(of(mesNotifications([uneNotification(), uneNotification({ id: 'n2', titre: 'Affiche', lue: true })])));
    api.marquerLue.mockReturnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [MonEspace],
      providers: [
        provideRouter([]),
        { provide: TrocApiService, useValue: troc },
        { provide: NotificationsApiService, useValue: api },
        { provide: CompteurNotificationsService, useValue: compteur },
      ],
    });
  });

  async function afficher() {
    const fixture = TestBed.createComponent(MonEspace);
    await fixture.whenStable();
    return { fixture, page: fixture.nativeElement as HTMLElement };
  }

  const cases = (page: HTMLElement) => Array.from(page.querySelectorAll<HTMLInputElement>('input[type="checkbox"]'));

  it('coche les centres d’intérêt déjà choisis', async () => {
    const [figurines, films] = cases((await afficher()).page);

    expect(figurines.checked).toBe(false);
    expect(films.checked).toBe(true);
  });

  it('enregistre la nouvelle sélection et le confirme', async () => {
    const { fixture, page } = await afficher();
    const [figurines, films] = cases(page);
    figurines.click();
    films.click();

    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(api.enregistrerCentresInteret).toHaveBeenCalledWith(['FIGURINES']);
    expect(page.querySelector('.message.succes')?.textContent).toContain('enregistrés');
  });

  it('signale l’échec de l’enregistrement', async () => {
    api.enregistrerCentresInteret.mockReturnValue(echec(503));
    const { fixture, page } = await afficher();

    (page.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(page.querySelector('.message.erreur')?.textContent).toContain('Réessayez plus tard');
  });

  it('liste les notifications avec un lien vers l’annonce et le nombre de non lues', async () => {
    const { page } = await afficher();
    const elements = page.querySelectorAll('.notifications li');

    expect(page.textContent).toContain('(1 non lue)');
    expect(elements).toHaveLength(2);
    expect(elements[0].classList).toContain('non-lue');
    expect(elements[0].querySelector('a')?.getAttribute('href')).toBe('/annonces/a1');
    expect(elements[1].querySelector('button')).toBeNull();
  });

  it('marque une notification comme lue et met à jour le badge', async () => {
    const { fixture, page } = await afficher();
    api.mesNotifications.mockReturnValue(of(mesNotifications([uneNotification({ lue: true })])));

    (page.querySelector('.notifications button') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(api.marquerLue).toHaveBeenCalledWith('n1');
    expect(compteur.rafraichir).toHaveBeenCalled();
    expect(page.textContent).toContain('(0 non lue)');
  });

  it('indique l’absence de notification', async () => {
    api.mesNotifications.mockReturnValue(of(mesNotifications([])));

    expect((await afficher()).page.textContent).toContain('Aucune notification');
  });

  it('navigue entre les pages de notifications', async () => {
    api.mesNotifications.mockReturnValue(of(mesNotifications([uneNotification()], { totalPages: 2 })));
    const { fixture, page } = await afficher();

    page.querySelectorAll<HTMLButtonElement>('.pagination button')[1].click();
    await fixture.whenStable();

    expect(api.mesNotifications).toHaveBeenLastCalledWith(1);
  });

  it('affiche une erreur si les notifications sont indisponibles', async () => {
    api.mesNotifications.mockReturnValue(echec(0));

    expect((await afficher()).page.querySelector('[role="alert"]')?.textContent).toContain('injoignable');
  });
});
